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
import android.widget.ScrollView
import android.widget.TextView
import com.mahmutbaysag.handsightapp.data.mesaj
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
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
    private var currentTop3Summary: String = ""
    private var currentNote: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.applyTheme(this)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_scan_result)
        val scrollView = findViewById<ScrollView>(R.id.resultScrollView)
        val resultBottomBar = findViewById<View>(R.id.resultBottomBar)
        val cardScanNote = findViewById<View>(R.id.cardScanNote)
        val editScanNote = findViewById<TextInputEditText>(R.id.editScanNote)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.resultRoot)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, maxOf(systemBars.bottom, ime.bottom))
            resultBottomBar.visibility = if (imeVisible) View.GONE else View.VISIBLE
            if (imeVisible && editScanNote.hasFocus()) {
                scrollView.post {
                    scrollView.smoothScrollTo(0, cardScanNote.bottom)
                }
            }
            insets
        }

        editScanNote.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                scrollView.postDelayed({
                    scrollView.smoothScrollTo(0, cardScanNote.bottom)
                }, 220)
            }
        }

        val imgPreview = findViewById<ImageView>(R.id.imgResultPreview)
        val txtDate = findViewById<TextView>(R.id.txtResultDate)
        val txtInferenceInfo = findViewById<TextView>(R.id.txtInferenceInfo)
        val txtOverallStatus = findViewById<TextView>(R.id.txtOverallStatus)
        val txtTitle = findViewById<TextView>(R.id.txtFindingTitle)
        val progressSimilarity = findViewById<CircularProgressIndicator>(R.id.progressSimilarity)
        val txtRingPercent = findViewById<TextView>(R.id.txtRingPercent)
        val txtDepartmentLabel = findViewById<TextView>(R.id.txtDepartmentLabel)
        val txtDepartment = findViewById<TextView>(R.id.txtFindingDepartment)
        val txtDescription = findViewById<TextView>(R.id.txtFindingDescription)
        val txtLowDataWarning = findViewById<TextView>(R.id.txtLowDataWarning)
        val cardTop3 = findViewById<View>(R.id.cardTop3)
        val layoutScanNote = findViewById<TextInputLayout>(R.id.layoutScanNote)
        val txtSavedNote = findViewById<TextView>(R.id.txtSavedNote)
        val cardEmergency = findViewById<View>(R.id.cardEmergencyWarning)
        val btnNewScan = findViewById<MaterialButton>(R.id.btnNewScan)
        val btnSaveHistory = findViewById<MaterialButton>(R.id.btnSaveHistory)
        val btnShareResult = findViewById<ImageButton>(R.id.btnShareResult)
        btnShareResult.isEnabled = false

        val top3Rows = listOf(
            Top3Row(
                findViewById(R.id.txtTop3Name1),
                findViewById(R.id.txtTop3Pct1),
                findViewById(R.id.barTop3_1)
            ),
            Top3Row(
                findViewById(R.id.txtTop3Name2),
                findViewById(R.id.txtTop3Pct2),
                findViewById(R.id.barTop3_2)
            ),
            Top3Row(
                findViewById(R.id.txtTop3Name3),
                findViewById(R.id.txtTop3Pct3),
                findViewById(R.id.barTop3_3)
            )
        )

        btnNewScan.setOnClickListener {
            startActivity(Intent(this, CameraCaptureActivity::class.java))
            finish()
        }

        findViewById<ImageButton>(R.id.btnResultBack).setOnClickListener {
            finish()
        }

        btnShareResult.setOnClickListener {
            val activeNote = if (currentNote.isNotBlank()) currentNote else editScanNote.text?.toString()?.trim().orEmpty()
            val noteSection = if (activeNote.isNotBlank()) "\nNot: $activeNote" else ""
            val shareText = "$currentTitle - Görsel Benzerlik: %${(currentConfidence * 100).toInt()}\n" +
                "$currentDepartment$noteSection\n\n$currentDescription\n\n${getString(R.string.disclaimer_non_diagnostic)}"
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
            (btnNewScan.layoutParams as? android.widget.LinearLayout.LayoutParams)?.marginEnd = 0
            lifecycleScope.launch {
                val record = HandSightDatabase.getInstance(this@ScanResultActivity).scanDao().taramaGetir(scanId)
                if (record != null) {
                    currentTitle = record.bulguAdi
                    currentConfidence = record.guven
                    currentDepartment = record.bolum
                    currentDescription = record.aciklama
                    currentSeverity = record.onem
                    currentDate = record.tarih
                    currentTop3Summary = record.top3Ozeti
                    currentNote = record.notMetni

                    val pct = (record.guven * 100).toInt()
                    txtDate.text = record.tarih
                    txtTitle.text = record.bulguAdi
                    txtRingPercent.text = "%$pct"
                    progressSimilarity.progress = pct
                    txtInferenceInfo.text = "Kayıtlı Tarama"
                    txtDepartmentLabel.text = if (record.bolum.startsWith("Önerilen Bölüm:")) "Önerilen Bölüm" else "Öneri"
                    txtDepartment.text = record.bolum.removePrefix("Önerilen Bölüm:").trim()
                    txtDescription.text = record.aciklama
                    applySeverityBadge(txtOverallStatus, record.onem, record.bulguId)
                    cardEmergency.visibility =
                        if (record.onem == "YUKSEK" && record.bulguId != "SAGLIKLI" && record.bulguId != "BELIRSIZ") {
                            View.VISIBLE
                        } else {
                            View.GONE
                        }

                    val repo = FindingsRepository(this@ScanResultActivity)
                    val savedTop3 = parseTop3(record.top3Ozeti)
                    if (savedTop3.isNotEmpty()) {
                        cardTop3.visibility = View.VISIBLE
                        for (i in top3Rows.indices) {
                            val row = top3Rows[i]
                            val pred = savedTop3.getOrNull(i)
                            if (pred != null) {
                                val predPct = (pred.confidence * 100).toInt()
                                row.nameText.text = repo.getFinding(pred.labelId)?.displayName ?: pred.labelId
                                row.percentText.text = "%$predPct"
                                row.progressBar.progress = predPct
                            }
                        }
                    }

                    layoutScanNote.visibility = View.GONE
                    if (record.notMetni.isNotBlank()) {
                        cardScanNote.visibility = View.VISIBLE
                        txtSavedNote.visibility = View.VISIBLE
                        txtSavedNote.text = record.notMetni
                    } else {
                        cardScanNote.visibility = View.GONE
                    }

                    if (record.goruntuYolu.isNotEmpty()) {
                        val file = File(record.goruntuYolu)
                        if (file.exists()) {
                            BitmapFactory.decodeFile(file.absolutePath)?.let {
                                imgPreview.setImageBitmap(it)
                            }
                        }
                    }
                    btnShareResult.isEnabled = true
                }
            }
        } else if (imageUriStr != null) {
            val uri = Uri.parse(imageUriStr)
            currentDate = SimpleDateFormat("dd MMMM yyyy, HH:mm", Locale.forLanguageTag("tr-TR")).format(Date())
            txtDate.text = currentDate
            btnSaveHistory.isEnabled = false

            lifecycleScope.launch {
                val bitmap = withContext(Dispatchers.IO) {
                    val loaded = loadBitmap(uri)
                    if (uri.scheme == "file" && uri.path != null) {
                        val tempFile = File(uri.path!!)
                        if (tempFile.parentFile == cacheDir && tempFile.name.startsWith("capture_")) {
                            tempFile.delete()
                        }
                    }
                    loaded
                }
                if (bitmap == null) {
                    mesaj("Görüntü yüklenemedi.")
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


                if (isLowConfidence) {
                    currentFindingId = "BELIRSIZ"
                    currentConfidence = top.confidence
                    currentTitle = "Belirgin Bulgu Saptanmadı"
                    currentSeverity = "DUSUK"
                    currentDepartment = "Yeniden çekim önerilir; şikayetiniz varsa genel kontrol yaptırabilirsiniz."
                    currentDescription = "Model güveni düşük (%${(top.confidence * 100).toInt()}). Daha net sonuç için tek tırnağı aydınlık bir ortamda, arka planı sade tutarak yakından çekin."
                } else {
                    currentFindingId = top.labelId
                    currentConfidence = top.confidence
                    currentTitle = finding?.displayName ?: top.labelId
                    currentSeverity = finding?.severity ?: "DUSUK"
                    currentDepartment = if (finding != null && finding.departments.isNotEmpty()) {
                        "Önerilen Bölüm: ${finding.departments.joinToString(", ")}"
                    } else if (top.labelId == "SAGLIKLI") {
                        "Şu an için ek bir bölüm yönlendirmesi bulunmuyor."
                    } else {
                        "Genel kontrol için hekime danışabilirsiniz."
                    }
                    currentDescription = finding?.description ?: getString(R.string.disclaimer_non_diagnostic)
                }

                val pct = (currentConfidence * 100).toInt()
                val hasDepartment = !isLowConfidence && finding != null && finding.departments.isNotEmpty()
                txtInferenceInfo.text = "Cihaz İçi • ${result.inferenceTimeMs} ms"
                txtTitle.text = currentTitle
                txtRingPercent.text = "%$pct"
                progressSimilarity.progress = pct
                txtDepartmentLabel.text = if (hasDepartment) "Önerilen Bölüm" else "Öneri"
                txtDepartment.text = currentDepartment.removePrefix("Önerilen Bölüm:").trim()
                txtDescription.text = currentDescription
                applySeverityBadge(txtOverallStatus, currentSeverity, currentFindingId)
                cardEmergency.visibility =
                    if (currentSeverity == "YUKSEK" && currentFindingId != "SAGLIKLI" && currentFindingId != "BELIRSIZ") {
                        View.VISIBLE
                    } else {
                        View.GONE
                    }

                currentTop3Summary = result.top3.joinToString("|") {
                    "${it.labelId}:${String.format(Locale.US, "%.4f", it.confidence)}"
                }

                cardTop3.visibility = View.VISIBLE
                for (i in top3Rows.indices) {
                    val row = top3Rows[i]
                    val pred = result.top3.getOrNull(i)
                    if (pred != null) {
                        val predPct = (pred.confidence * 100).toInt()
                        row.nameText.text = repo.getFinding(pred.labelId)?.displayName ?: pred.labelId
                        row.percentText.text = "%$predPct"
                        row.progressBar.progress = predPct
                    }
                }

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
                btnShareResult.isEnabled = true
            }
        }

        btnSaveHistory.setOnClickListener {
            val userId = SessionManager(this).getUserId()
            if (userId == -1) {
                mesaj("Oturum bulunamadı.")
                return@setOnClickListener
            }

            val userNote = editScanNote.text?.toString()?.trim().orEmpty()
            btnSaveHistory.isEnabled = false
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
                    goruntuYolu = savedPath,
                    top3Ozeti = currentTop3Summary,
                    notMetni = userNote
                )
                HandSightDatabase.getInstance(this@ScanResultActivity).scanDao().taramaEkle(record)
                mesaj("Tarama geçmişe kaydedildi.")
                finish()
            }
        }
    }

    private data class Top3Row(
        val nameText: TextView,
        val percentText: TextView,
        val progressBar: LinearProgressIndicator
    )

    private data class SavedPrediction(
        val labelId: String,
        val confidence: Float
    )

    private fun parseTop3(summary: String): List<SavedPrediction> {
        val list = mutableListOf<SavedPrediction>()
        if (summary.isBlank()) return list
        for (entry in summary.split("|")) {
            val parts = entry.split(":")
            if (parts.size == 2) {
                val conf = parts[1].toFloatOrNull()
                if (conf != null) {
                    list.add(SavedPrediction(parts[0], conf))
                }
            }
        }
        return list
    }

    private fun applySeverityBadge(overall: TextView, severity: String, findingId: String) {
        if (findingId == "SAGLIKLI" || findingId == "BELIRSIZ") {
            overall.text = if (findingId == "SAGLIKLI") "BULGU YOK" else "BELİRSİZ"
            overall.setBackgroundResource(R.drawable.bg_pill_success)
            overall.setTextColor(ThemeHelper.resolveColor(this, R.attr.hsSuccessText))
            return
        }
        val label = when (severity) {
            "YUKSEK" -> "YÜKSEK ÖNEM"
            "ORTA" -> "ORTA ÖNEM"
            else -> "DÜŞÜK ÖNEM"
        }
        overall.text = label
        if (severity == "YUKSEK") {
            overall.setBackgroundResource(R.drawable.bg_pill_error)
            overall.setTextColor(ThemeHelper.resolveColor(this, R.attr.hsErrorText))
        } else {
            overall.setBackgroundResource(R.drawable.bg_pill_warning)
            overall.setTextColor(ThemeHelper.resolveColor(this, R.attr.hsWarningText))
        }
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
