package ar.gob.buenosaires.recs.go2hmi.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ar.gob.buenosaires.recs.go2hmi.domain.model.AlertSeverity
import ar.gob.buenosaires.recs.go2hmi.domain.model.ConnectivityStatus
import ar.gob.buenosaires.recs.go2hmi.domain.model.MissionOutcome
import ar.gob.buenosaires.recs.go2hmi.domain.model.MissionReport
import ar.gob.buenosaires.recs.go2hmi.domain.model.MissionReportSummary
import ar.gob.buenosaires.recs.go2hmi.domain.model.RecsTrailWaypoints
import ar.gob.buenosaires.recs.go2hmi.domain.model.WaypointReading
import ar.gob.buenosaires.recs.go2hmi.domain.policy.RobotSafetyPolicy
import ar.gob.buenosaires.recs.go2hmi.ui.theme.LocalHmiSemanticColors
import ar.gob.buenosaires.recs.go2hmi.ui.theme.TelemetryTextStyles
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pantalla 4: informes de misión generados automáticamente al finalizar cada patrulla.
 *
 * Muestra el listado guardado en Room y, al tocar uno, el detalle con los datos que
 * tomó el robot en cada punto del circuito.
 */
@Composable
fun MissionReportsScreen(
    reports: List<MissionReportSummary>,
    selectedReport: MissionReport?,
    onOpenReport: (Long) -> Unit,
    onCloseReport: () -> Unit,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (selectedReport == null) {
        ReportListContent(reports, onOpenReport, isDarkTheme, onToggleTheme, modifier)
    } else {
        BackHandler(onBack = onCloseReport)
        ReportDetailContent(selectedReport, onCloseReport, isDarkTheme, onToggleTheme, modifier)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReportsTopBar(
    title: String,
    subtitle: String,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    CenterAlignedTopAppBar(
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver a informes")
                }
            }
        },
        actions = {
            IconButton(onClick = onToggleTheme) {
                Icon(
                    imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = "Cambiar tema"
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            titleContentColor = MaterialTheme.colorScheme.onSurface
        )
    )
}

// ---------------------------------------------------------------------------------------------
// Listado
// ---------------------------------------------------------------------------------------------

@Composable
private fun ReportListContent(
    reports: List<MissionReportSummary>,
    onOpenReport: (Long) -> Unit,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    modifier: Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        ReportsTopBar(
            title = "Informes de Misión",
            subtitle = "Datos registrados en cada punto",
            isDarkTheme = isDarkTheme,
            onToggleTheme = onToggleTheme
        )
        if (reports.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(Modifier.size(12.dp))
                Text(
                    text = "Todavía no hay informes",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Se generan automáticamente al finalizar cada misión.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(items = reports, key = { it.id }) { summary ->
                    ReportSummaryCard(summary = summary, onClick = { onOpenReport(summary.id) })
                }
            }
        }
    }
}

@Composable
private fun ReportSummaryCard(summary: MissionReportSummary, onClick: () -> Unit) {
    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = summary.missionId,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.width(10.dp))
                    OutcomeBadge(summary.outcome)
                }
                Text(
                    text = dateFormat.format(Date(summary.finishedAtEpochMs)),
                    style = TelemetryTextStyles.labelMono,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${summary.pointsCount} puntos registrados • " +
                        if (summary.alertsCount == 0) "sin alertas" else "${summary.alertsCount} alertas",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (summary.alertsCount > 0) LocalHmiSemanticColors.current.warning
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Ver informe",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun OutcomeBadge(outcome: MissionOutcome) {
    val semantic = LocalHmiSemanticColors.current
    val (bg, fg, text) = when (outcome) {
        MissionOutcome.COMPLETED -> Triple(semantic.normalContainer, semantic.normal, "COMPLETADA")
        MissionOutcome.RETURNED_TO_BASE -> Triple(semantic.warningContainer, semantic.warning, "RTH")
        MissionOutcome.CANCELLED -> Triple(semantic.warningContainer, semantic.warning, "CANCELADA")
        MissionOutcome.INTERRUPTED -> Triple(semantic.criticalContainer, semantic.critical, "INTERRUMPIDA")
    }
    Surface(shape = RoundedCornerShape(6.dp), color = bg) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Detalle
// ---------------------------------------------------------------------------------------------

@Composable
private fun ReportDetailContent(
    report: MissionReport,
    onBack: () -> Unit,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    modifier: Modifier
) {
    val dateTime = remember { SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault()) }
    Column(modifier = modifier.fillMaxSize()) {
        ReportsTopBar(
            title = "Informe ${report.missionId}",
            subtitle = report.outcome.label,
            isDarkTheme = isDarkTheme,
            onToggleTheme = onToggleTheme,
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "summary") {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Resumen",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        OutcomeBadge(report.outcome)
                    }
                    Text(
                        text = report.sectorName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    MetricRow("Inicio", dateTime.format(Date(report.startedAtEpochMs)), "Fin", dateTime.format(Date(report.finishedAtEpochMs)))
                    MetricRow(
                        "Duración", formatDuration(report.finishedAtEpochMs - report.startedAtEpochMs),
                        "Progreso máx.", "${report.maxProgressPercent} %"
                    )
                    MetricRow(
                        "Batería", "${report.batteryAtStartPercent} % → ${report.batteryAtEndPercent} %",
                        "Consumo", "${report.batteryAtStartPercent - report.batteryAtEndPercent} %"
                    )
                    MetricRow(
                        "Regreso a Punto Seguro", if (report.usedReturnToSafe) "Sí" else "No",
                        "Pérdida enlace 4G", if (report.hadConnectivityLoss) "Sí" else "No"
                    )
                }
            }

            item(key = "points-header") {
                Text(
                    text = "DATOS POR PUNTO (${report.readings.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                )
            }

            items(items = report.readings, key = { "p${it.sequence}" }) { reading ->
                ReadingCard(reading)
            }

            item(key = "alerts") {
                SectionCard {
                    Text(text = "Alertas de la misión", style = MaterialTheme.typography.titleSmall)
                    if (report.alerts.isEmpty()) {
                        Text(
                            text = "Sin alertas registradas.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val semantic = LocalHmiSemanticColors.current
                        report.alerts.forEach { alert ->
                            val color = when (alert.severity) {
                                AlertSeverity.CRITICAL -> semantic.critical
                                AlertSeverity.WARNING -> semantic.warning
                                AlertSeverity.INFO -> MaterialTheme.colorScheme.primary
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${alert.title} • ${RecsTrailWaypoints.byIndex(alert.waypointIndex).code}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = color
                                )
                                Text(
                                    text = alert.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = dateTime.format(Date(alert.timestampEpochMs)),
                                    style = TelemetryTextStyles.labelMono,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadingCard(r: WaypointReading) {
    val semantic = LocalHmiSemanticColors.current
    val time = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    val hot = r.maxThermalTempC >= RobotSafetyPolicy.THERMAL_LOCKOUT_TEMP_C
    SectionCard(borderColor = if (hot || r.alertsRaised.isNotEmpty()) semantic.critical else null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Text(
                    text = r.waypointCode,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = r.waypointName,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "#${r.sequence}",
                style = TelemetryTextStyles.labelMono,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = "${time.format(Date(r.arrivedAtEpochMs))} → ${time.format(Date(r.leftAtEpochMs))} • ${r.samples} lecturas",
            style = TelemetryTextStyles.labelMono,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        MetricRow(
            "Temp. IR (llegada / máx.)",
            String.format(Locale.US, "%.1f / %.1f °C", r.thermalTempOnArrivalC, r.maxThermalTempC),
            "Humo/CO (llegada / máx.)",
            "${r.smokePpmOnArrival} / ${r.maxSmokePpm} ppm",
            leftColor = if (hot) semantic.critical else null
        )
        MetricRow(
            "Batería (llegada / mín.)", "${r.batteryPercentOnArrival} / ${r.minBatteryPercent} %",
            "Voltaje", String.format(Locale.US, "%.1f V", r.voltageV)
        )
        MetricRow(
            "Humedad", "${r.humidityPercent} %",
            "Viento", "${r.windSpeedKmh} km/h ${r.windDirection}"
        )
        MetricRow(
            "Riesgo ígneo", r.fireWeatherRisk.label,
            "Enlace", "${r.connectivityStatus.name} (${r.rssiDbm} dBm)",
            rightColor = if (r.connectivityStatus != ConnectivityStatus.ONLINE) semantic.warning else null
        )
        MetricRow(
            "Estado", r.operationalState.name,
            "Velocidad", String.format(Locale.US, "%.1f m/s", r.linearSpeedMps)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Place,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = String.format(Locale.US, "%.5f, %.5f", r.latitude, r.longitude),
                style = TelemetryTextStyles.labelMono,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Text(
            text = r.posture,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        r.alertsRaised.forEach { title ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = semantic.critical,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(text = title, style = MaterialTheme.typography.bodySmall, color = semantic.critical)
            }
        }
    }
}

@Composable
private fun SectionCard(
    borderColor: Color? = null,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (borderColor != null) 1.5.dp else 1.dp,
            color = borderColor ?: MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun MetricRow(
    leftLabel: String,
    leftValue: String,
    rightLabel: String,
    rightValue: String,
    leftColor: Color? = null,
    rightColor: Color? = null
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Metric(leftLabel, leftValue, leftColor, Modifier.weight(1f))
        Metric(rightLabel, rightValue, rightColor, Modifier.weight(1f))
    }
}

@Composable
private fun Metric(label: String, value: String, valueColor: Color?, modifier: Modifier) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = TelemetryTextStyles.bodyMono,
            color = valueColor ?: MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun formatDuration(ms: Long): String {
    val totalSec = ms.coerceAtLeast(0L) / 1000L
    return String.format(Locale.US, "%02d:%02d:%02d", totalSec / 3600, (totalSec % 3600) / 60, totalSec % 60)
}
