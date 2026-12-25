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
import com.mahmutbaysag.handsightapp.data.mesaj
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class LoginActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.applyTheme(this)
        super.onCreate(savedInstanceState)

        val session = SessionManager(this)
        if (session.isLoggedIn()) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }

        enableEdgeToEdge()
        setContentView(R.layout.activity_login)
        val scrollView = findViewById<ScrollView>(R.id.loginScrollView)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.loginRoot)) { v, insets ->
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

        val editEmail = findViewById<EditText>(R.id.editLoginEmail)
        val editPassword = findViewById<EditText>(R.id.editLoginPassword)
        val btnLogin = findViewById<MaterialButton>(R.id.btnLogin)
        val btnGoRegister = findViewById<MaterialButton>(R.id.btnGoRegister)

        val fields = listOf(editEmail, editPassword)
        for (field in fields) {
            field.setOnFocusChangeListener { v, hasFocus ->
                if (hasFocus) {
                    scrollView.postDelayed({ scrollToField(scrollView, v) }, 220)
                }
            }
        }

        val userDao = HandSightDatabase.getInstance(this).userDao()

        btnLogin.setOnClickListener {
            val email = editEmail.text.toString().trim().lowercase(Locale.US)
            val password = editPassword.text.toString()

            if (email.isEmpty() || password.isEmpty()) {
                mesaj("Lütfen e-posta ve şifre giriniz.")
                return@setOnClickListener
            }
            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                mesaj("Lütfen geçerli bir e-posta adresi giriniz.")
                return@setOnClickListener
            }

            btnLogin.isEnabled = false
            lifecycleScope.launch {
                val user = userDao.emailKontrol(email)
                val matched = if (user != null) {
                    withContext(Dispatchers.Default) {
                        PasswordHelper.verify(password, user.sifre)
                    }
                } else {
                    false
                }

                if (user != null && matched) {
                    if (!PasswordHelper.isHashed(user.sifre)) {
                        val upgradedHash = withContext(Dispatchers.Default) {
                            PasswordHelper.hash(password)
                        }
                        userDao.kullaniciGuncelle(user.copy(sifre = upgradedHash))
                    }
                    session.saveUser(user.id, user.adSoyad, user.yas, user.email)
                    startActivity(Intent(this@LoginActivity, MainActivity::class.java))
                    finish()
                } else {
                    btnLogin.isEnabled = true
                    mesaj("E-posta veya şifre hatalı.")
                }
            }
        }

        btnGoRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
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
