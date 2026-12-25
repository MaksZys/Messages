package org.fossify.messages.activities

import android.content.Context
import android.content.res.Configuration
import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.messages.R
import org.fossify.messages.extensions.config
import org.fossify.messages.helpers.SIZE_EXTRA_LARGE
import org.fossify.messages.helpers.SIZE_LARGE
import org.fossify.messages.helpers.SIZE_NORMAL
import kotlin.math.roundToInt

private const val SCALE_LARGE = 1.15f
private const val SCALE_EXTRA_LARGE = 1.3f

open class SimpleActivity : BaseSimpleActivity() {
    private var usedInterfaceSize = SIZE_NORMAL

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        usedInterfaceSize = newBase.config.interfaceSize
        val scale = when (usedInterfaceSize) {
            SIZE_LARGE -> SCALE_LARGE
            SIZE_EXTRA_LARGE -> SCALE_EXTRA_LARGE
            else -> return
        }

        // only the density is overridden, everything else still comes from the system
        val densityDpi = newBase.resources.configuration.densityDpi
        applyOverrideConfiguration(
            Configuration().apply {
                fontScale = 0f
                this.densityDpi = (densityDpi * scale).roundToInt()
            }
        )
    }

    override fun onResume() {
        super.onResume()
        if (usedInterfaceSize != config.interfaceSize) {
            recreate()
        }
    }

    override fun getAppIconIDs() = arrayListOf(
        R.mipmap.ic_launcher_red,
        R.mipmap.ic_launcher_pink,
        R.mipmap.ic_launcher_purple,
        R.mipmap.ic_launcher_deep_purple,
        R.mipmap.ic_launcher_indigo,
        R.mipmap.ic_launcher_blue,
        R.mipmap.ic_launcher_light_blue,
        R.mipmap.ic_launcher_cyan,
        R.mipmap.ic_launcher_teal,
        R.mipmap.ic_launcher,
        R.mipmap.ic_launcher_light_green,
        R.mipmap.ic_launcher_lime,
        R.mipmap.ic_launcher_yellow,
        R.mipmap.ic_launcher_amber,
        R.mipmap.ic_launcher_orange,
        R.mipmap.ic_launcher_deep_orange,
        R.mipmap.ic_launcher_brown,
        R.mipmap.ic_launcher_blue_grey,
        R.mipmap.ic_launcher_grey_black
    )

    override fun getAppLauncherName() = getString(R.string.app_name)

    override fun getRepositoryName() = "Messages"
}
