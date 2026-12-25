const REPO = "https://github.com/PfisterDaniel/home-assistant-panel";
/** Symbole aus Material Design Icons. */
const ICONS = {
  frame: "M10,14.29L6.5,19H17.46L14.75,15.46L12.78,17.8L10,14.29M5,21V7H18.96V21H5M12,2.4L14.61,5.03H9.37L12,2.4M5,5.03C4.5,5.03 4,5.22 3.61,5.61C3.2,6 3,6.46 3,7V21C3,21.5 3.2,22 3.61,22.39C4,22.8 4.5,23 5,23H18.96C19.5,23 19.96,22.8 20.37,22.39C20.77,22 21,21.5 21,21V7C21,6.46 20.77,6 20.37,5.61C19.96,5.22 19.5,5.03 18.96,5.03H16L12,1L7.96,5.03H5Z",
  photos: "M21,17H7V3H21M21,1H7A2,2 0 0,0 5,3V17A2,2 0 0,0 7,19H21A2,2 0 0,0 23,17V3A2,2 0 0,0 21,1M3,5H1V21A2,2 0 0,0 3,23H19V21H3M15.96,10.29L13.21,13.83L11.25,11.47L8.5,15H19.5L15.96,10.29Z",
  panels: "M19,5V7H15V5H19M9,5V11H5V5H9M19,13V19H15V13H19M9,17V19H5V17H9M21,3H13V9H21V3M11,3H3V13H11V3M21,11H13V21H21V11M11,15H3V21H11V15Z",
  invites: "M17,1H7A2,2 0 0,0 5,3V21A2,2 0 0,0 7,23H17A2,2 0 0,0 19,21V3A2,2 0 0,0 17,1M17,19H7V5H17V19M16,13H13V8H11V13H8L12,17L16,13Z",
  help: "M11,18H13V16H11V18M12,2A10,10 0 0,0 2,12A10,10 0 0,0 12,22A10,10 0 0,0 22,12A10,10 0 0,0 12,2M12,20C7.59,20 4,16.41 4,12C4,7.59 7.59,4 12,4C16.41,4 20,7.59 20,12C20,16.41 16.41,20 12,20M12,6A4,4 0 0,0 8,10H10A2,2 0 0,1 12,8A2,2 0 0,1 14,10C14,12 11,11.75 11,15H13C13,12.75 16,12.5 16,10A4,4 0 0,0 12,6Z",
  plus: "M19,13H13V19H11V13H5V11H11V5H13V11H19V13Z",
  upload: "M6.5 20Q4.22 20 2.61 18.43 1 16.85 1 14.58 1 12.63 2.17 11.1 3.35 9.57 5.25 9.15 5.88 6.85 7.75 5.43 9.63 4 12 4 14.93 4 16.96 6.04 19 8.07 19 11 20.73 11.2 21.86 12.5 23 13.78 23 15.5 23 17.38 21.69 18.69 20.38 20 18.5 20H13Q12.18 20 11.59 19.41 11 18.83 11 18V12.85L9.4 14.4L8 13L12 9L16 13L14.6 14.4L13 12.85V18H18.5Q19.55 18 20.27 17.27 21 16.55 21 15.5 21 14.45 20.27 13.73 19.55 13 18.5 13H17V11Q17 8.93 15.54 7.46 14.08 6 12 6 9.93 6 8.46 7.46 7 8.93 7 11H6.5Q5.05 11 4.03 12.03 3 13.05 3 14.5 3 15.95 4.03 17 5.05 18 6.5 18H9V20M12 13Z",
  edit: "M14.06,9L15,9.94L5.92,19H5V18.08L14.06,9M17.66,3C17.41,3 17.15,3.1 16.96,3.29L15.13,5.12L18.88,8.87L20.71,7.04C21.1,6.65 21.1,6 20.71,5.63L18.37,3.29C18.17,3.09 17.92,3 17.66,3M14.06,6.19L3,17.25V21H6.75L17.81,9.94L14.06,6.19Z",
  trash: "M9,3V4H4V6H5V19A2,2 0 0,0 7,21H17A2,2 0 0,0 19,19V6H20V4H15V3H9M7,6H17V19H7V6M9,8V17H11V8H9M13,8V17H15V8H13Z",
  screen: "M21,16H3V4H21M21,2H3C1.89,2 1,2.89 1,4V16A2,2 0 0,0 3,18H10V20H8V22H16V20H14V18H21A2,2 0 0,0 23,16V4C23,2.89 22.1,2 21,2Z",
  check: "M21,7L9,19L3.5,13.5L4.91,12.09L9,16.17L19.59,5.59L21,7Z",
  qr: "M3,11H5V13H3V11M11,5H13V9H11V5M9,11H13V15H11V13H9V11M15,11H17V13H19V11H21V13H19V15H21V19H19V21H17V19H13V21H11V17H15V15H17V13H15V11M19,19V15H17V19H19M15,3H21V9H15V3M17,5V7H19V5H17M3,3H9V9H3V3M5,5V7H7V5H5M3,15H9V21H3V15M5,17V19H7V17H5Z",
  card: "M18,8H16V4H18M15,8H13V4H15M12,8H10V4H12M18,2H10L4,8V20A2,2 0 0,0 6,22H18A2,2 0 0,0 20,20V4A2,2 0 0,0 18,2Z",
};
const icon = (name) => `<svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="${ICONS[name]}"/></svg>`;
const CSS = `
:host{--soft:color-mix(in srgb,var(--primary-text-color) 5%,var(--card-background-color));--tint:color-mix(in srgb,var(--primary-color) 18%,var(--card-background-color))}
:host{display:block;min-height:100vh;background:var(--primary-background-color);color:var(--primary-text-color)}
[hidden]{display:none!important}
header{display:flex;align-items:center;gap:8px;height:var(--header-height,56px);padding:0 12px;background:var(--app-header-background-color,var(--primary-color));color:var(--app-header-text-color,#fff);font-size:20px}
main{max-width:1200px;margin:0 auto;padding:24px 20px 48px}
section{background:var(--card-background-color);border-radius:20px;box-shadow:0 1px 2px rgba(0,0,0,.08),0 4px 16px rgba(0,0,0,.05);padding:24px;margin-bottom:20px}
h2{font-size:22px;line-height:1.3;font-weight:600;letter-spacing:-.01em;margin:0}
.row{display:flex;flex-wrap:wrap;gap:12px;align-items:center;justify-content:space-between}
.muted{color:var(--secondary-text-color)}
button{font:inherit;display:inline-flex;align-items:center;justify-content:center;gap:8px;min-height:40px;padding:0 18px;border:0;border-radius:20px;background:var(--primary-color);color:var(--text-primary-color,#fff);font-weight:500;cursor:pointer;transition:background .15s,filter .15s}
a.btn{display:inline-flex;align-items:center;min-height:40px;padding:0 16px;border-radius:20px;border:1px solid var(--primary-color);color:var(--primary-color);text-decoration:none}
a.btn.main{background:var(--primary-color);color:var(--text-primary-color,#fff)}
#builder .line{display:flex;flex-wrap:wrap;gap:12px}
#builder a:not(.btn){color:var(--primary-color)}
button.quiet{background:none;color:var(--error-color)}
button:disabled{opacity:.5}
input:not([type=checkbox]):not([type=file]):not([type=range]),select{font:inherit;box-sizing:border-box;width:100%;min-height:40px;padding:6px 10px;border:1px solid var(--divider-color);border-radius:8px;background:var(--primary-background-color);color:var(--primary-text-color)}
.card{border-radius:18px;background:var(--soft);overflow:hidden}
.head{display:flex;align-items:center;gap:16px;width:100%;justify-content:flex-start;min-height:72px;padding:16px;border-radius:0;background:none;color:inherit;font-weight:400;text-align:left}
.head:focus-visible,.tabs button:focus-visible{outline:2px solid var(--primary-color);outline-offset:-2px}
.pic{flex:none;position:relative;display:grid;place-items:center;box-sizing:border-box;width:128px;aspect-ratio:8/5;border:5px solid #16191c;border-radius:12px;overflow:hidden;background:color-mix(in srgb,var(--primary-color) 22%,#16191c);color:#fff;box-shadow:0 0 0 1px rgba(128,128,128,.35),0 4px 12px rgba(0,0,0,.18)}
.pic .icon{width:32px;height:32px;opacity:.8}
.pic canvas{position:absolute;inset:0;width:100%;height:100%}
.names{flex:1;min-width:0}
.names b{display:block;font-size:18px;font-weight:500;overflow:hidden;text-overflow:ellipsis}
.chip{display:flex;align-items:center;gap:8px;font-size:14px;color:var(--secondary-text-color);text-align:right}
.dot{flex:none;width:10px;height:10px;border-radius:50%;background:var(--disabled-text-color,#999)}
.dot.on{background:var(--success-color,#43a047)}
.dot.wait{background:var(--warning-color,#ffa600)}
.arrow{width:24px;height:24px;fill:var(--secondary-text-color);transition:transform .2s}
.card.open .arrow{transform:rotate(180deg)}
.tabs{display:flex;gap:6px;overflow-x:auto;padding:4px 16px 12px;scrollbar-width:none}
.tabs button{flex:none;padding:0 14px;background:none;color:var(--secondary-text-color)}
.tabs button[aria-selected=true]{background:var(--tint);color:var(--primary-text-color)}
.pane{margin:0 16px 16px;padding:4px 20px;border-radius:14px;background:var(--card-background-color)}
.item{display:flex;align-items:center;gap:8px 24px;min-height:60px;padding:8px 0;border-bottom:1px solid var(--divider-color)}
.item:last-child{border-bottom:0}
.item>.what{flex:1;min-width:0;line-height:1.35}
.item .what small{display:block;font-size:13px;color:var(--secondary-text-color)}
.item>.ctl{flex:none;width:min(340px,50%);display:flex;justify-content:flex-end;align-items:center;gap:12px}
.item.short>.ctl{width:auto}
.item.off{opacity:.45;pointer-events:none}
.item output{min-width:48px;text-align:right;color:var(--secondary-text-color)}
input[type=range]{flex:1;min-width:0;min-height:32px;padding:0;border:0;background:none;accent-color:var(--primary-color)}
input.sw{appearance:none;flex:none;position:relative;width:48px;height:28px;min-height:0;margin:0;border-radius:14px;background:var(--disabled-text-color,#999);cursor:pointer;transition:background .15s}
input.sw::after{content:"";position:absolute;top:4px;left:4px;width:20px;height:20px;border-radius:50%;background:#fff;transition:transform .15s}
input.sw:checked{background:var(--primary-color)}
input.sw:checked::after{transform:translateX(20px)}
input.sw:focus-visible,.days button:focus-visible,.seg button:focus-visible{outline:2px solid var(--primary-color);outline-offset:2px}
.seg{display:flex;width:100%;border:1px solid var(--divider-color);border-radius:20px;overflow:hidden}
.seg button{flex:1;min-height:38px;padding:0 8px;border-radius:0;background:none;color:inherit;font-size:14px}
.seg button[aria-pressed=true]{background:var(--primary-color);color:var(--text-primary-color,#fff)}
.plan{display:flex;flex-wrap:wrap;align-items:center;gap:12px 20px;margin:12px 0;padding:14px 16px;border-radius:14px;background:var(--secondary-background-color)}
.plan label{display:flex;flex-direction:column;gap:4px;font-size:13px;color:var(--secondary-text-color)}
.plan input[type=time]{width:120px}
.days{display:flex;gap:6px;flex:1}
.days button{flex:0 1 40px;min-width:0;padding:0;background:var(--divider-color);color:inherit;font-size:14px}
.days button[aria-pressed=true]{background:var(--primary-color);color:var(--text-primary-color,#fff)}
.off.days,.plan.off{opacity:.5}
#help details{margin-top:12px;padding:0 18px;border-radius:14px;background:var(--soft)}
#help details[open]{padding-bottom:6px}
#help p,#help li{line-height:1.5}
#help summary{padding:16px 0;cursor:pointer}
#help summary b{font-weight:500}
@media(max-width:600px){.days{flex:1 0 100%;gap:4px}.item{flex-wrap:wrap}.item:not(.short)>.what,.item:not(.short)>.ctl{flex:1 0 100%;width:100%}.chip span{display:none}.pane{padding:4px 14px 12px}}
#drop{display:grid;justify-items:center;gap:4px;text-align:center;padding:28px 16px;margin-top:16px;border:2px dashed var(--divider-color);border-radius:16px;background:var(--soft);cursor:pointer;transition:border-color .15s,background .15s}
#drop .icon{width:36px;height:36px;color:var(--primary-color)}
#drop:hover,#drop.over,#drop:focus-within{border-color:var(--primary-color);background:var(--tint)}
#file{position:absolute;opacity:0;width:1px;height:1px}
#target{width:auto}
#code{display:flex;gap:8px;margin-top:16px}
#code:empty{display:none}
#code span{display:grid;place-items:center;width:44px;height:56px;border-radius:12px;background:var(--tint);font-size:28px;font-weight:600}
#codehint{margin-top:8px}
.error{color:var(--error-color);white-space:pre-line}
#error{margin-bottom:20px;padding:14px 18px;border-radius:14px;background:color-mix(in srgb,var(--error-color) 14%,var(--card-background-color))}
#error:empty{display:none}
#grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(210px,1fr));gap:20px 16px}
figure{margin:0;min-width:0}
.shot{position:relative;border-radius:14px;overflow:hidden;background:var(--soft)}
.tools{position:absolute;top:8px;right:8px;display:flex;gap:6px}
.tools button{width:40px;min-height:40px;padding:0;background:rgba(0,0,0,.55);color:#fff}
@media(hover:hover){.tools{opacity:0;transition:opacity .15s}figure:hover .tools,figure:focus-within .tools{opacity:1}}
figure img{display:none}
figure canvas{display:block;width:100%;aspect-ratio:8/5;cursor:pointer}
dialog{box-sizing:border-box;width:min(680px,96vw);padding:24px;border:0;border-radius:24px;background:var(--card-background-color);color:var(--primary-text-color)}
dialog::backdrop{background:rgba(0,0,0,.5)}
dialog h2{margin:0 0 12px;font-size:20px;overflow-wrap:anywhere}
dialog canvas{display:block;width:100%;aspect-ratio:8/5;border-radius:8px;touch-action:none;cursor:move}
dialog canvas:focus-visible{outline:2px solid var(--primary-color);outline-offset:2px}
dialog .line{display:flex;flex-wrap:wrap;align-items:center;gap:8px;margin-top:16px}
dialog .seg{flex:1 1 100%}
dialog .line.end{justify-content:flex-end}
figcaption{padding:8px 2px 0;font-size:14px}
figcaption span{display:block;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
figcaption>span{font-weight:500}
figure figcaption input:not([type=checkbox]):not([type=file]):not([type=range]){min-height:36px;margin:2px 0;padding:4px 8px;margin-left:-8px;width:calc(100% + 8px);border-color:transparent;background:none;font-size:14px}
figure figcaption input:not([type=checkbox]):not([type=file]):not([type=range]):is(:hover,:focus){border-color:var(--divider-color);background:var(--soft)}
.panel,.invite{margin-top:12px;padding:16px 18px;border-radius:16px;background:var(--soft)}
.panel{display:flex;flex-wrap:wrap;align-items:center;gap:8px 8px}
.panel>b,.invite b{font-size:17px}
.panel>b{flex:1 1 180px;min-width:0;font-weight:500;overflow:hidden;text-overflow:ellipsis}
.panel button.quiet{padding:0 8px;color:var(--primary-color)}
.panel button.quiet.del{color:var(--error-color)}
.on{display:flex;flex:1 1 100%;flex-wrap:wrap;align-items:center;gap:8px}
.on button{min-height:36px;padding:0 14px;background:var(--card-background-color);color:inherit;font-size:14px}
.on button[aria-pressed=true]{background:var(--primary-color);color:var(--text-primary-color,#fff)}
dialog label{display:block;margin-top:12px}
.chips:not([hidden]){display:flex;flex-wrap:wrap;gap:8px;margin-bottom:12px}
.chips button{min-height:36px;padding:0 14px;background:var(--soft);color:inherit;font-size:14px}
.chips button[aria-pressed=true]{background:var(--primary-color);color:var(--text-primary-color,#fff)}
.chips button.new{background:none;color:var(--primary-color)}
#albumbar{margin-bottom:12px}
#albumtools button.quiet:first-child{color:var(--primary-color)}
.sort{display:flex;align-items:center;gap:8px;margin-left:auto}
button.release{width:100%;margin-top:8px}
.invite{display:flex;flex-wrap:wrap;align-items:center;justify-content:space-between;gap:4px 12px}
.invite .line{display:flex;flex-wrap:wrap}
@media(max-width:600px){.invite .line{margin-left:-18px}}
.invite>div:first-child{flex:1 1 220px;min-width:0;overflow-wrap:anywhere}
dialog canvas.qr{display:block;width:min(300px,70vw);height:auto;aspect-ratio:1;cursor:default;margin:12px auto;image-rendering:pixelated;border-radius:8px}
dialog h3{font-size:15px;margin:16px 0 0}
.check{display:flex;align-items:center;gap:10px;min-height:44px;cursor:pointer}
.check input{width:20px;height:20px;min-height:0;margin:0;accent-color:var(--primary-color)}
button.quiet.where,button.quiet.set{color:var(--primary-color)}
button.quiet.where{justify-content:flex-start;gap:6px;max-width:100%;min-height:36px;padding:0;font-size:13px}
.where .icon{width:18px;height:18px}
.chips .muted{flex-basis:100%}
.pick{display:grid;grid-template-columns:repeat(auto-fill,minmax(110px,1fr));gap:8px;max-height:50vh;overflow:auto;margin-top:12px;padding:3px}
.pick button{position:relative;min-height:0;padding:0;border-radius:8px;overflow:hidden;background:var(--secondary-background-color)}
.pick canvas{cursor:pointer;border-radius:0;opacity:.55}
.pick button[aria-pressed=true]{outline:3px solid var(--primary-color)}
.pick button[aria-pressed=true] canvas{opacity:1}
.pick button[aria-pressed=true]::after{content:"✓";position:absolute;top:4px;right:4px;width:22px;height:22px;line-height:22px;border-radius:50%;background:var(--primary-color);color:var(--text-primary-color,#fff)}
.ctl .on{flex:0 1 auto;justify-content:flex-end}
.ctl .on button:not([aria-pressed=true]){background:var(--soft)}
.icon{flex:none;width:20px;height:20px;fill:currentColor}
button.danger{background:var(--error-color);color:#fff}
@media(hover:hover){button:not(:disabled):hover{filter:brightness(1.08)}button.quiet:hover,.tabs button:hover{background:var(--tint)}.card:not(.open) .head:hover{background:var(--tint)}}
button:focus-visible,a.btn:focus-visible,summary:focus-visible{outline:2px solid var(--primary-color);outline-offset:2px}
.blank{display:grid;justify-items:center;gap:12px;margin:0;padding:40px 16px;text-align:center;color:var(--secondary-text-color)}
.blank .icon{width:48px;height:48px;opacity:.5}
nav{position:sticky;top:0;z-index:2;display:flex;justify-content:safe center;gap:4px;padding:8px 12px;overflow-x:auto;scrollbar-width:none;background:var(--card-background-color);border-bottom:1px solid var(--divider-color)}
nav button{flex:none;min-height:44px;background:none;color:var(--secondary-text-color)}
nav button[aria-selected=true]{background:var(--tint);color:var(--primary-text-color)}
.badge{display:grid;place-items:center;min-width:20px;height:20px;box-sizing:border-box;padding:0 6px;border-radius:10px;background:var(--error-color);color:#fff;font:600 12px/1 inherit;font-size:12px;font-style:normal}
main[data-view=frames]>section:not([data-view=frames]),main[data-view=photos]>section:not([data-view=photos]),main[data-view=panels]>section:not([data-view=panels]),main[data-view=invites]>section:not([data-view=invites]),main[data-view=help]>section:not([data-view=help]){display:none}
#frames{display:grid;grid-template-columns:repeat(auto-fill,minmax(min(100%,270px),1fr));gap:16px;margin-top:20px}
#frames:empty{display:none}
.card.open{grid-column:1/-1}
.card:not(.open) .head{flex-wrap:wrap}
.card:not(.open) .pic{width:100%;border-width:8px;border-radius:16px}
@media(max-width:600px){main{padding:12px 12px 40px}section{padding:18px 16px;border-radius:18px}nav{justify-content:space-between;gap:0;padding:4px}nav button{flex:1 1 0;min-width:0;flex-direction:column;gap:2px;min-height:56px;padding:4px 2px;border-radius:14px;font-size:12px;position:relative}nav button span{max-width:100%;overflow:hidden;text-overflow:ellipsis}.badge{position:absolute;top:2px;left:55%}#grid{grid-template-columns:repeat(auto-fill,minmax(145px,1fr));gap:16px 12px}.pic{width:96px}.pane{margin:0 8px 8px}.sort{margin-left:0}#code span{width:38px;height:50px}dialog{padding:20px 16px}}
@media(prefers-reduced-motion:reduce){*{transition:none!important}}
`;
const HTML_DE = `<header><ha-menu-button></ha-menu-button><span>Wandpanel</span></header>
<nav id="nav" role="tablist"><button type="button" role="tab" id="nav-frames" data-view="frames">${icon("frame")}<span>Rahmen</span></button><button type="button" role="tab" id="nav-photos" data-view="photos">${icon("photos")}<span>Fotos</span></button><button type="button" role="tab" id="nav-panels" data-view="panels">${icon("panels")}<span>Panels</span></button><button type="button" role="tab" id="nav-invites" data-view="invites">${icon("invites")}<span>Einladungen</span></button><button type="button" role="tab" id="nav-help" data-view="help">${icon("help")}<span>Hilfe</span></button></nav>
<main data-view="frames">
<div id="error" class="error" role="alert"></div>
<section data-view="frames"><div class="row"><h2>Rahmen</h2><button id="pair">${icon("plus")}Rahmen koppeln</button></div>
<div id="code"></div><div id="codehint" class="muted"></div>
<div id="frames"></div><p id="noframes" class="blank" hidden>${icon("frame")}Noch kein Rahmen gekoppelt.</p></section>
<section data-view="panels" id="panelbox" hidden><div class="row"><h2>Panels</h2><button id="addpanel">${icon("plus")}Neues Panel</button></div>
<p class="muted">Was der Rahmen nach dem Antippen zeigt. Panels erscheinen nicht in der Seitenleiste.</p>
<div id="panels"></div></section>
<section data-view="photos"><div class="row"><h2>Fotos</h2><label id="targetbox" hidden>Neue Bilder für <select id="target"></select></label></div>
<label id="drop"><input id="file" type="file" accept="image/*" multiple>${icon("upload")}<strong>Bilder auswählen oder hierher ziehen</strong><div id="progress" class="muted">JPEG, PNG oder WebP, bis 40 MB je Bild</div></label></section>
<section data-view="photos" id="library"><div class="chips" id="byframe" hidden></div><div class="chips" id="albums"></div><div class="row" id="albumbar"><div id="albumtools"></div><label class="sort">Sortieren <select id="sort"><option value="new">Zuletzt hinzugefügt</option><option value="old">Zuerst hinzugefügt</option><option value="taken">Aufnahme, neueste zuerst</option><option value="takenold">Aufnahme, älteste zuerst</option><option value="name">Name</option></select></label></div><div id="grid"></div></section>
<section data-view="photos" id="empty" hidden><p class="blank">${icon("photos")}Noch keine Bilder hochgeladen.</p></section>
<section data-view="invites" id="sharebox" hidden><div class="row"><h2>Fotos per Handy</h2><button id="addinvite">${icon("plus")}Neue Einladung</button></div>
<p class="muted">Mit einer Einladung schicken Familie und Freunde Fotos direkt auf den Rahmen, ohne App und ohne Konto. Der Link kann nur Fotos senden und zeigt keine vorhandenen Bilder.</p>
<div id="invites"></div></section>
<section data-view="frames" id="builder" hidden><h2>Neuen Rahmen vorbereiten</h2>
<p>Das Programm „Panel Karte“ lädt die neueste Firmware und schreibt sie auf eine Speicherkarte ab 4 GB. Karte in den ausgeschalteten Rahmen stecken und einschalten, die Installation läuft dann von selbst. <b>Dabei werden alle Daten auf dem Rahmen gelöscht.</b></p>
<div class="line"><a class="btn" id="dlmac" target="_blank" rel="noopener">Für macOS laden</a><a class="btn" id="dlwin" target="_blank" rel="noopener">Für Windows laden (x64 und ARM)</a></div>
<p class="muted">Beim ersten Start fragt macOS oder Windows nach, weil das Programm nicht bei Apple oder Microsoft registriert ist. <a id="dlhelp" target="_blank" rel="noopener">Anleitung</a></p>
</section>
<section data-view="help" id="help"><h2>Über diese Integration</h2>
<p>Macht digitale Bilderrahmen mit dem Panel-Launcher zu Panels für Home Assistant. Im Ruhezustand läuft eine Diashow mit deinen Bildern, beim Antippen erscheint dein Dashboard. Zu festen Zeiten schaltet der Rahmen das Display ab und lässt sich durch Berühren aufwecken.</p>
<details><summary><b>Rahmen koppeln</b></summary><ol>
<li>Unter „Rahmen“ auf „Rahmen koppeln“ drücken. Der Code gilt 10 Minuten und für einen Rahmen.</li>
<li>Am Rahmen 2 Sekunden oben links halten, bis die Einstellungen erscheinen.</li>
<li>Unter „Home Assistant“ die Adresse prüfen, dann „Rahmen koppeln“ antippen und den Code eingeben.</li>
<li>Hier unter „Panels“ antippen, welches Panel der Rahmen zeigen soll.</li></ol>
<p>Zugangsdaten brauchst du nicht: Ein gekoppelter Rahmen meldet sich selbst an, mit dem Benutzer „Panel“ ohne Administratorrechte. Entfernst du den Rahmen hier, endet auch sein Zugang.</p></details>
<details><summary><b>Bilder</b></summary>
<p>JPEG, PNG oder WebP bis 40 MB je Bild. Bilder werden passend verkleinert und auf dem Rahmen gespeichert, die Diashow läuft also auch ohne Verbindung. Tippe über den Bildern einen Rahmen an, um nur seine Bilder zu sehen und mit „Bilder auswählen“ festzulegen. Ab zwei Rahmen wählst du auch unter jedem Bild, wo es erscheint.</p>
<p>Mit „Neues Album“ fasst du Bilder zusammen, ein Bild darf in mehreren Alben liegen. Welches Album ein Rahmen zeigt, stellst du bei ihm unter „Diashow“ ein oder in Automationen über die Entität „Album“.</p></details>
<details><summary><b>Panels</b></summary>
<p>Ein Panel ist ein Dashboard nur für deine Rahmen. Lege es leer oder als Kopie eines vorhandenen Dashboards an, gestalte es mit „Bearbeiten“ im gewohnten Editor und tippe darunter die Rahmen an, die es zeigen sollen. Ein Rahmen kann mehrere Panels haben, zwischen ihnen wechselst du durch Wischen. Mehrere Ansichten eines Panels erscheinen als Reiter.</p>
<p>Am Rahmen lässt sich das Panel nicht verlassen, solange dort unter „Home Assistant“ die Einstellung „Nur das Dashboard zeigen“ an ist.</p>
<p>Öffnen können es nur die Rahmen und Administratoren, die es bearbeiten. Andere Benutzer bekommen es nicht zu sehen.</p></details>
<details><summary><b>Einstellungen und Automationen</b></summary>
<p>Der Rahmen gleicht sich etwa alle 15 Sekunden ab. Änderungen am Rahmen erscheinen auch hier. Wurde gleichzeitig hier und am Rahmen geändert, gilt der Wert aus Home Assistant.</p>
<p>Jeder Rahmen ist unter „Geräte &amp; Dienste“ ein Gerät mit seinem Namen. Panel, Schlafmodus, Helligkeit, Diashow und Widgets stehen dort als Entitäten für Automationen bereit.</p></details>
<details><summary><b>Entfernen</b></summary>
<p>Entfernst du einen Rahmen, bekommt er nichts Neues mehr. Entfernst du die ganze Integration, werden auch alle hier hochgeladenen Bilder aus Home Assistant gelöscht.</p></details></section>
</main>`;
const HTML_EN = `<header><ha-menu-button></ha-menu-button><span>Wandpanel</span></header>
<nav id="nav" role="tablist"><button type="button" role="tab" id="nav-frames" data-view="frames">${icon("frame")}<span>Frames</span></button><button type="button" role="tab" id="nav-photos" data-view="photos">${icon("photos")}<span>Photos</span></button><button type="button" role="tab" id="nav-panels" data-view="panels">${icon("panels")}<span>Panels</span></button><button type="button" role="tab" id="nav-invites" data-view="invites">${icon("invites")}<span>Invitations</span></button><button type="button" role="tab" id="nav-help" data-view="help">${icon("help")}<span>Help</span></button></nav>
<main data-view="frames">
<div id="error" class="error" role="alert"></div>
<section data-view="frames"><div class="row"><h2>Frames</h2><button id="pair">${icon("plus")}Pair frame</button></div>
<div id="code"></div><div id="codehint" class="muted"></div>
<div id="frames"></div><p id="noframes" class="blank" hidden>${icon("frame")}No frame paired yet.</p></section>
<section data-view="panels" id="panelbox" hidden><div class="row"><h2>Panels</h2><button id="addpanel">${icon("plus")}New panel</button></div>
<p class="muted">What the frame shows when tapped. Panels do not appear in the sidebar.</p>
<div id="panels"></div></section>
<section data-view="photos"><div class="row"><h2>Photos</h2><label id="targetbox" hidden>New images for <select id="target"></select></label></div>
<label id="drop"><input id="file" type="file" accept="image/*" multiple>${icon("upload")}<strong>Choose images or drag them here</strong><div id="progress" class="muted">JPEG, PNG or WebP, up to 40 MB per image</div></label></section>
<section data-view="photos" id="library"><div class="chips" id="byframe" hidden></div><div class="chips" id="albums"></div><div class="row" id="albumbar"><div id="albumtools"></div><label class="sort">Sort <select id="sort"><option value="new">Last added</option><option value="old">First added</option><option value="taken">Date taken, newest first</option><option value="takenold">Date taken, oldest first</option><option value="name">Name</option></select></label></div><div id="grid"></div></section>
<section data-view="photos" id="empty" hidden><p class="blank">${icon("photos")}No images uploaded yet.</p></section>
<section data-view="invites" id="sharebox" hidden><div class="row"><h2>Photos by phone</h2><button id="addinvite">${icon("plus")}New invitation</button></div>
<p class="muted">With an invitation, family and friends send photos straight to the frame, without an app or account. The link can only send photos and does not show existing images.</p>
<div id="invites"></div></section>
<section data-view="frames" id="builder" hidden><h2>Prepare a new frame</h2>
<p>The program “Panel Karte” downloads the latest firmware and writes it to a memory card of 4 GB or more. Insert the card into the powered-off frame and switch it on, the installation then runs by itself. <b>This erases all data on the frame.</b></p>
<div class="line"><a class="btn" id="dlmac" target="_blank" rel="noopener">Download for macOS</a><a class="btn" id="dlwin" target="_blank" rel="noopener">Download for Windows (x64 and ARM)</a></div>
<p class="muted">macOS or Windows asks for confirmation on first launch because the program is not registered with Apple or Microsoft. <a id="dlhelp" target="_blank" rel="noopener">Instructions</a></p>
</section>
<section data-view="help" id="help"><h2>About this integration</h2>
<p>Turns digital photo frames running the panel launcher into panels for Home Assistant. When idle, a slideshow with your images is shown, a tap opens your dashboard. At set times the frame turns its display off and wakes up when touched.</p>
<details><summary><b>Pair a frame</b></summary><ol>
<li>Press “Pair frame” under “Frames”. The code is valid for 10 minutes and for one frame.</li>
<li>On the frame, hold the top left corner for 2 seconds until the settings appear.</li>
<li>Check the address under “Home Assistant”, then tap “Pair frame” and enter the code.</li>
<li>Here under “Panels”, tap the frame that should show the panel.</li></ol>
<p>You do not need credentials: a paired frame signs in by itself as the user “Panel” without administrator rights. If you remove the frame here, its access ends too.</p></details>
<details><summary><b>Images</b></summary>
<p>JPEG, PNG or WebP up to 40 MB per image. Images are scaled to fit and stored on the frame, so the slideshow also runs without a connection. Tap a frame above the images to see only its images and set them with “Choose images”. With two or more frames you can also choose below each image where it appears.</p>
<p>Use “New album” to group images, an image can be in several albums. Choose the album a frame shows under “Slideshow”, or in automations with the entity “Album”.</p></details>
<details><summary><b>Panels</b></summary>
<p>A panel is a dashboard only for your frames. Create it empty or as a copy of an existing dashboard, design it with “Edit” in the usual editor and tap the frames below that should show it. A frame can have several panels, swipe to switch between them. Several views appear as tabs on the frame.</p>
<p>The panel cannot be left on the frame as long as “Show only the dashboard” is on there under “Home Assistant”.</p>
<p>Only the frames and administrators who edit it can open it. Other users do not see it.</p></details>
<details><summary><b>Settings and automations</b></summary>
<p>The frame syncs about every 15 seconds. Changes made on the frame also appear here. If something was changed here and on the frame at the same time, the value from Home Assistant wins.</p>
<p>Each frame is a device with its own name under “Devices &amp; services”. Panel, sleep mode, brightness, slideshow and widgets are available there as entities for automations.</p></details>
<details><summary><b>Remove</b></summary>
<p>If you remove a frame, it no longer receives anything new. If you remove the whole integration, all images uploaded here are also deleted from Home Assistant.</p></details></section>
</main>`;
const clock = (m) => `${String(Math.floor(m / 60)).padStart(2, "0")}:${String(m % 60).padStart(2, "0")}`;
const minutes = (t) => { const [h, m] = t.split(":").map(Number); return h * 60 + m; };
/** Oberflaeche in der Sprache des Benutzers, alles ausser Deutsch wird Englisch. */
let german = true;
const L = (de, en) => (german ? de : en);
const days7 = () => (german ? ["Mo", "Di", "Mi", "Do", "Fr", "Sa", "So"] : ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"]);
const el = (tag, props = {}, ...children) => { const e = Object.assign(document.createElement(tag), props); e.append(...children); return e; };

const VIEW = { rotate: 0, fit: "", x: 50, y: 50, zoom: 100 };
/** Zeichnet ein Bild so, wie der Rahmen es zeigt. Liefert den Spielraum zum Verschieben. */
const draw = (canvas, img, v, fill) => {
  const c = canvas.getContext("2d"), W = canvas.width, H = canvas.height, nw = img.naturalWidth, nh = img.naturalHeight;
  c.fillStyle = "#000";
  c.fillRect(0, 0, W, H);
  if (!nw) return [0, 0];
  const [w, h] = v.rotate % 180 ? [nh, nw] : [nw, nh];
  const s = fill ? Math.max(W / w, H / h) * v.zoom / 100 : Math.min(W / w, H / h);
  const rx = W - w * s, ry = H - h * s;
  c.save();
  c.translate(rx * (fill ? v.x : 50) / 100 + w * s / 2, ry * (fill ? v.y : 50) / 100 + h * s / 2);
  c.rotate(v.rotate * Math.PI / 180);
  c.drawImage(img, -nw * s / 2, -nh * s / 2, nw * s, nh * s);
  c.restore();
  return fill ? [rx, ry] : [0, 0];
};

class WandpanelPanel extends HTMLElement {
  constructor() {
    super();
    german = (document.documentElement.lang || navigator.language).startsWith("de");
    this.attachShadow({ mode: "open" }).innerHTML = `<style>${CSS}</style>
${german ? HTML_DE : HTML_EN}`;
    this.$ = (id) => this.shadowRoot.getElementById(id);
    this._frames = [];
    this._panels = [];
    const tabs = [...this.$("nav").children];
    tabs.forEach((b) => b.addEventListener("click", () => this._show(b.dataset.view)));
    this.$("nav").addEventListener("keydown", (e) => {
      const step = { ArrowRight: 1, ArrowLeft: -1 }[e.key], shown = tabs.filter((b) => !b.hidden);
      if (!step) return;
      const next = shown[(shown.indexOf(this.shadowRoot.activeElement) + step + shown.length) % shown.length];
      next.focus();
      this._show(next.dataset.view);
    });
    this._show(sessionStorage.getItem("wandpanel-view") || "frames");
    this.$("addpanel").addEventListener("click", () => this._newPanel());
    this.$("sort").addEventListener("change", () => { this.$("sort").blur(); this._arrange(); });
    this.$("file").addEventListener("change", (e) => { const f = [...e.target.files]; e.target.value = ""; this._upload(f); });
    const drop = this.$("drop");
    ["dragenter", "dragover"].forEach((t) => drop.addEventListener(t, (e) => { e.preventDefault(); drop.classList.add("over"); }));
    ["dragleave", "drop"].forEach((t) => drop.addEventListener(t, (e) => { e.preventDefault(); drop.classList.remove("over"); }));
    drop.addEventListener("drop", (e) => this._upload([...e.dataTransfer.files]));
    this.$("pair").addEventListener("click", () => this._pair());
    this.$("addinvite").addEventListener("click", () => this._editInvite());
    this.$("dlmac").href = `${REPO}/releases/latest/download/Panel-Karte-macOS.zip`;
    this.$("dlwin").href = `${REPO}/releases/latest/download/Panel-Karte-Windows.exe`;
    this.$("dlhelp").href = `${REPO}/blob/main/docs/${german ? "de/handbuch.md#installationskarte-erstellen" : "en/manual.md#create-the-installation-card"}`;
    this.$(/Win/.test(navigator.userAgent) ? "dlwin" : "dlmac").classList.add("main");
  }
  set hass(hass) {
    const first = !this._hass;
    this._hass = hass;
    this.shadowRoot.querySelector("ha-menu-button").hass = hass;
    this.$("pair").hidden = this.$("builder").hidden = !hass.user.is_admin;
    if (first) this._refresh();
  }
  set narrow(v) { this.shadowRoot.querySelector("ha-menu-button").narrow = v; }
  connectedCallback() { this._timer = setInterval(() => this._refresh(), 5000); if (this._hass) this._refresh(); }
  disconnectedCallback() {
    clearInterval(this._timer);
    this.shadowRoot.querySelectorAll("figure img").forEach((i) => URL.revokeObjectURL(i.src));
    this.$("grid").replaceChildren();
  }
  /** Bereich der Seite wechseln. */
  _show(view) {
    const tabs = [...this.$("nav").children];
    if (!tabs.some((b) => b.dataset.view === view && !b.hidden)) view = "frames";
    this._view = view;
    sessionStorage.setItem("wandpanel-view", view);
    this.shadowRoot.querySelector("main").dataset.view = view;
    tabs.forEach((b) => { const on = b.dataset.view === view; b.setAttribute("aria-selected", String(on)); b.tabIndex = on ? 0 : -1; });
  }
  /** Reiter ohne Inhalt ausblenden, wartende Fotos anzeigen. */
  _renderNav() {
    this.$("nav-panels").hidden = this.$("panelbox").hidden;
    this.$("nav-invites").hidden = this.$("sharebox").hidden;
    const waiting = this._hass.user.is_admin ? this._images.filter((i) => i.pending).length : 0;
    const tab = this.$("nav-photos");
    tab.querySelector("i")?.remove();
    if (waiting) tab.append(el("i", { className: "badge", textContent: waiting, ariaLabel: L(`${waiting} zur Freigabe`, `${waiting} to approve`) }));
    if (this.$(`nav-${this._view}`).hidden) this._show("frames");
  }
  async _api(path, method = "GET", data) {
    const options = { method };
    if (data instanceof FormData) options.body = data;
    else if (data) { options.body = JSON.stringify(data); options.headers = { "Content-Type": "application/json" }; }
    const r = await this._hass.fetchWithAuth(`/api/wandpanel/${path}`, options);
    if (!r.ok) {
      let m = L(`Fehler ${r.status}`, `Error ${r.status}`);
      try { m = (await r.json()).message || m; } catch (_) { /* keine JSON-Antwort */ }
      throw new Error(m);
    }
    return r;
  }
  async _try(action) {
    try { this.$("error").textContent = ""; await action(); } catch (e) { this.$("error").textContent = e.message; }
    await this._refresh();
    if (this.$("error").textContent) this.$("error").scrollIntoView({ block: "center" });
  }
  async _refresh() {
    let d;
    try { d = await (await this._api("images")).json(); } catch (e) { this.$("error").textContent = L(`Keine Verbindung: ${e.message}`, `No connection: ${e.message}`); this._offline = true; return; }
    if (this._offline) { this.$("error").textContent = ""; this._offline = false; }
    if (this._pairing && d.frames.some((f) => f.online && !this._pairing.has(f.id))) this._clearCode();
    this._frames = d.frames;
    this._weather = d.weather;
    this._panels = d.panels || [];
    // Nach einem Update liefert Home Assistant die Panels erst nach dem Neustart
    this.$("panelbox").hidden = !d.panels || !this._hass.user.is_admin;
    this._images = d.images;
    this._renderFrames();
    this._renderPanels();
    this._renderImages(d.images);
    this.$("sharebox").hidden = !this._hass.user.is_admin || !d.frames.length;
    this._renderNav();
    if (!this.$("sharebox").hidden) try { this._renderInvites(await (await this._api("invites")).json()); } catch (_) { /* kommt beim naechsten Mal */ }
  }
  _targets(select, value) {
    const options = [["*", L("Alle Rahmen", "All frames")], ...this._frames.map((f) => [f.id, f.name]), ["", L("Keinen Rahmen", "No frame")]];
    const key = JSON.stringify(options);
    if (select.dataset.key !== key) { select.dataset.key = key; select.replaceChildren(...options.map(([v, t]) => new Option(t, v))); }
    if (this.shadowRoot.activeElement !== select) select.value = value;
  }
  _renderFrames() {
    const box = this.$("frames");
    [...box.children].forEach((c) => { if (!this._frames.some((f) => f.id === c.dataset.id)) c.remove(); });
    for (const f of this._frames) {
      let card = [...box.children].find((c) => c.dataset.id === f.id);
      if (!card) { card = this._frameCard(f); box.append(card); }
      card.update(f);
    }
    this.$("noframes").hidden = this._frames.length > 0;
    this.$("targetbox").hidden = this._frames.length < 2;
    const target = this.$("target");
    const keep = target.options.length && (target.value === "" || this._frames.some((f) => f.id === target.value));
    this._targets(target, keep ? target.value : "*");
  }
  _renderPanels() {
    const box = this.$("panels");
    const key = JSON.stringify([this._panels, this._frames.map((f) => [f.id, f.name, f.panels, f.ready])]);
    if (box.dataset.key === key) return;
    box.dataset.key = key;
    const button = (textContent, run, className = "quiet") => { const b = el("button", { type: "button", textContent, className }); b.addEventListener("click", run); return b; };
    box.replaceChildren(...this._panels.map((p) => {
      const on = el("div", { className: "on" }, el("span", { className: "muted", textContent: this._frames.length ? L("Zeigen auf", "Show on") : L("Noch kein Rahmen gekoppelt", "No frame paired yet") }));
      for (const f of this._frames) {
        const first = f.panels.length > 1 && f.panels[0] === p.path;
        const b = button(first ? L(`${f.name} (Start)`, `${f.name} (start)`) : f.name, () => this._togglePanel(f, p.path), "");
        b.setAttribute("aria-pressed", String(f.panels.includes(p.path)));
        b.disabled = !f.ready;
        on.append(b);
      }
      return el("div", { className: "panel" }, el("b", { textContent: p.title }),
        button(L("Bearbeiten", "Edit"), () => this._open(`/${p.path}/0?edit=1`)),
        button(L("Umbenennen", "Rename"), () => this._rename(p)),
        button(L("Löschen", "Delete"), () => this._deletePanel(p), "quiet del"), on);
    }));
    if (!this._panels.length) box.append(el("p", { className: "blank", innerHTML: `${icon("panels")}${L("Noch kein Panel angelegt.", "No panel created yet.")}` }));
  }
  /** Panel zum Rahmen nehmen oder wieder weg. Das letzte bleibt, ein Rahmen zeigt immer etwas. */
  _togglePanel(f, path) {
    const panels = f.panels.includes(path) ? f.panels.filter((x) => x !== path) : [...f.panels, path];
    if (panels.length) this._try(() => this._api(`frames/${f.id}`, "POST", { panels }));
  }
  _open(path) {
    history.pushState(null, "", path);
    window.dispatchEvent(new CustomEvent("location-changed", { detail: { replace: false } }));
  }
  _ws(type, data = {}) {
    return this._hass.callWS({ type, ...data }).catch((e) => { throw new Error(e.code === "config_not_found" ? L("Dieses Dashboard wird automatisch erzeugt und hat keinen Inhalt zum Kopieren. Wähle „Leer beginnen“ oder ein anderes.", "This dashboard is generated automatically and has no content to copy. Choose “Start empty” or another one.") : e.message || L("Home Assistant hat den Befehl abgelehnt", "Home Assistant rejected the command")); });
  }
  async _dashboard(path) {
    const d = (await this._ws("lovelace/dashboards/list")).find((x) => x.url_path === path);
    if (!d) throw new Error(L("Panel nicht gefunden", "Panel not found"));
    return d;
  }
  _rename(p) {
    const name = el("input", { type: "text", maxLength: 60, required: true, value: p.title });
    this._dialog(L("Panel umbenennen", "Rename panel"), [el("label", {}, "Name", name)], el("button", { type: "submit", textContent: L("Speichern", "Save") }), () => {
      const title = name.value.trim();
      if (!title) return false;
      if (title !== p.title) this._try(async () => this._ws("lovelace/dashboards/update", { dashboard_id: (await this._dashboard(p.path)).id, title }));
    });
  }
  _deletePanel(p) {
    const used = this._frames.filter((f) => f.path === p.path || f.panels.includes(p.path)).map((f) => f.name);
    if (used.length) { this.$("error").textContent = L(`„${p.title}“ wird noch gezeigt auf: ${used.join(", ")}. Nimm es dort zuerst weg.`, `“${p.title}” is still shown on: ${used.join(", ")}. Remove it there first.`); this.$("error").scrollIntoView({ block: "center" }); return; }
    this._ask(L(`„${p.title}“ mit allen Karten löschen? Das lässt sich nicht rückgängig machen.`, `Delete “${p.title}” with all cards? This cannot be undone.`), () => this._try(async () => this._ws("lovelace/dashboards/delete", { dashboard_id: (await this._dashboard(p.path)).id })));
  }
  async _newPanel() {
    let boards;
    try { boards = await this._ws("lovelace/dashboards/list"); } catch (e) { this.$("error").textContent = e.message; return; }
    const name = el("input", { type: "text", maxLength: 60, required: true, placeholder: L("Zum Beispiel Flur", "For example hallway") });
    const from = el("select", {}, new Option(L("Leer beginnen", "Start empty"), ""), ...boards.map((b) => new Option(L(`Kopie von „${b.title}“`, `Copy of “${b.title}”`), b.url_path)));
    const cancel = el("button", { type: "button", className: "quiet", textContent: L("Abbrechen", "Cancel") });
    const form = el("form", {}, el("h2", { textContent: L("Neues Panel", "New panel") }), el("label", {}, "Name", name), el("label", {}, L("Inhalt", "Content"), from),
      el("div", { className: "line end" }, cancel, el("button", { textContent: L("Anlegen", "Create") })));
    const box = el("dialog", {}, form);
    cancel.addEventListener("click", () => box.close());
    box.addEventListener("close", () => box.remove());
    form.addEventListener("submit", (e) => {
      e.preventDefault();
      const title = name.value.trim();
      if (!title) return;
      box.close();
      this._try(() => this._createPanel(title, from.value));
    });
    this.shadowRoot.append(box);
    box.showModal();
  }
  async _createPanel(title, from) {
    // Zuerst den Inhalt holen: klappt das nicht, entsteht auch kein halbes Panel
    const config = from ? await this._ws("lovelace/config", { url_path: from, force: false }) : { views: [{ title: "Start", path: "start", type: "sections", sections: [{ type: "grid", cards: [] }] }] };
    const slug = title.toLowerCase().replace(/ä/g, "ae").replace(/ö/g, "oe").replace(/ü/g, "ue").replace(/ß/g, "ss").replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "");
    const base = `wandpanel-${slug || "panel"}`;
    let path = base;
    for (let n = 2; path in this._hass.panels; n++) path = `${base}-${n}`;
    const made = await this._ws("lovelace/dashboards/create", { url_path: path, title, icon: "mdi:image-frame", show_in_sidebar: false, require_admin: false });
    try {
      await this._ws("lovelace/config/save", { url_path: path, config });
      await this._api("panels", "POST", { path });
    } catch (e) {
      await this._ws("lovelace/dashboards/delete", { dashboard_id: made.id }).catch(() => {});
      throw e;
    }
  }
  _frameCard(first) {
    const id = first.id;
    const updates = [];
    let settings = first.settings;
    const save = (values) => this._try(() => this._api(`frames/${id}`, "POST", { settings: values }));
    // Ein Feld, das gerade bearbeitet wird, nicht ueberschreiben
    const idle = (e) => this.shadowRoot.activeElement !== e;
    const item = (title, info, control, enabled, short) => {
      const what = el("div", { className: "what" }, title);
      if (info) what.append(el("small", { textContent: info }));
      const row = el("div", { className: `item${short ? " short" : ""}` }, what, el("div", { className: "ctl" }, control));
      if (enabled) updates.push(() => row.classList.toggle("off", !enabled()));
      return row;
    };
    const input = (key, title, info, props) => {
      const e = el("input", { ariaLabel: title, required: props.type !== "text" || key === "name", ...props });
      e.addEventListener("change", () => { if (e.reportValidity()) save({ [key]: e.value.trim() }); });
      updates.push(() => { if (idle(e)) e.value = settings[key] ?? ""; });
      return item(title, info, e);
    };
    const toggle = (key, title, info, enabled) => {
      const e = el("input", { type: "checkbox", className: "sw", ariaLabel: title });
      e.setAttribute("role", "switch");
      e.addEventListener("change", () => save({ [key]: e.checked }));
      updates.push(() => { e.checked = Boolean(settings[key]); });
      return item(title, info, e, enabled, true);
    };
    const lean = () => {
      const e = el("input", { type: "checkbox", className: "sw", ariaLabel: L("Schneller Modus", "Fast mode") });
      e.setAttribute("role", "switch");
      e.addEventListener("change", () => this._try(() => this._api(`frames/${id}`, "POST", { lean: e.checked })));
      let known = false;
      updates.push((f) => { known = f.lean !== undefined; e.checked = Boolean(f.lean); });
      return item(L("Schneller Modus", "Fast mode"), L("Lädt nur die Karten und Entitäten des Panels. Ausschalten, falls am Rahmen etwas fehlt.", "Loads only the cards and entities of the panel. Turn off if something is missing on the frame."), e, () => known, true);
    };
    const range = (key, title, info, min) => {
      const e = el("input", { type: "range", min, max: 100, ariaLabel: title });
      const out = el("output");
      let busy = false;
      e.addEventListener("input", () => { busy = true; out.textContent = `${e.value} %`; });
      e.addEventListener("change", async () => { await save({ [key]: Number(e.value) }); busy = false; });
      updates.push(() => { if (!busy) { e.value = settings[key]; out.textContent = `${settings[key]} %`; } });
      const box = document.createDocumentFragment();
      box.append(e, out);
      return item(title, info, box);
    };
    const select = (key, title, info, options, enabled) => {
      const e = el("select", { ariaLabel: title });
      e.addEventListener("change", () => { const v = e.value; e.blur(); save({ [key]: typeof settings[key] === "number" ? Number(v) : v }); });
      updates.push(() => {
        const list = typeof options === "function" ? options() : options.slice();
        const now = String(settings[key]);
        if (!list.some(([v]) => String(v) === now)) list.push([now, key === "slide" || key === "idle" ? L(`${now} Sekunden`, `${now} seconds`) : now]);
        const sig = JSON.stringify(list);
        if (e.dataset.sig !== sig) { e.dataset.sig = sig; e.replaceChildren(...list.map(([v, t]) => new Option(t, v))); }
        if (idle(e)) e.value = now;
      });
      return item(title, info, e, enabled);
    };
    // Panel auswaehlen, oder von Hand eine Adresse eintragen
    let own = false, path = first.path;
    const isPanel = () => this._panels.some((p) => p.path === path);
    const panel = () => {
      const e = el("select", { ariaLabel: "Panel" });
      e.addEventListener("change", () => {
        const v = e.value;
        e.blur();
        own = !v;
        if (v === "-") return;
        if (v) this._try(() => this._api(`frames/${id}`, "POST", { panel: v })); else this._renderFrames();
      });
      updates.push(() => {
        const list = [...this._panels.map((p) => [p.path, p.title]), ["", L("Eigene Adresse", "Custom address")]];
        if (!path) list.unshift(["-", L("Noch keins zugewiesen", "None assigned yet")]);
        const sig = JSON.stringify(list);
        if (e.dataset.sig !== sig) { e.dataset.sig = sig; e.replaceChildren(...list.map(([v, t]) => new Option(t, v))); }
        if (idle(e)) e.value = own ? "" : !path ? "-" : isPanel() ? path : "";
      });
      return item(L("Startpanel", "Start panel"), L("Erscheint beim Antippen des Rahmens. Neue legst du oben unter „Panels“ an.", "Appears when the frame is tapped. Create new ones under “Panels” above."), e);
    };
    const others = () => {
      const box = el("div", { className: "on" });
      const row = item(L("Weitere Panels", "More panels"), L("Am Rahmen durch Wischen nach links oder rechts erreichbar", "Swipe left or right on the frame to reach them"), box);
      updates.push((f) => {
        const list = this._panels.filter((p) => p.path !== f.path);
        row.hidden = own || !isPanel() || !list.length;
        const sig = JSON.stringify([list, f.panels]);
        if (box.dataset.sig === sig) return;
        box.dataset.sig = sig;
        box.replaceChildren(...list.map((p) => {
          const b = el("button", { type: "button", textContent: p.title });
          b.setAttribute("aria-pressed", String(f.panels.includes(p.path)));
          b.addEventListener("click", () => this._togglePanel(f, p.path));
          return b;
        }));
      });
      return row;
    };
    const address = () => {
      const row = input("url", L("Dashboard-Adresse", "Dashboard address"), L("Beliebige Seite in Home Assistant", "Any page in Home Assistant"), { type: "url", maxLength: 255 });
      updates.push(() => { row.hidden = !own && (!path || isPanel()); });
      return row;
    };
    const segment = (key, title, info, options, enabled) => {
      const e = el("div", { className: "seg" });
      for (const [v, t] of options) {
        const b = el("button", { type: "button", textContent: t });
        b.addEventListener("click", () => save({ [key]: v }));
        updates.push(() => b.setAttribute("aria-pressed", String(settings[key] === v)));
        e.append(b);
      }
      return item(title, info, e, enabled);
    };
    const plans = () => {
      const box = el("div");
      updates.push(() => {
        if (box.contains(this.shadowRoot.activeElement) && this.shadowRoot.activeElement.type === "time") return;
        const all = [{ on: true, from: settings.from, to: settings.to, days: settings.days }, ...(settings.more || [])];
        const sig = JSON.stringify([all, settings.standby]);
        if (box.dataset.sig === sig) return;
        box.dataset.sig = sig;
        const store = (list) => save({ from: list[0].from, to: list[0].to, days: list[0].days, more: list.slice(1) });
        const set = (n, change) => store(all.map((p, i) => (i === n ? { ...p, ...change } : p)));
        box.replaceChildren(...all.map((p, n) => {
          const time = (key, label) => {
            const e = el("input", { type: "time", value: clock(p[key]), required: true });
            e.addEventListener("change", () => { if (e.value) { const v = minutes(e.value); e.blur(); set(n, { [key]: v }); } });
            return el("label", {}, label, e);
          };
          const days = el("div", { className: "days" }, ...days7().map((d, i) => {
            const b = el("button", { type: "button", textContent: d });
            b.setAttribute("aria-pressed", String(Boolean((p.days >> i) & 1)));
            b.addEventListener("click", () => set(n, { days: p.days ^ (1 << i) }));
            return b;
          }));
          const plan = el("div", { className: `plan${settings.standby && p.on ? "" : " off"}` }, time("from", L("Schlafen ab", "Sleep from")), time("to", L("Aufwachen um", "Wake up at")), days);
          if (n) {
            const on = el("input", { type: "checkbox", className: "sw", checked: p.on, ariaLabel: L("Zeitplan aktiv", "Schedule active") });
            on.addEventListener("change", () => set(n, { on: on.checked }));
            const del = el("button", { type: "button", className: "quiet", textContent: L("Löschen", "Delete") });
            del.addEventListener("click", () => store(all.filter((_, i) => i !== n)));
            plan.append(on, del);
          }
          return plan;
        }));
        if (all.length < 7) {
          const add = el("button", { type: "button", textContent: L("Weiterer Zeitplan", "Add schedule") });
          add.addEventListener("click", () => store([...all, { on: true, from: 780, to: 900, days: 96 }]));
          box.append(add);
        }
      });
      return box;
    };
    const seconds = (list) => list.map((s) => [s, s < 60 ? L(`${s} Sekunden`, `${s} seconds`) : s === 60 ? L("1 Minute", "1 minute") : s < 3600 ? L(`${s / 60} Minuten`, `${s / 60} minutes`) : s === 3600 ? L("1 Stunde", "1 hour") : L(`${s / 3600} Stunden`, `${s / 3600} hours`)]);
    const remove = el("button", { type: "button", className: "quiet", textContent: L("Entfernen", "Remove") });
    remove.addEventListener("click", () => {
      const name = this._frames.find((x) => x.id === id)?.name;
      this._ask(L(`„${name}“ entfernen? Er bekommt dann keine neuen Bilder und Einstellungen mehr. Bereits geladene Bilder bleiben auf dem Rahmen.`, `Remove “${name}”? It will no longer receive new images and settings. Images already loaded stay on the frame.`), () => this._try(() => this._api(`frames/${id}`, "DELETE")));
    });
    const info = el("small");
    updates.push((f) => { info.textContent = `Launcher ${f.version || L("unbekannt", "unknown")}, ${L("letzter Kontakt", "last contact")} ${f.last_seen ? new Date(f.last_seen).toLocaleString(german ? "de-DE" : navigator.language) : L("noch keiner seit dem Start", "none since startup")}`; });
    const panes = {
      [L("Mein Bilderrahmen", "My frame")]: [
        input("name", "Name", L("So heißt auch das Gerät in Home Assistant", "The device has the same name in Home Assistant"), { type: "text", maxLength: 60 }),
        input("place", L("Ort", "Location"), L("Zum Beispiel Flur", "For example hallway"), { type: "text", maxLength: 60 }),
        range("brightness", L("Helligkeit", "Brightness"), "", 1),
        segment("theme", "Dashboard", L("Dunkle oder helle Darstellung", "Dark or light appearance"), [["dark", L("Dunkel", "Dark")], ["light", L("Hell", "Light")]], () => settings.theme !== undefined),
        lean(),
        el("div", { className: "item short" }, el("div", { className: "what" }, L("Bilderrahmen entfernen", "Remove frame"), info), el("div", { className: "ctl" }, remove)),
      ],
      [L("Diashow", "Slideshow")]: [
        select("slide", L("Anzeigedauer je Foto", "Display time per photo"), "", seconds([5, 15, 20, 30, 60, 300, 600, 1800, 3600, 86400])),
        select("album", "Album", L("Nur diese Fotos zeigen", "Show only these photos"), () => [["", L("Alle Fotos", "All photos")], ...this._albumNames(id).map((n) => [n, n])], () => settings.album !== undefined),
        segment("order", L("Reihenfolge", "Order"), "", [["random", L("Zufall", "Random")], ["added", L("Hinzugefügt", "Added")], ["taken", L("Aufnahme", "Taken")]]),
        toggle("newest", L("Neueste zuerst", "Newest first"), "", () => settings.order !== "random"),
        toggle("fill", L("Rahmen füllen", "Fill frame"), L("Ränder werden abgeschnitten", "Edges are cut off")),
        segment("background", L("Hintergrund", "Background"), L("Neben Fotos, die den Rahmen nicht füllen", "Beside photos that do not fill the frame"), [["blur", L("Unscharf", "Blurred")], ["black", L("Schwarz", "Black")], ["gradient", L("Verlauf", "Gradient")]], () => !settings.fill),
        toggle("faces", L("Gesichter im Bild halten", "Keep faces in view"), L("Wählt beim Füllen den Ausschnitt passend, solange du ihn nicht selbst festlegst", "Chooses a suitable crop when filling, unless you set it yourself"), () => settings.faces !== undefined),
        toggle("collage", "Collage", L("Mehrere Hochformatfotos nebeneinander", "Several portrait photos side by side")),
        segment("collage_max", L("Bilder je Collage", "Images per collage"), "", [[2, "2"], [3, "3"], [4, "4"]], () => settings.collage),
      ],
      "Widgets": [
        toggle("clock", L("Uhr und Datum", "Clock and date"), ""),
        toggle("caption", L("Beschreibung", "Caption"), L("Den Text legst du unter „Fotos“ am Bild fest", "Set the text on the image under “Photos”")),
        toggle("sender", L("Absender", "Sender"), L("Zeigt „Von …“ bei Fotos, die per Handy kamen. Braucht die Beschreibung.", "Shows “From …” on photos sent by phone. Requires the caption.")),
        toggle("weather", L("Wetter", "Weather"), ""),
        select("weather_entity", L("Wetterstandort", "Weather location"), "", () => [["", L("Automatisch", "Automatic")], ...this._weather.map((w) => [w.id, w.name])], () => settings.weather),
        segment("unit", L("Temperatureinheit", "Temperature unit"), "", [["C", "Celsius"], ["F", "Fahrenheit"]], () => settings.weather),
      ],
      [L("Schlafmodus", "Sleep mode")]: [
        toggle("standby", L("Schlafmodus nach Zeitplan", "Sleep mode on schedule"), L("Das Display geht aus und lässt sich durch Berühren aufwecken", "The display turns off and wakes up when touched")),
        plans(),
      ],
      "Panel": [
        panel(),
        others(),
        address(),
        select("idle", L("Zurück zur Diashow", "Return to slideshow"), L("Zeit ohne Berührung", "Time without touch"), seconds([15, 30, 60, 120, 300, 600])),
      ],
      "Video": [
        range("volume", L("Lautstärke", "Volume"), "", 0),
        select("video", L("Wiedergabe", "Playback"), "", [["loop", L("Wiederholen, bis die Anzeigedauer abläuft", "Repeat until the display time ends")], ["once", L("Einmal abspielen", "Play once")], ["next", L("Einmal abspielen und fortfahren", "Play once and continue")]]),
        toggle("autoplay", L("Automatische Wiedergabe", "Autoplay"), L("Sonst erscheint nur das erste Bild", "Otherwise only the first frame is shown")),
        toggle("automute", L("Automatisch stumm", "Mute automatically"), L("10 Minuten nach der letzten Berührung", "10 minutes after the last touch")),
      ],
    };
    const body = el("div", { hidden: true });
    const tabs = el("div", { className: "tabs" });
    tabs.setAttribute("role", "tablist");
    const names = Object.keys(panes);
    const views = names.map((n) => el("div", { className: "pane" }, ...panes[n]));
    const open = (n) => { [...tabs.children].forEach((b, i) => b.setAttribute("aria-selected", String(i === n))); views.forEach((v, i) => { v.hidden = i !== n; }); };
    names.forEach((n, i) => { const b = el("button", { type: "button", textContent: n }); b.setAttribute("role", "tab"); b.addEventListener("click", () => open(i)); tabs.append(b); });
    open(0);
    const wait = el("p", { className: "muted pane", textContent: L("Die Einstellungen erscheinen, sobald sich der Rahmen zum ersten Mal gemeldet hat.", "The settings appear as soon as the frame has connected for the first time.") });
    body.append(tabs, ...views, wait);
    const name = el("b"), place = el("span", { className: "muted" }), dot = el("i", { className: "dot" }), state = el("span");
    const pic = el("span", { className: "pic" });
    pic.innerHTML = icon("frame");
    pic.append(el("canvas", { width: 480, height: 300, hidden: true }));
    const head = el("button", { type: "button", className: "head" }, pic, el("span", { className: "names" }, name, place), el("span", { className: "chip" }, state, dot));
    const card = el("div", { className: "card" }, head, body);
    if (this._hass.user.is_admin) {
      head.insertAdjacentHTML("beforeend", '<svg class="arrow" viewBox="0 0 24 24"><path d="M7.41,8.58L12,13.17L16.59,8.58L18,10L12,16L6,10L7.41,8.58Z"/></svg>');
      const show = (on) => { body.hidden = !on; card.classList.toggle("open", on); head.setAttribute("aria-expanded", String(on)); };
      head.addEventListener("click", () => show(body.hidden));
      show(this._frames.length === 1);
    } else head.disabled = true;
    card.dataset.id = id;
    card.update = (f) => {
      settings = f.settings;
      path = f.path;
      name.textContent = f.name;
      place.textContent = f.settings.place || "";
      const pending = f.online && f.ready && !f.synced;
      dot.className = `dot${pending ? " wait" : f.online ? " on" : ""}`;
      state.textContent = pending ? L("Wird übernommen …", "Applying …") : f.online ? L("Verbunden", "Connected") : L("Nicht verbunden", "Not connected");
      tabs.hidden = !f.ready;
      wait.hidden = f.ready;
      if (!f.ready) views.forEach((v) => { v.hidden = true; });
      else if (views.every((v) => v.hidden)) open(0);
      if (f.ready) updates.forEach((u) => u(f));
    };
    return card;
  }
  /** Fuellt dieses Bild den Rahmen? Ohne eigene Vorgabe gilt die Einstellung des ersten passenden Rahmens. */
  _shows(image, id) { return !image.pending && (image.frames === null || image.frames.includes(id)); }
  _fills(image, fit) {
    if (fit) return fit === "fill";
    const f = this._frames.find((x) => x.ready && (this._shows(image, x.id)));
    return f ? f.settings.fill !== false : true;
  }
  _adjust(image, img) {
    let v = { ...VIEW, ...image.view }, room = [0, 0];
    const canvas = el("canvas", { width: 1280, height: 800, tabIndex: 0 });
    canvas.setAttribute("role", "img");
    canvas.setAttribute("aria-label", L("Vorschau. Ausschnitt mit den Pfeiltasten oder durch Ziehen verschieben.", "Preview. Move the crop with the arrow keys or by dragging."));
    const seg = el("div", { className: "seg" });
    const zoom = el("input", { type: "range", min: 100, max: 300, step: 5, ariaLabel: "Zoom" });
    const zoomLine = el("label", { className: "line" }, "Zoom", zoom);
    const hint = el("div", { className: "muted" });
    const show = () => {
      const fill = this._fills(image, v.fit);
      room = draw(canvas, img, v, fill);
      [...seg.children].forEach((b) => b.setAttribute("aria-pressed", String(b.value === v.fit)));
      zoom.value = v.zoom;
      zoomLine.hidden = !fill;
      hint.textContent = (fill ? L("Zum Verschieben des Ausschnitts am Bild ziehen.", "Drag the image to move the crop.") : L("Das Bild wird vollständig gezeigt.", "The whole image is shown.")) + (image.frames === null && this._frames.length > 1 ? L(" Gilt auf allen Rahmen.", " Applies to all frames.") : "");
    };
    for (const [value, text] of [["", L("Wie am Rahmen", "As set on the frame")], ["fill", L("Füllen", "Fill")], ["fit", L("Ganz zeigen", "Show whole image")]]) {
      const b = el("button", { value, textContent: text });
      b.addEventListener("click", () => { v.fit = value; show(); });
      seg.append(b);
    }
    const move = (dx, dy) => {
      const at = (p, d, r) => (Math.abs(r) < 1 ? p : Math.min(100, Math.max(0, p + d * 100 / r)));
      v.x = at(v.x, dx, room[0]); v.y = at(v.y, dy, room[1]);
      show();
    };
    let last = null;
    canvas.addEventListener("pointerdown", (e) => { last = e; canvas.setPointerCapture(e.pointerId); });
    canvas.addEventListener("pointermove", (e) => {
      if (!last) return;
      const k = canvas.width / canvas.clientWidth;
      move((e.clientX - last.clientX) * k, (e.clientY - last.clientY) * k);
      last = e;
    });
    for (const n of ["pointerup", "pointercancel"]) canvas.addEventListener(n, () => { last = null; });
    canvas.addEventListener("keydown", (e) => {
      const d = { ArrowLeft: [40, 0], ArrowRight: [-40, 0], ArrowUp: [0, 40], ArrowDown: [0, -40] }[e.key];
      if (d) { e.preventDefault(); move(...d); }
    });
    zoom.addEventListener("input", () => { v.zoom = Number(zoom.value); show(); });
    const button = (textContent, run, className = "quiet") => { const b = el("button", { textContent, className }); b.addEventListener("click", run); return b; };
    // Der Ausschnitt dreht sich mit
    const turn = (right) => () => { v = { ...v, rotate: (v.rotate + (right ? 90 : 270)) % 360, x: right ? 100 - v.y : v.y, y: right ? v.x : 100 - v.x }; show(); };
    const box = el("dialog", {},
      el("h2", { textContent: image.name }), canvas, hint,
      el("div", { className: "line" }, seg, button(L("Links drehen", "Rotate left"), turn(false)), button(L("Rechts drehen", "Rotate right"), turn(true)), button(L("Zurücksetzen", "Reset"), () => { v = { ...VIEW }; show(); })),
      zoomLine,
      el("div", { className: "line end" }, button(L("Abbrechen", "Cancel"), () => box.close()), button(L("Speichern", "Save"), () => {
        box.close();
        this._try(() => this._api(`images/${image.id}`, "POST", { view: { ...v, x: Math.round(v.x), y: Math.round(v.y) } }));
      }, "")));
    box.addEventListener("close", () => box.remove());
    this.shadowRoot.append(box);
    show();
    box.showModal();
  }
  /** Namen aller Alben, mit Rahmen nur die, die er zeigen kann. */
  _albumNames(id) {
    const names = new Set((this._images || []).filter((i) => !id || this._shows(i, id)).flatMap((i) => i.albums || []));
    if (id) (this._frames.find((f) => f.id === id)?.albums || []).forEach((n) => names.add(n));
    return [...names].sort((a, b) => a.localeCompare(b));
  }
  /** Umschalter je Rahmen: zeigt nur seine Bilder und laesst sie auf einmal auswaehlen. */
  _renderByFrame() {
    const waiting = this._images.filter((i) => i.pending).length;
    if (!(this._frame === "?" ? waiting : this._frames.some((f) => f.id === this._frame))) this._frame = "";
    const count = (f) => this._images.filter((i) => this._shows(i, f.id)).length;
    const bar = this.$("byframe");
    bar.hidden = !this._frames.length;
    const key = JSON.stringify([this._frame, waiting, this._images.length, this._frames.map((f) => [f.id, f.name, count(f), f.settings?.album])]);
    if (bar.dataset.key === key) return;
    bar.dataset.key = key;
    const chip = (text, id) => {
      const b = el("button", { textContent: text });
      b.setAttribute("aria-pressed", String(this._frame === id));
      b.addEventListener("click", () => { this._frame = id; this._renderByFrame(); this._arrange(); });
      return b;
    };
    bar.replaceChildren(chip(L("Alle Rahmen", "All frames"), ""), ...this._frames.map((f) => chip(`${f.name} (${count(f)})`, f.id)), ...(waiting ? [chip(L(`Zur Freigabe (${waiting})`, `To approve (${waiting})`), "?")] : []));
    const frame = this._frames.find((f) => f.id === this._frame);
    if (!frame) return;
    const choose = el("button", { className: "new", textContent: L("Bilder auswählen", "Choose images") });
    choose.addEventListener("click", () => this._editFrameImages(frame));
    bar.append(choose);
    if (frame.settings?.album) bar.append(el("div", { className: "muted", textContent: L(`Eingestellt ist das Album „${frame.settings.album}“, davon erscheinen nur die Bilder dieses Rahmens.`, `The album “${frame.settings.album}” is set, only images of this frame appear from it.`) }));
  }
  _renderAlbums() {
    const names = this._albumNames();
    if (this._album && !names.includes(this._album)) this._album = "";
    const count = (n) => this._images.filter((i) => (i.albums || []).includes(n)).length;
    const key = JSON.stringify([this._album, this._images.length, names.map((n) => [n, count(n)])]);
    const bar = this.$("albums");
    this.$("library").hidden = !this._images.length;
    if (bar.dataset.key === key) return;
    bar.dataset.key = key;
    const chip = (text, name) => {
      const b = el("button", { textContent: text });
      b.setAttribute("aria-pressed", String((this._album || "") === name));
      b.addEventListener("click", () => { this._album = name; this._renderAlbums(); this._arrange(); });
      return b;
    };
    const add = el("button", { className: "new", textContent: L("+ Neues Album", "+ New album") });
    add.addEventListener("click", () => this._editAlbum(""));
    bar.replaceChildren(chip(L(`Alle Fotos (${this._images.length})`, `All photos (${this._images.length})`), ""), ...names.map((n) => chip(`${n} (${count(n)})`, n)), ...(this._images.some((i) => i.albums) ? [add] : []));
    const tools = this.$("albumtools");
    tools.replaceChildren();
    if (!this._album) return;
    const name = this._album;
    const edit = el("button", { className: "quiet", textContent: L("Album bearbeiten", "Edit album") });
    edit.addEventListener("click", () => this._editAlbum(name));
    const drop = el("button", { className: "quiet", textContent: L("Album auflösen", "Dissolve album") });
    drop.addEventListener("click", () => { this._ask(L(`Album „${name}“ auflösen? Die Bilder bleiben erhalten.`, `Dissolve album “${name}”? The images are kept.`), () => this._try(() => this._api("albums", "POST", { old: name, name: "" }))); });
    tools.append(edit, drop);
  }
  /** Filter und Sortierung auf das Raster anwenden. */
  _arrange() {
    const taken = (i) => i.taken || Date.parse(i.added) / 1000;
    const added = (a, b) => Date.parse(a.added) - Date.parse(b.added);
    const by = { new: (a, b) => added(b, a), old: added, taken: (a, b) => taken(b) - taken(a), takenold: (a, b) => taken(a) - taken(b), name: (a, b) => a.name.localeCompare(b.name, undefined, { numeric: true }) }[this.$("sort").value];
    const figs = [...this.$("grid").children];
    const sorted = figs.slice().sort((a, b) => by(a.image, b.image));
    if (sorted.some((f, n) => f !== figs[n]) && !this.$("grid").contains(this.shadowRoot.activeElement)) this.$("grid").append(...sorted);
    for (const f of figs) f.hidden = (Boolean(this._album) && !(f.image.albums || []).includes(this._album)) || (this._frame === "?" ? !f.image.pending : Boolean(this._frame) && !this._shows(f.image, this._frame));
  }
  /** Bilder zum Antippen, chosen wird dabei geaendert. */
  _picker(chosen, changed, pending = true) {
    return el("div", { className: "pick" }, ...[...this.$("grid").children].filter((f) => pending || !f.image.pending).map((f) => {
      const b = el("button", { type: "button", title: f.image.name, ariaLabel: f.image.name }), c = el("canvas", { width: 240, height: 150 }), img = f.querySelector("img");
      if (img.naturalWidth) draw(c, img, { ...VIEW, ...f.image.view }, this._fills(f.image, (f.image.view || {}).fit));
      b.update = () => b.setAttribute("aria-pressed", String(chosen.has(f.image.id)));
      b.addEventListener("click", () => {
        if (!chosen.delete(f.image.id)) chosen.add(f.image.id);
        b.update();
        changed();
      });
      b.update();
      b.append(c);
      return b;
    }));
  }
  /** Fenster mit Abbrechen und Speichern. submit liefert false, wenn es offen bleiben soll. */
  _dialog(title, content, save, submit, close = L("Abbrechen", "Cancel")) {
    const cancel = el("button", { type: "button", className: "quiet set", textContent: close });
    const form = el("form", {}, el("h2", { textContent: title }), ...content, el("div", { className: "line end" }, cancel, save));
    const box = el("dialog", {}, form);
    cancel.addEventListener("click", () => box.close());
    form.addEventListener("submit", (e) => { e.preventDefault(); if (submit() === false) return; box.close(); });
    box.addEventListener("close", () => box.remove());
    this.shadowRoot.append(box);
    box.showModal();
  }
  /** Rueckfrage vor dem Loeschen. Der Text beginnt mit der Frage, danach folgt die Erklaerung. */
  _ask(text, run) {
    const cut = text.indexOf("? ") + 1, question = cut ? text.slice(0, cut) : text;
    const verb = question.replace("?", "").split(" ");
    const label = german ? verb.pop() : verb[0];
    this._dialog(question, cut ? [el("p", { textContent: text.slice(cut + 1) })] : [], el("button", { type: "submit", className: "danger", textContent: label[0].toUpperCase() + label.slice(1) }), run);
  }
  _editFrameImages(frame) {
    const chosen = new Set(this._images.filter((i) => this._shows(i, frame.id)).map((i) => i.id));
    const save = el("button", { type: "submit", textContent: L("Speichern", "Save") });
    const count = el("div", { className: "muted" });
    const show = () => { count.textContent = L(`${chosen.size} von ${images.length} ausgewählt`, `${chosen.size} of ${images.length} selected`); };
    const images = this._images.filter((i) => !i.pending);
    const pick = this._picker(chosen, show, false);
    const set = (text, ids) => {
      const b = el("button", { type: "button", className: "quiet set", textContent: text });
      b.addEventListener("click", () => { chosen.clear(); ids().forEach((i) => chosen.add(i)); [...pick.children].forEach((c) => c.update()); show(); });
      return b;
    };
    const quick = el("div", { className: "line" }, set(L("Alle auswählen", "Select all"), () => images.map((i) => i.id)), set(L("Keine auswählen", "Select none"), () => []));
    show();
    this._dialog(L(`Bilder für „${frame.name}“`, `Images for “${frame.name}”`), [quick, pick, count], save, () => {
      this._try(() => this._api("frame_images", "POST", { frame: frame.id, images: [...chosen] }));
    });
  }
  /** Haken fuer alle und einzelne Rahmen. value() liefert null fuer alle. */
  _frameChecks(frames) {
    const check = (text, checked) => {
      const box = el("input", { type: "checkbox", checked });
      return [box, el("label", { className: "check" }, box, el("span", { textContent: text }))];
    };
    const [all, allRow] = check(L("Alle Rahmen, auch künftige", "All frames, including future ones"), frames === null);
    const rows = this._frames.map((f) => [f.id, ...check(f.name, frames === null || frames.includes(f.id))]);
    const sync = () => rows.forEach(([, box]) => { box.disabled = all.checked; if (all.checked) box.checked = true; });
    all.addEventListener("change", sync);
    sync();
    return { rows: [allRow, ...rows.map(([, , row]) => row)], value: () => all.checked ? null : rows.filter(([, box]) => box.checked).map(([id]) => id) };
  }
  /** Rahmen eines einzelnen Bildes. */
  _editFrames(image) {
    const checks = this._frameChecks(image.frames);
    this._dialog(L("Auf welchen Rahmen?", "On which frames?"), checks.rows, el("button", { type: "submit", textContent: L("Speichern", "Save") }), () => {
      this._try(() => this._api(`images/${image.id}`, "POST", { frames: checks.value() }));
    });
  }
  _frameNames(frames) {
    return frames === null ? L("Alle Rahmen", "All frames") : this._frames.filter((f) => frames.includes(f.id)).map((f) => f.name).join(", ") || L("Kein Rahmen", "No frame");
  }
  _renderInvites(invites) {
    const box = this.$("invites");
    const key = JSON.stringify([invites, this._frames.map((f) => [f.id, f.name])]);
    if (box.dataset.key === key) return;
    box.dataset.key = key;
    const date = (d) => new Date(`${d}T12:00`).toLocaleDateString(german ? "de" : "en", { day: "numeric", month: "long", year: "numeric" });
    box.replaceChildren(...invites.map((i) => {
      const button = (text, run, kind = "") => { const b = el("button", { className: `quiet ${kind}`, textContent: text, ariaLabel: `${text}: ${i.name}` }); b.addEventListener("click", run); return b; };
      const facts = [this._frameNames(i.frames)];
      if (i.album) facts.push(`Album „${i.album}“`);
      facts.push(i.until ? i.valid ? L(`gültig bis ${date(i.until)}`, `valid until ${date(i.until)}`) : L(`abgelaufen am ${date(i.until)}`, `expired on ${date(i.until)}`) : L("gültig bis zum Sperren", "valid until revoked"));
      if (i.approve) facts.push(L("mit Freigabe", "with approval"));
      facts.push(i.count === 1 ? L("1 Foto", "1 photo") : L(`${i.count} Fotos`, `${i.count} photos`));
      return el("div", { className: "invite" }, el("div", {}, el("b", { textContent: i.name }), el("div", { className: "muted", textContent: facts.join(" · ") })), el("div", { className: "line" },
        ...(i.valid ? [button(L("Link zeigen", "Show link"), () => this._showLink(i), "set")] : []),
        button(L("Ändern", "Edit"), () => this._editInvite(i), "set"),
        button(L("Sperren", "Revoke"), () => { this._ask(L(`Einladung „${i.name}“ sperren? Der Link funktioniert dann nicht mehr, gesendete Fotos bleiben.`, `Revoke the invitation “${i.name}”? The link stops working, sent photos are kept.`), () => this._try(() => this._api(`invites/${i.id}`, "DELETE"))); })));
    }));
    if (!invites.length) box.append(el("p", { className: "blank", innerHTML: `${icon("invites")}${L("Noch keine Einladung angelegt.", "No invitation created yet.")}` }));
  }
  _editInvite(old) {
    const name = el("input", { type: "text", maxLength: 40, required: true, value: old?.name || "", placeholder: L("Zum Beispiel Oma", "For example Grandma") });
    const checks = this._frameChecks(old ? old.frames : null);
    const names = this._albumNames();
    if (old?.album && !names.includes(old.album)) names.push(old.album);
    const album = el("select", {}, new Option(L("Kein Album", "No album"), ""), ...names.map((n) => new Option(n, n)));
    album.value = old?.album || "";
    const until = el("input", { type: "date", value: old?.until || "" });
    const approve = el("input", { type: "checkbox", checked: Boolean(old?.approve) });
    this._dialog(old ? L("Einladung ändern", "Edit invitation") : L("Neue Einladung", "New invitation"), [
      el("label", {}, L("Von wem?", "From whom?"), name), el("h3", { textContent: L("Auf welchen Rahmen?", "On which frames?") }), ...checks.rows,
      el("label", {}, "Album", album), el("label", {}, L("Gültig bis (leer: bis zum Sperren)", "Valid until (empty: until revoked)"), until),
      el("label", { className: "check" }, approve, el("span", { textContent: L("Fotos erst nach meiner Freigabe zeigen", "Show photos only after my approval") })),
    ], el("button", { type: "submit", textContent: L("Speichern", "Save") }), () => {
      if (!name.value.trim()) return false;
      this._try(async () => {
        const { id } = await (await this._api("invites", "POST", { id: old?.id, name: name.value, frames: checks.value(), album: album.value, until: until.value, approve: approve.checked })).json();
        const invite = old ? null : (await (await this._api("invites")).json()).find((i) => i.id === id);
        if (invite?.valid) this._showLink(invite);
      });
    });
  }
  _showLink(i) {
    const n = i.qr.length, c = el("canvas", { width: n * 8, height: n * 8, className: "qr" }), g = c.getContext("2d");
    c.setAttribute("role", "img");
    c.setAttribute("aria-label", L("QR-Code zum Link", "QR code for the link"));
    g.fillStyle = "#fff"; g.fillRect(0, 0, c.width, c.height); g.fillStyle = "#000";
    i.qr.forEach((row, y) => [...row].forEach((v, x) => { if (v === "1") g.fillRect(x * 8, y * 8, 8, 8); }));
    const link = el("input", { type: "text", readOnly: true, value: i.url, ariaLabel: "Link" });
    link.addEventListener("focus", () => link.select());
    const send = el("button", { type: "submit", textContent: L("Link kopieren", "Copy link") });
    const content = [c, link];
    if (navigator.share) {
      const share = el("button", { type: "button", className: "quiet set", textContent: L("Teilen", "Share") });
      share.addEventListener("click", () => navigator.share({ url: i.url }).catch(() => {}));
      content.push(share);
    }
    if (!i.external) content.push(el("p", { className: "muted", textContent: L("Dein Home Assistant hat keine Adresse für unterwegs. Der Link funktioniert nur im eigenen WLAN.", "Your Home Assistant has no external address. The link only works in your own Wi-Fi.") }));
    this._dialog(L(`Link für „${i.name}“`, `Link for “${i.name}”`), content, send, () => {
      link.select();
      if (navigator.clipboard) navigator.clipboard.writeText(i.url).catch(() => {}); else document.execCommand("copy");
      send.textContent = L("Kopiert", "Copied");
      return false;
    }, L("Schließen", "Close"));
  }
  _editAlbum(old) {
    const chosen = new Set(this._images.filter((i) => old && (i.albums || []).includes(old)).map((i) => i.id));
    const name = el("input", { type: "text", maxLength: 60, required: true, value: old, placeholder: L("Zum Beispiel Urlaub", "For example vacation") });
    const save = el("button", { type: "submit", textContent: L("Speichern", "Save") });
    const count = el("div", { className: "muted" });
    const show = () => { save.disabled = !chosen.size; count.textContent = chosen.size ? L(`${chosen.size} ausgewählt`, `${chosen.size} selected`) : L("Wähle die Bilder für das Album aus", "Choose the images for the album"); };
    const pick = this._picker(chosen, show);
    show();
    this._dialog(old ? L("Album bearbeiten", "Edit album") : L("Neues Album", "New album"), [el("label", {}, "Name", name), pick, count], save, () => {
      const to = name.value.trim();
      if (!to) return false;
      this._try(async () => { await this._api("albums", "POST", { old, name: to, images: [...chosen] }); this._album = to; });
    });
  }
  _renderImages(images) {
    this._images = images;
    const grid = this.$("grid");
    const byId = new Map([...grid.children].map((c) => [c.dataset.id, c]));
    const ids = new Set(images.map((i) => i.id));
    byId.forEach((c, id) => { if (!ids.has(id)) { URL.revokeObjectURL(c.querySelector("img").src); c.remove(); } });
    for (const i of images) {
      let fig = byId.get(i.id);
      if (!fig) {
        const img = el("img", { alt: "" });
        const canvas = el("canvas", { width: 480, height: 300 });
        canvas.setAttribute("role", "img");
        canvas.setAttribute("aria-label", i.name);
        const edit = el("button", { title: L("Anpassen", "Adjust"), innerHTML: icon("edit") });
        edit.setAttribute("aria-label", L(`${i.name} anpassen`, `Adjust ${i.name}`));
        const adjust = () => { if (img.naturalWidth) this._adjust(fig.image, img); };
        edit.addEventListener("click", adjust);
        canvas.addEventListener("click", adjust);
        img.addEventListener("load", () => fig.draw(true));
        const del = el("button", { title: L("Löschen", "Delete"), innerHTML: icon("trash") });
        del.setAttribute("aria-label", L(`${i.name} löschen`, `Delete ${i.name}`));
        del.addEventListener("click", () => { this._ask(L(`„${i.name}“ löschen? Das Bild verschwindet auch von den Rahmen.`, `Delete “${i.name}”? The image also disappears from the frames.`), () => this._try(() => this._api(`images/${i.id}`, "DELETE"))); });
        const where = el("button", { className: "quiet where" });
        where.addEventListener("click", () => this._editFrames(fig.image));
        const caption = el("input", { type: "text", maxLength: 200, placeholder: L("Beschreibung", "Caption"), ariaLabel: L(`Beschreibung für ${i.name}`, `Caption for ${i.name}`) });
        caption.addEventListener("change", () => this._try(() => this._api(`images/${i.id}`, "POST", { caption: caption.value.trim() })));
        const release = el("button", { className: "release", textContent: L("Freigeben", "Approve") });
        release.addEventListener("click", () => this._try(() => this._api(`images/${i.id}`, "POST", { pending: false })));
        fig = el("figure", {}, img, el("div", { className: "shot" }, canvas, el("div", { className: "tools" }, edit, del)), release, el("figcaption", {}, el("span", { textContent: i.name, title: i.name }), caption, where));
        const figure = fig;
        let drawn = "";
        fig.draw = (force) => {
          const v = { ...VIEW, ...figure.image.view }, fill = this._fills(figure.image, v.fit), key = JSON.stringify([v, fill]);
          if (force || key !== drawn) { drawn = key; draw(canvas, img, v, fill); this._previews(); }
        };
        fig.dataset.id = i.id;
        grid.prepend(fig);
        this._api(`images/${i.id}`).then((r) => r.blob()).then((b) => { img.src = URL.createObjectURL(b); }).catch(() => {});
      }
      fig.image = i;
      fig.draw(false);
      const caption = fig.querySelector("input");
      if (this.shadowRoot.activeElement !== caption) caption.value = i.caption || "";
      fig.querySelector(".release").hidden = !i.pending;
      const title = fig.querySelector("figcaption span");
      title.textContent = i.from ? L(`Von ${i.from}`, `From ${i.from}`) : i.name;
      const where = fig.querySelector(".where");
      where.innerHTML = icon("screen");
      where.append(el("span", { textContent: this._frameNames(i.frames) }));
      where.title = where.textContent;
      where.setAttribute("aria-label", L(`Rahmen für ${i.name}: ${where.textContent}`, `Frames for ${i.name}: ${where.textContent}`));
      where.hidden = this._frames.length < 2 && i.frames === null;
    }
    this.$("empty").hidden = images.length > 0;
    this._renderByFrame();
    this._renderAlbums();
    this._arrange();
    this._previews();
  }
  /** Vorschau je Rahmen: das neueste Foto, das er zeigen kann. */
  _previews() {
    const figs = [...this.$("grid").children].filter((f) => f.querySelector("img").naturalWidth).sort((a, b) => Date.parse(b.image.added) - Date.parse(a.image.added));
    for (const card of this.$("frames").children) {
      const album = this._frames.find((f) => f.id === card.dataset.id)?.settings?.album;
      const fig = figs.find((f) => this._shows(f.image, card.dataset.id) && (!album || (f.image.albums || []).includes(album)));
      const canvas = card.querySelector("canvas"), v = { ...VIEW, ...fig?.image.view };
      const fill = fig && this._fills(fig.image, v.fit), key = JSON.stringify([fig?.dataset.id, v, fill]);
      canvas.hidden = !fig;
      if (!fig || canvas.dataset.key === key) continue;
      canvas.dataset.key = key;
      draw(canvas, fig.querySelector("img"), v, fill);
    }
  }
  async _upload(files) {
    if (!files.length || this._busy) return;
    this._busy = true;
    this.$("file").disabled = true;
    const target = this.$("targetbox").hidden ? "*" : this.$("target").value;
    const query = target === "*" ? "" : `?frame=${encodeURIComponent(target)}`;
    const errors = [];
    for (const [n, file] of files.entries()) {
      this.$("progress").textContent = L(`Lade ${n + 1} von ${files.length} hoch …`, `Uploading ${n + 1} of ${files.length} …`);
      const body = new FormData();
      body.append("file", file, file.name);
      try { await this._api(`images${query}`, "POST", body); } catch (e) { errors.push(`${file.name}: ${e.message}`); }
    }
    this.$("progress").textContent = L(`${files.length - errors.length} von ${files.length} hochgeladen`, `${files.length - errors.length} of ${files.length} uploaded`);
    this.$("error").textContent = errors.join("\n");
    this.$("file").disabled = false;
    this._busy = false;
    this._refresh();
  }
  _clearCode() { this.$("code").textContent = ""; this.$("codehint").textContent = ""; this._pairing = null; }
  _pair() {
    return this._try(async () => {
      const d = await (await this._api("code", "POST")).json();
      this._pairing = new Set(this._frames.filter((f) => f.online).map((f) => f.id));
      this.$("code").replaceChildren(...[...d.code].map((c) => el("span", { textContent: c })));
      this.$("codehint").textContent = L("Am Rahmen eingeben: 2 Sekunden oben links halten, dann „Home Assistant“ und „Rahmen koppeln“. Der Code gilt 10 Minuten und für einen Rahmen.", "Enter it on the frame: hold the top left corner for 2 seconds, then “Home Assistant” and “Pair frame”. The code is valid for 10 minutes and for one frame.");
      clearTimeout(this._codeTimer);
      this._codeTimer = setTimeout(() => this._clearCode(), d.seconds * 1000);
    });
  }
}
customElements.define("wandpanel-panel", WandpanelPanel);
