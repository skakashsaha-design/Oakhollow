package com.oakhollow.rpg

import android.app.Activity
import android.media.AudioManager as AndroidAudioManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import com.oakhollow.rpg.core.GameManager
import com.oakhollow.rpg.core.GameView
import com.oakhollow.rpg.ui.InventoryOverlayController

/**
 * Entry Activity for Oakhollow RPG.
 * Hosts the SurfaceView game loop and the native XML inventory grid overlay inside a FrameLayout
 * (zero AppCompat/Compose/WebView overhead for 1 GB RAM Android 8.1 API 27 devices).
 */
class MainActivity : Activity() {

    private lateinit var gameManager: GameManager
    private lateinit var gameView: GameView
    private lateinit var inventoryController: InventoryOverlayController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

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
        gameView.resumeLoop()
    }

    override fun onPause() {
        gameView.pauseLoop()
        gameManager.autoSaveOnPause()
        super.onPause()
    }

    override fun onDestroy() {
        inventoryController.release()
        gameManager.release()
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (gameManager.isInventoryOpen()) {
            gameManager.closeInventoryOverlay(saveNow = true)
            return
        }
        super.onBackPressed()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyImmersiveMode()
        }
    }

    @Suppress("DEPRECATION")
    private fun applyImmersiveMode() {
        // API 27 compatible immersive sticky flags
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
