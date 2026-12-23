import AppKit
import SwiftUI

// Probe ohne Oberflaeche: --probe ABBILD ZIEL test|installieren. Oeffnet das Ziel ohne Anmeldung, also nur Dateien und eigene Disk-Images.
let arg = CommandLine.arguments
if arg.count == 5, arg[1] == "--probe", let modus = Modus(rawValue: arg[4]) {
    do {
        let abbild = try Abbild(URL(fileURLWithPath: arg[2]))
        let fd = open(arg[3], O_RDWR)
        guard fd >= 0 else { throw Fehler("Ziel lässt sich nicht öffnen.") }
        try Auftrag().ausfuehren(abbild, modus, auf: fd)
        print("fertig")
    } catch { print("Fehler: \(error.localizedDescription)"); exit(1) }
} else if arg.count == 2, arg[1] == "--laden" {
    // Neueste Firmware ohne Oberflaeche laden, gibt den Pfad aus
    Task {
        do {
            let f = try await Firmware.suche()
            if !f.vorhanden { try await f.hole { _, _ in } }
            print(f.angaben.version, f.datei.path)
            exit(0)
        } catch { print("Fehler: \(error.localizedDescription)"); exit(1) }
    }
    dispatchMain()
} else if arg.count == 3, arg[1] == "--bild" {
    // Zeichnet das Fenster in eine PNG-Datei, zur Kontrolle der Oberflaeche
    MainActor.assumeIsolated {
        let app = NSApplication.shared
        app.setActivationPolicy(.accessory)
        let f = NSWindow(contentRect: .zero, styleMask: [.titled], backing: .buffered, defer: false)
        let v = NSHostingView(rootView: Ansicht(ablauf: Ablauf()).background(Color(nsColor: .windowBackgroundColor)))
        f.contentView = v
        f.setContentSize(v.fittingSize)
        RunLoop.main.run(until: Date().addingTimeInterval(2))
        let r = v.bitmapImageRepForCachingDisplay(in: v.bounds)!
        v.cacheDisplay(in: v.bounds, to: r)
        try? r.representation(using: .png, properties: [:])?.write(to: URL(fileURLWithPath: arg[2]))
    }
} else {
    KarteApp.main()
}
