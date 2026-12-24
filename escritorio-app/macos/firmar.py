r"""Firma, notariza, grapa y empaqueta el `PrivChat.app` **sin Mac**, con rcodesign.

Es el paso A2 de docs/diseno-apple.md (§6.1): el `.app` lo deja
`createDistributable` en un Mac, se trae aqui tal cual, y
todo lo que Apple exige para que Gatekeeper lo abra sin aviso se hace desde
Windows o Linux con `rcodesign`, que es una implementacion abierta y completa
de la firma de Apple. No hace falta Xcode ni `notarytool`.

Lo llama la tarea `:escritorio-app:firmarMac`; tambien se puede lanzar a mano:

    python firmar.py --app <ruta>/PrivChat.app --config <raiz>/macos.properties --salida <dir>

`macos.properties` vive en la raiz del arbol, al lado de `keystore.properties`,
y NO entra en ninguna copia ni en la web (ver README.md de esta carpeta):

    pem=C:/apple/developer-id.pem      # clave privada (y certificado, si van juntos), PEM;
                                                   # varios ficheros separados por ';'
    der=C:/apple/developer-id.cer      # el certificado en DER, si va aparte
    apiKey=C:/apple/clave-asc.json     # lo que deja encode-app-store-connect-api-key

Pasos, en orden, y por que:

0. **Los Mach-O que viajan dentro de los `.jar`.** Apple abre los jar y exige
   que cada `.dylib` de dentro vaya firmada con Developer ID y sello de tiempo
   (primera notarizacion real, 18-09-2026: rechazo por `libsqlitejdbc.dylib`
   de sqlite-jdbc y `libskiko-macos-x64.dylib` de skiko). Se extraen, se
   firman y se reescribe el jar con las mismas entradas y compresion.
1. **Firmar, en dos pasadas.** Primero cada Mach-O anidado por separado —las
   dos `.dylib` nuestras, `lyrebird`, y las decenas de `.dylib` de la JVM— con
   el hardened runtime; despues el `.app` entero con `--for-notarization`, los
   derechos de `entitlements.plist` y sello de tiempo. Dos pasadas porque
   rcodesign 0.29 **no propaga** el flag de runtime a lo anidado al firmar un
   paquete (y en Windows tampoco acepta el ambito por ruta: compara
   `Contents/app/...` con `Contentspp\...`), pero **si conserva** el que ya
   lleve el binario; sin runtime en `lyrebird`, que es un ejecutable, Apple
   rechaza la notarizacion. Y todo se lanza con el directorio de trabajo en
   el padre del `.app` y **rutas relativas sin dos puntos**: rcodesign parte
   `<ambito>:<valor>` por el primer `:`, asi que `C:\...\entitlements.plist`
   se convertia en un ambito «C» que no existe y los derechos no se aplicaban
   (18-09-2026, encontrado por FirmaMacTest).
2. **Notarizar**: se sube a Apple con la clave de API de App Store Connect, se
   espera el veredicto (minutos) y, si es bueno, se **grapa** el ticket al
   `.app` para que Gatekeeper no tenga que preguntar por red al abrirlo.
3. **Comprobar** que no queda ningun Mach-O sin firma: se recorre el `.app` y
   se pide a rcodesign que verifique cada uno.
4. **Empaquetar** en `.zip` **con los bits de ejecucion**. Un zip hecho en
   Windows no lleva permisos Unix, y sin el bit de ejecucion en
   `Contents/MacOS/PrivChat` la aplicacion no arranca; aqui se escriben a
   mano (0755 a todo Mach-O y a `lyrebird`, 0644 al resto), que es lo que
   «Utilidad de compresion» de macOS respeta al descomprimir.

`--sin-notarizar` salta el paso 2 (para probar la cadena con un certificado
autofirmado, como hace `FirmaMacTest`) y firma con el hardened runtime pero sin
`--for-notarization`, que exige un certificado de Apple.
"""

import argparse
import os
import re
import stat
import subprocess
import sys
import zipfile
from pathlib import Path

# La consola de Windows viene en cp1252 y se atraganta con cualquier caracter
# que no este en ella; la salida de rcodesign los trae.
for flujo in (sys.stdout, sys.stderr):
    if hasattr(flujo, "reconfigure"):
        flujo.reconfigure(encoding="utf-8", errors="replace")

# Los cuatro numeros magicos de Mach-O (32/64 bits, ambos ordenes) y el de un
# binario universal (fat).
MAGICOS = {
    b"\xcf\xfa\xed\xfe", b"\xce\xfa\xed\xfe",
    b"\xfe\xed\xfa\xcf", b"\xfe\xed\xfa\xce",
    b"\xca\xfe\xba\xbe",
}


def es_macho(fichero: Path) -> bool:
    try:
        with open(fichero, "rb") as f:
            return f.read(4) in MAGICOS
    except OSError:
        return False


def rcodesign() -> str:
    """El ejecutable: `RCODESIGN` manda; si no, donde lo dejo la descarga del 18-09."""
    de_entorno = os.environ.get("RCODESIGN")
    if de_entorno and Path(de_entorno).is_file():
        return de_entorno
    casa = Path.home()
    for candidato in (
        casa / "rcodesign-0.29.0/apple-codesign-0.29.0-x86_64-pc-windows-msvc/rcodesign.exe",
        casa / "rcodesign-0.29.0/rcodesign",
    ):
        if candidato.is_file():
            return str(candidato)
    return "rcodesign"  # el del PATH, si lo hay


def leer_propiedades(ruta: Path) -> dict:
    props = {}
    if not ruta.is_file():
        return props
    for linea in ruta.read_text(encoding="utf-8").splitlines():
        linea = linea.strip()
        if not linea or linea.startswith("#") or "=" not in linea:
            continue
        clave, valor = linea.split("=", 1)
        props[clave.strip()] = valor.split("#", 1)[0].strip()
    return props


def ejecutar(orden: list, descripcion: str, cwd=None) -> str:
    print(f"-> {descripcion}")
    print("  " + " ".join(orden))
    proceso = subprocess.run(orden, capture_output=True, text=True, encoding="utf-8", errors="replace", cwd=cwd)
    if proceso.stdout.strip():
        print("  " + proceso.stdout.strip().replace("\n", "\n  "))
    if proceso.returncode != 0:
        print(proceso.stderr, file=sys.stderr)
        raise SystemExit(f"Fallo: {descripcion}")
    return proceso.stdout


def argumentos_de_certificado(props: dict) -> list:
    args = []
    for pem in filter(None, (x.strip() for x in props.get("pem", "").split(";"))):
        args += ["--pem-file", pem]
    for der in filter(None, (x.strip() for x in props.get("der", "").split(";"))):
        args += ["--der-file", der]
    if props.get("p12"):
        args += ["--p12-file", props["p12"]]
        if props.get("p12PasswordFile"):
            args += ["--p12-password-file", props["p12PasswordFile"]]
    if not args:
        raise SystemExit("macos.properties no dice con que firmar: hace falta pem=, der= o p12=")
    return args


def version_del_app(app: Path) -> str:
    plist = (app / "Contents/Info.plist").read_text(encoding="utf-8", errors="replace")
    m = re.search(r"<key>CFBundleShortVersionString</key>\s*<string>([^<]+)</string>", plist)
    return m.group(1).strip() if m else "0.0.0"


def ejecutable_principal(app: Path) -> Path:
    plist = (app / "Contents/Info.plist").read_text(encoding="utf-8", errors="replace")
    m = re.search(r"<key>CFBundleExecutable</key>\s*<string>([^<]+)</string>", plist)
    if not m:
        raise SystemExit("Info.plist sin CFBundleExecutable")
    return app / "Contents/MacOS" / m.group(1).strip()


def machos_de(app: Path) -> list:
    return sorted(p for p in app.rglob("*") if p.is_file() and not p.is_symlink() and es_macho(p))


def firmar_dentro_de_jars(rc: str, app: Path, modo: list, certificado: list) -> int:
    """Firma los Mach-O que van dentro de los .jar del paquete. Devuelve cuantos."""
    import tempfile
    firmados = 0
    for jar in sorted(app.rglob("*.jar")):
        with zipfile.ZipFile(jar) as z:
            infos = z.infolist()
            # Solo bibliotecas nativas: un .class de Java empieza por CAFEBABE, igual
            # que un Mach-O universal, y no hay que firmarlo.
            machos = [i for i in infos if not i.is_dir()
                      and i.filename.lower().endswith((".dylib", ".jnilib", ".so"))
                      and z.open(i).read(4) in MAGICOS]
            if not machos:
                continue
            datos = {i.filename: z.read(i) for i in infos}
        with tempfile.TemporaryDirectory() as tmp:
            for i in machos:
                suelto = Path(tmp) / Path(i.filename).name
                suelto.write_bytes(datos[i.filename])
                ejecutar([rc, "sign", *modo, *certificado, suelto.name],
                         f"firmar {jar.relative_to(app).as_posix()}!{i.filename}", cwd=tmp)
                datos[i.filename] = suelto.read_bytes()
                firmados += 1
        nuevo = jar.with_suffix(".jar.firmado")
        with zipfile.ZipFile(nuevo, "w") as z:
            for i in infos:
                z.writestr(i, datos[i.filename], compress_type=i.compress_type)
        nuevo.replace(jar)
    return firmados


def enlaces_a_copias(app: Path) -> int:
    """El tar de Windows 11 crea enlaces simbolicos de verdad con el destino escrito con
    barras invertidas de Windows. rcodesign los sella asi y en el Mac
    son enlaces rotos: "a sealed resource is missing or invalid" y Apple rechaza la
    notarizacion ("The signature of the binary is invalid", 25-10-2026). Son las
    licencias de `runtime/Contents/Home/legal/`: se cambian por una copia del destino."""
    enlaces = [p for p in app.rglob("*") if p.is_symlink()]
    for p in enlaces:
        destino = (p.parent / os.readlink(p).replace("\\", "/")).resolve()
        p.unlink()
        if destino.is_dir():
            import shutil
            shutil.copytree(destino, p)
        else:
            p.write_bytes(destino.read_bytes())
    return len(enlaces)


def firmar(rc: str, app: Path, props: dict, entitlements: Path, para_notarizar: bool) -> None:
    cwd = app.parent
    if os.name == "nt":
        n = enlaces_a_copias(app)
        if n:
            print(f"-> {n} enlaces simbolicos cambiados por copias (tar de Windows)")
    principal = ejecutable_principal(app)
    certificado = argumentos_de_certificado(props)
    modo = ["--for-notarization"] if para_notarizar else ["--code-signature-flags", "runtime"]

    # Pasada 0: lo que va dentro de los jar, que Apple tambien mira.
    n = firmar_dentro_de_jars(rc, app, modo, certificado)
    print(f"-> pasada 0: {n} binarios dentro de .jar firmados")

    # Pasada 1: cada Mach-O anidado, suelto, con hardened runtime.
    anidados = [p for p in machos_de(app) if p != principal]
    print(f"-> pasada 1: {len(anidados)} binarios anidados, uno a uno, con hardened runtime")
    for p in anidados:
        relativa = p.relative_to(cwd).as_posix()
        ejecutar([rc, "sign", *modo, *certificado, relativa], f"firmar {p.relative_to(app).as_posix()}", cwd=cwd)

    # Pasada 2: el .app entero, con los derechos en el ejecutable principal.
    # El plist se copia al lado del .app para poder nombrarlo sin dos puntos.
    copia = cwd / "privchat-entitlements.plist"
    copia.write_bytes(entitlements.read_bytes())
    # La extension de compartir (docs/diseno-diario-notas.md, J33) es un
    # paquete anidado con SUS derechos: el sandbox, sin el que macOS no la
    # carga, y el grupo. rcodesign la firma al firmar el .app; los derechos se
    # le dan por su ruta («ruta:fichero»), y no hereda los de la JVM. La ruta
    # va con el separador de ESTA maquina: rcodesign la compara tal cual, y en
    # Windows con «/» no casa y la extension queda sin derechos y sin hardened
    # runtime (visto el 23-12-2026; FirmaMacTest lo vigila).
    de_la_extension = []
    copia_ext = cwd / "privchat-compartir.plist"
    if (app / EXTENSION).is_dir():
        copia_ext.write_bytes((entitlements.parent / "compartir" / "entitlements.plist").read_bytes())
        ambito = EXTENSION.replace("/", os.sep)
        de_la_extension = ["--code-signature-flags", f"{ambito}:runtime", "--entitlements-xml-file", f"{ambito}:{copia_ext.name}"]
    try:
        ejecutar(
            [rc, "sign", *modo, "--entitlements-xml-file", copia.name, *de_la_extension, *certificado, app.name],
            "pasada 2: firmar el .app entero con los derechos de la JVM"
            + (" y la extension de compartir con los suyos" if de_la_extension else ""),
            cwd=cwd,
        )
    finally:
        copia.unlink(missing_ok=True)
        copia_ext.unlink(missing_ok=True)


def notarizar(rc: str, app: Path, props: dict) -> None:
    clave = props.get("apiKey")
    if not clave or not Path(clave).is_file():
        raise SystemExit("macos.properties no tiene apiKey= (el JSON de encode-app-store-connect-api-key)")
    ejecutar(
        [rc, "notary-submit", "--api-key-file", clave, "--max-wait-seconds", "1800", "--staple", str(app)],
        "notarizar en Apple y grapar el ticket (puede tardar unos minutos)",
    )


def comprobar(rc: str, app: Path) -> int:
    """Cada Mach-O del paquete verifica y lleva hardened runtime. Devuelve cuantos hay."""
    machos = machos_de(app)
    if not machos:
        raise SystemExit(f"No hay ningun Mach-O dentro de {app}: ¿es un .app de verdad?")
    malos = []
    for p in machos:
        r = subprocess.run([rc, "verify", str(p)], capture_output=True, text=True, encoding="utf-8", errors="replace")
        if r.returncode != 0 or "no signature" in (r.stdout + r.stderr).lower():
            malos.append((p, "sin firma"))
            continue
        info = subprocess.run([rc, "print-signature-info", str(p)], capture_output=True, text=True,
                              encoding="utf-8", errors="replace").stdout
        if "RUNTIME" not in info:
            malos.append((p, "sin hardened runtime"))
    if malos:
        for p, motivo in malos:
            print(f"  {motivo.upper()}: {p.relative_to(app).as_posix()}", file=sys.stderr)
        raise SystemExit(f"{len(malos)} de {len(machos)} binarios no valen para notarizar")
    print(f"-> {len(machos)} binarios Mach-O verificados, todos con hardened runtime")
    return len(machos)


def modo_de(fichero: Path, app: Path) -> int:
    relativa = fichero.relative_to(app).as_posix()
    if es_macho(fichero) or relativa.startswith("Contents/MacOS/") or fichero.name == "lyrebird":
        return 0o755
    return 0o644


def empaquetar(app: Path, salida: Path) -> Path:
    salida.mkdir(parents=True, exist_ok=True)
    destino = salida / f"PrivChat-{version_del_app(app)}-macos-arm64.zip"
    if destino.exists():
        destino.unlink()
    raiz = app.parent
    with zipfile.ZipFile(destino, "w", zipfile.ZIP_DEFLATED) as z:
        for actual, dirs, ficheros in os.walk(app):
            dirs.sort()
            ficheros.sort()
            carpeta = Path(actual)
            zi = zipfile.ZipInfo(carpeta.relative_to(raiz).as_posix() + "/")
            zi.create_system = 3
            zi.external_attr = (stat.S_IFDIR | 0o755) << 16 | 0x10
            z.writestr(zi, b"")
            for nombre in ficheros:
                f = carpeta / nombre
                zi = zipfile.ZipInfo(f.relative_to(raiz).as_posix())
                zi.create_system = 3
                zi.compress_type = zipfile.ZIP_DEFLATED
                if f.is_symlink():
                    # Un enlace se guarda como enlace, no como copia del destino.
                    zi.external_attr = (stat.S_IFLNK | 0o777) << 16
                    z.writestr(zi, os.readlink(f))
                else:
                    zi.external_attr = (stat.S_IFREG | modo_de(f, app)) << 16
                    z.writestr(zi, f.read_bytes())
    print(f"-> {destino} ({destino.stat().st_size // 1024 // 1024} MB)")
    return destino


# La extension de compartir, si el paquete la trae (macos/compartir/construir.sh).
EXTENSION = "Contents/PlugIns/PrivChatCompartir.appex"


def principal() -> None:
    p = argparse.ArgumentParser(description=__doc__.split("\n", 1)[0])
    p.add_argument("--app", required=True, help="ruta a PrivChat.app")
    p.add_argument("--config", required=True, help="macos.properties")
    p.add_argument("--salida", required=True, help="directorio donde dejar el .zip")
    p.add_argument("--entitlements", default=str(Path(__file__).with_name("entitlements.plist")))
    p.add_argument("--sin-notarizar", action="store_true", help="solo firmar y empaquetar (pruebas)")
    p.add_argument("--esperar", metavar="ID", help="no firmar: esperar a que Apple acepte ese envio, grapar y empaquetar")
    p.add_argument("--solo-empaquetar", action="store_true", help="no firmar ni notarizar: comprobar y hacer el zip de un .app ya grapado")
    args = p.parse_args()

    app = Path(args.app)
    if not (app / "Contents/Info.plist").is_file() or not (app / "Contents/MacOS").is_dir():
        raise SystemExit(f"{app} no tiene la forma de un .app (Contents/Info.plist y Contents/MacOS)")
    props = leer_propiedades(Path(args.config))
    rc = rcodesign()
    ejecutar([rc, "--version"], "rcodesign")

    # Apple puede tardar mas de media hora con un desarrollador nuevo
    # (18-09-2026: la primera aceptada tardo mas que el plazo). Si el envio se
    # quedo esperando, se retoma con --esperar <id> sin volver a firmar.
    if args.esperar:
        clave = props.get("apiKey") or ""
        ejecutar([rc, "notary-wait", "--api-key-file", clave, "--max-wait-seconds", "1700", args.esperar],
                 f"esperar el veredicto de Apple sobre {args.esperar}")
        ejecutar([rc, "staple", str(app)], "grapar el ticket al .app")
    elif not args.solo_empaquetar:
        firmar(rc, app, props, Path(args.entitlements), para_notarizar=not args.sin_notarizar)
        if not args.sin_notarizar:
            notarizar(rc, app, props)
    comprobar(rc, app)
    empaquetar(app, Path(args.salida))


if __name__ == "__main__":
    principal()
