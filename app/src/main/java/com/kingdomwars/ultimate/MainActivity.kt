package com.kingdomwars.ultimate

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import com.kingdomwars.ultimate.game.GameFactory

/**
 * Temporary engine-validation entry point.
 * The former 6x6 chess-like prototype has been removed.
 * The next phase replaces this diagnostic screen with the 3D world renderer.
 */
class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val engine = GameFactory.createStandardMatch()
        val state = engine.state
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 32, 28, 32)
            setBackgroundColor(Color.rgb(14, 20, 29))
        }

        fun label(value: String, size: Float, color: Int) {
            root.addView(TextView(this).apply {
                text = value
                textSize = size
                setTextColor(color)
                gravity = Gravity.CENTER
                setPadding(8, 10, 8, 10)
            })
        }

        label("KINGDOM WARS", 28f, Color.rgb(220, 180, 80))
        label("3D STRATEGY ENGINE", 16f, Color.WHITE)
        label("Core systems initialized", 18f, Color.rgb(100, 210, 145))
        label("World map: ${state.world.width} × ${state.world.height} hex coordinates", 14f, Color.LTGRAY)
        label("Terrain tiles: ${state.world.allTiles().size}", 14f, Color.LTGRAY)
        label("Factions: ${state.factions.size}  •  Cities: ${state.cities.size}", 14f, Color.LTGRAY)
        label("Military units: ${state.units.size}", 14f, Color.LTGRAY)
        label("Weapons: ${com.kingdomwars.ultimate.game.GameCatalog.weapons.size}  •  Unit classes: 7", 14f, Color.LTGRAY)
        label("The old chess-style prototype has been removed. 3D rendering and visual assets are the next development phase.", 13f, Color.rgb(180, 190, 205))
        setContentView(root)
    }
}
