@file:Suppress("ktlint:standard:function-naming", "CyclomaticComplexMethod")

package mx.tec.sonrisas.asistencia.sprint3

import java.io.File
import java.util.zip.ZipInputStream
import org.junit.Test

// CP-14 RF-14 reportes y exportacion (T2 / EJ-14). El contenido de los archivos se revisa a mano.
// Corre en la JVM contra el backend local con el seed cargado (API_BASE, default http://localhost:8000).
class CP14Test {

    private val deny = intArrayOf(401, 403, 404)

    @Test
    fun CP14_exportReports() = cp("CP-14") {
        val spec = Http.call("GET", "/openapi.json").obj ?: run {
            chk("openapi.json", false, "no disponible")
            return@cp
        }
        val params = spec["paths"]
            .asJsonObject["/reports/export"]
            .asJsonObject["get"]
            .asJsonObject["parameters"]
            .asJsonArray
            .map { it.asJsonObject }

        fun enumOf(name: String, default: List<String>): List<String> {
            val schema = params.firstOrNull { it.s("name") == name }?.get("schema")?.asJsonObject ?: return default
            val e = schema["enum"] ?: schema["anyOf"]?.asJsonArray?.firstNotNullOfOrNull { it.asJsonObject["enum"] }
            return e?.asJsonArray?.map { it.asString } ?: default
        }

        val types = enumOf("type", listOf("attendance"))
        val fmts = enumOf("format", listOf("pdf", "xlsx"))
        chk("valores aceptados", null, "type=$types format=$fmts")
        val outDir = File("build/sprint3/out").also { it.mkdirs() }
        val base = mapOf("from" to "2026-11-01", "to" to "2026-11-30", "daycare_id" to Fx.day)

        fun isXlsx(b: ByteArray) = runCatching {
            ZipInputStream(b.inputStream()).use { z ->
                generateSequence { z.nextEntry }.any {
                    it.name ==
                        "xl/workbook.xml"
                }
            }
        }.getOrDefault(false)

        for (t in types) {
            for (f in fmts) {
                val r = Http.call(
                    "GET",
                    "/reports/export",
                    Fx.laura.token,
                    query = base + mapOf("type" to t, "format" to f),
                )
                val valid = if (f == "pdf") String(r.bytes.take(4).toByteArray()) == "%PDF" else isXlsx(r.bytes)
                if (r.code == 200) File(outDir, "cp14_$t.$f").writeBytes(r.bytes)
                val disp = r.headers?.get("Content-Disposition").orEmpty()
                chk(
                    "export $t/$f",
                    r.code == 200 && valid && r.bytes.isNotEmpty() && disp.contains("filename"),
                    "HTTP ${r.code}, ${r.bytes.size} bytes, ${r.contentType}",
                )
            }
        }
        val t0 = types.first()
        val f0 = fmts.first()
        val bad = mapOf(
            "from>to" to mapOf("from" to "2026-11-30", "to" to "2026-11-01"),
            "rango enorme" to mapOf("from" to "2000-01-01", "to" to "2026-12-31"),
            "fecha invalida" to mapOf("from" to "abc", "to" to "xyz"),
        )
        for ((k, v) in bad) {
            expect(
                "rango invalido: $k",
                Http.call(
                    "GET",
                    "/reports/export",
                    Fx.laura.token,
                    query =
                    base + v + mapOf("type" to t0, "format" to f0),
                ),
                400,
                422,
            )
        }
        expect(
            "staff no puede exportar",
            Http.call(
                "GET",
                "/reports/export",
                Fx.jorge.token,
                query =
                base + mapOf("type" to t0, "format" to f0),
            ),
            *deny,
        )
        chk("contenido y fechas dentro de los archivos", null, "abre build/sprint3/out/ y verifica el periodo (manual)")
    }
}
