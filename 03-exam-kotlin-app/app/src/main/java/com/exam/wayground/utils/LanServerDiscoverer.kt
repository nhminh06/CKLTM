package com.exam.wayground.utils

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InterfaceAddress
import java.net.NetworkInterface
import java.nio.charset.StandardCharsets

object LanServerDiscoverer {

    private const val DISCOVERY_PORT = 8888
    private const val DISCOVER_REQUEST = "DISCOVER_WAYGROUND_GATEWAY"
    private const val DISCOVER_RESPONSE_PREFIX = "WAYGROUND_GATEWAY|"

    /**
     * Broadcasts a UDP probe on the local Wi-Fi/LAN to automatically locate
     * the Spring Boot Gateway URL without requiring manual IP entry.
     */
    fun discoverGatewayUrl(timeoutMs: Int = 2200): String? {
        var socket: DatagramSocket? = null
        return try {
            socket = DatagramSocket().apply {
                broadcast = true
                soTimeout = timeoutMs
            }

            val probeBytes = DISCOVER_REQUEST.toByteArray(StandardCharsets.UTF_8)

            // 1. Global broadcast
            trySend(socket, probeBytes, InetAddress.getByName("255.255.255.255"))

            // 2. Interface-specific subnet broadcasts (more reliable on some Android/router pairs)
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces != null && interfaces.hasMoreElements()) {
                val nif = interfaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                for (ifAddr: InterfaceAddress in nif.interfaceAddresses) {
                    val broadcastAddr = ifAddr.broadcast ?: continue
                    trySend(socket, probeBytes, broadcastAddr)
                }
            }

            val recvBuf = ByteArray(512)
            val recvPacket = DatagramPacket(recvBuf, recvBuf.size)
            socket.receive(recvPacket)

            val reply = String(recvPacket.data, 0, recvPacket.length, StandardCharsets.UTF_8).trim()
            if (reply.startsWith(DISCOVER_RESPONSE_PREFIX)) {
                reply.removePrefix(DISCOVER_RESPONSE_PREFIX).trim()
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            try {
                socket?.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun trySend(socket: DatagramSocket, data: ByteArray, address: InetAddress) {
        try {
            socket.send(DatagramPacket(data, data.size, address, DISCOVERY_PORT))
        } catch (_: Exception) {
        }
    }
}
