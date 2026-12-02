# Smart Campus International Edition — SMART CAMPUS 360 Upgrade

This package keeps the original International Edition as the base and adds the missing Smart Campus 360 modules.

## Run
1. Install JDK 17+.
2. Double-click `run-website.bat` to run the browser-only site. It waits indefinitely for the backend and opens http://localhost:8080.
3. Keep the backend console open while using the site. No time limit is configured.

For browser, desktop, and backend startup together, use `START_DEMO.bat`. For the backend only, use `run-backend-jar.bat`.

## Demo accounts
- admin / admin
- faculty / faculty
- student / student
- library / library
- hostelstudent / hostelstudent
- warden / warden
- hosteladmin / hosteladmin

## Existing International Edition features retained
- Role-based Student / Faculty / Admin dashboards
- Courses, students, faculty, resources
- Faculty notes/study material
- Attendance and automatic below-75% warnings
- Assignments
- Smart Library catalogue and borrowing
- Campus Library remains available inside the Student dashboard; the standalone Library login option is hidden
- Events
- Digital ID, Helpdesk and Reports
- Local persistence

## New SMART CAMPUS 360 modules
- Campus Digital Twin: resource status, capacity, equipment and next booking
- Smart Booking Conflict Engine: synchronized booking and alternative suggestion
- What-If Simulator: simulate a resource becoming unavailable and see affected bookings/alternatives
- Campus Pulse: utilization metrics and peak resource
- Skill-to-Course Matching
- Campus Transport / Bus Routing with bus numbers, sample routes to Harihara, Batthi and Sahmnur, city search and status
- Lost & Found reporting with searchable item/location/description and Lost/Found filters
- Predictive Maintenance Board
- Emergency Campus Mode (simulation only)
- Campus Copilot (rule-based assistant)
- Smart Room Finder through the booking/resource workflow
- Campus Sports section with sample sports, upcoming events, venues, and student/faculty coordinators
- Student sports registration with duplicate prevention and role-limited registration lists
- Campus Connect requests for placement roadmaps, campus services and Administration, with private student tickets and administrator replies
- Separate college and hostel fee defaults of ₹100,000 each when no fee structure exists; due dates remain unset until configured
- Library loans show a 14-day return date and overdue status
- Login campus-tour preview is generated animation, not recorded GM University footage
- Separate Technical Events section where faculty can publish event notices with optional student coordinators
- Notifications for upcoming sports and technical events, kept separate from attendance warnings
- Expanded library book catalog with locally generated illustrated covers
- Animated campus motion clip on the login screen, generated locally without an external media service
- Expanded sample student and faculty directory names
- Separate Hostel portal for hostel students, wardens, and hostel administrators
- Hostel room, floor, bed, allocation, transfer, check-in/check-out, leave and complaint management
- Mess menus, announcements, hostel rules and emergency contacts
- Separate hostel and college fee structures, balances, concessions, and payment histories
- Razorpay Checkout integration clearly labelled test mode; server-side signature and capture verification
- Downloadable verified-payment PDF receipts and administrator CSV fee reports
- SMART AI GATE ENTRY with voluntary student/faculty face enrollment, encrypted face templates, campus QR/manual alternatives, security verification, gate entry/exit history, admin gate management, and activity reports

## SMART AI GATE ENTRY setup and limitations

The gate module uses OpenCV 4.9 YuNet face detection and SFace embeddings locally. The model files and Java libraries are included under `models/gate` and `backend/lib`; their license notices are included beside them. Build the runnable backend with `build-backend.bat`, or run `run.bat` to compile and start it. The Java classpath must include `backend/lib/*`.

Face enrollment and signed QR verification are disabled until keys are configured in the backend process environment:

- `SMARTCAMPUS_BIOMETRIC_KEY`: Base64-encoded random 32-byte AES key. Keep it private and backed up; losing or changing it makes existing face templates unreadable.
- `SMARTCAMPUS_GATE_QR_SECRET`: random secret of at least 32 characters used to sign digital ID QR tokens.
- Optional: `SMARTCAMPUS_FACE_COSINE_THRESHOLD`, `SMARTCAMPUS_YUNET_MODEL`, `SMARTCAMPUS_SFACE_MODEL`, and backend-only `SMARTCAMPUS_CCTV_RTSP_URL`.

To create local development keys in PowerShell (keep the window open and launch `run-website.bat` from the same session):

```powershell
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
$biometricBytes = New-Object byte[] 32
$qrBytes = New-Object byte[] 48
$rng.GetBytes($biometricBytes)
$rng.GetBytes($qrBytes)
$env:SMARTCAMPUS_BIOMETRIC_KEY = [Convert]::ToBase64String($biometricBytes)
$env:SMARTCAMPUS_GATE_QR_SECRET = [Convert]::ToBase64String($qrBytes)
.\run-website.bat
```

Keep the biometric key stable and backed up securely; rotating or losing it makes existing templates unreadable. Never commit either key. When either key is missing, its corresponding gate capability reports disabled until configured and the backend is restarted.

The browser webcam requires localhost or HTTPS and camera permission. CCTV support depends on a compatible backend OpenCV/FFmpeg build and stream; credentials remain server-side. YuNet/SFace do not perform liveness or presentation-attack detection. A face match is only a lead for an authorized human operator, who must observe the live person and check their campus ID before recording entry or exit. QR and manual campus-ID checks remain available. No automated access grant, anti-spoofing certification, or production-ready biometric deployment is claimed.

## OOPS / Java concepts demonstrated
- Classes and objects through domain records and module logic
- Collections and synchronized shared state
- Exception-style HTTP error handling
- Multithreaded HTTP server via ExecutorService
- Conflict checking and synchronized booking transactions
- File-based persistence
- Stream/lambda-style collection calculations in feature logic

## Storage note
This remains the original JDK-only local storage architecture. No external SQLite JDBC driver is required.
The server automatically migrates an older store.db by adding the new module seed data without replacing existing records.

## Important
The bundled credentials and campus/hostel data are demonstrations; change demo passwords before non-demo use. No payment gateway is configured by default. To enable Razorpay test checkout, set `RAZORPAY_KEY_ID` (must begin `rzp_test_...`) and `RAZORPAY_KEY_SECRET` in the backend process environment before startup. Payment status is not changed unless the backend verifies the gateway response. The application does not collect card details or UPI PINs. The app is a local academic prototype, not a production deployment; see `BACKEND_API.md`.

Emergency Mode is a simulation for the PBL demonstration; it does not contact real emergency services. Sample transport routes are not verified schedules or service availability.
