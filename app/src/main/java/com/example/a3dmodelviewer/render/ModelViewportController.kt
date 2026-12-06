package com.example.a3dmodelviewer.render

import android.view.Surface
import android.view.TextureView
import com.example.a3dmodelviewer.data.GlbNodeLabel
import com.example.a3dmodelviewer.data.LoadedGlbPayload
import com.google.android.filament.Camera
import com.google.android.filament.LightManager
import com.google.android.filament.Scene
import com.google.android.filament.SwapChain
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.FilamentAsset
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.sqrt

data class ProjectedPartLabel(
    val text: String,
    val anchorX: Float,
    val anchorY: Float,
)

private data class BoundLabelEntity(
    val entity: Int,
    val text: String,
)

/**
 * Manages the Filament [Scene], [View], [Camera], [SwapChain], and orbit state
 * for one model container, backed by a [TextureView] and a shared [FilamentHost].
 */
class ModelViewportController(
    val instanceId: String,
    private val host: FilamentHost,
    private val onLabelsUpdated: (List<ProjectedPartLabel>) -> Unit,
) {
    private val engine = host.engine
    private val scene: Scene = engine.createScene()
    private val view: View = engine.createView()
    private val cameraEntity: Int = engine.entityManager.create()
    private val camera: Camera = engine.createCamera(cameraEntity)
    private val lightEntity: Int = engine.entityManager.create()
    private val wrapperEntity: Int = engine.entityManager.create()

    private val uiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
    private var swapChain: SwapChain? = null
    private var attachedTextureView: TextureView? = null
    private var asset: FilamentAsset? = null
    private var boundLabels: List<BoundLabelEntity> = emptyList()

    private var viewportWidth = 0
    private var viewportHeight = 0

    // Orbit camera state around normalized origin (0, 0, 0)
    private var yawRad = 0.55f
    private var pitchRad = 0.35f
    private var distance = DEFAULT_CAMERA_DISTANCE

    // Pre-allocated scratch buffers to keep the frame loop allocation-free.
    private val eyePos = FloatArray(3)
    private val viewMatrix = DoubleArray(16)
    private val projectionMatrix = DoubleArray(16)
    private val worldTransform = FloatArray(16)
    private val projectedXY = FloatArray(2)

    private var labelsVisible = false
    private var pendingRenderFrames = 0
    private var isDestroyed = false

    init {
        scene.indirectLight = host.sharedIndirectLight

        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1.0f, 0.98f, 0.95f)
            .intensity(95_000.0f)
            .direction(-0.4f, -0.8f, -0.5f)
            .castShadows(false)
            .build(engine, lightEntity)
        scene.addEntity(lightEntity)

        engine.transformManager.create(wrapperEntity)

        configureViewForPerformance()
        view.scene = scene
        view.camera = camera
        updateCameraPose()

        uiHelper.isOpaque = false
        uiHelper.renderCallback = object : UiHelper.RendererCallback {
            override fun onNativeWindowChanged(surface: Surface) {
                swapChain?.let { engine.destroySwapChain(it) }
                swapChain = engine.createSwapChain(surface, uiHelper.swapChainFlags)
                requestRenderFrames(2)
            }

            override fun onDetachedFromSurface() {
                swapChain?.let {
                    engine.destroySwapChain(it)
                    swapChain = null
                }
                engine.flushAndWait()
            }

            override fun onResized(width: Int, height: Int) {
                if (width <= 0 || height <= 0) return
                viewportWidth = width
                viewportHeight = height
                view.viewport = Viewport(0, 0, width, height)
                updateCameraProjection(width, height)
                requestRenderFrames(2)
            }
        }

        host.registerViewport(instanceId, this)
    }

    private fun configureViewForPerformance() {
        val isLowEnd = host.isLowEndDevice
        view.blendMode = View.BlendMode.TRANSLUCENT
        view.isShadowingEnabled = false
        view.isScreenSpaceRefractionEnabled = false
        view.dithering = View.Dithering.NONE
        view.antiAliasing = if (isLowEnd) View.AntiAliasing.NONE else View.AntiAliasing.FXAA
        view.ambientOcclusionOptions = View.AmbientOcclusionOptions().apply { enabled = false }
        view.bloomOptions = View.BloomOptions().apply { enabled = false }
        view.multiSampleAntiAliasingOptions = View.MultiSampleAntiAliasingOptions().apply {
            enabled = false
            sampleCount = 1
        }
        view.renderQuality = View.RenderQuality().apply {
            hdrColorBuffer = if (isLowEnd) View.QualityLevel.LOW else View.QualityLevel.MEDIUM
        }
        view.dynamicResolutionOptions = View.DynamicResolutionOptions().apply {
            enabled = true
            minScale = if (isLowEnd) 0.55f else 0.75f
            maxScale = if (isLowEnd) 0.85f else 1.0f
            quality = View.QualityLevel.LOW
        }
    }

    fun attachTextureView(textureView: TextureView) {
        if (isDestroyed || attachedTextureView === textureView) return
        attachedTextureView = textureView
        textureView.isOpaque = false
        uiHelper.attachTo(textureView)
    }

    fun loadModel(payload: LoadedGlbPayload): Boolean {
        if (isDestroyed) return false

        clearCurrentAsset()

        val createdAsset = host.assetLoader.createAsset(payload.buffer) ?: return false
        host.resourceLoader.loadResources(createdAsset)
        createdAsset.releaseSourceData()

        asset = createdAsset
        normalizeAndAttachAsset(createdAsset)
        boundLabels = resolveLabelEntities(createdAsset, payload.labels)
        scene.addEntities(createdAsset.entities)

        requestRenderFrames(3)
        return true
    }

    fun setLabelsVisible(visible: Boolean) {
        if (isDestroyed || labelsVisible == visible) return
        labelsVisible = visible
        if (!visible) {
            onLabelsUpdated(emptyList())
        } else {
            projectAndEmitLabels()
            requestRenderFrames(1)
        }
    }

    fun rotateBy(deltaX: Float, deltaY: Float) {
        if (isDestroyed) return
        yawRad -= deltaX * ORBIT_SENSITIVITY
        pitchRad = (pitchRad + deltaY * ORBIT_SENSITIVITY).coerceIn(-1.42f, 1.42f)
        updateCameraPose()
        requestRenderFrames(2)
    }

    fun zoomBy(zoomFactor: Float) {
        if (isDestroyed || zoomFactor <= 0f) return
        distance = (distance / zoomFactor).coerceIn(MIN_CAMERA_DISTANCE, MAX_CAMERA_DISTANCE)
        updateCameraPose()
        requestRenderFrames(2)
    }

    fun requestRenderFrames(count: Int) {
        if (isDestroyed) return
        if (count > pendingRenderFrames) {
            pendingRenderFrames = count
        }
        host.requestFrame()
    }

    fun hasPendingWork(): Boolean {
        return !isDestroyed && pendingRenderFrames > 0
    }

    fun renderIfNeeded(frameTimeNanos: Long): Boolean {
        if (isDestroyed) return false
        val chain = swapChain ?: return false
        if (!uiHelper.isReadyToRender || viewportWidth <= 0 || viewportHeight <= 0) return false
        if (pendingRenderFrames <= 0) return false

        pendingRenderFrames--

        if (host.renderer.beginFrame(chain, frameTimeNanos)) {
            host.renderer.render(view)
            host.renderer.endFrame()
            if (labelsVisible) {
                projectAndEmitLabels()
            }
            return true
        }
        return false
    }

    private fun updateCameraPose() {
        CameraMath.computeOrbitEye(
            targetX = 0f,
            targetY = 0f,
            targetZ = 0f,
            yawRad = yawRad,
            pitchRad = pitchRad,
            distance = distance,
            outEye = eyePos,
        )
        camera.lookAt(
            eyePos[0].toDouble(),
            eyePos[1].toDouble(),
            eyePos[2].toDouble(),
            0.0,
            0.0,
            0.0,
            0.0,
            1.0,
            0.0,
        )
    }

    private fun updateCameraProjection(width: Int, height: Int) {
        val aspect = width.toDouble() / height.toDouble()
        // Switching FOV axis with aspect ratio guarantees the model scales proportionally
        // to fit inside both wide and tall resized containers without clipping.
        val fovAxis = if (aspect >= 1.0) Camera.Fov.VERTICAL else Camera.Fov.HORIZONTAL
        camera.setProjection(40.0, aspect, 0.05, 50.0, fovAxis)
    }

    private fun normalizeAndAttachAsset(loadedAsset: FilamentAsset) {
        val box = loadedAsset.getBoundingBox()
        val center = box.center
        val half = box.halfExtent
        val radius = sqrt(half[0] * half[0] + half[1] * half[1] + half[2] * half[2])
        val maxHalf = max(radius, 1e-4f)
        val scale = 1.05f / maxHalf

        val tm = engine.transformManager
        val wrapperInst = tm.getInstance(wrapperEntity)
        val rootInst = tm.getInstance(loadedAsset.root)
        if (wrapperInst != 0 && rootInst != 0) {
            tm.setParent(rootInst, wrapperInst)
            val matrix = floatArrayOf(
                scale, 0f, 0f, 0f,
                0f, scale, 0f, 0f,
                0f, 0f, scale, 0f,
                -center[0] * scale, -center[1] * scale, -center[2] * scale, 1f,
            )
            tm.setTransform(wrapperInst, matrix)
        }
    }

    private fun resolveLabelEntities(
        loadedAsset: FilamentAsset,
        parsedLabels: List<GlbNodeLabel>,
    ): List<BoundLabelEntity> {
        val resolved = ArrayList<BoundLabelEntity>()

        // Prefer per-entity glTF extras exposed directly by gltfio (works even for unnamed nodes).
        for (entity in loadedAsset.entities) {
            val extrasJson = loadedAsset.getExtras(entity) ?: continue
            val prop = runCatching {
                JSONObject(extrasJson).optString("prop", "").trim()
            }.getOrDefault("")
            if (prop.isNotEmpty()) {
                resolved.add(BoundLabelEntity(entity = entity, text = prop))
            }
        }

        if (resolved.isNotEmpty()) return resolved

        // Fallback to GLB JSON chunk node names if extras were not attached to entities.
        for (label in parsedLabels) {
            val name = label.nodeName ?: continue
            val entity = loadedAsset.getFirstEntityByName(name)
            if (entity != 0) {
                resolved.add(BoundLabelEntity(entity = entity, text = label.labelText))
            }
        }
        return resolved
    }

    private fun projectAndEmitLabels() {
        if (!labelsVisible || viewportWidth <= 0 || viewportHeight <= 0) {
            return
        }
        if (boundLabels.isEmpty()) {
            onLabelsUpdated(emptyList())
            return
        }

        camera.getViewMatrix(viewMatrix)
        camera.getProjectionMatrix(projectionMatrix)
        val tm = engine.transformManager

        val projected = ArrayList<ProjectedPartLabel>(boundLabels.size)
        for (item in boundLabels) {
            val inst = tm.getInstance(item.entity)
            if (inst == 0) continue

            tm.getWorldTransform(inst, worldTransform)
            val visible = CameraMath.projectWorldToScreen(
                worldX = worldTransform[12].toDouble(),
                worldY = worldTransform[13].toDouble(),
                worldZ = worldTransform[14].toDouble(),
                viewMatrix = viewMatrix,
                projectionMatrix = projectionMatrix,
                viewportWidth = viewportWidth,
                viewportHeight = viewportHeight,
                outScreenXY = projectedXY,
            )
            if (visible) {
                projected.add(
                    ProjectedPartLabel(
                        text = item.text,
                        anchorX = projectedXY[0],
                        anchorY = projectedXY[1],
                    )
                )
            }
        }
        onLabelsUpdated(projected)
    }

    private fun clearCurrentAsset() {
        asset?.let { current ->
            val tm = engine.transformManager
            val rootInst = tm.getInstance(current.root)
            if (rootInst != 0) {
                tm.setParent(rootInst, 0)
            }
            scene.removeEntities(current.entities)
            host.assetLoader.destroyAsset(current)
        }
        asset = null
        boundLabels = emptyList()
    }

    fun destroy() {
        if (isDestroyed) return
        isDestroyed = true

        host.unregisterViewport(instanceId)
        uiHelper.detach()
        attachedTextureView = null

        clearCurrentAsset()

        scene.remove(lightEntity)
        engine.destroyEntity(lightEntity)
        engine.entityManager.destroy(lightEntity)

        engine.destroyEntity(wrapperEntity)
        engine.entityManager.destroy(wrapperEntity)

        engine.destroyCameraComponent(cameraEntity)
        engine.destroyEntity(cameraEntity)
        engine.entityManager.destroy(cameraEntity)

        engine.destroyView(view)
        engine.destroyScene(scene)
        onLabelsUpdated(emptyList())
    }

    companion object {
        private const val DEFAULT_CAMERA_DISTANCE = 3.1f
        private const val MIN_CAMERA_DISTANCE = 1.25f
        private const val MAX_CAMERA_DISTANCE = 7.5f
        private const val ORBIT_SENSITIVITY = 0.0085f
    }
}
