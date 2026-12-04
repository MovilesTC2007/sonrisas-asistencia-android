package mx.tec.sonrisas.asistencia.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Reporte ya guardado en el teléfono. `uri` sirve para abrirlo o compartirlo con otras apps.
data class SavedReport(
    val fileName: String,
    val uri: Uri,
    val mimeType: String,
    val savedToDownloads: Boolean,
)

// Guarda los reportes que entrega el backend:
//  - una copia privada (cache) que se comparte/abre con FileProvider, sin pedir permisos;
//  - una copia en Descargas (Android 10+, vía MediaStore, tampoco pide permisos).
// En Android 8 y 9 escribir en Descargas exige permiso de almacenamiento, así que ahí solo se comparte.
object ReportFileSaver {
    private const val CACHE_DIR = "reports"

    suspend fun save(context: Context, report: ExportedReport): SavedReport = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, CACHE_DIR).apply { mkdirs() }
        val file = File(dir, report.fileName).apply { writeBytes(report.bytes) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        SavedReport(report.fileName, uri, report.mimeType, saveToDownloads(context, report))
    }

    fun open(context: Context, report: SavedReport) {
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(report.uri, report.mimeType)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        runCatching { context.startActivity(intent) }.onFailure {
            Toast.makeText(context, "No hay una app para abrir este archivo", Toast.LENGTH_SHORT).show()
        }
    }

    fun share(context: Context, report: SavedReport) {
        val intent = Intent(Intent.ACTION_SEND)
            .setType(report.mimeType)
            .putExtra(Intent.EXTRA_STREAM, report.uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, "Compartir reporte"))
    }

    private fun saveToDownloads(context: Context, report: ExportedReport): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false

        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, report.fileName)
            put(MediaStore.Downloads.MIME_TYPE, report.mimeType)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
        return runCatching {
            resolver.openOutputStream(uri)?.use { it.write(report.bytes) } ?: error("Sin acceso a Descargas")
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        }.getOrElse {
            resolver.delete(uri, null, null)
            false
        }
    }
}
