#!/bin/bash
# Monta la AppImage del escritorio a partir de la imagen de jpackage.
#
#   ./gradlew :escritorio-app:createDistributable      (en Linux)
#   bash escritorio-app/appimage/construir.sh
#
# Necesita mksquashfs y el runtime tipo 2 oficial de AppImage
# (github.com/AppImage/type2-runtime, release «continuous», runtime-x86_64) en
# $RUNTIME, que por defecto es ~/bin/runtime-x86_64. El 16-09-2026 se usó el de
# SHA-256 1cc49bcf1e2ccd593c379adb17c9f85a36d619088296504de95b1d06215aebbf.
#
# Deja privchat-escritorio-<version>-x86_64.AppImage en $SALIDA_DIR (por
# defecto escritorio-app/build/appimage/) y comprueba que se extrae entera y que
# lyrebird va ejecutable: dentro de la AppImage el sistema de ficheros es de
# solo lectura y la aplicación no podría arreglarlo en marcha.
set -e
RAIZ="$(cd "$(dirname "$0")/../.." && pwd)"
BASE="$RAIZ/escritorio-app"
VERSION="${VERSION:-$(grep -oP 'packageVersion = "\K[^"]+' "$BASE/build.gradle.kts")}"
RUNTIME="${RUNTIME:-$HOME/bin/runtime-x86_64}"
SALIDA_DIR="${SALIDA_DIR:-$BASE/build/appimage}"
APP="$BASE/build/compose/binaries/main/app/PrivChat"
TRABAJO="$(mktemp -d)"
DIR="$TRABAJO/PrivChat.AppDir"
SALIDA="$SALIDA_DIR/privchat-escritorio-$VERSION-x86_64.AppImage"

test -x "$APP/bin/PrivChat" || { echo "Falta la imagen: ejecuta createDistributable"; exit 1; }
test -f "$RUNTIME" || { echo "Falta el runtime de AppImage en $RUNTIME"; exit 1; }

mkdir -p "$DIR" "$SALIDA_DIR"
cp -a "$APP" "$DIR/PrivChat"
chmod 755 "$DIR/PrivChat/lib/app/resources/lyrebird"
cp "$BASE/iconos/privchat.png" "$DIR/privchat.png"
ln -s privchat.png "$DIR/.DirIcon"

cat > "$DIR/privchat.desktop" <<'DESK'
[Desktop Entry]
Type=Application
Name=PrivChat
Comment=Mensajería cifrada por Tor, sin servidor y sin cuentas
Exec=PrivChat %u
Icon=privchat
Categories=Network;InstantMessaging;
MimeType=x-scheme-handler/privchat;
Terminal=false
DESK

cat > "$DIR/AppRun" <<'RUN'
#!/bin/sh
# Lanza el ejecutable de jpackage que va dentro de la imagen.
AQUI="$(dirname "$(readlink -f "$0")")"
exec "$AQUI/PrivChat/bin/PrivChat" "$@"
RUN
chmod +x "$DIR/AppRun"

COMP=gzip
if mksquashfs -help 2>&1 | grep -qw zstd; then COMP=zstd; fi
mksquashfs "$DIR" "$TRABAJO/imagen.squashfs" -root-owned -noappend -comp $COMP -quiet
cat "$RUNTIME" "$TRABAJO/imagen.squashfs" > "$SALIDA"
chmod +x "$SALIDA"

# Comprobación: se extrae y dentro está lo que tiene que estar.
( cd "$TRABAJO" && "$SALIDA" --appimage-extract > /dev/null )
test -x "$TRABAJO/squashfs-root/AppRun"
test -x "$TRABAJO/squashfs-root/PrivChat/bin/PrivChat"
test -f "$TRABAJO/squashfs-root/privchat.desktop"
test -x "$TRABAJO/squashfs-root/PrivChat/lib/app/resources/lyrebird" || { echo "LYREBIRD NO EJECUTABLE"; exit 1; }
rm -rf "$TRABAJO"
echo "$SALIDA ($COMP)"
