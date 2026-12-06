package com.example.rickandmortymvvm.presentation.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.rickandmortymvvm.domain.character.model.Character
import com.example.rickandmortymvvm.domain.character.repository.CharacterRepository
import com.example.rickandmortymvvm.presentation.character.mapper.toUiModel
import com.example.rickandmortymvvm.presentation.character.model.CharacterSaveResult
import com.example.rickandmortymvvm.presentation.character.model.CharacterSavedState
import com.example.rickandmortymvvm.presentation.character.model.DetailsUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Loads the profile by its restored ID and observes changes to its collection membership.
 *
 * @author Stefan Bayne
 * @since 2023-05-05
 */
@HiltViewModel
class DetailsViewModel
@Inject
constructor(
    private val repository: CharacterRepository,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val _uiState = MutableStateFlow(DetailsUiState())
    val uiState = _uiState.asStateFlow()
    private var character: Character? = null
    private var loadJob: Job? = null
    private var observationJob: Job? = null

    init {
        loadCharacter()
        observeSavedState()
    }

    fun loadCharacter() {
        if (_uiState.value.isSaving) return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            character = null
            _uiState.update { it.copy(character = null, isLoading = true, loadFailed = false) }
            try {
                val id = requireNotNull(savedStateHandle.get<Int>(CHARACTER_ID))
                val loaded = repository.getCharacter(id)
                character = loaded
                _uiState.update { it.copy(character = loaded.toUiModel(), isLoading = false) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _uiState.update { it.copy(isLoading = false, loadFailed = true) }
            }
        }
    }

    fun toggleSaved() {
        when (_uiState.value.savedState) {
            CharacterSavedState.LOADING -> Unit
            CharacterSavedState.UNSAVED -> updateSaved(save = true)
            CharacterSavedState.SAVED -> updateSaved(save = false)
            CharacterSavedState.UNAVAILABLE -> observeSavedState()
        }
    }

    fun undoRemoval() {
        if (_uiState.value.savedState == CharacterSavedState.UNSAVED) updateSaved(save = true)
    }

    private fun observeSavedState() {
        val id = savedStateHandle.get<Int>(CHARACTER_ID) ?: return
        observationJob?.cancel()
        _uiState.update { it.copy(savedState = CharacterSavedState.LOADING) }
        observationJob = viewModelScope.launch {
            try {
                repository.savedCharacters().collect { characters ->
                    val savedState = savedState(characters.any { it.id == id })
                    _uiState.update { it.copy(savedState = savedState) }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _uiState.update { it.copy(savedState = CharacterSavedState.UNAVAILABLE) }
            }
        }
    }

    private fun updateSaved(save: Boolean) {
        val currentCharacter = character ?: return
        if (_uiState.value.isSaving) return
        _uiState.update { it.copy(isSaving = true, saveResult = null) }
        viewModelScope.launch {
            try {
                if (save) repository.saveCharacter(currentCharacter)
                else repository.deleteCharacter(currentCharacter.id)
                _uiState.update {
                    it.copy(
                        savedState = savedState(save),
                        saveResult = if (save) CharacterSaveResult.SAVED else CharacterSaveResult.REMOVED,
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(saveResult = CharacterSaveResult.FAILED)
                }
            } finally {
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }

    private fun savedState(saved: Boolean) =
        if (saved) CharacterSavedState.SAVED else CharacterSavedState.UNSAVED

    fun acknowledgeSaveResult() {
        _uiState.update { it.copy(saveResult = null) }
    }

    companion object {
        const val CHARACTER_ID = "character_id"
    }
}
