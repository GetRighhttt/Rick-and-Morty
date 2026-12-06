package com.example.rickandmortymvvm.presentation.view

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.constraintlayout.widget.ConstraintSet
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.rickandmortymvvm.R
import com.example.rickandmortymvvm.core.util.setImage
import com.example.rickandmortymvvm.databinding.SavedCharacterItemBinding
import com.example.rickandmortymvvm.presentation.character.model.CharacterUiModel

/**
 * Binds saved-character rows and dispatches separate open and remove actions.
 *
 * @author Stefan Bayne
 * @since 2023-05-22
 */
class SavedCharactersAdapter(
    private val onOpen: (Int) -> Unit,
    private val onRemove: (Int) -> Unit,
) : ListAdapter<CharacterUiModel, SavedCharactersAdapter.ViewHolder>(diffCallback) {

    var canRemove = true
        set(value) {
            if (field == value) return
            field = value
            notifyItemRangeChanged(0, itemCount, RemoveEnabledChanged)
        }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding =
            SavedCharacterItemBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        if (parent.resources.configuration.fontScale >= 1.3f) {
            // Move the action below the copy to leave room for character names at large text sizes.
            ConstraintSet().apply {
                clone(binding.rowContent)
                clear(R.id.character_details, ConstraintSet.BOTTOM)
                connect(
                    R.id.character_details, ConstraintSet.END, ConstraintSet.PARENT_ID,
                    ConstraintSet.END,
                )
                connect(
                    R.id.remove_character, ConstraintSet.TOP, R.id.character_details,
                    ConstraintSet.BOTTOM,
                )
                applyTo(binding.rowContent)
            }
        }
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
        holder.setRemoveEnabled(canRemove)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int, payloads: MutableList<Any>) {
        if (payloads.isNotEmpty() && payloads.all { it == RemoveEnabledChanged }) {
            holder.setRemoveEnabled(canRemove)
        } else {
            onBindViewHolder(holder, position)
        }
    }

    inner class ViewHolder(private val binding: SavedCharacterItemBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(character: CharacterUiModel) = binding.apply {
            val context = root.context
            characterName.text = character.name
            characterMetadata.text = context.getString(
                R.string.saved_character_metadata,
                character.species,
                character.gender,
                character.status,
            )
            characterPortrait.setImage(character.imageUrl, characterPortrait)
            characterDetails.setOnClickListener { onOpen(character.id) }
            removeCharacter.contentDescription =
                context.getString(R.string.saved_remove_character, character.name)
            removeCharacter.setOnClickListener { onRemove(character.id) }
        }

        fun setRemoveEnabled(enabled: Boolean) {
            binding.removeCharacter.isEnabled = enabled
        }
    }

    private object RemoveEnabledChanged

    private companion object {
        val diffCallback =
            object : DiffUtil.ItemCallback<CharacterUiModel>() {
                override fun areItemsTheSame(oldItem: CharacterUiModel, newItem: CharacterUiModel) =
                    oldItem.id == newItem.id

                override fun areContentsTheSame(oldItem: CharacterUiModel, newItem: CharacterUiModel) =
                    oldItem == newItem
            }
    }
}
