package com.example.a3dmodelviewer.data

import android.content.Context
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Represents one of the bundled .glb 3D models in assets/models/.
 */
data class BundledModelSpec(
    val id: String,
    val assetPath: String,
    val displayName: String,
)

data class LoadedGlbPayload(
    val buffer: ByteBuffer,
    val labels: List<GlbNodeLabel>,
)

/**
 * Discovers bundled .glb models in `assets/models/` and caches parsed payloads
 * in a bounded LruCache to avoid repeated disk I/O and memory spikes on low-RAM devices.
 */
class GlbModelCatalog(
    private val context: Context,
    maxCacheBytes: Int = DEFAULT_CACHE_BYTES,
) {
    private val appContext = context.applicationContext

    private val payloadCache = object : LruCache<String, LoadedGlbPayload>(maxCacheBytes) {
        override fun sizeOf(key: String, value: LoadedGlbPayload): Int {
            return value.buffer.capacity().coerceAtLeast(1)
        }
    }

    fun listAvailableModels(): List<BundledModelSpec> {
        val entries = try {
            appContext.assets.list(MODELS_DIR).orEmpty()
        } catch (_: IOException) {
            emptyArray()
        }

        return entries
            .filter { it.endsWith(".glb", ignoreCase = true) }
            .sortedBy { it.lowercase() }
            .map { fileName ->
                BundledModelSpec(
                    id = fileName,
                    assetPath = "$MODELS_DIR/$fileName",
                    displayName = formatDisplayName(fileName),
                )
            }
    }

    suspend fun loadPayload(spec: BundledModelSpec): LoadedGlbPayload = withContext(Dispatchers.IO) {
        payloadCache.get(spec.id)?.let { cached ->
            // Return a duplicate view so concurrent consumers have independent buffer positions.
            return@withContext LoadedGlbPayload(
                buffer = cached.buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN).apply { rewind() },
                labels = cached.labels,
            )
        }

        val bytes = appContext.assets.open(spec.assetPath).use { it.readBytes() }
        val directBuffer = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.LITTLE_ENDIAN)
        directBuffer.put(bytes)
        directBuffer.flip()

        val labels = GlbLabelParser.parseLabels(directBuffer)
        val payload = LoadedGlbPayload(buffer = directBuffer, labels = labels)
        payloadCache.put(spec.id, payload)

        LoadedGlbPayload(
            buffer = directBuffer.duplicate().order(ByteOrder.LITTLE_ENDIAN).apply { rewind() },
            labels = labels,
        )
    }

    fun clearCache() {
        payloadCache.evictAll()
    }

    companion object {
        const val MODELS_DIR = "models"
        private const val DEFAULT_CACHE_BYTES = 24 * 1024 * 1024 // 24 MB cap for low-RAM devices

        internal fun formatDisplayName(fileName: String): String {
            val base = fileName.substringBeforeLast('.', fileName)
            return base
                .replace('_', ' ')
                .replace('-', ' ')
                .trim()
                .split(Regex("\\s+"))
                .filter { it.isNotEmpty() }
                .joinToString(" ") { word ->
                    word.replaceFirstChar { ch ->
                        if (ch.isLowerCase()) ch.titlecase() else ch.toString()
                    }
                }
                .ifEmpty { fileName }
        }
    }
}
