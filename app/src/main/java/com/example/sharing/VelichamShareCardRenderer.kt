package com.example.sharing

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.DrawableCompat
import com.example.R
import com.example.domain.model.TranslationLanguage
import com.example.localization.AppLocaleManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

data class RenderedShareCard(
    val bitmap: Bitmap,
    val widthPx: Int,
    val heightPx: Int,
    val contentBottomY: Int,
    val footerTopY: Int,
    val includedCategory: Boolean,
    val includedTitle: Boolean,
    val includedArabic: Boolean,
    val includedTransliteration: Boolean,
    val includedReference: Boolean,
    val includedSourceDetail: Boolean,
    val arabicLineCount: Int,
    val translationLineCounts: Map<TranslationLanguage, Int>,
    val includedLanguages: List<TranslationLanguage>,
    val renderedTitle: String,
    val renderedTranslationHeadings: List<String>,
    val badgeBounds: RectF? = null,
    val badgeIntrinsicRatio: Float = 0f
)

data class EncodedShareCardPng(
    val pngBytes: ByteArray,
    val widthPx: Int,
    val heightPx: Int,
    val contentBottomY: Int,
    val footerTopY: Int,
    val includedLanguages: List<TranslationLanguage>
)

data class ExportedShareImage(
    val file: File,
    val contentUri: Uri,
    val displayName: String,
    val widthPx: Int,
    val heightPx: Int,
    val contentBottomY: Int,
    val footerTopY: Int,
    val byteCount: Int
)

data class SavedGalleryImage(
    val displayName: String,
    val relativePath: String,
    val contentUri: Uri?,
    val legacyFilePath: String?,
    val widthPx: Int,
    val heightPx: Int,
    val contentBottomY: Int,
    val footerTopY: Int,
    val byteCount: Int
)

private data class MeasuredShareTranslationBlock(
    val language: TranslationLanguage,
    val headingText: String,
    val labelLayout: StaticLayout,
    val bodyLayout: StaticLayout
)

/**
 * Reusable offline portrait PNG card renderer and exporter for all shareable VELICHAM content
 * (Quran verses, Hadith, Duas, Adhkar, and Daily Reflections).
 *
 * Uses one consistent emerald-and-gold design:
 * - 1080px-wide dynamic portrait canvas (adapts cleanly to short and long passages)
 * - Deep emerald background with subtle gold depth glow and thin gold frame
 * - Strict RTL Arabic typography with preserved diacritics and comfortable, slightly tighter spacing
 * - Multi-script shaping for Malayalam, Tamil, Telugu, Kannada, Hindi, Bengali, Urdu, Arabic, and Latin
 * - Consistent footer with VELICHAM crescent logo on the left and official unmodified Google Play badge on the right
 * - Identical PNG byte pipeline shared by both "Share as Image" and "Save Image" (Pictures/Velicham)
 */
object VelichamShareCardRenderer {

    const val CARD_WIDTH_PX = 1080
    const val MIN_CARD_HEIGHT_PX = 1350
    const val GALLERY_SUBFOLDER = "Velicham"
    val GALLERY_RELATIVE_PATH: String = "${Environment.DIRECTORY_PICTURES}/$GALLERY_SUBFOLDER"

    private const val SHARED_CACHE_DIR = "shared_cards"
    private const val MAX_CACHED_SHARE_FILES = 12
    private val uniqueSaveCounter = AtomicInteger(0)

    // VELICHAM brand colors (matched to the emerald-and-gold reference card)
    val COLOR_BG_TOP = Color.parseColor("#051F17")
    val COLOR_BG_MID = Color.parseColor("#0A3D2E")
    val COLOR_BG_BOTTOM = Color.parseColor("#06261D")
    val COLOR_WARM_GOLD = Color.parseColor("#D4AF37")
    val COLOR_WARM_GOLD_BRIGHT = Color.parseColor("#E7C96B")
    val COLOR_CREAM_TEXT = Color.parseColor("#FAF6EE")
    val COLOR_CREAM_BODY = Color.parseColor("#F0FAF6EE")
    val COLOR_CREAM_MUTED = Color.parseColor("#B8FAF6EE")
    val COLOR_TRANSLITERATION = Color.parseColor("#D8E7C96B")
    val COLOR_ARABIC_PANEL_FILL = Color.parseColor("#4D0D4A38")
    val COLOR_ARABIC_PANEL_STROKE = Color.parseColor("#5AD4AF37")
    val COLOR_PILL_FILL = Color.parseColor("#2ED4AF37")
    val COLOR_PILL_STROKE = Color.parseColor("#73E7C96B")

    fun renderCardBitmap(
        context: Context,
        content: VelichamShareContent
    ): RenderedShareCard {
        val outerFrameMargin = 42f
        val horizontalPadding = 92f
        val contentWidth = (CARD_WIDTH_PX - horizontalPadding * 2f).roundToInt()

        val categoryRaw = content.categoryLabel.trim()
        val titleText = content.title.trim()
        val arabicText = content.arabicText.trim()
        val transliterationText = content.transliteration.trim()
        val orderedTranslations = content.visibleTranslations.filter { it.text.isNotBlank() }
        val sourceRefText = content.sourceReference.trim()
        val sourceDetailText = content.sourceDetail.trim()
        val footerSubtitleText = content.footerSubtitle.trim()

        val arabicFont = loadTypeface(context, R.font.amiri_quran, Typeface.SERIF)
        val displayFont = loadTypeface(context, R.font.playfair_display, Typeface.SERIF)
        val sansFont = loadTypeface(context, R.font.plus_jakarta_sans, Typeface.SANS_SERIF)
        val systemScriptFont = Typeface.SANS_SERIF
        val uiUsesSystemScript = content.appLanguage.requiresSystemScriptTypeface

        // Adaptive typography sized for crisp readability across short and long passages
        val arabicLength = arabicText.length
        val arabicTextSize = when {
            arabicLength > 340 -> 40f
            arabicLength > 240 -> 43f
            arabicLength > 150 -> 47f
            else -> 52f
        }
        val combinedTranslationLen = orderedTranslations.sumOf { it.text.length } + transliterationText.length
        val latinBodyTextSize = if (combinedTranslationLen > 620) 29.5f else 32.5f
        val complexScriptTextSize = if (combinedTranslationLen > 620) 28f else 30.5f

        val titleUsesComplexScript = uiUsesSystemScript || ShareLocalizationHelper.containsNonLatinScript(titleText)
        val titleTextSize = when {
            titleUsesComplexScript && titleText.length > 36 -> 36f
            titleUsesComplexScript -> 40f
            titleText.length > 44 -> 44f
            else -> 49f
        }

        // Paints
        val categoryUsesComplex = uiUsesSystemScript || ShareLocalizationHelper.containsNonLatinScript(categoryRaw)
        val categoryPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_WARM_GOLD_BRIGHT
            textSize = if (categoryUsesComplex) 22f else 21.5f
            typeface = Typeface.create(if (categoryUsesComplex) systemScriptFont else sansFont, Typeface.BOLD)
            letterSpacing = if (categoryUsesComplex) 0.02f else 0.14f
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CREAM_TEXT
            textSize = titleTextSize
            typeface = Typeface.create(if (titleUsesComplexScript) systemScriptFont else displayFont, Typeface.BOLD)
        }
        val arabicPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CREAM_TEXT
            textSize = arabicTextSize
            typeface = arabicFont
        }
        val transliterationPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TRANSLITERATION
            textSize = if (combinedTranslationLen > 620) 25.5f else 27.5f
            typeface = Typeface.create(sansFont, Typeface.ITALIC)
        }
        val refUsesComplex = ShareLocalizationHelper.containsNonLatinScript(sourceRefText)
        val refTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_WARM_GOLD_BRIGHT
            textSize = 27.5f
            typeface = Typeface.create(if (refUsesComplex) systemScriptFont else sansFont, Typeface.BOLD)
        }
        val detailUsesComplex = ShareLocalizationHelper.containsNonLatinScript(sourceDetailText)
        val refDetailPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CREAM_MUTED
            textSize = 23f
            typeface = if (detailUsesComplex) systemScriptFont else sansFont
        }
        val footerBrandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CREAM_TEXT
            textSize = 33f
            typeface = Typeface.create(displayFont, Typeface.BOLD)
            letterSpacing = 0.13f
        }
        val footerSubUsesComplex = uiUsesSystemScript || ShareLocalizationHelper.containsNonLatinScript(footerSubtitleText)
        val footerSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CREAM_MUTED
            textSize = 18.5f
            typeface = if (footerSubUsesComplex) systemScriptFont else sansFont
        }

        // Measure optional category pill
        val categoryLabel = if (categoryRaw.isEmpty()) {
            ""
        } else if (categoryUsesComplex) {
            categoryRaw
        } else {
            categoryRaw.uppercase(Locale.ROOT)
        }
        val categoryPillHeight = if (categoryLabel.isNotEmpty()) 52f else 0f
        val categoryTextWidth = if (categoryLabel.isNotEmpty()) categoryPaint.measureText(categoryLabel) else 0f
        val categoryPillWidth = if (categoryLabel.isNotEmpty()) {
            (categoryTextWidth + 54f).coerceAtMost(contentWidth.toFloat())
        } else {
            0f
        }

        // Measure optional title
        val titleLayout = if (titleText.isNotEmpty()) {
            val titleMult = if (titleUsesComplexScript) 1.24f else 1.18f
            if (content.appLanguage.isRtl && titleUsesComplexScript) {
                buildRtlLayout(titleText, titlePaint, contentWidth, lineSpacingMult = titleMult)
            } else {
                buildLtrLayout(titleText, titlePaint, contentWidth, lineSpacingMult = titleMult)
            }
        } else {
            null
        }

        // Measure Arabic RTL panel with comfortable, slightly tighter line spacing (1.08f)
        // and generous vertical padding so top/bottom diacritics and the final line are never clipped.
        val arabicPanelPadX = 36f
        val arabicPanelPadTop = 34f
        val arabicPanelPadBottom = 40f
        val arabicInnerWidth = (contentWidth - arabicPanelPadX * 2f).roundToInt()
        val arabicLayout = if (arabicText.isNotEmpty()) {
            buildRtlLayout(arabicText, arabicPaint, arabicInnerWidth, lineSpacingMult = 1.08f)
        } else {
            null
        }
        val arabicPanelHeight = arabicLayout?.let {
            arabicPanelPadTop + it.height + arabicPanelPadBottom
        } ?: 0f

        // Measure optional transliteration (e.g., Duas / Adhkar)
        val transliterationLayout = if (transliterationText.isNotEmpty()) {
            buildLtrLayout(transliterationText, transliterationPaint, contentWidth, lineSpacingMult = 1.32f)
        } else {
            null
        }

        // Measure visible translations
        val measuredTranslations = orderedTranslations.map { tr ->
            val headingText = ShareLocalizationHelper.resolveMeaningHeading(
                context = context,
                translationLanguage = tr.language,
                appLanguage = content.appLanguage
            )
            val labelUsesComplex = uiUsesSystemScript ||
                tr.language.requiresSystemScriptTypeface ||
                ShareLocalizationHelper.containsNonLatinScript(headingText)
            val sectionLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_WARM_GOLD_BRIGHT
                textSize = 21.5f
                typeface = Typeface.create(
                    if (labelUsesComplex) systemScriptFont else sansFont,
                    Typeface.BOLD
                )
                letterSpacing = if (labelUsesComplex) 0.02f else 0.14f
            }
            val bodyUsesComplex = tr.language.requiresSystemScriptTypeface ||
                ShareLocalizationHelper.containsNonLatinScript(tr.text)
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_CREAM_BODY
                textSize = if (bodyUsesComplex) complexScriptTextSize else latinBodyTextSize
                typeface = if (bodyUsesComplex) systemScriptFont else sansFont
            }
            val labelLayout = if (content.appLanguage.isRtl) {
                buildRtlLayout(headingText, sectionLabelPaint, contentWidth, lineSpacingMult = 1.15f)
            } else {
                buildLtrLayout(headingText, sectionLabelPaint, contentWidth, lineSpacingMult = 1.15f)
            }
            val lineMult = if (bodyUsesComplex) 1.46f else 1.36f
            val bodyLayout = if (tr.language.isRtl) {
                buildRtlLayout(tr.text, bodyPaint, contentWidth, lineSpacingMult = lineMult)
            } else {
                buildLtrLayout(tr.text, bodyPaint, contentWidth, lineSpacingMult = lineMult)
            }
            MeasuredShareTranslationBlock(
                language = tr.language,
                headingText = headingText,
                labelLayout = labelLayout,
                bodyLayout = bodyLayout
            )
        }

        // Measure optional source reference & narrator/attribution
        val refTitleLayout = if (sourceRefText.isNotEmpty()) {
            buildLtrLayout(sourceRefText, refTitlePaint, contentWidth, lineSpacingMult = 1.24f)
        } else {
            null
        }
        val refDetailLayout = if (sourceDetailText.isNotEmpty()) {
            buildLtrLayout(sourceDetailText, refDetailPaint, contentWidth, lineSpacingMult = 1.32f)
        } else {
            null
        }

        // Compute dynamic vertical metrics — omit empty fields AND their spacing!
        val topPadding = 92f
        val bottomPadding = 82f
        val footerSectionHeight = 114f
        val minGapBeforeFooter = 54f

        var measuredContentHeight = topPadding
        var hasDrawnSection = false

        if (categoryLabel.isNotEmpty()) {
            measuredContentHeight += categoryPillHeight
            hasDrawnSection = true
        }
        if (titleLayout != null) {
            if (hasDrawnSection) measuredContentHeight += 28f
            measuredContentHeight += titleLayout.height
            hasDrawnSection = true
        }
        if (arabicLayout != null) {
            if (hasDrawnSection) measuredContentHeight += 38f
            measuredContentHeight += arabicPanelHeight
            hasDrawnSection = true
        }
        if (transliterationLayout != null) {
            if (hasDrawnSection) measuredContentHeight += 30f
            measuredContentHeight += transliterationLayout.height
            hasDrawnSection = true
        }
        measuredTranslations.forEachIndexed { index, block ->
            if (hasDrawnSection) measuredContentHeight += if (index == 0) 38f else 34f
            measuredContentHeight += block.labelLayout.height + 12f + block.bodyLayout.height
            hasDrawnSection = true
        }
        if (refTitleLayout != null || refDetailLayout != null) {
            if (hasDrawnSection) measuredContentHeight += 44f
            if (refTitleLayout != null) {
                measuredContentHeight += refTitleLayout.height
            }
            if (refDetailLayout != null) {
                if (refTitleLayout != null) measuredContentHeight += 10f
                measuredContentHeight += refDetailLayout.height
            }
        }

        val requiredHeight = ceil(
            measuredContentHeight + minGapBeforeFooter + footerSectionHeight + bottomPadding
        ).toInt()
        val finalHeight = max(MIN_CARD_HEIGHT_PX, requiredHeight)
        val extraVerticalSpace = (finalHeight - requiredHeight).coerceAtLeast(0).toFloat()
        val contentTopOffset = topPadding + (extraVerticalSpace * 0.40f)

        val bitmap = Bitmap.createBitmap(CARD_WIDTH_PX, finalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1. Deep-emerald gradient background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                CARD_WIDTH_PX * 0.45f,
                finalHeight.toFloat(),
                intArrayOf(COLOR_BG_TOP, COLOR_BG_MID, COLOR_BG_BOTTOM),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, CARD_WIDTH_PX.toFloat(), finalHeight.toFloat(), bgPaint)

        // Subtle warm-gold radial depth highlights
        val topGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                CARD_WIDTH_PX * 0.88f,
                finalHeight * 0.10f,
                CARD_WIDTH_PX * 0.56f,
                intArrayOf(Color.argb(34, 212, 175, 55), Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, CARD_WIDTH_PX.toFloat(), finalHeight.toFloat(), topGlowPaint)

        val bottomGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                CARD_WIDTH_PX * 0.14f,
                finalHeight * 0.90f,
                CARD_WIDTH_PX * 0.48f,
                intArrayOf(Color.argb(24, 212, 175, 55), Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, CARD_WIDTH_PX.toFloat(), finalHeight.toFloat(), bottomGlowPaint)

        // 2. Thin warm-gold outer + subtle inner hairline frame
        val outerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.argb(120, 212, 175, 55)
        }
        val outerRect = RectF(
            outerFrameMargin,
            outerFrameMargin,
            CARD_WIDTH_PX - outerFrameMargin,
            finalHeight - outerFrameMargin
        )
        canvas.drawRoundRect(outerRect, 34f, 34f, outerBorderPaint)

        val innerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
            color = Color.argb(46, 231, 201, 107)
        }
        val innerRect = RectF(
            outerFrameMargin + 11f,
            outerFrameMargin + 11f,
            CARD_WIDTH_PX - outerFrameMargin - 11f,
            finalHeight - outerFrameMargin - 11f
        )
        canvas.drawRoundRect(innerRect, 26f, 26f, innerBorderPaint)

        // 3. Draw non-empty content sections sequentially
        var cursorY = contentTopOffset
        var drawnAny = false

        if (categoryLabel.isNotEmpty()) {
            val pillRect = RectF(
                horizontalPadding,
                cursorY,
                horizontalPadding + categoryPillWidth,
                cursorY + categoryPillHeight
            )
            val pillFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = COLOR_PILL_FILL
            }
            val pillStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.5f
                color = COLOR_PILL_STROKE
            }
            canvas.drawRoundRect(pillRect, categoryPillHeight / 2f, categoryPillHeight / 2f, pillFillPaint)
            canvas.drawRoundRect(pillRect, categoryPillHeight / 2f, categoryPillHeight / 2f, pillStrokePaint)
            val catFm = categoryPaint.fontMetrics
            val catBaselineY = pillRect.centerY() - (catFm.ascent + catFm.descent) / 2f
            canvas.drawText(categoryLabel, pillRect.left + 27f, catBaselineY, categoryPaint)
            cursorY += categoryPillHeight
            drawnAny = true
        }

        if (titleLayout != null) {
            if (drawnAny) cursorY += 28f
            drawLayout(canvas, titleLayout, horizontalPadding, cursorY)
            cursorY += titleLayout.height
            drawnAny = true
        }

        if (arabicLayout != null) {
            if (drawnAny) cursorY += 38f
            val panelRect = RectF(
                horizontalPadding,
                cursorY,
                horizontalPadding + contentWidth,
                cursorY + arabicPanelHeight
            )
            val panelFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = COLOR_ARABIC_PANEL_FILL
            }
            val panelStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.5f
                color = COLOR_ARABIC_PANEL_STROKE
            }
            canvas.drawRoundRect(panelRect, 26f, 26f, panelFill)
            canvas.drawRoundRect(panelRect, 26f, 26f, panelStroke)

            drawLayout(
                canvas = canvas,
                layout = arabicLayout,
                x = horizontalPadding + arabicPanelPadX,
                y = cursorY + arabicPanelPadTop
            )
            cursorY += arabicPanelHeight
            drawnAny = true
        }

        if (transliterationLayout != null) {
            if (drawnAny) cursorY += 30f
            drawLayout(canvas, transliterationLayout, horizontalPadding, cursorY)
            cursorY += transliterationLayout.height
            drawnAny = true
        }

        measuredTranslations.forEachIndexed { index, block ->
            if (drawnAny) cursorY += if (index == 0) 38f else 34f
            drawLayout(canvas, block.labelLayout, horizontalPadding, cursorY)
            cursorY += block.labelLayout.height + 12f
            drawLayout(canvas, block.bodyLayout, horizontalPadding, cursorY)
            cursorY += block.bodyLayout.height
            drawnAny = true
        }

        if (refTitleLayout != null || refDetailLayout != null) {
            if (drawnAny) {
                cursorY += 26f
                drawGoldAccentDivider(canvas, horizontalPadding, cursorY, contentWidth.toFloat())
                cursorY += 18f
            }
            if (refTitleLayout != null) {
                drawLayout(canvas, refTitleLayout, horizontalPadding, cursorY)
                cursorY += refTitleLayout.height
            }
            if (refDetailLayout != null) {
                if (refTitleLayout != null) cursorY += 10f
                drawLayout(canvas, refDetailLayout, horizontalPadding, cursorY)
                cursorY += refDetailLayout.height
            }
        }

        val contentBottomY = ceil(cursorY).toInt()

        // 4. Consistent Footer: Left = VELICHAM crescent logo + wordmark, Right = Official unmodified Google Play badge
        val footerTopY = (finalHeight - bottomPadding - footerSectionHeight).roundToInt()
        drawFooterDivider(canvas, horizontalPadding, footerTopY.toFloat(), contentWidth.toFloat())

        val footerCenterY = footerTopY + 26f + (footerSectionHeight - 26f) / 2f

        // Left: VELICHAM crescent logo in warm gold (#E7C96B)
        val emblemSize = 48
        val emblemLeft = horizontalPadding.roundToInt()
        val emblemTop = (footerCenterY - emblemSize / 2f).roundToInt()
        val emblemDrawable = ContextCompat.getDrawable(context, R.drawable.ic_notif_velicham)?.mutate()
        if (emblemDrawable != null) {
            DrawableCompat.setTint(emblemDrawable, COLOR_WARM_GOLD_BRIGHT)
            emblemDrawable.setBounds(
                emblemLeft,
                emblemTop,
                emblemLeft + emblemSize,
                emblemTop + emblemSize
            )
            emblemDrawable.draw(canvas)
        }

        val brandTextX = horizontalPadding + emblemSize + 18f
        val brandFm = footerBrandPaint.fontMetrics
        val brandHeight = brandFm.descent - brandFm.ascent
        if (footerSubtitleText.isNotEmpty()) {
            val subFm = footerSubPaint.fontMetrics
            val subHeight = subFm.descent - subFm.ascent
            val textStackTop = footerCenterY - (brandHeight + 2f + subHeight) / 2f
            canvas.drawText("VELICHAM", brandTextX, textStackTop - brandFm.ascent, footerBrandPaint)
            canvas.drawText(
                footerSubtitleText,
                brandTextX,
                textStackTop + brandHeight + 2f - subFm.ascent,
                footerSubPaint
            )
        } else {
            val singleBaseline = footerCenterY - (brandFm.ascent + brandFm.descent) / 2f
            canvas.drawText("VELICHAM", brandTextX, singleBaseline, footerBrandPaint)
        }

        // Right: Official unmodified Google Play badge (Google Partner Marketing Hub PNG)
        // Decoded at native pixels without density scaling, tinting, cropping, or aspect-ratio distortion.
        val localizedBadgeResources = AppLocaleManager
            .createLocalizedContext(context, content.appLanguage)
            .resources
        val badgeDecodeOptions = BitmapFactory.Options().apply {
            inScaled = false
        }
        val playBadgeBitmap = BitmapFactory.decodeResource(
            localizedBadgeResources,
            R.drawable.ic_google_play_badge,
            badgeDecodeOptions
        )
        var drawnBadgeBounds: RectF? = null
        var badgeIntrinsicRatio = 0f
        if (playBadgeBitmap != null && playBadgeBitmap.width > 0 && playBadgeBitmap.height > 0) {
            try {
                badgeIntrinsicRatio = playBadgeBitmap.width.toFloat() / playBadgeBitmap.height.toFloat()
                val brandTextWidth = max(
                    footerBrandPaint.measureText("VELICHAM"),
                    if (footerSubtitleText.isNotEmpty()) footerSubPaint.measureText(footerSubtitleText) else 0f
                )
                val brandRight = brandTextX + brandTextWidth
                val badgeRight = CARD_WIDTH_PX - horizontalPadding
                val maxBadgeWidth = (badgeRight - (brandRight + 28f)).coerceAtLeast(160f)

                var drawHeight = 76f
                var drawWidth = drawHeight * badgeIntrinsicRatio
                if (drawWidth > maxBadgeWidth) {
                    val uniformScale = maxBadgeWidth / drawWidth
                    drawWidth *= uniformScale
                    drawHeight *= uniformScale
                }

                val destRect = RectF(
                    badgeRight - drawWidth,
                    footerCenterY - drawHeight / 2f,
                    badgeRight,
                    footerCenterY + drawHeight / 2f
                )
                val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                canvas.drawBitmap(playBadgeBitmap, null, destRect, badgePaint)
                drawnBadgeBounds = destRect
            } finally {
                playBadgeBitmap.recycle()
            }
        }

        return RenderedShareCard(
            bitmap = bitmap,
            widthPx = CARD_WIDTH_PX,
            heightPx = finalHeight,
            contentBottomY = contentBottomY,
            footerTopY = footerTopY,
            includedCategory = categoryLabel.isNotEmpty(),
            includedTitle = titleLayout != null,
            includedArabic = arabicLayout != null,
            includedTransliteration = transliterationLayout != null,
            includedReference = refTitleLayout != null,
            includedSourceDetail = refDetailLayout != null,
            arabicLineCount = arabicLayout?.lineCount ?: 0,
            translationLineCounts = measuredTranslations.associate { it.language to it.bodyLayout.lineCount },
            includedLanguages = orderedTranslations.map { it.language },
            renderedTitle = titleText,
            renderedTranslationHeadings = measuredTranslations.map { it.headingText },
            badgeBounds = drawnBadgeBounds,
            badgeIntrinsicRatio = badgeIntrinsicRatio
        )
    }

    /**
     * Single PNG encoding pipeline used identically by both "Share as Image" and "Save Image"
     * so shared images and gallery-saved images are byte-for-byte identical.
     */
    fun encodeCardToPngBytes(
        context: Context,
        content: VelichamShareContent
    ): EncodedShareCardPng {
        val rendered = renderCardBitmap(context, content)
        return try {
            val baos = ByteArrayOutputStream()
            check(rendered.bitmap.compress(Bitmap.CompressFormat.PNG, 100, baos)) {
                "Failed to encode VELICHAM share card PNG."
            }
            EncodedShareCardPng(
                pngBytes = baos.toByteArray(),
                widthPx = rendered.widthPx,
                heightPx = rendered.heightPx,
                contentBottomY = rendered.contentBottomY,
                footerTopY = rendered.footerTopY,
                includedLanguages = rendered.includedLanguages
            )
        } finally {
            rendered.bitmap.recycle()
        }
    }

    /**
     * Builds a descriptive, filesystem-safe filename based on the content type and reference/title,
     * with a timestamp + monotonic unique suffix so repeated saves never collide.
     */
    fun buildDescriptiveFilename(
        content: VelichamShareContent,
        timestampMillis: Long = System.currentTimeMillis()
    ): String {
        val prefix = content.contentType.filenamePrefix
        val rawSlugSource = content.sourceReference.ifBlank {
            content.title.ifBlank { content.id }
        }
        val slug = rawSlugSource
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(42)
            .ifBlank { content.id.replace(Regex("[^a-zA-Z0-9_-]"), "_").lowercase(Locale.ROOT).take(32) }
            .ifBlank { "card" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timestampMillis))
        val seq = uniqueSaveCounter.incrementAndGet() and 0xFFFF
        return "velicham_${prefix}_${slug}_${stamp}_${String.format(Locale.US, "%04x", seq)}.png"
    }

    /**
     * Exports the card PNG to app cache and returns a FileProvider content URI for Android Sharesheet.
     */
    suspend fun exportToCachePng(
        context: Context,
        content: VelichamShareContent,
        cacheSubdir: String = SHARED_CACHE_DIR,
        customFileName: String? = null
    ): ExportedShareImage = withContext(Dispatchers.IO) {
        val encoded = encodeCardToPngBytes(context, content)
        val cacheDir = File(context.cacheDir, cacheSubdir).apply { mkdirs() }
        pruneOldCacheFiles(cacheDir)

        val displayName = customFileName ?: buildDescriptiveFilename(content)
        val outFile = File(cacheDir, displayName)

        try {
            FileOutputStream(outFile).use { stream ->
                stream.write(encoded.pngBytes)
                stream.flush()
            }
        } catch (t: Throwable) {
            runCatching { outFile.delete() }
            throw t
        }

        val authority = "${context.packageName}.fileprovider"
        val contentUri: Uri = FileProvider.getUriForFile(context, authority, outFile)

        ExportedShareImage(
            file = outFile,
            contentUri = contentUri,
            displayName = displayName,
            widthPx = encoded.widthPx,
            heightPx = encoded.heightPx,
            contentBottomY = encoded.contentBottomY,
            footerTopY = encoded.footerTopY,
            byteCount = encoded.pngBytes.size
        )
    }

    /**
     * Saves the identical PNG card to the device gallery under Pictures/Velicham:
     * - Android 10+ (API 29+): uses permissionless MediaStore with IS_PENDING atomic write and failure cleanup.
     * - Android 7-9 (API 24-28): writes to Environment.DIRECTORY_PICTURES/Velicham, registers via
     *   MediaScannerConnection, and deletes any incomplete file if writing fails.
     */
    suspend fun saveToGallery(
        context: Context,
        content: VelichamShareContent,
        legacyBasePicturesDirOverride: File? = null
    ): SavedGalleryImage = withContext(Dispatchers.IO) {
        val encoded = encodeCardToPngBytes(context, content)
        val displayName = buildDescriptiveFilename(content)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && legacyBasePicturesDirOverride == null) {
            saveViaMediaStoreApi29Plus(context, encoded, displayName)
        } else {
            saveViaLegacyPicturesDirectory(context, encoded, displayName, legacyBasePicturesDirOverride)
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun saveViaMediaStoreApi29Plus(
        context: Context,
        encoded: EncodedShareCardPng,
        displayName: String
    ): SavedGalleryImage {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, GALLERY_RELATIVE_PATH)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }

        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val itemUri = resolver.insert(collection, values)
            ?: throw IOException("Unable to create MediaStore gallery entry for $displayName.")

        try {
            val stream = resolver.openOutputStream(itemUri)
                ?: throw IOException("Unable to open gallery output stream for $displayName.")
            stream.use { out ->
                out.write(encoded.pngBytes)
                out.flush()
            }
            val finalizeValues = ContentValues().apply {
                put(MediaStore.Images.Media.IS_PENDING, 0)
            }
            resolver.update(itemUri, finalizeValues, null, null)
        } catch (t: Throwable) {
            runCatching { resolver.delete(itemUri, null, null) }
            throw t
        }

        return SavedGalleryImage(
            displayName = displayName,
            relativePath = GALLERY_RELATIVE_PATH,
            contentUri = itemUri,
            legacyFilePath = null,
            widthPx = encoded.widthPx,
            heightPx = encoded.heightPx,
            contentBottomY = encoded.contentBottomY,
            footerTopY = encoded.footerTopY,
            byteCount = encoded.pngBytes.size
        )
    }

    @Suppress("DEPRECATION")
    private fun saveViaLegacyPicturesDirectory(
        context: Context,
        encoded: EncodedShareCardPng,
        displayName: String,
        legacyBasePicturesDirOverride: File?
    ): SavedGalleryImage {
        val picturesRoot = legacyBasePicturesDirOverride
            ?: Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        val velichamDir = File(picturesRoot, GALLERY_SUBFOLDER)
        if (!velichamDir.exists() && !velichamDir.mkdirs()) {
            throw IOException("Unable to create gallery directory ${velichamDir.absolutePath}.")
        }

        val outFile = File(velichamDir, displayName)
        try {
            FileOutputStream(outFile).use { stream ->
                stream.write(encoded.pngBytes)
                stream.flush()
            }
        } catch (t: Throwable) {
            runCatching { if (outFile.exists()) outFile.delete() }
            throw t
        }

        runCatching {
            MediaScannerConnection.scanFile(
                context,
                arrayOf(outFile.absolutePath),
                arrayOf("image/png"),
                null
            )
        }

        return SavedGalleryImage(
            displayName = displayName,
            relativePath = GALLERY_RELATIVE_PATH,
            contentUri = Uri.fromFile(outFile),
            legacyFilePath = outFile.absolutePath,
            widthPx = encoded.widthPx,
            heightPx = encoded.heightPx,
            contentBottomY = encoded.contentBottomY,
            footerTopY = encoded.footerTopY,
            byteCount = encoded.pngBytes.size
        )
    }

    private fun pruneOldCacheFiles(dir: File) {
        val existing = dir.listFiles()
            ?.filter { it.isFile && it.extension.equals("png", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        if (existing.size >= MAX_CACHED_SHARE_FILES) {
            existing.drop(MAX_CACHED_SHARE_FILES - 1).forEach { it.delete() }
        }
    }

    private fun loadTypeface(context: Context, fontResId: Int, fallback: Typeface): Typeface {
        return runCatching { ResourcesCompat.getFont(context, fontResId) }.getOrNull() ?: fallback
    }

    private fun buildLtrLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        lineSpacingMult: Float
    ): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.LTR)
            .setLineSpacing(0f, lineSpacingMult)
            .setIncludePad(true)
            .build()
    }

    private fun buildRtlLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        lineSpacingMult: Float
    ): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setLineSpacing(0f, lineSpacingMult)
            .setIncludePad(true)
            .build()
    }

    private fun drawLayout(canvas: Canvas, layout: StaticLayout, x: Float, y: Float) {
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawGoldAccentDivider(canvas: Canvas, x: Float, y: Float, width: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 2f
            shader = LinearGradient(
                x,
                y,
                x + width,
                y,
                intArrayOf(
                    Color.argb(180, 212, 175, 55),
                    Color.argb(90, 231, 201, 107),
                    Color.argb(20, 212, 175, 55)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawLine(x, y, x + width, y, paint)
    }

    private fun drawFooterDivider(canvas: Canvas, x: Float, y: Float, width: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 1.5f
            color = Color.argb(56, 250, 246, 238)
        }
        canvas.drawLine(x, y, x + width, y, paint)
    }
}
