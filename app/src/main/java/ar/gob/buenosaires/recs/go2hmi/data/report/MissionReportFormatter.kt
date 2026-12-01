package ar.gob.buenosaires.recs.go2hmi.data.report

import ar.gob.buenosaires.recs.go2hmi.domain.model.MissionReport
import ar.gob.buenosaires.recs.go2hmi.domain.model.RecsTrailWaypoints
import ar.gob.buenosaires.recs.go2hmi.domain.model.WaypointReading
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Convierte un [MissionReport] en los archivos que se guardan al terminar cada misión:
 * - `.txt`: informe legible para el guardaparques.
 * - `.csv`: una fila por punto registrado, para planillas de cálculo.
 */
class MissionReportFormatter(private val timeZone: TimeZone = TimeZone.getDefault()) {

    /** Nombre base sin extensión, ej. `informe_MIS-043_20261201_153012`. */
    fun baseFileName(report: MissionReport): String {
        val safeId = report.missionId.replace("#", "").replace(Regex("[^A-Za-z0-9_-]"), "_")
        return "informe_${safeId}_${format("yyyyMMdd_HHmmss", report.finishedAtEpochMs)}"
    }

    fun toText(report: MissionReport): String = buildString {
        val rule = "=".repeat(66)
        val thin = "-".repeat(66)
        appendLine(rule)
        appendLine(" INFORME DE MISIÓN — RECS Guardaparques · Unitree Go2 EDU")
        appendLine(rule)
        field("Misión", report.missionId)
        field("Sector", report.sectorName)
        field("Inicio", dateTime(report.startedAtEpochMs))
        field("Fin", dateTime(report.finishedAtEpochMs))
        field("Duración", duration(report.finishedAtEpochMs - report.startedAtEpochMs))
        field("Resultado", report.outcome.label)
        field("Progreso máximo", "${report.maxProgressPercent} %")
        val used = report.batteryAtStartPercent - report.batteryAtEndPercent
        field("Batería", "${report.batteryAtStartPercent} % → ${report.batteryAtEndPercent} % (consumo $used %)")
        field("Regreso a Punto Seguro", if (report.usedReturnToSafe) "Sí" else "No")
        field("Pérdida de enlace 4G", if (report.hadConnectivityLoss) "Sí" else "No")
        field("Puntos registrados", report.readings.size.toString())
        field("Alertas", report.alerts.size.toString())
        appendLine()

        appendLine(thin)
        appendLine(" RESUMEN POR PUNTO")
        appendLine(thin)
        appendLine(
            String.format(
                Locale.US, " %-3s %-5s %-9s %-9s %-10s %-9s %-9s %s",
                "#", "WP", "Llegada", "Batería", "Temp máx", "Humo máx", "Riesgo", "Alertas"
            )
        )
        report.readings.forEach { r ->
            appendLine(
                String.format(
                    Locale.US, " %-3d %-5s %-9s %-9s %-10s %-9s %-9s %d",
                    r.sequence,
                    r.waypointCode,
                    time(r.arrivedAtEpochMs),
                    "${r.batteryPercentOnArrival} %",
                    String.format(Locale.US, "%.1f °C", r.maxThermalTempC),
                    "${r.maxSmokePpm} ppm",
                    r.fireWeatherRisk.label,
                    r.alertsRaised.size
                )
            )
        }
        appendLine()

        appendLine(thin)
        appendLine(" DATOS TOMADOS EN CADA PUNTO")
        appendLine(thin)
        report.readings.forEach { r -> appendReading(r) }

        appendLine(thin)
        appendLine(" ALERTAS DE LA MISIÓN")
        appendLine(thin)
        if (report.alerts.isEmpty()) {
            appendLine(" Sin alertas registradas.")
        } else {
            report.alerts.forEach { a ->
                val wp = RecsTrailWaypoints.byIndex(a.waypointIndex)
                appendLine(" - [${a.severity.name}] ${a.category.name} · ${a.title}")
                appendLine("   ${a.description}")
                appendLine("   ${wp.code} · ${dateTime(a.timestampEpochMs)}")
            }
        }
        appendLine()
        appendLine(rule)
        appendLine(" Generado automáticamente por la consola HMI al finalizar la misión.")
        appendLine(rule)
    }

    fun toCsv(report: MissionReport): String = buildString {
        appendLine(CSV_HEADER.joinToString(","))
        report.readings.forEach { r ->
            val cells = listOf(
                r.sequence.toString(),
                r.waypointCode,
                r.waypointName,
                format("yyyy-MM-dd HH:mm:ss", r.arrivedAtEpochMs),
                format("yyyy-MM-dd HH:mm:ss", r.leftAtEpochMs),
                r.samples.toString(),
                String.format(Locale.US, "%.5f", r.latitude),
                String.format(Locale.US, "%.5f", r.longitude),
                r.operationalState.name,
                r.batteryPercentOnArrival.toString(),
                r.minBatteryPercent.toString(),
                String.format(Locale.US, "%.1f", r.voltageV),
                String.format(Locale.US, "%.1f", r.thermalTempOnArrivalC),
                String.format(Locale.US, "%.1f", r.maxThermalTempC),
                r.smokePpmOnArrival.toString(),
                r.maxSmokePpm.toString(),
                r.fireWeatherRisk.label,
                r.windSpeedKmh.toString(),
                r.windDirection,
                r.humidityPercent.toString(),
                r.connectivityStatus.name,
                r.rssiDbm.toString(),
                String.format(Locale.US, "%.1f", r.linearSpeedMps),
                r.posture,
                r.alertsRaised.joinToString(" | ")
            )
            appendLine(cells.joinToString(",") { csvEscape(it) })
        }
    }

    private fun StringBuilder.appendReading(r: WaypointReading) {
        appendLine(" [${r.sequence}] ${r.waypointCode} — ${r.waypointName}")
        appendLine("     Llegada: ${time(r.arrivedAtEpochMs)}   Salida: ${time(r.leftAtEpochMs)}   (${r.samples} lecturas)")
        appendLine(String.format(Locale.US, "     GPS: %.5f, %.5f   Estado: %s", r.latitude, r.longitude, r.operationalState.name))
        appendLine(String.format(Locale.US, "     Batería: %d %% (mín. %d %%) · %.1f V", r.batteryPercentOnArrival, r.minBatteryPercent, r.voltageV))
        appendLine(String.format(Locale.US, "     Temperatura IR: %.1f °C al llegar · %.1f °C máx.", r.thermalTempOnArrivalC, r.maxThermalTempC))
        appendLine("     Humo/CO: ${r.smokePpmOnArrival} ppm al llegar · ${r.maxSmokePpm} ppm máx.")
        appendLine("     Riesgo ígneo: ${r.fireWeatherRisk.label} · Viento ${r.windSpeedKmh} km/h ${r.windDirection} · Humedad ${r.humidityPercent} %")
        appendLine(String.format(Locale.US, "     Enlace: %s (%d dBm) · Velocidad %.1f m/s", r.connectivityStatus.name, r.rssiDbm, r.linearSpeedMps))
        appendLine("     Postura: ${r.posture}")
        appendLine("     Alertas: ${if (r.alertsRaised.isEmpty()) "ninguna" else r.alertsRaised.joinToString("; ")}")
        appendLine()
    }

    private fun StringBuilder.field(label: String, value: String) {
        appendLine(String.format(Locale.US, " %-24s %s", "$label:", value))
    }

    private fun dateTime(epochMs: Long) = format("dd/MM/yyyy HH:mm:ss", epochMs)
    private fun time(epochMs: Long) = format("HH:mm:ss", epochMs)

    private fun format(pattern: String, epochMs: Long): String =
        SimpleDateFormat(pattern, Locale.US).apply { timeZone = this@MissionReportFormatter.timeZone }
            .format(Date(epochMs))

    private fun duration(ms: Long): String {
        val totalSec = ms.coerceAtLeast(0L) / 1000L
        return String.format(Locale.US, "%02d:%02d:%02d", totalSec / 3600, (totalSec % 3600) / 60, totalSec % 60)
    }

    private fun csvEscape(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' }) "\"" + value.replace("\"", "\"\"") + "\"" else value

    companion object {
        val CSV_HEADER = listOf(
            "secuencia", "waypoint", "nombre", "llegada", "salida", "lecturas",
            "latitud", "longitud", "estado", "bateria_llegada_pct", "bateria_min_pct", "voltaje_v",
            "temp_ir_llegada_c", "temp_ir_max_c", "humo_llegada_ppm", "humo_max_ppm",
            "riesgo_igneo", "viento_kmh", "viento_dir", "humedad_pct", "enlace", "rssi_dbm",
            "velocidad_mps", "postura", "alertas"
        )
    }
}
