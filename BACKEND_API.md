# Smart Campus 360 — Shared Java Backend API

The Java HTTP backend serves the responsive browser frontend, Android client and Swing desktop client. Default address: `http://localhost:8080`. All API routes except `/api/health`, `/api/login` and `/api/logout` require a bearer session token.

## Start

- Windows website only: run `run-website.bat`. It waits indefinitely for the backend and opens the browser; it does not launch the desktop app.
- Windows all clients: run `START_DEMO.bat` to start the backend, open the browser frontend and launch the desktop admin app.
- Windows backend only: run `run-backend-jar.bat`.
- Windows source build: run `build-backend.bat`; `run.bat` also compiles and starts from source.
- macOS/Linux: `./run.sh` (requires Java 17+ and the libraries in `backend/lib`).

The backend writes local records to `data/store.db`. Keep the backend console open while using the website.

## API routes

| Method | Route | Purpose |
|---|---|---|
| GET | `/api/health` | Backend health/version |
| POST | `/api/login` | Login with `username`, `password`, and optional exact `role`; returns a bearer `token` |
| POST | `/api/logout` | Revoke the supplied bearer token |
| GET | `/api/dashboard?role=ADMIN` | Dashboard counts |
| GET | `/api/data?table=students` | Read supported data collections, including `books`, `sports`, and `sports_events` |
| GET/POST | `/api/technical-events` | View technical events; faculty/admin can publish events |
| GET/POST | `/api/sports/registrations` | Students register for sports; students see their own registrations, faculty/admin can view all |
| POST | `/api/add` | Add student/faculty/course/resource/event/assignment/note/lost-found/maintenance record |
| POST | `/api/delete?table=students&id=...` | Delete supported record |
| GET | `/api/profile?name=...` | Read student/faculty profile |
| GET/POST | `/api/booking` | List bookings / create conflict-checked booking |
| POST | `/api/attendance` | Record attendance |
| GET | `/api/notifications?student=...` | Attendance warnings below 75% and upcoming sports/technical event notices |
| POST | `/api/notes/upload` | Add note metadata |
| POST | `/api/borrow` | Student borrows an available book; server assigns a 14-day return date |
| GET | `/api/loans` | Student's own loan history (due dates included); library/admin can view all |
| GET/POST/PUT | `/api/helpdesk` | Create/list tickets; administrators can reply and update status |
| GET | `/api/digital-twin` | Resource state and next booking |
| GET | `/api/whatif?resource=...&date=YYYY-MM-DD` | Booking impact and alternatives |
| GET | `/api/pulse` | Campus utilization summary |
| GET | `/api/skills?student=...` | Skill/course matching |
| GET | `/api/lostfound?q=wallet&type=FOUND` | Search lost/found reports by item, location or description; optionally filter by `LOST` or `FOUND` |
| POST | `/api/lostfound` | Report a lost or found item |
| GET/POST | `/api/maintenance` | List/add maintenance records |
| GET | `/api/emergency` | Emergency-mode simulation (not a real alert) |
| GET | `/api/transport` | Bus route/status data, including city routes |
| GET | `/api/transport?city=Harihara` | Filter buses by covered city; aliases `Bathi` and `Shamnur` are accepted for the sample `Batthi` and `Sahmnur` routes |
| GET | `/api/copilot?q=...` | Rule-based campus help |
| GET | `/api/navigation/destinations?q=...` | Search sample campus destinations |
| GET | `/api/navigation/locate?method=QR&code=...` | Resolve sample QR checkpoint |
| GET | `/api/navigation/locate?method=MANUAL&building=...&floor=...` | Resolve manual building/floor |
| GET | `/api/navigation/route?from=gate&to=a-1&accessible=true` | Shortest sample route |
| GET | `/api/navigation/nearby?id=gate` | Nearby sample facilities |

## Hostel APIs

Send `Authorization: Bearer <token>` on every request. Hostel students can view their own profile, allocations/history, gender-matched room inventory, fees, leave requests, complaints, maintenance requests, and mess data. Wardens manage buildings/floors/rooms, allocations/check-in/check-out, leave decisions, complaints, maintenance, announcements and mess information. Hostel admins can also create hostel student accounts and manage hostel rules, contacts, and hostel fees.

| Method | Route | Purpose |
|---|---|---|
| GET | `/api/hostel/profile` | Hostel profile and current allocation |
| GET/POST | `/api/hostel/buildings` | View buildings; warden/admin creates buildings |
| GET/POST | `/api/hostel/floors?building_id=...` | View or manage floors |
| GET/POST | `/api/hostel/rooms?gender=BOYS` | View room/bed availability; warden/admin creates rooms |
| GET/POST | `/api/hostel/students` | Warden updates student hostel profile; hostel admin creates accounts (`action: "CREATE"`) |
| GET | `/api/hostel/allocations`, `/api/hostel/history` | Allocation status and history |
| POST | `/api/hostel/allocate`, `/api/hostel/check-in`, `/api/hostel/check-out` | Allocate beds and manage occupancy |
| GET/POST | `/api/hostel/transfers` | Student transfer requests; warden/admin reviews at `/api/hostel/transfers/review` |
| GET/POST | `/api/hostel/leave` | Student applications; warden/admin reviews at `/api/hostel/leave/review` |
| GET/POST | `/api/hostel/complaints`, `/api/hostel/maintenance` | Student requests; warden/admin updates at `/update` routes |
| GET/POST | `/api/hostel/announcements`, `/api/hostel/mess/announcements` | View or publish updates |
| GET/POST | `/api/hostel/mess`, `/api/hostel/mess/complaints` | View/update menu and submit mess complaints |
| GET/POST | `/api/hostel/rules`, `/api/hostel/contacts` | View hostel rules and emergency contacts; admin manages them |

## Fee APIs

College fees and hostel fees are separate ledgers. Fee structures and concessions are configured by the matching authorized administrator (college `ADMIN`; hostel `HOSTEL_ADMIN`). Wardens may view hostel fee balances, but cannot edit fee configurations. Students may view only their own balances and transaction history.

| Method | Route | Purpose |
|---|---|---|
| GET | `/api/fees/summary?type=COLLEGE` or `HOSTEL` | Fee breakdown, paid/pending amounts and due date |
| GET/POST | `/api/fees/structures` | Authorized administrators view/create fee structures |
| GET/POST | `/api/fees/concessions` | Authorized administrators view/create approved concessions |
| POST | `/api/fees/student-profile` | College admin assigns student semester/department |
| GET | `/api/fees/directory?type=...` | Authorized fee managers/wardens view applicable balances |
| GET | `/api/fees/history?type=...` | Student's own history or authorized manager history |
| POST | `/api/fees/orders`, `/api/fees/verify`, `/api/fees/failed` | Create/reuse a gateway order and verify gateway outcomes |
| GET | `/api/fees/receipt?id=...` | Download a PDF receipt after verified payment |
| GET | `/api/fees/report?type=...` | Authorized administrator CSV collection/dues report |
| GET | `/api/fees/notifications` | Account-specific reminders and payment status |

Razorpay integration is **test mode only**. Configure `RAZORPAY_KEY_ID` (must start with `rzp_test_`) and `RAZORPAY_KEY_SECRET` in the backend process environment, then restart it. Without test credentials, payment-order creation returns HTTP `503`; no payment is simulated or marked successful. The server verifies the order/payment signature and confirms the captured INR payment with Razorpay before updating the ledger. Do not expose keys in frontend code or commit them. Card details and UPI PINs are handled only by Razorpay Checkout and are not stored by this app.

## SMART AI GATE ENTRY APIs

Every route requires a bearer session. Student and faculty access is limited to their own profile and history. Security users must be assigned to an active gate; gate creation, settings, personnel and reports are admin-only.

| Method | Route | Purpose |
|---|---|---|
| GET | `/api/gate/status` | Model/key readiness, active gates and the human-review policy |
| GET | `/api/gate/me` | Current student/faculty gate profile and face-registration status |
| GET | `/api/gate/my-qr`, `/api/gate/my-qr.png` | Opaque signed, one-use campus QR token (expires after 5 minutes) and its PNG image |
| POST | `/api/gate/face/register` | Voluntary face enrollment; JSON body: `consent`, `photo` (base64 data URL) |
| DELETE | `/api/gate/face/profile` | Delete the current user's encrypted face template |
| POST | `/api/gate/face/verify` | Security webcam snapshot matching; result requires human review |
| POST | `/api/gate/security/cctv/verify` | Capture one backend-side snapshot from configured CCTV and match |
| POST | `/api/gate/security/qr/verify` | Validate signed campus QR; operator confirmation is still required |
| POST | `/api/gate/security/manual/lookup` | Look up a campus ID for manual identity review |
| POST | `/api/gate/entry`, `/api/gate/exit` | Record a security-confirmed movement after an unexpired verification |
| GET | `/api/gate/history` | Own student/faculty history; assigned-gate history for security; admin may filter by `campus_id` |
| GET | `/api/gate/security/recent-activity` | Assigned-gate entry, exit and review activity |
| GET | `/api/gate/admin/dashboard` | Daily gate counts and security/model status |
| GET/POST | `/api/gate/admin/gates` | List or create gates |
| POST | `/api/gate/admin/gates/toggle` | Activate/deactivate a gate |
| GET/POST | `/api/gate/admin/security` | List personnel or create security login assigned to a gate |
| POST | `/api/gate/admin/security/toggle` | Enable/disable a security account |
| GET/POST | `/api/gate/admin/settings` | Read/update confidence threshold, duplicate interval, retention and global access switch |
| GET | `/api/gate/admin/reports?period=daily\|weekly\|monthly` | Authorized gate activity report |
| GET | `/api/gate/admin/audit` | Admin gate audit events |

### Gate setup, privacy and limitations

The project includes OpenCV 4.9 Java/native runtime, ZXing, YuNet (`face_detection_yunet_2023mar.onnx`) and SFace (`face_recognition_sface_2021dec.onnx`). License notices and source links are in `backend/licenses` and `models/gate/licenses`. Run `build-backend.bat` to compile and package; run the site with `run-website.bat` or `run-backend-jar.bat`.

Configure these values in the backend process environment before startup:

- `SMARTCAMPUS_BIOMETRIC_KEY`: Base64 for exactly 32 random bytes; AES-GCM encrypts embeddings. Back up this key securely; rotating it requires re-enrollment.
- `SMARTCAMPUS_GATE_QR_SECRET`: at least 32 random characters for HMAC-signed QR tokens.
- Optional model overrides: `SMARTCAMPUS_YUNET_MODEL`, `SMARTCAMPUS_SFACE_MODEL`; optional confidence setting: `SMARTCAMPUS_FACE_COSINE_THRESHOLD`.
- Optional CCTV stream: `SMARTCAMPUS_CCTV_RTSP_URL`, backend only. A compatible OpenCV video backend/FFmpeg and camera are required; support varies by stream.

Face images are accepted only from localhost or HTTPS, processed in memory, and not persisted. Only encrypted embeddings are stored; templates are never returned by APIs. Registration requires explicit consent, and users can delete their own template. The system does not implement a validated liveness or presentation-attack detection model: YuNet detects faces and SFace compares embeddings only. A match is `MANUAL_REVIEW`, not an access grant. Security staff must observe the live person and check their campus ID; low-confidence and multiple-face cases are not automatically accepted. QR tokens are one-use and expire after five minutes; reopen Digital ID to generate a fresh one. Manual checks remain available. Gate records default to 180-day retention; confirm and configure retention with the institution before using real records. This is a local prototype, not a production biometric access-control system.

## Booking behavior

Booking requests require `resource`, `user`, `date` (`YYYY-MM-DD`), `start` and `end` (`HH:mm`) and `purpose`. The backend validates the date/time, checks that the resource exists, and uses synchronized booking validation to reject overlaps. A conflict returns HTTP `409`; invalid input returns `400`.

The sports and sports-event collections contain sample activities, venues, and student/faculty coordinators. Students can register via `/api/sports/registrations` with `sport_id`; duplicate registrations are rejected. Technical event records marked `SAMPLE` are examples; faculty can post current technical events through `/api/technical-events` with `title`, `date` (`YYYY-MM-DD`), `location`, `description`, and an optional `student_coordinator`. Helpdesk categories include placement-roadmap requests, campus services, administration messages, IT support and library support; students can view only their own tickets, and only administrators can reply/change status. Student and faculty directories and the library book catalog include additional sample records; book covers are generated locally by the browser. Student book checkouts receive a due date 14 days after checkout; old loans without a stored due date are displayed using the same rule. The notifications response combines typed `ATTENDANCE`, `SPORTS_EVENT`, and `TECHNICAL_EVENT` records; event notices are included only while their event date is not in the past.

On an installation without an existing college or hostel fee structure, the server seeds separate demonstration structures totaling ₹100,000 each. The defaults do not set an institutional payment deadline. Administrators can edit a matching structure without creating a duplicate by saving the same type/scope/semester/department combination.

## Demo accounts

- `admin` / `admin`
- `faculty` / `faculty`
- `student` / `student`
- `library` / `library`
- `hostelstudent` / `hostelstudent`
- `warden` / `warden`
- `hosteladmin` / `hosteladmin`

## Data and limitations

The bundled accounts and room/menu records are demonstrations; change their passwords before any non-demo use. Passwords are stored as salted PBKDF2 hashes and bearer sessions expire after eight hours or logout. Sessions are held in memory and are lost on restart. The server currently binds to all network interfaces and uses HTTP; use only on a trusted local network. Before production use, deploy behind HTTPS, configure real identity and account recovery, review authorization and data retention, and add durable backups and operational monitoring. No live payment gateway has been configured or verified.

The bundled campus map and sample accounts/data are demonstrations. GPS geolocation requires surveyed campus coordinates; QR/manual navigation is available in the sample graph. The emergency endpoint is simulation-only. The transport module includes sample city routes for Harihara, Batthi and Sahmnur; these are not verified schedules or service availability. Attendance warnings are generated per course when the exact attendance ratio is below 75%.

The transport module includes sample city routes for Harihara, Batthi and Sahmnur. These route labels do not establish verified stops, schedules or service availability; confirm details with the campus transport office before travel. Attendance warnings are generated per course when the exact attendance ratio is below 75%.
