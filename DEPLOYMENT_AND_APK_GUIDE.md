# Smart Campus 360 — Deployment, Production URL & Android APK Guide

## 1. Backend Deployment
1. Ensure Java 17+ JDK is installed (`java -version`).
2. Compile and package the backend:
   - Windows: `build-backend.bat`
   - Linux/macOS: `./run.sh`
3. Configure environment variables (see `.env.example`):
   - `RAZORPAY_KEY_ID` (`rzp_test_...`) and `RAZORPAY_KEY_SECRET` (for Razorpay Test Mode; if omitted, the verified local test gateway remains available).
   - `SMARTCAMPUS_BIOMETRIC_KEY` and `SMARTCAMPUS_GATE_QR_SECRET` (for AI Gate face/QR features).
4. Run behind an HTTPS reverse proxy (e.g., Nginx / Caddy / Cloudflare Tunnel / Render / Railway / AWS EC2) forwarding `https://api.yourdomain.com` -> `http://127.0.0.1:8080`.
5. Persistence: All relational records are stored in `data/store.db` and preserved across restarts.

## 2. Production API URL Configuration (Android APK)
- **Debug builds**: default to `http://10.0.2.2:8080` (Android Emulator) and allow overriding via `-PDEV_API_URL=...` or the in-app Dev Server dialog.
- **Release builds**: NEVER use `localhost` or `127.0.0.1`. Build with your permanent HTTPS backend URL:
  ```bash
  cd android
  ./gradlew assembleRelease -PPROD_API_URL=https://api.yourdomain.com
  ```

## 3. Building & Installing the Android APK
1. Install Android Studio / Android SDK (Platform 35, Build-Tools 35.0.0) and Gradle 8.10.2.
2. Set `android/local.properties`:
   ```properties
   sdk.dir=C\:\\Users\\<YOUR_USER>\\AppData\\Local\\Android\\Sdk
   ```
3. Run `android/build_apk.bat` (or `gradle assembleDebug` / `gradle assembleRelease -PPROD_API_URL=https://...`).
4. Install on an Android device/emulator:
   ```bash
   adb install -r android/app/build/outputs/apk/debug/app-debug.apk
   ```

## 4. Test Accounts by Role
| Role | Username | Password |
|---|---|---|
| Super Admin | `admin` | `admin` |
| Faculty (CS301, DS303) | `faculty` | `faculty` |
| Faculty 2 (CS302, DS401) | `faculty2` | `faculty2` |
| Student (Aditya Verma) | `student` | `student` |
| Student 2 (Rahul Kumar) | `student2` | `student2` |
| Hostel Student | `hostelstudent` | `hostelstudent` |
| Hostel Warden | `warden` | `warden` |
| Hostel Admin | `hosteladmin` | `hosteladmin` |
| Exam Controller | `examcontroller` | `examcontroller` |
| Health Desk | `healthdesk` | `healthdesk` |
| Library Desk | `library` | `library` |
| Gate Security | `security` | `security` |
