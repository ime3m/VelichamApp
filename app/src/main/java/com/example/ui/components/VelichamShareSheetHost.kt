package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.domain.model.AppLanguage
import com.example.sharing.SavedGalleryImage
import com.example.sharing.VelichamShareCardRenderer
import com.example.sharing.VelichamShareContent
import com.example.sharing.VelichamShareFormatter
import com.example.ui.theme.CreamWhite
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.DeepEmeraldDark
import com.example.ui.theme.WarmGoldBright
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class ShareBusyAction {
    NONE,
    SHARING_IMAGE,
    SAVING_IMAGE
}

private enum class ShareFailedAction {
    NONE,
    SHARE_IMAGE,
    SAVE_IMAGE
}

/**
 * Common localized three-action share sheet host used across every Share entry point in VELICHAM.
 * Provides:
 * 1. Share as Image — full-resolution emerald-and-gold PNG via Android Sharesheet
 * 2. Save Image — identical PNG saved to Pictures/Velicham (MediaStore on API 29+, legacy on API 24-28)
 *    with localized confirmation banner, incomplete-file cleanup, and one-tap localized Retry on failure
 * 3. Share as Text — readable plain text via Android Sharesheet
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VelichamShareSheetHost(
    activeContent: VelichamShareContent?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    sheetTestTag: String = "velicham_share_bottom_sheet",
    onLaunchShareIntent: ((Intent) -> Unit)? = null,
    onSaveImageOverride: (suspend (Context, VelichamShareContent) -> SavedGalleryImage)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var busyAction by remember { mutableStateOf(ShareBusyAction.NONE) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var failedAction by remember { mutableStateOf(ShareFailedAction.NONE) }
    var savedConfirmationMessage by remember { mutableStateOf<String?>(null) }

    // Reset transient sheet errors whenever a new item is opened or dismissed
    LaunchedEffect(activeContent?.id) {
        errorMessage = null
        failedAction = ShareFailedAction.NONE
        busyAction = ShareBusyAction.NONE
    }

    // Auto-dismiss the gallery save confirmation banner after 3.2 seconds
    LaunchedEffect(savedConfirmationMessage) {
        if (savedConfirmationMessage != null) {
            delay(3_200L)
            savedConfirmationMessage = null
        }
    }

    val dispatchShareChooser: (Intent) -> Unit = { chooserIntent ->
        if (onLaunchShareIntent != null) {
            onLaunchShareIntent(chooserIntent)
        } else {
            runCatching {
                context.startActivity(chooserIntent)
            }.onFailure {
                errorMessage = context.getString(R.string.share_no_app_available)
                failedAction = ShareFailedAction.NONE
            }
        }
    }

    fun executeShareAsImage(target: VelichamShareContent) {
        if (busyAction != ShareBusyAction.NONE) return
        busyAction = ShareBusyAction.SHARING_IMAGE
        errorMessage = null
        failedAction = ShareFailedAction.NONE
        scope.launch {
            runCatching {
                val exported = VelichamShareCardRenderer.exportToCachePng(
                    context = context,
                    content = target
                )
                VelichamShareFormatter.buildImageShareChooser(
                    context = context,
                    contentUri = exported.contentUri,
                    content = target
                )
            }.onSuccess { chooserIntent ->
                busyAction = ShareBusyAction.NONE
                onDismiss()
                dispatchShareChooser(chooserIntent)
            }.onFailure {
                busyAction = ShareBusyAction.NONE
                errorMessage = context.getString(R.string.share_image_export_failed)
                failedAction = ShareFailedAction.SHARE_IMAGE
            }
        }
    }

    fun executeSaveImageNow(target: VelichamShareContent) {
        if (busyAction != ShareBusyAction.NONE) return
        busyAction = ShareBusyAction.SAVING_IMAGE
        errorMessage = null
        failedAction = ShareFailedAction.NONE
        scope.launch {
            runCatching {
                if (onSaveImageOverride != null) {
                    onSaveImageOverride(context, target)
                } else {
                    VelichamShareCardRenderer.saveToGallery(
                        context = context,
                        content = target
                    )
                }
            }.onSuccess {
                busyAction = ShareBusyAction.NONE
                onDismiss()
                savedConfirmationMessage = context.getString(R.string.share_saved_to_gallery)
            }.onFailure {
                busyAction = ShareBusyAction.NONE
                errorMessage = context.getString(R.string.share_save_failed)
                failedAction = ShareFailedAction.SAVE_IMAGE
            }
        }
    }

    val legacyWritePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val target = activeContent ?: return@rememberLauncherForActivityResult
        if (granted) {
            executeSaveImageNow(target)
        } else {
            errorMessage = context.getString(R.string.share_save_permission_denied)
            failedAction = ShareFailedAction.SAVE_IMAGE
        }
    }

    fun requestSaveImage(target: VelichamShareContent) {
        if (busyAction != ShareBusyAction.NONE) return
        val needsLegacyPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            onSaveImageOverride == null &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) != PackageManager.PERMISSION_GRANTED

        if (needsLegacyPermission) {
            legacyWritePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            executeSaveImageNow(target)
        }
    }

    if (activeContent != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val languagesIncluded = remember(activeContent) {
            buildList {
                if (activeContent.arabicText.isNotBlank()) {
                    add(AppLanguage.ARABIC.nativeName)
                }
                activeContent.visibleTranslations.forEach { add(it.language.nativeName) }
            }.joinToString(" · ")
        }

        ModalBottomSheet(
            onDismissRequest = {
                if (busyAction == ShareBusyAction.NONE) {
                    errorMessage = null
                    failedAction = ShareFailedAction.NONE
                    onDismiss()
                }
            },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = 24.dp)
                    .testTag(sheetTestTag)
            ) {
                Text(
                    text = stringResource(R.string.share_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (activeContent.categoryLabel.isNotBlank() || activeContent.title.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (activeContent.categoryLabel.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = activeContent.categoryLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (activeContent.title.isNotBlank()) {
                            Text(
                                text = activeContent.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                if (languagesIncluded.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.share_includes_prefix, languagesIncluded),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("share_sheet_included_languages")
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Action 1: Share as Image
                ShareSheetActionRow(
                    title = stringResource(R.string.share_as_image),
                    subtitle = stringResource(R.string.share_as_image_desc),
                    icon = VelichamIcons.Image,
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    iconBgColor = DeepEmerald,
                    iconTint = WarmGoldBright,
                    chevronTint = MaterialTheme.colorScheme.primary,
                    isLoading = busyAction == ShareBusyAction.SHARING_IMAGE,
                    enabled = busyAction == ShareBusyAction.NONE,
                    testTag = "share_as_image_option",
                    onClick = { executeShareAsImage(activeContent) }
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Action 2: Save Image
                ShareSheetActionRow(
                    title = stringResource(R.string.share_save_image),
                    subtitle = stringResource(R.string.share_save_image_desc),
                    icon = VelichamIcons.DownloadCloud,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    iconBgColor = DeepEmeraldDark,
                    iconTint = WarmGoldBright,
                    chevronTint = MaterialTheme.colorScheme.primary,
                    isLoading = busyAction == ShareBusyAction.SAVING_IMAGE,
                    enabled = busyAction == ShareBusyAction.NONE,
                    testTag = "save_image_option",
                    onClick = { requestSaveImage(activeContent) }
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Action 3: Share as Text
                ShareSheetActionRow(
                    title = stringResource(R.string.share_as_text),
                    subtitle = stringResource(R.string.share_as_text_desc),
                    icon = VelichamIcons.FileText,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    iconBgColor = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.primary,
                    chevronTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    isLoading = false,
                    enabled = busyAction == ShareBusyAction.NONE,
                    testTag = "share_as_text_option",
                    onClick = {
                        val chooserIntent = VelichamShareFormatter.buildTextShareChooser(
                            context = context,
                            content = activeContent
                        )
                        onDismiss()
                        dispatchShareChooser(chooserIntent)
                    }
                )

                if (!errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("reflection_share_error")
                            )
                            if (failedAction != ShareFailedAction.NONE) {
                                TextButton(
                                    onClick = {
                                        when (failedAction) {
                                            ShareFailedAction.SAVE_IMAGE -> requestSaveImage(activeContent)
                                            ShareFailedAction.SHARE_IMAGE -> executeShareAsImage(activeContent)
                                            ShareFailedAction.NONE -> Unit
                                        }
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("share_retry_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.share_action_retry),
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Localized non-blocking confirmation pill keeping the user on the current screen
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = savedConfirmationMessage != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 }
        ) {
            val shape = RoundedCornerShape(18.dp)
            Surface(
                shape = shape,
                color = DeepEmerald,
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = 8.dp,
                        shape = shape,
                        ambientColor = DeepEmeraldDark.copy(alpha = 0.25f)
                    )
                    .testTag("share_save_confirmation_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = VelichamIcons.CheckCircle,
                        contentDescription = null,
                        tint = WarmGoldBright,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = savedConfirmationMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = CreamWhite,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ShareSheetActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    iconBgColor: Color,
    iconTint: Color,
    chevronTint: Color,
    isLoading: Boolean,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBgColor),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = iconTint
                    )
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = VelichamIcons.ChevronRight,
                contentDescription = null,
                tint = chevronTint,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
