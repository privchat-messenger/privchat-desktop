# -*- coding: utf-8 -*-
"""
Los logotipos que exige un paquete MSIX, sacados del **mismo** icono que usan
el telefono, el `.msi` y el `.deb`.

No se dibuja nada nuevo a proposito: un icono distinto en cada sitio serian dos
productos. `iconos/privchat.png` ya trae la geometria exacta de
`ic_launcher_foreground.xml` sobre el degradado de `ic_launcher_background.xml`
(InkElevated -> Ink), asi que los cuadrados son un reescalado y ya esta.

El unico que no puede ser un reescalado es el **ancho** (310x150): estirar un
cuadrado deformaria la burbuja, asi que ahi se pinta el degradado a la medida y
se centra encima el icono a la altura que cabe.

Uso:  python generar-activos.py
Deja los PNG en `msix/Assets/`, que es lo que nombra el AppxManifest.xml.
"""
import os
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
ORIGEN = os.path.join(AQUI, "..", "iconos", "privchat.png")
DESTINO = os.path.join(AQUI, "Assets")

# Los mismos de ui/theme/Color.kt: InkElevated arriba-izquierda, Ink abajo-derecha.
INK_ELEVADO = (0x14, 0x18, 0x1D)
INK = (0x0B, 0x0E, 0x11)

# Cuadrados que nombra el manifiesto. Reescalado directo del icono completo.
CUADRADOS = {
    "StoreLogo.png": 50,
    "Square44x44Logo.png": 44,
    "Square71x71Logo.png": 71,
    "Square150x150Logo.png": 150,
    "Square310x310Logo.png": 310,
}


def degradado(ancho, alto):
    """El mismo degradado lineal en diagonal que la capa de fondo del icono."""
    fondo = Image.new("RGB", (ancho, alto))
    pixeles = fondo.load()
    for y in range(alto):
        for x in range(ancho):
            # posicion sobre la diagonal, normalizada a [0,1]
            t = (x / max(1, ancho - 1) + y / max(1, alto - 1)) / 2.0
            pixeles[x, y] = tuple(
                int(round(INK_ELEVADO[c] + (INK[c] - INK_ELEVADO[c]) * t)) for c in range(3)
            )
    return fondo


def main():
    if not os.path.isfile(ORIGEN):
        raise SystemExit("No encuentro el icono: " + ORIGEN)
    os.makedirs(DESTINO, exist_ok=True)
    icono = Image.open(ORIGEN).convert("RGBA")

    for nombre, lado in sorted(CUADRADOS.items(), key=lambda p: p[1]):
        icono.resize((lado, lado), Image.LANCZOS).save(os.path.join(DESTINO, nombre))
        print("  %-24s %dx%d" % (nombre, lado, lado))

    # El ancho: fondo a medida y el icono centrado, sin deformar.
    ancho, alto = 310, 150
    lienzo = degradado(ancho, alto)
    lado = int(alto * 0.86)
    pieza = icono.resize((lado, lado), Image.LANCZOS)
    lienzo.paste(pieza, ((ancho - lado) // 2, (alto - lado) // 2), pieza)
    lienzo.save(os.path.join(DESTINO, "Wide310x150Logo.png"))
    print("  %-24s %dx%d" % ("Wide310x150Logo.png", ancho, alto))


if __name__ == "__main__":
    main()
