package io.github.fourteevee.muledump.data

import kotlin.math.ceil

/** A slot group for collection views, in display order. */
enum class SlotGroup(val label: String) { WEAPONS("Weapons"), ABILITIES("Abilities"), ARMOR("Armor"), RINGS("Rings") }

fun slotGroup(slot: Int): SlotGroup? = if (slot == 0 || slot == 10) null else when (GameData.pieceRank(slot)) {
    0 -> SlotGroup.WEAPONS
    2 -> SlotGroup.ARMOR
    3 -> SlotGroup.RINGS
    else -> SlotGroup.ABILITIES
}

/** One UT item in the collection; items sharing a name (seasonal and other variants) count as one. */
data class UtEntry(val name: String, val ids: List<Int>, val slotType: Int, val group: SlotGroup, val ownedId: Int?) {
    val owned: Boolean get() = ownedId != null
}

object UtCollection {
    /** Every equippable UT item (weapons, abilities, armor, rings), with what's owned. */
    fun build(game: GameData, totals: Map<Int, ItemTotal>): List<UtEntry> =
        game.items.values
            .filter { it.utst == 1 && slotGroup(it.slotType) != null }
            .groupBy { it.name }
            .map { (name, defs) ->
                val ids = defs.map { it.id }.sorted()
                val slot = defs.first().slotType
                UtEntry(name, ids, slot, slotGroup(slot)!!, ids.firstOrNull { (totals[it]?.count ?: 0) > 0 })
            }
            .sortedWith(compareBy<UtEntry> { it.group }.thenBy { GameData.slotOrder(it.slotType) }.thenBy { it.name })
}

/** One character with the account it's on, and the potions it still needs to max. */
data class CharacterRow(val account: String, val character: Character, val maxed: Int?, val needed: List<Int>) {
    val neededTotal: Int get() = needed.sum()
}

object CharacterStats {
    val STAT_NAMES = listOf("HP", "MP", "ATT", "DEF", "SPD", "DEX", "VIT", "WIS")
    val POTION_NAMES = listOf("Life", "Mana", "Attack", "Defense", "Speed", "Dexterity", "Vitality", "Wisdom")

    /** Points one potion adds: 5 for HP and MP, 1 otherwise. */
    fun potionValue(stat: Int): Int = if (stat < 2) 5 else 1

    fun row(account: String, c: Character, game: GameData): CharacterRow {
        val cls = game.classes[c.classId]
        if (cls == null) return CharacterRow(account, c, null, List(8) { 0 })
        val needed = List(8) { i ->
            val max = cls.maxStats.getOrNull(i) ?: return@List 0
            val v = c.stats.getOrNull(i) ?: return@List 0
            if (v >= max) 0 else ceil((max - v) / potionValue(i)).toInt()
        }
        return CharacterRow(account, c, needed.count { it == 0 }, needed)
    }
}

/** The account storages shown together in the Gifts & storage view. */
enum class Storage(val source: Source) {
    GIFTS(Source.GIFTS), TEMP_GIFTS(Source.TEMP_GIFTS), POTIONS(Source.POTIONS), MATERIALS(Source.MATERIALS);

    fun items(data: AccountData): List<ItemEntry> = when (this) {
        GIFTS -> data.gifts
        TEMP_GIFTS -> data.temporaryGifts
        POTIONS -> data.potions
        MATERIALS -> data.materials.flatten()
    }.filter { !it.empty }
}

/** Item id -> count, ordered like Totals. */
fun stackCounts(items: List<ItemEntry>, game: GameData): List<Pair<Int, Int>> =
    items.groupingBy { it.id }.eachCount().toList().sortedWith(
        compareBy<Pair<Int, Int>> { GameData.slotOrder(game.item(it.first)?.slotType ?: 0) }
            .thenBy { game.item(it.first)?.utst ?: 0 }
            .thenByDescending { game.item(it.first)?.tier ?: -1 }
            .thenBy { game.itemName(it.first) },
    )
