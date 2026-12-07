package com.example.lr6_sapper.view

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import com.example.lr6_sapper.model.Difficulty
import com.example.lr6_sapper.util.SavedGame
import java.util.ArrayDeque
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Игровое поле "Сапёр". Рисует поле и обрабатывает нажатия/жесты. */
class MinesweeperBoardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private data class Cell(
        var mine: Boolean = false,
        var revealed: Boolean = false,
        var flagged: Boolean = false,
        var number: Int = 0
    )

    private var rows = DEFAULT_ROWS
    private var columns = DEFAULT_COLUMNS
    private var mineCount = DEFAULT_MINES

    private var cells = createEmptyBoard()

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    private var cellSize = 0f
    private var boardLeft = 0f
    private var boardTop = 0f
    private var boardWidth = 0f
    private var boardHeight = 0f

    private var initialized = false
    private var gameOver = false
    private var gameWon = false
    private var revealedSafe = 0
    private var totalMines = mineCount
    private var flagsCount = 0

    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L
    private var tapValid = true
    private var dragging = false
    private var startOffsetX = 0f
    private var startOffsetY = 0f

    // Масштабирование игрового поля.
    private var zoom = 1f
    private var pinching = false
    private var pinchStartDistance = 0f
    private var pinchStartZoom = 1f
    private var pinchAnchorCol = 0f
    private var pinchAnchorRow = 0f

    private var hitRow = -1
    private var hitCol = -1

    private var pressedRow = -1
    private var pressedCol = -1
    private var pressProgress = 0f
    private var pressAnimator: ValueAnimator? = null

    var flagMode = false
        private set

    var shovelMode = false
        private set

    var onMineCountChanged: ((Int) -> Unit)? = null
    var onGameStarted: (() -> Unit)? = null
    var onGameEnded: ((Boolean) -> Unit)? = null
    var onToolModeChanged: (() -> Unit)? = null

    val remainingMines: Int
        get() = totalMines - flagsCount

    /** Текущий масштаб поля (1f — размер по умолчанию). */
    val zoomFactor: Float
        get() = zoom

    val isGameOver: Boolean
        get() = gameOver

    val isGameWon: Boolean
        get() = gameWon

    val isGameInitialized: Boolean
        get() = initialized

    private val numberColors = intArrayOf(
        Color.TRANSPARENT,
        Color.rgb(75, 155, 255),
        Color.rgb(75, 195, 105),
        Color.rgb(245, 90, 90),
        Color.rgb(175, 125, 255),
        Color.rgb(220, 135, 65),
        Color.rgb(65, 205, 205),
        Color.WHITE,
        Color.LTGRAY
    )

    init {
        isClickable = true
        isFocusable = true
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateMetrics()
    }

    /**
     * Плитки крупные: на экране видно около 10 столбцов и 12 строк.
     * Если поле превышает размеры экрана, его можно двигать и масштабировать.
     */
    private fun updateMetrics() {
        if (width <= 0 || height <= 0) return

        val visibleColumns = min(columns, TARGET_VISIBLE_COLUMNS)
        val visibleRows = min(rows, TARGET_VISIBLE_ROWS)
        cellSize =
            max(width.toFloat() / visibleColumns, height.toFloat() / visibleRows) * zoom
        boardWidth = cellSize * columns
        boardHeight = cellSize * rows
        boardLeft = clampOffset(boardLeft, width, boardWidth)
        boardTop = clampOffset(boardTop, height, boardHeight)
    }

    private fun clampOffset(value: Float, viewSize: Int, boardSize: Float): Float =
        if (boardSize <= viewSize) {
            (viewSize - boardSize) / 2f
        } else {
            value.coerceIn(viewSize - boardSize, 0f)
        }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        if (cellSize <= 0f) updateMetrics()
        if (cellSize <= 0f) return

        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(125, 137, 151)
        paint.alpha = 255

        canvas.drawRect(
            boardLeft - dp(5f),
            boardTop - dp(5f),
            boardLeft + boardWidth + dp(5f),
            boardTop + boardHeight + dp(5f),
            paint
        )

        for (row in 0 until rows) {
            for (col in 0 until columns) {
                drawCell(canvas, row, col)
            }
        }
    }

    private fun drawCell(canvas: Canvas, row: Int, col: Int) {
        val left = boardLeft + col * cellSize
        val top = boardTop + row * cellSize
        val inset = dp(1f)

        val rect = RectF(
            left + inset,
            top + inset,
            left + cellSize - inset,
            top + cellSize - inset
        )

        val cell = cells[row][col]

        if (cell.revealed) {
            paint.style = Paint.Style.FILL
            paint.color = if (cell.mine && row == hitRow && col == hitCol) {
                Color.rgb(220, 65, 65)
            } else {
                Color.rgb(48, 57, 69)
            }
            canvas.drawRect(rect, paint)

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(1f)
            paint.color = Color.rgb(35, 42, 52)
            canvas.drawRect(rect, paint)
            paint.style = Paint.Style.FILL

            when {
                cell.mine -> drawMine(canvas, rect)
                cell.number > 0 -> drawNumber(canvas, rect, cell.number)
            }
        } else {
            paint.style = Paint.Style.FILL
            paint.color = Color.rgb(94, 104, 118)
            canvas.drawRect(rect, paint)

            paint.color = Color.rgb(164, 174, 188)
            canvas.drawRect(
                rect.left, rect.top,
                rect.right, rect.top + dp(2f), paint
            )
            canvas.drawRect(
                rect.left, rect.top,
                rect.left + dp(2f), rect.bottom, paint
            )

            paint.color = Color.rgb(39, 47, 58)
            canvas.drawRect(
                rect.left, rect.bottom - dp(2f),
                rect.right, rect.bottom, paint
            )
            canvas.drawRect(
                rect.right - dp(2f), rect.top,
                rect.right, rect.bottom, paint
            )

            if (cell.flagged) {
                // Если игра проиграна и флаг стоял не на мине — показываем ошибочный флаг.
                if (gameOver && !cell.mine) {
                    drawWrongFlag(canvas, rect)
                } else {
                    drawFlag(canvas, rect)
                }
            }
        }

        // Лёгкая подсветка нажатой клетки.
        if (row == pressedRow && col == pressedCol && pressProgress > 0f) {
            paint.style = Paint.Style.FILL
            paint.alpha = (pressProgress * 70).toInt()
            paint.color = Color.WHITE
            canvas.drawRect(rect, paint)
            paint.alpha = 255
        }
    }

    private fun drawNumber(canvas: Canvas, rect: RectF, number: Int) {
        paint.style = Paint.Style.FILL
        paint.color = numberColors[number.coerceIn(1, 8)]
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = android.graphics.Typeface.create(
            "sans-serif",
            android.graphics.Typeface.BOLD
        )
        paint.textSize = cellSize * 0.72f

        val baseline = rect.centerY() - (paint.ascent() + paint.descent()) / 2f
        canvas.drawText(number.toString(), rect.centerX(), baseline, paint)
    }

    private fun drawMine(canvas: Canvas, rect: RectF) {
        val cx = rect.centerX()
        val cy = rect.centerY()
        val radius = cellSize * 0.23f

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(2f)
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = Color.BLACK

        for (angle in 0..7) {
            val a = Math.toRadians(angle * 45.0)
            canvas.drawLine(
                cx, cy,
                cx + kotlin.math.cos(a).toFloat() * radius * 1.5f,
                cy + kotlin.math.sin(a).toFloat() * radius * 1.5f,
                paint
            )
        }

        paint.style = Paint.Style.FILL
        paint.color = Color.BLACK
        canvas.drawCircle(cx, cy, radius, paint)

        paint.color = Color.GRAY
        canvas.drawCircle(
            cx - radius * 0.3f,
            cy - radius * 0.3f,
            radius * 0.22f,
            paint
        )
    }

    private fun drawFlag(canvas: Canvas, rect: RectF) {
        val cx = rect.centerX()
        val cy = rect.centerY()

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(2f)
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = Color.rgb(35, 35, 35)

        canvas.drawLine(
            cx - cellSize * 0.15f, cy + cellSize * 0.3f,
            cx - cellSize * 0.15f, cy - cellSize * 0.3f,
            paint
        )

        val path = Path().apply {
            moveTo(cx - cellSize * 0.13f, cy - cellSize * 0.3f)
            lineTo(cx + cellSize * 0.3f, cy - cellSize * 0.17f)
            lineTo(cx - cellSize * 0.13f, cy + cellSize * 0.02f)
            close()
        }

        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(235, 45, 45)
        canvas.drawPath(path, paint)

        paint.color = Color.DKGRAY
        canvas.drawRect(
            cx - cellSize * 0.28f, cy + cellSize * 0.29f,
            cx + cellSize * 0.2f, cy + cellSize * 0.36f,
            paint
        )
    }

    private fun drawWrongFlag(canvas: Canvas, rect: RectF) {
        drawFlag(canvas, rect)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(2.2f)
        paint.color = Color.rgb(220, 40, 40)
        paint.strokeCap = Paint.Cap.ROUND
        val pad = cellSize * 0.22f
        canvas.drawLine(rect.left + pad, rect.top + pad, rect.right - pad, rect.bottom - pad, paint)
        canvas.drawLine(rect.right - pad, rect.top + pad, rect.left + pad, rect.bottom - pad, paint)
        paint.style = Paint.Style.FILL
    }

    private fun createEmptyBoard(): Array<Array<Cell>> =
        Array(rows) { Array(columns) { Cell() } }

    private fun initializeBoard(firstRow: Int, firstCol: Int) {
        // Первый клик всегда безопасный: мина не ставится в выбранную клетку и вокруг неё.
        val candidates = mutableListOf<Pair<Int, Int>>()

        for (r in 0 until rows) {
            for (c in 0 until columns) {
                if (abs(r - firstRow) > 1 || abs(c - firstCol) > 1) {
                    candidates.add(r to c)
                }
            }
        }

        // Запасной вариант для очень маленьких полей: исключаем только саму клетку.
        if (candidates.size < mineCount) {
            candidates.clear()
            for (r in 0 until rows) {
                for (c in 0 until columns) {
                    if (r != firstRow || c != firstCol) candidates.add(r to c)
                }
            }
        }

        candidates.shuffle()
        candidates.take(mineCount.coerceAtMost(candidates.size)).forEach { (r, c) ->
            cells[r][c].mine = true
        }

        totalMines = mineCount.coerceAtMost(candidates.size)
        recalculateNumbers()
        initialized = true
    }

    private fun recalculateNumbers() {
        for (r in 0 until rows) {
            for (c in 0 until columns) {
                cells[r][c].number = if (cells[r][c].mine) 0 else countNeighbors(r, c)
            }
        }
    }

    private fun countNeighbors(row: Int, col: Int): Int {
        var count = 0

        for (r in row - 1..row + 1) {
            for (c in col - 1..col + 1) {
                if (
                    r in 0 until rows &&
                    c in 0 until columns &&
                    cells[r][c].mine
                ) {
                    count++
                }
            }
        }

        return count
    }

    private fun startGame(row: Int, col: Int) {
        if (!initialized) {
            initializeBoard(row, col)
            onMineCountChanged?.invoke(remainingMines)
            onGameStarted?.invoke()
        }
    }

    private fun openCell(row: Int, col: Int) {
        if (gameOver) return

        val cell = cells[row][col]
        if (cell.revealed || cell.flagged) return

        startGame(row, col)

        if (cell.mine) {
            hitRow = row
            hitCol = col
            gameOver = true
            gameWon = false

            // Показываем все мины. Неправильные флажки будут отмечены крестом при отрисовке.
            for (r in 0 until rows) {
                for (c in 0 until columns) {
                    if (cells[r][c].mine) cells[r][c].revealed = true
                }
            }

            invalidate()
            onGameEnded?.invoke(false)
            return
        }

        floodReveal(row, col)
        checkWin()
        invalidate()
    }

    private fun floodReveal(startRow: Int, startCol: Int) {
        val queue = ArrayDeque<Pair<Int, Int>>()
        queue.add(startRow to startCol)

        while (queue.isNotEmpty()) {
            val (row, col) = queue.removeFirst()
            val cell = cells[row][col]

            if (cell.revealed || cell.flagged || cell.mine) continue

            cell.revealed = true
            revealedSafe++

            if (cell.number == 0) {
                for (r in row - 1..row + 1) {
                    for (c in col - 1..col + 1) {
                        if (r in 0 until rows && c in 0 until columns) {
                            val neighbor = cells[r][c]
                            if (!neighbor.revealed && !neighbor.flagged && !neighbor.mine) {
                                queue.add(r to c)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun toggleFlag(row: Int, col: Int) {
        if (gameOver) return

        val cell = cells[row][col]
        if (cell.revealed) return

        cell.flagged = !cell.flagged
        flagsCount += if (cell.flagged) 1 else -1

        onMineCountChanged?.invoke(remainingMines)
        invalidate()
    }

    private fun checkWin() {
        if (!gameOver && revealedSafe == rows * columns - totalMines) {
            gameOver = true
            gameWon = true
            // Помечаем оставшиеся мины флажками для наглядности.
            for (r in 0 until rows) {
                for (c in 0 until columns) {
                    val cell = cells[r][c]
                    if (cell.mine && !cell.flagged) {
                        cell.flagged = true
                        flagsCount++
                    }
                }
            }
            onMineCountChanged?.invoke(remainingMines)
            onGameEnded?.invoke(true)
        }
    }

    fun setFlagMode(enabled: Boolean) {
        flagMode = enabled
        shovelMode = false
        onToolModeChanged?.invoke()
        invalidate()
    }

    fun setShovelMode(enabled: Boolean) {
        shovelMode = enabled
        flagMode = false
        onToolModeChanged?.invoke()
        invalidate()
    }

    /** Применяет уровень сложности и начинает новую игру. */
    fun configure(difficulty: Difficulty) {
        rows = difficulty.rows
        columns = difficulty.columns
        mineCount = difficulty.mines
        zoom = 1f
        boardLeft = 0f
        boardTop = 0f
        updateMetrics()
        restart()
    }

    fun restart() {
        pressAnimator?.cancel()
        cells = createEmptyBoard()

        initialized = false
        gameOver = false
        gameWon = false
        revealedSafe = 0
        totalMines = mineCount
        flagsCount = 0
        flagMode = false
        shovelMode = false
        hitRow = -1
        hitCol = -1
        pressedRow = -1
        pressedCol = -1

        onMineCountChanged?.invoke(remainingMines)
        onToolModeChanged?.invoke()
        invalidate()
    }

    fun exportSavedGame(difficultyName: String, seconds: Int, statsRecorded: Boolean = false): SavedGame {
        val sb = StringBuilder(rows * columns * 4)
        for (r in 0 until rows) {
            for (c in 0 until columns) {
                val cell = cells[r][c]
                sb.append(if (cell.mine) '1' else '0')
                sb.append(if (cell.revealed) '1' else '0')
                sb.append(if (cell.flagged) '1' else '0')
                sb.append(cell.number)
            }
        }
        return SavedGame(
            difficultyName = difficultyName,
            rows = rows,
            columns = columns,
            mineCount = mineCount,
            seconds = seconds,
            initialized = initialized,
            gameOver = gameOver,
            won = gameWon,
            revealedSafe = revealedSafe,
            totalMines = totalMines,
            flagsCount = flagsCount,
            hitRow = hitRow,
            hitCol = hitCol,
            cellsData = sb.toString(),
            statsRecorded = statsRecorded
        )
    }

    fun restoreState(save: SavedGame): Boolean {
        if (save.rows <= 0 || save.columns <= 0) return false
        if (save.cellsData.length != save.rows * save.columns * 4) return false

        rows = save.rows
        columns = save.columns
        mineCount = save.mineCount
        totalMines = save.totalMines
        flagsCount = save.flagsCount
        revealedSafe = save.revealedSafe
        initialized = save.initialized
        gameOver = save.gameOver
        gameWon = save.won
        hitRow = save.hitRow
        hitCol = save.hitCol
        flagMode = false
        shovelMode = false
        pressedRow = -1
        pressedCol = -1

        cells = Array(rows) { Array(columns) { Cell() } }
        var i = 0
        for (r in 0 until rows) {
            for (c in 0 until columns) {
                val chMine = save.cellsData[i++]
                val chRev = save.cellsData[i++]
                val chFlag = save.cellsData[i++]
                val chNum = save.cellsData[i++]
                val cell = cells[r][c]
                cell.mine = chMine == '1'
                cell.revealed = chRev == '1'
                cell.flagged = chFlag == '1'
                cell.number = chNum.digitToIntOrNull()?.coerceIn(0, 8) ?: 0
            }
        }

        // Защита от неконсистентных сохранений.
        totalMines = max(totalMines, 0)
        mineCount = max(mineCount, totalMines)
        flagsCount = flagsCount.coerceIn(0, rows * columns)

        updateMetrics()
        onMineCountChanged?.invoke(remainingMines)
        onToolModeChanged?.invoke()
        invalidate()
        return true
    }

    private fun handleTap(x: Float, y: Float, longPress: Boolean) {
        if (cellSize <= 0f) return

        val col = ((x - boardLeft) / cellSize).toInt()
        val row = ((y - boardTop) / cellSize).toInt()

        if (row !in 0 until rows || col !in 0 until columns) return

        when {
            // Долгое нажатие — быстрый способ поставить/снять флаг.
            longPress -> toggleFlag(row, col)
            // Режим флажка: тап ставит/снимает флаг.
            flagMode -> toggleFlag(row, col)
            // Режим лопаты (или режим по умолчанию): тап открывает клетку.
            else -> openCell(row, col)
        }
    }

    private fun animateCellPress(x: Float, y: Float) {
        if (cellSize <= 0f) return

        val col = ((x - boardLeft) / cellSize).toInt()
        val row = ((y - boardTop) / cellSize).toInt()
        if (row !in 0 until rows || col !in 0 until columns) return

        pressAnimator?.cancel()
        pressedRow = row
        pressedCol = col
        pressProgress = 0f

        pressAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 160
            addUpdateListener {
                pressProgress = it.animatedValue as Float
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    pressedRow = -1
                    pressedCol = -1
                    invalidate()
                }

                override fun onAnimationCancel(animation: Animator) {
                    pressedRow = -1
                    pressedCol = -1
                    pressProgress = 0f
                }
            })
            start()
        }
    }

    private fun pointerDistance(event: MotionEvent): Float {
        if (event.pointerCount < 2) return 0f
        val dx = event.getX(0) - event.getX(1)
        val dy = event.getY(0) - event.getY(1)
        return sqrt(dx * dx + dy * dy)
    }

    private fun pointerMidpoint(event: MotionEvent): Pair<Float, Float> {
        val x = (event.getX(0) + event.getX(1)) / 2f
        val y = (event.getY(0) + event.getY(1)) / 2f
        return x to y
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.getX(0)
                downY = event.getY(0)
                downTime = event.eventTime
                tapValid = true
                dragging = false
                pinching = false
                startOffsetX = boardLeft
                startOffsetY = boardTop
                animateCellPress(downX, downY)
                return true
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                if (event.pointerCount == 2) {
                    tapValid = false
                    dragging = false
                    pinching = true
                    pressAnimator?.cancel()

                    pinchStartDistance = pointerDistance(event)
                    pinchStartZoom = zoom
                    val mid = pointerMidpoint(event)
                    pinchAnchorCol = (mid.first - boardLeft) / cellSize
                    pinchAnchorRow = (mid.second - boardTop) / cellSize
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (pinching && event.pointerCount >= 2) {
                    val distance = pointerDistance(event)
                    if (pinchStartDistance > 0f) {
                        zoom = (
                                pinchStartZoom * distance / pinchStartDistance
                                ).coerceIn(MIN_ZOOM, MAX_ZOOM)

                        updateMetrics()

                        // Держим точку под пальцами на месте при масштабировании.
                        val mid = pointerMidpoint(event)
                        boardLeft = clampOffset(
                            mid.first - pinchAnchorCol * cellSize, width, boardWidth
                        )
                        boardTop = clampOffset(
                            mid.second - pinchAnchorRow * cellSize, height, boardHeight
                        )
                        invalidate()
                    }
                    return true
                }

                if (event.pointerCount > 1) return true

                val x = event.getX(0)
                val y = event.getY(0)
                val moved = abs(x - downX) > touchSlop || abs(y - downY) > touchSlop

                if (moved && tapValid) {
                    // Начинаем сдвиг поля при перемещении пальца.
                    tapValid = false
                    dragging = true
                    pressAnimator?.cancel()
                }

                if (dragging) {
                    boardLeft = clampOffset(
                        startOffsetX + x - downX, width, boardWidth
                    )
                    boardTop = clampOffset(
                        startOffsetY + y - downY, height, boardHeight
                    )
                    invalidate()
                }
            }

            MotionEvent.ACTION_POINTER_UP -> {
                if (event.pointerCount == 2) {
                    // Когда палец убран — продолжаем двигать поле без тапа.
                    val remaining = if (event.actionIndex == 0) 1 else 0
                    downX = event.getX(remaining)
                    downY = event.getY(remaining)
                    downTime = event.eventTime
                    startOffsetX = boardLeft
                    startOffsetY = boardTop
                    tapValid = false
                    dragging = true
                    pinching = false
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                if (!pinching && tapValid) {
                    val isLongPress = event.eventTime - downTime >= 450
                    handleTap(downX, downY, isLongPress)
                    if (!isLongPress) performClick()
                }
                dragging = false
                pinching = false
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                tapValid = false
                dragging = false
                pinching = false
                pressAnimator?.cancel()
                invalidate()
                return true
            }
        }

        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun dp(value: Float): Float = value * resources.displayMetrics.density

    private companion object {
        const val DEFAULT_ROWS = 9
        const val DEFAULT_COLUMNS = 9
        const val DEFAULT_MINES = 10
        const val TARGET_VISIBLE_COLUMNS = 10
        const val TARGET_VISIBLE_ROWS = 12
        const val MIN_ZOOM = 0.4f
        const val MAX_ZOOM = 2.5f
    }
}
