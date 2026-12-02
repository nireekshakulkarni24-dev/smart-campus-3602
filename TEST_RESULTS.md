# Smart Campus 360 — Build and smoke-test record

## Validation completed

- Backend and Swing desktop sources compile with Java 17.
- Browser `app.js` and `hostel-fees.js` pass `node --check`.
- Isolated API smoke tests passed for role-bound login, wrong-role rejection, unauthenticated access rejection, and student/warden/admin access boundaries.
- Hostel smoke tests passed for gender-specific room inventory, bed allocation and occupancy, student profile display, leave application and warden approval, complaints, and weekly mess menu.
- Fee smoke tests passed for separate hostel and college fee structures, concession calculations, and report authorization.
- With no Razorpay test credentials configured, order creation returned the expected HTTP `503`; no payment was marked successful.
- The packaged backend JAR starts on an isolated port, serves the seven-role login page and hostel/fees browser module, and responds to health checks.
- Updated backend and desktop JARs were generated from the verified Java 17 classes.
- The website-only launcher now runs the rebuilt backend on port 8080 without a time limit; the live page returns HTTP 200 and the new hostel API correctly rejects unauthenticated requests with HTTP 401.
- Java 17 backend/desktop compilation and syntax checks for all three browser scripts passed after the Sports/Technical updates.
- Isolated API tests passed for faculty-only technical-event publishing, student event viewing, sports and event coordinator data, the expanded book/student/faculty catalog, mixed event and attendance notifications, and idempotent sample seeding after restart.
- The Java 25 backend build includes OpenCV 4.9, ZXing, YuNet and SFace; the models loaded successfully in an isolated test server. Browser JavaScript syntax checks passed for `app.js`, `gate.js`, `hostel-fees.js`, and `login-motion.js`.
- Twenty-five isolated gate API workflow checks passed using a temporary data directory: role boundaries, student-owned histories, consent enforcement, invalid image rejection, model readiness, QR image/token generation, one-use QR replay rejection, security provisioning and gate assignment, manual operator confirmation, entry/exit, duplicate interval, admin settings, dashboard, CSV report, audit log, and the face-delete endpoint's no-profile case.
- A valid 320x240 blank PNG was submitted through the isolated registration workflow; OpenCV loaded YuNet/SFace and YuNet correctly rejected the image as containing no face.
- Rebuilt `SmartCampusBackend.jar` and started the website-only launcher without a runtime limit. The live website on port 8080 responds to health checks and serves the login page and `gate.js`.

All data-changing API tests used isolated temporary `data/store.db` files; smoke-test records were not written to the application's database.

## Not verified / limitations

- No Razorpay credentials were available, so a real test-mode checkout, gateway capture verification, payment receipt generation, and successful transaction were not exercised. Payment integration is not claimed to be live.
- No real webcam, CCTV stream, or consenting participant image was available; camera permission/lifecycle and a genuine face enrollment/match were not hardware-tested. The live website currently has no biometric-encryption or QR-signing keys configured, so those two functions correctly report disabled until configured and the backend is restarted.
- YuNet and SFace do not include liveness or presentation-attack detection. A face match never grants access automatically; security staff must observe the live person and verify their campus ID. Automated liveness is not implemented or claimed.
- Android source was updated to retain and send bearer tokens, but an APK build/emulator test was not performed.
- Browser behavior was syntax-checked and exercised through backend/static-asset smoke tests; no visual browser automation was run.
- No surveyed GM University floorplan or QR checkpoint locations were supplied. GPS indoor positioning, Wi-Fi/Bluetooth beacon positioning and continuous live rerouting are not implemented.
- Emergency Mode is simulation-only. City bus routes are illustrative and are not verified schedules or service availability.
- This is a local academic prototype, not a production-secure university deployment. See `BACKEND_API.md` for deployment, demo credential, session, and HTTPS limitations.
