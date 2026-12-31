package cu.axel.smartdock.utils

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.PorterDuff
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.View
import android.widget.ImageView
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.DynamicColors
import cu.axel.smartdock.R
import kotlin.math.roundToInt
import androidx.core.graphics.toColorInt
import androidx.core.graphics.get
import androidx.core.content.withStyledAttributes
import androidx.core.graphics.createBitmap

object ColorUtils {
    @SuppressLint("MissingPermission")
    private fun getWallpaperColors(context: Context): ArrayList<String> {
        val wallpaperColors = ArrayList<String>()
        /*
		 Generate Wallpaper colors based on light and dark variation
		 Accomplished by inspecting pixels in Wallpaper Bitmap without AndroidX palette library
		 You will want to use a factor less than 1.0f to darken. try 0.8f.
		
		 */if (DeviceUtils.hasStoragePermission(context)) {
            val wallpaperManager = WallpaperManager.getInstance(context)
            val wallpaperDrawable = wallpaperManager.drawable
            if (wallpaperDrawable != null) {
                wallpaperDrawable.mutate()
                wallpaperDrawable.invalidateSelf()
                val wallpaperBitmap = drawableToBitmap(wallpaperDrawable)
                val color = wallpaperBitmap[wallpaperBitmap.width / 4, wallpaperBitmap.height / 4]
                wallpaperColors.add(toHexColor(color))
                wallpaperColors.add(toHexColor(manipulateColor(color, .8f)))
                wallpaperColors.add(toHexColor(manipulateColor(color, .5f)))
            }
        }
        return wallpaperColors
    }

    @SuppressLint("ResourceType")
    fun getThemeColors(context: Context, forceDark: Boolean): IntArray {
        val colors = IntArray(3)
        val variant = if (forceDark) R.style.ThemeOverlay_Material3_DynamicColors_Dark else R.style.ThemeOverlay_Material3_DynamicColors_DayNight
        val styledContext = DynamicColors.wrapContextIfAvailable(context, variant)
        val attrsToResolve = intArrayOf(R.attr.colorPrimary, R.attr.colorSurface, R.attr.colorError)
        styledContext.withStyledAttributes(null, attrsToResolve) {
            colors[0] = getColor(0, 0)
            colors[1] = getColor(1, 0)
            colors[2] = getColor(2, 0)
        }
        return colors
    }

    //TODO: Use builtin
    fun manipulateColor(color: Int, factor: Float): Int {
        val a = Color.alpha(color)
        val r = (Color.red(color) * factor).roundToInt()
        val g = (Color.green(color) * factor).roundToInt()
        val b = (Color.blue(color) * factor).roundToInt()
        return Color.argb(a, r.coerceAtMost(255), g.coerceAtMost(255), b.coerceAtMost(255))
    }

    private fun getBitmapDominantColor(bitmap: Bitmap): Int {
        var color = bitmap[bitmap.width / 2, bitmap.height / 9]
        if (color == Color.TRANSPARENT) color = bitmap[bitmap.width / 4, bitmap.height / 2]
        if (color == Color.TRANSPARENT) color = bitmap[bitmap.width / 2, bitmap.height / 2]
        return color
    }

    fun getDrawableDominantColor(drawable: Drawable): Int {
        return getBitmapDominantColor(drawableToBitmap(drawable))
    }

    private fun drawableToBitmap(drawable: Drawable): Bitmap {
        if (drawable is BitmapDrawable) {
            if (drawable.bitmap != null) {
                return drawable.bitmap
            }
        }
        val bitmap: Bitmap = if (drawable.intrinsicWidth <= 0 || drawable.intrinsicHeight <= 0) {
            createBitmap(1, 1) // Single color bitmap will be created of 1x1 pixel
        } else {
            createBitmap(drawable.intrinsicWidth, drawable.intrinsicHeight)
        }
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    val MONOCHROME_FG_COLOR = "#D9D9D9".toColorInt()
    val MONOCHROME_BG_COLOR = "#0C0C0E".toColorInt()
    private const val MONOCHROME_ICON_SIZE = 144

    fun applyColor(view: View, color: Int) {
        view.background.setColorFilter(color, PorterDuff.Mode.SRC_ATOP)
    }

    /**
     * Generates an accurate single-color monochrome icon matching Android 13+ themed icons
     * (#D9D9D9 foreground with transparent cutouts).
     */
    fun createMonochromeIcon(context: Context, drawable: Drawable): Drawable {
        val size = MONOCHROME_ICON_SIZE
        val bitmap = createBitmap(size, size)
        val canvas = Canvas(bitmap)

        // 1. Best case: native Android 13+ AdaptiveIconDrawable monochrome layer
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && drawable is AdaptiveIconDrawable) {
            val monoLayer = drawable.monochrome?.constantState?.newDrawable()?.mutate()
            if (monoLayer != null) {
                renderAdaptiveLayer(canvas, monoLayer, size)
                tintBitmapSrcIn(bitmap, MONOCHROME_FG_COLOR)
                return BitmapDrawable(context.resources, bitmap)
            }
        }

        // 2. Fallback for AdaptiveIconDrawable without a monochrome layer
        if (drawable is AdaptiveIconDrawable) {
            val fgLayer = drawable.foreground?.constantState?.newDrawable()?.mutate()
            val bgLayer = drawable.background?.constantState?.newDrawable()?.mutate()
            if (fgLayer != null) {
                renderAdaptiveLayer(canvas, fgLayer, size)
                val bgLuminance = if (bgLayer != null) estimateAverageLuminance(bgLayer) else 0f
                val pixels = IntArray(size * size)
                bitmap.getPixels(pixels, 0, size, 0, 0, size, size)
                if (convertForegroundToMonochrome(pixels, bgLuminance)) {
                    bitmap.setPixels(pixels, 0, size, 0, 0, size, size)
                    return BitmapDrawable(context.resources, bitmap)
                }
            }
            // Foreground was fully opaque; fall through and convert composited icon
            bitmap.eraseColor(Color.TRANSPARENT)
        }

        // 3. Fallback for legacy or full-bleed icons
        renderFullDrawable(canvas, drawable, size)
        val pixels = IntArray(size * size)
        bitmap.getPixels(pixels, 0, size, 0, 0, size, size)
        convertPixelsToMonochrome(pixels, size)
        bitmap.setPixels(pixels, 0, size, 0, 0, size, size)
        return BitmapDrawable(context.resources, bitmap)
    }

    private fun renderAdaptiveLayer(canvas: Canvas, layer: Drawable, size: Int) {
        // AdaptiveIconDrawable layers are 108dp with a 72dp visible safe zone (1.5x scale).
        val inset = (size * 0.25f).roundToInt()
        layer.setBounds(-inset, -inset, size + inset, size + inset)
        layer.draw(canvas)
    }

    private fun renderFullDrawable(canvas: Canvas, drawable: Drawable, size: Int) {
        val copy = drawable.constantState?.newDrawable()?.mutate() ?: drawable
        val w = copy.intrinsicWidth
        val h = copy.intrinsicHeight
        if (w > 0 && h > 0 && w != h) {
            val scale = size.toFloat() / maxOf(w, h)
            val dw = (w * scale).roundToInt()
            val dh = (h * scale).roundToInt()
            val left = (size - dw) / 2
            val top = (size - dh) / 2
            copy.setBounds(left, top, left + dw, top + dh)
        } else {
            copy.setBounds(0, 0, size, size)
        }
        copy.draw(canvas)
    }

    private fun tintBitmapSrcIn(bitmap: Bitmap, color: Int) {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val r = Color.red(color)
        val g = Color.green(color)
        val b = Color.blue(color)
        for (i in pixels.indices) {
            val a = Color.alpha(pixels[i])
            pixels[i] = if (a > 0) Color.argb(a, r, g, b) else 0
        }
        bitmap.setPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    }

    private fun estimateAverageLuminance(layer: Drawable): Float {
        val sampleSize = 16
        val sample = createBitmap(sampleSize, sampleSize)
        val c = Canvas(sample)
        renderAdaptiveLayer(c, layer, sampleSize)
        val pixels = IntArray(sampleSize * sampleSize)
        sample.getPixels(pixels, 0, sampleSize, 0, 0, sampleSize, sampleSize)
        sample.recycle()
        var sum = 0f
        var count = 0
        for (p in pixels) {
            if (Color.alpha(p) >= 128) {
                sum += pixelLuminance(p)
                count++
            }
        }
        return if (count > 0) sum / count else 0f
    }

    private fun pixelLuminance(pixel: Int): Float {
        val r = Color.red(pixel)
        val g = Color.green(pixel)
        val b = Color.blue(pixel)
        return (0.299f * r + 0.587f * g + 0.114f * b) / 255f
    }

    private fun pixelSaturation(pixel: Int): Float {
        val r = Color.red(pixel)
        val g = Color.green(pixel)
        val b = Color.blue(pixel)
        val maxC = maxOf(r, g, b)
        if (maxC == 0) return 0f
        val minC = minOf(r, g, b)
        return (maxC - minC).toFloat() / maxC
    }

    private fun convertForegroundToMonochrome(pixels: IntArray, bgLuminance: Float): Boolean {
        val total = pixels.size
        var transparentCount = 0
        var opaqueCount = 0
        val histogram = IntArray(256)

        for (p in pixels) {
            val a = Color.alpha(p)
            if (a < 32) {
                transparentCount++
            } else if (a >= 128) {
                opaqueCount++
                val bin = (pixelLuminance(p) * 255f).roundToInt().coerceIn(0, 255)
                histogram[bin]++
            }
        }

        val transparentRatio = transparentCount.toFloat() / total
        if (transparentRatio < 0.12f || opaqueCount == 0) {
            return false
        }

        val fgR = Color.red(MONOCHROME_FG_COLOR)
        val fgG = Color.green(MONOCHROME_FG_COLOR)
        val fgB = Color.blue(MONOCHROME_FG_COLOR)

        val p05 = percentileFromHistogram(histogram, opaqueCount, 0.05f)
        val p95 = percentileFromHistogram(histogram, opaqueCount, 0.95f)
        val isUniformTone = (p95 - p05) < 0.28f

        if (isUniformTone) {
            // Clean single-tone glyph (white or dark logo on colored background)
            for (i in pixels.indices) {
                val a = Color.alpha(pixels[i])
                pixels[i] = if (a > 0) Color.argb(a, fgR, fgG, fgB) else 0
            }
            return true
        }

        if (bgLuminance > 0.80f) {
            // Colored logo on a white/light background: knock out white inner shapes
            // so cutouts (e.g., YouTube play triangle) remain transparent.
            for (i in pixels.indices) {
                val p = pixels[i]
                val a = Color.alpha(p)
                if (a == 0) {
                    pixels[i] = 0
                    continue
                }
                val lum = pixelLuminance(p)
                val sat = pixelSaturation(p)
                val cutoutFactor = if (sat < 0.20f) {
                    ((0.92f - lum) / 0.16f).coerceIn(0f, 1f)
                } else {
                    1f
                }
                val newAlpha = (a * cutoutFactor).roundToInt().coerceIn(0, 255)
                pixels[i] = if (newAlpha > 0) Color.argb(newAlpha, fgR, fgG, fgB) else 0
            }
            return true
        }

        // Multi-color transparent logo: stretch luminance into crisp monochrome range
        stretchMonochromePixels(pixels, histogram, opaqueCount)
        return true
    }

    private fun convertPixelsToMonochrome(pixels: IntArray, size: Int) {
        stripBorderBackground(pixels, size)
        var opaqueCount = 0
        val histogram = IntArray(256)
        for (p in pixels) {
            if (Color.alpha(p) >= 128) {
                opaqueCount++
                val bin = (pixelLuminance(p) * 255f).roundToInt().coerceIn(0, 255)
                histogram[bin]++
            }
        }
        if (opaqueCount == 0) return
        stretchMonochromePixels(pixels, histogram, opaqueCount)
    }

    /**
     * Removes solid/uniform outer background tiles (e.g. square or squircle icon frames)
     * by flood-filling from opaque border pixels that match the dominant border color.
     */
    private fun stripBorderBackground(pixels: IntArray, size: Int) {
        val samplePixels = ArrayList<Int>(size * 4)
        for (i in 0 until size) {
            val top = pixels[i]
            val bottom = pixels[(size - 1) * size + i]
            val left = pixels[i * size]
            val right = pixels[i * size + (size - 1)]
            if (Color.alpha(top) >= 200) samplePixels.add(top)
            if (Color.alpha(bottom) >= 200) samplePixels.add(bottom)
            if (Color.alpha(left) >= 200) samplePixels.add(left)
            if (Color.alpha(right) >= 200) samplePixels.add(right)
        }
        // If most of the border is already transparent, keep it as-is.
        if (samplePixels.size < size) return

        // Estimate median-like dominant border color via average RGB of the most common bucket.
        val buckets = HashMap<Int, IntArray>()
        var bestKey = 0
        var bestCount = 0
        for (p in samplePixels) {
            val key = ((Color.red(p) ushr 4) shl 8) or ((Color.green(p) ushr 4) shl 4) or (Color.blue(p) ushr 4)
            val entry = buckets.getOrPut(key) { intArrayOf(0, 0, 0, 0) }
            entry[0]++
            entry[1] += Color.red(p)
            entry[2] += Color.green(p)
            entry[3] += Color.blue(p)
            if (entry[0] > bestCount) {
                bestCount = entry[0]
                bestKey = key
            }
        }
        // Only strip if the border is reasonably uniform.
        if (bestCount < samplePixels.size * 0.55f) return

        val best = buckets[bestKey]!!
        val bgR = best[1] / best[0]
        val bgG = best[2] / best[0]
        val bgB = best[3] / best[0]
        val threshold = 42

        val visited = BooleanArray(pixels.size)
        val queue = IntArray(pixels.size)
        var head = 0
        var tail = 0

        fun matchesBg(idx: Int): Boolean {
            val p = pixels[idx]
            val a = Color.alpha(p)
            if (a < 16) return true
            val dr = kotlin.math.abs(Color.red(p) - bgR)
            val dg = kotlin.math.abs(Color.green(p) - bgG)
            val db = kotlin.math.abs(Color.blue(p) - bgB)
            return dr <= threshold && dg <= threshold && db <= threshold
        }

        fun enqueue(idx: Int) {
            if (!visited[idx] && matchesBg(idx)) {
                visited[idx] = true
                queue[tail++] = idx
            }
        }

        for (x in 0 until size) {
            enqueue(x)
            enqueue((size - 1) * size + x)
        }
        for (y in 1 until size - 1) {
            enqueue(y * size)
            enqueue(y * size + (size - 1))
        }

        while (head < tail) {
            val idx = queue[head++]
            val x = idx % size
            val y = idx / size
            pixels[idx] = 0
            if (x > 0) enqueue(idx - 1)
            if (x < size - 1) enqueue(idx + 1)
            if (y > 0) enqueue(idx - size)
            if (y < size - 1) enqueue(idx + size)
        }
    }

    private fun stretchMonochromePixels(pixels: IntArray, histogram: IntArray, opaqueCount: Int) {
        val p05 = percentileFromHistogram(histogram, opaqueCount, 0.05f)
        val p95 = percentileFromHistogram(histogram, opaqueCount, 0.95f)
        val maxOut = Color.red(MONOCHROME_FG_COLOR).toFloat() // 217 (#D9)
        val minOut = 20f
        val range = (p95 - p05).coerceAtLeast(0.15f)
        val invertDarkLogo = p95 < 0.45f

        for (i in pixels.indices) {
            val p = pixels[i]
            val a = Color.alpha(p)
            if (a == 0) {
                pixels[i] = 0
                continue
            }
            val lum = pixelLuminance(p)
            val norm = if (invertDarkLogo) {
                1f - ((lum - p05) / range).coerceIn(0f, 1f)
            } else {
                ((lum - p05) / range).coerceIn(0f, 1f)
            }
            val shade = (minOut + norm * (maxOut - minOut)).roundToInt().coerceIn(0, 255)
            pixels[i] = Color.argb(a, shade, shade, shade)
        }
    }

    private fun percentileFromHistogram(histogram: IntArray, total: Int, fraction: Float): Float {
        val target = (total * fraction).roundToInt().coerceIn(0, total - 1)
        var cumulative = 0
        for (i in histogram.indices) {
            cumulative += histogram[i]
            if (cumulative > target) {
                return i / 255f
            }
        }
        return 1f
    }

    fun applyIconStyle(
        imageView: ImageView,
        drawable: Drawable?,
        monochrome: Boolean,
        iconBackground: Int = -1,
        iconPadding: Int = 0
    ) {
        imageView.clearColorFilter()
        imageView.setImageDrawable(drawable)
        if (monochrome) {
            // Frameless/shapeless monochrome style: never draw a background tile behind glyphs.
            imageView.background = null
            if (iconBackground != -1) {
                imageView.setPadding(iconPadding, iconPadding, iconPadding, iconPadding)
            } else {
                imageView.setPadding(0, 0, 0, 0)
            }
        } else if (iconBackground != -1) {
            imageView.setPadding(iconPadding, iconPadding, iconPadding, iconPadding)
            imageView.setBackgroundResource(iconBackground)
            val bgColor = if (drawable != null) {
                getDrawableDominantColor(drawable)
            } else {
                Color.TRANSPARENT
            }
            applyColor(imageView, bgColor)
        } else {
            imageView.setPadding(0, 0, 0, 0)
            imageView.background = null
        }
    }

    fun getMainColors(sharedPreferences: SharedPreferences, context: Context): IntArray {
        val theme = sharedPreferences.getString("theme", "dark")
        var mainColor = 0
        var secondaryColor = 0
        var alpha = 255
        val colors = IntArray(5)
        when (theme) {
            "dark" -> {
                mainColor = "#212121".toColorInt()
                secondaryColor = manipulateColor(mainColor, 1.35f)
            }

            "black" -> {
                mainColor = "#060606".toColorInt()
                secondaryColor = manipulateColor(mainColor, 2.2f)
            }

            "transparent" -> {
                mainColor = "#050505".toColorInt()
                secondaryColor = manipulateColor(mainColor, 2f)
                alpha = 225
            }

            "material_u" -> if (DynamicColors.isDynamicColorAvailable()) {
                val surfaceColor = getThemeColors(context, true)[1]
                mainColor = manipulateColor(surfaceColor, 0.9f)
                secondaryColor = manipulateColor(surfaceColor, 1.2f)
            } else {
                mainColor = getWallpaperColors(context)[2].toColorInt()
                secondaryColor = getWallpaperColors(context)[1].toColorInt()
            }

            "custom" -> {
                mainColor = sharedPreferences.getString("theme_main_color", "#212121")!!.toColorInt()
                secondaryColor = manipulateColor(mainColor, 1.2f)
                alpha = sharedPreferences.getInt("theme_main_alpha", 255)
            }
        }
        colors[0] = mainColor
        colors[1] = alpha
        colors[2] = secondaryColor
        if (alpha < 255) alpha = (alpha - alpha * 0.60).toInt()
        //secondary color alpha
        colors[3] = alpha
        //separator color
        colors[4] = if (theme == "black") colors[2] else manipulateColor(colors[0], 0.8f)
        return colors
    }

    fun applyMainColor(context: Context, sp: SharedPreferences, view: View) {
        val colors = getMainColors(sp, context)
        applyColor(view, colors[0])
        view.background.alpha = colors[1]
    }

    fun applySecondaryColor(context: Context, sp: SharedPreferences, view: View) {
        val colors = getMainColors(sp, context)
        applyColor(view, colors[2])
        val alpha = colors[3]
        view.background.alpha = alpha
    }

    fun applySecondaryColor(context: Context, sp: SharedPreferences, materialButton: MaterialButton) {
        val colors = getMainColors(sp, context)
        materialButton.setBackgroundColor(colors[2])
        val alpha = colors[3]
        materialButton.background.alpha = alpha
    }

    fun toColor(color: String): Int {
        return try {
            color.toColorInt()
        } catch (_: IllegalArgumentException) {
            -1
        }
    }

    fun toHexColor(color: Int): String {
        return "#" + Integer.toHexString(color).substring(2)
    }
}
