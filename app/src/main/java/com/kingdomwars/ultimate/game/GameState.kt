package com.kingdomwars.ultimate.game

enum class GamePhase { SETUP, PLAYING, PAUSED, VICTORY, DEFEAT }

data class Faction(
    val id: String,
    val name: String,
    val colorCode: Long,
    val treasury: Treasury = Treasury(),
    val researchedTechnologyIds: MutableSet<String> = mutableSetOf(),
    var stability: Int = 100,
    var morale: Int = 100
) {
    init { require(stability in 0..100 && morale in 0..100) }
}

data class GameRules(
    val startingGold: Long = 500,
    val startingFood: Long = 300,
    val turnsPerYear: Int = 12,
    val allowAlliances: Boolean = true,
    val fogOfWar: Boolean = true,
    val friendlyFire: Boolean = false,
    val victoryByCapitalCapture: Boolean = true
) {
    init { require(startingGold >= 0 && startingFood >= 0 && turnsPerYear > 0) }
}

data class GameState(
    val world: WorldMap,
    val factions: MutableMap<String, Faction>,
    val cities: MutableMap<String, City> = mutableMapOf(),
    val units: MutableMap<String, MilitaryUnit> = mutableMapOf(),
    val relations: MutableList<DiplomaticRelation> = mutableListOf(),
    val rules: GameRules = GameRules(),
    var phase: GamePhase = GamePhase.SETUP,
    var currentFactionId: String? = null,
    var turnNumber: Int = 0,
    var seed: Long = 1L
) {
    init {
        require(factions.size >= 2) { "A strategy match requires at least two factions." }
    }

    fun currentFaction(): Faction? = currentFactionId?.let(factions::get)
    fun relationBetween(a: String, b: String): DiplomaticRelation? =
        relations.firstOrNull { it.involves(a, b) }
}
