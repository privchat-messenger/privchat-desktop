package es.secureaudit.privchat.escritorio.app

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import org.jetbrains.compose.resources.painterResource
import es.secureaudit.privchat.escritorio.Dibujo
import es.secureaudit.privchat.escritorio.Imagenes
import es.secureaudit.privchat.escritorio.Nativo
import es.secureaudit.privchat.escritorio.Rutas
import java.io.File

/**
 * PrivChat en un PC.
 *
 * El arranque hace tres cosas y en este orden: decidir **donde** viven los
 * datos, cargar la biblioteca de Tor **por ruta absoluta** (que es una
 * decision de seguridad, ver [Nativo]) y abrir la ventana. Nada se descifra
 * hasta que la persona escribe su frase.
 */
fun main(args: Array<String>) {
    val dir = directorioDe(args)
    // El enlace de invitación (docs/diseno-enlace-invitacion.md §3.5): el
    // sistema lanza OTRO proceso con `privchat:…` (o la URL entera). Se deja en
    // un fichero del perfil y, si ya hay una ventana abierta con ese perfil (el
    // cerrojo del almacén), se sale: la ventana viva lo recoge en un segundo.
    // Sin ventana viva, se sigue arrancando y el mismo fichero se lee al abrir.
    args.firstOrNull { es.secureaudit.p2pmsg.protocol.Invitation.deEnlace(it) != null }?.let { enlace ->
        EnlacePc.dejar(dir, enlace)
        if (!EnlacePc.perfilLibre(dir)) return
    }
    // «Compartir» de Windows hacia PrivChat (docs/diseno-diario-notas.md, J33):
    // a este proceso lo lanzó la hoja de compartir. No abre el almacén ni
    // arranca Tor: enseña la hoja de «Guardar en Mis notas», sella lo
    // compartido en el depósito del perfil y se va; lo recoge la ventana que
    // tenga el almacén abierto, o la próxima que lo abra.
    CompartirPc.deEstaActivacion(args)?.let { compartido ->
        Dibujo.aplicar(dir)
        return CompartirPc.atender(dir, compartido)
    }
    // La autoprueba del paquete de la Mac App Store: sin ventana, porque el
    // Mac no tiene sesion grafica nuestra y porque lo que hay que
    // ver es si el SANDBOX deja hacer el trabajo: escribir el almacen en el
    // contenedor, cargar la nativa de arti y publicar el onion por Tor.
    // No la usa nadie mas; una app instalada no lleva este argumento.
    // Las dos puertas de prueba (`--autoprueba` y `--capturas`) **exigen**
    // `--datos`: sin esa condicion, quien las lanzara por error trabajaria
    // sobre el perfil de verdad, y `--autoprueba` llega a estrenar un almacen
    // con una frase que esta escrita en este fichero.
    val conDatos = args.contains("--datos")
    if (args.contains("--autoprueba")) {
        if (!conDatos) return println("--autoprueba necesita --datos <carpeta aparte>: no toca el perfil real.")
        return autoprueba(dir, args.contains("--puentes"))
    }
    // Las capturas de la Mac App Store, dibujadas sin pantalla (CapturasEscritorio.kt).
    val iVid = args.indexOf("--video")
    if (iVid >= 0 && !conDatos) return println("--video necesita --datos <carpeta aparte>: siembra contactos de ejemplo.")
    if (iVid >= 0) {
        val salida = File(args.getOrElse(iVid + 1) { "video" })
        return videoEscritorio(dir, salida, args.getOrElse(iVid + 2) { "es" })
    }
    val iCap = args.indexOf("--capturas")
    if (iCap >= 0 && !conDatos) return println("--capturas necesita --datos <carpeta aparte>: siembra contactos de ejemplo.")
    if (iCap >= 0) {
        val salida = File(args.getOrElse(iCap + 1) { "capturas" })
        val idioma = args.getOrNull(iCap + 2)?.takeIf { !it.startsWith("--") } ?: "es"
        fun opcion(nombre: String) = args.indexOf(nombre).takeIf { it >= 0 }?.let { args.getOrNull(it + 1) }
        val tamano = opcion("--tamano")?.split('x')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 2 }
        return capturasEscritorio(
            dir, salida, idioma,
            ancho = tamano?.get(0) ?: 2880, alto = tamano?.get(1) ?: 1800,
            escala = opcion("--escala")?.toFloatOrNull() ?: 2f,
            pantallas = opcion("--pantallas")?.split(',')?.filter { it.isNotBlank() }
                ?: listOf("lista", "chat", "identidad", "ajustes", "presentacion"),
            fotos = opcion("--fotos")?.let { File(it) },
        )
    }
    // Antes de la ventana: si no hay biblioteca, la pantalla lo dira, pero se
    // intenta ya para no descubrirlo a mitad del primer arranque de Tor.
    val hayNativa = Nativo.cargar()
    // Antes de pintar nada: ImageIO, por defecto, cachea los flujos de imagen
    // **en un fichero temporal en claro**. Aqui se procesan fotos que manda
    // gente y fotos que se van a enviar: ninguna puede acabar en /tmp.
    Imagenes.desactivarFicherosTemporales()
    // Antes de la ventana, porque skiko elige una sola vez: en una maquina
    // virtual Direct3D dibuja mal y se pasa a software (ver [Dibujo]).
    Dibujo.aplicar(dir)
    // Ventana normal, pero con la demostracion dentro: para las capturas de la
    // tienda de snaps en un Linux de verdad (`--demo <idioma> --pantalla <cual>`).
    // Exigen `--datos`, como las demas puertas de prueba: no tocan el perfil real.
    val demo = if (conDatos) args.getOrNull(args.indexOf("--demo") + 1).takeIf { args.contains("--demo") } else null
    val pantalla = if (conDatos) args.getOrNull(args.indexOf("--pantalla") + 1).takeIf { args.contains("--pantalla") } else null
    // `--apariencia <texto>`: Ajustes → Apariencia para las capturas (fase 3 de docs/diseno-apariencia.md).
    val apariencia = if (conDatos) args.getOrNull(args.indexOf("--apariencia") + 1).takeIf { args.contains("--apariencia") } else null
    // `--deposito`: enciende «Guardar desde otras apps» al abrir el almacén, para probar la recogida sin pulsar.
    depositoDePrueba = conDatos && args.contains("--deposito")
    // Con la app abierta, el enlace llega por el fichero del perfil (otro
    // proceso lo deja) o, en el Mac, por el manejador de URL del sistema.
    EnlacePc.registrarEsquema()
    // El H.264 del sistema para las videollamadas (§15.7), probado en segundo
    // plano: en Linux GStreamer puede tardar segundos la primera vez.
    es.secureaudit.privchat.escritorio.H264Nativo.precalentar()
    application {
        val estado = rememberWindowState(width = 1180.dp, height = 800.dp)
        androidx.compose.runtime.LaunchedEffect(Unit) { EnlacePc.vigilar(dir) }
        Window(
            onCloseRequest = ::exitApplication,
            state = estado,
            title = "PrivChat",
            // El color del icono (19-11-2026): el elegido en Apariencia, en
            // cuanto se abre el almacén. En el Mac, además el del Dock.
            icon = painterResource(recursoIcono(colorIconoVentana.value)),
        ) {
            androidx.compose.runtime.LaunchedEffect(colorIconoVentana.value) { IconoDock.poner(colorIconoVentana.value) }
            Raiz(
                dir, hayNativa,
                estrenarDePrueba = demo != null,
                demoDePrueba = demo,
                pantallaDePrueba = pantalla,
                aparienciaDePrueba = apariencia,
            )
        }
    }
}

/**
 * `--datos <ruta>` como en el bot, o `PRIVCHAT_DATOS`, o el sitio por defecto
 * de cada sistema. Ver [Rutas] para por que no es Documentos ni `%APPDATA%`.
 */
internal fun directorioDe(args: Array<String>): File {
    val i = args.indexOf("--datos")
    if (i >= 0 && i + 1 < args.size) return File(args[i + 1])
    return Rutas.porDefecto()
}

/**
 * Arranca sin ventana, publica el onion y sale. Devuelve por la salida
 * estandar lo que hace falta saber (`docs/diseno-mac-app-store.md` §6.1).
 */
private fun autoprueba(dir: File, conPuentes: Boolean = false) {
    println("autoprueba: datos en $dir")
    println("nativa de arti: ${Nativo.cargar()}")
    val frase = "abeja rio nube ancla musgo".toCharArray()
    val almacen = if (es.secureaudit.privchat.escritorio.AlmacenEscritorio.existe(
            es.secureaudit.p2pmsg.comun.Fichero(dir.absolutePath))
    ) {
        es.secureaudit.privchat.escritorio.AlmacenEscritorio.abrir(
            es.secureaudit.p2pmsg.comun.Fichero(dir.absolutePath), frase)
    } else {
        es.secureaudit.privchat.escritorio.AlmacenEscritorio.estrenar(
            es.secureaudit.p2pmsg.comun.Fichero(dir.absolutePath), frase)
    }
    println("almacen cifrado: abierto")
    // `--puentes` fuerza los puentes INCORPORADOS antes de arrancar Tor: es la
    // unica forma de probar obfs4 en el Mac, que no tiene pantalla
    // donde abrir el dialogo de puentes (docs/diseno-puentes-apple.md §3).
    if (conPuentes) {
        val lineas = es.secureaudit.privchat.escritorio.Puentes.incorporados()
        es.secureaudit.privchat.escritorio.Puentes.guardar(almacen.storage, lineas)
        println("puentes incorporados: ${lineas.lines().count { it.isNotBlank() }} lineas")
        println("binario de transportes: ${es.secureaudit.privchat.escritorio.Puentes.binarioTransportes()}")
    }
    val servicios = es.secureaudit.privchat.escritorio.ServiciosEscritorio(almacen).also { it.arrancar() }
    val plazo = System.currentTimeMillis() + 240_000
    var estado = servicios.estadoTor.value
    while (System.currentTimeMillis() < plazo && estado !is es.secureaudit.p2pmsg.transport.TorStatus.Online &&
        estado !is es.secureaudit.p2pmsg.transport.TorStatus.Failed
    ) {
        Thread.sleep(2_000)
        estado = servicios.estadoTor.value
    }
    when (val e = estado) {
        is es.secureaudit.p2pmsg.transport.TorStatus.Online -> println("TOR ONLINE: ${e.onionAddress}")
        is es.secureaudit.p2pmsg.transport.TorStatus.Failed -> println("TOR FALLO: ${e.reason}")
        else -> println("TOR SIN RESPUESTA: $e")
    }
    servicios.close()
    kotlin.system.exitProcess(if (estado is es.secureaudit.p2pmsg.transport.TorStatus.Online) 0 else 1)
}
