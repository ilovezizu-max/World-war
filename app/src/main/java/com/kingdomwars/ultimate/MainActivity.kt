package com.kingdomwars.ultimate

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** 3D battlefield and command HUD wired to the real offline strategy simulation. */
class MainActivity : Activity() {
    private lateinit var worldView: World3DView
    private lateinit var status: TextView
    private lateinit var engine: GameEngine

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        engine = GameEngine(this)
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        )
        val root = FrameLayout(this)
        worldView = World3DView(this)
        root.addView(worldView, FrameLayout.LayoutParams(-1, -1))
        status = TextView(this).apply {
            textSize = 12f
            setTextColor(0xFFFFFFFF.toInt())
            setBackgroundColor(0xD9101820.toInt())
            setPadding(16, 10, 16, 10)
        }
        root.addView(status, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))

        val commands = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(5, 5, 5, 5)
            setBackgroundColor(0xDD101820.toInt())
        }
        fun command(label: String, action: () -> String) {
            commands.addView(Button(this).apply {
                text = label
                textSize = 10f
                isAllCaps = false
                setOnClickListener {
                    val message = action()
                    refreshStatus()
                    status.text = "$message\\n" + status.text
                }
            }, LinearLayout.LayoutParams(0, 52, 1f).apply { setMargins(2, 0, 2, 0) })
        }

        command("پیاده +") {
            val u = engine.recruit(GameEngine.UnitType.INFANTRY)
            if (u != null) "پیاده‌نظام استخدام شد (ID ${u.id})" else "استخدام ناموفق: طلا یا جای خالی کافی نیست"
        }
        command("تانک +") {
            val u = engine.recruit(GameEngine.UnitType.TANK)
            if (u != null) "تانک استخدام شد (ID ${u.id})" else "استخدام ناموفق: منابع یا جای خالی کافی نیست"
        }
        command("اعلام جنگ") {
            val enemy = engine.nations.indices.firstOrNull { it != engine.activePlayer && engine.relation(engine.activePlayer, it) != GameEngine.Relation.WAR }
            if (enemy != null && engine.diplomacy(enemy, GameEngine.Relation.WAR)) "جنگ با ${engine.nations[enemy].name} آغاز شد"
            else "همه دشمنان در وضعیت جنگ هستند"
        }
        command("پژوهش") {
            if (engine.setResearch(GameEngine.Research.INDUSTRY)) "پژوهش صنعت آغاز شد"
            else "پژوهش دیگری فعال است یا این فناوری قبلاً باز شده"
        }
        command("ذخیره") {
            if (engine.save()) "بازی ذخیره شد" else "ذخیره‌سازی ناموفق بود"
        }
        command("بارگذاری") {
            if (engine.load()) "ذخیره بارگذاری شد" else "ذخیره‌ای پیدا نشد"
        }
        command("پایان نوبت") {
            engine.endTurn()
            "نوبت به ${engine.nations[engine.activePlayer].name} رسید"
        }
        val bottom = ScrollView(this).apply {
            isHorizontalScrollBarEnabled = true
            addView(commands)
        }
        root.addView(bottom, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        setContentView(root)
        refreshStatus()
    }

    private fun refreshStatus() {
        val n = engine.nations[engine.activePlayer]
        status.text = "WORLD WAR 3D  •  ${engine.status()}\\n" +
            "طلا ${n.gold} | غذا ${n.food} | فولاد ${n.steel} | نفت ${n.oil} | علم ${n.science} | روحیه ${n.morale}"
    }

    override fun onResume() { super.onResume(); if (::worldView.isInitialized) worldView.onResume() }
    override fun onPause() { if (::worldView.isInitialized) worldView.onPause(); super.onPause() }
}
