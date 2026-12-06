package com.example.a3dmodelviewer

import com.example.a3dmodelviewer.render.CameraMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.tan

class CameraMathTest {

    @Test
    fun `projectWorldToScreen maps camera-axis point to viewport center`() {
        val view = identityMatrix()
        val proj = perspectiveMatrix(fovDeg = 60.0, aspect = 1.0, near = 0.1, far = 100.0)
        val out = FloatArray(2)

        val visible = CameraMath.projectWorldToScreen(
            worldX = 0.0,
            worldY = 0.0,
            worldZ = -5.0,
            viewMatrix = view,
            projectionMatrix = proj,
            viewportWidth = 400,
            viewportHeight = 300,
            outScreenXY = out,
        )

        assertTrue(visible)
        assertEquals(200f, out[0], 0.5f)
        assertEquals(150f, out[1], 0.5f)
    }

    @Test
    fun `projectWorldToScreen returns false for point behind camera`() {
        val view = identityMatrix()
        val proj = perspectiveMatrix(fovDeg = 60.0, aspect = 1.0, near = 0.1, far = 100.0)
        val out = FloatArray(2)

        val visible = CameraMath.projectWorldToScreen(
            worldX = 0.0,
            worldY = 0.0,
            worldZ = 2.0,
            viewMatrix = view,
            projectionMatrix = proj,
            viewportWidth = 400,
            viewportHeight = 300,
            outScreenXY = out,
        )

        assertFalse(visible)
    }

    @Test
    fun `computeOrbitEye places camera at requested distance`() {
        val eye = FloatArray(3)
        CameraMath.computeOrbitEye(
            targetX = 0f,
            targetY = 0f,
            targetZ = 0f,
            yawRad = 0f,
            pitchRad = 0f,
            distance = 3.5f,
            outEye = eye,
        )

        assertEquals(0f, eye[0], 1e-4f)
        assertEquals(0f, eye[1], 1e-4f)
        assertEquals(3.5f, eye[2], 1e-4f)
    }

    private fun identityMatrix(): DoubleArray = doubleArrayOf(
        1.0, 0.0, 0.0, 0.0,
        0.0, 1.0, 0.0, 0.0,
        0.0, 0.0, 1.0, 0.0,
        0.0, 0.0, 0.0, 1.0,
    )

    private fun perspectiveMatrix(
        fovDeg: Double,
        aspect: Double,
        near: Double,
        far: Double,
    ): DoubleArray {
        val f = 1.0 / tan(Math.toRadians(fovDeg) / 2.0)
        val nf = 1.0 / (near - far)
        return doubleArrayOf(
            f / aspect, 0.0, 0.0, 0.0,
            0.0, f, 0.0, 0.0,
            0.0, 0.0, (far + near) * nf, -1.0,
            0.0, 0.0, (2.0 * far * near) * nf, 0.0,
        )
    }
}
