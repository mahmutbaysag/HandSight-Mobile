package com.mahmutbaysag.handsightapp

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.google.android.material.chip.ChipGroup
import com.google.android.material.textfield.TextInputEditText
import com.mahmutbaysag.handsightapp.data.ThemeHelper
import com.mahmutbaysag.handsightapp.vision.FindingInfo
import com.mahmutbaysag.handsightapp.vision.FindingsRepository
import java.util.Locale

class GuideFragment : Fragment() {

    private lateinit var guideContainer: LinearLayout
    private var allFindings: List<FindingInfo> = emptyList()
    private var currentGuideQuery: String = ""
    private var currentGuideFilter: String = "ALL"

    private data class GuideMatch(
        val finding: FindingInfo,
        val score: Int
    )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_guide, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        guideContainer = view.findViewById(R.id.guideListContainer)
        allFindings = FindingsRepository(requireContext()).getAllFindings(includeHealthy = false)
        renderFilteredGuide()

        view.findViewById<TextInputEditText>(R.id.editGuideSearch).addTextChangedListener(
            object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    currentGuideQuery = s?.toString()?.trim().orEmpty()
                    renderFilteredGuide()
                }
                override fun afterTextChanged(s: Editable?) {}
            }
        )

        view.findViewById<ChipGroup>(R.id.chipGroupGuideFilter).setOnCheckedStateChangeListener { _, checkedIds ->
            currentGuideFilter = when (checkedIds.firstOrNull()) {
                R.id.chipGuideHigh -> "YUKSEK"
                R.id.chipGuideMedium -> "ORTA"
                R.id.chipGuideLow -> "DUSUK"
                else -> "ALL"
            }
            renderFilteredGuide()
        }
    }

    private fun normalizeTurkish(text: String): String {
        val lower = text.lowercase(Locale.forLanguageTag("tr-TR"))
        return lower
            .replace('ı', 'i')
            .replace('ğ', 'g')
            .replace('ü', 'u')
            .replace('ş', 's')
            .replace('ö', 'o')
            .replace('ç', 'c')
    }

    private fun renderFilteredGuide() {
        val ctx = context ?: return
        val terms = normalizeTurkish(currentGuideQuery)
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }

        val matches = mutableListOf<GuideMatch>()
        for (item in allFindings) {
            if (currentGuideFilter != "ALL" && item.severity != currentGuideFilter) {
                continue
            }

            if (terms.isEmpty()) {
                matches.add(GuideMatch(item, 0))
                continue
            }

            val titleNorm = normalizeTurkish(item.displayName)
            val clinicsNorm = normalizeTurkish(item.departments.joinToString(" "))
            val keywordsNorm = normalizeTurkish(item.keywords.joinToString(" "))
            val detailsNorm = normalizeTurkish(
                listOf(
                    item.description,
                    item.appearance,
                    item.possibleCauses,
                    item.whenToSeeDoctor
                ).joinToString(" ")
            )
            val combined = "$titleNorm $clinicsNorm $keywordsNorm $detailsNorm"

            var allTermsFound = true
            var score = 0
            for (term in terms) {
                if (!combined.contains(term)) {
                    allTermsFound = false
                    break
                }
                if (titleNorm.contains(term)) score += 10
                if (clinicsNorm.contains(term)) score += 6
                if (keywordsNorm.contains(term)) score += 5
                if (detailsNorm.contains(term)) score += 2
            }

            if (allTermsFound) {
                matches.add(GuideMatch(item, score))
            }
        }

        if (terms.isNotEmpty()) {
            matches.sortByDescending { it.score }
        }

        guideContainer.removeAllViews()
        if (matches.isEmpty()) {
            val emptyTv = TextView(ctx).apply {
                text = "Arama veya filtreye uygun bulgu bulunamadı."
                setTextColor(ThemeHelper.resolveColor(ctx, R.attr.hsTextMuted))
                textSize = 13f
                setPadding(4, 12, 4, 12)
            }
            guideContainer.addView(emptyTv)
            return
        }

        val inflater = LayoutInflater.from(ctx)
        for (match in matches) {
            val item = match.finding
            val card = inflater.inflate(R.layout.item_guide_card, guideContainer, false)
            val txtTitle = card.findViewById<TextView>(R.id.txtGuideTitle)
            val txtBadge = card.findViewById<TextView>(R.id.txtGuideBadge)
            val txtSummary = card.findViewById<TextView>(R.id.txtGuideSummary)
            val txtClinics = card.findViewById<TextView>(R.id.txtGuideClinics)

            txtTitle.text = item.displayName
            txtSummary.text = item.appearance.ifBlank { item.description }
            txtClinics.text = if (item.departments.isNotEmpty()) {
                item.departments.joinToString(", ")
            } else {
                "Genel Kontrol"
            }

            when (item.severity) {
                "YUKSEK" -> {
                    txtBadge.text = "YÜKSEK ÖNEM"
                    txtBadge.setBackgroundResource(R.drawable.bg_pill_error)
                    txtBadge.setTextColor(ThemeHelper.resolveColor(ctx, R.attr.hsErrorText))
                }
                "ORTA" -> {
                    txtBadge.text = "ORTA ÖNEM"
                    txtBadge.setBackgroundResource(R.drawable.bg_pill_warning)
                    txtBadge.setTextColor(ThemeHelper.resolveColor(ctx, R.attr.hsWarningText))
                }
                else -> {
                    txtBadge.text = "DÜŞÜK ÖNEM"
                    txtBadge.setBackgroundResource(R.drawable.bg_pill_primary)
                    txtBadge.setTextColor(ThemeHelper.resolveColor(ctx, R.attr.hsPrimaryDark))
                }
            }

            card.setOnClickListener {
                val intent = Intent(ctx, FindingDetailActivity::class.java).apply {
                    putExtra("finding_id", item.id)
                }
                startActivity(intent)
            }

            guideContainer.addView(card)
        }
    }
}
