using System;
using System.IO;
using System.Linq;
using System.Security.Cryptography;
using System.Text;
using System.Threading;

namespace PanelKarte
{
    /// <summary>Schreibt das Abbild und liest es vollstaendig zurueck.</summary>
    static class Schreiben
    {
        const int Block = 4 << 20;

        /// <param name="test">true: Karte prueft den Rahmen nur, false: sie installiert</param>
        /// <param name="melde">Abschnitt (0 schreiben, 1 pruefen) und Bytes</param>
        public static void Ausfuehren(Abbild abbild, bool test, Stream karte, Action<int, long> melde, CancellationToken stop)
        {
            var modus = Encoding.ASCII.GetBytes((test ? "test" : "installieren").PadRight(12) + "\n"); // so lang wie der Eintrag im Abbild
            long gesamt = abbild.Angaben.Bytes, platz = abbild.Angaben.ModusOffset;
            var puffer = new byte[Block];
            byte[] sollSumme;

            void Lies(Stream s, long ab, int n, string wer)
            {
                try
                {
                    s.Position = ab;
                    for (int da = 0, r; da < n; da += r)
                        if ((r = s.Read(puffer, da, n - da)) == 0) throw new EndOfStreamException(Sprache.L("zu kurz", "too short"));
                }
                catch (IOException e) { throw new Fehler(Sprache.L($"{wer} lässt sich nicht lesen", $"{wer} cannot be read") + $" ({e.Message})."); }
            }
            void Schreib(long ab, int n)
            {
                try { karte.Position = ab; karte.Write(puffer, 0, n); }
                catch (Exception e) when (e is IOException || e is UnauthorizedAccessException)
                { throw new Fehler(Sprache.L("Die Karte nimmt keine Daten an. Ist sie schreibgeschützt oder defekt?", "The card does not accept data. Is it write-protected or defective?") + $" ({e.Message})"); }
            }
            void StelleModus(long ab, int n)
            {
                for (var i = 0; i < modus.Length; i++)
                    if (platz + i >= ab && platz + i < ab + n) puffer[platz + i - ab] = modus[i];
            }

            using (var quelle = File.OpenRead(abbild.Pfad))
            using (var original = SHA256.Create())
            using (var soll = SHA256.Create())
            {
                var bild = Sprache.L("Das Abbild", "The image");
                // Der Anfang mit der Startkennung kommt zuletzt: Eine halb beschriebene Karte startet nicht.
                var kopf = (int)Math.Min(Block, gesamt);
                Schreib(0, kopf);
                for (long ab = 0; ab < gesamt;)
                {
                    stop.ThrowIfCancellationRequested();
                    var n = (int)Math.Min(Block, gesamt - ab);
                    Lies(quelle, ab, n, bild);
                    original.TransformBlock(puffer, 0, n, null, 0);
                    StelleModus(ab, n);
                    soll.TransformBlock(puffer, 0, n, null, 0);
                    if (ab > 0) Schreib(ab, n);
                    melde(0, ab += n);
                }
                original.TransformFinalBlock(puffer, 0, 0);
                soll.TransformFinalBlock(puffer, 0, 0);
                sollSumme = soll.Hash;
                if (!string.Equals(BitConverter.ToString(original.Hash).Replace("-", ""), abbild.Angaben.Sha256, StringComparison.OrdinalIgnoreCase)) throw new AbbildDefekt();
                Lies(quelle, 0, kopf, bild);
                StelleModus(0, kopf);
                Schreib(0, kopf);
                karte.Flush();
            }

            using (var ist = SHA256.Create())
            {
                for (long ab = 0; ab < gesamt;)
                {
                    stop.ThrowIfCancellationRequested();
                    var n = (int)Math.Min(Block, gesamt - ab);
                    Lies(karte, ab, n, Sprache.L("Die Karte", "The card"));
                    ist.TransformBlock(puffer, 0, n, null, 0);
                    melde(1, ab += n);
                }
                ist.TransformFinalBlock(puffer, 0, 0);
                if (!ist.Hash.SequenceEqual(sollSumme))
                    throw new Fehler(Sprache.L("Die Karte liefert andere Daten, als geschrieben wurden. Sie ist wahrscheinlich defekt, bitte nimm eine andere.",
                        "The card returns different data than was written. It is probably defective, please use another one."));
            }
        }
    }
}
