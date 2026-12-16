import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.time.Duration

/**
 * `:escritorio` — el motor de PrivChat en un PC, **sin una sola clase de
 * interfaz** (docs/diseno-multiplataforma.md, fase 1).
 *
 * Es al escritorio lo que `:demonio` es al bot: lo que hay que poner donde
 * Android ponia el Keystore, el servicio en primer plano y `Context`. Monta
 * exactamente el mismo `:nucleo` con **los mismos parametros que el bot**, que
 * es la garantia de que un PC no habla distinto de un telefono.
 *
 * **Multiplataforma desde B2 (docs/diseno-apple.md)**: el motor —almacen,
 * servicios, frase, preferencias, puentes— vive en `commonMain` y lo consume
 * igual la ventana de PC (`jvmMain`: rutas, nativas, camara, QR, dibujo) y la
 * app de iPhone (`iosMain`: SQLCipher por Rust, proteccion de ficheros de
 * iOS, sin transportes conectables).
 *
 * **Aqui no entra Compose a proposito.** La interfaz vive en `:escritorio-app`.
 * Asi el motor se compila y se prueba en cualquier maquina --incluida una
 * Linux sin las bibliotecas de dibujo en la cache-- y un fallo de la ventana
 * nunca puede romper una prueba del almacen.
 */
plugins {
    alias(libs.plugins.kotlin.multiplatform)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }
    // Solo compilan en un Mac con Xcode; en Windows y Linux el plugin los
    // desactiva con un aviso, como en :nucleo.
    iosArm64()
    iosSimulatorArm64 {
        testRuns.configureEach { deviceId = "iPhone 17 Pro" }
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":nucleo"))
            implementation(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        jvmMain.dependencies {
            implementation(libs.bouncycastle)
            implementation(libs.org.json)
            implementation(libs.sqlite.jdbc.cifrado)
            implementation(libs.zxing.core)
        }
        jvmTest.dependencies {
            implementation(libs.junit)
        }
    }
}

// Las pruebas que tocan la biblioteca nativa la buscan donde vive: `nativo/`
// en la raiz, compartida con el bot.
tasks.withType<Test>().configureEach {
    val so = System.getProperty("os.name").lowercase()
    val arco = System.getProperty("os.arch").let { if (it == "amd64") "x86_64" else it }
    val plataforma = if (so.startsWith("windows")) "windows-$arco" else "linux-$arco"
    systemProperty(
        "java.library.path",
        rootProject.layout.projectDirectory.dir("nativo/$plataforma").asFile.absolutePath,
    )
    // La prueba de Tor de verdad sale a la red y tarda minutos: no corre sola.
    // Se pide con -Dprivchat.tor=1, igual que el resto de la casa pide cosas.
    // La copia periodica entre plataformas (CopiaEntrePlataformasTest): el fichero sale del emulador.
    for (k in listOf("privchat.copia.android", "privchat.copia.frase", "privchat.copia.pin")) System.getProperty(k)?.let { systemProperty(k, it) }
    // La descarga de un idioma por Tor real, con muerte a la mitad (ModelosTorRealTest).
    for (k in listOf("privchat.modelos", "privchat.modelos.dir", "privchat.modelos.morir", "privchat.modelos.idioma", "privchat.modelos.minutos", "privchat.modelos.reanuda")) System.getProperty(k)?.let { systemProperty(k, it) }
    (System.getProperty("privchat.tor"))?.let { systemProperty("privchat.tor", it) }
    (System.getProperty("privchat.tor.log"))?.let { systemProperty("privchat.tor.log", it) }
    (System.getProperty("privchat.tor.minutos"))?.let { systemProperty("privchat.tor.minutos", it) }
    (System.getProperty("privchat.tor.blobs"))?.let { systemProperty("privchat.tor.blobs", it) }
    // Lo mismo para la prueba con un telefono de verdad (InteropRealTest).
    (System.getProperty("privchat.interop"))?.let { systemProperty("privchat.interop", it) }
    (System.getProperty("privchat.interop.minutos"))?.let { systemProperty("privchat.interop.minutos", it) }
    (System.getProperty("privchat.interop.dir"))?.let { systemProperty("privchat.interop.dir", it) }
    (System.getProperty("privchat.interop.frase"))?.let { systemProperty("privchat.interop.frase", it) }
    // Las notas de voz que manda VozAlTelefonoTorRealTest (docs/diseno-traduccion-chats.md, F2).
    (System.getProperty("privchat.interop.notas"))?.let { systemProperty("privchat.interop.notas", it) }
    // Y la llamada real por Tor (LlamadaRealTest, docs/diseno-videollamadas.md §15).
    for (k in listOf("privchat.llamada.real", "privchat.llamada.segundos", "privchat.llamada.video")) System.getProperty(k)?.let { systemProperty(k, it) }
    // La medicion de grupos por Tor real (MedicionGruposTorTest, docs/diseno-grupos-200.md §11):
    // N arti en una JVM piden heap; PRIVCHAT_MEDICION_XMX lo fija (p. ej. 4g).
    System.getenv("PRIVCHAT_MEDICION_XMX")?.let { maxHeapSize = it }
    // Historias por Tor real, telefono -> escritorio (HistoriasRealTest, fase 2 de diseno-reels.md).
    (System.getProperty("privchat.historias"))?.let { systemProperty("privchat.historias", it) }
    (System.getProperty("privchat.historias.minutos"))?.let { systemProperty("privchat.historias.minutos", it) }
    (System.getProperty("privchat.historias.dir"))?.let { systemProperty("privchat.historias.dir", it) }
    // Y para la de dos escritorios de sistemas distintos (TrianguloRealTest).
    (System.getProperty("privchat.triangulo"))?.let { systemProperty("privchat.triangulo", it) }
    (System.getProperty("privchat.triangulo.yo"))?.let { systemProperty("privchat.triangulo.yo", it) }
    (System.getProperty("privchat.triangulo.otro"))?.let { systemProperty("privchat.triangulo.otro", it) }
    (System.getProperty("privchat.triangulo.buzon"))?.let { systemProperty("privchat.triangulo.buzon", it) }
    (System.getProperty("privchat.triangulo.dir"))?.let { systemProperty("privchat.triangulo.dir", it) }
    (System.getProperty("privchat.triangulo.frase"))?.let { systemProperty("privchat.triangulo.frase", it) }
    (System.getProperty("privchat.triangulo.minutos"))?.let { systemProperty("privchat.triangulo.minutos", it) }
    (System.getProperty("privchat.captura.papel"))?.let { systemProperty("privchat.captura.papel", it) }
    // Y para sembrar la conversacion montada de las capturas de la tienda
    // (SembradorCapturasTest), que se lanza dos veces, una por papel.
    (System.getProperty("privchat.captura"))?.let { systemProperty("privchat.captura", it) }
    (System.getProperty("privchat.captura.buzon"))?.let { systemProperty("privchat.captura.buzon", it) }
    (System.getProperty("privchat.captura.minutos"))?.let { systemProperty("privchat.captura.minutos", it) }
    // Y para leer un QR de una captura de pantalla (LeerQrDeFicheroTest).
    (System.getProperty("privchat.qr.png"))?.let { systemProperty("privchat.qr.png", it) }
    (System.getProperty("privchat.qr.salida"))?.let { systemProperty("privchat.qr.salida", it) }
    (System.getProperty("privchat.qr.recorte"))?.let { systemProperty("privchat.qr.recorte", it) }
    // Con Tor de verdad interesa ver lo que dice, y es una prueba que se pide
    // a mano: aqui si se enseña la salida.
    if (System.getProperty("privchat.tor") != null ||
        System.getProperty("privchat.interop") != null ||
        System.getProperty("privchat.triangulo") != null ||
        System.getProperty("privchat.qr.png") != null
    ) {
        testLogging { showStandardStreams = true }
        outputs.upToDateWhen { false }
        timeout.set(Duration.ofMinutes(40))
    }
}

/**
 * Escribe el classpath de las pruebas a un fichero, para poder lanzarlas con
 * `java` a pelo.
 *
 * Hace falta porque Gradle no puede lanzar dos veces la misma tarea a la vez
 * --cerrojo del build-- y el sembrador de las capturas necesita dos mitades
 * simultaneas, como [TrianguloRealTest].
 *
 * **Ojo con una conclusion que NO se sostiene.** El 2026-09-15 monte las dos
 * mitades en un mismo proceso, fallo, y lo apunte aqui como «dos motores de
 * arti no conviven». Era falso: al repetirlo con dos procesos fallaron **las
 * dos**, y la causa resulto ser que Avast estaba bloqueando Tor en la maquina
 * (las tres autoridades de directorio, rechazadas a nivel TCP). Si un dia hace
 * falta, lo de un solo proceso esta **sin comprobar**, no descartado.
 */
tasks.register("imprimirClasspathPruebas") {
    group = "verification"
    description = "Deja el classpath de :escritorio:test en build/classpath-pruebas.txt"
    val destino = layout.buildDirectory.file("classpath-pruebas.txt")
    val pruebas = kotlin.jvm().compilations.getByName("test")
    val cp = files(pruebas.output.allOutputs, pruebas.runtimeDependencyFiles)
    outputs.file(destino)
    doLast {
        val f = destino.get().asFile
        f.parentFile.mkdirs()
        f.writeText(cp.joinToString(File.pathSeparator) { it.absolutePath })
        logger.lifecycle("classpath de pruebas -> ${f.absolutePath} (${cp.files.size} entradas)")
    }
}
