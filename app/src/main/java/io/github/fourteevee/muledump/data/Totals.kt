package io.github.fourteevee.muledump.data

/** How many of one item are owned, and where. */
data class ItemTotal(
    val id: Int,
    val count: Int,
    val bySource: Map<Source, Int>,
    /** account label -> count */
    val byAccount: Map<String, Int>,
)

object Totals {

    /** Totals over the given accounts (label to data), limited to [sources]. */
    fun compute(
        accounts: List<Pair<String, AccountData>>,
        sources: Set<Source>,
        includeSeasonal: Boolean,
    ): Map<Int, ItemTotal> {
        class Acc {
            var count = 0
            val bySource = HashMap<Source, Int>()
            val byAccount = LinkedHashMap<String, Int>()
        }
        val acc = HashMap<Int, Acc>()
        for ((label, data) in accounts) {
            for ((item, source) in data.allItems(includeSeasonal)) {
                if (source !in sources) continue
                val a = acc.getOrPut(item.id) { Acc() }
                a.count++
                a.bySource.merge(source, 1, Int::plus)
                a.byAccount.merge(label, 1, Int::plus)
            }
        }
        return acc.mapValues { (id, a) -> ItemTotal(id, a.count, a.bySource, a.byAccount) }
    }

    /** Sorted for display: slot group, then tier (highest first), UT/ST after tiered, then name. */
    fun sorted(totals: Collection<ItemTotal>, game: GameData): List<ItemTotal> =
        totals.sortedWith(
            compareBy<ItemTotal> { GameData.slotOrder(game.item(it.id)?.slotType ?: 0) }
                .thenBy { game.item(it.id)?.utst ?: 0 }
                .thenByDescending { game.item(it.id)?.tier ?: -1 }
                .thenBy { game.itemName(it.id) },
        )
}

data class StSetProgress(
    val set: StSet,
    /** per piece: which item id (base or alternate) is owned, or null */
    val owned: List<Int?>,
) {
    val ownedCount: Int get() = owned.count { it != null }
    val complete: Boolean get() = ownedCount == set.pieces.size
}

object StSets {
    fun progress(sets: List<StSet>, counts: Map<Int, ItemTotal>): List<StSetProgress> =
        sets.map { set ->
            StSetProgress(set, set.pieces.map { piece -> piece.allIds.firstOrNull { (counts[it]?.count ?: 0) > 0 } })
        }
}
