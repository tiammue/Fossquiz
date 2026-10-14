package com.fossquiz.app.server

import java.net.Inet4Address
import java.net.NetworkInterface

object NetworkUtils {
    const val DEFAULT_PORT = 8765

    fun getLocalIpAddresses(): List<String> {
        val result = mutableListOf<String>()
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                for (addr in iface.inetAddresses) {
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        val host = addr.hostAddress ?: continue
                        if (!host.startsWith("127.")) {
                            result.add(host)
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // ignore network scan errors
        }
        // Prioritize common LAN subnets: 192.168.*, 10.*, 172.16-31.*
        return result.distinct().sortedWith(
            compareByDescending<String> { it.startsWith("192.168.") }
                .thenByDescending { it.startsWith("10.") }
                .thenByDescending { it.startsWith("172.") },
        )
    }

    fun formatServerUrls(port: Int, ips: List<String>): List<String> {
        return ips.map { ip -> "http://$ip:$port" }
    }
}
