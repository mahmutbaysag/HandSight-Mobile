package com.mahmutbaysag.handsightapp

import android.os.Bundle
import android.widget.EditText
import android.widget.ImageButton
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.mahmutbaysag.handsightapp.data.HandSightDatabase
import com.mahmutbaysag.handsightapp.data.SessionManager
import com.mahmutbaysag.handsightapp.data.ThemeHelper
import com.mahmutbaysag.handsightapp.data.User
import kotlinx.coroutines.launch

class ProfileActivity : AppCompatActivity() {

    private var currentUser: User? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.applyTheme(this)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_profile)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.profileRoot)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val session = SessionManager(this)
        val userDao = HandSightDatabase.getInstance(this).userDao()

        val editName = findViewById<EditText>(R.id.editProfileName)
        val editAge = findViewById<EditText>(R.id.editProfileAge)
        val editEmail = findViewById<EditText>(R.id.editProfileEmail)
        val editPassword = findViewById<EditText>(R.id.editProfilePassword)
        val btnSave = findViewById<MaterialButton>(R.id.btnSaveProfile)

        findViewById<ImageButton>(R.id.btnProfileBack).setOnClickListener {
            finish()
        }

        lifecycleScope.launch {
            val user = userDao.kullaniciGetir(session.getUserId())
            if (user == null) {
                Toast.makeText(this@ProfileActivity, "Kullanıcı bilgisi bulunamadı.", Toast.LENGTH_SHORT).show()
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
            val email = editEmail.text.toString().trim()
            val newPassword = editPassword.text.toString().trim()

            if (adSoyad.isEmpty() || yas == null || yas <= 0 || email.isEmpty()) {
                Toast.makeText(this, "Lütfen ad, yaş ve e-posta alanlarını doğru doldurun.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (newPassword.isNotEmpty() && newPassword.length < 4) {
                Toast.makeText(this, "Yeni şifre en az 4 karakter olmalıdır.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            lifecycleScope.launch {
                if (email != user.email && userDao.emailKontrol(email) != null) {
                    Toast.makeText(this@ProfileActivity, "Bu e-posta başka bir hesapta kullanılıyor.", Toast.LENGTH_SHORT).show()
                    return@launch
                }

                val updated = user.copy(
                    adSoyad = adSoyad,
                    yas = yas,
                    email = email,
                    sifre = if (newPassword.isNotEmpty()) newPassword else user.sifre
                )
                userDao.kullaniciGuncelle(updated)
                session.saveUser(updated.id, updated.adSoyad, updated.yas, updated.email)
                Toast.makeText(this@ProfileActivity, "Profil bilgileri güncellendi.", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }
}
