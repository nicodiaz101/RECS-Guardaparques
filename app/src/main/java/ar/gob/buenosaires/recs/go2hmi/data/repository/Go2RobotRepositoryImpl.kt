package ar.gob.buenosaires.recs.go2hmi.data.repository

import ar.gob.buenosaires.recs.go2hmi.data.local.room.HistoryEventDao
import ar.gob.buenosaires.recs.go2hmi.data.local.room.HistoryEventEntity
import ar.gob.buenosaires.recs.go2hmi.data.local.room.MissionReportDao
import ar.gob.buenosaires.recs.go2hmi.data.local.room.MissionReportEntity
import ar.gob.buenosaires.recs.go2hmi.data.report.MissionReportFormatter
import ar.gob.buenosaires.recs.go2hmi.data.report.MissionReportJson
import ar.gob.buenosaires.recs.go2hmi.data.report.MissionReportRecorder
import ar.gob.buenosaires.recs.go2hmi.data.report.ReportFileStorage
import ar.gob.buenosaires.recs.go2hmi.data.simulator.RobotTelemetryDataSource
import ar.gob.buenosaires.recs.go2hmi.data.simulator.SimulationDomainEvent
import ar.gob.buenosaires.recs.go2hmi.domain.model.AlertCategory
import ar.gob.buenosaires.recs.go2hmi.domain.model.AlertSeverity
import ar.gob.buenosaires.recs.go2hmi.domain.model.CommandExecutionState
import ar.gob.buenosaires.recs.go2hmi.domain.model.CommandStatusReport
import ar.gob.buenosaires.recs.go2hmi.domain.model.HistoryEventCategory
import ar.gob.buenosaires.recs.go2hmi.domain.model.HistoryEventItem
import ar.gob.buenosaires.recs.go2hmi.domain.model.MissionReport
import ar.gob.buenosaires.recs.go2hmi.domain.model.MissionReportSummary
import ar.gob.buenosaires.recs.go2hmi.domain.model.RecsTrailWaypoints
import ar.gob.buenosaires.recs.go2hmi.domain.model.RobotCommandType
import ar.gob.buenosaires.recs.go2hmi.domain.model.SimulationScenario
import ar.gob.buenosaires.recs.go2hmi.domain.model.TelemetrySnapshot
import ar.gob.buenosaires.recs.go2hmi.domain.repository.Go2RobotRepository
import ar.gob.buenosaires.recs.go2hmi.domain.repository.RobotSimulationController
import ar.gob.buenosaires.recs.go2hmi.domain.util.SystemTimeProvider
import ar.gob.buenosaires.recs.go2hmi.domain.util.TimeProvider
import java.io.Closeable
import java.util.Locale
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Implementación única del repositorio del robot y del controlador de simulación.
 *
 * Coordina la fuente de telemetría ([RobotTelemetryDataSource]) con la persistencia local
 * en Room ([HistoryEventDao]). Al depender de la interfaz [RobotTelemetryDataSource] en
 * lugar de una clase concreta y separar [Go2RobotRepository] de [RobotSimulationController],
 * la capa de dominio y UI quedan completamente aisladas del motor simulado.
 */
class Go2RobotRepositoryImpl(
    private val dataSource: RobotTelemetryDataSource,
    private val historyDao: HistoryEventDao,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val timeProvider: TimeProvider = SystemTimeProvider,
    /** Destino de los informes de misión; `null` desactiva la generación (ej. en tests). */
    private val reportStorage: ReportFileStorage? = null,
    /** Tabla de informes para leerlos desde la app; `null` desactiva el guardado en Room. */
    private val reportDao: MissionReportDao? = null,
    private val reportFormatter: MissionReportFormatter = MissionReportFormatter()
) : Go2RobotRepository, RobotSimulationController, Closeable {

    private val repoScope = CoroutineScope(SupervisorJob() + ioDispatcher)

    override val telemetryFlow: StateFlow<TelemetrySnapshot> = dataSource.telemetryFlow
    override val lastCommandStatusFlow: StateFlow<CommandStatusReport> = dataSource.lastCommandStatusFlow
    override val isPausedFromRthFlow: StateFlow<Boolean> = dataSource.isPausedFromRthFlow

    override val isForcedDisconnectedFlow: StateFlow<Boolean> = dataSource.isForcedDisconnectedFlow
    override val isForceRejectNextCommandFlow: StateFlow<Boolean> = dataSource.isForceRejectNextCommandFlow
    override val activeScenarioFlow: StateFlow<SimulationScenario> = dataSource.activeScenarioFlow

    override val historyEventsFlow: Flow<List<HistoryEventItem>> =
        historyDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    init {
        repoScope.launch {
            seedInitialHistoryIfEmpty()
        }
        repoScope.launch {
            dataSource.domainEventsFlow.collect { event ->
                persistDomainEvent(event)
            }
        }
        if (reportStorage != null || reportDao != null) {
            repoScope.launch {
                val recorder = MissionReportRecorder()
                dataSource.telemetryFlow.collect { snapshot ->
                    recorder.onTelemetry(snapshot)?.let { report -> exportMissionReport(report) }
                }
            }
        }
    }

    override val missionReportsFlow: Flow<List<MissionReportSummary>> =
        reportDao?.observeSummaries()?.map { rows -> rows.map { it.toDomain() } } ?: flowOf(emptyList())

    override suspend fun getMissionReport(id: Long): MissionReport? {
        val entity = reportDao?.getById(id) ?: return null
        return runCatching { MissionReportJson.decode(entity.reportJson) }.getOrNull()
    }

    override suspend fun findMissionReportId(missionId: String): Long? =
        reportDao?.findLatestIdForMission(missionId)

    /**
     * Guarda el informe de la misión en Room (para leerlo desde la app) y como archivos
     * (.txt legible + .csv por punto), y deja constancia en el historial.
     * Un fallo de escritura no frena la telemetría.
     */
    private suspend fun exportMissionReport(report: MissionReport) {
        val lastPoint = report.readings.lastOrNull()
        val waypointCode = lastPoint?.waypointCode ?: RecsTrailWaypoints.byIndex(0).code
        val coords = lastPoint?.let { String.format(Locale.US, "%.4f, %.4f", it.latitude, it.longitude) } ?: ""
        val baseName = reportFormatter.baseFileName(report)

        val fileResult = reportStorage?.let { storage ->
            runCatching {
                val txtPath = storage.save("$baseName.txt", "text/plain", reportFormatter.toText(report))
                storage.save("$baseName.csv", "text/csv", reportFormatter.toCsv(report))
                txtPath
            }
        }
        val txtPath = fileResult?.getOrNull()

        val savedInApp = reportDao?.let { dao ->
            runCatching {
                dao.insert(
                    MissionReportEntity(
                        missionId = report.missionId,
                        startedAtEpochMs = report.startedAtEpochMs,
                        finishedAtEpochMs = report.finishedAtEpochMs,
                        outcome = report.outcome.name,
                        pointsCount = report.readings.size,
                        alertsCount = report.alerts.size,
                        fileLocation = txtPath,
                        reportJson = MissionReportJson.encode(report)
                    )
                )
            }.isSuccess
        } ?: false

        val fileError = fileResult?.exceptionOrNull()
        val entity = if (fileError == null || savedInApp) {
            val where = buildList {
                if (savedInApp) add("Ver en pestaña Informes")
                if (txtPath != null) add("Archivo: $txtPath (+ .csv)")
            }.joinToString(" • ")
            HistoryEventEntity(
                timestampEpochMs = timeProvider.nowEpochMs(),
                category = HistoryEventCategory.MISSION.name,
                severity = if (fileError == null) AlertSeverity.INFO.name else AlertSeverity.WARNING.name,
                title = "Informe de misión ${report.missionId} generado",
                details = "${report.outcome.label} • ${report.readings.size} puntos registrados • $where",
                waypointCode = waypointCode,
                coordinates = coords
            )
        } else {
            HistoryEventEntity(
                timestampEpochMs = timeProvider.nowEpochMs(),
                category = HistoryEventCategory.MISSION.name,
                severity = AlertSeverity.WARNING.name,
                title = "No se pudo guardar el informe de ${report.missionId}",
                details = fileError.message ?: fileError.javaClass.simpleName,
                waypointCode = waypointCode,
                coordinates = coords
            )
        }
        historyDao.insertAndPrune(entity)
    }

    override suspend fun sendCommand(command: RobotCommandType, alertIdToAck: String?) {
        // Corremos el envío y el guardado en Room sobre repoScope para que no se corten
        // a mitad de camino si se recrea o destruye el ViewModel.
        repoScope.async {
            val result = dataSource.processCommand(command = command, alertIdToAck = alertIdToAck)
            val snap = dataSource.telemetryFlow.value
            val wp = RecsTrailWaypoints.byIndex(snap.currentWaypointIndex)
            val coords = String.format(Locale.US, "%.4f, %.4f", snap.latitude, snap.longitude)

            val severity = when (result.state) {
                CommandExecutionState.CONFIRMED -> AlertSeverity.INFO
                CommandExecutionState.REJECTED -> AlertSeverity.CRITICAL
                CommandExecutionState.NO_RESPONSE -> AlertSeverity.WARNING
                else -> AlertSeverity.INFO
            }

            historyDao.insertAndPrune(
                HistoryEventEntity(
                    timestampEpochMs = result.timestampEpochMs,
                    category = HistoryEventCategory.COMMAND.name,
                    severity = severity.name,
                    title = "Comando ${command.name} -> ${result.state.name}",
                    details = result.message,
                    waypointCode = wp.code,
                    coordinates = coords
                )
            )
        }.await()
    }

    override suspend fun triggerScenario(scenario: SimulationScenario) {
        dataSource.triggerScenario(scenario)
    }

    override suspend fun toggleForcedDisconnection(disconnect: Boolean) {
        dataSource.toggleForcedDisconnection(disconnect)
        val snap = dataSource.telemetryFlow.value
        val wp = RecsTrailWaypoints.byIndex(snap.currentWaypointIndex)
        historyDao.insertAndPrune(
            HistoryEventEntity(
                timestampEpochMs = timeProvider.nowEpochMs(),
                category = HistoryEventCategory.INCIDENT.name,
                severity = if (disconnect) AlertSeverity.WARNING.name else AlertSeverity.INFO.name,
                title = if (disconnect) "Enlace 4G interrumpido (Simulación)" else "Enlace 4G LTE restablecido",
                details = if (disconnect) {
                    "Se cortó la transmisión de paquetes hacia la consola HMI."
                } else {
                    "Telemetría en vivo recuperada en ${wp.name}."
                },
                waypointCode = wp.code,
                coordinates = String.format(Locale.US, "%.4f, %.4f", snap.latitude, snap.longitude)
            )
        )
    }

    override suspend fun toggleForceRejectNextCommand(forceReject: Boolean) {
        dataSource.setForceRejectNextCommand(forceReject)
    }

    override suspend fun clearHistory() {
        historyDao.deleteAll()
    }

    override fun close() {
        repoScope.cancel()
        dataSource.close()
    }

    private suspend fun persistDomainEvent(event: SimulationDomainEvent) {
        val entity = when (event) {
            is SimulationDomainEvent.MissionStarted -> HistoryEventEntity(
                timestampEpochMs = event.epochMs,
                category = HistoryEventCategory.MISSION.name,
                severity = AlertSeverity.INFO.name,
                title = "Misión ${event.missionId} Iniciada",
                details = "Inicio de recorrido autónomo Sector Sur (WP0 → WP5, 3.8 km).",
                waypointCode = event.waypointCode,
                coordinates = event.coordinates
            )
            is SimulationDomainEvent.MissionCompleted -> HistoryEventEntity(
                timestampEpochMs = event.epochMs,
                category = HistoryEventCategory.MISSION.name,
                severity = AlertSeverity.INFO.name,
                title = "Misión ${event.missionId} Completada 100%",
                details = "Circuito Laguna de los Coipos (3.8 km) completado y unidad estacionada en WP0.",
                waypointCode = event.waypointCode,
                coordinates = event.coordinates
            )
            is SimulationDomainEvent.AlertTriggered -> {
                val category = mapAlertCategoryToHistory(event.alert.category)
                HistoryEventEntity(
                    timestampEpochMs = event.alert.timestampEpochMs,
                    category = category.name,
                    severity = event.alert.severity.name,
                    title = "${event.alert.title} (${event.waypointCode})",
                    details = "${event.alert.description} • GPS: ${event.coordinates}",
                    waypointCode = event.waypointCode,
                    coordinates = event.coordinates
                )
            }
            is SimulationDomainEvent.AlertAcknowledged -> {
                val category = mapAlertCategoryToHistory(event.alertCategory)
                HistoryEventEntity(
                    timestampEpochMs = event.epochMs,
                    category = category.name,
                    severity = AlertSeverity.INFO.name,
                    title = "${event.alertTitle} — Reconocida (ACK)",
                    details = "Guardaparques confirmó recepción y evaluación de alerta en ${event.waypointCode}.",
                    waypointCode = event.waypointCode,
                    coordinates = event.coordinates
                )
            }
        }
        historyDao.insertAndPrune(entity)
    }

    private fun mapAlertCategoryToHistory(category: AlertCategory): HistoryEventCategory =
        when (category) {
            AlertCategory.FIRE -> HistoryEventCategory.FIRE_ALERT
            AlertCategory.OBSTACLE,
            AlertCategory.BATTERY,
            AlertCategory.SYSTEM -> HistoryEventCategory.INCIDENT
        }

    private suspend fun seedInitialHistoryIfEmpty() {
        val now = timeProvider.nowEpochMs()
        historyDao.seedIfEmpty(
            listOf(
                HistoryEventEntity(
                    timestampEpochMs = now - 3_600_000L,
                    category = HistoryEventCategory.MISSION.name,
                    severity = AlertSeverity.INFO.name,
                    title = "Misión MIS-#041 Completada 100%",
                    details = "Patrulla matutina preventiva Sector Sur (WP0–WP5, 3.8 km) sin focos térmicos.",
                    waypointCode = "WP0",
                    coordinates = "-34.6152, -58.3568"
                ),
                HistoryEventEntity(
                    timestampEpochMs = now - 1_800_000L,
                    category = HistoryEventCategory.COMMAND.name,
                    severity = AlertSeverity.INFO.name,
                    title = "Comando RETURN_TO_SAFE -> CONFIRMED",
                    details = "Verificación previa de retorno autónomo a Base Acceso Brasil.",
                    waypointCode = "WP0",
                    coordinates = "-34.6152, -58.3568"
                )
            )
        )
    }
}
