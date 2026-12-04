# Smart Campus 360 (v3.0.0) — Deployment, Production URL & Android APK Guide

## 1. Production Architecture
- **Production Backend (Render Docker)**: `https://smartcampus360-api.onrender.com`
- **Health Check Endpoint**: `GET https://smartcampus360-api.onrender.com/api/health`
- **Firebase Project**: `smartcampus-360-nk24`
  - **Authentication**: Email/Password REST & backend `/api/auth/firebase` verification (`FIREBASE_API_KEY`).
  - **Cloud Persistence**: Firebase Realtime Database (`FIREBASE_RTDB_URL`) via `CloudSyncStore` using `FIREBASE_SERVICE_ACCOUNT_B64` (set in Render Environment Variables; never committed to Git).

## 2. Backend Deployment (Render & Local)
1. Java 17+ JDK (`java -version`).
2. Render builds directly from `Dockerfile` using `render.yaml` on `main`.
3. Required Render environment variables:
   - `SMARTCAMPUS_DATA_DIR=/app/data`
   - `FIREBASE_API_KEY` (Firebase Web API key)
   - `FIREBASE_RTDB_URL=https://smartcampus-360-nk24-default-rtdb.firebaseio.com`
   - `FIREBASE_SERVICE_ACCOUNT_B64` (Base64-encoded service account JSON for persistent cloud DB sync across Render container restarts)
   - `SMARTCAMPUS_BIOMETRIC_KEY` & `SMARTCAMPUS_GATE_QR_SECRET` (auto-generated in `render.yaml`)
   - Optional: `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, `ALLOWED_ORIGINS`

## 3. Android App Configuration (Direct Cloud Login)
- **Production Backend URL**: `https://smartcampus360-api.onrender.com` (baked into `BuildConfig.BACKEND_BASE_URL` and `BuildConfig.API_BASE_URL`).
- **No Manual IP / Server URL Screen**: `ALLOW_SERVER_OVERRIDE` defaults to `false` across production and standard debug builds. Normal users see:
  1. Branded Splash Screen (auto-connects to `https://smartcampus360-api.onrender.com/api/health` & refreshes saved session).
  2. Clean Direct Login Screen (Email / Student ID + Password, Show/Hide, Forgot Password, Register).
  3. Role-specific Dashboard (`STUDENT`, `FACULTY`, `ADMIN`).
- **Advanced Diagnostics**: Available exclusively inside the `ADMIN` role (`System Settings & Diagnostics`).

## 4. Building & Signing the Android APK
1. Android SDK Platform 34 (`compileSdk 34`, `targetSdk 34`) & Gradle `8.10.2`.
2. Local SDK path in `android/local.properties` (gitignored):
   ```properties
   sdk.dir=C\:\\Users\\Nireeksha\\Desktop\\android_tools\\sdk
   ```
3. Build commands:
   ```bash
   cd android
   gradle assembleDebug assembleRelease -PPROD_API_URL=https://smartcampus360-api.onrender.com --no-daemon
   ```
4. For Play Store / release signing, pass `-PRELEASE_STORE_FILE=... -PRELEASE_STORE_PASSWORD=... -PRELEASE_KEY_ALIAS=... -PRELEASE_KEY_PASSWORD=...` (configured automatically in `.github/workflows/ci-build-apk.yml` using GitHub Secrets).
5. Installable local APK output:
   - `APK_OUTPUT/SmartCampus360.apk`
   - `nireeksha/SmartCampus360.apk`
   - `android/release-artifacts/SmartCampus360-v3.apk`

## 5. Role Reference Accounts (Sample Seed)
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
