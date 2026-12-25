package com.mahmutbaysag.handsightapp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewConfiguration
import android.widget.ImageButton
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.lifecycleScope
import com.mahmutbaysag.handsightapp.data.ThemeHelper
import com.mahmutbaysag.handsightapp.data.mesaj
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.max

class CameraCaptureActivity : AppCompatActivity() {

    private lateinit var previewView: PreviewView
    private lateinit var guideFrame: View
    private lateinit var focusRing: View
    private lateinit var txtLightBadge: TextView
    private lateinit var txtFocusBadge: TextView
    private lateinit var txtZoomBadge: TextView
    private lateinit var btnFlash: ImageButton
    private lateinit var btnShutter: ImageButton
    private lateinit var btnCaptureGallery: ImageButton
    private lateinit var btnCaptureTips: ImageButton

    private var imageCapture: ImageCapture? = null
    private var camera: Camera? = null
    private var flashEnabled = false
    private var lastAnalysisMs = 0L
    private lateinit var analysisExecutor: ExecutorService
    private lateinit var scaleGestureDetector: ScaleGestureDetector
    private var shutterDownRawX = 0f
    private var shutterStartLinearZoom = 0f
    private var shutterDragging = false
    private var isCapturing = false

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startCamera()
        } else {
            mesaj("Kamera izni verilmedi. Galeriden görsel seçebilirsiniz.", uzun = true)
        }
    }

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            openResultWithUri(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.applyTheme(this)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_camera_capture)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.cameraRoot)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        analysisExecutor = Executors.newSingleThreadExecutor()
        previewView = findViewById(R.id.previewView)
        guideFrame = findViewById(R.id.guideFrame)
        focusRing = findViewById(R.id.focusRing)
        txtLightBadge = findViewById(R.id.txtLightBadge)
        txtFocusBadge = findViewById(R.id.txtFocusBadge)
        txtZoomBadge = findViewById(R.id.txtZoomBadge)
        btnFlash = findViewById(R.id.btnFlash)
        btnShutter = findViewById(R.id.btnShutter)
        btnCaptureGallery = findViewById(R.id.btnCaptureGallery)
        btnCaptureTips = findViewById(R.id.btnCaptureTips)

        setupGestures()
        setupShutterSlideZoom()

        findViewById<ImageButton>(R.id.btnCaptureBack).setOnClickListener {
            finish()
        }

        btnFlash.setOnClickListener {
            val cam = camera
            if (cam == null || !cam.cameraInfo.hasFlashUnit()) {
                mesaj("Bu cihazda flaş kullanılamıyor.")
                return@setOnClickListener
            }
            flashEnabled = !flashEnabled
            cam.cameraControl.enableTorch(flashEnabled)
            updateFlashIcon()
            mesaj(if (flashEnabled) "Flaş açıldı" else "Flaş kapatıldı")
        }

        btnCaptureGallery.setOnClickListener {
            pickImageLauncher.launch(arrayOf("image/*"))
        }

        btnCaptureTips.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Çekim İpuçları")
                .setMessage(getString(R.string.capture_tips_msg))
                .setPositiveButton("Tamam", null)
                .show()
        }

        checkAndStartCamera()
    }

    private fun setupGestures() {
        scaleGestureDetector = ScaleGestureDetector(
            this,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(detector: ScaleGestureDetector): Boolean {
                    val cam = camera ?: return false
                    val zoomState = cam.cameraInfo.zoomState.value ?: return false
                    val nextZoom = (zoomState.zoomRatio * detector.scaleFactor)
                        .coerceIn(zoomState.minZoomRatio, zoomState.maxZoomRatio)
                    cam.cameraControl.setZoomRatio(nextZoom)
                    updateZoomBadge(nextZoom)
                    return true
                }
            }
        )

        previewView.setOnTouchListener { view, event ->
            scaleGestureDetector.onTouchEvent(event)
            if (event.action == MotionEvent.ACTION_UP && !scaleGestureDetector.isInProgress) {
                focusAt(event.x, event.y)
                view.performClick()
            }
            true
        }
    }

    private fun setupShutterSlideZoom() {
        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        val density = resources.displayMetrics.density
        val maxVisualShiftPx = 56f * density
        val dragSensitivityPx = 240f * density

        btnShutter.setOnTouchListener { view, event ->
            if (isCapturing) return@setOnTouchListener true
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    shutterDownRawX = event.rawX
                    shutterStartLinearZoom = camera?.cameraInfo?.zoomState?.value?.linearZoom ?: 0f
                    shutterDragging = false
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val deltaX = event.rawX - shutterDownRawX
                    if (!shutterDragging && abs(deltaX) > touchSlop) {
                        shutterDragging = true
                        btnCaptureGallery.animate().alpha(0.2f).setDuration(120).start()
                        btnCaptureTips.animate().alpha(0.2f).setDuration(120).start()
                    }
                    if (shutterDragging) {
                        btnShutter.translationX = deltaX.coerceIn(-maxVisualShiftPx, maxVisualShiftPx)
                        val cam = camera
                        if (cam != null) {
                            val nextLinear = (shutterStartLinearZoom + (deltaX / dragSensitivityPx))
                                .coerceIn(0f, 1f)
                            cam.cameraControl.setLinearZoom(nextLinear)
                            cam.cameraInfo.zoomState.value?.zoomRatio?.let { updateZoomBadge(it) }
                        }
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    if (shutterDragging) {
                        resetShutterSlider()
                    } else {
                        view.performClick()
                        takePhoto()
                    }
                    shutterDragging = false
                    true
                }

                MotionEvent.ACTION_CANCEL -> {
                    if (shutterDragging) {
                        resetShutterSlider()
                    }
                    shutterDragging = false
                    true
                }

                else -> false
            }
        }
    }

    private fun resetShutterSlider() {
        btnShutter.animate().translationX(0f).setDuration(180).start()
        btnCaptureGallery.animate().alpha(1f).setDuration(150).start()
        btnCaptureTips.animate().alpha(1f).setDuration(150).start()
        val currentZoom = camera?.cameraInfo?.zoomState?.value?.zoomRatio ?: 1f
        if (currentZoom <= 1.05f) {
            txtZoomBadge.animate()
                .alpha(0f)
                .setStartDelay(500)
                .setDuration(220)
                .withEndAction { txtZoomBadge.visibility = View.GONE }
                .start()
        }
    }

    private fun updateZoomBadge(zoomRatio: Float) {
        txtZoomBadge.animate().cancel()
        txtZoomBadge.alpha = 1f
        txtZoomBadge.visibility = View.VISIBLE
        txtZoomBadge.text = String.format(Locale.US, "%.1fx", zoomRatio)
    }

    private fun focusAt(x: Float, y: Float) {
        val cam = camera ?: return
        val point = previewView.meteringPointFactory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
            .setAutoCancelDuration(3, TimeUnit.SECONDS)
            .build()
        cam.cameraControl.startFocusAndMetering(action)

        focusRing.animate().cancel()
        focusRing.x = previewView.x + x - (focusRing.width / 2f).coerceAtLeast(30f)
        focusRing.y = previewView.y + y - (focusRing.height / 2f).coerceAtLeast(30f)
        focusRing.scaleX = 1.35f
        focusRing.scaleY = 1.35f
        focusRing.alpha = 1f
        focusRing.visibility = View.VISIBLE
        focusRing.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(180)
            .withEndAction {
                focusRing.animate()
                    .alpha(0f)
                    .setStartDelay(450)
                    .setDuration(250)
                    .withEndAction { focusRing.visibility = View.GONE }
                    .start()
            }
            .start()
    }

    private fun updateFlashIcon() {
        val tintColor = if (flashEnabled) Color.parseColor("#FCD34D") else Color.WHITE
        btnFlash.setColorFilter(tintColor)
    }

    private fun checkAndStartCamera() {
        val hasCamera = packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
        if (!hasCamera) {
            mesaj("Cihazda kamera bulunamadı.")
            return
        }
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            startCamera()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()
            val preview = Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }
            imageCapture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build()

            val imageAnalysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                analyzeQuality(imageProxy)
            }

            try {
                cameraProvider.unbindAll()
                camera = cameraProvider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageCapture,
                    imageAnalysis
                )
                camera?.cameraInfo?.zoomState?.observe(this) { state ->
                    if (shutterDragging || state.zoomRatio > 1.05f) {
                        updateZoomBadge(state.zoomRatio)
                    }
                }
            } catch (_: Exception) {
                mesaj("Kamera başlatılamadı.")
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun analyzeQuality(imageProxy: ImageProxy) {
        try {
            val now = SystemClock.elapsedRealtime()
            if (now - lastAnalysisMs < 350L) return
            lastAnalysisMs = now

            val plane = imageProxy.planes.firstOrNull() ?: return
            val buffer = plane.buffer
            val rowStride = plane.rowStride
            val pixelStride = plane.pixelStride
            val width = imageProxy.width
            val height = imageProxy.height

            val startX = width / 4
            val endX = (width * 3) / 4
            val startY = height / 4
            val endY = (height * 3) / 4

            var sumY = 0L
            var count = 0L
            var lapSum = 0.0
            var lapSqSum = 0.0

            var y = startY + 2
            while (y < endY - 2) {
                var x = startX + 2
                while (x < endX - 2) {
                    val c = buffer.get(y * rowStride + x * pixelStride).toInt() and 0xFF
                    val l = buffer.get(y * rowStride + (x - 2) * pixelStride).toInt() and 0xFF
                    val r = buffer.get(y * rowStride + (x + 2) * pixelStride).toInt() and 0xFF
                    val u = buffer.get((y - 2) * rowStride + x * pixelStride).toInt() and 0xFF
                    val d = buffer.get((y + 2) * rowStride + x * pixelStride).toInt() and 0xFF
                    val lap = (4 * c - l - r - u - d).toDouble()

                    sumY += c
                    lapSum += lap
                    lapSqSum += lap * lap
                    count++
                    x += 2
                }
                y += 2
            }

            if (count == 0L) return
            val avgY = sumY.toDouble() / count
            val meanLap = lapSum / count
            val variance = (lapSqSum / count) - (meanLap * meanLap)

            val (lightText, lightColor) = when {
                avgY < 55 -> "Işık: Düşük" to Color.parseColor("#FCA5A5")
                avgY > 215 -> "Işık: Fazla" to Color.parseColor("#FCD34D")
                else -> "Işık: Uygun" to Color.parseColor("#86EFAC")
            }

            val (focusText, focusColor) = when {
                variance < 45 -> "Netlik: Bulanık" to Color.parseColor("#FCA5A5")
                variance < 100 -> "Netlik: Orta" to Color.parseColor("#FCD34D")
                else -> "Netlik: İyi" to Color.parseColor("#86EFAC")
            }

            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                txtLightBadge.text = lightText
                txtLightBadge.setTextColor(lightColor)
                txtFocusBadge.text = focusText
                txtFocusBadge.setTextColor(focusColor)
            }
        } catch (_: Exception) {
        } finally {
            imageProxy.close()
        }
    }

    private fun takePhoto() {
        if (isCapturing) return
        val capture = imageCapture
        if (capture == null) {
            mesaj("Kamera hazır değil, galeriden seçebilirsiniz.")
            return
        }

        isCapturing = true
        btnShutter.isEnabled = false
        val photoFile = File(cacheDir, "capture_${System.currentTimeMillis()}.jpg")
        val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()

        capture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    val viewW = previewView.width.toFloat()
                    val viewH = previewView.height.toFloat()
                    val frameW = guideFrame.width.toFloat()
                    val frameH = guideFrame.height.toFloat()
                    val pLoc = IntArray(2)
                    val gLoc = IntArray(2)
                    previewView.getLocationInWindow(pLoc)
                    guideFrame.getLocationInWindow(gLoc)
                    val leftInView = (gLoc[0] - pLoc[0]).toFloat()
                    val topInView = (gLoc[1] - pLoc[1]).toFloat()

                    lifecycleScope.launch {
                        withContext(Dispatchers.IO) {
                            cropToGuideFrame(photoFile, viewW, viewH, leftInView, topInView, frameW, frameH)
                        }
                        openResultWithUri(Uri.fromFile(photoFile))
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    isCapturing = false
                    btnShutter.isEnabled = true
                    mesaj("Fotoğraf çekilemedi: ${exception.message}")
                }
            }
        )
    }

    private fun cropToGuideFrame(
        photoFile: File,
        viewW: Float,
        viewH: Float,
        leftInView: Float,
        topInView: Float,
        frameW: Float,
        frameH: Float
    ) {
        if (viewW <= 0f || viewH <= 0f || frameW <= 0f || frameH <= 0f) return
        try {
            val raw = BitmapFactory.decodeFile(photoFile.absolutePath) ?: return
            val orientation = ExifInterface(photoFile.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
            val angle = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            val rotated = if (angle == 0f) {
                raw
            } else {
                val matrix = Matrix().apply { postRotate(angle) }
                Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
            }

            val imgW = rotated.width.toFloat()
            val imgH = rotated.height.toFloat()
            val scale = max(viewW / imgW, viewH / imgH)
            val offsetX = (imgW * scale - viewW) / 2f
            val offsetY = (imgH * scale - viewH) / 2f

            val padX = frameW * 0.05f
            val padY = frameH * 0.05f

            val cropX = ((leftInView - padX + offsetX) / scale).toInt().coerceIn(0, rotated.width - 1)
            val cropY = ((topInView - padY + offsetY) / scale).toInt().coerceIn(0, rotated.height - 1)
            val cropW = ((frameW + padX * 2f) / scale).toInt().coerceIn(1, rotated.width - cropX)
            val cropH = ((frameH + padY * 2f) / scale).toInt().coerceIn(1, rotated.height - cropY)

            if (cropW < 100 || cropH < 100) return

            val cropped = Bitmap.createBitmap(rotated, cropX, cropY, cropW, cropH)
            FileOutputStream(photoFile).use { fos ->
                cropped.compress(Bitmap.CompressFormat.JPEG, 92, fos)
            }
        } catch (_: Exception) {
        }
    }

    private fun openResultWithUri(uri: Uri) {
        val intent = Intent(this, ScanResultActivity::class.java).apply {
            putExtra("image_uri", uri.toString())
        }
        startActivity(intent)
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::analysisExecutor.isInitialized) {
            analysisExecutor.shutdown()
        }
    }
}
