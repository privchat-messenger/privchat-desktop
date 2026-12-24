package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.comun.ahoraNanos
import androidx.compose.runtime.DisposableEffect
import es.secureaudit.p2pmsg.Registro
import es.secureaudit.privchat.escritorio.selladoDelDispositivo
import es.secureaudit.p2pmsg.crypto.IdentityKeyPair
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.comun.borrarRecursivo
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.Preferencias
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import es.secureaudit.privchat.escritorio.app.recursos.copia_aviso_canal
import es.secureaudit.privchat.escritorio.app.recursos.copia_restaurando
import es.secureaudit.privchat.escritorio.app.recursos.copia_restaurar_error
import es.secureaudit.privchat.escritorio.app.recursos.mudanza_importando
import org.jetbrains.compose.resources.stringResource

/**
 * Puerta de prueba (`--deposito`: en el simulador del iPhone junto a `--estrenar`, en el PC junto a `--datos`): enciende «Guardar desde otras apps»
 * al abrir el almacén, para probar la extensión de compartir sin pulsar. Un aparato de verdad nunca la pone.
 */
internal var depositoDePrueba = false

/**
 * La raiz de la interfaz, comun al PC y al iPhone: el tema y, debajo, la
 * entrada (crear o abrir el almacen) o la pantalla principal. Lo que cambia
 * por plataforma es quien la monta: la ventana de `Principal.kt` en la JVM,
 * el `UIViewController` en iOS.
 */
@Composable
fun Raiz(
    dir: Fichero,
    hayNativa: Boolean,
    estrenarDePrueba: Boolean = false,
    abrirDePrueba: Boolean = false,
    /** Solo capturas del simulador: el idioma de la demostracion (Demo.kt), o null. */
    demoDePrueba: String? = null,
    /** Solo capturas del simulador: que pantalla abrir sola (ver PantallaPrincipal). */
    pantallaDePrueba: String? = null,
    /**
     * Solo el simulador: arrancar con puentes ya puestos. Vacio = los
     * incorporados; con texto = esas lineas (para probar puentes frescos sin
     * tocar la lista que se reparte).
     */
    puentesDePrueba: String? = null,
    /**
     * Solo capturas (`--apariencia`, fase 3 de docs/diseno-apariencia.md): el
     * texto de Ajustes → Apariencia que se pone al abrir la demostración.
     */
    aparienciaDePrueba: String? = null,
) {
    // Lo primero: los textos que pide el motor, en el idioma de la ventana
    // (§4.125). Antes de abrir el almacén, para que nada se pinte en español.
    InstalarTextosMotor()
    // Antes de abrir el almacén no hay preferencia que leer: el del sistema,
    // que es también el de por defecto (03-10-2026).
    var tema by remember { mutableStateOf(Preferencias.Tema.SISTEMA) }
    // El resto de Ajustes → Apariencia (fase 3): lo de siempre hasta abrir el
    // almacén, que es donde vive; nada se guarda fuera.
    var apariencia by remember { mutableStateOf(es.secureaudit.privchat.apariencia.Apariencia()) }
    val delSistema = isSystemInDarkTheme()
    val oscuro = when (tema) {
        Preferencias.Tema.CLARO -> false
        Preferencias.Tema.OSCURO, Preferencias.Tema.NEGRO -> true
        Preferencias.Tema.SISTEMA -> delSistema
    }
    // El tema manda desde su propio estado; la apariencia lo lleva a juego
    // para que Ajustes y «Restablecer» vean el de verdad.
    val vigente = apariencia.copy(tema = es.secureaudit.privchat.apariencia.Tema.de(tema.texto()))
    TemaPrivChat(oscuro, negro = tema == Preferencias.Tema.NEGRO, apariencia = vigente) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Aplicacion(
                dir, hayNativa, tema, estrenarDePrueba, abrirDePrueba, demoDePrueba, pantallaDePrueba, puentesDePrueba,
                aparienciaDePrueba = aparienciaDePrueba,
                alCambiarApariencia = { apariencia = it },
            ) { tema = it }
        }
    }
}

/**
 * @param estrenarDePrueba solo para las pruebas automatizadas en el simulador
 *   (`--estrenar` en `Principal.ios.kt`), donde no hay quien pulse: si no hay
 *   almacen, se crea uno con una frase propuesta y se entra. Nunca en la ventana
 *   de un PC.
 */
@Composable
internal fun Aplicacion(
    dirReal: Fichero,
    hayNativa: Boolean,
    tema: Preferencias.Tema,
    estrenarDePrueba: Boolean = false,
    abrirDePrueba: Boolean = false,
    demoDePrueba: String? = null,
    pantallaDePrueba: String? = null,
    puentesDePrueba: String? = null,
    /** Solo pruebas: arrancar ya en la demostración, como si se hubiera pulsado el botón. */
    demoInicial: Boolean = false,
    /** Solo capturas: ver [Raiz]. */
    aparienciaDePrueba: String? = null,
    /** Ajustes → Apariencia salvo el tema, que va por [alCambiarTema] (fase 3). */
    alCambiarApariencia: (es.secureaudit.privchat.apariencia.Apariencia) -> Unit = {},
    alCambiarTema: (Preferencias.Tema) -> Unit,
) {
    var servicios by remember { mutableStateOf<ServiciosEscritorio?>(null) }
    val abiertos = servicios
    // Lo guardado de los directos que un borrado total dejara a medio sobrescribir (el proceso se cerro a mitad): se
    // termina al arrancar, haya perfil o no (O290, P1). En su hilo: no retrasa nada.
    LaunchedEffect(dirReal) {
        withContext(Dispatchers.IO) { runCatching { AlmacenEscritorio.triturarDirectosApartados(dirReal, esperar = false) } }
    }
    // El aviso que publican los canales propios al restaurar una copia (§2.5)
    // lo leen los suscriptores: va en el idioma de quien lo publica, que es el
    // de esta ventana, y no en el español de reserva de `ServiciosEscritorio`.
    // Se resuelve aquí, componiendo, y se le da a cada servicio antes de arrancar.
    val plantillaAvisoCanal = stringResource(Res.string.copia_aviso_canal, huecoMotor(0))
    fun arrancar(almacen: AlmacenEscritorio): ServiciosEscritorio =
        ServiciosEscritorio(almacen, logArti = filtroDeLogTor()).also { s ->
            s.textoAvisoCanal = { fecha -> plantillaAvisoCanal.replace(huecoMotor(0), fecha) }
            // Traducción de los chats (docs/diseno-traduccion-chats.md §7.1): «Leer en» nace con el idioma de la
            // interfaz. Se pone antes de que nadie lea `traduccion`, que lo mira al crearse.
            s.idiomaDeLaApp = { idiomaDelSistema() }
            // Llamadas (§15): los medios de esta plataforma, si los hay.
            s.mediosLlamada = mediosDeLlamada()
            // Subtítulos en llamadas (F5 de la traducción): en el escritorio, que es donde está medido.
            s.subtitulosEnLlamadas = !enTelefono
            // En una sala, sin cancelación de eco se entra con el micro cerrado (§5.5 de las llamadas en grupo).
            s.salas.microCerradoAlEntrar = !cancelaElEco()
            s.mediosVideo = mediosDeVideo()
            // El vídeo de una sala (§7 de las llamadas en grupo): las mismas piezas, una por persona. Sin H.264, nada.
            s.mediosVideoSala = mediosDeVideo()?.let { fabrica -> { MediosVideoSalaPc(fabrica) } }
            // Los aparatos elegidos en Ajustes, si los hay (solo el PC elige).
            if (DispositivosLlamada.disponible) {
                DispositivosLlamada.microfono = s.preferencias.microfonoLlamada
                DispositivosLlamada.altavoz = s.preferencias.altavozLlamada
                DispositivosLlamada.camara = s.preferencias.camaraLlamada
            }
            s.arrancar()
        }
    // «Ver una demostración» (09-10-2026, pauta 2.1(a) de Apple): el mismo
    // camino que `--demo` de las capturas, pero pulsado en la pantalla de
    // entrada y en una carpeta aparte (`demostracion/` dentro de la de datos),
    // que se vacía cada vez. El perfil real no se toca; al cerrar la sesión o
    // la aplicación se vuelve a él.
    var demo by remember { mutableStateOf(demoInicial) }
    val dir = if (demo) Fichero(dirReal, "demostracion") else dirReal
    val estrenarDePruebaEf = estrenarDePrueba || demo
    val demoDePruebaEf = demoDePrueba ?: if (demo) idiomaDemo() else null
    if (demoDePrueba != null) ModoCapturas.activo = true
    // El bloqueo al volver del fondo (Android: AppLock) y la presentacion.
    // La marca es el reloj monotonico (`ahoraNanos`), no el de pared: atrasar
    // la hora del sistema no alarga el plazo (lote de endurecimiento, punto 3).
    var bloqueada by remember { mutableStateOf(false) }
    var salidaEn by remember { mutableStateOf(-1L) }
    var presentacion by remember { mutableStateOf(false) }
    // Las condiciones de uso (pauta 1.2): hasta aceptarlas no se entra. Se
    // lee al abrir el almacen, que es donde vive la marca.
    var condiciones by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        observarCicloDeVida(
            alSalir = { salidaEn = ahoraNanos() / 1_000_000 },
            alVolver = {
                val s = servicios
                if (s != null && !bloqueada && salidaEn >= 0 && s.preferencias.bloqueoApp &&
                    runCatching { s.pinActivo() }.getOrDefault(false) &&
                    ahoraNanos() / 1_000_000 - salidaEn >= s.preferencias.bloqueoAlCabo * 1_000L
                ) {
                    bloqueada = true
                }
                // Volver antes del plazo lo cancela: la proxima salida cuenta de cero.
                salidaEn = -1L
            },
        )
        onDispose { }
    }
    if (estrenarDePruebaEf && abiertos == null) {
        LaunchedEffect(demo) {
            val almacen = withContext(Dispatchers.IO) {
                runCatching {
                    val dispositivo = selladoDelDispositivo()
                    when {
                        // La demostración pulsada: carpeta limpia y SIEMPRE con
                        // frase, nunca con la clave del aparato (que es la del
                        // perfil de verdad y destruirla lo dejaría sin entrada).
                        demo -> {
                            dir.borrarRecursivo()
                            AlmacenEscritorio.estrenar(dir, FRASE_DE_PRUEBA.toCharArray())
                        }
                        // El telefono: como lo haria la persona, sin frase ni PIN.
                        dispositivo != null && !AlmacenEscritorio.conFrase(dir) ->
                            if (AlmacenEscritorio.existe(dir)) AlmacenEscritorio.abrirConDispositivo(dir, dispositivo, null)
                            else AlmacenEscritorio.estrenarConDispositivo(dir, dispositivo)
                        AlmacenEscritorio.existe(dir) -> AlmacenEscritorio.abrir(dir, FRASE_DE_PRUEBA.toCharArray())
                        else -> AlmacenEscritorio.estrenar(dir, FRASE_DE_PRUEBA.toCharArray())
                    }
                }.onFailure { Registro.w("Raiz", "El almacen de prueba no se pudo abrir ni estrenar", it) }.getOrNull()
            } ?: return@LaunchedEffect
            // Prueba de puentes en el simulador (`--puentes`): se dejan puestos
            // los INCORPORADOS antes de arrancar Tor, porque en el simulador no
            // hay quien abra el dialogo. Solo con `--estrenar`, o sea nunca en
            // una app instalada (docs/diseno-puentes-apple.md).
            if (puentesDePrueba != null) {
                withContext(Dispatchers.IO) {
                    runCatching {
                        val lineas = puentesDePrueba.ifBlank {
                            es.secureaudit.privchat.escritorio.Puentes.incorporados()
                        }
                        es.secureaudit.privchat.escritorio.Puentes.guardar(almacen.storage, lineas)
                        Registro.i("Raiz", "puentes de prueba: ${lineas.lines().count { l -> l.isNotBlank() }} lineas")
                    }.onFailure { Registro.w("Raiz", "no se pudieron poner los puentes de prueba", it) }
                }
            }
            val s = arrancar(almacen)
            // En el simulador no hay quien pulse «Acepto»: las pruebas y las
            // capturas entran con las condiciones ya aceptadas. En la
            // demostración pulsada, no: se enseñan como a cualquiera.
            if (!demo) s.preferencias.condicionesAceptadas = true
            // Un contacto de mentira con un mensaje, para poder ver el chat en
            // las capturas del simulador: no tiene sesion ni direccion, solo fila.
            if (demoDePruebaEf != null) {
                withContext(Dispatchers.IO) {
                    runCatching { sembrarDemo(s, demoDePruebaEf) }
                        .onFailure { Registro.w("Raiz", "La demostracion no se pudo sembrar", it) }
                }
                // En las capturas la presentacion no sale sola: tiene su
                // propia captura aparte.
                s.preferencias.presentacionVista = true
            } else if (abrirDePrueba && s.engine.state.value.contacts.isEmpty()) {
                withContext(Dispatchers.IO) {
                    runCatching {
                        val otro = IdentityKeyPair.generate()
                        s.ajustes.upsertContact(otro.peerId, "Prueba", null, otro.publicBundle(), false)
                        s.ajustes.enqueueMessage(
                            msgId = "prueba-1", peerId = otro.peerId, direction = "incoming",
                            ciphertextBlob = ByteArray(0), bucketSize = "TEXT", body = "Hola desde la prueba del simulador",
                        )
                        s.engine.refresh()
                    }
                }
            }
            servicios = s
            // Capturas (`--apariencia`): la pedida, guardada como si se eligiera
            // en Ajustes, y aplicada aunque sea `--demo` (que no relee el tema).
            if (aparienciaDePrueba != null) {
                s.preferencias.apariencia = es.secureaudit.privchat.apariencia.Apariencia.de(aparienciaDePrueba)
                alCambiarTema(s.preferencias.tema)
                alCambiarApariencia(s.preferencias.apariencia)
            } else if (demoDePruebaEf == null) {
                // Sin `--apariencia` ni demostración (`construir-sim.sh`), la
                // guardada, como quien entra por la pantalla de entrada: antes
                // se pintaba con la de serie y, con ella, cada lanzamiento de
                // prueba pedía el icono verde encima del elegido (21-11-2026).
                alCambiarTema(s.preferencias.tema)
                alCambiarApariencia(s.preferencias.apariencia)
            }
            if (demo) {
                alCambiarTema(s.preferencias.tema)
                alCambiarApariencia(s.preferencias.apariencia)
                condiciones = !s.preferencias.condicionesAceptadas
            }
        }
    }
    // «Restaurar» desde la bienvenida en un paso (O76, BienvenidaPc.kt): con la
    // identidad recién creada y vacía, se cierra la sesión, se borra esa
    // identidad sin nadie y se coloca la copia o la mudanza elegida, como
    // Android desde la lista vacía. Va aquí y no en el diálogo porque cerrar
    // la sesión quita de la pantalla al propio diálogo (y a su ámbito).
    val ambitoRaiz = rememberCoroutineScope()
    val aparato = remember { runCatching { selladoDelDispositivo() }.getOrNull() }
    var restaurandoEnUnPaso by remember { mutableStateOf<PeticionRestaurar?>(null) }
    var falloEnUnPaso by remember { mutableStateOf<Pair<Boolean, Throwable>?>(null) }
    fun restaurarEnUnPaso(s: ServiciosEscritorio, peticion: PeticionRestaurar) {
        // Lo que no esté vacío no se borra: se dice y no se toca nada.
        if (!identidadVacia(s)) {
            peticion.alFinal()
            falloEnUnPaso = peticion.esMudanza to IdentidadNoVacia()
            return
        }
        restaurandoEnUnPaso = peticion
        servicios = null
        ambitoRaiz.launch {
            val r = withContext(NonCancellable + Dispatchers.IO) {
                runCatching {
                    // Cerrar primero: con Tor vivo y la base abierta, borrar
                    // deja al programa escribiendo sobre lo triturado.
                    runCatching { s.close() }
                    AlmacenEscritorio.destruir(dirReal)
                    runCatching { Avisos.olvidar() }
                    // El sellado del aparato otra vez: `destruir` acaba de tirar sus claves.
                    peticion.colocar(dirReal, runCatching { selladoDelDispositivo() }.getOrNull())
                }
            }
            peticion.alFinal()
            restaurandoEnUnPaso = null
            r.onSuccess { almacen ->
                // Lo traído no es una identidad nueva: ni «recién creada» ni oferta de PIN.
                IdentidadEstrenada.huella = null
                OfertaPin.pendiente = false
                val nuevos = arrancar(almacen)
                servicios = nuevos
                alCambiarTema(nuevos.preferencias.tema)
                alCambiarApariencia(nuevos.preferencias.apariencia)
                condiciones = !nuevos.preferencias.condicionesAceptadas
            }.onFailure { e ->
                // La identidad vacía ya no está (como en Android): queda la
                // entrada, que crea otra o vuelve a restaurar, y se dice por qué.
                Registro.w("Raiz", "Restaurar en un paso fallo", e)
                IdentidadEstrenada.huella = null
                falloEnUnPaso = peticion.esMudanza to e
            }
        }
    }
    // «Guardar desde otras apps» (docs/diseno-diario-notas.md §5.3 B): lo que la extensión de compartir o el
    // otro proceso dejaron sellado pasa a «Mis notas» en cuanto el almacén está abierto, y mientras lo esté.
    LaunchedEffect(abiertos) {
        val s = abiertos ?: return@LaunchedEffect
        if (s.deposito == null) return@LaunchedEffect
        if (depositoDePrueba) withContext(Dispatchers.IO) { runCatching { s.deposito?.poner(true) } }
        while (true) {
            kotlinx.coroutines.delay(2_000)
            withContext(Dispatchers.IO) { runCatching { recogerDeposito(s) } }
        }
    }
    // Las copias de envios grandes que ya no usa nadie (iPhone), una vez por apertura.
    LaunchedEffect(abiertos) {
        val s = abiertos ?: return@LaunchedEffect
        withContext(Dispatchers.IO) { runCatching { limpiarSalientes(s) } }
    }
    // El mapa del mundo de serie (2.22.0 / 1.14.0): de solo lectura, en los
    // recursos de la app; debajo de cualquier paquete o servidor.
    LaunchedEffect(abiertos) {
        val s = abiertos ?: return@LaunchedEffect
        if (s.mapas.mundo == null) {
            val datos = runCatching { es.secureaudit.privchat.escritorio.app.recursos.Res.readBytes("files/mundo.pcm") }.getOrNull()
            withContext(Dispatchers.IO) { s.mapas.ponerMundo(datos) }
        }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        val enCurso = restaurandoEnUnPaso
        if (enCurso != null) {
            // Mientras se coloca no hay sesión ni entrada: nada que tocar a medias.
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                CircularProgressIndicator()
                Spacer(Modifier.height(12.dp))
                Text(stringResource(if (enCurso.esMudanza) Res.string.mudanza_importando else Res.string.copia_restaurando))
            }
        } else if (abiertos == null) {
            PantallaEntrada(dir, alDemo = if (demoDisponible) ({ demo = true }) else null) { almacen: AlmacenEscritorio ->
                val s = arrancar(almacen)
                servicios = s
                alCambiarTema(s.preferencias.tema)
                alCambiarApariencia(s.preferencias.apariencia)
                condiciones = !s.preferencias.condicionesAceptadas
                // En el telefono, la primera vez: la presentacion. (La
                // «pantalla honesta» que salia antes se quito el 20-09-2026 por
                // decision propia: la presentacion ya cuenta que es esto,
                // y aquella se dedicaba a compararse con otras plataformas.)
                if (demoDePruebaEf == null && enTelefono && !s.preferencias.presentacionVista) {
                    presentacion = true
                }
            }
        } else {
            // El color del icono (19-11-2026): con la sesión abierta, que es
            // cuando se conoce. En el iPhone solo pide el cambio si el icono
            // de ahora es otro (cada cambio enseña una alerta del sistema).
            val iconoElegido = LocalApariencia.current.icono
            androidx.compose.runtime.LaunchedEffect(iconoElegido) { aplicarIconoApp(iconoElegido) }
            // La sala recogida en su barra (SalasPc.kt): la app entera baja lo que mide la barra, que se pinta encima.
            val barraDeSala = altoDeLaBarraDeSala()
            Box(
                Modifier.fillMaxSize().padding(top = barraDeSala).then(
                    if (barraDeSala > 0.dp) {
                        Modifier.consumeWindowInsets(
                            androidx.compose.foundation.layout.WindowInsets.safeDrawing.only(androidx.compose.foundation.layout.WindowInsetsSides.Top),
                        )
                    } else {
                        Modifier
                    },
                ),
            ) {
            // Ajustes → Apariencia guarda aquí y repinta desde la raíz.
            androidx.compose.runtime.CompositionLocalProvider(
                LocalCambiarApariencia provides { nueva ->
                    abiertos.preferencias.apariencia = nueva
                    alCambiarApariencia(nueva)
                    alCambiarTema(Preferencias.Tema.de(nueva.tema.texto))
                },
                // O76: la bienvenida restaura en un paso. En la demostración, no:
                // su carpeta es otra y se vacía sola.
                LocalRestaurarEnUnPaso provides remember(abiertos, demo) {
                    if (demo) null else RestaurarEnUnPaso(dirReal, aparato) { p -> restaurarEnUnPaso(abiertos, p) }
                },
            ) {
            PantallaPrincipal(
                servicios = abiertos,
                hayNativa = hayNativa,
                tema = tema,
                abrirPrimeroDePrueba = abrirDePrueba,
                pantallaDePrueba = pantallaDePrueba,
                contactoDePrueba = demoDePruebaEf?.let { contactoPrincipalDemo(it) },
                alCambiarTema = { nuevo ->
                    abiertos.preferencias.tema = nuevo
                    alCambiarTema(nuevo)
                },
                alCerrarSesion = { servicios = null; demo = false; alCambiarApariencia(es.secureaudit.privchat.apariencia.Apariencia()) },
                alBorrarTodo = {
                    servicios = null
                    demo = false
                    alCambiarTema(Preferencias.Tema.OSCURO)
                    alCambiarApariencia(es.secureaudit.privchat.apariencia.Apariencia())
                },
            )
            }
            }
            // La llamada en curso, encima de la pantalla (§15.5).
            CapaLlamada(abiertos, bloqueada = bloqueada)
            // El directo de canal que se mira, ampliado a ventana entera (lo pide quien mira con su botón).
            if (!bloqueada) CapaDirectoCanal(abiertos)
            // La sala de voz de un grupo (docs/diseno-llamadas-grupo-y-directos.md
            // §14.4) y sus diálogos. Con la app bloqueada no enseña ninguno:
            // llevan nombres de personas y de grupos.
            CapaSala(abiertos, bloqueada = bloqueada, pantallaDePrueba = pantallaDePrueba)
            if (presentacion) {
                PantallaPresentacion { noVolver ->
                    presentacion = false
                    if (noVolver) abiertos.preferencias.presentacionVista = true
                }
            }
            // Encima de la presentacion y debajo del bloqueo: quien vuelve con
            // el PIN puesto teclea primero el PIN.
            if (condiciones) {
                PantallaCondiciones(soloLectura = false) {
                    abiertos.preferencias.condicionesAceptadas = true
                    condiciones = false
                }
            }
            // Tras las condiciones y la presentación, con la identidad recién
            // creada: ofrecer el PIN una vez, como Android (O41).
            if (enTelefono && OfertaPin.pendiente && !condiciones && !presentacion && !bloqueada) {
                DialogoOfertaPin(abiertos) { OfertaPin.pendiente = false }
            }
            if (bloqueada) {
                PantallaBloqueo(abiertos, alDesbloquear = { bloqueada = false }) {
                    bloqueada = false
                    servicios = null
                    demo = false
                    alCambiarTema(Preferencias.Tema.OSCURO)
                    alCambiarApariencia(es.secureaudit.privchat.apariencia.Apariencia())
                }
            }
        }
        // Por qué no se pudo restaurar en un paso (encima de la sesión, si no se
        // tocó, o de la entrada, si la identidad vacía ya se había borrado).
        falloEnUnPaso?.let { (esMudanza, e) ->
            val detalle = textoDeErrorOGenerico(e)
            androidx.compose.material3.AlertDialog(
                containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainer,
                onDismissRequest = { falloEnUnPaso = null },
                text = {
                    Text(
                        if (e is IdentidadNoVacia) detalle
                        else if (esMudanza) textoDeErrorDeMudanza(e)
                        else stringResource(Res.string.copia_restaurar_error, detalle),
                    )
                },
                confirmButton = { androidx.compose.material3.TextButton(onClick = { falloEnUnPaso = null }) { Text(stringResource(Res.string.cerrar)) } },
            )
        }
    }
}

/** La frase del almacen de prueba del simulador (26 caracteres, 5 palabras de la lista): solo pruebas. */
private const val FRASE_DE_PRUEBA = "abeja rio nube ancla musgo"

/** El idioma de la demostración pulsada: el del sistema si hay contenido en él, inglés si no. */
internal fun idiomaDemo(): String = when (val l = idiomaDelSistema().lowercase().take(2)) {
    "es", "en", "ru", "zh" -> l
    else -> "en"
}
