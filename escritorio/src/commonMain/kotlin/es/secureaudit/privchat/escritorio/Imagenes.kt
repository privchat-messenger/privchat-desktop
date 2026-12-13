package es.secureaudit.privchat.escritorio

/**
 * Las fotos que se envian, limpias: se descodifican y se vuelven a codificar
 * a JPEG, que es lo unico que garantiza que no sobreviva nada que no sean
 * pixeles (modelo de camara, fecha, coordenadas), con un nombre generado y
 * acotadas a 2048 de lado. Es lo mismo que hace la app desde siempre. Cada
 * plataforma pone su decodificador: ImageIO en la JVM, UIKit en iOS.
 */
expect object Imagenes {
    /** Extensiones que se tratan como imagen (y por tanto se limpian). */
    val EXTENSIONES: Set<String>

    class Foto(nombre: String, jpeg: ByteArray) {
        val nombre: String
        val jpeg: ByteArray
    }

    class NoDecodificable() : Exception

    /** La foto limpia, o [NoDecodificable] si los bytes no son una imagen. */
    fun procesarParaEnvio(original: ByteArray): Foto

    /** Como [procesarParaEnvio], pero encogiendo hasta caber en [topeBytes]; null si ni a 64 de lado cabe. */
    fun paraTope(original: ByteArray, topeBytes: Int): Foto?

    /**
     * La foto de perfil (docs/diseno-foto-perfil.md): cuadrada de [lado] por
     * [lado], recortada al centro, y encogida en calidad hasta caber en
     * [topeBytes]; null si no es una imagen o no cabe.
     */
    fun paraPerfil(original: ByteArray, lado: Int, topeBytes: Int): Foto?

    /** Que el decodificador no deje imagenes en claro en el directorio temporal (ImageIO lo hace por defecto). */
    fun desactivarFicherosTemporales()
}
