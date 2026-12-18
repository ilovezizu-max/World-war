package com.kingdomwars.ultimate.game

import kotlin.math.abs

data class HexCoord(val q: Int, val r: Int) {
    fun distanceTo(other: HexCoord): Int {
        val dq = q - other.q
        val dr = r - other.r
        return (abs(dq) + abs(dr) + abs(dq + dr)) / 2
    }

    fun neighbors(): List<HexCoord> = listOf(
        HexCoord(q + 1, r), HexCoord(q - 1, r),
        HexCoord(q, r + 1), HexCoord(q, r - 1),
        HexCoord(q + 1, r - 1), HexCoord(q - 1, r + 1)
    )
}

enum class Terrain(val movementCost: Int, val defenseBonus: Int, val resourceYield: Int) {
    PLAINS(1, 0, 2), FOREST(2, 2, 2), HILLS(2, 3, 1),
    MOUNTAIN(99, 5, 1), DESERT(2, 0, 1), WATER(99, 0, 0),
    COAST(1, 1, 2), URBAN(1, 4, 3)
}

data class HexTile(
    val coordinate: HexCoord,
    val terrain: Terrain,
    var ownerId: String? = null,
    var cityId: String? = null,
    var isExplored: Boolean = false,
    var fortificationLevel: Int = 0
)

class WorldMap(val width: Int, val height: Int, tiles: Collection<HexTile>) {
    private val tileIndex = tiles.associateBy { it.coordinate }.toMutableMap()

    init {
        require(width > 0 && height > 0)
        require(tileIndex.isNotEmpty())
        require(tileIndex.keys.all { it.q in 0 until width && it.r in 0 until height })
    }

    fun tileAt(coordinate: HexCoord): HexTile? = tileIndex[coordinate]
    fun allTiles(): List<HexTile> = tileIndex.values.toList()
    fun adjacentTiles(coordinate: HexCoord): List<HexTile> =
        coordinate.neighbors().mapNotNull(tileIndex::get)

    fun tilesOwnedBy(factionId: String): List<HexTile> =
        tileIndex.values.filter { it.ownerId == factionId }

    fun transferTerritory(coordinate: HexCoord, newOwnerId: String) {
        val tile = requireNotNull(tileAt(coordinate)) { "Unknown map coordinate: $coordinate" }
        require(tile.terrain != Terrain.WATER && tile.terrain != Terrain.MOUNTAIN)
        tile.ownerId = newOwnerId
    }
}
