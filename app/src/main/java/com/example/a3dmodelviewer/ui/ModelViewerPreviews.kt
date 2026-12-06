package com.example.a3dmodelviewer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.a3dmodelviewer.data.BundledModelSpec
import com.example.a3dmodelviewer.render.ProjectedPartLabel
import com.example.a3dmodelviewer.ui.theme._3DModelViewerTheme

internal object ViewerPreviewSamples {
    val sampleCatalog = listOf(
        BundledModelSpec("jet_engine.glb", "models/jet_engine.glb", "Jet Engine"),
        BundledModelSpec("piston_assembly.glb", "models/piston_assembly.glb", "Piston Assembly"),
        BundledModelSpec("robotic_arm.glb", "models/robotic_arm.glb", "Robotic Arm"),
        BundledModelSpec("gearbox.glb", "models/gearbox.glb", "Gearbox"),
        BundledModelSpec("turbine_blade.glb", "models/turbine_blade.glb", "Turbine Blade"),
    )

    @Composable
    fun FullCanvasShowcase(showFiveModels: Boolean = false) {
        val density = LocalDensity.current
        val containers = if (showFiveModels) {
            listOf(
                ModelContainerState(
                    instanceId = "preview-1",
                    spec = sampleCatalog[0],
                    initialX = with(density) { 14.dp.toPx() },
                    initialY = with(density) { 64.dp.toPx() },
                    initialWidthPx = with(density) { 132.dp.toPx() },
                    initialHeightPx = with(density) { 148.dp.toPx() },
                ).apply { isLoading = false },
                ModelContainerState(
                    instanceId = "preview-2",
                    spec = sampleCatalog[1],
                    initialX = with(density) { 160.dp.toPx() },
                    initialY = with(density) { 64.dp.toPx() },
                    initialWidthPx = with(density) { 236.dp.toPx() },
                    initialHeightPx = with(density) { 210.dp.toPx() },
                ).apply {
                    isLoading = false
                    isInteractionMode = true
                    showLabels = true
                    projectedLabels = listOf(
                        ProjectedPartLabel(
                            text = "Piston head",
                            anchorX = with(density) { 112.dp.toPx() },
                            anchorY = with(density) { 68.dp.toPx() },
                        ),
                    )
                },
                ModelContainerState(
                    instanceId = "preview-3",
                    spec = sampleCatalog[2],
                    initialX = with(density) { 18.dp.toPx() },
                    initialY = with(density) { 235.dp.toPx() },
                    initialWidthPx = with(density) { 180.dp.toPx() },
                    initialHeightPx = with(density) { 195.dp.toPx() },
                ).apply { isLoading = false },
                ModelContainerState(
                    instanceId = "preview-4",
                    spec = sampleCatalog[3],
                    initialX = with(density) { 214.dp.toPx() },
                    initialY = with(density) { 295.dp.toPx() },
                    initialWidthPx = with(density) { 182.dp.toPx() },
                    initialHeightPx = with(density) { 210.dp.toPx() },
                ).apply { isLoading = false },
                ModelContainerState(
                    instanceId = "preview-5",
                    spec = sampleCatalog[4],
                    initialX = with(density) { 32.dp.toPx() },
                    initialY = with(density) { 455.dp.toPx() },
                    initialWidthPx = with(density) { 330.dp.toPx() },
                    initialHeightPx = with(density) { 315.dp.toPx() },
                ).apply {
                    isLoading = false
                    showLabels = true
                    projectedLabels = listOf(
                        ProjectedPartLabel(
                            text = "Root flange",
                            anchorX = with(density) { 155.dp.toPx() },
                            anchorY = with(density) { 180.dp.toPx() },
                        ),
                        ProjectedPartLabel(
                            text = "Leading edge",
                            anchorX = with(density) { 205.dp.toPx() },
                            anchorY = with(density) { 95.dp.toPx() },
                        ),
                    )
                },
            )
        } else {
            listOf(
                ModelContainerState(
                    instanceId = "preview-small",
                    spec = sampleCatalog[0],
                    initialX = with(density) { 18.dp.toPx() },
                    initialY = with(density) { 84.dp.toPx() },
                    initialWidthPx = with(density) { 142.dp.toPx() },
                    initialHeightPx = with(density) { 160.dp.toPx() },
                ).apply { isLoading = false },
                ModelContainerState(
                    instanceId = "preview-large",
                    spec = sampleCatalog[1],
                    initialX = with(density) { 52.dp.toPx() },
                    initialY = with(density) { 285.dp.toPx() },
                    initialWidthPx = with(density) { 320.dp.toPx() },
                    initialHeightPx = with(density) { 340.dp.toPx() },
                ).apply {
                    isLoading = false
                    isInteractionMode = true
                    showLabels = true
                    projectedLabels = listOf(
                        ProjectedPartLabel(
                            text = "Piston head",
                            anchorX = with(density) { 152.dp.toPx() },
                            anchorY = with(density) { 108.dp.toPx() },
                        ),
                        ProjectedPartLabel(
                            text = "Connecting rod",
                            anchorX = with(density) { 172.dp.toPx() },
                            anchorY = with(density) { 192.dp.toPx() },
                        ),
                    )
                },
            )
        }

        _3DModelViewerTheme(darkTheme = true, dynamicColor = false) {
            ModelViewerCanvasContent(
                containers = containers,
                availableModelCount = sampleCatalog.size,
                isLowEndDevice = true,
                controllerProvider = { null },
                onCanvasMeasured = { _, _ -> },
                onBringToFront = {},
                onToggleInteraction = {},
                onToggleLabels = {},
                onClose = {},
                onAddModelClick = {},
            )
        }
    }
}

@Preview(
    name = "Canvas - Small & Large Windows",
    showBackground = true,
    widthDp = 412,
    heightDp = 915,
)
@Composable
private fun ModelViewerCanvasPreview() {
    ViewerPreviewSamples.FullCanvasShowcase(showFiveModels = false)
}

@Preview(
    name = "Canvas - 5 Models Together",
    showBackground = true,
    widthDp = 412,
    heightDp = 915,
)
@Composable
private fun FiveModelsCanvasPreview() {
    ViewerPreviewSamples.FullCanvasShowcase(showFiveModels = true)
}

@Preview(
    name = "Empty Canvas",
    showBackground = true,
    widthDp = 412,
    heightDp = 915,
)
@Composable
private fun EmptyCanvasPreview() {
    _3DModelViewerTheme(darkTheme = true, dynamicColor = false) {
        ModelViewerCanvasContent(
            containers = emptyList(),
            availableModelCount = 5,
            isLowEndDevice = false,
            controllerProvider = { null },
            onCanvasMeasured = { _, _ -> },
            onBringToFront = {},
            onToggleInteraction = {},
            onToggleLabels = {},
            onClose = {},
            onAddModelClick = {},
        )
    }
}

@Preview(
    name = "Add Model Picker Sheet",
    showBackground = true,
    widthDp = 412,
    heightDp = 460,
)
@Composable
private fun ModelPickerSheetPreview() {
    _3DModelViewerTheme(darkTheme = true, dynamicColor = false) {
        Box(
            modifier = Modifier
                .background(Color(0xFF0F172A))
                .padding(top = 16.dp),
        ) {
            ModelPickerSheetContent(
                models = ViewerPreviewSamples.sampleCatalog,
                onSelect = {},
            )
        }
    }
}
