package com.kingdomwars.ultimate

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/** Full-screen battlefield connected to the offline strategy simulation. */
class MainActivity : Activity() {
    private lateinit var worldView: World3DView
    private lateinit var status: TextView
    private lateinit var engine: GameEngine

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            )

        engine = GameEngine(this)
        worldView = World3DView(this)
        worldView.attachGameEngine(engine)

        val root = FrameLayout(this)
        root.addView(worldView, FrameLayout.LayoutParams(-1, -1))

        status = TextView(this).apply {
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

        fun command(label: String, action: () -> String) {
            commands.addView(Button(this).apply {
                text = label
                textSize = 10f
                isAllCaps = false
                setOnClickListener { refreshGame(action()) }
            }, LinearLayout.LayoutParams(0, 54, 1f).apply { setMargins(2, 0, 2, 0) })
        }

        command("Infantry +") {
            if (engine.recruit(GameEngine.UnitType.INFANTRY) != null) "پیاده‌نظام استخدام شد"
            else "استخدام ناموفق: منابع یا محل استقرار کافی نیست"
        }
        command("Tank +") {
            if (engine.recruit(GameEngine.UnitType.TANK) != null) "تانک استخدام شد"
            else "استخدام تانک ناموفق: طلا، نفت یا محل استقرار کافی نیست"
        }
        command("Declare war") {
            if (engine.diplomacy(1, GameEngine.Relation.WAR)) "اعلان جنگ ثبت شد"
            else "اعلان جنگ انجام نشد"
        }
        command("Research") {
            if (engine.setResearch(GameEngine.Research.INDUSTRY)) "پژوهش صنعتی آغاز شد"
            else "امکان آغاز پژوهش وجود ندارد"
        }
        command("Save") {
            if (engine.save()) "بازی ذخیره شد" else "ذخیره‌سازی ناموفق بود"
        }
        command("End turn") {
            engine.endTurn()
            "نوبت پایان یافت"
        }

        root.addView(commands, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        setContentView(root)
        refreshGame()
    }

    private fun refreshGame(message: String? = null) {
        worldView.refreshGameState()
        status.text = buildString {
            append(engine.status())
            if (!message.isNullOrBlank()) { append(10.toChar()); append(message) }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::worldView.isInitialized) worldView.onResume()
    }

    override fun onPause() {
        if (::worldView.isInitialized) worldView.onPause()
        super.onPause()
    }
}