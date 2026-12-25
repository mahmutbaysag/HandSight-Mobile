package com.mahmutbaysag.handsightapp

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.chip.Chip
import com.mahmutbaysag.handsightapp.data.SessionManager
import com.mahmutbaysag.handsightapp.data.ThemeHelper

class MainActivity : AppCompatActivity() {

    private lateinit var session: SessionManager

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
        val disclaimerBanner = findViewById<View>(R.id.disclaimerBanner)
        val bottomNavCard = findViewById<View>(R.id.bottomNavCard)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, maxOf(systemBars.bottom, ime.bottom))
            disclaimerBanner.visibility = if (imeVisible) View.GONE else View.VISIBLE
            bottomNavCard.visibility = if (imeVisible) View.GONE else View.VISIBLE
            WindowInsetsCompat.CONSUMED
        }

        val chipProfile = findViewById<Chip>(R.id.chipProfile)
        chipProfile.text = session.getDisplayLabel()
        chipProfile.setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
        }

        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNav)
        ViewCompat.setOnApplyWindowInsetsListener(bottomNav) { v, insets ->
            v.setPadding(v.paddingLeft, 0, v.paddingRight, 0)
            insets
        }

        if (savedInstanceState == null) {
            showFragment(HomeFragment())
        }

        bottomNav.setOnItemSelectedListener { item ->
            val fragment: Fragment = when (item.itemId) {
                R.id.nav_history -> HistoryFragment()
                R.id.nav_guide -> GuideFragment()
                R.id.nav_settings -> SettingsFragment()
                else -> HomeFragment()
            }
            showFragment(fragment)
            true
        }

        if (!session.hasAcceptedDisclaimer()) {
            showDisclaimerDialog()
        }
    }

    override fun onResume() {
        super.onResume()
        if (session.isLoggedIn()) {
            findViewById<Chip>(R.id.chipProfile).text = session.getDisplayLabel()
        }
    }

    private fun showFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }

    private fun showDisclaimerDialog() {
        AlertDialog.Builder(this)
            .setTitle("Önemli Bilgilendirme")
            .setMessage(
                "${getString(R.string.disclaimer_non_diagnostic)}\n\n" +
                    "Tüm görüntüler ve sonuçlar yalnızca cihazınızda işlenir ve saklanır. " +
                    "Kesin tanı ve tedavi için mutlaka bir hekime başvurun."
            )
            .setCancelable(false)
            .setPositiveButton("Okudum, Anladım") { _, _ ->
                session.setAcceptedDisclaimer(true)
            }
            .show()
    }
}
