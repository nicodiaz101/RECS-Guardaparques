package ar.gob.buenosaires.recs.go2hmi

import ar.gob.buenosaires.recs.go2hmi.data.report.MissionReportFormatter
import ar.gob.buenosaires.recs.go2hmi.data.report.MissionReportJson
import ar.gob.buenosaires.recs.go2hmi.data.report.MissionReportRecorder
import ar.gob.buenosaires.recs.go2hmi.data.simulator.Go2SimulationEngine
import ar.gob.buenosaires.recs.go2hmi.domain.model.CommandExecutionState
import ar.gob.buenosaires.recs.go2hmi.domain.model.MissionOutcome
import ar.gob.buenosaires.recs.go2hmi.domain.model.MissionReport
import ar.gob.buenosaires.recs.go2hmi.domain.model.RobotCommandType
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MissionReportRecorderTest {

    private fun newEngine() = Go2SimulationEngine(
        dispatcher = Dispatchers.Unconfined,
        autoStartLoop = false,
        networkLatencyMs = 0L,
        timeoutMs = 10L
    )

    /** Avanza el simulador alimentando al recorder hasta que cierre una misión. */
    private suspend fun runUntilReport(
        engine: Go2SimulationEngine,
        recorder: MissionReportRecorder,
        maxTicks: Int = 60
    ): MissionReport {
        repeat(maxTicks) {
            engine.stepSimulationTick()
            recorder.onTelemetry(engine.telemetryFlow.value)?.let { return it }
        }
        throw AssertionError("La misión no terminó en $maxTicks ticks")
    }

    @Test
    fun fullPatrolProducesReadingForEveryWaypointAndCompletedOutcome() = runTest {
        val engine = newEngine()
        val recorder = MissionReportRecorder()
        assertNull(recorder.onTelemetry(engine.telemetryFlow.value))
        assertFalse(recorder.isRecording)

        val start = engine.processCommand(RobotCommandType.START_MISSION)
        assertEquals(CommandExecutionState.CONFIRMED, start.state)
        assertNull(recorder.onTelemetry(engine.telemetryFlow.value))
        assertTrue(recorder.isRecording)

        val report = runUntilReport(engine, recorder)

        assertEquals(MissionOutcome.COMPLETED, report.outcome)
        assertEquals("MIS-#043", report.missionId)
        assertEquals(100, report.maxProgressPercent)
        assertEquals(
            listOf("WP0", "WP1", "WP2", "WP3", "WP4", "WP5", "WP0"),
            report.readings.map { it.waypointCode }
        )
        assertEquals((1..7).toList(), report.readings.map { it.sequence })
        assertTrue(report.batteryAtEndPercent < report.batteryAtStartPercent)
        assertFalse(report.usedReturnToSafe)

        // Cada punto aporta sus propias lecturas ambientales.
        val wp3 = report.readings.first { it.waypointCode == "WP3" }
        val wp4 = report.readings.first { it.waypointCode == "WP4" }
        assertTrue(wp3.maxThermalTempC > wp4.maxThermalTempC)
        assertTrue(wp4.humidityPercent > wp3.humidityPercent)
        assertFalse(recorder.isRecording)
        engine.close()
    }

    @Test
    fun returnToSafeMidMissionIsReportedAsReturnedToBase() = runTest {
        val engine = newEngine()
        val recorder = MissionReportRecorder()
        engine.processCommand(RobotCommandType.START_MISSION)
        recorder.onTelemetry(engine.telemetryFlow.value)
        repeat(4) {
            engine.stepSimulationTick()
            recorder.onTelemetry(engine.telemetryFlow.value)
        }

        val rth = engine.processCommand(RobotCommandType.RETURN_TO_SAFE)
        assertEquals(CommandExecutionState.CONFIRMED, rth.state)
        val report = runUntilReport(engine, recorder)

        assertEquals(MissionOutcome.RETURNED_TO_BASE, report.outcome)
        assertTrue(report.usedReturnToSafe)
        assertEquals("WP0", report.readings.last().waypointCode)
        engine.close()
    }

    @Test
    fun cancelledMissionStillProducesReport() = runTest {
        val engine = newEngine()
        val recorder = MissionReportRecorder()
        engine.processCommand(RobotCommandType.START_MISSION)
        recorder.onTelemetry(engine.telemetryFlow.value)
        repeat(3) {
            engine.stepSimulationTick()
            recorder.onTelemetry(engine.telemetryFlow.value)
        }

        engine.processCommand(RobotCommandType.CANCEL_MISSION)
        val report = recorder.onTelemetry(engine.telemetryFlow.value)

        assertNotNull(report)
        assertEquals(MissionOutcome.CANCELLED, report!!.outcome)
        assertTrue(report.readings.isNotEmpty())
        engine.close()
    }

    @Test
    fun reportSurvivesJsonRoundTripForInAppViewer() = runTest {
        val engine = newEngine()
        val recorder = MissionReportRecorder()
        engine.processCommand(RobotCommandType.START_MISSION)
        recorder.onTelemetry(engine.telemetryFlow.value)
        val report = runUntilReport(engine, recorder)

        val decoded = MissionReportJson.decode(MissionReportJson.encode(report))

        assertEquals(report, decoded)
        engine.close()
    }

    @Test
    fun formatterWritesEveryPointToTextAndCsv() = runTest {
        val engine = newEngine()
        val recorder = MissionReportRecorder()
        engine.processCommand(RobotCommandType.START_MISSION)
        recorder.onTelemetry(engine.telemetryFlow.value)
        val report = runUntilReport(engine, recorder)

        val formatter = MissionReportFormatter(TimeZone.getTimeZone("America/Argentina/Buenos_Aires"))
        val text = formatter.toText(report)
        val csvLines = formatter.toCsv(report).trim().lines()

        assertTrue(text.contains("INFORME DE MISIÓN"))
        assertTrue(text.contains("MIS-#043"))
        assertTrue(text.contains(MissionOutcome.COMPLETED.label))
        listOf("WP0", "WP1", "WP2", "WP3", "WP4", "WP5").forEach { assertTrue(text.contains(it)) }
        assertEquals(MissionReportFormatter.CSV_HEADER.joinToString(","), csvLines.first())
        assertEquals(report.readings.size + 1, csvLines.size)
        assertTrue(formatter.baseFileName(report).startsWith("informe_MIS-043_"))
        engine.close()
    }
}
