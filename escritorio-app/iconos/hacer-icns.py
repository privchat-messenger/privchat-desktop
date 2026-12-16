"""El icono de macOS (.icns) a partir del mismo .png que usan Windows y Linux:
un icono distinto en cada sitio serian dos productos. Se ejecuta a mano cuando
cambie el .png; el .icns resultante se guarda en el arbol.

    python hacer-icns.py
"""
from PIL import Image

origen = Image.open("privchat.png").convert("RGBA")
# Apple espera hasta 1024 px (512@2x). El .png es de 512; el ultimo escalon se
# amplia con Lanczos, que en un dibujo vectorial plano no deja artefactos.
tamanos = [16, 32, 64, 128, 256, 512, 1024]
copias = [origen.resize((t, t), Image.LANCZOS) for t in tamanos]
copias[0].save("privchat.icns", format="ICNS", append_images=copias[1:])
print("privchat.icns escrito")
