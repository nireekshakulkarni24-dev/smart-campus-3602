let ROLE = '', NAME = '', USERNAME = '', SESSION_TOKEN = '';
const $ = id => document.getElementById(id);
const DEFAULT_CLOUD_API = 'https://smartcampus360-api.onrender.com';
const META_API_BASE = (window.SMARTCAMPUS_API_BASE || document.querySelector('meta[name="api-base"]')?.content || '').replace(/\/+$/, '');
const API_BASE = META_API_BASE || ((location.hostname.endsWith('.web.app') || location.hostname.endsWith('.firebaseapp.com')) ? DEFAULT_CLOUD_API : '');
function apiUrl(u) { return u.startsWith('http') ? u : (API_BASE + u); }

async function api(u, o = {}) {
  const headers = { ...(o.headers || {}) };
  if (SESSION_TOKEN) headers.Authorization = 'Bearer ' + SESSION_TOKEN;
  o.headers = headers;
  const r = await fetch(apiUrl(u), o);
  const text = await r.text();
  let j = {};
  try { j = text ? JSON.parse(text) : {}; } catch (_) { j = { error: text || ('HTTP ' + r.status) }; }
  if (!r.ok) {
    if (r.status === 401 && SESSION_TOKEN && !u.includes('/api/login')) {
      SESSION_TOKEN = '';
      try { localStorage.removeItem('sc360_session'); } catch (_) {}
    }
    throw Error(j.error || 'Request failed');
  }
  return j;
}

async function login() {
  const btn = $('loginBtn');
  if (btn) { btn.disabled = true; btn.textContent = 'Signing in...'; }
  if ($('err')) $('err').textContent = '';
  try {
    const j = await api('/api/login', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ username: $('u').value.trim(), password: $('p').value, role: $('loginRole').value })
    });
    ROLE = j.role; NAME = j.name; USERNAME = j.username; SESSION_TOKEN = j.token;
    if ($('rememberMe')?.checked) {
      try { localStorage.setItem('sc360_session', JSON.stringify({ role: ROLE, name: NAME, username: USERNAME, token: SESSION_TOKEN })); } catch (_) {}
    }
    enterAuthenticatedShell();
  } catch (e) {
    if ($('err')) $('err').textContent = e.message;
  } finally {
    if (btn) { btn.disabled = false; btn.textContent = 'Sign in to your campus →'; }
  }
}

function enterAuthenticatedShell() {
  $('login').hidden = true;
  $('app').hidden = false;
  $('who').textContent = NAME;
  $('role').textContent = ROLE.replaceAll('_', ' ');
  buildNav();
  startSyncWatcher();
  show('Dashboard');
}

(async function restoreSession() {
  try {
    const raw = localStorage.getItem('sc360_session');
    if (!raw) return;
    const saved = JSON.parse(raw);
    if (!saved?.token) return;
    SESSION_TOKEN = saved.token;
    const info = await api('/api/auth/refresh', { method: 'POST' });
    ROLE = info.role; NAME = info.name; USERNAME = info.username;
    enterAuthenticatedShell();
  } catch (_) {
    SESSION_TOKEN = '';
    try { localStorage.removeItem('sc360_session'); } catch (__) {}
  }
})();

async function logout() {
  stopSyncWatcher();
  try { localStorage.removeItem('sc360_session'); } catch (_) {}
  try { await api('/api/logout', { method: 'POST' }); } catch (_) {}
  SESSION_TOKEN = '';
  location.reload();
}

function buildNav() {
  let x;
  if (ROLE === 'HOSTEL_STUDENT') {
    x = ['Dashboard', 'My Profile', 'Hostel Profile', 'Rooms & Beds', 'Hostel Fees', 'Hostel Attendance', 'Outpass Management', 'Visitors', 'Leave Applications', 'Complaints', 'Mess Menu', 'Announcements', 'Hostel Rules', 'Emergency Contacts', 'Health Desk', 'Campus Map', 'Campus Copilot'];
  } else if (ROLE === 'HOSTEL_WARDEN') {
    x = ['Dashboard', 'My Profile', 'Occupancy', 'Students & Allocations', 'Hostel Attendance', 'Leave Approvals', 'Outpass Management', 'Visitors', 'Transfer Requests', 'Complaints', 'Maintenance', 'Announcements', 'Mess Menu', 'Mess Complaints', 'Hostel Fee Status', 'Emergency Contacts', 'Campus Map', 'Campus Copilot'];
  } else if (ROLE === 'HOSTEL_ADMIN') {
    x = ['Dashboard', 'My Profile', 'Occupancy', 'Warden Management', 'Students & Allocations', 'Building & Room Management', 'Hostel Attendance', 'Leave Approvals', 'Outpass Management', 'Visitors', 'Transfer Requests', 'Complaints', 'Maintenance', 'Announcements', 'Mess Menu', 'Mess Complaints', 'Hostel Fee Management', 'Emergency Contacts', 'Hostel Rules', 'Campus Map', 'Campus Copilot'];
  } else if (ROLE === 'EXAM_CONTROLLER') {
    x = ['Dashboard', 'My Profile', 'Examinations', 'Timetable', 'Courses', 'Students', 'Departments', 'Announcements', 'Campus Map', 'Campus Copilot'];
  } else if (ROLE === 'HEALTH_DESK') {
    x = ['Dashboard', 'My Profile', 'Health Desk', 'Announcements', 'Campus Map', 'Campus Copilot'];
  } else if (ROLE === 'LIBRARY') {
    x = ['Library', 'Loans', 'My Profile', 'Campus Copilot'];
  } else if (ROLE === 'SECURITY') {
    x = ['Security Dashboard', 'Campus Map', 'Campus Copilot'];
  } else if (ROLE === 'ADMIN') {
    x = ['Dashboard', 'My Profile', 'System Analytics', 'User Permissions', 'System Settings', 'Students', 'Faculty', 'Departments', 'Courses', 'Timetable', 'Attendance', 'Hackathon Credits', 'Examinations', 'Quizzes', 'Placements', 'Resources', 'Digital Twin', 'What-If Simulator', 'Bookings', 'Library', 'Health Desk', 'Campus Map', 'Sports', 'Technical', 'Bus Routing', 'Lost & Found', 'Maintenance', 'Emergency Mode', 'Announcements', 'Events', 'Reports', 'Helpdesk', 'AI Gate Management', 'College Fee Management', 'Audit Logs', 'Campus Copilot'];
  } else if (ROLE === 'FACULTY') {
    x = ['Dashboard', 'My Profile', 'My Courses', 'My Students', 'Timetable', 'Attendance', 'Hackathon Credits', 'Examinations', 'Quizzes', 'Placements', 'Notes', 'Assignments', 'Student Queries', 'Faculty Connect', 'Health Desk', 'Campus Map', 'Digital Twin', 'What-If Simulator', 'Bookings', 'Campus Pulse', 'Skill Matching', 'Library', 'Sports', 'Technical', 'Gate Entry', 'Digital ID', 'Resources', 'Bus Routing', 'Lost & Found', 'Maintenance', 'Announcements', 'Events', 'Campus Copilot'];
  } else {
    x = ['Dashboard', 'My Profile', 'My Courses', 'Timetable', 'Attendance', 'Hackathon Credits', 'Examinations', 'Quizzes', 'Placements', 'College Fees', 'Fee Notifications', 'Notes', 'Assignments', 'Library', 'Faculty Connect', 'Health Desk', 'Campus Map', 'Digital Twin', 'Smart Room Finder', 'My Bookings', 'Sports', 'Technical', 'Gate Entry', 'Digital ID', 'Bus Routing', 'Lost & Found', 'Announcements', 'Notifications', 'Emergency Mode', 'Campus Copilot', 'Helpdesk'];
  }
  $('nav').innerHTML = x.map(a => `<button data-page="${escapeHtml(a)}" onclick="show('${escapeHtml(a)}')">${escapeHtml(a)}</button>`).join('');
}

async function show(p) {
  if (p === 'Dashboard' && ROLE === 'LIBRARY') p = 'Library';
  if (p === 'Dashboard' && ROLE === 'SECURITY') p = 'Security Dashboard';
  $('title').textContent = p;
  document.querySelectorAll('#nav button').forEach(b => b.classList.toggle('active-nav', b.dataset.page === p));
  const c = $('content');
  $('sub').textContent = 'Smart Campus 360 · Live Database Connected';
  c.innerHTML = '<div class="card"><p class="muted">Loading database records...</p></div>';
  try {
    if (p === 'My Profile') return profilePage(c);
    if (p === 'Timetable') return timetablePage(c);
    if (p === 'Hackathon Credits') return hackathonPage(c);
    if (p === 'Examinations') return examsPage(c);
    if (p === 'Quizzes') return quizzesPage(c);
    if (p === 'Placements') return placementsPage(c);
    if (p === 'Health Desk') return healthDeskPage(c);
    if (p === 'Campus Map') return campusMapPage(c);
    if (p === 'Departments') return departmentsPage(c);
    if (p === 'Announcements') return announcementsPage(c);
    if (p === 'Audit Logs') return auditLogsPage(c);
    if (p === 'Faculty Connect') return facultyConnectPage(c);
    if (p === 'User Permissions') return adminUsersPage(c);
    if (p === 'System Analytics') return adminAnalyticsPage(c);
    if (p === 'System Settings') return adminSettingsPage(c);
    if (p === 'Student Queries') return help(c);
    if (p === 'Security Dashboard') return securityDashboard(c);
    if (p === 'Gate Entry') return gateEntryPage(c);
    if (p === 'AI Gate Management') return gateAdminPage(c);
    if (ROLE.startsWith('HOSTEL_')) {
      if (p === 'Dashboard') return hostelDashboard(c);
      if (p === 'Hostel Profile') return hostelProfilePage(c);
      if (p === 'Rooms & Beds' || p === 'Occupancy') return hostelRoomsPage(c);
      if (p === 'Students & Allocations' || p === 'Building & Room Management') return hostelAdminPage(c, p);
      if (p === 'Hostel Attendance') return hostelAttendancePage(c);
      if (p === 'Outpass Management') return hostelOutpassPage(c);
      if (p === 'Visitors') return hostelVisitorsPage(c);
      if (p === 'Warden Management') return hostelWardensPage(c);
      if (p === 'Leave Applications' || p === 'Leave Approvals') return hostelLeavePage(c);
      if (p === 'Transfer Requests') return hostelTransferPage(c);
      if (p === 'Complaints' || p === 'Maintenance' || p === 'Mess Complaints') return hostelRequestPage(c, p);
      if (p === 'Announcements') return hostelAnnouncementsPage(c);
      if (p === 'Mess Menu') return hostelMessPage(c);
      if (p === 'Hostel Rules' || p === 'Emergency Contacts') return hostelReferencePage(c, p);
      if (p === 'Hostel Fees' || p === 'Hostel Fee Status' || p === 'Hostel Fee Management') return feePage(c, 'HOSTEL', p !== 'Hostel Fees');
    }
    if (p === 'College Fees') return feePage(c, 'COLLEGE', false);
    if (p === 'College Fee Management') return feePage(c, 'COLLEGE', true);
    if (p === 'Fee Notifications') return feeNotificationsPage(c);
    if (p === 'Sports') return sportsPage(c);
    if (p === 'Technical') return technicalPage(c);
    if (p === 'Dashboard') return dash(c);
    if (p === 'Digital Twin') return twin(c);
    if (p === 'What-If Simulator') return whatif(c);
    if (p === 'Bookings' || p === 'My Bookings' || p === 'Smart Room Finder') return bookings(c);
    if (p === 'Campus Pulse') return pulse(c);
    if (p === 'Skill Matching') return skills(c);
    if (p === 'Bus Routing') return buses(c);
    if (p === 'Lost & Found') return lostfound(c);
    if (p === 'Maintenance') return maintenance(c);
    if (p === 'Emergency Mode') return emergency(c);
    if (p === 'Campus Copilot') return copilot(c);
    if (p === 'Library') return library(c);
    if (p === 'Loans') return loansPage(c);
    if (p === 'Notes') return notes(c);
    if (p === 'Attendance') return attendance(c);
    if (p === 'Assignments') return assignments(c);
    if (p === 'Digital ID') return digital(c);
    if (p === 'Notifications') return notifications(c);
    if (p === 'Helpdesk') return help(c);
    if (p === 'Reports') return reports(c);
    const map = { 'My Courses': 'courses', 'My Students': 'students', Students: 'students', Faculty: 'faculty', Courses: 'courses', Resources: 'resources', Events: 'events' };
    if (map[p]) return table(c, map[p]);
    c.innerHTML = '<div class="empty">Module ready.</div>';
  } catch (e) {
    c.innerHTML = `<div class="card"><b>Module error:</b> ${escapeHtml(e.message)}</div>`;
  }
}

async function dash(c) {
  if (ROLE === 'STUDENT') {
    const [prof, att, fees, exams, results, loans, tt] = await Promise.all([
      api('/api/profile').catch(() => ({ name: NAME })),
      api('/api/data?table=attendance'),
      api('/api/fees/summary?type=COLLEGE'),
      api('/api/exams'),
      api('/api/exams/results'),
      api('/api/loans'),
      api('/api/timetable')
    ]);
    const present = att.filter(x => ['present', 'hackathon_credit'].includes(String(x.status).toLowerCase())).length;
    const pct = att.length ? Math.round(present * 1000 / att.length) / 10 : 0;
    const activeLoans = loans.filter(l => l.status !== 'Returned').length;
    c.innerHTML = `
      <div class="hero">
        <h2>Welcome, ${escapeHtml(prof.name || NAME)}</h2>
        <p>${escapeHtml(prof.register_number || 'Student')} · ${escapeHtml(prof.department || prof.course || 'Campus')} · Semester ${escapeHtml(prof.semester || '—')}</p>
      </div>
      <div class="grid">
        <div class="card" style="cursor:pointer" onclick="show('Attendance')"><div class="muted">Attendance</div><div class="stat">${pct}%</div><div class="progress-track"><div class="progress-fill" style="width:${pct}%"></div></div><span class="muted">${present}/${att.length} sessions</span></div>
        <div class="card" style="cursor:pointer" onclick="show('College Fees')"><div class="muted">Pending College Fees</div><div class="stat">₹${Number(fees.pending || 0).toLocaleString('en-IN')}</div><span class="badge ${fees.status === 'Paid' ? 'ok' : 'warn'}">${escapeHtml(fees.status)}</span></div>
        <div class="card" style="cursor:pointer" onclick="show('Examinations')"><div class="muted">Published Results</div><div class="stat">${results.length}</div><span class="muted">${exams.length} scheduled exam(s)</span></div>
        <div class="card" style="cursor:pointer" onclick="show('Library')"><div class="muted">Active Book Loans</div><div class="stat">${activeLoans}</div><span class="muted">${tt.length} timetable classes</span></div>
      </div>
      <div class="grid" style="margin-top:15px">
        <div class="card"><h3>Quick Actions</h3><div class="toolbar"><button onclick="show('My Profile')">Profile &amp; Address</button><button class="secondary" onclick="show('Hackathon Credits')">Hackathon Credit</button><button class="secondary" onclick="show('Quizzes')">Take Quiz</button><button class="secondary" onclick="show('Campus Copilot')">Ask Copilot</button></div></div>
        <div class="card"><h3>Today &amp; Upcoming Classes</h3>${tt.slice(0, 4).map(s => `<p><b>${escapeHtml(s.day)} ${escapeHtml(s.start_time)}</b> · ${escapeHtml(s.course_code)} (${escapeHtml(s.room)})</p>`).join('') || '<p class="muted">No timetable classes listed.</p>'}</div>
      </div>
    `;
    return;
  }
  if (ROLE === 'EXAM_CONTROLLER') {
    const [exams, seating, results] = await Promise.all([api('/api/exams'), api('/api/exams/seating'), api('/api/exams/results')]);
    c.innerHTML = `
      <div class="hero"><h2>Examination Controller Portal</h2><p>Manage exam timetables, seating allocations, grading, and result publication.</p></div>
      <div class="grid">
        <div class="card"><div class="muted">Exams</div><div class="stat">${exams.length}</div></div>
        <div class="card"><div class="muted">Published</div><div class="stat">${exams.filter(x => x.results_published === 'true').length}</div></div>
        <div class="card"><div class="muted">Allocated Seats</div><div class="stat">${seating.length}</div></div>
        <div class="card"><div class="muted">Marks Entered</div><div class="stat">${results.length}</div></div>
      </div>
      <div class="card" style="margin-top:15px"><button onclick="show('Examinations')">Open Examination Management</button></div>
    `;
    return;
  }
  if (ROLE === 'HEALTH_DESK') {
    const [slots, appts, recs] = await Promise.all([api('/api/health-desk/slots'), api('/api/health-desk/appointments'), api('/api/health-desk/records')]);
    c.innerHTML = `
      <div class="hero"><h2>Campus Health Desk</h2><p>Manage consultation slots, appointments, and confidential medical records.</p></div>
      <div class="grid">
        <div class="card"><div class="muted">Consultation Slots</div><div class="stat">${slots.length}</div></div>
        <div class="card"><div class="muted">Active Appointments</div><div class="stat">${appts.filter(a => a.status === 'BOOKED').length}</div></div>
        <div class="card"><div class="muted">Medical Records</div><div class="stat">${recs.length}</div></div>
      </div>
      <div class="card" style="margin-top:15px"><button onclick="show('Health Desk')">Open Health Desk Console</button></div>
    `;
    return;
  }

  const d = await api('/api/dashboard?role=' + ROLE);
  const stats = [['Students', d.students], ['Faculty', d.faculty], ['Courses', d.courses], ['Resources', d.resources], ['Library Books', d.books], ['Bookings', d.bookings], ['Buses', d.buses], ['Maintenance', d.maintenance], ['Lost & Found', d.lostfound]];
  const statsHtml = `<div class="grid dashboard-stats">${stats.map(x => `<div class=card><div class=muted>${x[0]}</div><div class=stat>${x[1]}</div></div>`).join('')}</div>`;
  const tourHtml = ['STUDENT', 'FACULTY'].includes(ROLE) ? '' : `<div class=card campus-tour-card><div class=campus-tour-heading><div><span class=badge warn>Campus Tour</span><h3>Campus at a glance</h3></div><span class=muted>Preview</span></div><div class=dashboard-tour-media><canvas id=dashboardCampusCanvas width=640 height=220 aria-label="Animated campus tour preview"></canvas><video id=dashboardCampusVideo muted autoplay loop playsinline aria-label="Small animated campus tour preview" hidden></video><span>CAMPUS TOUR PREVIEW</span></div></div>`;
  c.innerHTML = `<div class=hero><h2>Welcome, ${escapeHtml(NAME)}</h2><p>One connected campus for academics, resources, transport and smart operations.</p></div><div class=${tourHtml ? 'dashboard-glance' : 'grid'}>${tourHtml}${statsHtml}</div><div class=card style="margin-top:15px"><h3>Quick Navigation</h3><div class=toolbar><button onclick="show('Digital Twin')">Digital Twin</button><button class=secondary onclick="show('Examinations')">Examinations</button><button class=secondary onclick="show('Quizzes')">Quizzes</button><button class=secondary onclick="show('Campus Map')">Campus Map</button><button class=secondary onclick="show('Campus Copilot')">Campus Copilot</button></div></div>`;
  if (tourHtml) initDashboardCampusTour();
}

function initDashboardCampusTour() {
  const canvas = $('dashboardCampusCanvas'), video = $('dashboardCampusVideo');
  if (!canvas || !video) return;
  const ctx = canvas.getContext('2d'), width = canvas.width, height = canvas.height, reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  let frame = 0;
  function draw() {
    const sky = ctx.createLinearGradient(0, 0, 0, height);
    sky.addColorStop(0, '#0F2B6B'); sky.addColorStop(1, '#2563EB');
    ctx.fillStyle = sky; ctx.fillRect(0, 0, width, height);
    ctx.fillStyle = '#FCD34D'; ctx.beginPath(); ctx.arc(530, 55, 22, 0, Math.PI * 2); ctx.fill();
    ctx.fillStyle = '#1E3A8A';
    [[0, 88, 150, 132], [160, 68, 145, 152], [316, 96, 140, 124], [466, 78, 174, 142]].forEach(([x, y, w, h], building) => {
      ctx.fillRect(x, y, w, h); ctx.fillStyle = '#DBEAFE';
      for (let row = 0; row < 3; row++) for (let col = 0; col < 4; col++) { ctx.globalAlpha = .45 + .35 * Math.sin(frame / 18 + row + col + building); ctx.fillRect(x + 15 + col * 29, y + 16 + row * 29, 10, 11); }
      ctx.globalAlpha = 1; ctx.fillStyle = '#1E3A8A';
    });
    ctx.fillStyle = '#0F172A'; ctx.fillRect(0, 190, width, 30);
    ctx.fillStyle = '#93C5FD'; for (let i = 0; i < 8; i++) ctx.fillRect((i * 112 - frame * 1.6) % (width + 40), 204, 50, 3);
    const busX = (frame * 2) % (width + 120) - 110;
    ctx.fillStyle = '#FBBF24'; ctx.fillRect(busX, 166, 92, 29);
    ctx.fillStyle = '#1E3A8A'; for (let i = 0; i < 4; i++) ctx.fillRect(busX + 9 + i * 18, 172, 13, 9);
    ctx.fillStyle = '#0F172A';[busX + 20, busX + 72].forEach(x => { ctx.beginPath(); ctx.arc(x, 195, 6, 0, Math.PI * 2); ctx.fill(); });
    frame++; if (!reduced) requestAnimationFrame(draw);
  }
  draw();
}

async function table(c, t) {
  const a = await api('/api/data?table=' + t);
  const cols = a.length ? Object.keys(a[0]).filter(k => k !== 'id' && k !== 'photo_data') : [];
  c.innerHTML = `<div class=toolbar><input id=q placeholder="Search ${escapeHtml(t)}" oninput="filter()">${ROLE === 'ADMIN' ? `<button onclick="openAddRecordModal('${escapeHtml(t)}')">+ Add ${escapeHtml(t)}</button>` : ''}</div><div class=table><table><thead><tr>${cols.map(k => `<th>${escapeHtml(k)}</th>`).join('')}<th>Action</th></tr></thead><tbody id=rows>${a.map(r => `<tr>${cols.map(k => `<td>${escapeHtml(r[k] || '')}</td>`).join('')}<td>${ROLE === 'ADMIN' ? `<button class=danger onclick="del('${escapeHtml(t)}','${escapeHtml(r.id)}')">Delete</button>` : 'View'}</td></tr>`).join('')}</tbody></table>${!a.length ? '<div class=empty>No records</div>' : ''}</div>`;
}

function openAddRecordModal(t) {
  let fields = `<input id="addName" class="full" placeholder="Name / Title">`;
  if (t === 'students') fields += `<input id="addEmail" placeholder="Email"><input id="addCourse" value="CS-DS" placeholder="Course"><input id="addSem" type="number" value="3" placeholder="Semester"><input id="addSkills" class="full" value="Java,Python" placeholder="Skills">`;
  else if (t === 'faculty') fields += `<input id="addEmail" placeholder="Email"><input id="addDept" value="Computer Science" placeholder="Department">`;
  else if (t === 'courses') fields += `<input id="addCode" placeholder="Code (e.g. CS405)"><input id="addFac" value="${escapeHtml(NAME)}" placeholder="Faculty"><input id="addCred" type="number" value="4" placeholder="Credits">`;
  else if (t === 'resources') fields += `<input id="addType" value="LAB" placeholder="Type"><input id="addLoc" placeholder="Location"><input id="addCap" type="number" value="40" placeholder="Capacity"><input id="addEq" class="full" placeholder="Equipment">`;
  else fields += `<input id="addDate" type="date" value="${new Date().toISOString().slice(0, 10)}"><input id="addLoc" placeholder="Location"><input id="addDesc" class="full" placeholder="Description">`;
  openModal(`<h3>Add ${escapeHtml(t)}</h3><div class="form">${fields}<button class="full" onclick="submitAddRecord('${escapeHtml(t)}')">Save Record</button><button type="button" class="secondary full" onclick="closeModal()">Cancel</button></div>`);
}

async function submitAddRecord(t) {
  const r = { table: t };
  if (t === 'students') Object.assign(r, { name: $('addName').value, email: $('addEmail').value, course: $('addCourse').value, semester: $('addSem').value, skills: $('addSkills').value });
  else if (t === 'faculty') Object.assign(r, { name: $('addName').value, email: $('addEmail').value, department: $('addDept').value });
  else if (t === 'courses') Object.assign(r, { code: $('addCode').value, name: $('addName').value, faculty: $('addFac').value, credits: $('addCred').value });
  else if (t === 'resources') Object.assign(r, { name: $('addName').value, type: $('addType').value, location: $('addLoc').value, capacity: $('addCap').value, equipment: $('addEq').value, status: 'AVAILABLE' });
  else Object.assign(r, { title: $('addName').value, date: $('addDate').value, location: $('addLoc').value, description: $('addDesc').value });
  try {
    await api('/api/add', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(r) });
    toast('Record added to database', 'ok');
    closeModal();
    show($('title').textContent);
  } catch (e) { toast(e.message, 'bad'); }
}

function filter() { const x = $('q').value.toLowerCase(); document.querySelectorAll('#rows tr').forEach(r => r.style.display = r.innerText.toLowerCase().includes(x) ? '' : 'none'); }
async function del(t, id) { if (confirm('Delete this record?')) { try { await api(`/api/delete?table=${t}&id=${id}`, { method: 'POST' }); toast('Record deleted', 'ok'); show($('title').textContent); } catch (e) { toast(e.message, 'bad'); } } }

async function twin(c) {
  const a = await api('/api/digital-twin');
  c.innerHTML = `<div class=hero><h2>🗺️ Campus Digital Twin</h2><p>Live status is calculated from bookings and maintenance data.</p></div><div class=grid>${a.map(r => `<div class=card><h3>${r.status === 'AVAILABLE' ? '🟢' : r.status === 'OCCUPIED' ? '🟡' : '🔴'} ${escapeHtml(r.name)}</h3><p class=muted>${escapeHtml(r.type)} · ${escapeHtml(r.location)}</p><p><b>Capacity:</b> ${escapeHtml(r.capacity)}</p><p><b>Equipment:</b> ${escapeHtml(r.equipment)}</p><p><b>Next booking:</b> ${escapeHtml(r.next_booking)}</p><span class="badge ${r.status === 'AVAILABLE' ? 'ok' : r.status === 'MAINTENANCE' ? 'bad' : 'warn'}">${escapeHtml(r.status)}</span></div>`).join('')}</div>`;
}

async function bookings(c) {
  const [a, res] = await Promise.all([api('/api/data?table=bookings'), api('/api/data?table=resources')]);
  c.innerHTML = `<div class=form><select id=br>${res.map(r => `<option>${escapeHtml(r.name)}</option>`).join('')}</select><input id=bd type=date value="${new Date().toISOString().slice(0, 10)}"><input id=bs type=time value="14:00"><input id=be type=time value="15:00"><input id=bp placeholder="Purpose"><button onclick="makeBooking()">Check &amp; Book</button></div><div class=card style="margin-bottom:16px"><h3>Smart Booking Conflict Engine</h3><p class=muted>Simultaneous requests are synchronized. Conflicts return an alternative suggestion.</p></div><div class=table><table><thead><tr><th>Resource</th><th>User</th><th>Date</th><th>Start</th><th>End</th><th>Purpose</th><th>Action</th></tr></thead><tbody>${a.map(r => `<tr><td>${escapeHtml(r.resource)}</td><td>${escapeHtml(r.user)}</td><td>${escapeHtml(r.date)}</td><td>${escapeHtml(r.start)}</td><td>${escapeHtml(r.end)}</td><td>${escapeHtml(r.purpose)}</td><td>${(ROLE === 'ADMIN' || r.user === NAME) ? `<button class=danger onclick="cancelBooking('${escapeHtml(r.id)}')">Cancel</button>` : '—'}</td></tr>`).join('')}</tbody></table>${!a.length ? '<div class=empty>No bookings yet.</div>' : ''}</div>`;
}

async function makeBooking() {
  try {
    const j = await api('/api/booking', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ resource: $('br').value, user: NAME, date: $('bd').value, start: $('bs').value, end: $('be').value, purpose: $('bp').value }) });
    toast(j.message || 'Booking confirmed', 'ok');
    show($('title').textContent);
  } catch (e) { toast(e.message, 'bad'); }
}

async function cancelBooking(id) {
  if (!confirm('Cancel this booking?')) return;
  try {
    await api('/api/booking?id=' + encodeURIComponent(id), { method: 'DELETE' });
    toast('Booking cancelled', 'ok');
    show($('title').textContent);
  } catch (e) { toast(e.message, 'bad'); }
}

async function whatif(c) {
  const r = await api('/api/data?table=resources');
  c.innerHTML = `<div class=form><select id=wr>${r.map(x => `<option>${escapeHtml(x.name)}</option>`).join('')}</select><input id=wd type=date value="${new Date().toISOString().slice(0, 10)}"><button onclick="runWhatIf()">Simulate Unavailable</button></div><div id=wf></div>`;
}

async function runWhatIf() {
  try {
    const j = await api(`/api/whatif?resource=${encodeURIComponent($('wr').value)}&date=${$('wd').value}`);
    $('wf').innerHTML = `<div class=grid><div class=card><h3>Impact</h3><div class=stat>${j.affected_count}</div><p>${escapeHtml(j.message)}</p>${j.affected.map(x => `<p>• ${escapeHtml(x.user)} · ${escapeHtml(x.start)}–${escapeHtml(x.end)} · ${escapeHtml(x.purpose)}</p>`).join('')}</div><div class=card><h3>Alternative Resources</h3>${j.alternatives.map(x => `<p>🟢 <b>${escapeHtml(x.resource)}</b> · capacity ${escapeHtml(x.capacity)}<br><span class=muted>${escapeHtml(x.equipment)}</span></p>`).join('')}</div></div>`;
  } catch (e) { toast(e.message, 'bad'); }
}

async function pulse(c) {
  const j = await api('/api/pulse');
  c.innerHTML = `<div class=hero><h2>⚡ Campus Pulse</h2><p>Utilization calculated from current campus collections and booking activity.</p></div><div class=grid>${[['Total bookings', j.total_bookings], ['Resources', j.resources], ['Utilization', j.utilization + '%'], ['Peak resource', j.peak_resource], ['Peak bookings', j.peak_bookings], ['Students', j.students]].map(x => `<div class=card><div class=muted>${x[0]}</div><div class=stat>${escapeHtml(x[1])}</div></div>`).join('')}</div>`;
}

async function skills(c) {
  const j = await api('/api/skills?student=' + encodeURIComponent(NAME));
  c.innerHTML = `<div class=hero><h2>🧩 Skill-to-Course Matching</h2><p>Recommendations use stored skills and course metadata.</p></div><div class=grid>${j.map(x => `<div class=card><h3>${escapeHtml(x.course)}</h3><p class=muted>${escapeHtml(x.code)}</p><div class=stat>${escapeHtml(x.match)}%</div><p>${escapeHtml(x.reason)}</p></div>`).join('')}</div>`;
}

async function buses(c) {
  const a = await api('/api/transport');
  c.innerHTML = `<div class=hero><h2>🚌 Campus Transport</h2><p>Check each bus number, route and covered cities.</p></div>${ROLE === 'ADMIN' ? `<div class=card style="margin-bottom:16px"><h3>Add Bus Route</h3><div class=form style="padding:0;border:0"><input id=busNumber placeholder="Bus number"><input id=busCity placeholder="City covered"><input id=busAlias placeholder="City alias (optional)"><input id=busRoute class=full placeholder="Route, e.g. GM University → Harihara"><input id=busStops class=full placeholder="Stops"><select id=busStatus><option>SCHEDULED</option><option>ON TIME</option><option>DELAYED</option><option>CANCELLED</option></select><input id=busEta placeholder="Schedule / ETA"><button onclick="saveBus()">Add bus</button></div></div>` : ''}<div class=toolbar><input id=busSearch placeholder="Search bus number or city" oninput="filterBuses()"></div><div id=busRoutes class=grid>${a.map(x => `<div class="card bus-card"><h3>🚍 ${escapeHtml(x.bus)}</h3><p><b>City covered:</b> ${escapeHtml(x.city || 'Campus route')}${x.city_aliases ? ` (also known as ${escapeHtml(x.city_aliases)})` : ''}</p><p><b>Route:</b> ${escapeHtml(x.route)}</p><p><b>Stops:</b> ${escapeHtml(x.stops || x.route)}</p><span class="badge ${x.status === 'ON TIME' ? 'ok' : x.status === 'CANCELLED' ? 'bad' : 'warn'}">${escapeHtml(x.status)}</span><p><b>Schedule / ETA:</b> ${escapeHtml(x.eta)}</p>${ROLE === 'ADMIN' ? `<div class=toolbar><button class=danger onclick="deleteBus('${escapeHtml(x.id)}')">Delete</button></div>` : ''}</div>`).join('') || '<div class=empty>No bus routes are listed.</div>'}</div>`;
}
function filterBuses() { const q = $('busSearch').value.toLowerCase(); document.querySelectorAll('.bus-card').forEach(x => x.hidden = !x.innerText.toLowerCase().includes(q)); }
async function saveBus() { try { await api('/api/transport', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ bus: $('busNumber').value, city: $('busCity').value, city_aliases: $('busAlias').value, route: $('busRoute').value, stops: $('busStops').value, status: $('busStatus').value, eta: $('busEta').value }) }); toast('Bus route added', 'ok'); show('Bus Routing'); } catch (e) { toast(e.message, 'bad'); } }
async function deleteBus(id) { if (!confirm('Delete this bus and route?')) return; try { await api('/api/transport', { method: 'DELETE', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ id }) }); toast('Bus removed', 'ok'); show('Bus Routing'); } catch (e) { toast(e.message, 'bad'); } }

async function lostfound(c) {
  const a = await api('/api/lostfound');
  c.innerHTML = `<div class=form><input id=li placeholder="Item"><select id=lt><option>LOST</option><option>FOUND</option></select><input id=ll placeholder="Location"><input id=ld type=date value="${new Date().toISOString().slice(0, 10)}"><input id=lx placeholder="Description"><button onclick="reportLF()">Report Item</button></div><div class=card style="margin-bottom:15px"><h3>Find a lost or found item</h3><div class=toolbar><input id=lfSearch placeholder="Search item, description or location" oninput="filterLostFound()"><select id=lfType onchange="filterLostFound()"><option value=ALL>All reports</option><option value=LOST>Lost</option><option value=FOUND>Found</option><option value=CLAIMED>Claimed</option></select></div></div><div id=lfItems class=grid>${a.map(x => `<div class="card lf-card"><h3>🔎 ${escapeHtml(x.item)}</h3><p>${escapeHtml(x.description)}</p><p class=muted>${escapeHtml(x.type)} · ${escapeHtml(x.location)} · ${escapeHtml(x.date)}</p><span class="badge ${x.status === 'CLAIMED' ? 'ok' : x.status === 'FOUND' ? 'ok' : 'warn'}">${escapeHtml(x.status)}</span><p class=muted>Reported by ${escapeHtml(x.reported_by || 'Campus community')}</p>${x.status !== 'CLAIMED' && (ROLE === 'ADMIN' || x.reported_by === NAME) ? `<button class=secondary onclick="resolveLF('${escapeHtml(x.id)}')">Mark Claimed</button>` : ''}</div>`).join('')}</div><div id=lfEmpty class=empty hidden>No matching reports found.</div>`;
  filterLostFound();
}
function filterLostFound() { const q = $('lfSearch').value.toLowerCase(), type = $('lfType').value; let shown = 0; document.querySelectorAll('.lf-card').forEach(card => { const st = card.querySelector('.badge').textContent.toUpperCase(); const matchesType = type === 'ALL' || st === type; card.hidden = !matchesType || !card.innerText.toLowerCase().includes(q); if (!card.hidden) shown++; }); $('lfEmpty').hidden = shown > 0; }
async function reportLF() { try { await api('/api/lostfound', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ item: $('li').value, type: $('lt').value, location: $('ll').value, date: $('ld').value, reported_by: NAME, description: $('lx').value }) }); toast('Report submitted', 'ok'); show('Lost & Found'); } catch (e) { toast(e.message, 'bad'); } }
async function resolveLF(id) { try { await api('/api/lostfound/resolve', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ id }) }); toast('Item marked claimed', 'ok'); show('Lost & Found'); } catch (e) { toast(e.message, 'bad'); } }

async function maintenance(c) {
  const [a, res] = await Promise.all([api('/api/maintenance'), api('/api/data?table=resources')]);
  c.innerHTML = `${ROLE === 'ADMIN' ? `<div class=card style="margin-bottom:16px"><h3>Add Equipment / Maintenance Log</h3><div class=form style="padding:0;border:0"><input id=mtEq placeholder="Equipment name"><select id=mtRes>${res.map(r => `<option>${escapeHtml(r.name)}</option>`).join('')}</select><input id=mtHrs type=number value="100" placeholder="Usage hours"><input id=mtThr type=number value="200" placeholder="Threshold hours"><select id=mtStatus><option>HEALTHY</option><option>MAINTENANCE DUE</option></select><button onclick="addMaintenance()">Save Equipment</button></div></div>` : ''}<div class=grid>${a.map(x => `<div class=card><h3>🔧 ${escapeHtml(x.equipment)}</h3><p class=muted>${escapeHtml(x.resource)}</p><p>Usage: <b>${escapeHtml(x.usage_hours)}</b> h / threshold ${escapeHtml(x.threshold_hours)} h</p><p>Last maintenance: ${escapeHtml(x.last_maintenance)}</p><span class="badge ${x.status === 'HEALTHY' ? 'ok' : 'bad'}">${escapeHtml(x.status)}</span>${ROLE === 'ADMIN' && x.status !== 'HEALTHY' ? `<div style="margin-top:10px"><button class=secondary onclick="completeMaintenance('${escapeHtml(x.id)}')">Mark Maintenance Complete</button></div>` : ''}</div>`).join('')}</div>`;
}
async function addMaintenance() { try { await api('/api/maintenance', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ equipment: $('mtEq').value, resource: $('mtRes').value, usage_hours: $('mtHrs').value, threshold_hours: $('mtThr').value, last_maintenance: new Date().toISOString().slice(0, 10), status: $('mtStatus').value }) }); toast('Maintenance record added', 'ok'); show('Maintenance'); } catch (e) { toast(e.message, 'bad'); } }
async function completeMaintenance(id) { try { await api('/api/maintenance/complete', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ id }) }); toast('Equipment marked healthy (Digital Twin updated)', 'ok'); show('Maintenance'); } catch (e) { toast(e.message, 'bad'); } }

async function emergency(c) {
  const j = await api('/api/emergency');
  const contacts = j.contacts || [];
  const locs = j.locations || [];
  c.innerHTML = `<div class=hero><h2>🚨 Campus Emergency Assistance</h2><p>${escapeHtml(j.message)}</p></div>
    <div class=grid style="margin-bottom:16px">${[['Medical Room', j.medical_room], ['Security Control', j.security], ['Assembly Point', j.assembly_point], ['Available Exits', j.available_exits]].map(x => `<div class=card><div class=muted>${x[0]}</div><h3>${escapeHtml(x[1])}</h3></div>`).join('')}</div>
    ${contacts.length ? `<h3>Emergency Contacts</h3><div class=grid style="margin-bottom:16px">${contacts.map(ct => `<div class=card><span class=badge>${escapeHtml(ct.category || 'EMERGENCY')}</span><h3 style="margin:8px 0 4px">${escapeHtml(ct.title)}</h3><p><b>${escapeHtml(ct.phone)}</b></p><p class=muted>${escapeHtml(ct.location)} · ${escapeHtml(ct.available || '24/7')}</p></div>`).join('')}</div>` : ''}
    ${locs.length ? `<h3>Emergency Shortcuts</h3><div class=grid>${locs.map(l => `<div class=card><span class=badge warn>${escapeHtml(l.type)}</span><h3 style="margin:8px 0 4px">${escapeHtml(l.name)}</h3><p class=muted>${escapeHtml(l.building)} · Floor ${escapeHtml(l.floor)}</p><button class=secondary onclick="show('Campus Map')">Navigate</button></div>`).join('')}</div>` : ''}`;
}

async function copilot(c) {
  const prompts = ROLE === 'STUDENT'
    ? ['What is my attendance?', 'What is my pending fee balance?', 'Show my exam results', 'Show my timetable', 'Which lab is free?']
    : ROLE.startsWith('HOSTEL')
      ? ['What is my hostel room?', 'What is my hostel fee balance?', 'Show hostel occupancy']
      : ['Show my overview', 'Which lab is free?', 'Show exam status', 'Show campus bus routes'];
  c.innerHTML = `
    <div class=hero><h2>🤖 Campus Copilot AI</h2><p>Role-scoped assistant reading live database records for ${escapeHtml(NAME)} (${escapeHtml(ROLE)}).</p></div>
    <div class=toolbar>${prompts.map(p => `<button class="secondary" onclick="askCopilotPrompt('${escapeHtml(p)}')">${escapeHtml(p)}</button>`).join('')}</div>
    <div id=chatBox class=chat-box>${COPILOT_HISTORY.length ? COPILOT_HISTORY.map(m => `<div class="chat-msg ${m.who}">${escapeHtml(m.text)}</div>`).join('') : '<div class="chat-msg bot">Hello! Ask me about your attendance, fees, timetable, exams, quizzes, hostel, health slots, or campus navigation.</div>'}</div>
    <div class=form><input id=cq class=full placeholder="Ask anything about your authorized campus data..." onkeydown="if(event.key==='Enter')askCopilot()"><button id=cpAskBtn onclick="askCopilot()">Ask Copilot</button></div>
  `;
}
function askCopilotPrompt(p) { if ($('cq')) $('cq').value = p; askCopilot(); }
async function askCopilot() {
  const q = ($('cq')?.value || '').trim();
  if (!q) return;
  $('cq').value = '';
  COPILOT_HISTORY.push({ who: 'user', text: q });
  const box = $('chatBox');
  if (box) { box.innerHTML = COPILOT_HISTORY.map(m => `<div class="chat-msg ${m.who}">${escapeHtml(m.text)}</div>`).join('') + '<div class="chat-msg bot">Checking live database...</div>'; box.scrollTop = box.scrollHeight; }
  try {
    const j = await api('/api/copilot?q=' + encodeURIComponent(q));
    COPILOT_HISTORY.push({ who: 'bot', text: j.answer });
  } catch (e) {
    COPILOT_HISTORY.push({ who: 'bot', text: 'Error: ' + e.message });
  }
  if (box) { box.innerHTML = COPILOT_HISTORY.map(m => `<div class="chat-msg ${m.who}">${escapeHtml(m.text)}</div>`).join(''); box.scrollTop = box.scrollHeight; }
}

function escapeHtml(value) { return String(value ?? '').replace(/[&<>"']/g, char => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[char])); }

function bookCoverData(book, index) {
  const colors = [['#51253b', '#d4ad69'], ['#173b4a', '#e3ba73'], ['#43513b', '#e6d3aa'], ['#503a68', '#d9a77d']][index % 4];
  const words = String(book.title || 'Campus Library').split(/\s+/);
  let lines = [], line = '';
  for (const word of words) { if ((line + ' ' + word).trim().length > 20 && line) { lines.push(line); line = word; } else line = (line + ' ' + word).trim(); }
  if (line) lines.push(line);
  const title = lines.slice(0, 3).map((text, i) => `<tspan x="24" dy="${i ? 24 : 0}">${escapeHtml(text)}</tspan>`).join('');
  const category = escapeHtml(book.category || 'Campus Library');
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="280" height="360" viewBox="0 0 280 360"><rect width="280" height="360" rx="18" fill="${colors[0]}"/><path d="M0 265 Q90 190 280 235 V360 H0Z" fill="${colors[1]}" opacity=".88"/><circle cx="224" cy="68" r="31" fill="${colors[1]}" opacity=".9"/><path d="M26 50H100" stroke="${colors[1]}" stroke-width="3"/><text x="24" y="88" fill="${colors[1]}" font-family="Arial,sans-serif" font-size="12" font-weight="700" letter-spacing="2">${category.toUpperCase()}</text><text x="24" y="145" fill="white" font-family="Arial,sans-serif" font-size="19" font-weight="700">${title}</text><text x="24" y="330" fill="white" font-family="Arial,sans-serif" font-size="11" opacity=".85">GM UNIVERSITY · LIBRARY</text></svg>`;
  return `data:image/svg+xml;charset=utf-8,${encodeURIComponent(svg)}`;
}

async function library(c) {
  const [books, loans] = await Promise.all([api('/api/data?table=books'), ['STUDENT', 'LIBRARY', 'ADMIN'].includes(ROLE) ? api('/api/loans') : Promise.resolve([])]);
  c.innerHTML = `<div class=hero><h2>Campus Library</h2><p>Browse books, borrow copies, track 14-day loans, and process returns.</p></div>${loans.length ? `<div class=card style="margin-bottom:16px"><h3>${ROLE === 'STUDENT' ? 'Your Borrowed Books' : 'Active &amp; Past Loans'}</h3><div class=table><table><thead><tr><th>Book</th><th>Student</th><th>Checked out</th><th>Return by</th><th>Status</th><th>Action</th></tr></thead><tbody>${loans.map(loan => `<tr><td>${escapeHtml(loan.book)}</td><td>${escapeHtml(loan.user)}</td><td>${escapeHtml(loan.date)}</td><td>${escapeHtml(loan.due_date || '—')}</td><td>${escapeHtml(loan.display_status || loan.status)}</td><td>${loan.status !== 'Returned' ? `<button class=secondary onclick="returnBook('${escapeHtml(loan.id)}')">Return Book</button>` : 'Returned'}</td></tr>`).join('')}</tbody></table></div></div>` : ''}<div class=toolbar><input id=libq placeholder="Search title, author, ISBN..." oninput="filterBooks()"></div><div class=bookgrid>${books.map((book, index) => `<article class=book><img class=book-cover src="${bookCoverData(book, index)}" alt="Book cover" loading=lazy><h3>${escapeHtml(book.title)}</h3><p class=muted>${escapeHtml(book.author)} · ${escapeHtml(book.category)}</p><p>ISBN: ${escapeHtml(book.isbn)}</p><p><b>${escapeHtml(book.available)}</b> of ${escapeHtml(book.copies)} available · Shelf ${escapeHtml(book.shelf)}</p>${ROLE === 'STUDENT' ? `<button ${+book.available ? '' : 'disabled'} onclick="borrow('${escapeHtml(book.id)}')">${+book.available ? 'Borrow book' : 'No copies available'}</button>` : ''}</article>`).join('')}</div>`;
}
async function loansPage(c) {
  const loans = await api('/api/loans');
  c.innerHTML = `<div class=hero><h2>Library Loans</h2><p>Manage active and returned 14-day book loans.</p></div>${loans.length ? `<div class=table><table><thead><tr><th>Book</th><th>Student</th><th>Checked Out</th><th>Due Date</th><th>Status</th><th>Action</th></tr></thead><tbody>${loans.map(l => `<tr><td>${escapeHtml(l.book)}</td><td>${escapeHtml(l.user)}</td><td>${escapeHtml(l.date)}</td><td>${escapeHtml(l.due_date)}</td><td>${escapeHtml(l.display_status || l.status)}</td><td>${l.status !== 'Returned' ? `<button onclick="returnBook('${escapeHtml(l.id)}')">Mark Returned</button>` : 'Returned'}</td></tr>`).join('')}</tbody></table></div>` : '<div class=empty>No book loans recorded.</div>'}`;
}
function filterBooks() { const x = $('libq').value.toLowerCase(); document.querySelectorAll('.book').forEach(b => b.style.display = b.innerText.toLowerCase().includes(x) ? '' : 'none'); }
async function borrow(id) { try { const r = await api('/api/borrow', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ id, user: NAME }) }); toast(`Book checked out. Due ${r.due_date}.`, 'ok'); library($('content')); } catch (e) { toast(e.message, 'bad'); } }
async function returnBook(loanId) { try { await api('/api/return', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ loan_id: loanId }) }); toast('Book returned to inventory', 'ok'); show($('title').textContent); } catch (e) { toast(e.message, 'bad'); } }

async function sportsPage(c) {
  const [sports, events, registrations] = await Promise.all([api('/api/data?table=sports'), api('/api/data?table=sports_events'), api('/api/sports/registrations')]);
  const mine = new Set(registrations.filter(x => x.username === USERNAME).map(x => x.sport_id));
  c.innerHTML = `<div class=hero><h2>Campus Sports</h2><p>Choose a sport to register. Check event details and coordinators below.</p></div><div class=sports-grid>${sports.map((sport, index) => `<article class="card sport-card"><div class=sport-art aria-hidden=true>${['🏏', '⚽', '🏀', '🏐', '🏸', '🏃'][index % 6]}</div><span class=badge>${escapeHtml(sport.category)}</span><h3>${escapeHtml(sport.name)}</h3><p>${escapeHtml(sport.description)}</p><p class=muted>Venue: ${escapeHtml(sport.venue)}</p><p class=muted>Student coordinator: ${escapeHtml(sport.student_coordinator)}</p><p class=muted>Faculty coordinator: ${escapeHtml(sport.faculty_coordinator)}</p>${ROLE === 'STUDENT' ? `<button ${mine.has(sport.id) ? 'disabled' : ''} onclick="registerSport('${escapeHtml(sport.id)}')">${mine.has(sport.id) ? 'Registered' : 'Register for this sport'}</button>` : ''}</article>`).join('') || '<div class=empty>No sports activities yet.</div>'}</div>${['ADMIN', 'FACULTY'].includes(ROLE) ? `<h3>Student registrations</h3><div class=table><table><thead><tr><th>Student</th><th>Sport</th><th>Registered</th><th>Status</th></tr></thead><tbody>${registrations.map(x => `<tr><td>${escapeHtml(x.student_name)}</td><td>${escapeHtml(x.sport_name)}</td><td>${escapeHtml(x.registered_at)}</td><td>${escapeHtml(x.status)}</td></tr>`).join('')}</tbody></table></div>` : ''}<h3>Sports Events</h3><div class=event-grid>${events.map(event => `<article class=card><span class="badge ${event.status === 'SAMPLE' ? 'warn' : 'ok'}">${escapeHtml(event.status)}</span><h3>${escapeHtml(event.title)}</h3><p>${escapeHtml(event.sport)} · ${escapeHtml(event.date)} · ${escapeHtml(event.location)}</p><p class=muted>Student coordinator: ${escapeHtml(event.student_coordinator)} · Faculty coordinator: ${escapeHtml(event.faculty_coordinator)}</p></article>`).join('')}</div>`;
}
async function registerSport(id) { try { await api('/api/sports/registrations', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ sport_id: id }) }); toast('Registered for sport', 'ok'); await sportsPage($('content')); } catch (e) { toast(e.message, 'bad'); } }

async function technicalPage(c) {
  const [events, regs] = await Promise.all([api('/api/technical-events'), api('/api/technical-events/registrations').catch(() => [])]);
  const myRegs = new Set(regs.filter(r => r.username === USERNAME).map(r => r.event_id));
  const canPromote = ROLE === 'FACULTY' || ROLE === 'ADMIN';
  c.innerHTML = `<div class=hero><h2>Technical Events</h2><p>Discover and register for technical events and hackathons.</p></div>${canPromote ? `<div class=card style="margin-bottom:16px"><h3>Promote a technical event</h3><div class=form style="padding:0;border:0"><input id=teTitle class=full maxlength=100 placeholder="Event title"><input id=teDate type=date value="${new Date().toISOString().slice(0, 10)}"><input id=teLocation maxlength=120 placeholder="Venue"><input id=teStudentCoordinator maxlength=80 placeholder="Student coordinator (optional)"><textarea id=teDescription class=full maxlength=1000 rows=3 placeholder="Event details"></textarea><button onclick="publishTechnicalEvent()">Publish event</button></div></div>` : ''}<div class=event-grid>${events.map(event => `<article class=card><span class="badge ${event.status === 'SAMPLE' ? 'warn' : 'ok'}">${escapeHtml(event.status)}</span><h3>${escapeHtml(event.title)}</h3><p>${escapeHtml(event.description)}</p><p class=muted>${escapeHtml(event.date)} · ${escapeHtml(event.location)}</p><p class=muted>Faculty coordinator: ${escapeHtml(event.faculty_coordinator || event.created_by_name || 'Campus Faculty')}</p>${ROLE === 'STUDENT' ? `<button ${myRegs.has(event.id) ? 'disabled' : ''} onclick="registerTechEvent('${escapeHtml(event.id)}')">${myRegs.has(event.id) ? 'Registered' : 'Register for Event'}</button>` : ''}</article>`).join('') || '<div class=empty>No technical events posted yet.</div>'}</div>`;
}
async function publishTechnicalEvent() { try { await api('/api/technical-events', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ title: $('teTitle').value, date: $('teDate').value, location: $('teLocation').value, description: $('teDescription').value, student_coordinator: $('teStudentCoordinator').value }) }); toast('Technical event published', 'ok'); show('Technical'); } catch (e) { toast(e.message, 'bad'); } }
async function registerTechEvent(eventId) { try { await api('/api/technical-events/registrations', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ event_id: eventId }) }); toast('Registered for technical event', 'ok'); show('Technical'); } catch (e) { toast(e.message, 'bad'); } }

async function notes(c) {
  const a = await api('/api/data?table=notes');
  c.innerHTML = (ROLE === 'FACULTY' ? `<div class=form><input id=nt placeholder="Note title"><input id=nc placeholder="Course code"><input id=nf placeholder="File name"><button onclick="uploadNote()">Upload Note</button></div>` : '') + '<div class=grid>' + a.map(n => `<div class=card><h3>📄 ${escapeHtml(n.title)}</h3><p class=muted>${escapeHtml(n.course)} · ${escapeHtml(n.faculty)}</p><p>${escapeHtml(n.file)}</p><button onclick="downloadText('${escapeHtml(n.title)}','${escapeHtml(n.course)}','${escapeHtml(n.faculty)}','Study notes')">Download notes</button></div>`).join('') + '</div>';
}
async function uploadNote() { try { await api('/api/notes/upload', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ title: $('nt').value, course: $('nc').value, faculty: NAME, file: $('nf').value }) }); toast('Note uploaded', 'ok'); show('Notes'); } catch (e) { toast(e.message, 'bad'); } }

async function attendance(c) {
  const [a, courses] = await Promise.all([api('/api/data?table=attendance'), api('/api/data?table=courses')]);
  if (ROLE === 'FACULTY' || ROLE === 'ADMIN') {
    const students = await api('/api/data?table=students');
    const myCourses = ROLE === 'FACULTY' ? courses.filter(x => x.faculty === NAME) : courses;
    const present = a.filter(x => String(x.status).toLowerCase() === 'present').length, absent = a.filter(x => String(x.status).toLowerCase() === 'absent').length, late = a.filter(x => String(x.status).toLowerCase() === 'late').length;
    c.innerHTML = `${ROLE === 'FACULTY' ? `<div class=card style="margin-bottom:16px"><h3>Mark Class Attendance (Duplicate Safe)</h3><div class=form style="padding:0;border:0"><select id=as>${students.map(s => `<option value="${escapeHtml(s.name)}">${escapeHtml(s.name)} (${escapeHtml(s.register_number || s.course)})</option>`).join('')}</select><select id=ac>${(myCourses.length ? myCourses : courses).map(x => `<option value="${escapeHtml(x.code)}">${escapeHtml(x.code)} · ${escapeHtml(x.name)}</option>`).join('')}</select><input id=ad type=date value="${new Date().toISOString().slice(0, 10)}"><select id=ast><option>Present</option><option>Absent</option><option>Late</option></select><button onclick="markAtt()">Save Attendance</button></div></div>` : '<div class=card style="margin-bottom:16px"><h3>Administration Attendance Register</h3></div>'}<div class=grid style="margin-bottom:16px"><div class=card><div class=muted>Present</div><div class=stat>${present}</div></div><div class=card><div class=muted>Absent</div><div class=stat>${absent}</div></div><div class=card><div class=muted>Late</div><div class=stat>${late}</div></div><div class=card><div class=muted>Total records</div><div class=stat>${a.length}</div></div></div>` + attTable(a);
  } else {
    const mine = a.filter(x => x.student === NAME);
    const present = mine.filter(x => String(x.status).toLowerCase() === 'present').length;
    const pct = mine.length ? Math.round(present / mine.length * 1000) / 10 : 0;
    const notifications = await api('/api/notifications?student=' + encodeURIComponent(NAME));
    const warnings = notifications.filter(x => !x.type || x.type === 'ATTENDANCE');
    const byCourse = {};
    mine.forEach(r => { const k = r.course || 'General'; byCourse[k] = byCourse[k] || { p: 0, t: 0 }; byCourse[k].t++; if (String(r.status).toLowerCase() === 'present') byCourse[k].p++; });
    const courseCards = Object.entries(byCourse).map(([k, v]) => { const cp = Math.round(v.p * 1000 / v.t) / 10; return `<div class=card><h3>${escapeHtml(k)}</h3><div class=stat>${cp}%</div><div class="progress-track"><div class="progress-fill" style="width:${cp}%"></div></div><p class=muted>${v.p} / ${v.t} classes</p></div>`; }).join('');
    const warningHtml = warnings.length ? warnings.map(x => `<div class=notice><h3>Attendance Warning — ${escapeHtml(x.course)}</h3><p>Attendance is <b>${escapeHtml(x.percentage)}%</b>, below 75%. Attend approximately <b>${escapeHtml(x.classes_needed)}</b> consecutive classes to reach 75%.</p></div>`).join('') : '<div class=card><p class=muted>All recorded courses are at or above the 75% attendance requirement.</p></div>';
    c.innerHTML = `<div class=hero><h2>Overall attendance: ${pct}%</h2><p>${present} present out of ${mine.length} recorded sessions (includes approved hackathon credits)</p><div style="margin-top:10px"><button class="secondary" onclick="show('Hackathon Credits')">Apply Hackathon Attendance Credit</button></div></div><div class=grid style="margin-bottom:16px">${courseCards}</div><h3>Course Warnings</h3>${warningHtml}` + attTable(mine);
  }
}
function attTable(a) { return `<div class=table style="margin-top:16px"><table><thead><tr><th>Student</th><th>Course</th><th>Date</th><th>Status</th><th>Source / Notes</th></tr></thead><tbody>${a.map(x => `<tr><td>${escapeHtml(x.student)}</td><td>${escapeHtml(x.course)}</td><td>${escapeHtml(x.date)}</td><td>${escapeHtml(x.status)}</td><td>${escapeHtml(x.notes || x.credit_source || 'Class Roll')}</td></tr>`).join('')}</tbody></table></div>`; }
async function markAtt() { try { const res = await api('/api/attendance', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ student: $('as').value, course: $('ac').value, date: $('ad').value, status: $('ast').value }) }); toast(res.message || 'Attendance saved', 'ok'); show('Attendance'); } catch (e) { toast(e.message, 'bad'); } }

async function notifications(c) {
  const items = await api('/api/notifications?student=' + encodeURIComponent(NAME));
  const attendanceItems = items.filter(x => !x.type || x.type === 'ATTENDANCE');
  const eventItems = items.filter(x => x.type === 'TECHNICAL_EVENT' || x.type === 'SPORTS_EVENT');
  c.innerHTML = `<div class=hero><h2>🔔 Notifications</h2><p>Attendance alerts and upcoming campus events.</p></div><h3>Upcoming events</h3><div class=event-grid>${eventItems.map(x => `<article class="notice event-notice"><span class=badge>${x.type === 'SPORTS_EVENT' ? 'Sports Event' : 'Technical Event'}</span><h3>${escapeHtml(x.title)}</h3><p>${escapeHtml(x.message)}</p><p>${escapeHtml(x.date)} · ${escapeHtml(x.location)}</p></article>`).join('') || '<div class=empty>No upcoming sports or technical events.</div>'}</div><h3>Attendance warnings</h3>${attendanceItems.map(x => `<div class=notice><h3>Attendance Warning — ${escapeHtml(x.course)}</h3><p>Attendance: <b>${escapeHtml(x.percentage)}%</b> · approx <b>${escapeHtml(x.classes_needed)}</b> classes needed to reach 75%.</p></div>`).join('') || '<div class=card><p class=muted>No attendance warnings.</p></div>'}`;
}

async function assignments(c) {
  const [a, subs] = await Promise.all([api('/api/assignments'), api('/api/assignments/submissions').catch(() => [])]);
  const mySubs = new Set(subs.filter(s => s.username === USERNAME).map(s => s.assignment_id));
  c.innerHTML = `<div class=hero><h2>Assignments</h2><p>${ROLE === 'FACULTY' ? 'Publish work and review student submissions.' : 'View assignment details, download brief, and submit your work.'}</p></div>${ROLE === 'FACULTY' ? `<div class=card style="margin-bottom:16px"><h3>Publish assignment</h3><div class=form style="padding:0;border:0"><input id=assignmentTitle placeholder="Assignment title"><input id=assignmentCourse placeholder="Course"><input id=assignmentDue type=date value="${new Date().toISOString().slice(0, 10)}"><textarea id=assignmentInstructions class=full rows=3 maxlength=3000 placeholder="Assignment instructions"></textarea><button onclick="publishAssignment()">Submit assignment</button></div></div>` : ''}<div class=grid>${a.map(x => `<div class=card><h3>${escapeHtml(x.title)}</h3><p class=muted>${escapeHtml(x.course || 'All courses')} · ${escapeHtml(x.faculty || 'Faculty')}</p><p>Due: ${escapeHtml(x.due || '-')} · ${escapeHtml(x.status || 'Open')}</p>${x.instructions ? `<p>${escapeHtml(x.instructions)}</p>` : ''}<div class=toolbar><button class=secondary onclick="downloadAssignment('${encodeURIComponent(x.title || 'Assignment')}','${encodeURIComponent(x.course || 'Campus')}','${encodeURIComponent(x.due || '-')}','${encodeURIComponent(x.instructions || '')}')">Download</button>${ROLE === 'STUDENT' ? `<button ${mySubs.has(x.id) ? 'disabled' : ''} onclick="openSubmitAssignmentModal('${escapeHtml(x.id)}','${escapeHtml(x.title)}')">${mySubs.has(x.id) ? 'Submitted' : 'Submit Work'}</button>` : ''}</div></div>`).join('') || '<div class=empty>No assignments available.</div>'}</div>${ROLE !== 'STUDENT' && subs.length ? `<h3 style="margin-top:16px">Student Submissions</h3>${hostelTable(subs, [['assignment_title', 'Assignment'], ['student_name', 'Student'], ['submission_note', 'Notes'], ['submission_link', 'Link'], ['submitted_at', 'Submitted']])}` : ''}`;
}
function openSubmitAssignmentModal(id, title) {
  openModal(`<h3>Submit Assignment · ${escapeHtml(title)}</h3><div class="form"><textarea id="subAssNote" class="full" rows="3" placeholder="Summary / notes"></textarea><input id="subAssLink" class="full" placeholder="GitHub / Drive / PDF link"><button class="full" onclick="submitAssignmentWork('${escapeHtml(id)}')">Submit to Database</button><button type="button" class="secondary full" onclick="closeModal()">Cancel</button></div>`);
}
async function submitAssignmentWork(id) { try { await api('/api/assignments/submissions', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ assignment_id: id, submission_note: $('subAssNote').value, submission_link: $('subAssLink').value }) }); toast('Assignment submitted', 'ok'); closeModal(); show('Assignments'); } catch (e) { toast(e.message, 'bad'); } }
async function publishAssignment() { try { await api('/api/assignments', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ title: $('assignmentTitle').value, course: $('assignmentCourse').value, due: $('assignmentDue').value, instructions: $('assignmentInstructions').value }) }); toast('Assignment published', 'ok'); show('Assignments'); } catch (e) { toast(e.message, 'bad'); } }

function downloadText(title, course, faculty, detail) { const text = `${title}\n\nCourse: ${course}\n${faculty}\n${detail || ''}\n\nGenerated from SMART CAMPUS 360 - GM University\n`; const blob = new Blob([text], { type: 'text/plain;charset=utf-8' }), url = URL.createObjectURL(blob), a = document.createElement('a'); a.href = url; a.download = (title || 'campus-document').replace(/[^a-z0-9]+/gi, '-').replace(/^-|-$/g, '') + '.txt'; document.body.appendChild(a); a.click(); a.remove(); setTimeout(() => URL.revokeObjectURL(url), 1000); }
function downloadAssignment(t, c, d, i) { downloadText(decodeURIComponent(t), decodeURIComponent(c), 'Assignment', 'Due: ' + decodeURIComponent(d) + '\n' + decodeURIComponent(i)); }
function digital(c) { return gateDigitalIdPage(c); }

async function help(c) {
  const tickets = await api('/api/helpdesk'), isAdmin = ROLE === 'ADMIN', isResponder = ROLE === 'ADMIN' || ROLE === 'FACULTY';
  c.innerHTML = `<div class=hero><h2>Campus Complaints, Queries &amp; Helpdesk</h2><p>Report campus maintenance issues, submit academic queries to faculty, or contact administration.</p></div><div class="grid"><article class=card><h3>IT company placement roadmap</h3><p>Open detailed preparation plans for major IT companies.</p><button onclick="openPlacementRoadmap()">View company roadmaps</button></article><article class=card><h3>Campus Maintenance &amp; Support</h3><p>Report maintenance issues, IT problems, or student queries and track resolution live.</p></article></div><div id=placementRoadmap></div><div class=card style="margin-top:15px"><h3>${isResponder ? 'Submit or Respond to Requests' : 'Create a Complaint / Helpdesk Request'}</h3><div class=form><label>Request type<select id=helpCategory onchange="showPlacementRoadmap()"><option value=MAINTENANCE_COMPLAINT>Campus Maintenance Complaint</option><option value=CAMPUS_COMPLAINT>General Campus Complaint</option><option value=ACADEMIC_QUERY>Academic Query (to Faculty)</option><option value=IT_SUPPORT>IT / Wi-Fi / Login Support</option><option value=LIBRARY_SUPPORT>Library Support</option><option value=PLACEMENT_ROADMAP>Placement Roadmap</option><option value=CAMPUS_SERVICES>Campus Services</option><option value=ADMINISTRATION_MESSAGE>Message to Administration</option></select></label><input id=helpLocation maxlength=100 placeholder="Location / Block / Room (optional)"><input id=helpSubject maxlength=120 placeholder="Subject"><textarea id=helpDescription rows=3 maxlength=2000 placeholder="Describe the issue or question"></textarea><button onclick="submitHelpdesk()">Submit Request</button></div></div><h3>${isResponder ? 'Inbox &amp; Student Queries' : 'Your Requests &amp; Resolution Status'}</h3>${tickets.length ? `<div class=grid>${tickets.map(ticket => `<article class=card><span class="badge ${ticket.status === 'RESOLVED' ? 'ok' : 'warn'}">${escapeHtml(ticket.status)}</span><p class=muted>${escapeHtml(ticket.category_label || ticket.category)} · ${escapeHtml(ticket.assigned_to || 'Administration')}${ticket.location ? ' · ' + escapeHtml(ticket.location) : ''}</p>${isResponder ? `<p><b>From:</b> ${escapeHtml(ticket.reported_by)}</p>` : ''}<h3>${escapeHtml(ticket.subject)}</h3><p>${escapeHtml(ticket.description)}</p>${ticket.admin_reply ? `<div class=notice><b>Response (${escapeHtml(ticket.responded_by || 'Staff')})</b><p>${escapeHtml(ticket.admin_reply)}</p></div>` : ''}${(isAdmin || (ROLE === 'FACULTY' && ticket.category === 'ACADEMIC_QUERY')) ? `<label>Reply<textarea id="helpReply-${escapeHtml(ticket.id)}" rows=2>${escapeHtml(ticket.admin_reply || '')}</textarea></label><label>Status<select id="helpStatus-${escapeHtml(ticket.id)}">${['OPEN', 'IN_PROGRESS', 'RESOLVED'].map(status => `<option ${ticket.status === status ? 'selected' : ''}>${status}</option>`).join('')}</select></label><button onclick="replyHelpdesk('${escapeHtml(ticket.id)}')">Save reply</button>` : `<p class=muted>Submitted ${escapeHtml(ticket.created_at)}</p>`}</article>`).join('')}</div>` : '<div class=empty>No helpdesk requests yet.</div>'}`;
  showPlacementRoadmap();
}
async function submitHelpdesk() { const subject = $('helpSubject').value.trim(), description = $('helpDescription').value.trim(); if (!subject || !description) { toast('Enter a subject and description.', 'bad'); return; } try { await api('/api/helpdesk', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ category: $('helpCategory').value, location: $('helpLocation')?.value.trim() || '', subject, description }) }); toast('Ticket submitted', 'ok'); await help($('content')); } catch (e) { toast(e.message, 'bad'); } }
function openPlacementRoadmap() { const select = $('helpCategory'); if (select) { select.value = 'PLACEMENT_ROADMAP'; showPlacementRoadmap(); $('placementRoadmap')?.scrollIntoView({ behavior: 'smooth', block: 'start' }); } }
function showPlacementRoadmap() { const panel = $('placementRoadmap'), select = $('helpCategory'); if (!panel || !select || select.value !== 'PLACEMENT_ROADMAP') { if (panel) panel.innerHTML = ''; return; } const companies = [['TCS', 'Programming Fundamentals', 'Java/Python basics', 'Data structures and algorithms', 'SQL and database projects', 'TCS NQT aptitude & coding', 'Mock interviews'], ['Infosys', 'Programming Fundamentals', 'OOP and Java/Python', 'Algorithms and SQL', 'Certification modules', 'HackWithInfy practice', 'Technical and HR rounds'], ['Wipro', 'Core programming', 'Quantitative aptitude', 'C, Java or Python projects', 'Data structures and SQL', 'Elite coding assessment', 'Technical & HR'], ['Amazon', 'Advanced data structures', 'Algorithms & complexity', 'System design basics', 'Cloud & Linux', 'Online coding assessment', 'Bar-raiser rounds'], ['Microsoft', 'C++/Java/Python', 'DSA & problem solving', 'OOD & debugging', 'System design', 'Online coding', 'Technical & HR']]; panel.innerHTML = `<div class=card style="margin-top:15px"><h3>Detailed placement roadmaps</h3><div class=grid>${companies.map(([name, ...steps]) => `<article class=card><h3>${escapeHtml(name)}</h3><ol>${steps.map(step => `<li>${escapeHtml(step)}</li>`).join('')}</ol></article>`).join('')}</div></div>`; }
async function replyHelpdesk(id) { try { await api('/api/helpdesk', { method: 'PUT', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ id, admin_reply: $('helpReply-' + id).value, status: $('helpStatus-' + id).value }) }); toast('Reply saved', 'ok'); await help($('content')); } catch (e) { toast(e.message, 'bad'); } }

async function reports(c) {
  const d = await api('/api/dashboard?role=' + ROLE);
  c.innerHTML = `<div class=grid>${[['Campus activity', d.events + ' events · ' + d.bookings + ' bookings'], ['Academic', d.courses + ' courses · ' + d.assignments + ' assignments'], ['Operations', d.resources + ' resources · ' + d.maintenance + ' maintenance records'], ['Transport', d.buses + ' buses'], ['Lost & Found', d.lostfound + ' reports']].map(x => `<div class=card><h3>${x[0]}</h3><p>${escapeHtml(x[1])}</p></div>`).join('')}</div>`;
}
function tableHTML(a, cols) { return `<div class=table><table><tr>${cols.map(c => `<th>${escapeHtml(c)}</th>`).join('')}</tr>${a.map(r => `<tr>${cols.map(c => `<td>${escapeHtml(r[c] || '')}</td>`).join('')}</tr>`).join('')}</table></div>`; }
