package com.soumit.mine.settings

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.soumit.mine.ui.theme.MineTheme
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date

data class ProfileInfo(
    val displayName: String? = null,
    val username: String? = null,
    val email: String? = null,
    val uid: String = "",
    val isEmailVerified: Boolean = false,
    val providerId: String? = null,
    val createdAtMillis: Long? = null,
    val lastSignInAtMillis: Long? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    profile: ProfileInfo,
    onBack: () -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier,
    avatarBitmap: Bitmap? = null,
    isUploadingAvatar: Boolean = false,
    onAvatarSelected: (Uri) -> Unit = {},
    onRemoveAvatar: () -> Unit = {},
    onUpdateDisplayName: (String) -> Unit = {},
    onUpdateUsername: (String) -> Unit = {},
    onCheckUsernameAvailability: (String, (Boolean) -> Unit) -> Unit = { _, cb -> cb(true) },
    onSuggestUsernames: ((List<String>) -> Unit) -> Unit = {},
    onResendVerificationEmail: () -> Unit = {},
    onResetPasswordClick: () -> Unit = {},
    onDeleteAccount: (password: String) -> Unit = {}
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    var showMoreMenu by remember { mutableStateOf(false) }
    var showSignOutDialog by rememberSaveable { mutableStateOf(false) }
    var showResetDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteStep1Dialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    var deletePassword by remember { mutableStateOf("") }

    if (showDeleteStep1Dialog) {
        AlertDialog(
            onDismissRequest = { showDeleteStep1Dialog = false },
            title = { Text("Delete account?") },
            text = {
                Text(
                    "This action is permanent and cannot be undone. Your profile photo, account data, and @username will be deleted."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showDeleteStep1Dialog = false
                        showDeleteDialog = true
                    }
                ) {
                    Text("Continue", color = colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteStep1Dialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = {
                showDeleteDialog = false
                deletePassword = ""
            },
            title = { Text("Delete account") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "This permanently deletes your account, profile photo, and frees your @username. Enter your password to confirm."
                    )
                    OutlinedTextField(
                        value = deletePassword,
                        onValueChange = { deletePassword = it },
                        label = { Text("Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = deletePassword.isNotEmpty(),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        val pass = deletePassword
                        showDeleteDialog = false
                        deletePassword = ""
                        onDeleteAccount(pass)
                    }
                ) {
                    Text("Delete forever", color = colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        deletePassword = ""
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
    var showEditNameDialog by rememberSaveable { mutableStateOf(false) }
    var editedName by rememberSaveable { mutableStateOf(profile.displayName.orEmpty()) }
    var showEditUsernameDialog by rememberSaveable { mutableStateOf(false) }
    var editedUsername by rememberSaveable { mutableStateOf(profile.username.orEmpty()) }
    var isCheckingUsername by remember { mutableStateOf(false) }
    var isUsernameAvailable by remember { mutableStateOf<Boolean?>(null) }
    var usernameSuggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    val usernameError = UsernameRepository.validate(editedUsername)
    val isSameAsCurrent = UsernameRepository.normalize(editedUsername) == profile.username

    LaunchedEffect(editedUsername, showEditUsernameDialog) {
        if (!showEditUsernameDialog) return@LaunchedEffect
        if (editedUsername.isEmpty() || usernameError != null || isSameAsCurrent) {
            isCheckingUsername = false
            isUsernameAvailable = null
            usernameSuggestions = emptyList()
            return@LaunchedEffect
        }
        isCheckingUsername = true
        delay(450L)
        val snapshot = editedUsername
        onCheckUsernameAvailability(snapshot) { available ->
            if (editedUsername == snapshot) {
                isCheckingUsername = false
                isUsernameAvailable = available
                if (available) {
                    usernameSuggestions = emptyList()
                } else {
                    onSuggestUsernames { list ->
                        if (editedUsername == snapshot) {
                            usernameSuggestions = list
                        }
                    }
                }
            }
        }
    }

    if (showEditUsernameDialog) {
        val isTaken = isUsernameAvailable == false && usernameError == null && !isSameAsCurrent
        AlertDialog(
            onDismissRequest = { showEditUsernameDialog = false },
            title = { Text("Edit username") },
            text = {
                @OptIn(ExperimentalLayoutApi::class)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editedUsername,
                        onValueChange = { editedUsername = it.lowercase().filterNot(Char::isWhitespace) },
                        label = { Text("Username") },
                        prefix = { Text("@") },
                        trailingIcon = {
                            when {
                                isCheckingUsername -> {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                }
                                isUsernameAvailable == true && usernameError == null -> {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = "Available",
                                        tint = colorScheme.primary
                                    )
                                }
                            }
                        },
                        isError = (editedUsername.isNotEmpty() && usernameError != null) || isTaken,
                        supportingText = {
                            when {
                                editedUsername.isNotEmpty() && usernameError != null -> Text(usernameError)
                                isTaken -> Text("@$editedUsername is already taken")
                                isUsernameAvailable == true && usernameError == null -> {
                                    Text("@$editedUsername is available", color = colorScheme.primary)
                                }
                                else -> Text("3–20 chars • can be changed once every 14 days")
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (isTaken && usernameSuggestions.isNotEmpty()) {
                        Text(
                            text = "Available suggestions:",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            usernameSuggestions.forEach { suggestion ->
                                AssistChip(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        editedUsername = suggestion
                                        isUsernameAvailable = true
                                        usernameSuggestions = emptyList()
                                    },
                                    label = { Text("@$suggestion") }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = usernameError == null && !isCheckingUsername && !isTaken,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showEditUsernameDialog = false
                        onUpdateUsername(UsernameRepository.normalize(editedUsername))
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditUsernameDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showEditNameDialog) {
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            title = { Text("Edit name") },
            text = {
                OutlinedTextField(
                    value = editedName,
                    onValueChange = { editedName = it },
                    label = { Text("Display name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = editedName.trim().isNotEmpty(),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showEditNameDialog = false
                        onUpdateDisplayName(editedName.trim())
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAvatarSelected(uri)
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset password") },
            text = {
                Text(
                    if (!profile.email.isNullOrBlank()) {
                        "Send a password reset link to ${profile.email}?"
                    } else {
                        "Send a password reset link to your email?"
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showResetDialog = false
                        onResetPasswordClick()
                    }
                ) {
                    Text("Send link")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text("Sign out") },
            text = { Text("Are you sure you want to sign out of your Firebase account?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showSignOutDialog = false
                        onSignOutClick()
                    }
                ) {
                    Text("Sign out", color = colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Profile", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Avatar & Header
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier.size(92.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !isUploadingAvatar) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                        shape = CircleShape,
                        color = colorScheme.primaryContainer
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (avatarBitmap != null) {
                                Image(
                                    bitmap = avatarBitmap.asImageBitmap(),
                                    contentDescription = "Profile picture",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                val initial = profile.displayName?.trim()?.firstOrNull()
                                    ?: profile.email?.trim()?.firstOrNull()
                                    ?: 'U'
                                Text(
                                    text = initial.uppercaseChar().toString(),
                                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                                    color = colorScheme.onPrimaryContainer
                                )
                            }
                            if (isUploadingAvatar) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    strokeWidth = 3.dp
                                )
                            }
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(28.dp),
                        shape = CircleShape,
                        color = colorScheme.primary,
                        tonalElevation = 2.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.CameraAlt,
                                contentDescription = "Change photo",
                                tint = colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                if (avatarBitmap != null && !isUploadingAvatar) {
                    TextButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onRemoveAvatar()
                        }
                    ) {
                        Text("Remove photo", color = colorScheme.error)
                    }
                } else {
                    Spacer(modifier = Modifier.height(12.dp))
                }
                Text(
                    text = profile.displayName?.takeIf { it.isNotBlank() } ?: "Firebase User",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = colorScheme.onSurface
                )
                if (!profile.email.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = profile.email,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            // Account Details
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = colorScheme.surfaceContainerLow
            ) {
                Column {
                    ProfileDetailRow(
                        icon = Icons.Outlined.Person,
                        label = "Display name",
                        value = profile.displayName?.takeIf { it.isNotBlank() } ?: "Not set",
                        trailingAction = {
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    editedName = profile.displayName.orEmpty()
                                    showEditNameDialog = true
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Edit name",
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    )
                    ProfileDivider()
                    ProfileDetailRow(
                        icon = Icons.Outlined.AlternateEmail,
                        label = "Username",
                        value = profile.username?.takeIf { it.isNotBlank() }?.let { "@$it" } ?: "Not set",
                        trailingAction = {
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    editedUsername = profile.username.orEmpty()
                                    showEditUsernameDialog = true
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Edit username",
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    )
                    ProfileDivider()
                    ProfileDetailRow(
                        icon = Icons.Outlined.Email,
                        label = "Email",
                        value = profile.email?.takeIf { it.isNotBlank() } ?: "Not set",
                        trailingAction = if (!profile.isEmailVerified && !profile.email.isNullOrBlank()) {
                            {
                                TextButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onResendVerificationEmail()
                                    }
                                ) {
                                    Text("Verify")
                                }
                            }
                        } else {
                            null
                        }
                    )
                    profile.createdAtMillis?.takeIf { it > 0L }?.let { millis ->
                        ProfileDivider()
                        ProfileDetailRow(
                            icon = Icons.Outlined.AccessTime,
                            label = "Account created",
                            value = formatTimestamp(millis)
                        )
                    }
                    profile.lastSignInAtMillis?.takeIf { it > 0L }?.let { millis ->
                        ProfileDivider()
                        ProfileDetailRow(
                            icon = Icons.Outlined.AccessTime,
                            label = "Last sign-in",
                            value = formatTimestamp(millis)
                        )
                    }
                }
            }

            // Actions - Option B (Side by Side)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!profile.email.isNullOrBlank()) {
                        FilledTonalButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showResetDialog = true
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp),
                            shape = CircleShape
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LockReset,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reset", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    FilledTonalButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showSignOutDialog = true
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = colorScheme.errorContainer,
                            contentColor = colorScheme.onErrorContainer
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sign out", fontWeight = FontWeight.SemiBold)
                    }
                }
                TextButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showDeleteStep1Dialog = true
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = colorScheme.error)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Delete account", fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun ProfileDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    )
}

@Composable
private fun ProfileDetailRow(
    icon: ImageVector,
    label: String,
    value: String,
    trailingAction: @Composable (() -> Unit)? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        trailingAction?.invoke()
    }
}

private fun formatTimestamp(millis: Long): String {
    return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        .format(Date(millis))
}

@Preview(name = "Profile Screen - Light", showBackground = true)
@Composable
fun ProfileScreenLightPreview() {
    MineTheme(darkTheme = false) {
        ProfileScreen(
            profile = ProfileInfo(
                displayName = "Soumit Das",
                email = "soumit@example.com",
                uid = "abc123XYZ4567890",
                isEmailVerified = true,
                providerId = "password",
                createdAtMillis = 1734950000000L,
                lastSignInAtMillis = 1766499000000L
            ),
            onBack = {},
            onSignOutClick = {}
        )
    }
}

@Preview(name = "Profile Screen - Dark", showBackground = true)
@Composable
fun ProfileScreenDarkPreview() {
    MineTheme(darkTheme = true) {
        ProfileScreen(
            profile = ProfileInfo(
                displayName = "Soumit Das",
                email = "soumit@example.com",
                uid = "abc123XYZ4567890",
                isEmailVerified = true,
                providerId = "password",
                createdAtMillis = 1734950000000L,
                lastSignInAtMillis = 1766499000000L
            ),
            onBack = {},
            onSignOutClick = {}
        )
    }
}


