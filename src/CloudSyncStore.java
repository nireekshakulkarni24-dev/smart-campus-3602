import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.util.*;

/**
 * Cloud persistence backend using Firebase Realtime Database (Spark free tier)
 * authenticated via Google OAuth2 Service Account JWT.
 * Ensures data in SmartCampusServer survives container restarts & redeploys.
 */
public final class CloudSyncStore {
    private static volatile String cachedToken = null;
    private static volatile long tokenExpiryEpoch = 0L;
    private static volatile String cachedClientEmail = null;
    private static volatile PrivateKey cachedPrivateKey = null;
    private static volatile String lastSyncError = "";
    private static volatile boolean lastLoadSuccess = false;
    private static volatile boolean lastSaveSuccess = false;

    private CloudSyncStore() {}

    public static String rtdbUrl() {
        String u = System.getenv("FIREBASE_RTDB_URL");
        if (u == null || u.isBlank()) return null;
        return u.trim().replaceAll("/+$", "");
    }

    private static String decodeServiceAccountValue(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String trimmed = raw.trim();
        if ((trimmed.startsWith("\"") && trimmed.endsWith("\""))
                || (trimmed.startsWith("'") && trimmed.endsWith("'"))) {
            trimmed = trimmed.substring(1, trimmed.length() - 1).trim();
        }
        if (trimmed.startsWith("{")) {
            return trimmed;
        }
        try {
            return new String(Base64.getMimeDecoder().decode(trimmed), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String serviceAccountJson() {
        String b64 = System.getenv("FIREBASE_SERVICE_ACCOUNT_B64");
        if (b64 != null && !b64.isBlank()) {
            String decoded = decodeServiceAccountValue(b64);
            if (decoded != null && !decoded.isBlank()) return decoded;
        }
        String raw = System.getenv("FIREBASE_SERVICE_ACCOUNT_JSON");
        if (raw != null && !raw.isBlank()) {
            String decoded = decodeServiceAccountValue(raw);
            if (decoded != null && !decoded.isBlank()) return decoded;
        }
        String filePath = System.getenv("FIREBASE_SERVICE_ACCOUNT_FILE");
        if (filePath != null && !filePath.isBlank()) {
            try {
                return java.nio.file.Files.readString(java.nio.file.Paths.get(filePath.trim()), StandardCharsets.UTF_8);
            } catch (Exception ignored) {}
        }
        return null;
    }

    public static String diagnosticReason() {
        if (rtdbUrl() == null) return "FIREBASE_RTDB_URL environment variable is not set.";
        String b64 = System.getenv("FIREBASE_SERVICE_ACCOUNT_B64");
        String raw = System.getenv("FIREBASE_SERVICE_ACCOUNT_JSON");
        String filePath = System.getenv("FIREBASE_SERVICE_ACCOUNT_FILE");
        boolean anyProvided = (b64 != null && !b64.isBlank())
                || (raw != null && !raw.isBlank())
                || (filePath != null && !filePath.isBlank());
        if (!anyProvided) {
            return "FIREBASE_SERVICE_ACCOUNT_B64 is not set in the server environment.";
        }
        String json = serviceAccountJson();
        if (json == null || json.isBlank()) {
            return "FIREBASE_SERVICE_ACCOUNT_B64 could not be decoded as Base64 or JSON.";
        }
        String email = JsonUtil.val(json, "client_email");
        String pem = JsonUtil.val(json, "private_key");
        if (email.isBlank() || pem.isBlank()) {
            return "Service account JSON is missing client_email or private_key.";
        }
        if (!lastSyncError.isBlank()) {
            return lastSyncError;
        }
        return "Configured";
    }

    public static boolean isConfigured() {
        if (rtdbUrl() == null) return false;
        String json = serviceAccountJson();
        if (json == null || json.isBlank()) return false;
        return !JsonUtil.val(json, "client_email").isBlank() && !JsonUtil.val(json, "private_key").isBlank();
    }

    public static String lastError() {
        return lastSyncError;
    }

    public static boolean isLastLoadOk() {
        return lastLoadSuccess;
    }

    public static boolean isLastSaveOk() {
        return lastSaveSuccess;
    }

    private static synchronized void ensureKeyLoaded() throws Exception {
        if (cachedClientEmail != null && cachedPrivateKey != null) return;
        String json = serviceAccountJson();
        if (json == null) throw new IllegalStateException("Service account not configured");
        String email = JsonUtil.val(json, "client_email");
        String pem = JsonUtil.val(json, "private_key");
        if (email.isBlank() || pem.isBlank()) {
            throw new IllegalStateException("Invalid service account JSON");
        }
        String cleanPem = pem
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s+", "");
        byte[] der = Base64.getDecoder().decode(cleanPem);
        PrivateKey pk = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
        cachedClientEmail = email;
        cachedPrivateKey = pk;
    }

    private static String b64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static synchronized String accessToken() throws Exception {
        long now = Instant.now().getEpochSecond();
        if (cachedToken != null && now < tokenExpiryEpoch - 120) {
            return cachedToken;
        }
        ensureKeyLoaded();
        String header = b64Url("{\"alg\":\"RS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String claimsJson = "{"
                + "\"iss\":\"" + JsonUtil.escape(cachedClientEmail) + "\","
                + "\"scope\":\"https://www.googleapis.com/auth/firebase.database https://www.googleapis.com/auth/userinfo.email\","
                + "\"aud\":\"https://oauth2.googleapis.com/token\","
                + "\"iat\":" + now + ","
                + "\"exp\":" + (now + 3600)
                + "}";
        String claims = b64Url(claimsJson.getBytes(StandardCharsets.UTF_8));
        String signingInput = header + "." + claims;
        Signature sig = Signature.getInstance("SHA256withRSA");
        sig.initSign(cachedPrivateKey);
        sig.update(signingInput.getBytes(StandardCharsets.UTF_8));
        String assertion = signingInput + "." + b64Url(sig.sign());

        String form = "grant_type=" + URLEncoder.encode("urn:ietf:params:oauth:grant-type:jwt-bearer", StandardCharsets.UTF_8)
                + "&assertion=" + URLEncoder.encode(assertion, StandardCharsets.UTF_8);

        HttpURLConnection conn = (HttpURLConnection) new URL("https://oauth2.googleapis.com/token").openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(12000);
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        try (OutputStream os = conn.getOutputStream()) {
            os.write(form.getBytes(StandardCharsets.UTF_8));
        }
        int code = conn.getResponseCode();
        InputStream is = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
        String body = is == null ? "" : new String(is.readAllBytes(), StandardCharsets.UTF_8);
        conn.disconnect();
        if (code < 200 || code >= 300) {
            throw new IllegalStateException("OAuth token error " + code + ": " + body);
        }
        String tok = JsonUtil.val(body, "access_token");
        if (tok.isBlank()) throw new IllegalStateException("Missing access_token");
        cachedToken = tok;
        tokenExpiryEpoch = now + 3500;
        return tok;
    }

    public static List<String> loadLines() {
        if (!isConfigured()) return null;
        try {
            String tok = accessToken();
            String url = rtdbUrl() + "/smartcampus_store.json?access_token=" + URLEncoder.encode(tok, StandardCharsets.UTF_8);
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(15000);
            int code = conn.getResponseCode();
            InputStream is = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
            String body = is == null ? "" : new String(is.readAllBytes(), StandardCharsets.UTF_8);
            conn.disconnect();
            if (code < 200 || code >= 300 || body.isBlank() || "null".equals(body.trim())) {
                return null;
            }
            String payloadB64 = JsonUtil.val(body, "store_b64");
            if (payloadB64.isBlank()) return null;
            String rawText = new String(Base64.getDecoder().decode(payloadB64), StandardCharsets.UTF_8);
            if (rawText.isBlank()) return null;
            lastSyncError = "";
            lastLoadSuccess = true;
            return Arrays.asList(rawText.split("\n", -1));
        } catch (Exception ex) {
            lastSyncError = ex.getMessage() == null ? "Cloud load failed" : ex.getMessage();
            System.err.println("[CloudSyncStore] loadLines warning: " + lastSyncError);
            return null;
        }
    }

    public static void saveLines(List<String> lines) {
        if (!isConfigured() || lines == null) return;
        try {
            String tok = accessToken();
            String joined = String.join("\n", lines);
            String payloadB64 = Base64.getEncoder().encodeToString(joined.getBytes(StandardCharsets.UTF_8));
            String json = "{\"updated_at\":\"" + JsonUtil.escape(Instant.now().toString())
                    + "\",\"row_count\":" + lines.size()
                    + ",\"store_b64\":\"" + JsonUtil.escape(payloadB64) + "\"}";
            String url = rtdbUrl() + "/smartcampus_store.json?access_token=" + URLEncoder.encode(tok, StandardCharsets.UTF_8);
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("PUT");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(15000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            try (OutputStream os = conn.getOutputStream()) {
                os.write(json.getBytes(StandardCharsets.UTF_8));
            }
            int code = conn.getResponseCode();
            if (code >= 200 && code < 300) {
                lastSyncError = "";
                lastSaveSuccess = true;
            } else {
                lastSaveSuccess = false;
                InputStream err = conn.getErrorStream();
                lastSyncError = "HTTP " + code + (err == null ? "" : ": " + new String(err.readAllBytes(), StandardCharsets.UTF_8));
                System.err.println("[CloudSyncStore] saveLines warning: " + lastSyncError);
            }
            conn.disconnect();
        } catch (Exception ex) {
            lastSaveSuccess = false;
            lastSyncError = ex.getMessage() == null ? "Cloud save failed" : ex.getMessage();
            System.err.println("[CloudSyncStore] saveLines warning: " + lastSyncError);
        }
    }

    /**
     * Verifies real OAuth2 token acquisition + Firebase RTDB PUT & GET round-trip.
     */
    public static Map<String, String> testReadWrite() {
        Map<String, String> out = new LinkedHashMap<>();
        boolean configured = isConfigured();
        out.put("configured", String.valueOf(configured));
        out.put("rtdb_url", rtdbUrl() == null ? "" : rtdbUrl());
        if (!configured) {
            out.put("ok", "false");
            out.put("rtdb_roundtrip", "false");
            out.put("reason", diagnosticReason());
            out.put("message", diagnosticReason());
            return out;
        }
        try {
            String tok = accessToken();
            String probeId = UUID.randomUUID().toString();
            String writeUrl = rtdbUrl() + "/smartcampus_healthcheck.json?access_token=" + URLEncoder.encode(tok, StandardCharsets.UTF_8);
            String payload = "{\"probe\":\"" + probeId + "\",\"checked_at\":\"" + JsonUtil.escape(Instant.now().toString()) + "\"}";

            HttpURLConnection putConn = (HttpURLConnection) new URL(writeUrl).openConnection();
            putConn.setRequestMethod("PUT");
            putConn.setConnectTimeout(10000);
            putConn.setReadTimeout(12000);
            putConn.setDoOutput(true);
            putConn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            try (OutputStream os = putConn.getOutputStream()) {
                os.write(payload.getBytes(StandardCharsets.UTF_8));
            }
            int putCode = putConn.getResponseCode();
            String putErr = putCode >= 200 && putCode < 300 ? "" : new String(
                    (putConn.getErrorStream() != null ? putConn.getErrorStream() : InputStream.nullInputStream()).readAllBytes(),
                    StandardCharsets.UTF_8
            );
            putConn.disconnect();
            if (putCode < 200 || putCode >= 300) {
                throw new IllegalStateException("RTDB write failed (HTTP " + putCode + "): " + putErr);
            }

            HttpURLConnection getConn = (HttpURLConnection) new URL(writeUrl).openConnection();
            getConn.setRequestMethod("GET");
            getConn.setConnectTimeout(10000);
            getConn.setReadTimeout(12000);
            int getCode = getConn.getResponseCode();
            InputStream gis = getCode >= 200 && getCode < 300 ? getConn.getInputStream() : getConn.getErrorStream();
            String getBody = gis == null ? "" : new String(gis.readAllBytes(), StandardCharsets.UTF_8);
            getConn.disconnect();
            if (getCode < 200 || getCode >= 300 || !probeId.equals(JsonUtil.val(getBody, "probe"))) {
                throw new IllegalStateException("RTDB read verification mismatch (HTTP " + getCode + ")");
            }

            lastSyncError = "";
            out.put("ok", "true");
            out.put("rtdb_roundtrip", "true");
            out.put("reason", "Verified OAuth2 + RTDB write and read round-trip");
            out.put("message", "Firebase RTDB read/write verified successfully.");
            return out;
        } catch (Exception ex) {
            lastSyncError = ex.getMessage() == null ? "RTDB probe failed" : ex.getMessage();
            out.put("ok", "false");
            out.put("rtdb_roundtrip", "false");
            out.put("reason", lastSyncError);
            out.put("message", lastSyncError);
            return out;
        }
    }
}
