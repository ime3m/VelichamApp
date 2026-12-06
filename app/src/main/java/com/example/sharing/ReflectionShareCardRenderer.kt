package com.example.sharing

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.example.domain.model.DailyIslamicReminder
import com.example.domain.model.TranslationLanguage
import com.example.domain.model.TranslationLanguageCatalog
import java.io.File

data class RenderedReflectionCard(
    val bitmap: Bitmap,
    val widthPx: Int,
    val heightPx: Int,
    val contentBottomY: Int,
    val footerTopY: Int,
    val includedEnglish: Boolean,
    val includedMalayalam: Boolean,
    val includedReference: Boolean,
    val includedSourceDetail: Boolean,
    val arabicLineCount: Int,
    val englishLineCount: Int,
    val malayalamLineCount: Int,
    val includedLanguages: List<TranslationLanguage> = emptyList()
)

data class ExportedReflectionImage(
    val file: File,
    val contentUri: Uri,
    val widthPx: Int,
    val heightPx: Int,
    val contentBottomY: Int,
    val footerTopY: Int
)

/**
 * Compatibility facade delegating Daily Reflections card rendering and export
 * to the unified [VelichamShareCardRenderer].
 */
object ReflectionShareCardRenderer {

    const val CARD_WIDTH_PX = VelichamShareCardRenderer.CARD_WIDTH_PX
    const val MIN_CARD_HEIGHT_PX = VelichamShareCardRenderer.MIN_CARD_HEIGHT_PX
    private const val SHARED_CACHE_DIR = "shared_reflections"

    fun renderCardBitmap(
        context: Context,
        reminder: DailyIslamicReminder,
        options: ReflectionShareOptions
    ): RenderedReflectionCard {
        val content = VelichamShareContentFactory.fromDailyReminder(
            context = context,
            reminder = reminder,
            appLanguage = options.appLanguage,
            showMeanings = true,
            optionsOverride = options
        )
        val rendered = VelichamShareCardRenderer.renderCardBitmap(context, content)
        return RenderedReflectionCard(
            bitmap = rendered.bitmap,
            widthPx = rendered.widthPx,
            heightPx = rendered.heightPx,
            contentBottomY = rendered.contentBottomY,
            footerTopY = rendered.footerTopY,
            includedEnglish = rendered.includedLanguages.contains(TranslationLanguageCatalog.ENGLISH),
            includedMalayalam = rendered.includedLanguages.contains(TranslationLanguageCatalog.MALAYALAM),
            includedReference = rendered.includedReference,
            includedSourceDetail = rendered.includedSourceDetail,
            arabicLineCount = rendered.arabicLineCount,
            englishLineCount = rendered.translationLineCounts[TranslationLanguageCatalog.ENGLISH] ?: 0,
            malayalamLineCount = rendered.translationLineCounts[TranslationLanguageCatalog.MALAYALAM] ?: 0,
            includedLanguages = rendered.includedLanguages
        )
    }

    suspend fun exportToCachePng(
        context: Context,
        reminder: DailyIslamicReminder,
        options: ReflectionShareOptions
    ): ExportedReflectionImage {
        val content = VelichamShareContentFactory.fromDailyReminder(
            context = context,
            reminder = reminder,
            appLanguage = options.appLanguage,
            showMeanings = true,
            optionsOverride = options
        )
        val safeId = reminder.id.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(36)
        val fileName = "velicham_${safeId}_${System.currentTimeMillis()}.png"
        val exported = VelichamShareCardRenderer.exportToCachePng(
            context = context,
            content = content,
            cacheSubdir = SHARED_CACHE_DIR,
            customFileName = fileName
        )
        return ExportedReflectionImage(
            file = exported.file,
            contentUri = exported.contentUri,
            widthPx = exported.widthPx,
            heightPx = exported.heightPx,
            contentBottomY = exported.contentBottomY,
            footerTopY = exported.footerTopY
        )
    }
}
