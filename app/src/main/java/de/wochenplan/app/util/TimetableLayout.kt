package de.wochenplan.app.util

import de.wochenplan.app.data.db.TimetableBlockEntity

/** Horizontal slot of a block within its day: lane [lane] of [laneCount] equally wide lanes. */
data class PlacedBlock(val block: TimetableBlockEntity, val lane: Int, val laneCount: Int)

/**
 * Places the blocks of one day. Blocks that overlap (directly or through a chain) share the column
 * side by side; back-to-back blocks do not overlap and keep the full width.
 */
fun placeBlocks(blocks: List<TimetableBlockEntity>): List<PlacedBlock> {
    val result = mutableListOf<PlacedBlock>()
    val cluster = mutableListOf<Pair<TimetableBlockEntity, Int>>()
    val laneEnds = mutableListOf<Int>()

    fun flush() {
        cluster.mapTo(result) { (block, lane) -> PlacedBlock(block, lane, laneEnds.size) }
        cluster.clear()
        laneEnds.clear()
    }

    for (block in blocks.sortedWith(compareBy({ it.startMinute }, { -it.endMinute }, { it.id }))) {
        if (laneEnds.isNotEmpty() && block.startMinute >= laneEnds.max()) flush()
        var lane = laneEnds.indexOfFirst { it <= block.startMinute }
        if (lane == -1) {
            lane = laneEnds.size
            laneEnds.add(block.endMinute)
        } else {
            laneEnds[lane] = block.endMinute
        }
        cluster.add(block to lane)
    }
    flush()
    return result
}
