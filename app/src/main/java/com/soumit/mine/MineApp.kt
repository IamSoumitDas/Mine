package com.soumit.mine

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import com.soumit.mine.auth.AuthScreen
import com.soumit.mine.auth.AuthViewModel
import com.soumit.mine.auth.ProfilePictureSetupScreen
import com.soumit.mine.home.CreateRecurringEventScreen
import com.soumit.mine.home.CreateScreen
import com.soumit.mine.home.HomeScreen
import com.soumit.mine.home.RecurringEventRepository
import com.soumit.mine.settings.AppSettings
import com.soumit.mine.settings.AvatarRepository
import com.soumit.mine.settings.ProfileInfo
import com.soumit.mine.settings.ProfileScreen
import com.soumit.mine.settings.SettingsScreen
import com.soumit.mine.settings.ThemeMode
import com.soumit.mine.settings.UsernameRepository
import com.soumit.mine.sync.DeltaSyncEngine
import com.soumit.mine.update.UpdateRoute
import kotlinx.coroutines.launch
import java.io.File

private enum class AppDestination {
    HOME,
    CREATE,
    CREATE_RECURRING_EVENT,
    SETTINGS,
    PROFILE,
    UPDATES
}

/**
 * Root app router switching between auth, post-sign-up profile photo setup,
 * and authenticated app destinations.
 */
@Composable
fun MineApp(
    viewModel: AuthViewModel,
    modifier: Modifier = Modifier,
    appSettings: AppSettings = AppSettings(),
    onThemeModeChange: (ThemeMode) -> Unit = {},
    onDynamicColorChange: (Boolean) -> Unit = {},
    onAutoDownloadOnWifiChange: (Boolean) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    var destination by rememberSaveable { mutableStateOf(AppDestination.HOME) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val avatarRepo = remember(context) { AvatarRepository(context.applicationContext) }
    val usernameRepo = remember { UsernameRepository() }
    val recurringEventRepo = remember(context) { RecurringEventRepository(context.applicationContext) }
    var avatarBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var username by remember { mutableStateOf<String?>(null) }
    var isUploadingAvatar by remember { mutableStateOf(value = false) }
    var isCreatingEvent by remember { mutableStateOf(value = false) }

    val currentUser = uiState.currentUser
    val recurringEventsFlow = remember(currentUser?.uid) {
        currentUser?.uid?.let { recurringEventRepo.observeEvents(it) }
    }
    val recurringEvents by (recurringEventsFlow?.collectAsState(initial = emptyList())
        ?: remember { mutableStateOf(emptyList()) })
    LaunchedEffect(currentUser?.uid) {
        val uid = currentUser?.uid
        if (uid == null) {
            avatarBitmap = null
            username = null
        } else {
            avatarBitmap = avatarRepo.loadCachedAvatar(uid)
            username = usernameRepo.getUsername(uid)
            avatarRepo.syncAvatarFromFirestore(uid)?.let { synced ->
                avatarBitmap = synced
            }
        }
    }

    if ((currentUser != null) && uiState.pendingProfilePhotoSetup) {
        ProfilePictureSetupScreen(
            modifier = modifier,
            displayName = currentUser.displayName,
            avatarBitmap = avatarBitmap,
            isUploadingAvatar = isUploadingAvatar,
            onAvatarSelected = { uri ->
                if (!isUploadingAvatar) {
                    scope.launch {
                        isUploadingAvatar = true
                        avatarRepo.uploadAvatar(currentUser.uid, uri)
                            .onSuccess { bitmap ->
                                avatarBitmap = bitmap
                            }
                            .onFailure { error ->
                                Toast.makeText(
                                    context,
                                    error.localizedMessage ?: "Failed to update photo",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        isUploadingAvatar = false
                    }
                }
            },
            onRemoveAvatar = {
                if (!isUploadingAvatar) {
                    scope.launch {
                        isUploadingAvatar = true
                        avatarRepo.removeAvatar(currentUser.uid)
                            .onSuccess { avatarBitmap = null }
                            .onFailure { error ->
                                Toast.makeText(
                                    context,
                                    error.localizedMessage ?: "Failed to remove photo",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        isUploadingAvatar = false
                    }
                }
            },
            onContinue = { viewModel.completeProfilePhotoSetup() },
        ) { viewModel.completeProfilePhotoSetup() }
    } else if (currentUser != null) {
        BackHandler(enabled = destination != AppDestination.HOME) {
            destination = when (destination) {
                AppDestination.CREATE_RECURRING_EVENT -> AppDestination.CREATE
                AppDestination.PROFILE, AppDestination.UPDATES -> AppDestination.SETTINGS
                AppDestination.CREATE, AppDestination.SETTINGS -> AppDestination.HOME
                AppDestination.HOME -> AppDestination.HOME
            }
        }

        AnimatedContent(
            targetState = destination,
            transitionSpec = {
                val forward = targetState.ordinal > initialState.ordinal
                if (forward) {
                    (slideInHorizontally { it / 6 } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally { -it / 6 } + fadeOut(tween(180)))
                } else {
                    (slideInHorizontally { -it / 6 } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally { it / 6 } + fadeOut(tween(180)))
                }
            },
            label = "app_destination_transition"
        ) { target ->
            when (target) {
                AppDestination.HOME -> HomeScreen(
                    modifier = modifier,
                    events = recurringEvents,
                    onSettingsClick = { destination = AppDestination.SETTINGS },
                    onCreateClick = { destination = AppDestination.CREATE },
                    onMarkDone = { event ->
                        scope.launch {
                            recurringEventRepo.markDone(currentUser.uid, event)
                                .onFailure { error ->
                                    Toast.makeText(
                                        context,
                                        error.localizedMessage ?: "Saved locally; sync failed",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                        }
                    }
                )
                AppDestination.CREATE -> CreateScreen(
                    modifier = modifier,
                    onBack = { destination = AppDestination.HOME },
                    onRecurringEventClick = { destination = AppDestination.CREATE_RECURRING_EVENT }
                )
                AppDestination.CREATE_RECURRING_EVENT -> CreateRecurringEventScreen(
                    modifier = modifier,
                    isSaving = isCreatingEvent,
                    onBack = { destination = AppDestination.CREATE },
                    onCreate = { name, intervalValue, intervalUnit ->
                        if (!isCreatingEvent) {
                            scope.launch {
                                isCreatingEvent = true
                                recurringEventRepo.createEvent(
                                    uid = currentUser.uid,
                                    name = name,
                                    intervalValue = intervalValue,
                                    intervalUnit = intervalUnit
                                ).onFailure { error ->
                                    Toast.makeText(
                                        context,
                                        error.localizedMessage ?: "Saved locally; sync failed",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                                isCreatingEvent = false
                                destination = AppDestination.HOME
                            }
                        }
                    }
                )
                AppDestination.SETTINGS -> SettingsScreen(
                    userName = currentUser.displayName,
                    userEmail = currentUser.email,
                    avatarBitmap = avatarBitmap,
                    appSettings = appSettings,
                    onThemeModeChange = onThemeModeChange,
                    onDynamicColorChange = onDynamicColorChange,
                    onAutoDownloadOnWifiChange = onAutoDownloadOnWifiChange,
                    onBack = { destination = AppDestination.HOME },
                    onAccountClick = { destination = AppDestination.PROFILE },
                    onUpdatesClick = { destination = AppDestination.UPDATES },
                    onSignOutClick = {
                        destination = AppDestination.HOME
                        scope.launch {
                            DeltaSyncEngine.getInstance(context.applicationContext).clearAllLocalData()
                        }
                        viewModel.signOut()
                    },
                    modifier = modifier
                )
                AppDestination.PROFILE -> ProfileScreen(
                    profile = ProfileInfo(
                        displayName = currentUser.displayName,
                        username = username,
                        email = currentUser.email,
                        uid = currentUser.uid,
                        isEmailVerified = currentUser.isEmailVerified,
                        providerId = currentUser.providerData
                            .firstOrNull { it.providerId != "firebase" }?.providerId
                            ?: currentUser.providerId,
                        createdAtMillis = currentUser.metadata?.creationTimestamp,
                        lastSignInAtMillis = currentUser.metadata?.lastSignInTimestamp
                    ),
                    avatarBitmap = avatarBitmap,
                    isUploadingAvatar = isUploadingAvatar,
                    onAvatarSelected = { uri ->
                        if (!isUploadingAvatar) {
                            scope.launch {
                                isUploadingAvatar = true
                                avatarRepo.uploadAvatar(currentUser.uid, uri)
                                    .onSuccess { bitmap ->
                                        avatarBitmap = bitmap
                                    }
                                    .onFailure { error ->
                                        Toast.makeText(
                                            context,
                                            error.localizedMessage ?: "Failed to update photo",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                isUploadingAvatar = false
                            }
                        }
                    },
                    onRemoveAvatar = {
                        if (!isUploadingAvatar) {
                            scope.launch {
                                isUploadingAvatar = true
                                avatarRepo.removeAvatar(currentUser.uid)
                                    .onSuccess { avatarBitmap = null }
                                    .onFailure { error ->
                                        Toast.makeText(
                                            context,
                                            error.localizedMessage ?: "Failed to remove photo",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                isUploadingAvatar = false
                            }
                        }
                    },
                    onBack = { destination = AppDestination.SETTINGS },
                    onUpdateDisplayName = { newName ->
                        viewModel.updateDisplayName(newName) { result ->
                            result.onSuccess {
                                Toast.makeText(context, "Name updated", Toast.LENGTH_SHORT).show()
                            }.onFailure { error ->
                                Toast.makeText(
                                    context,
                                    error.localizedMessage ?: "Failed to update name",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    },
                    onUpdateUsername = { newUsername ->
                        scope.launch {
                            usernameRepo.claimUsername(currentUser.uid, newUsername)
                                .onSuccess { claimed ->
                                    username = claimed
                                    Toast.makeText(context, "Username updated", Toast.LENGTH_SHORT).show()
                                }
                                .onFailure { error ->
                                    Toast.makeText(
                                        context,
                                        error.localizedMessage ?: "Failed to update username",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                        }
                    },
                    onCheckUsernameAvailability = { candidate, onResult ->
                        scope.launch {
                            val available = usernameRepo.isUsernameAvailable(candidate).getOrDefault(true)
                            onResult(available)
                        }
                    },
                    onSuggestUsernames = { onSuggested ->
                        scope.launch {
                            val list = usernameRepo.suggestAvailableUsernames(
                                displayName = currentUser.displayName,
                                email = currentUser.email,
                                count = 3
                            )
                            onSuggested(list)
                        }
                    },
                    onResendVerificationEmail = {
                        currentUser.sendEmailVerification()
                            .addOnSuccessListener {
                                Toast.makeText(
                                    context,
                                    "Verification email sent to ${currentUser.email}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            .addOnFailureListener { error ->
                                Toast.makeText(
                                    context,
                                    error.localizedMessage ?: "Failed to send verification email",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                    },
                    onResetPasswordClick = {
                        currentUser.email?.let { viewModel.sendPasswordReset(it) }
                    },
                    onSignOutClick = {
                        destination = AppDestination.HOME
                        scope.launch {
                            DeltaSyncEngine.getInstance(context.applicationContext).clearAllLocalData()
                        }
                        viewModel.signOut()
                    },
                    onDeleteAccount = { password ->
                        viewModel.deleteAccount(
                            password = password,
                            onBeforeDeleteAuth = { uid ->
                                runCatching {
                                    val db = Firebase.firestore
                                    if (!username.isNullOrBlank()) {
                                        db.collection("usernames").document(username!!).delete()
                                    }
                                    db.collection("users").document(uid).delete()
                                    File(context.filesDir, "avatar_$uid.webp").delete()
                                }
                            },
                            onResult = { result ->
                                result.onSuccess {
                                    destination = AppDestination.HOME
                                    Toast.makeText(context, "Account deleted", Toast.LENGTH_SHORT).show()
                                }.onFailure { error ->
                                    Toast.makeText(
                                        context,
                                        error.localizedMessage ?: "Failed to delete account",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        )
                    },
                    modifier = modifier
                )
                AppDestination.UPDATES -> UpdateRoute(
                    onBack = { destination = AppDestination.SETTINGS },
                    modifier = modifier
                )
            }
        }
    } else {
        AuthScreen(
            uiState = uiState,
            onSignInEmail = { email, pass -> viewModel.signInWithEmail(email, pass) },
            onSignUpEmail = { name, email, pass, confirm ->
                viewModel.signUpWithEmail(name, email, pass, confirm)
            },
            onCheckUsernameAvailability = { candidate, onResult ->
                scope.launch {
                    val available = usernameRepo.isUsernameAvailable(candidate).getOrDefault(true)
                    onResult(available)
                }
            },
            onSuggestUsernames = { displayName, emailAddr, onResult ->
                scope.launch {
                    val list = usernameRepo.suggestAvailableUsernames(
                        displayName = displayName,
                        email = emailAddr,
                        count = 3
                    )
                    onResult(list)
                }
            },
            onForgotPassword = { email -> viewModel.sendPasswordReset(email) },
            onDismissError = { viewModel.clearMessages() },
            modifier = modifier
        )
    }
}
