package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.storage.SecureStorage
import kotlin.concurrent.Volatile

/**
 * Los ajustes que **se recuerdan entre arranques**.
 *
 * Van dentro del almacén cifrado, con `setSetting`/`getSetting`, igual que los
 * puentes ([Puentes]). No en un fichero aparte ni en las preferencias del
 * sistema: el perfil entero se abre con la frase, y un ajuste suelto fuera de
 * él sería una pista sobre alguien que no ha abierto nada.
 *
 * Cada ajuste guarda **texto**, no un entero: un valor desconocido —porque
 * venga de una versión más nueva, o porque alguien lo tocó— cae en el valor por
 * defecto en vez de en un índice que no existe.
 */
class Preferencias(private val storage: SecureStorage) {

    /** Qué tema usa la ventana. */
    enum class Tema {
        /** El del sistema, si se puede saber. */
        SISTEMA,
        CLARO,
        OSCURO,
        /** El oscuro con el fondo negro puro (fase 3 de docs/diseno-apariencia.md). */
        NEGRO,
        ;

        companion object {
            /**
             * El de por defecto es **el del sistema** desde la 1.6.0 (decisión
             * del usuario del 03-10-2026, la misma que en Android 2.14.0): solo
             * cambia si la persona lo cambia, y quien ya eligió uno lo
             * conserva porque está guardado. Hasta entonces era oscuro, por
             * una razón que sigue siendo cierta: en Compose Desktop la
             * consulta al sistema es fiable en Windows y macOS y floja en
             * varios escritorios de Linux, donde «sistema» puede quedarse en
             * claro. Un texto desconocido (de una versión más nueva, o
             * tocado) cae en oscuro, que es lo que había.
             */
            fun de(texto: String?): Tema = when (texto) {
                null, "", "sistema" -> SISTEMA
                "claro" -> CLARO
                "negro" -> NEGRO
                else -> OSCURO
            }
        }

        fun texto(): String = when (this) {
            SISTEMA -> "sistema"
            CLARO -> "claro"
            OSCURO -> "oscuro"
            NEGRO -> "negro"
        }
    }

    var tema: Tema
        get() = Tema.de(runCatching { storage.getSetting(CLAVE_TEMA) }.getOrNull())
        set(valor) {
            runCatching { storage.setSetting(CLAVE_TEMA, valor.texto()) }
        }

    /**
     * Ajustes → Apariencia entero (fase 3 de docs/diseno-apariencia.md, §5):
     * la misma clave ([es.secureaudit.privchat.apariencia.Apariencia.CLAVE]) y
     * el mismo texto que en Android, también en la copia. El tema sigue en su
     * clave de siempre, que manda: una versión vieja lo sigue entendiendo.
     */
    var apariencia: es.secureaudit.privchat.apariencia.Apariencia
        get() = es.secureaudit.privchat.apariencia.Apariencia.de(
            texto(CLAVE_APARIENCIA),
            texto(CLAVE_TEMA),
        // El reloj (24 h o a. m./p. m.) se le da al núcleo, que pinta las horas.
        ).also { es.secureaudit.p2pmsg.comun.FormatoDeHora.eleccion = it.hora }
        set(valor) {
            ponerTexto(CLAVE_APARIENCIA, valor.texto())
            ponerTexto(CLAVE_TEMA, valor.tema.texto)
            es.secureaudit.p2pmsg.comun.FormatoDeHora.eleccion = valor.hora
        }

    /**
     * Relleno de tráfico: mensajes falsos del tamaño de los de verdad, para que
     * quien mire el flujo no sepa cuándo se habla.
     *
     * Encendido por defecto, como en la app. Se guarda **lo que se apaga** y no
     * lo que se enciende: así, un almacén que nunca tocó este ajuste —o uno
     * traído de un teléfono— llega con el relleno puesto, que es lo seguro.
     */
    var relleno: Boolean
        get() = runCatching { storage.getSetting(CLAVE_RELLENO) }.getOrNull() != "0"
        set(valor) {
            runCatching { storage.setSetting(CLAVE_RELLENO, if (valor) "1" else "0") }
        }

    /**
     * La duración que la hoja de «En persona» ofrece marcada (15, 60 o 240
     * minutos; docs/diseno-sin-internet.md §7.1). Una hora por defecto; nunca
     * «indefinido», que sería un radar.
     */
    var enPersonaMinutos: Int
        get() = runCatching { storage.getSetting(CLAVE_EN_PERSONA_MINUTOS) }.getOrNull()?.toIntOrNull()
            ?.takeIf { it in listOf(15, 60, 240) } ?: 60
        set(valor) {
            if (valor in listOf(15, 60, 240)) runCatching { storage.setSetting(CLAVE_EN_PERSONA_MINUTOS, valor.toString()) }
        }

    /**
     * El micrófono, el altavoz y la cámara de las llamadas en este PC
     * (08-11-2026). Se guarda el **nombre** que da el sistema, no el número, que cambia
     * al enchufar y desenchufar; null = el del sistema. Si el guardado ya no
     * está, se usa el del sistema. No viaja en la copia: es de esta máquina.
     */
    var microfonoLlamada: String?
        get() = texto(CLAVE_MICROFONO_LLAMADA)
        set(valor) = ponerTexto(CLAVE_MICROFONO_LLAMADA, valor)

    var altavozLlamada: String?
        get() = texto(CLAVE_ALTAVOZ_LLAMADA)
        set(valor) = ponerTexto(CLAVE_ALTAVOZ_LLAMADA, valor)

    var camaraLlamada: String?
        get() = texto(CLAVE_CAMARA_LLAMADA)
        set(valor) = ponerTexto(CLAVE_CAMARA_LLAMADA, valor)

    /**
     * El Bluetooth de «En persona» en este PC (13-11-2026, pedido por el
     * usuario: «puede que tengamos un Bluetooth en el PC y conectemos otro por
     * USB que queramos usar»). Se guarda la **dirección** del adaptador, no
     * `hci0`/`hci1`, que cambian al enchufar; null = el que BlueZ toma por
     * defecto, y si el guardado no está enchufado, también ese. No viaja en la
     * copia: es de esta máquina. Hoy solo lo usa Linux
     * (docs/diseno-bluetooth-pc.md, opción A).
     */
    var bluetoothPc: String?
        get() = texto(CLAVE_BLUETOOTH_PC)
        set(valor) {
            ponerTexto(CLAVE_BLUETOOTH_PC, valor)
            bluetoothElegido = valor?.takeIf { it.isNotBlank() }
        }

    init {
        // El medio de Bluetooth se crea antes que estas preferencias y no las
        // ve: lee la copia del proceso al encender «En persona».
        bluetoothElegido = texto(CLAVE_BLUETOOTH_PC)
    }

    private fun texto(clave: String): String? =
        runCatching { storage.getSetting(clave) }.getOrNull()?.takeIf { it.isNotBlank() }

    private fun ponerTexto(clave: String, valor: String?) {
        runCatching { storage.setSetting(clave, valor.orEmpty()) }
    }

    private fun bandera(clave: String, porDefecto: Boolean): Boolean =
        when (runCatching { storage.getSetting(clave) }.getOrNull()) { "1" -> true; "0" -> false; else -> porDefecto }

    private fun poner(clave: String, valor: Boolean) {
        runCatching { storage.setSetting(clave, if (valor) "1" else "0") }
    }

    /**
     * «Permitir llamadas»: el ajuste general, que apaga todas. **Encendido por
     * defecto**, porque lo que da permiso es activarlas en cada chat
     * (docs/diseno-videollamadas.md, «Disponibilidad por chat»), y al estrenar
     * no hay ningún chat activado. No viaja en la copia de ajustes: se decide
     * en cada aparato.
     */
    var recibirLlamadas: Boolean
        get() = bandera(CLAVE_LLAMADAS_GENERAL, true)
        set(valor) = poner(CLAVE_LLAMADAS_GENERAL, valor)

    /** El «Recibir llamadas» de la versión 1.17: solo para saber qué contactos dejar activados al migrar. */
    val recibirLlamadasAntes: Boolean
        get() = bandera(CLAVE_RECIBIR_LLAMADAS, false)

    /** (Telefono) Volver a pedir el PIN al volver del fondo (Android: app lock). */
    var bloqueoApp: Boolean
        get() = bandera(CLAVE_BLOQUEO_APP, false)
        set(valor) = poner(CLAVE_BLOQUEO_APP, valor)

    /**
     * «Bloquear al cabo de», en segundos (lote de endurecimiento, punto 3;
     * Android: `Preferences.appLockDelaySeconds`): al instante, 30 s, 1 min
     * o 5 min desde que la app se va al fondo. Un minuto por defecto, que es
     * lo que `MARGEN_BLOQUEO_MS` imponia hasta ahora a todo el mundo; alargar
     * el plazo es rebajar la proteccion y pide el PIN (Android igual). Un
     * texto desconocido cae en el minuto, nunca en un plazo que nadie eligio.
     */
    var bloqueoAlCabo: Int
        get() = runCatching { storage.getSetting(CLAVE_BLOQUEO_AL_CABO) }.getOrNull()?.toIntOrNull()
            ?.takeIf { it in PLAZOS_BLOQUEO } ?: 60
        set(valor) {
            if (valor in PLAZOS_BLOQUEO) runCatching { storage.setSetting(CLAVE_BLOQUEO_AL_CABO, valor.toString()) }
        }

    /** Los avisos dicen de quien es el mensaje. Apagado por defecto: en la pantalla de bloqueo lo lee cualquiera. */
    var avisosRemitente: Boolean
        get() = bandera(CLAVE_AVISOS_REMITENTE, false)
        set(valor) = poner(CLAVE_AVISOS_REMITENTE, valor)

    /** Los avisos llevan el texto del mensaje. Apagado por defecto, por lo mismo. */
    var avisosTexto: Boolean
        get() = bandera(CLAVE_AVISOS_TEXTO, false)
        set(valor) = poner(CLAVE_AVISOS_TEXTO, valor)

    /** Un sonido corto al entrar un mensaje con la app abierta. */
    var sonidoDentro: Boolean
        get() = bandera(CLAVE_SONIDO_DENTRO, true)
        set(valor) = poner(CLAVE_SONIDO_DENTRO, valor)

    /** La presentacion ya se vio (o se pidio no volver a verla). */
    var presentacionVista: Boolean
        get() = bandera(CLAVE_PRESENTACION, false)
        set(valor) = poner(CLAVE_PRESENTACION, valor)

    /**
     * Las condiciones de uso estan aceptadas (pauta 1.2 de la App Store,
     * 02-10-2026). Va dentro del almacen, o sea con el perfil: quien lo borra
     * todo y estrena otro las vuelve a ver.
     */
    var condicionesAceptadas: Boolean
        get() = bandera(CLAVE_CONDICIONES, false)
        set(valor) = poner(CLAVE_CONDICIONES, valor)

    /**
     * Ya se ha leído el aviso de «Ver un directo» de un canal
     * (docs/diseno-llamadas-grupo-y-directos.md §14.8): se enseña antes de
     * entrar la primera vez, y no más.
     */
    var avisoDirectoCanalVisto: Boolean
        get() = bandera(CLAVE_AVISO_DIRECTO_CANAL, false)
        set(valor) = poner(CLAVE_AVISO_DIRECTO_CANAL, valor)

    /**
     * Los ajustes de la persona como JSON, para el manifiesto de la copia
     * (docs/diseno-copia-periodica.md §1.4). Aqui viven en `settings`, asi que
     * viajan dentro de la base de todas formas; esto es por si la copia se
     * restaura en otra plataforma.
     */
    fun exportarJson(): String {
        val pares = QUE_VIAJAN.mapNotNull { k -> runCatching { storage.getSetting(k) }.getOrNull()?.let { k to it } }
        return pares.joinToString(",", "{", "}") { (k, v) -> "\"$k\":\"" + v.replace("\\", "\\\\").replace("\"", "\\\"") + "\"" }
    }

    /**
     * La apariencia de una copia de **otra plataforma** (O26 de
     * docs/diseno-apariencia.md), como `Preferences.importarJson` de Android:
     * una copia de Android la trae solo en el JSON del manifiesto (allí vive en
     * `SharedPreferences`, no en la base), con el tema en `tema`. Una copia de
     * un PC o de un iPhone ya la trae en la base: entonces no se toca nada.
     * Un JSON ilegible no rompe nada.
     */
    fun importarAparienciaDeCopia(json: String) {
        if (json.isBlank() || texto(CLAVE_APARIENCIA) != null) return
        val texto = valorDeJson(json, CLAVE_APARIENCIA) ?: return
        val tema = valorDeJson(json, CLAVE_TEMA) ?: valorDeJson(json, CLAVE_TEMA_ANDROID)
        apariencia = es.secureaudit.privchat.apariencia.Apariencia.de(texto, tema)
    }

    companion object {
        private val QUE_VIAJAN = listOf(
            CLAVE_TEMA, CLAVE_APARIENCIA, CLAVE_RELLENO, CLAVE_BLOQUEO_APP, CLAVE_BLOQUEO_AL_CABO, CLAVE_EN_PERSONA_MINUTOS,
            CLAVE_AVISOS_REMITENTE, CLAVE_AVISOS_TEXTO, CLAVE_SONIDO_DENTRO, CLAVE_CONDICIONES,
        )
        /** Los plazos que ofrece «Bloquear al cabo de», en segundos. */
        val PLAZOS_BLOQUEO: List<Int> = listOf(0, 30, 60, 300)

        private const val CLAVE_BLOQUEO_AL_CABO = "escritorio_bloqueo_al_cabo"
        private const val CLAVE_TEMA = "escritorio_tema"
        /** El tema en el JSON de una copia de Android (`Preferences.KEY_TEMA`). */
        private const val CLAVE_TEMA_ANDROID = "tema"

        /**
         * El valor de texto de [clave] en un objeto JSON plano (el del
         * manifiesto: claves y valores sueltos, sin anidar), o null. Entiende
         * los escapes de JSON; lo que no sea texto (números, sí/no) da null.
         */
        fun valorDeJson(json: String, clave: String): String? {
            val marca = "\"" + clave + "\""
            var desde = 0
            while (true) {
                val i = json.indexOf(marca, desde)
                if (i < 0) return null
                desde = i + marca.length
                var j = desde
                while (j < json.length && json[j].isWhitespace()) j++
                if (j >= json.length || json[j] != ':') continue
                j++
                while (j < json.length && json[j].isWhitespace()) j++
                if (j >= json.length || json[j] != '"') return null
                val sb = StringBuilder()
                j++
                while (j < json.length) {
                    val c = json[j]
                    when {
                        c == '"' -> return sb.toString()
                        c == '\\' && j + 1 < json.length -> {
                            j++
                            when (val e = json[j]) {
                                'n' -> sb.append('\n')
                                't' -> sb.append('\t')
                                'r' -> sb.append('\r')
                                'b' -> sb.append('\b')
                                'f' -> sb.append('\u000C')
                                'u' -> {
                                    val hex = json.substring(j + 1, minOf(j + 5, json.length))
                                    sb.append(hex.toIntOrNull(16)?.toChar() ?: return null)
                                    j += 4
                                }
                                else -> sb.append(e)
                            }
                        }
                        else -> sb.append(c)
                    }
                    j++
                }
                return null
            }
        }
        private const val CLAVE_APARIENCIA = es.secureaudit.privchat.apariencia.Apariencia.CLAVE
        const val CLAVE_RELLENO = "escritorio_relleno"
        const val CLAVE_BLOQUEO_APP = "escritorio_bloqueo_app"
        const val CLAVE_EN_PERSONA_MINUTOS = "escritorio_en_persona_minutos"
        const val CLAVE_AVISOS_REMITENTE = "escritorio_avisos_remitente"
        const val CLAVE_AVISOS_TEXTO = "escritorio_avisos_texto"
        const val CLAVE_SONIDO_DENTRO = "escritorio_sonido_dentro"
        const val CLAVE_PRESENTACION = "escritorio_presentacion_vista"
        const val CLAVE_CONDICIONES = "escritorio_condiciones_aceptadas"
        const val CLAVE_AVISO_DIRECTO_CANAL = "escritorio_aviso_directo_canal_visto"
        const val CLAVE_RECIBIR_LLAMADAS = "escritorio_recibir_llamadas"
        const val CLAVE_LLAMADAS_GENERAL = "escritorio_recibir_llamadas.general"
        const val CLAVE_MICROFONO_LLAMADA = "escritorio_microfono_llamada"
        const val CLAVE_ALTAVOZ_LLAMADA = "escritorio_altavoz_llamada"
        const val CLAVE_CAMARA_LLAMADA = "escritorio_camara_llamada"
        const val CLAVE_BLUETOOTH_PC = "escritorio_bluetooth_pc"

        /**
         * [bluetoothPc] del perfil abierto, para `MedioBleLinux`, que se monta
         * en `mediosCercanos()` sin acceso a las preferencias y la lee cada vez
         * que «En persona» se enciende.
         */
        @Volatile
        var bluetoothElegido: String? = null
            private set
    }
}
