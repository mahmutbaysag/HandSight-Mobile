package com.mahmutbaysag.handsightapp

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton
import com.mahmutbaysag.handsightapp.data.ThemeHelper
import com.mahmutbaysag.handsightapp.data.mesaj
import com.mahmutbaysag.handsightapp.vision.FindingsRepository

class FindingDetailActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.applyTheme(this)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_finding_detail)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.guideDetailRoot)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val findingId = intent.getStringExtra("finding_id").orEmpty()
        val finding = FindingsRepository(this).getFinding(findingId)
        if (finding == null) {
            mesaj("Bulgu bilgisi bulunamadı.")
            finish()
            return
        }

        findViewById<ImageButton>(R.id.btnDetailBack).setOnClickListener {
            finish()
        }

        val clinicsText = if (finding.departments.isNotEmpty()) {
            finding.departments.joinToString(", ")
        } else {
            "Genel Kontrol"
        }

        findViewById<ImageButton>(R.id.btnDetailShare).setOnClickListener {
            val shareText = "${finding.displayName}\n" +
                "Önerilen Bölüm: $clinicsText\n\n" +
                "${finding.description}\n\n${getString(R.string.disclaimer_non_diagnostic)}"
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, shareText)
            }
            startActivity(Intent.createChooser(intent, finding.displayName))
        }

        findViewById<TextView>(R.id.txtDetailTitle).text = finding.displayName
        findViewById<TextView>(R.id.txtDetailSubtitle).text = finding.description
        findViewById<TextView>(R.id.txtDetailAppearance).text = finding.appearance.ifBlank { finding.description }
        findViewById<TextView>(R.id.txtDetailCauses).text = finding.possibleCauses.ifBlank { finding.description }
        findViewById<TextView>(R.id.txtDetailWhenDoctor).text = finding.whenToSeeDoctor.ifBlank {
            "Şikayetiniz devam ediyorsa veya artış gösteriyorsa bir hekime başvurmanız önerilir."
        }

        val badge = findViewById<TextView>(R.id.txtDetailBadge)
        when (finding.severity) {
            "YUKSEK" -> {
                badge.text = "YÜKSEK ÖNEM"
                badge.setBackgroundResource(R.drawable.bg_pill_error)
                badge.setTextColor(ThemeHelper.resolveColor(this, R.attr.hsErrorText))
            }
            "ORTA" -> {
                badge.text = "ORTA ÖNEM"
                badge.setBackgroundResource(R.drawable.bg_pill_warning)
                badge.setTextColor(ThemeHelper.resolveColor(this, R.attr.hsWarningText))
            }
            else -> {
                badge.text = "DÜŞÜK ÖNEM"
                badge.setBackgroundResource(R.drawable.bg_pill_primary)
                badge.setTextColor(ThemeHelper.resolveColor(this, R.attr.hsPrimaryDark))
            }
        }

        val clinicsContainer = findViewById<LinearLayout>(R.id.detailClinicsContainer)
        clinicsContainer.removeAllViews()
        val density = resources.displayMetrics.density
        val depts = if (finding.departments.isNotEmpty()) finding.departments else listOf("Genel Kontrol")
        for (dept in depts) {
            val pill = TextView(this).apply {
                text = dept
                setBackgroundResource(R.drawable.bg_pill_primary)
                setTextColor(ThemeHelper.resolveColor(this@FindingDetailActivity, R.attr.hsPrimaryDark))
                textSize = 12f
                setPadding((14 * density).toInt(), (7 * density).toInt(), (14 * density).toInt(), (7 * density).toInt())
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginEnd = (8 * density).toInt()
                }
            }
            clinicsContainer.addView(pill)
        }

        findViewById<View>(R.id.txtDetailLowData).visibility = if (finding.lowDataWarning) View.VISIBLE else View.GONE
        findViewById<View>(R.id.cardDetailEmergency).visibility = if (finding.severity == "YUKSEK") View.VISIBLE else View.GONE

        findViewById<MaterialButton>(R.id.btnDetailStartScan).setOnClickListener {
            startActivity(Intent(this, CameraCaptureActivity::class.java))
        }
    }
}
