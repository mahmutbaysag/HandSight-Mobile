package com.mahmutbaysag.handsightapp

import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.chip.Chip
import com.mahmutbaysag.handsightapp.data.HandSightDatabase
import com.mahmutbaysag.handsightapp.data.ScanRecord
import com.mahmutbaysag.handsightapp.data.SessionManager
import com.mahmutbaysag.handsightapp.data.ThemeHelper
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var session: SessionManager
    private lateinit var recentContainer: LinearLayout
    private lateinit var historyContainer: LinearLayout

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val intent = Intent(this, ScanResultActivity::class.java).apply {
                putExtra("image_uri", uri.toString())
            }
            startActivity(intent)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.applyTheme(this)
        super.onCreate(savedInstanceState)
        session = SessionManager(this)
        if (!session.isLoggedIn()) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0)
            insets
        }

        val chipProfile = findViewById<Chip>(R.id.chipProfile)
        chipProfile.text = session.getDisplayLabel()
        chipProfile.setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
        }
        recentContainer = findViewById(R.id.recentScansContainer)
        historyContainer = findViewById(R.id.historyScansContainer)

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
            pickImageLauncher.launch(arrayOf("image/*"))
        }

        val toggleTheme = findViewById<MaterialButtonToggleGroup>(R.id.toggleThemeMode)
        val initialBtnId = when (session.getThemeMode()) {
            ThemeHelper.MODE_LIGHT -> R.id.btnModeLight
            ThemeHelper.MODE_DARK -> R.id.btnModeDark
            else -> R.id.btnModeSystem
        }
        toggleTheme.check(initialBtnId)
        toggleTheme.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val newMode = when (checkedId) {
                R.id.btnModeLight -> ThemeHelper.MODE_LIGHT
                R.id.btnModeDark -> ThemeHelper.MODE_DARK
                else -> ThemeHelper.MODE_SYSTEM
            }
            if (session.getThemeMode() != newMode) {
                session.setThemeMode(newMode)
                recreate()
            }
        }

        findViewById<MaterialButton>(R.id.btnEditProfile).setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
        }

        findViewById<MaterialButton>(R.id.btnLogout).setOnClickListener {
            session.clear()
            val intent = Intent(this, LoginActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            startActivity(intent)
        }
    }

    override fun onResume() {
        super.onResume()
        if (session.isLoggedIn()) {
            findViewById<Chip>(R.id.chipProfile).text = session.getDisplayLabel()
            loadScansFromRoom()
        }
    }

    private fun loadScansFromRoom() {
        val scanDao = HandSightDatabase.getInstance(this).scanDao()
        val userId = session.getUserId()

        lifecycleScope.launch {
            val scans = scanDao.taramalariGetir(userId)
            renderScanList(recentContainer, scans.take(3), allowDelete = false)
            renderScanList(historyContainer, scans, allowDelete = true)
        }
    }

    private fun renderScanList(container: LinearLayout, scans: List<ScanRecord>, allowDelete: Boolean) {
        container.removeAllViews()
        if (scans.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = "Henüz kayıtlı tarama yok. İlk tırnak taramanızı başlatabilirsiniz."
                setTextColor(ThemeHelper.resolveColor(this@MainActivity, R.attr.hsTextMuted))
                textSize = 13f
                setPadding(4, 8, 4, 8)
            }
            container.addView(emptyTv)
            return
        }

        val inflater = LayoutInflater.from(this)
        val scanDao = HandSightDatabase.getInstance(this).scanDao()

        for (scan in scans) {
            val card = inflater.inflate(R.layout.item_scan_card, container, false)
            val imgThumb = card.findViewById<ImageView>(R.id.imgItemThumb)
            val txtTitle = card.findViewById<TextView>(R.id.txtItemTitle)
            val txtSub = card.findViewById<TextView>(R.id.txtItemSubtitle)
            val txtBadge = card.findViewById<TextView>(R.id.txtItemBadge)

            txtTitle.text = scan.bulguAdi
            txtSub.text = "${scan.tarih} • %${(scan.guven * 100).toInt()}"

            if (scan.bulguId == "SAGLIKLI") {
                txtBadge.text = getString(R.string.status_no_findings)
                txtBadge.setBackgroundResource(R.drawable.bg_pill_success)
                txtBadge.setTextColor(ThemeHelper.resolveColor(this@MainActivity, R.attr.hsSuccessText))
            } else {
                txtBadge.text = when (scan.onem) {
                    "YUKSEK" -> "Yüksek Önem"
                    "ORTA" -> "Orta Önem"
                    else -> "Düşük Önem"
                }
                txtBadge.setBackgroundResource(R.drawable.bg_pill_warning)
                txtBadge.setTextColor(ThemeHelper.resolveColor(this@MainActivity, R.attr.hsWarningText))
            }

            if (scan.goruntuYolu.isNotEmpty()) {
                val f = File(scan.goruntuYolu)
                if (f.exists()) {
                    val bmp = BitmapFactory.decodeFile(f.absolutePath)
                    if (bmp != null) {
                        imgThumb.setImageBitmap(bmp)
                    }
                }
            }

            card.setOnClickListener {
                val intent = Intent(this, ScanResultActivity::class.java).apply {
                    putExtra("scan_id", scan.id)
                }
                startActivity(intent)
            }

            if (allowDelete) {
                card.setOnLongClickListener {
                    AlertDialog.Builder(this)
                        .setTitle("Taramayı Sil")
                        .setMessage("Bu tarama kaydı silinsin mi?")
                        .setPositiveButton("Sil") { _, _ ->
                            lifecycleScope.launch {
                                if (scan.goruntuYolu.isNotEmpty()) {
                                    File(scan.goruntuYolu).delete()
                                }
                                scanDao.taramaSil(scan)
                                Toast.makeText(this@MainActivity, "Tarama silindi.", Toast.LENGTH_SHORT).show()
                                loadScansFromRoom()
                            }
                        }
                        .setNegativeButton("İptal", null)
                        .show()
                    true
                }
            }

            container.addView(card)
        }
    }
}
