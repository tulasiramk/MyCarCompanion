package com.carcoststats.app.ui.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import com.carcoststats.app.R
import com.carcoststats.app.data.model.LogoContrast
import com.carcoststats.app.data.model.VehicleBrand
import com.carcoststats.app.data.model.VehicleBrands

/** Looks up the bundled logo (res/drawable-nodpi/brand_<name>.png); 0 when there is none for this make. */
private fun logoRes(context: Context, brand: VehicleBrand): Int =
    context.resources.getIdentifier("brand_${brand.drawable}", "drawable", context.packageName)

/** Light chip colour drawn behind logos that would vanish on a dark background. */
private val LogoChipColor = Color(0xFFF5F5F5)
private fun Color.toArgbInt(): Int = this.toArgb()

/** Remembers, per logo, whether it is too dark to see on a dark surface (computed once from the bitmap). */
private val backingCache = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

private fun logoNeedsLightBacking(brand: VehicleBrand, bitmap: Bitmap): Boolean =
    backingCache.getOrPut(brand.drawable) {
        runCatching {
            val small = Bitmap.createScaledBitmap(bitmap, 32, 32, true)
            val pixels = IntArray(32 * 32)
            small.getPixels(pixels, 0, 32, 0, 0, 32, 32)
            LogoContrast.needsLightBacking(pixels)
        }.getOrDefault(false)
    }

private fun chipInset(size: Dp): Float = if (size < 28.dp) 0.08f else 0.12f

/**
 * The maker's logo for a vehicle, worked out from its name. Falls back to a coloured badge with the
 * make's initials, and to the plain car symbol when the make cannot be recognised.
 */
@Composable
fun BrandLogo(
    vehicleName: String,
    modifier: Modifier = Modifier,
    make: String = "",
    size: Dp = 24.dp,
    tint: Color = MaterialTheme.colorScheme.primary
) {
    val context = LocalContext.current
    // Judged from the real surface colour, so it follows the app's theme setting and dynamic colours
    val darkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val brand = remember(vehicleName, make) { VehicleBrands.resolve(make, vehicleName) }
    val bitmap = remember(brand) {
        brand?.let { b -> logoRes(context, b).takeIf { it != 0 }?.let { BitmapFactory.decodeResource(context.resources, it) } }
    }
    when {
        bitmap != null && brand != null && darkSurface && logoNeedsLightBacking(brand, bitmap) -> Box(
            modifier = modifier.size(size).clip(CircleShape).background(LogoChipColor),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = brand.display,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(size * chipInset(size))
            )
        }
        bitmap != null -> Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = brand?.display,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size)
        )
        brand != null -> {
            val bgArgb = brand.colorHex.toInt()
            val needsBorder = darkSurface && LogoContrast.needsBadgeBorderOnDark(bgArgb)
            Box(
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(Color(brand.colorHex))
                    .then(if (needsBorder) Modifier.border(1.dp, LogoChipColor.copy(alpha = 0.5f), CircleShape) else Modifier)
                    .semantics(mergeDescendants = true) { contentDescription = brand.display },
                contentAlignment = Alignment.Center
            ) {
                val fontSize: TextUnit = (size.value * if (brand.letters.length > 1) 0.34f else 0.5f).sp
                Text(brand.letters, color = Color(LogoContrast.letterColor(bgArgb)), fontSize = fontSize, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
        else -> Icon(Icons.Default.DirectionsCar, contentDescription = stringResource(R.string.a11y_vehicle_logo), tint = tint, modifier = modifier.size(size))
    }
}

/** A square bitmap of the maker's logo (or initials badge) for the Android Auto screen; null if the make is unknown. */
fun brandLogoBitmap(context: Context, vehicleName: String, make: String = "", px: Int = 96): Bitmap? {
    val brand = VehicleBrands.resolve(make, vehicleName) ?: return null
    val out = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    val res = logoRes(context, brand)
    val logo = if (res != 0) runCatching { BitmapFactory.decodeResource(context.resources, res) }.getOrNull() else null
    if (logo != null) {
        if (logoNeedsLightBacking(brand, logo)) {
            // The car host's theme is unknown and it is usually dark, so dark artwork always gets a light chip
            val chip = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = LogoChipColor.toArgbInt() }
            canvas.drawCircle(px / 2f, px / 2f, px / 2f, chip)
            val inner = (px * (1f - 2f * 0.12f)).toInt()
            val offset = (px - inner) / 2f
            canvas.drawBitmap(Bitmap.createScaledBitmap(logo, inner, inner, true), offset, offset, null)
        } else {
            canvas.drawBitmap(Bitmap.createScaledBitmap(logo, px, px, true), 0f, 0f, null)
        }
    } else {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = brand.colorHex.toInt()
        canvas.drawCircle(px / 2f, px / 2f, px / 2f, paint)
        paint.color = LogoContrast.letterColor(brand.colorHex.toInt()).toInt()
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = px * if (brand.letters.length > 1) 0.34f else 0.5f
        canvas.drawText(brand.letters, px / 2f, px / 2f - (paint.descent() + paint.ascent()) / 2f, paint)
    }
    return out
}
