package com.workers.aiworkout

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult
import kotlin.math.max

class OverlayView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private var results: PoseLandmarkerResult? = null
    private var imageWidth = 1
    private var imageHeight = 1

    private val pointPaint = Paint().apply {
        color = Color.YELLOW
        strokeWidth = 12f
        style = Paint.Style.FILL
    }

    private val linePaint = Paint().apply {
        color = Color.CYAN
        strokeWidth = 8f
        strokeCap = Paint.Cap.ROUND
    }

    // Pass the actual bitmap dimensions from the analyzer here
    fun setResults(result: PoseLandmarkerResult, width: Int, height: Int) {
        results = result
        imageWidth = width
        imageHeight = height
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val result = results ?: return

        // Step 1: Calculate scaling to match the PreviewView's "CenterCrop" behavior
        val scale = max(width.toFloat() / imageWidth, height.toFloat() / imageHeight)
        val offsetX = (width - imageWidth * scale) / 2f
        val offsetY = (height - imageHeight * scale) / 2f

        result.landmarks().firstOrNull()?.let { landmarks ->
            // Draw Skeleton Connections
            val connections = listOf(
                Pair(11, 12), Pair(11, 13), Pair(13, 15), // Left Arm
                Pair(12, 14), Pair(14, 16), // Right Arm
                Pair(11, 23), Pair(12, 24), Pair(23, 24), // Torso
                Pair(23, 25), Pair(25, 27), // Left Leg
                Pair(24, 26), Pair(26, 28)  // Right Leg
            )

            for (connection in connections) {
                val start = landmarks[connection.first]
                val end = landmarks[connection.second]
                canvas.drawLine(
                    start.x() * imageWidth * scale + offsetX,
                    start.y() * imageHeight * scale + offsetY,
                    end.x() * imageWidth * scale + offsetX,
                    end.y() * imageHeight * scale + offsetY,
                    linePaint
                )
            }

            // Draw Joint Dots
            for (landmark in landmarks) {
                canvas.drawCircle(
                    landmark.x() * imageWidth * scale + offsetX,
                    landmark.y() * imageHeight * scale + offsetY,
                    10f, pointPaint
                )
            }
        }
    }
}