package es.secureaudit.privchat.escritorio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * La decisión de cómo se dibuja la ventana ([Dibujo]). Sale del fallo visto en
 * una VM Windows 10 de VMware el 17-09-2026.
 */
class DibujoTest {

    private val salidaVm = """
        HKEY_LOCAL_MACHINE\SYSTEM\CurrentControlSet\Control\Class\{4d36e968-e325-11ce-bfc1-08002be10318}\0000
            DriverDesc    REG_SZ    VMware SVGA 3D

        Fin de la búsqueda: 1 coincidencias encontradas.
    """.trimIndent()

    private val salidaReal = """
        HKEY_LOCAL_MACHINE\SYSTEM\CurrentControlSet\Control\Class\{4d36e968-e325-11ce-bfc1-08002be10318}\0000
            DriverDesc    REG_SZ    Intel(R) Iris(R) Xe Graphics

        HKEY_LOCAL_MACHINE\SYSTEM\CurrentControlSet\Control\Class\{4d36e968-e325-11ce-bfc1-08002be10318}\0001
            DriverDesc    REG_SZ    NVIDIA GeForce RTX 3060 Laptop GPU
    """.trimIndent()

    @Test
    fun seLeenLosNombresDeReg() {
        assertEquals(listOf("VMware SVGA 3D"), Dibujo.leerDriverDesc(salidaVm))
        assertEquals(
            listOf("Intel(R) Iris(R) Xe Graphics", "NVIDIA GeForce RTX 3060 Laptop GPU"),
            Dibujo.leerDriverDesc(salidaReal),
        )
        assertEquals(emptyList<String>(), Dibujo.leerDriverDesc("ERROR: sistema no encontrado"))
    }

    @Test
    fun tarjetasVirtualesYReales() {
        assertTrue(Dibujo.esVirtual(listOf("VMware SVGA 3D")))
        assertTrue(Dibujo.esVirtual(listOf("VirtualBox Graphics Adapter (WDDM)")))
        assertTrue(Dibujo.esVirtual(listOf("Microsoft Hyper-V Video")))
        assertFalse(Dibujo.esVirtual(Dibujo.leerDriverDesc(salidaReal)))
        // Se queda en muchos PC reales: no puede quitar la aceleración.
        assertFalse(Dibujo.esVirtual(listOf("Microsoft Basic Display Adapter", "NVIDIA GeForce RTX 3060")))
        assertFalse(Dibujo.esVirtual(emptyList()))
    }

    @Test
    fun loDeFueraMandaYLoPedidoVaAntesQueDetectar() {
        var consultas = 0
        val vm = { consultas++; true }
        assertEquals(Dibujo.Motivo.DE_FUERA, Dibujo.decidir(true, true, vm))
        assertEquals(Dibujo.Motivo.PEDIDO, Dibujo.decidir(false, true, vm))
        // Ni fuera ni pedido: solo entonces se mira la tarjeta.
        assertEquals(0, consultas)
        assertEquals(Dibujo.Motivo.MAQUINA_VIRTUAL, Dibujo.decidir(false, false, vm))
        assertEquals(1, consultas)
        assertEquals(Dibujo.Motivo.ACELERADO, Dibujo.decidir(false, false) { false })
    }

    @Test
    fun controladoresVirtualesYRealesDeLinux() {
        assertTrue(Dibujo.esVirtualLinux(listOf("vmwgfx")))
        assertTrue(Dibujo.esVirtualLinux(listOf("virtio_gpu")))
        assertTrue(Dibujo.esVirtualLinux(listOf("i915", "vboxvideo")))
        assertFalse(Dibujo.esVirtualLinux(listOf("i915")))
        assertFalse(Dibujo.esVirtualLinux(listOf("amdgpu", "nvidia")))
        // Lo usan PC de verdad mientras arrancan: no quita la aceleración.
        assertFalse(Dibujo.esVirtualLinux(listOf("simpledrm")))
        assertFalse(Dibujo.esVirtualLinux(emptyList()))
    }

    @Test
    fun seLeenLosControladoresDeSys() {
        // Un /sys/class/drm de mentira como el de la Kali de VMware: card0 con
        // su controlador, sus salidas (que no cuentan) y una tarjeta sin enlace.
        val raiz = Files.createTempDirectory("privchat-drm").toFile()
        try {
            val drivers = File(raiz, "bus/pci/drivers/vmwgfx").apply { mkdirs() }
            val drm = File(raiz, "class/drm").apply { mkdirs() }
            val card0 = File(drm, "card0").apply { mkdirs() }
            File(card0, "device").apply { mkdirs() }
            val enlaceHecho = runCatching {
                Files.createSymbolicLink(File(card0, "device/driver").toPath(), drivers.toPath())
            }.isSuccess
            File(drm, "card0-Virtual-1/device").mkdirs()
            File(drm, "card1/device").mkdirs()
            File(drm, "renderD128").mkdirs()
            // Windows sin permiso para enlaces simbólicos: se prueba lo demás.
            val esperado = if (enlaceHecho) listOf("vmwgfx") else emptyList()
            assertEquals(esperado, Dibujo.controladoresLinux(drm))
            assertEquals(emptyList<String>(), Dibujo.controladoresLinux(File(raiz, "no-existe")))
        } finally {
            raiz.deleteRecursively()
        }
    }

    @Test
    fun soloWindowsYLinuxMiranLaTarjeta() {
        assertFalse(Dibujo.esMaquinaVirtual("Mac OS X"))
    }

    @Test
    fun laMarcaSePoneYSeQuita() {
        val dir = Files.createTempDirectory("privchat-dibujo").toFile()
        try {
            assertFalse(Dibujo.pedido(dir))
            Dibujo.pedir(dir, true)
            assertTrue(Dibujo.pedido(dir))
            Dibujo.pedir(dir, false)
            assertFalse(Dibujo.pedido(dir))
        } finally {
            dir.deleteRecursively()
        }
    }
}
