import AppKit

/// La hoja de «Guardar en Mis notas» de macOS (docs/diseno-diario-notas.md, J33): lo que otra app comparte se sella en
/// el depósito del grupo y PrivChat lo pasa a «Mis notas» en cuanto tiene el almacén abierto. Solo hacia «Mis notas»:
/// no hay a quién elegir. No abre la base, no arranca la JVM ni Tor y no toca la red: el mismo sellado que el iPhone
/// (iosApp/Compartir/Sellado.swift). Apagado (sin clave pública en el grupo), lo dice y no guarda.
@objc(PCCompartirMac)
final class CompartirMac: NSViewController {
    private let recogida = Recogida()
    private let pila = NSStackView()
    private let nota = NSTextField()
    private let guardar = NSButton()

    override func loadView() {
        view = NSView(frame: NSRect(x: 0, y: 0, width: 420, height: 200))
        pila.orientation = .vertical
        pila.alignment = .leading
        pila.spacing = 10
        pila.edgeInsets = NSEdgeInsets(top: 20, left: 20, bottom: 16, right: 20)
        pila.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(pila)
        NSLayoutConstraint.activate([
            pila.leadingAnchor.constraint(equalTo: view.leadingAnchor), pila.trailingAnchor.constraint(equalTo: view.trailingAnchor),
            pila.topAnchor.constraint(equalTo: view.topAnchor), pila.bottomAnchor.constraint(equalTo: view.bottomAnchor),
            view.widthAnchor.constraint(equalToConstant: 420),
        ])
    }

    override func viewDidLoad() {
        super.viewDidLoad()
        guard let dir = Sellado.carpetaDelGrupo(), Sellado.publica(en: dir) != nil else { return avisar(Textos.de("apagado")) }
        montar([etiqueta(Textos.de("titulo"), .systemFont(ofSize: 17, weight: .semibold))])
        let items = (extensionContext?.inputItems as? [NSExtensionItem]) ?? []
        recogida.leer(items) { [weak self] in self?.pintar() }
    }

    private func etiqueta(_ texto: String, _ fuente: NSFont, _ color: NSColor = .labelColor, lineas: Int = 0) -> NSTextField {
        let l = NSTextField(wrappingLabelWithString: texto)
        l.font = fuente; l.textColor = color; l.maximumNumberOfLines = lineas
        l.lineBreakMode = lineas == 0 ? .byWordWrapping : .byTruncatingTail
        l.preferredMaxLayoutWidth = 380
        l.isSelectable = false
        return l
    }

    private func montar(_ vistas: [NSView]) {
        pila.arrangedSubviews.forEach { pila.removeArrangedSubview($0); $0.removeFromSuperview() }
        vistas.forEach {
            pila.addArrangedSubview($0)
            $0.widthAnchor.constraint(equalToConstant: 380).isActive = true
        }
    }

    private func boton(_ texto: String, _ accion: Selector, tecla: String, en b: NSButton = NSButton()) -> NSButton {
        b.title = texto; b.bezelStyle = .rounded; b.target = self; b.action = accion; b.keyEquivalent = tecla
        return b
    }

    private func botones(_ lista: [NSButton]) -> NSView {
        let hueco = NSView()
        hueco.setContentHuggingPriority(.defaultLow, for: .horizontal)
        let fila = NSStackView(views: [hueco] + lista)
        fila.orientation = .horizontal; fila.spacing = 10
        return fila
    }

    private func pintar() {
        if recogida.vacia { return avisar(Textos.de("nada")) }
        var vistas: [NSView] = [etiqueta(Textos.de("titulo"), .systemFont(ofSize: 17, weight: .semibold))]
        if let t = recogida.titulo, !(recogida.texto ?? "").contains(t) { vistas.append(etiqueta(t, .boldSystemFont(ofSize: 13), lineas: 2)) }
        if let x = recogida.texto { vistas.append(etiqueta(x, .systemFont(ofSize: 13), .secondaryLabelColor, lineas: 4)) }
        if !recogida.ficheros.isEmpty {
            var linea = String(format: Textos.de("archivos"), recogida.ficheros.count)
            if recogida.sobran > 0 { linea += " " + String(format: Textos.de("demasiados"), Sellado.maxFicheros) }
            vistas.append(etiqueta(linea, .systemFont(ofSize: 13), .secondaryLabelColor))
        }
        nota.placeholderString = Textos.de("campo")
        nota.font = .systemFont(ofSize: 13)
        nota.target = self; nota.action = #selector(sellar)
        vistas.append(nota)
        vistas.append(botones([boton(Textos.de("cancelar"), #selector(cancelar), tecla: "\u{1b}"), boton(Textos.de("guardar"), #selector(sellar), tecla: "\r", en: guardar)]))
        montar(vistas)
        view.window?.makeFirstResponder(nota)
    }

    private func avisar(_ texto: String, bien: Bool = false) {
        montar([
            etiqueta(Textos.de("titulo"), .systemFont(ofSize: 17, weight: .semibold)),
            etiqueta(texto, .systemFont(ofSize: 13), .secondaryLabelColor),
            botones([boton(Textos.de("aceptar"), bien ? #selector(terminar) : #selector(cancelar), tecla: "\r")]),
        ])
    }

    @objc private func sellar() {
        guard guardar.isEnabled else { return }
        guardar.isEnabled = false
        let escrito = nota.stringValue
        let r = recogida
        DispatchQueue.global(qos: .userInitiated).async {
            var texto: String
            do {
                guard let dir = Sellado.carpetaDelGrupo() else { throw Sellado.Fallo.apagado }
                _ = try Sellado.dejar(en: dir, horaMs: Int64(Date().timeIntervalSince1970 * 1000), titulo: r.titulo, texto: r.texto,
                                      nota: escrito, ficheros: r.ficheros)
                texto = ""
            } catch Sellado.Fallo.apagado { texto = Textos.de("apagado")
            } catch Sellado.Fallo.lleno { texto = Textos.de("lleno")
            } catch { texto = Textos.de("fallo") }
            r.limpiar()
            DispatchQueue.main.async { texto.isEmpty ? self.avisar(Textos.de("hecho"), bien: true) : self.avisar(texto) }
        }
    }

    @objc private func terminar() { extensionContext?.completeRequest(returningItems: nil, completionHandler: nil) }

    @objc private func cancelar() {
        recogida.limpiar()
        extensionContext?.cancelRequest(withError: NSError(domain: NSCocoaErrorDomain, code: NSUserCancelledError))
    }
}
