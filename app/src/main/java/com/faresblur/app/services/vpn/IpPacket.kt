package com.faresblur.app.services.vpn

import java.nio.ByteBuffer

/**
 * Minimal IPv4/UDP codec for the DNS-only tunnel.
 *
 * Only what the filter needs: read IPv4 + UDP headers, then synthesise a reply
 * with swapped endpoints. Checksums: the IPv4 header checksum is computed
 * properly (required), the UDP checksum is set to 0 which is legal for IPv4 and
 * accepted by every Android resolver/client.
 */
object IpPacket {

    data class UdpDatagram(
        val sourceAddress: ByteArray,
        val destinationAddress: ByteArray,
        val sourcePort: Int,
        val destinationPort: Int,
        val payload: ByteArray,
        val originalPacket: ByteArray,
    ) {
        override fun equals(other: Any?): Boolean = this === other
        override fun hashCode(): Int = System.identityHashCode(this)
    }

    /** Returns the UDP datagram, or null for anything we do not handle. */
    fun parseUdp(packet: ByteArray, length: Int): UdpDatagram? {
        if (length < 28) return null
        val version = (packet[0].toInt() and 0xF0) shr 4
        if (version != 4) return null
        val headerLength = (packet[0].toInt() and 0x0F) * 4
        if (headerLength < 20 || length < headerLength + 8) return null
        val protocol = packet[9].toInt() and 0xFF
        if (protocol != 17) return null

        val sourceAddress = packet.copyOfRange(12, 16)
        val destinationAddress = packet.copyOfRange(16, 20)

        val udpOffset = headerLength
        val sourcePort = ((packet[udpOffset].toInt() and 0xFF) shl 8) or (packet[udpOffset + 1].toInt() and 0xFF)
        val destinationPort = ((packet[udpOffset + 2].toInt() and 0xFF) shl 8) or (packet[udpOffset + 3].toInt() and 0xFF)
        val udpLength = ((packet[udpOffset + 4].toInt() and 0xFF) shl 8) or (packet[udpOffset + 5].toInt() and 0xFF)
        val payloadLength = udpLength - 8
        if (payloadLength <= 0) return null
        if (udpOffset + 8 + payloadLength > length) return null

        val payload = packet.copyOfRange(udpOffset + 8, udpOffset + 8 + payloadLength)
        return UdpDatagram(
            sourceAddress = sourceAddress,
            destinationAddress = destinationAddress,
            sourcePort = sourcePort,
            destinationPort = destinationPort,
            payload = payload,
            originalPacket = packet.copyOfRange(0, length),
        )
    }

    /** Builds the reply datagram: endpoints swapped, same payload contract. */
    fun buildUdpReply(request: UdpDatagram, payload: ByteArray): ByteArray {
        val totalLength = 20 + 8 + payload.size
        val buffer = ByteBuffer.allocate(totalLength)

        // IPv4 header
        buffer.put(0x45)                       // version 4, IHL 5
        buffer.put(0x00)                       // DSCP/ECN
        buffer.putShort(totalLength.toShort())
        buffer.putShort(0)                     // identification (filled below)
        buffer.putShort(0x4000)                // flags: don't fragment
        buffer.put(64)                         // TTL
        buffer.put(17)                         // UDP
        buffer.putShort(0)                     // checksum placeholder
        buffer.put(request.destinationAddress) // source = original destination
        buffer.put(request.sourceAddress)      // destination = original source

        // UDP header
        buffer.putShort(request.destinationPort.toShort())
        buffer.putShort(request.sourcePort.toShort())
        buffer.putShort((8 + payload.size).toShort())
        buffer.putShort(0)                     // checksum 0 (legal for IPv4)
        buffer.put(payload)

        val bytes = buffer.array()
        val checksum = checksum(bytes, 0, 20)
        bytes[10] = ((checksum shr 8) and 0xFF).toByte()
        bytes[11] = (checksum and 0xFF).toByte()
        return bytes
    }

    private fun checksum(data: ByteArray, offset: Int, length: Int): Int {
        var sum = 0
        var index = offset
        var remaining = length
        while (remaining > 1) {
            sum += ((data[index].toInt() and 0xFF) shl 8) or (data[index + 1].toInt() and 0xFF)
            index += 2
            remaining -= 2
        }
        if (remaining == 1) sum += (data[index].toInt() and 0xFF) shl 8
        while (sum shr 16 != 0) sum = (sum and 0xFFFF) + (sum shr 16)
        return sum.inv() and 0xFFFF
    }

    fun ipv4Of(address: String): ByteArray? = runCatching {
        val parts = address.split('.')
        if (parts.size != 4) return@runCatching null
        ByteArray(4) { index -> parts[index].toInt().toByte() }
    }.getOrNull()

    val ZERO_ADDRESS = byteArrayOf(0, 0, 0, 0)
}
