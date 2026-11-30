package com.example.ui.screens.quran

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.quran.db.SurahEntity
import com.example.domain.model.JuzSummary
import com.example.domain.model.QuranCatalog
import com.example.domain.model.QuranDisplayMode
import com.example.domain.model.QuranReadingLayout
import com.example.ui.components.VelichamIcons

private enum class JumpTab(val label: String) {
    SURAH_AYAH("Surah"),
    PAGE("Page"),
    JUZ("Juz")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderNavigatorDialog(
    surahs: List<SurahEntity>,
    juzSummaries: List<JuzSummary>,
    currentSurahNumber: Int,
    currentPageNumber: Int,
    currentJuzNumber: Int,
    onDismiss: () -> Unit,
    onJumpSurahAyah: (surahNumber: Int, ayahNumber: Int) -> Unit,
    onJumpPage: (pageNumber: Int) -> Unit,
    onJumpJuz: (juzNumber: Int) -> Unit
) {
    var activeTab by remember { mutableStateOf(JumpTab.SURAH_AYAH) }
    var selectedSurahNum by remember { mutableIntStateOf(currentSurahNumber.coerceIn(1, 114)) }
    var ayahInput by remember { mutableStateOf("1") }
    var surahDropdownExpanded by remember { mutableStateOf(false) }
    var pageInput by remember { mutableStateOf(currentPageNumber.coerceIn(1, 604).toString()) }

    val selectedSurah = surahs.firstOrNull { it.surahNumber == selectedSurahNum } ?: surahs.firstOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Navigate Quran",
                style = MaterialTheme.typography.headlineLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Segmented Jump Tabs
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        JumpTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { activeTab = tab }
                                    .testTag("jump_tab_${tab.name.lowercase()}")
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                when (activeTab) {
                    JumpTab.SURAH_AYAH -> {
                        if (selectedSurah != null) {
                            ExposedDropdownMenuBox(
                                expanded = surahDropdownExpanded,
                                onExpandedChange = { surahDropdownExpanded = it }
                            ) {
                                OutlinedTextField(
                                    value = "${selectedSurah.surahNumber}. ${selectedSurah.englishName} (${selectedSurah.ayahCount})",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Surah (1–114)") },
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = surahDropdownExpanded)
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                        .fillMaxWidth()
                                )
                                ExposedDropdownMenu(
                                    expanded = surahDropdownExpanded,
                                    onDismissRequest = { surahDropdownExpanded = false }
                                ) {
                                    surahs.forEach { s ->
                                        DropdownMenuItem(
                                            text = { Text("${s.surahNumber}. ${s.englishName} (${s.ayahCount})") },
                                            onClick = {
                                                selectedSurahNum = s.surahNumber
                                                ayahInput = "1"
                                                surahDropdownExpanded = false
                                            }
                                        )
                                        HorizontalDivider(
                                            thickness = 0.5.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = ayahInput,
                                onValueChange = { input ->
                                    if (input.all { it.isDigit() }) ayahInput = input
                                },
                                label = { Text("Ayah (1–${selectedSurah.ayahCount})") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("jump_ayah_input")
                            )
                        }
                    }

                    JumpTab.PAGE -> {
                        Text(
                            text = "Enter an authentic Madani Mushaf page (1–${QuranCatalog.TOTAL_MUSHAF_PAGES}).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = pageInput,
                            onValueChange = { input ->
                                if (input.all { it.isDigit() }) pageInput = input
                            },
                            label = { Text("Mushaf Page (1–${QuranCatalog.TOTAL_MUSHAF_PAGES})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("jump_page_input")
                        )
                    }

                    JumpTab.JUZ -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 280.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(juzSummaries, key = { it.juzNumber }) { juz ->
                                val isCurrent = juz.juzNumber == currentJuzNumber
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isCurrent) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            onJumpJuz(juz.juzNumber)
                                            onDismiss()
                                        }
                                        .testTag("jump_juz_${juz.juzNumber}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = "Juz ${juz.juzNumber}",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "${juz.startSurahEnglishName} · ${juz.startSurahNumber}:${juz.startAyahNumber}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = "Page ${juz.startPage}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            when (activeTab) {
                JumpTab.SURAH_AYAH -> {
                    val target = ayahInput.toIntOrNull()
                    val maxAyah = selectedSurah?.ayahCount ?: 1
                    TextButton(
                        enabled = selectedSurah != null && target != null && target in 1..maxAyah,
                        onClick = {
                            onJumpSurahAyah(selectedSurah!!.surahNumber, target!!)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("jump_confirm_button")
                    ) {
                        Text("Go")
                    }
                }

                JumpTab.PAGE -> {
                    val targetPage = pageInput.toIntOrNull()
                    TextButton(
                        enabled = targetPage != null && targetPage in 1..QuranCatalog.TOTAL_MUSHAF_PAGES,
                        onClick = {
                            onJumpPage(targetPage!!)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("jump_confirm_button")
                    ) {
                        Text("Go")
                    }
                }

                JumpTab.JUZ -> Unit
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderSettingsSheet(
    uiState: QuranUiState,
    onDismiss: () -> Unit,
    onOpenLanguageLibrary: () -> Unit,
    onOpenAudioSettings: () -> Unit,
    onSetReadingLayout: (QuranReadingLayout) -> Unit,
    onSetDisplayMode: (QuranDisplayMode) -> Unit,
    onSelectSingleTranslation: (String) -> Unit,
    onToggleMultiTranslation: (String, Boolean) -> Unit,
    onSetArabicFontSize: (Float) -> Unit,
    onSetTranslationFontSize: (Float) -> Unit,
    onSelectReciter: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val settings = uiState.settings

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Reader & Typography Settings",
                style = MaterialTheme.typography.headlineLarge
            )

            Text("Reading Layout", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuranReadingLayout.entries.forEach { layout ->
                    val selected = settings.readingLayout == layout
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSetReadingLayout(layout) }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                            Text(
                                text = layout.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            Text(
                                text = if (layout == QuranReadingLayout.MUSHAF) {
                                    "604 Madani pages"
                                } else {
                                    "Continuous Ayahs"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            )

            Text("Translation Mode", style = MaterialTheme.typography.titleMedium)
            QuranDisplayMode.entries.forEach { mode ->
                val selected = settings.displayMode == mode
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSetDisplayMode(mode) }
                        .padding(vertical = 4.dp)
                        .testTag("display_mode_${mode.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = selected, onClick = { onSetDisplayMode(mode) })
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(mode.label, style = MaterialTheme.typography.titleMedium)
                        Text(
                            mode.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (settings.displayMode != QuranDisplayMode.ARABIC_ONLY) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (settings.displayMode == QuranDisplayMode.ARABIC_SINGLE_TRANSLATION) {
                            "Select Translation"
                        } else {
                            "Select Multiple Translations"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                    TextButton(onClick = onOpenLanguageLibrary) {
                        Icon(
                            imageVector = VelichamIcons.Languages,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Language Library")
                    }
                }

                if (uiState.downloadedPackages.isEmpty()) {
                    OutlinedButton(
                        onClick = onOpenLanguageLibrary,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Browse & Download Translations")
                    }
                } else {
                    uiState.downloadedPackages.forEach { pkg ->
                        val isChecked = settings.activeTranslationIds.contains(pkg.editionId)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    if (settings.displayMode == QuranDisplayMode.ARABIC_SINGLE_TRANSLATION) {
                                        onSelectSingleTranslation(pkg.editionId)
                                    } else {
                                        onToggleMultiTranslation(pkg.editionId, !isChecked)
                                    }
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (settings.displayMode == QuranDisplayMode.ARABIC_SINGLE_TRANSLATION) {
                                RadioButton(
                                    selected = isChecked,
                                    onClick = { onSelectSingleTranslation(pkg.editionId) }
                                )
                            } else {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { onToggleMultiTranslation(pkg.editionId, it) }
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${pkg.languageName} — ${pkg.editionName}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = pkg.translatorName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Arabic Font Size", style = MaterialTheme.typography.titleMedium)
                Text("${settings.arabicFontSizeSp.toInt()} sp", style = MaterialTheme.typography.labelLarge)
            }
            Slider(
                value = settings.arabicFontSizeSp,
                onValueChange = onSetArabicFontSize,
                valueRange = 20f..44f,
                modifier = Modifier.testTag("arabic_font_slider")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Translation Font Size", style = MaterialTheme.typography.titleMedium)
                Text("${settings.translationFontSizeSp.toInt()} sp", style = MaterialTheme.typography.labelLarge)
            }
            Slider(
                value = settings.translationFontSizeSp,
                onValueChange = onSetTranslationFontSize,
                valueRange = 12f..26f,
                modifier = Modifier.testTag("translation_font_slider")
            )

            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Reciter", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onOpenAudioSettings) {
                    Text("Manage Audio")
                }
            }
            QuranCatalog.reciters.forEach { reciter ->
                val selected = settings.selectedReciterId == reciter.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectReciter(reciter.id) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = selected,
                        onClick = { onSelectReciter(reciter.id) }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("${reciter.name} (${reciter.style})", style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranslationSelectorSheet(
    uiState: QuranUiState,
    onDismiss: () -> Unit,
    onSelectArabicOnly: () -> Unit,
    onSelectSingleTranslation: (String) -> Unit,
    onEnableMultiMode: () -> Unit,
    onToggleMultiTranslation: (String, Boolean) -> Unit,
    onOpenLanguageLibrary: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val settings = uiState.settings
    val isArabicOnly = settings.displayMode == QuranDisplayMode.ARABIC_ONLY
    val isMultiMode = settings.displayMode == QuranDisplayMode.ARABIC_MULTI_TRANSLATIONS

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("translation_selector_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Select Translation",
                        style = MaterialTheme.typography.headlineLarge
                    )
                    Text(
                        text = "Original Arabic Uthmani text is always shown",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                        .size(36.dp)
                ) {
                    Icon(
                        imageVector = VelichamIcons.Close,
                        contentDescription = "Close",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (isArabicOnly) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onSelectArabicOnly)
                    .testTag("selector_arabic_only")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = isArabicOnly, onClick = onSelectArabicOnly)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Arabic Only (Hide Translations)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Default · Pure Uthmani Arabic script",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Downloaded Languages (${uiState.downloadedPackages.size})",
                    style = MaterialTheme.typography.titleMedium
                )
                if (uiState.downloadedPackages.size >= 2) {
                    TextButton(
                        onClick = {
                            if (isMultiMode) {
                                val first = settings.activeTranslationIds.firstOrNull()
                                    ?: uiState.downloadedPackages.first().editionId
                                onSelectSingleTranslation(first)
                            } else {
                                onEnableMultiMode()
                            }
                        }
                    ) {
                        Text(if (isMultiMode) "Single Mode" else "Compare Multiple")
                    }
                }
            }

            if (uiState.downloadedPackages.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "No offline translations downloaded yet. Choose and download verified languages (English, Malayalam, Urdu, Hindi, Tamil, Bengali, Indonesian, and more) in the Language Library.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Button(
                            onClick = onOpenLanguageLibrary,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(
                                imageVector = VelichamIcons.Languages,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Open Language Library")
                        }
                    }
                }
            } else {
                uiState.downloadedPackages.forEach { pkg ->
                    val isSelected = !isArabicOnly && settings.activeTranslationIds.contains(pkg.editionId)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                if (isMultiMode) {
                                    onToggleMultiTranslation(pkg.editionId, !isSelected)
                                } else {
                                    onSelectSingleTranslation(pkg.editionId)
                                }
                            }
                            .testTag("selector_pkg_${pkg.editionId}")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isMultiMode) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { onToggleMultiTranslation(pkg.editionId, it) }
                                )
                            } else {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { onSelectSingleTranslation(pkg.editionId) }
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${pkg.languageName} (${pkg.nativeLanguageName})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${pkg.editionName} · ${pkg.translatorName}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = pkg.sourceAttribution,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onOpenLanguageLibrary,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(
                        imageVector = VelichamIcons.Languages,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Download More Languages")
                }
            }
        }
    }
}
