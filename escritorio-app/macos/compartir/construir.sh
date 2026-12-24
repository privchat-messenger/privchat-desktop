#!/bin/sh
# Construye la extensión de compartir de macOS y la mete en un PrivChat.app (docs/diseno-diario-notas.md, J33). En el
# Mac, después de `createDistributable` y ANTES de firmar (empaquetar-tienda.sh, o el .tgz que firma firmar.py):
#
#   sh construir.sh [ruta/PrivChat.app]
#
# No firma: deja el .appex en Contents/PlugIns y la firma la pone quien firme el paquete, con compartir/entitlements.plist.
set -e
cd "$(dirname "$0")"
RAIZ=$(cd ../../.. && pwd)
APP=${1:-$RAIZ/escritorio-app/build/compose/binaries/main/app/PrivChat.app}
[ -d "$APP/Contents" ] || { echo "no hay PrivChat.app en $APP"; exit 1; }
CRIPTO=$RAIZ/cripto/target/release/libprivchat_cripto.a
[ -f "$CRIPTO" ] || (cd "$RAIZ/cripto" && cargo build --release)
IOS=$RAIZ/iosApp/Compartir
EXT="$APP/Contents/PlugIns/PrivChatCompartir.appex"
rm -rf "$EXT"; mkdir -p "$EXT/Contents/MacOS"
xcrun swiftc -O -module-name PrivChatCompartir -target arm64-apple-macos12.0 -application-extension \
  -import-objc-header "$RAIZ/cripto/privchat_cripto.h" \
  CompartirMac.swift "$IOS/Sellado.swift" "$IOS/Recogida.swift" "$IOS/Textos.swift" \
  "$CRIPTO" -lc++ -liconv -lresolv -framework Security -framework CoreFoundation -Xlinker -dead_strip \
  -Xlinker -e -Xlinker _NSExtensionMain -Xlinker -rpath -Xlinker @executable_path/../../../../Frameworks \
  -o "$EXT/Contents/MacOS/PrivChatCompartir"
cp Info.plist "$EXT/Contents/Info.plist"
V=$(/usr/libexec/PlistBuddy -c "Print CFBundleShortVersionString" "$APP/Contents/Info.plist")
B=$(/usr/libexec/PlistBuddy -c "Print CFBundleVersion" "$APP/Contents/Info.plist")
/usr/libexec/PlistBuddy -c "Set CFBundleShortVersionString $V" -c "Set CFBundleVersion $B" "$EXT/Contents/Info.plist"
plutil -lint "$EXT/Contents/Info.plist" >/dev/null
echo "extensión de compartir: $(du -sh "$EXT" | cut -f1) en $EXT ($V, $B)"
