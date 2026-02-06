package com.workers.aiworkout

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import java.util.concurrent.Executors
import kotlin.math.*

class MainActivity : AppCompatActivity() {
    private lateinit var poseLandmarker: PoseLandmarker
    private lateinit var overlayView: OverlayView
    private lateinit var tvReps: TextView
    private var lensFacing = CameraSelector.LENS_FACING_FRONT
    private var repCount = 0
    private var isDown = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvReps = findViewById(R.id.tvReps)
        overlayView = findViewById(R.id.overlayView)

        setupPoseLandmarker()

        if (allPermissionsGranted()) startCamera()
        else ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), 10)

        findViewById<Button>(R.id.btnSwitch).setOnClickListener {
            lensFacing = if (lensFacing == CameraSelector.LENS_FACING_FRONT)
                CameraSelector.LENS_FACING_BACK else CameraSelector.LENS_FACING_FRONT
            startCamera()
        }

        findViewById<Button>(R.id.btnReset).setOnClickListener {
            repCount = 0
            tvReps.text = "Reps: 0"
        }
    }

    private fun setupPoseLandmarker() {
        val options = PoseLandmarker.PoseLandmarkerOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath("pose_landmarker_full.task").build())
            .setRunningMode(RunningMode.LIVE_STREAM)
            .setResultListener { result, inputImage ->
                runOnUiThread {
                    // This ensures the points align with the actual processed frame size
                    overlayView.setResults(result, inputImage.width, inputImage.height)

                    val landmarks = result.landmarks().firstOrNull() ?: return@runOnUiThread
                    val angle = calculateAngle(landmarks[12], landmarks[14], landmarks[16])

                    // Accuracy logic for push-ups/pull-ups
                    if (angle < 75 && !isDown) {
                        isDown = true
                    } else if (angle > 155 && isDown) {
                        repCount++
                        isDown = false
                        tvReps.text = "Reps: $repCount"
                    }
                }
            }.build()
        poseLandmarker = PoseLandmarker.createFromOptions(this, options)
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(findViewById<PreviewView>(R.id.viewFinder).surfaceProvider)
            }

            val analyzer = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                .build()
                .also {
                    it.setAnalyzer(Executors.newSingleThreadExecutor()) { imageProxy ->
                        val bitmap = Bitmap.createBitmap(imageProxy.width, imageProxy.height, Bitmap.Config.ARGB_8888)
                        imageProxy.use { bitmap.copyPixelsFromBuffer(imageProxy.planes[0].buffer) }

                        // FIX: Alignment requires rotating the image to match screen orientation
                        val matrix = Matrix().apply {
                            postRotate(imageProxy.imageInfo.rotationDegrees.toFloat())
                            if (lensFacing == CameraSelector.LENS_FACING_FRONT) postScale(-1f, 1f)
                        }

                        val finalBitmap = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
                        poseLandmarker.detectAsync(BitmapImageBuilder(finalBitmap).build(), System.currentTimeMillis())
                        imageProxy.close()
                    }
                }

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(this, CameraSelector.Builder().requireLensFacing(lensFacing).build(), preview, analyzer)
            } catch (e: Exception) { e.printStackTrace() }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun calculateAngle(s: com.google.mediapipe.tasks.components.containers.NormalizedLandmark,
                               e: com.google.mediapipe.tasks.components.containers.NormalizedLandmark,
                               w: com.google.mediapipe.tasks.components.containers.NormalizedLandmark): Double {
        val radians = atan2(w.y() - e.y(), w.x() - e.x()) - atan2(s.y() - e.y(), s.x() - e.x())
        var angle = abs(radians * 180.0 / PI)
        if (angle > 180.0) angle = 360.0 - angle
        return angle
    }

    private fun allPermissionsGranted() = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
}