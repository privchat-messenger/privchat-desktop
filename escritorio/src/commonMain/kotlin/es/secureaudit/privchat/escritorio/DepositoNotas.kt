package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.Registro
import es.secureaudit.p2pmsg.comun.aHex
import es.secureaudit.p2pmsg.comun.abrirEscritura
import es.secureaudit.p2pmsg.comun.abrirLectura
import es.secureaudit.p2pmsg.comun.ahoraMs
import es.secureaudit.p2pmsg.comun.borrarRecursivo
import es.secureaudit.p2pmsg.comun.deHex
import es.secureaudit.p2pmsg.comun.enBufer
import es.secureaudit.p2pmsg.comun.escribirBytes
import es.secureaudit.p2pmsg.comun.hijos
import es.secureaudit.p2pmsg.comun.leerBytes
import es.secureaudit.p2pmsg.comun.name
import es.secureaudit.p2pmsg.crypto.CryptoPrimitives
import es.secureaudit.p2pmsg.storage.Deposito
import es.secureaudit.p2pmsg.storage.SecureDelete
import es.secureaudit.p2pmsg.storage.SecureStorage

/**
 * «Guardar desde otras apps» fuera de Android (docs/diseno-diario-notas.md
 * §5.3 B, §5.4 y J33): la carpeta de depósitos sellados y su par de claves.
 *
 * - La **pública** es un fichero de la carpeta ([Deposito.FICHERO_PUBLICA]):
 *   la lee quien deja cosas sin abrir la base —la extensión de compartir del
 *   iPhone y del Mac, el segundo proceso de Windows—. Que el fichero exista
 *   **es** el interruptor: sin él, nadie puede dejar nada.
 * - La **privada** vive en la base. [recoger] abre los depósitos con ella en
 *   cuanto la base está abierta, los entrega y los borra.
 *
 * Apagado de fábrica. Apagarlo borra la pública, los depósitos sin recoger y
 * la privada: lo que quedara sería ilegible para siempre.
 */
class DepositoNotas(
    private val carpeta: Fichero,
    /** Dónde se dejan, descifrados y de paso, los ficheros de un depósito: dentro del perfil. */
    private val temporal: Fichero,
    private val storage: SecureStorage,
) {
    private val publica get() = Fichero(carpeta, Deposito.FICHERO_PUBLICA)

    private fun privada(): ByteArray? =
        runCatching { storage.getSetting(AJUSTE_PRIVADA) }.getOrNull()?.takeIf { it.isNotBlank() }
            ?.let { runCatching { it.deHex() }.getOrNull() }?.takeIf { it.size == Deposito.PRIVADA_BYTES }

    fun encendido(): Boolean = privada() != null

    /** Enciende (par nuevo si no lo había) o apaga (borra el par y lo que hubiera sin recoger). */
    fun poner(si: Boolean) {
        if (si) {
            if (privada() == null) {
                val par = Deposito.generar()
                storage.setSetting(AJUSTE_PRIVADA, par.privada.aHex())
                par.privada.fill(0)
            }
            asegurar()
        } else {
            runCatching { storage.setSetting(AJUSTE_PRIVADA, "") }
            destruir(carpeta)
        }
    }

    /**
     * Al abrir la base: deja la carpeta de acuerdo con lo que dice la base.
     * Encendido, la pública del fichero tiene que ser la de la privada (un
     * perfil restaurado de una copia trae la privada y no el fichero);
     * apagado, no queda nada.
     */
    fun asegurar() {
        val priv = privada()
        if (priv == null) {
            if (carpeta.exists()) destruir(carpeta)
            return
        }
        runCatching {
            val debe = Deposito.publicaDe(priv)
            prepararCarpetaDeDeposito(carpeta)
            val hay = publica.takeIf { it.isFile() }?.let { runCatching { it.leerBytes() }.getOrNull() }
            if (hay == null || !hay.contentEquals(debe)) publica.escribirBytes(debe)
        }.onFailure { Registro.w(TAG, "No se pudo preparar la carpeta del depósito", it) }
        priv.fill(0)
    }

    /** Lo que traía un depósito. Los [ficheros] solo existen mientras dura la entrega. */
    class Recogido(val horaMs: Long, val texto: String?, val ficheros: List<Fichero>)

    /**
     * Abre cada depósito, lo entrega a [alRecoger] y lo borra. Uno que no se
     * abre (truncado, de otra clave) se descarta sin más (§5.3). Devuelve
     * cuántos se entregaron. Bloquea: nunca en el hilo que pinta.
     */
    fun recoger(alRecoger: (Recogido) -> Unit): Int {
        val priv = privada() ?: return 0
        val pendientes = carpeta.hijos().orEmpty().filter { it.isFile() && Deposito.pareceDeposito(it.name) }
        var entregados = 0
        try {
            for (f in pendientes) {
                val sitio = Fichero(temporal, CryptoPrimitives.randomBytes(8).aHex())
                try {
                    sitio.mkdirs()
                    val ficheros = ArrayList<Fichero>()
                    val lector = f.abrirLectura().enBufer().use { entrada ->
                        Deposito.Lector(entrada, priv).also { l ->
                            l.extraer { i, nombre ->
                                val sub = Fichero(sitio, i.toString()).also { it.mkdirs() }
                                Fichero(sub, nombreSeguro(nombre)).also { ficheros += it }.abrirEscritura()
                            }
                        }
                    }
                    alRecoger(Recogido(lector.horaMs, Deposito.textoDeNota(lector.titulo, lector.texto, lector.nota), ficheros))
                    entregados++
                } catch (e: Deposito.DepositoInvalido) {
                    Registro.w(TAG, "Un depósito no se abre y se descarta: ${e.message}")
                } catch (e: Exception) {
                    // La entrega falló (disco lleno, base cerrada a mitad): el depósito se queda para la próxima.
                    Registro.w(TAG, "No se pudo recoger un depósito", e)
                    continue
                } finally {
                    sitio.hijos()?.forEach { sub -> sub.hijos()?.forEach { SecureDelete.wipe(it) } }
                    sitio.borrarRecursivo()
                }
                f.delete()
            }
        } finally {
            priv.fill(0)
        }
        return entregados
    }

    companion object {
        private const val TAG = "DepositoNotas"
        const val CARPETA = "deposito"
        const val TEMPORAL = "deposito-abierto"
        private const val AJUSTE_PRIVADA = "notas_deposito_privada"

        /** El nombre que dio la otra app, sin rutas ni caracteres que un sistema de ficheros rechace. */
        fun nombreSeguro(nombre: String): String {
            val limpio = nombre.substringAfterLast('/').substringAfterLast('\\')
                .map { if (it < ' ' || it in "<>:\"|?*") '_' else it }.joinToString("").trim().trim('.')
            return limpio.take(120).ifEmpty { "archivo" }
        }

        /** El pánico y el apagado: la carpeta entera. Sin la privada, lo sellado ya era ruido. */
        fun destruir(carpeta: Fichero) {
            carpeta.hijos()?.forEach { runCatching { it.delete() } }
            carpeta.borrarRecursivo()
        }

        /**
         * Lo que hace quien **deja** un depósito con la base cerrada (el
         * segundo proceso de Windows): sella a la pública de la carpeta.
         * null si está apagado; lanza si la carpeta está llena.
         */
        fun dejar(carpeta: Fichero, titulo: String?, texto: String?, nota: String?, ficheros: List<Fichero>): Fichero? {
            val pub = Fichero(carpeta, Deposito.FICHERO_PUBLICA).takeIf { it.isFile() }
                ?.let { runCatching { it.leerBytes() }.getOrNull() }?.takeIf { it.size == Deposito.PUBLICA_BYTES } ?: return null
            val hay = carpeta.hijos().orEmpty().filter { Deposito.pareceDeposito(it.name) }
            val entrantes = ficheros.sumOf { it.length() }
            if (hay.size >= Deposito.MAX_DEPOSITOS || hay.sumOf { it.length() } + entrantes > Deposito.MAX_BYTES) throw DepositoLleno()
            val parcial = Fichero(carpeta, Deposito.nombreAlAzar() + ".tmp")
            try {
                parcial.abrirEscritura().use { salida ->
                    Deposito.escribir(
                        salida, pub, ahoraMs(), titulo, texto, nota,
                        ficheros.take(Deposito.MAX_FICHEROS).map { f -> Deposito.Fichero(f.name) { f.abrirLectura() } },
                    )
                }
                val destino = Fichero(carpeta, Deposito.nombreAlAzar())
                if (!parcial.renameTo(destino)) throw IllegalStateException("no se pudo dejar el depósito")
                return destino
            } finally {
                if (parcial.exists()) parcial.delete()
            }
        }
    }

    class DepositoLleno : Exception("El depósito está lleno")
}
