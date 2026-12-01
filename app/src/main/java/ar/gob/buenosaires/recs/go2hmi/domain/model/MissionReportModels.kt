package ar.gob.buenosaires.recs.go2hmi.domain.model

/**
 * Cómo terminó una misión registrada en el informe.
 */
enum class MissionOutcome(val label: String) {
    /** El robot recorrió el circuito completo WP0 → WP5 → WP0. */
    COMPLETED("Completada (circuito 100%)"),
    /** La misión terminó con un regreso a punto seguro (RTH / zona segura). */
    RETURNED_TO_BASE("Finalizada por regreso a Punto Seguro"),
    /** El operador canceló la misión antes de completarla. */
    CANCELLED("Cancelada por el operador"),
    /** Se inició otra misión o se reinició el escenario sin cerrar la anterior. */
    INTERRUPTED("Interrumpida (reinicio de misión/escenario)")
}

/**
 * Datos tomados por el robot durante su paso por un waypoint del circuito.
 *
 * Los valores "al llegar" corresponden al primer paquete de telemetría recibido en la zona
 * del waypoint; los máximos/mínimos se calculan sobre todos los paquetes recibidos mientras
 * el robot permaneció en esa zona.
 */
data class WaypointReading(
    val sequence: Int,
    val waypointIndex: Int,
    val waypointCode: String,
    val waypointName: String,
    val arrivedAtEpochMs: Long,
    val leftAtEpochMs: Long,
    val samples: Int,
    val latitude: Double,
    val longitude: Double,
    val operationalState: RobotOperationalState,
    val batteryPercentOnArrival: Int,
    val minBatteryPercent: Int,
    val voltageV: Float,
    val thermalTempOnArrivalC: Float,
    val maxThermalTempC: Float,
    val smokePpmOnArrival: Int,
    val maxSmokePpm: Int,
    val fireWeatherRisk: FireRiskLevel,
    val windSpeedKmh: Int,
    val windDirection: String,
    val humidityPercent: Int,
    val connectivityStatus: ConnectivityStatus,
    val rssiDbm: Int,
    val linearSpeedMps: Float,
    val posture: String,
    val alertsRaised: List<String>
)

/**
 * Fila del listado de informes guardados (sin el detalle por punto).
 */
data class MissionReportSummary(
    val id: Long,
    val missionId: String,
    val startedAtEpochMs: Long,
    val finishedAtEpochMs: Long,
    val outcome: MissionOutcome,
    val pointsCount: Int,
    val alertsCount: Int,
    val fileLocation: String?
)

/**
 * Informe completo de una misión, generado automáticamente al finalizarla.
 */
data class MissionReport(
    val missionId: String,
    val sectorName: String,
    val startedAtEpochMs: Long,
    val finishedAtEpochMs: Long,
    val outcome: MissionOutcome,
    val maxProgressPercent: Int,
    val batteryAtStartPercent: Int,
    val batteryAtEndPercent: Int,
    val usedReturnToSafe: Boolean,
    val hadConnectivityLoss: Boolean,
    val readings: List<WaypointReading>,
    val alerts: List<RobotAlert>
)
