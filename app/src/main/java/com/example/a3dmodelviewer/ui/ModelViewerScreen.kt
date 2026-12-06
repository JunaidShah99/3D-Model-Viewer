package com.example.a3dmodelviewer.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.a3dmodelviewer.data.BundledModelSpec
import com.example.a3dmodelviewer.render.ModelViewportController

/**
 * Single-screen canvas displaying independent draggable/resizable 3D model containers
 * and the "Add model" picker sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelViewerScreen(
    coordinator: ModelViewerCoordinator,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val defaultContainerWidthPx = with(density) { 230.dp.toPx() }
    val defaultContainerHeightPx = with(density) { 250.dp.toPx() }

    ModelViewerCanvasContent(
        containers = coordinator.containers,
        availableModelCount = coordinator.availableModels.size,
        isLowEndDevice = coordinator.isLowEndDevice,
        controllerProvider = { coordinator.controllerFor(it) },
        onCanvasMeasured = { widthPx, heightPx ->
            coordinator.canvasWidthPx = widthPx
            coordinator.canvasHeightPx = heightPx
        },
        onBringToFront = { coordinator.bringToFront(it) },
        onToggleInteraction = { coordinator.toggleInteractionMode(it) },
        onToggleLabels = { coordinator.toggleLabels(it) },
        onClose = { coordinator.closeModel(it) },
        onAddModelClick = { coordinator.isPickerOpen = true },
        modifier = modifier,
    )

    if (coordinator.isPickerOpen) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { coordinator.isPickerOpen = false },
            sheetState = sheetState,
            containerColor = Color(0xFF0F172A),
            contentColor = Color(0xFFF8FAFC),
        ) {
            ModelPickerSheetContent(
                models = coordinator.availableModels,
                onSelect = { spec ->
                    coordinator.addModel(
                        spec = spec,
                        defaultWidthPx = defaultContainerWidthPx,
                        defaultHeightPx = defaultContainerHeightPx,
                    )
                },
            )
        }
    }
}

@Composable
internal fun ModelViewerCanvasContent(
    containers: List<ModelContainerState>,
    availableModelCount: Int,
    isLowEndDevice: Boolean,
    controllerProvider: (String) -> ModelViewportController?,
    onCanvasMeasured: (Float, Float) -> Unit,
    onBringToFront: (String) -> Unit,
    onToggleInteraction: (String) -> Unit,
    onToggleLabels: (String) -> Unit,
    onClose: (String) -> Unit,
    onAddModelClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0B1120)),
    ) {
        val canvasWidthPx = with(density) { maxWidth.toPx() }
        val canvasHeightPx = with(density) { maxHeight.toPx() }
        SideEffect {
            onCanvasMeasured(canvasWidthPx, canvasHeightPx)
        }

        // Subtle studio grid backdrop
        StudioGridBackdrop(modifier = Modifier.fillMaxSize())

        if (containers.isEmpty()) {
            EmptyCanvasPrompt(
                modelCount = availableModelCount,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp),
            )
        }

        // Render active containers in Z-order (last item sits on top)
        for (item in containers) {
            key(item.instanceId) {
                ModelContainerCard(
                    state = item,
                    controller = controllerProvider(item.instanceId),
                    canvasWidthPx = canvasWidthPx,
                    canvasHeightPx = canvasHeightPx,
                    onBringToFront = { onBringToFront(item.instanceId) },
                    onToggleInteraction = { onToggleInteraction(item.instanceId) },
                    onToggleLabels = { onToggleLabels(item.instanceId) },
                    onClose = { onClose(item.instanceId) },
                )
            }
        }

        // Minimal top HUD showing active models count
        TopStatusChip(
            activeCount = containers.size,
            isLowEndMode = isLowEndDevice,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        )

        // Primary "Add model" CTA
        ExtendedFloatingActionButton(
            onClick = onAddModelClick,
            containerColor = Color(0xFF0284C7),
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 18.dp),
            icon = {
                Icon(
                    imageVector = ViewerIcons.Add,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            },
            text = {
                Text(
                    text = "Add model",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                )
            },
        )
    }
}

@Composable
private fun StudioGridBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stepPx = 36.dp.toPx()
        val lineColor = Color(0x1494A3B8)
        var x = 0f
        while (x <= size.width) {
            drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            x += stepPx
        }
        var y = 0f
        while (y <= size.height) {
            drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            y += stepPx
        }
    }
}

@Composable
private fun TopStatusChip(
    activeCount: Int,
    isLowEndMode: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = Color(0xCC1E293B),
        border = BorderStroke(1.dp, Color(0xFF334155)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Models: $activeCount",
                color = Color(0xFFF1F5F9),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
            if (isLowEndMode) {
                Text(
                    text = "Low-RAM Profile",
                    color = Color(0xFF38BDF8),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun EmptyCanvasPrompt(
    modelCount: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "3D Model Canvas",
            color = Color(0xFFE2E8F0),
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (modelCount > 0) {
                "Tap \"Add model\" below to place one or more 3D models on screen."
            } else {
                "No .glb files found in assets/models/.\nPlace the five task .glb files in app/src/main/assets/models/."
            },
            color = Color(0xFF94A3B8),
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            lineHeight = 19.sp,
        )
    }
}

@Composable
internal fun ModelPickerSheetContent(
    models: List<BundledModelSpec>,
    onSelect: (BundledModelSpec) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
    ) {
        Text(
            text = "Choose a 3D Model",
            color = Color(0xFFF8FAFC),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Tap any model to add it to the canvas",
            color = Color(0xFF94A3B8),
            fontSize = 13.sp,
        )
        Spacer(modifier = Modifier.height(14.dp))

        if (models.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF1E293B),
                border = BorderStroke(1.dp, Color(0xFF334155)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "No .glb assets found in app/src/main/assets/models/.",
                    color = Color(0xFFFCA5A5),
                    fontSize = 13.sp,
                    modifier = Modifier.padding(16.dp),
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(models, key = { it.id }) { spec ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF1E293B),
                        border = BorderStroke(1.dp, Color(0xFF334155)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(spec) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = ViewerIcons.Orbit3D,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = spec.displayName,
                                    color = Color(0xFFF8FAFC),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = spec.id,
                                    color = Color(0xFF94A3B8),
                                    fontSize = 12.sp,
                                )
                            }
                            Text(
                                text = "Add",
                                color = Color(0xFF38BDF8),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "Model Viewer Screen", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun ModelViewerScreenPreview() {
    ViewerPreviewSamples.FullCanvasShowcase(showFiveModels = true)
}
