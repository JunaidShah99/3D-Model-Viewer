# 3D Model Viewer

Single-activity Jetpack Compose Android app that loads and displays multiple `.glb` 3D models simultaneously in independent, draggable, pinch-resizable containers with strict mode isolation and per-frame projected 2D part labels.

## Setup (Bundled `.glb` Models)

Place the five `.glb` files inside:
```text
app/src/main/assets/models/
```
`GlbModelCatalog` discovers all `*.glb` files in `assets/models/` automatically and lists them in the **Add model** bottom sheet.

## 3D Library Choice: Google Filament (`filament-android` + `gltfio-android`)

- **Why Filament directly instead of SceneView:** Filament gives direct control over `Engine`, `Renderer`, `SwapChain`, `View`, `AssetLoader`, `ResourceLoader`, and native memory teardown without extra wrapper overhead. It also exposes `FilamentAsset.getExtras(entity)` and `TransformManager.getWorldTransform()` directly for accurate per-frame part label projection.
- **Why `TextureView` over `SurfaceView`:** With 5+ overlapping draggable containers, multiple `SurfaceView` windows cause SurfaceFlinger Z-order punch-through bugs and WindowManager lag during drags. `TextureView` participates cleanly in Compose layout and Z-ordering.

## Key Performance Optimisations (for 2–3 GB RAM / Low-End Devices)

1. **Single Shared Filament `Engine` & `Renderer` (`FilamentHost`):**
   All containers share one OpenGL ES context, one `UbershaderProvider`, one `AssetLoader`, one `ResourceLoader`, and one `Choreographer` loop instead of spawning 5 separate engines/contexts.
2. **On-Demand / Dirty Frame Rendering:**
   Each `ModelViewportController` only renders frames when its surface changes, a model loads, or the user orbits/zooms it. Dragging a container in Normal mode moves the `TextureView` in UI composition with **zero** 3D re-rendering.
3. **Zero-Texture Studio Lighting:**
   Uses a 3-band spherical harmonics `IndirectLight` + a single non-shadow-casting directional key light (no IBL cubemap textures, no real-time shadow maps).
4. **Low-End GPU Profile (`ActivityManager.isLowRamDevice` / <= 256 MB heap):**
   Disables MSAA, SSAO, bloom, dithering, and screen-space refraction; enables `DynamicResolutionOptions` (0.55x–0.85x scale on low-RAM devices) and `LOW` HDR buffer quality.
5. **Bounded GLB Cache & Immediate Native Cleanup:**
   `GlbModelCatalog` caches raw `.glb` buffers in a 24 MB `LruCache` on `Dispatchers.IO`, calls `asset.releaseSourceData()` right after GPU upload, and explicitly destroys the `SwapChain`, `FilamentAsset`, entities, `View`, and `Scene` when a container is closed.
6. **Allocation-Free Projection & Single-Pass `Canvas` Labels:**
   Pre-allocated `FloatArray` / `DoubleArray` scratch buffers project node world transforms every rendered frame and draw all connector lines + pills in one Compose `Canvas` pass using `rememberTextMeasurer()`.

## Trade-offs Made

- **Single `Engine` + per-container `TextureView` vs single full-screen `SurfaceView`:** `TextureView` adds one surface-texture composition step per container, in exchange for reliable overlapping Z-order, smooth container dragging/clipping in Compose, and zero SurfaceFlinger window churn.
- **On-demand rendering vs continuous 60 fps loop:** Static models save GPU/battery when idle; if a `.glb` contains skeletal/node animations, an animation ticker would need to keep `requestRenderFrames` active.
- **Shadows & SSAO disabled:** Significantly reduces fragment shader bandwidth on older Mali/Adreno GPUs at the cost of softer contact shading.

## What I Would Improve With More Time

- Share parsed `FilamentAsset` GPU mesh/material instances (`assetLoader.createInstancedAsset`) when the user loads the same `.glb` multiple times.
- Add glTF animation playback toggle for animated `.glb` assets.
- Add label overlap avoidance / simple force-directed label placement when many `extras.prop` nodes cluster closely together.
- Add Macrobenchmark / Perfetto automated frame-time tests on a low-end physical device.

## Known Limitations

- Requires the five `.glb` files to be placed under `app/src/main/assets/models/` before building the APK.
- Labels rely on node world transforms (`TransformManager.getWorldTransform`) as the anchor point, matching the glTF node `translation` / hierarchy spec.

## Testing & Devices Tested

- **Unit tests:** `GlbLabelParserTest`, `CameraMathTest`, `GlbModelCatalogTest` (JVM).
- **Physical device profiling:** _[Add your low-end test device model, Android version, RAM, and Android Studio Profiler / Perfetto FPS & memory notes after testing the signed APK on hardware.]_
