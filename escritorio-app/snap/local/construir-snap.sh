#!/bin/sh
# Construye el .snap de PrivChat para Linux desde la imagen de jpackage.
#
# Se ejecuta en el espejo de WSL (o en cualquier Ubuntu) y necesita snapcraft:
#   sudo snap install snapcraft --classic
#
#   bash escritorio-app/snap/construir-snap.sh
#
# `--destructive-mode` construye en la propia maquina: en WSL no hay LXD ni
# multipass, que es lo que snapcraft usaria por su cuenta.
set -e
cd "$(dirname "$0")/../.."
IMAGEN=build/compose/binaries/main/app/PrivChat
if [ ! -x "$IMAGEN/bin/PrivChat" ]; then
  echo "falta la imagen: ./gradlew :escritorio-app:createDistributable"
  exit 1
fi
# El icono y la entrada de menu. Se comprueban aqui porque la tienda no lo
# rechaza al subir, sino DESPUES de procesar el paquete («nonexistent icon
# path»), gastando una revision. Pasa cuando se construye en un espejo —WSL—
# al que no se copio `snap/gui/`.
if [ ! -f snap/gui/privchat.png ] || [ ! -f snap/gui/privchat.desktop ]; then
  echo "falta snap/gui/: copia privchat.png y privchat.desktop del arbol"
  exit 1
fi
# snapcraft se ejecuta desde la carpeta que CONTIENE snap/snapcraft.yaml.
snapcraft --destructive-mode --output build/privchat.snap
ls -la build/privchat.snap
echo
echo "Para subirlo (una sola vez hay que registrar el nombre):"
echo "  snapcraft login"
echo "  snapcraft register privchat"
echo "  snapcraft upload --release=stable build/privchat.snap"

# Las capturas de la ficha se hacen en un Linux CON ESCRITORIO (la Kali de
# pruebas), no aqui: en WSL no hay pantalla y el dibujo sin ventana se cuelga.
#   PrivChat --datos <carpeta aparte> --demo en [--pantalla chat|identidad|ajustes]
# y luego `import -window <id>`. Ojo: la ventana tarda en abrir el dialogo, asi
# que hay que esperar y comprobar que cada captura ensena lo que dice su nombre.
