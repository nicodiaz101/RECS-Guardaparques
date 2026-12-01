package ar.gob.buenosaires.recs.go2hmi.data.local.room

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import ar.gob.buenosaires.recs.go2hmi.domain.model.MissionOutcome
import ar.gob.buenosaires.recs.go2hmi.domain.model.MissionReportSummary
import kotlinx.coroutines.flow.Flow

/**
 * Informe de misión guardado en SQLite para poder leerlo desde la app sin conexión.
 *
 * Las columnas resumen alimentan el listado; [reportJson] contiene el informe completo
 * (datos de cada punto y alertas) serializado con `MissionReportJson`.
 */
@Entity(tableName = "mission_reports")
data class MissionReportEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val missionId: String,
    val startedAtEpochMs: Long,
    val finishedAtEpochMs: Long,
    val outcome: String,
    val pointsCount: Int,
    val alertsCount: Int,
    val fileLocation: String?,
    val reportJson: String
)

/** Columnas livianas para el listado (evita cargar el JSON de cada informe). */
data class MissionReportSummaryRow(
    val id: Long,
    val missionId: String,
    val startedAtEpochMs: Long,
    val finishedAtEpochMs: Long,
    val outcome: String,
    val pointsCount: Int,
    val alertsCount: Int,
    val fileLocation: String?
) {
    fun toDomain() = MissionReportSummary(
        id = id,
        missionId = missionId,
        startedAtEpochMs = startedAtEpochMs,
        finishedAtEpochMs = finishedAtEpochMs,
        outcome = runCatching { MissionOutcome.valueOf(outcome) }.getOrDefault(MissionOutcome.CANCELLED),
        pointsCount = pointsCount,
        alertsCount = alertsCount,
        fileLocation = fileLocation
    )
}

@Dao
interface MissionReportDao {
    @Query(
        "SELECT id, missionId, startedAtEpochMs, finishedAtEpochMs, outcome, pointsCount, alertsCount, fileLocation " +
            "FROM mission_reports ORDER BY finishedAtEpochMs DESC, id DESC"
    )
    fun observeSummaries(): Flow<List<MissionReportSummaryRow>>

    @Query("SELECT * FROM mission_reports WHERE id = :id")
    suspend fun getById(id: Long): MissionReportEntity?

    @Query("SELECT id FROM mission_reports WHERE missionId = :missionId ORDER BY finishedAtEpochMs DESC, id DESC LIMIT 1")
    suspend fun findLatestIdForMission(missionId: String): Long?

    @Insert
    suspend fun insert(entity: MissionReportEntity): Long
}
