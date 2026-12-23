package com.soumit.mine

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import com.soumit.mine.auth.AuthRoute
import com.soumit.mine.auth.AuthScreen
import com.soumit.mine.auth.AuthUiState
import com.soumit.mine.auth.AuthViewModel
import com.soumit.mine.settings.AppPreferences
import com.soumit.mine.settings.AppSettings
import com.soumit.mine.settings.ThemeMode
import com.soumit.mine.sync.DeltaSyncEngine
import com.soumit.mine.sync.DeltaSyncWorker
import com.soumit.mine.ui.theme.MineTheme
import com.soumit.mine.update.UpdateCheckWorker
import com.soumit.mine.update.UpdateRoute
import com.soumit.mine.update.UpdateViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        UpdateCheckWorker.schedule(applicationContext)
        DeltaSyncWorker.schedule(applicationContext)

        setContent {
            val prefs = remember { AppPreferences(applicationContext) }
            val appSettings by prefs.settingsFlow.collectAsState(initial = AppSettings())
            val scope = rememberCoroutineScope()

            val darkTheme = when (appSettings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            MineTheme(
                darkTheme = darkTheme,
                dynamicColor = appSettings.dynamicColor
            ) {
                val authViewModel: AuthViewModel = viewModel()
                val authUiState by authViewModel.uiState.collectAsState()
                val updateViewModel: UpdateViewModel = viewModel()
                val updateUiState by updateViewModel.uiState.collectAsState()

                LaunchedEffect(Unit) {
                    updateViewModel.enableAutoUpdate()
                }

                LaunchedEffect(authUiState.currentUser?.uid) {
                    val uid = authUiState.currentUser?.uid
                    if (uid != null) {
                        DeltaSyncEngine.getInstance(applicationContext).syncAll(uid)
                    }
                }

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (updateUiState.updateInfo != null) {
                            UpdateRoute(
                                onBack = {},
                                isForcedUpdate = true,
                                updateViewModel = updateViewModel,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            AuthRoute(
                                viewModel = authViewModel,
                                appSettings = appSettings,
                                onThemeModeChange = { mode ->
                                    scope.launch { prefs.setThemeMode(mode) }
                                },
                                onDynamicColorChange = { enabled ->
                                    scope.launch { prefs.setDynamicColor(enabled) }
                                },
                                onAutoDownloadOnWifiChange = { enabled ->
                                    scope.launch { prefs.setAutoDownloadOnWifi(enabled) }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "App Sign In Preview", showBackground = true)
@Composable
fun MainAuthPreview() {
    MineTheme {
        AuthScreen(
            uiState = AuthUiState(),
            onSignInEmail = { _, _ -> },
            onSignUpEmail = { _, _, _, _ -> },
            onForgotPassword = {},
            onDismissError = {}
        )
    }
}
