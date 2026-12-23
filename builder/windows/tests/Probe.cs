using System;
using System.IO;
using System.IO.Compression;
using System.Linq;
using System.Net;
using System.Security.Cryptography;
using System.Text;
using System.Threading;
using System.Threading.Tasks;

namespace PanelKarte
{
    static class Probe
    {
        static int fehler;
        static void Ok(string name, bool gut) { if (!gut) fehler++; Console.WriteLine((gut ? "OK     " : "FEHLT  ") + name); }
        static string Wirft(Action a) { try { a(); return ""; } catch (AbbildDefekt) { return "defekt"; } catch (Fehler) { return "fehler"; } catch (OperationCanceledException) { return "abbruch"; } }

        static async Task<int> Main()
        {
            // Kleines Abbild, der Modus liegt absichtlich ueber einer Blockgrenze
            var bild = new byte[(9 << 20) + 512];
            new Random(1).NextBytes(bild);
            const int platz = (4 << 20) - 5;
            var web = new HttpListener();
            web.Prefixes.Add("http://127.0.0.1:18998/");
            web.Start();
            string Json(string sha) => $"{{\"version\":\"1.2.3\",\"bytes\":{bild.Length},\"sha256\":\"{sha}\",\"modusOffset\":{platz},\"gzBytes\":5}}";
            var summe = Convert.ToHexString(SHA256.HashData(bild)).ToLowerInvariant();
            byte[] json = Encoding.UTF8.GetBytes(Json(summe)), gz;
            using (var m = new MemoryStream()) { using (var g = new GZipStream(m, CompressionLevel.Fastest)) g.Write(bild); gz = m.ToArray(); }
            var halb = false;
            _ = Task.Run(async () =>
            {
                while (true)
                {
                    var c = await web.GetContextAsync();
                    var name = c.Request.Url!.AbsolutePath;
                    var d = name.EndsWith(".json") ? json : name.EndsWith(".gz") ? (halb ? gz.Take(gz.Length / 2).ToArray() : gz) : null;
                    if (d == null) c.Response.StatusCode = 404; else c.Response.OutputStream.Write(d);
                    c.Response.Close();
                }
            });

            if (Directory.Exists(Firmware.Ordner)) { Console.WriteLine("Es gibt schon geladene Firmware in " + Firmware.Ordner + ", Test beendet."); return 1; }
            try
            {
                var f = await Firmware.Suche();
                Ok("Angaben gelesen", f.Angaben.Version == "1.2.3" && !f.Vorhanden);
                halb = true;
                Ok("Halber Download wird erkannt", Wirft(() => f.Hole(_ => { }, default).GetAwaiter().GetResult()) == "fehler" && !f.Vorhanden && Directory.GetFiles(Firmware.Ordner).Length == 0);
                halb = false;
                long geladen = 0;
                await f.Hole(n => geladen = n, default);
                Ok("Geladen und entpackt", f.Vorhanden && geladen == gz.Length && File.ReadAllBytes(f.Datei).SequenceEqual(bild));
                Ok("Alte Firmware ohne Netz nutzbar", Firmware.Alt()?.Angaben.Version == "1.2.3");

                foreach (var test in new[] { true, false })
                {
                    var karte = new MemoryStream(new byte[12 << 20]);
                    Schreiben.Ausfuehren(new Abbild(f.Datei), test, karte, (_, _) => { }, default);
                    var soll = (byte[])bild.Clone();
                    Encoding.ASCII.GetBytes((test ? "test        " : "installieren") + "\n").CopyTo(soll, platz);
                    Ok("Karte geschrieben, Modus " + (test ? "test" : "installieren"), karte.ToArray().Take(bild.Length).SequenceEqual(soll));
                }
                var zuKlein = new MemoryStream(new byte[5 << 20], true);
                Ok("Zu kleine Karte", Wirft(() => { try { Schreiben.Ausfuehren(new Abbild(f.Datei), true, zuKlein, (_, _) => { }, default); } catch (NotSupportedException) { throw new Fehler("voll"); } }) == "fehler");
                Ok("Luegende Karte", Wirft(() => Schreiben.Ausfuehren(new Abbild(f.Datei), true, new Defekt(12 << 20), (_, _) => { }, default)) == "fehler");
                var halt = new CancellationTokenSource();
                var ab = new MemoryStream(new byte[12 << 20]);
                Ok("Abbruch, Kopf bleibt leer", Wirft(() => Schreiben.Ausfuehren(new Abbild(f.Datei), true, ab, (_, _) => halt.Cancel(), halt.Token)) == "abbruch" && ab.ToArray().Take(4 << 20).All(b => b == 0));
                File.WriteAllText(Path.ChangeExtension(f.Datei, ".json"), Json(new string('0', 64)));
                var k = new MemoryStream(new byte[12 << 20]);
                Ok("Beschaedigtes Abbild, Kopf bleibt leer", Wirft(() => Schreiben.Ausfuehren(new Abbild(f.Datei), true, k, (_, _) => { }, default)) == "defekt" && k.ToArray().Take(4 << 20).All(b => b == 0));
            }
            finally { Directory.Delete(Firmware.Ordner, true); }
            Console.WriteLine("Fehler: " + fehler);
            return fehler;
        }

        class Defekt : MemoryStream
        {
            public Defekt(int n) : base(new byte[n]) { }
            public override int Read(byte[] b, int ab, int n) { var r = base.Read(b, ab, n); if (r > 0) b[ab] ^= 1; return r; }
        }
    }
}
