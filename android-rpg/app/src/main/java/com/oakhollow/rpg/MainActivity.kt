package com.oakhollow.rpg

import android.app.Activity
import android.content.pm.ActivityInfo
import android.media.AudioManager as AndroidAudioManager
import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import com.oakhollow.rpg.core.GameManager
import com.oakhollow.rpg.core.GameView
import com.oakhollow.rpg.ui.InventoryOverlayController

/**
 * Entry Activity for Oakhollow RPG.
 * Strictly locked to Landscape (sensorLandscape) and hosts the SurfaceView game loop
 * plus the non-overlapping XML inventory grid overlay inside a FrameLayout.
 */
class MainActivity : Activity() {

    private lateinit var gameManager: GameManager
    private lateinit var gameView: GameView
    private lateinit var inventoryController: InventoryOverlayController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Enforce landscape orientation programmatically in addition to manifest declaration
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        volumeControlStream = AndroidAudioManager.STREAM_MUSIC

        gameManager = GameManager(applicationContext)
        gameView = GameView(this, gameManager)

        val rootContainer = FrameLayout(this)
        rootContainer.addView(
            gameView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val inventoryOverlayView = LayoutInflater.from(this)
            .inflate(R.layout.layout_inventory_grid, rootContainer, false)
        rootContainer.addView(inventoryOverlayView)

        inventoryController = InventoryOverlayController(this, inventoryOverlayView, gameManager)
        gameManager.onInventoryVisibilityChanged = { visible ->
            runOnUiThread {
                inventoryController.setVisible(visible)
            }
        }

        setContentView(rootContainer)
        applyImmersiveMode()
    }

    override fun onResume() {
        super.onResume()
        applyImmersiveMode()
        gameManager.onAppResume()
        gameView.resumeLoop()
    }

    override fun onPause() {
        gameView.pauseLoop()
        gameManager.onAppPause()
        super.onPause()
    }

    override fun onDestroy() {
        inventoryController.release()
        gameManager.release()
        super.onDestroy()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (event.repeatCount == 0 && gameManager.onHardwareKeyDown(keyCode)) {
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (gameManager.onHardwareKeyUp(keyCode)) {
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (gameManager.handleBackPressed()) {
            return
        }
        super.onBackPressed()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            gameManager.clearHeldInputs()
            applyImmersiveMode()
        }
    }

    @Suppress("DEPRECATION")
    private fun applyImmersiveMode() {
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN
            )
    }
}
