package com.kingdomwars.ultimate.game

enum class ResourceType { GOLD, FOOD, WOOD, STONE, IRON, OIL, KNOWLEDGE }

data class Treasury(private val balances: MutableMap<ResourceType, Long> = mutableMapOf()) {
    fun amount(type: ResourceType): Long = balances[type] ?: 0L

    fun canAfford(cost: Map<ResourceType, Int>): Boolean =
        cost.all { (type, amount) -> amount >= 0 && this.amount(type) >= amount }

    fun spend(cost: Map<ResourceType, Int>): Boolean {
        if (!canAfford(cost)) return false
        cost.forEach { (type, amount) -> balances[type] = this.amount(type) - amount }
        return true
    }

    fun add(type: ResourceType, amount: Long) {
        require(amount >= 0)
        balances[type] = Math.addExact(this.amount(type), amount)
    }

    fun addAll(amounts: Map<ResourceType, Long>) {
        require(amounts.values.all { it >= 0 })
        amounts.forEach { (type, amount) -> add(type, amount) }
    }

    fun snapshot(): Map<ResourceType, Long> = balances.toMap()
}

data class City(
    val id: String,
    var ownerId: String,
    val name: String,
    val center: HexCoord,
    var population: Int = 1,
    var level: Int = 1,
    var defense: Int = 10
) {
    init { require(population > 0 && level > 0 && defense >= 0) }
}

enum class DiplomaticStatus { WAR, HOSTILE, NEUTRAL, NON_AGGRESSION, ALLIANCE }

data class DiplomaticRelation(
    val factionA: String,
    val factionB: String,
    var status: DiplomaticStatus = DiplomaticStatus.NEUTRAL,
    var trust: Int = 0
) {
    init { require(factionA != factionB && trust in -100..100) }
    fun involves(a: String, b: String): Boolean =
        (factionA == a && factionB == b) || (factionA == b && factionB == a)
}

data class Technology(
    val id: String,
    val name: String,
    val researchCost: Int,
    val prerequisites: Set<String> = emptySet(),
    val unlocks: Set<String> = emptySet()
) {
    init { require(researchCost >= 0) }
}
