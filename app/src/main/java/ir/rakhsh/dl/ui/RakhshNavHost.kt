package ir.rakhsh.dl.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import ir.rakhsh.dl.data.model.DownloadRequest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ir.rakhsh.dl.AppContainer
import ir.rakhsh.dl.R
import ir.rakhsh.dl.data.prefs.AppSettings
import ir.rakhsh.dl.ui.add.AddDownloadSheet
import ir.rakhsh.dl.ui.browser.BrowserScreen
import ir.rakhsh.dl.ui.detail.DetailScreen
import ir.rakhsh.dl.ui.downloads.DownloadsScreen
import ir.rakhsh.dl.ui.settings.AboutSettingsScreen
import ir.rakhsh.dl.ui.settings.AppearanceSettingsScreen
import ir.rakhsh.dl.ui.settings.BackupSettingsScreen
import ir.rakhsh.dl.ui.settings.DownloadSettingsScreen
import ir.rakhsh.dl.ui.settings.NetworkSettingsScreen
import ir.rakhsh.dl.ui.settings.NotificationsSettingsScreen
import ir.rakhsh.dl.ui.settings.ScheduleSettingsScreen
import ir.rakhsh.dl.ui.settings.SettingsHomeScreen
import ir.rakhsh.dl.ui.settings.PrivacyPolicyScreen
import ir.rakhsh.dl.ui.settings.SecuritySettingsScreen
import ir.rakhsh.dl.ui.settings.SettingsRoutes
import ir.rakhsh.dl.ui.settings.StorageSettingsScreen
import kotlinx.coroutines.launch

private object Routes {
    const val DOWNLOADS = "downloads"
    const val BROWSER = "browser"
    const val SETTINGS = "settings"
    const val DETAIL = "detail/{id}"

    fun detail(id: Long) = "detail/$id"
}

@Composable
fun RakhshNavHost(container: AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val scope = rememberCoroutineScope()
    val currentRoute = backStackEntry?.destination?.route

    val inbox by container.shareInbox.collectAsStateWithLifecycle()
    var showAddSheet by remember { mutableStateOf(false) }
    var pendingUrl by remember { mutableStateOf("") }

    val context = LocalContext.current
    val settings by container.settings.settings
        .collectAsStateWithLifecycle(initialValue = AppSettings())
    var askForNotifications by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { }

    LaunchedEffect(settings.notificationAsked) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return@LaunchedEffect
        if (settings.notificationAsked) return@LaunchedEffect
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) askForNotifications = true
        container.settings.setNotificationAsked(true)
    }

    val locked by container.lock.locked.collectAsStateWithLifecycle()

    /** Queues a link straight away, or shows the form when the user prefers to edit it. */
    suspend fun offerLink(link: String) {
        val quick = container.settings.settings.first().quickCapture
        if (quick) {
            // One tap in any browser's share sheet and the file is already downloading.
            runCatching { container.manager.enqueue(DownloadRequest(url = link, priority = 1)) }
        } else {
            pendingUrl = link
            showAddSheet = true
        }
    }

    // A link that was copied (not shared) only fills the form; the user decides to start it.
    LaunchedEffect(Unit) {
        container.clipInbox.collect { link ->
            if (link == null) return@collect
            container.clipInbox.value = null
            if (container.lock.locked.value) return@collect
            pendingUrl = link
            showAddSheet = true
        }
    }

    LaunchedEffect(inbox) {
        val link = inbox ?: return@LaunchedEffect
        container.shareInbox.value = null
        // A shared link is data too: while the lock is armed it waits instead of showing.
        if (container.lock.locked.value) {
            container.lock.holdLink(link)
            return@LaunchedEffect
        }
        offerLink(link)
    }

    // Once the lock opens, whatever arrived meanwhile is offered normally.
    LaunchedEffect(locked) {
        if (locked) return@LaunchedEffect
        val held = container.lock.releaseLinks()
        held.forEach { offerLink(it) }
    }

    val showBottomBar = currentRoute in setOf(
        Routes.DOWNLOADS,
        Routes.BROWSER,
        Routes.SETTINGS,
    )

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                Column {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant),
                    )
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                    ) {
                    NavigationBarItem(
                        selected = currentRoute == Routes.DOWNLOADS,
                        onClick = {
                            navController.navigate(Routes.DOWNLOADS) {
                                popUpTo(Routes.DOWNLOADS) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Filled.Download, contentDescription = null) },
                        label = { Text(stringResource(R.string.tab_downloads)) },
                        colors = navItemColors(),
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.BROWSER,
                        onClick = {
                            navController.navigate(Routes.BROWSER) {
                                popUpTo(Routes.DOWNLOADS) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Filled.Language, contentDescription = null) },
                        label = { Text(stringResource(R.string.tab_browser)) },
                        colors = navItemColors(),
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.SETTINGS,
                        onClick = {
                            navController.navigate(Routes.SETTINGS) {
                                popUpTo(Routes.DOWNLOADS) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                        label = { Text(stringResource(R.string.tab_settings)) },
                        colors = navItemColors(),
                    )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.DOWNLOADS,
            modifier = Modifier.padding(padding),
        ) {
            composable(Routes.DOWNLOADS) {
                DownloadsScreen(
                    container = container,
                    onOpenDetail = { id -> navController.navigate(Routes.detail(id)) },
                    onAddClick = {
                        pendingUrl = ""
                        showAddSheet = true
                    },
                    onQuickPaste = { link ->
                        scope.launch {
                            container.manager.enqueue(
                                DownloadRequest(url = link, priority = 1),
                            )
                        }
                    },
                )
            }

            composable(Routes.BROWSER) {
                BrowserScreen(
                    initialUrl = "",
                    onCapture = { captured ->
                        pendingUrl = captured.url
                        showAddSheet = true
                    },
                )
            }

            composable(Routes.SETTINGS) {
                SettingsHomeScreen(
                    container = container,
                    onOpen = { route -> navController.navigate(route) },
                )
            }

            composable(SettingsRoutes.DOWNLOAD) {
                DownloadSettingsScreen(container, onBack = { navController.popBackStack() })
            }

            composable(SettingsRoutes.APPEARANCE) {
                AppearanceSettingsScreen(container, onBack = { navController.popBackStack() })
            }

            composable(SettingsRoutes.NOTIFICATIONS) {
                NotificationsSettingsScreen(container, onBack = { navController.popBackStack() })
            }

            composable(SettingsRoutes.SCHEDULE) {
                ScheduleSettingsScreen(container, onBack = { navController.popBackStack() })
            }

            composable(SettingsRoutes.NETWORK) {
                NetworkSettingsScreen(container, onBack = { navController.popBackStack() })
            }

            composable(SettingsRoutes.STORAGE) {
                StorageSettingsScreen(container, onBack = { navController.popBackStack() })
            }

            composable(SettingsRoutes.BACKUP) {
                BackupSettingsScreen(container, onBack = { navController.popBackStack() })
            }

            composable(SettingsRoutes.ABOUT) {
                AboutSettingsScreen(container, onBack = { navController.popBackStack() })
            }

            composable(SettingsRoutes.SECURITY) {
                SecuritySettingsScreen(container, onBack = { navController.popBackStack() })
            }

            composable(SettingsRoutes.PRIVACY) {
                PrivacyPolicyScreen(onBack = { navController.popBackStack() })
            }

            composable(
                route = Routes.DETAIL,
                arguments = listOf(navArgument("id") { type = NavType.LongType }),
            ) { entry ->
                DetailScreen(
                    container = container,
                    id = entry.arguments?.getLong("id") ?: 0L,
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }

    if (showAddSheet) {
        AddDownloadSheet(
            container = container,
            initialUrl = pendingUrl,
            onDismiss = {
                showAddSheet = false
                pendingUrl = ""
            },
        )
    }

    if (askForNotifications) {
        AlertDialog(
            onDismissRequest = { askForNotifications = false },
            title = { Text(stringResource(R.string.permission_notif_title)) },
            text = { Text(stringResource(R.string.permission_notif_body)) },
            confirmButton = {
                TextButton(onClick = {
                    askForNotifications = false
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }) {
                    Text(stringResource(R.string.permission_notif_allow))
                }
            },
            dismissButton = {
                TextButton(onClick = { askForNotifications = false }) {
                    Text(stringResource(R.string.permission_notif_later))
                }
            },
        )
    }
}

/** One pill look for the active tab, matching the soft card language of the pages. */
@Composable
private fun navItemColors() = androidx.compose.material3.NavigationBarItemDefaults.colors(
    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
    selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
)
