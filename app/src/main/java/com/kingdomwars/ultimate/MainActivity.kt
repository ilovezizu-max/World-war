package com.kingdomwars.ultimate

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/** Full-screen 3D battlefield with a lightweight strategy command HUD. */
class MainActivity : Activity() {
    private lateinit var worldView: World3DView
    private lateinit var status: TextView

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        )
        worldView = World3DView(this)
        val root = FrameLayout(this)
        root.addView(worldView, FrameLayout.LayoutParams(-1, -1))

        status = TextView(this).apply {
            text = worldView.gameEngine.status()
            textSize = 13f
            setTextColor(0xFFFFFFFF.toInt())
            setBackgroundColor(0xBB101820.toInt())
            setPadding(18, 10, 18, 10)
        }
        root.addView(status, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START))

        val commands = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(6, 6, 6, 6)
            setBackgroundColor(0xAA101820.toInt())
        }
        fun command(label: String, action: () -> Unit) {
            commands.addView(Button(this).apply {
                text = label
                textSize = 10f
                isAllCaps = false
                setOnClickListener { action(); refreshStatus() }
            }, LinearLayout.LayoutParams(0, 54, 1f).apply { setMargins(3, 0, 3, 0) })
        }
        command("Infantry +") { worldView.gameEngine.recruit(GameEngine.UnitType.INFANTRY) }
        command("Tank +") { worldView.gameEngine.recruit(GameEngine.UnitType.TANK) }
        command("Declare war") { worldView.gameEngine.diplomacy(1, GameEngine.Relation.WAR) }
        command("Research") { worldView.gameEngine.setResearch(GameEngine.Research.INDUSTRY) }
        command("Save") { worldView.gameEngine.save() }
        command("End turn") { worldView.gameEngine.endTurn() }
        root.addView(commands, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        setContentView(root)
    }

    private fun refreshStatus() { status.text = worldView.gameEngine.status() }

    override fun onResume() { super.onResume(); if (::worldView.isInitialized) worldView.onResume() }
    override fun onPause() { if (::worldView.isInitialized) worldView.onPause(); super.onPause() }
}
