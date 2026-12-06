package com.example.rickandmortymvvm.presentation.character.model

/**
 * Publishes the profile and its saved state together so the view can render the correct action.
 *
 * @author Stefan Bayne
 * @since 2026-10-24
 */
data class DetailsUiState(
    val character: CharacterUiModel? = null,
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val savedState: CharacterSavedState = CharacterSavedState.LOADING,
    val isSaving: Boolean = false,
    val saveResult: CharacterSaveResult? = null,
)
