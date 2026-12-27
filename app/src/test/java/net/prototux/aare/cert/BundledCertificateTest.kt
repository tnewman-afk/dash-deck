// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later
package net.prototux.aare.cert

import net.prototux.aare.aap.Cryptor
import net.prototux.aare.aap.PhoneIdentity
import net.prototux.aare.aap.cert.SelfSignedCertificate
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.security.KeyFactory
import java.security.KeyStore
import java.security.cert.CertPathValidator
import java.security.cert.CertificateFactory
import java.security.cert.PKIXParameters
import java.security.cert.TrustAnchor
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64
import java.util.Date
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.SSLEngineResult.HandshakeStatus
import javax.net.ssl.SSLEngineResult.Status
import javax.net.ssl.TrustManagerFactory

/**
 * The certificate this very build puts in the app (fetchPhoneCertificate in app/build.gradle.kts): is it
 * genuine, does it last, and does a car that checks accept the phone with it? Skipped only in builds
 * made without one (-Pdashdeck.bundleCert=false).
 */
class BundledCertificateTest {
    private lateinit var certPem: String
    private lateinit var keyPem: String
    private lateinit var version: String
    private lateinit var chain: List<X509Certificate>

    @Before fun read() {
        val path = System.getProperty("dashdeck.phoneCertificate")
        assumeNotNull(path)
        certPem = File(path, "certificate.pem").readText()
        keyPem = File(path, "private-key.pem").readText()
        version = File(path, "version.txt").readText()
        chain = CertificateFactory.getInstance("X.509").generateCertificates(certPem.byteInputStream()).map { it as X509Certificate }
    }

    /** What the app asks of any download: the pinned Google CA signed it, and the key is its own. */
    @Test fun passesTheAppsOwnCheck() = CertificateDownload.check(certPem, keyPem)

    @Test fun saysWhichAndroidAutoItIsFrom() = assertTrue(version, Regex("""\d+\.\d+.*""").matches(version))

    /** Otherwise a fresh install greets its user with "Google's certificate expires". */
    @Test fun lastsLongEnoughNotToWarn() =
        assertNull(CertificateUpdates.expiryWarning(mapOf(version to chain.first().notAfter), Date()))

    @Test fun isOffered_asGoogleIssued() {
        val entry = CertificateStore.Entry("x", identity())
        assertTrue(entry.isGoogleIssued)
        assertEquals("CarService", Regex("O=([^,]+)").find(entry.subject)!!.groupValues[1])
    }

    /** The full path validation, dates included, with Google Automotive Link as the only authority. */
    @Test fun chainsToGoogleAutomotiveLink() {
        val path = CertificateFactory.getInstance("X.509").generateCertPath(chain.filter { it != root() })
        val params = PKIXParameters(setOf(TrustAnchor(root(), null))).apply { isRevocationEnabled = false }
        assertNotNull(CertPathValidator.getInstance("PKIX").validate(path, params))
    }

    /** A factory head unit: it trusts Google Automotive Link and nobody else. */
    @Test fun aStrictHeadUnitAcceptsIt() {
        val phone = identity().let { Cryptor(it.certificate, it.privateKey, it.chain) }
        val car = strictHeadUnit()
        shakeHands(phone, car)
        assertTrue(phone.handshakeDone)
        assertEquals("TLSv1.2", car.session.protocol)
        assertEquals(chain.first(), car.session.peerCertificates.first())
        // And the link works: the car reads what the phone encrypts.
        val hello = "service discovery".toByteArray()
        val read = ByteBuffer.allocate(car.session.applicationBufferSize)
        car.unwrap(ByteBuffer.wrap(phone.encrypt(hello, 0, hello.size)), read)
        assertArrayEquals(hello, read.array().copyOf(read.position()))
    }

    /** The same head unit turns the generated certificate away, so the test above does prove something. */
    @Test fun aStrictHeadUnitRefusesTheGeneratedOne() {
        val own = SelfSignedCertificate.generate("phone")
        val refused = runCatching { shakeHands(Cryptor(own.certificate, own.keyPair.private), strictHeadUnit()) }.exceptionOrNull()
        assertTrue("$refused", generateSequence(refused) { it.cause }.any { it is java.security.cert.CertificateException || it is java.security.cert.CertPathBuilderException })
    }

    private fun root() = chain.first { CertificateDownload.sha256(it.encoded) == CertificateDownload.GAL_CA_SHA256 }

    private fun identity(): PhoneIdentity {
        val der = Base64.getMimeDecoder().decode(keyPem.lines().filter { !it.startsWith("-----") }.joinToString(""))
        val key = KeyFactory.getInstance(chain.first().publicKey.algorithm).generatePrivate(PKCS8EncodedKeySpec(der))
        return PhoneIdentity(chain.first(), key, chain.drop(1))
    }

    private fun strictHeadUnit(): SSLEngine {
        val trusted = KeyStore.getInstance(KeyStore.getDefaultType()).apply { load(null, null); setCertificateEntry("gal", root()) }
        val trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()).apply { init(trusted) }
        val context = SSLContext.getInstance("TLSv1.2").apply { init(null, trust.trustManagers, null) }
        return context.createSSLEngine().apply { useClientMode = true; enabledProtocols = arrayOf("TLSv1.2") }
    }

    /** Runs the TLS handshake between the app's phone side and [car], message by message, as AAP carries it. */
    private fun shakeHands(phone: Cryptor, car: SSLEngine) {
        phone.beginHandshake()
        car.beginHandshake()
        val out = ByteBuffer.allocate(car.session.packetBufferSize)
        val plain = ByteBuffer.allocate(car.session.applicationBufferSize)
        var toCar = ByteBuffer.allocate(0)
        repeat(100) {
            when (car.handshakeStatus) {
                HandshakeStatus.NEED_TASK -> generateSequence { car.delegatedTask }.forEach { it.run() }
                HandshakeStatus.NEED_WRAP -> {
                    out.clear()
                    car.wrap(ByteBuffer.allocate(0), out)
                    val answer = phone.handshake(out.array().copyOf(out.position()))
                    val left = ByteArray(toCar.remaining()).also { toCar.get(it) }
                    toCar = ByteBuffer.wrap(left + answer)
                }
                HandshakeStatus.NEED_UNWRAP -> {
                    check(toCar.hasRemaining()) { "the phone has nothing more to say, and the car waits" }
                    check(car.unwrap(toCar, plain).status == Status.OK) { "the car couldn't read the phone's answer" }
                }
                else -> return
            }
        }
        error("the handshake goes on forever")
    }
}
