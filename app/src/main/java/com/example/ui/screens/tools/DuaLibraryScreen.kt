package com.example.ui.screens.tools

import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.worship.AuthenticDua
import com.example.data.worship.DuaCatalog
import com.example.data.worship.DuaCategory
import com.example.domain.model.AppLanguage
import com.example.domain.model.TranslationLanguage
import com.example.domain.model.TranslationLanguageCatalog
import com.example.localization.ReligiousTranslationResolver
import com.example.sharing.SavedGalleryImage
import com.example.sharing.VelichamShareContent
import com.example.sharing.VelichamShareContentFactory
import com.example.sharing.VelichamShareFormatter
import com.example.ui.WorshipToolsUiState
import com.example.ui.components.VelichamIcons
import com.example.ui.components.VelichamShareSheetHost
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.DeepEmeraldDark

@Composable
fun DuaLibraryScreen(
    worshipState: WorshipToolsUiState,
    onBack: () -> Unit,
    onToggleBookmark: (String) -> Unit,
    appLanguage: AppLanguage = AppLanguage.ENGLISH,
    translationLanguage: TranslationLanguage =
        TranslationLanguageCatalog.fromAppLanguage(appLanguage) ?: TranslationLanguageCatalog.ENGLISH,
    showMeanings: Boolean = true,
    onLaunchShareIntent: ((Intent) -> Unit)? = null,
    onSaveImageOverride: (suspend (Context, VelichamShareContent) -> SavedGalleryImage)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryName by rememberSaveable { mutableStateOf<String?>(null) }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var showTransliteration by rememberSaveable { mutableStateOf(true) }
    var arabicFontSizeSp by rememberSaveable { mutableFloatStateOf(24f) }
    var shareTargetDua by remember { mutableStateOf<AuthenticDua?>(null) }

    val activeShareContent = remember(shareTargetDua, appLanguage, translationLanguage, showMeanings, showTransliteration) {
        shareTargetDua?.let { dua ->
            VelichamShareContentFactory.fromAuthenticDua(
                context = context,
                dua = dua,
                appLanguage = appLanguage,
                translationLanguage = translationLanguage,
                showMeanings = showMeanings,
                includeTransliteration = showTransliteration
            )
        }
    }

    val selectedCategory = remember(selectedCategoryName) {
        selectedCategoryName?.let { name -> DuaCategory.entries.firstOrNull { it.name == name } }
    }

    val filteredDuas = remember(searchQuery, selectedCategory, favoritesOnly, worshipState.bookmarkedDuaIds) {
        val q = searchQuery.trim().lowercase()
        DuaCatalog.allDuas.filter { dua ->
            val matchesCat = selectedCategory == null || dua.category == selectedCategory
            val matchesFav = !favoritesOnly || worshipState.bookmarkedDuaIds.contains(dua.id)
            val matchesQuery = q.isEmpty() ||
                dua.title.lowercase().contains(q) ||
                dua.translation.lowercase().contains(q) ||
                dua.transliteration.lowercase().contains(q) ||
                dua.reference.lowercase().contains(q) ||
                dua.category.displayName.lowercase().contains(q) ||
                dua.arabic.contains(q)
            matchesCat && matchesFav && matchesQuery
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .statusBarsPadding()
                .displayCutoutPadding()
                .testTag("dua_library_screen"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ToolsTopBar(
                    title = stringResource(R.string.dua_library_title),
                    subtitle = stringResource(R.string.dua_library_subtitle, DuaCatalog.allDuas.size),
                    onBack = onBack,
                    backTag = "dua_back_button"
                )
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.dua_search_hint)) },
                    leadingIcon = {
                        Icon(
                            imageVector = VelichamIcons.Search,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = VelichamIcons.Close,
                                    contentDescription = "Clear search",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dua_search_input")
                )
            }

            item {
                // Category & Favorites Filter Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChipPill(
                        label = "Saved (${worshipState.bookmarkedDuaIds.size})",
                        selected = favoritesOnly,
                        onClick = { favoritesOnly = !favoritesOnly },
                        modifier = Modifier.testTag("dua_filter_favorites")
                    )
                    FilterChipPill(
                        label = "All",
                        selected = selectedCategory == null && !favoritesOnly,
                        onClick = {
                            selectedCategoryName = null
                            favoritesOnly = false
                        },
                        modifier = Modifier.testTag("dua_filter_all")
                    )
                    DuaCategory.entries.forEach { category ->
                        FilterChipPill(
                            label = category.displayName,
                            selected = selectedCategory == category,
                            onClick = {
                                selectedCategoryName = if (selectedCategory == category) null else category.name
                            },
                            modifier = Modifier.testTag("dua_cat_${category.name.lowercase()}")
                        )
                    }
                }
            }

            item {
                // Typography & Translation Controls
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MiniToggleChip(
                                label = stringResource(R.string.translit_toggle),
                                active = showTransliteration,
                                onClick = { showTransliteration = !showTransliteration }
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { arabicFontSizeSp = (arabicFontSizeSp - 2f).coerceAtLeast(18f) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("dua_font_decrease")
                            ) {
                                Icon(VelichamIcons.Minus, contentDescription = "Decrease Arabic font size", modifier = Modifier.size(16.dp))
                            }
                            Text(
                                text = "${arabicFontSizeSp.toInt()}sp",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            IconButton(
                                onClick = { arabicFontSizeSp = (arabicFontSizeSp + 2f).coerceAtMost(36f) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("dua_font_increase")
                            ) {
                                Icon(VelichamIcons.Plus, contentDescription = "Increase Arabic font size", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            if (showMeanings && translationLanguage.code != "en") {
                item(key = "dua_translation_availability") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dua_translation_unavailable_notice")
                    ) {
                        Text(
                            text = stringResource(
                                R.string.translation_unavailable_for_lang,
                                translationLanguage.nativeName
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            if (filteredDuas.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = VelichamIcons.BookOpen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = if (favoritesOnly) "No saved Duas yet" else "No matching Duas found",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (favoritesOnly) {
                                    "Tap the heart icon on any Dua to save it for quick access."
                                } else {
                                    "Try a different search term or clear your category filter."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(filteredDuas, key = { it.id }) { dua ->
                    val isBookmarked = worshipState.bookmarkedDuaIds.contains(dua.id)
                    val resolvedTranslation = remember(dua.id, translationLanguage, showMeanings) {
                        ReligiousTranslationResolver.resolveWorshipItemTranslation(
                            availableTranslations = mapOf("en" to dua.translation),
                            translationLanguage = translationLanguage,
                            showMeanings = showMeanings
                        ).visibleTranslations.firstOrNull()?.text
                    }
                    DuaCard(
                        dua = dua,
                        isBookmarked = isBookmarked,
                        arabicFontSizeSp = arabicFontSizeSp,
                        showTransliteration = showTransliteration,
                        visibleTranslationText = resolvedTranslation,
                        onToggleBookmark = { onToggleBookmark(dua.id) },
                        onCopy = {
                            val payload = VelichamShareContentFactory.fromAuthenticDua(
                                context = context,
                                dua = dua,
                                appLanguage = appLanguage,
                                translationLanguage = translationLanguage,
                                showMeanings = showMeanings,
                                includeTransliteration = showTransliteration
                            )
                            clipboard.setText(
                                AnnotatedString(VelichamShareFormatter.formatAsPlainText(payload, context))
                            )
                        },
                        onShare = {
                            shareTargetDua = dua
                        }
                    )
                }
            }

            item {
                Spacer(
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .height(24.dp)
                )
            }
        }

        VelichamShareSheetHost(
            activeContent = activeShareContent,
            onDismiss = { shareTargetDua = null },
            sheetTestTag = "velicham_share_bottom_sheet",
            onLaunchShareIntent = onLaunchShareIntent,
            onSaveImageOverride = onSaveImageOverride,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun DuaCard(
    dua: AuthenticDua,
    isBookmarked: Boolean,
    arabicFontSizeSp: Float,
    showTransliteration: Boolean,
    visibleTranslationText: String?,
    onToggleBookmark: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = shape,
                ambientColor = DeepEmeraldDark.copy(alpha = 0.06f)
            )
            .testTag("dua_card_${dua.id}")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = dua.category.displayName.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = dua.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row {
                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("dua_bookmark_${dua.id}")
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) VelichamIcons.HeartFilled else VelichamIcons.Heart,
                            contentDescription = if (isBookmarked) "Remove bookmark" else "Bookmark Dua",
                            tint = if (isBookmarked) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = onCopy,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = VelichamIcons.Copy,
                            contentDescription = "Copy Dua text",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("dua_share_${dua.id}")
                    ) {
                        Icon(
                            imageVector = VelichamIcons.Share,
                            contentDescription = stringResource(R.string.share_button_cd, dua.title),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Text(
                    text = dua.arabic,
                    style = TextStyle(
                        fontFamily = AmiriFontFamily,
                        fontSize = arabicFontSizeSp.sp,
                        lineHeight = (arabicFontSizeSp * 1.75f).sp,
                        textDirection = TextDirection.Rtl,
                        textAlign = TextAlign.Right
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (showTransliteration) {
                Text(
                    text = dua.transliteration,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (!visibleTranslationText.isNullOrBlank()) {
                Text(
                    text = visibleTranslationText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("dua_translation_${dua.id}")
                )
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            ) {
                Text(
                    text = dua.reference,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surface
        },
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun MiniToggleChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (active) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        },
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
        )
    }
}
