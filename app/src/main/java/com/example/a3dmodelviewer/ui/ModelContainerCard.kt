package com.example.a3dmodelviewer.ui

import android.view.TextureView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.a3dmodelviewer.render.ModelViewportController
import com.example.a3dmodelviewer.render.ProjectedPartLabel
import com.example.a3dmodelviewer.ui.theme._3DModelViewerTheme
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Draggable, pinch-resizable container hosting one 3D model viewport,
 * three always-visible action buttons, and optional 2D part label overlays.
 */
@Composable
fun ModelContainerCard(
    state: ModelContainerState,
    controller: ModelViewportController?,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    onBringToFront: () -> Unit,
    onToggleInteraction: () -> Unit,
    onToggleLabels: () -> Unit,
    onClose: () -> Unit,
) {
    val density = LocalDensity.current
    val minWidthPx = with(density) { 120.dp.toPx() }
    val minHeightPx = with(density) { 136.dp.toPx() }
    val maxWidthPx = canvasWidthPx.coerceAtLeast(minWidthPx)
    val maxHeightPx = canvasHeightPx.coerceAtLeast(minHeightPx)

    val currentInteractionMode by rememberUpdatedState(state.isInteractionMode)
    val currentCanvasW by rememberUpdatedState(canvasWidthPx)
    val currentCanvasH by rememberUpdatedState(canvasHeightPx)

    val borderColor = if (state.isInteractionMode) {
        Color(0xFF38BDF8)
    } else {
        Color(0xFF334155)
    }

    Surface(
        modifier = Modifier
            .offset { IntOffset(state.offsetX.roundToInt(), state.offsetY.roundToInt()) }
            .width(with(density) { state.widthPx.toDp() })
            .height(with(density) { state.heightPx.toDp() }),
        shape = RoundedCornerShape(14.dp),
        color = Color(0xCC0F172A),
        border = BorderStroke(if (state.isInteractionMode) 2.dp else 1.dp, borderColor),
        shadowElevation = if (state.isInteractionMode) 12.dp else 6.dp,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ContainerHeaderBar(
                title = state.spec.displayName,
                isInteractionMode = state.isInteractionMode,
                showLabels = state.showLabels,
                onToggleInteraction = onToggleInteraction,
                onToggleLabels = onToggleLabels,
                onClose = onClose,
                onDragHeader = { delta ->
                    onBringToFront()
                    if (!currentInteractionMode) {
                        moveContainer(state, delta, currentCanvasW, currentCanvasH)
                    }
                },
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds()
                    .pointerInput(state.instanceId) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            onBringToFront()

                            do {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break

                                if (pressed.size >= 2) {
                                    // Two-finger pinch: strictly separated by mode.
                                    val zoom = event.calculateZoom()
                                    pressed.forEach { it.consume() }
                                    if (zoom != 1f) {
                                        if (currentInteractionMode) {
                                            controller?.zoomBy(zoom)
                                        } else {
                                            resizeContainerUniform(
                                                state = state,
                                                zoom = zoom,
                                                minWidthPx = minWidthPx,
                                                minHeightPx = minHeightPx,
                                                maxWidthPx = maxWidthPx,
                                                maxHeightPx = maxHeightPx,
                                                canvasW = currentCanvasW,
                                                canvasH = currentCanvasH,
                                            )
                                        }
                                    }
                                } else {
                                    // One-finger drag: strictly separated by mode.
                                    val single = pressed[0]
                                    val delta = single.positionChange()
                                    if (!single.isConsumed && delta != Offset.Zero) {
                                        single.consume()
                                        if (currentInteractionMode) {
                                            controller?.rotateBy(delta.x, delta.y)
                                        } else {
                                            moveContainer(
                                                state,
                                                delta,
                                                currentCanvasW,
                                                currentCanvasH
                                            )
                                        }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    },
            ) {
                if (controller != null) {
                    AndroidView(
                        factory = { ctx ->
                            TextureView(ctx).also { textureView ->
                                controller.attachTextureView(textureView)
                            }
                        },
                        update = { textureView ->
                            controller.attachTextureView(textureView)
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else if (LocalInspectionMode.current) {
                    Icon(
                        imageVector = ViewerIcons.Orbit3D,
                        contentDescription = null,
                        tint = Color(0x4D38BDF8),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(88.dp),
                    )
                }

                if (state.showLabels && state.projectedLabels.isNotEmpty()) {
                    PartLabelsOverlay(
                        labels = state.projectedLabels,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                if (state.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(28.dp),
                        strokeWidth = 2.5.dp,
                        color = Color(0xFF38BDF8),
                    )
                }

                state.loadError?.let { errorMsg ->
                    Text(
                        text = errorMsg,
                        color = Color(0xFFFCA5A5),
                        fontSize = 11.sp,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(8.dp),
                    )
                }

                // Subtle bottom-left mode chip so user always knows active gesture mode
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp),
                    shape = RoundedCornerShape(6.dp),
                    color = if (state.isInteractionMode) {
                        Color(0xCC0369A1)
                    } else {
                        Color(0x991E293B)
                    },
                ) {
                    Text(
                        text = if (state.isInteractionMode) "3D Orbit" else "Move / Resize",
                        color = Color(0xFFE2E8F0),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }

                // Corner resize grip in Normal mode (hidden/disabled in Interaction mode)
                if (!state.isInteractionMode) {
                    CornerResizeHandle(
                        modifier = Modifier.align(Alignment.BottomEnd),
                        onResizeDelta = { delta ->
                            onBringToFront()
                            resizeContainerByDelta(
                                state = state,
                                delta = delta,
                                minWidthPx = minWidthPx,
                                minHeightPx = minHeightPx,
                                maxWidthPx = maxWidthPx,
                                maxHeightPx = maxHeightPx,
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ContainerHeaderBar(
    title: String,
    isInteractionMode: Boolean,
    showLabels: Boolean,
    onToggleInteraction: () -> Unit,
    onToggleLabels: () -> Unit,
    onClose: () -> Unit,
    onDragHeader: (Offset) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .background(Color(0xFF1E293B))
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = Color(0xFFF1F5F9),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.size == 1) {
                                val delta = pressed[0].positionChange()
                                if (delta != Offset.Zero) {
                                    pressed[0].consume()
                                    onDragHeader(delta)
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                },
        )

        Spacer(modifier = Modifier.width(4.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HeaderActionButton(
                icon = ViewerIcons.Orbit3D,
                contentDescription = "Toggle interaction mode",
                containerColor = if (isInteractionMode) Color(0xFF0284C7) else Color(0xFF334155),
                iconTint = if (isInteractionMode) Color.White else Color(0xFFCBD5E1),
                onClick = onToggleInteraction,
            )
            HeaderActionButton(
                icon = ViewerIcons.LabelTag,
                contentDescription = "Toggle part labels",
                containerColor = if (showLabels) Color(0xFF059669) else Color(0xFF334155),
                iconTint = if (showLabels) Color.White else Color(0xFFCBD5E1),
                onClick = onToggleLabels,
            )
            HeaderActionButton(
                icon = ViewerIcons.Close,
                contentDescription = "Close model",
                containerColor = Color(0xFF7F1D1D),
                iconTint = Color(0xFFFECACA),
                onClick = onClose,
            )
        }
    }
}

@Composable
private fun HeaderActionButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    iconTint: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(containerColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
private fun PartLabelsOverlay(
    labels: List<ProjectedPartLabel>,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val textStyle = TextStyle(
        color = Color.White,
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium,
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val centerX = w * 0.5f
        val centerY = h * 0.5f
        val connectorLen = 22.dp.toPx()
        val padH = 6.dp.toPx()
        val padV = 3.dp.toPx()
        val margin = 6.dp.toPx()

        for (label in labels) {
            val ax = label.anchorX
            val ay = label.anchorY
            if (ax < -20f || ax > w + 20f || ay < -20f || ay > h + 20f) continue

            val layout = textMeasurer.measure(text = label.text, style = textStyle)
            val pillW = layout.size.width + padH * 2f
            val pillH = layout.size.height + padV * 2f

            // Push label outward from viewport center so connector lines stay tidy.
            val dx = ax - centerX
            val dy = ay - centerY
            val dist = hypot(dx, dy)
            val dirX = if (dist > 4f) dx / dist else 0.707f
            val dirY = if (dist > 4f) dy / dist else -0.707f

            val rawCenterX = ax + dirX * (connectorLen + pillW * 0.35f)
            val rawCenterY = ay + dirY * (connectorLen + pillH * 0.5f)

            val pillLeft = (rawCenterX - pillW * 0.5f)
                .coerceIn(margin, (w - pillW - margin).coerceAtLeast(margin))
            val pillTop = (rawCenterY - pillH * 0.5f)
                .coerceIn(margin, (h - pillH - margin).coerceAtLeast(margin))

            val pillCenterX = pillLeft + pillW * 0.5f
            val pillCenterY = pillTop + pillH * 0.5f

            // Connector line from anchor point to label pill center
            drawLine(
                color = Color(0xFF38BDF8),
                start = Offset(ax, ay),
                end = Offset(pillCenterX, pillCenterY),
                strokeWidth = 1.4.dp.toPx(),
            )

            // Anchor dot
            drawCircle(
                color = Color(0xFF0F172A),
                radius = 4.dp.toPx(),
                center = Offset(ax, ay),
            )
            drawCircle(
                color = Color(0xFF38BDF8),
                radius = 2.6.dp.toPx(),
                center = Offset(ax, ay),
            )

            // Label pill background + border + text
            drawRoundRect(
                color = Color(0xE60F172A),
                topLeft = Offset(pillLeft, pillTop),
                size = Size(pillW, pillH),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
            )
            drawRoundRect(
                color = Color(0xFF38BDF8),
                topLeft = Offset(pillLeft, pillTop),
                size = Size(pillW, pillH),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                style = Stroke(width = 1.dp.toPx()),
            )
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(pillLeft + padH, pillTop + padV),
            )
        }
    }
}

@Composable
private fun CornerResizeHandle(
    modifier: Modifier = Modifier,
    onResizeDelta: (Offset) -> Unit,
) {
    Canvas(
        modifier = modifier
            .size(24.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.size == 1) {
                            val delta = pressed[0].positionChange()
                            if (delta != Offset.Zero) {
                                pressed[0].consume()
                                onResizeDelta(delta)
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        val stroke = 1.6.dp.toPx()
        val color = Color(0xFF94A3B8)
        drawLine(
            color = color,
            start = Offset(size.width * 0.38f, size.height * 0.82f),
            end = Offset(size.width * 0.82f, size.height * 0.38f),
            strokeWidth = stroke,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.62f, size.height * 0.82f),
            end = Offset(size.width * 0.82f, size.height * 0.62f),
            strokeWidth = stroke,
        )
    }
}

private fun moveContainer(
    state: ModelContainerState,
    delta: Offset,
    canvasW: Float,
    canvasH: Float,
) {
    val visibleMargin = 48f
    val minX = -state.widthPx + visibleMargin
    val maxX = (canvasW - visibleMargin).coerceAtLeast(minX)
    val minY = 0f
    val maxY = (canvasH - visibleMargin).coerceAtLeast(minY)

    state.offsetX = (state.offsetX + delta.x).coerceIn(minX, maxX)
    state.offsetY = (state.offsetY + delta.y).coerceIn(minY, maxY)
}

private fun resizeContainerUniform(
    state: ModelContainerState,
    zoom: Float,
    minWidthPx: Float,
    minHeightPx: Float,
    maxWidthPx: Float,
    maxHeightPx: Float,
    canvasW: Float,
    canvasH: Float,
) {
    val oldW = state.widthPx
    val oldH = state.heightPx
    val minScale = maxOf(minWidthPx / oldW, minHeightPx / oldH)
    val maxScale = minOf(maxWidthPx / oldW, maxHeightPx / oldH).coerceAtLeast(minScale)
    val clampedZoom = zoom.coerceIn(minScale, maxScale)

    val newW = oldW * clampedZoom
    val newH = oldH * clampedZoom

    state.widthPx = newW
    state.heightPx = newH

    // Keep container centered while pinching
    val dx = (oldW - newW) * 0.5f
    val dy = (oldH - newH) * 0.5f
    moveContainer(state, Offset(dx, dy), canvasW, canvasH)
}

private fun resizeContainerByDelta(
    state: ModelContainerState,
    delta: Offset,
    minWidthPx: Float,
    minHeightPx: Float,
    maxWidthPx: Float,
    maxHeightPx: Float,
) {
    state.widthPx = (state.widthPx + delta.x).coerceIn(minWidthPx, maxWidthPx)
    state.heightPx = (state.heightPx + delta.y).coerceIn(minHeightPx, maxHeightPx)
}

@Preview(name = "Small Window (Normal Mode)",
    showBackground = true,
    widthDp = 160,
    heightDp = 180
)
@Composable
private fun SmallModelContainerPreview() {
    val density = LocalDensity.current
    val state = ModelContainerState(
        instanceId = "card-small",
        spec = ViewerPreviewSamples.sampleCatalog[0],
        initialX = with(density) { 12.dp.toPx() },
        initialY = with(density) { 12.dp.toPx() },
        initialWidthPx = with(density) { 132.dp.toPx() },
        initialHeightPx = with(density) { 148.dp.toPx() },
    ).apply { isLoading = false }

    _3DModelViewerTheme(darkTheme = true, dynamicColor = false) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0B1120)),
        ) {
            ModelContainerCard(
                state = state,
                controller = null,
                canvasWidthPx = with(density) { 160.dp.toPx() },
                canvasHeightPx = with(density) { 180.dp.toPx() },
                onBringToFront = {},
                onToggleInteraction = {},
                onToggleLabels = {},
                onClose = {},
            )
        }
    }
}

@Preview(name = "Large Window (Orbit + Labels)", showBackground = true, widthDp = 340, heightDp = 360)
@Composable
private fun LargeModelContainerPreview() {
    val density = LocalDensity.current
    val state = ModelContainerState(
        instanceId = "card-large",
        spec = ViewerPreviewSamples.sampleCatalog[1],
        initialX = with(density) { 12.dp.toPx() },
        initialY = with(density) { 12.dp.toPx() },
        initialWidthPx = with(density) { 316.dp.toPx() },
        initialHeightPx = with(density) { 336.dp.toPx() },
    ).apply {
        isLoading = false
        isInteractionMode = true
        showLabels = true
        projectedLabels = listOf(
            ProjectedPartLabel(
                text = "Piston head",
                anchorX = with(density) { 145.dp.toPx() },
                anchorY = with(density) { 105.dp.toPx() },
            ),
            ProjectedPartLabel(
                text = "Crankpin",
                anchorX = with(density) { 172.dp.toPx() },
                anchorY = with(density) { 198.dp.toPx() },
            ),
        )
    }

    _3DModelViewerTheme(darkTheme = true, dynamicColor = false) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0B1120)),
        ) {
            ModelContainerCard(
                state = state,
                controller = null,
                canvasWidthPx = with(density) { 340.dp.toPx() },
                canvasHeightPx = with(density) { 360.dp.toPx() },
                onBringToFront = {},
                onToggleInteraction = {},
                onToggleLabels = {},
                onClose = {},
            )
        }
    }
}
