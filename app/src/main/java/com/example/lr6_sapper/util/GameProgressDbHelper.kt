package com.example.lr6_sapper.util

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.lr6_sapper.model.Difficulty

data class SavedGame(
    val difficultyName: String,
    val rows: Int,
    val columns: Int,
    val mineCount: Int,
    val seconds: Int,
    val initialized: Boolean,
    val gameOver: Boolean,
    val won: Boolean,
    val revealedSafe: Int,
    val totalMines: Int,
    val flagsCount: Int,
    val hitRow: Int,
    val hitCol: Int,
    val cellsData: String,
    val statsRecorded: Boolean = false
)

data class DifficultyStats(
    val difficulty: Difficulty,
    val wins: Int,
    val losses: Int,
    val bestTimeSeconds: Int?
)

data class WinRecordResult(
    val stats: DifficultyStats,
    val isNewRecord: Boolean,
    val previousBestSeconds: Int?
)

/**
 * Небольшая SQLite-база для сохранения прогресса текущей игры
 * и статистики побед/поражений по уровням сложности.
 */
class GameProgressDbHelper(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        createProgressTable(db)
        createStatsTable(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            createStatsTable(db)
            // Добавляем флаг учёта статистики в сохранение текущей игры, не теряя сам прогресс.
            runCatching {
                db.execSQL(
                    "ALTER TABLE $TABLE_PROGRESS ADD COLUMN $COL_STATS_RECORDED INTEGER NOT NULL DEFAULT 0"
                )
            }
        }
        createProgressTable(db)
        createStatsTable(db)
    }

    private fun createProgressTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_PROGRESS (
                $COL_ID INTEGER PRIMARY KEY,
                $COL_DIFFICULTY TEXT NOT NULL,
                $COL_ROWS INTEGER NOT NULL,
                $COL_COLUMNS INTEGER NOT NULL,
                $COL_MINE_COUNT INTEGER NOT NULL,
                $COL_SECONDS INTEGER NOT NULL,
                $COL_INITIALIZED INTEGER NOT NULL,
                $COL_GAME_OVER INTEGER NOT NULL,
                $COL_WON INTEGER NOT NULL,
                $COL_REVEALED_SAFE INTEGER NOT NULL,
                $COL_TOTAL_MINES INTEGER NOT NULL,
                $COL_FLAGS_COUNT INTEGER NOT NULL,
                $COL_HIT_ROW INTEGER NOT NULL,
                $COL_HIT_COL INTEGER NOT NULL,
                $COL_CELLS TEXT NOT NULL,
                $COL_STATS_RECORDED INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    private fun createStatsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_STATS (
                $COL_DIFFICULTY TEXT PRIMARY KEY,
                $COL_WINS INTEGER NOT NULL DEFAULT 0,
                $COL_LOSSES INTEGER NOT NULL DEFAULT 0,
                $COL_BEST_TIME INTEGER
            )
            """.trimIndent()
        )
    }

    fun saveProgress(game: SavedGame) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_ID, 1)
            put(COL_DIFFICULTY, game.difficultyName)
            put(COL_ROWS, game.rows)
            put(COL_COLUMNS, game.columns)
            put(COL_MINE_COUNT, game.mineCount)
            put(COL_SECONDS, game.seconds)
            put(COL_INITIALIZED, if (game.initialized) 1 else 0)
            put(COL_GAME_OVER, if (game.gameOver) 1 else 0)
            put(COL_WON, if (game.won) 1 else 0)
            put(COL_REVEALED_SAFE, game.revealedSafe)
            put(COL_TOTAL_MINES, game.totalMines)
            put(COL_FLAGS_COUNT, game.flagsCount)
            put(COL_HIT_ROW, game.hitRow)
            put(COL_HIT_COL, game.hitCol)
            put(COL_CELLS, game.cellsData)
            put(COL_STATS_RECORDED, if (game.statsRecorded) 1 else 0)
        }
        db.insertWithOnConflict(TABLE_PROGRESS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun loadProgress(): SavedGame? {
        val db = readableDatabase
        db.query(
            TABLE_PROGRESS,
            null,
            "$COL_ID = ?",
            arrayOf("1"),
            null,
            null,
            null
        ).use { cursor ->
            if (!cursor.moveToFirst()) return null
            val statsRecordedIndex = cursor.getColumnIndex(COL_STATS_RECORDED)
            val statsRecorded = if (statsRecordedIndex >= 0) {
                cursor.getInt(statsRecordedIndex) == 1
            } else {
                false
            }
            return SavedGame(
                difficultyName = cursor.getString(cursor.getColumnIndexOrThrow(COL_DIFFICULTY)),
                rows = cursor.getInt(cursor.getColumnIndexOrThrow(COL_ROWS)),
                columns = cursor.getInt(cursor.getColumnIndexOrThrow(COL_COLUMNS)),
                mineCount = cursor.getInt(cursor.getColumnIndexOrThrow(COL_MINE_COUNT)),
                seconds = cursor.getInt(cursor.getColumnIndexOrThrow(COL_SECONDS)),
                initialized = cursor.getInt(cursor.getColumnIndexOrThrow(COL_INITIALIZED)) == 1,
                gameOver = cursor.getInt(cursor.getColumnIndexOrThrow(COL_GAME_OVER)) == 1,
                won = cursor.getInt(cursor.getColumnIndexOrThrow(COL_WON)) == 1,
                revealedSafe = cursor.getInt(cursor.getColumnIndexOrThrow(COL_REVEALED_SAFE)),
                totalMines = cursor.getInt(cursor.getColumnIndexOrThrow(COL_TOTAL_MINES)),
                flagsCount = cursor.getInt(cursor.getColumnIndexOrThrow(COL_FLAGS_COUNT)),
                hitRow = cursor.getInt(cursor.getColumnIndexOrThrow(COL_HIT_ROW)),
                hitCol = cursor.getInt(cursor.getColumnIndexOrThrow(COL_HIT_COL)),
                cellsData = cursor.getString(cursor.getColumnIndexOrThrow(COL_CELLS)),
                statsRecorded = statsRecorded
            )
        }
    }

    fun clearProgress() {
        writableDatabase.delete(TABLE_PROGRESS, "$COL_ID = ?", arrayOf("1"))
    }

    fun getStats(difficulty: Difficulty): DifficultyStats {
        return getStats(readableDatabase, difficulty)
    }

    private fun getStats(db: SQLiteDatabase, difficulty: Difficulty): DifficultyStats {
        db.query(
            TABLE_STATS,
            arrayOf(COL_WINS, COL_LOSSES, COL_BEST_TIME),
            "$COL_DIFFICULTY = ?",
            arrayOf(difficulty.name),
            null,
            null,
            null
        ).use { cursor ->
            if (!cursor.moveToFirst()) {
                return DifficultyStats(difficulty, 0, 0, null)
            }
            val bestIndex = cursor.getColumnIndexOrThrow(COL_BEST_TIME)
            val best = if (cursor.isNull(bestIndex)) null else cursor.getInt(bestIndex)
            return DifficultyStats(
                difficulty = difficulty,
                wins = cursor.getInt(cursor.getColumnIndexOrThrow(COL_WINS)),
                losses = cursor.getInt(cursor.getColumnIndexOrThrow(COL_LOSSES)),
                bestTimeSeconds = best
            )
        }
    }

    fun recordLoss(difficulty: Difficulty): DifficultyStats {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val current = getStats(db, difficulty)
            val updated = current.copy(losses = current.losses + 1)
            upsertStats(db, updated)
            db.setTransactionSuccessful()
            return updated
        } finally {
            db.endTransaction()
        }
    }

    fun recordWin(difficulty: Difficulty, seconds: Int): WinRecordResult {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val current = getStats(db, difficulty)
            val safeSeconds = seconds.coerceAtLeast(0)
            val previousBest = current.bestTimeSeconds
            val isNewRecord = previousBest == null || safeSeconds < previousBest
            val newBest = if (isNewRecord) safeSeconds else previousBest
            val updated = current.copy(
                wins = current.wins + 1,
                bestTimeSeconds = newBest
            )
            upsertStats(db, updated)
            db.setTransactionSuccessful()
            return WinRecordResult(updated, isNewRecord, previousBest)
        } finally {
            db.endTransaction()
        }
    }

    private fun upsertStats(db: SQLiteDatabase, stats: DifficultyStats) {
        val values = ContentValues().apply {
            put(COL_DIFFICULTY, stats.difficulty.name)
            put(COL_WINS, stats.wins)
            put(COL_LOSSES, stats.losses)
            if (stats.bestTimeSeconds == null) {
                putNull(COL_BEST_TIME)
            } else {
                put(COL_BEST_TIME, stats.bestTimeSeconds)
            }
        }
        db.insertWithOnConflict(TABLE_STATS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private companion object {
        const val DB_NAME = "sapper_progress.db"
        const val DB_VERSION = 2

        const val TABLE_PROGRESS = "game_progress"
        const val TABLE_STATS = "game_stats"

        const val COL_ID = "id"
        const val COL_DIFFICULTY = "difficulty"
        const val COL_ROWS = "rows"
        const val COL_COLUMNS = "cols"
        const val COL_MINE_COUNT = "mine_count"
        const val COL_SECONDS = "seconds"
        const val COL_INITIALIZED = "initialized"
        const val COL_GAME_OVER = "game_over"
        const val COL_WON = "won"
        const val COL_REVEALED_SAFE = "revealed_safe"
        const val COL_TOTAL_MINES = "total_mines"
        const val COL_FLAGS_COUNT = "flags_count"
        const val COL_HIT_ROW = "hit_row"
        const val COL_HIT_COL = "hit_col"
        const val COL_CELLS = "cells"
        const val COL_STATS_RECORDED = "stats_recorded"

        const val COL_WINS = "wins"
        const val COL_LOSSES = "losses"
        const val COL_BEST_TIME = "best_time_seconds"
    }
}
