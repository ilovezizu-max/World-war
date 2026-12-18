package com.kingdomwars.ultimate.game

enum class WeaponType { SWORD, SPEAR, BOW, CROSSBOW, MUSKET, CANNON, ROCKET, MACHINE_GUN }

data class WeaponDefinition(
    val id: String,
    val name: String,
    val type: WeaponType,
    val damage: Int,
    val range: Int,
    val armorPiercing: Int = 0,
    val ammunitionCapacity: Int = 0
) {
    init { require(damage >= 0 && range >= 1 && armorPiercing >= 0 && ammunitionCapacity >= 0) }
}

enum class UnitClass { INFANTRY, ARCHER, CAVALRY, ARTILLERY, ARMORED, AIRCRAFT, NAVAL }

data class UnitDefinition(
    val id: String,
    val name: String,
    val unitClass: UnitClass,
    val maxHealth: Int,
    val attack: Int,
    val defense: Int,
    val movement: Int,
    val recruitmentCost: Map<ResourceType, Int>,
    val weaponIds: List<String>
) {
    init {
        require(maxHealth > 0 && attack >= 0 && defense >= 0 && movement > 0)
        require(recruitmentCost.values.all { it >= 0 })
    }
}

data class MilitaryUnit(
    val id: String,
    val definitionId: String,
    val ownerId: String,
    var position: HexCoord,
    var health: Int,
    var ammunition: Int = 0,
    var hasMoved: Boolean = false,
    var hasAttacked: Boolean = false,
    var experience: Int = 0
) {
    fun isAlive(): Boolean = health > 0
}

data class CombatReport(
    val attackerUnitId: String,
    val defenderUnitId: String,
    val damageDealt: Int,
    val damageReceived: Int,
    val defenderDestroyed: Boolean
)

object CombatResolver {
    fun resolve(
        attacker: MilitaryUnit,
        defender: MilitaryUnit,
        attackerDefinition: UnitDefinition,
        defenderDefinition: UnitDefinition,
        terrain: Terrain,
        weapon: WeaponDefinition
    ): CombatReport {
        require(attacker.ownerId != defender.ownerId)
        require(attacker.isAlive() && defender.isAlive())
        val terrainDefense = terrain.defenseBonus
        val attackPower = (attackerDefinition.attack + weapon.damage +
            attacker.experience / 3 + weapon.armorPiercing).coerceAtLeast(1)
        val defensePower = defenderDefinition.defense + terrainDefense +
            defender.experience / 4
        val dealt = (attackPower - defensePower / 2).coerceAtLeast(1)
        val received = (defensePower / 3).coerceAtLeast(0)
        defender.health = (defender.health - dealt).coerceAtLeast(0)
        attacker.health = (attacker.health - received).coerceAtLeast(0)
        attacker.hasAttacked = true
        attacker.experience += 1
        return CombatReport(attacker.id, defender.id, dealt, received, !defender.isAlive())
    }
}
