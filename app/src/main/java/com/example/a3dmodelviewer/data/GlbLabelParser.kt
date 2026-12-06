package com.example.a3dmodelviewer.data

import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

/**
 * Metadata for a labelled glTF node extracted from the GLB JSON chunk.
 */
data class GlbNodeLabel(
    val nodeIndex: Int,
    val nodeName: String?,
    val labelText: String,
)

/**
 * Parses the JSON chunk of a glTF 2.0 binary (.glb) buffer and extracts
 * node labels defined under `nodes[i].extras.prop`.
 */
object GlbLabelParser {

    private const val GLB_MAGIC = 0x46546C67 // "glTF" in little-endian
    private const val GLB_VERSION_2 = 2
    private const val CHUNK_TYPE_JSON = 0x4E4F534A // "JSON" in little-endian
    private const val HEADER_SIZE_BYTES = 12
    private const val CHUNK_HEADER_SIZE_BYTES = 8

    fun parseLabels(buffer: ByteBuffer): List<GlbNodeLabel> {
        val slice = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        slice.rewind()

        if (slice.remaining() < HEADER_SIZE_BYTES + CHUNK_HEADER_SIZE_BYTES) {
            return emptyList()
        }

        val magic = slice.int
        val version = slice.int
        val totalLength = slice.int
        if (magic != GLB_MAGIC || version != GLB_VERSION_2 || totalLength <= HEADER_SIZE_BYTES) {
            return emptyList()
        }

        val chunkLength = slice.int
        val chunkType = slice.int
        if (chunkType != CHUNK_TYPE_JSON || chunkLength <= 0 || chunkLength > slice.remaining()) {
            return emptyList()
        }

        val jsonBytes = ByteArray(chunkLength)
        slice.get(jsonBytes)
        val jsonText = String(jsonBytes, StandardCharsets.UTF_8).trimEnd('\u0000', ' ')

        return parseLabelsFromJson(jsonText)
    }

    internal fun parseLabelsFromJson(jsonText: String): List<GlbNodeLabel> {
        val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return emptyList()
        val nodes = root.optJSONArray("nodes") ?: return emptyList()

        val result = ArrayList<GlbNodeLabel>()
        for (i in 0 until nodes.length()) {
            val node = nodes.optJSONObject(i) ?: continue
            val extras = node.optJSONObject("extras") ?: continue
            if (!extras.has("prop") || extras.isNull("prop")) continue

            val propValue = extras.optString("prop", "").trim()
            if (propValue.isEmpty()) continue

            val nodeName = if (node.has("name") && !node.isNull("name")) {
                node.optString("name", "").takeIf { it.isNotBlank() }
            } else {
                null
            }

            result.add(
                GlbNodeLabel(
                    nodeIndex = i,
                    nodeName = nodeName,
                    labelText = propValue,
                )
            )
        }
        return result
    }
}
