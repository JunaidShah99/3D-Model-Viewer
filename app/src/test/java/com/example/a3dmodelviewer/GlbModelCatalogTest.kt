package com.example.a3dmodelviewer

import com.example.a3dmodelviewer.data.GlbModelCatalog
import org.junit.Assert.assertEquals
import org.junit.Test

class GlbModelCatalogTest {

    @Test
    fun `formatDisplayName turns file names into readable titles`() {
        assertEquals("Jet Engine", GlbModelCatalog.formatDisplayName("jet_engine.glb"))
        assertEquals("V8 Piston Assembly", GlbModelCatalog.formatDisplayName("v8-piston_assembly.glb"))
    }
}
