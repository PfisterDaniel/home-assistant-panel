using System;
using System.Globalization;
using System.IO;
using System.IO.Compression;
using System.Linq;
using System.Net.Http;
using System.Runtime.Serialization;
using System.Runtime.Serialization.Json;
using System.Threading;
using System.Threading.Tasks;

namespace PanelKarte
{
    static class Sprache
    {
        static readonly bool Deutsch = CultureInfo.CurrentUICulture.TwoLetterISOLanguageName == "de";
        public static string L(string de, string en) => Deutsch ? de : en;
    }

    /// <summary>Meldung, die dem Nutzer so angezeigt wird.</summary>
    class Fehler : Exception { public Fehler(string text) : base(text) { } }

    /// <summary>Pruefsumme des Abbilds falsch. Ein geladenes Abbild wird dann verworfen.</summary>
    class AbbildDefekt : Fehler
    {
        public AbbildDefekt() : base(Sprache.L("Das Abbild ist beschädigt. Bitte noch einmal starten, es wird dann neu geladen.",
            "The image is damaged. Please start again, it will be downloaded once more.")) { }
    }

    [DataContract] class Angaben
    {
        [DataMember(Name = "version")] public string Version;
        [DataMember(Name = "bytes")] public long Bytes;
        [DataMember(Name = "sha256")] public string Sha256;
        [DataMember(Name = "modusOffset")] public long ModusOffset;
        [DataMember(Name = "gzBytes")] public long GzBytes;

        public static Angaben Lies(byte[] json)
        {
            try
            {
                var a = (Angaben)new DataContractJsonSerializer(typeof(Angaben)).ReadObject(new MemoryStream(json));
                if (a.Version != null && a.Bytes > 0 && a.Bytes % 512 == 0 && a.Sha256?.Length == 64 && a.Sha256.All(Uri.IsHexDigit)) return a;
            }
            catch (SerializationException) { }
            throw new Fehler(Sprache.L("Die Angaben zur Firmware sind unlesbar.", "The firmware description is unreadable."));
        }
    }

    /// <summary>Kartenabbild mit den Angaben aus der JSON-Datei daneben.</summary>
    class Abbild
    {
        public readonly string Pfad;
        public readonly Angaben Angaben;

        public Abbild(string pfad)
        {
            Pfad = pfad;
            var json = Path.ChangeExtension(pfad, ".json");
            if (!File.Exists(json)) throw new Fehler(Sprache.L("Neben dem Abbild fehlt die Datei mit den Angaben (.json).", "The description file (.json) next to the image is missing."));
            Angaben = Angaben.Lies(File.ReadAllBytes(json));
            if (!File.Exists(pfad) || new FileInfo(pfad).Length != Angaben.Bytes) throw new Fehler(Sprache.L("Das Abbild ist unvollständig.", "The image is incomplete."));
        }
    }

    /// <summary>Neueste Firmware aus den GitHub-Releases holen und entpackt aufheben.</summary>
    class Firmware
    {
        public const string Repo = "PfisterDaniel/home-assistant-panel";
        /// <summary>Zum Testen ueber die Umgebungsvariable PANEL_QUELLE umstellbar.</summary>
        static readonly string Basis = Environment.GetEnvironmentVariable("PANEL_QUELLE") ?? $"https://github.com/{Repo}/releases/latest/download";
        public static readonly string Ordner = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "PanelKarte");
        static readonly HttpClient Netz = NeuesNetz();

        public Angaben Angaben { get; private set; }
        byte[] json;
        /// <summary>Der Name enthaelt die Pruefsumme: Gleiche Nummer mit anderem Inhalt wird neu geladen.</summary>
        public string Datei => Path.Combine(Ordner, "panel-firmware-" + Angaben.Sha256.Substring(0, 16) + ".img");
        public bool Vorhanden { get { try { new Abbild(Datei); return true; } catch (Exception e) when (e is Fehler || e is IOException) { return false; } } }

        static HttpClient NeuesNetz()
        {
            var n = new HttpClient { Timeout = Timeout.InfiniteTimeSpan };
            n.DefaultRequestHeaders.UserAgent.ParseAdd("Panel-Card-Builder");
            return n;
        }

        static async Task<HttpResponseMessage> Frage(string name, CancellationToken stop)
        {
            HttpResponseMessage r;
            using (var frist = CancellationTokenSource.CreateLinkedTokenSource(stop))
            {
                frist.CancelAfter(TimeSpan.FromSeconds(30)); // nur bis zu den Kopfzeilen
                try { r = await Netz.GetAsync(Basis + "/" + name, HttpCompletionOption.ResponseHeadersRead, frist.Token).ConfigureAwait(false); }
                catch (Exception e) when (e is HttpRequestException || e is OperationCanceledException && !stop.IsCancellationRequested)
                { throw new Fehler(Sprache.L("GitHub ist nicht erreichbar.", "GitHub cannot be reached.")); }
            }
            if (r.IsSuccessStatusCode) return r;
            var code = (int)r.StatusCode;
            r.Dispose();
            throw new Fehler(code == 404 ? Sprache.L("Auf GitHub gibt es noch keine Firmware.", "There is no firmware on GitHub yet.")
                : Sprache.L($"GitHub antwortet mit Fehler {code}.", $"GitHub returned error {code}."));
        }

        public static async Task<Firmware> Suche()
        {
            using (var r = await Frage("panel-firmware.json", CancellationToken.None).ConfigureAwait(false))
            {
                var daten = await r.Content.ReadAsByteArrayAsync().ConfigureAwait(false);
                return new Firmware { Angaben = Angaben.Lies(daten), json = daten };
            }
        }

        /// <summary>Frueher geladene Firmware, falls GitHub nicht erreichbar ist.</summary>
        public static Abbild Alt()
        {
            if (!Directory.Exists(Ordner)) return null;
            foreach (var p in Directory.GetFiles(Ordner, "panel-firmware*.img")) try { return new Abbild(p); } catch (Fehler) { }
            return null;
        }

        /// <summary>Laedt und entpackt in einem Zug. melde bekommt die geladenen Bytes.</summary>
        public async Task Hole(Action<long> melde, CancellationToken stop)
        {
            Directory.CreateDirectory(Ordner);
            foreach (var alt in Directory.GetFiles(Ordner, "panel-firmware*")) File.Delete(alt); // nur eine Fassung aufheben, sie ist ueber 2 GB gross
            if (new DriveInfo(Path.GetPathRoot(Path.GetFullPath(Ordner))).AvailableFreeSpace < Angaben.Bytes)
                throw new Fehler(Sprache.L("Auf dem PC ist zu wenig Speicher frei, nötig sind etwa 3 GB.", "Not enough free disk space on this PC, about 3 GB are needed."));
            var teil = Datei + ".teil";
            try
            {
                using (var r = await Frage("panel-firmware.img.gz", stop).ConfigureAwait(false))
                using (var netz = new Zaehler(await r.Content.ReadAsStreamAsync().ConfigureAwait(false), melde))
                using (stop.Register(r.Dispose)) // bricht auch ein haengendes Lesen ab
                using (var auf = new GZipStream(netz, CompressionMode.Decompress))
                using (var ziel = File.Create(teil))
                    await auf.CopyToAsync(ziel, 1 << 20, stop).ConfigureAwait(false);
            }
            catch (Exception e) when (!(e is Fehler))
            {
                File.Delete(teil);
                stop.ThrowIfCancellationRequested();
                if (e is InvalidDataException || e is IOException || e is HttpRequestException || e is ObjectDisposedException)
                    throw new Fehler(Sprache.L("Der Download wurde unterbrochen. Bitte noch einmal versuchen.", "The download was interrupted. Please try again.") + "\n" + e.Message);
                throw;
            }
            // Den Inhalt prueft das Beschreiben ueber SHA-256, hier genuegt die Laenge
            if (new FileInfo(teil).Length != Angaben.Bytes)
            {
                File.Delete(teil);
                throw new Fehler(Sprache.L("Der Download ist beschädigt. Bitte noch einmal versuchen.", "The download is damaged. Please try again."));
            }
            File.WriteAllBytes(Path.ChangeExtension(Datei, ".json"), json);
            File.Move(teil, Datei);
        }

        /// <summary>Zaehlt gelesene Bytes fuer die Anzeige.</summary>
        class Zaehler : Stream
        {
            readonly Stream s; readonly Action<long> melde; long n;
            public Zaehler(Stream s, Action<long> melde) { this.s = s; this.melde = melde; }
            public override int Read(byte[] b, int ab, int anzahl) { var r = s.Read(b, ab, anzahl); melde(n += r); return r; }
            public override async Task<int> ReadAsync(byte[] b, int ab, int anzahl, CancellationToken c) { var r = await s.ReadAsync(b, ab, anzahl, c).ConfigureAwait(false); melde(n += r); return r; }
            public override bool CanRead => true;
            public override bool CanSeek => false;
            public override bool CanWrite => false;
            public override long Length => throw new NotSupportedException();
            public override long Position { get => n; set => throw new NotSupportedException(); }
            public override void Flush() { }
            public override long Seek(long o, SeekOrigin w) => throw new NotSupportedException();
            public override void SetLength(long l) => throw new NotSupportedException();
            public override void Write(byte[] b, int ab, int anzahl) => throw new NotSupportedException();
            protected override void Dispose(bool d) { if (d) s.Dispose(); base.Dispose(d); }
        }
    }
}
