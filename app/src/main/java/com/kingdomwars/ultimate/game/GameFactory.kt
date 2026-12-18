package com.kingdomwars.ultimate.game

object GameFactory {
    fun createStandardMatch(width: Int = 24, height: Int = 18, seed: Long = 20261218L): GameEngine {
        require(width >= 12 && height >= 10)
        val random = java.util.Random(seed)
        val tiles = buildList {
            for (r in 0 until height) for (q in 0 until width) {
                val edge = q == 0 || r == 0 || q == width - 1 || r == height - 1
                val roll = random.nextInt(100)
                val terrain = when {
                    edge && roll < 35 -> Terrain.WATER
                    roll < 9 -> Terrain.MOUNTAIN
                    roll < 27 -> Terrain.FOREST
                    roll < 42 -> Terrain.HILLS
                    roll < 54 -> Terrain.DESERT
                    else -> Terrain.PLAINS
                }
                add(HexTile(HexCoord(q, r), terrain))
            }
        }
        val world = WorldMap(width, height, tiles)
        val blue = Faction("blue", "Northern Kingdom", 0xFF3977D5)
        val red = Faction("red", "Southern Empire", 0xFFD94B43)
        listOf(blue, red).forEach {
            it.treasury.add(ResourceType.GOLD, 500)
            it.treasury.add(ResourceType.FOOD, 300)
            it.treasury.add(ResourceType.WOOD, 120)
            it.treasury.add(ResourceType.STONE, 100)
            it.treasury.add(ResourceType.IRON, 60)
            it.treasury.add(ResourceType.KNOWLEDGE, 20)
        }

        val blueCapital = HexCoord(3, height / 2)
        val redCapital = HexCoord(width - 4, height / 2)
        world.transferTerritory(blueCapital, blue.id)
        world.transferTerritory(redCapital, red.id)

        val cities = mutableMapOf(
            "blue_capital" to City("blue_capital", blue.id, "Aster", blueCapital, population = 8, level = 2),
            "red_capital" to City("red_capital", red.id, "Veyron", redCapital, population = 8, level = 2)
        )
        val units = mutableMapOf<String, MilitaryUnit>()
        fun addStartingUnit(id: String, faction: Faction, definitionId: String, position: HexCoord) {
            val definition = requireNotNull(GameCatalog.units[definitionId])
            val ammo = definition.weaponIds.mapNotNull(GameCatalog.weapons::get)
                .maxOfOrNull { it.ammunitionCapacity } ?: 0
            units[id] = MilitaryUnit(
                id = id,
                definitionId = definitionId,
                ownerId = faction.id,
                position = position,
                health = definition.maxHealth,
                ammunition = ammo
            )
        }
        addStartingUnit("blue_guard", blue, "spearmen", HexCoord(4, height / 2))
        addStartingUnit("blue_archers", blue, "archers", HexCoord(3, height / 2 + 1))
        addStartingUnit("blue_cavalry", blue, "cavalry", HexCoord(2, height / 2))
        addStartingUnit("red_guard", red, "spearmen", HexCoord(width - 5, height / 2))
        addStartingUnit("red_archers", red, "archers", HexCoord(width - 4, height / 2 - 1))
        addStartingUnit("red_cavalry", red, "cavalry", HexCoord(width - 3, height / 2))

        return GameEngine(
            GameState(
                world = world,
                factions = mutableMapOf(blue.id to blue, red.id to red),
                cities = cities,
                units = units,
                relations = mutableListOf(DiplomaticRelation(blue.id, red.id, DiplomaticStatus.WAR)),
                phase = GamePhase.PLAYING,
                currentFactionId = blue.id,
                seed = seed
            ),
            GameCatalog.units,
            GameCatalog.weapons,
            GameCatalog.technologies
        )
    }
}
