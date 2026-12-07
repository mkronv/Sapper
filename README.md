# Сапёр (Minesweeper)

Android-приложение «Сапёр», разработанное на Kotlin.  
Индивидуальный проект по дисциплине «МДК.01.03. Разработка мобильных приложений».

## Краткое описание

Приложение реализует классическую игру «Сапёр» для Android. Пользователь выбирает уровень сложности, открывает клетки на поле, отмечает предполагаемые мины флажками и старается открыть все безопасные клетки. Приложение сохраняет текущий прогресс партии и ведёт статистику побед/поражений и рекордов по каждому уровню сложности.

## Возможности

- Классический геймплей «Сапёра» на кастомном игровом поле.
- 3 уровня сложности:
  - **Новичок** — 9×9, 10 мин
  - **Любитель** — 16×16, 40 мин
  - **Профи** — 16×30, 99 мин
- Режимы управления: **лопата** (открыть клетку) и **флажок** (отметить мину).
- Таймер, счётчик мин и индикатор статуса игры.
- Автоматическое открытие соседних пустых клеток.
- Сохранение и восстановление текущей игры (SQLite).
- Статистика по уровням сложности: победы, поражения, лучший результат.
- Уведомление о новом рекорде.
- Отдельные экраны: главное меню, игра, настройки, правила, об авторе.

## Технологии

- **Язык:** Kotlin
- **Минимальная версия Android:** API 24 (Android 7.0)
- **Target/Compile SDK:** 37
- **Интерфейс:** XML-разметка, Material Components, ViewBinding-подход не используется (поиск View через `findViewById`)
- **Пользовательский UI-компонент:** `MinesweeperBoardView` (отрисовка и логика игрового поля)
- **Хранение данных:**
  - `SharedPreferences` — выбранная сложность
  - `SQLite` (`SQLiteOpenHelper`) — сохранение прогресса и статистики
- **Сборка:** Gradle (Kotlin DSL), Android Gradle Plugin

## Инструкция по запуску

### Требования

- Android Studio (актуальная версия с поддержкой Android Gradle Plugin проекта)
- JDK 11+
- Android SDK / эмулятор или Android-устройство с API 24+

### Запуск в Android Studio

1. Клонируйте репозиторий или откройте папку проекта.
2. Откройте проект в **Android Studio**.
3. Дождитесь синхронизации Gradle.
4. Выберите эмулятор или подключённое устройство.
5. Нажмите **Run** (▶) для запуска модуля `app`.

### Сборка из командной строки (Windows PowerShell)

```powershell
cd C:\Users\AUSU\AndroidStudioProjects\lr6_Sapper
.\gradlew assembleDebug
```

Готовый APK будет создан в:

```text
app/build/outputs/apk/debug/
```

## Структура проекта

```text
lr6_Sapper/
├── app/
│   ├── build.gradle.kts                 # Конфигурация модуля приложения
│   └── src/main/
│       ├── AndroidManifest.xml          # Манифест приложения и регистрация Activity
│       ├── java/com/example/lr6_sapper/
│       │   ├── model/
│       │   │   └── Difficulty.kt        # Перечисление уровней сложности
│       │   ├── ui/
│       │   │   ├── MainActivity.kt      # Главное меню
│       │   │   ├── GameActivity.kt      # Экран игры, таймер, обработка событий
│       │   │   ├── SettingsActivity.kt  # Выбор сложности
│       │   │   ├── RulesActivity.kt     # Экран правил
│       │   │   └── AuthorActivity.kt    # Экран "Об авторе"
│       │   ├── util/
│       │   │   ├── GamePreferences.kt       # Работа с SharedPreferences
│       │   │   └── GameProgressDbHelper.kt  # SQLite: прогресс игры и статистика
│       │   └── view/
│       │       └── MinesweeperBoardView.kt  # Кастомное View игрового поля
│       └── res/
│           ├── animator/                # Анимации нажатий
│           ├── drawable/                # Иконки, фоны, игровые ресурсы
│           ├── layout/                  # XML-разметки экранов
│           ├── mipmap-*/                # Иконки приложения
│           ├── values/                  # Строки, цвета, темы
│           ├── values-night/            # Ночные ресурсы темы
│           └── xml/                     # Правила backup/extraction
├── build.gradle.kts                     # Корневой Gradle-скрипт
├── settings.gradle.kts                  # Настройки проекта/модулей
└── README.md                            # Документация проекта
```

## Архитектура

Проект построен по простой слоистой схеме для Android-приложения без heavyweight-фреймворков:

- **UI (Activity)** — отображение экранов, обработка действий пользователя, навигация.
- **View (Custom View)** — логика и отрисовка игрового поля (`MinesweeperBoardView`).
- **Model** — модель данных сложности (`Difficulty`).
- **Util/Data** — доступ к настройкам и локальному хранилищу (`GamePreferences`, `GameProgressDbHelper`).
- **Resources** — XML-разметки, строки, drawable-ресурсы, темы.

### Схема компонентов

```mermaid
flowchart TB
    subgraph UI[UI слой]
        MA[MainActivity]
        GA[GameActivity]
        SA[SettingsActivity]
        RA[RulesActivity]
        AA[AuthorActivity]
    end

    subgraph VIEW[Представление/игровая логика поля]
        MB[MinesweeperBoardView]
    end

    subgraph MODEL[Модель]
        D[Difficulty]
    end

    subgraph DATA[Локальное хранение]
        GP[GamePreferences\nSharedPreferences]
        DBH[GameProgressDbHelper\nSQLiteOpenHelper]
        SP[(sapper_settings)]
        SQL[(sapper_progress.db)]
    end

    MA --> GA
    MA --> SA
    MA --> RA
    MA --> AA

    GA --> MB
    GA --> GP
    GA --> DBH
    SA --> GP
    SA --> D
    GA --> D
    GP --> D

    GP <--> SP
    DBH <--> SQL
```

### Навигация по экранам

```mermaid
flowchart LR
    MAIN[MainActivity\nГлавное меню] --> GAME[GameActivity\nИгра]
    MAIN --> SETTINGS[SettingsActivity\nНастройки]
    MAIN --> RULES[RulesActivity\nПравила]
    MAIN --> AUTHOR[AuthorActivity\nОб авторе]

    SETTINGS -->|Сохранить сложность| MAIN
    GAME -->|Назад/системная кнопка| MAIN
    RULES -->|Кнопка Назад| MAIN
    AUTHOR -->|Кнопка Назад| MAIN
```

### Поток данных во время игры

```mermaid
sequenceDiagram
    participant U as Пользователь
    participant GA as GameActivity
    participant MB as MinesweeperBoardView
    participant GP as GamePreferences
    participant DB as GameProgressDbHelper

    U->>GA: Открыть экран игры
    GA->>GP: Прочитать выбранную сложность
    GA->>DB: Загрузить сохранённую партию (loadProgress)
    alt Есть сохранение для той же сложности
        GA->>MB: restoreState(...)
        GA->>GA: Восстановить таймер/статус
    else Нет сохранения
        GA->>MB: configure(difficulty)
        GA->>DB: clearProgress/saveProgress
    end

    U->>MB: Нажатие на клетку / установка флажка
    MB-->>GA: callbacks (onGameStarted/onMineCountChanged/onGameEnded)
    GA->>GA: Обновить UI, таймер, статус

    alt Игра завершена
        GA->>DB: recordWin/recordLoss
        GA->>DB: saveProgress(...)
    else Игра продолжается
        GA->>DB: saveProgress() (при onStop/изменениях)
    end
```

## Данные и БД

### SharedPreferences

Используется для хранения пользовательской настройки сложности.

- **Файл настроек:** `sapper_settings`

| Ключ | Тип | Описание | Значение по умолчанию |
|---|---|---|---|
| `difficulty` | `String` | Имя уровня сложности (`BEGINNER`, `INTERMEDIATE`, `EXPERT`) | `BEGINNER` |

### SQLite

Используется локальная база данных для сохранения текущей партии и статистики.

- **Имя БД:** `sapper_progress.db`
- **Версия БД:** `2`
- **Класс доступа:** `GameProgressDbHelper` (`SQLiteOpenHelper`)

#### Таблица `game_progress` (текущее сохранение игры)

Хранит одну текущую сохранённую партию (используется фиксированный `id = 1`).

| Поле | Тип | Ограничения / назначение |
|---|---|---|
| `id` | `INTEGER` | PRIMARY KEY, фиксированное значение `1` |
| `difficulty` | `TEXT` | NOT NULL, уровень сложности |
| `rows` | `INTEGER` | NOT NULL, количество строк поля |
| `cols` | `INTEGER` | NOT NULL, количество столбцов поля |
| `mine_count` | `INTEGER` | NOT NULL, количество мин |
| `seconds` | `INTEGER` | NOT NULL, время партии в секундах |
| `initialized` | `INTEGER` | NOT NULL, игра начата (0/1) |
| `game_over` | `INTEGER` | NOT NULL, игра завершена (0/1) |
| `won` | `INTEGER` | NOT NULL, победа (0/1) |
| `revealed_safe` | `INTEGER` | NOT NULL, число открытых безопасных клеток |
| `total_mines` | `INTEGER` | NOT NULL, общее число мин |
| `flags_count` | `INTEGER` | NOT NULL, количество установленных флажков |
| `hit_row` | `INTEGER` | NOT NULL, строка подорванной мины (`-1`, если нет) |
| `hit_col` | `INTEGER` | NOT NULL, столбец подорванной мины (`-1`, если нет) |
| `cells` | `TEXT` | NOT NULL, сериализованное состояние клеток поля |
| `stats_recorded` | `INTEGER` | NOT NULL, результат уже учтён в статистике (0/1), default `0` |

#### Таблица `game_stats` (статистика по сложностям)

Хранит агрегированную статистику отдельно для каждого уровня сложности.

| Поле | Тип | Ограничения / назначение |
|---|---|---|
| `difficulty` | `TEXT` | PRIMARY KEY, уровень сложности |
| `wins` | `INTEGER` | NOT NULL, default `0`, количество побед |
| `losses` | `INTEGER` | NOT NULL, default `0`, количество поражений |
| `best_time_seconds` | `INTEGER` | NULL, лучший результат (в секундах) |

### Логика работы с данными

- При смене сложности новая настройка сохраняется в `SharedPreferences`.
- При запуске игры `GameActivity` пытается восстановить сохранение из `game_progress`.
- Если сохранение не подходит (например, другая сложность или повреждённые данные), оно очищается и создаётся новая игра.
- При завершении партии результат (победа/поражение) записывается в `game_stats` один раз.
- При победе пересчитывается рекорд времени для выбранной сложности.

## Автор

- **Студент:** Фатеева Варвара Андреевна
- **Группа:** 404-ИС-23
- **Руководитель проекта:** Кусков Фёдор Витальевич
