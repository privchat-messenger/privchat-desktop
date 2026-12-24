# -*- coding: utf-8 -*-
"""
Construye el `.msix` de PrivChat escritorio a partir de la imagen que ya deja
`createDistributable`, sin pasar por la captura del `.msi`.

Por que no por captura: la MSIX Packaging Tool instala el `.msi` vigilando lo
que cambia y empaqueta el resultado, asi que arrastra lo que hiciera la maquina
en esa ventana y depende de quien la ejecute. Esto es determinista, cabe en una
tarea de Gradle y produce el mismo paquete en cualquier sitio.

No copia los 181 MB: `makeappx` admite un **fichero de mapeo** con pares
origen -> destino dentro del paquete, asi que se empaqueta leyendo del arbol.

Uso:
    python construir.py [--salida <ruta.msix>]
"""
import io
import os
import subprocess
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
MODULO = os.path.dirname(AQUI)
IMAGEN = os.path.join(MODULO, "build", "compose", "binaries", "main", "app", "PrivChat")
TRABAJO = os.path.join(MODULO, "build", "msix")
KITS = r"C:\Program Files (x86)\Windows Kits\10\bin"


MONEDERO_FUERA = {"privchat_monero.dll"}


def makeappx():
    """El makeappx.exe mas nuevo que haya instalado. Medido: las tres ramas
    (18362, 19041, 22000) empaquetan este manifiesto igual."""
    if not os.path.isdir(KITS):
        raise SystemExit("No hay Windows SDK en " + KITS)
    ramas = sorted(
        d for d in os.listdir(KITS)
        if d.startswith("10.") and os.path.isfile(os.path.join(KITS, d, "x64", "makeappx.exe"))
    )
    if not ramas:
        raise SystemExit("No encuentro makeappx.exe x64 bajo " + KITS)
    return os.path.join(KITS, ramas[-1], "x64", "makeappx.exe")


def propiedades():
    valores = {}
    with io.open(os.path.join(AQUI, "identidad.properties"), encoding="utf-8") as f:
        for linea in f:
            linea = linea.strip()
            if linea and not linea.startswith("#") and "=" in linea:
                clave, valor = linea.split("=", 1)
                valores[clave.strip()] = valor.strip()
    return valores


def version_del_gradle():
    """La misma `packageVersion` de build.gradle.kts, con el cuarto numero a 0.

    La Store exige cuatro numeros y que el ultimo sea 0; se deriva de Gradle a
    proposito para que el manifiesto y el `.msi` no puedan divergir."""
    ruta = os.path.join(MODULO, "build.gradle.kts")
    with io.open(ruta, encoding="utf-8") as f:
        for linea in f:
            if "packageVersion" in linea and "=" in linea:
                bruto = linea.split("=", 1)[1].strip().strip('"')
                partes = bruto.split(".")
                while len(partes) < 3:
                    partes.append("0")
                return ".".join(partes[:3]) + ".0"
    raise SystemExit("No encuentro packageVersion en " + ruta)


def cfg_sin_relanzar(origen):
    """El PrivChat.cfg del paquete, con `win.norestart=true`.

    El lanzador de jpackage se relanza a si mismo como proceso hijo (para
    meter la carpeta `app` en el PATH) y la JVM vive en el hijo. Windows
    entrega la activacion de «Compartir» al proceso que lanzo, el padre, asi
    que el hijo no la ve nunca y se abre la app normal en vez de la hoja
    «Guardar en Mis notas» (medido el 24-12-2026, docs/diseno-diario-notas.md
    J45). Sin relanzar, la JVM es el proceso activado. El PATH no hace falta:
    ninguna nativa del paquete depende de otra de la carpeta `app` (dumpbin
    /dependents, misma fecha). Solo en el .msix: el .msi no sale en la hoja.
    """
    texto = io.open(origen, encoding="utf-8", newline="").read()
    marca = "[Application]"
    if "win.norestart" not in texto:
        if marca not in texto:
            raise SystemExit("PrivChat.cfg no tiene la seccion [Application]: " + origen)
        salto = "\r\n" if "\r\n" in texto else "\n"
        texto = texto.replace(marca + salto, marca + salto + "win.norestart=true" + salto, 1)
    destino = os.path.join(TRABAJO, "PrivChat.cfg")
    io.open(destino, "w", encoding="utf-8", newline="").write(texto)
    return destino


def main():
    salida = None
    if "--salida" in sys.argv:
        salida = sys.argv[sys.argv.index("--salida") + 1]

    if not os.path.isdir(IMAGEN):
        raise SystemExit(
            "No existe la imagen de la aplicacion:\n  " + IMAGEN +
            "\nConstruyela antes con:  gradlew :escritorio-app:createDistributable"
        )

    props = propiedades()
    version = version_del_gradle()
    os.makedirs(TRABAJO, exist_ok=True)
    if salida is None:
        salida = os.path.join(TRABAJO, "PrivChat-%s-x64.msix" % version)

    # 1. El manifiesto, con los valores puestos.
    plantilla = io.open(os.path.join(AQUI, "AppxManifest.xml"), encoding="utf-8").read()
    manifiesto = (plantilla
                  .replace("@IDENTIDAD_NOMBRE@", props["identidad.nombre"])
                  .replace("@IDENTIDAD_PUBLISHER@", props["identidad.publisher"])
                  .replace("@PUBLISHER_VISIBLE@", props["publisher.visible"])
                  .replace("@VERSION@", version))
    destino_manifiesto = os.path.join(TRABAJO, "AppxManifest.xml")
    io.open(destino_manifiesto, "w", encoding="utf-8").write(manifiesto)

    # 2. El mapeo: la imagen entera mas los logotipos mas el manifiesto.
    lineas = ["[Files]", '"%s" "AppxManifest.xml"' % destino_manifiesto]
    cuantos = 0
    for raiz, _, ficheros in os.walk(IMAGEN):
        for nombre in ficheros:
            # El monedero de Monero NO va en la copia de la Store mientras la
            # ficha siga en la cuenta individual (22-11-2026, decision del
            # usuario; como en las tiendas de Apple, D9). Sin la biblioteca,
            # motorMonero() da null y Ajustes no lo ensena; ademas lo oculta
            # el canal MICROSOFT_STORE. El msi de la web lo sigue llevando.
            if nombre.lower() in MONEDERO_FUERA:
                continue
            origen = os.path.join(raiz, nombre)
            dentro = os.path.relpath(origen, IMAGEN)
            if dentro.lower() == os.path.join("app", "privchat.cfg"):
                origen = cfg_sin_relanzar(origen)
            lineas.append('"%s" "%s"' % (origen, dentro))
            cuantos += 1
    activos = os.path.join(AQUI, "Assets")
    for nombre in sorted(os.listdir(activos)):
        lineas.append('"%s" "Assets\\%s"' % (os.path.join(activos, nombre), nombre))
    mapa = os.path.join(TRABAJO, "mapa.txt")
    io.open(mapa, "w", encoding="utf-8").write("\n".join(lineas) + "\n")

    # 3. Empaquetar.
    orden = [makeappx(), "pack", "/o", "/f", mapa, "/p", salida]
    print("  %d ficheros de la imagen + %d logotipos" % (cuantos, len(os.listdir(activos))))
    print("  version del paquete: " + version)
    proceso = subprocess.run(orden, capture_output=True, text=True)
    if proceso.returncode != 0:
        print(proceso.stdout)
        print(proceso.stderr)
        raise SystemExit("makeappx fallo con codigo %d" % proceso.returncode)

    tam = os.path.getsize(salida)
    print("  %s  (%.1f MB)" % (salida, tam / 1024.0 / 1024.0))

    if "PENDIENTE" in props["identidad.nombre"] or "PENDIENTE" in props["identidad.publisher"]:
        print("")
        print("  AVISO: la identidad todavia dice PENDIENTE.")
        print("  Este paquete sirve para instalarlo y probarlo, pero Partner Center")
        print("  lo rechazara. Rellena msix/identidad.properties con los tres valores")
        print("  de Product management > Product identity y vuelve a construirlo.")


if __name__ == "__main__":
    main()
