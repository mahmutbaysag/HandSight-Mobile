package com.mahmutbaysag.handsightapp

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.mahmutbaysag.handsightapp.data.HandSightDatabase
import com.mahmutbaysag.handsightapp.data.SessionManager
import com.mahmutbaysag.handsightapp.data.ThemeHelper
import com.mahmutbaysag.handsightapp.data.mesaj
import kotlinx.coroutines.launch
import java.io.File

class SettingsFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_settings, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val ctx = requireContext()
        val session = SessionManager(ctx)

        val toggleTheme = view.findViewById<MaterialButtonToggleGroup>(R.id.toggleThemeMode)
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
                requireActivity().recreate()
            }
        }

        view.findViewById<MaterialButton>(R.id.btnEditProfile).setOnClickListener {
            startActivity(Intent(ctx, ProfileActivity::class.java))
        }

        view.findViewById<MaterialButton>(R.id.btnPrivacyInfo).setOnClickListener {
            showPrivacyDialog()
        }

        view.findViewById<MaterialButton>(R.id.btnAboutApp).setOnClickListener {
            showAboutDialog()
        }

        view.findViewById<MaterialButton>(R.id.btnSettingsClearScans).setOnClickListener {
            confirmClearAllScans()
        }

        view.findViewById<MaterialButton>(R.id.btnLogout).setOnClickListener {
            goToLoginClearingSession()
        }

        view.findViewById<MaterialButton>(R.id.btnDeleteAccount).setOnClickListener {
            confirmDeleteAccount()
        }
    }

    private fun showPrivacyDialog() {
        val ctx = context ?: return
        AlertDialog.Builder(ctx)
            .setTitle("Gizlilik ve Veri Güvenliği")
            .setMessage(
                "• İnternet izni kullanılmaz; tüm analizler cihaz içinde çalışır.\n" +
                    "• Parolalar tuzlanmış PBKDF2-HMAC-SHA256 ile özetlenerek saklanır.\n" +
                    "• Otomatik bulut yedeklemesi kapalıdır (allowBackup=false).\n" +
                    "• İstediğiniz zaman tüm taramaları veya hesabınızı kalıcı olarak silebilirsiniz."
            )
            .setPositiveButton("Tamam", null)
            .show()
    }

    private fun showAboutDialog() {
        val ctx = context ?: return
        val versionName = try {
            ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "2.0"
        } catch (_: Exception) {
            "2.0"
        }
        AlertDialog.Builder(ctx)
            .setTitle("HandSight Hakkında")
            .setMessage(
                "Sürüm: $versionName\n" +
                    "Model: nail_disease.tflite (MobileNetV2, 224x224, 13 Sınıf)\n" +
                    "Çalışma Şekli: Tamamen cihaz içi (çevrimdışı) analiz\n\n" +
                    "${getString(R.string.disclaimer_non_diagnostic)}"
            )
            .setPositiveButton("Tamam", null)
            .show()
    }

    private fun confirmClearAllScans() {
        val ctx = context ?: return
        val db = HandSightDatabase.getInstance(ctx)
        val userId = SessionManager(ctx).getUserId()
        AlertDialog.Builder(ctx)
            .setTitle("Tüm Taramaları Sil")
            .setMessage("Tüm kayıtlı taramalarınız kalıcı olarak silinecek. Devam edilsin mi?")
            .setPositiveButton("Tümünü Sil") { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch {
                    val scans = db.scanDao().taramalariGetir(userId)
                    if (scans.isEmpty()) {
                        ctx.mesaj("Silinecek tarama kaydı yok.")
                        return@launch
                    }
                    for (scan in scans) {
                        if (scan.goruntuYolu.isNotEmpty()) {
                            File(scan.goruntuYolu).delete()
                        }
                    }
                    db.scanDao().kullaniciTaramalariniSil(userId)
                    ctx.mesaj("Tüm taramalar silindi.")
                }
            }
            .setNegativeButton("İptal", null)
            .show()
    }

    private fun confirmDeleteAccount() {
        val ctx = context ?: return
        val db = HandSightDatabase.getInstance(ctx)
        val userId = SessionManager(ctx).getUserId()
        AlertDialog.Builder(ctx)
            .setTitle("Hesabı Sil")
            .setMessage("Hesabınız ve tüm tarama kayıtlarınız cihazdan kalıcı olarak silinecek. Onaylıyor musunuz?")
            .setPositiveButton("Hesabı Sil") { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch {
                    val scans = db.scanDao().taramalariGetir(userId)
                    for (scan in scans) {
                        if (scan.goruntuYolu.isNotEmpty()) {
                            File(scan.goruntuYolu).delete()
                        }
                    }
                    db.scanDao().kullaniciTaramalariniSil(userId)
                    val user = db.userDao().kullaniciGetir(userId)
                    if (user != null) {
                        db.userDao().kullaniciSil(user)
                    }
                    ctx.mesaj("Hesabınız silindi.")
                    goToLoginClearingSession()
                }
            }
            .setNegativeButton("İptal", null)
            .show()
    }

    private fun goToLoginClearingSession() {
        val ctx = context ?: return
        SessionManager(ctx).clear()
        val intent = Intent(ctx, LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
    }
}
