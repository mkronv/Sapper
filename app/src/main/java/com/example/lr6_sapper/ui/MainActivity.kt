package com.example.lr6_sapper.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.lr6_sapper.R
import com.example.lr6_sapper.util.GamePreferences

class MainActivity : AppCompatActivity() {

    private lateinit var preferences: GamePreferences
    private lateinit var tvDifficultyName: TextView
    private lateinit var tvDifficultyDesc: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        hideStatusBar()
        setContentView(R.layout.activity_main)

        preferences = GamePreferences(this)
        tvDifficultyName = findViewById(R.id.tvDifficultyName)
        tvDifficultyDesc = findViewById(R.id.tvDifficultyDesc)

        findViewById<View>(R.id.btnStart).setOnClickListener {
            startActivity(Intent(this, GameActivity::class.java))
        }

        findViewById<View>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        findViewById<View>(R.id.btnRules).setOnClickListener {
            startActivity(Intent(this, RulesActivity::class.java))
        }

        findViewById<View>(R.id.btnAuthor).setOnClickListener {
            startActivity(Intent(this, AuthorActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        val difficulty = preferences.difficulty
        tvDifficultyName.text = difficulty.title
        tvDifficultyDesc.text = difficulty.description
    }

    private fun hideStatusBar() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView)
            .hide(WindowInsetsCompat.Type.statusBars())
    }
}
