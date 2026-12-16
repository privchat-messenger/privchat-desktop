package es.secureaudit.privchat.escritorio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Las decisiones de macOS de [Rutas], ejercitadas desde cualquier sistema
 * gracias a [Rutas.Sistema] (docs/diseno-apple.md §6.1). Lo que aqui se
 * comprueba es lo que sostiene la premisa en un Mac: que el perfil no cae ni
 * en iCloud ni en una nube de terceros, y que se detecta si alguien lo lleva.
 */
class RutasMacTest {

    private val mac = Rutas.Sistema.MAC

    /** El perfil va a Application Support, y nunca a Escritorio ni Documentos. */
    @Test
    fun elPerfilVaDondeAppleManda() {
        val casa = Files.createTempDirectory("casa-mac").toFile()
        try {
            val destino = Rutas.porDefecto(emptyMap(), casa.absolutePath, mac)
            assertEquals(File(casa, "Library/Application Support/PrivChat"), destino)
            assertNull(Rutas.nubeQueLaSincroniza(destino, emptyMap(), casa.absolutePath, mac))
            // Y la variable de entorno sigue mandando por encima de todo.
            val forzado = Rutas.porDefecto(mapOf(Rutas.VARIABLE to casa.absolutePath), casa.absolutePath, mac)
            assertEquals(casa, forzado)
        } finally {
            casa.deleteRecursively()
        }
    }

    /** iCloud Drive entero es nube; Escritorio y Documentos solo si iCloud los tiene. */
    @Test
    fun iCloudSeDetectaPorSusCarpetasReales() {
        val casa = Files.createTempDirectory("casa-mac2").toFile()
        try {
            val movil = File(casa, "Library/Mobile Documents/com~apple~CloudDocs").also { it.mkdirs() }
            val dentro = File(movil, "PrivChat").also { it.mkdirs() }
            assertEquals("iCloud", Rutas.nubeQueLaSincroniza(dentro, emptyMap(), casa.absolutePath, mac))

            // Sin «Escritorio y Documentos» activado, el Escritorio es local.
            val escritorio = File(casa, "Desktop/PrivChat").also { it.mkdirs() }
            assertNull(Rutas.nubeQueLaSincroniza(escritorio, emptyMap(), casa.absolutePath, mac))

            // Con el ajuste activado, macOS crea com~apple~CloudDocs/Desktop, y
            // entonces el Escritorio ya es iCloud.
            File(movil, "Desktop").mkdirs()
            assertEquals("iCloud", Rutas.nubeQueLaSincroniza(escritorio, emptyMap(), casa.absolutePath, mac))
            val documentos = File(casa, "Documents/PrivChat").also { it.mkdirs() }
            assertEquals("iCloud", Rutas.nubeQueLaSincroniza(documentos, emptyMap(), casa.absolutePath, mac))
        } finally {
            casa.deleteRecursively()
        }
    }

    /** Las nubes de terceros montan en CloudStorage y el nombre sale de ahi. */
    @Test
    fun lasNubesDeTercerosSalenDeCloudStorage() {
        val casa = Files.createTempDirectory("casa-mac3").toFile()
        try {
            val almacen = File(casa, "Library/CloudStorage")
            val onedrive = File(almacen, "OneDrive-Personal/PrivChat").also { it.mkdirs() }
            val google = File(almacen, "GoogleDrive-alguien@gmail.com/PrivChat").also { it.mkdirs() }
            val dropbox = File(almacen, "Dropbox/PrivChat").also { it.mkdirs() }
            assertEquals("OneDrive", Rutas.nubeQueLaSincroniza(onedrive, emptyMap(), casa.absolutePath, mac))
            assertEquals("Google Drive", Rutas.nubeQueLaSincroniza(google, emptyMap(), casa.absolutePath, mac))
            assertEquals("Dropbox", Rutas.nubeQueLaSincroniza(dropbox, emptyMap(), casa.absolutePath, mac))
            // Un fichero suelto en CloudStorage no es una nube.
            File(almacen, "notas.txt").writeText("x")
            assertTrue(Rutas.raicesDeNube(emptyMap(), casa.absolutePath, mac).none { it.second.name == "notas.txt" })
        } finally {
            casa.deleteRecursively()
        }
    }

    @Test
    fun elNombreDelServicioSaleDelDirectorio() {
        assertEquals("OneDrive", Rutas.nombreDeServicio("OneDrive-Personal"))
        assertEquals("Google Drive", Rutas.nombreDeServicio("GoogleDrive-a@b.c"))
        assertEquals("Dropbox", Rutas.nombreDeServicio("Dropbox"))
        assertEquals("Box", Rutas.nombreDeServicio("Box-Box"))
        assertEquals("-raro", Rutas.nombreDeServicio("-raro"))
    }

    /** En los otros dos sistemas las raices de macOS no aparecen ni se marca nada. */
    @Test
    fun loDeMacNoSeCuelaEnWindowsNiLinux() {
        val casa = Files.createTempDirectory("casa-mac4").toFile()
        try {
            File(casa, "Library/Mobile Documents").mkdirs()
            for (otro in listOf(Rutas.Sistema.WINDOWS, Rutas.Sistema.LINUX)) {
                assertTrue(Rutas.raicesDeNube(emptyMap(), casa.absolutePath, otro).none { it.first == "iCloud" && it.second.path.contains("Mobile") })
                assertFalse(Rutas.marcarFueraDeCopias(casa, otro))
            }
        } finally {
            casa.deleteRecursively()
        }
    }
}
