/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik

import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dagger.hilt.android.AndroidEntryPoint
import io.github.furkansariboga.ayik.data.prefs.AppPreferences
import io.github.furkansariboga.ayik.presentation.HabitViewModel
import io.github.furkansariboga.ayik.presentation.add_entry.AddEntryScreen
import io.github.furkansariboga.ayik.presentation.dashboard.DashboardScreen
import io.github.furkansariboga.ayik.presentation.info.HelpResourcesScreen
import io.github.furkansariboga.ayik.presentation.info.LicensesScreen
import io.github.furkansariboga.ayik.presentation.info.PrivacyPolicyScreen
import io.github.furkansariboga.ayik.presentation.info.TermsScreen
import io.github.furkansariboga.ayik.presentation.lock.LockScreen
import io.github.furkansariboga.ayik.presentation.lock.SetupLockScreen
import io.github.furkansariboga.ayik.presentation.navigation.Screen
import io.github.furkansariboga.ayik.presentation.onboarding.OnboardingScreen
import io.github.furkansariboga.ayik.presentation.settings.SettingsScreen
import io.github.furkansariboga.ayik.security.SecurityManager
import io.github.furkansariboga.ayik.ui.theme.AYIKTheme
import io.github.furkansariboga.ayik.ui.theme.ThemeMode
import io.github.furkansariboga.ayik.util.MilestoneNotificationHelper
import io.github.furkansariboga.ayik.widget.WidgetUpdateManager
import io.github.furkansariboga.ayik.widget.WidgetDataHelper
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject lateinit var securityManager: SecurityManager
    @Inject lateinit var appPreferences: AppPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        MilestoneNotificationHelper.createNotificationChannel(this)

        // Initialize widget update schedule
        lifecycleScope.launch {
            val interval = WidgetDataHelper.getUpdateIntervalMinutes(this@MainActivity)
            WidgetUpdateManager.scheduleUpdates(this@MainActivity, interval)
        }

        setContent {
            var themeMode by remember { mutableStateOf(appPreferences.themeMode) }
            var dynamicColor by remember { mutableStateOf(appPreferences.dynamicColor) }
            var hideRecents by remember { mutableStateOf(securityManager.isHideRecentsEnabled) }
            var onboardingDone by remember { mutableStateOf(appPreferences.onboardingComplete) }

            // Block screenshots / hide content in recents while enabled (2.4).
            LaunchedEffect(hideRecents) {
                if (hideRecents) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }

            AYIKTheme(themeMode = themeMode, dynamicColor = dynamicColor) {
                if (!onboardingDone) {
                    OnboardingScreen(onComplete = {
                        appPreferences.onboardingComplete = true
                        onboardingDone = true
                    })
                } else {
                    var isUnlocked by remember { mutableStateOf(!securityManager.isLockEnabled) }

                    // Re-lock when the app is backgrounded (2.3).
                    val lifecycleOwner = LocalLifecycleOwner.current
                    DisposableEffect(lifecycleOwner) {
                        val observer = LifecycleEventObserver { _, event ->
                            if (event == Lifecycle.Event.ON_STOP && securityManager.isLockEnabled) {
                                isUnlocked = false
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                    }

                    if (!isUnlocked) {
                        LockScreen(securityManager = securityManager, onUnlocked = { isUnlocked = true })
                    } else {
                        AppContent(
                            securityManager = securityManager,
                            themeMode = themeMode,
                            onThemeModeChange = { appPreferences.themeMode = it; themeMode = it },
                            dynamicColor = dynamicColor,
                            onDynamicColorChange = { appPreferences.dynamicColor = it; dynamicColor = it },
                            hideRecents = hideRecents,
                            onHideRecentsChange = { securityManager.isHideRecentsEnabled = it; hideRecents = it }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppContent(
    securityManager: SecurityManager,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    dynamicColor: Boolean,
    onDynamicColorChange: (Boolean) -> Unit,
    hideRecents: Boolean,
    onHideRecentsChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val viewModel: HabitViewModel = hiltViewModel()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val exportSuccess = stringResource(R.string.export_success)
    val exportFailed = stringResource(R.string.export_failed)
    val importSuccess = stringResource(R.string.import_success)
    val importFailed = stringResource(R.string.import_failed)

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let {
            viewModel.exportData(context.contentResolver, it) { ok ->
                Toast.makeText(context, if (ok) exportSuccess else exportFailed, Toast.LENGTH_SHORT).show()
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            viewModel.importData(context.contentResolver, it) { ok ->
                Toast.makeText(context, if (ok) importSuccess else importFailed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    Scaffold(
        topBar = {
            if (currentRoute == Screen.Dashboard.route) {
                CenterAlignedTopAppBar(
                    title = { Text(stringResource(R.string.app_name)) },
                    actions = {
                        IconButton(onClick = { navController.navigate(Screen.Settings.route) }) {
                            Icon(Icons.Default.Settings, stringResource(R.string.settings))
                        }
                    }
                )
            }
        },
        floatingActionButton = {
            if (currentRoute == Screen.Dashboard.route) {
                AnimatedVisibility(visible = true, enter = scaleIn(tween(300)) + fadeIn(tween(300)), exit = scaleOut(tween(200)) + fadeOut(tween(200))) {
                    FloatingActionButton(onClick = { navController.navigate(Screen.AddEntry.createRoute()) }) {
                        Icon(Icons.Default.Add, stringResource(R.string.add_new_entry))
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController, startDestination = Screen.Dashboard.route, modifier = Modifier.padding(innerPadding),
            enterTransition = { fadeIn(tween(300)) + slideInHorizontally(tween(300)) { it / 4 } },
            exitTransition = { fadeOut(tween(200)) + slideOutHorizontally(tween(200)) { -it / 4 } },
            popEnterTransition = { fadeIn(tween(300)) + slideInHorizontally(tween(300)) { -it / 4 } },
            popExitTransition = { fadeOut(tween(200)) + slideOutHorizontally(tween(200)) { it / 4 } }
        ) {
            composable(Screen.Dashboard.route) {
                DashboardScreen(viewModel = viewModel, onAddEntryClick = { navController.navigate(Screen.AddEntry.createRoute()) }, onEditClick = { navController.navigate(Screen.AddEntry.createRoute(it)) })
            }
            composable(route = Screen.AddEntry.route, arguments = listOf(navArgument("habitId") { type = NavType.IntType; defaultValue = -1 })) { backStackEntry ->
                val habitId = backStackEntry.arguments?.getInt("habitId") ?: -1
                AddEntryScreen(viewModel = viewModel, onNavigateBack = { navController.popBackStack() }, habitId = if (habitId != -1) habitId else null)
            }
            composable(Screen.Settings.route) {
                SettingsScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onSetupLock = { navController.navigate(Screen.SetupLock.route) },
                    securityManager = securityManager,
                    themeMode = themeMode, onThemeModeChange = onThemeModeChange,
                    dynamicColor = dynamicColor, onDynamicColorChange = onDynamicColorChange,
                    hideRecents = hideRecents, onHideRecentsChange = onHideRecentsChange,
                    onExport = {
                        val name = "ayik-backup-${SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())}.json"
                        exportLauncher.launch(name)
                    },
                    onImport = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    onOpenHelp = { navController.navigate(Screen.Help.route) },
                    onOpenPrivacy = { navController.navigate(Screen.Privacy.route) },
                    onOpenTerms = { navController.navigate(Screen.Terms.route) },
                    onOpenLicenses = { navController.navigate(Screen.Licenses.route) }
                )
            }
            composable(Screen.SetupLock.route) {
                SetupLockScreen(securityManager = securityManager, onNavigateBack = { navController.popBackStack() })
            }
            composable(Screen.Help.route) { HelpResourcesScreen(onBack = { navController.popBackStack() }) }
            composable(Screen.Privacy.route) { PrivacyPolicyScreen(onBack = { navController.popBackStack() }) }
            composable(Screen.Terms.route) { TermsScreen(onBack = { navController.popBackStack() }) }
            composable(Screen.Licenses.route) { LicensesScreen(onBack = { navController.popBackStack() }) }
        }
    }
}
