# Beschreibt eine virtuelle Festplatte mit mehreren eingehaengten Partitionen und vergleicht sie mit dem Abbild. Braucht Administratorrechte.
$ErrorActionPreference = 'Stop'
$exe = (Resolve-Path "$PSScriptRoot/../bin/Release/net48/Panel-Karte-Windows.exe").Path
$t = Join-Path $env:RUNNER_TEMP 'karte'; New-Item -ItemType Directory -Force $t | Out-Null
$bytes = [byte[]]::new(20MB); [Random]::new(1).NextBytes($bytes)
[IO.File]::WriteAllBytes("$t/a.img", $bytes)
$offset = 9MB
@{ version = '1.0'; bytes = $bytes.Length; sha256 = (Get-FileHash "$t/a.img" -Algorithm SHA256).Hash.ToLower(); modusOffset = $offset } | ConvertTo-Json | Set-Content "$t/a.json"

$vhd = [IO.Path]::GetFullPath("$t/karte.vhd") # diskpart nimmt nur einen vollen Pfad mit Backslash
"create vdisk file=`"$vhd`" maximum=200 type=fixed`nselect vdisk file=`"$vhd`"`nattach vdisk" | diskpart | Out-Host
$disk = Get-Disk | Where-Object { $_.Location -eq $vhd } | Select-Object -First 1
if (-not $disk) { throw 'Virtuelle Festplatte nicht gefunden' }
Initialize-Disk -Number $disk.Number -PartitionStyle GPT
foreach ($groesse in 60MB, 60MB) { New-Partition -DiskNumber $disk.Number -Size $groesse -AssignDriveLetter | Format-Volume -FileSystem FAT32 | Out-Null }

$p = Start-Process $exe -ArgumentList '--probe', "$t/a.img", $disk.Number, 'test', "$t/protokoll.txt" -Wait -PassThru
Get-Content "$t/protokoll.txt" | Out-Host
if ($p.ExitCode -ne 0) { throw 'Beschreiben fehlgeschlagen' }
"select vdisk file=`"$vhd`"`ndetach vdisk" | diskpart | Out-Host

$soll = $bytes.Clone(); [Text.Encoding]::ASCII.GetBytes("test        `n").CopyTo($soll, $offset)
$f = [IO.File]::OpenRead($vhd); $ist = [byte[]]::new($soll.Length); $f.ReadExactly($ist, 0, $ist.Length); $f.Dispose()
# Beim Aushaengen darf Windows nichts veraendert haben
if (-not [Linq.Enumerable]::SequenceEqual([byte[]]$soll, [byte[]]$ist)) { throw 'Inhalt der Karte weicht vom Abbild ab' }
'Karte stimmt mit dem Abbild überein'
Start-Process $exe -ArgumentList '--bild', "$PWD/fenster.png" -Wait
