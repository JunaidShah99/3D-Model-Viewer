package com.example.a3dmodelviewer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.lifecycleScope
import com.example.a3dmodelviewer.data.GlbModelCatalog
import com.example.a3dmodelviewer.render.FilamentHost
import com.example.a3dmodelviewer.ui.ModelViewerCoordinator
import com.example.a3dmodelviewer.ui.ModelViewerScreen
import com.example.a3dmodelviewer.ui.ViewerPreviewSamples
import com.example.a3dmodelviewer.ui.theme._3DModelViewerTheme

/**
 * Single Activity hosting the entire 3D model viewer canvas.
 */
class MainActivity : ComponentActivity() {

    private lateinit var filamentHost: FilamentHost
    private lateinit var coordinator: ModelViewerCoordinator

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        filamentHost = FilamentHost(this)
        coordinator = ModelViewerCoordinator(
            catalog = GlbModelCatalog(this),
            filamentHost = filamentHost,
            scope = lifecycleScope,
        )

        setContent {
            _3DModelViewerTheme(darkTheme = true, dynamicColor = false) {
                ModelViewerScreen(coordinator = coordinator)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        filamentHost.onResume()
    }

    override fun onPause() {
        filamentHost.onPause()
        super.onPause()
    }


    override fun onDestroy() {
        coordinator.disposeAll()
        filamentHost.destroy()
        super.onDestroy()
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun MainActivityPreview() {
    ViewerPreviewSamples.FullCanvasShowcase(showFiveModels = false)
}
