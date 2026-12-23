#!/bin/bash
# Sichert alle Partitionen des Frameo-Rahmens (Partitionen nur lesend) plus den Inhalt von /data.
# "su 0" veraendert Binaerdaten auf stdout, deshalb Umweg ueber eine Datei in /data/local/tmp.
set -u
DIR="$(cd "$(dirname "$0")/.." && pwd)"
OUT="$DIR/backup/$(date +%Y%m%d-%H%M%S)"; mkdir -p "$OUT"; chmod 700 "$DIR/backup" "$OUT"; cd "$OUT" || exit 1
T=/data/local/tmp/fw; ERR=0
sh_() { adb shell "$@" </dev/null | tr -d '\r'; }
mac() { shasum -a 256 "$1" | cut -c1-64; }
dev() { sh_ "su 0 sha256sum $1" | cut -c1-64; }
[ "$(sh_ getprop ro.product.model)" = RAM ] || { echo "Rahmen nicht verbunden"; exit 1; }
trap 'adb shell "su 0 rm -rf $T" </dev/null' EXIT
sh_ getprop > getprop.txt
sh_ 'su 0 cat /proc/partitions; su 0 ls -l /dev/block/by-name/; for i in 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15 16; do p=/sys/block/rknand0/rknand0p$i; echo "p$i start=$(su 0 cat $p/start) size=$(su 0 cat $p/size)"; done; su 0 cat /proc/cmdline' > partitions.txt
sh_ "sync; mkdir -p $T"
save() { # name quelle dd-optionen
  local n=$1 src=$2 m d
  sh_ "su 0 dd if=$src of=$T/$n.img bs=${3:-1048576} ${4:-} 2>/dev/null; su 0 chmod 644 $T/$n.img" >/dev/null
  dev "$T/$n.img" > ".$n.dev" &
  adb pull "$T/$n.img" "$n.img" >/dev/null </dev/null; wait
  m=$(mac "$n.img"); d=$(cat ".$n.dev"); rm ".$n.dev"
  sh_ "su 0 rm $T/$n.img"
  if [ -n "$d" ] && [ "$m" = "$d" ]; then echo "$n OK $(stat -f %z "$n.img")"; echo "$m  $n.img" >> SHA256SUMS; else echo "$n FEHLER"; ERR=1; fi
}
save vor-p1 /dev/block/rknand0 512 "count=$(awk '/^p1 /{sub("start=","",$2);print $2}' partitions.txt)"
for x in uboot:1 trust:2 misc:3 resource:4 kernel:5 boot:6 recovery:7 backup:8 security:9 cache:10 system:11 metadata:12 vendor:13 oem:14 frp:15; do save "${x%%:*}" "/dev/block/rknand0p${x##*:}"; done
# Groessen gegen die Partitionstabelle, danach zweiter Lesevorgang direkt von der Partition
for x in uboot:1 trust:2 misc:3 resource:4 kernel:5 boot:6 recovery:7 backup:8 security:9 cache:10 system:11 metadata:12 vendor:13 oem:14 frp:15; do
  n=${x%%:*}; i=${x##*:}
  s=$(awk -v p="p$i" '$1==p{sub("size=","",$3);print $3*512}' partitions.txt)
  [ "$(stat -f %z "$n.img")" = "$s" ] || { echo "$n GROESSE FALSCH"; ERR=1; }
  [ "$(dev "/dev/block/rknand0p$i")" = "$(awk -v f="$n.img" '$2==f{print $1}' SHA256SUMS)" ] && echo "$n = Partition" || echo "$n weicht von Partition ab"
done
sh_ "su 0 tar -czf $T/data.tar.gz --exclude=data/local/tmp -C / data 2>/dev/null; su 0 chmod 644 $T/data.tar.gz" >/dev/null
adb pull "$T/data.tar.gz" . >/dev/null </dev/null
if gzip -t data.tar.gz; then echo "$(mac data.tar.gz)  data.tar.gz" >> SHA256SUMS; echo "data.tar.gz OK, $(tar -tzf data.tar.gz | wc -l | tr -d ' ') Eintraege"; else echo "data.tar.gz FEHLER"; ERR=1; fi
du -sh .; echo "FERTIG Fehler=$ERR $OUT"; exit $ERR
