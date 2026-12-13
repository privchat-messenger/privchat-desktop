package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.comun.hijos
import es.secureaudit.p2pmsg.comun.leerBytes
import es.secureaudit.p2pmsg.crypto.IdentityKeyPair
import es.secureaudit.p2pmsg.protocol.PerfilPayload
import es.secureaudit.privchat.chat.DemoScript
import es.secureaudit.privchat.escritorio.Imagenes
import es.secureaudit.privchat.escritorio.ServiciosEscritorio

/*
 * Las capturas de la App Store (iosApp/capturas.sh). Apple pide la app en
 * uso, y un perfil recien creado no tiene conversaciones que ensenar. Con
 * `--demo` (Principal.ios.kt) se siembran en el perfil DE PRUEBA del
 * simulador unos contactos y una conversacion: son filas locales, sin sesion
 * ni direccion, como el contacto «Prueba» de `--abrir`; nada viaja por Tor ni
 * sale del simulador. En un iPhone de verdad `--demo` no hace nada: lo mira
 * `esSimulador()` antes de llegar aqui.
 *
 * No son textos de interfaz (no van en strings.xml): son el contenido de
 * ejemplo de las capturas, por idioma.
 */

private const val CLAVE_DEMO = "demo.sembrada"

/** Un contacto de la demostracion y sus mensajes, en orden: true = mio. */
private class ContactoDemo(val nombre: String, val verificado: Boolean, val mensajes: List<Pair<Boolean, String>>)

private fun contenido(idioma: String): List<ContactoDemo> = when (idioma) {
    "en" -> listOf(
        ContactoDemo("Martha", true, listOf(
            false to "Did you get home all right?",
            true to "Yes, just arrived. Still on for tomorrow at 10?",
            false to "Perfect. I'll send you the address here.",
            true to "Great. Nothing we write here goes through any server.",
            false to "That's exactly why I asked you to install it.",
        )),
        ContactoDemo("Paul", false, listOf(false to "I'll send you the document this afternoon.")),
        ContactoDemo("Lucy", true, listOf(true to "Thanks for the invitation!")),
        ContactoDemo("Andrew", false, listOf(false to "See you on Saturday.")),
    )
    "ru" -> listOf(
        ContactoDemo("Марта", true, listOf(
            false to "Ты хорошо добралась?",
            true to "Да, только что пришла. Завтра в 10 в силе?",
            false to "Отлично. Адрес пришлю сюда.",
            true to "Здорово. Всё, что мы пишем здесь, не проходит ни через какой сервер.",
            false to "Поэтому я и попросила тебя установить его.",
        )),
        ContactoDemo("Павел", false, listOf(false to "Пришлю тебе документ сегодня днём.")),
        ContactoDemo("Люся", true, listOf(true to "Спасибо за приглашение!")),
        ContactoDemo("Андрей", false, listOf(false to "Увидимся в субботу.")),
    )
    "zh" -> listOf(
        ContactoDemo("玛尔塔", true, listOf(
            false to "你平安到家了吗？",
            true to "到了，刚到。明天十点还见面吗？",
            false to "好的。我在这里把地址发给你。",
            true to "太好了。我们在这里写的内容不经过任何服务器。",
            false to "这正是我让你装它的原因。",
        )),
        ContactoDemo("保罗", false, listOf(false to "今天下午我把文件发给你。")),
        ContactoDemo("露西", true, listOf(true to "谢谢你的邀请！")),
        ContactoDemo("安德烈", false, listOf(false to "周六见。")),
    )
    else -> listOf(
        ContactoDemo("Marta", true, listOf(
            false to "¿Llegaste bien?",
            true to "Sí, acabo de llegar. ¿Seguimos con lo de mañana a las 10?",
            false to "Perfecto. Te paso la dirección por aquí.",
            true to "Genial. Lo que escribimos aquí no pasa por ningún servidor.",
            false to "Por eso te pedí que la instalaras.",
        )),
        ContactoDemo("Pablo", false, listOf(false to "Te mando el documento esta tarde.")),
        ContactoDemo("Lucía", true, listOf(true to "¡Gracias por la invitación!")),
        ContactoDemo("Andrés", false, listOf(false to "Nos vemos el sábado.")),
    )
}

/**
 * Siembra la demostracion si el perfil no tiene contactos todavia. Los de
 * abajo se escriben primero para que la conversacion principal quede arriba
 * en la lista (se ordena por el ultimo mensaje).
 */
internal fun sembrarDemo(s: ServiciosEscritorio, idioma: String) {
    if (ModoCapturas.fotos.isNotEmpty()) return sembrarDemoTiendas(s, idioma)
    // La marca va en los ajustes y no en `engine.state`: al arrancar, el
    // estado todavia puede venir vacio y la demostracion se sembraba dos
    // veces (contactos repetidos en la captura de la lista).
    if (s.ajustes.getSetting(CLAVE_DEMO) != null) return
    s.ajustes.setSetting(CLAVE_DEMO, idioma)
    contenido(idioma).reversed().forEachIndexed { c, contacto ->
        val otro = IdentityKeyPair.generate()
        s.ajustes.upsertContact(otro.peerId, contacto.nombre, null, otro.publicBundle(), contacto.verificado)
        contacto.mensajes.forEachIndexed { i, (mio, texto) ->
            s.ajustes.enqueueMessage(
                msgId = "demo-$c-$i", peerId = otro.peerId,
                direction = if (mio) "outgoing" else "incoming",
                ciphertextBlob = ByteArray(0), bucketSize = "TEXT", body = texto,
                // Lo mio, ya entregado: un «pending» sin cifrar ni direccion se quedaria en la cola.
                initialState = if (mio) "acked" else null,
            )
        }
    }
    s.engine.refresh()
}

/**
 * Arrancada para hacer capturas de las tiendas (`--capturas` en el Mac,
 * `--demo` en el simulador del iPhone; nunca el botón «Ver una demostración»).
 * Solo oculta la banda roja de «sin sesión»: los contactos de ejemplo no
 * tienen sesión y las capturas no llevan bandas rojas (23-11-2026).
 */
internal object ModoCapturas {
    @kotlin.concurrent.Volatile var activo = false

    /**
     * Las fotos de las capturas de las TIENDAS (nombre de fichero → bytes),
     * que pasa `--capturas … --fotos <carpeta>` (fotos sin derechos, CC0). Con
     * alguna, la demostración es la de las tiendas ([sembrarDemoTiendas]) y no
     * la de siempre; vacío (lo normal, y en las pruebas), nada cambia.
     */
    @kotlin.concurrent.Volatile var fotos: Map<String, ByteArray> = emptyMap()

    /** El idioma de la demostración de las tiendas, para [tituloTienda]. */
    @kotlin.concurrent.Volatile var idioma: String? = null

    /**
     * Sin emojis en los textos de ejemplo: el simulador del iPhone del Mac de
     * alquiler no tiene la fuente de emojis y pinta «?» (O34 de diseno-apariencia.md).
     */
    @kotlin.concurrent.Volatile var sinEmoji = false
}

/** Lee las `.jpg` de [carpeta] para la demostración de las tiendas (simulador del iPhone). */
internal fun cargarFotosDeCapturas(carpeta: String, idioma: String) {
    val fotos = Fichero(carpeta).hijos().orEmpty()
        .filter { it.isFile() && it.getName().lowercase().endsWith(".jpg") }
        .associate { it.getName() to it.leerBytes() }
    if (fotos.isEmpty()) return
    ModoCapturas.fotos = fotos
    ModoCapturas.idioma = idioma
    ModoCapturas.sinEmoji = true
}

/** Quita los emojis (y sus variantes y uniones) y los espacios que dejan. */
private fun quitarEmoji(s: String): String {
    val sb = StringBuilder()
    var i = 0
    while (i < s.length) {
        val c = s[i]
        val cp = if (c.isHighSurrogate() && i + 1 < s.length) ((c.code - 0xD800) shl 10) + (s[i + 1].code - 0xDC00) + 0x10000 else c.code
        val ancho = if (cp > 0xFFFF) 2 else 1
        val esEmoji = cp in 0x1F000..0x1FAFF || cp in 0x2600..0x27BF || cp == 0xFE0F || cp == 0x200D || cp in 0x2B00..0x2BFF
        if (!esEmoji) sb.append(s, i, i + ancho)
        i += ancho
    }
    return sb.toString().replace(Regex(" {2,}"), " ").trim()
}

/**
 * `--pantallas abrir:@grupo` (o `@canal`, `@susc`, `@bob`): el nombre de ese chat
 * en el idioma de la demostración. Así la orden va en ASCII: en Windows los
 * argumentos con cirílico o chino llegan rotos a la aplicación.
 */
internal fun tituloTienda(clave: String): String? = ModoCapturas.idioma?.let { textosTienda(it) }?.let {
    when (clave) {
        "grupo" -> it.grupo
        "canal" -> it.canal
        "susc" -> it.susc
        "bob" -> it.bob
        else -> null
    }
}

/** El nombre del contacto cuya conversacion sale en la captura «chat». */
internal fun contactoPrincipalDemo(idioma: String): String =
    if (ModoCapturas.fotos.isNotEmpty()) textosTienda(idioma).bob else contenido(idioma).first().nombre

/*
 * La demostración de las capturas de las tiendas (23-11-2026): la misma que
 * siembra Android para las suyas (app/src/debug, DemoReceiver), para que las
 * capturas de todas las plataformas cuenten lo mismo: Bob con una foto, una
 * nota de voz y un archivo; un grupo; un canal propio y otro seguido; y mi
 * perfil con foto, frase y portada. Todo con las siembras del núcleo
 * (`seedDemoConversation`, `seedDemoGrupo`, `Canales.seedDemo`): filas locales,
 * nada viaja por Tor. Los textos son los de `app/src/debug/res/values-*` (demo.xml).
 */
private class TextosTienda(
    val bob: String, val in1: String, val out1: String, val in2: String, val adjunto: String,
    val out2: String, val out3: String, val libre: String, val clara: String,
    val grupo: String, val gIn1: String, val gOut1: String, val gIn2: String,
    val canal: String, val canalDesc: String, val canalPosts: List<String>,
    val susc: String, val suscDesc: String, val suscPosts: List<String>,
    val miEstado: String,
    val miNombre: String,
)

private fun textosTienda(idioma: String): TextosTienda = when (idioma) {
    "en" -> TextosTienda(
        "Bob", "Did you get home okay?", "Just got in — it was pouring 🌧️", "Can you send me that photo from earlier?",
        "route.pdf", "Here you go", "I'll call you tomorrow", "Alice", "Clara",
        "Weekend plan", "What time are we meeting?", "10:00 at the north entrance", "Perfect, I'll bring the map 🗺️",
        "Announcements", "News from the club, signed by this channel.",
        listOf(
            "Welcome! Posts here are signed and can't be silently rewritten.",
            "Saturday's route is confirmed: 10:00, north entrance.",
            "Bring water — the forecast says sun ☀️",
        ),
        "Weather alerts", "Forecasts for the area, twice a day.",
        listOf("Clear skies expected all weekend.", "Heads-up: strong wind on Sunday afternoon.", "Rain returning on Monday."),
        "Out on the trail this weekend 🥾", "Me",
    )
    "ru" -> TextosTienda(
        "Боб", "Ты нормально добрался домой?", "Да, только что зашёл 🌧️", "Скинешь ту фотку, что была раньше?",
        "маршрут.pdf", "Держи", "Завтра позвоню", "Алиса", "Клара",
        "План на субботу", "Во сколько встречаемся?", "В 10 у северного входа", "Отлично, возьму карту 🗺️",
        "Объявления", "Новости клуба, подписанные этим каналом.",
        listOf(
            "Добро пожаловать! Записи здесь подписаны, и их нельзя незаметно переписать.",
            "Маршрут на субботу подтверждён: 10:00, северный вход.",
            "Возьмите воду — обещают солнце ☀️",
        ),
        "Погодные оповещения", "Прогнозы по району, дважды в день.",
        listOf("На выходных ожидается ясная погода.", "Внимание: в воскресенье днём сильный ветер.", "В понедельник снова дождь."),
        "На выходных в походе 🥾", "Я",
    )
    "zh" -> TextosTienda(
        "鲍勃", "你到家了吗？", "到了，刚进门 🌧️", "能把刚才那张照片发我吗？",
        "路线.pdf", "给你", "我明天给你打电话", "爱丽丝", "小云",
        "周末计划", "我们几点碰面？", "十点在北门见", "好的，我带地图 🗺️",
        "公告", "俱乐部动态，由本频道签名发布。",
        listOf("欢迎！这里的内容经过签名，无法被悄悄改写。", "周六路线已确认：10:00，北门。", "记得带水——天气预报是晴天 ☀️"),
        "天气预警", "本地区天气预报，每日两次。",
        listOf("周末预计天气晴朗。", "注意：周日下午有大风。", "周一将再次降雨。"),
        "周末去徒步 🥾", "我",
    )
    else -> TextosTienda(
        "Bob", "¿Llegaste bien a casa?", "Sí, acabo de entrar 🌧️", "¿Me pasas la foto de antes?",
        "ruta.pdf", "Aquí la tienes", "Te llamo mañana", "Alicia", "Clara",
        "Plan del sábado", "¿A qué hora quedamos?", "A las 10 en la entrada norte", "Perfecto, llevo el mapa 🗺️",
        "Avisos", "Novedades del club, firmadas por este canal.",
        listOf(
            "¡Bienvenidos! Lo publicado aquí va firmado y no se puede reescribir en silencio.",
            "La ruta del sábado está confirmada: 10:00, entrada norte.",
            "Traed agua: el pronóstico da sol ☀️",
        ),
        "Avisos del tiempo", "Pronósticos de la zona, dos veces al día.",
        listOf("Fin de semana despejado a la vista.", "Atención: viento fuerte el domingo por la tarde.", "El lunes vuelve la lluvia."),
        "De ruta este fin de semana 🥾", "Yo",
    )
}

private fun sinEmojis(t: TextosTienda): TextosTienda {
    val q = ::quitarEmoji
    return TextosTienda(
        q(t.bob), q(t.in1), q(t.out1), q(t.in2), t.adjunto, q(t.out2), q(t.out3), q(t.libre), q(t.clara),
        q(t.grupo), q(t.gIn1), q(t.gOut1), q(t.gIn2), q(t.canal), q(t.canalDesc), t.canalPosts.map(q),
        q(t.susc), q(t.suscDesc), t.suscPosts.map(q), q(t.miEstado), q(t.miNombre),
    )
}

/**
 * Los canales de la pantalla de prueba del directo de canal
 * (`--pantalla=directo-…`, capturas): los de la demostración; si esa
 * demostración no trae canales, los de las tiendas en su idioma. Devuelve
 * (el mío, el que sigo).
 */
internal fun canalesDeDemoParaElDirecto(s: ServiciosEscritorio): Pair<String?, String?> {
    if (s.canales.state.value.propios.isEmpty() || s.canales.state.value.suscritos.isEmpty()) {
        val idioma = ModoCapturas.idioma ?: s.ajustes.getSetting(CLAVE_DEMO) ?: "es"
        val t = textosTienda(idioma).let { if (ModoCapturas.sinEmoji) sinEmojis(it) else it }
        runCatching { s.canales.seedDemo(t.canal, t.canalDesc, t.canalPosts, t.susc, t.suscDesc, t.suscPosts) }
    }
    val e = s.canales.state.value
    return e.propios.firstOrNull()?.canalId to e.suscritos.firstOrNull()?.canalId
}

private fun sembrarDemoTiendas(s: ServiciosEscritorio, idioma: String) {
    if (s.ajustes.getSetting(CLAVE_DEMO) != null) return
    s.ajustes.setSetting(CLAVE_DEMO, idioma)
    ModoCapturas.idioma = idioma
    val t = textosTienda(idioma).let { if (ModoCapturas.sinEmoji) sinEmojis(it) else it }
    val fotos = ModoCapturas.fotos
    val parque = fotos["parque.jpg"]?.let { runCatching { Imagenes.procesarParaEnvio(it).jpeg }.getOrNull() } ?: ByteArray(0)
    s.engine.seedDemoConversation(
        DemoScript(t.bob, t.in1, t.out1, t.in2, t.adjunto, t.out2, t.out3, t.libre),
        parque, verified = true, todoEntregado = true,
    )
    s.engine.seedDemoGrupo(t.grupo, t.clara, t.gIn1, t.gOut1, t.gIn2)
    s.canales.seedDemo(t.canal, t.canalDesc, t.canalPosts, t.susc, t.suscDesc, t.suscPosts)
    fotos["perfil-perro.jpg"]?.let { f ->
        runCatching { Imagenes.paraPerfil(f, 256, PerfilPayload.MAX_FOTO_BYTES)?.jpeg }.getOrNull()?.let { s.engine.ponerMiFoto(it) }
    }
    s.engine.ponerMiNombre(t.miNombre)
    s.engine.ponerMiEstado(t.miEstado)
    s.engine.ponerMiPortada("oceano")
    s.engine.refresh()
}

/**
 * El grupo de la pantalla de prueba de la sala (`--pantalla=sala-…`,
 * [salaDeDemo]): el que ya tenga el perfil de la demostración o, si no tiene
 * ninguno, uno nuevo con sus tres primeros contactos y el nombre del grupo de
 * las capturas, en su idioma. Vacío si la demostración aún no está sembrada.
 */
internal fun grupoDeDemoParaLaSala(s: ServiciosEscritorio): String {
    s.engine.state.value.grupos.firstOrNull()?.let { return it.groupId }
    val idioma = s.ajustes.getSetting(CLAVE_DEMO) ?: return ""
    val contactos = s.engine.state.value.contacts.filter { !it.esPropio }.take(3).map { it.peerId }
    if (contactos.size < 3) return ""
    return runCatching { s.engine.createGroup(textosTienda(idioma).grupo, contactos) }.getOrDefault("")
}
