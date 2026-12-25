package com.mahmutbaysag.handsightapp

import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.ChipGroup
import com.google.android.material.textfield.TextInputEditText
import com.mahmutbaysag.handsightapp.data.HandSightDatabase
import com.mahmutbaysag.handsightapp.data.ScanRecord
import com.mahmutbaysag.handsightapp.data.SessionManager
import com.mahmutbaysag.handsightapp.data.ThemeHelper
import com.mahmutbaysag.handsightapp.data.mesaj
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

class HistoryFragment : Fragment() {

    private lateinit var historyContainer: LinearLayout
    private lateinit var txtCompareHint: TextView
    private lateinit var txtHistorySummary: TextView
    private lateinit var btnToggleCompare: MaterialButton

    private var allScans: List<ScanRecord> = emptyList()
    private var currentQuery: String = ""
    private var currentFilter: String = "ALL"
    private var compareMode: Boolean = false
    private val selectedCompareIds = mutableListOf<Int>()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_history, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        historyContainer = view.findViewById(R.id.historyScansContainer)
        txtCompareHint = view.findViewById(R.id.txtCompareHint)
        txtHistorySummary = view.findViewById(R.id.txtHistorySummary)
        btnToggleCompare = view.findViewById(R.id.btnToggleCompare)

        btnToggleCompare.setOnClickListener {
            if (allScans.size < 2) {
                requireContext().mesaj("Karşılaştırma için en az 2 kayıtlı tarama gerekiyor.")
                return@setOnClickListener
            }
            setCompareMode(!compareMode)
        }

        view.findViewById<MaterialButton>(R.id.btnClearAllHistory).setOnClickListener {
            confirmClearAllScans()
        }

        view.findViewById<TextInputEditText>(R.id.editHistorySearch).addTextChangedListener(
            object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    currentQuery = s?.toString()?.trim().orEmpty()
                    renderFilteredHistory()
                }
                override fun afterTextChanged(s: Editable?) {}
            }
        )

        view.findViewById<ChipGroup>(R.id.chipGroupFilter).setOnCheckedStateChangeListener { _, checkedIds ->
            currentFilter = when (checkedIds.firstOrNull()) {
                R.id.chipFilterHealthy -> "HEALTHY"
                R.id.chipFilterLow -> "DUSUK"
                R.id.chipFilterMedium -> "ORTA"
                R.id.chipFilterHigh -> "YUKSEK"
                else -> "ALL"
            }
            renderFilteredHistory()
        }
    }

    override fun onResume() {
        super.onResume()
        loadScansFromRoom()
    }

    private fun setCompareMode(enabled: Boolean) {
        compareMode = enabled
        selectedCompareIds.clear()
        btnToggleCompare.text = if (enabled) "İptal" else "Karşılaştır"
        txtCompareHint.visibility = if (enabled) View.VISIBLE else View.GONE
        txtCompareHint.text = "Karşılaştırmak için 2 tarama seçin (0/2)"
        renderFilteredHistory()
    }

    private fun loadScansFromRoom() {
        val ctx = context ?: return
        val userId = SessionManager(ctx).getUserId()
        val scanDao = HandSightDatabase.getInstance(ctx).scanDao()

        viewLifecycleOwner.lifecycleScope.launch {
            allScans = scanDao.taramalariGetir(userId)
            updateSummary()
            renderFilteredHistory()
        }
    }

    private fun updateSummary() {
        if (allScans.isEmpty()) {
            txtHistorySummary.visibility = View.GONE
            return
        }
        var healthyCount = 0
        var highCount = 0
        for (scan in allScans) {
            if (scan.bulguId == "SAGLIKLI" || scan.bulguId == "BELIRSIZ") {
                healthyCount++
            } else if (scan.onem == "YUKSEK") {
                highCount++
            }
        }
        txtHistorySummary.visibility = View.VISIBLE
        txtHistorySummary.text = "Toplam ${allScans.size} tarama • $healthyCount bulgu yok/belirsiz • $highCount yüksek önem"
    }

    private fun renderFilteredHistory() {
        val ctx = context ?: return
        val tr = Locale.forLanguageTag("tr-TR")
        val q = currentQuery.lowercase(tr)
        val filtered = mutableListOf<ScanRecord>()

        for (scan in allScans) {
            val matchesFilter = when (currentFilter) {
                "HEALTHY" -> scan.bulguId == "SAGLIKLI" || scan.bulguId == "BELIRSIZ"
                "DUSUK" -> scan.onem == "DUSUK" && scan.bulguId != "SAGLIKLI" && scan.bulguId != "BELIRSIZ"
                "ORTA" -> scan.onem == "ORTA" && scan.bulguId != "SAGLIKLI" && scan.bulguId != "BELIRSIZ"
                "YUKSEK" -> scan.onem == "YUKSEK" && scan.bulguId != "SAGLIKLI" && scan.bulguId != "BELIRSIZ"
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                scan.bulguAdi.lowercase(tr).contains(q) ||
                scan.tarih.lowercase(tr).contains(q) ||
                scan.notMetni.lowercase(tr).contains(q)
            if (matchesFilter && matchesQuery) {
                filtered.add(scan)
            }
        }

        historyContainer.removeAllViews()
        if (filtered.isEmpty()) {
            val emptyTv = TextView(ctx).apply {
                text = if (allScans.isEmpty()) {
                    "Henüz kayıtlı tarama yok. İlk tırnak taramanızı başlatabilirsiniz."
                } else {
                    "Arama veya filtreye uygun tarama bulunamadı."
                }
                setTextColor(ThemeHelper.resolveColor(ctx, R.attr.hsTextMuted))
                textSize = 13f
                setPadding(4, 12, 4, 12)
            }
            historyContainer.addView(emptyTv)
            return
        }

        val inflater = LayoutInflater.from(ctx)
        val density = resources.displayMetrics.density

        for (scan in filtered) {
            val card = inflater.inflate(R.layout.item_scan_card, historyContainer, false) as MaterialCardView
            val imgThumb = card.findViewById<ImageView>(R.id.imgItemThumb)
            val txtTitle = card.findViewById<TextView>(R.id.txtItemTitle)
            val txtSub = card.findViewById<TextView>(R.id.txtItemSubtitle)
            val txtNote = card.findViewById<TextView>(R.id.txtItemNote)
            val txtBadge = card.findViewById<TextView>(R.id.txtItemBadge)
            val btnDelete = card.findViewById<ImageButton>(R.id.btnDeleteScan)

            txtTitle.text = scan.bulguAdi
            txtSub.text = "${scan.tarih} • %${(scan.guven * 100).toInt()}"

            if (scan.notMetni.isNotBlank()) {
                txtNote.visibility = View.VISIBLE
                txtNote.text = scan.notMetni
            } else {
                txtNote.visibility = View.GONE
            }

            if (scan.bulguId == "SAGLIKLI" || scan.bulguId == "BELIRSIZ") {
                txtBadge.text = if (scan.bulguId == "SAGLIKLI") getString(R.string.status_no_findings) else "Belirsiz"
                txtBadge.setBackgroundResource(R.drawable.bg_pill_success)
                txtBadge.setTextColor(ThemeHelper.resolveColor(ctx, R.attr.hsSuccessText))
            } else if (scan.onem == "YUKSEK") {
                txtBadge.text = "Yüksek Önem"
                txtBadge.setBackgroundResource(R.drawable.bg_pill_error)
                txtBadge.setTextColor(ThemeHelper.resolveColor(ctx, R.attr.hsErrorText))
            } else {
                txtBadge.text = if (scan.onem == "ORTA") "Orta Önem" else "Düşük Önem"
                txtBadge.setBackgroundResource(R.drawable.bg_pill_warning)
                txtBadge.setTextColor(ThemeHelper.resolveColor(ctx, R.attr.hsWarningText))
            }

            if (scan.goruntuYolu.isNotEmpty()) {
                val f = File(scan.goruntuYolu)
                if (f.exists()) {
                    BitmapFactory.decodeFile(f.absolutePath)?.let {
                        imgThumb.setImageBitmap(it)
                    }
                }
            }

            val isSelected = compareMode && selectedCompareIds.contains(scan.id)
            if (isSelected) {
                card.strokeColor = ThemeHelper.resolveColor(ctx, R.attr.hsPrimary)
                card.strokeWidth = (2 * density).toInt()
            } else {
                card.strokeColor = ThemeHelper.resolveColor(ctx, R.attr.hsOutline)
                card.strokeWidth = (1 * density).toInt()
            }

            btnDelete.visibility = if (!compareMode) View.VISIBLE else View.GONE
            btnDelete.setOnClickListener {
                confirmDeleteScan(scan)
            }

            card.setOnClickListener {
                if (compareMode) {
                    if (selectedCompareIds.contains(scan.id)) {
                        selectedCompareIds.remove(scan.id)
                    } else if (selectedCompareIds.size < 2) {
                        selectedCompareIds.add(scan.id)
                    }
                    txtCompareHint.text = "Karşılaştırmak için 2 tarama seçin (${selectedCompareIds.size}/2)"
                    if (selectedCompareIds.size == 2) {
                        val intent = Intent(ctx, ScanCompareActivity::class.java).apply {
                            putExtra("scan_id_1", selectedCompareIds[0])
                            putExtra("scan_id_2", selectedCompareIds[1])
                        }
                        setCompareMode(false)
                        startActivity(intent)
                    } else {
                        renderFilteredHistory()
                    }
                } else {
                    val intent = Intent(ctx, ScanResultActivity::class.java).apply {
                        putExtra("scan_id", scan.id)
                    }
                    startActivity(intent)
                }
            }

            historyContainer.addView(card)
        }
    }

    private fun confirmDeleteScan(scan: ScanRecord) {
        val ctx = context ?: return
        val scanDao = HandSightDatabase.getInstance(ctx).scanDao()
        AlertDialog.Builder(ctx)
            .setTitle("Taramayı Sil")
            .setMessage("Bu tarama kaydı silinsin mi?")
            .setPositiveButton("Sil") { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch {
                    if (scan.goruntuYolu.isNotEmpty()) {
                        File(scan.goruntuYolu).delete()
                    }
                    scanDao.taramaSil(scan)
                    ctx.mesaj("Tarama silindi.")
                    loadScansFromRoom()
                }
            }
            .setNegativeButton("İptal", null)
            .show()
    }

    private fun confirmClearAllScans() {
        val ctx = context ?: return
        if (allScans.isEmpty()) {
            ctx.mesaj("Silinecek tarama kaydı yok.")
            return
        }
        val scanDao = HandSightDatabase.getInstance(ctx).scanDao()
        val userId = SessionManager(ctx).getUserId()
        AlertDialog.Builder(ctx)
            .setTitle("Tüm Taramaları Sil")
            .setMessage("Tüm kayıtlı taramalarınız kalıcı olarak silinecek. Devam edilsin mi?")
            .setPositiveButton("Tümünü Sil") { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch {
                    for (scan in allScans) {
                        if (scan.goruntuYolu.isNotEmpty()) {
                            File(scan.goruntuYolu).delete()
                        }
                    }
                    scanDao.kullaniciTaramalariniSil(userId)
                    setCompareMode(false)
                    ctx.mesaj("Tüm taramalar silindi.")
                    loadScansFromRoom()
                }
            }
            .setNegativeButton("İptal", null)
            .show()
    }
}
