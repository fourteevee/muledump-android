package io.github.fourteevee.muledump.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.fourteevee.muledump.data.EnchantDef
import io.github.fourteevee.muledump.data.GameData
import io.github.fourteevee.muledump.data.ItemEntry
import io.github.fourteevee.muledump.data.Sprites
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What the item views need: game data, sprites and the handler that opens an item's details. */
class ItemEnv(val game: GameData, val sprites: Sprites, val onItemClick: (ItemEntry) -> Unit)

val LocalItemEnv = compositionLocalOf<ItemEnv?> { null }

@Composable
fun rememberSprite(sprites: Sprites, x: Int, y: Int): ImageBitmap? {
    val cached = remember(x, y) { sprites.cached(x, y)?.asImageBitmap() }
    if (cached != null) return cached
    val loaded by produceState<ImageBitmap?>(null, x, y) {
        value = withContext(Dispatchers.IO) { sprites.tile(x, y)?.asImageBitmap() }
    }
    return loaded
}

private val labelStyle = TextStyle(
    fontSize = 10.sp,
    fontWeight = FontWeight.Bold,
    lineHeight = 10.sp,
    shadow = Shadow(Color.Black, Offset(1f, 1f), 2f),
)

/**
 * One item slot: the sprite, its tier (T13, UT, ST), a quantity, and its enchantment rarity
 * as a colored border with one pip per enchantment.
 */
@Composable
fun ItemSlot(
    item: ItemEntry,
    modifier: Modifier = Modifier,
    count: Int? = null,
    dimmed: Boolean = false,
    onClick: ((ItemEntry) -> Unit)? = null,
) {
    val env = LocalItemEnv.current ?: return
    val def = if (item.empty) null else env.game.item(item.id)
    val shape = RoundedCornerShape(4.dp)
    val bg = when {
        def == null -> ItemColors.slotEmpty
        def.utst == 1 -> ItemColors.untiered
        def.utst == 2 -> ItemColors.setTiered
        else -> ItemColors.slot
    }
    val rarity = item.enchantCount.coerceAtMost(4)
    val click = onClick ?: env.onItemClick
    Box(
        modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(bg)
            .then(if (rarity > 0) Modifier.border(1.5.dp, ItemColors.rarity[rarity], shape) else Modifier)
            .then(if (def != null) Modifier.clickable { click(item) } else Modifier)
            .semantics { if (def != null) contentDescription = def.name + (count?.let { " ×$it" } ?: "") },
    ) {
        if (def != null) {
            val sprite = rememberSprite(env.sprites, def.x, def.y)
            if (sprite != null) {
                Image(
                    sprite,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().padding(1.dp),
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.None,
                    alpha = if (dimmed) 0.3f else 1f,
                )
            }
            def.tierLabel?.let { label ->
                Text(
                    label,
                    style = labelStyle,
                    color = when (def.utst) {
                        1 -> ItemColors.utText
                        2 -> ItemColors.stText
                        else -> ItemColors.tierText
                    },
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 3.dp),
                )
            }
            if (count != null && count > 1) {
                Text(
                    count.toString(),
                    style = labelStyle.copy(fontSize = 11.sp),
                    color = Color.White,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = 2.dp, end = 3.dp),
                )
            }
            if (rarity > 0) {
                Row(
                    Modifier.align(Alignment.BottomStart).padding(start = 3.dp, bottom = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(1.5.dp),
                ) {
                    repeat(item.enchantCount) {
                        Box(Modifier.size(4.dp).clip(RoundedCornerShape(1.dp)).background(ItemColors.rarity[rarity]))
                    }
                }
            }
        }
    }
}

/** Items in rows of [columns] that fill the width (shorter last rows keep the same cell size). */
@Composable
fun ItemRows(
    items: List<ItemEntry>,
    columns: Int,
    modifier: Modifier = Modifier,
    gap: Dp = 3.dp,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(gap)) {
        items.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                row.forEach { ItemSlot(it, Modifier.weight(1f)) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** An enchantment's 16 px icon from enchantments.png. */
@Composable
fun EnchantIcon(sprites: Sprites, enchant: EnchantDef?, size: Dp = 24.dp) {
    val sheet = remember { sprites.enchantSheet?.asImageBitmap() }
    Canvas(Modifier.size(size)) {
        if (sheet == null || enchant == null) return@Canvas
        drawImage(
            sheet,
            srcOffset = IntOffset(enchant.x, enchant.y),
            srcSize = IntSize(16, 16),
            dstSize = IntSize(this.size.width.toInt(), this.size.height.toInt()),
            filterQuality = FilterQuality.None,
        )
    }
}
