package com.example.lr6_sapper.model

/**
 * Уровень сложности игры. Значения сохраняются в настройках приложения
 * и используются для настройки игрового поля.
 */
enum class Difficulty(
    val title: String,
    val rows: Int,
    val columns: Int,
    val mines: Int
) {
    BEGINNER("Новичок", 9, 9, 10),
    INTERMEDIATE("Любитель", 16, 16, 40),
    EXPERT("Профи", 16, 30, 99);

    val description: String
        get() = "$columns × $rows • $mines мин"

    companion object {
        fun fromName(name: String?): Difficulty =
            values().firstOrNull { it.name == name } ?: BEGINNER
    }
}
