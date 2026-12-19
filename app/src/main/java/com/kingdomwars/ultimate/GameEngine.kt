package com.kingdomwars.ultimate

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Deterministic, offline-first strategy simulation core.
 * Rendering is deliberately separated from rules so the same state can be used by AI and Wi-Fi sync.
 */
class GameEngine(private val context: Context? = null) {
    enum class Terrain { PLAINS, FOREST, HILLS, WATER, DESERT, MOUNTAIN, CITY }
    enum class UnitType(val hp: Int, val attack: Int, val range: Int, val speed: Int, val cost: Int) {
        INFANTRY(100, 18, 1, 3, 60), RIFLE(85, 24, 3, 3, 90), ARTILLERY(70, 48, 7, 1, 180),
        TANK(240, 55, 4, 4, 320), APC(170, 28, 2, 5, 220), ANTI_AIR(120, 34, 5, 2, 200),
        RECON(65, 12, 2, 7, 110), HELICOPTER(150, 48, 5, 6, 420),
        FIGHTER(130, 60, 8, 9, 500), BOMBER(180, 75, 6, 5, 650),
        WARSHIP(300, 58, 7, 4, 700), SUBMARINE(190, 65, 5, 5, 620)
    }
    enum class Research { LOGISTICS, BALLISTICS, ARMOR, AVIATION, MEDICINE, INDUSTRY, RADAR, DIPLOMACY }
    enum class Relation { WAR, NEUTRAL, ALLIANCE, CEASEFIRE }

    data class Tile(
        val x: Int, val y: Int, var terrain: Terrain, var owner: Int = -1,
        var structure: String = "", var level: Int = 0, var supply: Int = 100
    )
    data class Unit(
        val id: Long, val owner: Int, val type: UnitType, var x: Int, var y: Int,
        var hp: Int = type.hp, var ammo: Int = 6, var fuel: Int = 100,
        var veterancy: Int = 0, var entrenched: Boolean = false
    )
    data class Nation(
        val id: Int, val name: String, var gold: Int = 1200, var food: Int = 900,
        var steel: Int = 600, var oil: Int = 450, var science: Int = 0,
        var morale: Int = 75, var population: Int = 10000, var capitalX: Int = 0,
        var capitalY: Int = 0, val research: MutableSet<Research> = mutableSetOf(),
        var activeResearch: Research? = null
    )
    data class Event(val turn: Int, val text: String)
    data class Treaty(val a: Int, val b: Int, var relation: Relation, var expires: Int = -1)

    val mapWidth = 512
    val mapHeight = 512
    val tiles: Array<Array<Tile>> = Array(mapHeight) { y ->
        Array(mapWidth) { x ->
            val roll = Random(x * 7919 + y * 104729).nextInt(100)
            val terrain = when {
                x < 8 || y < 8 || x > 503 || y > 503 -> Terrain.WATER
                roll < 7 -> Terrain.FOREST
                roll < 13 -> Terrain.HILLS
                roll < 16 -> Terrain.MOUNTAIN
                roll < 20 -> Terrain.DESERT
                else -> Terrain.PLAINS
            }
            Tile(x, y, terrain)
        }
    }
    val nations = mutableListOf(
        Nation(0, "Northern Union", capitalX = 48, capitalY = 48),
        Nation(1, "Eastern Dominion", capitalX = 463, capitalY = 48),
        Nation(2, "Southern Republic", capitalX = 48, capitalY = 463),
        Nation(3, "Western Coalition", capitalX = 463, capitalY = 463)
    )
    val units = mutableListOf<Unit>()
    val treaties = mutableListOf<Treaty>()
    val events = mutableListOf<Event>()
    private val replay = mutableListOf<String>()
    var turn = 1
        private set
    var activePlayer = 0
        private set
    var selectedUnitId: Long? = null
    private var nextUnitId = 1L
    var scenario = "Conquest"
        private set

    init {
        nations.forEach { n ->
            tiles[n.capitalY][n.capitalX].apply {
                owner = n.id; terrain = Terrain.CITY; structure = "Capital"; level = 2
            }
            repeat(5) { i -> spawn(n.id, if (i < 3) UnitType.INFANTRY else UnitType.RIFLE,
                n.capitalX + (i % 3) - 1, n.capitalY + (i / 3) + 1) }
            spawn(n.id, UnitType.TANK, n.capitalX + 2, n.capitalY)
        }
        log("Campaign started: $scenario")
    }

    @Synchronized fun spawn(owner: Int, type: UnitType, x: Int, y: Int): Unit? {
        if (!inside(x, y) || tiles[y][x].terrain == Terrain.WATER || units.any { it.x == x && it.y == y }) return null
        val u = Unit(nextUnitId++, owner, type, x, y)
        units += u
        record("spawn:${u.id}:${owner}:${type.name}:$x:$y")
        return u
    }

    @Synchronized fun move(unitId: Long, x: Int, y: Int): Boolean {
        val u = units.firstOrNull { it.id == unitId && it.owner == activePlayer } ?: return false
        if (!inside(x, y) || tiles[y][x].terrain == Terrain.WATER || units.any { it.x == x && it.y == y }) return false
        val distance = abs(x - u.x) + abs(y - u.y)
        if (distance == 0 || distance > u.type.speed || u.fuel <= 0) return false
        if (!pathExists(u.x, u.y, x, y, u.type.speed)) return false
        u.x = x; u.y = y; u.fuel = max(0, u.fuel - distance * 2); u.entrenched = false
        capture(u)
        record("move:$unitId:$x:$y")
        return true
    }

    @Synchronized fun attack(attackerId: Long, targetId: Long): Int {
        val a = units.firstOrNull { it.id == attackerId && it.owner == activePlayer } ?: return 0
        val d = units.firstOrNull { it.id == targetId && it.owner != a.owner } ?: return 0
        if (relation(a.owner, d.owner) != Relation.WAR) return 0
        val distance = abs(a.x - d.x) + abs(a.y - d.y)
        if (distance > a.type.range || a.ammo <= 0) return 0
        val terrainBonus = when (tiles[d.y][d.x].terrain) { Terrain.FOREST, Terrain.HILLS -> 8; else -> 0 }
        val armorBonus = if (nations[a.owner].research.contains(Research.BALLISTICS)) 10 else 0
        val damage = max(5, a.type.attack + armorBonus + a.veterancy * 3 - terrainBonus - if (d.entrenched) 12 else 0)
        d.hp -= damage; a.ammo--; a.veterancy++
        if (d.hp <= 0) { units.remove(d); nations[a.owner].gold += 35; log("${d.type} destroyed by ${a.type}") }
        else log("${a.type} hit ${d.type} for $damage")
        record("attack:$attackerId:$targetId:$damage")
        return damage
    }

    @Synchronized fun endTurn() {
        val n = nations[activePlayer]
        val owned = tiles.sumOf { row -> row.count { it.owner == n.id } }
        n.gold += 35 + owned * 2
        n.food += max(10, n.population / 120)
        n.steel += 12 + owned / 3
        n.oil += units.filter { it.owner == n.id }.count { it.type in setOf(UnitType.TANK, UnitType.APC, UnitType.HELICOPTER, UnitType.FIGHTER, UnitType.BOMBER) } * -2 + 15
        n.science += 12 + if (n.research.contains(Research.INDUSTRY)) 8 else 0
        if (n.food < 0) n.morale = max(0, n.morale - 8) else n.morale = min(100, n.morale + 1)
        units.filter { it.owner == n.id }.forEach {
            it.fuel = min(100, it.fuel + 18); it.ammo = min(6, it.ammo + 1)
            if (tiles[it.y][it.x].owner == n.id) it.hp = min(it.type.hp, it.hp + 8)
        }
        n.activeResearch?.let { tech ->
            val cost = researchCost(tech)
            if (n.science >= cost) { n.science -= cost; n.research += tech; n.activeResearch = null; log("${n.name} completed $tech") }
        }
        activePlayer++
        if (activePlayer >= nations.size) { activePlayer = 0; turn++; runAiTurns() }
        record("endTurn:$activePlayer:$turn")
    }

    @Synchronized fun recruit(type: UnitType): Unit? {
        val n = nations[activePlayer]
        if (n.gold < type.cost || (type in setOf(UnitType.TANK, UnitType.APC, UnitType.HELICOPTER, UnitType.FIGHTER, UnitType.BOMBER) && n.oil < 30)) return null
        val capital = tiles[n.capitalY][n.capitalX]
        val spot = adjacentEmpty(capital.x, capital.y) ?: return null
        n.gold -= type.cost
        if (type in setOf(UnitType.TANK, UnitType.APC, UnitType.HELICOPTER, UnitType.FIGHTER, UnitType.BOMBER)) n.oil -= 30
        return spawn(n.id, type, spot.first, spot.second)
    }

    @Synchronized fun build(x: Int, y: Int, building: String): Boolean {
        if (!inside(x, y)) return false
        val tile = tiles[y][x]; val n = nations[activePlayer]
        if (tile.owner != activePlayer || tile.structure.isNotEmpty() || (tile.terrain == Terrain.WATER && building != "Port")) return false
        val cost = when (building) { "Farm" -> 100; "Factory" -> 260; "Fort" -> 180; "ResearchLab" -> 240; "Airfield" -> 300; "Port" -> 280; else -> return false }
        if (n.gold < cost || (building == "Port" && tile.terrain != Terrain.WATER)) return false
        n.gold -= cost; tile.structure = building; tile.level = 1
        record("build:$x:$y:$building"); log("${n.name} built $building"); return true
    }

    @Synchronized fun setResearch(tech: Research): Boolean {
        val n = nations[activePlayer]
        if (tech in n.research || n.activeResearch != null) return false
        n.activeResearch = tech; return true
    }

    @Synchronized fun diplomacy(other: Int, relation: Relation, duration: Int = 3): Boolean {
        if (other == activePlayer || other !in nations.indices) return false
        val existing = treaties.firstOrNull { (it.a == activePlayer && it.b == other) || (it.b == activePlayer && it.a == other) }
        if (existing == null) treaties += Treaty(activePlayer, other, relation, turn + duration)
        else { existing.relation = relation; existing.expires = turn + duration }
        if (relation == Relation.WAR) log("${nations[activePlayer].name} declared war on ${nations[other].name}")
        record("diplomacy:$activePlayer:$other:$relation")
        return true
    }

    fun relation(a: Int, b: Int): Relation {
        if (a == b) return Relation.ALLIANCE
        return treaties.firstOrNull { (it.a == a && it.b == b) || (it.a == b && it.b == a) }?.relation ?: Relation.NEUTRAL
    }

    @Synchronized fun runAiTurns() {
        nations.filter { it.id != 0 }.forEach { ai ->
            val enemy = units.filter { it.owner == 0 }
            units.filter { it.owner == ai.id }.forEach { u ->
                val target = enemy.minByOrNull { abs(it.x - u.x) + abs(it.y - u.y) }
                if (target != null && relation(ai.id, 0) == Relation.WAR) {
                    val dist = abs(target.x - u.x) + abs(target.y - u.y)
                    if (dist <= u.type.range && u.ammo > 0) {
                        val damage = max(5, u.type.attack - if (target.entrenched) 12 else 0)
                        target.hp -= damage; u.ammo--
                        if (target.hp <= 0) units.remove(target)
                    } else if (dist > 1) {
                        val nx = u.x + (target.x - u.x).coerceIn(-u.type.speed, u.type.speed)
                        val ny = u.y + (target.y - u.y).coerceIn(-u.type.speed, u.type.speed)
                        if (inside(nx, ny) && tiles[ny][nx].terrain != Terrain.WATER && units.none { it.x == nx && it.y == ny }) { u.x = nx; u.y = ny; capture(u) }
                    }
                }
            }
            ai.gold += 40; ai.science += 10
            if (ai.gold > 500 && units.count { it.owner == ai.id } < 12) {
                val type = if (ai.gold > 700) UnitType.TANK else UnitType.INFANTRY
                val p = adjacentEmpty(ai.capitalX, ai.capitalY)
                if (p != null && ai.gold >= type.cost) { ai.gold -= type.cost; spawn(ai.id, type, p.first, p.second) }
            }
        }
        treaties.filter { it.expires in 0..turn && it.expires >= 0 }.forEach { it.relation = Relation.NEUTRAL }
    }

    @Synchronized fun loadScenario(name: String) {
        scenario = name
        when (name) {
            "Island Assault" -> { tiles.forEach { row -> row.forEach { if (it.x in 50..77 && it.y in 50..77) it.terrain = Terrain.WATER } }; log("Scenario: Island Assault") }
            "Armored Breakthrough" -> { repeat(4) { spawn(0, UnitType.TANK, 24 + it, 24) }; repeat(4) { spawn(1, UnitType.TANK, 100 + it, 100) }; diplomacy(1, Relation.WAR) }
            "Total War" -> { nations.drop(1).forEach { diplomacy(it.id, Relation.WAR) } }
            else -> log("Scenario: Conquest")
        }
    }

    @Synchronized fun save(slot: String = "autosave"): Boolean {
        val prefs = context?.getSharedPreferences("kingdom_wars_saves", Context.MODE_PRIVATE) ?: return false
        val root = JSONObject()
        root.put("turn", turn); root.put("active", activePlayer); root.put("scenario", scenario)
        val ns = JSONArray()
        nations.forEach { n -> ns.put(JSONObject().put("id",n.id).put("gold",n.gold).put("food",n.food).put("steel",n.steel).put("oil",n.oil).put("science",n.science).put("morale",n.morale).put("population",n.population).put("research",JSONArray(n.research.map { it.name })).put("activeResearch",n.activeResearch?.name ?: "")) }
        root.put("nations", ns)
        val us = JSONArray()
        units.forEach { u -> us.put(JSONObject().put("id",u.id).put("owner",u.owner).put("type",u.type.name).put("x",u.x).put("y",u.y).put("hp",u.hp).put("ammo",u.ammo).put("fuel",u.fuel).put("xp",u.veterancy)) }
        root.put("units", us)
        val ts = JSONArray()
        tiles.forEach { row -> row.forEach { t -> if (t.owner >= 0 || t.structure.isNotEmpty()) ts.put(JSONObject().put("x",t.x).put("y",t.y).put("owner",t.owner).put("terrain",t.terrain.name).put("building",t.structure).put("level",t.level)) } }
        root.put("tiles", ts)
        root.put("treaties", JSONArray().also { a -> treaties.forEach { a.put(JSONObject().put("a",it.a).put("b",it.b).put("relation",it.relation.name).put("expires",it.expires)) } })
        return prefs.edit().putString(slot, root.toString()).commit()
    }

    @Synchronized fun load(slot: String = "autosave"): Boolean {
        val raw = context?.getSharedPreferences("kingdom_wars_saves", Context.MODE_PRIVATE)?.getString(slot, null) ?: return false
        return runCatching {
            val root = JSONObject(raw); turn = root.getInt("turn"); activePlayer = root.getInt("active"); scenario = root.getString("scenario")
            val ns = root.getJSONArray("nations")
            for (i in 0 until ns.length()) {
                val o = ns.getJSONObject(i); val n = nations[o.getInt("id")]
                n.gold=o.getInt("gold"); n.food=o.getInt("food"); n.steel=o.getInt("steel"); n.oil=o.getInt("oil"); n.science=o.getInt("science"); n.morale=o.getInt("morale"); n.population=o.getInt("population")
                n.research.clear(); val rr=o.getJSONArray("research"); for(j in 0 until rr.length()) n.research += Research.valueOf(rr.getString(j))
                n.activeResearch=o.optString("activeResearch").takeIf { it.isNotEmpty() }?.let { Research.valueOf(it) }
            }
            units.clear(); val us=root.getJSONArray("units")
            for(i in 0 until us.length()) { val o=us.getJSONObject(i); units += Unit(o.getLong("id"),o.getInt("owner"),UnitType.valueOf(o.getString("type")),o.getInt("x"),o.getInt("y"),o.getInt("hp"),o.getInt("ammo"),o.getInt("fuel"),o.getInt("xp")) }
            val ts=root.getJSONArray("tiles")
            for(i in 0 until ts.length()) { val o=ts.getJSONObject(i); val t=tiles[o.getInt("y")][o.getInt("x")]; t.owner=o.getInt("owner"); t.terrain=Terrain.valueOf(o.getString("terrain")); t.structure=o.getString("building"); t.level=o.getInt("level") }
            treaties.clear(); val tr=root.getJSONArray("treaties")
            for(i in 0 until tr.length()) { val o=tr.getJSONObject(i); treaties += Treaty(o.getInt("a"),o.getInt("b"),Relation.valueOf(o.getString("relation")),o.getInt("expires")) }
            nextUnitId=(units.maxOfOrNull { it.id } ?: 0L)+1
            true
        }.getOrDefault(false)
    }

    fun replayLog(): List<String> = replay.toList()
    fun status(): String = "Turn $turn • ${nations[activePlayer].name} • Units ${units.size} • Owned ${tiles.sumOf { row -> row.count { it.owner == activePlayer } }}"
    private fun researchCost(t: Research) = when(t) { Research.INDUSTRY -> 90; Research.AVIATION, Research.RADAR -> 150; else -> 110 }
    private fun capture(u: Unit) { val tile=tiles[u.y][u.x]; if(tile.terrain != Terrain.WATER) { tile.owner=u.owner; if(tile.structure.isEmpty() && (u.x+u.y)%17==0) tile.structure="Outpost" } }
    private fun pathExists(sx:Int,sy:Int,tx:Int,ty:Int,limit:Int):Boolean {
        val q=ArrayDeque<Triple<Int,Int,Int>>(); val seen=mutableSetOf(sx to sy); q.add(Triple(sx,sy,0))
        while(q.isNotEmpty()){ val (x,y,d)=q.removeFirst(); if(x==tx&&y==ty)return true; if(d>=limit)continue
            listOf(x+1 to y,x-1 to y,x to y+1,x to y-1).forEach { (nx,ny)-> if(inside(nx,ny)&&tiles[ny][nx].terrain!=Terrain.WATER&&(nx to ny) !in seen&&units.none{it.x==nx&&it.y==ny}){seen+=nx to ny;q.add(Triple(nx,ny,d+1))} }
        }; return false
    }
    private fun adjacentEmpty(x:Int,y:Int):Pair<Int,Int>? = listOf(x+1 to y,x-1 to y,x to y+1,x to y-1).firstOrNull { (a,b)->inside(a,b)&&tiles[b][a].terrain!=Terrain.WATER&&units.none{it.x==a&&it.y==b} }
    private fun inside(x:Int,y:Int)=x in 0 until mapWidth && y in 0 until mapHeight
    private fun log(message:String){events.add(Event(turn,message)); if(events.size>500)events.removeAt(0)}
    private fun record(s:String){replay.add("$turn:$activePlayer:$s"); if(replay.size>5000)replay.removeAt(0)}
}
