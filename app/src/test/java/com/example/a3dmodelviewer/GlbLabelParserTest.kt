package com.example.a3dmodelviewer

import com.example.a3dmodelviewer.data.GlbLabelParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

class GlbLabelParserTest {

    @Test
    fun `parseLabels extracts only nodes with non-blank extras prop`() {
        val json = """
            {
              "asset": { "version": "2.0" },
              "nodes": [
                {
                  "name": "Piston",
                  "translation": [0.2, 1.4, 0.0],
                  "extras": { "prop": "Piston head" }
                },
                {
                  "name": "UnlabelledShaft",
                  "translation": [0.0, 0.0, 0.0]
                },
                {
                  "name": "BlankProp",
                  "extras": { "prop": "   " }
                },
                {
                  "translation": [1.0, 0.0, 0.0],
                  "extras": { "prop": "Unnamed Valve" }
                }
              ]
            }
        """.trimIndent()

        val glbBuffer = buildMinimalGlb(json)
        val labels = GlbLabelParser.parseLabels(glbBuffer)

        assertEquals(2, labels.size)
        assertEquals(0, labels[0].nodeIndex)
        assertEquals("Piston", labels[0].nodeName)
        assertEquals("Piston head", labels[0].labelText)

        assertEquals(3, labels[1].nodeIndex)
        assertNull(labels[1].nodeName)
        assertEquals("Unnamed Valve", labels[1].labelText)
    }

    @Test
    fun `parseLabels returns empty list for invalid magic bytes`() {
        val buffer = ByteBuffer.allocate(32).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putInt(0x12345678)
        buffer.putInt(2)
        buffer.putInt(32)
        buffer.flip()

        assertTrue(GlbLabelParser.parseLabels(buffer).isEmpty())
    }

    private fun buildMinimalGlb(json: String): ByteBuffer {
        val raw = json.toByteArray(StandardCharsets.UTF_8)
        val paddedLen = (raw.size + 3) and 3.inv()
        val totalLen = 12 + 8 + paddedLen

        val buf = ByteBuffer.allocate(totalLen).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(0x46546C67) // "glTF"
        buf.putInt(2)          // version 2
        buf.putInt(totalLen)   // total length
        buf.putInt(paddedLen)  // JSON chunk length
        buf.putInt(0x4E4F534A) // "JSON"
        buf.put(raw)
        repeat(paddedLen - raw.size) { buf.put(' '.code.toByte()) }
        buf.flip()
        return buf
    }
}
