package com.example.a3dmodelviewer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/**
 * Lightweight inline vector icons to avoid pulling in material-icons-extended (~10+ MB AAR).
 */
object ViewerIcons {

    val Add: ImageVector by lazy {
        ImageVector.Builder(
            name = "Add",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(12f, 5f)
                lineTo(12f, 19f)
                moveTo(5f, 12f)
                lineTo(19f, 12f)
            }
        }.build()
    }

    val Close: ImageVector by lazy {
        ImageVector.Builder(
            name = "Close",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(6f, 6f)
                lineTo(18f, 18f)
                moveTo(18f, 6f)
                lineTo(6f, 18f)
            }
        }.build()
    }

    val Orbit3D: ImageVector by lazy {
        ImageVector.Builder(
            name = "Orbit3D",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // Cube outline + orbit ring
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3.5f)
                lineTo(18.5f, 7.2f)
                lineTo(18.5f, 14.8f)
                lineTo(12f, 18.5f)
                lineTo(5.5f, 14.8f)
                lineTo(5.5f, 7.2f)
                close()
                moveTo(12f, 11f)
                lineTo(18.5f, 7.2f)
                moveTo(12f, 11f)
                lineTo(5.5f, 7.2f)
                moveTo(12f, 11f)
                lineTo(12f, 18.5f)
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(3.5f, 16.5f)
                curveTo(6.5f, 20.5f, 17.5f, 20.5f, 20.5f, 16.5f)
            }
        }.build()
    }

    val LabelTag: ImageVector by lazy {
        ImageVector.Builder(
            name = "LabelTag",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 6.5f)
                lineTo(14.5f, 6.5f)
                lineTo(20f, 12f)
                lineTo(14.5f, 17.5f)
                lineTo(4f, 17.5f)
                close()
                moveTo(8.5f, 12f)
                lineTo(8.6f, 12f)
            }
        }.build()
    }
}

@Preview(name = "Viewer Icons", showBackground = true)
@Composable
private fun ViewerIconsPreview() {
    Row(
        modifier = Modifier
            .background(Color(0xFF0F172A))
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(ViewerIcons.Add, contentDescription = "Add", tint = Color(0xFF38BDF8), modifier = Modifier.size(28.dp))
        Icon(ViewerIcons.Orbit3D, contentDescription = "Orbit 3D", tint = Color.White, modifier = Modifier.size(28.dp))
        Icon(ViewerIcons.LabelTag, contentDescription = "Labels", tint = Color(0xFF34D399), modifier = Modifier.size(28.dp))
        Icon(ViewerIcons.Close, contentDescription = "Close", tint = Color(0xFFFCA5A5), modifier = Modifier.size(28.dp))
    }
}
