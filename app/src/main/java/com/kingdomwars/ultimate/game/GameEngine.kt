package com.kingdomwars.ultimate.game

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

    private fun moveUnit(action: GameAction.MoveUnit): ActionResult {
        val unit = state.units[action.unitId] ?: return ActionResult.Rejected("Unit not found")
        if (unit.ownerId != state.currentFactionId) return ActionResult.Rejected("Not your unit")
        if (unit.hasMoved) return ActionResult.Rejected("Unit already moved this turn")
        val definition = unitDefinitions[unit.definitionId]
            ?: return ActionResult.Rejected("Unit definition missing")
        val destination = state.world.tileAt(action.destination)
            ?: return ActionResult.Rejected("Destination is outside the map")
        val distance = unit.position.distanceTo(action.destination)
        if (distance == 0 || distance > definition.movement)
            return ActionResult.Rejected("Destination is outside movement range")
        if (destination.terrain.movementCost >= 99)
            return ActionResult.Rejected("Terrain is impassable")
        if (destination.ownerId != null && destination.ownerId != unit.ownerId &&
            state.relationBetween(unit.ownerId, destination.ownerId!!) ?.status == DiplomaticStatus.ALLIANCE)
            return ActionResult.Rejected("Cannot enter allied territory")
        if (state.units.values.any { it.id != unit.id && it.position == action.destination && it.isAlive() })
            return ActionResult.Rejected("Tile is occupied")
        unit.position = action.destination
        unit.hasMoved = true
        return ActionResult.Success
    }

    private fun attack(action: GameAction.AttackUnit): ActionResult {
        val attacker = state.units[action.attackerId] ?: return ActionResult.Rejected("Attacker not found")
        val defender = state.units[action.defenderId] ?: return ActionResult.Rejected("Defender not found")
        if (attacker.ownerId != state.currentFactionId) return ActionResult.Rejected("Not your unit")
        if (attacker.hasAttacked) return ActionResult.Rejected("Unit already attacked")
        if (attacker.ownerId == defender.ownerId) return ActionResult.Rejected("Cannot attack friendly unit")
        val attackerDef = unitDefinitions[attacker.definitionId] ?: return ActionResult.Rejected("Attacker definition missing")
        val defenderDef = unitDefinitions[defender.definitionId] ?: return ActionResult.Rejected("Defender definition missing")
        val weapon = weapons[action.weaponId] ?: return ActionResult.Rejected("Weapon not found")
        if (attacker.position.distanceTo(defender.position) > weapon.range)
            return ActionResult.Rejected("Target is out of weapon range")
        val terrain = state.world.tileAt(defender.position)?.terrain ?: Terrain.PLAINS
        return ActionResult.Combat(CombatResolver.resolve(attacker, defender, attackerDef, defenderDef, terrain, weapon))
    }

    private fun recruit(action: GameAction.RecruitUnit): ActionResult {
        val city = state.cities[action.cityId] ?: return ActionResult.Rejected("City not found")
        if (city.ownerId != state.currentFactionId) return ActionResult.Rejected("City is not yours")
        if (action.unitId in state.units) return ActionResult.Rejected("Unit ID already exists")
        val definition = unitDefinitions[action.definitionId] ?: return ActionResult.Rejected("Unit definition missing")
        val faction = state.factions[city.ownerId] ?: return ActionResult.Rejected("Faction not found")
        if (!faction.treasury.spend(definition.recruitmentCost)) return ActionResult.Rejected("Insufficient resources")
        state.units[action.unitId] = MilitaryUnit(
            id = action.unitId, definitionId = definition.id, ownerId = city.ownerId,
            position = city.center, health = definition.maxHealth
        )
        return ActionResult.Success
    }

    private fun research(action: GameAction.Research): ActionResult {
        val faction = state.currentFaction() ?: return ActionResult.Rejected("No active faction")
        val technology = technologies[action.technologyId] ?: return ActionResult.Rejected("Technology not found")
        if (technology.id in faction.researchedTechnologyIds) return ActionResult.Rejected("Already researched")
        if (!faction.researchedTechnologyIds.containsAll(technology.prerequisites))
            return ActionResult.Rejected("Research prerequisites not met")
        val knowledgeCost = mapOf(ResourceType.KNOWLEDGE to technology.researchCost)
        if (!faction.treasury.spend(knowledgeCost)) return ActionResult.Rejected("Not enough knowledge")
        faction.researchedTechnologyIds += technology.id
        return ActionResult.Success
    }

    private fun endTurn(action: GameAction.EndTurn): ActionResult {
        if (action.factionId != state.currentFactionId) return ActionResult.Rejected("Not the active faction")
        val factionIds = state.factions.keys.toList()
        val index = factionIds.indexOf(action.factionId)
        state.currentFactionId = factionIds[(index + 1) % factionIds.size]
        if (index == factionIds.lastIndex) state.turnNumber += 1
        state.units.values.filter { it.ownerId == state.currentFactionId }.forEach {
            it.hasMoved = false
            it.hasAttacked = false
        }
        return ActionResult.Success
    }
}
