package es.secureaudit.privchat.escritorio.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/**
 * La persona impaciente (fallo 124, regla obligatoria): cuatro clics en
 * «Activar» antes de que la ventana se repinte con el botón apagado lanzaban
 * cuatro cambios de PIN. El núcleo ya los rechaza (`OperacionDeClaves`: el
 * segundo recibe `OperacionEnCurso`), pero entonces la pantalla pintaba tres
 * errores por un solo gesto. Esto los para antes: un gesto de claves a la vez
 * por diálogo, decidido en el mismo hilo del clic y sin esperar al repintado.
 */
@OptIn(ExperimentalAtomicApi::class)
internal class GestoDeClaves {
    private val enMarcha = AtomicBoolean(false)

    /** true mientras hay un gesto en marcha. */
    val ocupado: Boolean get() = enMarcha.load()

    /**
     * Lanza [trabajo] en [ambito] si no hay otro en marcha. Devuelve el
     * trabajo, o null si el clic se ignora por llegar con otro en marcha.
     */
    fun lanzar(ambito: CoroutineScope, trabajo: suspend () -> Unit): Job? {
        if (!enMarcha.compareAndSet(false, true)) return null
        // Al completarse y no en un `finally`: un ámbito ya cancelado no llega
        // a correr el cuerpo, y el gesto se quedaría ocupado para siempre.
        return ambito.launch { trabajo() }.also { job -> job.invokeOnCompletion { enMarcha.store(false) } }
    }
}
