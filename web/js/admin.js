const $ = id => document.getElementById(id);
let auth = sessionStorage.getItem('ys-admin-auth');
let meta = null;
let editingId = null;
let appPage = 0;

const call = {
  get: path => Api.get(path, auth),
  post: (path, body) => Api.post(path, body, auth),
  put: (path, body) => Api.put(path, body, auth),
  patch: (path, body) => Api.patch(path, body, auth),
};

function notice(id, message, type = 'error') {
  $(id).innerHTML = message ? `<div class="notice ${type}">${esc(message)}</div>` : '';
}

async function guarded(fn) {
  try {
    return await fn();
  } catch (err) {
    if (err.status === 401) { logout(); notice('login-error', 'Session expired. Please log in again.'); return; }
    alert(err.message);
  }
}

// ---------- Auth ----------
async function login(event) {
  event.preventDefault();
  // Basic auth over HTTPS in production; kept in sessionStorage so it is cleared when the tab closes.
  const candidate = btoa(unescape(encodeURIComponent($('username').value + ':' + $('password').value)));
  try {
    const me = await Api.get('/api/admin/me', candidate);
    auth = candidate;
    sessionStorage.setItem('ys-admin-auth', auth);
    await start(me.username);
  } catch (err) {
    notice('login-error', err.status === 401 ? 'Wrong username or password.' : err.message);
  }
}

function logout() {
  auth = null;
  sessionStorage.removeItem('ys-admin-auth');
  $('app-view').classList.add('hidden');
  $('login-view').classList.remove('hidden');
  $('logout').classList.add('hidden');
  $('who').textContent = '';
}

async function start(username) {
  $('login-view').classList.add('hidden');
  $('app-view').classList.remove('hidden');
  $('logout').classList.remove('hidden');
  $('who').textContent = username + ' ';
  meta = meta || await Api.get('/api/meta');
  fillSchemeSelects();
  showView('dashboard');
}

// ---------- Navigation ----------
function showView(name) {
  document.querySelectorAll('.sidebar button').forEach(b => b.classList.toggle('active', b.dataset.view === name));
  document.querySelectorAll('.admin-main > section').forEach(s => s.classList.toggle('hidden', s.id !== 'view-' + name));
  if (name === 'dashboard') loadDashboard();
  if (name === 'schemes') loadSchemes();
  if (name === 'applications') loadApplications();
  if (name === 'jobs' && typeof loadAdminJobs === 'function') loadAdminJobs();
  if (name === 'updates' && typeof loadOfficialUpdates === 'function') loadOfficialUpdates();
}

// ---------- Dashboard ----------
function bars(map, raw = false) {
  const entries = Object.entries(map || {});
  if (!entries.length) return '<p class="muted">No data yet.</p>';
  const max = Math.max(...entries.map(([, v]) => v));
  return entries.map(([k, v]) => `
    <div style="margin:6px 0"><div style="display:flex;justify-content:space-between"><span>${esc(raw ? k : pretty(k))}</span><strong>${esc(v)}</strong></div>
    <div class="bar" style="width:${Math.max(4, (v / max) * 100)}%"></div></div>`).join('');
}

async function loadDashboard() {
  await guarded(async () => {
    const s = await call.get('/api/admin/stats');
    const cards = [
      ['Active schemes', `${s.activeSchemes} / ${s.totalSchemes}`],
      ['Applications', s.totalApplications],
      ['New applications', (s.applicationsByStatus || {}).NEW || 0],
      ['Eligibility checks', s.totalChecks],
      ['Checks (last 7 days)', s.checksLast7Days],
    ];
    $('stat-cards').innerHTML = cards.map(([l, v]) => `<div class="stat"><div class="value">${esc(v)}</div><div class="label">${esc(l)}</div></div>`).join('');
    $('by-status').innerHTML = bars(s.applicationsByStatus);
    $('by-scheme').innerHTML = bars(s.applicationsByScheme, true);
    $('by-state').innerHTML = bars(s.checksByState, true);
    $('by-channel').innerHTML = bars(s.checksByChannel);
  });
}

// ---------- Schemes ----------
function fillSchemeSelects() {
  const formEl = $('scheme-form');
  const form = formEl.elements;
  const fill = (el, values, blank) => {
    el.innerHTML = (blank !== undefined ? `<option value="">${esc(blank)}</option>` : '') +
      values.map(v => `<option value="${esc(v)}">${esc(pretty(v))}</option>`).join('');
  };
  fill(form.category, meta.categories);
  fill(form.level, meta.levels);
  form.stateCode.innerHTML = '<option value="">-</option>' + meta.states.map(s => `<option value="${esc(s.code)}">${esc(s.name)}</option>`).join('');
  fill(form.benefitType, meta.benefitTypes);
  fill(form.gender, meta.genders);
  fill(form.areaType, meta.areaTypes);
  fill($('scheme-category'), meta.categories, 'All categories');
  $('occupation-chips').innerHTML = meta.occupations.map(o => `<label><input type="checkbox" value="${esc(o)}"> ${esc(pretty(o))}</label>`).join('');
  $('category-chips').innerHTML = meta.socialCategories.map(c => `<label><input type="checkbox" value="${esc(c)}"> ${esc(c)}</label>`).join('');
}

function rules(s) {
  const r = [];
  if (s.minAge !== null || s.maxAge !== null) r.push(`Age ${s.minAge ?? 0}-${s.maxAge ?? '∞'}`);
  if (s.maxAnnualIncome !== null) r.push(`Income ≤ ${rupees(s.maxAnnualIncome)}`);
  if (s.gender !== 'ANY') r.push(pretty(s.gender));
  if (s.occupations && s.occupations.length) r.push(s.occupations.map(pretty).join(', '));
  if (s.socialCategories && s.socialCategories.length) r.push(s.socialCategories.join(', '));
  if (s.areaType !== 'ANY') r.push(pretty(s.areaType));
  if (s.requiresDisability) r.push('Disability');
  return r.length ? r.map(esc).join('<br>') : '<span class="muted">Everyone</span>';
}

let schemeTimer;
async function loadSchemes() {
  await guarded(async () => {
    const params = new URLSearchParams();
    if ($('scheme-q').value.trim()) params.set('q', $('scheme-q').value.trim());
    if ($('scheme-category').value) params.set('category', $('scheme-category').value);
    const list = await call.get('/api/admin/schemes?' + params);
    $('scheme-rows').innerHTML = list.map(s => `
      <tr>
        <td><strong>${esc(s.name)}</strong><br><span class="muted">${esc(s.code)}</span></td>
        <td>${esc(s.level)}${s.stateCode ? ' · ' + esc(s.stateCode) : ''}</td>
        <td>${esc(pretty(s.category))}</td>
        <td>${esc(s.benefitText)}</td>
        <td>${rules(s)}</td>
        <td><span class="status ${s.active ? 'APPROVED' : 'CLOSED'}">${s.active ? 'Active' : 'Inactive'}</span>
            ${s.lastVerifiedOn ? `<br><span class="muted">Verified ${esc(s.lastVerifiedOn)}</span>` : '<br><span class="muted">Not verified</span>'}</td>
        <td style="white-space:nowrap">
          <button class="btn small" data-edit="${esc(s.id)}">Edit</button>
          <button class="btn small ${s.active ? 'danger' : 'secondary'}" data-toggle="${esc(s.id)}" data-active="${s.active}">${s.active ? 'Deactivate' : 'Activate'}</button>
        </td>
      </tr>`).join('') || '<tr><td colspan="7" class="muted">No schemes found.</td></tr>';
  });
}

function openSchemeForm(scheme, title) {
  const formEl = $('scheme-form');
  const form = formEl.elements;
  formEl.reset();
  notice('scheme-error', '');
  editingId = scheme && scheme.id ? scheme.id : null;
  $('scheme-modal-title').textContent = title || (editingId ? 'Edit scheme' : 'New scheme');
  const s = scheme || {};
  ['code', 'name', 'shortDescription', 'details', 'benefitText', 'howToApply', 'officialUrl', 'lastVerifiedOn'].forEach(k => { form[k].value = s[k] || ''; });
  ['benefitAmount', 'minAge', 'maxAge', 'maxAnnualIncome'].forEach(k => { form[k].value = s[k] ?? ''; });
  form.category.value = s.category || meta.categories[0];
  form.level.value = s.level || 'CENTRAL';
  form.stateCode.value = s.stateCode || '';
  form.benefitType.value = s.benefitType || 'CASH_YEARLY';
  form.gender.value = s.gender || 'ANY';
  form.areaType.value = s.areaType || 'ANY';
  form.documents.value = (s.documents || []).join('\n');
  form.requiresDisability.checked = !!s.requiresDisability;
  form.active.checked = s.active === true && !!s.lastVerifiedOn;
  document.querySelectorAll('#occupation-chips input').forEach(i => { i.checked = (s.occupations || []).includes(i.value); });
  document.querySelectorAll('#category-chips input').forEach(i => { i.checked = (s.socialCategories || []).includes(i.value); });
  $('scheme-modal').classList.remove('hidden');
}

async function saveScheme(event) {
  event.preventDefault();
  const formEl = $('scheme-form');
  const form = formEl.elements;
  const num = v => (v === '' ? null : Number(v));
  const body = {
    code: form.code.value.trim(), name: form.name.value.trim(), shortDescription: form.shortDescription.value.trim(),
    details: form.details.value.trim() || null, category: form.category.value, level: form.level.value,
    stateCode: form.stateCode.value || null, benefitType: form.benefitType.value, benefitAmount: num(form.benefitAmount.value),
    benefitText: form.benefitText.value.trim(),
    documents: form.documents.value.split('\n').map(d => d.trim()).filter(Boolean),
    howToApply: form.howToApply.value.trim() || null, officialUrl: form.officialUrl.value.trim() || null,
    minAge: num(form.minAge.value), maxAge: num(form.maxAge.value), maxAnnualIncome: num(form.maxAnnualIncome.value),
    gender: form.gender.value, areaType: form.areaType.value,
    occupations: [...document.querySelectorAll('#occupation-chips input:checked')].map(i => i.value),
    socialCategories: [...document.querySelectorAll('#category-chips input:checked')].map(i => i.value),
    requiresDisability: form.requiresDisability.checked, active: form.active.checked,
    lastVerifiedOn: form.lastVerifiedOn.value || null,
  };
  try {
    if (editingId) await call.put('/api/admin/schemes/' + editingId, body);
    else await call.post('/api/admin/schemes', body);
    $('scheme-modal').classList.add('hidden');
    showView('schemes');
  } catch (err) {
    if (err.status === 401) return logout();
    notice('scheme-error', err.message);
  }
}

// ---------- Applications ----------
const STATUSES = ['NEW', 'CONTACTED', 'SUBMITTED', 'APPROVED', 'REJECTED', 'CLOSED'];

async function loadApplications() {
  await guarded(async () => {
    const params = new URLSearchParams({ page: appPage, size: 20 });
    if ($('app-status').value) params.set('status', $('app-status').value);
    const page = await call.get('/api/admin/applications?' + params);
    $('app-count').textContent = `${page.totalItems} application(s)`;
    $('app-page').textContent = ` Page ${page.page + 1} of ${Math.max(page.totalPages, 1)} `;
    $('app-prev').disabled = page.page <= 0;
    $('app-next').disabled = page.page + 1 >= page.totalPages;
    $('app-rows').innerHTML = page.items.map(a => `
      <tr>
        <td><strong>${esc(a.trackingCode)}</strong></td>
        <td>${esc(a.fullName)}<br><a href="tel:${esc(a.phone)}">${esc(a.phone)}</a><br><span class="muted">Lang: ${esc(a.preferredLanguage)}</span></td>
        <td>${esc(a.schemeName)}</td>
        <td>${esc(a.district)}, ${esc(a.stateCode)}</td>
        <td>${esc(new Date(a.createdAt).toLocaleString())}</td>
        <td><select data-status="${esc(a.id)}">${STATUSES.map(s => `<option ${s === a.status ? 'selected' : ''}>${s}</option>`).join('')}</select></td>
        <td><textarea rows="2" data-notes="${esc(a.id)}" maxlength="1000">${esc(a.adminNotes || '')}</textarea></td>
        <td><button class="btn small" data-save-app="${esc(a.id)}">Save</button></td>
      </tr>`).join('') || '<tr><td colspan="8" class="muted">No applications yet.</td></tr>';
  });
}

async function saveApplication(id) {
  await guarded(async () => {
    const status = document.querySelector(`[data-status="${id}"]`).value;
    const adminNotes = document.querySelector(`[data-notes="${id}"]`).value.trim() || null;
    await call.patch('/api/admin/applications/' + id, { status, adminNotes });
    loadApplications();
  });
}

// ---------- AI import ----------
async function aiDraft() {
  notice('ai-error', '');
  $('ai-notes').innerHTML = '';
  const text = $('ai-text').value.trim();
  if (text.length < 20) return notice('ai-error', 'Please paste at least a few lines of scheme text.');
  try {
    const result = await call.post('/api/admin/ai/scheme-draft', { text });
    $('ai-notes').innerHTML = `<div class="notice info"><strong>Engine:</strong> ${esc(result.engine)}<ul>${(result.notes || []).map(n => `<li>${esc(n)}</li>`).join('')}</ul></div>`;
    openSchemeForm({ ...result.draft, active: false }, 'Review AI draft');
  } catch (err) {
    if (err.status === 401) return logout();
    notice('ai-error', err.message);
  }
}

// ---------- Init ----------
document.addEventListener('DOMContentLoaded', async () => {
  $('login-form').addEventListener('submit', login);
  $('logout').addEventListener('click', logout);
  document.querySelectorAll('.sidebar button').forEach(b => b.addEventListener('click', () => showView(b.dataset.view)));
  $('scheme-q').addEventListener('input', () => { clearTimeout(schemeTimer); schemeTimer = setTimeout(loadSchemes, 300); });
  $('scheme-category').addEventListener('change', loadSchemes);
  $('new-scheme').addEventListener('click', () => openSchemeForm(null));
  $('scheme-form').addEventListener('submit', saveScheme);
  $('scheme-cancel').addEventListener('click', () => $('scheme-modal').classList.add('hidden'));
  $('app-status').addEventListener('change', () => { appPage = 0; loadApplications(); });
  $('app-prev').addEventListener('click', () => { appPage = Math.max(0, appPage - 1); loadApplications(); });
  $('app-next').addEventListener('click', () => { appPage += 1; loadApplications(); });
  $('ai-draft').addEventListener('click', aiDraft);

  document.addEventListener('click', async e => {
    const edit = e.target.closest('[data-edit]');
    const toggle = e.target.closest('[data-toggle]');
    const saveApp = e.target.closest('[data-save-app]');
    if (edit) await guarded(async () => openSchemeForm(await call.get('/api/admin/schemes/' + edit.dataset.edit)));
    if (toggle) await guarded(async () => {
      await call.patch(`/api/admin/schemes/${toggle.dataset.toggle}/active`, { active: toggle.dataset.active !== 'true' });
      loadSchemes();
    });
    if (saveApp) saveApplication(saveApp.dataset.saveApp);
  });

  if (auth) {
    try {
      const me = await Api.get('/api/admin/me', auth);
      await start(me.username);
    } catch (err) {
      logout();
    }
  }
});
