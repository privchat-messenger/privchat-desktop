package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.storage.Frase
import es.secureaudit.p2pmsg.storage.SelladoPassphrase
import androidx.compose.runtime.key
import es.secureaudit.privchat.escritorio.app.recursos.pin_wrong
import es.secureaudit.privchat.escritorio.app.recursos.pin_enter
import es.secureaudit.privchat.escritorio.selladoDelDispositivo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.Registro
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ErrorDeAlmacen
import es.secureaudit.privchat.escritorio.nubeQueLaSincroniza
import es.secureaudit.privchat.escritorio.app.recursos.entrada_estrenar_texto_telefono
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.anadir_error
import es.secureaudit.privchat.escritorio.app.recursos.aviso_capturas
import es.secureaudit.privchat.escritorio.app.recursos.aviso_nube
import es.secureaudit.privchat.escritorio.app.recursos.entrada_abriendo
import es.secureaudit.privchat.escritorio.app.recursos.entrada_abrir
import es.secureaudit.privchat.escritorio.app.recursos.entrada_abrir_titulo
import es.secureaudit.privchat.escritorio.app.recursos.entrada_campo_frase
import es.secureaudit.privchat.escritorio.app.recursos.entrada_copiada
import es.secureaudit.privchat.escritorio.app.recursos.entrada_copiar
import es.secureaudit.privchat.escritorio.app.recursos.entrada_crear
import es.secureaudit.privchat.escritorio.app.recursos.entrada_error_abierto
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import es.secureaudit.privchat.escritorio.app.recursos.entrada_restauracion_cortada
import es.secureaudit.privchat.escritorio.app.recursos.roto_titulo
import es.secureaudit.privchat.escritorio.app.recursos.entrada_error_corta
import es.secureaudit.privchat.escritorio.app.recursos.entrada_error_danado
import es.secureaudit.privchat.escritorio.app.recursos.entrada_error_incorrecta
import es.secureaudit.privchat.escritorio.app.recursos.entrada_error_otro
import es.secureaudit.privchat.escritorio.app.recursos.entrada_error_sin_almacen
import es.secureaudit.privchat.escritorio.app.recursos.entrada_error_ya_hay
import es.secureaudit.privchat.escritorio.app.recursos.entrada_estrenar_aviso
import es.secureaudit.privchat.escritorio.app.recursos.entrada_estrenar_frase
import es.secureaudit.privchat.escritorio.app.recursos.entrada_estrenar_texto
import es.secureaudit.privchat.escritorio.app.recursos.entrada_estrenar_titulo
import es.secureaudit.privchat.escritorio.app.recursos.entrada_generar
import es.secureaudit.privchat.escritorio.app.recursos.entrada_empezar_cero
import es.secureaudit.privchat.escritorio.app.recursos.entrada_empezar_cero_titulo
import es.secureaudit.privchat.escritorio.app.recursos.entrada_empezar_cero_texto
import es.secureaudit.privchat.escritorio.app.recursos.entrada_empezar_cero_confirmar
import es.secureaudit.privchat.escritorio.app.recursos.entrada_demo
import es.secureaudit.privchat.escritorio.app.recursos.entrada_demo_texto
import es.secureaudit.privchat.escritorio.app.recursos.cancel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import es.secureaudit.p2pmsg.comun.Fichero

/**
 * La entrada: o se estrena un almacen o se abre el que hay.
 *
 * Aqui se dicen las dos cosas que un PC no puede prometer y un movil si
 * (§6.1 del diseno): que la frase es toda la defensa porque no hay una pieza
 * segura donde guardar la clave, y que cualquier programa del equipo puede
 * fotografiar esta ventana. Y si la carpeta esta dentro de una nube, tambien.
 */
@Composable
fun PantallaEntrada(dir: Fichero, alDemo: (() -> Unit)? = null, alAbrir: (AlmacenEscritorio) -> Unit) {
    // Sube cuando el PIN de panico lo ha borrado todo: se vuelve a mirar que hay.
    var generacion by remember { mutableStateOf(0) }
    // Antes de mirar si hay perfil (2.24.1): una restauracion que se corto a
    // mitad no deja ni el perfil de antes ni el de la copia; se deshace y se dice.
    var restauracionCortada by remember(dir) { mutableStateOf(runCatching { AlmacenEscritorio.limpiarRestauracionCortada(dir) }.getOrDefault(false)) }
    val dispositivo = remember { selladoDelDispositivo() }
    val conFrase = remember(dir, generacion) { AlmacenEscritorio.conFrase(dir) }
    val existe = remember(dir, generacion) { AlmacenEscritorio.existe(dir) }
    when {
        // El telefono: la clave la custodia el aparato y no hay frase (salvo un
        // perfil viejo del simulador que se estreno con ella, que se abre como en un PC).
        dispositivo != null && !conFrase -> key(generacion) { EntradaTelefono(dir, dispositivo, alDemo, alAbrir) { generacion++ } }
        // Sin la frase no hay entrada, pero sí salida: «empezar de cero»
        // (09-10-2026; el revisor de Apple se quedó aquí con un perfil de una
        // revisión anterior cuya frase no tenía). Al borrar se vuelve a mirar.
        existe -> key(generacion) { Abrir(dir, alAbrir) { generacion++ } }
        else -> Estrenar(dir, alDemo, alAbrir)
    }
    if (restauracionCortada) {
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { restauracionCortada = false },
            text = { Text(stringResource(Res.string.entrada_restauracion_cortada)) },
            confirmButton = { TextButton(onClick = { restauracionCortada = false }) { Text(stringResource(Res.string.cerrar)) } },
        )
    }
}

/**
 * La confirmación de «empezar de cero»: lo que se pierde, dicho entero, y el
 * botón con el verbo. La misma en la frase (PC), en el PIN del teléfono y en
 * el bloqueo.
 */
@Composable
internal fun DialogoEmpezarDeCero(trabajando: Boolean, alConfirmar: () -> Unit, alCerrar: () -> Unit) {
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = { if (!trabajando) alCerrar() },
        title = { Text(stringResource(Res.string.entrada_empezar_cero_titulo)) },
        text = { Text(stringResource(Res.string.entrada_empezar_cero_texto)) },
        confirmButton = {
            TextButton(enabled = !trabajando, onClick = alConfirmar) {
                Text(stringResource(Res.string.entrada_empezar_cero_confirmar), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(enabled = !trabajando, onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/** El botón de la demostración, debajo de «Crear» (solo donde [demoDisponible]). */
@Composable
internal fun BotonDemo(alDemo: (() -> Unit)?) {
    if (alDemo == null) return
    Spacer(Modifier.height(16.dp))
    TextButton(onClick = alDemo) { Text(stringResource(Res.string.entrada_demo)) }
    Text(stringResource(Res.string.entrada_demo_texto), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Estrenar(dir: Fichero, alDemo: (() -> Unit)?, alAbrir: (AlmacenEscritorio) -> Unit) {
    var frase by remember { mutableStateOf(Frase.proponer()) }
    var copiada by remember { mutableStateOf(false) }
    var trabajando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Throwable?>(null) }
    val portapapeles = LocalClipboardManager.current
    val ambito = rememberCoroutineScope()
    val nube = remember(dir) { nubeQueLaSincroniza(dir) }

    ColumnaEntrada {
        Text(stringResource(Res.string.entrada_estrenar_titulo), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(if (enTelefono) Res.string.entrada_estrenar_texto_telefono else Res.string.entrada_estrenar_texto),
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(20.dp))
        Text(stringResource(Res.string.entrada_estrenar_frase), style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(6.dp))
        SelectionContainer {
            Text(frase, style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { frase = Frase.proponer(); copiada = false }) {
                Text(stringResource(Res.string.entrada_generar))
            }
            TextButton(onClick = { portapapeles.setText(AnnotatedString(frase)); copiada = true }) {
                Text(stringResource(if (copiada) Res.string.entrada_copiada else Res.string.entrada_copiar))
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(stringResource(Res.string.entrada_estrenar_aviso), style = MaterialTheme.typography.bodySmall)
        Avisos(nube)
        error?.let {
            Spacer(Modifier.height(12.dp))
            Text(mensajeDeAlmacen(it), color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(20.dp))
        if (trabajando) {
            CircularProgressIndicator()
        } else {
            Button(onClick = {
                trabajando = true
                error = null
                ambito.launch {
                    val resultado = withContext(Dispatchers.Default) {
                        runCatching { AlmacenEscritorio.estrenar(dir, frase.toCharArray()) }
                    }
                    trabajando = false
                    resultado.onSuccess { IdentidadEstrenada.marcar(it); alAbrir(it) }.onFailure { error = anotar(it) }
                }
            }) {
                Text(stringResource(Res.string.entrada_crear))
            }
            BotonDemo(alDemo)
            // Restaurar de una copia (docs/diseno-copia-periodica.md §5.1): el
            // unico momento en que traer una identidad no le quita nada a nadie.
            BotonRestaurarCopia(dir, null, alAbrir)
        }
    }
}

@Composable
private fun Abrir(dir: Fichero, alAbrir: (AlmacenEscritorio) -> Unit, alBorrado: () -> Unit) {
    var frase by remember { mutableStateOf("") }
    var trabajando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Throwable?>(null) }
    var confirmando by remember { mutableStateOf(false) }
    var borrando by remember { mutableStateOf(false) }
    // El estado roto (fallo 124): la frase abre el sello y la identidad, y la base no.
    var roto by remember { mutableStateOf(false) }
    val ambito = rememberCoroutineScope()
    val nube = remember(dir) { nubeQueLaSincroniza(dir) }

    fun intentar() {
        if (trabajando) return
        trabajando = true
        error = null
        ambito.launch {
            val resultado = withContext(Dispatchers.Default) {
                // La frase se pasa como CharArray y se borra en cuanto se usa:
                // un String se queda en el pool de la JVM hasta que al
                // recolector le parezca.
                val copia = frase.toCharArray()
                try {
                    runCatching { AlmacenEscritorio.abrir(dir, copia) }
                } finally {
                    copia.fill(' ')
                }
            }
            trabajando = false
            resultado.onSuccess { frase = ""; alAbrir(it) }.onFailure {
                if (it is ErrorDeAlmacen.BaseIlegible) roto = true else error = anotar(it)
            }
        }
    }

    if (roto) {
        EstadoRotoPc(
            dir = dir,
            conPin = false,
            pin = null,
            // La frase sigue en el campo: abre el sello para recuperar adjuntos.
            abrirSellado = {
                val copia = frase.toCharArray()
                try {
                    SelladoPassphrase.abrir(dir, copia)
                } finally {
                    copia.fill(' ')
                }
            },
            alReintentar = {
                roto = false
                intentar()
            },
            alApartadoTodo = {
                roto = false
                frase = ""
                alBorrado()
            },
        )
        return
    }

    ColumnaEntrada {
        Text(stringResource(Res.string.entrada_abrir_titulo), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = frase,
            onValueChange = { frase = it; error = null },
            label = { Text(stringResource(Res.string.entrada_campo_frase)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Avisos(nube)
        error?.let {
            Spacer(Modifier.height(12.dp))
            Text(mensajeDeAlmacen(it), color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(20.dp))
        if (trabajando) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator()
                Text(stringResource(Res.string.entrada_abriendo))
            }
        } else {
            Button(onClick = { intentar() }) { Text(stringResource(Res.string.entrada_abrir)) }
            Spacer(Modifier.height(16.dp))
            TextButton(onClick = { confirmando = true }) { Text(stringResource(Res.string.entrada_empezar_cero)) }
        }
    }
    if (confirmando) {
        DialogoEmpezarDeCero(
            trabajando = borrando,
            alConfirmar = {
                borrando = true
                ambito.launch {
                    withContext(NonCancellable + Dispatchers.IO) {
                        runCatching { AlmacenEscritorio.destruir(dir) }
                        runCatching { Avisos.olvidar() }
                    }
                    borrando = false
                    confirmando = false
                    alBorrado()
                }
            },
            alCerrar = { confirmando = false },
        )
    }
}

/** Lo que un PC no puede prometer, dicho donde se decide entrar. */
@Composable
private fun Avisos(nube: String?) {
    Spacer(Modifier.height(16.dp))
    if (nube != null) {
        Text(
            stringResource(Res.string.aviso_nube, nube),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
        Spacer(Modifier.height(8.dp))
    }
    // En el iPhone, sin nota de las capturas (regla del usuario, 13-11). En
    // el PC se queda: avisa de quién puede ver la frase al teclearla.
    if (!enTelefono) {
        Text(
            stringResource(Res.string.aviso_capturas),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
internal fun ColumnaEntrada(contenido: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(48.dp).widthIn(max = 620.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        contenido()
    }
}

/**
 * Cada error, su frase. Un `when` exhaustivo sobre la clase sellada: si
 * manana hay un caso nuevo, esto no compila hasta que alguien decida que decir.
 */
@Composable
internal fun mensajeDeAlmacen(e: Throwable): String = when (e) {
    is ErrorDeAlmacen.FraseCorta -> stringResource(Res.string.entrada_error_corta, e.minimo)
    is ErrorDeAlmacen.FraseIncorrecta -> stringResource(Res.string.entrada_error_incorrecta)
    is ErrorDeAlmacen.YaAbiertoEnOtraVentana -> stringResource(Res.string.entrada_error_abierto)
    is ErrorDeAlmacen.NoHayAlmacen -> stringResource(Res.string.entrada_error_sin_almacen)
    // El estado roto tiene su pantalla (EstadoRotoPc); esto es el titular,
    // para donde solo cabe una línea (el traductor de errores).
    is ErrorDeAlmacen.BaseIlegible -> stringResource(Res.string.roto_titulo)
    is ErrorDeAlmacen.RestauracionCortada -> stringResource(Res.string.entrada_restauracion_cortada)
    is ErrorDeAlmacen.AlmacenDanado -> stringResource(Res.string.entrada_error_danado)
    is ErrorDeAlmacen.YaHayAlmacen -> stringResource(Res.string.entrada_error_ya_hay)
    is ErrorDeAlmacen.HaceFaltaPin -> stringResource(Res.string.pin_enter)
    is ErrorDeAlmacen.PinIncorrecto -> stringResource(Res.string.pin_wrong)
    // Ni `e.message` ni `toString()`: los mensajes de las excepciones estan en
    // español o en ingles de la JVM, y salian asi en cualquier idioma. Solo el
    // nombre de la clase, que no se traduce y sirve para buscar el fallo; el
    // detalle va al registro donde se captura ([anotar]).
    else -> stringResource(Res.string.entrada_error_otro, e::class.simpleName ?: "?")
}

/** El detalle de un error al abrir, al registro: la pantalla solo dice la frase. */
private fun anotar(e: Throwable): Throwable {
    if (e !is ErrorDeAlmacen.FraseIncorrecta && e !is ErrorDeAlmacen.FraseCorta) {
        Registro.w("Entrada", "No se pudo abrir el almacen", e)
    }
    return e
}
