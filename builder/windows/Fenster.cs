using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Linq;
using System.Runtime.InteropServices;
using System.Threading;
using System.Threading.Tasks;
using System.Windows.Forms;
using static PanelKarte.Sprache;

namespace PanelKarte
{
    class Fenster : Form
    {
        [DllImport("kernel32")] static extern uint SetThreadExecutionState(uint f);
        const int WM_DEVICECHANGE = 0x219;

        readonly Label fassung = Text_(""), hinweis = Text_(""), erklaerung = Text_(""), status = Text_(""), rest = Text_("");
        readonly ComboBox karten = new ComboBox { DropDownStyle = ComboBoxStyle.DropDownList, Dock = DockStyle.Fill };
        readonly RadioButton installieren = new RadioButton { Text = L("Installieren", "Install"), Checked = true, AutoSize = true };
        readonly RadioButton testen = new RadioButton { Text = L("Nur testen", "Test only"), AutoSize = true };
        readonly Button neueste = new Button { Text = L("Neueste", "Latest"), AutoSize = true }, datei = new Button { Text = L("Eigene Datei …", "Own file …"), AutoSize = true };
        readonly Button los = new Button { AutoSize = true, Anchor = AnchorStyles.Right, Padding = new Padding(8, 3, 8, 3) };
        readonly ProgressBar balken = new ProgressBar { Dock = DockStyle.Fill, Maximum = 1000, Visible = false };
        readonly System.Windows.Forms.Timer verzug = new System.Windows.Forms.Timer { Interval = 700 };

        Abbild abbild; Firmware firmware; CancellationTokenSource stop; bool sucht;

        static Label Text_(string t) => new Label { Text = t, AutoSize = true, MaximumSize = new Size(430, 0), Margin = new Padding(3, 6, 3, 3) };

        public Fenster()
        {
            Text = "Panel Karte";
            Font = SystemFonts.MessageBoxFont;
            AutoScaleMode = AutoScaleMode.Dpi;
            AutoScaleDimensions = new SizeF(96, 96);
            FormBorderStyle = FormBorderStyle.FixedSingle;
            MaximizeBox = false;
            StartPosition = FormStartPosition.CenterScreen;
            try { Icon = Icon.ExtractAssociatedIcon(Application.ExecutablePath); } catch (Exception e) when (e is ArgumentException || e is IOException) { }

            var t = new TableLayoutPanel { ColumnCount = 2, AutoSize = true, AutoSizeMode = AutoSizeMode.GrowAndShrink, Padding = new Padding(16), Location = Point.Empty };
            t.ColumnStyles.Add(new ColumnStyle(SizeType.AutoSize));
            t.ColumnStyles.Add(new ColumnStyle(SizeType.Absolute, 440));
            void Zeile(string name, Control c) { t.Controls.Add(Text_(name)); t.Controls.Add(c); }
            void Breit(Control c) { t.Controls.Add(c); t.SetColumnSpan(c, 2); }
            FlowLayoutPanel Reihe(params Control[] c) { var p = new FlowLayoutPanel { AutoSize = true, WrapContents = false, Margin = Padding.Empty }; p.Controls.AddRange(c); return p; }

            var titel = Text_("Home Assistant Panel");
            titel.Font = new Font(Font.FontFamily, Font.Size * 1.6f, FontStyle.Bold);
            Breit(titel);
            Breit(Text_(L("Installationskarte erstellen", "Create installation card")));
            hinweis.ForeColor = Color.Firebrick;
            Zeile("Firmware", fassung);
            Zeile("", hinweis);
            Zeile("", Reihe(neueste, datei));
            Zeile(L("Speicherkarte", "SD card"), karten);
            Zeile(L("Verwendung", "Purpose"), Reihe(installieren, testen));
            erklaerung.MinimumSize = new Size(0, 34);
            Zeile("", erklaerung);
            status.MaximumSize = rest.MaximumSize = new Size(560, 0);
            status.MinimumSize = new Size(0, 50);
            Breit(status);
            Breit(balken);
            Breit(rest);
            Breit(los);
            Controls.Add(t);
            AutoSize = true;
            AutoSizeMode = AutoSizeMode.GrowAndShrink;
            AcceptButton = los;

            neueste.Click += async (s, e) => await Suche();
            datei.Click += (s, e) => Waehle();
            installieren.CheckedChanged += (s, e) => Zeige();
            karten.SelectedIndexChanged += (s, e) => Zeige();
            verzug.Tick += (s, e) => { verzug.Stop(); Kartenliste(); };
            los.Click += async (s, e) => { if (stop != null) stop.Cancel(); else await Starte(); };
            Load += async (s, e) => { Kartenliste(); await Suche(); };
            FormClosing += Schliessen;
            Melde(L("Die Karte braucht mindestens 4 GB. Nach dem Beschreiben wird sie vollständig geprüft und ausgeworfen.",
                "The card needs at least 4 GB. After writing it is fully verified and ejected."), SystemColors.GrayText);
            Zeige();
        }

        protected override void WndProc(ref Message m)
        {
            base.WndProc(ref m);
            if (m.Msg == WM_DEVICECHANGE && stop == null) { verzug.Stop(); verzug.Start(); } // Windows meldet mehrfach, kurz sammeln
        }

        void Kartenliste()
        {
            if (stop != null) return;
            var alt = karten.SelectedItem as Karte;
            List<Karte> neu;
            try { neu = Laufwerke.Suche(); } catch (Exception e) { Melde(e.Message, Color.Firebrick); return; }
            karten.Items.Clear();
            foreach (var k in neu) karten.Items.Add(k);
            if (neu.Count == 0) karten.Items.Add(L("Bitte Karte einstecken", "Please insert a card"));
            karten.SelectedIndex = Math.Max(0, neu.FindIndex(k => k.Gleich(alt)));
            Zeige();
        }

        void Zeige()
        {
            var frei = stop == null;
            foreach (Control c in new Control[] { neueste, datei, karten, installieren, testen }) c.Enabled = frei && !sucht;
            fassung.Text = abbild != null ? L($"Version {abbild.Angaben.Version} aus Datei", $"Version {abbild.Angaben.Version} from file")
                : firmware != null ? $"Version {firmware.Angaben.Version}, " + (firmware.Vorhanden ? L("bereits geladen", "already downloaded")
                    : L("wird geladen", "to be downloaded") + $" ({firmware.Angaben.GzBytes / 1e6:0} MB)")
                : sucht ? L("Suche auf GitHub …", "Searching GitHub …") : L("keine", "none");
            hinweis.Visible = hinweis.Text != "";
            erklaerung.Text = installieren.Checked
                ? L("Bespielt den Rahmen beim Einschalten ohne Rückfrage und löscht dessen Einstellungen.", "Flashes the frame at power-on without asking and erases its settings.")
                : L("Prüft nur, ob Rahmen und Karte zusammenpassen. Auf den Rahmen wird nichts geschrieben.", "Only checks whether frame and card match. Nothing is written to the frame.");
            los.Text = frei ? L("Karte beschreiben", "Write card") : L("Abbrechen", "Cancel");
            los.Enabled = !frei || karten.SelectedItem is Karte && (abbild != null || firmware != null);
        }

        void Melde(string text, Color farbe) { status.Text = text; status.ForeColor = farbe; }

        async Task Suche()
        {
            if (sucht || stop != null) return;
            (sucht, abbild, firmware, hinweis.Text) = (true, null, null, "");
            Zeige();
            try { firmware = await Firmware.Suche(); }
            catch (Exception e) { hinweis.Text = e.Message; abbild = Firmware.Alt(); }
            sucht = false;
            Zeige();
        }

        void Waehle()
        {
            using (var d = new OpenFileDialog { Filter = "panel-firmware.img|*.img", Title = L("Eigenes Abbild auswählen, die .json-Datei muss daneben liegen", "Choose your own image, with its .json file next to it") })
            {
                if (d.ShowDialog(this) != DialogResult.OK) return;
                try { abbild = new Abbild(d.FileName); hinweis.Text = ""; } catch (Fehler e) { abbild = null; hinweis.Text = e.Message; }
                Zeige();
            }
        }

        async Task Starte()
        {
            if (!(karten.SelectedItem is Karte karte)) return;
            if (MessageBox.Show(this, L($"Alles auf „{karte}“ wird unwiderruflich gelöscht.", $"Everything on “{karte}” will be erased permanently."),
                L("Karte löschen und beschreiben?", "Erase and write card?"), MessageBoxButtons.OKCancel, MessageBoxIcon.Warning, MessageBoxDefaultButton.Button2) != DialogResult.OK) return;
            var test = testen.Checked;
            var eigene = abbild != null;
            stop = new CancellationTokenSource();
            balken.Value = 0;
            balken.Visible = true;
            Zeige();
            SetThreadExecutionState(0x80000001); // waehrend der Arbeit nicht in den Ruhezustand
            try
            {
                var token = stop.Token;
                Abbild bild;
                if (eigene) bild = new Abbild(abbild.Pfad);
                else
                {
                    if (!firmware.Vorhanden)
                    {
                        var laden = Fortschritt(new[] { L($"Firmware {firmware.Angaben.Version} wird geladen", $"Downloading firmware {firmware.Angaben.Version}") }, Math.Max(1, firmware.Angaben.GzBytes));
                        await Task.Run(() => firmware.Hole(n => laden(0, n), token));
                    }
                    bild = new Abbild(firmware.Datei);
                }
                var schreiben = Fortschritt(new[] { L("Karte wird beschrieben", "Writing card"), L("Karte wird geprüft", "Verifying card") }, bild.Angaben.Bytes);
                Melde(L("Karte wird vorbereitet …", "Preparing card …"), SystemColors.ControlText);
                await Task.Run(() =>
                {
                    // Zwischen Auswahl und Schreiben koennte die Karte getauscht worden sein
                    if (!Laufwerke.Suche().Any(karte.Gleich)) throw new Fehler(L("Die Karte wurde gewechselt. Bitte noch einmal starten.", "The card was swapped. Please start again."));
                    using (var o = new Laufwerke.Offen(karte.Nummer))
                    {
                        Schreiben.Ausfuehren(bild, test, o.Strom, schreiben, token);
                        o.Auswerfen();
                    }
                });
                Melde(test ? L("Fertig. Die Testkarte ist geprüft und ausgeworfen.", "Done. The test card is verified and ejected.")
                    : L("Fertig. Die Karte ist geprüft und ausgeworfen. Nur in Rahmen stecken, die neu bespielt werden sollen.", "Done. The card is verified and ejected. Only insert it into frames you want to flash."), Color.ForestGreen);
            }
            catch (OperationCanceledException)
            {
                Melde(L("Abgebrochen. Falls das Schreiben schon begonnen hatte, ist die Karte noch nicht verwendbar.", "Cancelled. If writing had already started, the card is not usable yet."), Color.Firebrick);
            }
            catch (Exception e)
            {
                if (e is AbbildDefekt && !eigene) File.Delete(firmware.Datei);
                Melde(e.Message, Color.Firebrick);
            }
            finally
            {
                SetThreadExecutionState(0x80000000);
                stop.Dispose();
                stop = null;
                balken.Visible = false;
                rest.Text = "";
                Kartenliste();
                Zeige();
            }
        }

        /// <summary>Anzeige hoechstens viermal je Sekunde nachfuehren.</summary>
        Action<int, long> Fortschritt(string[] texte, long gesamt)
        {
            int zuletzt = -1; long gemeldet = 0; var uhr = Stopwatch.StartNew();
            return (abschnitt, n) =>
            {
                if (abschnitt != zuletzt) { zuletzt = abschnitt; uhr.Restart(); gemeldet = 0; }
                else if (uhr.ElapsedMilliseconds - gemeldet < 250) return;
                gemeldet = uhr.ElapsedMilliseconds;
                var s = uhr.Elapsed.TotalSeconds;
                var tempo = n / Math.Max(s, .001);
                var minuten = (int)Math.Ceiling((gesamt - n) / Math.Max(tempo, 1) / 60);
                BeginInvoke((Action)(() =>
                {
                    if (stop == null) return;
                    Melde(texte[abschnitt], SystemColors.ControlText);
                    balken.Value = (int)Math.Min(1000, n * 1000 / gesamt);
                    rest.Text = s < 5 ? "" : $"{tempo / 1e6:0.0} MB/s, " + L($"noch etwa {minuten} Min.", $"about {minuten} min left");
                }));
            };
        }

        void Schliessen(object s, FormClosingEventArgs e)
        {
            if (stop == null || e.CloseReason != CloseReason.UserClosing) return;
            e.Cancel = MessageBox.Show(this, L("Die Karte wird gerade beschrieben. Wenn du jetzt beendest, ist sie nicht verwendbar. Trotzdem beenden?",
                "The card is being written. If you quit now, it will not be usable. Quit anyway?"), Text, MessageBoxButtons.YesNo, MessageBoxIcon.Warning, MessageBoxDefaultButton.Button2) != DialogResult.Yes;
        }
    }

    static class Programm
    {
        [STAThread]
        static int Main(string[] arg)
        {
            // Probe ohne Oberflaeche fuer automatische Tests: --probe ABBILD DATENTRAEGERNUMMER test|installieren PROTOKOLL
            if (arg.Length == 5 && arg[0] == "--probe")
            {
                try
                {
                    using (var o = new Laufwerke.Offen(int.Parse(arg[2]))) Schreiben.Ausfuehren(new Abbild(arg[1]), arg[3] == "test", o.Strom, (_, __) => { }, CancellationToken.None);
                    File.WriteAllText(arg[4], "fertig");
                    return 0;
                }
                catch (Exception e) { File.WriteAllText(arg[4], e.ToString()); return 1; }
            }
            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);
            if (arg.Length == 2 && arg[0] == "--bild") // Fenster als PNG, zur Kontrolle der Oberflaeche
            {
                using (var f = new Fenster())
                {
                    f.Shown += async (s, e) => { await Task.Delay(4000); using (var b = new Bitmap(f.Width, f.Height)) { f.DrawToBitmap(b, new Rectangle(Point.Empty, f.Size)); b.Save(arg[1]); } f.Close(); };
                    Application.Run(f);
                }
                return 0;
            }
            Application.Run(new Fenster());
            return 0;
        }
    }
}
