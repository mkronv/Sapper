package com.example.lr6_sapper.ui

import android.os.Bundle
import android.view.View
import android.widget.RadioGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.lr6_sapper.R
import com.example.lr6_sapper.model.Difficulty
import com.example.lr6_sapper.util.GamePreferences

class SettingsActivity : AppCompatActivity() {

    private lateinit var preferences: GamePreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        hideStatusBar()
        setContentView(R.layout.activity_settings)

        preferences = GamePreferences(this)
        val difficultyGroup = findViewById<RadioGroup>(R.id.difficultyGroup)
        difficultyGroup.check(preferences.difficulty.toRadioButtonId())

        findViewById<View>(R.id.btnSave).setOnClickListener {
            val difficulty = Difficulty.fromRadioButtonId(difficultyGroup.checkedRadioButtonId)
            preferences.difficulty = difficulty
            Toast.makeText(this, R.string.settings_saved, Toast.LENGTH_SHORT).show()
            finish()
        }

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
    }

    private fun hideStatusBar() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView)
            .hide(WindowInsetsCompat.Type.statusBars())
    }

    private fun Difficulty.toRadioButtonId(): Int = when (this) {
        Difficulty.BEGINNER -> R.id.rbBeginner
        Difficulty.INTERMEDIATE -> R.id.rbIntermediate
        Difficulty.EXPERT -> R.id.rbExpert
    }

    private fun Difficulty.Companion.fromRadioButtonId(id: Int): Difficulty = when (id) {
        R.id.rbIntermediate -> Difficulty.INTERMEDIATE
        R.id.rbExpert -> Difficulty.EXPERT
        else -> Difficulty.BEGINNER
    }
}
