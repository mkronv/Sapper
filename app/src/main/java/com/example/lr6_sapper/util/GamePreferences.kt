package com.example.lr6_sapper.util

import android.content.Context
import androidx.core.content.edit
import com.example.lr6_sapper.model.Difficulty

/** Хранит выбранный уровень сложности между запусками приложения. */
class GamePreferences(context: Context) {

    private val preferences = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    var difficulty: Difficulty
        get() = Difficulty.fromName(preferences.getString(KEY_DIFFICULTY, null))
        set(value) {
            preferences.edit {
                putString(KEY_DIFFICULTY, value.name)
            }
        }

    private companion object {
        const val PREFERENCES_NAME = "sapper_settings"
        const val KEY_DIFFICULTY = "difficulty"
    }
}
