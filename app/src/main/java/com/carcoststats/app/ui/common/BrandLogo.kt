package com.carcoststats.app.ui.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carcoststats.app.data.model.VehicleBrand
import com.carcoststats.app.data.model.VehicleBrands

/** Looks up the bundled logo (res/drawable-nodpi/brand_<name>.png); 0 when there is none for this make. */
private fun logoRes(context: Context, brand: VehicleBrand): Int =
    context.resources.getIdentifier("brand_${brand.drawable}", "drawable", context.packageName)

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
    val brand = remember(vehicleName, make) { VehicleBrands.resolve(make, vehicleName) }
    val bitmap = remember(brand) {
        brand?.let { b -> logoRes(context, b).takeIf { it != 0 }?.let { BitmapFactory.decodeResource(context.resources, it) } }
    }
    when {
        bitmap != null -> Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = brand?.display,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size)
        )
        brand != null -> Box(
            modifier = modifier.size(size).clip(CircleShape).background(Color(brand.colorHex)),
            contentAlignment = Alignment.Center
        ) {
            val fontSize: TextUnit = (size.value * if (brand.letters.length > 1) 0.34f else 0.5f).sp
            Text(brand.letters, color = Color.White, fontSize = fontSize, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        else -> Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = tint, modifier = modifier.size(size))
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
        canvas.drawBitmap(Bitmap.createScaledBitmap(logo, px, px, true), 0f, 0f, null)
    } else {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = brand.colorHex.toInt()
        canvas.drawCircle(px / 2f, px / 2f, px / 2f, paint)
        paint.color = android.graphics.Color.WHITE
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = px * if (brand.letters.length > 1) 0.34f else 0.5f
        canvas.drawText(brand.letters, px / 2f, px / 2f - (paint.descent() + paint.ascent()) / 2f, paint)
    }
    return out
}
