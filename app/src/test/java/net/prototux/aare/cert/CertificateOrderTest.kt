// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later
package net.prototux.aare.cert

import android.content.ContextWrapper
import android.content.SharedPreferences
import net.prototux.aare.Settings
import net.prototux.aare.aap.PhoneIdentity
import net.prototux.aare.aap.cert.SelfSignedCertificate
import net.prototux.aare.cert.CertificateStore.Entry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.security.cert.X509Certificate
import java.util.Date

/** Which certificate a car is offered first, now that the app comes with one. */
class CertificateOrderTest {
    private val generated = entry("generated", days = 9000)
    private val bundled = entry("18.2 (built in)", days = 80)

    @Test fun aFreshInstallOffersTheBuiltInOneFirst() = assertOrder(listOf(), "18.2 (built in)", "generated")

    @Test fun anImportedCertificateStaysFirst() = assertOrder(listOf(entry("mine", days = 10)), "mine", "18.2 (built in)", "generated")

    /** An app update after a download: the older download is about to expire. */
    @Test fun aDownloadTheBuiltInOneOutlastsIsNotOffered() =
        assertOrder(listOf(entry("17.7", days = 4, downloaded = true)), "18.2 (built in)", "generated")

    @Test fun aNewerDownloadComesFirst() =
        assertOrder(listOf(entry("18.6", days = 170, downloaded = true)), "18.6", "18.2 (built in)", "generated")

    /** Download certificate tapped anyway: the same certificate isn't offered twice. */
    @Test fun theSameCertificateIsOfferedOnce() =
        assertOrder(listOf(Entry("18.2", bundled.identity, downloaded = true)), "18.2", "generated")

    @Test fun aBuildWithoutOneIsAsBefore() {
        val old = entry("17.7", days = 4, downloaded = true)
        assertEquals(listOf("17.7", "generated"), CertificateStore.arrange(listOf(old), null, generated).map { it.name })
    }

    @Test fun automaticUpdatesAreOnUnlessTurnedOff() {
        assertTrue(settings(emptyMap()).certAutoUpdate)
        assertFalse(settings(mapOf("cert_auto_update" to false)).certAutoUpdate)
    }

    private fun assertOrder(imported: List<Entry>, vararg names: String) =
        assertEquals(names.toList(), CertificateStore.arrange(imported, bundled, generated).map { it.name })

    private fun settings(stored: Map<String, Any>): Settings {
        val prefs = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(SharedPreferences::class.java)) { _, method, args ->
            when {
                method.name == "contains" -> args[0] in stored
                method.name == "getAll" -> stored
                method.name.startsWith("get") -> stored[args[0]] ?: args[1]
                else -> null
            }
        } as SharedPreferences
        return Settings(object : ContextWrapper(null) {
            override fun getSharedPreferences(name: String?, mode: Int) = prefs
            override fun getApplicationContext() = this
        })
    }

    private fun entry(name: String, days: Int, downloaded: Boolean = false): Entry {
        val own = SelfSignedCertificate.generate(name)
        val until = Date(System.currentTimeMillis() + days * 24L * 60 * 60 * 1000)
        return Entry(name, PhoneIdentity(ExpiresAt(own.certificate, until), own.keyPair.private), downloaded = downloaded)
    }

    /** [real], valid until [until]: the generator only makes long-lasting ones. */
    private class ExpiresAt(private val real: X509Certificate, private val until: Date) : X509Certificate() {
        override fun getNotAfter() = until
        override fun getNotBefore(): Date = real.notBefore
        override fun getEncoded(): ByteArray = real.encoded
        override fun checkValidity() = Unit
        override fun checkValidity(date: Date?) = Unit
        override fun getVersion() = real.version
        override fun getSerialNumber() = real.serialNumber
        @Deprecated("Deprecated in Java") override fun getIssuerDN() = real.issuerX500Principal
        @Deprecated("Deprecated in Java") override fun getSubjectDN() = real.subjectX500Principal
        override fun getTBSCertificate(): ByteArray = real.tbsCertificate
        override fun getSignature(): ByteArray = real.signature
        override fun getSigAlgName(): String = real.sigAlgName
        override fun getSigAlgOID(): String = real.sigAlgOID
        override fun getSigAlgParams(): ByteArray? = real.sigAlgParams
        override fun getIssuerUniqueID(): BooleanArray? = real.issuerUniqueID
        override fun getSubjectUniqueID(): BooleanArray? = real.subjectUniqueID
        override fun getKeyUsage(): BooleanArray? = real.keyUsage
        override fun getBasicConstraints() = real.basicConstraints
        override fun verify(key: java.security.PublicKey?) = real.verify(key)
        override fun verify(key: java.security.PublicKey?, sigProvider: String?) = real.verify(key, sigProvider)
        override fun toString() = real.toString()
        override fun getPublicKey(): java.security.PublicKey = real.publicKey
        override fun hasUnsupportedCriticalExtension() = false
        override fun getCriticalExtensionOIDs(): Set<String>? = real.criticalExtensionOIDs
        override fun getNonCriticalExtensionOIDs(): Set<String>? = real.nonCriticalExtensionOIDs
        override fun getExtensionValue(oid: String?): ByteArray? = real.getExtensionValue(oid)
    }
}
