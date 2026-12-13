package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.escaner.CodecImagen

/**
 * El códec del escáner de documentos (docs/diseno-escaner-pdf.md §4 y §7):
 * de imagen a píxeles y de píxeles a JPEG sin metadatos. ImageIO en la JVM,
 * CoreGraphics y UIKit en el iPhone; lo demás (enderezar, filtros, PDF) es
 * común y está en `:nucleo`.
 */
expect object CodecEscaner : CodecImagen
