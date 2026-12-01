package ar.gob.buenosaires.recs.go2hmi.data.report

import ar.gob.buenosaires.recs.go2hmi.domain.model.AlertCategory
import ar.gob.buenosaires.recs.go2hmi.domain.model.AlertSeverity
import ar.gob.buenosaires.recs.go2hmi.domain.model.ConnectivityStatus
import ar.gob.buenosaires.recs.go2hmi.domain.model.FireRiskLevel
import ar.gob.buenosaires.recs.go2hmi.domain.model.MissionOutcome
import ar.gob.buenosaires.recs.go2hmi.domain.model.MissionReport
import ar.gob.buenosaires.recs.go2hmi.domain.model.RobotAlert
import ar.gob.buenosaires.recs.go2hmi.domain.model.RobotOperationalState
import ar.gob.buenosaires.recs.go2hmi.domain.model.WaypointReading
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.float
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put

/**
 * Serializa un [MissionReport] completo a JSON para guardarlo en Room y poder
 * mostrarlo luego en la pantalla "Informes" (mismo estilo manual que `SimulationJsonContracts`).
 */
object MissionReportJson {

    fun encode(report: MissionReport): String = buildJsonObject {
        put("missionId", report.missionId)
        put("sectorName", report.sectorName)
        put("startedAtEpochMs", report.startedAtEpochMs)
        put("finishedAtEpochMs", report.finishedAtEpochMs)
        put("outcome", report.outcome.name)
        put("maxProgressPercent", report.maxProgressPercent)
        put("batteryAtStartPercent", report.batteryAtStartPercent)
        put("batteryAtEndPercent", report.batteryAtEndPercent)
        put("usedReturnToSafe", report.usedReturnToSafe)
        put("hadConnectivityLoss", report.hadConnectivityLoss)
        put("readings", buildJsonArray { report.readings.forEach { add(encodeReading(it)) } })
        put("alerts", buildJsonArray { report.alerts.forEach { add(encodeAlert(it)) } })
    }.toString()

    fun decode(json: String): MissionReport {
        val o = Json.parseToJsonElement(json).jsonObject
        return MissionReport(
            missionId = o.str("missionId"),
            sectorName = o.str("sectorName"),
            startedAtEpochMs = o.lng("startedAtEpochMs"),
            finishedAtEpochMs = o.lng("finishedAtEpochMs"),
            outcome = enumOr(o.str("outcome"), MissionOutcome.CANCELLED),
            maxProgressPercent = o.num("maxProgressPercent"),
            batteryAtStartPercent = o.num("batteryAtStartPercent"),
            batteryAtEndPercent = o.num("batteryAtEndPercent"),
            usedReturnToSafe = o.bool("usedReturnToSafe"),
            hadConnectivityLoss = o.bool("hadConnectivityLoss"),
            readings = o.getValue("readings").jsonArray.map { decodeReading(it.jsonObject) },
            alerts = o.getValue("alerts").jsonArray.map { decodeAlert(it.jsonObject) }
        )
    }

    private fun encodeReading(r: WaypointReading): JsonObject = buildJsonObject {
        put("sequence", r.sequence)
        put("waypointIndex", r.waypointIndex)
        put("waypointCode", r.waypointCode)
        put("waypointName", r.waypointName)
        put("arrivedAtEpochMs", r.arrivedAtEpochMs)
        put("leftAtEpochMs", r.leftAtEpochMs)
        put("samples", r.samples)
        put("latitude", r.latitude)
        put("longitude", r.longitude)
        put("operationalState", r.operationalState.name)
        put("batteryPercentOnArrival", r.batteryPercentOnArrival)
        put("minBatteryPercent", r.minBatteryPercent)
        put("voltageV", r.voltageV)
        put("thermalTempOnArrivalC", r.thermalTempOnArrivalC)
        put("maxThermalTempC", r.maxThermalTempC)
        put("smokePpmOnArrival", r.smokePpmOnArrival)
        put("maxSmokePpm", r.maxSmokePpm)
        put("fireWeatherRisk", r.fireWeatherRisk.name)
        put("windSpeedKmh", r.windSpeedKmh)
        put("windDirection", r.windDirection)
        put("humidityPercent", r.humidityPercent)
        put("connectivityStatus", r.connectivityStatus.name)
        put("rssiDbm", r.rssiDbm)
        put("linearSpeedMps", r.linearSpeedMps)
        put("posture", r.posture)
        put("alertsRaised", buildJsonArray { r.alertsRaised.forEach { add(it) } })
    }

    private fun decodeReading(o: JsonObject) = WaypointReading(
        sequence = o.num("sequence"),
        waypointIndex = o.num("waypointIndex"),
        waypointCode = o.str("waypointCode"),
        waypointName = o.str("waypointName"),
        arrivedAtEpochMs = o.lng("arrivedAtEpochMs"),
        leftAtEpochMs = o.lng("leftAtEpochMs"),
        samples = o.num("samples"),
        latitude = o.getValue("latitude").jsonPrimitive.double,
        longitude = o.getValue("longitude").jsonPrimitive.double,
        operationalState = enumOr(o.str("operationalState"), RobotOperationalState.PATROLLING),
        batteryPercentOnArrival = o.num("batteryPercentOnArrival"),
        minBatteryPercent = o.num("minBatteryPercent"),
        voltageV = o.flt("voltageV"),
        thermalTempOnArrivalC = o.flt("thermalTempOnArrivalC"),
        maxThermalTempC = o.flt("maxThermalTempC"),
        smokePpmOnArrival = o.num("smokePpmOnArrival"),
        maxSmokePpm = o.num("maxSmokePpm"),
        fireWeatherRisk = enumOr(o.str("fireWeatherRisk"), FireRiskLevel.MODERADO),
        windSpeedKmh = o.num("windSpeedKmh"),
        windDirection = o.str("windDirection"),
        humidityPercent = o.num("humidityPercent"),
        connectivityStatus = enumOr(o.str("connectivityStatus"), ConnectivityStatus.ONLINE),
        rssiDbm = o.num("rssiDbm"),
        linearSpeedMps = o.flt("linearSpeedMps"),
        posture = o.str("posture"),
        alertsRaised = o.getValue("alertsRaised").jsonArray.map { it.jsonPrimitive.content }
    )

    private fun encodeAlert(a: RobotAlert): JsonObject = buildJsonObject {
        put("id", a.id)
        put("severity", a.severity.name)
        put("category", a.category.name)
        put("title", a.title)
        put("description", a.description)
        put("waypointIndex", a.waypointIndex)
        put("isAcknowledged", a.isAcknowledged)
        put("timestampEpochMs", a.timestampEpochMs)
    }

    private fun decodeAlert(o: JsonObject) = RobotAlert(
        id = o.str("id"),
        severity = enumOr(o.str("severity"), AlertSeverity.INFO),
        category = enumOr(o.str("category"), AlertCategory.SYSTEM),
        title = o.str("title"),
        description = o.str("description"),
        waypointIndex = o.num("waypointIndex"),
        isAcknowledged = o.bool("isAcknowledged"),
        timestampEpochMs = o.lng("timestampEpochMs")
    )

    private fun JsonObject.p(key: String): JsonPrimitive = getValue(key).jsonPrimitive
    private fun JsonObject.str(key: String) = p(key).content
    private fun JsonObject.num(key: String) = p(key).int
    private fun JsonObject.lng(key: String) = p(key).long
    private fun JsonObject.flt(key: String) = p(key).float
    private fun JsonObject.bool(key: String) = p(key).boolean

    private inline fun <reified E : Enum<E>> enumOr(name: String, default: E): E =
        runCatching { enumValueOf<E>(name) }.getOrDefault(default)
}
