import Foundation

/// Deutsch, wenn der Mac auf Deutsch steht, sonst Englisch.
let deutsch = Locale.preferredLanguages.first?.hasPrefix("de") ?? false
func L(_ de: String, _ en: String) -> String { deutsch ? de : en }

/// Neueste Firmware aus den GitHub-Releases holen und entpackt im Cache behalten.
struct Firmware: Sendable {
    static let repo = "PfisterDaniel/home-assistant-panel"
    /// Zum Testen: defaults write de.lippert.wandpanel.karte quelle http://localhost:8000
    static var basis: URL {
        UserDefaults.standard.string(forKey: "quelle").flatMap(URL.init(string:)) ?? URL(string: "https://github.com/\(repo)/releases/latest/download")!
    }
    static let ordner = FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask)[0].appendingPathComponent("de.lippert.wandpanel.karte")

    let angaben: Abbild.Angaben
    private let json: Data
    /// Der Name enthaelt die Pruefsumme: Ein Release mit gleicher Nummer, aber anderem Inhalt wird neu geladen.
    var datei: URL { Self.ordner.appendingPathComponent("panel-firmware-\(angaben.sha256.prefix(16)).img") }
    var vorhanden: Bool { (try? Abbild(datei)) != nil }

    static func suche() async throws -> Firmware {
        var frage = URLRequest(url: basis.appendingPathComponent("panel-firmware.json"), cachePolicy: .reloadIgnoringLocalCacheData, timeoutInterval: 20)
        frage.setValue("Panel-Card-Builder", forHTTPHeaderField: "User-Agent")
        let (daten, antwort) = try await URLSession.shared.data(for: frage)
        let code = (antwort as? HTTPURLResponse)?.statusCode ?? 200
        guard code == 200 else {
            throw Fehler(code == 404 ? L("Auf GitHub gibt es noch keine Firmware.", "There is no firmware on GitHub yet.")
                                     : L("GitHub antwortet mit Fehler \(code).", "GitHub returned error \(code)."))
        }
        guard let a = try? JSONDecoder().decode(Abbild.Angaben.self, from: daten), a.sha256.count == 64, a.sha256.allSatisfy(\.isHexDigit) else {
            throw Fehler(L("Die Angaben zur Firmware sind unlesbar.", "The firmware description is unreadable."))
        }
        return Firmware(angaben: a, json: daten)
    }

    /// Laedt und entpackt. melde bekommt den Abschnitt (0 laden, 1 entpacken) und die Bytes.
    func hole(_ melde: @escaping @Sendable (Int, Int) -> Void) async throws {
        let fm = FileManager.default
        try fm.createDirectory(at: Self.ordner, withIntermediateDirectories: true)
        for alt in (try? fm.contentsOfDirectory(at: Self.ordner, includingPropertiesForKeys: nil)) ?? [] where alt.lastPathComponent.hasPrefix("panel-firmware") {
            try? fm.removeItem(at: alt) // nur eine Fassung aufheben, sie ist ueber 2 GB gross
        }
        let platz = try? Self.ordner.resourceValues(forKeys: [.volumeAvailableCapacityForImportantUsageKey]).volumeAvailableCapacityForImportantUsage
        if let platz, platz < Int64(angaben.bytes + (angaben.gzBytes ?? 0)) {
            throw Fehler(L("Auf dem Mac ist zu wenig Speicher frei, nötig sind etwa 4 GB.", "Not enough free disk space on this Mac, about 4 GB are needed."))
        }
        let gz = datei.appendingPathExtension("gz"), teil = datei.appendingPathExtension("teil")
        defer { try? fm.removeItem(at: gz); try? fm.removeItem(at: teil) }
        try await Laden().hole(Self.basis.appendingPathComponent("panel-firmware.img.gz"), nach: gz) { melde(0, $0) }

        fm.createFile(atPath: teil.path, contents: nil)
        let p = Process()
        p.executableURL = URL(fileURLWithPath: "/usr/bin/gunzip")
        p.arguments = ["-c", gz.path]
        p.standardOutput = try FileHandle(forWritingTo: teil)
        p.standardError = FileHandle.nullDevice
        try p.run()
        defer { if p.isRunning { p.terminate() } }
        while p.isRunning {
            try await Task.sleep(for: .milliseconds(300))
            melde(1, (try? fm.attributesOfItem(atPath: teil.path)[.size] as? Int) ?? 0)
        }
        // Den Inhalt prueft das Beschreiben ueber SHA-256, hier genuegt die Laenge
        guard p.terminationStatus == 0, try fm.attributesOfItem(atPath: teil.path)[.size] as? Int == angaben.bytes else {
            throw Fehler(L("Der Download ist beschädigt. Bitte noch einmal versuchen.", "The download is damaged. Please try again."))
        }
        try json.write(to: datei.deletingPathExtension().appendingPathExtension("json"))
        try fm.moveItem(at: teil, to: datei)
    }
}

/// Download mit Fortschritt, bricht mit dem Task ab.
private final class Laden: NSObject, URLSessionDownloadDelegate, @unchecked Sendable {
    private var ziel: URL!, melde: (@Sendable (Int) -> Void)!, weiter: CheckedContinuation<Void, Error>?
    private var fehler: Error?

    func hole(_ url: URL, nach: URL, _ melde: @escaping @Sendable (Int) -> Void) async throws {
        ziel = nach
        self.melde = melde
        let s = URLSession(configuration: .ephemeral, delegate: self, delegateQueue: nil)
        defer { s.finishTasksAndInvalidate() }
        let t = s.downloadTask(with: url)
        try await withTaskCancellationHandler {
            try await withCheckedThrowingContinuation { weiter = $0; t.resume() }
        } onCancel: { t.cancel() }
    }

    func urlSession(_: URLSession, downloadTask: URLSessionDownloadTask, didWriteData: Int64, totalBytesWritten n: Int64, totalBytesExpectedToWrite: Int64) { melde(Int(n)) }

    func urlSession(_: URLSession, downloadTask t: URLSessionDownloadTask, didFinishDownloadingTo ort: URL) {
        let code = (t.response as? HTTPURLResponse)?.statusCode ?? 200
        if code != 200 { fehler = Fehler(L("GitHub antwortet mit Fehler \(code).", "GitHub returned error \(code).")); return }
        do { try FileManager.default.moveItem(at: ort, to: ziel) } catch { fehler = error }
    }

    func urlSession(_: URLSession, task: URLSessionTask, didCompleteWithError e: Error?) {
        if let e = e ?? fehler {
            weiter?.resume(throwing: (e as? URLError)?.code == .cancelled ? CancellationError() : e)
        } else { weiter?.resume() }
        weiter = nil
    }
}
