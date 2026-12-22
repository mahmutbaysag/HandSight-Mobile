package com.mahmutbaysag.handsightapp

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.mahmutbaysag.handsightapp.data.HandSightDatabase
import com.mahmutbaysag.handsightapp.data.ScanRecord
import com.mahmutbaysag.handsightapp.data.SessionManager
import com.mahmutbaysag.handsightapp.data.ThemeHelper
import com.mahmutbaysag.handsightapp.vision.FindingsRepository
import com.mahmutbaysag.handsightapp.vision.NailClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ScanResultActivity : AppCompatActivity() {

    private var currentBitmap: Bitmap? = null
    private var currentFindingId: String = "SAGLIKLI"
    private var currentTitle: String = ""
    private var currentConfidence: Float = 0f
    private var currentSeverity: String = "DUSUK"
    private var currentDepartment: String = ""
    private var currentDescription: String = ""
    private var currentDate: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.applyTheme(this)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_scan_result)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.resultRoot)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val imgPreview = findViewById<ImageView>(R.id.imgResultPreview)
        val txtDate = findViewById<TextView>(R.id.txtResultDate)
        val txtInferenceInfo = findViewById<TextView>(R.id.txtInferenceInfo)
        val txtOverallStatus = findViewById<TextView>(R.id.txtOverallStatus)
        val txtTitle = findViewById<TextView>(R.id.txtFindingTitle)
        val txtSeverity = findViewById<TextView>(R.id.txtFindingSeverity)
        val txtConfidence = findViewById<TextView>(R.id.txtFindingConfidence)
        val txtDepartment = findViewById<TextView>(R.id.txtFindingDepartment)
        val txtDescription = findViewById<TextView>(R.id.txtFindingDescription)
        val txtLowDataWarning = findViewById<TextView>(R.id.txtLowDataWarning)
        val btnSaveHistory = findViewById<MaterialButton>(R.id.btnSaveHistory)

        findViewById<ImageButton>(R.id.btnResultBack).setOnClickListener {
            finish()
        }

        findViewById<ImageButton>(R.id.btnShareResult).setOnClickListener {
            val shareText = "$currentTitle - Görsel Benzerlik: %${(currentConfidence * 100).toInt()}\n" +
                "$currentDepartment\n\n$currentDescription\n\n${getString(R.string.disclaimer_non_diagnostic)}"
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, shareText)
            }
            startActivity(Intent.createChooser(intent, getString(R.string.result_title)))
        }

        val scanId = intent.getIntExtra("scan_id", -1)
        val imageUriStr = intent.getStringExtra("image_uri")

        if (scanId != -1) {
            btnSaveHistory.visibility = View.GONE
            lifecycleScope.launch {
                val record = HandSightDatabase.getInstance(this@ScanResultActivity).scanDao().taramaGetir(scanId)
                if (record != null) {
                    currentTitle = record.bulguAdi
                    currentConfidence = record.guven
                    currentDepartment = record.bolum
                    currentDescription = record.aciklama
                    currentSeverity = record.onem
                    currentDate = record.tarih

                    txtDate.text = record.tarih
                    txtTitle.text = record.bulguAdi
                    txtConfidence.text = "Görsel Benzerlik: %${(record.guven * 100).toInt()}"
                    txtDepartment.text = record.bolum
                    txtDescription.text = record.aciklama
                    applySeverityBadge(txtOverallStatus, txtSeverity, record.onem, record.bulguId)

                    if (record.goruntuYolu.isNotEmpty()) {
                        val file = File(record.goruntuYolu)
                        if (file.exists()) {
                            BitmapFactory.decodeFile(file.absolutePath)?.let {
                                imgPreview.setImageBitmap(it)
                            }
                        }
                    }
                }
            }
        } else if (imageUriStr != null) {
            val uri = Uri.parse(imageUriStr)
            currentDate = SimpleDateFormat("dd MMMM yyyy, HH:mm", Locale("tr", "TR")).format(Date())
            txtDate.text = currentDate
            btnSaveHistory.isEnabled = false

            lifecycleScope.launch {
                val bitmap = withContext(Dispatchers.IO) { loadBitmap(uri) }
                if (bitmap == null) {
                    Toast.makeText(this@ScanResultActivity, "Görüntü yüklenemedi.", Toast.LENGTH_SHORT).show()
                    finish()
                    return@launch
                }

                currentBitmap = bitmap
                imgPreview.setImageBitmap(bitmap)

                val result = withContext(Dispatchers.Default) {
                    val classifier = NailClassifier(this@ScanResultActivity)
                    val res = classifier.classify(bitmap, centerCropRatio = 1.0f)
                    classifier.close()
                    res
                }

                val repo = FindingsRepository(this@ScanResultActivity)
                val top = result.topPrediction
                val finding = repo.getFinding(top.labelId)
                val isLowConfidence = top.confidence < 0.50f && top.labelId != "SAGLIKLI"

                findViewById<View>(R.id.cardDebugCompare).visibility = View.GONE

                if (isLowConfidence) {
                    currentFindingId = "BELIRSIZ"
                    currentConfidence = top.confidence
                    currentTitle = "Belirgin Bulgu Saptanmadı"
                    currentSeverity = "DUSUK"
                    currentDepartment = "Önerilen Bölüm: Gerekirse Yeniden Çekim / Genel Kontrol"
                    currentDescription = "Model güveni düşük (%${(top.confidence * 100).toInt()}). Daha net sonuç için tek tırnağı aydınlık bir ortamda, arka planı sade tutarak yakından çekin."
                } else {
                    currentFindingId = top.labelId
                    currentConfidence = top.confidence
                    currentTitle = finding?.displayName ?: top.labelId
                    currentSeverity = finding?.severity ?: "DUSUK"
                    currentDepartment = if (finding != null && finding.departments.isNotEmpty()) {
                        "Önerilen Bölüm: ${finding.departments.joinToString(", ")}"
                    } else {
                        "Önerilen Bölüm: Genel Kontrol"
                    }
                    currentDescription = finding?.description ?: getString(R.string.disclaimer_non_diagnostic)
                }

                txtInferenceInfo.text = "Cihaz İçi Analiz (${result.inferenceTimeMs} ms)"
                txtTitle.text = currentTitle
                txtConfidence.text = "Görsel Benzerlik: %${(currentConfidence * 100).toInt()}"
                txtDepartment.text = currentDepartment
                txtDescription.text = currentDescription
                applySeverityBadge(txtOverallStatus, txtSeverity, currentSeverity, currentFindingId)

                val secondConf = result.top3.getOrNull(1)?.confidence ?: 0f
                if (isLowConfidence) {
                    txtLowDataWarning.visibility = View.VISIBLE
                    txtLowDataWarning.text = "Düşük güven (%${(top.confidence * 100).toInt()}). En yakın aday: ${finding?.displayName ?: top.labelId}. Tek tırnağı daha yakından çekmeyi deneyin."
                } else if (currentConfidence < 0.70f || (currentConfidence - secondConf) < 0.15f) {
                    txtLowDataWarning.visibility = View.VISIBLE
                    txtLowDataWarning.text = "Emin değilim (güven: %${(currentConfidence * 100).toInt()}). Tek tırnağı daha yakından ve iyi ışıkta çekmeyi deneyin."
                } else if (finding?.lowDataWarning == true) {
                    txtLowDataWarning.visibility = View.VISIBLE
                    txtLowDataWarning.text = "Not: Bu sınıfın eğitim verisi sınırlıdır; sonuç kesin değildir, hekim değerlendirmesi önerilir."
                }

                btnSaveHistory.isEnabled = true
            }
        }

        btnSaveHistory.setOnClickListener {
            val userId = SessionManager(this).getUserId()
            if (userId == -1) {
                Toast.makeText(this, "Oturum bulunamadı.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            lifecycleScope.launch {
                val savedPath = withContext(Dispatchers.IO) { saveBitmapLocally(currentBitmap) }
                val record = ScanRecord(
                    userId = userId,
                    tarih = currentDate,
                    bulguId = currentFindingId,
                    bulguAdi = currentTitle,
                    guven = currentConfidence,
                    onem = currentSeverity,
                    bolum = currentDepartment,
                    aciklama = currentDescription,
                    goruntuYolu = savedPath
                )
                HandSightDatabase.getInstance(this@ScanResultActivity).scanDao().taramaEkle(record)
                Toast.makeText(this@ScanResultActivity, "Tarama geçmişe kaydedildi.", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }

    private fun applySeverityBadge(overall: TextView, badge: TextView, severity: String, findingId: String) {
        if (findingId == "SAGLIKLI" || findingId == "BELIRSIZ") {
            overall.text = if (findingId == "SAGLIKLI") getString(R.string.status_no_findings) else "DÜŞÜK GÜVEN"
            overall.setBackgroundResource(R.drawable.bg_pill_success)
            overall.setTextColor(ThemeHelper.resolveColor(this, R.attr.hsSuccessText))
            badge.text = if (findingId == "SAGLIKLI") "BULGU YOK" else "BELİRSİZ"
            badge.setBackgroundResource(R.drawable.bg_pill_success)
            badge.setTextColor(ThemeHelper.resolveColor(this, R.attr.hsSuccessText))
            return
        }
        val label = when (severity) {
            "YUKSEK" -> "YÜKSEK ÖNEM"
            "ORTA" -> "ORTA ÖNEM"
            else -> "DÜŞÜK ÖNEM"
        }
        overall.text = label
        badge.text = label
        overall.setBackgroundResource(R.drawable.bg_pill_warning)
        overall.setTextColor(ThemeHelper.resolveColor(this, R.attr.hsWarningText))
        badge.setBackgroundResource(R.drawable.bg_pill_warning)
        badge.setTextColor(ThemeHelper.resolveColor(this, R.attr.hsWarningText))
    }

    private fun loadBitmap(uri: Uri): Bitmap? {
        return try {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            var sampleSize = 1
            while (options.outWidth / sampleSize > 1024 || options.outHeight / sampleSize > 1024) {
                sampleSize *= 2
            }
            options.inJustDecodeBounds = false
            options.inSampleSize = sampleSize
            options.inPreferredConfig = Bitmap.Config.ARGB_8888
            val decoded = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                ?: return null
            val orientation = contentResolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
            val angle = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (angle == 0f) {
                decoded
            } else {
                val matrix = Matrix().apply { postRotate(angle) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun saveBitmapLocally(bitmap: Bitmap?): String {
        if (bitmap == null) return ""
        return try {
            val dir = File(filesDir, "scans").apply { mkdirs() }
            val outFile = File(dir, "scan_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, fos)
            }
            outFile.absolutePath
        } catch (_: Exception) {
            ""
        }
    }
}
