import CryptoKit
import Foundation
import Security

struct Fehler: LocalizedError {
    let errorDescription: String?
    init(_ text: String) { errorDescription = text }
}

/// Pruefsumme des Abbilds falsch. Ein geladenes Abbild wird dann verworfen.
struct AbbildDefekt: LocalizedError {
    var errorDescription: String? { L("Das Abbild ist beschädigt. Bitte noch einmal starten, es wird dann neu geladen.", "The image is damaged. Please start again, it will be downloaded once more.") }
}

enum Modus: String, CaseIterable, Identifiable {
    case installieren, test
    var id: String { rawValue }
    /// Genau so lang wie der Eintrag im Abbild (siehe karte.py).
    var bytes: [UInt8] { Array(rawValue.padding(toLength: 12, withPad: " ", startingAt: 0).utf8) + [10] }
}

/// Kartenabbild mit den Angaben aus der JSON-Datei daneben.
struct Abbild: Sendable {
    struct Angaben: Decodable, Sendable { let version: String; let bytes: Int; let sha256: String; let modusOffset: Int; let gzBytes: Int? }
    let url: URL
    let angaben: Angaben
    let datum: Date

    init(_ url: URL) throws {
        self.url = url
        guard let json = try? Data(contentsOf: url.deletingPathExtension().appendingPathExtension("json")),
              let a = try? JSONDecoder().decode(Angaben.self, from: json) else {
            throw Fehler(L("Neben dem Abbild fehlt die Datei mit den Angaben (.json).", "The description file (.json) next to the image is missing."))
        }
        let info = try FileManager.default.attributesOfItem(atPath: url.path)
        guard info[.size] as? Int == a.bytes, a.bytes % 512 == 0 else { throw Fehler(L("Das Abbild ist unvollständig.", "The image is incomplete.")) }
        angaben = a
        datum = info[.modificationDate] as? Date ?? .now
    }
}

/// Oeffnet ein Geraet ueber den Systemdienst authopen. macOS fragt dabei selbst nach dem Passwort, die App sieht es nie.
func oeffneMitAnmeldung(_ pfad: String) throws -> Int32 {
    var ref: AuthorizationRef?
    guard AuthorizationCreate(nil, nil, [], &ref) == errAuthorizationSuccess, let ref else { throw Fehler(L("Anmeldung nicht möglich.", "Authorization is not available.")) }
    defer { AuthorizationFree(ref, []) }
    let status = "sys.openfile.readwrite.\(pfad)".withCString { name in
        var item = AuthorizationItem(name: name, valueLength: 0, value: nil, flags: 0)
        return withUnsafeMutablePointer(to: &item) { p in
            var rechte = AuthorizationRights(count: 1, items: p)
            return AuthorizationCopyRights(ref, &rechte, nil, [.interactionAllowed, .extendRights, .preAuthorize], nil)
        }
    }
    if status == errAuthorizationCanceled { throw CancellationError() }
    guard status == errAuthorizationSuccess else { throw Fehler(L("macOS hat den Zugriff auf die Karte nicht freigegeben (\(status)).", "macOS did not grant access to the card (\(status)).")) }
    var form = AuthorizationExternalForm()
    guard AuthorizationMakeExternalForm(ref, &form) == errAuthorizationSuccess else { throw Fehler(L("Anmeldung nicht möglich.", "Authorization is not available.")) }

    var paar: [Int32] = [0, 0]
    guard socketpair(AF_UNIX, SOCK_STREAM, 0, &paar) == 0 else { throw Fehler(L("Interner Fehler (\(errno)).", "Internal error (\(errno)).")) }
    let p = Process(), eingabe = Pipe(), meldung = Pipe()
    p.executableURL = URL(fileURLWithPath: "/usr/libexec/authopen")
    p.arguments = ["-stdoutpipe", "-extauth", "-o", String(O_RDWR), pfad]
    p.standardInput = eingabe
    p.standardOutput = FileHandle(fileDescriptor: paar[1], closeOnDealloc: false)
    p.standardError = meldung
    defer { close(paar[0]) }
    do { try p.run() } catch { close(paar[1]); throw error }
    close(paar[1])
    eingabe.fileHandleForWriting.write(withUnsafeBytes(of: &form) { Data($0) })
    try? eingabe.fileHandleForWriting.close()

    // Der offene Zugriff kommt als SCM_RIGHTS: Kopf mit 12 Byte, danach der Deskriptor
    var byte: UInt8 = 0
    var kontrolle = [UInt32](repeating: 0, count: 16)
    var fd: Int32 = -1
    withUnsafeMutablePointer(to: &byte) { b in
        var io = iovec(iov_base: b, iov_len: 1)
        withUnsafeMutablePointer(to: &io) { iop in
            kontrolle.withUnsafeMutableBytes { k in
                var m = msghdr()
                m.msg_iov = iop
                m.msg_iovlen = 1
                m.msg_control = k.baseAddress
                m.msg_controllen = socklen_t(k.count)
                var n = recvmsg(paar[0], &m, 0)
                while n < 0 && errno == EINTR { n = recvmsg(paar[0], &m, 0) }
                let kopf = k.load(as: cmsghdr.self)
                if n >= 0, m.msg_controllen >= 16, kopf.cmsg_level == SOL_SOCKET, kopf.cmsg_type == SCM_RIGHTS {
                    fd = k.load(fromByteOffset: 12, as: Int32.self)
                }
            }
        }
    }
    let text = String(decoding: meldung.fileHandleForReading.readDataToEndOfFile(), as: UTF8.self)
    p.waitUntilExit()
    if fd >= 0 { return fd }
    if text.localizedCaseInsensitiveContains("not permitted") {
        throw Fehler(L("macOS erlaubt der App den Zugriff auf Wechselmedien nicht. Schalte ihn unter Systemeinstellungen, „Datenschutz & Sicherheit“, „Dateien & Ordner“ für Panel Karte ein und versuche es noch einmal. Fehlt der Eintrag dort, hilft „Festplattenvollzugriff“.", "macOS does not let the app access removable media. Turn it on in System Settings, Privacy & Security, Files & Folders for Panel Karte and try again. If there is no entry, use Full Disk Access."))
    }
    throw Fehler(L("Die Karte ließ sich nicht öffnen.", "The card could not be opened.") + " " + text.trimmingCharacters(in: .whitespacesAndNewlines))
}

/// Schreibt das Abbild und liest es vollstaendig zurueck. Laeuft im Hintergrund.
final class Auftrag: @unchecked Sendable {
    enum Schritt { case schreiben, pruefen }
    private let sperre = NSLock()
    private var ende = false
    private var _stand = (schritt: Schritt.schreiben, bytes: 0)

    func abbrechen() { sperre.withLock { ende = true } }
    var stand: (schritt: Schritt, bytes: Int) { sperre.withLock { _stand } }

    private func melde(_ s: Schritt, _ n: Int) throws {
        let stop = sperre.withLock { _stand = (s, n); return ende }
        if stop { throw CancellationError() }
    }

    func ausfuehren(_ abbild: Abbild, _ modus: Modus, auf fd: Int32) throws {
        let block = 4 << 20, gesamt = abbild.angaben.bytes
        let quelle = open(abbild.url.path, O_RDONLY)
        guard quelle >= 0 else { throw Fehler(L("Das Abbild lässt sich nicht öffnen.", "The image cannot be opened.")) }
        defer { close(quelle) }
        let puffer = UnsafeMutableRawBufferPointer.allocate(byteCount: block, alignment: 16384)
        defer { puffer.deallocate() }

        func lies(_ q: Int32, _ ab: Int, _ n: Int, _ wer: String) throws {
            var da = 0
            while da < n {
                let r = pread(q, puffer.baseAddress! + da, n - da, off_t(ab + da))
                if r < 0 && errno == EINTR { continue }
                guard r > 0 else { throw Fehler(L("\(wer) lässt sich nicht lesen", "\(wer) cannot be read") + " (\(r == 0 ? L("zu kurz", "too short") : String(cString: strerror(errno)))).") }
                da += r
            }
        }
        func schreib(_ ab: Int, _ n: Int) throws {
            var da = 0
            while da < n {
                let r = pwrite(fd, puffer.baseAddress! + da, n - da, off_t(ab + da))
                if r < 0 && errno == EINTR { continue }
                guard r > 0 else { throw Fehler(L("Die Karte nimmt keine Daten an. Ist sie schreibgeschützt oder defekt?", "The card does not accept data. Is it write-protected or defective?") + " (\(String(cString: strerror(errno))))") }
                da += r
            }
        }
        func stelleModus(_ ab: Int, _ n: Int) {
            for (i, b) in modus.bytes.enumerated() where (ab..<ab + n).contains(abbild.angaben.modusOffset + i) {
                puffer[abbild.angaben.modusOffset + i - ab] = b
            }
        }

        // Der Anfang mit der Startkennung kommt zuletzt: Eine halb beschriebene Karte startet nicht.
        let kopf = min(block, gesamt)
        puffer.initializeMemory(as: UInt8.self, repeating: 0)
        try schreib(0, kopf)
        var original = SHA256(), soll = SHA256()
        var ab = 0
        while ab < gesamt {
            let n = min(block, gesamt - ab)
            try lies(quelle, ab, n, L("Das Abbild", "The image"))
            original.update(bufferPointer: UnsafeRawBufferPointer(rebasing: puffer[..<n]))
            stelleModus(ab, n)
            soll.update(bufferPointer: UnsafeRawBufferPointer(rebasing: puffer[..<n]))
            if ab > 0 { try schreib(ab, n) }
            ab += n
            try melde(.schreiben, ab)
        }
        guard original.finalize().map({ String(format: "%02x", $0) }).joined() == abbild.angaben.sha256 else {
            throw AbbildDefekt()
        }
        try lies(quelle, 0, kopf, L("Das Abbild", "The image"))
        stelleModus(0, kopf)
        try schreib(0, kopf)
        if fsync(fd) != 0 && errno == EIO { throw Fehler(L("Die Karte konnte die Daten nicht vollständig speichern.", "The card could not store all data.")) }
        _ = ioctl(fd, 0x2000_6416) // DKIOCSYNCHRONIZECACHE

        try melde(.pruefen, 0)
        var ist = SHA256()
        ab = 0
        while ab < gesamt {
            let n = min(block, gesamt - ab)
            try lies(fd, ab, n, L("Die Karte", "The card"))
            ist.update(bufferPointer: UnsafeRawBufferPointer(rebasing: puffer[..<n]))
            ab += n
            try melde(.pruefen, ab)
        }
        guard ist.finalize() == soll.finalize() else {
            throw Fehler(L("Die Karte liefert andere Daten, als geschrieben wurden. Sie ist wahrscheinlich defekt, bitte nimm eine andere.", "The card returns different data than was written. It is probably defective, please use another one."))
        }
    }
}
