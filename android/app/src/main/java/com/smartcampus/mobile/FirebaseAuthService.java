package com.smartcampus.mobile;

import android.content.Context;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Handles Firebase Authentication via Google Identity Toolkit REST endpoints.
 * Reads the Web API key from BuildConfig.FIREBASE_API_KEY (or optional string resource).
 */
public class FirebaseAuthService {
    private static final String IDENTITY_BASE = "https://identitytoolkit.googleapis.com/v1/";
    private static final String TOKEN_BASE = "https://securetoken.googleapis.com/v1/token?key=";

    public static final class AuthResult {
        public final String idToken;
        public final String refreshToken;
        public final String email;
        public final String displayName;
        public final String uid;

        AuthResult(String idToken, String refreshToken, String email, String displayName, String uid) {
            this.idToken = idToken;
            this.refreshToken = refreshToken;
            this.email = email;
            this.displayName = displayName;
            this.uid = uid;
        }
    }

    private final String apiKey;

    public FirebaseAuthService(Context context) {
        String key = BuildConfig.FIREBASE_API_KEY != null ? BuildConfig.FIREBASE_API_KEY.trim() : "";
        if (key.isEmpty()) {
            int resId = context.getResources().getIdentifier("google_api_key", "string", context.getPackageName());
            if (resId != 0) {
                key = context.getString(resId).trim();
            }
        }
        this.apiKey = key;
    }

    public boolean isConfigured() {
        return !apiKey.isEmpty();
    }

    public AuthResult signIn(String email, String password) throws Exception {
        JSONObject payload = new JSONObject();
        payload.put("email", email);
        payload.put("password", password);
        payload.put("returnSecureToken", true);

        JSONObject res = postJson(IDENTITY_BASE + "accounts:signInWithPassword?key=" + encode(apiKey), payload);
        return new AuthResult(
            res.getString("idToken"),
            res.optString("refreshToken", ""),
            res.optString("email", email),
            res.optString("displayName", ""),
            res.optString("localId", "")
        );
    }

    public AuthResult register(String name, String email, String password) throws Exception {
        JSONObject payload = new JSONObject();
        payload.put("email", email);
        payload.put("password", password);
        payload.put("returnSecureToken", true);

        JSONObject res = postJson(IDENTITY_BASE + "accounts:signUp?key=" + encode(apiKey), payload);
        String idToken = res.getString("idToken");
        String refreshToken = res.optString("refreshToken", "");
        String uid = res.optString("localId", "");

        if (name != null && !name.trim().isEmpty()) {
            try {
                JSONObject update = new JSONObject();
                update.put("idToken", idToken);
                update.put("displayName", name.trim());
                update.put("returnSecureToken", true);
                JSONObject updated = postJson(IDENTITY_BASE + "accounts:update?key=" + encode(apiKey), update);
                idToken = updated.optString("idToken", idToken);
                refreshToken = updated.optString("refreshToken", refreshToken);
            } catch (Exception ignored) {
                // Backend still receives displayName during token exchange
            }
        }
        return new AuthResult(idToken, refreshToken, res.optString("email", email), name != null ? name.trim() : "", uid);
    }

    public void sendPasswordReset(String email) throws Exception {
        JSONObject payload = new JSONObject();
        payload.put("requestType", "PASSWORD_RESET");
        payload.put("email", email);
        postJson(IDENTITY_BASE + "accounts:sendOobCode?key=" + encode(apiKey), payload);
    }

    public AuthResult refreshIdToken(String refreshToken) throws Exception {
        String form = "grant_type=refresh_token&refresh_token=" + encode(refreshToken);
        HttpURLConnection conn = null;
        try {
            URL url = new URL(TOKEN_BASE + encode(apiKey));
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(12000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            try (OutputStream os = conn.getOutputStream()) {
                os.write(form.getBytes(StandardCharsets.UTF_8));
            }
            int code = conn.getResponseCode();
            String body = readStream(code < 400 ? conn.getInputStream() : conn.getErrorStream());
            if (code >= 400) {
                throw new IllegalStateException("Your session has expired. Please sign in again.");
            }
            JSONObject res = new JSONObject(body);
            return new AuthResult(
                res.getString("id_token"),
                res.optString("refresh_token", refreshToken),
                "",
                "",
                res.optString("user_id", "")
            );
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private JSONObject postJson(String targetUrl, JSONObject payload) throws Exception {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(targetUrl);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(12000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            try (OutputStream os = conn.getOutputStream()) {
                os.write(payload.toString().getBytes(StandardCharsets.UTF_8));
            }
            int code = conn.getResponseCode();
            String body = readStream(code < 400 ? conn.getInputStream() : conn.getErrorStream());
            if (code >= 400) {
                String rawCode = "";
                try {
                    JSONObject err = new JSONObject(body);
                    if (err.has("error")) {
                        rawCode = err.getJSONObject("error").optString("message", "");
                    }
                } catch (Exception ignored) {}
                throw new IllegalStateException(mapFirebaseError(rawCode));
            }
            return new JSONObject(body);
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String readStream(InputStream is) throws Exception {
        if (is == null) return "";
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString();
    }

    private static String encode(String value) throws Exception {
        return URLEncoder.encode(value != null ? value : "", "UTF-8");
    }

    static String mapFirebaseError(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "Authentication failed. Please check your details and try again.";
        }
        String code = raw.split(":")[0].trim();
        switch (code) {
            case "EMAIL_NOT_FOUND":
            case "INVALID_PASSWORD":
            case "INVALID_LOGIN_CREDENTIALS":
                return "Incorrect email or password. Please check your credentials and try again.";
            case "EMAIL_EXISTS":
                return "An account with this email already exists. Please sign in instead.";
            case "INVALID_EMAIL":
                return "Please enter a valid email address.";
            case "WEAK_PASSWORD":
                return "Password is too weak. Please use at least 6 characters.";
            case "USER_DISABLED":
                return "This account has been disabled. Contact campus administration.";
            case "TOO_MANY_ATTEMPTS_TRY_LATER":
                return "Too many attempts. Please wait a few minutes and try again.";
            case "OPERATION_NOT_ALLOWED":
                return "Email/password sign-in is not enabled in Firebase Authentication.";
            case "API_KEY_INVALID":
            case "INVALID_API_KEY":
                return "Authentication service is not configured properly. Check your Firebase Web API key.";
            default:
                return "Authentication could not be completed. Please try again.";
        }
    }
}
