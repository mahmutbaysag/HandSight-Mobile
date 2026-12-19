package com.mahmutbaysag.handsightapp

import android.content.Intent
import android.os.Bundle
import android.widget.ImageButton
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class CameraCaptureActivity : AppCompatActivity() {

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            startActivity(Intent(this, ScanResultActivity::class.java))
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_camera_capture)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.cameraRoot)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        findViewById<ImageButton>(R.id.btnCaptureBack).setOnClickListener {
            finish()
        }

        findViewById<ImageButton>(R.id.btnFlash).setOnClickListener {
            Toast.makeText(this, "Flaş CameraX entegrasyonunda aktif olacaktır.", Toast.LENGTH_SHORT).show()
        }

        findViewById<ImageButton>(R.id.btnCaptureGallery).setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        findViewById<ImageButton>(R.id.btnShutter).setOnClickListener {
            startActivity(Intent(this, ScanResultActivity::class.java))
            finish()
        }

        findViewById<ImageButton>(R.id.btnCaptureTips).setOnClickListener {
            Toast.makeText(this, getString(R.string.capture_tips_msg), Toast.LENGTH_LONG).show()
        }
    }
}
