import AppKit
import SwiftUI
import UniformTypeIdentifiers

@MainActor final class Ablauf: ObservableObject {
    enum Zustand: Equatable { case bereit, laeuft(String), fertig(Modus), fehler(String) }
    @Published var zustand = Zustand.bereit
    @Published var anteil: Double?
    @Published var rest = ""
    /// Eigene Abbilddatei statt der neuesten Firmware von GitHub
    @Published private(set) var abbild: Abbild?
    @Published private(set) var firmware: Firmware?
    @Published private(set) var geladen = false
    @Published private(set) var hinweis = ""
    @Published private(set) var sucht = false
    private var holen: Task<Void, Error>?
    private var auftrag: Auftrag?
    var laeuft: Bool { if case .laeuft = zustand { true } else { false } }

    var bereit: Bool { abbild != nil || firmware != nil }

    /// Nach der neuesten Firmware sehen. Ohne Netz bleibt eine frueher geladene benutzbar.
    func suche() async {
        guard !sucht, !laeuft else { return }
        abbild = nil
        sucht = true
        defer { sucht = false }
        do {
            let f = try await Firmware.suche()
            (firmware, geladen, hinweis) = (f, f.vorhanden, "")
        } catch {
            firmware = nil
            let alt = (try? FileManager.default.contentsOfDirectory(at: Firmware.ordner, includingPropertiesForKeys: nil))?.first { $0.pathExtension == "img" }
            abbild = alt.flatMap { try? Abbild($0) }
            hinweis = error is Fehler ? error.localizedDescription : L("GitHub ist nicht erreichbar.", "GitHub cannot be reached.")
        }
    }

    func waehle() {
        let p = NSOpenPanel()
        p.allowedContentTypes = [UTType(filenameExtension: "img") ?? .data]
        p.message = L("Eigenes Abbild auswählen (panel-firmware.img, die .json-Datei muss daneben liegen)", "Choose your own image (panel-firmware.img, with its .json file next to it)")
        guard p.runModal() == .OK, let url = p.url else { return }
        do { abbild = try Abbild(url); hinweis = "" } catch { abbild = nil; hinweis = error.localizedDescription }
    }

    func abbrechen() { holen?.cancel(); auftrag?.abbrechen() }

    /// Eigene Datei, bereits geladene Firmware oder jetzt laden.
    private func besorge() async throws -> Abbild {
        if let abbild { return try Abbild(abbild.url) } // die Datei kann inzwischen neu gebaut sein
        guard let f = firmware else { throw Fehler(L("Keine Firmware ausgewählt.", "No firmware selected.")) }
        if !f.vorhanden {
            anteil = 0
            zustand = .laeuft(L("Firmware \(f.angaben.version) wird geladen", "Downloading firmware \(f.angaben.version)"))
            let t = Task { try await f.hole { abschnitt, n in
                Task { @MainActor in
                    guard self.holen != nil else { return }
                    self.anteil = Double(n) / Double(max(1, abschnitt == 0 ? f.angaben.gzBytes ?? n : f.angaben.bytes))
                    if abschnitt == 1 { self.zustand = .laeuft(L("Firmware wird entpackt", "Unpacking firmware")) }
                    self.rest = abschnitt == 0 ? ByteCountFormatter.string(fromByteCount: Int64(n), countStyle: .file) : ""
                }
            } }
            holen = t
            defer { holen = nil }
            try await t.value
        }
        geladen = true
        return try Abbild(f.datei)
    }

    func starte(_ karte: Karte, _ modus: Modus, _ karten: Karten) async {
        guard !laeuft else { return }
        let a = Auftrag()
        auftrag = a
        anteil = nil
        rest = ""
        zustand = .laeuft(L("Karte wird vorbereitet …", "Preparing card …"))
        let wach = ProcessInfo.processInfo.beginActivity(options: [.userInitiated, .idleSystemSleepDisabled], reason: "Speicherkarte beschreiben")
        defer { ProcessInfo.processInfo.endActivity(wach); karten.freigeben(); auftrag = nil }
        var eigene = true
        do {
            eigene = abbild != nil
            let abbild = try await besorge()
            anteil = nil
            rest = ""
            guard karten.liste.contains(karte) else { throw Fehler(L("Die Karte ist nicht mehr da.", "The card is gone.")) }
            try await karten.sperren(karte.id)
            zustand = .laeuft(L("Bitte mit deinem Mac-Passwort bestätigen …", "Please confirm with your Mac password …"))
            let geraet = "/dev/r" + karte.id
            let fd = try await Task.detached { try oeffneMitAnmeldung(geraet) }.value
            // Zwischen Auswahl und Passwort koennte die Karte getauscht worden sein
            guard karten.liste.contains(where: { $0.id == karte.id && $0.bytes == karte.bytes }) else {
                close(fd)
                throw Fehler(L("Die Karte wurde gewechselt. Bitte noch einmal starten.", "The card was swapped. Please start again."))
            }
            let anzeige = Task { await self.verfolge(a, abbild.angaben.bytes) }
            defer { anzeige.cancel() }
            try await Task.detached { defer { close(fd) }; try a.ausfuehren(abbild, modus, auf: fd) }.value
            anzeige.cancel()
            zustand = .laeuft(L("Karte wird ausgeworfen …", "Ejecting card …"))
            try? await karten.auswerfen(karte.id)
            zustand = .fertig(modus)
        } catch is CancellationError {
            zustand = .fehler(L("Abgebrochen. Falls das Schreiben schon begonnen hatte, ist die Karte noch nicht verwendbar.", "Cancelled. If writing had already started, the card is not usable yet."))
        } catch {
            if error is AbbildDefekt, !eigene, let f = firmware { try? FileManager.default.removeItem(at: f.datei); geladen = false }
            zustand = .fehler(error.localizedDescription)
        }
    }

    private func verfolge(_ a: Auftrag, _ gesamt: Int) async {
        var schritt = Auftrag.Schritt.schreiben, beginn = Date(), letzter = -1, bewegt = Date()
        while !Task.isCancelled {
            let s = a.stand
            if s.schritt != schritt { schritt = s.schritt; beginn = Date() }
            if s.bytes != letzter { letzter = s.bytes; bewegt = Date() }
            anteil = Double(s.bytes) / Double(gesamt)
            zustand = .laeuft(s.schritt == .schreiben ? L("Karte wird beschrieben", "Writing card") : L("Karte wird geprüft", "Verifying card"))
            let dauer = Date().timeIntervalSince(beginn)
            if Date().timeIntervalSince(bewegt) > 60 {
                rest = L("Die Karte reagiert seit über einer Minute nicht. Wahrscheinlich ist sie defekt, zieh sie dann einfach ab.", "The card has not responded for over a minute. It is probably defective, just unplug it.")
            } else if dauer > 5, s.bytes > 0 {
                let tempo = Double(s.bytes) / dauer, sek = Double(gesamt - s.bytes) / tempo
                rest = String(format: "%.1f MB/s, ", tempo / 1e6) + (sek < 60 ? L("noch unter 1 Minute", "less than 1 minute left") : L("noch etwa \(Int((sek / 60).rounded(.up))) Minuten", "about \(Int((sek / 60).rounded(.up))) minutes left"))
            } else { rest = "" }
            try? await Task.sleep(for: .milliseconds(500))
        }
    }
}

/// Statt @State: dessen Makro liegt nur Xcode bei, nicht den Command Line Tools.
final class Auswahl: ObservableObject {
    @Published var karte: Karte.ID?
    @Published var modus = Modus.installieren
    @Published var frage = false
}

struct Ansicht: View {
    @ObservedObject var ablauf: Ablauf
    @StateObject private var karten = Karten()
    @StateObject private var auswahl = Auswahl()
    private var modus: Modus { auswahl.modus }
    private var karte: Karte? { karten.liste.first { $0.id == auswahl.karte } }

    var body: some View {
        VStack(alignment: .leading, spacing: 18) {
            HStack(spacing: 14) {
                Image(nsImage: NSApp.applicationIconImage).resizable().frame(width: 56, height: 56)
                VStack(alignment: .leading, spacing: 2) {
                    Text("Home Assistant Panel").font(.title2.bold())
                    Text(L("Installationskarte erstellen", "Create installation card")).foregroundStyle(.secondary)
                }
            }
            Form {
                LabeledContent("Firmware") {
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            if let a = ablauf.abbild {
                                Text(L("Version \(a.angaben.version) aus Datei", "Version \(a.angaben.version) from file"))
                            } else if let f = ablauf.firmware {
                                Text("Version \(f.angaben.version), " + (ablauf.geladen ? L("bereits geladen", "already downloaded")
                                    : L("wird geladen", "to be downloaded") + (f.angaben.gzBytes.map { " (\(ByteCountFormatter.string(fromByteCount: Int64($0), countStyle: .file)))" } ?? "")))
                            } else if ablauf.sucht { Text(L("Suche auf GitHub …", "Searching GitHub …")) }
                            if !ablauf.hinweis.isEmpty { Text(ablauf.hinweis).font(.callout).foregroundStyle(.red) }
                        }
                        Menu(L("Ändern", "Change")) {
                            Button(L("Neueste Version von GitHub", "Latest version from GitHub")) { Task { await ablauf.suche() } }
                            Button(L("Eigene Datei …", "Own file …")) { ablauf.waehle() }
                        }.fixedSize()
                    }
                }
                Picker(L("Speicherkarte", "SD card"), selection: $auswahl.karte) {
                    if karten.liste.isEmpty { Text(L("Bitte Karte einstecken", "Please insert a card")).tag(Karte.ID?.none) }
                    ForEach(karten.liste) { k in
                        Text("\(k.inhalt.isEmpty ? k.name : k.inhalt.joined(separator: ", ")), \(k.groesse) (\(k.id))").tag(Karte.ID?.some(k.id))
                    }
                }
                Picker(L("Verwendung", "Purpose"), selection: $auswahl.modus) {
                    Text(L("Installieren", "Install")).tag(Modus.installieren)
                    Text(L("Nur testen", "Test only")).tag(Modus.test)
                }.pickerStyle(.segmented)
                Text(modus == .installieren
                     ? L("Bespielt den Rahmen beim Einschalten ohne Rückfrage und löscht dessen Einstellungen.", "Flashes the frame at power-on without asking and erases its settings.")
                     : L("Prüft nur, ob Rahmen und Karte zusammenpassen. Auf den Rahmen wird nichts geschrieben.", "Only checks whether frame and card match. Nothing is written to the frame."))
                    .font(.callout).foregroundStyle(.secondary).fixedSize(horizontal: false, vertical: true)
            }.disabled(ablauf.laeuft)

            Divider()
            status.frame(maxWidth: .infinity, minHeight: 64, alignment: .topLeading)
            HStack {
                Spacer()
                if ablauf.laeuft {
                    Button(L("Abbrechen", "Cancel")) { ablauf.abbrechen() }.disabled(ablauf.anteil == nil)
                } else {
                    Button(L("Karte beschreiben", "Write card")) { auswahl.frage = true }.keyboardShortcut(.defaultAction)
                        .disabled(karte == nil || !ablauf.bereit)
                }
            }
        }
        .padding(24).frame(width: 580)
        .onAppear { auswahl.karte = karten.liste.first?.id }
        .task { await ablauf.suche() }
        .onReceive(karten.$liste) { l in if !l.contains(where: { $0.id == auswahl.karte }) { auswahl.karte = l.first?.id } }
        .alert(L("Karte löschen und beschreiben?", "Erase and write card?"), isPresented: $auswahl.frage, presenting: karte) { k in
            Button(L("Löschen und beschreiben", "Erase and write"), role: .destructive) { Task { await ablauf.starte(k, modus, karten) } }
            Button(L("Abbrechen", "Cancel"), role: .cancel) {}
        } message: { k in
            let was = "\(k.inhalt.isEmpty ? k.name : k.inhalt.joined(separator: ", ")) (\(k.groesse), \(k.id))"
            Text(L("Alles auf \(was) wird unwiderruflich gelöscht.", "Everything on \(was) will be erased permanently."))
        }
    }

    @ViewBuilder private var status: some View {
        switch ablauf.zustand {
        case .bereit:
            Text(L("Die Karte braucht mindestens 4 GB. Nach dem Beschreiben wird sie vollständig geprüft und ausgeworfen.", "The card needs at least 4 GB. After writing it is fully verified and ejected.")).foregroundStyle(.secondary)
        case .laeuft(let text):
            VStack(alignment: .leading, spacing: 8) {
                Text(text)
                if let a = ablauf.anteil { ProgressView(value: min(a, 1)) } else { ProgressView().controlSize(.small) }
                Text(ablauf.rest).font(.callout).foregroundStyle(.secondary)
            }
        case .fertig(let m):
            Label(m == .installieren ? L("Fertig. Die Karte ist geprüft und ausgeworfen. Nur in Rahmen stecken, die neu bespielt werden sollen.", "Done. The card is verified and ejected. Only insert it into frames you want to flash.")
                                     : L("Fertig. Die Testkarte ist geprüft und ausgeworfen.", "Done. The test card is verified and ejected."), systemImage: "checkmark.circle.fill").foregroundStyle(.green)
        case .fehler(let text):
            Label(text, systemImage: "exclamationmark.triangle.fill").foregroundStyle(.red).textSelection(.enabled)
        }
    }
}

@MainActor final class Delegat: NSObject, NSApplicationDelegate {
    let ablauf = Ablauf()
    func applicationShouldTerminateAfterLastWindowClosed(_ s: NSApplication) -> Bool { true }
    func applicationShouldTerminate(_ s: NSApplication) -> NSApplication.TerminateReply {
        guard ablauf.laeuft else { return .terminateNow }
        let a = NSAlert()
        a.messageText = L("Die Karte wird gerade beschrieben.", "The card is being written.")
        a.informativeText = L("Wenn du jetzt beendest, ist sie nicht verwendbar.", "If you quit now, it will not be usable.")
        a.addButton(withTitle: L("Weiter beschreiben", "Keep writing"))
        a.addButton(withTitle: L("Trotzdem beenden", "Quit anyway"))
        return a.runModal() == .alertFirstButtonReturn ? .terminateCancel : .terminateNow
    }
}

struct KarteApp: App {
    @NSApplicationDelegateAdaptor(Delegat.self) private var delegat
    var body: some Scene {
        Window("Panel Karte", id: "haupt") { Ansicht(ablauf: delegat.ablauf) }.windowResizability(.contentSize)
    }
}
