package com.example.a3dmodelviewer.render

import kotlin.math.cos
import kotlin.math.sin

/**
 * Lightweight, allocation-free 3D math utilities for orbit camera positioning
 * and world-to-screen label projection.
 */
object CameraMath {

    /**
     * Computes camera eye coordinates (x, y, z) on a sphere around [targetX, targetY, targetZ]
     * given [yawRad], [pitchRad], and [distance].
     * Output is written into [outEye] (length >= 3).
     */
    fun computeOrbitEye(
        targetX: Float,
        targetY: Float,
        targetZ: Float,
        yawRad: Float,
        pitchRad: Float,
        distance: Float,
        outEye: FloatArray,
    ) {
        val clampedPitch = pitchRad.coerceIn(-1.45f, 1.45f)
        val cosPitch = cos(clampedPitch)
        val sinPitch = sin(clampedPitch)
        val sinYaw = sin(yawRad)
        val cosYaw = cos(yawRad)

        outEye[0] = targetX + distance * cosPitch * sinYaw
        outEye[1] = targetY + distance * sinPitch
        outEye[2] = targetZ + distance * cosPitch * cosYaw
    }

    /**
     * Projects a 3D world point ([worldX], [worldY], [worldZ]) into 2D pixel coordinates
     * inside a viewport of size [viewportWidth] x [viewportHeight].
     *
     * Both [viewMatrix] and [projectionMatrix] must be 4x4 column-major matrices (length 16).
     * Results are written into [outScreenXY] (length >= 2).
     *
     * @return true if the point is in front of the camera and reasonably within projection range.
     */
    fun projectWorldToScreen(
        worldX: Double,
        worldY: Double,
        worldZ: Double,
        viewMatrix: DoubleArray,
        projectionMatrix: DoubleArray,
        viewportWidth: Int,
        viewportHeight: Int,
        outScreenXY: FloatArray,
    ): Boolean {
        if (viewportWidth <= 0 || viewportHeight <= 0) return false

        // View space: v = V * [worldX, worldY, worldZ, 1]
        val vx = viewMatrix[0] * worldX + viewMatrix[4] * worldY + viewMatrix[8] * worldZ + viewMatrix[12]
        val vy = viewMatrix[1] * worldX + viewMatrix[5] * worldY + viewMatrix[9] * worldZ + viewMatrix[13]
        val vz = viewMatrix[2] * worldX + viewMatrix[6] * worldY + viewMatrix[10] * worldZ + viewMatrix[14]
        val vw = viewMatrix[3] * worldX + viewMatrix[7] * worldY + viewMatrix[11] * worldZ + viewMatrix[15]

        // Clip space: c = P * v
        val cx = projectionMatrix[0] * vx + projectionMatrix[4] * vy + projectionMatrix[8] * vz + projectionMatrix[12] * vw
        val cy = projectionMatrix[1] * vx + projectionMatrix[5] * vy + projectionMatrix[9] * vz + projectionMatrix[13] * vw
        val cw = projectionMatrix[3] * vx + projectionMatrix[7] * vy + projectionMatrix[11] * vz + projectionMatrix[15] * vw

        if (cw <= 1e-5) return false

        val ndcX = cx / cw
        val ndcY = cy / cw

        outScreenXY[0] = ((ndcX * 0.5 + 0.5) * viewportWidth).toFloat()
        outScreenXY[1] = ((0.5 - ndcY * 0.5) * viewportHeight).toFloat()
        return true
    }
}
