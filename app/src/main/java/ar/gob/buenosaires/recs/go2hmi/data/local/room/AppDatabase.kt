package ar.gob.buenosaires.recs.go2hmi.data.local.room

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Base de datos local Room (`recs_go2_hmi.db`) para operación 100% offline en campo.
 *
 * Exporta su esquema JSON (`app/schemas/.../1.json`) para trazabilidad y futuras migraciones.
 * Se instancia como Singleton único a través del contenedor de la aplicación (`AppContainer`).
 */
@Database(
    entities = [HistoryEventEntity::class, MissionReportEntity::class],
    version = 2,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun historyEventDao(): HistoryEventDao
    abstract fun missionReportDao(): MissionReportDao

    companion object {
        /** v1 → v2: agrega la tabla de informes de misión conservando el historial existente. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `mission_reports` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`missionId` TEXT NOT NULL, " +
                        "`startedAtEpochMs` INTEGER NOT NULL, " +
                        "`finishedAtEpochMs` INTEGER NOT NULL, " +
                        "`outcome` TEXT NOT NULL, " +
                        "`pointsCount` INTEGER NOT NULL, " +
                        "`alertsCount` INTEGER NOT NULL, " +
                        "`fileLocation` TEXT, " +
                        "`reportJson` TEXT NOT NULL)"
                )
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "recs_go2_hmi.db"
                ).addMigrations(MIGRATION_1_2)
                    .build().also { INSTANCE = it }
            }
        }
    }
}
