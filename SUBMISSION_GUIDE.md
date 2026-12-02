# SMART CAMPUS 360 — Submission and Demonstration Guide

**Project title:** SMART CAMPUS 360 — An Object-Oriented Integrated University Management and Intelligent Campus Navigation System  
**Platform deliverables:** Native Android Java application source, Java Swing desktop admin application, shared Java HTTP backend, local demonstration data.

## 1. What is included

- `src/`: shared Java backend and OOPS model/service classes.
- `desktop/`: separate Java Swing admin application and launcher.
- `android/`: Android Studio project written in Java with XML manifest/resources and QR scanning dependency.
- `data/store.db`: seeded local demonstration data and local persistence.
- `web/`: inherited browser demo retained for compatibility; the intended new clients are Android and desktop.
- `START_DEMO.bat`: starts the backend and desktop admin app on Windows.
- `README_COMPLETE.md`: technical setup and API notes.

## 2. Run the desktop application (recommended live demonstration)

**Requirements:** Windows 10/11 (or macOS/Linux) and Java 17 or newer. The included runnable JAR files let you launch the backend and desktop application with a Java Runtime Environment; a JDK is needed only when rebuilding from source.

1. Extract the complete ZIP to a writable folder, for example `C:\SmartCampus360`.
2. Install Java 17+ and confirm `java -version` works in Command Prompt. A JDK is needed only if you intend to recompile the source.
3. Double-click `START_DEMO.bat`. It launches the included `SmartCampusBackend.jar` and `desktop\SmartCampusAdminDesktop.jar`; no compile step is needed for the demonstration.
4. Keep the backend command window open. The desktop admin login window opens separately.
5. Sign in using `admin` / `admin`.

To launch clients separately: start `run-backend-jar.bat` first, then launch `desktop\run-desktop-jar.bat`. The source-compiling alternatives remain available as `run.bat` and `desktop\run-desktop.bat`.

### Demo accounts

| Role | Username | Password |
|---|---|---|
| Administrator | `admin` | `admin` |
| Faculty | `faculty` | `faculty` |
| Student | `student` | `student` |

These are demonstration credentials only. Do not reuse them in a real deployment.

## 3. Android application setup and APK generation

The `android/` directory is the native Android Studio project. This environment did not have the Android SDK or Android build tooling, so a compiled APK is **not included**. Generate the APK on a machine with Android Studio and Android SDK installed:

1. Install Android Studio and the Android SDK Platform 35; use JDK 17 for Gradle.
2. Open the extracted `android/` folder as a project in Android Studio.
3. Allow Gradle sync to complete. Internet access is needed to resolve the Android Gradle Plugin and ZXing dependency.
4. Start the Java backend on the computer using `run-backend-jar.bat` (or the source-compiling `run.bat`).
5. Run the `app` configuration on an Android emulator. The default backend URL `http://10.0.2.2:8080` is for the standard Android emulator.
6. For a physical Android phone, put the phone and computer on the same Wi-Fi network and replace the backend URL on the login screen with the computer's LAN IPv4 address, e.g. `http://192.168.1.10:8080`. Allow inbound TCP port 8080 in the computer firewall.
7. In Android Studio choose **Build → Build Bundle(s) / APK(s) → Build APK(s)**. The APK is normally placed under `android/app/build/outputs/apk/debug/`.

The Android client includes login, student/faculty/admin role display, dashboard and campus data views, QR checkpoint scanning, manual building/floor selection, route lookup, accessible route option, and the additional campus service endpoints documented in the source.

## 4. Suggested 5-minute project demonstration

1. **Login and role dashboard:** sign in as admin and open Overview. Explain the shared backend and role-based entry. Log out and sign in as student in Android or the desktop client.
2. **University management:** show Students, Faculty, Courses, Attendance, Assignments, Library, and Notes.
3. **Campus intelligence:** show Digital Twin, Campus Pulse, What-If Simulator, Skill Matching, Transport, Maintenance, and Lost & Found.
4. **Campus Navigator:** search for `lab`, find a route from `gate` to `a-2`, and select the accessible option. Show manual location or scan a QR checkpoint.
5. **Explain OOPS:** point to the abstract `Person` class and `Student` / `Faculty` subclasses, domain model objects, service classes, synchronized booking logic, exception handling, collections, and multithreaded HTTP server.

## 5. Sample navigation identifiers

| Location | Node ID | QR value |
|---|---|---|
| Main Gate | `gate` | `QR-GATE` |
| Admin Office | `admin` | `QR-ADMIN-G` |
| Library | `library` | `QR-LIB-G` |
| Canteen | `canteen` | `QR-CAN-G` |
| Block A Lobby | `a-g` | `QR-A-G` |
| Computer Lab 1 | `a-1` | `QR-A-1` |
| Classroom A201 | `a-2` | `QR-A-2` |
| Seminar Hall | `b-1` | `QR-B-1` |
| Bus Stop | `bus-stop` | `QR-BUS-E` |

Example route: `gate` → `a-2`, accessible route enabled. Example manual location: Building `Block A`, Floor `1`.

## 6. OOPS concepts to explain in viva

- **Abstraction:** abstract `Person` base type and service contracts/logic hide implementation details.
- **Inheritance:** `Student` and `Faculty` extend shared person data/behavior.
- **Encapsulation:** model fields and service-managed state are accessed through defined class behavior.
- **Polymorphism:** subclasses can be referenced through shared base types and overridden behavior.
- **Classes and objects:** `Booking`, `Resource`, `AttendanceRecord`, `Bus`, `LibraryBook`, and other domain entities.
- **Collections and generics:** typed `List`, `Map`, and related Java collections store records and graph data.
- **Exception handling:** booking conflicts and HTTP request errors are handled through exceptions and response codes.
- **Multithreading and synchronization:** HTTP requests use an executor; booking updates use synchronized conflict checks.
- **Lambda / streams:** service and collection calculations use modern Java collection operations.
- **Persistence:** the backend loads and saves application data to `data/store.db`.

## 7. Important prototype limitations — disclose during evaluation

- The campus route graph and QR identifiers are illustrative sample data, **not a surveyed GM University floor plan**. Replace them with verified building, floor, room, distance, accessibility, and QR data before real use.
- Indoor GPS is unreliable. QR and manual location are the implemented demonstration methods. GPS mapping, continuous indoor positioning using Wi-Fi/Bluetooth beacons, and automatic live rerouting are not implemented.
- Emergency Mode is a simulation only; it does not contact police, ambulance, campus security, or emergency services.
- The inherited backend is an academic prototype. Demo passwords are stored in plaintext and API role authorization is not production-hardened. Do not expose it publicly or enter real student data without password hashing, authorization, HTTPS, validation, backups, and security testing.
- Some services are functional API/data demonstrations rather than integrations with live university systems.

This guide describes the tested prototype honestly; it does not claim that unconfigured live campus infrastructure is already connected.
