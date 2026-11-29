package io.github.fourteevee.muledump.data

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache

/**
 * Item sprites from Muledump's renders.png (40 px tiles). The build cuts the sheet into strips of
 * 400 px (data/renders/N.png, each overlapping the next by one tile); strips are decoded on demand
 * and tiles are cut from them. Both are kept in LRU caches.
 */
class Sprites(private val assets: AssetManager) {

    private val strips = object : LruCache<Int, Bitmap>(STRIP_CACHE_BYTES) {
        override fun sizeOf(key: Int, value: Bitmap) = value.byteCount
    }
    private val tiles = object : LruCache<Long, Bitmap>(TILE_CACHE_BYTES) {
        override fun sizeOf(key: Long, value: Bitmap) = value.byteCount
    }
    private val locks = Array(LOCKS) { Any() }

    val enchantSheet: Bitmap? by lazy {
        try {
            assets.open("data/enchantments.png").use { BitmapFactory.decodeStream(it) }
        } catch (e: Exception) {
            null
        }
    }

    fun cached(x: Int, y: Int): Bitmap? = tiles.get(key(x, y))

    /** The 40 x 40 tile at ([x], [y]) of the full sheet. Blocking; call off the main thread. */
    fun tile(x: Int, y: Int): Bitmap? {
        val k = key(x, y)
        tiles.get(k)?.let { return it }
        if (x < 0 || y < 0) return null
        val index = y / STRIP
        val strip = synchronized(locks[index % LOCKS]) {
            strips.get(index) ?: try {
                assets.open("data/renders/$index.png").use { BitmapFactory.decodeStream(it) }?.also { strips.put(index, it) }
            } catch (e: Exception) {
                null
            }
        } ?: return null
        val top = y - index * STRIP
        if (x + TILE > strip.width || top + TILE > strip.height) return null
        val tile = Bitmap.createBitmap(strip, x, top, TILE, TILE)
        tiles.put(k, tile)
        return tile
    }

    private fun key(x: Int, y: Int) = (x.toLong() shl 32) or (y.toLong() and 0xffffffffL)

    companion object {
        const val TILE = 40
        private const val STRIP = 400
        private const val LOCKS = 8
        private const val STRIP_CACHE_BYTES = 24 * 1024 * 1024
        private const val TILE_CACHE_BYTES = 24 * 1024 * 1024
    }
}
