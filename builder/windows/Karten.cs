using System;
using System.Collections.Generic;
using System.ComponentModel;
using System.IO;
using System.Linq;
using System.Runtime.InteropServices;
using System.Text;
using System.Threading;
using Microsoft.Win32.SafeHandles;

namespace PanelKarte
{
    class Karte
    {
        public int Nummer;
        public string Name = "", Inhalt = "";
        public long Bytes;
        public string Pfad => @"\\.\PhysicalDrive" + Nummer;
        public string Beschreibung => $"{(Inhalt != "" ? Inhalt : Name)}, {Bytes / 1e9:0.#} GB (" + Sprache.L("Datenträger", "disk") + $" {Nummer})";
        public override string ToString() => Beschreibung;
        public bool Gleich(Karte k) => k != null && k.Nummer == Nummer && k.Bytes == Bytes && k.Name == Name;
    }

    /// <summary>Speicherkarten finden, sperren und roh oeffnen.</summary>
    static class Laufwerke
    {
        const uint LESEN = 0x80000000, SCHREIBEN = 0x40000000, TEILEN = 3, VORHANDEN = 3, DURCHSCHREIBEN = 0x80000000;
        const uint IOCTL_STORAGE_QUERY_PROPERTY = 0x2D1400, IOCTL_STORAGE_GET_DEVICE_NUMBER = 0x2D1080, IOCTL_DISK_GET_DRIVE_GEOMETRY_EX = 0x700A0,
            IOCTL_DISK_IS_WRITABLE = 0x70024, IOCTL_DISK_UPDATE_PROPERTIES = 0x70140, IOCTL_STORAGE_EJECT_MEDIA = 0x2D4808,
            FSCTL_LOCK_VOLUME = 0x90018, FSCTL_DISMOUNT_VOLUME = 0x90020;
        const int BUS_USB = 7, BUS_SD = 12, BUS_MMC = 13;

        [DllImport("kernel32", CharSet = CharSet.Unicode, SetLastError = true)]
        static extern SafeFileHandle CreateFile(string name, uint zugriff, uint teilen, IntPtr sicherheit, uint art, uint flags, IntPtr vorlage);
        [DllImport("kernel32", SetLastError = true)]
        static extern bool DeviceIoControl(SafeFileHandle h, uint code, byte[] rein, int nRein, byte[] raus, int nRaus, out int n, IntPtr o);
        [DllImport("kernel32", CharSet = CharSet.Unicode, SetLastError = true)]
        static extern IntPtr FindFirstVolume(StringBuilder name, int n);
        [DllImport("kernel32", CharSet = CharSet.Unicode, SetLastError = true)]
        static extern bool FindNextVolume(IntPtr h, StringBuilder name, int n);
        [DllImport("kernel32")]
        static extern bool FindVolumeClose(IntPtr h);
        [DllImport("kernel32", CharSet = CharSet.Unicode, SetLastError = true)]
        static extern bool GetVolumePathNamesForVolumeName(string volume, char[] namen, int n, out int noetig);

        static SafeFileHandle Oeffne(string pfad, uint zugriff, uint flags = 0) => CreateFile(pfad, zugriff, TEILEN, IntPtr.Zero, VORHANDEN, flags, IntPtr.Zero);
        static byte[] Frage(SafeFileHandle h, uint code, byte[] rein, int n)
        {
            var raus = new byte[n];
            return DeviceIoControl(h, code, rein, rein?.Length ?? 0, raus, n, out _, IntPtr.Zero) ? raus : null;
        }

        /// <summary>Alle Volumes mit der Nummer ihres Datentraegers.</summary>
        static List<(string Volume, int Nummer)> Volumes()
        {
            var alle = new List<(string, int)>();
            var name = new StringBuilder(260);
            var suche = FindFirstVolume(name, name.Capacity);
            if (suche == new IntPtr(-1)) return alle;
            try
            {
                do
                {
                    using (var h = Oeffne(name.ToString().TrimEnd('\\'), 0))
                    {
                        var nr = h.IsInvalid ? null : Frage(h, IOCTL_STORAGE_GET_DEVICE_NUMBER, null, 12);
                        if (nr != null && BitConverter.ToInt32(nr, 0) == 7) alle.Add((name.ToString(), BitConverter.ToInt32(nr, 4))); // 7 = FILE_DEVICE_DISK
                    }
                } while (FindNextVolume(suche, name, name.Capacity));
            }
            finally { FindVolumeClose(suche); }
            return alle;
        }

        static string Bezeichnung(string volume)
        {
            var puffer = new char[1024];
            if (!GetVolumePathNamesForVolumeName(volume, puffer, puffer.Length, out _)) return null;
            var weg = new string(puffer).Split('\0')[0];
            if (weg == "") return null;
            try { var d = new DriveInfo(weg); return d.IsReady && d.VolumeLabel != "" ? $"{d.VolumeLabel} ({weg.TrimEnd('\\')})" : weg.TrimEnd('\\'); }
            catch (Exception e) when (e is IOException || e is UnauthorizedAccessException || e is ArgumentException) { return weg.TrimEnd('\\'); }
        }

        /// <summary>Nur beschreibbare Wechselmedien von 3 bis 256 GB an USB oder im SD-Schacht, nie der Datentraeger mit Windows.</summary>
        public static List<Karte> Suche()
        {
            var volumes = Volumes();
            var gefunden = new List<Karte>();
            for (var i = 0; i < 64; i++)
                using (var h = Oeffne(@"\\.\PhysicalDrive" + i, 0))
                {
                    if (h.IsInvalid) continue;
                    var e = Frage(h, IOCTL_STORAGE_QUERY_PROPERTY, new byte[12], 1024); // STORAGE_DEVICE_DESCRIPTOR
                    if (e == null) continue;
                    int bus = BitConverter.ToInt32(e, 28);
                    if (bus != BUS_SD && bus != BUS_MMC && !(bus == BUS_USB && e[10] != 0)) continue;
                    var g = Frage(h, IOCTL_DISK_GET_DRIVE_GEOMETRY_EX, null, 256);
                    if (g == null) continue; // Leser ohne Karte
                    var bytes = BitConverter.ToInt64(g, 24);
                    if (bytes < 3_000_000_000 || bytes > 256_000_000_000) continue;
                    var teile = volumes.Where(v => v.Nummer == i).Select(v => Bezeichnung(v.Volume)).Where(t => t != null).ToList();
                    var windows = Path.GetPathRoot(Environment.SystemDirectory).TrimEnd('\\');
                    if (teile.Any(t => t == windows || t.EndsWith($"({windows})"))) continue;
                    string Text(int ab) { var o = BitConverter.ToInt32(e, ab); return o <= 0 || o >= e.Length ? "" : Encoding.ASCII.GetString(e, o, e.Length - o).Split('\0')[0].Trim(); }
                    gefunden.Add(new Karte { Nummer = i, Bytes = bytes, Name = (Text(12) + " " + Text(16)).Trim(), Inhalt = string.Join(", ", teile) });
                }
            return gefunden;
        }

        /// <summary>Karte mit gesperrten Volumes. Solange sie offen ist, kommt Windows nicht dazwischen.</summary>
        public sealed class Offen : IDisposable
        {
            readonly List<SafeFileHandle> gesperrt = new List<SafeFileHandle>();
            readonly SafeFileHandle geraet;
            public readonly FileStream Strom;

            public Offen(int nummer)
            {
                try
                {
                    foreach (var v in Volumes().Where(v => v.Nummer == nummer))
                    {
                        var h = Oeffne(v.Volume.TrimEnd('\\'), LESEN | SCHREIBEN);
                        gesperrt.Add(h);
                        if (h.IsInvalid) throw new Fehler(Sprache.L("Windows gibt die Karte nicht frei", "Windows does not release the card") + $" ({Grund()}).");
                        for (var versuch = 0; Frage(h, FSCTL_LOCK_VOLUME, null, 0) == null; versuch++)
                        {
                            if (versuch == 20) throw new Fehler(Sprache.L("Die Karte ist noch in Benutzung. Schließe Fenster und Programme, die darauf zugreifen, und versuche es noch einmal.",
                                "The card is still in use. Close windows and programs that access it and try again."));
                            Thread.Sleep(250);
                        }
                        if (Frage(h, FSCTL_DISMOUNT_VOLUME, null, 0) == null) throw new Fehler(Sprache.L("Windows gibt die Karte nicht frei", "Windows does not release the card") + $" ({Grund()}).");
                    }
                    geraet = Oeffne(@"\\.\PhysicalDrive" + nummer, LESEN | SCHREIBEN, DURCHSCHREIBEN);
                    if (geraet.IsInvalid) throw new Fehler(Sprache.L("Die Karte ließ sich nicht öffnen", "The card could not be opened") + $" ({Grund()}).");
                    if (Frage(geraet, IOCTL_DISK_IS_WRITABLE, null, 0) == null) throw new Fehler(Sprache.L("Die Karte ist schreibgeschützt.", "The card is write-protected."));
                    Strom = new FileStream(geraet, FileAccess.ReadWrite, 1); // Puffer 1: jede Anfrage geht in ganzen Bloecken an das Geraet
                }
                catch { Dispose(); throw; }
            }

            static string Grund() => new Win32Exception(Marshal.GetLastWin32Error()).Message;

            /// <summary>Auswerfen, solange die Volumes noch gesperrt sind, sonst legt Windows eigene Dateien auf die Karte.</summary>
            public void Auswerfen()
            {
                if (Frage(geraet, IOCTL_STORAGE_EJECT_MEDIA, null, 0) == null) Frage(geraet, IOCTL_DISK_UPDATE_PROPERTIES, null, 0);
            }

            public void Dispose()
            {
                Strom?.Dispose();
                geraet?.Dispose();
                foreach (var h in gesperrt) h.Dispose();
            }
        }
    }
}
