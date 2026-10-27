// Generuje poglądowe (niefunkcjonalne) kody kreskowe i QR na makietach.
function rng(seed) {
  let s = seed >>> 0;
  return () => (s = (s * 1664525 + 1013904223) >>> 0) / 4294967296;
}

function drawBarcode(el, seed, unit) {
  const r = rng(seed);
  unit = unit || 3;
  let html = "";
  const guard = () => { html += `<span style="width:${unit}px"></span><span class="w" style="width:${unit}px"></span><span style="width:${unit}px"></span>`; };
  guard();
  for (let i = 0; i < 46; i++) {
    const w = 1 + Math.floor(r() * 3);
    html += `<span class="${i % 2 ? "" : "w"}" style="width:${w * unit / 1.6}px"></span>`;
    if (i === 22) { html += `<span class="w" style="width:${unit}px"></span>`; guard(); }
  }
  guard();
  el.innerHTML = html;
}

function drawQR(el, seed, size, px) {
  const r = rng(seed);
  const n = size || 25;
  px = px || 7;
  el.style.gridTemplateColumns = `repeat(${n}, ${px}px)`;
  const finder = (x, y, ox, oy) => {
    const dx = x - ox, dy = y - oy;
    if (dx < 0 || dy < 0 || dx > 6 || dy > 6) return null;
    if (dx === 0 || dy === 0 || dx === 6 || dy === 6) return true;
    if (dx >= 2 && dx <= 4 && dy >= 2 && dy <= 4) return true;
    return false;
  };
  const sep = (x, y, ox, oy) => x >= ox - 1 && x <= ox + 7 && y >= oy - 1 && y <= oy + 7;
  let html = "";
  for (let y = 0; y < n; y++) {
    for (let x = 0; x < n; x++) {
      let v = finder(x, y, 0, 0);
      if (v === null) v = finder(x, y, n - 7, 0);
      if (v === null) v = finder(x, y, 0, n - 7);
      if (v === null) {
        if (sep(x, y, 0, 0) || sep(x, y, n - 7, 0) || sep(x, y, 0, n - 7)) v = false;
        else if (y === 6) v = x % 2 === 0;
        else if (x === 6) v = y % 2 === 0;
        else v = r() > 0.5;
      }
      html += `<div style="height:${px}px" class="${v ? "b" : ""}"></div>`;
    }
  }
  el.innerHTML = html;
}

document.querySelectorAll("[data-barcode]").forEach(el => drawBarcode(el, +el.dataset.barcode, +el.dataset.unit || 3));
document.querySelectorAll("[data-qr]").forEach(el => drawQR(el, +el.dataset.qr, +el.dataset.n || 25, +el.dataset.px || 7));
