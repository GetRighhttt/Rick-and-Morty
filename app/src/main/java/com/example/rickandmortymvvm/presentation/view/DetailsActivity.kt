package com.example.rickandmortymvvm.presentation.view

import android.os.Bundle
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.LinearLayout
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.TooltipCompat
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.rickandmortymvvm.R
import com.example.rickandmortymvvm.core.util.applySystemBarsPadding
import com.example.rickandmortymvvm.core.util.setImage
import com.example.rickandmortymvvm.databinding.ActivityDetailsBinding
import com.example.rickandmortymvvm.presentation.character.model.CharacterSaveResult
import com.example.rickandmortymvvm.presentation.character.model.CharacterSavedState
import com.example.rickandmortymvvm.presentation.character.model.DetailsUiState
import com.example.rickandmortymvvm.presentation.viewmodel.DetailsViewModel
import com.google.android.material.snackbar.Snackbar
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/**
 * Lays out the character profile and forwards collection actions to the ViewModel.
 *
 * @author Stefan Bayne
 * @since 2023-05-05
 */
@AndroidEntryPoint
class DetailsActivity : AppCompatActivity() {
    private var _binding: ActivityDetailsBinding? = null
    private val binding
        get() = _binding!!

    private val viewModel: DetailsViewModel by viewModels()
    private var displayedImageUrl: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        _binding = ActivityDetailsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding(applyLeft = true, applyRight = true)
        binding.toolBarLayout.applySystemBarsPadding(applyTop = true)
        binding.detailsContent.applySystemBarsPadding(applyBottom = true)
        ViewCompat.setAccessibilityHeading(binding.tvName, true)
        adaptIdentityLayout()
        binding.topUserAppBar.setNavigationOnClickListener { finish() }
        binding.detailsRetry.setOnClickListener { viewModel.loadCharacter() }
        binding.detailsSave.setOnClickListener { viewModel.toggleSaved() }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.uiState.collect(::render) }
        }
    }

    private fun adaptIdentityLayout() {
        val config = resources.configuration
        if (config.screenWidthDp >= 360 && config.fontScale < 1.5f) return

        binding.detailsIdentity.orientation = LinearLayout.VERTICAL
        binding.detailsIdentityCopy.updateLayoutParams<LinearLayout.LayoutParams> {
            width = MATCH_PARENT
            marginStart = 0
            topMargin = resources.getDimensionPixelSize(R.dimen.details_identity_gap)
            weight = 0f
        }
    }

    private fun render(state: DetailsUiState) = binding.apply {
        pbLoading.isVisible = state.isLoading
        detailsContent.isVisible = state.character != null
        detailsError.isVisible = state.loadFailed
        detailsSave.apply {
            isEnabled = !state.isSaving && state.savedState != CharacterSavedState.LOADING
            isChecked = state.savedState == CharacterSavedState.SAVED
            setText(
                when {
                    state.isSaving -> R.string.details_updating_saved
                    state.savedState == CharacterSavedState.LOADING -> R.string.details_checking_saved
                    state.savedState == CharacterSavedState.UNAVAILABLE -> R.string.details_retry_saved
                    isChecked -> R.string.details_saved
                    else -> R.string.details_save
                }
            )
            val canRemove = isChecked && isEnabled
            TooltipCompat.setTooltipText(this, if (canRemove) getString(R.string.details_remove) else null)
            contentDescription = if (canRemove) getString(R.string.details_saved_action) else null
        }
        state.character?.let { character ->
            if (displayedImageUrl != character.imageUrl) {
                characterPortrait.setImage(character.imageUrl, characterPortrait)
                displayedImageUrl = character.imageUrl
            }
            tvName.text = character.name
            tvSpecies.text = character.species
            tvGender.text = character.gender
            tvStatus.text = character.status
            tvStatus.contentDescription =
                getString(R.string.details_status_accessibility, character.status)
        }
        state.saveResult?.let {
            showSaveResult(it, state.character?.name.orEmpty())
            viewModel.acknowledgeSaveResult()
        }
    }

    private fun showSaveResult(result: CharacterSaveResult, characterName: String) {
        val message =
            when (result) {
                CharacterSaveResult.SAVED -> getString(R.string.character_saved)
                CharacterSaveResult.REMOVED -> getString(R.string.character_removed, characterName)
                CharacterSaveResult.FAILED -> getString(R.string.details_update_saved_failed)
            }
        val snackbar = Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG)
        if (result == CharacterSaveResult.REMOVED) {
            snackbar.setAction(R.string.undo) { viewModel.undoRemoval() }
        }
        snackbar.show()
    }

    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }
}
