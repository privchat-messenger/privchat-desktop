#!/bin/bash
# El enlace de invitación en el .deb (docs/diseno-enlace-invitacion.md §3):
# jpackage escribe el .desktop y no sabe de esquemas, así que tras
# `./gradlew :escritorio-app:packageDeb` se abre el paquete, se arregla el
# lanzador y se vuelve a cerrar.
#   bash escritorio-app/deb/registrar-esquema.sh escritorio-app/build/compose/binaries/main/deb/privchat_X.Y.Z_amd64.deb
set -euo pipefail
DEB="$1"
TRABAJO="$(mktemp -d)"
dpkg-deb -R "$DEB" "$TRABAJO/paquete"
DESKTOP="$(find "$TRABAJO/paquete" -name 'privchat-*.desktop' | head -1)"
test -n "$DESKTOP"
# jpackage deja una línea «MimeType=» vacía: se quita (dos claves iguales es
# un error del formato) y se pone la buena; y el Exec necesita %u, que es por
# donde el sistema entrega la URL al lanzador.
sed -i '/^MimeType=[[:space:]]*$/d' "$DESKTOP"
grep -q "x-scheme-handler/privchat" "$DESKTOP" || echo "MimeType=x-scheme-handler/privchat;" >> "$DESKTOP"
grep -q '^Exec=.*%u' "$DESKTOP" || sed -i 's|^Exec=\(.*\)$|Exec=\1 %u|' "$DESKTOP"
# postinst: que el sistema se entere del manejador nuevo (sin esto hay que
# cerrar sesión). Va DENTRO de la rama configure, detrás del xdg-desktop-menu
# de jpackage: el guion acaba en «exit 0» y lo que se añada después no corre.
POSTINST="$TRABAJO/paquete/DEBIAN/postinst"
if [ -f "$POSTINST" ] && grep -q "xdg-desktop-menu install" "$POSTINST"; then
  grep -q "update-desktop-database" "$POSTINST" || sed -i 's|^\(xdg-desktop-menu install .*\)$|\1\nupdate-desktop-database /usr/share/applications 2>/dev/null \|\| true|' "$POSTINST"
  # L40 del Live: en un Debian o Ubuntu minimo, sin /etc/xdg/menus, el
  # xdg-desktop-menu de jpackage sale con 3 y dpkg deja el paquete a medio
  # configurar. Sin menu no hay entrada que poner: se sigue.
  sed -i 's|^\(xdg-desktop-menu install [^|]*\)$|\1 \|\| true|' "$POSTINST"
else
  printf '#!/bin/sh\nupdate-desktop-database /usr/share/applications 2>/dev/null || true\n' > "$POSTINST"
  chmod 755 "$POSTINST"
fi
# Comprobación: un solo MimeType, %u en el Exec y el update dentro del case.
grep -q '^xdg-desktop-menu install .*|| true$' "$POSTINST" || { echo "xdg-desktop-menu sin tolerar el fallo (L40)"; exit 1; }
[ "$(grep -c '^MimeType=' "$DESKTOP")" = 1 ] || { echo "MimeType repetido"; cat "$DESKTOP"; exit 1; }
grep -q '^Exec=.*%u' "$DESKTOP" || { echo "falta %u en Exec"; cat "$DESKTOP"; exit 1; }
awk '/^exit 0/{salido=1} /update-desktop-database/{if(salido){print "update-desktop-database fuera del case"; exit 1}}' "$POSTINST"
dpkg-deb --root-owner-group -b "$TRABAJO/paquete" "$DEB" > /dev/null
rm -rf "$TRABAJO"
echo "esquema privchat: registrado en $DEB"
