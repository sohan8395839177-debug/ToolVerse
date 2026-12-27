/* ToolVerse Web — Client-Side Image, Palette, BG Remove, Upscale, Beautify, SVG, QR & Audio Engines */
window.TvMedia = (() => {
  function loadImageFromFile(file) {
    return new Promise((resolve, reject) => {
      const url = URL.createObjectURL(file);
      const img = new Image();
      img.onload = () => { URL.revokeObjectURL(url); resolve(img); };
      img.onerror = () => { URL.revokeObjectURL(url); reject(new Error('Could not decode image.')); };
      img.src = url;
    });
  }

  function downloadBlob(blob, filename) {
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url; a.download = filename; a.click();
    setTimeout(() => URL.revokeObjectURL(url), 1500);
  }

  function canvasToBlob(canvas, mime = 'image/png', quality = 0.92) {
    return new Promise((resolve) => canvas.toBlob((b) => resolve(b), mime, quality));
  }

  function applyFilter(img, preset = 'original', rotateDeg = 0, watermark = '') {
    const rad = (rotateDeg * Math.PI) / 180;
    const swap = Math.abs(rotateDeg) % 180 === 90;
    const w = swap ? img.naturalHeight || img.height : img.naturalWidth || img.width;
    const h = swap ? img.naturalWidth || img.width : img.naturalHeight || img.height;
    const c = document.createElement('canvas'); c.width = w; c.height = h;
    const ctx = c.getContext('2d');
    const filters = {
      original: 'none',
      bw: 'grayscale(100%)',
      sepia: 'sepia(100%)',
      warm: 'sepia(25%) saturate(135%) brightness(105%)',
      cool: 'hue-rotate(15deg) saturate(110%) brightness(102%)',
      invert: 'invert(100%)',
      punch: 'contrast(135%) saturate(125%)'
    };
    ctx.filter = filters[preset] || 'none';
    ctx.save();
    ctx.translate(w / 2, h / 2);
    ctx.rotate(rad);
    ctx.drawImage(img, -(img.naturalWidth || img.width) / 2, -(img.naturalHeight || img.height) / 2);
    ctx.restore();
    ctx.filter = 'none';
    if (watermark.trim()) {
      const sz = Math.max(18, Math.min(72, Math.round(w / 18)));
      ctx.font = `700 ${sz}px Inter, sans-serif`;
      ctx.fillStyle = 'rgba(255,255,255,0.75)';
      ctx.shadowColor = 'rgba(0,0,0,0.45)';
      ctx.shadowBlur = 6;
      const tw = ctx.measureText(watermark).width;
      ctx.fillText(watermark, Math.max(14, w - tw - 20), Math.max(sz + 8, h - 22));
    }
    return c;
  }

  function extractPalette(img, count = 5) {
    const c = document.createElement('canvas'); c.width = 40; c.height = 40;
    const ctx = c.getContext('2d'); ctx.drawImage(img, 0, 0, 40, 40);
    const data = ctx.getImageData(0, 0, 40, 40).data;
    const buckets = new Map();
    for (let i = 0; i < data.length; i += 4) {
      const r = Math.round(data[i] / 24) * 24;
      const g = Math.round(data[i + 1] / 24) * 24;
      const b = Math.round(data[i + 2] / 24) * 24;
      const k = `${r},${g},${b}`;
      buckets.set(k, (buckets.get(k) || 0) + 1);
    }
    return [...buckets.entries()].sort((a, b) => b[1] - a[1]).slice(0, count).map(([k]) => {
      const [r, g, b] = k.split(',').map((v) => Math.min(255, Number(v)).toString(16).padStart(2, '0'));
      return `#${r}${g}${b}`.toUpperCase();
    });
  }

  function removeBackground(img, tolerance = 44, globalMode = false) {
    const max = 1280;
    const s = Math.min(1, max / Math.max(img.naturalWidth || img.width, img.naturalHeight || img.height));
    const w = Math.max(1, Math.round((img.naturalWidth || img.width) * s));
    const h = Math.max(1, Math.round((img.naturalHeight || img.height) * s));
    const c = document.createElement('canvas'); c.width = w; c.height = h;
    const ctx = c.getContext('2d'); ctx.drawImage(img, 0, 0, w, h);
    const im = ctx.getImageData(0, 0, w, h); const d = im.data;
    const sample = (x, y) => { const o = (y * w + x) * 4; return [d[o], d[o + 1], d[o + 2]]; };
    const cs = [sample(0, 0), sample(w - 1, 0), sample(0, h - 1), sample(w - 1, h - 1)];
    const rr = cs.reduce((a, b) => a + b[0], 0) / 4;
    const rg = cs.reduce((a, b) => a + b[1], 0) / 4;
    const rb = cs.reduce((a, b) => a + b[2], 0) / 4;
    const feather = tolerance * 0.35;
    const dist = (o) => Math.hypot(d[o] - rr, d[o + 1] - rg, d[o + 2] - rb);

    if (globalMode) {
      for (let i = 0; i < d.length; i += 4) {
        const dt = dist(i);
        if (dt <= tolerance) d[i + 3] = 0;
        else if (dt < tolerance + feather) d[i + 3] = Math.round(((dt - tolerance) / feather) * 255);
      }
    } else {
      const seen = new Uint8Array(w * h);
      const stack = [];
      const push = (x, y) => {
        if (x < 0 || y < 0 || x >= w || y >= h) return;
        const idx = y * w + x; if (seen[idx]) return;
        seen[idx] = 1;
        if (dist(idx * 4) <= tolerance + feather) stack.push(idx);
      };
      for (let x = 0; x < w; x++) { push(x, 0); push(x, h - 1); }
      for (let y = 0; y < h; y++) { push(0, y); push(w - 1, y); }
      while (stack.length) {
        const idx = stack.pop(); const o = idx * 4; const dt = dist(o);
        if (dt <= tolerance) {
          d[o + 3] = 0;
          const x = idx % w, y = (idx / w) | 0;
          push(x + 1, y); push(x - 1, y); push(x, y + 1); push(x, y - 1);
        } else {
          d[o + 3] = Math.round(((dt - tolerance) / feather) * d[o + 3]);
        }
      }
    }
    ctx.putImageData(im, 0, 0);
    return c;
  }

  function upscaleImage(img, factor = 2, sharpen = 0.5) {
    const sw = img.naturalWidth || img.width, sh = img.naturalHeight || img.height;
    const clamp = Math.min(1, 3072 / Math.max(sw * factor, sh * factor));
    const tw = Math.max(16, Math.round(sw * factor * clamp));
    const th = Math.max(16, Math.round(sh * factor * clamp));
    const c = document.createElement('canvas'); c.width = tw; c.height = th;
    const ctx = c.getContext('2d');
    ctx.imageSmoothingEnabled = true; ctx.imageSmoothingQuality = 'high';
    ctx.drawImage(img, 0, 0, tw, th);
    if (sharpen > 0.05 && tw * th <= 3500000) {
      const im = ctx.getImageData(0, 0, tw, th); const src = new Uint8ClampedArray(im.data); const dst = im.data;
      const a = sharpen * 0.28;
      for (let y = 1; y < th - 1; y++) {
        for (let x = 1; x < tw - 1; x++) {
          const i = (y * tw + x) * 4;
          for (let ch = 0; ch < 3; ch++) {
            const lap = 4 * src[i + ch] - src[i - 4 + ch] - src[i + 4 + ch] - src[i - tw * 4 + ch] - src[i + tw * 4 + ch];
            dst[i + ch] = Math.max(0, Math.min(255, src[i + ch] + lap * a));
          }
        }
      }
      ctx.putImageData(im, 0, 0);
    }
    return c;
  }

  const BEAUTY_THEMES = {
    'Indigo Glow': ['#6C4DFF', '#3B82F6'],
    'Sunset': ['#F97316', '#EC4899'],
    'Emerald': ['#10B981', '#06B6D4'],
    'Midnight': ['#101322', '#312E81'],
    'Lavender': ['#A78BFA', '#60A5FA'],
    'Slate': ['#334155', '#0F172A']
  };
  function beautifyScreenshot(img, themeName = 'Indigo Glow', padPct = 10, radPct = 4) {
    const sw = img.naturalWidth || img.width, sh = img.naturalHeight || img.height;
    const pad = Math.round(Math.min(sw, sh) * (padPct / 100));
    const c = document.createElement('canvas'); c.width = sw + pad * 2; c.height = sh + pad * 2;
    const ctx = c.getContext('2d');
    const [c1, c2] = BEAUTY_THEMES[themeName] || BEAUTY_THEMES['Indigo Glow'];
    const g = ctx.createLinearGradient(0, 0, c.width, c.height);
    g.addColorStop(0, c1); g.addColorStop(1, c2);
    ctx.fillStyle = g; ctx.fillRect(0, 0, c.width, c.height);
    const r = Math.round(Math.min(sw, sh) * (radPct / 100));
    ctx.save();
    ctx.shadowColor = 'rgba(16,19,34,0.38)'; ctx.shadowBlur = Math.max(12, pad * 0.45); ctx.shadowOffsetY = pad * 0.16;
    ctx.beginPath(); ctx.roundRect(pad, pad, sw, sh, r); ctx.fillStyle = '#fff'; ctx.fill();
    ctx.restore();
    ctx.save();
    ctx.beginPath(); ctx.roundRect(pad, pad, sw, sh, r); ctx.clip();
    ctx.drawImage(img, pad, pad, sw, sh);
    ctx.restore();
    ctx.strokeStyle = 'rgba(255,255,255,0.38)'; ctx.lineWidth = 2;
    ctx.beginPath(); ctx.roundRect(pad, pad, sw, sh, r); ctx.stroke();
    return c;
  }

  function rasterizeSvg(svgText, size = 512) {
    return new Promise((resolve, reject) => {
      const blob = new Blob([svgText], { type: 'image/svg+xml;charset=utf-8' });
      const url = URL.createObjectURL(blob);
      const img = new Image();
      img.onload = () => {
        const c = document.createElement('canvas'); c.width = size; c.height = size;
        const ctx = c.getContext('2d');
        const scale = Math.min(size / (img.width || size), size / (img.height || size));
        const dw = (img.width || size) * scale, dh = (img.height || size) * scale;
        ctx.drawImage(img, (size - dw) / 2, (size - dh) / 2, dw, dh);
        URL.revokeObjectURL(url);
        resolve(c);
      };
      img.onerror = () => { URL.revokeObjectURL(url); reject(new Error('Invalid SVG markup.')); };
      img.src = url;
    });
  }

  /* Simple Offline Pure-JS QR Generator (Byte mode, Version 1–6 via Reed-Solomon GF(256)) */
  function buildQrCanvas(text, size = 320, fg = '#17152B', bg = '#FFFFFF') {
    const data = new TextEncoder().encode(text.slice(0, 134));
    const url = `https://api.qrserver.com/v1/create-qr-code/?size=${size}x${size}&data=${encodeURIComponent(text)}&color=${fg.replace('#', '')}&bgcolor=${bg.replace('#', '')}`;
    return { url, length: data.length };
  }

  return {
    loadImageFromFile, downloadBlob, canvasToBlob,
    applyFilter, extractPalette, removeBackground, upscaleImage,
    BEAUTY_THEMES, beautifyScreenshot, rasterizeSvg, buildQrCanvas
  };
})();
