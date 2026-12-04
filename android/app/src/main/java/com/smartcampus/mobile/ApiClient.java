package com.smartcampus.mobile;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Handler;
import android.os.Looper;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ApiClient {
    private static final String PREF_NAME = "SmartCampusPrefs";
    private static final String KEY_SERVER = "server_url";
    private static final String KEY_TOKEN = "session_token";
    private static final String KEY_REFRESH_TOKEN = "firebase_refresh_token";
    private static final String KEY_USERNAME = "username";
    private static final String KEY_EMAIL = "user_email";
    private static final String KEY_NAME = "user_name";
    private static final String KEY_ROLE = "user_role";
    private static final String KEY_REMEMBER = "remember_me";

    public static final String DEFAULT_PRODUCTION_URL = BuildConfig.BACKEND_BASE_URL;
    public static final String DEFAULT_EMULATOR_URL = "http://10.0.2.2:8080";

    private final Context context;
    private final SharedPreferences prefs;
    private final FirebaseAuthService firebaseAuth;
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private SessionExpiredListener sessionExpiredListener;

    public interface Callback {
        void onSuccess(String response);
        void onError(String error);
    }

    public interface SessionExpiredListener {
        void onSessionExpired(String reason);
    }

    public ApiClient(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = this.context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        this.firebaseAuth = new FirebaseAuthService(this.context);
    }

    public void setSessionExpiredListener(SessionExpiredListener listener) {
        this.sessionExpiredListener = listener;
    }

    public boolean isFirebaseConfigured() {
        return firebaseAuth.isConfigured();
    }

    public String getServerUrl() {
        if (!BuildConfig.ALLOW_SERVER_OVERRIDE) {
            return DEFAULT_PRODUCTION_URL;
        }
        String saved = prefs.getString(KEY_SERVER, "");
        if (saved == null || saved.trim().isEmpty()) {
            return DEFAULT_PRODUCTION_URL;
        }
        return saved.trim();
    }

    public void setServerUrl(String url) {
        if (!BuildConfig.ALLOW_SERVER_OVERRIDE) return;
        String cleaned = url == null ? "" : url.trim().replaceAll("/+$", "");
        if (cleaned.isEmpty()) {
            prefs.edit().remove(KEY_SERVER).apply();
            return;
        }
        if (!cleaned.startsWith("http://") && !cleaned.startsWith("https://")) {
            cleaned = "https://" + cleaned;
        }
        prefs.edit().putString(KEY_SERVER, cleaned).apply();
    }

    public boolean isRememberMe() {
        return prefs.getBoolean(KEY_REMEMBER, true);
    }

    public void setRememberMe(boolean remember) {
        prefs.edit().putBoolean(KEY_REMEMBER, remember).apply();
    }

    public String getToken() {
        return prefs.getString(KEY_TOKEN, "");
    }

    public void setSession(String token, String username, String name, String role) {
        setSession(token, username, "", name, role, "");
    }

    public void setSession(String token, String username, String email, String name, String role, String refreshToken) {
        SharedPreferences.Editor ed = prefs.edit()
            .putString(KEY_TOKEN, token)
            .putString(KEY_USERNAME, username)
            .putString(KEY_EMAIL, email != null ? email : "")
            .putString(KEY_NAME, name)
            .putString(KEY_ROLE, role);
        if (refreshToken != null && !refreshToken.isEmpty()) {
            ed.putString(KEY_REFRESH_TOKEN, refreshToken);
        }
        ed.apply();
    }

    public void clearSession() {
        prefs.edit()
            .remove(KEY_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_USERNAME)
            .remove(KEY_EMAIL)
            .remove(KEY_NAME)
            .remove(KEY_ROLE)
            .apply();
    }

    public String getSavedUsername() { return prefs.getString(KEY_USERNAME, ""); }
    public String getSavedEmail() { return prefs.getString(KEY_EMAIL, ""); }
    public String getSavedName() { return prefs.getString(KEY_NAME, "Student"); }
    public String getSavedRole() { return prefs.getString(KEY_ROLE, "STUDENT"); }

    public void get(String path, Callback callback) {
        request("GET", path, null, 1, callback);
    }

    public void post(String path, String jsonBody, Callback callback) {
        request("POST", path, jsonBody, 0, callback);
    }

    public void put(String path, String jsonBody, Callback callback) {
        request("PUT", path, jsonBody, 0, callback);
    }

    public void delete(String path, Callback callback) {
        request("DELETE", path, null, 0, callback);
    }

    public void loginWithIdentifier(String identifier, String password, boolean remember, Callback callback) {
        setRememberMe(remember);
        executor.execute(() -> {
            try {
                if (firebaseAuth.isConfigured() && identifier.contains("@")) {
                    try {
                        FirebaseAuthService.AuthResult fb = firebaseAuth.signIn(identifier, password);
                        JSONObject exchange = new JSONObject();
                        exchange.put("idToken", fb.idToken);
                        String exchangeRes = sendSync("POST", "/api/auth/firebase", exchange.toString());
                        JSONObject res = new JSONObject(exchangeRes);
                        setSession(
                            res.getString("token"),
                            res.optString("username", identifier),
                            res.optString("email", identifier),
                            res.optString("name", "Student"),
                            res.optString("role", "STUDENT"),
                            fb.refreshToken
                        );
                        mainHandler.post(() -> callback.onSuccess(exchangeRes));
                        return;
                    } catch (Exception fbErr) {
                        // Fall through to standard backend credentials check (allows seeded accounts)
                    }
                }
                JSONObject req = new JSONObject();
                if (identifier.contains("@")) {
                    req.put("email", identifier);
                } else {
                    req.put("username", identifier);
                }
                req.put("password", password);
                String loginRes = sendSync("POST", "/api/login", req.toString());
                JSONObject res = new JSONObject(loginRes);
                setSession(
                    res.getString("token"),
                    res.optString("username", identifier),
                    res.optString("email", ""),
                    res.optString("name", "Student"),
                    res.optString("role", "STUDENT"),
                    ""
                );
                mainHandler.post(() -> callback.onSuccess(loginRes));
            } catch (Exception ex) {
                final String err = ex.getMessage() != null ? ex.getMessage() : "Login failed";
                mainHandler.post(() -> callback.onError(err));
            }
        });
    }

    public void forgotPasswordEmail(String email, Callback callback) {
        executor.execute(() -> {
            try {
                if (firebaseAuth.isConfigured()) {
                    firebaseAuth.sendPasswordReset(email);
                    mainHandler.post(() -> callback.onSuccess("Password reset instructions sent to " + email));
                    return;
                }
                JSONObject req = new JSONObject();
                req.put("email", email);
                String res = sendSync("POST", "/api/forgot-password", req.toString());
                JSONObject json = new JSONObject(res);
                final String msg = json.optString("message", "Password reset instructions sent.");
                mainHandler.post(() -> callback.onSuccess(msg));
            } catch (Exception ex) {
                final String err = ex.getMessage() != null ? ex.getMessage() : "Unable to send reset email";
                mainHandler.post(() -> callback.onError(err));
            }
        });
    }

    public boolean isNetworkAvailable() {
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return true;
            NetworkInfo active = cm.getActiveNetworkInfo();
            return active != null && active.isConnected();
        } catch (Exception ignored) {
            return true;
        }
    }

    public void checkBackendHealth(Callback callback) {
        if (!isNetworkAvailable()) {
            mainHandler.post(() -> callback.onError("No internet connection. Please enable Wi-Fi or mobile data and tap Retry."));
            return;
        }
        checkBackendHealthAttempt(1, callback);
    }

    private void checkBackendHealthAttempt(int retriesLeft, Callback callback) {
        executor.execute(() -> {
            String baseUrl = getServerUrl();
            HttpURLConnection conn = null;
            try {
                URL url = new URL(baseUrl + "/api/health");
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(25000);
                conn.setReadTimeout(35000);
                int code = conn.getResponseCode();
                if (code >= 200 && code < 300) {
                    InputStream is = conn.getInputStream();
                    StringBuilder sb = new StringBuilder();
                    if (is != null) {
                        try (BufferedReader r = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                            String line;
                            while ((line = r.readLine()) != null) sb.append(line);
                        }
                    }
                    final String body = sb.toString();
                    mainHandler.post(() -> callback.onSuccess(body));
                } else if (retriesLeft > 0 && code >= 500) {
                    checkBackendHealthAttempt(retriesLeft - 1, callback);
                } else {
                    mainHandler.post(() -> callback.onError("Smart Campus Cloud returned status " + code + ". Tap Retry in a moment."));
                }
            } catch (SocketTimeoutException | ConnectException coldStartErr) {
                if (retriesLeft > 0) {
                    checkBackendHealthAttempt(retriesLeft - 1, callback);
                    return;
                }
                mainHandler.post(() -> callback.onError("Smart Campus Cloud is waking up or unreachable. Tap Retry in a moment."));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError("Unable to reach Smart Campus Cloud. Check your internet connection and tap Retry."));
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    public void refreshSession(Callback callback) {
        executor.execute(() -> {
            try {
                String body = sendSync("POST", "/api/auth/refresh", "{}");
                JSONObject res = new JSONObject(body);
                setSession(
                    getToken(),
                    res.optString("username", getSavedUsername()),
                    getSavedEmail(),
                    res.optString("name", getSavedName()),
                    res.optString("role", getSavedRole()),
                    ""
                );
                mainHandler.post(() -> callback.onSuccess(body));
            } catch (Exception firstErr) {
                String fbRefresh = prefs.getString(KEY_REFRESH_TOKEN, "");
                if (firebaseAuth.isConfigured() && !fbRefresh.isEmpty()) {
                    try {
                        FirebaseAuthService.AuthResult fb = firebaseAuth.refreshIdToken(fbRefresh);
                        JSONObject ex = new JSONObject();
                        ex.put("idToken", fb.idToken);
                        String exchangeRes = sendSync("POST", "/api/auth/firebase", ex.toString());
                        JSONObject res = new JSONObject(exchangeRes);
                        setSession(
                            res.getString("token"),
                            res.optString("username", getSavedUsername()),
                            res.optString("email", getSavedEmail()),
                            res.optString("name", getSavedName()),
                            res.optString("role", getSavedRole()),
                            fb.refreshToken
                        );
                        mainHandler.post(() -> callback.onSuccess(exchangeRes));
                        return;
                    } catch (Exception ignored) {}
                }
                final String msg = firstErr.getMessage() != null ? firstErr.getMessage() : "Session expired";
                mainHandler.post(() -> callback.onError(msg));
            }
        });
    }

    public void logout(Runnable onDone) {
        final String tok = getToken();
        clearSession();
        executor.execute(() -> {
            HttpURLConnection conn = null;
            try {
                if (tok != null && !tok.isEmpty()) {
                    URL url = new URL(getServerUrl() + "/api/logout");
                    conn = (HttpURLConnection) url.openConnection();
                    conn.setRequestMethod("POST");
                    conn.setConnectTimeout(4000);
                    conn.setReadTimeout(4000);
                    conn.setRequestProperty("Authorization", "Bearer " + tok);
                    conn.setDoOutput(true);
                    try (OutputStream os = conn.getOutputStream()) {
                        os.write("{}".getBytes(StandardCharsets.UTF_8));
                    }
                    conn.getResponseCode();
                }
            } catch (Exception ignored) {}
            finally {
                if (conn != null) conn.disconnect();
                if (onDone != null) mainHandler.post(onDone);
            }
        });
    }

    public void testConnection(Callback callback) {
        checkBackendHealth(callback);
    }

    private String sendSync(String method, String path, String jsonBody) throws Exception {
        String baseUrl = getServerUrl();
        HttpURLConnection conn = null;
        try {
            URL url = new URL(baseUrl + path);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod(method);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(20000);
            conn.setRequestProperty("Accept", "application/json");
            String token = getToken();
            if (token != null && !token.isEmpty()) {
                conn.setRequestProperty("Authorization", "Bearer " + token);
            }
            if (jsonBody != null) {
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(jsonBody.getBytes(StandardCharsets.UTF_8));
                }
            }
            int code = conn.getResponseCode();
            InputStream is = (code < 400) ? conn.getInputStream() : conn.getErrorStream();
            StringBuilder sb = new StringBuilder();
            if (is != null) {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) sb.append(line);
                }
            }
            String body = sb.toString();
            if (code >= 400) {
                String msg = "Server error " + code;
                try {
                    JSONObject errJson = new JSONObject(body);
                    if (errJson.has("error")) msg = errJson.getString("error");
                } catch (Exception ignored) {}
                throw new IllegalStateException(msg);
            }
            return body;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private void request(String method, String path, String jsonBody, int retriesLeft, Callback callback) {
        executor.execute(() -> {
            String baseUrl = getServerUrl();
            HttpURLConnection conn = null;
            try {
                URL url = new URL(baseUrl + path);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod(method);
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(20000);
                conn.setRequestProperty("Accept", "application/json");

                String token = getToken();
                if (token != null && !token.isEmpty()) {
                    conn.setRequestProperty("Authorization", "Bearer " + token);
                }

                if (jsonBody != null) {
                    conn.setDoOutput(true);
                    conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                    try (OutputStream os = conn.getOutputStream()) {
                        os.write(jsonBody.getBytes(StandardCharsets.UTF_8));
                    }
                }

                int code = conn.getResponseCode();
                InputStream is = (code < 400) ? conn.getInputStream() : conn.getErrorStream();
                StringBuilder sb = new StringBuilder();
                if (is != null) {
                    try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = reader.readLine()) != null) {
                            sb.append(line);
                        }
                    }
                }

                String resStr = sb.toString();
                if (code >= 400) {
                    String msg = "Server error " + code;
                    try {
                        JSONObject errJson = new JSONObject(resStr);
                        if (errJson.has("error")) msg = errJson.getString("error");
                    } catch (Exception ignored) {}
                    final String finalMsg = msg;
                    if (code == 401 && !path.startsWith("/api/login") && !path.startsWith("/api/register") && !path.startsWith("/api/password-reset") && !path.startsWith("/api/forgot-password") && !path.startsWith("/api/auth/firebase")) {
                        clearSession();
                        mainHandler.post(() -> {
                            if (sessionExpiredListener != null) sessionExpiredListener.onSessionExpired(finalMsg);
                            callback.onError(finalMsg);
                        });
                    } else {
                        mainHandler.post(() -> callback.onError(finalMsg));
                    }
                } else {
                    mainHandler.post(() -> callback.onSuccess(resStr));
                }
            } catch (SocketTimeoutException | ConnectException transientErr) {
                if (retriesLeft > 0) {
                    request(method, path, jsonBody, retriesLeft - 1, callback);
                    return;
                }
                final String err = "Unable to connect to Smart Campus Cloud. Check internet/Wi-Fi and try again.";
                mainHandler.post(() -> callback.onError(err));
            } catch (Exception e) {
                final String err = "Connection failed: " + e.getMessage();
                mainHandler.post(() -> callback.onError(err));
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }
}
