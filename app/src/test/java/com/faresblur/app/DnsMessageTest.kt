package com.faresblur.app

import com.faresblur.app.network.DnsMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DnsMessageTest {

    /** Builds a minimal standard query for the given host. */
    private fun query(host: String, type: Int = DnsMessage.TYPE_A, id: Int = 0x1234): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        fun short(value: Int) {
            out.write((value shr 8) and 0xFF)
            out.write(value and 0xFF)
        }
        short(id); short(0x0100); short(1); short(0); short(0); short(0)
        host.split('.').forEach { label ->
            out.write(label.length)
            out.write(label.toByteArray())
        }
        out.write(0)
        short(type); short(DnsMessage.CLASS_IN)
        return out.toByteArray()
    }

    @Test
    fun `parses question name and type`() {
        val parsed = DnsMessage.parse(query("www.example.com"))
        assertNotNull(parsed)
        assertEquals("www.example.com", parsed!!.name)
        assertEquals(DnsMessage.TYPE_A, parsed.type)
        assertEquals(0x1234, parsed.transactionId)
        assertEquals(false, parsed.isResponse)
    }

    @Test
    fun `rejects truncated packets`() {
        assertNull(DnsMessage.parse(ByteArray(4)))
    }

    @Test
    fun `rejects compressed question names instead of guessing`() {
        val packet = query("example.com")
        // Corrupt the first label length into a compression pointer.
        packet[12] = 0xC0.toByte()
        assertNull(DnsMessage.parse(packet))
    }

    @Test
    fun `builds a zero address answer`() {
        val parsed = DnsMessage.parse(query("blocked.example"))!!
        val response = DnsMessage.buildAddressResponse(parsed, byteArrayOf(0, 0, 0, 0))
        val answer = DnsMessage.parse(response)
        assertNotNull(answer)
        assertTrue(answer!!.isResponse)
        // QR bit set
        assertTrue((response[2].toInt() and 0x80) != 0)
        // ANCOUNT == 1
        assertEquals(1, ((response[6].toInt() and 0xFF) shl 8) or (response[7].toInt() and 0xFF))
        // last four bytes are the address
        assertEquals(listOf<Byte>(0, 0, 0, 0), response.takeLast(4))
    }

    @Test
    fun `nxdomain response carries rcode 3 and no answers`() {
        val parsed = DnsMessage.parse(query("blocked.example"))!!
        val response = DnsMessage.buildNxdomain(parsed)
        assertEquals(3, response[3].toInt() and 0x0F)
        assertEquals(0, ((response[6].toInt() and 0xFF) shl 8) or (response[7].toInt() and 0xFF))
    }

    @Test
    fun `servfail response carries rcode 2`() {
        val parsed = DnsMessage.parse(query("x.example"))!!
        val response = DnsMessage.buildServfail(parsed)
        assertEquals(2, response[3].toInt() and 0x0F)
    }
}
