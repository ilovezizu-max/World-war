package com.kingdomwars.ultimate

import android.app.Activity
import android.os.Bundle
import android.view.View

/** Launches the live 3D battlefield. Drag to orbit the camera. */
class MainActivity : Activity() {
    private lateinit var worldView: World3DView

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        )
        worldView = World3DView(this)
        setContentView(worldView)
    }

    override fun onResume() { super.onResume(); if (::worldView.isInitialized) worldView.onResume() }
    override fun onPause() { if (::worldView.isInitialized) worldView.onPause(); super.onPause() }
}
