package com.kingdomwars.ultimate.game

object GameCatalog {
    val weapons: Map<String, WeaponDefinition> = listOf(
        WeaponDefinition("sword", "Infantry Sword", WeaponType.SWORD, 12, 1),
        WeaponDefinition("spear", "War Spear", WeaponType.SPEAR, 14, 1, armorPiercing = 2),
        WeaponDefinition("longbow", "Longbow", WeaponType.BOW, 16, 3, ammunitionCapacity = 12),
        WeaponDefinition("crossbow", "Heavy Crossbow", WeaponType.CROSSBOW, 22, 3, armorPiercing = 4, ammunitionCapacity = 8),
        WeaponDefinition("musket", "Musket", WeaponType.MUSKET, 25, 3, armorPiercing = 5, ammunitionCapacity = 10),
        WeaponDefinition("field_cannon", "Field Cannon", WeaponType.CANNON, 42, 5, armorPiercing = 14, ammunitionCapacity = 6),
        WeaponDefinition("machine_gun", "Machine Gun", WeaponType.MACHINE_GUN, 30, 4, ammunitionCapacity = 80),
        WeaponDefinition("rocket", "Rocket Battery", WeaponType.ROCKET, 55, 6, armorPiercing = 18, ammunitionCapacity = 4)
    ).associateBy { it.id }

    val units: Map<String, UnitDefinition> = listOf(
        UnitDefinition("militia", "Militia", UnitClass.INFANTRY, 70, 10, 8, 2,
            mapOf(ResourceType.GOLD to 40, ResourceType.FOOD to 20), listOf("sword")),
        UnitDefinition("spearmen", "Spearmen", UnitClass.INFANTRY, 95, 16, 14, 2,
            mapOf(ResourceType.GOLD to 65, ResourceType.FOOD to 30, ResourceType.IRON to 5), listOf("spear")),
        UnitDefinition("archers", "Archers", UnitClass.ARCHER, 65, 13, 5, 2,
            mapOf(ResourceType.GOLD to 75, ResourceType.FOOD to 25, ResourceType.WOOD to 10), listOf("longbow")),
        UnitDefinition("crossbowmen", "Crossbowmen", UnitClass.ARCHER, 75, 18, 8, 2,
            mapOf(ResourceType.GOLD to 100, ResourceType.FOOD to 25, ResourceType.IRON to 12), listOf("crossbow")),
        UnitDefinition("cavalry", "Cavalry", UnitClass.CAVALRY, 120, 24, 16, 4,
            mapOf(ResourceType.GOLD to 150, ResourceType.FOOD to 55), listOf("spear")),
        UnitDefinition("artillery", "Field Artillery", UnitClass.ARTILLERY, 85, 32, 6, 1,
            mapOf(ResourceType.GOLD to 220, ResourceType.IRON to 35, ResourceType.WOOD to 20), listOf("field_cannon")),
        UnitDefinition("armored_car", "Armored Car", UnitClass.ARMORED, 160, 30, 24, 4,
            mapOf(ResourceType.GOLD to 280, ResourceType.IRON to 60, ResourceType.OIL to 20), listOf("machine_gun")),
        UnitDefinition("rocket_artillery", "Rocket Artillery", UnitClass.ARTILLERY, 100, 45, 8, 2,
            mapOf(ResourceType.GOLD to 350, ResourceType.IRON to 45, ResourceType.OIL to 35), listOf("rocket"))
    ).associateBy { it.id }

    val technologies: Map<String, Technology> = listOf(
        Technology("agriculture", "Advanced Agriculture", 40, unlocks = setOf("farm_upgrade")),
        Technology("metallurgy", "Metallurgy", 60, unlocks = setOf("spearmen", "armored_car")),
        Technology("ballistics", "Ballistics", 90, setOf("metallurgy"), setOf("crossbowmen", "artillery")),
        Technology("industrialization", "Industrialization", 140, setOf("metallurgy"), setOf("armored_car")),
        Technology("rocketry", "Rocketry", 180, setOf("industrialization", "ballistics"), setOf("rocket_artillery"))
    ).associateBy { it.id }
}
