package com.example.notifications

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import com.example.R
import com.example.domain.model.PrayerName

data class PrayerNotificationTheme(
    val prayer: PrayerName,
    @DrawableRes val illustrationResId: Int,
    @ColorInt val accentColorInt: Int,
    @ColorInt val bannerLeftColorInt: Int,
    @ColorInt val bannerMidColorInt: Int,
    @ColorInt val bannerRightColorInt: Int,
    @ColorInt val pillFillColorInt: Int,
    val badgeText: String,
    val subtitleText: String
)

/**
 * Central visual theme and bitmap renderer for VELICHAM's dynamic prayer notifications.
 * Maps each of the five daily prayers to its custom Islamic vector illustration,
 * prayer-specific Android accent color, and panoramic BigPictureStyle artwork.
 */
object PrayerNotificationVisuals {

    @DrawableRes
    val SMALL_ICON_RES_ID: Int = R.drawable.ic_notif_velicham

    fun themeFor(prayer: PrayerName): PrayerNotificationTheme = when (prayer) {
        PrayerName.FAJR -> PrayerNotificationTheme(
            prayer = PrayerName.FAJR,
            illustrationResId = R.drawable.ic_prayer_notif_fajr,
            accentColorInt = 0xFF6B4FA8.toInt(),
            bannerLeftColorInt = 0xFF110F2E.toInt(),
            bannerMidColorInt = 0xFF231C56.toInt(),
            bannerRightColorInt = 0xFF473486.toInt(),
            pillFillColorInt = 0xCC4A338A.toInt(),
            badgeText = "FAJR",
            subtitleText = "Dawn Prayer"
        )

        PrayerName.DHUHR -> PrayerNotificationTheme(
            prayer = PrayerName.DHUHR,
            illustrationResId = R.drawable.ic_prayer_notif_dhuhr,
            accentColorInt = 0xFFC98F14.toInt(),
            bannerLeftColorInt = 0xFF0E2949.toInt(),
            bannerMidColorInt = 0xFF184A84.toInt(),
            bannerRightColorInt = 0xFF2D75C4.toInt(),
            pillFillColorInt = 0xCC9A6B12.toInt(),
            badgeText = "DHUHR",
            subtitleText = "Midday Prayer"
        )

        PrayerName.ASR -> PrayerNotificationTheme(
            prayer = PrayerName.ASR,
            illustrationResId = R.drawable.ic_prayer_notif_asr,
            accentColorInt = 0xFFD17A19.toInt(),
            bannerLeftColorInt = 0xFF1D2434.toInt(),
            bannerMidColorInt = 0xFF4C434E.toInt(),
            bannerRightColorInt = 0xFFBD7630.toInt(),
            pillFillColorInt = 0xCC9C5712.toInt(),
            badgeText = "ASR",
            subtitleText = "Afternoon Prayer"
        )

        PrayerName.MAGHRIB -> PrayerNotificationTheme(
            prayer = PrayerName.MAGHRIB,
            illustrationResId = R.drawable.ic_prayer_notif_maghrib,
            accentColorInt = 0xFFD94E1F.toInt(),
            bannerLeftColorInt = 0xFF1E1328.toInt(),
            bannerMidColorInt = 0xFF652130.toInt(),
            bannerRightColorInt = 0xFFC4461B.toInt(),
            pillFillColorInt = 0xCCA83619.toInt(),
            badgeText = "MAGHRIB",
            subtitleText = "Sunset Prayer"
        )

        PrayerName.ISHA -> PrayerNotificationTheme(
            prayer = PrayerName.ISHA,
            illustrationResId = R.drawable.ic_prayer_notif_isha,
            accentColorInt = 0xFF24578A.toInt(),
            bannerLeftColorInt = 0xFF060E21.toInt(),
            bannerMidColorInt = 0xFF0E2148.toInt(),
            bannerRightColorInt = 0xFF19396E.toInt(),
            pillFillColorInt = 0xCC18467A.toInt(),
            badgeText = "ISHA",
            subtitleText = "Night Prayer"
        )
    }

    fun resolvePrayer(prayerEnumName: String?, fallbackPrayerName: String?): PrayerName {
        if (!prayerEnumName.isNullOrBlank()) {
            runCatching { PrayerName.valueOf(prayerEnumName) }.getOrNull()?.let { return it }
        }
        if (!fallbackPrayerName.isNullOrBlank()) {
            PrayerName.entries.firstOrNull {
                it.displayName.equals(fallbackPrayerName.trim(), ignoreCase = true) ||
                    it.name.equals(fallbackPrayerName.trim(), ignoreCase = true)
            }?.let { return it }
        }
        return PrayerName.DHUHR
    }

    /**
     * Renders the prayer-specific colored vector illustration as a crisp rounded Bitmap
     * suitable for Android's notification large icon on the right side.
     */
    fun renderLargeIconBitmap(
        context: Context,
        prayer: PrayerName,
        sizePx: Int = 192
    ): Bitmap? {
        val safeSize = sizePx.coerceIn(64, 512)
        val theme = themeFor(prayer)
        return runCatching {
            val drawable = ContextCompat.getDrawable(context, theme.illustrationResId)?.mutate()
                ?: return null
            val output = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val cornerRadius = safeSize * 0.22f
            val clipPath = Path().apply {
                addRoundRect(
                    RectF(0f, 0f, safeSize.toFloat(), safeSize.toFloat()),
                    cornerRadius,
                    cornerRadius,
                    Path.Direction.CW
                )
            }
            canvas.save()
            canvas.clipPath(clipPath)
            drawable.setBounds(0, 0, safeSize, safeSize)
            drawable.draw(canvas)
            canvas.restore()

            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (safeSize * 0.018f).coerceAtLeast(2f)
                color = Color.argb(72, 255, 255, 255)
            }
            val inset = borderPaint.strokeWidth / 2f
            canvas.drawRoundRect(
                RectF(inset, inset, safeSize - inset, safeSize - inset),
                cornerRadius,
                cornerRadius,
                borderPaint
            )
            output
        }.getOrNull()
    }

    /**
     * Renders a panoramic scenic banner for BigPictureStyle expanded notifications,
     * blending the prayer's custom Islamic vector illustration with its sky palette
     * and prayer badge while avoiding duplicated text or emojis.
     */
    fun renderExpandedBannerBitmap(
        context: Context,
        prayer: PrayerName,
        prayerTimeText: String,
        widthPx: Int = 900,
        heightPx: Int = 360
    ): Bitmap? {
        val w = widthPx.coerceIn(360, 1200)
        val h = heightPx.coerceIn(180, 600)
        val theme = themeFor(prayer)
        return runCatching {
            val drawable = ContextCompat.getDrawable(context, theme.illustrationResId)?.mutate()
                ?: return null
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            // 1. Wide scenic gradient backdrop matching the prayer's sky palette
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f,
                    0f,
                    w.toFloat(),
                    h.toFloat(),
                    intArrayOf(
                        theme.bannerLeftColorInt,
                        theme.bannerMidColorInt,
                        theme.bannerRightColorInt
                    ),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

            // 2. Render mosque illustration on the right side with seamless left feather blend
            val artSize = h
            val artBitmap = Bitmap.createBitmap(artSize, artSize, Bitmap.Config.ARGB_8888)
            val artCanvas = Canvas(artBitmap)
            drawable.setBounds(0, 0, artSize, artSize)
            drawable.draw(artCanvas)

            val fadeMaskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                shader = LinearGradient(
                    0f,
                    0f,
                    artSize * 0.36f,
                    0f,
                    Color.TRANSPARENT,
                    Color.WHITE,
                    Shader.TileMode.CLAMP
                )
            }
            artCanvas.drawRect(0f, 0f, artSize.toFloat(), artSize.toFloat(), fadeMaskPaint)
            canvas.drawBitmap(artBitmap, (w - artSize).toFloat(), 0f, null)
            artBitmap.recycle()

            // 3. Subtle warm atmospheric left vignette for high contrast across light & dark themes
            val leftScrim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f,
                    0f,
                    w * 0.62f,
                    0f,
                    Color.argb(120, 6, 12, 24),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, w * 0.62f, h.toFloat(), leftScrim)

            // 4. Prayer theme badge pill on left (no emojis, crisp typographic hierarchy)
            val padStart = w * 0.06f
            val pillTop = h * 0.18f
            val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = h * 0.088f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                letterSpacing = 0.10f
            }
            val badgeWidth = pillTextPaint.measureText(theme.badgeText)
            val pillHPad = h * 0.085f
            val pillHeight = h * 0.185f
            val pillRect = RectF(
                padStart,
                pillTop,
                padStart + badgeWidth + pillHPad * 2f,
                pillTop + pillHeight
            )
            val pillFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.pillFillColorInt
                style = Paint.Style.FILL
            }
            val pillStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(110, 255, 255, 255)
                style = Paint.Style.STROKE
                strokeWidth = (h * 0.006f).coerceAtLeast(1.5f)
            }
            canvas.drawRoundRect(pillRect, pillHeight / 2f, pillHeight / 2f, pillFillPaint)
            canvas.drawRoundRect(pillRect, pillHeight / 2f, pillHeight / 2f, pillStrokePaint)

            val pillFontMetrics = pillTextPaint.fontMetrics
            val pillBaseline = pillRect.centerY() - (pillFontMetrics.ascent + pillFontMetrics.descent) / 2f
            canvas.drawText(theme.badgeText, padStart + pillHPad, pillBaseline, pillTextPaint)

            // 5. Prominent prayer time & serene subtitle
            val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = h * 0.21f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val safeTime = prayerTimeText.ifBlank { theme.prayer.displayName }
            val timeY = pillRect.bottom + h * 0.24f
            canvas.drawText(safeTime, padStart, timeY, timePaint)

            val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(215, 240, 244, 255)
                textSize = h * 0.095f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            canvas.drawText(theme.subtitleText, padStart, timeY + h * 0.145f, subtitlePaint)

            bitmap
        }.getOrNull()
    }
}
