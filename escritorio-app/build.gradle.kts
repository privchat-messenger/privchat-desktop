import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

/**
 * `:escritorio-app` — la ventana de PrivChat en un PC: Compose Multiplataforma
 * sobre el motor de `:escritorio` (docs/diseno-multiplataforma.md, fase 1).
 *
 * Solo pinta y recoge gestos. Todo lo que sabe de claves, almacen, Tor y
 * protocolo vive en `:escritorio` y en `:nucleo`, y esa frontera es a
 * proposito: asi el motor se prueba sin ventana, y la ventana no puede
 * inventarse un camino que el motor no tenga.
 *
 * **Ninguna cadena de interfaz vive en el codigo**, como en la app: salen de
 * los recursos, en los cuatro idiomas, desde el primer dia.
 */
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

/**
 * Multiplataforma desde B2 (docs/diseno-apple.md): las pantallas suben a
 * `commonMain` y las consume la ventana de PC (`jvmMain`: ventana, dialogos
 * de fichero, bandeja) y la app de iPhone (`iosMain`). Los objetivos de iOS
 * solo compilan en un Mac; en Windows y Linux el plugin los desactiva con un
 * aviso, como en `:nucleo` y `:escritorio`.
 */
kotlin {
    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }
    // El framework que monta la app de Xcode (`MainViewController`).
    listOf(iosArm64(), iosSimulatorArm64()).forEach { objetivo ->
        objetivo.binaries.framework {
            baseName = "PrivChatApp"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":escritorio"))
            implementation(project(":nucleo"))
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.ui)
            implementation(compose.components.resources)
            implementation(libs.kotlinx.coroutines.core)
        }
        jvmMain.dependencies {
            implementation(compose.desktop.currentOs)
            // Opus en Java puro (BSD, port de libopus): las notas de voz del PC,
            // en el mismo Ogg Opus que graba Android.
            implementation("io.github.jaredmdobson:concentus:1.0.2")
            // JavaFX Media para ver los videos dentro de la app (el visor de
            // Android): el de la plataforma en la que se construye, como
            // `compose.desktop.currentOs`. Los videos se le sirven desde memoria.
            val so = System.getProperty("os.name").lowercase()
            val arm = System.getProperty("os.arch").lowercase().let { it == "aarch64" || it == "arm64" }
            val fx = when {
                so.startsWith("windows") -> "win"
                so.contains("mac") -> if (arm) "mac-aarch64" else "mac"
                else -> if (arm) "linux-aarch64" else "linux"
            }
            // 23.0.2 y no 21.0.x: es la primera con el descodificador para
            // libavcodec 61 (FFmpeg 7, el de Debian 13, Kali y Ubuntu 24.10+);
            // con la 21 esos Linux daban ERROR_MEDIA_AUDIO_FORMAT_UNSUPPORTED.
            // Pide Java 21, el mismo suelo que ya tiene la app.
            for (m in listOf("base", "graphics", "media", "swing")) implementation("org.openjfx:javafx-$m:23.0.2:$fx")
        }
        jvmTest.dependencies {
            implementation(libs.junit)
            implementation(compose.desktop.uiTestJUnit4)
        }
    }
}

/**
 * Las cadenas, en los cuatro idiomas, salen de `composeResources/values*`, que
 * es el mismo formato que usa la app. El paquete de la clase generada se fija
 * aqui para que no dependa del nombre del modulo.
 */
compose.resources {
    publicResClass = true
    packageOfResClass = "es.secureaudit.privchat.escritorio.app.recursos"
    generateResClass = auto
}

/**
 * Un JDK que tenga `jpackage`. Primero el que corre Gradle --en Linux es lo
 * normal--, y si no lo trae, el JDK 21 instalado aparte en Windows. Si tampoco
 * esta, se devuelve esa ruta igual: `jpackage` fallara con un mensaje claro al
 * empaquetar, en vez de romper la compilacion de quien solo queria compilar.
 */
fun jdkConJpackage(): String {
    val propio = File(System.getProperty("java.home"))
    val esWindows = System.getProperty("os.name").lowercase().startsWith("windows")
    val binario = if (esWindows) "jpackage.exe" else "jpackage"
    if (File(propio, "bin/$binario").isFile) return propio.absolutePath
    return "C:/Program Files/Java/jdk-21"
}

compose.desktop {
    application {
        mainClass = "es.secureaudit.privchat.escritorio.app.PrincipalKt"
        // `jpackage` no viene en el JBR de Android Studio, que es el JDK con
        // el que corre Gradle en Windows: hay que apuntar a un JDK completo.
        // En Linux --donde hay que hacer el .deb, porque `jpackage` necesita
        // `dpkg`-- el JDK que corre Gradle suele traerlo ya, asi que se usa ese
        // y no una ruta de otro sistema operativo. `JDK_JPACKAGE` manda sobre
        // todo, para la maquina donde ninguna de las dos cosas valga.
        javaHome = System.getenv("JDK_JPACKAGE") ?: jdkConJpackage()
        nativeDistributions {
            // Windows, Linux y, desde el 2026-09-18, macOS (docs/diseno-apple.md,
            // via A). El plugin solo crea las tareas del sistema en que corre:
            // el .dmg sale de un Mac, y la firma y la
            // notarizacion NO las hace jpackage sino rcodesign desde Windows.
            targetFormats(TargetFormat.Msi, TargetFormat.Deb, TargetFormat.Dmg)
            packageName = "PrivChat"
            // El escritorio lleva SU PROPIA cuenta y empieza en 1.0.0. No es la
            // continuacion del telefono: es un producto nuevo que comparte
            // `:nucleo`, no una version mas de la app de Android --que va por
            // el 2.7.0 y por `versionCode`, que es cosa de Play y solo de Play.
            // Lo unico que tiene que cuadrar entre los dos es el cable.
            packageVersion = "1.29.0"
            vendor = "PrivChat"
            description = "Mensajeria cifrada por Tor, sin servidor y sin cuentas"
            // La biblioteca nativa de arti viaja dentro del paquete y se carga
            // por ruta absoluta (ArtiNative.ruta): una aplicacion de jpackage
            // no tiene un java.library.path util.
            appResourcesRootDir.set(layout.projectDirectory.dir("recursos-nativos"))
            // jdk.httpserver: el servidor local de los videos (VideoJvm); jdk.unsupported.desktop:
            // JFXPanel, que incrusta JavaFX en la ventana. Sin ellos el video no abre en el paquete.
            modules("java.sql", "java.naming", "jdk.unsupported", "jdk.httpserver", "jdk.unsupported.desktop")
            windows {
                // El icono, con la misma geometria que el del telefono: un
                // icono distinto en cada sitio serian dos productos.
                iconFile.set(project.file("iconos/privchat.ico"))
                menuGroup = "PrivChat"
                // Fijo y generado una sola vez: si cambia, cada actualizacion
                // se instalaria al lado de la anterior en vez de encima.
                upgradeUuid = "8f5d2a41-6c3e-4b77-9a0d-5d1c2f7e8b34"
            }
            linux {
                iconFile.set(project.file("iconos/privchat.png"))
                packageName = "privchat"
                menuGroup = "Network"
            }
            macOS {
                // El .icns sale del mismo .png (iconos/hacer-icns.py).
                iconFile.set(project.file("iconos/privchat.icns"))
                bundleID = "es.secureaudit.privchat"
                // El numero de COMPILACION de la Mac App Store (CFBundleVersion),
                // que Apple exige MAS ALTO en cada subida aunque la version que ve
                // la gente (1.0.4) no cambie. La primera subida del 20-09 gasto el
                // «1.0.4», y Compose solo admite tres numeros, asi que la siguiente
                // compilacion de la misma version es «1.0.5».
                packageBuildVersion = "1.29.0"
                dockName = "PrivChat"
                // arm64 exige Big Sur como minimo; por debajo de Monterey
                // Compose no se prueba, y la nativa se compila para arm64.
                minimumSystemVersion = "12.0"
                // La firma va aparte, con rcodesign y macos/entitlements.plist,
                // sobre la imagen que deja createDistributable.
                signing { sign.set(false) }
                infoPlist {
                    // Sin estas descripciones macOS mata el proceso al pedir
                    // la camara, el microfono o el Bluetooth, en vez de
                    // preguntar (la parte nativa del Bluetooth, ble-jni/src/
                    // macos.rs, ni lo intenta si falta la suya).
                    extraKeysRawXml = """
                        <key>NSCameraUsageDescription</key>
                        <string>PrivChat usa la cámara para leer códigos QR, hacer fotos y en las videollamadas. / PrivChat uses the camera to scan QR codes, take photos and for video calls.</string>
                        <key>NSMicrophoneUsageDescription</key>
                        <string>PrivChat usa el micrófono para grabar notas de voz y en las llamadas. / PrivChat uses the microphone to record voice notes and for calls.</string>
                        <key>NSBluetoothAlwaysUsageDescription</key>
                        <string>PrivChat usa Bluetooth solo cuando enciendes «En persona», para hablar con un contacto que está cerca sin internet. / PrivChat uses Bluetooth only when you turn on In person, to talk to a contact nearby without internet.</string>
                        <key>NSLocalNetworkUsageDescription</key>
                        <string>PrivChat usa la red local solo cuando enciendes «En persona», para hablar con un contacto que está en la misma red sin internet. / PrivChat uses the local network only when you turn on In person, to talk to a contact on the same network without internet.</string>
                        <key>LSApplicationCategoryType</key>
                        <string>public.app-category.social-networking</string>
                        <!-- El enlace de invitación (docs/diseno-enlace-invitacion.md §3): en el Mac
                             la JVM no recibe Universal Links (son del delegado de AppKit), así que
                             la página /i ofrece «Abrir en PrivChat» hacia privchat:… y AWT lo entrega. -->
                        <key>CFBundleURLTypes</key>
                        <array>
                          <dict>
                            <key>CFBundleURLName</key>
                            <string>es.secureaudit.privchat.enlace</string>
                            <key>CFBundleURLSchemes</key>
                            <array><string>privchat</string></array>
                          </dict>
                        </array>
                    """.trimIndent()
                }
            }
        }
    }
}

/**
 * Las nativas que empaqueta `jpackage`: las mismas de `nativo/` en la raiz que
 * usa el bot. Se copian a `recursos-nativos/<plataforma>/` antes de empaquetar,
 * que es donde Compose Desktop espera los recursos por sistema.
 */
val copiarNativas by tasks.registering(Copy::class) {
    from(rootProject.layout.projectDirectory.dir("nativo")) {
        include("windows-x86_64/privchat_arti.dll")
        include("linux-x86_64/libprivchat_arti.so")
        // La camara (docs/diseno-camara-escritorio.md). Va aparte de la de
        // arti a proposito, y se carga solo al abrir la camara; pero tiene que
        // ESTAR en el paquete, o el escaner de QR no existe en la instalada.
        include("windows-x86_64/privchat_camara.dll")
        include("linux-x86_64/libprivchat_camara.so")
        // Codec2 para la nota de voz por la malla (docs/diseno-codec2-voip.md).
        // Como la camara: va aparte, se carga solo al grabar/reproducir una
        // nota por radio, pero tiene que ESTAR en el paquete o el escritorio
        // instalado no la encuentra (Nativo.candidatos mira recursos-nativos).
        include("windows-x86_64/privchat_codec2.dll")
        include("linux-x86_64/libprivchat_codec2.so")
        // Bluetooth LE de «En persona» (docs/diseno-bluetooth-pc.md, opción A):
        // Linux (BlueZ por D-Bus; la misma que lleva el bot para el Buzón) y
        // macOS (CoreBluetooth, compilada en el Mac). Se carga solo
        // desde aquí (BluetoothPc), y sin ella no hay tarjeta.
        include("linux-x86_64/libprivchat_ble.so")
        include("macos-aarch64/libprivchat_ble.dylib")
        // Los transportes conectables: sin esto el escritorio no sirve donde
        // Tor esta bloqueado, que es justo donde mas falta hace.
        include("windows-x86_64/lyrebird.exe")
        include("linux-x86_64/lyrebird")
        // El monedero de Monero (docs/diseno-monedero-monero.md §16): aparte, y
        // cargado solo al abrir el monedero; sin la biblioteca, el monedero no
        // sale (motorMonero()). En la Mac App Store va oculto (D9) aunque esté.
        // Con `-PsinMonedero` el .msi de Windows sale sin ella (implementacion.md
        // §4.197), para los sitios que rechazan cualquier aviso de antivirus.
        if (!providers.gradleProperty("sinMonedero").isPresent) include("windows-x86_64/privchat_monero.dll")
        include("linux-x86_64/libprivchat_monero.so")
        include("macos-aarch64/libprivchat_monero.dylib")
        // La traducción de los chats (docs/diseno-traduccion-chats.md): bergamot
        // con su envoltura (traductor-jni). Aparte, y cargada solo la primera
        // vez que se traduce; sin ella, todo lo de traducir sale «No disponible».
        include("windows-x86_64/privchat_traductor.dll")
        include("linux-x86_64/libprivchat_traductor.so")
        include("macos-aarch64/libprivchat_traductor.dylib")
        // Transcribir notas de voz (§9): whisper.cpp con su envoltura (voz-jni).
        // Aparte, y cargada solo la primera vez que se transcribe.
        include("windows-x86_64/privchat_voz.dll")
        include("linux-x86_64/libprivchat_voz.so")
        include("macos-aarch64/libprivchat_voz.dylib")
        // «Escuchar la traducción» (§4.3): la voz del sistema en Windows y
        // macOS, sherpa-onnx con Supertonic-3 en Linux (habla-jni). Aparte, y
        // cargada solo la primera vez que se escucha.
        include("windows-x86_64/privchat_habla.dll")
        include("linux-x86_64/libprivchat_habla.so")
        include("macos-aarch64/libprivchat_habla.dylib")
        // macOS arm64: las dos .dylib se compilan en el Mac y lyrebird
        // se cruza desde Go aqui (docs/diseno-apple.md §6.1).
        include("macos-aarch64/libprivchat_arti.dylib")
        include("macos-aarch64/libprivchat_camara.dylib")
        include("macos-aarch64/libprivchat_codec2.dylib")
        include("macos-aarch64/lyrebird")
        eachFile {
            // windows-x86_64/privchat_arti.dll -> windows-x64/privchat_arti.dll:
            // Compose Desktop nombra los directorios por sistema a su manera.
            val plataforma = when {
                path.startsWith("windows") -> "windows-x64"
                path.startsWith("macos") -> "macos-arm64"
                else -> "linux-x64"
            }
            path = "$plataforma/$name"
        }
        includeEmptyDirs = false
    }
    into(layout.projectDirectory.dir("recursos-nativos"))
}

/**
 * La nativa del driver de SQLite, fuera del jar y dentro del paquete.
 *
 * sqlite-jdbc la extrae a una carpeta temporal al arrancar y la carga desde
 * ahi. En macOS ese fichero queda fuera del `.app` y sin notarizacion que
 * Gatekeeper pueda comprobar: macOS 27 lo bloquea nada mas arrancar, que es
 * lo que Apple vio al revisar la 1.1.1 (30-09-2026, pauta 2.1(a)). Se saca
 * del propio jar de la dependencia, para cada plataforma, a
 * `recursos-nativos/<plataforma>/`; asi la firma (`firmarMac`) y la
 * notarizacion la cubren como al resto, y `Nativo.prepararSqlite` le dice al
 * driver que la cargue de ahi (`org.sqlite.lib.path`).
 */
val extraerSqlite by tasks.registering(Copy::class) {
    val jar = configurations.getByName("jvmRuntimeClasspath").incoming.artifactView { }
        .files.filter { it.name.startsWith("sqlite-jdbc-") && it.name.endsWith(".jar") }
    from(jar.map { zipTree(it) }) {
        include("org/sqlite/native/Windows/x86_64/sqlitejdbc.dll")
        include("org/sqlite/native/Linux/x86_64/libsqlitejdbc.so")
        include("org/sqlite/native/Mac/aarch64/libsqlitejdbc.dylib")
        eachFile {
            val plataforma = when {
                path.contains("/Windows/") -> "windows-x64"
                path.contains("/Mac/") -> "macos-arm64"
                else -> "linux-x64"
            }
            path = "$plataforma/$name"
        }
        includeEmptyDirs = false
    }
    into(layout.projectDirectory.dir("recursos-nativos"))
    mustRunAfter(copiarNativas)
}

// `prepareAppResources` es quien lee `recursos-nativos/`, asi que la copia
// tiene que ir antes; sin esto la primera ejecucion falla porque el directorio
// todavia no existe.
tasks.matching {
    it.name.startsWith("createDistributable") || it.name.startsWith("package") ||
        it.name == "prepareAppResources"
}.configureEach { dependsOn(copiarNativas, extraerSqlite) }

// jpackage copia los recursos de la aplicacion SIN el bit de ejecucion, y
// lyrebird es un ejecutable. Instalado, la aplicacion no puede arreglarlo en
// marcha (en el .deb el fichero es de root; en la AppImage, de solo lectura), y
// sin el bit los puentes obfs4 no arrancan: justo donde mas falta hacen
// (2026-09-16). Se restaura sobre la imagen, que es de donde sale el .deb, y
// en macOS de donde sale el .app que se firma (ahi el fichero vive en
// `Contents/app/resources/`, sin `lib/`; el patron cubre los dos).
tasks.matching { it.name == "createDistributable" }.configureEach {
    doLast {
        val so = System.getProperty("os.name").lowercase()
        if (!so.startsWith("windows")) {
            fileTree(layout.buildDirectory.dir("compose/binaries/main/app")) {
                include("**/app/resources/lyrebird")
            }.forEach { it.setExecutable(true, false) }
        }
        // macOS (1.9.2, §8.47): JavaFX saca sus `.dylib` de los jars de
        // `javafx-graphics` y `javafx-media` a `~/.openjfx/cache` y las carga
        // desde ahi, fuera del `.app` y sin notarizar: lo mismo que le paso a
        // sqlite en el fallo 90, y macOS 27 con sandbox lo bloquea. Su
        // cargador mira PRIMERO junto al jar (comprobado en el Mac el
        // 09-10-2026: con las dylib sueltas en `Contents/app/` no extrae
        // nada), asi que se dejan ahi, donde ya vive `libskiko-*.dylib`, y
        // la firma (rcodesign y `empaquetar-tienda.sh`) las cubre como a las
        // demas. Solo macOS: Windows y Linux no tienen esta validacion.
        if (so.contains("mac")) {
            val carpetas = fileTree(layout.buildDirectory.dir("compose/binaries/main/app")) {
                include("**/Contents/app/javafx-*.jar")
            }.files
            val destinos = carpetas.map { it.parentFile }.toSet()
            for (jar in carpetas) {
                copy {
                    from(zipTree(jar)) { include("*.dylib") }
                    into(jar.parentFile)
                }
            }
            for (d in destinos) {
                val sueltas = d.listFiles { f -> f.name.endsWith(".dylib") && f.name.startsWith("lib") && f.name != "libskiko-macos-arm64.dylib" }?.map { it.name } ?: emptyList()
                println("JavaFX: ${sueltas.size} dylib junto a los jars en ${d.name}/: ${sueltas.sorted()}")
            }
        }
    }
}

// El .deb NO sale de la imagen de createDistributable: jpackage monta la suya
// por dentro, asi que ahi el permiso se restaura sobre el propio paquete,
// desempaquetandolo y volviendolo a montar con dpkg-deb.
tasks.matching { it.name == "packageDeb" }.configureEach {
    doLast {
        fun ejecutar(vararg orden: String) {
            val proceso = ProcessBuilder(*orden).redirectErrorStream(true).start()
            val salida = proceso.inputStream.bufferedReader().readText()
            if (proceso.waitFor() != 0) {
                throw GradleException("Fallo: ${orden.joinToString(" ")}\n$salida")
            }
        }
        val carpeta = layout.buildDirectory.dir("compose/binaries/main/deb").get().asFile
        carpeta.listFiles { f -> f.name.endsWith(".deb") }?.forEach { deb ->
            val tmp = layout.buildDirectory.dir("tmp/deb-lyrebird").get().asFile
            tmp.deleteRecursively()
            ejecutar("dpkg-deb", "-R", deb.absolutePath, tmp.absolutePath)
            val lyrebird = tmp.walkTopDown().firstOrNull {
                it.name == "lyrebird" && it.parentFile.name == "resources"
            } ?: throw GradleException("lyrebird no esta en ${deb.name}")
            lyrebird.setExecutable(true, false)
            // Lo que se carga con dlopen y dpkg-shlibdeps no ve (1.0.4): el
            // sonido de las notas de voz y de JavaFX Media (libasound) y la
            // GTK con la que JavaFX abre la ventana del video. El H.264 de
            // los videos lo descodifica el libavcodec del sistema: se
            // recomienda y no se exige, porque sin el solo faltan los videos.
            val control = File(tmp, "DEBIAN/control")
            val lineas = control.readLines().map { l ->
                if (l.startsWith("Depends:")) "$l, libasound2t64 | libasound2, libgtk-3-0t64 | libgtk-3-0" else l
            }.toMutableList()
            lineas.add(lineas.indexOfFirst { it.startsWith("Depends:") } + 1,
                "Recommends: libavcodec61 | libavcodec60 | libavcodec59 | libavcodec58")
            val salto = 10.toChar().toString()
            control.writeText(lineas.joinToString(salto) + salto)
            ejecutar("dpkg-deb", "--root-owner-group", "-b", tmp.absolutePath, deb.absolutePath)
            tmp.deleteRecursively()
            logger.lifecycle("lyrebird ejecutable dentro de ${deb.name}")
            // El esquema privchat: y el postinst que aguanta un sistema sin
            // menus (L27 y L40 del Live): el guion existia desde la 1.24.0 pero
            // ninguna construccion lo llamaba, y los .deb salian sin el.
            ejecutar("bash", file("deb/registrar-esquema.sh").absolutePath, deb.absolutePath)
            logger.lifecycle("esquema privchat: y postinst tolerante dentro de ${deb.name}")
        }
    }
}

// La tarea `run` la crea el plugin de Compose Desktop mas tarde, asi que se
// engancha por nombre y en cuanto exista, no ahora.
tasks.matching { it.name == "run" }.configureEach { dependsOn(copiarNativas) }

/**
 * El `.msix` de **Microsoft Store**, que `jpackage` no sabe hacer: sus formatos
 * son `app-image`, `exe`, `msi`, `deb` y `rpm`, y ninguno mas. Asi que se
 * construye aparte, con `makeappx.exe` del Windows SDK, **partiendo de la misma
 * imagen** que ya deja `createDistributable`.
 *
 * No hace falta instalar nada: el SDK ya esta en la maquina porque lo exige la
 * cadena MSVC con la que se compilan las nativas de Rust.
 *
 * Todo lo demas --el manifiesto, los logotipos, los tres valores que asigna
 * Partner Center y por que NO se pide `unvirtualizedResources`-- esta en
 * `msix/README.md`.
 */
tasks.register("empaquetarMsix") {
    group = "compose desktop"
    description = "Construye el .msix para Microsoft Store desde la imagen de createDistributable"
    dependsOn("createDistributable")
    doLast {
        if (!System.getProperty("os.name").lowercase().startsWith("windows")) {
            throw GradleException(
                "El .msix solo se puede construir en Windows: makeappx.exe viene del " +
                    "Windows SDK. En Linux se hace el .deb, que es lo que toca alli.",
            )
        }
        val guion = project.file("msix/construir.py")
        val pb = ProcessBuilder("python", guion.absolutePath)
            .directory(project.projectDir)
            .redirectErrorStream(true)
        val proceso = pb.start()
        proceso.inputStream.bufferedReader().forEachLine { logger.lifecycle(it) }
        if (proceso.waitFor() != 0) {
            throw GradleException("Fallo al construir el .msix; mira la salida de arriba.")
        }
    }
}

/**
 * **macOS sin Mac** (docs/diseno-apple.md §6.1, paso A2): firma, notariza,
 * grapa y empaqueta un `PrivChat.app` con `rcodesign` desde Windows o Linux.
 * El `.app` lo deja `createDistributable` en un Mac y se trae aqui
 * tal cual (`-Papp=<ruta>`; por defecto, donde lo dejaria el propio Gradle).
 * Los secretos --certificado Developer ID y clave de API de App Store
 * Connect-- estan en `macos.properties` en la raiz, fuera de toda copia.
 * Con `-PsinNotarizar` solo firma y empaqueta, que es lo que hace la prueba.
 * Todo lo demas esta en `macos/README.md` y en el propio `macos/firmar.py`.
 */
tasks.register("firmarMac") {
    group = "compose desktop"
    description = "Firma, notariza y empaqueta un PrivChat.app con rcodesign (sin Mac)"
    doLast {
        val app = (project.findProperty("app") as String?)
            ?: layout.buildDirectory.dir("compose/binaries/main/app/PrivChat.app").get().asFile.absolutePath
        val orden = mutableListOf(
            "python", project.file("macos/firmar.py").absolutePath,
            "--app", app,
            "--config", rootProject.file("macos.properties").absolutePath,
            "--salida", layout.buildDirectory.dir("compose/binaries/main/macos").get().asFile.absolutePath,
        )
        if (project.hasProperty("sinNotarizar")) orden += "--sin-notarizar"
        // Si Apple tardo mas que la espera del guion: retomar ese envio sin volver a firmar.
        (project.findProperty("esperar") as String?)?.let { orden += listOf("--esperar", it) }
        val proceso = ProcessBuilder(orden).directory(project.projectDir).redirectErrorStream(true).start()
        proceso.inputStream.bufferedReader().forEachLine { logger.lifecycle(it) }
        if (proceso.waitFor() != 0) {
            throw GradleException("Fallo al firmar el .app; mira la salida de arriba.")
        }
    }
}

tasks.withType<Test>().configureEach {
    // runDesktopComposeUiTest (Compose 1.9.3) envuelve la prueba en un runTest
    // exterior que no recibe `testTimeout`: se queda con el plazo por defecto de
    // kotlinx-coroutines-test (60 s) y da por fallida cualquier prueba de
    // pantalla mas larga, aunque pase todos sus pasos. Las de Tor real duran
    // un cuarto de hora; el plazo de verdad lo pone cada prueba.
    systemProperty("kotlinx.coroutines.test.default_timeout", "3h")
}

// En desarrollo, la nativa se carga del arbol; no hace falta empaquetar nada.
tasks.withType<JavaExec>().configureEach {
    val so = System.getProperty("os.name").lowercase()
    val arco = System.getProperty("os.arch").let { if (it == "amd64") "x86_64" else it }
    val plataforma = when {
        so.startsWith("windows") -> "windows-$arco"
        so.startsWith("mac") -> "macos-$arco"
        else -> "linux-$arco"
    }
    systemProperty(
        "privchat.nativo",
        rootProject.layout.projectDirectory.dir("nativo/$plataforma").asFile.absolutePath,
    )
    // Los registros de arti se piden en la linea de Gradle
    // (`-Dprivchat.tor.log=info,tor_chanmgr=debug`) y hay que reenviarlos a la
    // JVM que corre la aplicacion: la propiedad del demonio de Gradle no le
    // llega sola.
    System.getProperty("privchat.tor.log")?.let { systemProperty("privchat.tor.log", it) }
    // Motor de dibujo de Skiko. Por defecto elige OpenGL, que es lo correcto en
    // una maquina con tarjeta; pero en un Linux sin GPU real --una maquina
    // virtual, un WSL, un servidor -- crear el contexto de GL revienta el
    // proceso en libstdc++ antes de pintar nada. Con
    // `-Dskiko.renderApi=SOFTWARE` se dibuja por CPU y arranca igual. No se
    // fija en el codigo a proposito: en un PC normal seria perder rendimiento.
    System.getProperty("skiko.renderApi")?.let { systemProperty("skiko.renderApi", it) }
}

/**
 * Compila **lyrebird** (los transportes conectables obfs4/snowflake/meek/
 * webtunnel) para Windows, Linux y macOS, y lo deja en `nativo/<plataforma>/`.
 *
 * Es la hermana de `:app:buildLyrebird`, con **el mismo commit fijado**, y con
 * dos diferencias que son de plataforma y no de gusto:
 *
 * - **Sin CGO.** En Android hizo falta `CGO_ENABLED=1 GOOS=android` porque el
 *   resolvedor de Go puro lee `/etc/resolv.conf`, que en Android no existe, y
 *   toda resolucion DNS fallaba (fallo 53). En Windows, Linux y macOS ese
 *   fichero existe --o el resolvedor usa la API del sistema--, asi que el
 *   binario estatico resuelve bien y ademas cruza sin cadena de compilacion C.
 *   Por eso el de macOS sale de aqui, de Windows, sin Mac (docs/diseno-apple.md
 *   §6.1): Go cruza a darwin sin SDK de Apple.
 * - **Sin alinear a 16 KB**: eso es un requisito de los Android con paginas
 *   grandes, no de un PC.
 *
 * `-checklinkname=0` si se queda: la dependencia `wlynxg/anet` de snowflake
 * usa `go:linkname` sobre un simbolo interno de `net` que Go 1.24+ bloquea.
 */
val lyrebirdCommitPc = "fc105a0"

tasks.register("buildLyrebirdPc") {
    group = "build"
    description = "Compila lyrebird (Go) para Windows, Linux y macOS en nativo/"
    doLast {
        val trabajo = rootProject.layout.buildDirectory.dir("../app/build/lyrebird-src").get().asFile
        if (!File(trabajo, ".git").exists()) {
            trabajo.mkdirs()
            ejecutar(
                listOf(
                    "git", "clone",
                    "https://gitlab.torproject.org/tpo/anti-censorship/pluggable-transports/lyrebird.git",
                    ".",
                ),
                trabajo,
            )
        }
        ejecutar(listOf("git", "fetch", "--depth", "50", "origin"), trabajo)
        ejecutar(listOf("git", "checkout", lyrebirdCommitPc), trabajo)
        listOf(
            listOf("windows", "amd64", "windows-x86_64", "lyrebird.exe"),
            listOf("linux", "amd64", "linux-x86_64", "lyrebird"),
            listOf("darwin", "arm64", "macos-aarch64", "lyrebird"),
        ).forEach { (goos, goarch, plataforma, nombre) ->
            val salida = rootProject.file("nativo/$plataforma/$nombre")
            salida.parentFile.mkdirs()
            ejecutar(
                listOf(
                    "go", "build", "-trimpath", "-buildvcs=false",
                    "-ldflags=-s -w -checklinkname=0",
                    "-o", salida.absolutePath, "./cmd/lyrebird",
                ),
                trabajo,
                mapOf("CGO_ENABLED" to "0", "GOOS" to goos, "GOARCH" to goarch),
            )
            logger.lifecycle("lyrebird $plataforma: ${salida.length()} bytes")
        }
    }
}

fun ejecutar(orden: List<String>, cwd: File, entorno: Map<String, String> = emptyMap()) {
    val pb = ProcessBuilder(orden).directory(cwd).redirectErrorStream(true)
    pb.environment().putAll(entorno)
    val proceso = pb.start()
    val salida = proceso.inputStream.bufferedReader().readText()
    if (proceso.waitFor() != 0) {
        throw GradleException("Fallo ${orden.joinToString(" ")}:" + System.lineSeparator() + salida)
    }
}
