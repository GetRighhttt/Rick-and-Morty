package com.example.rickandmortymvvm.data.profile

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * Stores the optional collection name under the key used by previous versions of the app.
 *
 * @author Stefan Bayne
 * @since 2026-12-05
 */
class LocalProfilePreferences @Inject constructor(@ApplicationContext context: Context) {

    private val preferences = context.getSharedPreferences("sharedPrefs", Context.MODE_PRIVATE)

    var name: String
        get() = preferences.getString(NAME_KEY, "").orEmpty()
        set(value) = preferences.edit { putString(NAME_KEY, value) }

    private companion object {
        const val NAME_KEY = "LOGIN"
    }
}
