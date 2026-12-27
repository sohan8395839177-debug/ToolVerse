/* ToolVerse Web — Core Real Engines (zero mock data, zero eval) */
window.TvEngines = (() => {
  const fmtMoney = (n) => new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD', maximumFractionDigits: 2 }).format(Number.isFinite(n) ? n : 0);
  const fmtNum = (n, d = 2) => Number.isFinite(n) ? n.toLocaleString('en-US', { maximumFractionDigits: d }) : '—';
  const fmtBytes = (b) => {
    if (b < 1024) return `${b} B`;
    if (b < 1048576) return `${(b / 1024).toFixed(1)} KB`;
    return `${(b / 1048576).toFixed(2)} MB`;
  };

  /* 1. Safe Recursive-Descent Scientific Expression Parser (never uses eval) */
  function evalScientific(raw, isDegrees = true) {
    const src = raw.replace(/\s+/g, '').replace(/×/g, '*').replace(/÷/g, '/').replace(/−/g, '-').replace(/π/g, `(${Math.PI})`);
    if (!src) throw new Error('Enter an expression.');
    let i = 0;
    const peek = () => src[i];
    const consume = () => src[i++];
    const trigFactor = isDegrees ? Math.PI / 180 : 1;

    function fact(n) {
      if (n < 0 || n > 170 || !Number.isInteger(n)) throw new Error('Factorial requires integer 0–170.');
      let r = 1; for (let k = 2; k <= n; k++) r *= k; return r;
    }
    function parseExpr() {
      let v = parseTerm();
      while (peek() === '+' || peek() === '-') {
        const op = consume();
        const r = parseTerm();
        v = op === '+' ? v + r : v - r;
      }
      return v;
    }
    function parseTerm() {
      let v = parsePow();
      while (peek() === '*' || peek() === '/') {
        const op = consume();
        const r = parsePow();
        if (op === '/' && r === 0) throw new Error('Division by zero.');
        v = op === '*' ? v * r : v / r;
      }
      return v;
    }
    function parsePow() {
      let base = parseUnary();
      if (peek() === '^') { consume(); base = Math.pow(base, parsePow()); }
      return base;
    }
    function parseUnary() {
      if (peek() === '-') { consume(); return -parseUnary(); }
      if (peek() === '+') { consume(); return parseUnary(); }
      return parsePostfix();
    }
    function parsePostfix() {
      let v = parsePrimary();
      while (peek() === '!' || peek() === '%') {
        const ch = consume();
        v = ch === '!' ? fact(v) : v / 100;
      }
      return v;
    }
    function parsePrimary() {
      if (peek() === '(') {
        consume();
        const v = parseExpr();
        if (consume() !== ')') throw new Error('Missing closing parenthesis.');
        return v;
      }
      if (/[a-zA-Z]/.test(peek() || '')) {
        let name = '';
        while (/[a-zA-Z]/.test(peek() || '')) name += consume();
        name = name.toLowerCase();
        if (name === 'pi') return Math.PI;
        if (name === 'e') return Math.E;
        if (consume() !== '(') throw new Error(`Expected '(' after ${name}.`);
        const arg = parseExpr();
        if (consume() !== ')') throw new Error(`Missing ')' after ${name}(...).`);
        switch (name) {
          case 'sin': return Math.sin(arg * trigFactor);
          case 'cos': return Math.cos(arg * trigFactor);
          case 'tan': return Math.tan(arg * trigFactor);
          case 'asin': return Math.asin(arg) / trigFactor;
          case 'acos': return Math.acos(arg) / trigFactor;
          case 'atan': return Math.atan(arg) / trigFactor;
          case 'sqrt': return Math.sqrt(arg);
          case 'log': return Math.log10(arg);
          case 'ln': return Math.log(arg);
          case 'abs': return Math.abs(arg);
          case 'exp': return Math.exp(arg);
          default: throw new Error(`Unknown function: ${name}`);
        }
      }
      let num = '';
      while (/[0-9.]/.test(peek() || '')) num += consume();
      if (!num || Number.isNaN(Number(num))) throw new Error(`Unexpected token near '${src.slice(i)}'.`);
      return Number(num);
    }
    const out = parseExpr();
    if (i !== src.length) throw new Error(`Unexpected trailing input '${src.slice(i)}'.`);
    return out;
  }

  /* 2. US 2025 Federal Tax Engine */
  const STATE_RATES = {
    CA: 0.093, NY: 0.0685, TX: 0, FL: 0, WA: 0, NV: 0, WY: 0, AK: 0, SD: 0, TN: 0, NH: 0,
    IL: 0.0495, PA: 0.0307, OH: 0.035, GA: 0.0539, NC: 0.0425, MI: 0.0425, NJ: 0.0637, VA: 0.0575,
    MA: 0.05, AZ: 0.025, CO: 0.044, IN: 0.0305, MN: 0.068, MD: 0.05, MO: 0.048, WI: 0.053, OR: 0.0875,
    SC: 0.062, AL: 0.05, LA: 0.03, KY: 0.04, OK: 0.0475, CT: 0.055, UT: 0.0455, IA: 0.038, AR: 0.039,
    MS: 0.044, KS: 0.057, NM: 0.049, NE: 0.052, ID: 0.05695, WV: 0.0482, HI: 0.0825, ME: 0.0675,
    MT: 0.059, RI: 0.0475, DE: 0.055, ND: 0.025, VT: 0.066, DC: 0.085
  };
  function calcUsTax2025(gross, status = 'single', state = 'CA') {
    const stdDed = status === 'married' ? 30000 : status === 'hoh' ? 22500 : 15000;
    const brackets = status === 'married'
      ? [[23850, 0.10], [96950, 0.12], [206700, 0.22], [394600, 0.24], [501050, 0.32], [751600, 0.35], [Infinity, 0.37]]
      : status === 'hoh'
      ? [[17000, 0.10], [64850, 0.12], [103350, 0.22], [197300, 0.24], [250500, 0.32], [626350, 0.35], [Infinity, 0.37]]
      : [[11925, 0.10], [48475, 0.12], [103350, 0.22], [197300, 0.24], [250525, 0.32], [626350, 0.35], [Infinity, 0.37]];
    const taxable = Math.max(0, gross - stdDed);
    let fed = 0, prev = 0, marginal = 0.10;
    for (const [cap, rate] of brackets) {
      if (taxable > prev) {
        fed += (Math.min(taxable, cap) - prev) * rate;
        marginal = rate;
        prev = cap;
      } else break;
    }
    const ss = Math.min(gross, 176100) * 0.062;
    const med = gross * 0.0145 + Math.max(0, gross - 200000) * 0.009;
    const stateRate = STATE_RATES[state] ?? 0.045;
    const stateTax = taxable * stateRate;
    const totalTax = fed + ss + med + stateTax;
    const netAnnual = gross - totalTax;
    return { gross, stdDed, taxable, fed, ss, med, stateTax, stateRate, marginal, totalTax, effectiveRate: gross > 0 ? totalTax / gross : 0, netAnnual, netMonthly: netAnnual / 12 };
  }

  /* 3. Financial Calculators */
  function calcMortgage(homePrice, downPct, annualRate, years, propTaxAnnual = 0, insuranceAnnual = 0, hoaMonthly = 0) {
    const down = homePrice * (downPct / 100);
    const principal = Math.max(0, homePrice - down);
    const r = (annualRate / 100) / 12;
    const n = Math.max(1, years * 12);
    const pi = r === 0 ? principal / n : principal * (r * Math.pow(1 + r, n)) / (Math.pow(1 + r, n) - 1);
    const totalMonthly = pi + propTaxAnnual / 12 + insuranceAnnual / 12 + hoaMonthly;
    const totalInterest = pi * n - principal;
    return { principal, down, pi, totalMonthly, totalInterest, totalPaid: pi * n };
  }

  function calcLoan(amount, annualRate, months) {
    const r = (annualRate / 100) / 12;
    const n = Math.max(1, months);
    const monthly = r === 0 ? amount / n : amount * (r * Math.pow(1 + r, n)) / (Math.pow(1 + r, n) - 1);
    const total = monthly * n;
    return { monthly, totalInterest: total - amount, total };
  }

  function calcBmi(weightKg, heightCm, age = 28, sex = 'male', activity = 1.55) {
    const hM = heightCm / 100;
    const bmi = weightKg / (hM * hM);
    const cat = bmi < 18.5 ? 'Underweight' : bmi < 25 ? 'Normal' : bmi < 30 ? 'Overweight' : 'Obese';
    const bmr = 10 * weightKg + 6.25 * heightCm - 5 * age + (sex === 'male' ? 5 : -161);
    const tdee = bmr * activity;
    const waterL = weightKg * 0.035;
    const maxHr = 220 - age;
    return { bmi, cat, bmr, tdee, waterL, maxHr };
  }

  /* 4. 10-Category Unit Converter */
  const UNITS = {
    Length: { m: 1, km: 1000, cm: 0.01, mm: 0.001, mi: 1609.344, yd: 0.9144, ft: 0.3048, in: 0.0254 },
    Weight: { kg: 1, g: 0.001, mg: 1e-6, lb: 0.45359237, oz: 0.0283495231, ton: 1000 },
    Speed: { 'm/s': 1, 'km/h': 1 / 3.6, mph: 0.44704, knot: 0.514444 },
    Data: { B: 1, KB: 1024, MB: 1048576, GB: 1073741824, TB: 1099511627776 },
    Area: { 'm²': 1, 'km²': 1e6, 'ft²': 0.092903, acre: 4046.856, ha: 10000 },
    Volume: { L: 1, mL: 0.001, gal: 3.78541, qt: 0.946353, cup: 0.236588, 'm³': 1000 },
    Time: { s: 1, min: 60, h: 3600, day: 86400, week: 604800 },
    Pressure: { Pa: 1, kPa: 1000, bar: 100000, psi: 6894.76, atm: 101325 },
    Energy: { J: 1, kJ: 1000, cal: 4.184, kcal: 4184, Wh: 3600, kWh: 3.6e6 },
    Temperature: { C: 'C', F: 'F', K: 'K' }
  };
  function convertUnit(cat, val, from, to) {
    if (cat === 'Temperature') {
      const c = from === 'C' ? val : from === 'F' ? (val - 32) * 5 / 9 : val - 273.15;
      return to === 'C' ? c : to === 'F' ? c * 9 / 5 + 32 : c + 273.15;
    }
    const map = UNITS[cat];
    return (val * map[from]) / map[to];
  }

  /* 5. Security & Crypto */
  function generatePassword(len = 16, upper = true, lower = true, digits = true, symbols = true) {
    let pool = '';
    if (lower) pool += 'abcdefghijklmnopqrstuvwxyz';
    if (upper) pool += 'ABCDEFGHIJKLMNOPQRSTUVWXYZ';
    if (digits) pool += '0123456789';
    if (symbols) pool += '!@#$%^&*()-_=+[]{}';
    if (!pool) pool = 'abcdefghijklmnopqrstuvwxyz0123456789';
    const arr = new Uint32Array(len);
    crypto.getRandomValues(arr);
    let out = '';
    for (let i = 0; i < len; i++) out += pool[arr[i] % pool.length];
    return out;
  }
  function passwordEntropy(pwd) {
    let pool = 0;
    if (/[a-z]/.test(pwd)) pool += 26;
    if (/[A-Z]/.test(pwd)) pool += 26;
    if (/[0-9]/.test(pwd)) pool += 10;
    if (/[^a-zA-Z0-9]/.test(pwd)) pool += 32;
    const bits = pool > 0 ? pwd.length * Math.log2(pool) : 0;
    const label = bits >= 80 ? 'Very Strong' : bits >= 60 ? 'Strong' : bits >= 40 ? 'Moderate' : 'Weak';
    return { bits, label };
  }
  async function shaHash(text, algo = 'SHA-256') {
    const buf = await crypto.subtle.digest(algo, new TextEncoder().encode(text));
    return Array.from(new Uint8Array(buf)).map((b) => b.toString(16).padStart(2, '0')).join('');
  }
  function generateUuid() {
    if (crypto.randomUUID) return crypto.randomUUID();
    const b = new Uint8Array(16); crypto.getRandomValues(b);
    b[6] = (b[6] & 0x0f) | 0x40; b[8] = (b[8] & 0x3f) | 0x80;
    const h = [...b].map((x) => x.toString(16).padStart(2, '0')).join('');
    return `${h.slice(0, 8)}-${h.slice(8, 12)}-${h.slice(12, 16)}-${h.slice(16, 20)}-${h.slice(20)}`;
  }

  /* 6. RFC 5545 ICS Builder */
  function buildIcs(title, dateStr, timeStr, durationMin = 30, location = '', desc = '') {
    const [y, m, d] = dateStr.split('-').map(Number);
    const [hh, mm] = timeStr.split(':').map(Number);
    const start = new Date(y, (m || 1) - 1, d || 1, hh || 0, mm || 0, 0);
    const end = new Date(start.getTime() + Math.max(5, durationMin) * 60000);
    const fmt = (dt) => dt.toISOString().replace(/[-:]/g, '').replace(/\.\d{3}/, '');
    const esc = (s) => s.replace(/\\/g, '\\\\').replace(/;/g, '\\;').replace(/,/g, '\\,').replace(/\n/g, '\\n');
    return [
      'BEGIN:VCALENDAR', 'VERSION:2.0', 'PRODID:-//ToolVerse//Web//EN',
      'BEGIN:VEVENT', `UID:${generateUuid()}@toolverse.app`,
      `DTSTAMP:${fmt(new Date())}`, `DTSTART:${fmt(start)}`, `DTEND:${fmt(end)}`,
      `SUMMARY:${esc(title)}`,
      location ? `LOCATION:${esc(location)}` : '',
      desc ? `DESCRIPTION:${esc(desc)}` : '',
      'END:VEVENT', 'END:VCALENDAR'
    ].filter(Boolean).join('\r\n');
  }

  /* 7. Live Public No-Key Network APIs */
  const CURRENCIES = ['USD','EUR','GBP','INR','JPY','CAD','AUD','CHF','CNY','SGD','MXN','BRL','KRW','SEK','NOK','NZD','ZAR','PLN','TRY','HKD'];
  async function fetchFx(from, to, amount) {
    if (from === to) return { from, to, amount, converted: amount, rate: 1, date: new Date().toISOString().slice(0, 10) };
    const r = await fetch(`https://api.frankfurter.app/latest?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`);
    if (!r.ok) throw new Error(`FX API returned HTTP ${r.status}`);
    const j = await r.json();
    const rate = j.rates[to];
    return { from, to, amount, converted: amount * rate, rate, date: j.date };
  }
  async function lookupDns(domain, type = 'A') {
    const clean = domain.trim().replace(/^https?:\/\//, '').split('/')[0];
    const r = await fetch(`https://cloudflare-dns.com/dns-query?name=${encodeURIComponent(clean)}&type=${encodeURIComponent(type)}`, {
      headers: { Accept: 'application/dns-json' }
    });
    if (!r.ok) throw new Error(`DNS API returned HTTP ${r.status}`);
    const j = await r.json();
    return j.Answer || [];
  }
  async function lookupIp(ip = '') {
    const clean = ip.trim();
    const r = await fetch(clean ? `https://ipwho.is/${encodeURIComponent(clean)}` : 'https://ipwho.is/');
    if (!r.ok) throw new Error(`IP API returned HTTP ${r.status}`);
    const j = await r.json();
    if (j.success === false) throw new Error(j.message || 'Invalid IP.');
    return j;
  }
  async function lookupWhois(domain) {
    const clean = domain.trim().replace(/^https?:\/\//, '').split('/')[0];
    const r = await fetch(`https://rdap.org/domain/${encodeURIComponent(clean)}`, { headers: { Accept: 'application/rdap+json, application/json' } });
    if (!r.ok) throw new Error(`RDAP returned HTTP ${r.status}`);
    return await r.json();
  }
  async function fetchAhrefsIps() {
    const r = await fetch('https://api.ahrefs.com/v3/public/crawler-ips', { headers: { Accept: 'application/json' } });
    if (!r.ok) throw new Error(`Ahrefs API returned HTTP ${r.status}`);
    const j = await r.json();
    return (j.ips || []).map((x) => x.ip_address).filter(Boolean);
  }
  async function lookupBreaches(domain) {
    const clean = domain.trim().toLowerCase().replace(/^https?:\/\//, '').split('/')[0];
    const r = await fetch('https://haveibeenpwned.com/api/v3/breaches');
    if (!r.ok) throw new Error(`HIBP API returned HTTP ${r.status} (note: browser CORS may block HIBP on some origins; works natively in ToolVerse Android).`);
    const arr = await r.json();
    return arr.filter((b) => {
      const d = (b.Domain || '').toLowerCase();
      return d === clean || d.endsWith('.' + clean) || (d && d.includes(clean));
    });
  }
  async function runPageSpeed(url, strategy = 'mobile') {
    const target = /^https?:\/\//.test(url) ? url : `https://${url}`;
    const ep = `https://www.googleapis.com/pagespeedonline/v5/runPagespeed?url=${encodeURIComponent(target)}&strategy=${strategy}&category=performance&category=accessibility&category=best-practices&category=seo`;
    const r = await fetch(ep);
    const j = await r.json();
    if (!r.ok) throw new Error(j.error?.message || `PageSpeed HTTP ${r.status}`);
    return j.lighthouseResult;
  }

  return {
    fmtMoney, fmtNum, fmtBytes, evalScientific,
    STATE_RATES, calcUsTax2025, calcMortgage, calcLoan, calcBmi,
    UNITS, convertUnit,
    generatePassword, passwordEntropy, shaHash, generateUuid, buildIcs,
    CURRENCIES, fetchFx, lookupDns, lookupIp, lookupWhois, fetchAhrefsIps, lookupBreaches, runPageSpeed
  };
})();
