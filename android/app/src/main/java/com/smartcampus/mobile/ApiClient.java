package com.smartcampus.mobile;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Handles automatic HTTPS backend connection, timeouts, retries,
 * Firebase/backend authentication, and persistent user sessions.
 */
public class ApiClient {
    private static final String PREF_NAME = "SmartCampusPrefs";
    private static final String KEY_TOKEN = "session_token";
    private static final String KEY_REFRESH_TOKEN = "firebase_refresh_token";
    private static final String KEY_USERNAME = "username";
    private static final String KEY_EMAIL = "user_email";
    private static final String KEY_NAME = "user_name";
    private static final String KEY_ROLE = "user_role";

    private static final int CONNECT_TIMEOUT_MS = 8000;
    private static final int READ_TIMEOUT_MS = 12000;
    private static final int MAX_RETRIES = 3;

    private final Context context;
    private final SharedPreferences prefs;
    private final FirebaseAuthService firebaseAuth;
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final String baseUrl;

    public interface Callback {
        void onSuccess(String response);
        void onError(String error);
    }

    public ApiClient(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = this.context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        this.firebaseAuth = new FirebaseAuthService(this.context);
        this.baseUrl = normalizeBaseUrl(BuildConfig.BACKEND_BASE_URL);
    }

    private static String normalizeBaseUrl(String raw) {
        String cleaned = raw == null ? "" : raw.trim().replaceAll("/+$", "");
        if (cleaned.isEmpty()) {
            return "";
        }
        if (!cleaned.startsWith("https://") && !cleaned.startsWith("http://")) {
            cleaned = "https://" + cleaned;
        }
        return cleaned;
    }

    public boolean isFirebaseConfigured() {
        return firebaseAuth.isConfigured();
    }

    public boolean isBackendConfigured() {
        return !baseUrl.isEmpty();
    }

    public String getToken() {
        return prefs.getString(KEY_TOKEN, "");
    }

    public void setSession(String token, String username, String email, String name, String role, String refreshToken) {
        SharedPreferences.Editor editor = prefs.edit()
            .putString(KEY_TOKEN, token)
            .putString(KEY_USERNAME, username)
            .putString(KEY_EMAIL, email != null ? email : "")
            .putString(KEY_NAME, name)
            .putString(KEY_ROLE, role);
        if (refreshToken != null && !refreshToken.isEmpty()) {
            editor.putString(KEY_REFRESH_TOKEN, refreshToken);
        }
        editor.apply();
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

    public boolean isInternetAvailable() {
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return true;
            Network network = cm.getActiveNetwork();
            if (network == null) return false;
            NetworkCapabilities caps = cm.getNetworkCapabilities(network);
            return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
        } catch (Exception ignored) {
            return true;
        }
    }

    public void connectAutomatically(Callback callback) {
        executor.execute(() -> {
            if (!isInternetAvailable()) {
                postError(callback, "No internet connection. Please connect to Wi-Fi or mobile data and try again.");
                return;
            }
            if (!isBackendConfigured()) {
                postError(callback, "Campus server URL is not configured in this app build.");
                return;
            }
            String lastError = null;
            for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {
                try {
                    String response = sendHttp("GET", "/api/health", null, false);
                    JSONObject json = new JSONObject(response);
                    if (json.optBoolean("ok", false)) {
                        postSuccess(callback, response);
                        return;
                    }
                    lastError = "Smart Campus service returned an unexpected response.";
                } catch (ApiException ex) {
                    lastError = ex.getMessage();
                } catch (Exception ex) {
                    lastError = "Unable to connect to the Smart Campus service right now. Please try again.";
                }
                if (attempt < MAX_RETRIES) {
                    sleepQuietly(attempt * 700L);
                }
            }
            postError(callback, lastError != null ? lastError : "Smart Campus service is temporarily unavailable.");
        });
    }

    public void validateSavedSession(Callback callback) {
        executor.execute(() -> {
            String token = getToken();
            if (token.isEmpty()) {
                postError(callback, "Not signed in.");
                return;
            }
            if (!isInternetAvailable()) {
                postError(callback, "No internet connection. Please check your network and retry.");
                return;
            }
            try {
                String response = sendWithRetry("GET", "/api/auth/session", null, true);
                JSONObject res = new JSONObject(response);
                if (res.optBoolean("ok", false)) {
                    setSession(
                        token,
                        res.optString("username", getSavedUsername()),
                        res.optString("email", getSavedEmail()),
                        res.optString("name", getSavedName()),
                        res.optString("role", getSavedRole()),
                        null
                    );
                    postSuccess(callback, response);
                    return;
                }
            } catch (ApiException ex) {
                if (ex.statusCode == 401 && firebaseAuth.isConfigured()) {
                    String refreshToken = prefs.getString(KEY_REFRESH_TOKEN, "");
                    if (!refreshToken.isEmpty()) {
                        try {
                            FirebaseAuthService.AuthResult refreshed = firebaseAuth.refreshIdToken(refreshToken);
                            JSONObject exchangeReq = new JSONObject();
                            exchangeReq.put("idToken", refreshed.idToken);
                            String exchangeRes = sendHttp("POST", "/api/auth/firebase", exchangeReq.toString(), false);
                            JSONObject sessionJson = new JSONObject(exchangeRes);
                            setSession(
                                sessionJson.getString("token"),
                                sessionJson.optString("username", ""),
                                sessionJson.optString("email", ""),
                                sessionJson.optString("name", "Student"),
                                sessionJson.optString("role", "STUDENT"),
                                refreshed.refreshToken
                            );
                            postSuccess(callback, exchangeRes);
                            return;
                        } catch (Exception ignored) {
                            clearSession();
                            postError(callback, "Your session has expired. Please sign in again.");
                            return;
                        }
                    }
                }
                if (ex.statusCode == 401 || ex.statusCode == 403) {
                    clearSession();
                    postError(callback, "Your session has expired. Please sign in again.");
                    return;
                }
                postError(callback, ex.getMessage());
                return;
            } catch (Exception ex) {
                postError(callback, "Could not verify your session right now. Please try again.");
                return;
            }
            clearSession();
            postError(callback, "Your session has expired. Please sign in again.");
        });
    }

    public void login(String identifier, String password, Callback callback) {
        executor.execute(() -> {
            if (!isInternetAvailable()) {
                postError(callback, "No internet connection. Please connect to Wi-Fi or mobile data and try again.");
                return;
            }
            try {
                String response;
                String refreshToken = "";
                if (firebaseAuth.isConfigured() && identifier.contains("@")) {
                    FirebaseAuthService.AuthResult fb = firebaseAuth.signIn(identifier, password);
                    refreshToken = fb.refreshToken;
                    JSONObject exchange = new JSONObject();
                    exchange.put("idToken", fb.idToken);
                    response = sendHttp("POST", "/api/auth/firebase", exchange.toString(), false);
                } else {
                    JSONObject req = new JSONObject();
                    if (identifier.contains("@")) {
                        req.put("email", identifier);
                    } else {
                        req.put("username", identifier);
                    }
                    req.put("password", password);
                    response = sendHttp("POST", "/api/login", req.toString(), false);
                }
                JSONObject res = new JSONObject(response);
                setSession(
                    res.getString("token"),
                    res.optString("username", identifier),
                    res.optString("email", identifier.contains("@") ? identifier : ""),
                    res.optString("name", "Student"),
                    res.optString("role", "STUDENT"),
                    refreshToken
                );
                postSuccess(callback, response);
            } catch (ApiException | IllegalStateException ex) {
                postError(callback, ex.getMessage());
            } catch (Exception ex) {
                postError(callback, "Unable to sign in right now. Please check your connection and try again.");
            }
        });
    }

    public void register(String name, String email, String password, String role, Callback callback) {
        executor.execute(() -> {
            if (!isInternetAvailable()) {
                postError(callback, "No internet connection. Please connect to Wi-Fi or mobile data and try again.");
                return;
            }
            try {
                String response;
                String refreshToken = "";
                if (firebaseAuth.isConfigured()) {
                    FirebaseAuthService.AuthResult fb = firebaseAuth.register(name, email, password);
                    refreshToken = fb.refreshToken;
                    JSONObject exchange = new JSONObject();
                    exchange.put("idToken", fb.idToken);
                    exchange.put("name", name);
                    exchange.put("role", role);
                    response = sendHttp("POST", "/api/auth/firebase", exchange.toString(), false);
                } else {
                    JSONObject req = new JSONObject();
                    req.put("name", name);
                    req.put("email", email);
                    req.put("password", password);
                    req.put("role", role);
                    response = sendHttp("POST", "/api/register", req.toString(), false);
                }
                JSONObject res = new JSONObject(response);
                setSession(
                    res.getString("token"),
                    res.optString("username", email),
                    res.optString("email", email),
                    res.optString("name", name),
                    res.optString("role", role),
                    refreshToken
                );
                postSuccess(callback, response);
            } catch (ApiException | IllegalStateException ex) {
                postError(callback, ex.getMessage());
            } catch (Exception ex) {
                postError(callback, "Unable to create your account right now. Please try again.");
            }
        });
    }

    public void forgotPassword(String email, Callback callback) {
        executor.execute(() -> {
            if (!isInternetAvailable()) {
                postError(callback, "No internet connection. Please connect to Wi-Fi or mobile data and try again.");
                return;
            }
            try {
                if (firebaseAuth.isConfigured()) {
                    firebaseAuth.sendPasswordReset(email);
                    postSuccess(callback, "Password reset instructions have been sent to " + email + ".");
                    return;
                }
                JSONObject req = new JSONObject();
                req.put("email", email);
                String response = sendHttp("POST", "/api/forgot-password", req.toString(), false);
                JSONObject res = new JSONObject(response);
                postSuccess(callback, res.optString("message", "Password reset instructions sent."));
            } catch (ApiException | IllegalStateException ex) {
                postError(callback, ex.getMessage());
            } catch (Exception ex) {
                postError(callback, "Unable to process password reset right now. Please try again.");
            }
        });
    }

    public void logout(Runnable onComplete) {
        executor.execute(() -> {
            try {
                if (!getToken().isEmpty() && isInternetAvailable()) {
                    sendHttp("POST", "/api/logout", "{}", true);
                }
            } catch (Exception ignored) {
            } finally {
                clearSession();
                if (onComplete != null) {
                    mainHandler.post(onComplete);
                }
            }
        });
    }

    public void get(String path, Callback callback) {
        request("GET", path, null, callback);
    }

    public void post(String path, String jsonBody, Callback callback) {
        request("POST", path, jsonBody, callback);
    }

    public void testConnection(Callback callback) {
        connectAutomatically(callback);
    }

    private void request(String method, String path, String jsonBody, Callback callback) {
        executor.execute(() -> {
            if (!isInternetAvailable()) {
                postError(callback, "No internet connection. Please check your connection and try again.");
                return;
            }
            try {
                String res = "GET".equals(method)
                    ? sendWithRetry(method, path, jsonBody, true)
                    : sendHttp(method, path, jsonBody, true);
                postSuccess(callback, res);
            } catch (ApiException ex) {
                postError(callback, ex.getMessage());
            } catch (Exception ex) {
                postError(callback, "Smart Campus service is currently unreachable. Please try again.");
            }
        });
    }

    private String sendWithRetry(String method, String path, String jsonBody, boolean includeAuth) throws Exception {
        Exception last = null;
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                return sendHttp(method, path, jsonBody, includeAuth);
            } catch (ApiException ex) {
                if (ex.statusCode > 0 && ex.statusCode < 500) {
                    throw ex;
                }
                last = ex;
            } catch (IOException ex) {
                last = ex;
            }
            if (attempt < 2) {
                sleepQuietly(600L);
            }
        }
        throw last != null ? last : new ApiException(503, "Smart Campus service is temporarily unavailable.");
    }

    private String sendHttp(String method, String path, String jsonBody, boolean includeAuth) throws Exception {
        if (!isBackendConfigured()) {
            throw new ApiException(0, "Campus server URL is not configured.");
        }
        HttpURLConnection conn = null;
        try {
            URL url = new URL(baseUrl + path);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod(method);
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);

            if (includeAuth) {
                String token = getToken();
                if (token != null && !token.isEmpty()) {
                    conn.setRequestProperty("Authorization", "Bearer " + token);
                }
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
                String msg = friendlyHttpMessage(code);
                try {
                    JSONObject errJson = new JSONObject(resStr);
                    if (errJson.has("error") && !errJson.getString("error").isEmpty()) {
                        msg = errJson.getString("error");
                    }
                } catch (Exception ignored) {}
                throw new ApiException(code, msg);
            }
            return resStr;
        } catch (ApiException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new ApiException(0, "Unable to connect to the Smart Campus service. Please check your internet connection or try again shortly.");
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String friendlyHttpMessage(int code) {
        if (code == 401) return "Please sign in again to continue.";
        if (code == 403) return "Your account does not have permission for this action.";
        if (code == 404) return "Requested Smart Campus resource was not found.";
        if (code >= 500) return "Smart Campus server is temporarily unavailable. Please try again shortly.";
        return "Request could not be completed (status " + code + ").";
    }

    private void postSuccess(Callback callback, String response) {
        mainHandler.post(() -> callback.onSuccess(response));
    }

    private void postError(Callback callback, String message) {
        mainHandler.post(() -> callback.onError(message));
    }

    private static void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    private static final class ApiException extends Exception {
        final int statusCode;
        ApiException(int statusCode, String message) {
            super(message);
            this.statusCode = statusCode;
        }
    }
}
