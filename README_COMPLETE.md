# SMART CAMPUS 360 — Android + Desktop Admin + Shared Java Backend

This is an upgraded continuation of the uploaded `SmartCampus_International` project. It retains the existing Java backend, domain models, service logic, browser demo, and local persistence, and adds a native Android Java client, a Java Swing desktop admin client, and a sample indoor navigation graph with Dijkstra shortest-path APIs.

## Project structure

- `src/` — shared Java HTTP backend and OOPS model/service layer
- `BACKEND_API.md` — API routes, request behavior and limitations
- `TEST_RESULTS.md` — build and smoke-test record
- `data/store.db` — local persistence used by the inherited backend
- `web/` — original browser client retained for compatibility/demo
- `desktop/` — Java Swing desktop admin client
- `android/` — Android Studio Java application project
- `README_OOPS.md` — OOPS mapping from the original project

## 1. Start the shared backend

For the quickest Windows demonstration, double-click `START_DEMO.bat` in the project root. It starts the backend in a separate command window, waits for port 8080, opens the responsive browser frontend and launches the native desktop admin client. Keep the backend window open.


Requirements: Java 17 or newer. Prebuilt runnable JAR files are included; use a JDK only if compiling from source.

- Windows: double-click `run-backend-jar.bat` (or `run.bat` to recompile from source).
- macOS/Linux: run `./run.sh` to compile and start with the required OpenCV and ZXing libraries on the classpath.
- The backend listens on port 8080 by default. Keep the terminal open while using the clients.

Open `http://localhost:8080` for the responsive GM University browser frontend. It includes the maroon-and-gold theme, animated GM University / SMART CAMPUS 360 introduction, role-based dashboards and mobile-responsive navigation. The browser, Android and desktop clients share this Java backend.

Demo accounts: `admin/admin`, `faculty/faculty`, `student/student`.

## 2. Desktop admin application

Start the backend first, then:

- Windows: double-click `desktop/run-desktop-jar.bat` (or `desktop/run-desktop.bat` to rebuild from source).
- macOS/Linux: run `java -jar desktop/SmartCampusAdminDesktop.jar` (or `./desktop/run-desktop.sh` to rebuild from source).

The desktop client is a separate Java Swing window and connects to `http://localhost:8080` by default. It provides login, overview, and data views for students, faculty, courses, attendance, assignments, library, notes, resources, bookings, Digital Twin, What-If, Skill Matching, Campus Pulse, transport, maintenance, Lost & Found, Emergency Mode simulation, Copilot and navigation destinations. The Add Student action writes through the shared backend.

## 3. Android application

Open the `android/` folder in Android Studio, allow Gradle sync, then run the `app` configuration on an emulator or Android device. Build an APK using **Build > Build Bundle(s) / APK(s) > Build APK(s)**.

Backend address:
- Android emulator: `http://10.0.2.2:8080` (default in the login screen)
- Physical phone: replace the URL in the login screen with the computer's LAN IP, e.g. `http://192.168.x.x:8080`; both devices must be on the same network and the computer firewall must allow port 8080.

The Android client includes login, role-aware entry, dashboard data views, campus service views, QR checkpoint scanning (ZXing), manual building/floor selection, and route lookup. Camera and location permissions are declared in the manifest.

## 4. Campus navigation API

- `GET /api/navigation/destinations?q=library`
- `GET /api/navigation/locate?method=QR&code=QR-A-1`
- `GET /api/navigation/locate?method=MANUAL&building=Block%20A&floor=1`
- `GET /api/navigation/route?from=gate&to=a-1&accessible=true`
- `GET /api/navigation/nearby?id=gate`

Sample QR values in the current demonstration graph: `QR-GATE`, `QR-ADMIN-G`, `QR-LIB-G`, `QR-CAN-G`, `QR-A-G`, `QR-A-1`, `QR-A-2`, `QR-A-WC`, `QR-B-G`, `QR-B-1`, `QR-BUS-E`.

The Dijkstra implementation supports floor transitions and filters stair edges for accessible routes, preferring lifts/corridors where available.

## 5. Campus-data and live-positioning limitations

The navigation graph is **illustrative sample data**, not a verified GM University floor plan. Replace its nodes, edges, distances, building names, room identifiers and QR codes with a surveyed campus map before real campus use. GPS lookup deliberately returns “not configured” until the university's campus geofence/coordinates and a coordinate-to-map mapping are supplied. Indoor GPS is unreliable; QR checkpoints and manual fallback are available. Continuous indoor tracking, Wi-Fi/Bluetooth beacon positioning, and automatic rerouting while moving are not implemented in this prototype.

## 6. Submission notes and test record

See `SUBMISSION_GUIDE.md` for the live demonstration sequence, Android APK build steps, sample QR codes and viva notes. See `BACKEND_API.md` for API documentation and `TEST_RESULTS.md` for the compilation and backend smoke-test record.

## 7. Prototype / security limitations

This is an academic project build, not a production deployment. The backend uses salted PBKDF2 password hashes, bearer sessions and role-based API authorization, but the bundled demo passwords are weak and the flat-file database is not encrypted or remotely backed up. It binds to all network interfaces and uses HTTP; do not expose it to the public internet or use real student/biometric records without institutional review, HTTPS, secure key management, durable backups, monitoring and deployment hardening. The AI gate implementation's liveness and camera limitations are documented in `README.md` and `BACKEND_API.md`.

The Android source project is included. A compiled APK is not included because this build environment does not have the Android SDK / Android Gradle build tooling installed. Build it from Android Studio as described above.
