#!/bin/sh
# Paso 2 del plan de la Mac App Store (docs/diseno-mac-app-store.md): firma la
# imagen de `createDistributable` con los derechos de la TIENDA y el perfil de
# aprovisionamiento, y monta el `.pkg` firmado con el certificado de
# instalador. Todo en el Mac: el `.pkg` y el perfil piden herramientas de Apple.
#
#   sh empaquetar-tienda.sh              # deja ~/PrivChat-<version>-mac-app-store.pkg
set -e
cd "$(dirname "$0")"
DERECHOS=$PWD/entitlements-tienda.plist
HEREDAR=$PWD/heredar.plist
PERFIL=${PERFIL:-$HOME/apple/privchat-mac.provisionprofile}
APP_ORIGEN=$HOME/PrivChat/escritorio-app/build/compose/binaries/main/app/PrivChat.app
APP_ID="Apple Distribution: Your Name (YOURTEAMID)"
PKG_ID="3rd Party Mac Developer Installer: Your Name (YOURTEAMID)"
K=$HOME/Library/Keychains/privchat-build.keychain-db
[ -f "$K" ] && security unlock-keychain -p "$KEYCHAIN_PASSWORD" "$K" && security default-keychain -d user -s "$K"
[ -f "$PERFIL" ] || { echo "falta el perfil en $PERFIL"; exit 1; }

D=/tmp/tienda-pkg; rm -rf $D; mkdir -p $D; cp -R "$APP_ORIGEN" $D/
cd $D
VERSION=$(/usr/libexec/PlistBuddy -c "Print CFBundleShortVersionString" PrivChat.app/Contents/Info.plist)
# El perfil viaja DENTRO del paquete: sin el, la tienda rechaza la subida.
cp "$PERFIL" PrivChat.app/Contents/embedded.provisionprofile

# 1. Los Mach-O de dentro de los .jar (Apple los abre y los mira).
for JAR in $(find PrivChat.app -name "*.jar"); do
  LIBS=$(unzip -Z1 "$JAR" 2>/dev/null | grep -E "\.(dylib|jnilib)$" || true)
  [ -z "$LIBS" ] && continue
  T=$(mktemp -d); (cd $T && unzip -q -o "$D/$JAR" $LIBS)
  for L in $LIBS; do codesign --force --options runtime --timestamp -s "$APP_ID" "$T/$L" >/dev/null; done
  (cd $T && zip -q "$D/$JAR" $LIBS); rm -rf $T
done
echo "jar firmados por dentro"

# 2. lyrebird hereda el sandbox del padre; el resto de nativas, firma normal.
find PrivChat.app -type f \( -name "*.dylib" -o -name "*.so" -o -perm +111 \) ! -path "*/Contents/MacOS/PrivChat" ! -path "*/Contents/PlugIns/*" -print0 |
  while IFS= read -r -d '' F; do
    TIPO=$(file "$F")
    echo "$TIPO" | grep -q "Mach-O" || continue
    # Todo EJECUTABLE de dentro del paquete (lyrebird, y el `jspawnhelper` de
    # la JVM, que la validacion de Apple nombra por su nombre) tiene que llevar
    # el sandbox heredado; las bibliotecas no llevan derechos.
    if echo "$TIPO" | grep -q "executable"; then
      codesign --force --options runtime --timestamp --entitlements "$HEREDAR" -s "$APP_ID" "$F" >/dev/null
    else
      codesign --force --options runtime --timestamp -s "$APP_ID" "$F" >/dev/null
    fi
  done
echo "nativas firmadas (los ejecutables, con herencia del sandbox)"

# 2b. La extension de compartir (docs/diseno-diario-notas.md, J33), si el paquete
#     la trae (compartir/construir.sh): es un paquete anidado con SUS derechos
#     (sandbox y grupo), no los heredados. PERFIL_COMPARTIR es su perfil de la
#     tienda (identificador es.secureaudit.privchat.compartir): con el lleva
#     identificador y vale para TestFlight; sin el se firma igual y se avisa.
EXT=PrivChat.app/Contents/PlugIns/PrivChatCompartir.appex
if [ -d "$EXT" ]; then
  PERFIL_COMPARTIR=${PERFIL_COMPARTIR:-$HOME/apple/privchat-mac-compartir.provisionprofile}
  DER_EXT=$D/compartir.plist
  cp "$(dirname "$DERECHOS")/compartir/entitlements.plist" "$DER_EXT"
  if [ -f "$PERFIL_COMPARTIR" ]; then
    cp "$PERFIL_COMPARTIR" "$EXT/Contents/embedded.provisionprofile"
    /usr/libexec/PlistBuddy -c "Add :com.apple.application-identifier string YOURTEAMID.es.secureaudit.privchat.compartir" \
      -c "Add :com.apple.developer.team-identifier string YOURTEAMID" "$DER_EXT"
  else
    echo "AVISO: sin perfil de la extension en $PERFIL_COMPARTIR; va firmada sin identificador"
  fi
  codesign --force --options runtime --timestamp --entitlements "$DER_EXT" -s "$APP_ID" "$EXT"
  echo "extension de compartir firmada"
fi

# 3. El paquete entero con los derechos de la tienda.
codesign --force --options runtime --timestamp --entitlements "$DERECHOS" -s "$APP_ID" PrivChat.app
codesign --verify --deep --strict PrivChat.app
echo "firma del .app: OK"

# 4. El instalador que sube a la tienda.
PKG=$HOME/PrivChat-$VERSION-mac-app-store.pkg
rm -f "$PKG"
productbuild --component PrivChat.app /Applications --sign "$PKG_ID" "$PKG"
pkgutil --check-signature "$PKG" | head -3
ls -la "$PKG"
