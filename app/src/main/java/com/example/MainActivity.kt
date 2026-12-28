package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SettingsInputAntenna
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsInputAntenna
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutUser
import com.example.core.configureAppCheck
import com.example.data.CarePulseRepository
import com.example.data.DataUiState
import com.example.ui.CarePulseViewModel
import com.example.ui.components.FloatingStatusBanner
import com.example.ui.screens.AppointmentsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BridgeScreen
import com.example.ui.screens.ConfigScreen
import com.example.ui.screens.LiveLogScreen
import com.example.ui.theme.BridgeCyan
import com.example.ui.theme.CarePulseTheme
import com.example.ui.theme.ElectricVioletContainer
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.OnElectricVioletContainer
import com.example.ui.theme.TextSecondary
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

enum class AppDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    BRIDGE("bridge", R.string.nav_bridge, Icons.Rounded.SettingsInputAntenna, Icons.Outlined.SettingsInputAntenna),
    LOGS("logs", R.string.nav_logs, Icons.Rounded.Forum, Icons.Outlined.Forum),
    APPOINTMENTS("appointments", R.string.nav_appointments, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    CONFIG("config", R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            CarePulseTheme {
                CarePulseRoot()
            }
        }
    }
}

@Composable
private fun CarePulseRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val user = currentUser!!
        key(user.uid) {
            CarePulseShell(
                uid = user.uid,
                userEmail = user.email,
                userDisplayName = user.displayName,
            )
        }
    }
}

@Composable
private fun CarePulseShell(
    uid: String,
    userEmail: String?,
    userDisplayName: String?,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vm: CarePulseViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = context.applicationContext as Application
                CarePulseViewModel(
                    app = app,
                    repository = CarePulseRepository(app),
                )
            }
        },
    )

    val config by vm.bridgeConfigState.collectAsStateWithLifecycle()
    val runtime by vm.runtime.collectAsStateWithLifecycle()
    val appointmentsState by vm.appointmentsState.collectAsStateWithLifecycle()
    val logsState by vm.callLogsState.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(AppDestination.BRIDGE) }
    val recentLogs = (logsState as? DataUiState.Success)?.data.orEmpty()

    BackHandler(enabled = currentTab != AppDestination.BRIDGE) {
        currentTab = AppDestination.BRIDGE
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
    ) {
        val useRail = maxWidth >= 840.dp

        val mainContent: @Composable (Modifier) -> Unit = { contentModifier ->
            Column(
                modifier = contentModifier
                    .fillMaxSize()
                    .widthIn(max = if (useRail) 900.dp else 640.dp),
            ) {
                FloatingStatusBanner(
                    message = runtime.lastError ?: runtime.bannerMessage,
                    isError = runtime.lastError != null,
                    onDismiss = {
                        if (runtime.lastError != null) vm.dismissError() else vm.dismissBanner()
                    },
                )

                Box(modifier = Modifier.weight(1f)) {
                    when (currentTab) {
                        AppDestination.BRIDGE -> BridgeScreen(
                            config = config,
                            runtime = runtime,
                            recentLogs = recentLogs,
                            onToggleSipTrunk = vm::toggleSipTrunk,
                            onToggleBluetoothHfp = { enabled ->
                                vm.updateBridgeConfig { it.copy(bluetoothHfpEnabled = enabled) }
                            },
                            onToggleSpeakerFallback = { enabled ->
                                vm.updateBridgeConfig { it.copy(speakerFallbackEnabled = enabled) }
                            },
                            onRefreshBluetooth = vm::refreshBluetoothStatus,
                            onStartTestCall = { vm.startTestVoiceBridge(simulateIncomingRing = false) },
                            onSimulateIncomingCall = { vm.startTestVoiceBridge(simulateIncomingRing = true) },
                            onEndCall = { vm.endCall() },
                            onToggleMic = vm::toggleMicListening,
                            onToggleTtsMute = vm::toggleTtsMute,
                            onSendPhrase = vm::sendCallerText,
                            onClearLogs = vm::clearLogs,
                            onOpenFullLog = { currentTab = AppDestination.LOGS },
                        )
                        AppDestination.LOGS -> LiveLogScreen(
                            config = config,
                            runtime = runtime,
                            logsState = logsState,
                            onSendPhrase = vm::sendCallerText,
                            onStartCall = { vm.startTestVoiceBridge(simulateIncomingRing = false) },
                            onEndCall = { vm.endCall() },
                            onToggleMic = vm::toggleMicListening,
                            onToggleTtsMute = vm::toggleTtsMute,
                            onClearLogs = vm::clearLogs,
                        )
                        AppDestination.APPOINTMENTS -> AppointmentsScreen(
                            defaultHospital = config.hospitalName,
                            appointmentsState = appointmentsState,
                            onAddManual = vm::addManualAppointment,
                            onReschedule = vm::rescheduleAppointment,
                            onCancel = vm::cancelAppointment,
                            onDelete = vm::deleteAppointment,
                        )
                        AppDestination.CONFIG -> ConfigScreen(
                            userEmail = userEmail,
                            userDisplayName = userDisplayName,
                            config = config,
                            runtime = runtime,
                            onSaveConfig = vm::updateBridgeConfig,
                            onSignOut = {
                                vm.cleanupBeforeSignOut()
                                signOutUser(credentialManager, scope)
                            },
                        )
                    }
                }
            }
        }

        if (useRail) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                NavigationRail(
                    containerColor = ObsidianSurface,
                    modifier = Modifier.fillMaxHeight(),
                ) {
                    AppDestination.entries.forEach { dest ->
                        val selected = currentTab == dest
                        NavigationRailItem(
                            selected = selected,
                            onClick = { currentTab = dest },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = stringResource(dest.labelRes),
                                )
                            },
                            label = { Text(stringResource(dest.labelRes)) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = BridgeCyan,
                                selectedTextColor = OnElectricVioletContainer,
                                indicatorColor = ElectricVioletContainer,
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary,
                            ),
                            modifier = Modifier.testTag("nav_${dest.route}"),
                        )
                    }
                }
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    mainContent(Modifier)
                }
            }
        } else {
            Scaffold(
                containerColor = ObsidianBg,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar(
                        containerColor = ObsidianSurface,
                        windowInsets = WindowInsets.navigationBars,
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentTab == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = BridgeCyan,
                                    selectedTextColor = OnElectricVioletContainer,
                                    indicatorColor = ElectricVioletContainer,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary,
                                ),
                                modifier = Modifier.testTag("nav_${dest.route}"),
                            )
                        }
                    }
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    mainContent(Modifier)
                }
            }
        }
    }
}
