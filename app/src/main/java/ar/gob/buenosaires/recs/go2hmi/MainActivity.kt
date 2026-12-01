package ar.gob.buenosaires.recs.go2hmi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.gob.buenosaires.recs.go2hmi.ui.screens.HistoryLogScreen
import ar.gob.buenosaires.recs.go2hmi.ui.screens.MainSupervisionScreen
import ar.gob.buenosaires.recs.go2hmi.ui.screens.MissionReportsScreen
import ar.gob.buenosaires.recs.go2hmi.ui.screens.RobotSelectionScreen
import ar.gob.buenosaires.recs.go2hmi.ui.theme.Go2HmiTheme
import ar.gob.buenosaires.recs.go2hmi.ui.viewmodel.OperatorViewModel

/**
 * Destinos principales de la barra de navegación inferior (M3 NavigationBar).
 */
private enum class AppDestination(
    val label: String,
    val icon: ImageVector
) {
    UNITS("Unidades", Icons.Rounded.SmartToy),
    SUPERVISION("Supervisión HMI", Icons.Rounded.Dashboard),
    REPORTS("Informes", Icons.Rounded.Description),
    HISTORY("Historial Local", Icons.Rounded.History)
}

/**
 * Activity principal de la app con Jetpack Compose.
 *
 * Obtiene el [OperatorViewModel] inyectándole las dependencias desde [RecsGo2Application]
 * sin que la pantalla conozca el simulador ni la base de datos Room.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: OperatorViewModel by viewModels {
        val container = (application as RecsGo2Application).container
        OperatorViewModel.Factory(
            repository = container.robotRepository,
            simulationController = container.simulationController,
            timeProvider = container.timeProvider
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var isDarkThemeManuallySet by rememberSaveable { mutableStateOf<Boolean?>(null) }
            val systemDarkTheme = isSystemInDarkTheme()
            val isDarkTheme = isDarkThemeManuallySet ?: systemDarkTheme

            Go2HmiTheme(darkTheme = isDarkTheme, dynamicColor = false) {
                RecsGo2HmiApp(
                    viewModel = viewModel,
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = { isDarkThemeManuallySet = !isDarkTheme }
                )
            }
        }
    }
}

/**
 * Raíz Compose de la aplicación.
 *
 * Observa `viewModel.uiState` respetando el ciclo de vida (`collectAsStateWithLifecycle`)
 * y pasa únicamente datos inmutables y callbacks de eventos hacia las pantallas hijas.
 */
@Composable
private fun RecsGo2HmiApp(
    viewModel: OperatorViewModel,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val missionReports by viewModel.missionReports.collectAsStateWithLifecycle()
    val selectedReport by viewModel.selectedReport.collectAsStateWithLifecycle()
    var currentDestination by rememberSaveable { mutableStateOf(AppDestination.UNITS) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                AppDestination.entries.forEach { dest ->
                    NavigationBarItem(
                        selected = currentDestination == dest,
                        onClick = { currentDestination = dest },
                        icon = {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = dest.label
                            )
                        },
                        label = {
                            Text(
                                text = dest.label,
                                maxLines = 1
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            when (currentDestination) {
                AppDestination.UNITS -> RobotSelectionScreen(
                    telemetry = uiState.telemetry,
                    isDataStale = uiState.isDataStale,
                    onOpenConsole = { currentDestination = AppDestination.SUPERVISION },
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = onToggleTheme
                )

                AppDestination.SUPERVISION -> MainSupervisionScreen(
                    uiState = uiState,
                    onNavigateBackToUnits = { currentDestination = AppDestination.UNITS },
                    onCommandRequested = viewModel::onCommandRequested,
                    onConfirmPendingCommand = viewModel::confirmPendingCommand,
                    onDismissPendingConfirmation = viewModel::dismissPendingConfirmation,
                    onDismissCriticalAlertDialog = viewModel::dismissCriticalAlertDialog,
                    onTriggerScenario = viewModel::triggerScenario,
                    onToggleForcedDisconnection = viewModel::toggleForcedDisconnection,
                    onToggleForceRejectNextCommand = viewModel::toggleForceRejectNextCommand,
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = onToggleTheme
                )

                AppDestination.REPORTS -> MissionReportsScreen(
                    reports = missionReports,
                    selectedReport = selectedReport,
                    onOpenReport = viewModel::openMissionReport,
                    onCloseReport = viewModel::closeMissionReport,
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = onToggleTheme
                )

                AppDestination.HISTORY -> HistoryLogScreen(
                    events = uiState.historyEvents,
                    onClearHistory = viewModel::clearHistory,
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = onToggleTheme,
                    onOpenMissionReport = { missionId ->
                        viewModel.openMissionReportForMission(missionId) {
                            currentDestination = AppDestination.REPORTS
                        }
                    }
                )
            }
        }
    }
}
