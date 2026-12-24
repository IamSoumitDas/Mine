package com.soumit.mine.auth

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.soumit.mine.ui.components.userInitials
import com.soumit.mine.ui.theme.MineTheme

/**
 * Post-sign-up screen allowing the user to pick, preview, change, or skip
 * setting a profile picture.
 *
 * Uses the same [ActivityResultContracts.PickVisualMedia] flow and callbacks
 * as [com.soumit.mine.settings.ProfileScreen].
 */
@Composable
fun ProfilePictureSetupScreen(
    modifier: Modifier = Modifier,
    displayName: String? = null,
    avatarBitmap: Bitmap? = null,
    isUploadingAvatar: Boolean = false,
    onAvatarSelected: (Uri) -> Unit = {},
    onRemoveAvatar: () -> Unit = {},
    onContinue: () -> Unit = {},
    onSkip: () -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current
    val colorScheme = MaterialTheme.colorScheme

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { onAvatarSelected(it) }
    }

    val openPhotoPicker = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    // Account is already created; treat system back as skipping this optional step.
    BackHandler {
        if (!isUploadingAvatar) {
            onSkip()
        }
    }

    val initials = userInitials(displayName)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colorScheme.surface
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 480.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Skip action
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSkip()
                        },
                        enabled = !isUploadingAvatar
                    ) {
                        Text("Skip")
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = if (avatarBitmap != null) "Looking good!" else "Add a profile photo",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = if (avatarBitmap != null) {
                        "Preview your photo below. You can choose another picture anytime."
                    } else {
                        "Help others recognize you. You can always change or add one later."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                Spacer(modifier = Modifier.height(40.dp))

                // Large circular avatar preview
                Box(
                    contentAlignment = Alignment.BottomEnd,
                    modifier = Modifier.size(176.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = colorScheme.primaryContainer,
                        border = BorderStroke(
                            width = 3.dp,
                            color = if (avatarBitmap != null) colorScheme.primary else colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .clickable(enabled = !isUploadingAvatar) { openPhotoPicker() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            AnimatedContent(
                                targetState = avatarBitmap,
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "avatar_preview"
                            ) { bitmap ->
                                if (bitmap != null) {
                                    Image(
                                        bitmap = bitmap.asImageBitmap(),
                                        contentDescription = "Profile photo preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Text(
                                        text = initials,
                                        style = MaterialTheme.typography.displayMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colorScheme.onPrimaryContainer
                                    )
                                }
                            }

                            if (isUploadingAvatar) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(colorScheme.scrim.copy(alpha = 0.45f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        color = colorScheme.onPrimary,
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(40.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Camera badge button
                    Surface(
                        shape = CircleShape,
                        color = colorScheme.primary,
                        contentColor = colorScheme.onPrimary,
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !isUploadingAvatar) { openPhotoPicker() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.CameraAlt,
                                contentDescription = if (avatarBitmap != null) "Change photo" else "Choose photo",
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                // Choose / Change photo button
                OutlinedButton(
                    onClick = openPhotoPicker,
                    enabled = !isUploadingAvatar,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (avatarBitmap != null) "Choose another photo" else "Choose photo"
                    )
                }

                if (avatarBitmap != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onRemoveAvatar()
                        },
                        enabled = !isUploadingAvatar
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            tint = colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Remove photo",
                            color = colorScheme.error
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f, fill = true))
                Spacer(modifier = Modifier.height(32.dp))

                // Primary Continue action
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onContinue()
                    },
                    enabled = (avatarBitmap != null) && !isUploadingAvatar,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    if (isUploadingAvatar) {
                        CircularProgressIndicator(
                            color = colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Uploading...")
                    } else {
                        Text(
                            text = "Continue",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Bottom Skip for now button
                TextButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSkip()
                    },
                    enabled = !isUploadingAvatar,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Skip for now")
                }
            }
        }
    }
}

// ==========================================
// PREVIEWS
// ==========================================

@Preview(name = "Profile Picture Setup - Empty Light", showBackground = true)
@Composable
private fun ProfilePictureSetupEmptyLightPreview() {
    MineTheme(darkTheme = false) {
        ProfilePictureSetupScreen(displayName = "Alex Morgan")
    }
}

@Preview(name = "Profile Picture Setup - Empty Dark", showBackground = true)
@Composable
private fun ProfilePictureSetupEmptyDarkPreview() {
    MineTheme(darkTheme = true) {
        ProfilePictureSetupScreen(displayName = "Alex Morgan")
    }
}

@Preview(name = "Profile Picture Setup - Uploading", showBackground = true)
@Composable
private fun ProfilePictureSetupUploadingPreview() {
    MineTheme(darkTheme = false) {
        ProfilePictureSetupScreen(
            displayName = "Alex Morgan",
            isUploadingAvatar = true
        )
    }
}
