import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.common.BitMatrix;
import com.smartcampus.service.GateFaceService;
import com.smartcampus.service.GateFaceService.FaceException;
import com.sun.net.httpserver.HttpExchange;
import nu.pattern.OpenCV;
import org.opencv.core.Mat;
import org.opencv.core.MatOfByte;
import org.opencv.imgcodecs.Imgcodecs;
import org.opencv.videoio.VideoCapture;
import org.opencv.videoio.Videoio;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

final class GateModule {
    private static final String FACE_MODEL = "YuNet/SFace";
    private static final GateFaceService FACE_SERVICE = GateFaceService.instance();

    private GateModule() {
    }

    static void handle(HttpExchange exchange, String path) throws Exception {
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        try {
            switch (path) {
                case "/api/gate/status" -> status(exchange);
                case "/api/gate/me" -> profile(exchange);
                case "/api/gate/my-qr" -> myQr(exchange, false);
                case "/api/gate/my-qr.png" -> myQr(exchange, true);
                case "/api/gate/face/register" -> registerFace(exchange);
                case "/api/gate/face/profile" -> deleteFace(exchange);
                case "/api/gate/face/verify" -> verifyFace(exchange, false);
                case "/api/gate/history" -> history(exchange);
                case "/api/gate/entry" -> recordMovement(exchange, "ENTRY");
                case "/api/gate/exit" -> recordMovement(exchange, "EXIT");
                case "/api/gate/security/qr/verify" -> verifyQr(exchange);
                case "/api/gate/security/manual/lookup" -> manualLookup(exchange);
                case "/api/gate/security/recent-activity" -> recentActivity(exchange);
                case "/api/gate/security/cctv/status" -> cctvStatus(exchange);
                case "/api/gate/security/cctv/verify" -> verifyFace(exchange, true);
                case "/api/gate/admin/dashboard" -> adminDashboard(exchange);
                case "/api/gate/admin/gates" -> gates(exchange);
                case "/api/gate/admin/gates/toggle" -> toggleGate(exchange);
                case "/api/gate/admin/security" -> securityPersonnel(exchange);
                case "/api/gate/admin/security/toggle" -> togglePersonnel(exchange);
                case "/api/gate/admin/settings" -> settings(exchange);
                case "/api/gate/admin/reports" -> reports(exchange);
                case "/api/gate/admin/audit" -> auditLog(exchange);
                default -> SmartCampusServer.send(exchange, 404, SmartCampusServer.obj(
                        SmartCampusServer.m("error", "Unknown gate API route")));
            }
        } catch (RequestTooLargeException tooLarge) {
            SmartCampusServer.send(exchange, 413, error("Request body exceeds the 4 MB limit."));
        }
    }

    private static void status(HttpExchange exchange) throws IOException {
        if (!require(exchange, "STUDENT", "FACULTY", "SECURITY", "ADMIN")) return;
        String keyStatus = biometricKey() == null ? "missing" : "configured";
        String qrStatus = qrSecret() == null ? "missing" : "configured";
        String readiness = FACE_SERVICE.readiness();
        boolean faceEnabled = "configured".equals(keyStatus)
                && readiness.endsWith("ready.");
        SmartCampusServer.send(exchange, 200, SmartCampusServer.obj2(
                "face_enabled", String.valueOf(faceEnabled),
                "face_model", FACE_MODEL,
                "face_model_status", readiness,
                "biometric_key_status", keyStatus,
                "qr_status", qrStatus,
                "cctv_configured", String.valueOf(cctvUrl() != null),
                "automatic_face_access", "false",
                "liveness_policy", "Security personnel must observe the live person and confirm manually.",
                "consent_required", "true",
                "gates", SmartCampusServer.array(activeGates())));
    }

    private static void profile(HttpExchange exchange) throws IOException {
        Map<String, String> user = SmartCampusServer.session(exchange);
        if (user == null || !Set.of("STUDENT", "FACULTY").contains(user.get("role"))) {
            require(exchange, "STUDENT", "FACULTY");
            return;
        }
        Map<String, String> person = personForUser(user);
        if (person == null) {
            SmartCampusServer.send(exchange, 404, error("A matching student/faculty profile was not found."));
            return;
        }
        Map<String, String> face = faceProfile(user.get("username"));
        Map<String, String> response = publicPerson(person);
        response.put("face_registered", String.valueOf(face != null && isActive(face)));
        response.put("face_registered_at", face == null ? "" : face.getOrDefault("consent_at", ""));
        SmartCampusServer.send(exchange, 200, SmartCampusServer.obj(response));
    }

    private static void myQr(HttpExchange exchange, boolean png) throws Exception {
        if (!require(exchange, "STUDENT", "FACULTY")) return;
        if (!"GET".equals(exchange.getRequestMethod())) {
            SmartCampusServer.send(exchange, 405, error("Use GET."));
            return;
        }
        Map<String, String> user = SmartCampusServer.session(exchange);
        Map<String, String> person = personForUser(user);
        if (person == null) {
            SmartCampusServer.send(exchange, 404, error("A matching student/faculty profile was not found."));
            return;
        }
        String token;
        try {
            token = createQrToken(person.get("id"));
        } catch (IllegalStateException unavailable) {
            SmartCampusServer.send(exchange, 503, error(unavailable.getMessage()));
            return;
        }
        if (!png) {
            SmartCampusServer.send(exchange, 200, SmartCampusServer.obj(
                    SmartCampusServer.m("token", token, "campus_id", campusId(person))));
            return;
        }
        sendQrPng(exchange, token);
    }

    private static void registerFace(HttpExchange exchange) throws Exception {
        if (!require(exchange, "STUDENT", "FACULTY")) return;
        if (!"POST".equals(exchange.getRequestMethod())) {
            SmartCampusServer.send(exchange, 405, error("Use POST."));
            return;
        }
        if (!secureBiometricTransport(exchange)) {
            SmartCampusServer.send(exchange, 403, error("Face images are accepted only from localhost or over HTTPS."));
            return;
        }
        Map<String, String> user = SmartCampusServer.session(exchange);
        String body = readLimited(exchange);
        if (!jsonBoolean(body, "consent")) {
            SmartCampusServer.send(exchange, 400, error("Voluntary biometric consent is required."));
            return;
        }
        String photo = SmartCampusServer.val(body, "photo");
        Map<String, String> person = personForUser(user);
        if (person == null) {
            SmartCampusServer.send(exchange, 404, error("A matching student/faculty profile was not found."));
            return;
        }
        byte[] key = biometricKey();
        if (key == null) {
            SmartCampusServer.send(exchange, 503, error("Biometric enrollment is disabled. Configure SMARTCAMPUS_BIOMETRIC_KEY."));
            return;
        }
        float[] embedding;
        try {
            embedding = FACE_SERVICE.embedding(decodePhoto(photo));
        } catch (IllegalArgumentException invalid) {
            SmartCampusServer.send(exchange, 400, error("The captured photo is not valid base64 image data."));
            return;
        } catch (FaceException failure) {
            int code = failure.getMessage().contains("model") || failure.getMessage().contains("OpenCV")
                    ? 503 : 422;
            SmartCampusServer.send(exchange, code, error(failure.getMessage()));
            return;
        }
        double threshold = cosineThreshold();
        for (Map<String, String> existing : SmartCampusServer.tables.getOrDefault("face_profiles", List.of())) {
            if (!isActive(existing) || user.get("username").equals(existing.get("username"))) continue;
            float[] stored = decryptTemplate(existing, key);
            double similarity = FACE_SERVICE.cosineSimilarity(embedding, stored);
            if (similarity >= threshold) {
                SmartCampusServer.send(exchange, 409, error("This face appears linked to another account. Ask security to review it; do not create a duplicate."));
                return;
            }
        }
        String encrypted = encryptTemplate(embedding, user, key);
        synchronized (SmartCampusServer.LOCK) {
            Map<String, String> existing = faceProfile(user.get("username"));
            if (existing == null) {
                existing = SmartCampusServer.m("username", user.get("username"),
                        "person_id", person.get("id"), "role", user.get("role"));
                SmartCampusServer.add("face_profiles", existing);
            }
            existing.put("template", encrypted);
            existing.put("active", "true");
            existing.put("consent", "true");
            existing.put("consent_at", LocalDateTime.now().toString());
            existing.put("model", FACE_MODEL);
            existing.put("updated_at", LocalDateTime.now().toString());
            audit("FACE_REGISTERED", user.get("username"), "", person.get("id"));
            SmartCampusServer.save();
        }
        SmartCampusServer.send(exchange, 201, SmartCampusServer.obj(
                SmartCampusServer.m("ok", "true", "status", "REGISTERED",
                        "registered_at", LocalDateTime.now().toString())));
    }

    private static void deleteFace(HttpExchange exchange) throws Exception {
        if (!"DELETE".equals(exchange.getRequestMethod())) {
            SmartCampusServer.send(exchange, 405, error("Use DELETE."));
            return;
        }
        Map<String, String> user = SmartCampusServer.session(exchange);
        if (user == null) {
            require(exchange, "STUDENT", "FACULTY", "ADMIN");
            return;
        }
        String username = user.get("username");
        String personId = "";
        if ("ADMIN".equals(user.get("role"))) {
            String requested = SmartCampusServer.param(exchange, "campus_id");
            Map<String, String> target = personByCampusId(requested);
            if (target == null) {
                SmartCampusServer.send(exchange, 404, error("Student/faculty profile was not found."));
                return;
            }
            personId = target.get("id");
            username = accountUsername(target);
            if (username.isBlank()) {
                SmartCampusServer.send(exchange, 404, error("No login account is linked to that profile."));
                return;
            }
        } else if (!Set.of("STUDENT", "FACULTY").contains(user.get("role"))) {
            require(exchange, "STUDENT", "FACULTY", "ADMIN");
            return;
        } else {
            Map<String, String> person = personForUser(user);
            if (person == null) {
                SmartCampusServer.send(exchange, 404, error("Student/faculty profile was not found."));
                return;
            }
            personId = person.get("id");
        }
        final String targetUsername = username;
        synchronized (SmartCampusServer.LOCK) {
            SmartCampusServer.tables.computeIfAbsent("face_profiles", key -> new ArrayList<>())
                    .removeIf(row -> targetUsername.equals(row.get("username")));
            audit("FACE_DELETED", user.get("username"), "", personId);
            SmartCampusServer.save();
        }
        SmartCampusServer.send(exchange, 200, SmartCampusServer.obj(
                SmartCampusServer.m("ok", "true", "status", "DELETED")));
    }

    private static void verifyFace(HttpExchange exchange, boolean fromCctv) throws Exception {
        if (!"POST".equals(exchange.getRequestMethod())) {
            SmartCampusServer.send(exchange, 405, error("Use POST."));
            return;
        }
        Map<String, String> operator = SmartCampusServer.session(exchange);
        if (operator == null || !Set.of("SECURITY", "ADMIN").contains(operator.get("role"))) {
            require(exchange, "SECURITY", "ADMIN");
            return;
        }
        if (!fromCctv && !secureBiometricTransport(exchange)) {
            SmartCampusServer.send(exchange, 403, error("Face images are accepted only from localhost or over HTTPS."));
            return;
        }
        String body = readLimited(exchange);
        String gateId = SmartCampusServer.val(body, "gate_id");
        String direction = normalizeDirection(SmartCampusServer.val(body, "direction"));
        if (direction.isBlank()) {
            SmartCampusServer.send(exchange, 400, error("Direction must be ENTRY or EXIT."));
            return;
        }
        Map<String, String> gate = requireActiveGate(exchange, operator, gateId);
        if (gate == null) return;
        byte[] key = biometricKey();
        if (key == null) {
            SmartCampusServer.send(exchange, 503, error("Face verification is disabled. Configure SMARTCAMPUS_BIOMETRIC_KEY."));
            return;
        }
        byte[] imageBytes;
        if (fromCctv) {
            imageBytes = captureCctvFrame();
            if (imageBytes == null) {
                SmartCampusServer.send(exchange, 503, error("The configured CCTV stream is unavailable or unsupported."));
                return;
            }
        } else {
            try {
                imageBytes = decodePhoto(SmartCampusServer.val(body, "photo"));
            } catch (IllegalArgumentException invalid) {
                SmartCampusServer.send(exchange, 400, error("The captured photo is not valid base64 image data."));
                return;
            }
        }
        float[] query;
        try {
            query = FACE_SERVICE.embedding(imageBytes);
        } catch (FaceException failure) {
            if (failure.getMessage().contains("model") || failure.getMessage().contains("OpenCV")) {
                SmartCampusServer.send(exchange, 503, error(failure.getMessage()));
                return;
            }
            Map<String, String> result = addVerification(operator, gate, direction,
                    "", "UNVERIFIED", "", 0, "No single usable face was detected.");
            SmartCampusServer.send(exchange, 200, SmartCampusServer.obj(result));
            return;
        }

        String candidateId = "";
        double best = -1;
        double second = -1;
        for (Map<String, String> face : SmartCampusServer.tables.getOrDefault("face_profiles", List.of())) {
            if (!isActive(face)) continue;
            float[] stored = decryptTemplate(face, key);
            double score = FACE_SERVICE.cosineSimilarity(query, stored);
            if (score > best) {
                second = best;
                best = score;
                candidateId = face.getOrDefault("person_id", "");
            } else if (score > second) {
                second = score;
            }
        }
        double threshold = cosineThreshold();
        String verificationStatus;
        String reason;
        Map<String, String> candidate = null;
        if (best < threshold || candidateId.isBlank()) {
            verificationStatus = "UNVERIFIED";
            reason = "No enrolled face met the configured confidence threshold.";
            candidateId = "";
        } else if (second >= 0 && best - second < 0.06) {
            verificationStatus = "UNCERTAIN";
            reason = "More than one enrolled face is too similar for a safe automatic selection.";
            candidateId = "";
        } else {
            verificationStatus = "MANUAL_REVIEW";
            reason = "Face match requires an on-site liveness and identity check by security.";
            candidate = personById(candidateId);
        }
        Map<String, String> result = addVerification(operator, gate, direction,
                candidateId, verificationStatus, reason, best, fromCctv ? "CCTV" : "WEBCAM");
        if (candidate != null) {
            result.putAll(publicPerson(candidate));
        }
        result.put("confidence", String.format(Locale.ROOT, "%.3f", best));
        result.put("threshold", String.format(Locale.ROOT, "%.3f", threshold));
        result.put("liveness_status", "HUMAN_REVIEW_REQUIRED");
        SmartCampusServer.send(exchange, 200, SmartCampusServer.obj(result));
    }

    private static Map<String, String> addVerification(Map<String, String> operator,
            Map<String, String> gate, String direction, String personId, String status,
            String reason, double confidence, String method) throws Exception {
        Map<String, String> person = personId.isBlank() ? null : personById(personId);
        Map<String, String> verification = SmartCampusServer.m(
                "verification_id", UUID.randomUUID().toString(),
                "person_id", personId,
                "username", person == null ? "" : accountUsername(person),
                "name", person == null ? "" : person.getOrDefault("name", ""),
                "role", person == null ? "" : roleForPerson(person),
                "department", person == null ? "" : department(person),
                "gate_id", gate.get("id"),
                "gate_number", gate.get("gate_number"),
                "direction", direction,
                "method", method,
                "status", status,
                "reason", reason,
                "confidence", String.format(Locale.ROOT, "%.4f", confidence),
                "created_at", LocalDateTime.now().toString(),
                "expires_at", LocalDateTime.now().plusMinutes(2).toString(),
                "created_by", operator.get("username"));
        synchronized (SmartCampusServer.LOCK) {
            SmartCampusServer.add("gate_verifications", verification);
            audit("FACE_" + status, operator.get("username"), gate.get("id"), personId);
            SmartCampusServer.save();
        }
        Map<String, String> response = SmartCampusServer.m(
                "verification_id", verification.get("verification_id"),
                "status", status,
                "reason", reason);
        return response;
    }

    private static void verifyQr(HttpExchange exchange) throws Exception {
        if (!"POST".equals(exchange.getRequestMethod())) {
            SmartCampusServer.send(exchange, 405, error("Use POST."));
            return;
        }
        Map<String, String> operator = SmartCampusServer.session(exchange);
        if (operator == null || !Set.of("SECURITY", "ADMIN").contains(operator.get("role"))) {
            require(exchange, "SECURITY", "ADMIN");
            return;
        }
        String body = readLimited(exchange);
        String gateId = SmartCampusServer.val(body, "gate_id");
        String direction = normalizeDirection(SmartCampusServer.val(body, "direction"));
        Map<String, String> gate = requireActiveGate(exchange, operator, gateId);
        if (gate == null) return;
        if (direction.isBlank()) {
            SmartCampusServer.send(exchange, 400, error("Direction must be ENTRY or EXIT."));
            return;
        }
        String token = SmartCampusServer.val(body, "token");
        String personId = validateQrToken(token);
        Map<String, String> person = personById(personId);
        if (person == null || accountUsername(person).isBlank()) {
            addVerification(operator, gate, direction, "", "UNVERIFIED",
                    "QR identity is invalid or inactive.", 0, "QR");
            SmartCampusServer.send(exchange, 200, SmartCampusServer.obj(
                    SmartCampusServer.m("status", "UNVERIFIED",
                            "reason", "QR identity is invalid or inactive.")));
            return;
        }
        Map<String, String> result = addVerification(operator, gate, direction,
                personId, "QR_VALIDATED", "Valid signed campus QR; operator confirmation is still required.", 1, "QR");
        result.putAll(publicPerson(person));
        SmartCampusServer.send(exchange, 200, SmartCampusServer.obj(result));
    }

    private static void manualLookup(HttpExchange exchange) throws Exception {
        if (!"POST".equals(exchange.getRequestMethod())) {
            SmartCampusServer.send(exchange, 405, error("Use POST."));
            return;
        }
        Map<String, String> operator = SmartCampusServer.session(exchange);
        if (operator == null || !Set.of("SECURITY", "ADMIN").contains(operator.get("role"))) {
            require(exchange, "SECURITY", "ADMIN");
            return;
        }
        String body = readLimited(exchange);
        String gateId = SmartCampusServer.val(body, "gate_id");
        String direction = normalizeDirection(SmartCampusServer.val(body, "direction"));
        Map<String, String> gate = requireActiveGate(exchange, operator, gateId);
        if (gate == null) return;
        if (direction.isBlank()) {
            SmartCampusServer.send(exchange, 400, error("Direction must be ENTRY or EXIT."));
            return;
        }
        Map<String, String> person = personByCampusId(SmartCampusServer.val(body, "campus_id"));
        if (person == null || accountUsername(person).isBlank()) {
            addVerification(operator, gate, direction, "", "UNVERIFIED",
                    "Manual identity was not found.", 0, "MANUAL");
            SmartCampusServer.send(exchange, 200, SmartCampusServer.obj(
                    SmartCampusServer.m("status", "UNVERIFIED", "reason", "No matching active campus ID was found.")));
            return;
        }
        Map<String, String> result = addVerification(operator, gate, direction, person.get("id"),
                "MANUAL_REVIEW", "Security must visually compare the person with their campus ID.", 0, "MANUAL");
        result.putAll(publicPerson(person));
        SmartCampusServer.send(exchange, 200, SmartCampusServer.obj(result));
    }

    private static void recordMovement(HttpExchange exchange, String direction) throws Exception {
        if (!"POST".equals(exchange.getRequestMethod())) {
            SmartCampusServer.send(exchange, 405, error("Use POST."));
            return;
        }
        Map<String, String> operator = SmartCampusServer.session(exchange);
        if (operator == null || !Set.of("SECURITY", "ADMIN").contains(operator.get("role"))) {
            require(exchange, "SECURITY", "ADMIN");
            return;
        }
        String body = readLimited(exchange);
        String gateId = SmartCampusServer.val(body, "gate_id");
        Map<String, String> gate = requireActiveGate(exchange, operator, gateId);
        if (gate == null) return;
        if (!jsonBoolean(body, "operator_confirmed")) {
            SmartCampusServer.send(exchange, 400, error("Security must confirm identity and observe the live person before recording access."));
            return;
        }
        String verificationId = SmartCampusServer.val(body, "verification_id");
        Map<String, String> verification = findBy("gate_verifications", "verification_id", verificationId);
        if (verification == null || !gateId.equals(verification.get("gate_id"))
                || !direction.equals(verification.get("direction"))
                || !Set.of("MANUAL_REVIEW", "QR_VALIDATED").contains(verification.get("status"))
                || !validVerificationWindow(verification)) {
            SmartCampusServer.send(exchange, 409, error("Verification is missing, expired, already used, or does not match this gate and direction."));
            return;
        }
        Map<String, String> person = personById(verification.get("person_id"));
        if (person == null || accountUsername(person).isBlank()) {
            SmartCampusServer.send(exchange, 409, error("The linked campus account is no longer active."));
            return;
        }
        int duplicateSeconds = integerConfig("duplicate_seconds", 30, 1, 300);
        if (hasRecentMovement(person.get("id"), direction, duplicateSeconds)) {
            SmartCampusServer.send(exchange, 409, error("A duplicate " + direction.toLowerCase(Locale.ROOT)
                    + " scan was recorded within the configured interval."));
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        Map<String, String> record = SmartCampusServer.m(
                "person_id", person.get("id"),
                "campus_id", campusId(person),
                "name", person.getOrDefault("name", ""),
                "role", roleForPerson(person),
                "department", department(person),
                "gate_id", gate.get("id"),
                "gate_number", gate.get("gate_number"),
                "direction", direction,
                "date", now.toLocalDate().toString(),
                "time", now.toLocalTime().withNano(0).toString(),
                "verification_method", verification.get("method"),
                "verification_status", "VERIFIED",
                "liveness_status", "HUMAN_OBSERVED",
                "verified_by", operator.get("username"),
                "created_at", now.toString());
        synchronized (SmartCampusServer.LOCK) {
            SmartCampusServer.add(direction.equals("ENTRY") ? "gate_entries" : "gate_exits", record);
            verification.put("status", "VERIFIED");
            verification.put("verified_at", now.toString());
            verification.put("verified_by", operator.get("username"));
            audit("GATE_" + direction, operator.get("username"), gate.get("id"), person.get("id"));
            purgeExpiredEvents(now.toLocalDate());
            SmartCampusServer.save();
        }
        SmartCampusServer.send(exchange, 201, SmartCampusServer.obj(
                SmartCampusServer.m("ok", "true", "status", "VERIFIED",
                        "direction", direction, "campus_id", record.get("campus_id"),
                        "name", record.get("name"), "gate_number", record.get("gate_number"),
                        "date", record.get("date"), "time", record.get("time"))));
    }

    private static void history(HttpExchange exchange) throws IOException {
        Map<String, String> user = SmartCampusServer.session(exchange);
        if (user == null || !Set.of("STUDENT", "FACULTY", "SECURITY", "ADMIN").contains(user.get("role"))) {
            require(exchange, "STUDENT", "FACULTY", "SECURITY", "ADMIN");
            return;
        }
        List<Map<String, String>> rows = allMovements();
        if ("STUDENT".equals(user.get("role")) || "FACULTY".equals(user.get("role"))) {
            Map<String, String> person = personForUser(user);
            if (person == null) {
                SmartCampusServer.send(exchange, 200, "[]");
                return;
            }
            rows.removeIf(row -> !person.get("id").equals(row.get("person_id")));
        } else if ("SECURITY".equals(user.get("role"))) {
            rows.removeIf(row -> !personAssignedToGate(user.get("username"), row.get("gate_id")));
        } else {
            String requested = SmartCampusServer.param(exchange, "campus_id");
            if (!requested.isBlank()) rows.removeIf(row -> !requested.equals(row.get("campus_id")));
        }
        rows.sort(Comparator.comparing((Map<String, String> row) -> row.getOrDefault("created_at", "")).reversed());
        SmartCampusServer.send(exchange, 200, SmartCampusServer.array(rows));
    }

    private static void recentActivity(HttpExchange exchange) throws IOException {
        Map<String, String> user = SmartCampusServer.session(exchange);
        if (user == null || !Set.of("SECURITY", "ADMIN").contains(user.get("role"))) {
            require(exchange, "SECURITY", "ADMIN");
            return;
        }
        List<Map<String, String>> rows = allMovements();
        List<Map<String, String>> attempts = new ArrayList<>(SmartCampusServer.tables.getOrDefault("gate_verifications", List.of()));
        if ("SECURITY".equals(user.get("role"))) {
            rows.removeIf(row -> !personAssignedToGate(user.get("username"), row.get("gate_id")));
            attempts.removeIf(row -> !personAssignedToGate(user.get("username"), row.get("gate_id")));
        }
        rows.sort(Comparator.comparing((Map<String, String> row) -> row.getOrDefault("created_at", "")).reversed());
        attempts.sort(Comparator.comparing((Map<String, String> row) -> row.getOrDefault("created_at", "")).reversed());
        Map<String, String> response = new LinkedHashMap<>();
        response.put("entries", SmartCampusServer.array(limit(rows.stream()
                .filter(row -> "ENTRY".equals(row.get("direction"))).toList(), 50)));
        response.put("exits", SmartCampusServer.array(limit(rows.stream()
                .filter(row -> "EXIT".equals(row.get("direction"))).toList(), 50)));
        response.put("alerts", SmartCampusServer.array(limit(attempts.stream()
                .filter(row -> Set.of("UNVERIFIED", "UNCERTAIN", "MANUAL_REVIEW").contains(row.get("status")))
                .toList(), 50)));
        SmartCampusServer.send(exchange, 200, SmartCampusServer.obj2(
                "entries", response.get("entries"), "exits", response.get("exits"),
                "alerts", response.get("alerts")));
    }

    private static void cctvStatus(HttpExchange exchange) throws IOException {
        if (!require(exchange, "SECURITY", "ADMIN")) return;
        String url = cctvUrl();
        SmartCampusServer.send(exchange, 200, SmartCampusServer.obj(
                SmartCampusServer.m("configured", String.valueOf(url != null),
                        "message", url == null
                                ? "Set SMARTCAMPUS_CCTV_RTSP_URL on the backend to enable server-side snapshots."
                                : "A backend-only stream is configured. Credentials are not sent to the browser.")));
    }

    private static byte[] captureCctvFrame() {
        String stream = cctvUrl();
        if (stream == null) return null;
        VideoCapture capture = null;
        Mat frame = new Mat();
        MatOfByte encoded = new MatOfByte();
        try {
            OpenCV.loadLocally();
            capture = new VideoCapture();
            capture.set(Videoio.CAP_PROP_OPEN_TIMEOUT_MSEC, 5000);
            capture.set(Videoio.CAP_PROP_READ_TIMEOUT_MSEC, 5000);
            if (!capture.open(stream) || !capture.read(frame) || frame.empty()) return null;
            if (!Imgcodecs.imencode(".jpg", frame, encoded)) return null;
            return encoded.toArray();
        } catch (RuntimeException | LinkageError unavailable) {
            return null;
        } finally {
            if (capture != null) capture.release();
            frame.release();
            encoded.release();
        }
    }

    private static void adminDashboard(HttpExchange exchange) throws IOException {
        if (!require(exchange, "ADMIN")) return;
        String today = LocalDate.now().toString();
        List<Map<String, String>> movements = allMovements();
        long entriesToday = movements.stream().filter(row -> "ENTRY".equals(row.get("direction"))
                && today.equals(row.get("date"))).count();
        long exitsToday = movements.stream().filter(row -> "EXIT".equals(row.get("direction"))
                && today.equals(row.get("date"))).count();
        long failedToday = SmartCampusServer.tables.getOrDefault("gate_verifications", List.of()).stream()
                .filter(row -> today.equals(datePart(row.get("created_at")))
                        && Set.of("UNVERIFIED", "UNCERTAIN").contains(row.get("status"))).count();
        List<Map<String, String>> byGate = new ArrayList<>();
        for (Map<String, String> gate : SmartCampusServer.tables.getOrDefault("gates", List.of())) {
            long gateEntries = movements.stream().filter(row -> gate.get("id").equals(row.get("gate_id"))
                    && "ENTRY".equals(row.get("direction")) && today.equals(row.get("date"))).count();
            long gateExits = movements.stream().filter(row -> gate.get("id").equals(row.get("gate_id"))
                    && "EXIT".equals(row.get("direction")) && today.equals(row.get("date"))).count();
            byGate.add(SmartCampusServer.m("gate_number", gate.get("gate_number"),
                    "name", gate.get("name"), "active", gate.getOrDefault("active", "true"),
                    "entries_today", String.valueOf(gateEntries), "exits_today", String.valueOf(gateExits)));
        }
        SmartCampusServer.send(exchange, 200, SmartCampusServer.obj2(
                "entries_today", String.valueOf(entriesToday),
                "exits_today", String.valueOf(exitsToday),
                "failed_attempts_today", String.valueOf(failedToday),
                "gates", SmartCampusServer.array(byGate),
                "security_personnel", SmartCampusServer.array(publicPersonnel()),
                "face_model_status", FACE_SERVICE.readiness(),
                "face_access_automated", "false"));
    }

    private static void gates(HttpExchange exchange) throws Exception {
        if (!"GET".equals(exchange.getRequestMethod()) && !"POST".equals(exchange.getRequestMethod())) {
            SmartCampusServer.send(exchange, 405, error("Use GET or POST."));
            return;
        }
        if (!require(exchange, "ADMIN")) return;
        if ("GET".equals(exchange.getRequestMethod())) {
            SmartCampusServer.send(exchange, 200,
                    SmartCampusServer.array(SmartCampusServer.tables.getOrDefault("gates", List.of())));
            return;
        }
        String body = readLimited(exchange);
        String number = SmartCampusServer.val(body, "gate_number").trim().toUpperCase(Locale.ROOT);
        String name = SmartCampusServer.val(body, "name").trim();
        String location = SmartCampusServer.val(body, "location").trim();
        if (number.isBlank() || number.length() > 20 || name.isBlank() || name.length() > 80
                || location.length() > 120) {
            SmartCampusServer.send(exchange, 400, error("Provide a gate number (20 characters max), name (80 max), and location (120 max)."));
            return;
        }
        if (SmartCampusServer.tables.getOrDefault("gates", List.of()).stream()
                .anyMatch(gate -> number.equalsIgnoreCase(gate.get("gate_number")))) {
            SmartCampusServer.send(exchange, 409, error("That gate number is already in use."));
            return;
        }
        Map<String, String> gate = SmartCampusServer.m("gate_number", number, "name", name,
                "location", location, "active", "true", "created_at", LocalDateTime.now().toString());
        synchronized (SmartCampusServer.LOCK) {
            SmartCampusServer.add("gates", gate);
            audit("GATE_CREATED", SmartCampusServer.session(exchange).get("username"), gate.get("id"), "");
            SmartCampusServer.save();
        }
        SmartCampusServer.send(exchange, 201, SmartCampusServer.obj(gate));
    }

    private static void toggleGate(HttpExchange exchange) throws Exception {
        if (!"POST".equals(exchange.getRequestMethod())) {
            SmartCampusServer.send(exchange, 405, error("Use POST."));
            return;
        }
        if (!require(exchange, "ADMIN")) return;
        String body = readLimited(exchange);
        Map<String, String> gate = findBy("gates", "id", SmartCampusServer.val(body, "gate_id"));
        if (gate == null) {
            SmartCampusServer.send(exchange, 404, error("Gate was not found."));
            return;
        }
        gate.put("active", String.valueOf(!isActive(gate)));
        gate.put("updated_at", LocalDateTime.now().toString());
        synchronized (SmartCampusServer.LOCK) {
            audit("GATE_TOGGLED_" + gate.get("active"), SmartCampusServer.session(exchange).get("username"), gate.get("id"), "");
            SmartCampusServer.save();
        }
        SmartCampusServer.send(exchange, 200, SmartCampusServer.obj(gate));
    }

    private static void securityPersonnel(HttpExchange exchange) throws Exception {
        if (!"GET".equals(exchange.getRequestMethod()) && !"POST".equals(exchange.getRequestMethod())) {
            SmartCampusServer.send(exchange, 405, error("Use GET or POST."));
            return;
        }
        if (!require(exchange, "ADMIN")) return;
        if ("GET".equals(exchange.getRequestMethod())) {
            SmartCampusServer.send(exchange, 200, SmartCampusServer.array(publicPersonnel()));
            return;
        }
        String body = readLimited(exchange);
        String username = SmartCampusServer.val(body, "username").trim();
        String name = SmartCampusServer.val(body, "name").trim();
        String password = SmartCampusServer.val(body, "password");
        String gateId = SmartCampusServer.val(body, "gate_id");
        Map<String, String> gate = findBy("gates", "id", gateId);
        if (username.length() < 3 || username.length() > 40 || name.isBlank() || name.length() > 100
                || password.length() < 12 || password.length() > 128 || gate == null) {
            SmartCampusServer.send(exchange, 400, error("Provide a username, name, password of 12+ characters, and an existing gate."));
            return;
        }
        if (SmartCampusServer.tables.getOrDefault("users", List.of()).stream()
                .anyMatch(account -> username.equalsIgnoreCase(account.get("username")))) {
            SmartCampusServer.send(exchange, 409, error("That username is already in use."));
            return;
        }
        Map<String, String> account = SmartCampusServer.m("username", username, "password",
                SmartCampusServer.hashPassword(password), "role", "SECURITY", "name", name, "active", "true");
        Map<String, String> assignment = SmartCampusServer.m("username", username,
                "gate_id", gateId, "active", "true", "created_at", LocalDateTime.now().toString());
        synchronized (SmartCampusServer.LOCK) {
            SmartCampusServer.add("users", account);
            SmartCampusServer.add("gate_personnel", assignment);
            audit("SECURITY_PERSONNEL_CREATED", SmartCampusServer.session(exchange).get("username"), gateId, account.get("id"));
            SmartCampusServer.save();
        }
        SmartCampusServer.send(exchange, 201, SmartCampusServer.obj(
                SmartCampusServer.m("username", username, "name", name,
                        "gate_number", gate.get("gate_number"), "active", "true")));
    }

    private static void togglePersonnel(HttpExchange exchange) throws Exception {
        if (!"POST".equals(exchange.getRequestMethod())) {
            SmartCampusServer.send(exchange, 405, error("Use POST."));
            return;
        }
        if (!require(exchange, "ADMIN")) return;
        String username = SmartCampusServer.val(readLimited(exchange), "username").trim();
        Map<String, String> account = findBy("users", "username", username);
        if (account == null || !"SECURITY".equals(account.get("role"))) {
            SmartCampusServer.send(exchange, 404, error("Security account was not found."));
            return;
        }
        account.put("active", String.valueOf(!isActive(account)));
        for (Map<String, String> assignment : SmartCampusServer.tables.getOrDefault("gate_personnel", List.of())) {
            if (username.equals(assignment.get("username"))) assignment.put("active", account.get("active"));
        }
        synchronized (SmartCampusServer.LOCK) {
            audit("SECURITY_PERSONNEL_TOGGLED_" + account.get("active"),
                    SmartCampusServer.session(exchange).get("username"), "", account.get("id"));
            SmartCampusServer.save();
        }
        SmartCampusServer.send(exchange, 200, SmartCampusServer.obj(
                SmartCampusServer.m("username", username, "active", account.get("active"))));
    }

    private static void settings(HttpExchange exchange) throws Exception {
        if (!"GET".equals(exchange.getRequestMethod()) && !"POST".equals(exchange.getRequestMethod())) {
            SmartCampusServer.send(exchange, 405, error("Use GET or POST."));
            return;
        }
        if (!require(exchange, "ADMIN")) return;
        Map<String, String> config = SmartCampusServer.tables.getOrDefault("gate_config", List.of()).get(0);
        if ("GET".equals(exchange.getRequestMethod())) {
            SmartCampusServer.send(exchange, 200, SmartCampusServer.obj(config));
            return;
        }
        String body = readLimited(exchange);
        try {
            double threshold = Double.parseDouble(SmartCampusServer.val(body, "cosine_threshold"));
            int duplicateSeconds = Integer.parseInt(SmartCampusServer.val(body, "duplicate_seconds"));
            int retentionDays = Integer.parseInt(SmartCampusServer.val(body, "retention_days"));
            if (threshold < 0.50 || threshold > 0.95
                    || duplicateSeconds < 1 || duplicateSeconds > 300
                    || retentionDays < 7 || retentionDays > 3650) {
                throw new NumberFormatException();
            }
            config.put("cosine_threshold", String.format(Locale.ROOT, "%.3f", threshold));
            config.put("duplicate_seconds", String.valueOf(duplicateSeconds));
            config.put("retention_days", String.valueOf(retentionDays));
            config.put("access_enabled", Boolean.toString(jsonBoolean(body, "access_enabled")));
        } catch (NumberFormatException invalid) {
            SmartCampusServer.send(exchange, 400, error("Threshold must be 0.50–0.95, duplicate interval 1–300 seconds, and retention 7–3650 days."));
            return;
        }
        synchronized (SmartCampusServer.LOCK) {
            audit("GATE_SETTINGS_UPDATED", SmartCampusServer.session(exchange).get("username"), "", "");
            SmartCampusServer.save();
        }
        SmartCampusServer.send(exchange, 200, SmartCampusServer.obj(config));
    }

    private static void reports(HttpExchange exchange) throws IOException {
        if (!"GET".equals(exchange.getRequestMethod())) {
            SmartCampusServer.send(exchange, 405, error("Use GET."));
            return;
        }
        if (!require(exchange, "ADMIN")) return;
        String period = SmartCampusServer.param(exchange, "period").toLowerCase(Locale.ROOT);
        LocalDate end = LocalDate.now();
        LocalDate start = switch (period) {
            case "daily" -> end;
            case "weekly" -> end.minusDays(6);
            case "monthly" -> end.minusDays(29);
            default -> null;
        };
        if (start == null) {
            SmartCampusServer.send(exchange, 400, error("Period must be daily, weekly, or monthly."));
            return;
        }
        StringBuilder csv = new StringBuilder("campus_id,name,role,department,gate_number,direction,date,time,verification_method,verification_status,verified_by\n");
        for (Map<String, String> row : allMovements()) {
            LocalDate date;
            try {
                date = LocalDate.parse(row.getOrDefault("date", ""));
            } catch (DateTimeParseException invalid) {
                continue;
            }
            if (date.isBefore(start) || date.isAfter(end)) continue;
            csv.append(csv(row.get("campus_id"))).append(',').append(csv(row.get("name"))).append(',')
                    .append(csv(row.get("role"))).append(',').append(csv(row.get("department"))).append(',')
                    .append(csv(row.get("gate_number"))).append(',').append(csv(row.get("direction"))).append(',')
                    .append(csv(row.get("date"))).append(',').append(csv(row.get("time"))).append(',')
                    .append(csv(row.get("verification_method"))).append(',').append(csv(row.get("verification_status")))
                    .append(',').append(csv(row.get("verified_by"))).append('\n');
        }
        byte[] bytes = csv.toString().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/csv; charset=utf-8");
        exchange.getResponseHeaders().set("Content-Disposition",
                "attachment; filename=\"gate-" + period + "-report.csv\"");
        exchange.sendResponseHeaders(200, bytes.length);
        try (var output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }

    private static void auditLog(HttpExchange exchange) throws IOException {
        if (!require(exchange, "ADMIN")) return;
        List<Map<String, String>> rows = new ArrayList<>(SmartCampusServer.tables.getOrDefault("gate_audit_logs", List.of()));
        rows.sort(Comparator.comparing((Map<String, String> row) -> row.getOrDefault("created_at", "")).reversed());
        SmartCampusServer.send(exchange, 200, SmartCampusServer.array(limit(rows, 200)));
    }

    private static Map<String, String> requireActiveGate(HttpExchange exchange,
            Map<String, String> operator, String gateId) throws IOException {
        if (!"true".equalsIgnoreCase(SmartCampusServer.tables.getOrDefault("gate_config", List.of())
                .get(0).getOrDefault("access_enabled", "true"))) {
            SmartCampusServer.send(exchange, 423, error("Gate access is deactivated by an administrator."));
            return null;
        }
        Map<String, String> gate = findBy("gates", "id", gateId);
        if (gate == null || !isActive(gate)) {
            SmartCampusServer.send(exchange, 404, error("Gate does not exist or is inactive."));
            return null;
        }
        if ("SECURITY".equals(operator.get("role"))
                && !personAssignedToGate(operator.get("username"), gateId)) {
            SmartCampusServer.send(exchange, 403, error("You are not assigned to this gate."));
            return null;
        }
        return gate;
    }

    private static boolean require(HttpExchange exchange, String... roles) throws IOException {
        Map<String, String> user = SmartCampusServer.session(exchange);
        if (user == null) {
            SmartCampusServer.send(exchange, 401, error("Sign in to access the gate system."));
            return false;
        }
        if (!Set.of(roles).contains(user.get("role"))) {
            SmartCampusServer.send(exchange, 403, error("Your account is not authorized for this gate operation."));
            return false;
        }
        return true;
    }

    private static boolean secureBiometricTransport(HttpExchange exchange) {
        if (exchange instanceof com.sun.net.httpserver.HttpsExchange) return true;
        InetAddress address = exchange.getRemoteAddress().getAddress();
        return address != null && address.isLoopbackAddress();
    }

    private static boolean jsonBoolean(String body, String key) {
        String expression = "\"" + java.util.regex.Pattern.quote(key) + "\"\\s*:\\s*(true|false)";
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile(expression, java.util.regex.Pattern.CASE_INSENSITIVE)
                .matcher(body);
        if (matcher.find()) return "true".equalsIgnoreCase(matcher.group(1));
        return "true".equalsIgnoreCase(SmartCampusServer.val(body, key));
    }

    private static byte[] decodePhoto(String photo) {
        if (photo == null || photo.isBlank()) throw new IllegalArgumentException("Photo is required.");
        int comma = photo.indexOf(',');
        String encoded = comma >= 0 ? photo.substring(comma + 1) : photo;
        if (encoded.length() > 4_000_000) throw new IllegalArgumentException("Image exceeds the allowed size.");
        return Base64.getDecoder().decode(encoded);
    }

    private static String readLimited(HttpExchange exchange) throws IOException {
        try (var input = exchange.getRequestBody(); var output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            int total = 0;
            while ((count = input.read(buffer)) != -1) {
                total += count;
                if (total > 4_000_000) throw new RequestTooLargeException();
                output.write(buffer, 0, count);
            }
            return output.toString(StandardCharsets.UTF_8);
        }
    }

    private static byte[] biometricKey() {
        String raw = System.getenv("SMARTCAMPUS_BIOMETRIC_KEY");
        if (raw == null || raw.isBlank()) return null;
        try {
            byte[] decoded = Base64.getDecoder().decode(raw);
            return decoded.length == 32 ? decoded : null;
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    private static String encryptTemplate(float[] embedding, Map<String, String> user, byte[] key) throws Exception {
        ByteBuffer bytes = ByteBuffer.allocate(embedding.length * Float.BYTES);
        for (float value : embedding) bytes.putFloat(value);
        byte[] nonce = new byte[12];
        new SecureRandom().nextBytes(nonce);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
        cipher.updateAAD(templateAad(user));
        byte[] ciphertext = cipher.doFinal(bytes.array());
        byte[] packed = ByteBuffer.allocate(nonce.length + ciphertext.length).put(nonce).put(ciphertext).array();
        return Base64.getEncoder().encodeToString(packed);
    }

    private static float[] decryptTemplate(Map<String, String> face, byte[] key) throws Exception {
        byte[] packed;
        try {
            packed = Base64.getDecoder().decode(face.getOrDefault("template", ""));
        } catch (IllegalArgumentException invalid) {
            throw new IllegalStateException("Encrypted face template is corrupt; face matching is disabled.", invalid);
        }
        if (packed.length < 29) throw new IllegalStateException("Encrypted face template is incomplete.");
        byte[] nonce = java.util.Arrays.copyOfRange(packed, 0, 12);
        byte[] ciphertext = java.util.Arrays.copyOfRange(packed, 12, packed.length);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
        cipher.updateAAD(templateAad(SmartCampusServer.m("username", face.getOrDefault("username", ""),
                "role", face.getOrDefault("role", ""))));
        ByteBuffer buffer = ByteBuffer.wrap(cipher.doFinal(ciphertext));
        if (buffer.remaining() < 32 || buffer.remaining() % Float.BYTES != 0) {
            throw new IllegalStateException("Encrypted face template has an invalid shape.");
        }
        float[] values = new float[buffer.remaining() / Float.BYTES];
        for (int i = 0; i < values.length; i++) values[i] = buffer.getFloat();
        return values;
    }

    private static byte[] templateAad(Map<String, String> user) {
        return (user.getOrDefault("username", "") + "|" + user.getOrDefault("role", ""))
                .getBytes(StandardCharsets.UTF_8);
    }

    private static double cosineThreshold() {
        String value = SmartCampusServer.tables.getOrDefault("gate_config", List.of()).get(0)
                .getOrDefault("cosine_threshold", "0.65");
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException invalid) {
            return 0.65;
        }
    }

    private static int integerConfig(String key, int fallback, int minimum, int maximum) {
        try {
            int value = Integer.parseInt(SmartCampusServer.tables.getOrDefault("gate_config", List.of())
                    .get(0).getOrDefault(key, String.valueOf(fallback)));
            return Math.max(minimum, Math.min(maximum, value));
        } catch (NumberFormatException invalid) {
            return fallback;
        }
    }

    private static String createQrToken(String personId) throws Exception {
        byte[] secret = qrSecret();
        if (secret == null) throw new IllegalStateException(
                "Digital ID QR is disabled. Configure SMARTCAMPUS_GATE_QR_SECRET with at least 32 characters.");
        String subject = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(personId.getBytes(StandardCharsets.UTF_8));
        long expiresAt = Instant.now().plusSeconds(300).getEpochSecond();
        byte[] nonceBytes = new byte[18];
        new SecureRandom().nextBytes(nonceBytes);
        String nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(nonceBytes);
        String payload = "SC360." + subject + "." + expiresAt + "." + nonce;
        synchronized (SmartCampusServer.LOCK) {
            long now = Instant.now().getEpochSecond();
            SmartCampusServer.tables.computeIfAbsent("gate_qr_tokens", key -> new ArrayList<>())
                    .removeIf(row -> parseLong(row.get("expires_at"), 0) < now);
            SmartCampusServer.add("gate_qr_tokens", SmartCampusServer.m(
                    "nonce", nonce,
                    "person_id", personId,
                    "expires_at", String.valueOf(expiresAt),
                    "used", "false"));
            SmartCampusServer.save();
        }
        return payload + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(hmac(payload, secret));
    }

    private static String validateQrToken(String token) throws Exception {
        byte[] secret = qrSecret();
        if (secret == null || token == null) return "";
        String[] parts = token.split("\\.", -1);
        if (parts.length != 5 || !"SC360".equals(parts[0])) return "";
        String payload = String.join(".", parts[0], parts[1], parts[2], parts[3]);
        try {
            long expiresAt = Long.parseLong(parts[2]);
            long now = Instant.now().getEpochSecond();
            if (expiresAt < now || expiresAt > now + 330) return "";
            byte[] supplied = Base64.getUrlDecoder().decode(parts[4]);
            if (!MessageDigest.isEqual(hmac(payload, secret), supplied)) return "";
            String personId = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
            String nonce = parts[3];
            synchronized (SmartCampusServer.LOCK) {
                Map<String, String> row = findBy("gate_qr_tokens", "nonce", nonce);
                if (row == null || !personId.equals(row.get("person_id"))
                        || !String.valueOf(expiresAt).equals(row.get("expires_at"))
                        || "true".equalsIgnoreCase(row.get("used")) || expiresAt < now) return "";
                row.put("used", "true");
                row.put("used_at", Instant.now().toString());
                SmartCampusServer.save();
            }
            return personId;
        } catch (IllegalArgumentException invalid) {
            return "";
        }
    }

    private static long parseLong(String value, long fallback) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException invalid) {
            return fallback;
        }
    }

    private static byte[] qrSecret() {
        String value = System.getenv("SMARTCAMPUS_GATE_QR_SECRET");
        return value == null || value.length() < 32 ? null : value.getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] hmac(String value, byte[] secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
        } catch (Exception failure) {
            throw new IllegalStateException("Unable to sign the campus QR token.", failure);
        }
    }

    private static void sendQrPng(HttpExchange exchange, String token) throws Exception {
        Map<EncodeHintType, Object> hints = new HashMap<>();
        hints.put(EncodeHintType.MARGIN, 2);
        BitMatrix matrix = new MultiFormatWriter().encode(token, BarcodeFormat.QR_CODE, 320, 320, hints);
        BufferedImage image = new BufferedImage(320, 320, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < 320; y++) for (int x = 0; x < 320; x++) {
            image.setRGB(x, y, matrix.get(x, y) ? 0xFF000000 : 0xFFFFFFFF);
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        byte[] bytes = output.toByteArray();
        exchange.getResponseHeaders().set("Content-Type", "image/png");
        exchange.getResponseHeaders().set("Content-Disposition", "inline; filename=\"campus-id.png\"");
        exchange.sendResponseHeaders(200, bytes.length);
        try (var body = exchange.getResponseBody()) {
            body.write(bytes);
        }
    }

    private static Map<String, String> personForUser(Map<String, String> user) {
        if (user == null) return null;
        String table = "STUDENT".equals(user.get("role")) ? "students"
                : "FACULTY".equals(user.get("role")) ? "faculty" : "";
        if (table.isBlank()) return null;
        for (Map<String, String> person : SmartCampusServer.tables.getOrDefault(table, List.of())) {
            if (user.get("name").equals(person.get("name"))) return person;
        }
        return null;
    }

    private static Map<String, String> personById(String id) {
        if (id == null || id.isBlank()) return null;
        for (String table : List.of("students", "faculty")) {
            Map<String, String> person = findBy(table, "id", id);
            if (person != null) return person;
        }
        return null;
    }

    private static Map<String, String> personByCampusId(String campusId) {
        if (campusId == null || campusId.isBlank()) return null;
        for (String table : List.of("students", "faculty")) {
            for (Map<String, String> person : SmartCampusServer.tables.getOrDefault(table, List.of())) {
                if (campusId(person).equalsIgnoreCase(campusId)) return person;
            }
        }
        return null;
    }

    private static String campusId(Map<String, String> person) {
        String id = person.getOrDefault("id", "");
        return "SC-" + id.replace("-", "").substring(0, Math.min(8, id.replace("-", "").length())).toUpperCase(Locale.ROOT);
    }

    private static String roleForPerson(Map<String, String> person) {
        return SmartCampusServer.tables.getOrDefault("students", List.of()).contains(person) ? "STUDENT" : "FACULTY";
    }

    private static String department(Map<String, String> person) {
        return person.getOrDefault("department", person.getOrDefault("course", "Not specified"));
    }

    private static Map<String, String> publicPerson(Map<String, String> person) {
        return SmartCampusServer.m("campus_id", campusId(person),
                "name", person.getOrDefault("name", ""),
                "role", roleForPerson(person),
                "department", department(person));
    }

    private static String accountUsername(Map<String, String> person) {
        String role = roleForPerson(person);
        for (Map<String, String> account : SmartCampusServer.tables.getOrDefault("users", List.of())) {
            if (role.equals(account.get("role")) && person.get("name").equals(account.get("name"))
                    && isActive(account)) return account.getOrDefault("username", "");
        }
        return "";
    }

    private static Map<String, String> faceProfile(String username) {
        for (Map<String, String> face : SmartCampusServer.tables.getOrDefault("face_profiles", List.of())) {
            if (username.equals(face.get("username"))) return face;
        }
        return null;
    }

    private static Map<String, String> findBy(String table, String key, String value) {
        if (value == null || value.isBlank()) return null;
        for (Map<String, String> row : SmartCampusServer.tables.getOrDefault(table, List.of())) {
            if (value.equals(row.get(key))) return row;
        }
        return null;
    }

    private static List<Map<String, String>> activeGates() {
        return SmartCampusServer.tables.getOrDefault("gates", List.of()).stream()
                .filter(GateModule::isActive).map(row -> SmartCampusServer.m(
                        "id", row.get("id"), "gate_number", row.get("gate_number"),
                        "name", row.get("name"), "location", row.getOrDefault("location", ""),
                        "active", "true")).toList();
    }

    private static List<Map<String, String>> publicPersonnel() {
        List<Map<String, String>> people = new ArrayList<>();
        for (Map<String, String> assignment : SmartCampusServer.tables.getOrDefault("gate_personnel", List.of())) {
            Map<String, String> account = findBy("users", "username", assignment.get("username"));
            Map<String, String> gate = findBy("gates", "id", assignment.get("gate_id"));
            if (account == null) continue;
            people.add(SmartCampusServer.m("username", account.get("username"),
                    "name", account.get("name"), "gate_id", assignment.get("gate_id"),
                    "gate_number", gate == null ? "" : gate.get("gate_number"),
                    "active", Boolean.toString(isActive(account) && isActive(assignment))));
        }
        return people;
    }

    private static boolean personAssignedToGate(String username, String gateId) {
        return SmartCampusServer.tables.getOrDefault("gate_personnel", List.of()).stream()
                .anyMatch(assignment -> username.equals(assignment.get("username"))
                        && gateId.equals(assignment.get("gate_id")) && isActive(assignment));
    }

    private static boolean isActive(Map<String, String> record) {
        return !"false".equalsIgnoreCase(record.getOrDefault("active", "true"));
    }

    private static String normalizeDirection(String value) {
        String direction = value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
        return Set.of("ENTRY", "EXIT").contains(direction) ? direction : "";
    }

    private static boolean validVerificationWindow(Map<String, String> verification) {
        try {
            return LocalDateTime.parse(verification.get("expires_at")).isAfter(LocalDateTime.now());
        } catch (DateTimeParseException invalid) {
            return false;
        }
    }

    private static boolean hasRecentMovement(String personId, String direction, int seconds) {
        LocalDateTime cutoff = LocalDateTime.now().minusSeconds(seconds);
        return SmartCampusServer.tables.getOrDefault(direction.equals("ENTRY") ? "gate_entries" : "gate_exits", List.of())
                .stream().anyMatch(row -> personId.equals(row.get("person_id"))
                        && isRecent(row.get("created_at"), cutoff));
    }

    private static boolean isRecent(String timestamp, LocalDateTime cutoff) {
        try {
            return !LocalDateTime.parse(timestamp).isBefore(cutoff);
        } catch (DateTimeParseException invalid) {
            return false;
        }
    }

    private static List<Map<String, String>> allMovements() {
        List<Map<String, String>> rows = new ArrayList<>();
        rows.addAll(SmartCampusServer.tables.getOrDefault("gate_entries", List.of()));
        rows.addAll(SmartCampusServer.tables.getOrDefault("gate_exits", List.of()));
        return rows;
    }

    private static List<Map<String, String>> limit(List<Map<String, String>> rows, int maximum) {
        return rows.size() <= maximum ? rows : new ArrayList<>(rows.subList(0, maximum));
    }

    private static void purgeExpiredEvents(LocalDate today) {
        int retention = integerConfig("retention_days", 180, 7, 3650);
        LocalDate cutoff = today.minusDays(retention);
        for (String table : List.of("gate_entries", "gate_exits", "gate_verifications")) {
            List<Map<String, String>> rows = SmartCampusServer.tables.get(table);
            if (rows == null) continue;
            rows.removeIf(row -> {
                try {
                    return LocalDate.parse(datePart(row.get("created_at"))).isBefore(cutoff);
                } catch (DateTimeParseException invalid) {
                    return false;
                }
            });
        }
    }

    private static void audit(String action, String actor, String gateId, String targetId) {
        SmartCampusServer.add("gate_audit_logs", SmartCampusServer.m(
                "action", action, "actor", actor == null ? "" : actor,
                "gate_id", gateId == null ? "" : gateId,
                "target_id", targetId == null ? "" : targetId,
                "created_at", LocalDateTime.now().toString()));
    }

    private static String datePart(String timestamp) {
        return timestamp == null || timestamp.length() < 10 ? "" : timestamp.substring(0, 10);
    }

    private static String csv(String value) {
        return "\"" + (value == null ? "" : value.replace("\"", "\"\"")) + "\"";
    }

    private static String cctvUrl() {
        String value = System.getenv("SMARTCAMPUS_CCTV_RTSP_URL");
        return value == null || value.isBlank() ? null : value;
    }

    private static String error(String message) {
        return SmartCampusServer.obj(SmartCampusServer.m("error", message));
    }

    private static final class RequestTooLargeException extends IOException {
    }
}
