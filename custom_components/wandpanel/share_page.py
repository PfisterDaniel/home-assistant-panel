"""Upload-Seite fuer Handys, ohne fremde Dateien. %NONCE% und %DATA% setzt share.py ein."""

PAGE = """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<meta name="color-scheme" content="light dark">
<title>Fotos senden / Send photos</title>
<style nonce="%NONCE%">
:root{--bg:#f3f5f7;--card:#fff;--text:#17212b;--soft:#5b6876;--line:#cfd6dd;--main:#0277a8;--error:#b3261e}
@media(prefers-color-scheme:dark){:root{--bg:#10151a;--card:#1b2229;--text:#eef2f5;--soft:#a3afba;--line:#3a4550;--main:#4fb8e6;--error:#ffb4ab}}
*{box-sizing:border-box}
[hidden]{display:none!important}
body{margin:0;background:var(--bg);color:var(--text);font:17px/1.45 system-ui,-apple-system,Roboto,sans-serif}
main{max-width:520px;margin:0 auto;padding:24px 16px calc(24px + env(safe-area-inset-bottom))}
h1{font-size:26px;line-height:1.2;margin:8px 0 4px;overflow-wrap:anywhere}
p{margin:4px 0 20px;color:var(--soft)}
label{display:block;margin:16px 0 6px;font-weight:600}
input[type=text],textarea{width:100%;font:inherit;color:inherit;background:var(--card);border:1px solid var(--line);border-radius:12px;padding:12px}
textarea{min-height:76px;resize:vertical}
button,.pick{display:block;width:100%;min-height:54px;border:0;border-radius:14px;font-family:inherit;font-size:18px;font-weight:600;line-height:1.2;padding:15px;text-align:center;cursor:pointer}
.pick{background:var(--card);color:var(--main);border:2px dashed var(--main);margin:0}
.pick:focus-within,button:focus-visible{outline:3px solid var(--main);outline-offset:3px}
.pick input{position:absolute;opacity:0;width:1px;height:1px}
button{background:var(--main);color:#fff;margin-top:20px}
@media(prefers-color-scheme:dark){button{color:#06222f}}
button:disabled{opacity:.45;cursor:default}
#thumbs{display:grid;grid-template-columns:repeat(auto-fill,minmax(92px,1fr));gap:8px;margin-top:12px}
#thumbs:empty{display:none}
#thumbs div{position:relative;aspect-ratio:1;border-radius:10px;overflow:hidden;background:var(--line)}
#thumbs img{width:100%;height:100%;object-fit:cover;display:block}
#thumbs .ok::after,#thumbs .bad::after{position:absolute;inset:auto 6px 6px auto;width:26px;height:26px;border-radius:50%;text-align:center;line-height:26px;font-weight:700;color:#fff}
#thumbs .ok::after{content:"\\2713";background:#1b7f3b}
#thumbs .bad::after{content:"!";background:#b3261e}
#status{margin:16px 0 0;min-height:1.5em;color:var(--text)}
#status.error{color:var(--error)}
</style>
</head>
<body>
<main>
<h1 id="title"></h1>
<p id="intro"></p>
<form id="form" hidden>
<label class="pick"><span id="picktext"></span><input id="file" type="file" accept="image/jpeg,image/png,image/webp,image/*" multiple></label>
<div id="thumbs"></div>
<div id="who" hidden><label for="name" id="namelabel"></label><input id="name" type="text" maxlength="40" autocomplete="name"></div>
<label for="caption" id="captionlabel"></label>
<textarea id="caption" maxlength="200"></textarea>
<button id="send" disabled></button>
</form>
<div id="status" role="status" aria-live="polite"></div>
</main>
<script nonce="%NONCE%">
const info = %DATA%;
const de = /^de/i.test(navigator.language || "");
const L = (d, e) => de ? d : e;
const $ = (id) => document.getElementById(id);
document.documentElement.lang = de ? "de" : "en";
const one = info.frames.length === 1 ? info.frames[0] : "";
const title = !info.valid ? L("Link nicht mehr gültig", "Link no longer valid") : one ? L(`Fotos an „${one}“ senden`, `Send photos to “${one}”`) : L("Fotos an die Bilderrahmen senden", "Send photos to the photo frames");
document.title = $("title").textContent = title;
$("intro").textContent = !info.valid ? L("Bitte lass dir einen neuen Link geben.", "Please ask for a new link.")
  : info.approve ? L("Deine Fotos erscheinen, sobald sie freigegeben sind.", "Your photos appear as soon as they are approved.")
  : L("Deine Fotos erscheinen kurz nach dem Senden auf dem Rahmen.", "Your photos appear on the frame shortly after sending.");
$("picktext").textContent = L("Fotos auswählen", "Choose photos");
$("namelabel").textContent = L("Dein Name (optional)", "Your name (optional)");
$("captionlabel").textContent = L("Gruß dazu (optional)", "Add a message (optional)");
$("form").hidden = !info.valid;
$("who").hidden = !info.guest;
const MAX = 30;
let files = [], busy = false;
const say = (text, error) => { $("status").textContent = text; $("status").className = error ? "error" : ""; };
const show = () => {
  const open = files.filter((f) => !f.done).length;
  $("send").textContent = open > 1 ? L(`${open} Fotos senden`, `Send ${open} photos`) : L("Foto senden", "Send photo");
  $("send").disabled = busy || !open;
  $("file").disabled = busy;
};
$("file").addEventListener("change", (e) => {
  files.forEach((f) => URL.revokeObjectURL(f.url));
  const chosen = [...e.target.files];
  e.target.value = "";
  files = chosen.slice(0, MAX).map((file) => {
    const box = document.createElement("div"), img = document.createElement("img"), url = URL.createObjectURL(file);
    img.alt = file.name;
    img.src = url;
    box.append(img);
    return { file, url, box };
  });
  $("thumbs").replaceChildren(...files.map((f) => f.box));
  say(chosen.length > MAX ? L(`Es gehen ${MAX} Fotos auf einmal, die übrigen bitte danach senden.`, `You can send ${MAX} photos at once, please send the others afterwards.`) : "");
  show();
});
/* Verkleinert im Browser: fuer HEIC und fuer Server, die grosse Dateien ablehnen. */
const shrink = async (url) => {
  const img = new Image();
  img.src = url;
  await img.decode();
  const k = Math.min(1, 2400 / Math.max(img.naturalWidth, img.naturalHeight));
  const c = document.createElement("canvas");
  c.width = Math.round(img.naturalWidth * k);
  c.height = Math.round(img.naturalHeight * k);
  c.getContext("2d").drawImage(img, 0, 0, c.width, c.height);
  return new Promise((ok, no) => c.toBlob((b) => b ? ok(b) : no(new Error("blob")), "image/jpeg", 0.88));
};
const post = async (blob, name) => {
  const body = new FormData();
  body.append("caption", $("caption").value);
  body.append("name", $("name").value);
  body.append("file", blob, name);
  const r = await fetch(location.pathname, { method: "POST", body });
  return r.status;
};
const upload = async (f) => {
  const known = /^image\\/(jpeg|png|webp)$/.test(f.file.type);
  let status = known ? await post(f.file, f.file.name).catch(() => 0) : 415;
  if (status === 0 || status === 413 || status === 415) {
    let small;
    try { small = await shrink(f.url); } catch (_) { return 415; }
    status = await post(small, f.file.name.replace(/\\.[^.]*$/, "") + ".jpg").catch(() => 0);
  }
  return status;
};
const reason = (s) => s === 0 ? L("Keine Verbindung.", "No connection.")
  : s === 404 ? L("Der Link ist nicht mehr gültig.", "The link is no longer valid.")
  : s === 413 ? L("Das Foto ist zu groß.", "The photo is too large.")
  : s === 415 ? L("Dieses Format wird nicht unterstützt.", "This format is not supported.")
  : s === 429 ? L("Es sind zu viele Fotos angekommen, bitte später noch einmal versuchen.", "Too many photos have arrived, please try again later.")
  : L("Das hat nicht geklappt.", "That did not work.");
$("form").addEventListener("submit", async (e) => {
  e.preventDefault();
  if (busy) return;
  busy = true;
  show();
  const open = files.filter((f) => !f.done);
  let sent = 0, last = 200;
  for (const [n, f] of open.entries()) {
    say(L(`Sende ${n + 1} von ${open.length} …`, `Sending ${n + 1} of ${open.length} …`));
    last = await upload(f);
    f.done = last === 200;
    f.box.className = f.done ? "ok" : "bad";
    if (f.done) sent++;
    else f.status = last;
    if (last === 404 || last === 429) break;
  }
  busy = false;
  const failed = open.length - sent;
  if (failed) {
    const first = open.find((f) => !f.done && f.status !== undefined);
    say(L(`${sent} von ${open.length} gesendet. `, `${sent} of ${open.length} sent. `) + reason(first.status), true);
  } else {
    say(L("Danke, alles ist angekommen!", "Thank you, everything has arrived!"));
    $("caption").value = "";
    $("picktext").textContent = L("Weitere Fotos auswählen", "Choose more photos");
  }
  show();
});
show();
</script>
</body>
</html>
"""
