package com.mahmutbaysag.handsightapp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.widget.ImageButton
import com.mahmutbaysag.handsightapp.data.mesaj
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.mahmutbaysag.handsightapp.data.ThemeHelper
import java.io.File

class CameraCaptureActivity : AppCompatActivity() {

    private lateinit var previewView: PreviewView
    private var imageCapture: ImageCapture? = null
    private var camera: Camera? = null
    private var flashEnabled = false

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

        previewView = findViewById(R.id.previewView)

        findViewById<ImageButton>(R.id.btnCaptureBack).setOnClickListener {
            finish()
        }

        findViewById<ImageButton>(R.id.btnFlash).setOnClickListener {
            val cam = camera
            if (cam == null || !cam.cameraInfo.hasFlashUnit()) {
                mesaj("Bu cihazda flaş kullanılamıyor.")
                return@setOnClickListener
            }
            flashEnabled = !flashEnabled
            cam.cameraControl.enableTorch(flashEnabled)
            mesaj(if (flashEnabled) "Flaş açıldı" else "Flaş kapatıldı")
        }

        findViewById<ImageButton>(R.id.btnCaptureGallery).setOnClickListener {
            pickImageLauncher.launch(arrayOf("image/*"))
        }

        findViewById<ImageButton>(R.id.btnShutter).setOnClickListener {
            takePhoto()
        }

        findViewById<ImageButton>(R.id.btnCaptureTips).setOnClickListener {
            mesaj(getString(R.string.capture_tips_msg), uzun = true)
        }

        checkAndStartCamera()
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

            try {
                cameraProvider.unbindAll()
                camera = cameraProvider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageCapture
                )
            } catch (_: Exception) {
                mesaj("Kamera başlatılamadı.")
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun takePhoto() {
        val capture = imageCapture
        if (capture == null) {
            mesaj("Kamera hazır değil, galeriden seçebilirsiniz.")
            return
        }

        val photoFile = File(cacheDir, "capture_${System.currentTimeMillis()}.jpg")
        val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()

        capture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    openResultWithUri(Uri.fromFile(photoFile))
                }

                override fun onError(exception: ImageCaptureException) {
                    mesaj("Fotoğraf çekilemedi: ${exception.message}")
                }
            }
        )
    }

    private fun openResultWithUri(uri: Uri) {
        val intent = Intent(this, ScanResultActivity::class.java).apply {
            putExtra("image_uri", uri.toString())
        }
        startActivity(intent)
        finish()
    }
}
