package com.mahmutbaysag.handsightapp

import android.graphics.Rect
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ScrollView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.mahmutbaysag.handsightapp.data.HandSightDatabase
import com.mahmutbaysag.handsightapp.data.PasswordHelper
import com.mahmutbaysag.handsightapp.data.SessionManager
import com.mahmutbaysag.handsightapp.data.ThemeHelper
import com.mahmutbaysag.handsightapp.data.User
import com.mahmutbaysag.handsightapp.data.mesaj
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class ProfileActivity : AppCompatActivity() {

    private var currentUser: User? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.applyTheme(this)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_profile)
        val scrollView = findViewById<ScrollView>(R.id.profileScrollView)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.profileRoot)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, maxOf(systemBars.bottom, ime.bottom))
            if (insets.isVisible(WindowInsetsCompat.Type.ime())) {
                val focused = currentFocus
                if (focused != null) {
                    scrollView.post {
                        scrollToField(scrollView, focused)
                    }
                }
            }
            insets
        }

        val session = SessionManager(this)
        val userDao = HandSightDatabase.getInstance(this).userDao()

        val editName = findViewById<EditText>(R.id.editProfileName)
        val editAge = findViewById<EditText>(R.id.editProfileAge)
        val editEmail = findViewById<EditText>(R.id.editProfileEmail)
        val editCurrentPassword = findViewById<EditText>(R.id.editProfileCurrentPassword)
        val editPassword = findViewById<EditText>(R.id.editProfilePassword)
        val editPasswordConfirm = findViewById<EditText>(R.id.editProfilePasswordConfirm)
        val btnSave = findViewById<MaterialButton>(R.id.btnSaveProfile)

        val fields = listOf(editName, editAge, editEmail, editCurrentPassword, editPassword, editPasswordConfirm)
        for (field in fields) {
            field.setOnFocusChangeListener { v, hasFocus ->
                if (hasFocus) {
                    scrollView.postDelayed({ scrollToField(scrollView, v) }, 220)
                }
            }
        }

        findViewById<ImageButton>(R.id.btnProfileBack).setOnClickListener {
            finish()
        }

        lifecycleScope.launch {
            val user = userDao.kullaniciGetir(session.getUserId())
            if (user == null) {
                mesaj("Kullanıcı bilgisi bulunamadı.")
                finish()
                return@launch
            }
            currentUser = user
            editName.setText(user.adSoyad)
            editAge.setText(user.yas.toString())
            editEmail.setText(user.email)
        }

        btnSave.setOnClickListener {
            val user = currentUser ?: return@setOnClickListener
            val adSoyad = editName.text.toString().trim()
            val yas = editAge.text.toString().trim().toIntOrNull()
            val email = editEmail.text.toString().trim().lowercase(Locale.US)
            val currentPassword = editCurrentPassword.text.toString()
            val newPassword = editPassword.text.toString()
            val confirmPassword = editPasswordConfirm.text.toString()

            if (adSoyad.isEmpty() || yas == null || yas !in 1..120 || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                mesaj("Lütfen ad soyad, geçerli yaş (1-120) ve e-posta giriniz.")
                return@setOnClickListener
            }

            val wantsPasswordChange = currentPassword.isNotEmpty() || newPassword.isNotEmpty() || confirmPassword.isNotEmpty()
            if (wantsPasswordChange) {
                if (currentPassword.isEmpty()) {
                    mesaj("Şifre değiştirmek için mevcut şifrenizi giriniz.")
                    return@setOnClickListener
                }
                if (newPassword.length < 6) {
                    mesaj("Yeni şifre en az 6 karakter olmalıdır.")
                    return@setOnClickListener
                }
                if (newPassword != confirmPassword) {
                    mesaj("Yeni şifreler birbiriyle eşleşmiyor.")
                    return@setOnClickListener
                }
            }

            btnSave.isEnabled = false
            lifecycleScope.launch {
                if (email != user.email && userDao.emailKontrol(email) != null) {
                    btnSave.isEnabled = true
                    mesaj("Bu e-posta başka bir hesapta kullanılıyor.")
                    return@launch
                }

                val finalPassword = if (wantsPasswordChange) {
                    val currentOk = withContext(Dispatchers.Default) {
                        PasswordHelper.verify(currentPassword, user.sifre)
                    }
                    if (!currentOk) {
                        btnSave.isEnabled = true
                        mesaj("Mevcut şifre hatalı.")
                        return@launch
                    }
                    withContext(Dispatchers.Default) {
                        PasswordHelper.hash(newPassword)
                    }
                } else {
                    user.sifre
                }

                val updated = user.copy(
                    adSoyad = adSoyad,
                    yas = yas,
                    email = email,
                    sifre = finalPassword
                )
                userDao.kullaniciGuncelle(updated)
                session.saveUser(updated.id, updated.adSoyad, updated.yas, updated.email)
                mesaj("Profil bilgileri güncellendi.")
                finish()
            }
        }
    }

    private fun scrollToField(scrollView: ScrollView, view: View) {
        val rect = Rect()
        view.getDrawingRect(rect)
        scrollView.offsetDescendantRectToMyCoords(view, rect)
        rect.bottom += (36 * resources.displayMetrics.density).toInt()
        scrollView.smoothScrollTo(0, (rect.bottom - scrollView.height).coerceAtLeast(0))
    }
}
