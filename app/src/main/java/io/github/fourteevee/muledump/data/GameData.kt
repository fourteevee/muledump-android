package io.github.fourteevee.muledump.data

import org.json.JSONArray
import java.io.InputStream

/** One entry of Muledump's item table (constants.js `items`). */
data class ItemDef(
    val id: Int,
    val name: String,
    val slotType: Int,
    val tier: Int,
    val x: Int,
    val y: Int,
    val fameBonus: Double,
    val feedPower: Int,
    val bagType: Int,
    val soulbound: Boolean,
    /** 0 = tiered or plain, 1 = UT, 2 = ST */
    val utst: Int,
) {
    val tierLabel: String?
        get() = when {
            utst == 1 -> "UT"
            utst == 2 -> "ST"
            tier >= 0 -> "T$tier"
            else -> null
        }
}

/** constants.js `classes`: name, base stats, averages, max stats (HP MP ATT DEF SPD DEX VIT WIS), slot types. */
data class ClassDef(val id: Int, val name: String, val maxStats: List<Double>, val slots: List<Int>)

/** constants.js `enchantments`: name, description, icon position in enchantments.png (16 px tiles). */
data class EnchantDef(val id: Int, val name: String, val description: String, val x: Int, val y: Int)

data class StSetPiece(val itemId: Int, val alternates: List<Int>) {
    val allIds: List<Int> get() = listOf(itemId) + alternates
}

data class StSet(val id: Int, val name: String, val cls: String?, val pieces: List<StSetPiece>) {
    val legacy: Boolean get() = name.startsWith("Legacy ")
}

class GameData(
    val items: Map<Int, ItemDef>,
    val classes: Map<Int, ClassDef>,
    val enchantments: Map<Int, EnchantDef>,
    val stSets: List<StSet>,
) {
    fun item(id: Int): ItemDef? = items[id]
    fun itemName(id: Int): String = items[id]?.name ?: "Unknown item $id"
    fun className(id: Int): String = classes[id]?.name ?: "Class $id"

    companion object {
        val SLOT_NAMES = mapOf(
            1 to "Swords", 2 to "Daggers", 3 to "Bows", 4 to "Tomes", 5 to "Shields",
            6 to "Light armor", 7 to "Heavy armor", 8 to "Wands", 9 to "Rings", 10 to "Consumables",
            11 to "Spells", 12 to "Seals", 13 to "Cloaks", 14 to "Robes", 15 to "Quivers", 16 to "Helms",
            17 to "Staves", 18 to "Poisons", 19 to "Skulls", 20 to "Traps", 21 to "Orbs", 22 to "Prisms",
            23 to "Scepters", 24 to "Katanas", 25 to "Stars", 26 to "Eggs", 27 to "Wakizashis",
            28 to "Lutes", 29 to "Maces", 30 to "Sheaths", 31 to "Sigils",
        )

        /** Weapons, then abilities, armor, rings, consumables (roughly Muledump's totals order). */
        private val WEAPONS = listOf(1, 2, 3, 8, 17, 24, 25, 28, 29, 31)
        private val ARMOR = listOf(6, 7, 14)
        fun slotOrder(slot: Int): Int = when (slot) {
            in WEAPONS -> WEAPONS.indexOf(slot)
            in ARMOR -> 200 + ARMOR.indexOf(slot)
            9 -> 300
            10 -> 400
            0 -> 1000
            else -> 100 + slot
        }

        /** ST set piece order: weapon, ability, armor, ring. */
        fun pieceRank(slot: Int): Int = when (slot) {
            in WEAPONS -> 0
            in ARMOR -> 2
            9 -> 3
            else -> 1
        }

        /** Parses Muledump's generated JavaScript data files. */
        fun load(constantsJs: InputStream, stSetsJs: InputStream): GameData {
            val items = HashMap<Int, ItemDef>(16384)
            val classes = HashMap<Int, ClassDef>()
            val enchants = HashMap<Int, EnchantDef>()

            var section: String? = null
            constantsJs.bufferedReader().useLines { lines ->
                for (line in lines) {
                    val header = SECTION.find(line)
                    if (header != null) {
                        section = header.groupValues[1]
                        continue
                    }
                    if (line.startsWith("}") || line.startsWith("]")) {
                        section = null
                        continue
                    }
                    if (section != "items" && section != "classes" && section != "enchantments") continue
                    val m = ENTRY.matchEntire(line) ?: continue
                    val id = parseKey(m.groupValues[1]) ?: continue
                    val arr = try { JSONArray("[" + m.groupValues[2] + "]") } catch (e: Exception) { continue }
                    when (section) {
                        "items" -> if (arr.length() >= 10) items[id] = ItemDef(
                            id = id,
                            name = arr.getString(0),
                            slotType = arr.getInt(1),
                            tier = arr.getInt(2),
                            x = arr.getInt(3),
                            y = arr.getInt(4),
                            fameBonus = arr.getDouble(5),
                            feedPower = arr.getInt(6),
                            bagType = arr.getInt(7),
                            soulbound = arr.getBoolean(8),
                            utst = arr.getInt(9),
                        )
                        "classes" -> if (arr.length() >= 5) classes[id] = ClassDef(
                            id = id,
                            name = arr.getString(0),
                            maxStats = arr.getJSONArray(3).let { a -> List(a.length()) { a.getDouble(it) } },
                            slots = arr.getJSONArray(4).let { a -> List(a.length()) { a.getInt(it) } },
                        )
                        "enchantments" -> if (arr.length() >= 4) enchants[id] = EnchantDef(
                            id, arr.getString(0), arr.getString(1), arr.getInt(2), arr.getInt(3),
                        )
                    }
                }
            }

            //  show pieces as weapon, ability, armor, ring: the game data lists a few sets (the Oryx sets) out of order
            val stSets = parseStSets(stSetsJs.bufferedReader().readText()).map { set ->
                set.copy(pieces = set.pieces.sortedBy { pieceRank(items[it.itemId]?.slotType ?: 0) })
            }
            return GameData(items, classes, enchants, stSets)
        }

        fun parseStSets(js: String): List<StSet> {
            val start = js.indexOf('[', js.indexOf("stSets"))
            val end = js.lastIndexOf(']')
            if (start < 0 || end < start) return emptyList()
            val arr = JSONArray(js.substring(start, end + 1))
            return List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val pieces = o.getJSONArray("pieces")
                StSet(
                    id = o.getInt("id"),
                    name = o.getString("name"),
                    cls = o.optString("cls").takeIf { it.isNotEmpty() && it != "null" },
                    pieces = List(pieces.length()) { p ->
                        val piece = pieces.getJSONArray(p)
                        val alts = if (piece.length() > 1) piece.getJSONArray(1) else JSONArray()
                        StSetPiece(piece.getInt(0), List(alts.length()) { alts.getInt(it) })
                    },
                )
            }
        }

        private val SECTION = Regex("""^([A-Za-z]+)\s*=\s*[\[{]\s*$""")
        private val ENTRY = Regex("""^\s*(0x[0-9a-fA-F]+|'-?\d+'|-?\d+)\s*:\s*\[(.*)\]\s*,?\s*$""")

        private fun parseKey(key: String): Int? {
            val k = key.trim('\'')
            return if (k.startsWith("0x")) k.substring(2).toIntOrNull(16) else k.toIntOrNull()
        }
    }
}
