package ar.gob.buenosaires.recs.go2hmi.data.report

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import java.io.File

/**
 * Destino donde se guardan los archivos de informe de misión.
 */
fun interface ReportFileStorage {
    /**
     * Guarda [content] con el nombre [fileName].
     *
     * @return ruta legible para mostrarle al operador dónde quedó el archivo.
     */
    fun save(fileName: String, mimeType: String, content: String): String
}

/**
 * Guarda los informes en la carpeta pública `Descargas/RECS-Informes` usando MediaStore
 * (Android 10+, no requiere permisos). Si falla, usa la carpeta privada de la app
 * `Android/data/<paquete>/files/informes_mision`.
 */
class AndroidReportFileStorage(context: Context) : ReportFileStorage {

    private val appContext = context.applicationContext

    override fun save(fileName: String, mimeType: String, content: String): String =
        runCatching { saveToDownloads(fileName, mimeType, content) }
            .getOrElse { saveToAppFolder(fileName, content) }

    private fun saveToDownloads(fileName: String, mimeType: String, content: String): String {
        val resolver = appContext.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$FOLDER_NAME")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("MediaStore no pudo crear $fileName")
        try {
            resolver.openOutputStream(uri)?.use { it.write(content.toByteArray(Charsets.UTF_8)) }
                ?: error("No se pudo abrir $uri")
            resolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
        } catch (t: Throwable) {
            resolver.delete(uri, null, null)
            throw t
        }
        return "Descargas/$FOLDER_NAME/$fileName"
    }

    private fun saveToAppFolder(fileName: String, content: String): String {
        val base = appContext.getExternalFilesDir(null) ?: appContext.filesDir
        val dir = File(base, "informes_mision").apply { mkdirs() }
        val file = File(dir, fileName)
        file.writeText(content, Charsets.UTF_8)
        return file.absolutePath
    }

    private companion object {
        const val FOLDER_NAME = "RECS-Informes"
    }
}
