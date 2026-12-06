package com.example.sharing

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.R

/**
 * Reusable plain-text formatter and Android Sharesheet intent builder for all [VelichamShareContent].
 * Preserves verbatim Arabic with diacritics, localized translation labels (including Malayalam
 * "മലയാള അർത്ഥം" and Sahih al-Bukhari 6406 title), transliteration when applicable, source references,
 * narrator/attribution details, and configured Google Play links.
 */
object VelichamShareFormatter {

    const val FOOTER_SIGNATURE = "Shared from VELICHAM"

    fun formatAsPlainText(
        content: VelichamShareContent,
        context: Context? = null
    ): String {
        val blocks = mutableListOf<String>()

        val title = content.title.trim()
        if (title.isNotEmpty()) {
            blocks.add(title)
        }

        val arabic = content.arabicText.trim()
        if (arabic.isNotEmpty()) {
            blocks.add(arabic)
        }

        val transliteration = content.transliteration.trim()
        if (transliteration.isNotEmpty()) {
            blocks.add(transliteration)
        }

        content.visibleTranslations
            .filter { it.text.isNotBlank() }
            .forEach { item ->
                val label = ShareLocalizationHelper.resolvePlainTextTranslationLabel(
                    translationLanguage = item.language,
                    appLanguage = content.appLanguage
                )
                blocks.add("$label:\n${item.text.trim()}")
            }

        val referenceLines = buildList {
            val ref = content.sourceReference.trim()
            if (ref.isNotEmpty()) {
                if (content.sourcePrefixInText && !ref.startsWith("Source:", ignoreCase = true)) {
                    add("Source: $ref")
                } else {
                    add(ref)
                }
            }
            val detail = content.sourceDetail.trim()
            if (detail.isNotEmpty()) {
                add(detail)
            }
        }
        if (referenceLines.isNotEmpty()) {
            blocks.add(referenceLines.joinToString("\n"))
        }

        val footerSignature = context?.let { ctx ->
            runCatching { ctx.getString(R.string.share_footer_text) }.getOrNull()
        }?.takeIf { it.isNotBlank() } ?: FOOTER_SIGNATURE

        val playUrl = content.googlePlayListingUrl?.trim().orEmpty()
        val footerBlock = if (playUrl.isNotEmpty()) {
            "$footerSignature\n$playUrl"
        } else {
            footerSignature
        }
        blocks.add(footerBlock)

        return blocks.joinToString("\n\n")
    }

    fun buildTextShareIntent(
        content: VelichamShareContent,
        context: Context? = null
    ): Intent {
        val textBody = formatAsPlainText(content, context)
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, textBody)
            if (content.title.isNotBlank()) {
                putExtra(Intent.EXTRA_SUBJECT, content.title)
            }
        }
    }

    fun buildTextShareChooser(
        context: Context,
        content: VelichamShareContent
    ): Intent {
        val sendIntent = buildTextShareIntent(content, context)
        return Intent.createChooser(
            sendIntent,
            context.getString(R.string.share_chooser_text_title)
        )
    }

    fun buildImageShareIntent(
        contentUri: Uri,
        content: VelichamShareContent
    ): Intent {
        return Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, contentUri)
            if (content.title.isNotBlank()) {
                putExtra(Intent.EXTRA_SUBJECT, content.title)
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newRawUri(
                content.title.ifBlank { "VELICHAM" },
                contentUri
            )
        }
    }

    fun buildImageShareChooser(
        context: Context,
        contentUri: Uri,
        content: VelichamShareContent
    ): Intent {
        val sendIntent = buildImageShareIntent(contentUri, content)
        return Intent.createChooser(
            sendIntent,
            context.getString(R.string.share_chooser_image_title)
        ).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
