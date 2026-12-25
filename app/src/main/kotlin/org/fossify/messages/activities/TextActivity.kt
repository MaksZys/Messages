package org.fossify.messages.activities

import android.os.Bundle
import org.fossify.commons.extensions.updateTextColors
import org.fossify.commons.extensions.viewBinding
import org.fossify.commons.helpers.NavigationIcon
import org.fossify.messages.databinding.ActivityTextBinding

/** Shows a longer text bundled with the app, so it can be read without the internet. */
class TextActivity : SimpleActivity() {
    private val binding by viewBinding(ActivityTextBinding::inflate)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        setupEdgeToEdge(padBottomSystem = listOf(binding.textNestedScrollview))
        setupMaterialScrollListener(binding.textNestedScrollview, binding.textAppbar)

        binding.textToolbar.setTitle(intent.getIntExtra(TITLE, 0))
        binding.textContent.text = resources.openRawResource(intent.getIntExtra(TEXT, 0))
            .bufferedReader()
            .use { it.readText() }
    }

    override fun onResume() {
        super.onResume()
        setupTopAppBar(binding.textAppbar, NavigationIcon.Arrow)
        updateTextColors(binding.textNestedScrollview)
    }

    companion object {
        const val TITLE = "title"
        const val TEXT = "text"
    }
}
