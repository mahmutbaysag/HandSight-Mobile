package com.mahmutbaysag.handsightapp

import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.mahmutbaysag.handsightapp.data.HandSightDatabase
import com.mahmutbaysag.handsightapp.data.ScanRecord
import com.mahmutbaysag.handsightapp.data.SessionManager
import com.mahmutbaysag.handsightapp.data.ThemeHelper
import kotlinx.coroutines.launch
import java.io.File

class HomeFragment : Fragment() {

    private lateinit var recentContainer: LinearLayout

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val intent = Intent(requireContext(), ScanResultActivity::class.java).apply {
                putExtra("image_uri", uri.toString())
            }
            startActivity(intent)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_home, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        recentContainer = view.findViewById(R.id.recentScansContainer)

        view.findViewById<MaterialButton>(R.id.btnOpenCamera).setOnClickListener {
            startActivity(Intent(requireContext(), CameraCaptureActivity::class.java))
        }

        view.findViewById<MaterialButton>(R.id.btnPickGallery).setOnClickListener {
            pickImageLauncher.launch(arrayOf("image/*"))
        }
    }

    override fun onResume() {
        super.onResume()
        loadRecentScans()
    }

    private fun loadRecentScans() {
        val ctx = context ?: return
        val userId = SessionManager(ctx).getUserId()
        val scanDao = HandSightDatabase.getInstance(ctx).scanDao()

        viewLifecycleOwner.lifecycleScope.launch {
            val scans = scanDao.taramalariGetir(userId).take(3)
            renderRecentScans(scans)
        }
    }

    private fun renderRecentScans(scans: List<ScanRecord>) {
        val ctx = context ?: return
        recentContainer.removeAllViews()

        if (scans.isEmpty()) {
            val emptyTv = TextView(ctx).apply {
                text = "Henüz kayıtlı tarama yok. İlk tırnak taramanızı başlatabilirsiniz."
                setTextColor(ThemeHelper.resolveColor(ctx, R.attr.hsTextMuted))
                textSize = 13f
                setPadding(4, 12, 4, 12)
            }
            recentContainer.addView(emptyTv)
            return
        }

        val inflater = LayoutInflater.from(ctx)
        for (scan in scans) {
            val card = inflater.inflate(R.layout.item_scan_card, recentContainer, false)
            val imgThumb = card.findViewById<ImageView>(R.id.imgItemThumb)
            val txtTitle = card.findViewById<TextView>(R.id.txtItemTitle)
            val txtSub = card.findViewById<TextView>(R.id.txtItemSubtitle)
            val txtNote = card.findViewById<TextView>(R.id.txtItemNote)
            val txtBadge = card.findViewById<TextView>(R.id.txtItemBadge)
            val btnDelete = card.findViewById<ImageButton>(R.id.btnDeleteScan)

            btnDelete.visibility = View.GONE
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

            card.setOnClickListener {
                val intent = Intent(ctx, ScanResultActivity::class.java).apply {
                    putExtra("scan_id", scan.id)
                }
                startActivity(intent)
            }

            recentContainer.addView(card)
        }
    }
}
