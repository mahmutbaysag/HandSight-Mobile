package com.mahmutbaysag.handsightapp

import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.EditText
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

class RegisterActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.applyTheme(this)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_register)
        val scrollView = findViewById<ScrollView>(R.id.registerScrollView)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.registerRoot)) { v, insets ->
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

        val editName = findViewById<EditText>(R.id.editRegName)
        val editAge = findViewById<EditText>(R.id.editRegAge)
        val editEmail = findViewById<EditText>(R.id.editRegEmail)
        val editPassword = findViewById<EditText>(R.id.editRegPassword)
        val editPasswordConfirm = findViewById<EditText>(R.id.editRegPasswordConfirm)
        val btnRegister = findViewById<MaterialButton>(R.id.btnRegister)
        val btnBackLogin = findViewById<MaterialButton>(R.id.btnBackLogin)

        val fields = listOf(editName, editAge, editEmail, editPassword, editPasswordConfirm)
        for (field in fields) {
            field.setOnFocusChangeListener { v, hasFocus ->
                if (hasFocus) {
                    scrollView.postDelayed({ scrollToField(scrollView, v) }, 220)
                }
            }
        }

        val userDao = HandSightDatabase.getInstance(this).userDao()
        val session = SessionManager(this)

        btnRegister.setOnClickListener {
            val name = editName.text.toString().trim()
            val age = editAge.text.toString().toIntOrNull()
            val email = editEmail.text.toString().trim().lowercase(Locale.US)
            val password = editPassword.text.toString()
            val passwordConfirm = editPasswordConfirm.text.toString()

            if (name.isEmpty() || age == null || age !in 1..120 || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                mesaj("Lütfen ad soyad, geçerli yaş (1-120) ve e-posta giriniz.")
                return@setOnClickListener
            }

            if (password.length < 6) {
                mesaj("Şifre en az 6 karakter olmalıdır.")
                return@setOnClickListener
            }

            if (password != passwordConfirm) {
                mesaj("Girilen şifreler birbiriyle eşleşmiyor.")
                return@setOnClickListener
            }

            btnRegister.isEnabled = false
            lifecycleScope.launch {
                val existing = userDao.emailKontrol(email)
                if (existing != null) {
                    btnRegister.isEnabled = true
                    mesaj("Bu e-posta zaten kayıtlı.")
                    return@launch
                }

                val hashedPassword = withContext(Dispatchers.Default) {
                    PasswordHelper.hash(password)
                }

                val newId = userDao.kullaniciEkle(
                    User(adSoyad = name, email = email, sifre = hashedPassword, yas = age)
                ).toInt()
                session.saveUser(newId, name, age, email)
                mesaj("Kayıt tamamlandı.")

                val intent = Intent(this@RegisterActivity, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                startActivity(intent)
            }
        }

        btnBackLogin.setOnClickListener {
            finish()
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
