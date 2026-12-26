// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.aap

import aap_protobuf.service.control.message.ServiceDiscoveryResponseOuterClass.ServiceDiscoveryResponse
import net.prototux.aare.aap.cert.SelfSignedCertificate
import net.prototux.aare.aap.sim.HeadUnitSimulator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** A head unit that opens the link and says nothing, for a while or for good. */
class VersionTimeoutTest {
    private val closed = CountDownLatch(1)
    @Volatile private var reason: String? = null

    private fun link(): Pair<Socket, Socket> = ServerSocket(0).use { s -> Socket("127.0.0.1", s.localPort) to s.accept() }

    private fun phone(socket: Socket, timeoutMs: Long): AapSession {
        val id = SelfSignedCertificate.generate("phone")
        return AapSession(
            SocketTransport(socket), PhoneIdentity(id.certificate, id.keyPair.private),
            PhoneDescription(deviceName = "Test phone", label = "AARE"),
            callbacks = object : AapSession.Callbacks {
                override fun onServiceDiscovery(session: AapSession, response: ServiceDiscoveryResponse) = emptyList<ServiceChannel>()
                override fun onClosed(session: AapSession, reason: String, error: Throwable?) { this@VersionTimeoutTest.reason = reason; closed.countDown() }
            },
            options = SessionOptions(versionTimeoutMs = timeoutMs),
        )
    }

    @Test
    fun aSilentHeadUnitIsGivenUpAfterTheTimeAskedFor() {
        val (car, phoneSide) = link()
        car.use {
            phone(phoneSide, timeoutMs = 300).start()
            assertTrue(closed.await(5, TimeUnit.SECONDS))
            assertEquals("no version request from head unit", reason)
        }
    }

    /** The driver answers the car's question late: the session is still there to go on. */
    @Test
    fun aHeadUnitThatTalksLateIsStillAnswered() {
        val (car, phoneSide) = link()
        val phone = phone(phoneSide, timeoutMs = 10_000)
        val hu = HeadUnitSimulator(SocketTransport(car), protocolMinor = 7, protocolMajor = 1)
        try {
            phone.start()
            assertFalse(closed.await(700, TimeUnit.MILLISECONDS))
            hu.start()
            assertTrue(hu.versionAnswered.await(10, TimeUnit.SECONDS))
        } finally {
            phone.stop()
            hu.stop()
        }
    }
}
