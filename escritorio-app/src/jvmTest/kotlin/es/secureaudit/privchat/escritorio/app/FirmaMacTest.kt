package es.secureaudit.privchat.escritorio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipFile

/**
 * La cadena de firma de macOS **sin Mac** (docs/diseno-apple.md §6.1, paso A2),
 * que es lo unico de la via A que se puede verificar desde Windows o Linux.
 *
 * Se monta un `.app` de mentira con el `lyrebird` de macOS como ejecutable
 * principal y otra copia donde jpackage deja los recursos, se firma con un
 * certificado autofirmado que genera el propio rcodesign, y se comprueba lo
 * que Apple exigira de verdad: que **todos** los Mach-O del paquete quedan
 * firmados con el hardened runtime y los derechos, y que el zip conserva los
 * bits de ejecucion, sin los cuales la aplicacion no arranca al descomprimir.
 *
 * Si no hay rcodesign, ni python, ni el lyrebird de macOS, la prueba se salta
 * y lo dice; no falla por lo que falta en la maquina.
 */
class FirmaMacTest {

    private val raiz: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .first { File(it, "settings.gradle.kts").isFile }

    private fun rcodesign(): File? {
        System.getenv("RCODESIGN")?.let { File(it) }?.takeIf { it.isFile }?.let { return it }
        val casa = File(System.getProperty("user.home"))
        return listOf(
            File(casa, "rcodesign-0.29.0/apple-codesign-0.29.0-x86_64-pc-windows-msvc/rcodesign.exe"),
            File(casa, "rcodesign-0.29.0/rcodesign"),
        ).firstOrNull { it.isFile }
    }

    private fun ejecutar(vararg orden: String, cwd: File): String {
        val p = ProcessBuilder(*orden).directory(cwd).redirectErrorStream(true).start()
        val salida = p.inputStream.bufferedReader().readText()
        assertEquals("fallo: ${orden.joinToString(" ")}\n$salida", 0, p.waitFor())
        return salida
    }

    @Test
    fun elAppQuedaFirmadoEnteroYElZipConservaLosPermisos() {
        val rc = rcodesign()
        assumeTrue("sin rcodesign en esta maquina", rc != null)
        val lyrebird = File(raiz, "nativo/macos-aarch64/lyrebird")
        assumeTrue("sin lyrebird de macOS", lyrebird.isFile)
        val python = runCatching { ejecutar("python", "--version", cwd = raiz) }.isSuccess
        assumeTrue("sin python", python)

        val tmp = Files.createTempDirectory("firma-mac").toFile()
        try {
            val app = File(tmp, "Prueba.app")
            File(app, "Contents/MacOS").mkdirs()
            File(app, "Contents/app/resources").mkdirs()
            lyrebird.copyTo(File(app, "Contents/MacOS/Prueba"))
            lyrebird.copyTo(File(app, "Contents/app/resources/lyrebird"))
            File(app, "Contents/app/resources/datos.txt").writeText("hola")
            // La extension de compartir (J33): un paquete anidado con sus propios derechos.
            val ext = File(app, "Contents/PlugIns/PrivChatCompartir.appex")
            File(ext, "Contents/MacOS").mkdirs()
            lyrebird.copyTo(File(ext, "Contents/MacOS/PrivChatCompartir"))
            File(raiz, "escritorio-app/macos/compartir/Info.plist").copyTo(File(ext, "Contents/Info.plist"))
            File(app, "Contents/Info.plist").writeText(
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
                <plist version="1.0"><dict>
                <key>CFBundleExecutable</key><string>Prueba</string>
                <key>CFBundleIdentifier</key><string>es.secureaudit.prueba</string>
                <key>CFBundleName</key><string>Prueba</string>
                <key>CFBundlePackageType</key><string>APPL</string>
                <key>CFBundleShortVersionString</key><string>9.9.9</string>
                <key>CFBundleVersion</key><string>1</string>
                </dict></plist>
                """.trimIndent(),
            )
            // Un certificado autofirmado, que es lo mas lejos que se llega sin Apple.
            ejecutar(rc!!.path, "generate-self-signed-certificate", "--person-name", "Prueba", "--pem-filename", "auto", cwd = tmp)
            val config = File(tmp, "macos.properties")
            config.writeText("pem=${File(tmp, "auto.key").path};${File(tmp, "auto.crt").path}\n")

            val guion = File(raiz, "escritorio-app/macos/firmar.py")
            val salida = File(tmp, "salida")
            ejecutar(
                "python", guion.path, "--app", app.path, "--config", config.path,
                "--salida", salida.path, "--sin-notarizar",
                cwd = raiz,
            )

            // 1. Los dos Mach-O verifican, y un tercero sin firmar no: la
            //    comprobacion del guion no es vacia.
            ejecutar(rc.path, "verify", File(app, "Contents/app/resources/lyrebird").path, cwd = tmp)
            val sinFirmar = ProcessBuilder(rc.path, "verify", lyrebird.path).redirectErrorStream(true).start()
            sinFirmar.inputStream.readBytes()
            assertTrue("un binario sin firmar tiene que fallar la verificacion", sinFirmar.waitFor() != 0)

            // 2. El principal lleva el hardened runtime y los derechos de la JVM,
            //    y el anidado (lyrebird, que es un ejecutable) tambien el runtime:
            //    sin eso Apple rechaza la notarizacion. Es lo que obligo a firmar
            //    en dos pasadas (18-09-2026).
            val info = ejecutar(rc.path, "print-signature-info", File(app, "Contents/MacOS/Prueba").path, cwd = tmp)
            assertTrue("falta el flag RUNTIME en el principal", info.contains("RUNTIME"))
            assertTrue("faltan los entitlements en el principal", info.contains("allow-jit"))
            val anidado = ejecutar(rc.path, "print-signature-info", File(app, "Contents/app/resources/lyrebird").path, cwd = tmp)
            assertTrue("falta el flag RUNTIME en lyrebird", anidado.contains("RUNTIME"))

            // 2b. La extension lleva SUS derechos (sandbox y grupo) y no los de
            //     la JVM; el principal, ademas de los suyos, el grupo.
            val deLaExtension = ejecutar(rc.path, "print-signature-info", File(ext, "Contents/MacOS/PrivChatCompartir").path, cwd = tmp)
            assertTrue("falta el flag RUNTIME en la extension", deLaExtension.contains("RUNTIME"))
            assertTrue("falta el sandbox en la extension", deLaExtension.contains("app-sandbox"))
            assertTrue("falta el grupo en la extension", deLaExtension.contains("application-groups"))
            assertTrue("la extension no lleva los derechos de la JVM", !deLaExtension.contains("allow-jit"))
            assertTrue("falta el grupo en el principal", info.contains("application-groups"))
            assertTrue("el principal no va en el sandbox", !info.contains("app-sandbox"))

            // 3. El zip existe, se llama por la version del Info.plist y lleva
            //    los bits de ejecucion donde tocan.
            val zip = File(salida, "PrivChat-9.9.9-macos-arm64.zip")
            assertTrue("no esta el zip", zip.isFile)
            ZipFile(zip).use { z ->
                val modos = z.entries().asSequence().filterNot { it.isDirectory }
                    .associate { it.name to ((it.extra?.let { 0 } ?: 0)) }
                assertTrue(modos.keys.contains("Prueba.app/Contents/MacOS/Prueba"))
            }
            // java.util.zip no expone los atributos externos: se leen a mano
            // del directorio central (offset 38 de cada cabecera, 4 bytes LE).
            val bytes = zip.readBytes()
            val modosPorNombre = leerModos(bytes)
            assertEquals("0755", modosPorNombre["Prueba.app/Contents/MacOS/Prueba"])
            assertEquals("0755", modosPorNombre["Prueba.app/Contents/app/resources/lyrebird"])
            assertEquals("0644", modosPorNombre["Prueba.app/Contents/app/resources/datos.txt"])
            assertEquals("0644", modosPorNombre["Prueba.app/Contents/Info.plist"])
        } finally {
            tmp.deleteRecursively()
        }
    }

    /** Los permisos Unix de cada entrada, leidos del directorio central del zip. */
    private fun leerModos(zip: ByteArray): Map<String, String> {
        fun u16(i: Int) = (zip[i].toInt() and 0xff) or ((zip[i + 1].toInt() and 0xff) shl 8)
        fun u32(i: Int) = u16(i).toLong() or (u16(i + 2).toLong() shl 16)
        // Fin del directorio central: firma 0x06054b50, buscada desde el final.
        var fin = zip.size - 22
        while (fin >= 0 && u32(fin) != 0x06054b50L) fin--
        var pos = u32(fin + 16).toInt()
        val modos = mutableMapOf<String, String>()
        while (u32(pos) == 0x02014b50L) {
            val externos = u32(pos + 38)
            val nombreLen = u16(pos + 28)
            val extraLen = u16(pos + 30)
            val comentarioLen = u16(pos + 32)
            val nombre = String(zip, pos + 46, nombreLen, Charsets.UTF_8)
            modos[nombre] = "%04o".format((externos shr 16) and 0x1ff)
            pos += 46 + nombreLen + extraLen + comentarioLen
        }
        return modos
    }
}
