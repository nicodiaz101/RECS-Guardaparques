package ar.gob.buenosaires.recs.go2hmi.data.report

import ar.gob.buenosaires.recs.go2hmi.domain.model.ConnectivityStatus
import ar.gob.buenosaires.recs.go2hmi.domain.model.MissionOutcome
import ar.gob.buenosaires.recs.go2hmi.domain.model.MissionReport
import ar.gob.buenosaires.recs.go2hmi.domain.model.RecsTrailWaypoints
import ar.gob.buenosaires.recs.go2hmi.domain.model.RobotAlert
import ar.gob.buenosaires.recs.go2hmi.domain.model.RobotOperationalState
import ar.gob.buenosaires.recs.go2hmi.domain.model.TelemetrySnapshot
import ar.gob.buenosaires.recs.go2hmi.domain.model.WaypointReading

/**
 * Arma el informe de cada misión observando únicamente el flujo de telemetría.
 *
 * No depende del simulador: cualquier fuente que publique [TelemetrySnapshot] (simulada o
 * un Go2 real) sirve. Reglas:
 * - La misión arranca cuando el robot sale de IDLE (patrulla, pausa, alerta o retorno).
 * - Cada vez que cambia `currentWaypointIndex` se cierra la lectura del punto anterior y
 *   se abre una nueva con los datos de llegada al punto actual.
 * - La misión termina cuando el robot vuelve a IDLE, o cuando aparece otro `missionId`.
 *
 * No es thread-safe: debe alimentarse desde un único colector.
 */
class MissionReportRecorder {

    private var active: MissionAccumulator? = null

    /** `true` si hay una misión en curso siendo registrada. */
    val isRecording: Boolean get() = active != null

    /**
     * Procesa un nuevo paquete de telemetría.
     *
     * @return el informe terminado si este paquete cerró una misión, o `null` si no.
     */
    fun onTelemetry(snapshot: TelemetrySnapshot): MissionReport? {
        var finished: MissionReport? = null

        val current = active
        if (current != null && snapshot.missionId != current.missionId) {
            finished = current.finish(current.lastSnapshot, MissionOutcome.INTERRUPTED)
            active = null
        }

        val running = active
        if (running == null) {
            if (snapshot.operationalState in MISSION_STATES) {
                active = MissionAccumulator(snapshot)
            }
            return finished
        }

        running.accept(snapshot)
        if (snapshot.operationalState == RobotOperationalState.IDLE) {
            active = null
            return running.finish(snapshot, running.resolveOutcome(snapshot))
        }
        return finished
    }

    private class MissionAccumulator(first: TelemetrySnapshot) {
        val missionId: String = first.missionId
        private val sectorName: String = first.sectorName
        private val startedAt: Long = first.lastUpdatedEpochMs
        private val batteryAtStart: Int = first.batteryPercent
        private val readings = mutableListOf<WaypointReading>()
        private val alerts = linkedMapOf<String, RobotAlert>()
        private var zone: ZoneAccumulator = ZoneAccumulator(first)
        private var maxProgress: Int = first.missionProgressPercent
        private var usedReturnToSafe: Boolean = false
        private var hadConnectivityLoss: Boolean = false
        var lastSnapshot: TelemetrySnapshot = first
            private set

        init {
            trackFlags(first)
        }

        fun accept(snapshot: TelemetrySnapshot) {
            lastSnapshot = snapshot
            if (snapshot.currentWaypointIndex != zone.waypointIndex) {
                readings += zone.toReading(readings.size + 1)
                zone = ZoneAccumulator(snapshot)
            } else {
                zone.add(snapshot)
            }
            trackFlags(snapshot)
        }

        fun resolveOutcome(last: TelemetrySnapshot): MissionOutcome = when {
            usedReturnToSafe -> MissionOutcome.RETURNED_TO_BASE
            last.missionProgressPercent >= 100 -> MissionOutcome.COMPLETED
            else -> MissionOutcome.CANCELLED
        }

        fun finish(last: TelemetrySnapshot, outcome: MissionOutcome): MissionReport {
            val allReadings = readings + zone.toReading(readings.size + 1)
            return MissionReport(
                missionId = missionId,
                sectorName = sectorName,
                startedAtEpochMs = startedAt,
                finishedAtEpochMs = last.lastUpdatedEpochMs,
                outcome = outcome,
                maxProgressPercent = maxProgress,
                batteryAtStartPercent = batteryAtStart,
                batteryAtEndPercent = last.batteryPercent,
                usedReturnToSafe = usedReturnToSafe,
                hadConnectivityLoss = hadConnectivityLoss,
                readings = allReadings,
                alerts = alerts.values.toList()
            )
        }

        private fun trackFlags(snapshot: TelemetrySnapshot) {
            maxProgress = maxOf(maxProgress, snapshot.missionProgressPercent)
            if (snapshot.operationalState == RobotOperationalState.RETURNING_SAFE ||
                snapshot.operationalState == RobotOperationalState.RETURNING_SAFE_FORWARD
            ) {
                usedReturnToSafe = true
            }
            if (snapshot.connectivityStatus != ConnectivityStatus.ONLINE) {
                hadConnectivityLoss = true
            }
            snapshot.activeAlerts.forEach { alert ->
                if (alert.id !in alerts) {
                    alerts[alert.id] = alert
                    zone.alertTitles += alert.title
                }
            }
        }
    }

    /** Acumula los paquetes recibidos mientras el robot está en la zona de un mismo waypoint. */
    private class ZoneAccumulator(private val arrival: TelemetrySnapshot) {
        val waypointIndex: Int = arrival.currentWaypointIndex
        val alertTitles = mutableListOf<String>()
        private var samples = 1
        private var leftAt = arrival.lastUpdatedEpochMs
        private var minBattery = arrival.batteryPercent
        private var maxTemp = arrival.maxThermalTempC
        private var maxSmoke = arrival.smokePpm

        fun add(snapshot: TelemetrySnapshot) {
            samples++
            leftAt = snapshot.lastUpdatedEpochMs
            minBattery = minOf(minBattery, snapshot.batteryPercent)
            maxTemp = maxOf(maxTemp, snapshot.maxThermalTempC)
            maxSmoke = maxOf(maxSmoke, snapshot.smokePpm)
        }

        fun toReading(sequence: Int): WaypointReading {
            val wp = RecsTrailWaypoints.byIndex(waypointIndex)
            return WaypointReading(
                sequence = sequence,
                waypointIndex = wp.index,
                waypointCode = wp.code,
                waypointName = wp.name,
                arrivedAtEpochMs = arrival.lastUpdatedEpochMs,
                leftAtEpochMs = leftAt,
                samples = samples,
                latitude = arrival.latitude,
                longitude = arrival.longitude,
                operationalState = arrival.operationalState,
                batteryPercentOnArrival = arrival.batteryPercent,
                minBatteryPercent = minBattery,
                voltageV = arrival.voltageV,
                thermalTempOnArrivalC = arrival.maxThermalTempC,
                maxThermalTempC = maxTemp,
                smokePpmOnArrival = arrival.smokePpm,
                maxSmokePpm = maxSmoke,
                fireWeatherRisk = arrival.fireWeatherRisk,
                windSpeedKmh = arrival.windSpeedKmh,
                windDirection = arrival.windDirection,
                humidityPercent = arrival.humidityPercent,
                connectivityStatus = arrival.connectivityStatus,
                rssiDbm = arrival.rssiDbm,
                linearSpeedMps = arrival.linearSpeedMps,
                posture = arrival.posture,
                alertsRaised = alertTitles.toList()
            )
        }
    }

    private companion object {
        /** Estados que indican una misión en curso (STOPPED desde base no inicia misión). */
        val MISSION_STATES = setOf(
            RobotOperationalState.PATROLLING,
            RobotOperationalState.PAUSED,
            RobotOperationalState.ALERT_HOLD,
            RobotOperationalState.RETURNING_SAFE,
            RobotOperationalState.RETURNING_SAFE_FORWARD
        )
    }
}
