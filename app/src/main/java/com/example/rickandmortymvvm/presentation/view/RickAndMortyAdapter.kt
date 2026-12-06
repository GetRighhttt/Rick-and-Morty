package com.example.rickandmortymvvm.presentation.view

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.paging.PagingDataAdapter
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.example.rickandmortymvvm.R
import com.example.rickandmortymvvm.core.util.setImage
import com.example.rickandmortymvvm.presentation.character.model.CharacterUiModel

/**
 * Binds paged characters to portrait cards or to rows when system text is enlarged.
 *
 * @author Stefan Bayne
 * @since 2023-05-05
 */
class RickAndMortyAdapter(
    private val useRows: Boolean,
    private val onCharacterClick: (CharacterUiModel) -> Unit,
) : PagingDataAdapter<CharacterUiModel, RickAndMortyAdapter.ViewHolder>(diffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val layout = if (useRows) R.layout.rm_gallery_row else R.layout.rm_list_item
        return ViewHolder(LayoutInflater.from(parent.context).inflate(layout, parent, false))
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        getItem(position)?.let(holder::bind)
    }

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val portrait = view.findViewById<ImageView>(R.id.rm_image)
        private val name = view.findViewById<TextView>(R.id.rm_full_name)
        private val metadata = view.findViewById<TextView>(R.id.rm_species)

        fun bind(character: CharacterUiModel) {
            name.text = character.name
            metadata.text = if (useRows) {
                itemView.context.getString(
                    R.string.character_row_metadata,
                    character.species,
                    character.gender,
                    character.status,
                )
            } else {
                itemView.context.getString(
                    R.string.character_summary,
                    character.status,
                    character.species,
                )
            }
            portrait.setImage(character.imageUrl, portrait)
            itemView.setOnClickListener { onCharacterClick(character) }
        }
    }

    private companion object {
        val diffCallback = object : DiffUtil.ItemCallback<CharacterUiModel>() {
            override fun areItemsTheSame(oldItem: CharacterUiModel, newItem: CharacterUiModel) =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: CharacterUiModel, newItem: CharacterUiModel) =
                oldItem == newItem
        }
    }
}
