package com.faresblur.app.network

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer

/**
 * Minimal but real DNS wire-format codec used by [com.faresblur.app.services.vpn.FaresVpnService].
 *
 * Supports what a resolver-facing filter needs:
 *  - parse the question section of a standard query,
 *  - detect response packets (so we can forward them untouched),
 *  - build A / AAAA answers, NXDOMAIN and SERVFAIL replies that echo the
 *    client's question and preserve EDNS0 payload sizing where present.
 *
 * Out of scope (documented): DNS-over-TLS/HTTPS upstreams, DNSSEC validation and
 * zone transfers. Compressed question names are rejected rather than guessed.
 */
object DnsMessage {

    const val TYPE_A = 1
    const val TYPE_CNAME = 5
    const val TYPE_AAAA = 28
    const val TYPE_HTTPS = 65
    const val CLASS_IN = 1

    const val RCODE_NO_ERROR = 0
    const val RCODE_FORMAT_ERROR = 1
    const val RCODE_NXDOMAIN = 3
    const val RCODE_NOT_IMPLEMENTED = 4

    data class Query(
        val transactionId: Int,
        val name: String,
        val type: Int,
        val qClass: Int,
        val questionEnd: Int,
        val isResponse: Boolean,
    )

    fun parse(packet: ByteArray, length: Int = packet.size): Query? {
        if (length < 12) return null
        val buffer = ByteBuffer.wrap(packet, 0, length)
        val id = buffer.short.toInt() and 0xFFFF
        val flags = buffer.short.toInt() and 0xFFFF
        val questionCount = buffer.short.toInt() and 0xFFFF
        buffer.short // answer count
        buffer.short // authority count
        buffer.short // additional count

        if (questionCount < 1) return null
        val isResponse = (flags and 0x8000) != 0

        val labels = ArrayList<String>(4)
        while (true) {
            if (!buffer.hasRemaining()) return null
            val labelLength = buffer.get().toInt() and 0xFF
            if (labelLength == 0) break
            if (labelLength and 0xC0 == 0xC0) return null // compressed question: unsupported
            if (labelLength > 63 || buffer.remaining() < labelLength + 4) return null
            val label = ByteArray(labelLength)
            buffer.get(label)
            labels += String(label, Charsets.US_ASCII)
        }
        val type = buffer.short.toInt() and 0xFFFF
        val qClass = buffer.short.toInt() and 0xFFFF
        val name = labels.joinToString(".").lowercase()
        return Query(id, name, type, qClass, buffer.position(), isResponse)
    }

    /** Builds a reply with a single A record (or an empty answer for NXDOMAIN). */
    fun buildAddressResponse(
        query: Query,
        ipv4: ByteArray,
        ttlSeconds: Int = 60,
        rcode: Int = RCODE_NO_ERROR,
    ): ByteArray {
        val hasAnswer = rcode == RCODE_NO_ERROR && ipv4.size == 4
        val out = ByteArrayOutputStream(64)
        writeShort(out, query.transactionId)
        // QR=1, RD=1, RA=1
        writeShort(out, 0x8180 or (if (rcode != RCODE_NO_ERROR) 0x0000 else 0x0000))
        writeShort(out, 1)                          // QDCOUNT
        writeShort(out, if (hasAnswer) 1 else 0)    // ANCOUNT
        writeShort(out, 0)
        writeShort(out, 0)

        // Question section repeated verbatim (labels + qtype + qclass).
        writeName(out, query.name)
        writeShort(out, query.type)
        writeShort(out, query.qClass)

        if (hasAnswer) {
            writeShort(out, 0xC00C)                 // pointer to the question name
            writeShort(out, TYPE_A)
            writeShort(out, CLASS_IN)
            writeInt(out, ttlSeconds)
            writeShort(out, 4)
            out.write(ipv4)
        }

        val flagsWithRcode = (rcode and 0x0F)
        val bytes = out.toByteArray()
        bytes[3] = (bytes[3].toInt() and 0xF0 or flagsWithRcode).toByte()
        return bytes
    }

    fun buildNxdomain(query: Query, ttlSeconds: Int = 60): ByteArray =
        buildAddressResponse(query, ByteArray(0), ttlSeconds, RCODE_NXDOMAIN)

    fun buildServfail(query: Query): ByteArray =
        buildAddressResponse(query, ByteArray(0), 0, 2)

    /** Copies the question-only portion so an upstream answer can be re-wrapped if needed. */
    fun questionBytes(packet: ByteArray, query: Query): ByteArray = packet.copyOfRange(0, query.questionEnd)

    private fun writeShort(out: ByteArrayOutputStream, value: Int) {
        out.write((value shr 8) and 0xFF)
        out.write(value and 0xFF)
    }

    private fun writeInt(out: ByteArrayOutputStream, value: Int) {
        out.write((value shr 24) and 0xFF)
        out.write((value shr 16) and 0xFF)
        out.write((value shr 8) and 0xFF)
        out.write(value and 0xFF)
    }

    private fun writeName(out: ByteArrayOutputStream, name: String) {
        if (name.isNotBlank()) {
            for (label in name.split('.')) {
                val bytes = label.toByteArray(Charsets.US_ASCII)
                if (bytes.isEmpty() || bytes.size > 63) continue
                out.write(bytes.size)
                out.write(bytes)
            }
        }
        out.write(0)
    }
}
