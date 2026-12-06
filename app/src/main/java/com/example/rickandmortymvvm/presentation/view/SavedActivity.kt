package com.example.rickandmortymvvm.presentation.view

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.rickandmortymvvm.R
import com.example.rickandmortymvvm.core.util.applySystemBarsPadding
import com.example.rickandmortymvvm.data.profile.LocalProfilePreferences
import com.example.rickandmortymvvm.databinding.ActivitySavedBinding
import com.example.rickandmortymvvm.presentation.character.model.SavedCharactersError
import com.example.rickandmortymvvm.presentation.character.model.SavedCharactersUiState
import com.example.rickandmortymvvm.presentation.viewmodel.DetailsViewModel
import com.example.rickandmortymvvm.presentation.viewmodel.SavedViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

/**
 * Renders the saved collection and sends ID-based actions. The ViewModel owns removal and undo.
 *
 * @author Stefan Bayne
 * @since 2023-05-22
 */
@AndroidEntryPoint
class SavedActivity : AppCompatActivity() {
    @Inject lateinit var profilePreferences: LocalProfilePreferences

    private var _binding: ActivitySavedBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SavedViewModel by viewModels()
    private val savedAdapter by lazy {
        SavedCharactersAdapter(onOpen = ::openDetails, onRemove = viewModel::deleteCharacter)
    }
    private var swipedCharacterId: Int? = null
    private var undoSnackbar: Snackbar? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        _binding = ActivitySavedBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding(applyLeft = true, applyRight = true)
        binding.toolBarLayout.applySystemBarsPadding(applyTop = true)
        binding.navigation.root.apply {
            applySystemBarsPadding(applyBottom = true)
            selectedItemId = R.id.destination_saved
            setOnItemSelectedListener { item ->
                if (item.itemId == R.id.destination_browse) finish()
                item.itemId == R.id.destination_saved
            }
        }
        profilePreferences.name.takeIf { it.isNotBlank() }?.let { name ->
            binding.topUserAppBar.subtitle = getString(R.string.named_collection, name)
        }
        binding.rvSavedCharacters.apply {
            adapter = savedAdapter
            layoutManager = LinearLayoutManager(this@SavedActivity)
            setHasFixedSize(true)
        }
        binding.topUserAppBar.setOnMenuItemClickListener { item ->
            if (item.itemId != R.id.clear_saved_collection) return@setOnMenuItemClickListener false
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.clear_collection_title)
                .setMessage(R.string.clear_collection_prompt)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.saved_clear_collection) { _, _ ->
                    undoSnackbar?.dismiss()
                    viewModel.deleteAllCharacters()
                }
                .show()
            true
        }
        setupSwipeToRemove()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.uiState.collect(::render) }
        }
    }

    private fun openDetails(id: Int) {
        startActivity(
            Intent(this, DetailsActivity::class.java).putExtra(DetailsViewModel.CHARACTER_ID, id)
        )
    }

    private fun render(state: SavedCharactersUiState) = binding.apply {
        val loadFailed = state.error == SavedCharactersError.LOAD
        val hasCharacters = state.characters.isNotEmpty()
        savedAdapter.canRemove = !state.isUpdating
        savedAdapter.submitList(state.characters)
        if (state.characters.none { it.id == swipedCharacterId }) swipedCharacterId = null

        pbSaved.isVisible = state.isLoading || state.isUpdating
        pbSaved.contentDescription =
            getString(if (state.isLoading) R.string.saved_loading else R.string.saved_updating)
        rvSavedCharacters.isVisible = !state.isLoading && hasCharacters && !loadFailed
        savedEmptyState.isVisible = !state.isLoading && (!hasCharacters || loadFailed)
        savedEmptyTitle.setText(
            if (loadFailed) R.string.saved_load_failed else R.string.saved_empty_title
        )
        savedEmptyMessage.isVisible = !loadFailed
        savedEmptyAction.setText(if (loadFailed) R.string.retry else R.string.saved_browse_characters)
        savedEmptyAction.setOnClickListener {
            if (loadFailed) viewModel.observeCharacters() else finish()
        }
        topUserAppBar.menu.findItem(R.id.clear_saved_collection).isEnabled =
            !state.isLoading && !state.isUpdating && hasCharacters && !loadFailed

        state.removal?.let { removal ->
            undoSnackbar?.dismiss()
            undoSnackbar = Snackbar.make(
                root,
                getString(R.string.character_removed, removal.name),
                Snackbar.LENGTH_LONG,
            ).setAnchorView(navigation.root)
                .setAction(R.string.undo) { viewModel.undoDelete(removal.id) }
                .also { it.show() }
            viewModel.acknowledgeRemoval()
        }
        if (state.error != null && !loadFailed) {
            Snackbar.make(root, R.string.collection_update_failed, Snackbar.LENGTH_LONG)
                .setAnchorView(navigation.root)
                .show()
            viewModel.acknowledgeError()
            // A failed write leaves the Room list unchanged. Restore the swiped row explicitly.
            swipedCharacterId?.let { id ->
                val position = savedAdapter.currentList.indexOfFirst { it.id == id }
                if (position >= 0) savedAdapter.notifyItemChanged(position)
            }
            swipedCharacterId = null
        }
    }

    private fun setupSwipeToRemove() {
        val callback =
            object :
                ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.START or ItemTouchHelper.END) {
                override fun getSwipeDirs(
                    recyclerView: RecyclerView,
                    viewHolder: RecyclerView.ViewHolder,
                ): Int =
                    if (viewModel.uiState.value.isUpdating) 0
                    else super.getSwipeDirs(recyclerView, viewHolder)

                override fun onMove(
                    recyclerView: RecyclerView,
                    viewHolder: RecyclerView.ViewHolder,
                    target: RecyclerView.ViewHolder,
                ): Boolean = false

                override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                    val position = viewHolder.bindingAdapterPosition
                    val character = savedAdapter.currentList.getOrNull(position) ?: return
                    if (viewModel.uiState.value.isUpdating) {
                        savedAdapter.notifyItemChanged(position)
                        return
                    }
                    swipedCharacterId = character.id
                    viewModel.deleteCharacter(character.id)
                }
            }
        ItemTouchHelper(callback).attachToRecyclerView(binding.rvSavedCharacters)
    }

    override fun onDestroy() {
        undoSnackbar?.dismiss()
        super.onDestroy()
        _binding = null
    }
}
