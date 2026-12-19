package com.mahmutbaysag.handsightapp

import android.content.Intent
import android.os.Bundle
import android.widget.ImageButton
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton

class ScanResultActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_scan_result)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.resultRoot)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        findViewById<ImageButton>(R.id.btnResultBack).setOnClickListener {
            finish()
        }

        findViewById<ImageButton>(R.id.btnShareResult).setOnClickListener {
            val shareText = "${getString(R.string.sample_finding_title)} - ${getString(R.string.sample_finding_conf)}\n" +
                "${getString(R.string.sample_finding_dept)}\n\n${getString(R.string.disclaimer_non_diagnostic)}"
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, shareText)
            }
            startActivity(Intent.createChooser(intent, getString(R.string.result_title)))
        }

        findViewById<MaterialButton>(R.id.btnSaveHistory).setOnClickListener {
            Toast.makeText(this, getString(R.string.msg_saved_toast), Toast.LENGTH_SHORT).show()
            finish()
        }
    }
}
