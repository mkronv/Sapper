package com.example.lr6_sapper.ui

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.lr6_sapper.R
import com.example.lr6_sapper.model.Difficulty
import com.example.lr6_sapper.util.GamePreferences
import com.example.lr6_sapper.util.GameProgressDbHelper
import com.example.lr6_sapper.view.MinesweeperBoardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.Locale

class GameActivity : AppCompatActivity() {

    private lateinit var board: MinesweeperBoardView
    private lateinit var preferences: GamePreferences
    private lateinit var progressDb: GameProgressDbHelper

    private lateinit var tvMines: TextView
    private lateinit var tvTimer: TextView
    private lateinit var tvStatus: TextView
    private lateinit var tvStats: TextView

    private lateinit var btnRestart: ImageButton
    private lateinit var btnFlag: ImageButton
    private lateinit var btnShovel: ImageButton

    private val handler = Handler(Looper.getMainLooper())

    private var seconds = 0
    private var timerRunning = false
    private var gameFinished = false
    private var resultRecorded = false
    private var difficulty = Difficulty.BEGINNER

    private val timerRunnable = object : Runnable {
        override fun run() {
            if (timerRunning) {
                seconds++
                updateTimer()
                handler.postDelayed(this, 1000)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        hideStatusBar()
        setContentView(R.layout.activity_game)

        preferences = GamePreferences(this)
        progressDb = GameProgressDbHelper(this)
        board = findViewById(R.id.gameBoard)

        tvMines = findViewById(R.id.tvMines)
        tvTimer = findViewById(R.id.tvTimer)
        tvStatus = findViewById(R.id.tvStatus)
        tvStats = findViewById(R.id.tvStats)

        btnRestart = findViewById(R.id.btnRestart)
        btnFlag = findViewById(R.id.btnFlag)
        btnShovel = findViewById(R.id.btnShovel)

        board.onMineCountChanged = { count ->
            tvMines.text = String.format(Locale.US, "%03d", count)
        }

        board.onGameStarted = { startTimer() }

        board.onToolModeChanged = {
            updateToolButtons()
            if (!gameFinished) {
                tvStatus.text = if (board.flagMode) {
                    getString(R.string.status_flag_prompt)
                } else {
                    idleStatus()
                }
            }
        }

        board.onGameEnded = { won ->
            gameFinished = true
            stopTimer()

            tvStatus.setText(
                if (won) R.string.status_win else R.string.status_lose
            )
            btnRestart.setImageResource(
                if (won) R.drawable.ic_win else R.drawable.ic_sad
            )
            updateToolButtons()

            recordGameResultIfNeeded(won)
            saveProgress()
        }

        btnRestart.setOnClickListener { restartGame() }

        btnFlag.setOnClickListener {
            if (gameFinished) return@setOnClickListener
            board.setFlagMode(!board.flagMode)
        }

        btnShovel.setOnClickListener {
            if (gameFinished) return@setOnClickListener
            board.setShovelMode(!board.shovelMode)
        }

        difficulty = preferences.difficulty
        if (!restoreProgressIfPossible()) {
            restartGame()
        } else {
            updateStatsLabel()
        }
    }

    private fun updateToolButtons() {
        btnFlag.setBackgroundResource(
            if (board.flagMode) R.drawable.tile_open else R.drawable.tile_closed
        )
        btnShovel.setBackgroundResource(
            if (board.shovelMode) R.drawable.tile_open else R.drawable.tile_closed
        )

        btnShovel.alpha = 1f
        btnShovel.isEnabled = true
    }

    private fun startTimer() {
        if (timerRunning || gameFinished) return
        timerRunning = true
        handler.postDelayed(timerRunnable, 1000)
    }

    private fun stopTimer() {
        timerRunning = false
        handler.removeCallbacks(timerRunnable)
    }

    private fun updateTimer() {
        tvTimer.text = String.format(Locale.US, "%03d", seconds.coerceAtMost(999))
    }

    private fun restartGame() {
        stopTimer()
        gameFinished = false
        resultRecorded = false

        seconds = 0
        updateTimer()

        difficulty = preferences.difficulty
        board.configure(difficulty)

        btnRestart.setImageResource(R.drawable.ic_smile)
        // По умолчанию включаем режим лопаты (обычное открытие клеток).
        board.setShovelMode(true)
        tvStatus.text = idleStatus()
        updateToolButtons()
        updateStatsLabel()
        progressDb.clearProgress()
        saveProgress()
    }

    private fun restoreProgressIfPossible(): Boolean {
        val save = progressDb.loadProgress() ?: return false
        val savedDifficulty = Difficulty.fromName(save.difficultyName)
        if (savedDifficulty != difficulty) {
            progressDb.clearProgress()
            return false
        }

        val restored = board.restoreState(save)
        if (!restored) {
            progressDb.clearProgress()
            return false
        }

        seconds = save.seconds.coerceAtLeast(0)
        updateTimer()
        gameFinished = board.isGameOver
        resultRecorded = save.statsRecorded

        if (gameFinished) {
            tvStatus.setText(if (board.isGameWon) R.string.status_win else R.string.status_lose)
            btnRestart.setImageResource(if (board.isGameWon) R.drawable.ic_win else R.drawable.ic_sad)
            // На случай старых сохранений, где игра завершена, но статистика ещё не записана.
            recordGameResultIfNeeded(board.isGameWon)
        } else {
            btnRestart.setImageResource(R.drawable.ic_smile)
            board.setShovelMode(true)
            tvStatus.text = idleStatus()
            if (board.isGameInitialized) {
                startTimer()
            }
        }

        updateToolButtons()
        updateStatsLabel()
        Toast.makeText(this, R.string.status_progress_restored, Toast.LENGTH_SHORT).show()
        return true
    }

    private fun recordGameResultIfNeeded(won: Boolean) {
        if (resultRecorded) return

        if (won) {
            val result = progressDb.recordWin(difficulty, seconds)
            resultRecorded = true
            updateStatsLabel(result.stats.wins, result.stats.losses, result.stats.bestTimeSeconds)

            if (result.isNewRecord) {
                val message = if (result.previousBestSeconds == null) {
                    getString(
                        R.string.record_message_first,
                        difficulty.title,
                        seconds.coerceAtLeast(0),
                        result.stats.wins,
                        result.stats.losses
                    )
                } else {
                    getString(
                        R.string.record_message,
                        difficulty.title,
                        seconds.coerceAtLeast(0),
                        result.previousBestSeconds,
                        result.stats.wins,
                        result.stats.losses
                    )
                }

                MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.record_title)
                    .setMessage(message)
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
            }
        } else {
            val stats = progressDb.recordLoss(difficulty)
            resultRecorded = true
            updateStatsLabel(stats.wins, stats.losses, stats.bestTimeSeconds)
        }
    }

    private fun updateStatsLabel() {
        val stats = progressDb.getStats(difficulty)
        updateStatsLabel(stats.wins, stats.losses, stats.bestTimeSeconds)
    }

    private fun updateStatsLabel(wins: Int, losses: Int, bestTimeSeconds: Int?) {
        val best = bestTimeSeconds?.let { formatSeconds(it) } ?: getString(R.string.stats_no_record)
        tvStats.text = getString(R.string.stats_format, wins, losses, best)
    }

    private fun formatSeconds(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val minutes = safe / 60
        val secs = safe % 60
        return String.format(Locale.US, "%d:%02d", minutes, secs)
    }

    private fun saveProgress() {
        val save = board.exportSavedGame(difficulty.name, seconds, resultRecorded)
        progressDb.saveProgress(save)
    }

    private fun idleStatus(): String = difficulty.title.uppercase(Locale.getDefault())

    private fun hideStatusBar() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView)
            .hide(WindowInsetsCompat.Type.statusBars())
    }

    override fun onStop() {
        saveProgress()
        super.onStop()
    }

    override fun onDestroy() {
        stopTimer()
        super.onDestroy()
    }
}
