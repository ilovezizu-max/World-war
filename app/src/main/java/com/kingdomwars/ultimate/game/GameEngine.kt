package com.kingdomwars.ultimate.game

import java.util.PriorityQueue

sealed class GameAction {
    data class MoveUnit(val unitId: String, val destination: HexCoord) : GameAction()
    data class AttackUnit(val attackerId: String, val defenderId: String, val weaponId: String) : GameAction()
    data class RecruitUnit(val cityId: String, val definitionId: String, val unitId: String) : GameAction()
    data class Research(val technologyId: String) : GameAction()
    data class EndTurn(val factionId: String) : GameAction()
}

sealed class ActionResult {
    data object Success : ActionResult()
    data class Rejected(val reason: String) : ActionResult()
    data class Combat(val report: CombatReport) : ActionResult()
}

class GameEngine(
    val state: GameState,
    private val unitDefinitions: Map<String, UnitDefinition>,
    private val weapons: Map<String, WeaponDefinition>,
    private val technologies: Map<String, Technology>
) {
    fun execute(action: GameAction): ActionResult = when (action) {
        is GameAction.MoveUnit -> moveUnit(action)
        is GameAction.AttackUnit -> attack(action)
        is GameAction.RecruitUnit -> recruit(action)
        is GameAction.Research -> research(action)
        is GameAction.EndTurn -> endTurn(action)
    }

    private fun reachableCost(start: HexCoord, goal: HexCoord, unitId: String, maxCost: Int): Int? {
        val frontier = PriorityQueue<Pair<HexCoord, Int>>(compareBy { it.second })
        val best = mutableMapOf(start to 0)
        frontier.add(start to 0)

        while (frontier.isNotEmpty()) {
            val (current, cost) = frontier.remove()
            if (cost != best[current]) continue
            if (current == goal) return cost

            for (neighbor in current.neighbors()) {
                val tile = state.world.tileAt(neighbor) ?: continue
                if (tile.terrain.movementCost >= 99) continue
                if (cost + tile.terrain.movementCost > maxCost) continue
                if (state.units.values.any { it.id != unitId && it.position == neighbor && it.isAlive() }) continue

                val nextCost = cost + tile.terrain.movementCost
                if (nextCost < (best[neighbor] ?: Int.MAX_VALUE)) {
                    best[neighbor] = nextCost
                    frontier.add(neighbor to nextCost)
                }
            }
        }
        return null
    }

    private fun moveUnit(action: GameAction.MoveUnit): ActionResult {
        if (state.phase != GamePhase.PLAYING) return ActionResult.Rejected("Match is not active")
        val unit = state.units[action.unitId] ?: return ActionResult.Rejected("Unit not found")
        if (unit.ownerId != state.currentFactionId) return ActionResult.Rejected("Not your unit")
        if (!unit.isAlive()) return ActionResult.Rejected("Destroyed units cannot move")
        if (unit.hasMoved) return ActionResult.Rejected("Unit already moved this turn")
        val definition = unitDefinitions[unit.definitionId]
            ?: return ActionResult.Rejected("Unit definition missing")
        val destination = state.world.tileAt(action.destination)
            ?: return ActionResult.Rejected("Destination is outside the map")
        if (unit.position == action.destination) return ActionResult.Rejected("Unit is already there")
        val targetOwner = destination.ownerId
        if (targetOwner != null && targetOwner != unit.ownerId) {
            val relation = state.relationBetween(unit.ownerId, targetOwner)?.status
            if (relation == DiplomaticStatus.ALLIANCE) return ActionResult.Rejected("Cannot enter allied territory")
            if (relation != DiplomaticStatus.WAR && relation != DiplomaticStatus.HOSTILE)
                return ActionResult.Rejected("War must be declared before entering foreign territory")
        }

        val cost = reachableCost(unit.position, action.destination, unit.id, definition.movement)
            ?: return ActionResult.Rejected("No valid path within movement range")
        if (cost > definition.movement) return ActionResult.Rejected("Not enough movement points")

        unit.position = action.destination
        unit.hasMoved = true
        destination.ownerId = unit.ownerId

        val capturedCityId = destination.cityId
        if (capturedCityId != null) {
            val city = state.cities[capturedCityId]
            if (city != null && city.ownerId != unit.ownerId) {
                val formerOwner = city.ownerId
                city.ownerId = unit.ownerId
                city.defense = (city.defense - 2).coerceAtLeast(0)
                if (state.cities.values.none { it.ownerId == formerOwner }) {
                    state.factions.remove(formerOwner)
                    state.relations.removeAll { it.factionA == formerOwner || it.factionB == formerOwner }
                    state.units.values.removeAll { it.ownerId == formerOwner }
                }
                if (state.rules.victoryByCapitalCapture &&
                    (capturedCityId == "blue_capital" || capturedCityId == "red_capital")) {
                    state.phase = GamePhase.VICTORY
                    state.currentFactionId = unit.ownerId
                }
            }
        }
        return ActionResult.Success
    }

    private fun attack(action: GameAction.AttackUnit): ActionResult {
        if (state.phase != GamePhase.PLAYING) return ActionResult.Rejected("Match is not active")
        val attacker = state.units[action.attackerId] ?: return ActionResult.Rejected("Attacker not found")
        val defender = state.units[action.defenderId] ?: return ActionResult.Rejected("Defender not found")
        if (attacker.ownerId != state.currentFactionId) return ActionResult.Rejected("Not your unit")
        if (!attacker.isAlive()) return ActionResult.Rejected("Destroyed units cannot attack")
        if (!defender.isAlive()) return ActionResult.Rejected("Target is already destroyed")
        if (attacker.hasAttacked) return ActionResult.Rejected("Unit already attacked")
        if (attacker.ownerId == defender.ownerId) return ActionResult.Rejected("Cannot attack friendly unit")
        val relation = state.relationBetween(attacker.ownerId, defender.ownerId)?.status
        if (relation != DiplomaticStatus.WAR && relation != DiplomaticStatus.HOSTILE)
            return ActionResult.Rejected("Cannot attack without a war or hostile relation")

        val attackerDef = unitDefinitions[attacker.definitionId]
            ?: return ActionResult.Rejected("Attacker definition missing")
        val defenderDef = unitDefinitions[defender.definitionId]
            ?: return ActionResult.Rejected("Defender definition missing")
        if (action.weaponId !in attackerDef.weaponIds)
            return ActionResult.Rejected("This unit cannot use the selected weapon")
        val weapon = weapons[action.weaponId] ?: return ActionResult.Rejected("Weapon not found")
        if (attacker.position.distanceTo(defender.position) > weapon.range)
            return ActionResult.Rejected("Target is out of weapon range")
        if (weapon.ammunitionCapacity > 0 && attacker.ammunition <= 0)
            return ActionResult.Rejected("Out of ammunition")

        val terrain = state.world.tileAt(defender.position)?.terrain ?: Terrain.PLAINS
        val report = CombatResolver.resolve(attacker, defender, attackerDef, defenderDef, terrain, weapon)
        if (weapon.ammunitionCapacity > 0) attacker.ammunition -= 1
        if (!defender.isAlive()) state.units.remove(defender.id)
        if (!attacker.isAlive()) state.units.remove(attacker.id)
        return ActionResult.Combat(report)
    }

    private fun recruit(action: GameAction.RecruitUnit): ActionResult {
        if (state.phase != GamePhase.PLAYING) return ActionResult.Rejected("Match is not active")
        val city = state.cities[action.cityId] ?: return ActionResult.Rejected("City not found")
        if (city.ownerId != state.currentFactionId) return ActionResult.Rejected("City is not yours")
        if (action.unitId in state.units) return ActionResult.Rejected("Unit ID already exists")
        if (state.units.values.any { it.position == city.center && it.isAlive() })
            return ActionResult.Rejected("City deployment tile is occupied")
        val definition = unitDefinitions[action.definitionId]
            ?: return ActionResult.Rejected("Unit definition missing")
        val faction = state.factions[city.ownerId] ?: return ActionResult.Rejected("Faction not found")
        if (!faction.treasury.spend(definition.recruitmentCost))
            return ActionResult.Rejected("Insufficient resources")

        val initialAmmo = definition.weaponIds.mapNotNull(weapons::get)
            .maxOfOrNull { it.ammunitionCapacity } ?: 0
        state.units[action.unitId] = MilitaryUnit(
            id = action.unitId,
            definitionId = definition.id,
            ownerId = city.ownerId,
            position = city.center,
            health = definition.maxHealth,
            ammunition = initialAmmo
        )
        return ActionResult.Success
    }

    private fun research(action: GameAction.Research): ActionResult {
        if (state.phase != GamePhase.PLAYING) return ActionResult.Rejected("Match is not active")
        val faction = state.currentFaction() ?: return ActionResult.Rejected("No active faction")
        val technology = technologies[action.technologyId]
            ?: return ActionResult.Rejected("Technology not found")
        if (technology.id in faction.researchedTechnologyIds) return ActionResult.Rejected("Already researched")
        if (!faction.researchedTechnologyIds.containsAll(technology.prerequisites))
            return ActionResult.Rejected("Research prerequisites not met")
        val knowledgeCost = mapOf(ResourceType.KNOWLEDGE to technology.researchCost)
        if (!faction.treasury.spend(knowledgeCost)) return ActionResult.Rejected("Not enough knowledge")
        faction.researchedTechnologyIds += technology.id
        return ActionResult.Success
    }

    private fun endTurn(action: GameAction.EndTurn): ActionResult {
        if (state.phase != GamePhase.PLAYING) return ActionResult.Rejected("Match is not active")
        if (action.factionId != state.currentFactionId) return ActionResult.Rejected("Not the active faction")
        val factionIds = state.factions.keys.toList()
        if (factionIds.isEmpty()) return ActionResult.Rejected("No factions in this match")
        val index = factionIds.indexOf(action.factionId)
        if (index < 0) return ActionResult.Rejected("Faction not found")
        state.currentFactionId = factionIds[(index + 1) % factionIds.size]
        if (index == factionIds.lastIndex) state.turnNumber += 1
        state.units.values.filter { it.ownerId == state.currentFactionId }.forEach {
            it.hasMoved = false
            it.hasAttacked = false
        }
        return ActionResult.Success
    }
}
