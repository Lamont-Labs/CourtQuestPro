package com.courtquestpro

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import android.util.LruCache
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.Locale

internal enum class CardArtworkFace(val suffix: String) {
    FRONT("front"), BACK("back")
}

internal const val PLAYER_CARD_ASSET_WIDTH = 1060
internal const val PLAYER_CARD_ASSET_HEIGHT = 1484
internal const val PLAYER_CARD_ASPECT_RATIO = PLAYER_CARD_ASSET_WIDTH.toFloat() / PLAYER_CARD_ASSET_HEIGHT

private val cardDecodeWidths = listOf(160, 240, 400, 560, 720, 880, PLAYER_CARD_ASSET_WIDTH)

internal fun cardArtworkDecodeWidth(displayWidth: Int): Int =
    cardDecodeWidths.firstOrNull { it >= displayWidth } ?: PLAYER_CARD_ASSET_WIDTH

private data class CardArtworkKey(
    val style: PlayerCardStyle,
    val face: CardArtworkFace,
    val width: Int
)

private object CardSurfaceCache {
    private val images = object : LruCache<CardArtworkKey, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: CardArtworkKey, value: Bitmap) = value.allocationByteCount
    }

    fun cached(style: PlayerCardStyle, face: CardArtworkFace, width: Int): Bitmap? =
        images.get(CardArtworkKey(style, face, width))

    suspend fun load(
        assets: AssetManager,
        style: PlayerCardStyle,
        face: CardArtworkFace,
        width: Int
    ): Bitmap? = withContext(Dispatchers.IO) {
        val key = CardArtworkKey(style, face, width)
        images.get(key)?.let { return@withContext it }
        val path = "player_cards/owner_editions/${style.artworkId}-${face.suffix}.webp"
        val bitmap = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                decodeArtwork(assets, path, width)
            } else {
                assets.open(path).use { stream ->
                    // BitmapFactory uses power-of-two sampling on API 26 and 27.
                    val sample = when {
                        width <= PLAYER_CARD_ASSET_WIDTH / 4 -> 4
                        width <= PLAYER_CARD_ASSET_WIDTH / 2 -> 2
                        else -> 1
                    }
                    BitmapFactory.decodeStream(stream, null, BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    })
                }
            }
        } catch (_: IOException) {
            null
        }
        bitmap?.also {
            it.prepareToDraw()
            images.put(key, it)
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun decodeArtwork(assets: AssetManager, path: String, width: Int): Bitmap =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(assets, path)) { decoder, info, _ ->
            val targetWidth = width.coerceAtMost(info.size.width)
            val targetHeight = info.size.height * targetWidth / info.size.width
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetSize(targetWidth, targetHeight)
        }
}

internal data class CardArtwork(val front: Bitmap?, val back: Bitmap?)

@Composable
internal fun rememberCardArtwork(style: PlayerCardStyle, displayWidth: Int, showingBack: Boolean): CardArtwork {
    val assets = LocalContext.current.assets
    val width = cardArtworkDecodeWidth(displayWidth)
    var front by remember(assets, style, width) {
        mutableStateOf(CardSurfaceCache.cached(style, CardArtworkFace.FRONT, width))
    }
    var back by remember(assets, style, width) {
        mutableStateOf(CardSurfaceCache.cached(style, CardArtworkFace.BACK, width))
    }
    // Keep both faces at a stable size across flip frames. Load the visible side first on restore.
    LaunchedEffect(assets, style, width) {
        if (showingBack) {
            back = CardSurfaceCache.load(assets, style, CardArtworkFace.BACK, width)
            front = CardSurfaceCache.load(assets, style, CardArtworkFace.FRONT, width)
        } else {
            front = CardSurfaceCache.load(assets, style, CardArtworkFace.FRONT, width)
            back = CardSurfaceCache.load(assets, style, CardArtworkFace.BACK, width)
        }
    }
    return CardArtwork(front, back)
}

@Composable
internal fun CardSurface(bitmap: Bitmap?, style: PlayerCardStyle, face: CardArtworkFace) {
    if (bitmap == null) return
    val facePrefix = if (face == CardArtworkFace.FRONT) "card-surface" else "card-back-surface"
    Image(
        bitmap.asImageBitmap(), null,
        Modifier.fillMaxSize().testTag("$facePrefix-${style.name.lowercase(Locale.ROOT)}-ready"),
        contentScale = ContentScale.FillBounds
    )
}

@Composable
internal fun CardEditionThumbnail(style: PlayerCardStyle, modifier: Modifier = Modifier) {
    val assets = LocalContext.current.assets
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        val face = CardArtworkFace.FRONT
        val width = cardArtworkDecodeWidth(with(density) { maxWidth.roundToPx() })
        var bitmap by remember(assets, style, width) {
            mutableStateOf(CardSurfaceCache.cached(style, face, width))
        }
        LaunchedEffect(assets, style, width) {
            bitmap = CardSurfaceCache.load(assets, style, face, width)
        }
        bitmap?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
    }
}
