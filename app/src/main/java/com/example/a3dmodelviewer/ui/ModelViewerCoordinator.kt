package com.example.a3dmodelviewer.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.a3dmodelviewer.data.BundledModelSpec
import com.example.a3dmodelviewer.data.GlbModelCatalog
import com.example.a3dmodelviewer.render.FilamentHost
import com.example.a3dmodelviewer.render.ModelViewportController
import com.example.a3dmodelviewer.render.ProjectedPartLabel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Observable UI state for a single active 3D model container on the canvas.
 */
@Stable
class ModelContainerState(
    val instanceId: String,
    val spec: BundledModelSpec,
    initialX: Float,
    initialY: Float,
    initialWidthPx: Float,
    initialHeightPx: Float,
) {
    var offsetX by mutableFloatStateOf(initialX)
    var offsetY by mutableFloatStateOf(initialY)
    var widthPx by mutableFloatStateOf(initialWidthPx)
    var heightPx by mutableFloatStateOf(initialHeightPx)

    var isInteractionMode by mutableStateOf(false)
    var showLabels by mutableStateOf(false)
    var isLoading by mutableStateOf(true)
    var loadError by mutableStateOf<String?>(null)
    var projectedLabels by mutableStateOf<List<ProjectedPartLabel>>(emptyList())
}

/**
 * Coordinates bundled model discovery, async GLB loading, Z-ordering,
 * and lifecycle of [ModelViewportController] instances on the shared [FilamentHost].
 */
@Stable
class ModelViewerCoordinator(
    private val catalog: GlbModelCatalog,
    private val filamentHost: FilamentHost,
    private val scope: CoroutineScope,
) {
    val availableModels: List<BundledModelSpec> = catalog.listAvailableModels()
    val containers = mutableStateListOf<ModelContainerState>()
    private val controllers = HashMap<String, ModelViewportController>()

    var isPickerOpen by mutableStateOf(false)
    var canvasWidthPx by mutableFloatStateOf(0f)
    var canvasHeightPx by mutableFloatStateOf(0f)
    val isLowEndDevice: Boolean get() = filamentHost.isLowEndDevice

    private var spawnIndex = 0

    fun addModel(
        spec: BundledModelSpec,
        defaultWidthPx: Float,
        defaultHeightPx: Float,
    ) {
        val instanceId = UUID.randomUUID().toString()
        val maxW = (canvasWidthPx - defaultWidthPx).coerceAtLeast(0f)
        val maxH = (canvasHeightPx - defaultHeightPx).coerceAtLeast(0f)

        // Stagger newly spawned containers so multiple models remain easy to grab.
        val stepOffset = (spawnIndex % 5) * 44f
        spawnIndex++
        val startX = (36f + stepOffset).coerceIn(0f, maxW)
        val startY = (120f + stepOffset).coerceIn(0f, maxH)

        val state = ModelContainerState(
            instanceId = instanceId,
            spec = spec,
            initialX = startX,
            initialY = startY,
            initialWidthPx = defaultWidthPx,
            initialHeightPx = defaultHeightPx,
        )

        val controller = ModelViewportController(
            instanceId = instanceId,
            host = filamentHost,
            onLabelsUpdated = { labels -> state.projectedLabels = labels },
        )

        controllers[instanceId] = controller
        containers.add(state)
        isPickerOpen = false

        scope.launch {
            try {
                val payload = catalog.loadPayload(spec)
                // Guard in case the user closed the container before async load completed.
                if (controllers[instanceId] !== controller) return@launch
                val ok = controller.loadModel(payload)
                state.isLoading = false
                if (!ok) {
                    state.loadError = "Failed to parse 3D model"
                }
            } catch (t: Throwable) {
                state.isLoading = false
                state.loadError = t.localizedMessage ?: "Failed to load model"
            }
        }
    }

    fun controllerFor(instanceId: String): ModelViewportController? = controllers[instanceId]

    fun bringToFront(instanceId: String) {
        val idx = containers.indexOfFirst { it.instanceId == instanceId }
        if (idx >= 0 && idx != containers.lastIndex) {
            val item = containers.removeAt(idx)
            containers.add(item)
        }
    }

    fun toggleInteractionMode(instanceId: String) {
        val item = containers.firstOrNull { it.instanceId == instanceId } ?: return
        item.isInteractionMode = !item.isInteractionMode
        bringToFront(instanceId)
    }

    fun toggleLabels(instanceId: String) {
        val item = containers.firstOrNull { it.instanceId == instanceId } ?: return
        val next = !item.showLabels
        item.showLabels = next
        controllers[instanceId]?.setLabelsVisible(next)
        bringToFront(instanceId)
    }

    fun closeModel(instanceId: String) {
        containers.removeAll { it.instanceId == instanceId }
        controllers.remove(instanceId)?.destroy()
    }

    fun disposeAll() {
        containers.clear()
        val snapshot = controllers.values.toList()
        controllers.clear()
        for (controller in snapshot) {
            controller.destroy()
        }
        catalog.clearCache()
    }
}
