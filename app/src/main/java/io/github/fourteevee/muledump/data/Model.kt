package io.github.fourteevee.muledump.data

/** One slot's content: an item id (-1 = empty), its unique id, and its enchantment slots if any. */
data class ItemEntry(
    val id: Int,
    val uid: String? = null,
    /** enchantment type ids; null marks an empty or locked slot */
    val enchants: List<Int?> = emptyList(),
) {
    val empty: Boolean get() = id <= 0
    val enchantCount: Int get() = enchants.count { it != null }

    companion object {
        val EMPTY = ItemEntry(-1)
    }
}

enum class Source(val label: String) {
    EQUIPPED("Equipped"),
    INVENTORY("Inventory"),
    BACKPACK("Backpack"),
    QUICKSLOTS("Quickslots"),
    VAULT("Vault"),
    GIFTS("Gift chest"),
    TEMP_GIFTS("Temporary gifts"),
    POTIONS("Potion storage"),
    MATERIALS("Material storage"),
    PETS("Pet inventory"),
}

data class Pet(val name: String, val type: Int, val rarity: Int, val items: List<ItemEntry>)

data class Character(
    val id: Int,
    val classId: Int,
    val seasonal: Boolean,
    val level: Int,
    val fame: Long,
    val equipment: List<ItemEntry>,
    val inventory: List<ItemEntry>,
    val backpack: List<ItemEntry>,
    /** item, count */
    val quickslots: List<Pair<ItemEntry, Int>>,
    /** HP MP ATT DEF SPD DEX VIT WIS */
    val stats: List<Int>,
    val pet: Pet?,
)

data class AccountData(
    val name: String,
    val fame: Long,
    val totalFame: Long,
    val bestCharFame: Long,
    val gold: Long,
    val maxChars: Int,
    val characters: List<Character>,
    val vault: List<List<ItemEntry>>,
    val gifts: List<ItemEntry>,
    val temporaryGifts: List<ItemEntry>,
    val potions: List<ItemEntry>,
    val materials: List<List<ItemEntry>>,
) {
    /** every owned item with where it is */
    fun allItems(includeSeasonal: Boolean = true): Sequence<Pair<ItemEntry, Source>> = sequence {
        for (c in characters) {
            if (c.seasonal && !includeSeasonal) continue
            c.equipment.forEach { yield(it to Source.EQUIPPED) }
            c.inventory.forEach { yield(it to Source.INVENTORY) }
            c.backpack.forEach { yield(it to Source.BACKPACK) }
            c.quickslots.forEach { (item, count) -> repeat(count.coerceIn(0, 100)) { yield(item to Source.QUICKSLOTS) } }
        }
        vault.forEach { chest -> chest.forEach { yield(it to Source.VAULT) } }
        gifts.forEach { yield(it to Source.GIFTS) }
        temporaryGifts.forEach { yield(it to Source.TEMP_GIFTS) }
        potions.forEach { yield(it to Source.POTIONS) }
        materials.forEach { chest -> chest.forEach { yield(it to Source.MATERIALS) } }
        //  pets travel with characters; count each pet once
        characters.mapNotNull { it.pet }.distinctBy { it.name to it.type }.forEach { pet ->
            pet.items.forEach { yield(it to Source.PETS) }
        }
    }.filter { !it.first.empty }
}
