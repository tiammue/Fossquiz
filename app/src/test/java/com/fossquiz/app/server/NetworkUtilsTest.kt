package com.fossquiz.app.server

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkUtilsTest {

    @Test
    fun formatsServerUrlsCorrectly() {
        val ips = listOf("192.168.1.50", "10.0.0.12")
        val urls = NetworkUtils.formatServerUrls(8765, ips)
        assertEquals(listOf("http://192.168.1.50:8765", "http://10.0.0.12:8765"), urls)
    }

    @Test
    fun defaultPortIs8765() {
        assertEquals(8765, NetworkUtils.DEFAULT_PORT)
    }

    @Test
    fun getLocalIpAddressesReturnsListWithoutLoopback() {
        val ips = NetworkUtils.getLocalIpAddresses()
        assertNotNull(ips)
        for (ip in ips) {
            assertTrue("Should not contain loopback address 127.*", !ip.startsWith("127."))
        }
    }
}
