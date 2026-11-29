package io.github.fourteevee.muledump.data

import android.util.Base64
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader

class RealmError(message: String) : Exception(message)

/**
 * Parses RotMG's char/list response (requested with muleDump=true, so it includes the vault and storages).
 *
 * The XML is read into a small element tree first; it's a few hundred KB at most.
 */
object CharListParser {

    private class Node(val name: String, val attrs: Map<String, String>) {
        val children = ArrayList<Node>()
        val text = StringBuilder()
        fun child(n: String) = children.firstOrNull { it.name == n }
        fun all(n: String) = children.filter { it.name == n }
        fun str(n: String) = child(n)?.text?.toString()?.trim().orEmpty()
        fun int(n: String) = str(n).toIntOrNull() ?: 0
        fun long(n: String) = str(n).toLongOrNull() ?: str(n).toDoubleOrNull()?.toLong() ?: 0L
    }

    private fun tree(xml: String): Node {
        val parser = XmlPullParserFactory.newInstance().newPullParser()
        parser.setInput(StringReader(xml))
        val stack = ArrayDeque<Node>()
        var root: Node? = null
        while (true) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> {
                    val attrs = HashMap<String, String>()
                    for (i in 0 until parser.attributeCount) attrs[parser.getAttributeName(i)] = parser.getAttributeValue(i)
                    val node = Node(parser.name, attrs)
                    stack.lastOrNull()?.children?.add(node) ?: run { root = node }
                    stack.addLast(node)
                }
                XmlPullParser.TEXT -> stack.lastOrNull()?.text?.append(parser.text)
                XmlPullParser.END_TAG -> stack.removeLastOrNull()
                XmlPullParser.END_DOCUMENT -> break
            }
        }
        return root ?: throw RealmError("Empty response")
    }

    /** The error message of an `<Error>` response, or null. */
    fun error(xml: String): String? {
        val m = Regex("""<Error>(.*?)</Error>""", RegexOption.DOT_MATCHES_ALL).find(xml) ?: return null
        return m.groupValues[1].trim().ifEmpty { "Unknown error" }
    }

    fun accessToken(xml: String): String? =
        Regex("""<AccessToken>([^<]+)</AccessToken>""").find(xml)?.groupValues?.get(1)

    /** Decodes an ItemData blob: [0x00, 0x02, slotCount, int16le enchantment id x slotCount, ...]. */
    fun decodeEnchants(blob: String): List<Int?> {
        val raw = try {
            Base64.decode(blob.trim(), Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
        } catch (e: IllegalArgumentException) {
            return emptyList()
        }
        if (raw.size < 3) return emptyList()
        val count = raw[2].toInt() and 0xff
        val out = ArrayList<Int?>(count)
        for (i in 0 until count) {
            val lo = 3 + 2 * i
            if (lo + 1 >= raw.size) break
            val v = ((raw[lo].toInt() and 0xff) or (raw[lo + 1].toInt() shl 8)).toShort().toInt()
            out.add(if (v >= 0) v else null)
        }
        return out
    }

    fun parse(xml: String): AccountData {
        error(xml)?.let { throw RealmError(it) }
        val root = tree(xml)
        val chars = if (root.name == "Chars") root else root.child("Chars") ?: throw RealmError("Unexpected response from RotMG")
        val account = chars.child("Account") ?: throw RealmError("Unexpected response from RotMG")

        //  uid -> enchantments, from every UniqueItemInfo block that carries ids (account, gifts, pets)
        val uniques = HashMap<String, List<Int?>>()
        fun collect(node: Node) {
            for (c in node.children) {
                if (c.name == "ItemData") {
                    c.attrs["id"]?.let { uniques[it] = decodeEnchants(c.text.toString()) }
                } else collect(c)
            }
        }
        collect(chars)

        fun entry(raw: String): ItemEntry {
            val s = raw.trim()
            if (s.isEmpty()) return ItemEntry.EMPTY
            val hash = s.indexOf('#')
            val id = (if (hash < 0) s else s.substring(0, hash)).toIntOrNull() ?: return ItemEntry.EMPTY
            if (id <= 0) return ItemEntry.EMPTY
            val uid = if (hash < 0) null else s.substring(hash + 1)
            return ItemEntry(id, uid, uid?.let { uniques[it] } ?: emptyList())
        }

        fun list(s: String): List<ItemEntry> =
            if (s.isBlank()) emptyList() else s.split(',').map(::entry)

        fun chest(s: String, size: Int = 8): List<ItemEntry> {
            val items = list(s).take(size).toMutableList()
            while (items.size < size) items.add(ItemEntry.EMPTY)
            return items
        }

        val characters = chars.all("Char").map { c -> parseChar(c, ::entry) }

        val stats = account.child("Stats")
        return AccountData(
            name = account.str("Name"),
            fame = stats?.long("Fame") ?: 0,
            totalFame = stats?.long("TotalFame") ?: 0,
            bestCharFame = stats?.long("BestCharFame") ?: 0,
            gold = account.long("Credits"),
            maxChars = account.int("MaxNumChars").takeIf { it > 0 } ?: (chars.attrs["maxNumChars"]?.toIntOrNull() ?: 0),
            characters = characters,
            vault = account.child("Vault")?.all("Chest")?.map { chest(it.text.toString()) } ?: emptyList(),
            //  newest gifts are at the end of the list; show them first, like Muledump
            gifts = list(account.str("Gifts")).reversed(),
            temporaryGifts = list(account.str("TemporaryGifts")).reversed(),
            potions = list(account.str("Potions")),
            materials = account.child("MaterialStorage")?.all("Chest")?.map { chest(it.text.toString()) } ?: emptyList(),
        )
    }

    private fun parseChar(c: Node, entry: (String) -> ItemEntry): Character {
        val raw = c.str("Equipment").split(',').map(entry)

        //  a character's own UniqueItemInfo has no ids: its ItemData entries follow the equipment
        //  order, one per enchantable item, matched by item type
        val charData = c.child("UniqueItemInfo")?.all("ItemData")
            ?.filter { it.attrs["id"] == null }
            ?.map { (it.attrs["type"]?.toIntOrNull() ?: -1) to decodeEnchants(it.text.toString()) }
            ?.toMutableList() ?: mutableListOf()
        val items = raw.map { item ->
            if (item.empty || item.enchants.isNotEmpty() || charData.isEmpty()) return@map item
            val i = charData.indexOfFirst { it.first == item.id }
            if (i < 0) item else item.copy(enchants = charData.removeAt(i).second)
        }

        val backpackSlots = c.str("BackpackSlots").toIntOrNull() ?: if (c.int("HasBackpack") == 1) 8 else 0
        val backpack = items.drop(12).take(backpackSlots).toMutableList()
        while (backpack.size < backpackSlots) backpack.add(ItemEntry.EMPTY)

        val quickslots = c.str("EquipQS").takeIf { it.isNotBlank() }?.split(',')?.map { q ->
            val parts = q.split('|')
            entry(parts[0]) to (parts.getOrNull(1)?.toIntOrNull() ?: 0)
        } ?: emptyList()

        val petNode = c.child("Pet")
        val pet = petNode?.let { p ->
            val inv = p.attrs["inv"].orEmpty().substringAfterLast(';')
            Pet(
                name = p.attrs["name"].orEmpty(),
                type = p.attrs["type"]?.toIntOrNull() ?: 0,
                rarity = p.attrs["rarity"]?.toIntOrNull() ?: 0,
                items = if (inv.isBlank()) emptyList() else inv.split(',').map(entry),
            )
        }

        return Character(
            id = c.attrs["id"]?.toIntOrNull() ?: 0,
            classId = c.int("ObjectType"),
            seasonal = c.str("Seasonal").equals("True", ignoreCase = true),
            level = c.int("Level"),
            fame = c.long("CurrentFame"),
            equipment = items.take(4).padded(4),
            inventory = items.drop(4).take(8).padded(8),
            backpack = backpack,
            quickslots = quickslots,
            stats = STAT_TAGS.map { c.int(it) },
            pet = pet,
        )
    }

    private fun List<ItemEntry>.padded(n: Int): List<ItemEntry> =
        if (size >= n) this else this + List(n - size) { ItemEntry.EMPTY }

    private val STAT_TAGS = listOf("MaxHitPoints", "MaxMagicPoints", "Attack", "Defense", "Speed", "Dexterity", "HpRegen", "MpRegen")
}
