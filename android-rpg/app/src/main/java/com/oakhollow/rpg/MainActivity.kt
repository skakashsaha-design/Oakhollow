package com.oakhollow.rpg

import android.app.Activity
import android.media.AudioManager as AndroidAudioManager
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import com.oakhollow.rpg.core.GameManager
import com.oakhollow.rpg.core.GameView

/**
 * Entry Activity for Oakhollow RPG.
 * Uses pure android.app.Activity + SurfaceView (zero AppCompat/Compose/WebView overhead)
 * to stay lean on 1 GB RAM Android 8.1 (API 27) devices.
 */
class MainActivity : Activity() {

    private lateinit var gameManager: GameManager
    private lateinit var gameView: GameView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        volumeControlStream = AndroidAudioManager.STREAM_MUSIC

        gameManager = GameManager(applicationContext)
        gameView = GameView(this, gameManager)
        setContentView(gameView)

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
        gameManager.release()
        super.onDestroy()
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
