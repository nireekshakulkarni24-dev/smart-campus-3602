/* Smart Campus 360 - Database-Driven Modules Extension */
let SYNC_TIMER = null;
let LAST_DATA_VERSION = '';
let COPILOT_HISTORY = [];
let ACTIVE_QUIZ_TIMER = null;

function toast(message, kind = 'info') {
  const host = $('toastHost');
  if (!host) return;
  const el = document.createElement('div');
  el.className = 'toast ' + kind;
  el.textContent = String(message || '');
  host.appendChild(el);
  setTimeout(() => el.remove(), 4200);
}

function toggleTheme() {
  const dark = document.body.classList.toggle('dark-mode');
  try { localStorage.setItem('sc360_theme', dark ? 'dark' : 'light'); } catch (_) {}
}
try {
  if (localStorage.getItem('sc360_theme') === 'dark') document.body.classList.add('dark-mode');
} catch (_) {}

function togglePassVisibility(inputId, btn) {
  const el = $(inputId);
  if (!el) return;
  const showPass = el.type === 'password';
  el.type = showPass ? 'text' : 'password';
  if (btn) btn.textContent = showPass ? '🙈' : '👁';
}

function openModal(html) {
  const host = $('modalHost');
  if (!host) return;
  host.innerHTML = `<div class="modal-card">${html}</div>`;
  host.hidden = false;
  host.onclick = ev => { if (ev.target === host) closeModal(); };
}
function closeModal() {
  const host = $('modalHost');
  if (host) { host.hidden = true; host.innerHTML = ''; }
}

function openForgotPasswordModal() {
  openModal(`
    <h3>Reset Password</h3>
    <p class="muted">Verify your account using your registered email or register number to set a new password.</p>
    <div class="form">
      <input id="fpUser" class="full" placeholder="Username (e.g. student)">
      <input id="fpEmail" placeholder="Registered email (optional if reg no given)">
      <input id="fpReg" placeholder="Register number (optional if email given)">
      <input id="fpNewPass" type="password" class="full" placeholder="New password (6+ characters)">
      <button class="full" onclick="submitForgotPassword()">Reset Password</button>
      <button type="button" class="secondary full" onclick="closeModal()">Cancel</button>
    </div>
    <div id="fpMsg"></div>
  `);
}

async function submitForgotPassword() {
  const msg = $('fpMsg');
  try {
    const res = await api('/api/password-reset', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        username: $('fpUser').value.trim(),
        email: $('fpEmail').value.trim(),
        register_number: $('fpReg').value.trim(),
        new_password: $('fpNewPass').value
      })
    });
    toast(res.message || 'Password updated', 'ok');
    closeModal();
  } catch (e) {
    if (msg) msg.innerHTML = `<div class="gate-message bad">${escapeHtml(e.message)}</div>`;
  }
}

function openRegisterModal() {
  openModal(`
    <h3>Create Student Account</h3>
    <p class="muted">Register with your university details. Duplicate usernames or register numbers are blocked.</p>
    <div class="form">
      <input id="regName" class="full" placeholder="Full name">
      <input id="regUser" placeholder="Username (3+ chars)">
      <input id="regEmail" type="email" placeholder="University email">
      <input id="regNo" placeholder="Register number (optional)">
      <select id="regCourse">
        <option value="CS-DS">CS-DS</option>
        <option value="CS">CS</option>
        <option value="AI-DS">AI-DS</option>
        <option value="IT">IT</option>
        <option value="EC">EC</option>
      </select>
      <input id="regSem" type="number" min="1" max="8" value="1" placeholder="Semester">
      <input id="regPhone" placeholder="Phone number">
      <input id="regAddr" class="full" placeholder="Residential address">
      <input id="regPass" type="password" class="full" placeholder="Password (6+ characters)">
      <button class="full" onclick="submitStudentRegister()">Create Account</button>
      <button type="button" class="secondary full" onclick="closeModal()">Cancel</button>
    </div>
    <div id="regMsg"></div>
  `);
}

async function submitStudentRegister() {
  const msg = $('regMsg');
  try {
    const res = await api('/api/register', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        name: $('regName').value,
        username: $('regUser').value,
        email: $('regEmail').value,
        register_number: $('regNo').value,
        course: $('regCourse').value,
        semester: $('regSem').value,
        phone: $('regPhone').value,
        address: $('regAddr').value,
        password: $('regPass').value
      })
    });
    toast(res.message || 'Account created', 'ok');
    if ($('u')) $('u').value = $('regUser').value.trim();
    if ($('loginRole')) $('loginRole').value = 'STUDENT';
    closeModal();
  } catch (e) {
    if (msg) msg.innerHTML = `<div class="gate-message bad">${escapeHtml(e.message)}</div>`;
  }
}

function startSyncWatcher() {
  stopSyncWatcher();
  LAST_DATA_VERSION = '';
  SYNC_TIMER = setInterval(async () => {
    if (!SESSION_TOKEN) return;
    const pill = $('syncPill');
    try {
      const v = await api('/api/sync/version');
      if (pill) { pill.className = 'badge ok'; pill.textContent = '● Live DB Synced'; }
      if (LAST_DATA_VERSION && LAST_DATA_VERSION !== v.version) {
        LAST_DATA_VERSION = v.version;
        const activeEl = document.activeElement;
        const editingForm = activeEl && $('content')?.contains(activeEl) && ['INPUT', 'TEXTAREA', 'SELECT'].includes(activeEl.tagName);
        if (!editingForm && !ACTIVE_QUIZ_TIMER) {
          const cur = $('title')?.textContent;
          if (cur) show(cur);
        }
      } else {
        LAST_DATA_VERSION = v.version;
      }
    } catch (_) {
      if (pill) { pill.className = 'badge bad'; pill.textContent = '● Reconnecting...'; }
    }
  }, 5000);
}
function stopSyncWatcher() {
  if (SYNC_TIMER) { clearInterval(SYNC_TIMER); SYNC_TIMER = null; }
  if (ACTIVE_QUIZ_TIMER) { clearInterval(ACTIVE_QUIZ_TIMER); ACTIVE_QUIZ_TIMER = null; }
}

// =========================================================
// 1. PROFILE & ADDRESS PAGE
// =========================================================
async function profilePage(c) {
  let p = {};
  try { p = await api('/api/profile'); } catch (e) {
    p = { name: NAME, username: USERNAME, role: ROLE };
  }
  const initials = String(p.name || NAME || 'U').split(/\s+/).map(x => x[0] || '').join('').slice(0, 2).toUpperCase();
  const avatarHtml = p.photo_data
    ? `<img id="profPhotoPreview" class="profile-avatar" src="${escapeHtml(p.photo_data)}" alt="Profile photo">`
    : `<div id="profPhotoFallback" class="profile-avatar">${escapeHtml(initials)}</div><img id="profPhotoPreview" class="profile-avatar" hidden alt="Profile photo">`;

  c.innerHTML = `
    <div class="hero">
      <h2>My Profile &amp; Address</h2>
      <p>Database-synchronized academic identity, contact details, and residential address.</p>
    </div>
    <div class="grid">
      <div class="card">
        <div style="display:flex;gap:14px;align-items:center;margin-bottom:14px">
          ${avatarHtml}
          <div>
            <h3 style="margin:0">${escapeHtml(p.name || NAME)}</h3>
            <p class="muted" style="margin:4px 0">${escapeHtml(p.role || ROLE)} · @${escapeHtml(p.username || USERNAME)}</p>
            ${p.register_number ? `<span class="badge">${escapeHtml(p.register_number)}</span>` : ''}
          </div>
        </div>
        <p><b>Department:</b> ${escapeHtml(p.department || p.course || 'Not assigned')}</p>
        <p><b>Course / Program:</b> ${escapeHtml(p.course || '—')}</p>
        <p><b>Semester / Year:</b> Sem ${escapeHtml(p.semester || '—')} · Year ${escapeHtml(p.year || '—')}</p>
        <p><b>Address:</b> ${escapeHtml([p.address, p.city, p.pincode].filter(Boolean).join(', ') || 'Not entered yet')}</p>
        <label style="display:block;margin-top:12px;font-size:13px;color:var(--muted)">Upload profile photo (optional, PNG/JPG &lt; 400 KB)
          <input id="profPhotoInput" type="file" accept="image/*" onchange="previewProfilePhoto(this)">
        </label>
      </div>
      <div class="card">
        <h3>Update Personal &amp; Address Details</h3>
        <div class="form" style="padding:0;border:0">
          <label>Full Name<input id="profName" value="${escapeHtml(p.name || NAME)}"></label>
          <label>Email<input id="profEmail" type="email" value="${escapeHtml(p.email || '')}"></label>
          <label>Phone<input id="profPhone" value="${escapeHtml(p.phone || '')}" placeholder="+91 9876543210"></label>
          <label>Department<input id="profDept" value="${escapeHtml(p.department || p.course || '')}"></label>
          <label>Semester<input id="profSem" type="number" min="1" max="12" value="${escapeHtml(p.semester || '')}"></label>
          ${ROLE === 'FACULTY' ? `<label>Office / Cabin<input id="profCabin" value="${escapeHtml(p.cabin || '')}" placeholder="Block A · Room 201"></label><label>Availability<input id="profAvail" value="${escapeHtml(p.availability || '')}" placeholder="Mon–Fri 10:00–16:00"></label>` : ''}
          <label>Skills<input id="profSkills" value="${escapeHtml(p.skills || '')}" placeholder="Java, Python, SQL"></label>
          <label class="full">Street Address<textarea id="profAddress" rows="2" placeholder="House/Street, Area">${escapeHtml(p.address || '')}</textarea></label>
          <label>City<input id="profCity" value="${escapeHtml(p.city || '')}"></label>
          <label>PIN Code<input id="profPin" value="${escapeHtml(p.pincode || '')}"></label>
          <label>LinkedIn<input id="profLinkedIn" value="${escapeHtml(p.linkedin || '')}"></label>
          <label>GitHub<input id="profGitHub" value="${escapeHtml(p.github || '')}"></label>
          <label class="full">Bio<textarea id="profBio" rows="2">${escapeHtml(p.bio || '')}</textarea></label>
          <button class="full" onclick="saveProfileDetails()">Save Profile &amp; Address</button>
        </div>
      </div>
    </div>
    <div class="card" style="margin-top:16px">
      <h3>Change Password</h3>
      <div class="form" style="padding:0;border:0">
        <input id="cpCurrent" type="password" placeholder="Current password">
        <input id="cpNew" type="password" placeholder="New password (6+ characters)">
        <button onclick="changeMyPassword()">Update Password</button>
      </div>
    </div>
  `;
}

let STAGED_PROFILE_PHOTO = '';
function previewProfilePhoto(input) {
  const file = input.files && input.files[0];
  if (!file) return;
  if (file.size > 400000) { toast('Choose an image smaller than 400 KB.', 'bad'); return; }
  const reader = new FileReader();
  reader.onload = () => {
    STAGED_PROFILE_PHOTO = String(reader.result || '');
    const img = $('profPhotoPreview'), fb = $('profPhotoFallback');
    if (img) { img.src = STAGED_PROFILE_PHOTO; img.hidden = false; }
    if (fb) fb.hidden = true;
  };
  reader.readAsDataURL(file);
}

async function saveProfileDetails() {
  try {
    const payload = {
      name: $('profName').value.trim(),
      email: $('profEmail').value.trim(),
      phone: $('profPhone').value.trim(),
      department: $('profDept').value.trim(),
      semester: $('profSem').value.trim(),
      skills: $('profSkills').value.trim(),
      address: $('profAddress').value.trim(),
      city: $('profCity').value.trim(),
      pincode: $('profPin').value.trim(),
      linkedin: $('profLinkedIn').value.trim(),
      github: $('profGitHub').value.trim(),
      bio: $('profBio').value.trim(),
      cabin: $('profCabin')?.value.trim() || '',
      availability: $('profAvail')?.value.trim() || ''
    };
    if (STAGED_PROFILE_PHOTO) payload.photo_data = STAGED_PROFILE_PHOTO;
    const res = await api('/api/profile/update', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload)
    });
    if (payload.name) { NAME = payload.name; $('who').textContent = NAME; }
    STAGED_PROFILE_PHOTO = '';
    toast(res.message || 'Profile saved', 'ok');
    show('My Profile');
  } catch (e) { toast(e.message, 'bad'); }
}

async function changeMyPassword() {
  try {
    const res = await api('/api/password-reset', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ current_password: $('cpCurrent').value, new_password: $('cpNew').value })
    });
    $('cpCurrent').value = ''; $('cpNew').value = '';
    toast(res.message || 'Password updated', 'ok');
  } catch (e) { toast(e.message, 'bad'); }
}

// =========================================================
// 2. TIMETABLE
// =========================================================
async function timetablePage(c) {
  const [slots, courses, depts] = await Promise.all([
    api('/api/timetable'),
    api('/api/data?table=courses'),
    api('/api/departments')
  ]);
  const canEdit = ROLE === 'ADMIN' || ROLE === 'FACULTY';
  const days = ['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'];
  const grouped = days.map(d => ({ day: d, list: slots.filter(s => s.day === d).sort((a, b) => (a.start_time || '').localeCompare(b.start_time || '')) })).filter(g => g.list.length > 0);

  c.innerHTML = `
    <div class="hero"><h2>Smart Timetable</h2><p>Department, semester, and room-conflict checked class schedules.</p></div>
    ${canEdit ? `<div class="card" style="margin-bottom:16px"><h3>Add Timetable Slot</h3><div class="form" style="padding:0;border:0">
      <select id="ttDept">${depts.map(d => `<option value="${escapeHtml(d.code)}">${escapeHtml(d.code)} · ${escapeHtml(d.name)}</option>`).join('')}</select>
      <input id="ttSem" type="number" min="1" max="8" value="3" placeholder="Semester">
      <select id="ttDay">${days.map(d => `<option>${d}</option>`).join('')}</select>
      <input id="ttStart" type="time" value="09:00">
      <input id="ttEnd" type="time" value="10:00">
      <select id="ttCourse">${courses.map(x => `<option value="${escapeHtml(x.code)}">${escapeHtml(x.code)} · ${escapeHtml(x.name)}</option>`).join('')}</select>
      <input id="ttRoom" placeholder="Room (e.g. Computer Lab 1)">
      <button onclick="saveTimetableSlot()">Add Slot</button>
    </div></div>` : ''}
    ${grouped.length ? `<div class="grid">${grouped.map(g => `<div class="card"><h3>${escapeHtml(g.day)}</h3>${g.list.map(s => `
      <div style="padding:8px 0;border-bottom:1px solid var(--line)">
        <b>${escapeHtml(s.start_time)}–${escapeHtml(s.end_time)}</b> · <span class="badge">${escapeHtml(s.course_code)}</span>
        <div>${escapeHtml(s.course_name)}</div>
        <div class="muted">${escapeHtml(s.department)} Sem ${escapeHtml(s.semester)} · ${escapeHtml(s.room)} · ${escapeHtml(s.faculty)}</div>
        ${ROLE === 'ADMIN' ? `<button class="danger" style="margin-top:6px;padding:5px 10px" onclick="deleteTimetableSlot('${escapeHtml(s.id)}')">Remove</button>` : ''}
      </div>`).join('')}</div>`).join('')}</div>` : '<div class="empty">No timetable slots configured for your filter yet.</div>'}
  `;
}

async function saveTimetableSlot() {
  try {
    await api('/api/timetable', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        department: $('ttDept').value, semester: $('ttSem').value, day: $('ttDay').value,
        start_time: $('ttStart').value, end_time: $('ttEnd').value,
        course_code: $('ttCourse').value, room: $('ttRoom').value
      })
    });
    toast('Timetable slot added', 'ok');
    show('Timetable');
  } catch (e) { toast(e.message, 'bad'); }
}

async function deleteTimetableSlot(id) {
  if (!confirm('Delete this timetable slot?')) return;
  try {
    await api('/api/timetable?id=' + encodeURIComponent(id), { method: 'DELETE' });
    toast('Slot removed', 'ok');
    show('Timetable');
  } catch (e) { toast(e.message, 'bad'); }
}

// =========================================================
// 3. HACKATHON ATTENDANCE AUTOMATION
// =========================================================
async function hackathonPage(c) {
  const [reqs, courses] = await Promise.all([api('/api/hackathons'), api('/api/data?table=courses')]);
  const isReviewer = ROLE === 'FACULTY' || ROLE === 'ADMIN';
  c.innerHTML = `
    <div class="hero">
      <h2>Hackathon Attendance Credits</h2>
      <p>Verified hackathon participation automatically awards institutional attendance credits (up to 5 per course) upon Faculty/Admin approval.</p>
    </div>
    ${ROLE === 'STUDENT' ? `<div class="card" style="margin-bottom:16px"><h3>Submit Hackathon Participation</h3><div class="form" style="padding:0;border:0">
      <input id="hkTitle" placeholder="Hackathon title">
      <input id="hkOrg" placeholder="Organizer / institution">
      <input id="hkDate" type="date" value="${new Date().toISOString().slice(0, 10)}">
      <select id="hkCourse">${courses.map(x => `<option value="${escapeHtml(x.code)}">${escapeHtml(x.code)} · ${escapeHtml(x.name)}</option>`).join('')}</select>
      <input id="hkCredits" type="number" min="1" max="5" value="2" placeholder="Credits (1-5)">
      <input id="hkProof" class="full" placeholder="Certificate ID, verification URL, or proof summary">
      <button onclick="submitHackathonCredit()">Submit for Verification</button>
    </div></div>` : ''}
    <div class="grid">${reqs.map(r => `
      <div class="card">
        <span class="badge ${r.status === 'APPROVED' ? 'ok' : r.status === 'REJECTED' ? 'bad' : 'warn'}">${escapeHtml(r.status)}</span>
        <h3 style="margin:10px 0 6px">${escapeHtml(r.event_title)}</h3>
        <p class="muted">${escapeHtml(r.student_name)} (${escapeHtml(r.register_number || r.username)}) · ${escapeHtml(r.course)}</p>
        <p><b>Organizer:</b> ${escapeHtml(r.organizer)} · <b>Date:</b> ${escapeHtml(r.event_date)}</p>
        <p><b>Requested Credits:</b> ${escapeHtml(r.credits_requested)} ${r.credits_applied === 'true' ? `· <b>Credited:</b> ${escapeHtml(r.applied_credits || r.credits_requested)} session(s)` : ''}</p>
        <p class="muted">Proof: ${escapeHtml(r.proof_note)}</p>
        ${r.review_note ? `<p class="muted">Review note: ${escapeHtml(r.review_note)} (${escapeHtml(r.reviewed_by || '')})</p>` : ''}
        ${isReviewer && r.status === 'PENDING' ? `<div class="toolbar" style="margin-top:10px">
          <button onclick="reviewHackathonCredit('${escapeHtml(r.id)}','APPROVED')">Approve &amp; Credit Attendance</button>
          <button class="danger" onclick="reviewHackathonCredit('${escapeHtml(r.id)}','REJECTED')">Reject</button>
        </div>` : ''}
      </div>`).join('') || '<div class="empty">No hackathon credit requests found.</div>'}</div>
  `;
}

async function submitHackathonCredit() {
  try {
    await api('/api/hackathons', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        event_title: $('hkTitle').value, organizer: $('hkOrg').value, event_date: $('hkDate').value,
        course: $('hkCourse').value, credits_requested: $('hkCredits').value, proof_note: $('hkProof').value
      })
    });
    toast('Hackathon request submitted for verification', 'ok');
    show('Hackathon Credits');
  } catch (e) { toast(e.message, 'bad'); }
}

async function reviewHackathonCredit(id, decision) {
  try {
    const res = await api('/api/hackathons/review', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ id, decision, review_note: decision === 'APPROVED' ? 'Verified against participation proof' : 'Insufficient proof' })
    });
    toast(res.message || ('Request ' + decision), 'ok');
    show('Hackathon Credits');
  } catch (e) { toast(e.message, 'bad'); }
}

// =========================================================
// 4. EXAMINATIONS, SEATING & RESULTS
// =========================================================
async function examsPage(c) {
  const [exams, seating, results, courses, depts] = await Promise.all([
    api('/api/exams'),
    api('/api/exams/seating'),
    api('/api/exams/results'),
    api('/api/data?table=courses'),
    api('/api/departments')
  ]);
  const isController = ROLE === 'EXAM_CONTROLLER' || ROLE === 'ADMIN';
  const canEnterMarks = isController || ROLE === 'FACULTY';
  let students = [];
  if (canEnterMarks) {
    try { students = await api('/api/data?table=students'); } catch (_) {}
  }

  c.innerHTML = `
    <div class="hero">
      <h2>Examinations, Seating &amp; Results</h2>
      <p>${ROLE === 'STUDENT' ? 'View exam timetable, hall seating, and published semester results.' : 'Manage exam schedules, generate student seating arrangements, record marks, and publish results.'}</p>
    </div>
    ${isController ? `<div class="grid" style="margin-bottom:16px">
      <div class="card"><h3>Schedule Examination</h3><div class="form" style="padding:0;border:0">
        <input id="exName" value="End-Semester Examination" placeholder="Exam name">
        <select id="exCourse">${courses.map(x => `<option value="${escapeHtml(x.code)}">${escapeHtml(x.code)} · ${escapeHtml(x.name)}</option>`).join('')}</select>
        <select id="exDept">${depts.map(d => `<option value="${escapeHtml(d.code)}">${escapeHtml(d.code)}</option>`).join('')}</select>
        <input id="exSem" type="number" min="1" max="8" value="3" placeholder="Semester">
        <input id="exDate" type="date" value="${new Date().toISOString().slice(0, 10)}">
        <input id="exStart" type="time" value="09:30">
        <input id="exEnd" type="time" value="12:30">
        <input id="exRoom" placeholder="Exam room (e.g. Seminar Hall)">
        <button onclick="createExamSchedule()">Create Exam</button>
      </div></div>
      <div class="card"><h3>Enter / Update Student Marks</h3><div class="form" style="padding:0;border:0">
        <select id="mrkExam">${exams.map(ex => `<option value="${escapeHtml(ex.id)}">${escapeHtml(ex.course_code)} · ${escapeHtml(ex.exam_name)}</option>`).join('')}</select>
        <select id="mrkStudent">${students.map(s => `<option value="${escapeHtml(s.register_number || s.name)}">${escapeHtml(s.name)} (${escapeHtml(s.register_number || s.course)})</option>`).join('')}</select>
        <input id="mrkInternal" type="number" min="0" max="50" value="25" placeholder="Internal marks">
        <input id="mrkExternal" type="number" min="0" max="100" value="55" placeholder="External marks">
        <button onclick="saveExamMarks()">Calculate Grade &amp; Save</button>
      </div></div>
    </div>` : (!isController && canEnterMarks ? `<div class="card" style="margin-bottom:16px"><h3>Enter Marks for Your Courses</h3><div class="form" style="padding:0;border:0">
      <select id="mrkExam">${exams.map(ex => `<option value="${escapeHtml(ex.id)}">${escapeHtml(ex.course_code)} · ${escapeHtml(ex.exam_name)}</option>`).join('')}</select>
      <select id="mrkStudent">${students.map(s => `<option value="${escapeHtml(s.register_number || s.name)}">${escapeHtml(s.name)} (${escapeHtml(s.register_number || s.course)})</option>`).join('')}</select>
      <input id="mrkInternal" type="number" min="0" max="50" value="25" placeholder="Internal marks">
      <input id="mrkExternal" type="number" min="0" max="100" value="55" placeholder="External marks">
      <button onclick="saveExamMarks()">Save Marks</button>
    </div></div>` : '')}
    <h3>Exam Schedule</h3>
    <div class="grid" style="margin-bottom:18px">${exams.map(ex => `
      <div class="card">
        <span class="badge ${ex.results_published === 'true' ? 'ok' : 'warn'}">${ex.results_published === 'true' ? 'RESULTS PUBLISHED' : escapeHtml(ex.status)}</span>
        <h3 style="margin:10px 0 4px">${escapeHtml(ex.course_code)} · ${escapeHtml(ex.course_name)}</h3>
        <p class="muted">${escapeHtml(ex.exam_name)} · ${escapeHtml(ex.department)} Sem ${escapeHtml(ex.semester)}</p>
        <p><b>Date:</b> ${escapeHtml(ex.exam_date)} (${escapeHtml(ex.start_time)}–${escapeHtml(ex.end_time)})</p>
        <p><b>Room:</b> ${escapeHtml(ex.room)} · Max ${escapeHtml(ex.max_marks)} (Pass ${escapeHtml(ex.pass_marks)})</p>
        ${isController ? `<div class="toolbar" style="margin-top:10px">
          <button class="secondary" onclick="generateSeating('${escapeHtml(ex.id)}')">Generate Seating</button>
          <button onclick="togglePublishExam('${escapeHtml(ex.id)}','${ex.results_published === 'true' ? 'false' : 'true'}')">${ex.results_published === 'true' ? 'Unpublish Results' : 'Publish Results'}</button>
        </div>` : ''}
      </div>`).join('') || '<div class="empty">No examinations scheduled.</div>'}</div>
    <h3>Seating Arrangements</h3>
    ${seating.length ? `<div class="table" style="margin-bottom:18px"><table><thead><tr><th>Seat</th><th>Register No</th><th>Student</th><th>Course</th><th>Date</th><th>Room</th></tr></thead><tbody>${seating.map(s => `<tr><td><b>${escapeHtml(s.seat_number)}</b></td><td>${escapeHtml(s.register_number)}</td><td>${escapeHtml(s.student_name)}</td><td>${escapeHtml(s.course_code)}</td><td>${escapeHtml(s.exam_date)}</td><td>${escapeHtml(s.room)}</td></tr>`).join('')}</tbody></table></div>` : '<div class="empty">No seating arrangements assigned yet.</div>'}
    <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;margin:12px 0">
      <h3 style="margin:0">${ROLE === 'STUDENT' ? 'My Published Results' : 'Marks &amp; Grade Sheet'}</h3>
      ${results.length ? `<button class="secondary" onclick="downloadResultsReport()">Download Results Report</button>` : ''}
    </div>
    ${results.length ? `<div class="table"><table><thead><tr><th>Reg No</th><th>Student</th><th>Course</th><th>Internal</th><th>External</th><th>Total</th><th>Grade</th><th>Status</th></tr></thead><tbody>${results.map(r => `<tr><td>${escapeHtml(r.register_number)}</td><td>${escapeHtml(r.student_name)}</td><td>${escapeHtml(r.course_code)}</td><td>${escapeHtml(r.internal_marks)}</td><td>${escapeHtml(r.external_marks)}</td><td>${escapeHtml(r.total_marks)}/${escapeHtml(r.max_marks)} (${escapeHtml(r.percentage)}%)</td><td><b>${escapeHtml(r.grade)}</b> (${escapeHtml(r.grade_points)})</td><td><span class="badge ${r.result_status === 'PASS' ? 'ok' : 'bad'}">${escapeHtml(r.result_status)}</span></td></tr>`).join('')}</tbody></table></div>` : '<div class="empty">No published results available yet.</div>'}
  `;
}

async function createExamSchedule() {
  try {
    await api('/api/exams', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        exam_name: $('exName').value, course_code: $('exCourse').value, department: $('exDept').value,
        semester: $('exSem').value, exam_date: $('exDate').value, start_time: $('exStart').value,
        end_time: $('exEnd').value, room: $('exRoom').value
      })
    });
    toast('Examination scheduled', 'ok');
    show('Examinations');
  } catch (e) { toast(e.message, 'bad'); }
}

async function generateSeating(examId) {
  try {
    const res = await api('/api/exams/seating', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ exam_id: examId })
    });
    toast(`Generated ${res.seats_generated} student seat(s) from database`, 'ok');
    show('Examinations');
  } catch (e) { toast(e.message, 'bad'); }
}

async function togglePublishExam(id, pub) {
  try {
    await api('/api/exams', {
      method: 'PUT', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ id, results_published: pub })
    });
    toast(pub === 'true' ? 'Exam results published to students' : 'Exam results unpublished', 'ok');
    show('Examinations');
  } catch (e) { toast(e.message, 'bad'); }
}

async function saveExamMarks() {
  try {
    const res = await api('/api/exams/results', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        exam_id: $('mrkExam').value,
        register_number: $('mrkStudent').value,
        internal_marks: $('mrkInternal').value,
        external_marks: $('mrkExternal').value
      })
    });
    toast(`Marks saved: ${res.total_marks}/${res.max_marks} · Grade ${res.grade} (${res.result_status})`, 'ok');
    show('Examinations');
  } catch (e) { toast(e.message, 'bad'); }
}

async function downloadResultsReport() {
  const rows = await api('/api/exams/results');
  const lines = ['Register No,Student,Course,Internal,External,Total,Max,Percentage,Grade,Status'];
  for (const r of rows) {
    lines.push([r.register_number, r.student_name, r.course_code, r.internal_marks, r.external_marks, r.total_marks, r.max_marks, r.percentage, r.grade, r.result_status].map(v => `"${String(v || '').replace(/"/g, '""')}"`).join(','));
  }
  const blob = new Blob([lines.join('\n')], { type: 'text/csv;charset=utf-8' });
  const a = document.createElement('a'); a.href = URL.createObjectURL(blob); a.download = 'exam-results-report.csv'; a.click();
}

// =========================================================
// 5. QUIZZES & LEADERBOARD
// =========================================================
async function quizzesPage(c) {
  if (ACTIVE_QUIZ_TIMER) { clearInterval(ACTIVE_QUIZ_TIMER); ACTIVE_QUIZ_TIMER = null; }
  const [quizzes, history, leaderboard, courses] = await Promise.all([
    api('/api/quizzes'),
    api('/api/quizzes/history'),
    api('/api/quizzes/leaderboard'),
    api('/api/data?table=courses')
  ]);
  const canCreate = ROLE === 'FACULTY' || ROLE === 'ADMIN';

  c.innerHTML = `
    <div class="hero"><h2>Quizzes &amp; Assessments</h2><p>Database-stored question banks, timed assessments, automated evaluation, and live leaderboards.</p></div>
    ${canCreate ? `<div class="grid" style="margin-bottom:16px">
      <div class="card"><h3>Create Quiz</h3><div class="form" style="padding:0;border:0">
        <input id="qzTitle" placeholder="Quiz title">
        <select id="qzCourse">${courses.map(x => `<option value="${escapeHtml(x.code)}">${escapeHtml(x.code)} · ${escapeHtml(x.name)}</option>`).join('')}</select>
        <input id="qzDur" type="number" min="5" max="120" value="15" placeholder="Duration (min)">
        <input id="qzDesc" class="full" placeholder="Description">
        <button onclick="createQuiz()">Create Quiz</button>
      </div></div>
      <div class="card"><h3>Add Question to Quiz</h3><div class="form" style="padding:0;border:0">
        <select id="qqQuiz" class="full">${quizzes.map(q => `<option value="${escapeHtml(q.id)}">${escapeHtml(q.course_code)} · ${escapeHtml(q.title)}</option>`).join('')}</select>
        <input id="qqText" class="full" placeholder="Question text">
        <input id="qqA" placeholder="Option A"><input id="qqB" placeholder="Option B">
        <input id="qqC" placeholder="Option C"><input id="qqD" placeholder="Option D">
        <select id="qqCorrect"><option value="A">Correct: A</option><option value="B">Correct: B</option><option value="C">Correct: C</option><option value="D">Correct: D</option></select>
        <input id="qqMarks" type="number" min="1" max="10" value="2" placeholder="Marks">
        <button onclick="addQuizQuestion()">Add Question</button>
      </div></div>
    </div>` : ''}
    <div id="quizRunnerHost"></div>
    <h3>Available Quizzes</h3>
    <div class="grid" style="margin-bottom:18px">${quizzes.map(q => `
      <div class="card">
        <span class="badge">${escapeHtml(q.course_code)}</span>
        <h3 style="margin:10px 0 4px">${escapeHtml(q.title)}</h3>
        <p class="muted">${escapeHtml(q.description)}</p>
        <p><b>${escapeHtml(q.question_count)}</b> questions · <b>${escapeHtml(q.duration_minutes)}</b> min · ${ROLE === 'STUDENT' ? `Your attempts: ${escapeHtml(q.my_attempts)}` : `By ${escapeHtml(q.created_by)}`}</p>
        ${ROLE === 'STUDENT' ? `<button ${Number(q.question_count) > 0 ? '' : 'disabled'} onclick="startQuizAttempt('${escapeHtml(q.id)}','${escapeHtml(q.title)}',${Number(q.duration_minutes || 15)})">Start Quiz</button>` : ''}
      </div>`).join('') || '<div class="empty">No quizzes available.</div>'}</div>
    <div class="grid">
      <div class="card">
        <h3>${ROLE === 'STUDENT' ? 'My Quiz History' : 'Recent Student Attempts'}</h3>
        ${history.length ? `<div class="table"><table><thead><tr><th>Quiz</th><th>Student</th><th>Score</th><th>%</th></tr></thead><tbody>${history.slice(0, 12).map(a => `<tr><td>${escapeHtml(a.quiz_title)}</td><td>${escapeHtml(a.student_name)}</td><td>${escapeHtml(a.score)}/${escapeHtml(a.total_marks)}</td><td><b>${escapeHtml(a.percentage)}%</b></td></tr>`).join('')}</tbody></table></div>` : '<p class="muted">No quiz attempts yet.</p>'}
      </div>
      <div class="card">
        <h3>Live Quiz Leaderboard</h3>
        ${leaderboard.length ? `<div class="table"><table><thead><tr><th>#</th><th>Student</th><th>Quiz</th><th>Score</th></tr></thead><tbody>${leaderboard.slice(0, 12).map(l => `<tr><td><b>#${escapeHtml(l.rank)}</b></td><td>${escapeHtml(l.student_name)}</td><td>${escapeHtml(l.course_code)}</td><td>${escapeHtml(l.percentage)}% (${escapeHtml(l.score)}/${escapeHtml(l.total_marks)})</td></tr>`).join('')}</tbody></table></div>` : '<p class="muted">No leaderboard entries yet.</p>'}
      </div>
    </div>
  `;
}

async function createQuiz() {
  try {
    await api('/api/quizzes', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ title: $('qzTitle').value, course_code: $('qzCourse').value, duration_minutes: $('qzDur').value, description: $('qzDesc').value })
    });
    toast('Quiz created. Add questions next.', 'ok');
    show('Quizzes');
  } catch (e) { toast(e.message, 'bad'); }
}

async function addQuizQuestion() {
  try {
    await api('/api/quizzes/questions', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        quiz_id: $('qqQuiz').value, question: $('qqText').value,
        option_a: $('qqA').value, option_b: $('qqB').value, option_c: $('qqC').value, option_d: $('qqD').value,
        correct_option: $('qqCorrect').value, marks: $('qqMarks').value
      })
    });
    toast('Question added to database', 'ok');
    show('Quizzes');
  } catch (e) { toast(e.message, 'bad'); }
}

async function startQuizAttempt(quizId, title, minutes) {
  try {
    const questions = await api('/api/quizzes/questions?quiz_id=' + encodeURIComponent(quizId));
    if (!questions.length) { toast('This quiz has no questions yet.', 'bad'); return; }
    let secs = Math.max(60, minutes * 60);
    const host = $('quizRunnerHost');
    host.innerHTML = `
      <div class="card" style="margin-bottom:18px;border:2px solid var(--blue-bright)">
        <div style="display:flex;justify-content:space-between;align-items:center">
          <h3 style="margin:0">${escapeHtml(title)}</h3>
          <span id="qzTimer" class="badge warn">${minutes}:00</span>
        </div>
        <div id="qzQuestionsForm" style="margin-top:14px">
          ${questions.map((q, idx) => `<div style="margin-bottom:14px;padding-bottom:12px;border-bottom:1px solid var(--line)">
            <p><b>Q${idx + 1}.</b> ${escapeHtml(q.question)} <span class="muted">(${escapeHtml(q.marks)} marks)</span></p>
            ${['A', 'B', 'C', 'D'].filter(k => q['option_' + k.toLowerCase()]).map(k => `
              <label class="quiz-option"><input type="radio" name="qq_${escapeHtml(q.id)}" value="${k}"> <span><b>${k}.</b> ${escapeHtml(q['option_' + k.toLowerCase()])}</span></label>
            `).join('')}
          </div>`).join('')}
        </div>
        <div class="toolbar">
          <button onclick="submitQuizAttempt('${escapeHtml(quizId)}')">Submit &amp; Grade Quiz</button>
          <button class="secondary" onclick="show('Quizzes')">Cancel</button>
        </div>
      </div>
    `;
    ACTIVE_QUIZ_TIMER = setInterval(() => {
      secs--;
      const t = $('qzTimer');
      if (t) t.textContent = `${Math.floor(secs / 60)}:${String(secs % 60).padStart(2, '0')}`;
      if (secs <= 0) submitQuizAttempt(quizId);
    }, 1000);
    host.scrollIntoView({ behavior: 'smooth' });
  } catch (e) { toast(e.message, 'bad'); }
}

async function submitQuizAttempt(quizId) {
  if (ACTIVE_QUIZ_TIMER) { clearInterval(ACTIVE_QUIZ_TIMER); ACTIVE_QUIZ_TIMER = null; }
  const answers = {};
  document.querySelectorAll('#qzQuestionsForm input[type="radio"]:checked').forEach(r => {
    answers[r.name.replace('qq_', '')] = r.value;
  });
  try {
    const res = await api('/api/quizzes/attempt', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ quiz_id: quizId, answers })
    });
    toast(`Quiz graded! Score: ${res.score}/${res.total_marks} (${res.percentage}%)`, 'ok');
    show('Quizzes');
  } catch (e) { toast(e.message, 'bad'); }
}

// =========================================================
// 6. HEALTH DESK
// =========================================================
async function healthDeskPage(c) {
  const isStaff = ROLE === 'HEALTH_DESK';
  const isAdmin = ROLE === 'ADMIN';
  const [slots, appts, records] = await Promise.all([
    api('/api/health-desk/slots'),
    api('/api/health-desk/appointments'),
    isAdmin ? Promise.resolve([]) : api('/api/health-desk/records').catch(() => [])
  ]);
  c.innerHTML = `
    <div class="hero">
      <h2>Campus Health Desk</h2>
      <p>Medical consultation slots, appointment booking, and role-restricted health records.</p>
    </div>
    ${(isStaff || isAdmin) ? `<div class="card" style="margin-bottom:16px"><h3>Add Medical Consultation Slot</h3><div class="form" style="padding:0;border:0">
      <input id="hdDoc" value="Dr. Meenakshi S" placeholder="Doctor name">
      <input id="hdSpec" value="General Medicine" placeholder="Specialization">
      <input id="hdDate" type="date" value="${new Date().toISOString().slice(0, 10)}">
      <input id="hdStart" type="time" value="14:00">
      <input id="hdEnd" type="time" value="15:00">
      <input id="hdRoom" value="Block B · Room G04" placeholder="Clinic room">
      <input id="hdCap" type="number" min="1" max="20" value="4" placeholder="Capacity">
      <button onclick="createHealthSlot()">Publish Slot</button>
    </div></div>` : ''}
    ${['STUDENT', 'HOSTEL_STUDENT', 'FACULTY'].includes(ROLE) ? `<div class="card" style="margin-bottom:16px"><h3>Book Health Appointment</h3><div class="form" style="padding:0;border:0">
      <select id="haSlot">${slots.filter(s => s.status === 'AVAILABLE' && Number(s.available_count) > 0).map(s => `<option value="${escapeHtml(s.id)}">${escapeHtml(s.date)} ${escapeHtml(s.start_time)}–${escapeHtml(s.end_time)} · ${escapeHtml(s.doctor_name)} (${escapeHtml(s.available_count)} left)</option>`).join('') || '<option value="">No open slots</option>'}</select>
      <select id="haUrgency"><option value="ROUTINE">Routine Checkup</option><option value="URGENT">Urgent Care</option></select>
      <input id="haReason" class="full" placeholder="Symptoms or reason for consultation">
      <button onclick="bookHealthAppointment()">Book Appointment</button>
    </div></div>` : ''}
    <h3>Available Medical Slots</h3>
    <div class="grid" style="margin-bottom:16px">${slots.map(s => `
      <div class="card">
        <span class="badge ${s.status === 'AVAILABLE' ? 'ok' : 'warn'}">${escapeHtml(s.status)}</span>
        <h3 style="margin:8px 0 4px">${escapeHtml(s.doctor_name)}</h3>
        <p class="muted">${escapeHtml(s.specialization)} · ${escapeHtml(s.room)}</p>
        <p>${escapeHtml(s.date)} · ${escapeHtml(s.start_time)}–${escapeHtml(s.end_time)}</p>
        <p><b>${escapeHtml(s.available_count)}</b> of ${escapeHtml(s.capacity)} slots open</p>
      </div>`).join('') || '<div class="empty">No medical slots published.</div>'}</div>
    <h3>Appointments</h3>
    <div class="grid" style="margin-bottom:16px">${appts.map(a => `
      <div class="card">
        <span class="badge ${a.status === 'COMPLETED' ? 'ok' : a.status === 'CANCELLED' ? 'bad' : 'warn'}">${escapeHtml(a.status)}</span>
        <h3 style="margin:8px 0 4px">${escapeHtml(a.patient_name)} (${escapeHtml(a.urgency)})</h3>
        <p class="muted">${escapeHtml(a.doctor_name)} · ${escapeHtml(a.date)} ${escapeHtml(a.start_time)}</p>
        <p>${escapeHtml(a.reason)}</p>
        ${a.status === 'BOOKED' ? `<div class="toolbar">
          ${isStaff ? `<button onclick="openHealthRecordModal('${escapeHtml(a.id)}','${escapeHtml(a.username)}','${escapeHtml(a.patient_name)}')">Record Consultation</button>` : ''}
          <button class="danger" onclick="updateAppointmentStatus('${escapeHtml(a.id)}','CANCELLED')">Cancel</button>
        </div>` : ''}
      </div>`).join('') || '<div class="empty">No appointments found.</div>'}</div>
    ${isAdmin ? '<div class="notice"><b>Privacy Notice:</b> Clinical medical records are strictly restricted to Health Desk staff and the individual patient.</div>' : `
      <h3>${isStaff ? 'Clinical Medical Records' : 'My Medical Summaries'}</h3>
      ${records.length ? `<div class="table"><table><thead><tr><th>Patient</th><th>Date</th><th>Vitals</th><th>Diagnosis</th><th>Prescription</th>${isStaff ? '<th>Confidential Notes</th>' : ''}</tr></thead><tbody>${records.map(r => `<tr><td>${escapeHtml(r.patient_name)}</td><td>${escapeHtml(r.recorded_at)}</td><td>${escapeHtml(r.vitals)}</td><td>${escapeHtml(r.diagnosis)}</td><td>${escapeHtml(r.prescription)}</td>${isStaff ? `<td>${escapeHtml(r.confidential_notes)}</td>` : ''}</tr>`).join('')}</tbody></table></div>` : '<div class="empty">No medical records recorded.</div>'}
    `}
  `;
}

async function createHealthSlot() {
  try {
    await api('/api/health-desk/slots', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        doctor_name: $('hdDoc').value, specialization: $('hdSpec').value, date: $('hdDate').value,
        start_time: $('hdStart').value, end_time: $('hdEnd').value, room: $('hdRoom').value, capacity: $('hdCap').value
      })
    });
    toast('Health slot published', 'ok');
    show('Health Desk');
  } catch (e) { toast(e.message, 'bad'); }
}

async function bookHealthAppointment() {
  try {
    await api('/api/health-desk/appointments', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ slot_id: $('haSlot').value, urgency: $('haUrgency').value, reason: $('haReason').value })
    });
    toast('Appointment booked', 'ok');
    show('Health Desk');
  } catch (e) { toast(e.message, 'bad'); }
}

async function updateAppointmentStatus(id, status) {
  try {
    await api('/api/health-desk/appointments', {
      method: 'PUT', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ id, status })
    });
    toast('Appointment updated to ' + status, 'ok');
    show('Health Desk');
  } catch (e) { toast(e.message, 'bad'); }
}

function openHealthRecordModal(apptId, username, patientName) {
  openModal(`
    <h3>Record Consultation · ${escapeHtml(patientName)}</h3>
    <div class="form">
      <input id="hrBlood" placeholder="Blood group (e.g. O+)">
      <input id="hrAllergies" placeholder="Allergies (e.g. None)">
      <input id="hrVitals" class="full" placeholder="Vitals (BP, Temp, Pulse)">
      <input id="hrDiag" class="full" placeholder="Diagnosis">
      <textarea id="hrRx" class="full" rows="2" placeholder="Prescription"></textarea>
      <textarea id="hrConf" class="full" rows="2" placeholder="Confidential Health Desk notes (hidden from others)"></textarea>
      <button class="full" onclick="saveHealthRecord('${escapeHtml(apptId)}','${escapeHtml(username)}')">Save Medical Record</button>
      <button type="button" class="secondary full" onclick="closeModal()">Cancel</button>
    </div>
  `);
}

async function saveHealthRecord(apptId, username) {
  try {
    await api('/api/health-desk/records', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        appointment_id: apptId, username, blood_group: $('hrBlood').value, allergies: $('hrAllergies').value,
        vitals: $('hrVitals').value, diagnosis: $('hrDiag').value, prescription: $('hrRx').value, confidential_notes: $('hrConf').value
      })
    });
    toast('Medical record saved & appointment completed', 'ok');
    closeModal();
    show('Health Desk');
  } catch (e) { toast(e.message, 'bad'); }
}

// =========================================================
// 7. CONFIGURABLE INTERACTIVE CAMPUS MAP
// =========================================================
async function campusMapPage(c) {
  const [locs, paths] = await Promise.all([api('/api/navigation/locations'), api('/api/navigation/paths')]);
  const minX = Math.min(...locs.map(l => Number(l.x || 0)), -40) - 25;
  const maxX = Math.max(...locs.map(l => Number(l.x || 0)), 195) + 40;
  const minY = Math.min(...locs.map(l => Number(l.y || 0)), -60) - 25;
  const maxY = Math.max(...locs.map(l => Number(l.y || 0)), 135) + 25;
  const locMap = Object.fromEntries(locs.map(l => [l.code || l.id, l]));
  const categories = [...new Set(locs.map(l => l.type).filter(Boolean))].sort();
  const floors = [...new Set(locs.map(l => l.floor).filter(Boolean))].sort();

  const linesSvg = paths.map(p => {
    const a = locMap[p.from_code], b = locMap[p.to_code];
    if (!a || !b) return '';
    return `<line x1="${a.x}" y1="${maxY - Number(a.y) + minY}" x2="${b.x}" y2="${maxY - Number(b.y) + minY}" stroke="${p.accessible === 'false' ? '#F59E0B' : '#93C5FD'}" stroke-width="1.6" stroke-dasharray="${p.accessible === 'false' ? '3 2' : ''}" />`;
  }).join('');

  const nodesSvg = locs.map(l => {
    const cx = Number(l.x || 0), cy = maxY - Number(l.y || 0) + minY;
    const fill = l.type === 'MEDICAL' ? '#EF4444' : l.type === 'HOSTEL' ? '#10B981' : l.type === 'BUS_STOP' ? '#F59E0B' : '#2563EB';
    return `<g class="map-node" onclick="selectMapNode('${escapeHtml(l.code || l.id)}')">
      <circle cx="${cx}" cy="${cy}" r="5.5" fill="${fill}" stroke="#fff" stroke-width="1.5"/>
      <text x="${cx + 7}" y="${cy + 3}">${escapeHtml(l.name)}</text>
    </g>`;
  }).join('');

  c.innerHTML = `
    <div class="hero"><h2>Interactive Smart Campus Map</h2><p>Configurable campus buildings, facilities, QR checkpoints, and accessible walking routes.</p></div>
    <div class="grid" style="margin-bottom:16px">
      <div class="card"><h3>Find Route</h3><div class="form" style="padding:0;border:0">
        <select id="mapFrom">${locs.map(l => `<option value="${escapeHtml(l.code)}">${escapeHtml(l.name)} (${escapeHtml(l.building)})</option>`).join('')}</select>
        <select id="mapTo">${locs.map((l, i) => `<option value="${escapeHtml(l.code)}" ${i === 1 ? 'selected' : ''}>${escapeHtml(l.name)} (${escapeHtml(l.building)})</option>`).join('')}</select>
        <label class="inline-check"><input id="mapAccessible" type="checkbox"> Accessible / Lift-only route</label>
        <button onclick="findCampusRoute()">Get Directions</button>
      </div>
      <div class="toolbar" style="margin-top:10px">
        <button class="secondary" onclick="quickMapTo('health')">🏥 Medical Room</button>
        <button class="secondary" onclick="quickMapTo('assembly-point')">🚨 Assembly Point</button>
        <button class="secondary" onclick="quickMapTo('gate')">🛡️ Main Gate</button>
        <button class="secondary" onclick="quickMapTo('library')">📚 Library</button>
      </div>
      <div id="mapRouteOut" class="muted">Select start and destination or click any marker on the map.</div></div>
      <div class="campus-map-wrap">
        <svg class="campus-map-svg" viewBox="${minX} ${minY} ${maxX - minX} ${maxY - minY}">${linesSvg}${nodesSvg}</svg>
        <div id="mapNodeInfo" class="muted" style="margin-top:10px">Click a marker to inspect building, floor, and QR code.</div>
      </div>
    </div>
    ${ROLE === 'ADMIN' ? `<div class="grid" style="margin-bottom:16px">
      <div class="card"><h3>Admin · Add / Edit Campus Location</h3><div class="form" style="padding:0;border:0">
        <input id="mlId" type="hidden">
        <input id="mlCode" placeholder="Code (e.g. sports-arena)">
        <input id="mlName" placeholder="Building / Facility name">
        <select id="mlType"><option>ACADEMIC_BLOCK</option><option>DEPARTMENT</option><option>COMPUTER_LAB</option><option>SCIENCE_LAB</option><option>CLASSROOM</option><option>LIBRARY</option><option>AUDITORIUM</option><option>SEMINAR_HALL</option><option>EXAM_DEPT</option><option>PRINCIPAL_OFFICE</option><option>FACULTY_ROOMS</option><option>ADMIN_OFFICE</option><option>CANTEEN</option><option>SPORTS</option><option>PARKING</option><option>HOSTEL</option><option>MEDICAL</option><option>WASHROOM</option><option>ENTRANCE</option><option>EXIT</option><option>EMERGENCY_ASSEMBLY</option><option>BUS_STOP</option></select>
        <input id="mlBldg" placeholder="Building / Zone">
        <input id="mlFloor" placeholder="Floor (e.g. Ground, 1, 2)">
        <input id="mlX" type="number" value="80" placeholder="Diagram X">
        <input id="mlY" type="number" value="60" placeholder="Diagram Y">
        <input id="mlLat" placeholder="Surveyed Latitude (optional)">
        <input id="mlLng" placeholder="Surveyed Longitude (optional)">
        <select id="mlAcc"><option value="true">Accessible: Yes</option><option value="false">Accessible: No</option></select>
        <input id="mlDesc" class="full" placeholder="Facility description">
        <button onclick="saveMapLocation()">Save Location</button>
      </div></div>
      <div class="card"><h3>Admin · Connect Map Path</h3><div class="form" style="padding:0;border:0">
        <select id="mpFrom">${locs.map(l => `<option value="${escapeHtml(l.code)}">${escapeHtml(l.name)}</option>`).join('')}</select>
        <select id="mpTo">${locs.map((l, i) => `<option value="${escapeHtml(l.code)}" ${i === 1 ? 'selected' : ''}>${escapeHtml(l.name)}</option>`).join('')}</select>
        <input id="mpMetres" type="number" min="1" value="40" placeholder="Walking distance (m)">
        <select id="mpMode"><option>WALK</option><option>CORRIDOR</option><option>LIFT</option><option>STAIRS</option></select>
        <select id="mpAcc"><option value="true">Accessible Path</option><option value="false">Stairs / Non-accessible</option></select>
        <button onclick="saveMapPath()">Add Route Edge</button>
      </div></div>
    </div>` : ''}
    <div class="toolbar" style="margin-bottom:10px">
      <input id="mapSearch" placeholder="Search campus location, room, building..." oninput="filterCampusLocations()">
      <select id="mapCat" onchange="filterCampusLocations()"><option value="">All Categories</option>${categories.map(t => `<option value="${escapeHtml(t)}">${escapeHtml(t)}</option>`).join('')}</select>
      <select id="mapFloor" onchange="filterCampusLocations()"><option value="">All Floors</option>${floors.map(f => `<option value="${escapeHtml(f)}">Floor ${escapeHtml(f)}</option>`).join('')}</select>
    </div>
    <h3>Campus Directory (${locs.length} Locations)</h3>
    <div class="table"><table><thead><tr><th>Name</th><th>Category</th><th>Building</th><th>Floor</th><th>QR</th><th>Description</th>${ROLE === 'ADMIN' ? '<th>Action</th>' : ''}</tr></thead><tbody id="mapLocRows">${locs.map(l => `<tr data-cat="${escapeHtml(l.type)}" data-floor="${escapeHtml(l.floor)}"><td><b>${escapeHtml(l.name)}</b></td><td><span class="badge">${escapeHtml(l.type)}</span></td><td>${escapeHtml(l.building)}</td><td>${escapeHtml(l.floor)}</td><td><code>${escapeHtml(l.qr)}</code></td><td>${escapeHtml(l.description || '')}${l.latitude ? `<br><small class="muted">GPS: ${escapeHtml(l.latitude)}, ${escapeHtml(l.longitude || '')}</small>` : ''}</td>${ROLE === 'ADMIN' ? `<td><div class="toolbar"><button class="secondary" onclick="editMapLocation('${escapeHtml(l.code || l.id)}')">Edit</button><button class="danger" onclick="deleteMapLocation('${escapeHtml(l.id || l.code)}')">Delete</button></div></td>` : ''}</tr>`).join('')}</tbody></table></div>
  `;
  window.__CAMPUS_LOCS = locMap;
}

function filterCampusLocations() {
  const q = ($('mapSearch')?.value || '').toLowerCase();
  const cat = $('mapCat')?.value || '';
  const fl = $('mapFloor')?.value || '';
  document.querySelectorAll('#mapLocRows tr').forEach(tr => {
    const matchQ = !q || tr.innerText.toLowerCase().includes(q);
    const matchCat = !cat || tr.dataset.cat === cat;
    const matchFl = !fl || tr.dataset.floor === fl;
    tr.style.display = (matchQ && matchCat && matchFl) ? '' : 'none';
  });
}

function editMapLocation(code) {
  const n = (window.__CAMPUS_LOCS || {})[code];
  if (!n) return;
  if ($('mlId')) $('mlId').value = n.record_id || n.id || '';
  if ($('mlCode')) $('mlCode').value = n.code || code;
  if ($('mlName')) $('mlName').value = n.name || '';
  if ($('mlType')) $('mlType').value = n.type || 'ACADEMIC_BLOCK';
  if ($('mlBldg')) $('mlBldg').value = n.building || '';
  if ($('mlFloor')) $('mlFloor').value = n.floor || '';
  if ($('mlX')) $('mlX').value = n.x || '50';
  if ($('mlY')) $('mlY').value = n.y || '50';
  if ($('mlLat')) $('mlLat').value = n.latitude || '';
  if ($('mlLng')) $('mlLng').value = n.longitude || '';
  if ($('mlAcc')) $('mlAcc').value = n.accessible || 'true';
  if ($('mlDesc')) $('mlDesc').value = n.description || '';
  $('mlName')?.scrollIntoView({ behavior: 'smooth', block: 'center' });
}

function selectMapNode(code) {
  const n = (window.__CAMPUS_LOCS || {})[code];
  if (!n) return;
  if ($('mapTo')) $('mapTo').value = code;
  if ($('mapNodeInfo')) $('mapNodeInfo').innerHTML = `<b>${escapeHtml(n.name)}</b> · ${escapeHtml(n.building)} (Floor ${escapeHtml(n.floor)}) · Accessible: ${n.accessible === 'false' ? 'No' : 'Yes'} · QR: <code>${escapeHtml(n.qr)}</code><br>${escapeHtml(n.description || '')}`;
}

function quickMapTo(code) {
  if ($('mapTo')) $('mapTo').value = code;
  findCampusRoute();
}

async function findCampusRoute() {
  try {
    const res = await api(`/api/navigation/route?from=${encodeURIComponent($('mapFrom').value)}&to=${encodeURIComponent($('mapTo').value)}&accessible=${$('mapAccessible').checked}`);
    $('mapRouteOut').innerHTML = `<div class="gate-message ok"><b>Distance:</b> ~${res.distance_metres} m · ~${res.estimated_walk_minutes || 1} min walk (${res.accessible ? 'Accessible' : 'Standard'})</div><ol>${res.steps.map(s => `<li><b>${escapeHtml(s.name)}</b> (${escapeHtml(s.building)}, Floor ${escapeHtml(s.floor)})${s.travel_mode ? ` — ${escapeHtml(s.travel_mode)} ${escapeHtml(s.from_previous_metres)} m` : ''}</li>`).join('')}</ol>`;
  } catch (e) { $('mapRouteOut').innerHTML = `<div class="gate-message bad">${escapeHtml(e.message)}</div>`; }
}

async function saveMapLocation() {
  try {
    await api('/api/navigation/locations', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        id: $('mlId')?.value || '',
        code: $('mlCode').value, name: $('mlName').value, type: $('mlType').value,
        building: $('mlBldg').value, floor: $('mlFloor').value, x: $('mlX').value, y: $('mlY').value,
        latitude: $('mlLat')?.value || '', longitude: $('mlLng')?.value || '',
        accessible: $('mlAcc')?.value || 'true', description: $('mlDesc').value
      })
    });
    toast('Campus location saved', 'ok');
    show('Campus Map');
  } catch (e) { toast(e.message, 'bad'); }
}

async function saveMapPath() {
  try {
    await api('/api/navigation/paths', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        from_code: $('mpFrom').value, to_code: $('mpTo').value,
        metres: $('mpMetres').value, mode: $('mpMode').value, accessible: $('mpAcc').value
      })
    });
    toast('Campus path added', 'ok');
    show('Campus Map');
  } catch (e) { toast(e.message, 'bad'); }
}

async function deleteMapLocation(id) {
  if (!confirm('Delete this campus map location?')) return;
  try {
    await api('/api/navigation/locations?id=' + encodeURIComponent(id), { method: 'DELETE' });
    toast('Location deleted', 'ok');
    show('Campus Map');
  } catch (e) { toast(e.message, 'bad'); }
}

// =========================================================
// 8. HOSTEL EXTENSIONS (ATTENDANCE, OUTPASS, VISITORS, WARDENS)
// =========================================================
async function hostelAttendancePage(c) {
  const isStaff = ROLE === 'HOSTEL_WARDEN' || ROLE === 'HOSTEL_ADMIN';
  const [rows, students] = await Promise.all([
    api('/api/hostel/attendance'),
    isStaff ? api('/api/hostel/students') : Promise.resolve([])
  ]);
  c.innerHTML = `
    <div class="hero"><h2>Hostel Attendance</h2><p>Night roll-call and hostel presence records stored in the database.</p></div>
    ${isStaff ? `<div class="card" style="margin-bottom:16px"><h3>Mark Hostel Attendance</h3><div class="form" style="padding:0;border:0">
      <select id="haUser">${students.map(s => `<option value="${escapeHtml(s.username)}">${escapeHtml(s.name)} (${escapeHtml(s.username)})</option>`).join('')}</select>
      <input id="haDate" type="date" value="${new Date().toISOString().slice(0, 10)}">
      <select id="haStatus"><option value="PRESENT">PRESENT</option><option value="ABSENT">ABSENT</option><option value="ON_LEAVE">ON_LEAVE</option></select>
      <input id="haRemarks" placeholder="Remarks">
      <button onclick="saveHostelAttendance()">Record Attendance</button>
    </div></div>` : ''}
    ${hostelTable(rows, [['date', 'Date'], ['student_name', 'Student'], ['room_number', 'Room'], ['status', 'Status'], ['remarks', 'Remarks'], ['marked_by', 'Marked By']])}
  `;
}

async function saveHostelAttendance() {
  try {
    await api('/api/hostel/attendance', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ username: $('haUser').value, date: $('haDate').value, status: $('haStatus').value, remarks: $('haRemarks').value })
    });
    toast('Hostel attendance saved', 'ok');
    show('Hostel Attendance');
  } catch (e) { toast(e.message, 'bad'); }
}

async function hostelOutpassPage(c) {
  const rows = await api('/api/hostel/outpass');
  const student = ROLE === 'HOSTEL_STUDENT';
  c.innerHTML = `
    <div class="hero"><h2>Outpass Management</h2><p>Short-duration hostel outpass requests and warden approvals.</p></div>
    ${student ? `<div class="card" style="margin-bottom:16px"><h3>Request Outpass</h3><div class="form" style="padding:0;border:0">
      <input id="opDest" placeholder="Destination">
      <input id="opReason" placeholder="Reason">
      <label>Out Time<input id="opOut" type="datetime-local"></label>
      <label>Return Time<input id="opIn" type="datetime-local"></label>
      <button onclick="submitOutpass()">Request Outpass</button>
    </div></div>` : ''}
    <div class="grid">${rows.map(o => `<div class="card">
      ${statusBadge(o.status)}
      <h3 style="margin:8px 0 4px">${escapeHtml(o.student_name)} · ${escapeHtml(o.destination)}</h3>
      <p>${escapeHtml(o.reason)}</p>
      <p class="muted">Out: ${escapeHtml(o.out_time)} · In: ${escapeHtml(o.in_time)}</p>
      ${!student && o.status === 'PENDING' ? `<div class="toolbar"><button onclick="reviewOutpass('${escapeHtml(o.id)}','APPROVED')">Approve</button><button class="danger" onclick="reviewOutpass('${escapeHtml(o.id)}','REJECTED')">Reject</button></div>` : ''}
      ${!student && o.status === 'APPROVED' ? `<button class="secondary" onclick="reviewOutpass('${escapeHtml(o.id)}','RETURNED')">Mark Returned</button>` : ''}
    </div>`).join('') || '<div class="empty">No outpass records.</div>'}</div>
  `;
}

async function submitOutpass() {
  try {
    await api('/api/hostel/outpass', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ destination: $('opDest').value, reason: $('opReason').value, out_time: $('opOut').value, in_time: $('opIn').value })
    });
    toast('Outpass requested', 'ok');
    show('Outpass Management');
  } catch (e) { toast(e.message, 'bad'); }
}

async function reviewOutpass(id, decision) {
  try {
    await api('/api/hostel/outpass', {
      method: 'PUT', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ id, decision })
    });
    toast('Outpass updated to ' + decision, 'ok');
    show('Outpass Management');
  } catch (e) { toast(e.message, 'bad'); }
}

async function hostelVisitorsPage(c) {
  const [rows, students] = await Promise.all([
    api('/api/hostel/visitors'),
    ROLE === 'HOSTEL_STUDENT' ? Promise.resolve([]) : api('/api/hostel/students')
  ]);
  const staff = ROLE !== 'HOSTEL_STUDENT';
  c.innerHTML = `
    <div class="hero"><h2>Hostel Visitor Log</h2><p>Track authorized visitors and check-out times.</p></div>
    ${staff ? `<div class="card" style="margin-bottom:16px"><h3>Log Visitor Check-In</h3><div class="form" style="padding:0;border:0">
      <input id="hvName" placeholder="Visitor full name">
      <select id="hvStu">${students.map(s => `<option value="${escapeHtml(s.username)}">${escapeHtml(s.name)} (${escapeHtml(s.username)})</option>`).join('')}</select>
      <input id="hvRel" placeholder="Relation (e.g. Parent)">
      <input id="hvPurp" placeholder="Purpose">
      <button onclick="logHostelVisitor()">Check In Visitor</button>
    </div></div>` : ''}
    <div class="grid">${rows.map(v => `<div class="card">
      ${statusBadge(v.status)}
      <h3 style="margin:8px 0 4px">${escapeHtml(v.visitor_name)} (${escapeHtml(v.relation || 'Visitor')})</h3>
      <p class="muted">Visiting: ${escapeHtml(v.student_username)} · ${escapeHtml(v.purpose)}</p>
      <p class="muted">In: ${escapeHtml(v.check_in)}${v.check_out ? ' · Out: ' + escapeHtml(v.check_out) : ''}</p>
      ${staff && v.status === 'CHECKED_IN' ? `<button class="secondary" onclick="checkoutHostelVisitor('${escapeHtml(v.id)}')">Check Out</button>` : ''}
    </div>`).join('') || '<div class="empty">No visitor records.</div>'}</div>
  `;
}

async function logHostelVisitor() {
  try {
    await api('/api/hostel/visitors', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ visitor_name: $('hvName').value, student_username: $('hvStu').value, relation: $('hvRel').value, purpose: $('hvPurp').value })
    });
    toast('Visitor checked in', 'ok');
    show('Visitors');
  } catch (e) { toast(e.message, 'bad'); }
}

async function checkoutHostelVisitor(id) {
  try {
    await api('/api/hostel/visitors', { method: 'PUT', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ id }) });
    toast('Visitor checked out', 'ok');
    show('Visitors');
  } catch (e) { toast(e.message, 'bad'); }
}

async function hostelWardensPage(c) {
  const rows = await api('/api/hostel/wardens');
  c.innerHTML = `
    <div class="hero"><h2>Hostel Wardens</h2><p>Manage warden accounts and assigned hostel residences.</p></div>
    <div class="card" style="margin-bottom:16px"><h3>Add Hostel Warden</h3><div class="form" style="padding:0;border:0">
      <input id="hwName" placeholder="Full name">
      <input id="hwUser" placeholder="Username">
      <input id="hwPass" type="password" placeholder="Password (8+ chars)">
      <input id="hwHostel" placeholder="Assigned hostel (e.g. Boys Hostel)">
      <button onclick="createHostelWarden()">Create Warden</button>
    </div></div>
    ${hostelTable(rows, [['name', 'Name'], ['username', 'Username'], ['hostel_assigned', 'Assigned Hostel'], ['active', 'Active']])}
  `;
}

async function createHostelWarden() {
  try {
    await api('/api/hostel/wardens', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ name: $('hwName').value, username: $('hwUser').value, password: $('hwPass').value, hostel_assigned: $('hwHostel').value })
    });
    toast('Warden created', 'ok');
    show('Warden Management');
  } catch (e) { toast(e.message, 'bad'); }
}

// =========================================================
// 9. DEPARTMENTS, ANNOUNCEMENTS & AUDIT LOGS
// =========================================================
async function departmentsPage(c) {
  const rows = await api('/api/departments');
  c.innerHTML = `
    <div class="hero"><h2>Academic Departments</h2><p>Configured departments linked to students, faculty, courses, and exams.</p></div>
    ${ROLE === 'ADMIN' ? `<div class="card" style="margin-bottom:16px"><h3>Add Department</h3><div class="form" style="padding:0;border:0">
      <input id="dpCode" placeholder="Code (e.g. ME)">
      <input id="dpName" placeholder="Department name">
      <input id="dpHod" placeholder="HOD name">
      <input id="dpBldg" placeholder="Building">
      <button onclick="saveDepartment()">Save Department</button>
    </div></div>` : ''}
    <div class="grid">${rows.map(d => `<div class="card">
      <span class="badge">${escapeHtml(d.code)}</span>
      <h3 style="margin:8px 0 4px">${escapeHtml(d.name)}</h3>
      <p class="muted">HOD: ${escapeHtml(d.hod || 'TBA')} · ${escapeHtml(d.building || 'Campus')}</p>
      ${ROLE === 'ADMIN' ? `<button class="danger" onclick="deleteDepartment('${escapeHtml(d.id)}')">Delete</button>` : ''}
    </div>`).join('')}</div>
  `;
}

async function saveDepartment() {
  try {
    await api('/api/departments', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ code: $('dpCode').value, name: $('dpName').value, hod: $('dpHod').value, building: $('dpBldg').value })
    });
    toast('Department saved', 'ok');
    show('Departments');
  } catch (e) { toast(e.message, 'bad'); }
}

async function deleteDepartment(id) {
  if (!confirm('Delete department?')) return;
  try {
    await api('/api/departments?id=' + encodeURIComponent(id), { method: 'DELETE' });
    toast('Department removed', 'ok');
    show('Departments');
  } catch (e) { toast(e.message, 'bad'); }
}

async function announcementsPage(c) {
  const rows = await api('/api/announcements');
  const canPost = ['ADMIN', 'FACULTY', 'EXAM_CONTROLLER', 'HEALTH_DESK'].includes(ROLE);
  c.innerHTML = `
    <div class="hero"><h2>Campus Announcements</h2><p>Official university notices published across all portals.</p></div>
    ${canPost ? `<div class="card" style="margin-bottom:16px"><h3>Publish Announcement</h3><div class="form" style="padding:0;border:0">
      <input id="anTitle" placeholder="Title">
      <select id="anCat"><option>GENERAL</option><option>ACADEMIC</option><option>EXAM</option><option>HACKATHON</option><option>HEALTH</option></select>
      <textarea id="anMsg" class="full" rows="2" placeholder="Announcement message"></textarea>
      <button onclick="publishAnnouncement()">Publish</button>
    </div></div>` : ''}
    <div class="grid">${rows.slice().reverse().map(a => `<div class="card"><span class="badge">${escapeHtml(a.category)}</span><h3 style="margin:8px 0 4px">${escapeHtml(a.title)}</h3><p>${escapeHtml(a.message)}</p><p class="muted">${escapeHtml(a.published_by)} · ${escapeHtml(a.published_at)}</p>${(ROLE === 'ADMIN' || a.published_by === NAME) ? `<button class="danger" style="margin-top:8px" onclick="deleteAnnouncement('${escapeHtml(a.id)}')">Delete</button>` : ''}</div>`).join('') || '<div class="empty">No campus announcements yet.</div>'}</div>
  `;
}

async function deleteAnnouncement(id) {
  if (!confirm('Delete this announcement?')) return;
  try {
    await api('/api/announcements?id=' + encodeURIComponent(id), { method: 'DELETE' });
    toast('Announcement deleted', 'ok');
    show('Announcements');
  } catch (e) { toast(e.message, 'bad'); }
}

async function publishAnnouncement() {
  try {
    await api('/api/announcements', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ title: $('anTitle').value, category: $('anCat').value, message: $('anMsg').value })
    });
    toast('Announcement published', 'ok');
    show('Announcements');
  } catch (e) { toast(e.message, 'bad'); }
}

async function auditLogsPage(c) {
  const rows = await api('/api/audit-logs');
  c.innerHTML = `<div class="hero"><h2>System Audit Logs</h2><p>Database trail of sensitive administrative and security actions.</p></div>${hostelTable(rows, [['created_at', 'Time'], ['action', 'Action'], ['actor', 'Actor'], ['target', 'Target'], ['details', 'Details']])}`;
}

async function placementsPage(c) {
  const data = await api('/api/placements');
  const drives = data.drives || [];
  const apps = data.applications || [];
  const canPost = ['ADMIN', 'FACULTY'].includes(ROLE);
  const appliedIds = new Set(apps.map(a => a.drive_id));
  c.innerHTML = `
    <div class="hero"><h2>Placements &amp; Internships</h2><p>Live campus recruitment drives, eligibility criteria, student applications, and shortlisting synced with the database.</p></div>
    ${canPost ? `<div class="card" style="margin-bottom:16px"><h3>Post Placement / Internship Drive</h3><div class="form" style="padding:0;border:0">
      <input id="plComp" placeholder="Company (e.g. Microsoft)">
      <input id="plTitle" placeholder="Role Title (e.g. SWE Intern)">
      <select id="plType"><option value="FULL_TIME">Full-Time</option><option value="INTERNSHIP">Internship</option></select>
      <input id="plCtc" placeholder="Package / Stipend (e.g. INR 12 LPA)">
      <input id="plCgpa" placeholder="Min CGPA" value="7.0">
      <input id="plLoc" placeholder="Location" value="Bengaluru">
      <input id="plDead" type="date">
      <textarea id="plDesc" class="full" rows="2" placeholder="Role overview & required skills"></textarea>
      <button onclick="createPlacementDrive()">Publish Drive</button>
    </div></div>` : ''}
    <div class="grid" style="margin-bottom:18px">
      ${drives.map(d => {
        const applied = appliedIds.has(d.id);
        return `<div class="card">
          <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;margin-bottom:6px">
            <span class="badge">${escapeHtml(d.drive_type || 'FULL_TIME')}</span>
            <span class="badge ${d.status === 'OPEN' ? 'ok' : ''}">${escapeHtml(d.status || 'OPEN')}</span>
          </div>
          <h3>${escapeHtml(d.company)} — ${escapeHtml(d.title)}</h3>
          <p><strong>${escapeHtml(d.package_ctc)}</strong> · Min CGPA ${escapeHtml(d.min_cgpa || '6.0')} · ${escapeHtml(d.location || 'Campus')}</p>
          <p class="muted">${escapeHtml(d.description || '')}</p>
          <p class="muted">Deadline: ${escapeHtml(d.deadline || '-')}</p>
          ${ROLE === 'STUDENT' ? (applied ? '<span class="badge ok">Already Applied</span>' : `<div style="margin-top:8px"><input id="res_${escapeHtml(d.id)}" placeholder="Resume / GitHub URL" style="margin-bottom:6px"><button onclick="applyPlacement('${escapeHtml(d.id)}')">Apply Now</button></div>`) : ''}
        </div>`;
      }).join('') || '<div class="empty">No placement drives posted yet.</div>'}
    </div>
    <div class="card">
      <h3>${ROLE === 'STUDENT' ? 'My Applications' : 'Student Placement Applications'}</h3>
      ${apps.length ? `<table><tr><th>Student</th><th>Company &amp; Role</th><th>Resume</th><th>Status</th><th>Applied</th>${canPost ? '<th>Action</th>' : ''}</tr>
      ${apps.map(a => `<tr>
        <td>${escapeHtml(a.student_name || a.username)} ${a.register_number ? `<small>(${escapeHtml(a.register_number)})</small>` : ''}</td>
        <td>${escapeHtml(a.company)} — ${escapeHtml(a.title)}</td>
        <td>${a.resume_link ? `<a href="${escapeHtml(a.resume_link)}" target="_blank" rel="noopener">View</a>` : '-'}</td>
        <td><span class="badge">${escapeHtml(a.status)}</span></td>
        <td>${escapeHtml((a.applied_at || '').slice(0, 10))}</td>
        ${canPost ? `<td><button class="alt" onclick="reviewPlacementApp('${escapeHtml(a.id)}','SHORTLISTED')">Shortlist</button> <button onclick="reviewPlacementApp('${escapeHtml(a.id)}','SELECTED')">Select</button></td>` : ''}
      </tr>`).join('')}</table>` : '<div class="empty">No placement applications submitted yet.</div>'}
    </div>
  `;
}

async function createPlacementDrive() {
  try {
    await api('/api/placements', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        company: $('plComp').value, title: $('plTitle').value, drive_type: $('plType').value,
        package_ctc: $('plCtc').value, min_cgpa: $('plCgpa').value, location: $('plLoc').value,
        deadline: $('plDead').value, description: $('plDesc').value
      })
    });
    toast('Placement drive published', 'ok');
    show('Placements');
  } catch (e) { toast(e.message, 'bad'); }
}

async function applyPlacement(driveId) {
  try {
    const resume = document.getElementById('res_' + driveId)?.value || '';
    await api('/api/placements/apply', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ drive_id: driveId, resume_link: resume, skills_note: 'Applied via Smart Campus 360' })
    });
    toast('Application submitted', 'ok');
    show('Placements');
  } catch (e) { toast(e.message, 'bad'); }
}

async function reviewPlacementApp(id, status) {
  try {
    await api('/api/placements/review', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ id, status })
    });
    toast('Application updated to ' + status, 'ok');
    show('Placements');
  } catch (e) { toast(e.message, 'bad'); }
}

// =========================================================
// 10. ADMIN GOVERNANCE & FACULTY CONNECT
// =========================================================
async function facultyConnectPage(c) {
  const dir = await api('/api/directory');
  const faculty = dir.filter(p => String(p.role).toLowerCase() === 'faculty');
  c.innerHTML = `
    <div class="hero"><h2>Faculty Connect</h2><p>Faculty profiles, department cabins, office hours, and direct academic queries.</p></div>
    <div class="toolbar"><input id="fcSearch" placeholder="Search faculty name, department, cabin..." oninput="document.querySelectorAll('.fc-card').forEach(x=>x.hidden=!x.innerText.toLowerCase().includes(this.value.toLowerCase()))"></div>
    <div class="grid">${faculty.map(f => `
      <article class="card fc-card">
        <span class="badge">${escapeHtml(f.department || 'Faculty')}</span>
        <h3 style="margin:8px 0 4px">${escapeHtml(f.name)}</h3>
        <p><b>Cabin:</b> ${escapeHtml(f.cabin || 'Academic Block')}</p>
        <p><b>Availability:</b> ${escapeHtml(f.availability || 'Mon–Fri · Campus Hours')}</p>
        <p class="muted">${escapeHtml(f.email || '')}</p>
        <div class="toolbar" style="margin-top:8px">
          ${f.email ? `<a class="secondary" style="padding:7px 12px;border-radius:999px;text-decoration:none" href="mailto:${escapeHtml(f.email)}">Email</a>` : ''}
          <button class="secondary" onclick="show('Helpdesk')">Ask Query</button>
        </div>
      </article>`).join('') || '<div class="empty">No faculty profiles found.</div>'}</div>
  `;
}

async function adminUsersPage(c) {
  const users = await api('/api/admin/users');
  const roles = ['STUDENT', 'FACULTY', 'ADMIN', 'HOSTEL_STUDENT', 'HOSTEL_WARDEN', 'HOSTEL_ADMIN', 'EXAM_CONTROLLER', 'HEALTH_DESK', 'LIBRARY', 'SECURITY'];
  c.innerHTML = `
    <div class="hero"><h2>User Accounts &amp; Role Permissions</h2><p>Create campus accounts, manage roles, and enable or suspend access.</p></div>
    <div class="card" style="margin-bottom:16px"><h3>Create Account</h3><div class="form" style="padding:0;border:0">
      <input id="auName" placeholder="Full Name">
      <input id="auUser" placeholder="Username">
      <input id="auEmail" placeholder="Email">
      <input id="auPass" type="password" placeholder="Password (6+ chars)">
      <select id="auRole">${roles.map(r => `<option value="${r}">${r}</option>`).join('')}</select>
      <input id="auDept" placeholder="Department / Course (optional)">
      <button onclick="adminCreateUser()">Create User</button>
    </div></div>
    <div class="table"><table><thead><tr><th>Username</th><th>Name</th><th>Email</th><th>Role</th><th>Status</th><th>Actions</th></tr></thead><tbody>
      ${users.map(u => `<tr>
        <td><b>${escapeHtml(u.username)}</b></td>
        <td>${escapeHtml(u.name)}</td>
        <td>${escapeHtml(u.email || '—')}</td>
        <td><select id="role_${escapeHtml(u.username)}" onchange="adminUpdateUser('${escapeHtml(u.username)}', this.value, '${escapeHtml(u.active)}')">${roles.map(r => `<option value="${r}" ${u.role === r ? 'selected' : ''}>${r}</option>`).join('')}</select></td>
        <td><span class="badge ${u.active === 'false' ? 'bad' : 'ok'}">${u.active === 'false' ? 'DISABLED' : 'ACTIVE'}</span></td>
        <td><button class="secondary" onclick="adminUpdateUser('${escapeHtml(u.username)}', '${escapeHtml(u.role)}', '${u.active === 'false' ? 'true' : 'false'}')">${u.active === 'false' ? 'Enable' : 'Disable'}</button></td>
      </tr>`).join('')}
    </tbody></table></div>
  `;
}

async function adminCreateUser() {
  try {
    await api('/api/admin/users', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ name: $('auName').value, username: $('auUser').value, email: $('auEmail').value, password: $('auPass').value, role: $('auRole').value, department: $('auDept').value })
    });
    toast('User account created', 'ok');
    show('User Permissions');
  } catch (e) { toast(e.message, 'bad'); }
}

async function adminUpdateUser(username, role, active) {
  try {
    await api('/api/admin/users', {
      method: 'PUT', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ username, role, active })
    });
    toast('User permissions updated', 'ok');
    show('User Permissions');
  } catch (e) { toast(e.message, 'bad'); }
}

async function adminAnalyticsPage(c) {
  const a = await api('/api/admin/analytics');
  c.innerHTML = `
    <div class="hero"><h2>System Analytics</h2><p>Real-time institutional metrics directly from the Smart Campus 360 database.</p></div>
    <div class="grid">
      ${[
        ['Total Accounts', a.users],
        ['Students', a.students],
        ['Faculty', a.faculty],
        ['Departments', a.departments],
        ['Courses', a.courses],
        ['Campus Locations', a.campus_locations],
        ['Overall Attendance', a.attendance_rate + '%'],
        ['Open Complaints / Tickets', a.open_tickets],
        ['Active Library Loans', a.active_loans],
        ['Placement Drives', a.placement_drives],
        ['Official Notices', a.announcements],
        ['Verified Fees Collected', '₹' + Number(a.fee_collected_inr || 0).toLocaleString('en-IN')]
      ].map(([k, v]) => `<div class="card"><div class="muted">${k}</div><div class="stat">${escapeHtml(v)}</div></div>`).join('')}
    </div>
  `;
}

async function adminSettingsPage(c) {
  const s = await api('/api/admin/settings');
  c.innerHTML = `
    <div class="hero"><h2>System Settings &amp; Diagnostics</h2><p>Configure campus-wide institutional parameters and inspect cloud connectivity.</p></div>
    <div class="grid">
      <div class="card"><h3>Campus Configuration</h3><div class="form" style="padding:0;border:0">
        <label>Campus Name<input id="ssName" value="${escapeHtml(s.campus_name || '')}"></label>
        <label>Academic Term<input id="ssTerm" value="${escapeHtml(s.academic_term || '')}"></label>
        <label>Attendance Threshold (%)<input id="ssAtt" type="number" min="50" max="95" value="${escapeHtml(s.attendance_threshold || '75')}"></label>
        <label>Self Registration<select id="ssReg"><option value="true" ${s.self_registration_enabled !== 'false' ? 'selected' : ''}>Enabled</option><option value="false" ${s.self_registration_enabled === 'false' ? 'selected' : ''}>Disabled</option></select></label>
        <label class="full">System Banner (optional)<input id="ssBanner" value="${escapeHtml(s.maintenance_banner || '')}" placeholder="Leave blank for normal operation"></label>
        <button class="full" onclick="saveAdminSettings()">Save System Settings</button>
      </div></div>
      <div class="card"><h3>Cloud &amp; Firebase Diagnostics</h3>
        <p><b>Firebase Auth Verification:</b> <span class="badge ${s.firebase_auth_configured === 'true' ? 'ok' : 'warn'}">${s.firebase_auth_configured === 'true' ? 'CONFIGURED' : 'NOT SET'}</span></p>
        <p><b>Firebase RTDB Cloud Sync:</b> <span class="badge ${s.cloud_persistence === 'true' ? 'ok' : 'warn'}">${s.cloud_persistence === 'true' ? 'ACTIVE' : 'LOCAL STORAGE ONLY'}</span></p>
        <p><b>Database Version:</b> ${escapeHtml(s.data_version || '1')}</p>
        <p class="muted">Last updated by ${escapeHtml(s.updated_by || 'system')} (${escapeHtml(s.updated_at || '—')})</p>
      </div>
    </div>
  `;
}

async function saveAdminSettings() {
  try {
    await api('/api/admin/settings', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        campus_name: $('ssName').value, academic_term: $('ssTerm').value,
        attendance_threshold: $('ssAtt').value, self_registration_enabled: $('ssReg').value,
        maintenance_banner: $('ssBanner').value
      })
    });
    toast('System settings saved', 'ok');
    show('System Settings');
  } catch (e) { toast(e.message, 'bad'); }
}
