import DiskArbitration
import Foundation

struct Karte: Identifiable, Hashable {
    let id: String // disk20
    let name: String
    let bytes: Int
    let inhalt: [String]
    var groesse: String { ByteCountFormatter.string(fromByteCount: Int64(bytes), countStyle: .file) }
}

/// Beobachtet angesteckte Laufwerke und bietet nur Wechselkarten an.
final class Karten: ObservableObject {
    @Published private(set) var liste: [Karte] = []
    private let session = DASessionCreate(nil)!
    private var alle: [String: [CFString: Any]] = [:]
    /// Waehrend des Schreibens darf macOS die Karte nicht einhaengen, sonst legt es eigene Dateien darauf ab.
    private var gesperrt: String?

    init() {
        let ich = Unmanaged.passUnretained(self).toOpaque()
        DARegisterDiskAppearedCallback(session, nil, { d, c in Karten.von(c).merke(d) }, ich)
        DARegisterDiskDescriptionChangedCallback(session, nil, nil, { d, _, c in Karten.von(c).merke(d) }, ich)
        DARegisterDiskDisappearedCallback(session, nil, { d, c in
            guard let n = DADiskGetBSDName(d) else { return }
            Karten.von(c).alle[String(cString: n)] = nil
            Karten.von(c).ordne()
        }, ich)
        DARegisterDiskMountApprovalCallback(session, nil, { d, c in
            guard let n = DADiskGetBSDName(d), let g = Karten.von(c).gesperrt else { return nil }
            let name = String(cString: n)
            guard name == g || name.hasPrefix(g + "s") else { return nil }
            return Unmanaged.passRetained(DADissenterCreate(nil, DAReturn(kDAReturnExclusiveAccess), "Karte wird beschrieben" as CFString))
        }, ich)
        DASessionSetDispatchQueue(session, .main)
    }

    private static func von(_ c: UnsafeMutableRawPointer?) -> Karten { Unmanaged<Karten>.fromOpaque(c!).takeUnretainedValue() }

    private func merke(_ d: DADisk) {
        guard let n = DADiskGetBSDName(d), let info = DADiskCopyDescription(d) as? [CFString: Any] else { return }
        alle[String(cString: n)] = info
        ordne()
    }

    /// Nur ganze, beschreibbare Wechselmedien von 3 bis 256 GB. Interne Laufwerke nur, wenn sie im SD-Schacht stecken.
    static func istKarte(_ i: [CFString: Any]) -> Bool {
        func ja(_ k: CFString) -> Bool { i[k] as? Bool ?? false }
        let art = i[kDADiskDescriptionDeviceProtocolKey] as? String ?? ""
        let bytes = i[kDADiskDescriptionMediaSizeKey] as? Int ?? 0
        return ja(kDADiskDescriptionMediaWholeKey) && ja(kDADiskDescriptionMediaRemovableKey) && ja(kDADiskDescriptionMediaWritableKey)
            && (3_000_000_000...256_000_000_000).contains(bytes)
            && (art == "Secure Digital" || art == "USB" && !(i[kDADiskDescriptionDeviceInternalKey] as? Bool ?? true))
    }

    private func ordne() {
        liste = alle.filter { Self.istKarte($0.value) }.map { id, i in
            let teile = alle.filter { $0.key.hasPrefix(id + "s") || $0.key == id }.compactMap { $0.value[kDADiskDescriptionVolumeNameKey] as? String }
            let geraet = [kDADiskDescriptionDeviceVendorKey, kDADiskDescriptionDeviceModelKey].compactMap { (i[$0] as? String)?.trimmingCharacters(in: .whitespaces) }
            return Karte(id: id, name: geraet.filter { !$0.isEmpty }.joined(separator: " "), bytes: i[kDADiskDescriptionMediaSizeKey] as? Int ?? 0, inhalt: teile.sorted())
        }.sorted { $0.id.localizedStandardCompare($1.id) == .orderedAscending }
    }

    /// Haengt alle Teile der Karte aus und haelt sie bis `freigeben` ausgehaengt.
    @MainActor func sperren(_ id: String) async throws {
        gesperrt = id
        do { try await rufe(id) { DADiskUnmount($0, DADiskUnmountOptions(kDADiskUnmountOptionWhole), $1, $2) } } catch {
            gesperrt = nil
            throw Fehler(L("Die Karte ist noch in Benutzung. Schließe Fenster und Programme, die darauf zugreifen, und versuche es noch einmal.", "The card is still in use. Close windows and programs that access it and try again."))
        }
    }

    @MainActor func freigeben() { gesperrt = nil }

    @MainActor func auswerfen(_ id: String) async throws {
        try await rufe(id) { DADiskEject($0, DADiskEjectOptions(kDADiskEjectOptionDefault), $1, $2) }
    }

    private final class Antwort { let c: CheckedContinuation<Void, Error>; init(_ c: CheckedContinuation<Void, Error>) { self.c = c } }

    @MainActor private func rufe(_ id: String, _ was: (DADisk, @escaping DADiskUnmountCallback, UnsafeMutableRawPointer) -> Void) async throws {
        guard let disk = DADiskCreateFromBSDName(nil, session, id) else { throw Fehler(L("Die Karte ist nicht mehr da.", "The card is gone.")) }
        try await withCheckedThrowingContinuation { (c: CheckedContinuation<Void, Error>) in
            was(disk, { _, absage, k in
                let a = Unmanaged<Antwort>.fromOpaque(k!).takeRetainedValue()
                if let absage { a.c.resume(throwing: Fehler(L("macOS lehnt ab", "macOS refused") + " (\(String(DADissenterGetStatus(absage), radix: 16))).")) } else { a.c.resume() }
            }, Unmanaged.passRetained(Antwort(c)).toOpaque())
        }
    }
}
