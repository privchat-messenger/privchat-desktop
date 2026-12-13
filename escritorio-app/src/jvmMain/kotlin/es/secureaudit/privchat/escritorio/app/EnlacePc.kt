package es.secureaudit.privchat.escritorio.app

import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.tomarCerrojoDeCarpeta
import es.secureaudit.p2pmsg.Registro as Log
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.currentCoroutineContext
import java.awt.Desktop
import java.io.File

/**
 * El enlace de invitación en un PC (docs/diseno-enlace-invitacion.md §3 y §3.5).
 *
 * - **Windows (msi) y Linux**: el sistema lanza `PrivChat privchat:…`. Si ya
 *   hay una ventana con ese perfil, el proceso nuevo deja el enlace en
 *   `<perfil>/enlace-entrante` y se va; la ventana viva lo recoge en un segundo.
 *   Sin sockets ni puertos: un fichero del perfil, 0600, que se borra al leerlo.
 * - **macOS**: el sistema entrega la URL al proceso vivo por el manejador de
 *   AWT (`CFBundleURLTypes` en el Info.plist), sin segundo proceso.
 * - **Windows (msi)**: jpackage no sabe registrar protocolos, así que el
 *   esquema `privchat:` se apunta en HKCU al arrancar (sin administrador). En
 *   el msix lo declara el manifiesto y esta escritura, dentro del contenedor,
 *   no estorba.
 */
object EnlacePc {
    private const val TAG = "EnlacePc"
    private const val FICHERO = "enlace-entrante"

    fun dejar(dir: File, enlace: String) {
        runCatching {
            dir.mkdirs()
            val f = File(dir, FICHERO)
            f.writeText(enlace)
            runCatching { f.setReadable(false, false); f.setReadable(true, true); f.setWritable(false, false); f.setWritable(true, true) }
        }.onFailure { Log.w(TAG, "No se pudo dejar el enlace en el perfil", it) }
    }

    /** true si nadie tiene abierto el perfil (el cerrojo se toma y se suelta al momento). */
    fun perfilLibre(dir: File): Boolean {
        if (!dir.isDirectory) return true
        val cerrojo = runCatching { tomarCerrojoDeCarpeta(File(dir, AlmacenEscritorio.CERROJO)) }.getOrNull() ?: return false
        cerrojo.soltar()
        return true
    }

    /** Cada segundo: si otro proceso dejó un enlace, se recoge y se borra. */
    suspend fun vigilar(dir: File) {
        while (currentCoroutineContext().isActive) {
            delay(1_000)
            val f = File(dir, FICHERO)
            if (!f.isFile) continue
            val texto = runCatching { f.readText().trim() }.getOrNull()
            f.delete()
            if (!texto.isNullOrEmpty()) recibirEnlace(texto)
        }
    }

    /** El manejador de URL de macOS y el registro de `privchat:` en Windows. */
    fun registrarEsquema() {
        val so = System.getProperty("os.name").orEmpty().lowercase()
        if (so.contains("mac")) {
            runCatching {
                val d = Desktop.getDesktop()
                if (d.isSupported(Desktop.Action.APP_OPEN_URI)) d.setOpenURIHandler { e -> recibirEnlace(e.uri.toString()) }
            }.onFailure { Log.w(TAG, "Sin manejador de URL", it) }
        }
        if (so.contains("win")) registrarEnWindows()
    }

    private fun registrarEnWindows() {
        // jpackage deja la ruta del lanzador en esta propiedad; el proceso de
        // la JVM no es el .exe que el sistema tiene que abrir.
        val exe = System.getProperty("jpackage.app-path")
            ?: runCatching { ProcessHandle.current().info().command().orElse(null) }.getOrNull()
            ?: return
        if (!exe.lowercase().endsWith("privchat.exe")) return
        runCatching {
            val actual = ProcessBuilder("reg", "query", "HKCU\\Software\\Classes\\privchat\\shell\\open\\command", "/ve")
                .redirectErrorStream(true).start().inputStream.bufferedReader().readText()
            if (actual.contains(exe)) return
            // Por un fichero .reg y `reg import`: ProcessBuilder en Windows no
            // escapa las comillas de dentro de un argumento, y el valor del
            // comando las lleva («"ruta" "%1"»). En un .reg, \ y " van escapadas.
            fun reg(v: String) = v.replace("\\", "\\\\").replace("\"", "\\\"")
            val comando = "\"" + exe + "\" \"%1\""
            val icono = "\"" + exe + "\",0"
            val texto = listOf(
                "Windows Registry Editor Version 5.00",
                "",
                "[HKEY_CURRENT_USER\\Software\\Classes\\privchat]",
                "@=\"URL:PrivChat\"",
                "\"URL Protocol\"=\"\"",
                "",
                "[HKEY_CURRENT_USER\\Software\\Classes\\privchat\\DefaultIcon]",
                "@=\"" + reg(icono) + "\"",
                "",
                "[HKEY_CURRENT_USER\\Software\\Classes\\privchat\\shell\\open\\command]",
                "@=\"" + reg(comando) + "\"",
                "",
            ).joinToString("\r\n")
            val f = File.createTempFile("privchat-esquema", ".reg")
            try {
                // reg import quiere UTF-16 **little endian** con marca de orden
                // (el "UTF-16" de Java escribe big endian, y reg lo rechaza).
                f.writeText("﻿" + texto, Charsets.UTF_16LE)
                val p = ProcessBuilder("reg", "import", f.absolutePath).redirectErrorStream(true).start()
                p.inputStream.bufferedReader().readText()
                if (p.waitFor() == 0) Log.i(TAG, "Esquema privchat: registrado para este usuario")
                else Log.w(TAG, "reg import devolvió error al registrar privchat:")
            } finally {
                f.delete()
            }
        }.onFailure { Log.w(TAG, "No se pudo registrar el esquema privchat:", it) }
    }
}
