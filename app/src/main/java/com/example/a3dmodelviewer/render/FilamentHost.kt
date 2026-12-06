package com.example.a3dmodelviewer.render

import android.app.ActivityManager
import android.content.Context
import android.view.Choreographer
import com.google.android.filament.Engine
import com.google.android.filament.Filament
import com.google.android.filament.IndirectLight
import com.google.android.filament.Renderer
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.Gltfio
import com.google.android.filament.gltfio.MaterialProvider
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider

/**
 * Owns a single shared Filament [Engine], [Renderer], [AssetLoader], [ResourceLoader],
 * [IndirectLight], and unified [Choreographer] frame loop for all on-screen 3D containers.
 *
 * Sharing one Engine across 5+ containers avoids multiple OpenGL ES contexts,
 * duplicate shader compilation, and excessive RAM/VRAM usage on low-end devices.
 */
class FilamentHost(context: Context) {

    val isLowEndDevice: Boolean
    val engine: Engine
    val renderer: Renderer
    val materialProvider: MaterialProvider
    val assetLoader: AssetLoader
    val resourceLoader: ResourceLoader
    val sharedIndirectLight: IndirectLight

    private val choreographer = Choreographer.getInstance()
    private val viewports = LinkedHashMap<String, ModelViewportController>()
    private var isLoopRunning = false
    private var isResumed = false
    private var isDestroyed = false

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!isResumed || isDestroyed) {
                isLoopRunning = false
                return
            }

            var anyRenderedOrAnimating = false
            for (controller in viewports.values) {
                if (controller.renderIfNeeded(frameTimeNanos)) {
                    anyRenderedOrAnimating = true
                }
                if (controller.hasPendingWork()) {
                    anyRenderedOrAnimating = true
                }
            }

            if (anyRenderedOrAnimating && viewports.isNotEmpty()) {
                choreographer.postFrameCallback(this)
            } else {
                isLoopRunning = false
            }
        }
    }

    init {
        Filament.init()
        Gltfio.init()

        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val maxHeapMb = Runtime.getRuntime().maxMemory() / (1024 * 1024)
        isLowEndDevice = (activityManager?.isLowRamDevice == true) || maxHeapMb <= 256L

        engine = Engine.create()
        renderer = engine.createRenderer().apply {
            clearOptions = Renderer.ClearOptions().apply {
                clear = true
                setClearColor(0.0, 0.0, 0.0, 0.0)
            }
        }

        materialProvider = UbershaderProvider(engine)
        assetLoader = AssetLoader(engine, materialProvider, engine.entityManager)
        resourceLoader = ResourceLoader(engine, true)

        // Studio 3-band spherical harmonics IBL (zero cubemap texture memory).
        val shIrradiance = floatArrayOf(
            0.85f, 0.87f, 0.92f,
            0.12f, 0.14f, 0.18f,
            -0.08f, -0.06f, -0.04f,
            0.05f, 0.05f, 0.06f,
            0.04f, 0.04f, 0.04f,
            -0.05f, -0.05f, -0.05f,
            0.02f, 0.02f, 0.02f,
            0.03f, 0.03f, 0.03f,
            -0.03f, -0.03f, -0.02f,
        )
        sharedIndirectLight = IndirectLight.Builder()
            .irradiance(3, shIrradiance)
            .intensity(28_000f)
            .build(engine)
    }

    fun registerViewport(id: String, controller: ModelViewportController) {
        if (isDestroyed) return
        viewports[id] = controller
        requestFrame()
    }

    fun unregisterViewport(id: String) {
        viewports.remove(id)
    }

    fun requestFrame() {
        if (isDestroyed || !isResumed || isLoopRunning) return
        if (viewports.isEmpty()) return
        isLoopRunning = true
        choreographer.postFrameCallback(frameCallback)
    }

    fun onResume() {
        if (isDestroyed) return
        isResumed = true
        for (controller in viewports.values) {
            controller.requestRenderFrames(2)
        }
        requestFrame()
    }

    fun onPause() {
        isResumed = false
        if (isLoopRunning) {
            choreographer.removeFrameCallback(frameCallback)
            isLoopRunning = false
        }
    }

    fun destroy() {
        if (isDestroyed) return
        onPause()
        isDestroyed = true

        val snapshot = viewports.values.toList()
        viewports.clear()
        for (controller in snapshot) {
            controller.destroy()
        }

        engine.destroyIndirectLight(sharedIndirectLight)
        resourceLoader.destroy()
        assetLoader.destroy()
        materialProvider.destroy()
        engine.destroyRenderer(renderer)
        engine.destroy()
    }
}
