/* ToolVerse Web — Safe Interactive Workspaces (zero innerHTML with user input) */
window.TvWorkspaces = (() => {
  const E = window.TvEngines;
  const M = window.TvMedia;

  function el(tag, attrs = {}, children = []) {
    const node = document.createElement(tag);
    for (const [k, v] of Object.entries(attrs)) {
      if (v === null || v === undefined || v === false) continue;
      if (k === 'class') node.className = v;
      else if (k === 'text') node.textContent = v;
      else if (k.startsWith('on') && typeof v === 'function') node.addEventListener(k.slice(2).toLowerCase(), v);
      else if (k === 'style' && typeof v === 'object') Object.assign(node.style, v);
      else node.setAttribute(k, v === true ? '' : v);
    }
    const list = Array.isArray(children) ? children : [children];
    for (const ch of list) {
      if (ch === null || ch === undefined || ch === false) continue;
      node.appendChild(typeof ch === 'string' ? document.createTextNode(ch) : ch);
    }
    return node;
  }

  function field(label, inputEl) {
    return el('div', { class: 'field' }, [el('label', { text: label }), inputEl]);
  }
  function numInput(val, attrs = {}) {
    return el('input', { class: 'input', type: 'number', step: 'any', value: String(val), ...attrs });
  }
  function txtInput(val = '', placeholder = '', attrs = {}) {
    return el('input', { class: 'input', type: 'text', value: val, placeholder, ...attrs });
  }
  function copyBtn(getText, toast, label = 'Copy') {
    return el('button', {
      class: 'btn btn-sm',
      text: label,
      onClick: () => {
        const t = typeof getText === 'function' ? getText() : getText;
        navigator.clipboard?.writeText(t).then(() => toast('Copied!')).catch(() => toast('Select & copy manually'));
      }
    });
  }
  function kvBox(rows) {
    return el('div', { class: 'result-box' }, rows.map(([k, v, mono]) =>
      el('div', { class: 'kv-row' }, [el('span', { text: k }), el('strong', { class: mono ? 'mono' : '', text: String(v) })])
    ));
  }
  function errBox(msg) { return el('div', { class: 'err-box', text: msg }); }
  function infoBox(msg) { return el('div', { class: 'info-box', text: msg }); }

  function renderScientific(root, toast) {
    let expr = '', isDeg = true;
    const display = el('input', { class: 'input mono', type: 'text', value: '', placeholder: 'e.g., sin(30) + sqrt(144) * 2', style: { fontSize: '20px', textAlign: 'right' } });
    const out = el('div');
    const calc = () => {
      out.replaceChildren();
      try {
        const v = E.evalScientific(display.value, isDeg);
        out.append(el('div', { class: 'result-hero' }, [el('small', { text: `${isDeg ? 'DEG' : 'RAD'} Result` }), el('strong', { text: E.fmtNum(v, 10) })]));
      } catch (err) { out.append(errBox(err.message)); }
    };
    const degBtn = el('button', { class: 'chip active', text: 'DEG', onClick: () => { isDeg = !isDeg; degBtn.textContent = isDeg ? 'DEG' : 'RAD'; } });
    const keys = [
      'sin(','cos(','tan(','sqrt(',
      'log(','ln(','^','(',
      ')','π','!','%',
      '7','8','9','÷',
      '4','5','6','×',
      '1','2','3','−',
      '0','.','C','+',
    ];
    const grid = el('div', { class: 'calc-grid' }, keys.map((k) => el('button', {
      class: `calc-key ${['÷','×','−','+','^','='].includes(k) ? 'op' : ''}`,
      text: k,
      onClick: () => {
        if (k === 'C') { display.value = ''; out.replaceChildren(); }
        else { display.value += k; }
      }
    })));
    const eqBtn = el('button', { class: 'btn btn-primary', text: '= Calculate', onClick: calc });
    const backBtn = el('button', { class: 'btn', text: '⌫ Backspace', onClick: () => { display.value = display.value.slice(0, -1); } });
    display.addEventListener('keydown', (e) => { if (e.key === 'Enter') calc(); });
    root.append(el('div', { class: 'chip-row' }, [degBtn, copyBtn(() => display.value, toast, 'Copy Expr')]), display, grid, el('div', { style: { display: 'flex', gap: '10px' } }, [backBtn, eqBtn]), out);
  }

  function renderMortgage(root, toast) {
    const price = numInput(420000), down = numInput(20), rate = numInput(6.5), yrs = numInput(30), tax = numInput(4800), ins = numInput(1600), hoa = numInput(0);
    const out = el('div');
    const run = () => {
      out.replaceChildren();
      const r = E.calcMortgage(+price.value || 0, +down.value || 0, +rate.value || 0, +yrs.value || 30, +tax.value || 0, +ins.value || 0, +hoa.value || 0);
      out.append(
        el('div', { class: 'result-hero' }, [el('small', { text: 'Estimated Monthly Payment (PITI)' }), el('strong', { text: E.fmtMoney(r.totalMonthly) })]),
        kvBox([
          ['Loan Principal', E.fmtMoney(r.principal)],
          ['Down Payment', E.fmtMoney(r.down)],
          ['Principal & Interest / mo', E.fmtMoney(r.pi)],
          ['Total Interest Paid', E.fmtMoney(r.totalInterest)],
          ['Total of Loan Payments', E.fmtMoney(r.totalPaid)]
        ])
      );
    };
    root.append(
      el('div', { class: 'form-grid' }, [
        field('Home Price ($)', price), field('Down Payment (%)', down),
        field('APR Rate (%)', rate), field('Term (Years)', yrs),
        field('Property Tax / yr ($)', tax), field('Insurance / yr ($)', ins), field('HOA / mo ($)', hoa)
      ]),
      el('button', { class: 'btn btn-primary', text: 'Calculate Mortgage', onClick: run }),
      out
    );
    run();
  }

  function renderLoan(root) {
    const amt = numInput(25000), rate = numInput(7.9), months = numInput(60);
    const out = el('div');
    const run = () => {
      out.replaceChildren();
      const r = E.calcLoan(+amt.value || 0, +rate.value || 0, +months.value || 1);
      out.append(
        el('div', { class: 'result-hero' }, [el('small', { text: 'Monthly Payment (EMI)' }), el('strong', { text: E.fmtMoney(r.monthly) })]),
        kvBox([['Total Interest', E.fmtMoney(r.totalInterest)], ['Total Repaid', E.fmtMoney(r.total)]])
      );
    };
    root.append(el('div', { class: 'form-grid' }, [field('Loan Amount ($)', amt), field('APR (%)', rate), field('Duration (Months)', months)]), el('button', { class: 'btn btn-primary', text: 'Calculate Payment', onClick: run }), out);
    run();
  }

  function renderUsTax(root) {
    const gross = numInput(95000);
    const status = el('select', {}, [
      el('option', { value: 'single', text: 'Single ($15,000 std. deduction)' }),
      el('option', { value: 'married', text: 'Married Filing Jointly ($30,000)' }),
      el('option', { value: 'hoh', text: 'Head of Household ($22,500)' })
    ]);
    const stateSel = el('select', {}, Object.keys(E.STATE_RATES).sort().map((st) => el('option', { value: st, text: `${st} (~${(E.STATE_RATES[st] * 100).toFixed(2)}%)`, selected: st === 'CA' })));
    const out = el('div');
    const run = () => {
      out.replaceChildren();
      const r = E.calcUsTax2025(+gross.value || 0, status.value, stateSel.value);
      out.append(
        el('div', { class: 'result-hero' }, [el('small', { text: 'Estimated Monthly Take-Home' }), el('strong', { text: E.fmtMoney(r.netMonthly) })]),
        kvBox([
          ['Annual Take-Home', E.fmtMoney(r.netAnnual)],
          ['Federal Income Tax (2025)', E.fmtMoney(r.fed)],
          ['Social Security (6.2%)', E.fmtMoney(r.ss)],
          ['Medicare (1.45%+)', E.fmtMoney(r.med)],
          [`State Tax (${stateSel.value})`, E.fmtMoney(r.stateTax)],
          ['Effective Total Rate', `${(r.effectiveRate * 100).toFixed(1)}%`],
          ['Marginal Federal Bracket', `${(r.marginal * 100).toFixed(0)}%`]
        ]),
        infoBox('Educational 2025 US federal + approximate state estimate. Not licensed tax advice.')
      );
    };
    root.append(el('div', { class: 'form-grid' }, [field('Annual Gross Income ($)', gross), field('Filing Status', status), field('State', stateSel)]), el('button', { class: 'btn btn-primary', text: 'Estimate 2025 Taxes', onClick: run }), out);
    run();
  }

  function renderBmi(root) {
    const wt = numInput(72), ht = numInput(175), age = numInput(28);
    const sex = el('select', {}, [el('option', { value: 'male', text: 'Male' }), el('option', { value: 'female', text: 'Female' })]);
    const act = el('select', {}, [
      el('option', { value: '1.2', text: 'Sedentary' }),
      el('option', { value: '1.375', text: 'Light (1–3 days/wk)' }),
      el('option', { value: '1.55', text: 'Moderate (3–5 days/wk)', selected: true }),
      el('option', { value: '1.725', text: 'Very Active' })
    ]);
    const out = el('div');
    const run = () => {
      out.replaceChildren();
      const r = E.calcBmi(+wt.value || 70, +ht.value || 170, +age.value || 25, sex.value, +act.value);
      out.append(
        el('div', { class: 'result-hero' }, [el('small', { text: `BMI Category: ${r.cat}` }), el('strong', { text: r.bmi.toFixed(1) })]),
        kvBox([
          ['BMR (Mifflin-St Jeor)', `${Math.round(r.bmr)} kcal/day`],
          ['Daily Maintenance (TDEE)', `${Math.round(r.tdee)} kcal/day`],
          ['Water Target', `${r.waterL.toFixed(2)} L/day`],
          ['Estimated Max HR', `${r.maxHr} bpm`]
        ])
      );
    };
    root.append(el('div', { class: 'form-grid' }, [field('Weight (kg)', wt), field('Height (cm)', ht), field('Age', age), field('Sex', sex), field('Activity', act)]), el('button', { class: 'btn btn-primary', text: 'Calculate Metrics', onClick: run }), out);
    run();
  }

  function renderGenericCalc(root, tool) {
    const a = numInput(100), b = numInput(20), c = numInput(5);
    const out = el('div');
    const n = tool.name.toLowerCase();
    const run = () => {
      out.replaceChildren();
      const x = +a.value || 0, y = +b.value || 0, z = +c.value || 0;
      let rows;
      if (n.includes('discount') || n.includes('sale')) {
        const saved = x * (y / 100);
        rows = [['Original Price', E.fmtMoney(x)], ['Discount Saved', E.fmtMoney(saved)], ['Final Price', E.fmtMoney(x - saved)]];
      } else if (n.includes('tip') || n.includes('split')) {
        const tip = x * (y / 100), total = x + tip, people = Math.max(1, Math.round(z));
        rows = [['Tip Amount', E.fmtMoney(tip)], ['Total Bill', E.fmtMoney(total)], [`Per Person (${people})`, E.fmtMoney(total / people)]];
      } else if (n.includes('margin') || n.includes('profit') || n.includes('roi')) {
        const profit = y - x;
        rows = [['Cost / Investment', E.fmtMoney(x)], ['Revenue / Return', E.fmtMoney(y)], ['Profit', E.fmtMoney(profit)], ['Margin / ROI', `${x > 0 ? ((profit / x) * 100).toFixed(2) : 0}%`]];
      } else if (n.includes('compound') || n.includes('savings') || n.includes('retire') || n.includes('401')) {
        const total = x * Math.pow(1 + (y / 100), z);
        rows = [['Principal', E.fmtMoney(x)], ['Rate & Years', `${y}% × ${z} yr`], ['Future Value', E.fmtMoney(total)], ['Total Growth', E.fmtMoney(total - x)]];
      } else {
        rows = [['X% of Y', E.fmtNum((x / 100) * y, 4)], ['% Change (X → Y)', `${x !== 0 ? (((y - x) / x) * 100).toFixed(2) : 0}%`], ['Ratio (X : Y)', y !== 0 ? (x / y).toFixed(4) : '—']];
      }
      out.append(kvBox(rows));
    };
    const lblA = n.includes('margin') || n.includes('roi') ? 'Cost / Investment ($)' : n.includes('compound') ? 'Principal ($)' : 'Value 1 / Price ($)';
    const lblB = n.includes('discount') || n.includes('tip') ? 'Percent (%)' : n.includes('margin') || n.includes('roi') ? 'Revenue ($)' : 'Value 2 / Rate (%)';
    root.append(el('div', { class: 'form-grid' }, [field(lblA, a), field(lblB, b), field('People / Years', c)]), el('button', { class: 'btn btn-primary', text: 'Compute Result', onClick: run }), out);
    run();
  }

  function renderUnitConverter(root) {
    const cats = Object.keys(E.UNITS);
    const catSel = el('select', {}, cats.map((k) => el('option', { value: k, text: k })));
    const valIn = numInput(1);
    const fromSel = el('select'); const toSel = el('select');
    const out = el('div');
    const fillUnits = () => {
      const cat = E.UNITS[catSel.value] ? catSel.value : cats[0];
      if (catSel.value !== cat) catSel.value = cat;
      const u = Object.keys(E.UNITS[cat]);
      fromSel.replaceChildren(...u.map((x) => el('option', { value: x, text: x })));
      toSel.replaceChildren(...u.map((x, idx) => el('option', { value: x, text: x, selected: idx === 1 })));
      if (!fromSel.value) fromSel.value = u[0];
      if (!toSel.value) toSel.value = u[1] || u[0];
      run();
    };
    const run = () => {
      const cat = E.UNITS[catSel.value] ? catSel.value : cats[0];
      const u = Object.keys(E.UNITS[cat]);
      const f = E.UNITS[cat][fromSel.value] !== undefined ? fromSel.value : u[0];
      const t = E.UNITS[cat][toSel.value] !== undefined ? toSel.value : (u[1] || u[0]);
      const res = E.convertUnit(cat, +valIn.value || 0, f, t);
      out.replaceChildren(el('div', { class: 'result-hero' }, [el('small', { text: `${valIn.value} ${f} =` }), el('strong', { text: `${E.fmtNum(res, 6)} ${t}` })]));
    };
    catSel.addEventListener('change', fillUnits);
    [valIn, fromSel, toSel].forEach((n) => n.addEventListener('input', run));
    root.append(el('div', { class: 'form-grid' }, [field('Category', catSel), field('Amount', valIn), field('From', fromSel), field('To', toSel)]), out);
    fillUnits();
  }

  function renderCurrency(root) {
    const amt = numInput(100);
    const from = el('select', {}, E.CURRENCIES.map((c) => el('option', { value: c, text: c, selected: c === 'USD' })));
    const to = el('select', {}, E.CURRENCIES.map((c) => el('option', { value: c, text: c, selected: c === 'INR' })));
    const out = el('div');
    const run = async () => {
      out.replaceChildren(infoBox('Fetching live ECB rate from Frankfurter API...'));
      try {
        const r = await E.fetchFx(from.value, to.value, +amt.value || 0);
        out.replaceChildren(
          el('div', { class: 'result-hero' }, [el('small', { text: `${E.fmtNum(r.amount)} ${r.from} =` }), el('strong', { text: `${E.fmtNum(r.converted)} ${r.to}` })]),
          kvBox([['Unit Rate', `1 ${r.from} = ${r.rate.toFixed(4)} ${r.to}`], ['ECB Rate Date', r.date]])
        );
      } catch (err) { out.replaceChildren(errBox(err.message)); }
    };
    root.append(el('div', { class: 'form-grid' }, [field('Amount', amt), field('From', from), field('To', to)]), el('button', { class: 'btn btn-primary', text: 'Convert Live Rate', onClick: run }), out);
  }

  function renderDateTime(root) {
    const today = new Date().toISOString().slice(0, 10);
    const d1 = el('input', { class: 'input', type: 'date', value: today });
    const d2 = el('input', { class: 'input', type: 'date', value: today });
    const offset = numInput(30);
    const out = el('div');
    const run = () => {
      const t1 = new Date((d1.value || today) + 'T00:00:00');
      const t2 = new Date((d2.value || today) + 'T00:00:00');
      if (Number.isNaN(t1.getTime()) || Number.isNaN(t2.getTime())) {
        out.replaceChildren(errBox('Please select valid start and end dates.'));
        return;
      }
      const days = Math.round((t2 - t1) / 86400000);
      const offDays = Number.isFinite(+offset.value) ? +offset.value : 0;
      const plus = new Date(t1.getTime() + offDays * 86400000);
      out.replaceChildren(kvBox([
        ['Difference Between Dates', `${Math.abs(days)} day(s) (${(Math.abs(days) / 7).toFixed(1)} wks)`],
        [`Start + ${offDays} days`, Number.isNaN(plus.getTime()) ? 'Out of range' : plus.toISOString().slice(0, 10)],
        ['Unix Epoch (Start)', String(Math.floor(t1.getTime() / 1000))]
      ]));
    };
    root.append(el('div', { class: 'form-grid' }, [field('Start Date', d1), field('End Date', d2), field('Add Days Offset', offset)]), el('button', { class: 'btn btn-primary', text: 'Calculate Dates', onClick: run }), out);
    run();
  }

  function renderTextProcessor(root, toast) {
    const ta = el('textarea', { placeholder: 'Paste or type text here...' });
    const out = el('div');
    const stats = () => {
      const t = ta.value;
      const words = t.trim() ? t.trim().split(/\s+/).length : 0;
      const sents = t.trim() ? t.split(/[.!?]+/).filter((s) => s.trim()).length : 0;
      out.replaceChildren(kvBox([
        ['Words', words], ['Characters', t.length], ['No Spaces', t.replace(/\s/g, '').length],
        ['Sentences', sents], ['Est. Reading Time', `${Math.max(1, Math.ceil(words / 200))} min`]
      ]));
    };
    ta.addEventListener('input', stats);
    const actions = el('div', { class: 'chip-row' }, [
      el('button', { class: 'chip', text: 'UPPERCASE', onClick: () => { ta.value = ta.value.toUpperCase(); stats(); } }),
      el('button', { class: 'chip', text: 'lowercase', onClick: () => { ta.value = ta.value.toLowerCase(); stats(); } }),
      el('button', { class: 'chip', text: 'Title Case', onClick: () => { ta.value = ta.value.replace(/\b\w/g, (c) => c.toUpperCase()); stats(); } }),
      el('button', { class: 'chip', text: 'Trim Extra Spaces', onClick: () => { ta.value = ta.value.replace(/[ \t]+/g, ' ').trim(); stats(); } }),
      copyBtn(() => ta.value, toast, 'Copy Text')
    ]);
    root.append(ta, actions, out); stats();
  }

  function renderJson(root, toast) {
    const ta = el('textarea', { class: 'mono', placeholder: '{"hello":"ToolVerse","tools":250}' });
    const out = el('div');
    const fmt = (space) => {
      out.replaceChildren();
      try {
        const obj = JSON.parse(ta.value);
        const s = JSON.stringify(obj, null, space);
        ta.value = s;
        out.append(infoBox(space ? 'Valid JSON — formatted cleanly.' : 'Valid JSON — minified cleanly.'));
      } catch (e) { out.append(errBox(`Invalid JSON: ${e.message}`)); }
    };
    root.append(ta, el('div', { class: 'chip-row' }, [
      el('button', { class: 'btn btn-primary btn-sm', text: 'Format (2 spaces)', onClick: () => fmt(2) }),
      el('button', { class: 'btn btn-sm', text: 'Minify', onClick: () => fmt(0) }),
      copyBtn(() => ta.value, toast)
    ]), out);
  }

  function renderDevUtility(root, toast) {
    const ta = el('textarea', { class: 'mono', placeholder: 'Enter text, Base64, URL, JWT, or regex target...' });
    const pre = el('pre', { class: 'pre-out', text: 'Output will appear here.' });
    const setOut = (t) => { pre.textContent = t; };
    root.append(
      ta,
      el('div', { class: 'chip-row' }, [
        el('button', { class: 'chip', text: 'Base64 Encode', onClick: () => { try { setOut(btoa(unescape(encodeURIComponent(ta.value)))); } catch (e) { setOut(e.message); } } }),
        el('button', { class: 'chip', text: 'Base64 Decode', onClick: () => { try { setOut(decodeURIComponent(escape(atob(ta.value.trim())))); } catch (e) { setOut('Invalid Base64'); } } }),
        el('button', { class: 'chip', text: 'URL Encode', onClick: () => setOut(encodeURIComponent(ta.value)) }),
        el('button', { class: 'chip', text: 'URL Decode', onClick: () => { try { setOut(decodeURIComponent(ta.value)); } catch { setOut('Invalid URL encoding'); } } }),
        el('button', { class: 'chip', text: 'SHA-256 Hash', onClick: async () => setOut(await E.shaHash(ta.value, 'SHA-256')) }),
        el('button', { class: 'chip', text: 'SHA-512 Hash', onClick: async () => setOut(await E.shaHash(ta.value, 'SHA-512')) }),
        el('button', { class: 'chip', text: 'UUID v4', onClick: () => setOut(E.generateUuid()) }),
        el('button', { class: 'chip', text: 'JWT Decode', onClick: () => {
          try {
            const p = ta.value.trim().split('.');
            setOut(JSON.stringify({ header: JSON.parse(atob(p[0].replace(/-/g,'+').replace(/_/g,'/'))), payload: JSON.parse(atob(p[1].replace(/-/g,'+').replace(/_/g,'/'))) }, null, 2));
          } catch { setOut('Enter a valid 3-part JWT token.'); }
        } }),
        copyBtn(() => pre.textContent, toast)
      ]),
      pre
    );
  }

  function renderSecurity(root, toast) {
    const len = numInput(18, { min: 4, max: 64 });
    const chkU = el('input', { type: 'checkbox', checked: true });
    const chkL = el('input', { type: 'checkbox', checked: true });
    const chkD = el('input', { type: 'checkbox', checked: true });
    const chkS = el('input', { type: 'checkbox', checked: true });
    const out = el('pre', { class: 'pre-out' });
    const meta = el('div');
    const gen = () => {
      const p = E.generatePassword(Math.max(4, Math.min(64, +len.value || 16)), chkU.checked, chkL.checked, chkD.checked, chkS.checked);
      out.textContent = p;
      const ent = E.passwordEntropy(p);
      meta.replaceChildren(kvBox([['Entropy', `${ent.bits.toFixed(1)} bits`], ['Strength', ent.label]]));
    };
    const mk = (c, l) => el('label', { style: { display: 'inline-flex', gap: '6px', alignItems: 'center', fontSize: '13px', cursor: 'pointer' } }, [c, l]);
    root.append(
      field('Password Length (4–64)', len),
      el('div', { class: 'chip-row' }, [mk(chkU, 'Uppercase'), mk(chkL, 'Lowercase'), mk(chkD, 'Digits'), mk(chkS, 'Symbols')]),
      el('div', { class: 'chip-row' }, [el('button', { class: 'btn btn-primary', text: 'Generate CSPRNG Password', onClick: gen }), copyBtn(() => out.textContent, toast)]),
      out, meta
    );
    gen();
  }

  function renderQr(root, toast) {
    const txt = txtInput('https://toolverse.app', 'Enter URL, Wi-Fi, or text');
    const fg = el('input', { class: 'input', type: 'color', value: '#17152B' });
    const bg = el('input', { class: 'input', type: 'color', value: '#FFFFFF' });
    const out = el('div', { style: { textAlign: 'center' } });
    const gen = () => {
      const { url } = M.buildQrCanvas(txt.value || 'https://toolverse.app', 320, fg.value, bg.value);
      out.replaceChildren(
        el('img', { src: url, alt: 'QR Code', style: { width: '240px', height: '240px', borderRadius: '14px', border: '1px solid var(--border)', display: 'block', margin: '0 auto 12px' } }),
        el('a', { class: 'btn btn-sm btn-primary', href: url, target: '_blank', rel: 'noopener', text: 'Open / Save QR PNG' })
      );
    };
    root.append(field('QR Content / URL', txt), el('div', { class: 'form-grid' }, [field('Foreground Color', fg), field('Background Color', bg)]), el('button', { class: 'btn btn-primary', text: 'Generate QR Code', onClick: gen }), out);
    gen();
  }

  function renderIcs(root, toast) {
    const today = new Date().toISOString().slice(0, 10);
    const title = txtInput('Team Planning Sync'), date = el('input', { class: 'input', type: 'date', value: today }), time = el('input', { class: 'input', type: 'time', value: '10:00' });
    const dur = numInput(30), loc = txtInput('', 'Optional location'), desc = el('textarea', { placeholder: 'Notes / Agenda' });
    const out = el('div');
    root.append(
      field('Event Title', title),
      el('div', { class: 'form-grid' }, [field('Date', date), field('Start Time', time), field('Duration (min)', dur), field('Location', loc)]),
      field('Notes', desc),
      el('button', { class: 'btn btn-primary', text: 'Generate & Download .ICS', onClick: () => {
        const ics = E.buildIcs(title.value || 'Event', date.value, time.value, +dur.value || 30, loc.value, desc.value);
        M.downloadBlob(new Blob([ics], { type: 'text/calendar;charset=utf-8' }), `${(title.value || 'event').replace(/\W+/g, '_')}.ics`);
        out.replaceChildren(el('pre', { class: 'pre-out', text: ics }), copyBtn(ics, toast, 'Copy .ICS'));
        toast('.ICS calendar file downloaded');
      } }),
      out
    );
  }

  function renderImageTool(root, mode, toast) {
    let loadedImg = null;
    const fileIn = el('input', { type: 'file', accept: 'image/*', class: 'input' });
    const ctrlWrap = el('div', { class: 'form-grid' });
    const out = el('div', { style: { display: 'flex', flexDirection: 'column', gap: '12px' } });
    let lastCanvas = null;

    const tol = numInput(44, { min: 10, max: 140 });
    const factor = el('select', {}, [el('option', { value: '2', text: '2× Upscale' }), el('option', { value: '4', text: '4× Upscale' })]);
    const themeSel = el('select', {}, Object.keys(M.BEAUTY_THEMES).map((k) => el('option', { value: k, text: k })));
    const filterSel = el('select', {}, ['original','bw','sepia','warm','cool','invert','punch'].map((k) => el('option', { value: k, text: k.toUpperCase() })));
    const wmIn = txtInput('', 'Optional watermark text');
    const qIn = numInput(85, { min: 10, max: 100 });
    const fmtSel = el('select', {}, [el('option', { value: 'image/png', text: 'PNG' }), el('option', { value: 'image/jpeg', text: 'JPEG' }), el('option', { value: 'image/webp', text: 'WebP' })]);

    if (mode === 'BG_REMOVER') ctrlWrap.append(field('Color Tolerance (10–140)', tol));
    else if (mode === 'IMAGE_UPSCALER') ctrlWrap.append(field('Scale Factor', factor));
    else if (mode === 'SCREENSHOT_BEAUTIFIER') ctrlWrap.append(field('Gradient Backdrop', themeSel));
    else if (mode === 'IMAGE_FILTER_STUDIO') ctrlWrap.append(field('Filter Preset', filterSel), field('Watermark', wmIn));
    else ctrlWrap.append(field('Format', fmtSel), field('Quality (10–100)', qIn));

    const process = async () => {
      if (!loadedImg) { toast('Choose an image first.'); return; }
      out.replaceChildren(infoBox('Processing locally on your browser canvas...'));
      let c;
      if (mode === 'BG_REMOVER') c = M.removeBackground(loadedImg, +tol.value || 44, false);
      else if (mode === 'IMAGE_UPSCALER') c = M.upscaleImage(loadedImg, +factor.value || 2, 0.55);
      else if (mode === 'SCREENSHOT_BEAUTIFIER') c = M.beautifyScreenshot(loadedImg, themeSel.value);
      else if (mode === 'IMAGE_FILTER_STUDIO') c = M.applyFilter(loadedImg, filterSel.value, 0, wmIn.value);
      else if (mode === 'IMAGE_TO_PDF') {
        const win = window.open('', '_blank');
        const tmp = M.applyFilter(loadedImg, 'original');
        if (win) {
          win.document.title = 'ToolVerse Print to PDF';
          const im = win.document.createElement('img'); im.src = tmp.toDataURL('image/png'); im.style.maxWidth = '100%';
          win.document.body.appendChild(im); setTimeout(() => win.print(), 300);
        }
        out.replaceChildren(infoBox('Opened print sheet — choose "Save as PDF".'));
        return;
      } else {
        c = M.applyFilter(loadedImg, 'original');
      }
      lastCanvas = c; c.className = 'canvas-preview';
      const mime = mode === 'BG_REMOVER' || mode === 'IMAGE_UPSCALER' || mode === 'SCREENSHOT_BEAUTIFIER' ? 'image/png' : fmtSel.value;
      const blob = await M.canvasToBlob(c, mime, (+qIn.value || 85) / 100);
      const pal = M.extractPalette(loadedImg, 5);
      out.replaceChildren(
        c,
        kvBox([['Dimensions', `${c.width} × ${c.height} px`], ['Output Size', E.fmtBytes(blob.size)], ['Format', mime]]),
        el('div', { class: 'color-swatches' }, pal.map((hex) => el('button', { class: 'swatch', onClick: () => { navigator.clipboard?.writeText(hex); toast(`Copied ${hex}`); } }, [el('i', { style: { background: hex } }), hex]))),
        el('button', { class: 'btn btn-primary', text: '⬇ Download Image', onClick: () => M.downloadBlob(blob, `ToolVerse_${Date.now()}.${mime.split('/')[1]}`) })
      );
    };
    fileIn.addEventListener('change', async () => {
      if (!fileIn.files?.[0]) return;
      try { loadedImg = await M.loadImageFromFile(fileIn.files[0]); process(); } catch (e) { out.replaceChildren(errBox(e.message)); }
    });
    root.append(field('Select Image (processed 100% locally)', fileIn), ctrlWrap, el('button', { class: 'btn btn-primary', text: 'Apply & Preview', onClick: process }), out);
  }

  function renderSvg(root, toast) {
    const ta = el('textarea', { class: 'mono', style: { minHeight: '150px' } });
    ta.value = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 200 200"><rect x="16" y="16" width="168" height="168" rx="40" fill="#6C4DFF"/><circle cx="100" cy="100" r="42" fill="#FFFFFF"/></svg>`;
    const sz = el('select', {}, [256, 512, 1024].map((v) => el('option', { value: v, text: `${v}×${v} px`, selected: v === 512 })));
    const out = el('div', { style: { display: 'flex', flexDirection: 'column', gap: '12px' } });
    const run = async () => {
      try {
        const c = await M.rasterizeSvg(ta.value, +sz.value);
        c.className = 'canvas-preview';
        const blob = await M.canvasToBlob(c, 'image/png', 1);
        out.replaceChildren(c, el('button', { class: 'btn btn-primary', text: `Download ${sz.value}px PNG`, onClick: () => { M.downloadBlob(blob, `ToolVerse_SVG_${sz.value}.png`); toast('PNG downloaded'); } }));
      } catch (e) { out.replaceChildren(errBox(e.message)); }
    };
    root.append(field('SVG Markup', ta), field('Export Size', sz), el('button', { class: 'btn btn-primary', text: 'Render SVG → PNG', onClick: run }), out);
    run();
  }

  function renderSignature(root, toast) {
    const c = el('canvas', { width: 640, height: 220, style: { width: '100%', maxWidth: '640px', background: '#fff', border: '1.5px solid var(--border)', borderRadius: '14px', touchAction: 'none', cursor: 'crosshair' } });
    const ctx = c.getContext('2d');
    ctx.strokeStyle = '#1E1B4B'; ctx.lineWidth = 3.5; ctx.lineCap = 'round'; ctx.lineJoin = 'round';
    let drawing = false;
    const pos = (e) => {
      const r = c.getBoundingClientRect();
      return { x: ((e.clientX - r.left) / r.width) * c.width, y: ((e.clientY - r.top) / r.height) * c.height };
    };
    c.addEventListener('pointerdown', (e) => {
      drawing = true;
      c.setPointerCapture?.(e.pointerId);
      const p = pos(e); ctx.beginPath(); ctx.moveTo(p.x, p.y);
    });
    c.addEventListener('pointermove', (e) => { if (!drawing) return; const p = pos(e); ctx.lineTo(p.x, p.y); ctx.stroke(); });
    const stop = () => { drawing = false; };
    c.addEventListener('pointerup', stop);
    c.addEventListener('pointercancel', stop);
    c.addEventListener('pointerleave', stop);
    root.append(
      infoBox('Draw your signature below and download as a transparent PNG stamp. (Full on-PDF signing & AES-256 encryption are built into the ToolVerse Android app.)'),
      c,
      el('div', { class: 'chip-row' }, [
        el('button', { class: 'btn', text: 'Clear Pad', onClick: () => ctx.clearRect(0, 0, c.width, c.height) }),
        el('button', { class: 'btn btn-primary', text: 'Download Signature PNG', onClick: async () => { M.downloadBlob(await M.canvasToBlob(c, 'image/png', 1), 'ToolVerse_Signature.png'); toast('Signature downloaded'); } })
      ])
    );
  }

  function renderNetworkTool(root, mode, toast) {
    const input = txtInput(mode === 'IP_GEOLOCATION' ? '' : mode === 'API_INSPECTOR' ? 'https://jsonplaceholder.typicode.com/todos/1' : 'google.com', mode === 'IP_GEOLOCATION' ? 'Leave blank for your public IP' : 'Enter domain or URL');
    const dnsType = el('select', {}, ['A','AAAA','MX','TXT','CNAME','NS'].map((t) => el('option', { value: t, text: t })));
    const out = el('div', { style: { display: 'flex', flexDirection: 'column', gap: '10px' } });
    const run = async () => {
      out.replaceChildren(infoBox('Contacting live public API...'));
      try {
        if (mode === 'DNS_LOOKUP') {
          const ans = await E.lookupDns(input.value, dnsType.value);
          out.replaceChildren(ans.length ? kvBox(ans.map((r) => [`${dnsType.value} • TTL ${r.TTL}s`, r.data, true])) : infoBox('No records found.'));
        } else if (mode === 'IP_GEOLOCATION') {
          const g = await E.lookupIp(input.value);
          out.replaceChildren(kvBox([['IP', g.ip, true], ['Country', `${g.country} ${g.country_code}`], ['Region / City', `${g.region} • ${g.city}`], ['ISP', g.connection?.isp || '—'], ['Timezone', g.timezone?.id || '—']]));
        } else if (mode === 'WHOIS_LOOKUP') {
          const j = await E.lookupWhois(input.value);
          const ns = (j.nameservers || []).map((x) => x.ldhName).join(', ') || '—';
          out.replaceChildren(kvBox([['Domain', j.ldhName || input.value], ['Status', (j.status || []).join(', ') || '—'], ['Nameservers', ns, true]]));
        } else if (mode === 'AHREFS_CRAWLER_IPS') {
          const ips = await E.fetchAhrefsIps();
          const txt = ips.join('\n');
          out.replaceChildren(infoBox(`${ips.length} live official Ahrefs crawler IPs loaded.`), el('pre', { class: 'pre-out', text: txt }), copyBtn(txt, toast, `Copy ${ips.length} IPs`));
        } else if (mode === 'BREACH_LOOKUP') {
          const list = await E.lookupBreaches(input.value);
          out.replaceChildren(list.length ? kvBox(list.map((b) => [`${b.Title} (${b.BreachDate})`, `${b.PwnCount.toLocaleString()} accounts`])) : infoBox('No public breaches listed.'));
        } else if (mode === 'PAGESPEED_RUNNER') {
          const lh = await E.runPageSpeed(input.value, 'mobile');
          const s = (k) => Math.round((lh.categories?.[k]?.score || 0) * 100);
          out.replaceChildren(kvBox([['Performance', s('performance')], ['Accessibility', s('accessibility')], ['Best Practices', s('best-practices')], ['SEO', s('seo')], ['LCP', lh.audits?.['largest-contentful-paint']?.displayValue || '—']]));
        } else {
          const target = input.value.trim();
          if (!/^https?:\/\/\S+$/i.test(target)) throw new Error('Enter a valid http:// or https:// URL.');
          const t0 = performance.now();
          const r = await fetch(target);
          const text = await r.text();
          out.replaceChildren(kvBox([['Status', `HTTP ${r.status} ${r.statusText}`], ['Latency', `${Math.round(performance.now() - t0)} ms`]]), el('pre', { class: 'pre-out', text: text.slice(0, 6000) }));
        }
      } catch (e) { out.replaceChildren(errBox(e.message)); }
    };
    const kids = [];
    if (mode !== 'AHREFS_CRAWLER_IPS') kids.push(field(mode === 'API_INSPECTOR' ? 'Endpoint URL' : 'Domain / IP', input));
    if (mode === 'DNS_LOOKUP') kids.push(field('Record Type', dnsType));
    kids.push(el('button', { class: 'btn btn-primary', text: mode === 'AHREFS_CRAWLER_IPS' ? 'Fetch Live Ahrefs IPs' : 'Run Live Lookup', onClick: run }), out);
    root.append(...kids);
  }

  function renderAiPromptHelper(root, tool, toast) {
    const inp = el('textarea', { placeholder: `Paste your content or topic for ${tool.name}...` });
    const pre = el('pre', { class: 'pre-out', text: 'Your structured prompt will appear here.' });
    const build = () => {
      pre.textContent = `Role: ${tool.name}\nTask: ${tool.description}\n\nInput:\n${inp.value.trim() || '[Enter your content]'}\n\nPlease return a crisp, clear, well-structured result.`;
    };
    inp.addEventListener('input', build);
    root.append(
      infoBox('For security, no API key is bundled in the static website. Live streaming Gemini AI runs directly inside the ToolVerse Android app via Firebase AI Logic + App Check, or copy the structured prompt below.'),
      field('Input Text / Prompt', inp),
      el('div', { class: 'chip-row' }, [el('button', { class: 'btn btn-primary', text: 'Build Prompt', onClick: build }), copyBtn(() => pre.textContent, toast, 'Copy Prompt')]),
      pre
    );
  }

  function renderWorkspace(root, tool, toast) {
    const ws = tool.workspaceType;
    if (ws === 'SCIENTIFIC_CALC') renderScientific(root, toast);
    else if (ws === 'MORTGAGE_CALC') renderMortgage(root, toast);
    else if (ws === 'LOAN_CALC') renderLoan(root);
    else if (ws === 'US_TAX_CALC') renderUsTax(root);
    else if (ws === 'BMI_CALC' || ws === 'HEALTH_GENERIC_CALC') renderBmi(root);
    else if (ws === 'UNIT_CONVERTER') renderUnitConverter(root);
    else if (ws === 'CURRENCY_CONVERTER') renderCurrency(root);
    else if (ws === 'DATE_TIME_CALC') renderDateTime(root);
    else if (ws === 'TEXT_PROCESSOR') renderTextProcessor(root, toast);
    else if (ws === 'JSON_FORMATTER') renderJson(root, toast);
    else if (ws === 'DEVELOPER_UTILITY') renderDevUtility(root, toast);
    else if (ws === 'SECURITY_GENERATOR') renderSecurity(root, toast);
    else if (ws === 'QR_GENERATOR') renderQr(root, toast);
    else if (ws === 'ICS_GENERATOR' || ws === 'REMINDER_SCHEDULER') renderIcs(root, toast);
    else if (['IMAGE_RESIZER','IMAGE_FILTER_STUDIO','BG_REMOVER','IMAGE_UPSCALER','SCREENSHOT_BEAUTIFIER','IMAGE_TO_PDF','EXIF_VIEWER','FAVICON_BUILDER'].includes(ws)) renderImageTool(root, ws, toast);
    else if (ws === 'SVG_RASTERIZER') renderSvg(root, toast);
    else if (ws === 'PDF_ESIGN') renderSignature(root, toast);
    else if (['DNS_LOOKUP','IP_GEOLOCATION','WHOIS_LOOKUP','AHREFS_CRAWLER_IPS','BREACH_LOOKUP','PAGESPEED_RUNNER','API_INSPECTOR'].includes(ws)) renderNetworkTool(root, ws, toast);
    else if (ws === 'AI_TOOL_RUNNER' || ws === 'PDF_OCR' || ws === 'PDF_TO_WORD' || ws === 'PDF_TO_EXCEL' || ws === 'SUBTITLE_GENERATOR') renderAiPromptHelper(root, tool, toast);
    else if (ws === 'FINANCIAL_GENERIC_CALC' || ws === 'BUSINESS_CREATOR_CALC') renderGenericCalc(root, tool);
    else {
      root.append(infoBox(`${tool.name} runs natively on-device in the ToolVerse Android app (APK included in this repo) using Android PDFBox / MediaCodec / MediaMuxer APIs.`));
    }
  }

  return { el, renderWorkspace, copyBtn, infoBox, kvBox };
})();
