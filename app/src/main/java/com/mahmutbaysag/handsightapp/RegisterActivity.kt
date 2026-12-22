package com.mahmutbaysag.handsightapp

import android.content.Intent
import android.os.Bundle
import android.widget.EditText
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

class RegisterActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.applyTheme(this)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_register)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.registerRoot)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val editName = findViewById<EditText>(R.id.editRegName)
        val editAge = findViewById<EditText>(R.id.editRegAge)
        val editEmail = findViewById<EditText>(R.id.editRegEmail)
        val editPassword = findViewById<EditText>(R.id.editRegPassword)
        val btnRegister = findViewById<MaterialButton>(R.id.btnRegister)
        val btnBackLogin = findViewById<MaterialButton>(R.id.btnBackLogin)

        val userDao = HandSightDatabase.getInstance(this).userDao()
        val session = SessionManager(this)

        btnRegister.setOnClickListener {
            val name = editName.text.toString().trim()
            val age = editAge.text.toString().toIntOrNull()
            val email = editEmail.text.toString().trim()
            val password = editPassword.text.toString().trim()

            if (name.isEmpty() || age == null || age <= 0 || email.isEmpty() || password.length < 4) {
                Toast.makeText(
                    this,
                    "Lütfen tüm alanları doğru giriniz (şifre en az 4 karakter).",
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }

            lifecycleScope.launch {
                val existing = userDao.emailKontrol(email)
                if (existing != null) {
                    Toast.makeText(this@RegisterActivity, "Bu e-posta zaten kayıtlı.", Toast.LENGTH_SHORT).show()
                    return@launch
                }

                val newId = userDao.kullaniciEkle(
                    User(adSoyad = name, email = email, sifre = password, yas = age)
                ).toInt()
                session.saveUser(newId, name, age, email)
                Toast.makeText(this@RegisterActivity, "Kayıt tamamlandı.", Toast.LENGTH_SHORT).show()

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
}
