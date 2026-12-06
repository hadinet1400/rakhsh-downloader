package app.rakhsh.downloader.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.rakhsh.downloader.AppContainer
import app.rakhsh.downloader.R
import app.rakhsh.downloader.data.model.DownloadRequest
import app.rakhsh.downloader.data.prefs.AppSettings
import app.rakhsh.downloader.ui.add.AddDownloadSheet
import app.rakhsh.downloader.ui.detail.DetailScreen
import app.rakhsh.downloader.ui.downloads.DownloadsScreen
import app.rakhsh.downloader.ui.settings.SettingsScreen
import kotlinx.coroutines.launch

private object Routes {
    const val DOWNLOADS = "downloads"
    const val SETTINGS = "settings"
    const val DETAIL = "detail/{id}"

    fun detail(id: Long) = "detail/$id"
}

@Composable
fun RakhshNavHost(container: AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val scope = rememberCoroutineScope()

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

    LaunchedEffect(inbox) {
        val link = inbox ?: return@LaunchedEffect
        pendingUrl = link
        showAddSheet = true
        container.shareInbox.value = null
    }

    val showBottomBar = currentRoute == Routes.DOWNLOADS || currentRoute == Routes.SETTINGS

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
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
                    )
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
                )
            }

            composable(Routes.SETTINGS) {
                SettingsScreen(container = container)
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
            initialUrl = pendingUrl,
            onDismiss = {
                showAddSheet = false
                pendingUrl = ""
            },
            onSubmit = { url, name, category ->
                val valid = url.startsWith("http://") || url.startsWith("https://")
                if (valid) {
                    scope.launch {
                        container.manager.enqueue(
                            DownloadRequest(url = url, fileName = name, category = category),
                        )
                    }
                }
                valid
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
