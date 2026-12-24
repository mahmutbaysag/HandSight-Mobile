package com.mahmutbaysag.handsightapp

import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.mahmutbaysag.handsightapp.data.HandSightDatabase
import com.mahmutbaysag.handsightapp.data.ScanRecord
import com.mahmutbaysag.handsightapp.data.ThemeHelper
import com.mahmutbaysag.handsightapp.data.mesaj
import kotlinx.coroutines.launch
import java.io.File

class ScanCompareActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.applyTheme(this)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_scan_compare)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.compareRoot)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        findViewById<ImageButton>(R.id.btnCompareBack).setOnClickListener {
            finish()
        }

        val id1 = intent.getIntExtra("scan_id_1", -1)
        val id2 = intent.getIntExtra("scan_id_2", -1)
        if (id1 == -1 || id2 == -1) {
            mesaj("Karşılaştırılacak kayıtlar bulunamadı.")
            finish()
            return
        }

        lifecycleScope.launch {
            val dao = HandSightDatabase.getInstance(this@ScanCompareActivity).scanDao()
            val s1 = dao.taramaGetir(id1)
            val s2 = dao.taramaGetir(id2)
            if (s1 == null || s2 == null) {
                mesaj("Kayıtlardan biri bulunamadı.")
                finish()
                return@launch
            }

            val older = if (s1.id <= s2.id) s1 else s2
            val newer = if (s1.id <= s2.id) s2 else s1

            bindSide(
                older,
                findViewById(R.id.imgCompareA),
                findViewById(R.id.txtCompareDateA),
                findViewById(R.id.txtCompareTitleA),
                findViewById(R.id.txtCompareConfA),
                findViewById(R.id.txtCompareBadgeA),
                findViewById(R.id.txtCompareNoteA)
            )
            bindSide(
                newer,
                findViewById(R.id.imgCompareB),
                findViewById(R.id.txtCompareDateB),
                findViewById(R.id.txtCompareTitleB),
                findViewById(R.id.txtCompareConfB),
                findViewById(R.id.txtCompareBadgeB),
                findViewById(R.id.txtCompareNoteB)
            )

            val pctA = (older.guven * 100).toInt()
            val pctB = (newer.guven * 100).toInt()
            val diff = pctB - pctA

            val summaryText = if (older.bulguId == newer.bulguId) {
                "Her iki taramada da aynı görsel bulgu (${newer.bulguAdi}) öne çıktı."
            } else {
                "En yüksek eşleşen bulgu \"${older.bulguAdi}\" yerine \"${newer.bulguAdi}\" olarak değişti."
            }
            findViewById<TextView>(R.id.txtCompareSummary).text = summaryText

            val deltaText = when {
                diff > 0 -> "Görsel benzerlik değişimi: +$diff puan (%$pctA → %$pctB)"
                diff < 0 -> "Görsel benzerlik değişimi: $diff puan (%$pctA → %$pctB)"
                else -> "Görsel benzerlik oranı değişmedi (%$pctB)"
            }
            findViewById<TextView>(R.id.txtCompareDelta).text = deltaText
        }
    }

    private fun bindSide(
        scan: ScanRecord,
        img: ImageView,
        txtDate: TextView,
        txtTitle: TextView,
        txtConf: TextView,
        txtBadge: TextView,
        txtNote: TextView
    ) {
        txtDate.text = scan.tarih
        txtTitle.text = scan.bulguAdi
        txtConf.text = "%${(scan.guven * 100).toInt()}"

        if (scan.bulguId == "SAGLIKLI" || scan.bulguId == "BELIRSIZ") {
            txtBadge.text = if (scan.bulguId == "SAGLIKLI") "BULGU YOK" else "BELİRSİZ"
            txtBadge.setBackgroundResource(R.drawable.bg_pill_success)
            txtBadge.setTextColor(ThemeHelper.resolveColor(this, R.attr.hsSuccessText))
        } else if (scan.onem == "YUKSEK") {
            txtBadge.text = "YÜKSEK ÖNEM"
            txtBadge.setBackgroundResource(R.drawable.bg_pill_error)
            txtBadge.setTextColor(ThemeHelper.resolveColor(this, R.attr.hsErrorText))
        } else {
            txtBadge.text = if (scan.onem == "ORTA") "ORTA ÖNEM" else "DÜŞÜK ÖNEM"
            txtBadge.setBackgroundResource(R.drawable.bg_pill_warning)
            txtBadge.setTextColor(ThemeHelper.resolveColor(this, R.attr.hsWarningText))
        }

        if (scan.notMetni.isNotBlank()) {
            txtNote.visibility = View.VISIBLE
            txtNote.text = "Not: ${scan.notMetni}"
        } else {
            txtNote.visibility = View.GONE
        }

        if (scan.goruntuYolu.isNotEmpty()) {
            val file = File(scan.goruntuYolu)
            if (file.exists()) {
                BitmapFactory.decodeFile(file.absolutePath)?.let {
                    img.setImageBitmap(it)
                }
            }
        }
    }
}
