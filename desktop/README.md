# Smart Campus 360 Desktop Admin

## Recommended launch

1. Start the shared backend from the project root with `run-backend-jar.bat` (or double-click `START_DEMO.bat` in the project root to start both backend and desktop UI).
2. If started separately, double-click `run-desktop-jar.bat`.
3. Sign in with `admin / admin`.
4. Default backend URL: `http://localhost:8080`.

The client is a native Java Swing desktop application, not a browser wrapper. It provides an overview and views for students, faculty, courses, attendance, assignments, library, notes, resources, bookings, Digital Twin, What-If, Skill Matching, Campus Pulse, transport, maintenance, Lost & Found, Emergency Mode simulation, Copilot, and navigation destinations.

A compiled Java 17-compatible `SmartCampusAdminDesktop.jar` is included. It can be launched with `java -jar SmartCampusAdminDesktop.jar` from this directory after starting the backend. The shared backend is also provided as `SmartCampusBackend.jar` in the project root. The source-compiling launchers are retained for development.

Requires JDK 17+.
