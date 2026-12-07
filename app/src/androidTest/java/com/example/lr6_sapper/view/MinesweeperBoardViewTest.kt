package com.example.lr6_sapper.view

import android.view.InputDevice
import android.view.MotionEvent
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.lr6_sapper.R
import com.example.lr6_sapper.ui.GameActivity
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class MinesweeperBoardViewTest {

    @Test
    fun pinchOutIncreasesZoom() {
        val latch = CountDownLatch(1)
        var zoomAfterPinch = 0f

        ActivityScenario.launch(GameActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val board = activity.findViewById<MinesweeperBoardView>(R.id.gameBoard)
                board.post {
                    board.onTouchEvent(
                        MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_DOWN, 350f, 1100f, 0)
                    )
                    board.onTouchEvent(
                        multiEvent(
                            MotionEvent.ACTION_POINTER_DOWN + (1 shl 8),
                            10L,
                            floatArrayOf(350f, 730f),
                            floatArrayOf(1100f, 1100f)
                        )
                    )
                    board.onTouchEvent(
                        multiEvent(
                            MotionEvent.ACTION_MOVE,
                            20L,
                            floatArrayOf(150f, 930f),
                            floatArrayOf(1100f, 1100f)
                        )
                    )

                    zoomAfterPinch = board.zoomFactor
                    latch.countDown()
                }
            }
            latch.await(5, TimeUnit.SECONDS)
        }

        assertTrue("Expected zoom > 1.4, got $zoomAfterPinch", zoomAfterPinch > 1.4f)
    }

    private fun multiEvent(
        action: Int,
        time: Long,
        xs: FloatArray,
        ys: FloatArray
    ): MotionEvent {
        val properties = Array(xs.size) { index ->
            MotionEvent.PointerProperties().apply {
                id = index
                toolType = MotionEvent.TOOL_TYPE_FINGER
            }
        }
        val coords = Array(xs.size) { index ->
            MotionEvent.PointerCoords().apply {
                x = xs[index]
                y = ys[index]
            }
        }
        return MotionEvent.obtain(
            0L, time, action, xs.size,
            properties, coords,
            0, 0, 1f, 1f, 0, 0,
            InputDevice.SOURCE_TOUCHSCREEN, 0
        )
    }
}
