package com.example.ui.screens.quran

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.quran.db.TranslationPackageEntity
import com.example.domain.model.AppLanguage
import com.example.domain.model.DownloadState
import com.example.domain.model.QuranCatalog
import com.example.domain.model.TranslationEditionCatalogItem
import com.example.domain.model.TranslationLanguage
import com.example.domain.model.TranslationLanguageCatalog
import com.example.ui.components.LocalBottomNavOverlayHeight
import com.example.ui.components.VelichamIcons
import com.example.ui.theme.CreamWhite
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.DeepEmeraldDark
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldBright
import java.util.Locale

@Composable
fun QuranLanguageLibraryScreen(
    uiState: QuranUiState,
    onBack: () -> Unit,
    onDownload: (TranslationEditionCatalogItem) -> Unit,
    onDelete: (String) -> Unit,
    onUseInReader: (String) -> Unit,
    appLanguage: AppLanguage = AppLanguage.ENGLISH,
    translationLanguage: TranslationLanguage = TranslationLanguageCatalog.ENGLISH,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var selectedFilter by remember { mutableStateOf("All") }
    var pendingDeletePkg by remember { mutableStateOf<TranslationPackageEntity?>(null) }

    val downloadedMap = remember(uiState.downloadedPackages) {
        uiState.downloadedPackages.associateBy { it.editionId }
    }

    val filters = listOf(
        "All", "Downloaded", "English", "Malayalam", "Urdu", "Hindi", "Tamil", "Bengali", "Indonesian", "More"
    )

    val filteredEditions = remember(selectedFilter, downloadedMap, translationLanguage) {
        val base = when (selectedFilter) {
            "All" -> QuranCatalog.translationEditions
            "Downloaded" -> QuranCatalog.translationEditions.filter { downloadedMap.containsKey(it.editionId) }
            "More" -> QuranCatalog.translationEditions.filter {
                it.languageName !in setOf("English", "Malayalam", "Urdu", "Hindi", "Tamil", "Bengali", "Indonesian")
            }
            else -> QuranCatalog.translationEditions.filter { it.languageName == selectedFilter }
        }
        // Surface the selected translation language's reviewed Quran editions first without hiding others
        base.sortedByDescending { it.languageCode.equals(translationLanguage.code, ignoreCase = true) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .testTag("quran_language_library_screen")
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("library_back_button")
                ) {
                    Icon(
                        imageVector = VelichamIcons.ArrowLeft,
                        contentDescription = stringResource(R.string.action_back),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.quran_language_library_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.quran_language_library_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (translationLanguage.preferredQuranEditionId == null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.78f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .testTag("quran_translation_unavailable_notice")
                ) {
                    Text(
                        text = stringResource(
                            R.string.translation_quran_unavailable,
                            translationLanguage.nativeName
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            // Storage summary gradient card
            val summaryShape = RoundedCornerShape(24.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .shadow(
                        elevation = 10.dp,
                        shape = summaryShape,
                        ambientColor = DeepEmeraldDark.copy(alpha = 0.18f)
                    )
                    .clip(summaryShape)
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(DeepEmeraldDark, DeepEmerald, Color(0xFF072C21))
                        )
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(WarmGold.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = VelichamIcons.HardDrive,
                                contentDescription = null,
                                tint = WarmGoldBright,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "${uiState.downloadedPackages.size} Offline Packages Installed",
                                style = MaterialTheme.typography.titleMedium,
                                color = CreamWhite
                            )
                            Text(
                                text = "Arabic Uthmani is always offline",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CreamWhite.copy(alpha = 0.76f)
                            )
                        }
                    }
                    Surface(
                        color = WarmGold.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = formatBytes(uiState.totalTranslationBytes),
                            style = MaterialTheme.typography.labelLarge,
                            color = WarmGoldBright,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Borderless filter pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filters.forEach { label ->
                    val selected = selectedFilter == label
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { selectedFilter = label }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (filteredEditions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No downloaded translation packages yet.\nSelect a language to download it for offline reading.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            } else {
                val navBottomPadding = WindowInsets.navigationBars
                    .asPaddingValues()
                    .calculateBottomPadding() + LocalBottomNavOverlayHeight.current + 14.dp
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 6.dp,
                        bottom = navBottomPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredEditions, key = { it.editionId }) { item ->
                        val downloadedPkg = downloadedMap[item.editionId]
                        val dlState = uiState.translationDownloadStates[item.editionId] ?: DownloadState.Idle
                        val isActiveInReader = uiState.settings.activeTranslationIds.contains(item.editionId)

                        TranslationEditionCard(
                            item = item,
                            downloadedPkg = downloadedPkg,
                            downloadState = dlState,
                            isActiveInReader = isActiveInReader,
                            onDownload = { onDownload(item) },
                            onUseInReader = { onUseInReader(item.editionId) },
                            onDeleteRequest = {
                                if (downloadedPkg != null) pendingDeletePkg = downloadedPkg
                            }
                        )
                    }
                }
            }
        }
    }

    pendingDeletePkg?.let { pkg ->
        AlertDialog(
            onDismissRequest = { pendingDeletePkg = null },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Delete ${pkg.languageName} Translation?") },
            text = {
                Text(
                    "Remove \"${pkg.editionName}\" (${formatBytes(pkg.sizeBytes)}) from offline storage? You can re-download it anytime."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(pkg.editionId)
                        pendingDeletePkg = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePkg = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun TranslationEditionCard(
    item: TranslationEditionCatalogItem,
    downloadedPkg: TranslationPackageEntity?,
    downloadState: DownloadState,
    isActiveInReader: Boolean,
    onDownload: () -> Unit,
    onUseInReader: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    val isDownloaded = downloadedPkg != null
    val sizeText = if (downloadedPkg != null) {
        formatBytes(downloadedPkg.sizeBytes)
    } else {
        "~${formatBytes(item.estimatedSizeBytes)}"
    }
    val cardShape = RoundedCornerShape(22.dp)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (isActiveInReader && isDownloaded) 6.dp else 3.dp,
                shape = cardShape,
                ambientColor = DeepEmeraldDark.copy(alpha = 0.06f)
            )
            .testTag("translation_pkg_${item.editionId}"),
        shape = cardShape,
        color = if (isActiveInReader && isDownloaded) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        } else {
            MaterialTheme.colorScheme.surface
        }
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = item.languageName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (item.nativeLanguageName != item.languageName) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = item.nativeLanguageName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "${item.editionName} · ${item.translatorName}",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${item.sourceAttribution} · $sizeText",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (isDownloaded) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = VelichamIcons.CheckCircle,
                                contentDescription = "Downloaded offline",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Offline",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            when (downloadState) {
                is DownloadState.InProgress -> {
                    LinearProgressIndicator(
                        progress = { downloadState.progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = downloadState.statusLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${(downloadState.progress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                is DownloadState.Failed -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = downloadState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onDownload,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = VelichamIcons.RefreshCcw,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Retry Download ($sizeText)")
                    }
                }

                DownloadState.Idle -> {
                    if (isDownloaded) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isActiveInReader) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable(onClick = onUseInReader)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = VelichamIcons.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Active in Reader",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            } else {
                                Button(
                                    onClick = onUseInReader,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Text("Use in Reader")
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(onClick = onDeleteRequest)
                                    .testTag("delete_pkg_${item.editionId}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = VelichamIcons.Trash,
                                        contentDescription = "Delete ${item.languageName} package",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Delete",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    } else {
                        Button(
                            onClick = onDownload,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("download_pkg_${item.editionId}"),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(
                                imageVector = VelichamIcons.DownloadCloud,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Download ($sizeText)")
                        }
                    }
                }
            }
        }
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 0.1) {
        String.format(Locale.ENGLISH, "%.1f MB", mb)
    } else {
        val kb = bytes / 1024.0
        String.format(Locale.ENGLISH, "%.0f KB", kb)
    }
}
