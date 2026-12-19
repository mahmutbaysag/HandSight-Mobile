package com.mahmutbaysag.handsightapp

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView

class MainActivity : AppCompatActivity() {

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            openScanResult()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0)
            insets
        }

        val tabHome = findViewById<View>(R.id.tabHome)
        val tabHistory = findViewById<View>(R.id.tabHistory)
        val tabSettings = findViewById<View>(R.id.tabSettings)
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNav)

        bottomNav.setOnItemSelectedListener { item ->
            tabHome.visibility = if (item.itemId == R.id.nav_home) View.VISIBLE else View.GONE
            tabHistory.visibility = if (item.itemId == R.id.nav_history) View.VISIBLE else View.GONE
            tabSettings.visibility = if (item.itemId == R.id.nav_settings) View.VISIBLE else View.GONE
            true
        }

        findViewById<MaterialButton>(R.id.btnOpenCamera).setOnClickListener {
            startActivity(Intent(this, CameraCaptureActivity::class.java))
        }

        findViewById<MaterialButton>(R.id.btnPickGallery).setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        findViewById<MaterialCardView>(R.id.cardRecent1).setOnClickListener {
            openScanResult()
        }

        findViewById<MaterialCardView>(R.id.cardRecent2).setOnClickListener {
            openScanResult()
        }

        findViewById<MaterialButton>(R.id.btnViewSampleResult).setOnClickListener {
            openScanResult()
        }
    }

    private fun openScanResult() {
        startActivity(Intent(this, ScanResultActivity::class.java))
    }
}
