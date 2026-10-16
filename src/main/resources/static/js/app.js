/* ===== 全局状态 ===== */
const API = '/api';
let TOKEN = localStorage.getItem('token') || null;
let CURRENT_USER = null;
const PAGE = { tickets: 0, assigned: 0 };
let ticketPageData = {};

function api(path, opts = {}) {
  const headers = Object.assign({}, opts.headers || {});
  if (TOKEN) headers['Authorization'] = 'Bearer ' + TOKEN;
  if (opts.body && !(opts.body instanceof FormData)) headers['Content-Type'] = 'application/json';
  if (opts.body instanceof FormData) delete headers['Content-Type'];
  return fetch(API + path, Object.assign({}, opts, { headers }))
    .then(async res => {
      const contentType = res.headers.get('content-type') || '';
      const data = contentType.includes('json') ? await res.json() : null;
      if (!res.ok) {
        const msg = data ? (data.message || data.error || res.statusText) : res.statusText;
        throw new Error(msg);
      }
      return data;
    });
}

function toast(msg, ok = true) {
  const t = document.createElement('div');
  t.textContent = msg;
  t.style.cssText = `position:fixed;top:70px;left:50%;transform:translateX(-50%);background:${ok ? '#10b981' : '#dc2626'};color:#fff;padding:10px 20px;border-radius:8px;z-index:999;box-shadow:0 4px 12px rgba(0,0,0,.2)`;
  document.body.appendChild(t);
  setTimeout(() => t.remove(), 2600);
}

/* ===== 认证 ===== */
function switchAuth(kind) {
  document.querySelectorAll('.tab').forEach(t => t.classList.remove('active'));
  document.getElementById(kind === 'login' ? 'tabLogin' : 'tabRegister').classList.add('active');
  document.getElementById('loginForm').style.display = kind === 'login' ? '' : 'none';
  document.getElementById('registerForm').style.display = kind === 'register' ? '' : 'none';
}
function doLogin(e) {
  e.preventDefault();
  const body = JSON.stringify({ username: document.getElementById('loginUsername').value.trim(), password: document.getElementById('loginPassword').value });
  api('/auth/login', { method: 'POST', body }).then(r => {
    TOKEN = r.data.token; localStorage.setItem('token', TOKEN); CURRENT_USER = r.data.user;
    enterApp();
  }).catch(err => toast(err.message, false));
  return false;
}
function doRegister(e) {
  e.preventDefault();
  const body = JSON.stringify({
    username: document.getElementById('regUsername').value.trim(),
    password: document.getElementById('regPassword').value,
    fullName: document.getElementById('regFullName').value,
    email: document.getElementById('regEmail').value
  });
  api('/auth/register', { method: 'POST', body }).then(r => {
    TOKEN = r.data.token; localStorage.setItem('token', TOKEN); CURRENT_USER = r.data.user;
    enterApp();
  }).catch(err => toast(err.message, false));
  return false;
}
function logout() { localStorage.removeItem('token'); location.reload(); }

function enterApp() {
  if (!CURRENT_USER) { api('/auth/me').then(r => { CURRENT_USER = r.data; renderApp(); }).catch(() => logout()); }
  else renderApp();
}
function renderApp() {
  document.getElementById('loginView').style.display = 'none';
  document.getElementById('app').style.display = '';
  document.getElementById('navUsername').textContent = CURRENT_USER.fullName || CURRENT_USER.username;
  const roles = CURRENT_USER.roles || [];
  document.getElementById('roleBadge').textContent = '角色: ' + roles.join('/');
  const isAdmin = roles.some(r => r === 'ADMIN');
  const isMgr = roles.some(r => r === 'MANAGER');
  document.querySelectorAll('.admin-only').forEach(el => {
    const v = el.getAttribute('data-view');
    // 用户管理/登录日志仅管理员；操作日志/类型字段对 管理员+主管 开放
    const ok = (v === 'users' || v === 'loginlogs') ? isAdmin : (isAdmin || isMgr);
    el.style.display = ok ? 'flex' : 'none';
  });
  loadMetaForFilters();
  showView('dashboard');
}
function toggleSidebar() { document.getElementById('sidebar').classList.toggle('open'); }

/* ===== 视图切换 ===== */
function showView(name) {
  document.querySelectorAll('.view').forEach(v => v.classList.remove('active'));
  const el = document.getElementById('view-' + name);
  if (el) el.classList.add('active');
  document.querySelectorAll('.nav-item').forEach(n => n.classList.remove('active'));
  const nav = document.querySelector(`.nav-item[data-view="${name}"]`);
  if (nav) nav.classList.add('active');
  document.getElementById('sidebar').classList.remove('open');
  if (name === 'dashboard') loadDashboard();
  if (name === 'tickets') loadTickets(0);
  if (name === 'assigned') loadAssigned();
  if (name === 'users') loadUsers();
  if (name === 'meta') loadTypes();
  if (name === 'logs') loadLogs();
  if (name === 'loginlogs') loadLoginLogs();
}

/* ===== 仪表盘 ===== */
const STATUS_LABELS = { NEW: '新建', ASSIGNED: '已分配', IN_PROGRESS: '处理中', PENDING_CUSTOMER: '待反馈', RESOLVED: '已解决', CLOSED: '已关闭', REJECTED: '已驳回' };
const PRIORITY_LABELS = { LOW: '低', MEDIUM: '中', HIGH: '高', URGENT: '紧急' };
const COLORS = ['#7fa8f0', '#f2a65a', '#4bbf98', '#8f7bd8', '#e06a5a', '#93a3b4', '#5ec5cf'];

function loadDashboard() {
  api('/stats/overview').then(r => {
    const d = r.data;
    document.getElementById('statCards').innerHTML = `
      <div class="stat-card"><div class="lbl">工单总数</div><div class="num">${d.totalTickets}</div></div>
      <div class="stat-card"><div class="lbl">进行中</div><div class="num">${d.openTickets}</div></div>
      <div class="stat-card"><div class="lbl">已关闭</div><div class="num">${d.resolvedTickets}</div></div>
      <div class="stat-card"><div class="lbl">平均解决(小时)</div><div class="num">${d.avgResolveHours}</div></div>`;
    renderLegend('statusLegend', 'statusChart', d.byStatus, STATUS_LABELS, 'st-');
    renderPie('priorityLegend', d.byPriority, PRIORITY_LABELS, 'pr-');
    renderPie('typeLegend', d.byType, {}, null);
  }).catch(err => toast(err.message, false));
  api('/stats/trend?days=7').then(r => {
    const d = r.data;
    const max = Math.max(...d.values, 1);
    document.getElementById('trendChart').innerHTML = d.labels.map((l, i) => {
      const h = Math.round((d.values[i] / max) * 130);
      return `<div class="bar-col"><div class="bar-fill" style="height:${h}px"></div><div class="bar-label">${l.slice(5)}</div></div>`;
    }).join('');
  }).catch(() => {});
}
function renderLegend(legendId, chartId, data, labelMap, prefix) {
  document.getElementById(legendId).innerHTML = Object.entries(data).map(([k, v], i) =>
    `<span class="legend-item"><span class="legend-dot" style="background:${COLORS[i % COLORS.length]}"></span>${(labelMap && labelMap[k]) || k}: ${v}</span>`).join('');
  if (chartId) {
    const max = Math.max(...Object.values(data), 1);
    document.getElementById(chartId).innerHTML = Object.entries(data).map(([k, v], i) =>
      `<div class="bar-col"><div class="bar-fill" style="height:${Math.round(v / max * 130)}px;background:${COLORS[i % COLORS.length]}"></div><div class="bar-label">${(labelMap && labelMap[k]) || k}</div></div>`).join('');
  }
}
function renderPie(legendId, data, labelMap, prefix) {
  const entries = Object.entries(data);
  document.getElementById(legendId).innerHTML = entries.length === 0 ? '<span style="color:#94a3b8">暂无数据</span>' :
    entries.map(([k, v], i) => `<span class="legend-item"><span class="legend-dot" style="background:${COLORS[i % COLORS.length]}"></span>${(labelMap && labelMap[k]) || k}: ${v}</span>`).join('');
}

/* ===== 元数据（过滤器） ===== */
let TYPES = [], FIELDS = [], AGENTS = [];
function loadMetaForFilters() {
  api('/types').then(r => { TYPES = r.data; populateTypeFilter(); });
  api('/fields').then(r => { FIELDS = r.data; });
  api('/users/agents').then(r => { AGENTS = r.data; }).catch(() => {});
  populateStatusPriorityFilter();
}
function populateTypeFilter() {
  const sel = document.getElementById('fType');
  if (!sel) return;
  sel.innerHTML = '<option value="">全部类型</option>' + TYPES.map(t => `<option value="${t.id}">${esc(t.name)}</option>`).join('');
}
function populateStatusPriorityFilter() {
  const st = document.getElementById('fStatus');
  if (st) st.innerHTML = '<option value="">全部状态</option>' + Object.keys(STATUS_LABELS).map(s =>
    `<option value="${s}">${STATUS_LABELS[s]}</option>`).join('');
  const pr = document.getElementById('fPriority');
  if (pr) pr.innerHTML = '<option value="">全部优先级</option>' + Object.keys(PRIORITY_LABELS).map(p =>
    `<option value="${p}">${PRIORITY_LABELS[p]}</option>`).join('');
}

/* ===== 工单列表 ===== */
async function loadTickets(page) {
  PAGE.tickets = page;
  const params = new URLSearchParams({ page, size: 10 });
  const kw = document.getElementById('fKeyword').value.trim();
  const st = document.getElementById('fStatus').value;
  const pr = document.getElementById('fPriority').value;
  const ty = document.getElementById('fType').value;
  if (kw) params.set('keyword', kw);
  if (st) params.set('status', st);
  if (pr) params.set('priority', pr);
  if (ty) params.set('typeId', ty);
  try {
    const r = await api('/tickets?' + params.toString());
    ticketPageData = r.data;
    document.getElementById('ticketTable').innerHTML = tableHtml(r.data.items, 'tickets');
    document.getElementById('pageInfoT').textContent = `第 ${page + 1} / ${Math.max(r.data.totalPages, 1)} 页 · 共 ${r.data.total} 条`;
    document.getElementById('prevBtnT').disabled = page <= 0;
    document.getElementById('nextBtnT').disabled = page + 1 >= r.data.totalPages;
  } catch (err) { toast(err.message, false); }
}
function pageTickets(delta) { loadTickets(PAGE.tickets + delta); }

function tableHtml(items, host) {
  if (!items || items.length === 0) return `<div style="padding:30px;text-align:center;color:#94a3b8">暂无数据</div>`;
  return `<table class="table"><thead><tr>
    <th>工单号</th><th>标题</th><th>状态</th><th>优先级</th><th>类型</th><th>处理人</th><th>创建时间</th><th></th></tr></thead><tbody>
    ${items.map(t => `<tr>
      <td class="clickable" onclick='openDetail(${t.id})'>${t.ticketNo}</td>
      <td class="clickable" onclick='openDetail(${t.id})'>${esc(t.title)}</td>
      <td><span class="badge st-${t.status}">${t.statusLabel}</span></td>
      <td><span class="badge pr-${t.priority}">${t.priorityLabel}</span></td>
      <td>${t.type || '-'}</td><td>${t.assigneeName || t.assignee || '-'}</td>
      <td>${fmt(t.createdTime)}</td>
      <td><button class="btn btn-sm" onclick='openDetail(${t.id})'>详情</button></td>
    </tr>`).join('')}</tbody></table>`;
}

async function loadAssigned() {
  try {
    const r = await api('/tickets/assigned?page=0&size=50');
    const items = r.data.items.map(t => ({
      id: t.id, ticketNo: t.ticketNo, title: t.title, status: t.status, statusLabel: t.statusLabel,
      priority: t.priority, priorityLabel: t.priorityLabel, type: t.type, assigneeName: t.assigneeName, createdTime: t.createdTime
    }));
    document.getElementById('assignedTable').innerHTML = tableHtml(items, 'assigned');
  } catch (err) { toast(err.message, false); }
}

/* ===== 创建工单 ===== */
function openCreate() {
  document.getElementById('createTitle').textContent = '新建工单';
  document.getElementById('cType').innerHTML = '<option value="">选择类型</option>' + TYPES.map(t => `<option value="${t.id}">${esc(t.name)}</option>`).join('');
  document.getElementById('cAssignee').innerHTML = '<option value="">自动分配</option>' + AGENTS.map(a => `<option value="${a.id}">${esc(a.fullName || a.username)}</option>`).join('');
  document.getElementById('customFields').innerHTML = FIELDS.map(f => {
    const req = f.required ? 'required' : '';
    let inp;
    if (f.dataType === 'SELECT') inp = `<select class="input" name="${esc(f.fieldKey)}" ${req}><option value="">请选择</option>${(f.options||'').split(',').map(o=>o.trim()).filter(Boolean).map(o=>`<option>${esc(o)}</option>`).join('')}</select>`;
    else if (f.dataType === 'BOOLEAN') inp = `<select class="input" name="${esc(f.fieldKey)}" ${req}><option value="true">是</option><option value="false">否</option></select>`;
    else if (f.dataType === 'NUMBER') inp = `<input class="input" type="number" name="${esc(f.fieldKey)}" ${req}>`;
    else inp = `<input class="input" type="text" name="${esc(f.fieldKey)}" ${req}>`;
    return `<div><label style="font-size:12px;color:#64748b">${esc(f.name)}${f.required?' *':''}</label>${inp}</div>`;
  }).join('');
  openModal('createModal');
}
function submitCreate(e) {
  e.preventDefault();
  const title = document.getElementById('cTitle').value.trim();
  if (!title) { toast('标题不能为空', false); return false; }
  // 收集动态自定义字段（input name = fieldKey）
  const customs = {};
  document.querySelectorAll('#customFields [name]').forEach(el => {
    if (el.name && el.value !== '') customs[el.name] = el.value;
  });
  const body = JSON.stringify({
    title,
    description: document.getElementById('cDesc').value,
    priority: document.getElementById('cPriority').value,
    typeId: document.getElementById('cType').value || null,
    assigneeId: document.getElementById('cAssignee').value || null,
    customValues: customs
  });
  api('/tickets', { method: 'POST', body }).then(r => {
    closeModal('createModal'); toast('工单创建成功: ' + r.data.ticketNo);
    loadTickets(0);
  }).catch(err => toast(err.message, false));
  return false;
}

/* ===== 工单详情 ===== */
function openDetail(id) {
  api('/tickets/' + id).then(r => renderDetail(r.data)).catch(err => toast(err.message, false));
}
function renderDetail(t) {
  document.getElementById('detailTitle').textContent = `${t.ticketNo} · ${t.title}`;
  const canManage = CURRENT_USER && (CURRENT_USER.roles.includes('ADMIN') || CURRENT_USER.roles.includes('MANAGER'));
  const isInvolved = CURRENT_USER && (t.assignee === CURRENT_USER.username || t.creator === CURRENT_USER.username);
  let actions = '';
  if ((t.status === 'NEW' || t.status === 'REJECTED') && !t.assignee && canManage) actions += `<button class="btn btn-primary" onclick="doAutoAssign(${t.id})">自动分配</button>`;
  if (['NEW','ASSIGNED','IN_PROGRESS','PENDING_CUSTOMER'].includes(t.status) && (isInvolved || canManage)) {
    actions += `<button class="btn btn-sm" onclick="doStatus(${t.id},'IN_PROGRESS')">开始处理</button>`;
    actions += `<button class="btn btn-sm" onclick="doStatus(${t.id},'RESOLVED')">标记解决</button>`;
    if (t.status === 'RESOLVED' || t.status === 'IN_PROGRESS') actions += `<button class="btn btn-sm" onclick="doStatus(${t.id},'CLOSED')">关闭</button>`;
  }
  document.getElementById('detailBody').innerHTML = `
    <div class="detail-grid">
      ${dt('类型', t.type || '-')} ${dt('状态', t.statusLabel)}
      ${dt('优先级', t.priorityLabel)} ${dt('创建人', t.creatorName || t.creator)}
      ${dt('处理人', t.assigneeName || t.assignee || '未分配')} ${dt('创建时间', fmt(t.createdTime))}
      ${t.dueTime ? dt('截止时间', fmt(t.dueTime)) : ''}
    </div>
    <div class="card" style="margin-bottom:14px"><h3>问题描述</h3><div style="white-space:pre-wrap">${esc(t.description || '（无描述）')}</div></div>
    ${t.customValues && t.customValues.length ? `<div class="card" style="margin-bottom:14px"><h3>扩展字段</h3>${t.customValues.map(c=>`<div style="margin:4px 0"><b style="color:#64748b">${esc(c.fieldName)}:</b> ${esc(c.value)}</div>`).join('')}</div>` : ''}
    <div class="card" style="margin-bottom:14px"><h3>附件</h3>
      <div id="attachList">${t.attachments && t.attachments.length ? t.attachments.map(a=>`<span class="file-chip" onclick="downloadAtt(${t.id},${a.id})">📎 ${esc(a.fileName)}</span>`).join('') : '暂无'}</div>
      <div style="margin-top:10px"><input type="file" id="uploadInput" style="display:none" onchange="uploadAtt(${t.id})"><button class="btn btn-sm" onclick="document.getElementById('uploadInput').click()">上传附件</button></div>
    </div>
    <div class="card"><h3>评论与动态</h3>
      <div id="commentBox" style="display:flex;gap:8px;margin-bottom:12px">
        <input class="input" id="commentInput" placeholder="输入评论..." style="margin-bottom:0">
        <button class="btn btn-primary" onclick="doComment(${t.id})">发送</button>
      </div>
      <div class="timeline">${(t.comments||[]).reverse().map(c=>`<div class="msg"><span class="who">${esc(c.authorName||c.author)}</span><span class="when">${fmt(c.createdTime)}</span><div>${esc(c.content)}</div></div>`).join('') || '<div style="color:#94a3b8">暂无评论</div>'}</div>
    </div>
    ${actions ? `<div class="status-actions">${actions}</div>` : ''}`;
  openModal('detailModal');
}
function dt(k, v) { return `<div class="detail-item"><b>${k}</b>${v}</div>`; }

function doComment(id) {
  const val = document.getElementById('commentInput').value.trim();
  if (!val) return;
  api(`/tickets/${id}/comments`, { method: 'POST', body: JSON.stringify({ content: val }) })
    .then(r => { renderDetail(r.data); toast('评论已发送'); }).catch(err => toast(err.message, false));
}
function doStatus(id, status, comment) {
  api(`/tickets/${id}/status`, { method: 'POST', body: JSON.stringify({ status, comment }) })
    .then(r => { renderDetail(r.data); toast('状态已更新'); }).catch(err => toast(err.message, false));
}
function doAutoAssign(id) {
  api(`/tickets/${id}/auto-assign`, { method: 'POST' })
    .then(r => { renderDetail(r.data); toast('已自动分配'); }).catch(err => toast(err.message, false));
}
function uploadAtt(id) {
  const fileInput = document.getElementById('uploadInput');
  if (!fileInput.files.length) return;
  const fd = new FormData();
  fd.append('file', fileInput.files[0]);
  api(`/tickets/${id}/attachments`, { method: 'POST', body: fd })
    .then(r => { renderDetail(r.data); toast('上传成功'); }).catch(err => toast(err.message, false));
}
function downloadAtt(tid, aid) {
  if (TOKEN) {
    const a = document.createElement('a');
    a.href = `${API}/tickets/${tid}/attachments/${aid}/file`;
    a.download = '';
    document.body.appendChild(a); a.click(); a.remove();
  }
}

/* ===== 用户管理 ===== */
const USER_PAGE = { page: 0, size: 10 };
let USER_ROLES = [];
async function loadUserRoles() {
  try {
    const r = await api('/users/roles');
    USER_ROLES = r.data || [];
    const sel = document.getElementById('uRole');
    sel.innerHTML = '<option value="">全部角色</option>' +
      USER_ROLES.map(x => `<option value="${esc(x.code)}">${esc(x.name)}</option>`).join('');
  } catch (e) { /* 非管理员无权限，忽略 */ }
}
async function loadUsers(page = USER_PAGE.page) {
  USER_PAGE.page = page;
  // 首次进入时拉取角色筛选项
  if (!USER_ROLES.length) loadUserRoles();
  const params = new URLSearchParams({ page, size: USER_PAGE.size });
  const kw = document.getElementById('uKeyword').value.trim();
  const st = document.getElementById('uStatus').value;
  const role = document.getElementById('uRole').value;
  if (kw) params.append('keyword', kw);
  if (st !== '') params.append('enabled', st);
  if (role) params.append('role', role);
  try {
    const r = await api('/users/list?' + params.toString());
    document.getElementById('userTable').innerHTML = userTable(r.data.items);
    document.getElementById('pageInfoU').textContent = `第 ${page + 1}/${Math.max(1, r.data.totalPages)} 页 · 共 ${r.data.total} 人`;
    document.getElementById('prevBtnU').disabled = page <= 0;
    document.getElementById('nextBtnU').disabled = page >= r.data.totalPages - 1;
  } catch (err) { toast(err.message, false); }
}
function pageUsers(d) { loadUsers(USER_PAGE.page + d); }
function resetUserFilter() {
  document.getElementById('uKeyword').value = '';
  document.getElementById('uStatus').value = '';
  document.getElementById('uRole').value = '';
  loadUsers(0);
}
function userTable(items) {
  if (!items.length) return '<div class="empty">暂无用户</div>';
  const selfId = CURRENT_USER && CURRENT_USER.id;
  return `<table class="table"><thead><tr>
    <th>ID</th><th>用户名</th><th>姓名</th><th>邮箱</th><th>角色</th>
    <th>状态</th><th>创建时间</th><th>最后登录</th><th>操作</th></tr></thead><tbody>
    ${items.map(u => `<tr>
      <td>${u.id}</td>
      <td>${esc(u.username)}</td>
      <td>${esc(u.fullName || '')}</td>
      <td>${esc(u.email || '')}</td>
      <td>${(u.roles || []).map(r => `<span class="badge st-ASSIGNED">${esc(r)}</span>`).join(' ') || '-'}</td>
      <td>${u.enabled ? '<span class="badge st-RESOLVED">启用</span>' : '<span class="badge st-REJECTED">禁用</span>'}</td>
      <td>${fmt(u.createdAt)}</td>
      <td>${fmt(u.lastLoginTime)}</td>
      <td class="op">
        <span class="clickable" onclick="openEditUser(${u.id})">编辑</span>
        <span class="clickable" onclick="openResetPwd(${u.id}, '${esc(u.username)}')">重置密码</span>
        ${u.id === selfId ? '<span class="muted">当前账号</span>' :
          `<span class="clickable" onclick="toggleUserStatus(${u.id}, ${u.enabled})">${u.enabled ? '禁用' : '启用'}</span>
           <span class="clickable danger" onclick="deleteUser(${u.id}, '${esc(u.username)}')">删除</span>`}
      </td></tr>`).join('')}
  </tbody></table>`;
}

function openUser() {
  document.getElementById('uId').value = '';
  document.getElementById('userModalTitle').textContent = '新增用户';
  document.getElementById('uUsername').value = '';
  document.getElementById('uPassword').value = '';
  document.getElementById('uUsername').disabled = false;
  document.getElementById('uPassword').setAttribute('required', '');
  document.getElementById('uFullName').value = '';
  document.getElementById('uEmail').value = '';
  document.getElementById('uStatusSel').value = '1';
  const roles = USER_ROLES.length ? USER_ROLES : [['ADMIN','管理员'],['MANAGER','主管'],['AGENT','处理专员'],['USER','普通用户']].map(([code,name]) => ({ code, name }));
  document.getElementById('userRoles').innerHTML = roles.map(r =>
    `<label><input type="checkbox" value="${esc(r.code)}" ${r.code==='USER'?'checked':''}> ${esc(r.name)}</label>`).join('');
  openModal('userModal');
}
function openEditUser(id) {
  api('/users/' + id).then(r => {
    const u = r.data;
    document.getElementById('uId').value = u.id;
    document.getElementById('userModalTitle').textContent = '编辑用户（' + u.username + '）';
    document.getElementById('uUsername').value = u.username;
    document.getElementById('uUsername').disabled = true;
    document.getElementById('uPassword').removeAttribute('required');
    document.getElementById('uPassword').value = '';
    document.getElementById('uPassword').placeholder = '留空则不修改';
    document.getElementById('uFullName').value = u.fullName || '';
    document.getElementById('uEmail').value = u.email || '';
    document.getElementById('uStatusSel').value = u.enabled ? '1' : '0';
    const roles = USER_ROLES.length ? USER_ROLES : (u.roles || []).map(c => ({ code: c, name: c }));
    document.getElementById('userRoles').innerHTML = roles.map(r =>
      `<label><input type="checkbox" value="${esc(r.code)}" ${(u.roles || []).includes(r.code) ? 'checked' : ''}> ${esc(r.name)}</label>`).join('');
    openModal('userModal');
  }).catch(err => toast(err.message, false));
}
function submitUser(e) {
  e.preventDefault();
  const id = document.getElementById('uId').value;
  const checked = [...document.querySelectorAll('#userRoles input:checked')].map(i => i.value);
  const enabled = document.getElementById('uStatusSel').value === '1';
  if (id) {
    const body = JSON.stringify({
      fullName: document.getElementById('uFullName').value.trim(),
      email: document.getElementById('uEmail').value.trim(),
      roles: checked, enabled
    });
    api('/users/' + id, { method: 'PUT', body })
      .then(() => { closeModal('userModal'); toast('用户已更新'); loadUsers(); })
      .catch(err => toast(err.message, false));
  } else {
    if (!document.getElementById('uPassword').value) { toast('请填写初始密码', false); return false; }
    const body = JSON.stringify({
      username: document.getElementById('uUsername').value.trim(),
      password: document.getElementById('uPassword').value,
      fullName: document.getElementById('uFullName').value.trim(),
      email: document.getElementById('uEmail').value.trim(),
      roles: checked, enabled
    });
    api('/users', { method: 'POST', body })
      .then(() => { closeModal('userModal'); toast('用户创建成功'); loadUsers(); })
      .catch(err => toast(err.message, false));
  }
  return false;
}
function toggleUserStatus(id, enabled) {
  api('/users/' + id, { method: 'PUT', body: JSON.stringify({ enabled: !enabled }) })
    .then(() => { toast(enabled ? '已禁用该账号' : '已启用该账号'); loadUsers(); })
    .catch(err => toast(err.message, false));
}
function deleteUser(id, username) {
  if (!confirm(`确定删除用户「${username}」？此操作不可恢复。`)) return;
  api('/users/' + id, { method: 'DELETE' })
    .then(() => { toast('用户已删除'); loadUsers(); })
    .catch(err => toast(err.message, false));
}
function openResetPwd(id, username) {
  document.getElementById('rpId').value = id;
  document.getElementById('rpUsername').value = username;
  document.getElementById('rpPassword').value = '';
  openModal('resetPwdModal');
}
function doResetPwd(e) {
  e.preventDefault();
  const id = document.getElementById('rpId').value;
  const np = document.getElementById('rpPassword').value;
  api('/users/' + id + '/reset-password', { method: 'PUT', body: JSON.stringify({ newPassword: np }) })
    .then(() => { closeModal('resetPwdModal'); toast('密码已重置'); })
    .catch(err => toast(err.message, false));
  return false;
}

/* ===== 元数据 ===== */
let META_MODE = 'types';
function switchMeta(mode) {
  META_MODE = mode;
  document.getElementById('tabTypes').classList.toggle('active', mode === 'types');
  document.getElementById('tabFields').classList.toggle('active', mode === 'fields');
  document.getElementById('metaTypes').style.display = mode === 'types' ? '' : 'none';
  document.getElementById('metaFields').style.display = mode === 'fields' ? '' : 'none';
  mode === 'types' ? loadTypes() : loadFields();
}
async function loadTypes() {
  try { const r = await api('/types'); document.getElementById('typeTable').innerHTML = typeTable(r.data); } catch (e) { toast(e.message, false); }
}
function typeTable(items) {
  return `<table class="table"><thead><tr><th>ID</th><th>名称</th><th>描述</th><th>状态</th></tr></thead><tbody>
    ${items.map(t => `<tr><td>${t.id}</td><td>${esc(t.name)}</td><td>${esc(t.description||'')}</td><td>${t.active?'启用':'停用'}</td></tr>`).join('')}</tbody></table>`;
}
async function loadFields() {
  try { const r = await api('/fields'); document.getElementById('fieldTable').innerHTML = fieldTable(r.data); } catch (e) { toast(e.message, false); }
}
function fieldTable(items) {
  return `<table class="table"><thead><tr><th>名称</th><th>标识</th><th>类型</th><th>必填</th><th>选项</th></tr></thead><tbody>
    ${items.map(f => `<tr><td>${esc(f.name)}</td><td>${esc(f.fieldKey)}</td><td>${f.dataType}</td><td>${f.required?'是':'否'}</td><td>${esc(f.options||'-')}</td></tr>`).join('')}</tbody></table>`;
}
function openType() {
  META_MODE = 'types'; resetMetaForm('type');
  document.getElementById('metaModalTitle').textContent = '新增工单类型';
  document.getElementById('mKey').style.display = 'none'; document.getElementById('mOptions').style.display = 'none';
  document.getElementById('mType').style.display = 'none'; openModal('metaModal');
}
function openField() {
  META_MODE = 'fields'; resetMetaForm('field');
  document.getElementById('metaModalTitle').textContent = '新增自定义字段';
  document.getElementById('mKey').style.display = ''; document.getElementById('mKey').placeholder = '字段标识(如 equipmentNo) *';
  document.getElementById('mKey').setAttribute('required', '');
  document.getElementById('mOptions').style.display = ''; document.getElementById('mOptions').placeholder = '下拉候选，逗号分隔';
  document.getElementById('mType').style.display = ''; openModal('metaModal');
}
function resetMetaForm() {
  document.getElementById('mName').value = ''; document.getElementById('mKey').value = '';
  document.getElementById('mOptions').value = ''; document.getElementById('mKey').disabled = false;
}
function submitMeta(e) {
  e.preventDefault();
  const path = META_MODE === 'types' ? '/types' : '/fields';
  const body = META_MODE === 'types'
    ? JSON.stringify({ name: document.getElementById('mName').value.trim(), active: true })
    : JSON.stringify({ name: document.getElementById('mName').value.trim(), fieldKey: document.getElementById('mKey').value.trim(), dataType: document.getElementById('mType').value, required: true, options: document.getElementById('mOptions').value.trim() });
  api(path, { method: 'POST', body }).then(() => {
    closeModal('metaModal');
    META_MODE === 'types' ? loadTypes() : loadFields();
    toast('创建成功');
  }).catch(err => toast(err.message, false));
  return false;
}

/* ===== 操作日志 ===== */
async function loadLogs() {
  try { const r = await api('/logs?page=0&size=50'); document.getElementById('logTable').innerHTML = logTable(r.data.items); }
  catch (e) { toast(e.message, false); }
}
function logTable(items) {
  return `<table class="table"><thead><tr><th>时间</th><th>用户</th><th>动作</th><th>详情</th><th>IP</th></tr></thead><tbody>
    ${items.map(l => `<tr><td>${fmt(l.createdTime)}</td><td>${esc(l.username||'系统')}</td><td>${esc(l.action)}</td><td>${esc(l.detail||'')}</td><td>${esc(l.ip||'')}</td></tr>`).join('')}</tbody></table>`;
}

/* ===== 登录日志 ===== */
const LOGIN_PAGE = { page: 0, size: 20 };
function loginLogFilterParams(page) {
  const params = new URLSearchParams({ page, size: LOGIN_PAGE.size });
  const kw = document.getElementById('lKeyword').value.trim();
  const result = document.getElementById('lResult').value;
  const from = document.getElementById('lFrom').value;
  const to = document.getElementById('lTo').value;
  if (kw) params.append('keyword', kw);
  if (result) params.append('result', result);
  if (from) params.append('from', from);
  if (to) params.append('to', to);
  return params;
}
async function loadLoginLogs(page = LOGIN_PAGE.page) {
  LOGIN_PAGE.page = page;
  const params = loginLogFilterParams(page);
  try {
    const r = await api('/login-logs?' + params.toString());
    document.getElementById('loginLogTable').innerHTML = loginLogTable(r.data.items);
    document.getElementById('pageInfoL').textContent = `第 ${page + 1}/${Math.max(1, r.data.totalPages)} 页 · 共 ${r.data.total} 条`;
    document.getElementById('prevBtnL').disabled = page <= 0;
    document.getElementById('nextBtnL').disabled = page >= r.data.totalPages - 1;
  } catch (err) { toast(err.message, false); }
}
function pageLoginLogs(d) { loadLoginLogs(LOGIN_PAGE.page + d); }
function resetLoginLogFilter() {
  document.getElementById('lKeyword').value = '';
  document.getElementById('lResult').value = '';
  document.getElementById('lFrom').value = '';
  document.getElementById('lTo').value = '';
  loadLoginLogs(0);
}
function loginLogTable(items) {
  if (!items.length) return '<div class="empty">暂无登录日志</div>';
  return `<table class="table"><thead><tr>
    <th>日志ID</th><th>登录用户</th><th>登录IP</th><th>登录设备</th>
    <th>登录时间</th><th>登录结果</th><th>登录地点</th></tr></thead><tbody>
    ${items.map(l => `<tr>
      <td>${l.id}</td>
      <td>${esc(l.username)}</td>
      <td>${esc(l.ip || '-')}</td>
      <td>${esc(l.device || '-')}</td>
      <td>${fmt(l.loginTime)}</td>
      <td>${l.result === 'SUCCESS' ? '<span class="badge st-RESOLVED">成功</span>' : '<span class="badge st-REJECTED">失败</span>'}</td>
      <td>${esc(l.location || '-')}</td></tr>`).join('')}
  </tbody></table>`;
}
function exportLoginLogs() {
  const params = loginLogFilterParams(0);
  if (TOKEN) {
    const a = document.createElement('a');
    a.href = `${API}/login-logs/export?${params.toString()}`;
    a.download = '';
    document.body.appendChild(a); a.click(); a.remove();
  }
}

/* ===== 工具 ===== */
function esc(s) { return String(s == null ? '' : s).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c])); }
function fmt(s) { if (!s) return '-'; const d = new Date(s); return d.toLocaleString('zh-CN', { hour12: false }); }
function openModal(id) { document.getElementById(id).classList.add('open'); }
function closeModal(id) { document.getElementById(id).classList.remove('open'); }

/* ===== 启动 ===== */
document.addEventListener('DOMContentLoaded', () => {
  if (TOKEN) api('/auth/me').then(r => { CURRENT_USER = r.data; renderApp(); }).catch(() => { localStorage.removeItem('token'); TOKEN = null; });
  else { document.getElementById('loginView').style.display = ''; }
});

(function () {
  // 让 admin-only 默认隐藏，避免闪烁
})();