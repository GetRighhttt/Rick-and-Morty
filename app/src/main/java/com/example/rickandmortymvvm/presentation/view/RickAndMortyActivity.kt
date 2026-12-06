package com.example.rickandmortymvvm.presentation.view

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.paging.CombinedLoadStates
import androidx.paging.LoadState
import androidx.recyclerview.widget.GridLayoutManager
import com.example.rickandmortymvvm.R
import com.example.rickandmortymvvm.core.util.applySystemBarsPadding
import com.example.rickandmortymvvm.databinding.ActivityRickAndMortyBinding
import com.example.rickandmortymvvm.presentation.character.model.CharacterFilters
import com.example.rickandmortymvvm.presentation.character.model.CharacterGender
import com.example.rickandmortymvvm.presentation.character.model.CharacterUiModel
import com.example.rickandmortymvvm.presentation.viewmodel.DetailsViewModel
import com.example.rickandmortymvvm.presentation.viewmodel.RickAndMortyViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Renders the paged portrait gallery and keeps search and filter controls in sync with the
 * ViewModel. Saved opens above Browse so the current results and scroll position are retained.
 *
 * @author Stefan Bayne
 * @since 2023-05-01
 */
@AndroidEntryPoint
class RickAndMortyActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRickAndMortyBinding
    private val viewModel: RickAndMortyViewModel by viewModels()
    private lateinit var charactersAdapter: RickAndMortyAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityRickAndMortyBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setupInsets()
        setupNavigation()
        setupGallery()
        setupSearch()
        setupFilters()
        observeScreenState()
    }

    private fun setupInsets() = binding.apply {
        toolBarLayout.applySystemBarsPadding(applyTop = true)
        navigation.root.applySystemBarsPadding(applyBottom = true)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val keyboard = insets.getInsets(WindowInsetsCompat.Type.ime())
            navigation.root.isVisible = !insets.isVisible(WindowInsetsCompat.Type.ime())
            view.updatePadding(left = bars.left, right = bars.right, bottom = keyboard.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(root)
    }

    private fun setupNavigation() = binding.apply {
        navigation.root.selectedItemId = R.id.destination_browse
        navigation.root.setOnItemSelectedListener { item ->
            if (item.itemId == R.id.destination_saved) {
                startActivity(Intent(this@RickAndMortyActivity, SavedActivity::class.java))
            }
            // Saved has its own selected tab; keep Browse selected when the user returns.
            false
        }
        topUserAppBar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.edit_local_name -> editLocalName()
                R.id.open_show_site -> openLink("https://www.adultswim.com/videos/rick-and-morty/rick-and-morty")
                R.id.open_youtube -> openLink("https://www.youtube.com/results?search_query=rick+and+morty")
                R.id.share_app -> shareApp()
                else -> return@setOnMenuItemClickListener false
            }
            true
        }
    }

    private fun editLocalName() {
        val field = TextInputLayout(this).apply {
            hint = getString(R.string.local_profile_hint)
        }
        val input = TextInputEditText(field.context).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            maxLines = 1
            setText(viewModel.localName)
            setSelection(length())
        }
        field.addView(input, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        val container = FrameLayout(this).apply {
            val spacing = resources.getDimensionPixelSize(R.dimen.profile_dialog_horizontal_padding)
            setPaddingRelative(spacing, spacing / 2, spacing, 0)
            addView(field, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.local_profile_name)
            .setView(container)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save) { _, _ ->
                viewModel.updateLocalName(input.text.toString())
            }
            .show()
    }

    private fun openLink(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
        } catch (_: ActivityNotFoundException) {
            Snackbar.make(binding.root, R.string.no_link_handler, Snackbar.LENGTH_SHORT)
                .setAnchorView(binding.navigation.root)
                .show()
        }
    }

    private fun shareApp() {
        val message = getString(
            R.string.share_app_message,
            "https://github.com/GetRighhttt/RickAndMortyAndroidMVVM",
        )
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        startActivity(Intent.createChooser(share, getString(R.string.share_app)))
    }

    private fun observeScreenState() = lifecycleScope.launch {
        repeatOnLifecycle(Lifecycle.State.STARTED) {
            launch {
                viewModel.characters.collectLatest { page -> charactersAdapter.submitData(page) }
            }
            launch {
                charactersAdapter.loadStateFlow.collectLatest(::renderLoadState)
            }
            launch {
                viewModel.filters.collectLatest(::renderFilters)
            }
        }
    }

    private fun setupGallery() = binding.apply {
        val useRows = resources.configuration.fontScale >= 1.3f
        charactersAdapter = RickAndMortyAdapter(useRows, ::openDetails)
        val header = RMLoadStateAdapter { charactersAdapter.retry() }
        rvRmList.adapter = charactersAdapter.withLoadStateHeaderAndFooter(
            header = header,
            footer = RMLoadStateAdapter { charactersAdapter.retry() },
        )
        val columns = if (useRows) 1 else resources.getInteger(R.integer.character_grid_columns)
        rvRmList.layoutManager = GridLayoutManager(this@RickAndMortyActivity, columns).apply {
            spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                override fun getSpanSize(position: Int): Int {
                    val firstCharacter = header.itemCount
                    val charactersEnd = firstCharacter + charactersAdapter.itemCount
                    return if (position in firstCharacter until charactersEnd) 1 else spanCount
                }
            }
        }
        rvRmList.setHasFixedSize(true)
        refreshRetry.setOnClickListener { charactersAdapter.retry() }
        clearFilters.setOnClickListener { viewModel.showAllCharacters() }
    }

    private fun setupSearch() = binding.apply {
        renderFilters(viewModel.filters.value)
        rmSearchView.doAfterTextChanged { text ->
            val query = text.toString()
            if (query != viewModel.filters.value.query) {
                rvRmList.scrollToPosition(0)
                viewModel.searchCharacters(query)
            }
        }
        searchCard.setEndIconOnClickListener { rmSearchView.text?.clear() }
        rmSearchView.setOnEditorActionListener { _, action, _ ->
            if (action != EditorInfo.IME_ACTION_SEARCH) return@setOnEditorActionListener false
            dismissSearchKeyboard()
            true
        }
    }

    private fun dismissSearchKeyboard() {
        WindowInsetsControllerCompat(window, binding.root).hide(WindowInsetsCompat.Type.ime())
        binding.root.requestFocus()
    }

    private fun renderLoadState(loadStates: CombinedLoadStates) = binding.apply {
        val refresh = loadStates.refresh
        val hasItems = charactersAdapter.itemCount > 0
        val showEmptyState =
            refresh is LoadState.NotLoading && loadStates.append.endOfPaginationReached && !hasItems
        val showErrorState = refresh is LoadState.Error

        pbRm.isVisible = refresh is LoadState.Loading
        rvRmList.isVisible = hasItems && !showErrorState
        refreshState.isVisible = showEmptyState || showErrorState
        refreshRetry.isVisible = showErrorState
        clearFilters.isVisible = showEmptyState && viewModel.filters.value != CharacterFilters()
        refreshMessage.setText(
            if (showErrorState) R.string.characters_failed_to_load else R.string.no_characters_found
        )
    }

    private fun setupFilters() = binding.apply {
        genderFilters.setOnCheckedStateChangeListener { _, checkedIds ->
            val gender = when (checkedIds.firstOrNull()) {
                R.id.filter_male -> CharacterGender.MALE
                R.id.filter_female -> CharacterGender.FEMALE
                else -> CharacterGender.ALL
            }
            if (gender != viewModel.filters.value.gender) {
                rvRmList.scrollToPosition(0)
                viewModel.filterByGender(gender)
            }
        }
    }

    private fun renderFilters(filters: CharacterFilters) = binding.apply {
        if (rmSearchView.text.toString() != filters.query) {
            rmSearchView.setText(filters.query)
            rmSearchView.setSelection(filters.query.length)
        }
        searchCard.isEndIconVisible = filters.query.isNotEmpty()
        genderFilters.check(
            when (filters.gender) {
                CharacterGender.MALE -> R.id.filter_male
                CharacterGender.FEMALE -> R.id.filter_female
                CharacterGender.ALL -> R.id.filter_all
            }
        )
    }

    private fun openDetails(character: CharacterUiModel) {
        dismissSearchKeyboard()
        val intent = Intent(this, DetailsActivity::class.java)
            .putExtra(DetailsViewModel.CHARACTER_ID, character.id)
        startActivity(intent)
    }
}
