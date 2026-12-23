package com.soumit.mine.auth

import android.graphics.Bitmap
import android.util.Patterns
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import com.soumit.mine.R
import com.soumit.mine.home.HomeScreen
import com.soumit.mine.settings.AppSettings
import com.soumit.mine.settings.AvatarRepository
import com.soumit.mine.settings.ProfileInfo
import com.soumit.mine.settings.ProfileScreen
import com.soumit.mine.settings.SettingsScreen
import com.soumit.mine.settings.ThemeMode
import com.soumit.mine.settings.UsernameRepository
import com.soumit.mine.ui.theme.MineTheme
import com.soumit.mine.update.UpdateRoute
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class AuthMode {
    SIGN_IN,
    SIGN_UP
}

private enum class AppDestination {
    HOME,
    SETTINGS,
    PROFILE,
    UPDATES
}

/**
 * Stateful composable wired to AuthViewModel.
 */
@Composable
fun AuthRoute(
    viewModel: AuthViewModel,
    appSettings: AppSettings = AppSettings(),
    onThemeModeChange: (ThemeMode) -> Unit = {},
    onDynamicColorChange: (Boolean) -> Unit = {},
    onAutoDownloadOnWifiChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    var destination by rememberSaveable { mutableStateOf(AppDestination.HOME) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val avatarRepo = remember(context) { AvatarRepository(context.applicationContext) }
    val usernameRepo = remember { UsernameRepository() }
    var avatarBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var username by remember { mutableStateOf<String?>(null) }
    var isUploadingAvatar by remember { mutableStateOf(false) }

    val currentUser = uiState.currentUser
    LaunchedEffect(currentUser?.uid) {
        val uid = currentUser?.uid
        if (uid == null) {
            avatarBitmap = null
            username = null
        } else {
            avatarBitmap = avatarRepo.loadCachedAvatar(uid)
            username = usernameRepo.getUsername(uid)
            val synced = avatarRepo.syncAvatarFromFirestore(uid)
            if (synced != null) {
                avatarBitmap = synced
            }
        }
    }

    if (currentUser != null) {
        BackHandler(enabled = destination != AppDestination.HOME) {
            destination = when (destination) {
                AppDestination.PROFILE, AppDestination.UPDATES -> AppDestination.SETTINGS
                AppDestination.SETTINGS -> AppDestination.HOME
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
                    onSettingsClick = { destination = AppDestination.SETTINGS }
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
                                    Toast.makeText(context, "Username updated to @$claimed", Toast.LENGTH_SHORT).show()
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
                        viewModel.signOut()
                    },
                    onDeleteAccount = { password ->
                        viewModel.deleteAccount(
                            password = password,
                            onBeforeDeleteAuth = { uid ->
                                runCatching {
                                    val db = com.google.firebase.Firebase.firestore
                                    if (!username.isNullOrBlank()) {
                                        db.collection("usernames").document(username!!).delete()
                                    }
                                    db.collection("users").document(uid).delete()
                                    java.io.File(context.filesDir, "avatar_$uid.webp").delete()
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

/**
 * Pure stateless Material 3 Expressive AuthScreen composable.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AuthScreen(
    uiState: AuthUiState,
    modifier: Modifier = Modifier,
    initialMode: AuthMode = AuthMode.SIGN_IN,
    onSignInEmail: (email: String, pass: String) -> Unit,
    onSignUpEmail: (name: String, email: String, pass: String, confirm: String) -> Unit,
    onForgotPassword: (email: String) -> Unit,
    onDismissError: () -> Unit,
    onCheckUsernameAvailability: (String, (Boolean) -> Unit) -> Unit = { _, cb -> cb(true) },
    onSuggestUsernames: (displayName: String, email: String, (List<String>) -> Unit) -> Unit = { _, _, _ -> }
) {
    var authMode by rememberSaveable { mutableStateOf(initialMode) }
    var name by rememberSaveable { mutableStateOf("") }
    var username by rememberSaveable { mutableStateOf("") }
    var hasEditedUsername by rememberSaveable { mutableStateOf(false) }
    var isCheckingUsername by remember { mutableStateOf(false) }
    var isUsernameAvailable by remember { mutableStateOf<Boolean?>(null) }
    var usernameSuggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var confirmPasswordVisible by rememberSaveable { mutableStateOf(false) }
    var showForgotPasswordDialog by rememberSaveable { mutableStateOf(false) }

    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()
    val colorScheme = MaterialTheme.colorScheme

    Surface(
        modifier = modifier.fillMaxSize(),
        color = colorScheme.surface
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(16.dp))

                    // Expressive Brand Emblem & Animated Header
                    AuthHeader(authMode = authMode)

                    Spacer(modifier = Modifier.height(28.dp))

                    // Expressive Pill Mode Selector
                    AuthModeSelector(
                        selectedMode = authMode,
                        onModeSelected = {
                            if (authMode != it) {
                                authMode = it
                                onDismissError()
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    // Elevated Expressive Form Container
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(32.dp),
                        color = colorScheme.surfaceContainerLow,
                        tonalElevation = 1.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 24.dp)
                        ) {
                            // Error / Success Banners
                            AnimatedVisibility(
                                visible = uiState.errorMessage != null,
                                enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                uiState.errorMessage?.let { msg ->
                                    AuthMessageBanner(
                                        message = msg,
                                        isError = true,
                                        onDismiss = onDismissError,
                                        modifier = Modifier.padding(bottom = 16.dp)
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = uiState.successMessage != null,
                                enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                uiState.successMessage?.let { msg ->
                                    AuthMessageBanner(
                                        message = msg,
                                        isError = false,
                                        onDismiss = onDismissError,
                                        modifier = Modifier.padding(bottom = 16.dp)
                                    )
                                }
                            }

                            val fieldColors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = colorScheme.surfaceContainerLowest,
                                unfocusedContainerColor = colorScheme.surfaceContainerLowest,
                                focusedBorderColor = colorScheme.primary,
                                unfocusedBorderColor = colorScheme.outlineVariant.copy(alpha = 0.8f),
                                focusedLeadingIconColor = colorScheme.primary,
                                unfocusedLeadingIconColor = colorScheme.onSurfaceVariant
                            )

                            // Full Name (Sign Up only)
                            AnimatedVisibility(
                                visible = authMode == AuthMode.SIGN_UP,
                                enter = expandVertically(tween(240)) + fadeIn(tween(200)),
                                exit = shrinkVertically(tween(200)) + fadeOut(tween(150))
                            ) {
                                Column {
                                    OutlinedTextField(
                                        value = name,
                                        onValueChange = { name = it },
                                        label = { Text("Full Name") },
                                        placeholder = { Text("Alex Morgan") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.Person,
                                                contentDescription = null
                                            )
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Text,
                                            imeAction = ImeAction.Next
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                        ),
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = fieldColors
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                }
                            }

                            // Auto-fill username from email prefix when user hasn't customized it
                            LaunchedEffect(email, authMode) {
                                if (authMode == AuthMode.SIGN_UP && !hasEditedUsername) {
                                    val prefix = email.substringBefore('@')
                                        .lowercase()
                                        .replace(Regex("[^a-z0-9._]"), "")
                                        .trim('.')
                                        .take(20)
                                    if (prefix.length >= 3) {
                                        username = prefix
                                    }
                                }
                            }

                            // Debounced username availability check & Gmail-style suggestions
                            LaunchedEffect(username, authMode) {
                                if (authMode != AuthMode.SIGN_UP) return@LaunchedEffect
                                val validationError = UsernameRepository.validate(username)
                                if (username.isEmpty() || validationError != null) {
                                    isCheckingUsername = false
                                    isUsernameAvailable = null
                                    usernameSuggestions = emptyList()
                                    return@LaunchedEffect
                                }
                                isCheckingUsername = true
                                delay(450L)
                                val snapshot = username
                                onCheckUsernameAvailability(snapshot) { available ->
                                    if (username == snapshot) {
                                        isCheckingUsername = false
                                        isUsernameAvailable = available
                                        if (available) {
                                            usernameSuggestions = emptyList()
                                        } else {
                                            onSuggestUsernames(name, email) { suggestions ->
                                                if (username == snapshot) {
                                                    usernameSuggestions = suggestions
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            val isEmailValid = email.isNotBlank() &&
                                Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()
                            val showEmailError = email.contains('@') && !isEmailValid
                            val passwordStrength = when {
                                password.isEmpty() -> 0
                                password.length < 6 -> 1
                                password.length >= 10 &&
                                    password.any(Char::isUpperCase) &&
                                    password.any(Char::isDigit) -> 3
                                password.length >= 8 &&
                                    (password.any(Char::isDigit) || password.any(Char::isUpperCase)) -> 2
                                else -> 1
                            }
                            val passwordsMatch = confirmPassword.isNotEmpty() && password == confirmPassword
                            val showConfirmError = confirmPassword.isNotEmpty() && password != confirmPassword
                            val isSignUpUsernameValid =
                                UsernameRepository.validate(username) == null &&
                                    isUsernameAvailable == true &&
                                    !isCheckingUsername
                            val isFormValid = if (authMode == AuthMode.SIGN_IN) {
                                isEmailValid && password.isNotEmpty()
                            } else {
                                name.trim().isNotEmpty() &&
                                    isEmailValid &&
                                    isSignUpUsernameValid &&
                                    password.length >= 6 &&
                                    passwordsMatch
                            }

                            // Email
                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it },
                                label = { Text("Email Address") },
                                placeholder = { Text("you@example.com") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Email,
                                        contentDescription = null
                                    )
                                },
                                isError = showEmailError,
                                supportingText = if (showEmailError) {
                                    { Text("Enter a valid email address") }
                                } else {
                                    null
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Next
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                ),
                                modifier = Modifier.fillMaxWidth(),
                                colors = fieldColors
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            // Username (Sign Up only, placed below Email)
                            AnimatedVisibility(
                                visible = authMode == AuthMode.SIGN_UP,
                                enter = expandVertically(tween(240)) + fadeIn(tween(200)),
                                exit = shrinkVertically(tween(200)) + fadeOut(tween(150))
                            ) {
                                Column {
                                    val signUpUsernameError = UsernameRepository.validate(username)
                                    val isTaken = isUsernameAvailable == false && signUpUsernameError == null
                                    OutlinedTextField(
                                        value = username,
                                        onValueChange = {
                                            hasEditedUsername = true
                                            username = it.lowercase().filterNot(Char::isWhitespace)
                                        },
                                        label = { Text("Username") },
                                        placeholder = { Text("alex_morgan") },
                                        prefix = { Text("@") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.AlternateEmail,
                                                contentDescription = null
                                            )
                                        },
                                        trailingIcon = {
                                            when {
                                                isCheckingUsername -> {
                                                    LoadingIndicator(
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                                isUsernameAvailable == true && signUpUsernameError == null -> {
                                                    Icon(
                                                        imageVector = Icons.Outlined.CheckCircle,
                                                        contentDescription = "Available",
                                                        tint = colorScheme.primary
                                                    )
                                                }
                                            }
                                        },
                                        isError = (username.isNotEmpty() && signUpUsernameError != null) || isTaken,
                                        supportingText = when {
                                            username.isNotEmpty() && signUpUsernameError != null -> {
                                                { Text(signUpUsernameError) }
                                            }
                                            isTaken -> {
                                                { Text("@$username is already taken") }
                                            }
                                            isUsernameAvailable == true && signUpUsernameError == null -> {
                                                { Text("@$username is available", color = colorScheme.primary) }
                                            }
                                            else -> null
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Ascii,
                                            imeAction = ImeAction.Next
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                        ),
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = fieldColors
                                    )
                                    AnimatedVisibility(visible = isTaken && usernameSuggestions.isNotEmpty()) {
                                        Column(modifier = Modifier.padding(top = 6.dp)) {
                                            Text(
                                                text = "Available suggestions:",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                usernameSuggestions.forEach { suggestion ->
                                                    AssistChip(
                                                        onClick = {
                                                            hasEditedUsername = true
                                                            username = suggestion
                                                            isUsernameAvailable = true
                                                            usernameSuggestions = emptyList()
                                                        },
                                                        label = { Text("@$suggestion") }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(14.dp))
                                }
                            }

                            // Password
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("Password") },
                                placeholder = { Text("Minimum 6 characters") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Lock,
                                        contentDescription = null
                                    )
                                },
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(
                                            imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                        )
                                    }
                                },
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = if (authMode == AuthMode.SIGN_IN) ImeAction.Done else ImeAction.Next
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) },
                                    onDone = {
                                        focusManager.clearFocus()
                                        if (authMode == AuthMode.SIGN_IN && !uiState.isLoading && isFormValid) {
                                            onSignInEmail(email.trim(), password)
                                        }
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth(),
                                colors = fieldColors
                            )

                            // Password Strength Indicator (Sign Up only)
                            AnimatedVisibility(visible = authMode == AuthMode.SIGN_UP && password.isNotEmpty()) {
                                val (label, color, progress) = when (passwordStrength) {
                                    3 -> Triple("Strong", colorScheme.primary, 1f)
                                    2 -> Triple("Fair", colorScheme.tertiary, 0.66f)
                                    else -> Triple("Weak", colorScheme.error, 0.33f)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp, start = 4.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        color = color,
                                        trackColor = colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(4.dp)
                                            .clip(CircleShape)
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = color,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            // Confirm Password (Sign Up only)
                            AnimatedVisibility(
                                visible = authMode == AuthMode.SIGN_UP,
                                enter = expandVertically(tween(240)) + fadeIn(tween(200)),
                                exit = shrinkVertically(tween(200)) + fadeOut(tween(150))
                            ) {
                                Column {
                                    Spacer(modifier = Modifier.height(14.dp))
                                    OutlinedTextField(
                                        value = confirmPassword,
                                        onValueChange = { confirmPassword = it },
                                        label = { Text("Confirm Password") },
                                        placeholder = { Text("Re-enter password") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.Lock,
                                                contentDescription = null
                                            )
                                        },
                                        trailingIcon = {
                                            IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                                                Icon(
                                                    imageVector = if (confirmPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                    contentDescription = if (confirmPasswordVisible) "Hide password" else "Show password"
                                                )
                                            }
                                        },
                                        isError = showConfirmError,
                                        supportingText = when {
                                            showConfirmError -> { { Text("Passwords don't match") } }
                                            passwordsMatch -> {
                                                { Text("Passwords match", color = colorScheme.primary) }
                                            }
                                            else -> null
                                        },
                                        visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Password,
                                            imeAction = ImeAction.Done
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onDone = {
                                                focusManager.clearFocus()
                                                if (!uiState.isLoading && isFormValid) {
                                                    onSignUpEmail(name.trim(), email.trim(), password, confirmPassword)
                                                }
                                            }
                                        ),
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = fieldColors
                                    )
                                }
                            }

                            // Forgot Password (Sign In only)
                            if (authMode == AuthMode.SIGN_IN) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    TextButton(
                                        onClick = { showForgotPasswordDialog = true },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "Forgot password?",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                color = colorScheme.primary
                                            )
                                        )
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.height(20.dp))
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Expressive Pill Primary Action Button with bouncy spring press
                            val ctaInteraction = remember { MutableInteractionSource() }
                            val ctaPressed by ctaInteraction.collectIsPressedAsState()
                            val ctaScale by animateFloatAsState(
                                targetValue = if (ctaPressed) 0.97f else 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                label = "cta_scale"
                            )
                            val ctaRadius by animateDpAsState(
                                targetValue = if (ctaPressed) 18.dp else 28.dp,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                label = "cta_radius"
                            )

                            Button(
                                onClick = {
                                    focusManager.clearFocus()
                                    if (authMode == AuthMode.SIGN_IN) {
                                        onSignInEmail(email.trim(), password)
                                    } else {
                                        onSignUpEmail(name.trim(), email.trim(), password, confirmPassword)
                                    }
                                },
                                enabled = !uiState.isLoading && isFormValid,
                                interactionSource = ctaInteraction,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .graphicsLayer {
                                        scaleX = ctaScale
                                        scaleY = ctaScale
                                    },
                                shape = RoundedCornerShape(ctaRadius),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colorScheme.primary,
                                    contentColor = colorScheme.onPrimary
                                ),
                                elevation = ButtonDefaults.buttonElevation(
                                    defaultElevation = 2.dp,
                                    pressedElevation = 0.dp
                                )
                            ) {
                                AnimatedContent(
                                    targetState = uiState.isLoading,
                                    transitionSpec = {
                                        fadeIn(tween(180)) togetherWith fadeOut(tween(150))
                                    },
                                    label = "auth_cta_content"
                                ) { loading ->
                                    if (loading) {
                                        LoadingIndicator(
                                            modifier = Modifier.size(24.dp),
                                            color = colorScheme.onPrimary
                                        )
                                    } else {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = if (authMode == AuthMode.SIGN_IN) "Sign In" else "Create Account",
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                    letterSpacing = 0.2.sp
                                                )
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Expressive Footer Switch
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = if (authMode == AuthMode.SIGN_IN) "New here? " else "Already have an account? ",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (authMode == AuthMode.SIGN_IN) "Create an account" else "Sign in",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.primary
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    authMode = if (authMode == AuthMode.SIGN_IN) AuthMode.SIGN_UP else AuthMode.SIGN_IN
                                    onDismissError()
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    if (showForgotPasswordDialog) {
        ForgotPasswordDialog(
            initialEmail = email,
            onDismiss = { showForgotPasswordDialog = false },
            onSendReset = { resetEmail ->
                showForgotPasswordDialog = false
                onForgotPassword(resetEmail)
            }
        )
    }
}

@Composable
private fun AuthHeader(
    authMode: AuthMode,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val badgeRotation by animateFloatAsState(
        targetValue = if (authMode == AuthMode.SIGN_IN) 0f else 12f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "badge_rotation"
    )
    val badgeRadius by animateDpAsState(
        targetValue = if (authMode == AuthMode.SIGN_IN) 24.dp else 36.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "badge_radius"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier
                .size(76.dp)
                .graphicsLayer { rotationZ = badgeRotation },
            shape = RoundedCornerShape(badgeRadius),
            tonalElevation = 3.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_background),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = "Mine Logo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        AnimatedContent(
            targetState = authMode,
            transitionSpec = {
                fadeIn(tween(220, easing = FastOutSlowInEasing)) togetherWith
                    fadeOut(tween(150))
            },
            label = "auth_header_text"
        ) { mode ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (mode == AuthMode.SIGN_IN) "Welcome back" else "Create your account",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.75).sp
                    ),
                    color = colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (mode == AuthMode.SIGN_IN) {
                        "Sign in to continue to Mine"
                    } else {
                        "Set up your profile in a few seconds"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun AuthModeSelector(
    selectedMode: AuthMode,
    onModeSelected: (AuthMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AuthSelectorTab(
                label = "Sign In",
                selected = selectedMode == AuthMode.SIGN_IN,
                onClick = { onModeSelected(AuthMode.SIGN_IN) },
                modifier = Modifier.weight(1f)
            )
            AuthSelectorTab(
                label = "Sign Up",
                selected = selectedMode == AuthMode.SIGN_UP,
                onClick = { onModeSelected(AuthMode.SIGN_UP) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun AuthSelectorTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val backgroundColor by animateColorAsState(
        targetValue = if (selected) colorScheme.primaryContainer else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "tab_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "tab_content"
    )
    val tabCorner by animateDpAsState(
        targetValue = if (selected) 24.dp else 12.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "tab_corner"
    )

    Surface(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(tabCorner))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        shape = RoundedCornerShape(tabCorner),
        color = backgroundColor
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = contentColor
            )
        }
    }
}

@Composable
private fun AuthMessageBanner(
    message: String,
    isError: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val containerColor = if (isError) {
        colorScheme.errorContainer
    } else {
        colorScheme.primaryContainer
    }
    val contentColor = if (isError) {
        colorScheme.onErrorContainer
    } else {
        colorScheme.onPrimaryContainer
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isError) Icons.Rounded.ErrorOutline else Icons.Outlined.CheckCircle,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.Medium
                ),
                color = contentColor,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Dismiss message",
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun ForgotPasswordDialog(
    initialEmail: String,
    onDismiss: () -> Unit,
    onSendReset: (String) -> Unit
) {
    var resetEmail by rememberSaveable { mutableStateOf(initialEmail) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        icon = {
            Icon(
                imageVector = Icons.Rounded.LockReset,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Reset password",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.SemiBold
                )
            )
        },
        text = {
            Column {
                Text(
                    text = "Enter your email address and we'll send you a link to reset your password.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = resetEmail,
                    onValueChange = { resetEmail = it },
                    label = { Text("Email Address") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            FilledTonalButton(
                onClick = { onSendReset(resetEmail.trim()) },
                shape = CircleShape
            ) {
                Text("Send Link")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun ForgotPasswordDialogCard(
    initialEmail: String,
    onDismiss: () -> Unit,
    onSendReset: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var resetEmail by rememberSaveable { mutableStateOf(initialEmail) }
    val colorScheme = MaterialTheme.colorScheme

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        shape = RoundedCornerShape(28.dp),
        color = colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.LockReset,
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Reset password",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.SemiBold
                ),
                color = colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Enter your email address and we'll send you a link to reset your password.",
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = resetEmail,
                onValueChange = { resetEmail = it },
                label = { Text("Email Address") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Done
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
                Spacer(modifier = Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = { onSendReset(resetEmail.trim()) },
                    shape = CircleShape
                ) {
                    Text("Send Link")
                }
            }
        }
    }
}

// ==========================================
// PREVIEWS
// ==========================================

@Preview(name = "Sign In - Light", showBackground = true)
@Composable
fun AuthScreenSignInLightPreview() {
    MineTheme(darkTheme = false) {
        AuthScreen(
            uiState = AuthUiState(),
            initialMode = AuthMode.SIGN_IN,
            onSignInEmail = { _, _ -> },
            onSignUpEmail = { _, _, _, _ -> },
            onForgotPassword = {},
            onDismissError = {}
        )
    }
}

@Preview(name = "Sign In - Dark", showBackground = true)
@Composable
fun AuthScreenSignInDarkPreview() {
    MineTheme(darkTheme = true) {
        AuthScreen(
            uiState = AuthUiState(),
            initialMode = AuthMode.SIGN_IN,
            onSignInEmail = { _, _ -> },
            onSignUpEmail = { _, _, _, _ -> },
            onForgotPassword = {},
            onDismissError = {}
        )
    }
}

@Preview(name = "Sign Up - Light", showBackground = true)
@Composable
fun AuthScreenSignUpLightPreview() {
    MineTheme(darkTheme = false) {
        AuthScreen(
            uiState = AuthUiState(),
            initialMode = AuthMode.SIGN_UP,
            onSignInEmail = { _, _ -> },
            onSignUpEmail = { _, _, _, _ -> },
            onForgotPassword = {},
            onDismissError = {}
        )
    }
}

@Preview(name = "Sign Up - Dark", showBackground = true)
@Composable
fun AuthScreenSignUpDarkPreview() {
    MineTheme(darkTheme = true) {
        AuthScreen(
            uiState = AuthUiState(),
            initialMode = AuthMode.SIGN_UP,
            onSignInEmail = { _, _ -> },
            onSignUpEmail = { _, _, _, _ -> },
            onForgotPassword = {},
            onDismissError = {}
        )
    }
}

@Preview(name = "Sign In - Loading", showBackground = true)
@Composable
fun AuthScreenLoadingPreview() {
    MineTheme {
        AuthScreen(
            uiState = AuthUiState(isLoading = true),
            onSignInEmail = { _, _ -> },
            onSignUpEmail = { _, _, _, _ -> },
            onForgotPassword = {},
            onDismissError = {}
        )
    }
}

@Preview(name = "Sign In - Error State", showBackground = true)
@Composable
fun AuthScreenErrorPreview() {
    MineTheme {
        AuthScreen(
            uiState = AuthUiState(
                errorMessage = "Incorrect email or password. Please try again."
            ),
            onSignInEmail = { _, _ -> },
            onSignUpEmail = { _, _, _, _ -> },
            onForgotPassword = {},
            onDismissError = {}
        )
    }
}

@Preview(name = "Forgot Password Dialog", showBackground = true)
@Composable
fun ForgotPasswordDialogPreview() {
    MineTheme {
        ForgotPasswordDialogCard(
            initialEmail = "alex@example.com",
            onDismiss = {},
            onSendReset = {}
        )
    }
}

@Preview(name = "Sign In - Success State", showBackground = true)
@Composable
fun AuthScreenSuccessPreview() {
    MineTheme {
        AuthScreen(
            uiState = AuthUiState(
                successMessage = "Password reset email sent to alex@example.com"
            ),
            onSignInEmail = { _, _ -> },
            onSignUpEmail = { _, _, _, _ -> },
            onForgotPassword = {},
            onDismissError = {}
        )
    }
}

@Preview(name = "Sign Up - Loading", showBackground = true)
@Composable
fun AuthScreenSignUpLoadingPreview() {
    MineTheme {
        AuthScreen(
            uiState = AuthUiState(isLoading = true),
            initialMode = AuthMode.SIGN_UP,
            onSignInEmail = { _, _ -> },
            onSignUpEmail = { _, _, _, _ -> },
            onForgotPassword = {},
            onDismissError = {}
        )
    }
}

@Preview(name = "Sign Up - Error State", showBackground = true)
@Composable
fun AuthScreenSignUpErrorPreview() {
    MineTheme {
        AuthScreen(
            uiState = AuthUiState(
                errorMessage = "Passwords do not match"
            ),
            initialMode = AuthMode.SIGN_UP,
            onSignInEmail = { _, _ -> },
            onSignUpEmail = { _, _, _, _ -> },
            onForgotPassword = {},
            onDismissError = {}
        )
    }
}

@Preview(name = "Forgot Password Dialog - Dark", showBackground = true)
@Composable
fun ForgotPasswordDialogDarkPreview() {
    MineTheme(darkTheme = true) {
        ForgotPasswordDialogCard(
            initialEmail = "alex@example.com",
            onDismiss = {},
            onSendReset = {}
        )
    }
}
