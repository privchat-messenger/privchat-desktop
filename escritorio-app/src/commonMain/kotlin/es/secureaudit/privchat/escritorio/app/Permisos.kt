package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.protocol.Grupo
import es.secureaudit.privchat.chat.GrupoUi

/**
 * Lo que de verdad se puede hacer en un grupo.
 *
 * El motor lanza `SoloLectura` o `SinPermiso` si se le pide algo cerrado, y una
 * excepcion atrapada por un `runCatching` es un boton que no hace nada: quien
 * lo pulsa se queda creyendo que lo mando. Asi que la ventana pregunta antes.
 *
 * Ojo al signo: en el protocolo el bit **puesto** significa «esto queda para el
 * admin y los moderadores» (`Grupo.PERMISO_*` y `permisoCerradoPara` en
 * `ChatEngine`), no «esto esta permitido».
 */
object Permisos {

    /** Admin y moderadores se saltan los permisos; el solo lectura no se salta nada. */
    private fun privilegiado(g: GrupoUi): Boolean = g.soyAdmin || g.soyModerador

    fun puede(g: GrupoUi?, bit: Int): Boolean {
        if (g == null) return true
        if (g.soloLectura) return false
        if (g.caducado || !g.enLista || g.estado != "activo") return false
        return (g.permisos and bit) == 0 || privilegiado(g)
    }

    fun puedeEscribir(g: GrupoUi?): Boolean = puede(g, Grupo.PERMISO_ESCRIBIR)

    fun puedeEncuestas(g: GrupoUi?): Boolean = puede(g, Grupo.PERMISO_ENCUESTAS)

    fun puedeReaccionar(g: GrupoUi?): Boolean = puede(g, Grupo.PERMISO_REACCIONAR)

    fun puedeEditar(g: GrupoUi?): Boolean = puede(g, Grupo.PERMISO_EDITAR)

    /**
     * «Eliminar para todos» lo puede pedir el autor **y tambien** el admin o un
     * moderador sobre lo de otro: es lo que hace que la moderacion sirva de
     * algo. Lo dice el motor, no esta ventana.
     */
    fun puedeEliminarParaTodos(g: GrupoUi?, esMio: Boolean): Boolean =
        esMio || (g != null && privilegiado(g) && !g.caducado && g.enLista)
}
