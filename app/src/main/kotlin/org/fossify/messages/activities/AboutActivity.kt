package org.fossify.messages.activities

import android.content.Intent
import android.os.Bundle
import androidx.annotation.RawRes
import androidx.annotation.StringRes
import org.fossify.commons.activities.FAQActivity
import org.fossify.commons.activities.LicenseActivity
import org.fossify.commons.extensions.launchViewIntent
import org.fossify.commons.extensions.updateTextColors
import org.fossify.commons.extensions.viewBinding
import org.fossify.commons.helpers.APP_FAQ
import org.fossify.commons.helpers.APP_ICON_IDS
import org.fossify.commons.helpers.APP_LAUNCHER_NAME
import org.fossify.commons.helpers.APP_LICENSES
import org.fossify.commons.helpers.LICENSE_EVENT_BUS
import org.fossify.commons.helpers.LICENSE_INDICATOR_FAST_SCROLL
import org.fossify.commons.helpers.LICENSE_SMS_MMS
import org.fossify.commons.helpers.NavigationIcon
import org.fossify.commons.models.FAQItem
import org.fossify.messages.BuildConfig
import org.fossify.messages.R
import org.fossify.messages.databinding.ActivityAboutBinding
import org.fossify.messages.helpers.ORIGINAL_APP_URL
import org.fossify.messages.helpers.REPORT_PROBLEM_URL
import org.fossify.messages.helpers.SOURCE_CODE_URL

/** Used instead of the screen in Fossify Commons, which presents the app as an official Fossify one. */
class AboutActivity : SimpleActivity() {
    private val binding by viewBinding(ActivityAboutBinding::inflate)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        setupEdgeToEdge(padBottomSystem = listOf(binding.aboutNestedScrollview))
        setupMaterialScrollListener(binding.aboutNestedScrollview, binding.aboutAppbar)

        binding.apply {
            aboutVersion.text = getString(org.fossify.commons.R.string.version_placeholder, BuildConfig.VERSION_NAME)
            aboutSourceCode.setOnClickListener { launchViewIntent(SOURCE_CODE_URL) }
            aboutReportProblem.setOnClickListener { launchViewIntent(REPORT_PROBLEM_URL) }
            aboutOriginalApp.setOnClickListener { launchViewIntent(ORIGINAL_APP_URL) }
            aboutFaq.setOnClickListener { openFaq() }
            aboutLibraries.setOnClickListener { openLibraries() }
            aboutPrivacyPolicy.setOnClickListener {
                openText(org.fossify.commons.R.string.privacy_policy, R.raw.privacy_policy)
            }
            aboutLicense.setOnClickListener { openText(R.string.about_license, R.raw.license_gpl) }
        }
    }

    override fun onResume() {
        super.onResume()
        setupTopAppBar(binding.aboutAppbar, NavigationIcon.Arrow)
        updateTextColors(binding.aboutHolder)
    }

    private fun openText(@StringRes title: Int, @RawRes text: Int) {
        Intent(this, TextActivity::class.java).apply {
            putExtra(TextActivity.TITLE, title)
            putExtra(TextActivity.TEXT, text)
            startActivity(this)
        }
    }

    private fun openFaq() {
        val items = arrayListOf(
            FAQItem(R.string.faq_2_title, R.string.faq_2_text),
            FAQItem(R.string.faq_3_title, R.string.faq_3_text),
            FAQItem(R.string.faq_4_title, R.string.faq_4_text),
            FAQItem(
                org.fossify.commons.R.string.faq_9_title_commons,
                org.fossify.commons.R.string.faq_9_text_commons
            )
        )

        startActivity(Intent(this, FAQActivity::class.java).putAppIdentity().putExtra(APP_FAQ, items))
    }

    private fun openLibraries() {
        val licenses = LICENSE_EVENT_BUS or LICENSE_SMS_MMS or LICENSE_INDICATOR_FAST_SCROLL
        startActivity(Intent(this, LicenseActivity::class.java).putAppIdentity().putExtra(APP_LICENSES, licenses))
    }

    private fun Intent.putAppIdentity(): Intent {
        return putExtra(APP_ICON_IDS, getAppIconIDs()).putExtra(APP_LAUNCHER_NAME, getAppLauncherName())
    }
}
