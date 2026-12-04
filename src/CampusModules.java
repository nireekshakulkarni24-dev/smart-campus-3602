import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Modular database-connected handlers for Academics, Timetable, Hackathons,
 * Examinations, Quizzes, Hostel Attendance, Health Desk, and Configurable Campus Map.
 */
public final class CampusModules {
    private CampusModules() {}

    public static boolean handleIfMatched(HttpExchange e, String path) throws Exception {
        if ("/api/sync/version".equals(path)) { syncVersion(e); return true; }
        if ("/api/departments".equals(path)) { departments(e); return true; }
        if ("/api/timetable".equals(path)) { timetable(e); return true; }
        if ("/api/hackathons".equals(path)) { hackathons(e); return true; }
        if ("/api/hackathons/review".equals(path)) { reviewHackathon(e); return true; }
        if ("/api/exams".equals(path)) { exams(e); return true; }
        if ("/api/exams/seating".equals(path)) { examSeating(e); return true; }
        if ("/api/exams/results".equals(path)) { examResults(e); return true; }
        if ("/api/quizzes".equals(path)) { quizzes(e); return true; }
        if ("/api/quizzes/questions".equals(path)) { quizQuestions(e); return true; }
        if ("/api/quizzes/attempt".equals(path)) { quizAttempt(e); return true; }
        if ("/api/quizzes/history".equals(path)) { quizHistory(e); return true; }
        if ("/api/quizzes/leaderboard".equals(path)) { quizLeaderboard(e); return true; }
        if ("/api/hostel/attendance".equals(path)) { hostelAttendance(e); return true; }
        if ("/api/health-desk/slots".equals(path)) { healthSlots(e); return true; }
        if ("/api/health-desk/appointments".equals(path)) { healthAppointments(e); return true; }
        if ("/api/health-desk/records".equals(path)) { healthRecords(e); return true; }
        if ("/api/navigation/locations".equals(path)) { mapLocations(e); return true; }
        if ("/api/navigation/paths".equals(path)) { mapPaths(e); return true; }
        if ("/api/navigation/emergency".equals(path)) { navEmergency(e); return true; }
        if ("/api/admin/users".equals(path)) { adminUsers(e); return true; }
        if ("/api/admin/analytics".equals(path)) { adminAnalytics(e); return true; }
        if ("/api/admin/settings".equals(path)) { adminSettings(e); return true; }
        if ("/api/admin/cloud-sync".equals(path)) { adminCloudSync(e); return true; }
        if ("/api/return".equals(path)) { returnBook(e); return true; }
        if ("/api/maintenance/complete".equals(path)) { completeMaintenance(e); return true; }
        if ("/api/lostfound/resolve".equals(path)) { resolveLostFound(e); return true; }
        if ("/api/register".equals(path)) { registerStudent(e); return true; }
        if ("/api/password-reset".equals(path)) { passwordReset(e); return true; }
        if ("/api/auth/refresh".equals(path)) { authRefresh(e); return true; }
        if ("/api/technical-events/registrations".equals(path)) { techEventRegistrations(e); return true; }
        if ("/api/assignments/submissions".equals(path)) { assignmentSubmissions(e); return true; }
        if ("/api/announcements".equals(path)) { campusAnnouncements(e); return true; }
        if ("/api/hostel/outpass".equals(path)) { hostelOutpass(e); return true; }
        if ("/api/hostel/visitors".equals(path)) { hostelVisitors(e); return true; }
        if ("/api/hostel/wardens".equals(path)) { hostelWardens(e); return true; }
        if ("/api/placements".equals(path)) { placements(e); return true; }
        if ("/api/placements/apply".equals(path)) { placementApply(e); return true; }
        if ("/api/placements/review".equals(path)) { placementReview(e); return true; }
        if ("/api/audit-logs".equals(path)) { auditLogs(e); return true; }
        return false;
    }

    private static void syncVersion(HttpExchange e) throws IOException {
        if (SmartCampusServer.session(e) == null) {
            SmartCampusServer.send(e, 401, SmartCampusServer.obj(SmartCampusServer.m("error", "Sign in required")));
            return;
        }
        SmartCampusServer.send(e, 200, SmartCampusServer.obj(SmartCampusServer.m(
                "version", String.valueOf(SmartCampusServer.DATA_VERSION.get()),
                "timestamp", LocalDateTime.now().toString()
        )));
    }

    private static Map<String, String> findStudent(Map<String, String> user) {
        String uname = user.getOrDefault("username", "");
        String name = user.getOrDefault("name", "");
        for (var s : SmartCampusServer.tables.getOrDefault("students", List.of())) {
            if ((!uname.isBlank() && uname.equalsIgnoreCase(s.getOrDefault("username", "")))
                    || name.equalsIgnoreCase(s.getOrDefault("name", ""))) {
                return s;
            }
        }
        return null;
    }

    private static boolean facultyOwnsCourse(String facultyName, String courseCode) {
        if (courseCode == null || courseCode.isBlank()) return false;
        for (var c : SmartCampusServer.tables.getOrDefault("courses", List.of())) {
            if (courseCode.equalsIgnoreCase(c.getOrDefault("code", ""))
                    && facultyName.equalsIgnoreCase(c.getOrDefault("faculty", ""))) {
                return true;
            }
        }
        return false;
    }

    // =========================================================
    // 1. DEPARTMENTS
    // =========================================================
    private static void departments(HttpExchange e) throws Exception {
        Map<String, String> user = SmartCampusServer.session(e);
        if (user == null) { SmartCampusServer.send(e, 401, SmartCampusServer.obj(SmartCampusServer.m("error", "Sign in required"))); return; }
        String method = e.getRequestMethod();
        if ("GET".equalsIgnoreCase(method)) {
            SmartCampusServer.send(e, 200, SmartCampusServer.array(new ArrayList<>(SmartCampusServer.tables.getOrDefault("departments", List.of()))));
            return;
        }
        if (!SmartCampusServer.requireRoles(e, "ADMIN")) return;
        String body = SmartCampusServer.read(e);
        if ("POST".equalsIgnoreCase(method)) {
            String code = JsonUtil.val(body, "code").trim().toUpperCase(Locale.ROOT);
            String name = JsonUtil.val(body, "name").trim();
            String hod = JsonUtil.val(body, "hod").trim();
            String building = JsonUtil.val(body, "building").trim();
            String semesters = JsonUtil.val(body, "semesters").isBlank() ? "8" : JsonUtil.val(body, "semesters").trim();
            if (code.isBlank() || name.isBlank()) {
                SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Department code and name are required")));
                return;
            }
            synchronized (SmartCampusServer.LOCK) {
                for (var d : SmartCampusServer.tables.getOrDefault("departments", List.of())) {
                    if (code.equalsIgnoreCase(d.get("code"))) {
                        SmartCampusServer.send(e, 409, SmartCampusServer.obj(SmartCampusServer.m("error", "Department code already exists")));
                        return;
                    }
                }
                Map<String, String> dept = SmartCampusServer.m(
                        "code", code, "name", name, "hod", hod, "building", building,
                        "semesters", semesters, "data_origin", "INSTITUTIONAL"
                );
                SmartCampusServer.add("departments", dept);
                SmartCampusServer.save();
                SmartCampusServer.send(e, 201, SmartCampusServer.obj(SmartCampusServer.m("ok", "true", "id", dept.get("id"))));
            }
            return;
        }
        if ("DELETE".equalsIgnoreCase(method)) {
            String id = SmartCampusServer.param(e, "id");
            if (id.isBlank()) id = JsonUtil.val(body, "id").trim();
            final String targetId = id;
            synchronized (SmartCampusServer.LOCK) {
                boolean removed = SmartCampusServer.tables.getOrDefault("departments", new ArrayList<>()).removeIf(r -> targetId.equals(r.get("id")));
                if (!removed) { SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Department not found"))); return; }
                SmartCampusServer.save();
                SmartCampusServer.send(e, 200, SmartCampusServer.obj(SmartCampusServer.m("ok", "true")));
            }
            return;
        }
        SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Method not allowed")));
    }

    // =========================================================
    // 2. TIMETABLE
    // =========================================================
    private static void timetable(HttpExchange e) throws Exception {
        if (!SmartCampusServer.requireRoles(e, "STUDENT", "FACULTY", "ADMIN", "EXAM_CONTROLLER")) return;
        Map<String, String> user = SmartCampusServer.session(e);
        String role = user.get("role");
        String method = e.getRequestMethod();
        if ("GET".equalsIgnoreCase(method)) {
            String deptFilter = SmartCampusServer.param(e, "department").trim();
            String semFilter = SmartCampusServer.param(e, "semester").trim();
            if ("STUDENT".equals(role) && deptFilter.isBlank()) {
                Map<String, String> stu = findStudent(user);
                if (stu != null) {
                    deptFilter = stu.getOrDefault("course", "");
                    if (semFilter.isBlank()) semFilter = stu.getOrDefault("semester", "");
                }
            }
            List<Map<String, String>> out = new ArrayList<>();
            for (var row : SmartCampusServer.tables.getOrDefault("timetable", List.of())) {
                if ("FACULTY".equals(role) && deptFilter.isBlank() && !user.get("name").equalsIgnoreCase(row.get("faculty"))) continue;
                if (!deptFilter.isBlank() && !deptFilter.equalsIgnoreCase(row.getOrDefault("department", ""))) continue;
                if (!semFilter.isBlank() && !semFilter.equalsIgnoreCase(row.getOrDefault("semester", ""))) continue;
                out.add(row);
            }
            SmartCampusServer.send(e, 200, SmartCampusServer.array(out));
            return;
        }
        if ("POST".equalsIgnoreCase(method)) {
            if (!SmartCampusServer.requireRoles(e, "ADMIN", "FACULTY")) return;
            String body = SmartCampusServer.read(e);
            String dept = JsonUtil.val(body, "department").trim();
            String sem = JsonUtil.val(body, "semester").trim();
            String day = JsonUtil.val(body, "day").trim();
            String start = JsonUtil.val(body, "start_time").trim();
            String end = JsonUtil.val(body, "end_time").trim();
            String courseCode = JsonUtil.val(body, "course_code").trim();
            String room = JsonUtil.val(body, "room").trim();
            String faculty = JsonUtil.val(body, "faculty").trim();
            if ("FACULTY".equals(role)) {
                faculty = user.get("name");
                if (!facultyOwnsCourse(faculty, courseCode)) {
                    SmartCampusServer.send(e, 403, SmartCampusServer.obj(SmartCampusServer.m("error", "Faculty can only schedule timetable slots for their assigned courses")));
                    return;
                }
            }
            if (dept.isBlank() || sem.isBlank() || day.isBlank() || start.isBlank() || end.isBlank() || courseCode.isBlank() || room.isBlank()) {
                SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Department, semester, day, start_time, end_time, course_code, and room are required")));
                return;
            }
            if (start.compareTo(end) >= 0) {
                SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "End time must be after start time")));
                return;
            }
            String courseName = JsonUtil.val(body, "course_name").trim();
            if (courseName.isBlank()) {
                for (var c : SmartCampusServer.tables.getOrDefault("courses", List.of())) {
                    if (courseCode.equalsIgnoreCase(c.get("code"))) {
                        courseName = c.get("name");
                        if (faculty.isBlank()) faculty = c.getOrDefault("faculty", "");
                        break;
                    }
                }
            }
            synchronized (SmartCampusServer.LOCK) {
                for (var existing : SmartCampusServer.tables.getOrDefault("timetable", List.of())) {
                    if (!day.equalsIgnoreCase(existing.get("day"))) continue;
                    boolean overlaps = start.compareTo(existing.get("end_time")) < 0 && existing.get("start_time").compareTo(end) < 0;
                    if (!overlaps) continue;
                    if (room.equalsIgnoreCase(existing.get("room"))) {
                        SmartCampusServer.send(e, 409, SmartCampusServer.obj(SmartCampusServer.m("error", "Room " + room + " is already scheduled at that time")));
                        return;
                    }
                    if (dept.equalsIgnoreCase(existing.get("department")) && sem.equalsIgnoreCase(existing.get("semester"))) {
                        SmartCampusServer.send(e, 409, SmartCampusServer.obj(SmartCampusServer.m("error", dept + " Sem " + sem + " already has a class at that time")));
                        return;
                    }
                }
                Map<String, String> slot = SmartCampusServer.m(
                        "department", dept, "semester", sem, "day", day,
                        "start_time", start, "end_time", end, "course_code", courseCode,
                        "course_name", courseName.isBlank() ? courseCode : courseName,
                        "faculty", faculty, "room", room, "data_origin", "INSTITUTIONAL"
                );
                SmartCampusServer.add("timetable", slot);
                SmartCampusServer.save();
                SmartCampusServer.send(e, 201, SmartCampusServer.obj(SmartCampusServer.m("ok", "true", "id", slot.get("id"))));
            }
            return;
        }
        if ("DELETE".equalsIgnoreCase(method)) {
            if (!SmartCampusServer.requireRoles(e, "ADMIN")) return;
            String id = SmartCampusServer.param(e, "id");
            if (id.isBlank()) id = JsonUtil.val(SmartCampusServer.read(e), "id").trim();
            final String targetId = id;
            synchronized (SmartCampusServer.LOCK) {
                boolean removed = SmartCampusServer.tables.getOrDefault("timetable", new ArrayList<>()).removeIf(r -> targetId.equals(r.get("id")));
                if (!removed) { SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Timetable slot not found"))); return; }
                SmartCampusServer.save();
                SmartCampusServer.send(e, 200, SmartCampusServer.obj(SmartCampusServer.m("ok", "true")));
            }
            return;
        }
        SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Method not allowed")));
    }

    // =========================================================
    // 3. HACKATHON PARTICIPATION & ATTENDANCE CREDITS
    // =========================================================
    private static void hackathons(HttpExchange e) throws Exception {
        if (!SmartCampusServer.requireRoles(e, "STUDENT", "FACULTY", "ADMIN")) return;
        Map<String, String> user = SmartCampusServer.session(e);
        String role = user.get("role");
        String method = e.getRequestMethod();
        if ("GET".equalsIgnoreCase(method)) {
            List<Map<String, String>> out = new ArrayList<>();
            for (var h : SmartCampusServer.tables.getOrDefault("hackathon_requests", List.of())) {
                if ("STUDENT".equals(role)) {
                    if (!user.get("username").equals(h.get("username")) && !user.get("name").equalsIgnoreCase(h.get("student_name"))) continue;
                } else if ("FACULTY".equals(role)) {
                    if (!facultyOwnsCourse(user.get("name"), h.get("course"))) continue;
                }
                out.add(h);
            }
            SmartCampusServer.send(e, 200, SmartCampusServer.array(out));
            return;
        }
        if (!"POST".equalsIgnoreCase(method)) {
            SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Use GET or POST")));
            return;
        }
        if (!SmartCampusServer.requireRoles(e, "STUDENT")) return;
        String body = SmartCampusServer.read(e);
        String title = JsonUtil.val(body, "event_title").trim();
        String organizer = JsonUtil.val(body, "organizer").trim();
        String date = JsonUtil.val(body, "event_date").trim();
        String course = JsonUtil.val(body, "course").trim();
        String proof = JsonUtil.val(body, "proof_note").trim();
        int credits;
        try {
            credits = Integer.parseInt(JsonUtil.val(body, "credits_requested").trim());
            if (credits < 1 || credits > 5) throw new IllegalArgumentException();
        } catch (Exception ex) {
            SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Requested attendance credits must be between 1 and 5")));
            return;
        }
        try { LocalDate.parse(date); } catch (Exception ex) {
            SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Event date must use YYYY-MM-DD")));
            return;
        }
        if (title.isBlank() || organizer.isBlank() || course.isBlank() || proof.isBlank()) {
            SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Event title, organizer, course, and proof details are required")));
            return;
        }
        boolean validCourse = SmartCampusServer.tables.getOrDefault("courses", List.of()).stream()
                .anyMatch(c -> course.equalsIgnoreCase(c.get("code")));
        if (!validCourse) {
            SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Course code not found")));
            return;
        }
        Map<String, String> stu = findStudent(user);
        String regNo = stu == null ? "" : stu.getOrDefault("register_number", "");
        synchronized (SmartCampusServer.LOCK) {
            for (var existing : SmartCampusServer.tables.getOrDefault("hackathon_requests", List.of())) {
                if (user.get("username").equals(existing.get("username"))
                        && title.equalsIgnoreCase(existing.get("event_title"))
                        && date.equals(existing.get("event_date"))) {
                    SmartCampusServer.send(e, 409, SmartCampusServer.obj(SmartCampusServer.m("error", "You already submitted a credit request for this hackathon and date")));
                    return;
                }
            }
            Map<String, String> req = SmartCampusServer.m(
                    "username", user.get("username"),
                    "student_name", user.get("name"),
                    "register_number", regNo,
                    "event_title", title,
                    "organizer", organizer,
                    "event_date", date,
                    "course", course.toUpperCase(Locale.ROOT),
                    "credits_requested", String.valueOf(credits),
                    "proof_note", proof,
                    "status", "PENDING",
                    "credits_applied", "false",
                    "created_at", LocalDateTime.now().toString(),
                    "data_origin", "INSTITUTIONAL"
            );
            SmartCampusServer.add("hackathon_requests", req);
            SmartCampusServer.save();
            SmartCampusServer.send(e, 201, SmartCampusServer.obj(SmartCampusServer.m("ok", "true", "id", req.get("id"))));
        }
    }

    private static void reviewHackathon(HttpExchange e) throws Exception {
        if (!"POST".equalsIgnoreCase(e.getRequestMethod())) {
            SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Use POST")));
            return;
        }
        if (!SmartCampusServer.requireRoles(e, "FACULTY", "ADMIN")) return;
        Map<String, String> reviewer = SmartCampusServer.session(e);
        String body = SmartCampusServer.read(e);
        String id = JsonUtil.val(body, "id").trim();
        String decision = JsonUtil.val(body, "decision").trim().toUpperCase(Locale.ROOT);
        String note = JsonUtil.val(body, "review_note").trim();
        if (id.isBlank() || !Set.of("APPROVED", "REJECTED").contains(decision)) {
            SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Valid request id and decision (APPROVED or REJECTED) are required")));
            return;
        }
        synchronized (SmartCampusServer.LOCK) {
            Map<String, String> req = SmartCampusServer.getById("hackathon_requests", id);
            if (req == null) {
                SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Hackathon request not found")));
                return;
            }
            if ("FACULTY".equals(reviewer.get("role")) && !facultyOwnsCourse(reviewer.get("name"), req.get("course"))) {
                SmartCampusServer.send(e, 403, SmartCampusServer.obj(SmartCampusServer.m("error", "You can only review hackathon credits for your assigned courses")));
                return;
            }
            if (!"PENDING".equals(req.get("status"))) {
                SmartCampusServer.send(e, 409, SmartCampusServer.obj(SmartCampusServer.m("error", "This request has already been reviewed")));
                return;
            }
            req.put("status", decision);
            req.put("reviewed_by", reviewer.get("name"));
            req.put("reviewed_at", LocalDateTime.now().toString());
            req.put("review_note", note);

            int applied = 0;
            if ("APPROVED".equals(decision) && !"true".equalsIgnoreCase(req.get("credits_applied"))) {
                String studentName = req.get("student_name");
                String course = req.get("course");
                // Institutional rule: max 5 hackathon credit sessions per student per course
                long existingCredits = SmartCampusServer.tables.getOrDefault("attendance", List.of()).stream()
                        .filter(a -> studentName.equalsIgnoreCase(a.get("student"))
                                && course.equalsIgnoreCase(a.get("course"))
                                && a.getOrDefault("credit_source", "").startsWith("HACKATHON:"))
                        .count();
                int requested = 1;
                try { requested = Integer.parseInt(req.getOrDefault("credits_requested", "1")); } catch (Exception ignored) {}
                int allowed = (int) Math.max(0, Math.min(requested, 5 - existingCredits));
                LocalDate baseDate = LocalDate.parse(req.get("event_date"));
                for (int i = 0; i < allowed; i++) {
                    String creditDate = baseDate.plusDays(i).toString();
                    boolean dup = SmartCampusServer.tables.getOrDefault("attendance", List.of()).stream()
                            .anyMatch(a -> studentName.equalsIgnoreCase(a.get("student"))
                                    && course.equalsIgnoreCase(a.get("course"))
                                    && creditDate.equals(a.get("date")));
                    if (!dup) {
                        SmartCampusServer.add("attendance", SmartCampusServer.m(
                                "student", studentName,
                                "course", course,
                                "date", creditDate,
                                "status", "Present",
                                "credit_source", "HACKATHON:" + id,
                                "notes", "Hackathon Credit: " + req.get("event_title")
                        ));
                        applied++;
                    }
                }
                req.put("credits_applied", "true");
                req.put("applied_credits", String.valueOf(applied));
            }
            SmartCampusServer.save();
            SmartCampusServer.send(e, 200, SmartCampusServer.obj(SmartCampusServer.m(
                    "ok", "true",
                    "status", decision,
                    "applied_credits", String.valueOf(applied),
                    "message", "APPROVED".equals(decision)
                            ? "Approved and credited " + applied + " attendance session(s) to " + req.get("student_name")
                            : "Hackathon request rejected"
            )));
        }
    }

    // =========================================================
    // 4. EXAMINATIONS, SEATING & RESULTS
    // =========================================================
    private static void exams(HttpExchange e) throws Exception {
        if (!SmartCampusServer.requireRoles(e, "STUDENT", "FACULTY", "EXAM_CONTROLLER", "ADMIN")) return;
        Map<String, String> user = SmartCampusServer.session(e);
        String role = user.get("role");
        String method = e.getRequestMethod();
        if ("GET".equalsIgnoreCase(method)) {
            Map<String, String> stu = "STUDENT".equals(role) ? findStudent(user) : null;
            String stuDept = stu == null ? "" : stu.getOrDefault("course", "");
            List<Map<String, String>> out = new ArrayList<>();
            for (var ex : SmartCampusServer.tables.getOrDefault("exams", List.of())) {
                if ("STUDENT".equals(role) && !stuDept.isBlank() && !stuDept.equalsIgnoreCase(ex.getOrDefault("department", ""))) continue;
                out.add(ex);
            }
            SmartCampusServer.send(e, 200, SmartCampusServer.array(out));
            return;
        }
        if (!SmartCampusServer.requireRoles(e, "EXAM_CONTROLLER", "ADMIN")) return;
        String body = SmartCampusServer.read(e);
        if ("POST".equalsIgnoreCase(method)) {
            String examName = JsonUtil.val(body, "exam_name").trim();
            String courseCode = JsonUtil.val(body, "course_code").trim().toUpperCase(Locale.ROOT);
            String dept = JsonUtil.val(body, "department").trim();
            String sem = JsonUtil.val(body, "semester").trim();
            String date = JsonUtil.val(body, "exam_date").trim();
            String start = JsonUtil.val(body, "start_time").trim();
            String end = JsonUtil.val(body, "end_time").trim();
            String room = JsonUtil.val(body, "room").trim();
            if (examName.isBlank() || courseCode.isBlank() || dept.isBlank() || sem.isBlank() || room.isBlank()) {
                SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Exam name, course code, department, semester, and room are required")));
                return;
            }
            try { LocalDate.parse(date); } catch (Exception ex) {
                SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Exam date must use YYYY-MM-DD")));
                return;
            }
            int maxMarks = 100, passMarks = 40;
            try {
                if (!JsonUtil.val(body, "max_marks").isBlank()) maxMarks = Integer.parseInt(JsonUtil.val(body, "max_marks"));
                if (!JsonUtil.val(body, "pass_marks").isBlank()) passMarks = Integer.parseInt(JsonUtil.val(body, "pass_marks"));
                if (maxMarks < 10 || passMarks < 1 || passMarks > maxMarks) throw new IllegalArgumentException();
            } catch (Exception ex) {
                SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Invalid max/pass marks")));
                return;
            }
            String courseName = courseCode;
            for (var c : SmartCampusServer.tables.getOrDefault("courses", List.of())) {
                if (courseCode.equalsIgnoreCase(c.get("code"))) { courseName = c.get("name"); break; }
            }
            synchronized (SmartCampusServer.LOCK) {
                Map<String, String> exam = SmartCampusServer.m(
                        "exam_name", examName, "course_code", courseCode, "course_name", courseName,
                        "department", dept, "semester", sem, "exam_date", date,
                        "start_time", start.isBlank() ? "09:30" : start,
                        "end_time", end.isBlank() ? "12:30" : end,
                        "room", room, "max_marks", String.valueOf(maxMarks),
                        "pass_marks", String.valueOf(passMarks),
                        "status", "SCHEDULED", "results_published", "false",
                        "created_by", user.get("username"), "data_origin", "INSTITUTIONAL"
                );
                SmartCampusServer.add("exams", exam);
                SmartCampusServer.save();
                SmartCampusServer.send(e, 201, SmartCampusServer.obj(SmartCampusServer.m("ok", "true", "id", exam.get("id"))));
            }
            return;
        }
        if ("PUT".equalsIgnoreCase(method)) {
            String id = JsonUtil.val(body, "id").trim();
            synchronized (SmartCampusServer.LOCK) {
                Map<String, String> exam = SmartCampusServer.getById("exams", id);
                if (exam == null) {
                    SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Exam not found")));
                    return;
                }
                String status = JsonUtil.val(body, "status").trim().toUpperCase(Locale.ROOT);
                if (!status.isBlank() && Set.of("SCHEDULED", "COMPLETED").contains(status)) {
                    exam.put("status", status);
                }
                String pub = JsonUtil.val(body, "results_published").trim().toLowerCase(Locale.ROOT);
                if (Set.of("true", "false").contains(pub)) {
                    exam.put("results_published", pub);
                    if ("true".equals(pub)) exam.put("status", "COMPLETED");
                    for (var res : SmartCampusServer.tables.getOrDefault("exam_results", List.of())) {
                        if (id.equals(res.get("exam_id"))) res.put("published", pub);
                    }
                }
                SmartCampusServer.save();
                SmartCampusServer.send(e, 200, SmartCampusServer.obj(SmartCampusServer.m("ok", "true", "results_published", exam.get("results_published"))));
            }
            return;
        }
        if ("DELETE".equalsIgnoreCase(method)) {
            String id = SmartCampusServer.param(e, "id");
            if (id.isBlank()) id = JsonUtil.val(body, "id").trim();
            final String targetId = id;
            synchronized (SmartCampusServer.LOCK) {
                boolean removed = SmartCampusServer.tables.getOrDefault("exams", new ArrayList<>()).removeIf(r -> targetId.equals(r.get("id")));
                if (!removed) { SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Exam not found"))); return; }
                SmartCampusServer.tables.getOrDefault("exam_seating", new ArrayList<>()).removeIf(r -> targetId.equals(r.get("exam_id")));
                SmartCampusServer.tables.getOrDefault("exam_results", new ArrayList<>()).removeIf(r -> targetId.equals(r.get("exam_id")));
                SmartCampusServer.save();
                SmartCampusServer.send(e, 200, SmartCampusServer.obj(SmartCampusServer.m("ok", "true")));
            }
            return;
        }
        SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Method not allowed")));
    }

    private static void examSeating(HttpExchange e) throws Exception {
        if (!SmartCampusServer.requireRoles(e, "STUDENT", "FACULTY", "EXAM_CONTROLLER", "ADMIN")) return;
        Map<String, String> user = SmartCampusServer.session(e);
        String role = user.get("role");
        String method = e.getRequestMethod();
        if ("GET".equalsIgnoreCase(method)) {
            String examId = SmartCampusServer.param(e, "exam_id");
            Map<String, String> stu = "STUDENT".equals(role) ? findStudent(user) : null;
            String reg = stu == null ? "" : stu.getOrDefault("register_number", "");
            List<Map<String, String>> out = new ArrayList<>();
            for (var s : SmartCampusServer.tables.getOrDefault("exam_seating", List.of())) {
                if (!examId.isBlank() && !examId.equals(s.get("exam_id"))) continue;
                if ("STUDENT".equals(role)) {
                    boolean own = user.get("name").equalsIgnoreCase(s.get("student_name"))
                            || (!reg.isBlank() && reg.equalsIgnoreCase(s.get("register_number")));
                    if (!own) continue;
                }
                out.add(s);
            }
            SmartCampusServer.send(e, 200, SmartCampusServer.array(out));
            return;
        }
        if (!"POST".equalsIgnoreCase(method)) {
            SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Use GET or POST")));
            return;
        }
        if (!SmartCampusServer.requireRoles(e, "EXAM_CONTROLLER", "ADMIN")) return;
        String body = SmartCampusServer.read(e);
        String examId = JsonUtil.val(body, "exam_id").trim();
        synchronized (SmartCampusServer.LOCK) {
            Map<String, String> exam = SmartCampusServer.getById("exams", examId);
            if (exam == null) {
                SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Exam not found")));
                return;
            }
            SmartCampusServer.tables.computeIfAbsent("exam_seating", k -> new ArrayList<>())
                    .removeIf(r -> examId.equals(r.get("exam_id")));
            String dept = exam.getOrDefault("department", "");
            String prefix = exam.getOrDefault("room", "HALL").replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
            if (prefix.length() > 3) prefix = prefix.substring(0, 3);
            List<Map<String, String>> eligible = new ArrayList<>();
            for (var stu : SmartCampusServer.tables.getOrDefault("students", List.of())) {
                if (dept.isBlank() || "ALL".equalsIgnoreCase(dept) || dept.equalsIgnoreCase(stu.getOrDefault("course", ""))) {
                    eligible.add(stu);
                }
            }
            eligible.sort(Comparator.comparing(s -> s.getOrDefault("register_number", s.getOrDefault("name", ""))));
            int idx = 1;
            for (var stu : eligible) {
                SmartCampusServer.add("exam_seating", SmartCampusServer.m(
                        "exam_id", examId,
                        "exam_name", exam.get("exam_name"),
                        "course_code", exam.get("course_code"),
                        "exam_date", exam.get("exam_date"),
                        "room", exam.get("room"),
                        "seat_number", prefix + "-" + String.format(Locale.ROOT, "%02d", idx++),
                        "register_number", stu.getOrDefault("register_number", ""),
                        "student_name", stu.get("name"),
                        "department", stu.getOrDefault("course", ""),
                        "semester", stu.getOrDefault("semester", exam.get("semester"))
                ));
            }
            SmartCampusServer.save();
            SmartCampusServer.send(e, 201, SmartCampusServer.obj(SmartCampusServer.m(
                    "ok", "true", "seats_generated", String.valueOf(eligible.size())
            )));
        }
    }

    private static void examResults(HttpExchange e) throws Exception {
        if (!SmartCampusServer.requireRoles(e, "STUDENT", "FACULTY", "EXAM_CONTROLLER", "ADMIN")) return;
        Map<String, String> user = SmartCampusServer.session(e);
        String role = user.get("role");
        String method = e.getRequestMethod();
        if ("GET".equalsIgnoreCase(method)) {
            String examId = SmartCampusServer.param(e, "exam_id");
            Map<String, String> stu = "STUDENT".equals(role) ? findStudent(user) : null;
            String reg = stu == null ? "" : stu.getOrDefault("register_number", "");
            List<Map<String, String>> out = new ArrayList<>();
            for (var r : SmartCampusServer.tables.getOrDefault("exam_results", List.of())) {
                if (!examId.isBlank() && !examId.equals(r.get("exam_id"))) continue;
                if ("STUDENT".equals(role)) {
                    if (!"true".equalsIgnoreCase(r.get("published"))) continue;
                    boolean own = user.get("username").equals(r.get("username"))
                            || user.get("name").equalsIgnoreCase(r.get("student_name"))
                            || (!reg.isBlank() && reg.equalsIgnoreCase(r.get("register_number")));
                    if (!own) continue;
                } else if ("FACULTY".equals(role)) {
                    if (!facultyOwnsCourse(user.get("name"), r.get("course_code"))) continue;
                }
                out.add(r);
            }
            SmartCampusServer.send(e, 200, SmartCampusServer.array(out));
            return;
        }
        if (!"POST".equalsIgnoreCase(method)) {
            SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Use GET or POST")));
            return;
        }
        if (!SmartCampusServer.requireRoles(e, "EXAM_CONTROLLER", "ADMIN", "FACULTY")) return;
        String body = SmartCampusServer.read(e);
        String examId = JsonUtil.val(body, "exam_id").trim();
        String regNo = JsonUtil.val(body, "register_number").trim();
        String studentName = JsonUtil.val(body, "student_name").trim();
        int internalMarks, externalMarks;
        try {
            internalMarks = Integer.parseInt(JsonUtil.val(body, "internal_marks").trim());
            externalMarks = Integer.parseInt(JsonUtil.val(body, "external_marks").trim());
            if (internalMarks < 0 || externalMarks < 0) throw new IllegalArgumentException();
        } catch (Exception ex) {
            SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Enter valid non-negative internal and external marks")));
            return;
        }
        synchronized (SmartCampusServer.LOCK) {
            Map<String, String> exam = SmartCampusServer.getById("exams", examId);
            if (exam == null) {
                SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Exam not found")));
                return;
            }
            if ("FACULTY".equals(role) && !facultyOwnsCourse(user.get("name"), exam.get("course_code"))) {
                SmartCampusServer.send(e, 403, SmartCampusServer.obj(SmartCampusServer.m("error", "Faculty can only enter marks for their assigned courses")));
                return;
            }
            Map<String, String> student = null;
            for (var s : SmartCampusServer.tables.getOrDefault("students", List.of())) {
                if ((!regNo.isBlank() && regNo.equalsIgnoreCase(s.getOrDefault("register_number", "")))
                        || (!studentName.isBlank() && studentName.equalsIgnoreCase(s.get("name")))) {
                    student = s;
                    break;
                }
            }
            if (student == null) {
                SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Student record not found")));
                return;
            }
            int maxMarks = Integer.parseInt(exam.getOrDefault("max_marks", "100"));
            int passMarks = Integer.parseInt(exam.getOrDefault("pass_marks", "40"));
            int total = internalMarks + externalMarks;
            if (total > maxMarks) {
                SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Total marks (" + total + ") cannot exceed max marks (" + maxMarks + ")")));
                return;
            }
            double pct = total * 100.0 / Math.max(1, maxMarks);
            String[] gp = CampusDataSeeder.computeGrade(pct, total >= passMarks && externalMarks >= (int) Math.ceil(passMarks * 0.6));
            String resolvedReg = student.getOrDefault("register_number", "");
            String resolvedName = student.get("name");
            String resolvedUser = student.getOrDefault("username", "");

            Map<String, String> existing = null;
            for (var r : SmartCampusServer.tables.getOrDefault("exam_results", List.of())) {
                if (examId.equals(r.get("exam_id")) && resolvedName.equalsIgnoreCase(r.get("student_name"))) {
                    existing = r;
                    break;
                }
            }
            if (existing == null) {
                existing = new LinkedHashMap<>();
                SmartCampusServer.add("exam_results", existing);
            }
            existing.put("exam_id", examId);
            existing.put("exam_name", exam.get("exam_name"));
            existing.put("course_code", exam.get("course_code"));
            existing.put("course_name", exam.get("course_name"));
            existing.put("department", student.getOrDefault("course", exam.get("department")));
            existing.put("semester", student.getOrDefault("semester", exam.get("semester")));
            existing.put("register_number", resolvedReg);
            existing.put("student_name", resolvedName);
            existing.put("username", resolvedUser);
            existing.put("internal_marks", String.valueOf(internalMarks));
            existing.put("external_marks", String.valueOf(externalMarks));
            existing.put("total_marks", String.valueOf(total));
            existing.put("max_marks", String.valueOf(maxMarks));
            existing.put("percentage", String.format(Locale.ROOT, "%.1f", pct));
            existing.put("grade", gp[0]);
            existing.put("grade_points", gp[1]);
            existing.put("result_status", gp[2]);
            existing.put("published", exam.getOrDefault("results_published", "false"));
            existing.put("updated_by", user.get("name"));
            existing.put("updated_at", LocalDateTime.now().toString());
            existing.put("data_origin", "INSTITUTIONAL");
            SmartCampusServer.save();
            SmartCampusServer.send(e, 200, SmartCampusServer.obj(existing));
        }
    }

    // =========================================================
    // 5. QUIZZES & LEADERBOARDS
    // =========================================================
    private static void quizzes(HttpExchange e) throws Exception {
        if (!SmartCampusServer.requireRoles(e, "STUDENT", "FACULTY", "ADMIN")) return;
        Map<String, String> user = SmartCampusServer.session(e);
        String method = e.getRequestMethod();
        if ("GET".equalsIgnoreCase(method)) {
            List<Map<String, String>> out = new ArrayList<>();
            for (var q : SmartCampusServer.tables.getOrDefault("quizzes", List.of())) {
                Map<String, String> item = new LinkedHashMap<>(q);
                long qCount = SmartCampusServer.tables.getOrDefault("quiz_questions", List.of()).stream()
                        .filter(qq -> q.get("id").equals(qq.get("quiz_id"))).count();
                long myAttempts = SmartCampusServer.tables.getOrDefault("quiz_attempts", List.of()).stream()
                        .filter(a -> q.get("id").equals(a.get("quiz_id")) && user.get("username").equals(a.get("username"))).count();
                item.put("question_count", String.valueOf(qCount));
                item.put("my_attempts", String.valueOf(myAttempts));
                out.add(item);
            }
            SmartCampusServer.send(e, 200, SmartCampusServer.array(out));
            return;
        }
        if ("POST".equalsIgnoreCase(method)) {
            if (!SmartCampusServer.requireRoles(e, "FACULTY", "ADMIN")) return;
            String body = SmartCampusServer.read(e);
            Map<String, Object> parsed = JsonUtil.parseObject(body);
            String title = String.valueOf(parsed.getOrDefault("title", "")).trim();
            String courseCode = String.valueOf(parsed.getOrDefault("course_code", "")).trim().toUpperCase(Locale.ROOT);
            String desc = String.valueOf(parsed.getOrDefault("description", "")).trim();
            String dur = String.valueOf(parsed.getOrDefault("duration_minutes", "15")).trim();
            if (title.isBlank() || courseCode.isBlank()) {
                SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Quiz title and course code are required")));
                return;
            }
            if ("FACULTY".equals(user.get("role")) && !facultyOwnsCourse(user.get("name"), courseCode)) {
                SmartCampusServer.send(e, 403, SmartCampusServer.obj(SmartCampusServer.m("error", "Faculty can only create quizzes for their assigned courses")));
                return;
            }
            synchronized (SmartCampusServer.LOCK) {
                Map<String, String> quiz = SmartCampusServer.m(
                        "title", title, "course_code", courseCode, "description", desc,
                        "duration_minutes", dur.isBlank() ? "15" : dur,
                        "created_by", user.get("name"), "status", "ACTIVE",
                        "created_at", LocalDateTime.now().toString(), "data_origin", "INSTITUTIONAL"
                );
                SmartCampusServer.add("quizzes", quiz);
                Object qs = parsed.get("questions");
                if (qs instanceof List<?> qList) {
                    for (Object qObj : qList) {
                        if (qObj instanceof Map<?, ?> qm) {
                            String qText = str(qm.get("question"));
                            if (qText.isBlank()) continue;
                            SmartCampusServer.add("quiz_questions", SmartCampusServer.m(
                                    "quiz_id", quiz.get("id"),
                                    "question", qText,
                                    "option_a", str(qm.get("option_a")),
                                    "option_b", str(qm.get("option_b")),
                                    "option_c", str(qm.get("option_c")),
                                    "option_d", str(qm.get("option_d")),
                                    "correct_option", str(qm.get("correct_option")).toUpperCase(Locale.ROOT),
                                    "marks", str(qm.get("marks")).isBlank() ? "2" : str(qm.get("marks"))
                            ));
                        }
                    }
                }
                SmartCampusServer.save();
                SmartCampusServer.send(e, 201, SmartCampusServer.obj(SmartCampusServer.m("ok", "true", "id", quiz.get("id"))));
            }
            return;
        }
        if ("DELETE".equalsIgnoreCase(method)) {
            if (!SmartCampusServer.requireRoles(e, "FACULTY", "ADMIN")) return;
            String id = SmartCampusServer.param(e, "id");
            if (id.isBlank()) id = JsonUtil.val(SmartCampusServer.read(e), "id").trim();
            final String targetId = id;
            synchronized (SmartCampusServer.LOCK) {
                boolean removed = SmartCampusServer.tables.getOrDefault("quizzes", new ArrayList<>()).removeIf(r -> targetId.equals(r.get("id")));
                if (!removed) { SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Quiz not found"))); return; }
                SmartCampusServer.tables.getOrDefault("quiz_questions", new ArrayList<>()).removeIf(r -> targetId.equals(r.get("quiz_id")));
                SmartCampusServer.save();
                SmartCampusServer.send(e, 200, SmartCampusServer.obj(SmartCampusServer.m("ok", "true")));
            }
            return;
        }
        SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Method not allowed")));
    }

    private static void quizQuestions(HttpExchange e) throws Exception {
        if (!SmartCampusServer.requireRoles(e, "STUDENT", "FACULTY", "ADMIN")) return;
        Map<String, String> user = SmartCampusServer.session(e);
        String method = e.getRequestMethod();
        if ("GET".equalsIgnoreCase(method)) {
            String quizId = SmartCampusServer.param(e, "quiz_id");
            boolean isStudent = "STUDENT".equals(user.get("role"));
            List<Map<String, String>> out = new ArrayList<>();
            for (var q : SmartCampusServer.tables.getOrDefault("quiz_questions", List.of())) {
                if (!quizId.isBlank() && !quizId.equals(q.get("quiz_id"))) continue;
                Map<String, String> row = new LinkedHashMap<>(q);
                if (isStudent) row.remove("correct_option"); // Never expose answer key to students
                out.add(row);
            }
            SmartCampusServer.send(e, 200, SmartCampusServer.array(out));
            return;
        }
        if (!"POST".equalsIgnoreCase(method)) {
            SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Use GET or POST")));
            return;
        }
        if (!SmartCampusServer.requireRoles(e, "FACULTY", "ADMIN")) return;
        String body = SmartCampusServer.read(e);
        String quizId = JsonUtil.val(body, "quiz_id").trim();
        String question = JsonUtil.val(body, "question").trim();
        String oa = JsonUtil.val(body, "option_a").trim();
        String ob = JsonUtil.val(body, "option_b").trim();
        String oc = JsonUtil.val(body, "option_c").trim();
        String od = JsonUtil.val(body, "option_d").trim();
        String correct = JsonUtil.val(body, "correct_option").trim().toUpperCase(Locale.ROOT);
        String marksStr = JsonUtil.val(body, "marks").isBlank() ? "2" : JsonUtil.val(body, "marks").trim();
        if (SmartCampusServer.getById("quizzes", quizId) == null) {
            SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Quiz not found")));
            return;
        }
        if (question.isBlank() || oa.isBlank() || ob.isBlank() || !Set.of("A", "B", "C", "D").contains(correct)) {
            SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Question, options, and correct_option (A, B, C, or D) are required")));
            return;
        }
        synchronized (SmartCampusServer.LOCK) {
            Map<String, String> q = SmartCampusServer.m(
                    "quiz_id", quizId, "question", question,
                    "option_a", oa, "option_b", ob, "option_c", oc, "option_d", od,
                    "correct_option", correct, "marks", marksStr
            );
            SmartCampusServer.add("quiz_questions", q);
            SmartCampusServer.save();
            SmartCampusServer.send(e, 201, SmartCampusServer.obj(SmartCampusServer.m("ok", "true", "id", q.get("id"))));
        }
    }

    private static void quizAttempt(HttpExchange e) throws Exception {
        if (!"POST".equalsIgnoreCase(e.getRequestMethod())) {
            SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Use POST")));
            return;
        }
        if (!SmartCampusServer.requireRoles(e, "STUDENT")) return;
        Map<String, String> user = SmartCampusServer.session(e);
        String body = SmartCampusServer.read(e);
        Map<String, Object> parsed = JsonUtil.parseObject(body);
        String quizId = str(parsed.get("quiz_id"));
        Map<String, String> quiz = SmartCampusServer.getById("quizzes", quizId);
        if (quiz == null) {
            SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Quiz not found")));
            return;
        }
        Map<String, String> submitted = new LinkedHashMap<>();
        Object ansObj = parsed.get("answers");
        if (ansObj instanceof Map<?, ?> ansMap) {
            for (var entry : ansMap.entrySet()) {
                submitted.put(String.valueOf(entry.getKey()), str(entry.getValue()).toUpperCase(Locale.ROOT));
            }
        }
        List<Map<String, String>> questions = new ArrayList<>();
        for (var q : SmartCampusServer.tables.getOrDefault("quiz_questions", List.of())) {
            if (quizId.equals(q.get("quiz_id"))) questions.add(q);
        }
        if (questions.isEmpty()) {
            SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "This quiz has no questions yet")));
            return;
        }
        int score = 0, totalMarks = 0, correctCount = 0;
        for (var q : questions) {
            int m = 2;
            try { m = Integer.parseInt(q.getOrDefault("marks", "2")); } catch (Exception ignored) {}
            totalMarks += m;
            String ans = submitted.getOrDefault(q.get("id"), "");
            if (q.getOrDefault("correct_option", "").equalsIgnoreCase(ans)) {
                score += m;
                correctCount++;
            }
        }
        double pct = score * 100.0 / Math.max(1, totalMarks);
        Map<String, String> stu = findStudent(user);
        String regNo = stu == null ? "" : stu.getOrDefault("register_number", "");
        synchronized (SmartCampusServer.LOCK) {
            Map<String, String> attempt = SmartCampusServer.m(
                    "quiz_id", quizId,
                    "quiz_title", quiz.get("title"),
                    "course_code", quiz.get("course_code"),
                    "username", user.get("username"),
                    "student_name", user.get("name"),
                    "register_number", regNo,
                    "score", String.valueOf(score),
                    "total_marks", String.valueOf(totalMarks),
                    "percentage", String.format(Locale.ROOT, "%.1f", pct),
                    "correct_count", String.valueOf(correctCount),
                    "total_questions", String.valueOf(questions.size()),
                    "submitted_at", LocalDateTime.now().toString()
            );
            SmartCampusServer.add("quiz_attempts", attempt);
            SmartCampusServer.save();
            SmartCampusServer.send(e, 201, SmartCampusServer.obj(attempt));
        }
    }

    private static void quizHistory(HttpExchange e) throws Exception {
        if (!SmartCampusServer.requireRoles(e, "STUDENT", "FACULTY", "ADMIN")) return;
        Map<String, String> user = SmartCampusServer.session(e);
        String quizId = SmartCampusServer.param(e, "quiz_id");
        List<Map<String, String>> out = new ArrayList<>();
        for (var a : SmartCampusServer.tables.getOrDefault("quiz_attempts", List.of())) {
            if (!quizId.isBlank() && !quizId.equals(a.get("quiz_id"))) continue;
            if ("STUDENT".equals(user.get("role")) && !user.get("username").equals(a.get("username"))) continue;
            out.add(a);
        }
        out.sort((a, b) -> b.getOrDefault("submitted_at", "").compareTo(a.getOrDefault("submitted_at", "")));
        SmartCampusServer.send(e, 200, SmartCampusServer.array(out));
    }

    private static void quizLeaderboard(HttpExchange e) throws Exception {
        if (!SmartCampusServer.requireRoles(e, "STUDENT", "FACULTY", "ADMIN")) return;
        String quizId = SmartCampusServer.param(e, "quiz_id");
        List<Map<String, String>> rows = new ArrayList<>();
        for (var a : SmartCampusServer.tables.getOrDefault("quiz_attempts", List.of())) {
            if (!quizId.isBlank() && !quizId.equals(a.get("quiz_id"))) continue;
            rows.add(new LinkedHashMap<>(a));
        }
        rows.sort((a, b) -> {
            int cmp = Double.compare(parseDoubleSafe(b.get("percentage")), parseDoubleSafe(a.get("percentage")));
            if (cmp != 0) return cmp;
            return Integer.compare(parseIntSafe(b.get("score")), parseIntSafe(a.get("score")));
        });
        int rank = 1;
        for (var r : rows) r.put("rank", String.valueOf(rank++));
        SmartCampusServer.send(e, 200, SmartCampusServer.array(rows));
    }

    // =========================================================
    // 6. HOSTEL ATTENDANCE
    // =========================================================
    private static void hostelAttendance(HttpExchange e) throws Exception {
        if (!SmartCampusServer.requireRoles(e, "HOSTEL_STUDENT", "HOSTEL_WARDEN", "HOSTEL_ADMIN", "ADMIN")) return;
        Map<String, String> user = SmartCampusServer.session(e);
        String role = user.get("role");
        String method = e.getRequestMethod();
        if ("GET".equalsIgnoreCase(method)) {
            String date = SmartCampusServer.param(e, "date");
            List<Map<String, String>> out = new ArrayList<>();
            for (var r : SmartCampusServer.tables.getOrDefault("hostel_attendance", List.of())) {
                if ("HOSTEL_STUDENT".equals(role) && !user.get("username").equals(r.get("username"))) continue;
                if (!date.isBlank() && !date.equals(r.get("date"))) continue;
                out.add(r);
            }
            out.sort((a, b) -> b.getOrDefault("date", "").compareTo(a.getOrDefault("date", "")));
            SmartCampusServer.send(e, 200, SmartCampusServer.array(out));
            return;
        }
        if (!"POST".equalsIgnoreCase(method)) {
            SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Use GET or POST")));
            return;
        }
        if (!SmartCampusServer.requireRoles(e, "HOSTEL_WARDEN", "HOSTEL_ADMIN")) return;
        String body = SmartCampusServer.read(e);
        String username = JsonUtil.val(body, "username").trim();
        String date = JsonUtil.val(body, "date").trim();
        String status = JsonUtil.val(body, "status").trim().toUpperCase(Locale.ROOT);
        String remarks = JsonUtil.val(body, "remarks").trim();
        if (username.isBlank() || !Set.of("PRESENT", "ABSENT", "ON_LEAVE").contains(status)) {
            SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Student username and valid status (PRESENT, ABSENT, ON_LEAVE) are required")));
            return;
        }
        try { LocalDate.parse(date); } catch (Exception ex) {
            SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Date must use YYYY-MM-DD")));
            return;
        }
        Map<String, String> targetUser = null;
        for (var u : SmartCampusServer.tables.getOrDefault("users", List.of())) {
            if (username.equals(u.get("username")) && "HOSTEL_STUDENT".equals(u.get("role"))) {
                targetUser = u;
                break;
            }
        }
        if (targetUser == null) {
            SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Hostel student not found")));
            return;
        }
        String roomNumber = "Unassigned";
        Map<String, String> alloc = SmartCampusServer.activeAllocation(username);
        if (alloc != null) {
            Map<String, String> bed = SmartCampusServer.getById("hostel_beds", alloc.get("bed_id"));
            Map<String, String> room = bed == null ? null : SmartCampusServer.getById("hostel_rooms", bed.get("room_id"));
            if (room != null) roomNumber = room.getOrDefault("room_number", "Unassigned");
        }
        synchronized (SmartCampusServer.LOCK) {
            for (var existing : SmartCampusServer.tables.getOrDefault("hostel_attendance", List.of())) {
                if (username.equals(existing.get("username")) && date.equals(existing.get("date"))) {
                    SmartCampusServer.send(e, 409, SmartCampusServer.obj(SmartCampusServer.m("error", "Hostel attendance already recorded for " + username + " on " + date)));
                    return;
                }
            }
            Map<String, String> row = SmartCampusServer.m(
                    "username", username,
                    "student_name", targetUser.get("name"),
                    "date", date,
                    "status", status,
                    "room_number", roomNumber,
                    "marked_by", user.get("username"),
                    "marked_at", LocalDateTime.now().toString(),
                    "remarks", remarks
            );
            SmartCampusServer.add("hostel_attendance", row);
            SmartCampusServer.save();
            SmartCampusServer.send(e, 201, SmartCampusServer.obj(SmartCampusServer.m("ok", "true", "id", row.get("id"))));
        }
    }

    // =========================================================
    // 7. HEALTH DESK (SLOTS, APPOINTMENTS & RESTRICTED MEDICAL RECORDS)
    // =========================================================
    private static void healthSlots(HttpExchange e) throws Exception {
        if (!SmartCampusServer.requireRoles(e, "STUDENT", "HOSTEL_STUDENT", "FACULTY", "HEALTH_DESK", "ADMIN")) return;
        String method = e.getRequestMethod();
        if ("GET".equalsIgnoreCase(method)) {
            List<Map<String, String>> out = new ArrayList<>();
            for (var s : SmartCampusServer.tables.getOrDefault("health_slots", List.of())) {
                Map<String, String> copy = new LinkedHashMap<>(s);
                int cap = parseIntSafe(s.getOrDefault("capacity", "1"));
                int booked = parseIntSafe(s.getOrDefault("booked_count", "0"));
                copy.put("available_count", String.valueOf(Math.max(0, cap - booked)));
                out.add(copy);
            }
            SmartCampusServer.send(e, 200, SmartCampusServer.array(out));
            return;
        }
        if (!SmartCampusServer.requireRoles(e, "HEALTH_DESK", "ADMIN")) return;
        String body = SmartCampusServer.read(e);
        if ("POST".equalsIgnoreCase(method)) {
            String doctor = JsonUtil.val(body, "doctor_name").trim();
            String spec = JsonUtil.val(body, "specialization").trim();
            String date = JsonUtil.val(body, "date").trim();
            String start = JsonUtil.val(body, "start_time").trim();
            String end = JsonUtil.val(body, "end_time").trim();
            String room = JsonUtil.val(body, "room").trim();
            int cap = parseIntSafe(JsonUtil.val(body, "capacity").isBlank() ? "4" : JsonUtil.val(body, "capacity"));
            if (doctor.isBlank() || date.isBlank() || start.isBlank() || end.isBlank() || cap < 1) {
                SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Doctor name, date, start/end time, and capacity >= 1 are required")));
                return;
            }
            try { LocalDate.parse(date); } catch (Exception ex) {
                SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Date must use YYYY-MM-DD")));
                return;
            }
            synchronized (SmartCampusServer.LOCK) {
                Map<String, String> slot = SmartCampusServer.m(
                        "doctor_name", doctor,
                        "specialization", spec.isBlank() ? "General Medicine" : spec,
                        "date", date, "start_time", start, "end_time", end,
                        "room", room.isBlank() ? "Block B · Health Desk" : room,
                        "capacity", String.valueOf(cap),
                        "booked_count", "0",
                        "status", "AVAILABLE"
                );
                SmartCampusServer.add("health_slots", slot);
                SmartCampusServer.save();
                SmartCampusServer.send(e, 201, SmartCampusServer.obj(SmartCampusServer.m("ok", "true", "id", slot.get("id"))));
            }
            return;
        }
        if ("PUT".equalsIgnoreCase(method)) {
            String id = JsonUtil.val(body, "id").trim();
            String status = JsonUtil.val(body, "status").trim().toUpperCase(Locale.ROOT);
            if (!Set.of("AVAILABLE", "CANCELLED", "FULL").contains(status)) {
                SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Invalid slot status")));
                return;
            }
            synchronized (SmartCampusServer.LOCK) {
                Map<String, String> slot = SmartCampusServer.getById("health_slots", id);
                if (slot == null) { SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Slot not found"))); return; }
                slot.put("status", status);
                SmartCampusServer.save();
                SmartCampusServer.send(e, 200, SmartCampusServer.obj(SmartCampusServer.m("ok", "true")));
            }
            return;
        }
        SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Method not allowed")));
    }

    private static void healthAppointments(HttpExchange e) throws Exception {
        if (!SmartCampusServer.requireRoles(e, "STUDENT", "HOSTEL_STUDENT", "FACULTY", "HEALTH_DESK", "ADMIN")) return;
        Map<String, String> user = SmartCampusServer.session(e);
        String role = user.get("role");
        String method = e.getRequestMethod();
        if ("GET".equalsIgnoreCase(method)) {
            boolean staff = Set.of("HEALTH_DESK", "ADMIN").contains(role);
            List<Map<String, String>> out = new ArrayList<>();
            for (var a : SmartCampusServer.tables.getOrDefault("health_appointments", List.of())) {
                if (!staff && !user.get("username").equals(a.get("username"))) continue;
                out.add(a);
            }
            out.sort((a, b) -> b.getOrDefault("created_at", "").compareTo(a.getOrDefault("created_at", "")));
            SmartCampusServer.send(e, 200, SmartCampusServer.array(out));
            return;
        }
        String body = SmartCampusServer.read(e);
        if ("POST".equalsIgnoreCase(method)) {
            if (!SmartCampusServer.requireRoles(e, "STUDENT", "HOSTEL_STUDENT", "FACULTY")) return;
            String slotId = JsonUtil.val(body, "slot_id").trim();
            String reason = JsonUtil.val(body, "reason").trim();
            String urgency = JsonUtil.val(body, "urgency").isBlank() ? "ROUTINE" : JsonUtil.val(body, "urgency").trim().toUpperCase(Locale.ROOT);
            if (slotId.isBlank() || reason.isBlank()) {
                SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Select an available slot and enter a reason")));
                return;
            }
            synchronized (SmartCampusServer.LOCK) {
                Map<String, String> slot = SmartCampusServer.getById("health_slots", slotId);
                if (slot == null) { SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Appointment slot not found"))); return; }
                int cap = parseIntSafe(slot.getOrDefault("capacity", "1"));
                int booked = parseIntSafe(slot.getOrDefault("booked_count", "0"));
                if (!"AVAILABLE".equalsIgnoreCase(slot.get("status")) || booked >= cap) {
                    SmartCampusServer.send(e, 409, SmartCampusServer.obj(SmartCampusServer.m("error", "Selected appointment slot is full or unavailable")));
                    return;
                }
                boolean already = SmartCampusServer.tables.getOrDefault("health_appointments", List.of()).stream()
                        .anyMatch(a -> slotId.equals(a.get("slot_id")) && user.get("username").equals(a.get("username")) && "BOOKED".equals(a.get("status")));
                if (already) {
                    SmartCampusServer.send(e, 409, SmartCampusServer.obj(SmartCampusServer.m("error", "You already have a booked appointment in this slot")));
                    return;
                }
                booked++;
                slot.put("booked_count", String.valueOf(booked));
                if (booked >= cap) slot.put("status", "FULL");
                Map<String, String> appt = SmartCampusServer.m(
                        "slot_id", slotId,
                        "doctor_name", slot.get("doctor_name"),
                        "date", slot.get("date"),
                        "start_time", slot.get("start_time"),
                        "end_time", slot.get("end_time"),
                        "username", user.get("username"),
                        "patient_name", user.get("name"),
                        "patient_role", role,
                        "reason", reason,
                        "urgency", urgency,
                        "status", "BOOKED",
                        "created_at", LocalDateTime.now().toString()
                );
                SmartCampusServer.add("health_appointments", appt);
                SmartCampusServer.save();
                SmartCampusServer.send(e, 201, SmartCampusServer.obj(SmartCampusServer.m("ok", "true", "id", appt.get("id"))));
            }
            return;
        }
        if ("PUT".equalsIgnoreCase(method)) {
            String id = JsonUtil.val(body, "id").trim();
            String status = JsonUtil.val(body, "status").trim().toUpperCase(Locale.ROOT);
            if (!Set.of("BOOKED", "COMPLETED", "CANCELLED").contains(status)) {
                SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Invalid appointment status")));
                return;
            }
            synchronized (SmartCampusServer.LOCK) {
                Map<String, String> appt = SmartCampusServer.getById("health_appointments", id);
                if (appt == null) { SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Appointment not found"))); return; }
                if (!"HEALTH_DESK".equals(role) && !"ADMIN".equals(role)) {
                    if (!user.get("username").equals(appt.get("username")) || !"CANCELLED".equals(status)) {
                        SmartCampusServer.send(e, 403, SmartCampusServer.obj(SmartCampusServer.m("error", "You can only cancel your own appointments")));
                        return;
                    }
                }
                String prev = appt.get("status");
                appt.put("status", status);
                if ("CANCELLED".equals(status) && !"CANCELLED".equals(prev)) {
                    Map<String, String> slot = SmartCampusServer.getById("health_slots", appt.get("slot_id"));
                    if (slot != null) {
                        int booked = Math.max(0, parseIntSafe(slot.getOrDefault("booked_count", "1")) - 1);
                        slot.put("booked_count", String.valueOf(booked));
                        if ("FULL".equals(slot.get("status"))) slot.put("status", "AVAILABLE");
                    }
                }
                SmartCampusServer.save();
                SmartCampusServer.send(e, 200, SmartCampusServer.obj(SmartCampusServer.m("ok", "true")));
            }
            return;
        }
        SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Method not allowed")));
    }

    private static void healthRecords(HttpExchange e) throws Exception {
        // Strict medical record privacy: ONLY HEALTH_DESK (all records) and patient (own non-confidential summary)
        if (!SmartCampusServer.requireRoles(e, "HEALTH_DESK", "STUDENT", "HOSTEL_STUDENT", "FACULTY")) return;
        Map<String, String> user = SmartCampusServer.session(e);
        String role = user.get("role");
        String method = e.getRequestMethod();
        if ("GET".equalsIgnoreCase(method)) {
            boolean isHealthDesk = "HEALTH_DESK".equals(role);
            List<Map<String, String>> out = new ArrayList<>();
            for (var r : SmartCampusServer.tables.getOrDefault("health_records", List.of())) {
                if (!isHealthDesk && !user.get("username").equals(r.get("username"))) continue;
                Map<String, String> copy = new LinkedHashMap<>(r);
                if (!isHealthDesk) copy.put("confidential_notes", "[Restricted to Health Desk]");
                out.add(copy);
            }
            SmartCampusServer.send(e, 200, SmartCampusServer.array(out));
            return;
        }
        if (!"POST".equalsIgnoreCase(method)) {
            SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Use GET or POST")));
            return;
        }
        if (!SmartCampusServer.requireRoles(e, "HEALTH_DESK")) return;
        String body = SmartCampusServer.read(e);
        String appointmentId = JsonUtil.val(body, "appointment_id").trim();
        String patientUser = JsonUtil.val(body, "username").trim();
        String diagnosis = JsonUtil.val(body, "diagnosis").trim();
        String prescription = JsonUtil.val(body, "prescription").trim();
        if (diagnosis.isBlank() || prescription.isBlank()) {
            SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Diagnosis and prescription are required")));
            return;
        }
        synchronized (SmartCampusServer.LOCK) {
            Map<String, String> appt = appointmentId.isBlank() ? null : SmartCampusServer.getById("health_appointments", appointmentId);
            String resolvedUser = appt != null ? appt.get("username") : patientUser;
            String resolvedName = appt != null ? appt.get("patient_name") : "";
            if (resolvedName.isBlank()) {
                for (var u : SmartCampusServer.tables.getOrDefault("users", List.of())) {
                    if (resolvedUser.equals(u.get("username"))) { resolvedName = u.get("name"); break; }
                }
            }
            if (resolvedUser.isBlank() || resolvedName.isBlank()) {
                SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Valid appointment or patient username is required")));
                return;
            }
            if (appt != null) appt.put("status", "COMPLETED");
            Map<String, String> rec = SmartCampusServer.m(
                    "appointment_id", appointmentId,
                    "username", resolvedUser,
                    "patient_name", resolvedName,
                    "blood_group", JsonUtil.val(body, "blood_group"),
                    "allergies", JsonUtil.val(body, "allergies"),
                    "vitals", JsonUtil.val(body, "vitals"),
                    "diagnosis", diagnosis,
                    "prescription", prescription,
                    "confidential_notes", JsonUtil.val(body, "confidential_notes"),
                    "recorded_by", user.get("username"),
                    "recorded_at", LocalDateTime.now().toString()
            );
            SmartCampusServer.add("health_records", rec);
            SmartCampusServer.save();
            SmartCampusServer.send(e, 201, SmartCampusServer.obj(SmartCampusServer.m("ok", "true", "id", rec.get("id"))));
        }
    }

    // =========================================================
    // 8. CONFIGURABLE CAMPUS MAP
    // =========================================================
    private static void mapLocations(HttpExchange e) throws Exception {
        Map<String, String> user = SmartCampusServer.session(e);
        if (user == null) { SmartCampusServer.send(e, 401, SmartCampusServer.obj(SmartCampusServer.m("error", "Sign in required"))); return; }
        String method = e.getRequestMethod();
        if ("GET".equalsIgnoreCase(method)) {
            SmartCampusServer.send(e, 200, SmartCampusServer.array(new ArrayList<>(SmartCampusServer.tables.getOrDefault("campus_locations", List.of()))));
            return;
        }
        if (!SmartCampusServer.requireRoles(e, "ADMIN")) return;
        String body = SmartCampusServer.read(e);
        if ("POST".equalsIgnoreCase(method) || "PUT".equalsIgnoreCase(method)) {
            String id = JsonUtil.val(body, "id").trim();
            String code = JsonUtil.val(body, "code").trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9-]", "-");
            String name = JsonUtil.val(body, "name").trim();
            String type = JsonUtil.val(body, "type").trim().toUpperCase(Locale.ROOT);
            String building = JsonUtil.val(body, "building").trim();
            String floor = JsonUtil.val(body, "floor").trim();
            String qr = JsonUtil.val(body, "qr").trim().toUpperCase(Locale.ROOT);
            String desc = JsonUtil.val(body, "description").trim();
            if (name.isBlank() || building.isBlank() || floor.isBlank()) {
                SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Location name, building, and floor are required")));
                return;
            }
            synchronized (SmartCampusServer.LOCK) {
                Map<String, String> loc = id.isBlank() ? null : SmartCampusServer.getById("campus_locations", id);
                if (loc == null && !code.isBlank()) {
                    for (var existing : SmartCampusServer.tables.getOrDefault("campus_locations", List.of())) {
                        if (code.equalsIgnoreCase(existing.get("code"))) { loc = existing; break; }
                    }
                }
                if (loc == null) {
                    if (code.isBlank()) code = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-");
                    loc = new LinkedHashMap<>();
                    loc.put("code", code);
                    SmartCampusServer.add("campus_locations", loc);
                }
                loc.put("name", name);
                loc.put("type", type.isBlank() ? "FACILITY" : type);
                loc.put("building", building);
                loc.put("floor", floor);
                loc.put("x", JsonUtil.val(body, "x").isBlank() ? "50" : JsonUtil.val(body, "x"));
                loc.put("y", JsonUtil.val(body, "y").isBlank() ? "50" : JsonUtil.val(body, "y"));
                loc.put("qr", qr.isBlank() ? "QR-" + loc.get("code").toUpperCase(Locale.ROOT) : qr);
                loc.put("description", desc);
                String acc = JsonUtil.val(body, "accessible").trim();
                loc.put("accessible", acc.isBlank() ? "true" : String.valueOf(!"false".equalsIgnoreCase(acc)));
                String emTag = JsonUtil.val(body, "emergency_tag").trim().toUpperCase(Locale.ROOT);
                if (!emTag.isBlank()) loc.put("emergency_tag", emTag);
                String lat = JsonUtil.val(body, "latitude").trim();
                String lng = JsonUtil.val(body, "longitude").trim();
                if (!lat.isBlank()) loc.put("latitude", lat);
                if (!lng.isBlank()) loc.put("longitude", lng);
                loc.put("data_origin", "INSTITUTIONAL");
                SmartCampusServer.CAMPUS_GRAPH.reload(
                        SmartCampusServer.tables.getOrDefault("campus_locations", List.of()),
                        SmartCampusServer.tables.getOrDefault("campus_paths", List.of())
                );
                SmartCampusServer.save();
                SmartCampusServer.send(e, 200, SmartCampusServer.obj(loc));
            }
            return;
        }
        if ("DELETE".equalsIgnoreCase(method)) {
            String id = SmartCampusServer.param(e, "id");
            if (id.isBlank()) id = JsonUtil.val(body, "id").trim();
            final String targetId = id;
            synchronized (SmartCampusServer.LOCK) {
                boolean removed = SmartCampusServer.tables.getOrDefault("campus_locations", new ArrayList<>()).removeIf(r -> targetId.equals(r.get("id")) || targetId.equals(r.get("code")));
                if (!removed) { SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Location not found"))); return; }
                SmartCampusServer.CAMPUS_GRAPH.reload(
                        SmartCampusServer.tables.getOrDefault("campus_locations", List.of()),
                        SmartCampusServer.tables.getOrDefault("campus_paths", List.of())
                );
                SmartCampusServer.save();
                SmartCampusServer.send(e, 200, SmartCampusServer.obj(SmartCampusServer.m("ok", "true")));
            }
            return;
        }
        SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Method not allowed")));
    }

    private static void mapPaths(HttpExchange e) throws Exception {
        Map<String, String> user = SmartCampusServer.session(e);
        if (user == null) { SmartCampusServer.send(e, 401, SmartCampusServer.obj(SmartCampusServer.m("error", "Sign in required"))); return; }
        String method = e.getRequestMethod();
        if ("GET".equalsIgnoreCase(method)) {
            SmartCampusServer.send(e, 200, SmartCampusServer.array(new ArrayList<>(SmartCampusServer.tables.getOrDefault("campus_paths", List.of()))));
            return;
        }
        if (!SmartCampusServer.requireRoles(e, "ADMIN")) return;
        String body = SmartCampusServer.read(e);
        if ("POST".equalsIgnoreCase(method)) {
            String from = JsonUtil.val(body, "from_code").trim();
            String to = JsonUtil.val(body, "to_code").trim();
            String metres = JsonUtil.val(body, "metres").isBlank() ? "40" : JsonUtil.val(body, "metres").trim();
            String accessible = JsonUtil.val(body, "accessible").isBlank() ? "true" : JsonUtil.val(body, "accessible").trim();
            String mode = JsonUtil.val(body, "mode").isBlank() ? "WALK" : JsonUtil.val(body, "mode").trim().toUpperCase(Locale.ROOT);
            if (from.isBlank() || to.isBlank() || from.equals(to)) {
                SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Choose two distinct campus location codes")));
                return;
            }
            synchronized (SmartCampusServer.LOCK) {
                Map<String, String> p = SmartCampusServer.m(
                        "from_code", from, "to_code", to, "metres", metres,
                        "accessible", accessible, "mode", mode, "data_origin", "INSTITUTIONAL"
                );
                SmartCampusServer.add("campus_paths", p);
                SmartCampusServer.CAMPUS_GRAPH.reload(
                        SmartCampusServer.tables.getOrDefault("campus_locations", List.of()),
                        SmartCampusServer.tables.getOrDefault("campus_paths", List.of())
                );
                SmartCampusServer.save();
                SmartCampusServer.send(e, 201, SmartCampusServer.obj(p));
            }
            return;
        }
        if ("DELETE".equalsIgnoreCase(method)) {
            String id = SmartCampusServer.param(e, "id");
            if (id.isBlank()) id = JsonUtil.val(body, "id").trim();
            final String targetId = id;
            synchronized (SmartCampusServer.LOCK) {
                boolean removed = SmartCampusServer.tables.getOrDefault("campus_paths", new ArrayList<>()).removeIf(r -> targetId.equals(r.get("id")));
                if (!removed) { SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Path not found"))); return; }
                SmartCampusServer.CAMPUS_GRAPH.reload(
                        SmartCampusServer.tables.getOrDefault("campus_locations", List.of()),
                        SmartCampusServer.tables.getOrDefault("campus_paths", List.of())
                );
                SmartCampusServer.save();
                SmartCampusServer.send(e, 200, SmartCampusServer.obj(SmartCampusServer.m("ok", "true")));
            }
            return;
        }
        SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Method not allowed")));
    }

    // =========================================================
    // 9. EXISTING WORKFLOW COMPLETIONS (LIBRARY RETURN, MAINTENANCE COMPLETE, LOST&FOUND RESOLVE)
    // =========================================================
    private static void returnBook(HttpExchange e) throws Exception {
        if (!"POST".equalsIgnoreCase(e.getRequestMethod())) {
            SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Use POST")));
            return;
        }
        if (!SmartCampusServer.requireRoles(e, "STUDENT", "LIBRARY", "ADMIN")) return;
        Map<String, String> user = SmartCampusServer.session(e);
        String loanId = JsonUtil.val(SmartCampusServer.read(e), "loan_id").trim();
        if (loanId.isBlank()) {
            SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "loan_id is required")));
            return;
        }
        synchronized (SmartCampusServer.LOCK) {
            Map<String, String> loan = SmartCampusServer.getById("loans", loanId);
            if (loan == null) {
                SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Loan record not found")));
                return;
            }
            if ("STUDENT".equals(user.get("role")) && !user.get("username").equals(loan.get("username")) && !user.get("name").equalsIgnoreCase(loan.get("user"))) {
                SmartCampusServer.send(e, 403, SmartCampusServer.obj(SmartCampusServer.m("error", "You can only return your own borrowed books")));
                return;
            }
            if ("Returned".equalsIgnoreCase(loan.get("status"))) {
                SmartCampusServer.send(e, 409, SmartCampusServer.obj(SmartCampusServer.m("error", "Book is already returned")));
                return;
            }
            loan.put("status", "Returned");
            loan.put("returned_at", LocalDate.now().toString());
            Map<String, String> book = SmartCampusServer.getById("books", loan.get("book_id"));
            if (book != null) {
                int avail = parseIntSafe(book.getOrDefault("available", "0"));
                int copies = parseIntSafe(book.getOrDefault("copies", "1"));
                book.put("available", String.valueOf(Math.min(copies, avail + 1)));
            }
            SmartCampusServer.save();
            SmartCampusServer.send(e, 200, SmartCampusServer.obj(SmartCampusServer.m("ok", "true", "message", "Book returned successfully")));
        }
    }

    private static void completeMaintenance(HttpExchange e) throws Exception {
        if (!"POST".equalsIgnoreCase(e.getRequestMethod())) {
            SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Use POST")));
            return;
        }
        if (!SmartCampusServer.requireRoles(e, "ADMIN")) return;
        String id = JsonUtil.val(SmartCampusServer.read(e), "id").trim();
        synchronized (SmartCampusServer.LOCK) {
            Map<String, String> item = SmartCampusServer.getById("maintenance", id);
            if (item == null) {
                SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Maintenance item not found")));
                return;
            }
            item.put("status", "HEALTHY");
            item.put("usage_hours", "0");
            item.put("last_maintenance", LocalDate.now().toString());
            SmartCampusServer.save();
            SmartCampusServer.send(e, 200, SmartCampusServer.obj(SmartCampusServer.m("ok", "true")));
        }
    }

    private static void resolveLostFound(HttpExchange e) throws Exception {
        if (!"POST".equalsIgnoreCase(e.getRequestMethod())) {
            SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Use POST")));
            return;
        }
        if (!SmartCampusServer.requireRoles(e, "ADMIN", "STUDENT", "FACULTY")) return;
        Map<String, String> user = SmartCampusServer.session(e);
        String body = SmartCampusServer.read(e);
        String id = JsonUtil.val(body, "id").trim();
        synchronized (SmartCampusServer.LOCK) {
            Map<String, String> item = SmartCampusServer.getById("lostfound", id);
            if (item == null) {
                SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Lost & Found item not found")));
                return;
            }
            if (!"ADMIN".equals(user.get("role")) && !user.get("name").equalsIgnoreCase(item.get("reported_by"))) {
                SmartCampusServer.send(e, 403, SmartCampusServer.obj(SmartCampusServer.m("error", "Only an administrator or the reporter can mark this item claimed")));
                return;
            }
            item.put("status", "CLAIMED");
            item.put("resolved_by", user.get("name"));
            item.put("resolved_at", LocalDate.now().toString());
            SmartCampusServer.save();
            SmartCampusServer.send(e, 200, SmartCampusServer.obj(SmartCampusServer.m("ok", "true")));
        }
    }

    // =========================================================
    // 10. AUTH REGISTRATION, PASSWORD RESET, SESSION REFRESH & AUDIT
    // =========================================================
    private static void logAudit(String action, String actor, String target, String details) {
        SmartCampusServer.add("audit_logs", SmartCampusServer.m(
                "action", action, "actor", actor, "target", target,
                "details", details, "created_at", LocalDateTime.now().toString()
        ));
    }

    private static void registerStudent(HttpExchange e) throws Exception {
        if (!"POST".equalsIgnoreCase(e.getRequestMethod())) {
            SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Use POST")));
            return;
        }
        String body = SmartCampusServer.read(e);
        String username = JsonUtil.val(body, "username").trim();
        String password = JsonUtil.val(body, "password");
        String name = JsonUtil.val(body, "name").trim();
        String email = JsonUtil.val(body, "email").trim().toLowerCase(Locale.ROOT);
        String role = JsonUtil.val(body, "role").trim().toUpperCase(Locale.ROOT);
        if (role.isBlank()) role = "STUDENT";
        if (!Set.of("STUDENT", "FACULTY", "HOSTEL_STUDENT").contains(role)) {
            SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Self-registration supports Student, Faculty, or Hostel Student accounts.")));
            return;
        }
        String regNo = JsonUtil.val(body, "register_number").trim().toUpperCase(Locale.ROOT);
        String course = JsonUtil.val(body, "course").isBlank() ? "CS-DS" : JsonUtil.val(body, "course").trim();
        String semester = JsonUtil.val(body, "semester").isBlank() ? "1" : JsonUtil.val(body, "semester").trim();
        String phone = JsonUtil.val(body, "phone").trim();
        String address = JsonUtil.val(body, "address").trim();
        if (name.isBlank() || email.isBlank() || password.length() < 6) {
            SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Full name, valid email, and password (6+ chars) are required")));
            return;
        }
        synchronized (SmartCampusServer.LOCK) {
            if (username.isBlank()) {
                String base = email.contains("@") ? email.substring(0, email.indexOf('@')).replaceAll("[^a-z0-9._-]", "") : "user";
                if (base.length() < 3) base = "user_" + base;
                username = base;
                int suffix = 2;
                while (SmartCampusServer.findUserByIdentifier(username) != null) {
                    username = base + suffix;
                    suffix++;
                }
            } else if (username.length() < 3) {
                SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Username must be at least 3 characters")));
                return;
            }
            for (var u : SmartCampusServer.tables.getOrDefault("users", List.of())) {
                if (username.equalsIgnoreCase(u.get("username"))) {
                    SmartCampusServer.send(e, 409, SmartCampusServer.obj(SmartCampusServer.m("error", "Username is already taken")));
                    return;
                }
                if (!email.isBlank() && email.equalsIgnoreCase(u.getOrDefault("email", ""))) {
                    SmartCampusServer.send(e, 409, SmartCampusServer.obj(SmartCampusServer.m("error", "An account with this email already exists")));
                    return;
                }
            }
            if (!regNo.isBlank()) {
                for (var s : SmartCampusServer.tables.getOrDefault("students", List.of())) {
                    if (regNo.equalsIgnoreCase(s.getOrDefault("register_number", ""))) {
                        SmartCampusServer.send(e, 409, SmartCampusServer.obj(SmartCampusServer.m("error", "Register number already exists")));
                        return;
                    }
                }
            }
            Map<String, String> user = SmartCampusServer.m(
                    "username", username,
                    "password", SmartCampusServer.hashPassword(password),
                    "role", role,
                    "name", name,
                    "email", email,
                    "active", "true"
            );
            SmartCampusServer.add("users", user);
            String allocatedReg = "";
            if ("STUDENT".equals(role)) {
                Map<String, String> stu = SmartCampusServer.m(
                        "username", username, "name", name, "email", email, "course", course,
                        "department", course, "semester", semester, "year", "1",
                        "phone", phone, "address", address, "skills", "Java,Python",
                        "data_origin", "INSTITUTIONAL"
                );
                if (!regNo.isBlank()) stu.put("register_number", regNo);
                SmartCampusServer.add("students", stu);
                CampusDataSeeder.ensureAll();
                allocatedReg = stu.getOrDefault("register_number", "");
            } else {
                SmartCampusServer.ensureRoleProfile(user, course, course);
                CampusDataSeeder.ensureAll();
            }
            logAudit("USER_REGISTERED", username, user.get("id"), role + " · " + name);
            SmartCampusServer.save();
            String token = SmartCampusServer.createSessionToken(user);
            SmartCampusServer.send(e, 201, SmartCampusServer.obj(SmartCampusServer.m(
                    "ok", "true", "username", username, "email", email, "role", role,
                    "name", name, "register_number", allocatedReg, "token", token,
                    "message", "Account created successfully. You can now sign in."
            )));
        }
    }

    private static void passwordReset(HttpExchange e) throws Exception {
        if (!"POST".equalsIgnoreCase(e.getRequestMethod())) {
            SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Use POST")));
            return;
        }
        String body = SmartCampusServer.read(e);
        String newPassword = JsonUtil.val(body, "new_password");
        if (newPassword.length() < 6) {
            SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "New password must be at least 6 characters")));
            return;
        }
        Map<String, String> sessionUser = SmartCampusServer.session(e);
        String username = sessionUser != null ? sessionUser.get("username") : JsonUtil.val(body, "username").trim();
        String currentPassword = JsonUtil.val(body, "current_password");
        String verifyEmail = JsonUtil.val(body, "email").trim();
        String verifyReg = JsonUtil.val(body, "register_number").trim();
        if (username.isBlank()) {
            SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Username is required")));
            return;
        }
        synchronized (SmartCampusServer.LOCK) {
            Map<String, String> account = null;
            for (var u : SmartCampusServer.tables.getOrDefault("users", List.of())) {
                if (username.equalsIgnoreCase(u.get("username"))) { account = u; break; }
            }
            if (account == null) {
                SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Account not found")));
                return;
            }
            boolean verified = false;
            if (!currentPassword.isBlank()) {
                verified = SmartCampusServer.verifyPassword(currentPassword, account.getOrDefault("password", ""));
            } else if (!verifyEmail.isBlank() || !verifyReg.isBlank()) {
                if (verifyEmail.equalsIgnoreCase(account.getOrDefault("email", ""))) verified = true;
                for (var s : SmartCampusServer.tables.getOrDefault("students", List.of())) {
                    if (account.get("name").equalsIgnoreCase(s.get("name")) || username.equalsIgnoreCase(s.getOrDefault("username", ""))) {
                        if ((!verifyEmail.isBlank() && verifyEmail.equalsIgnoreCase(s.getOrDefault("email", "")))
                                || (!verifyReg.isBlank() && verifyReg.equalsIgnoreCase(s.getOrDefault("register_number", "")))) {
                            verified = true;
                            break;
                        }
                    }
                }
                for (var f : SmartCampusServer.tables.getOrDefault("faculty", List.of())) {
                    if (account.get("name").equalsIgnoreCase(f.get("name")) && !verifyEmail.isBlank() && verifyEmail.equalsIgnoreCase(f.getOrDefault("email", ""))) {
                        verified = true;
                        break;
                    }
                }
            }
            if (!verified) {
                SmartCampusServer.send(e, 403, SmartCampusServer.obj(SmartCampusServer.m("error", "Verification failed. Provide your current password or matching email / register number.")));
                return;
            }
            account.put("password", SmartCampusServer.hashPassword(newPassword));
            logAudit("PASSWORD_RESET", username, account.get("id"), "Password updated");
            SmartCampusServer.save();
            SmartCampusServer.send(e, 200, SmartCampusServer.obj(SmartCampusServer.m("ok", "true", "message", "Password updated successfully")));
        }
    }

    private static void authRefresh(HttpExchange e) throws Exception {
        if (!"POST".equalsIgnoreCase(e.getRequestMethod())) {
            SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Use POST")));
            return;
        }
        Map<String, String> user = SmartCampusServer.session(e);
        if (user == null) {
            SmartCampusServer.send(e, 401, SmartCampusServer.obj(SmartCampusServer.m("error", "Session expired. Please sign in again.")));
            return;
        }
        user.put("expires", String.valueOf(System.currentTimeMillis() + SmartCampusServer.SESSION_TTL));
        SmartCampusServer.send(e, 200, SmartCampusServer.obj(SmartCampusServer.m(
                "ok", "true", "username", user.get("username"),
                "name", user.get("name"), "role", user.get("role"),
                "expires", user.get("expires")
        )));
    }

    private static void techEventRegistrations(HttpExchange e) throws Exception {
        if (!SmartCampusServer.requireRoles(e, "STUDENT", "FACULTY", "ADMIN")) return;
        Map<String, String> user = SmartCampusServer.session(e);
        String method = e.getRequestMethod();
        if ("GET".equalsIgnoreCase(method)) {
            List<Map<String, String>> out = new ArrayList<>();
            for (var r : SmartCampusServer.tables.getOrDefault("technical_event_registrations", List.of())) {
                if ("STUDENT".equals(user.get("role")) && !user.get("username").equals(r.get("username"))) continue;
                out.add(r);
            }
            SmartCampusServer.send(e, 200, SmartCampusServer.array(out));
            return;
        }
        if (!"POST".equalsIgnoreCase(method)) {
            SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Use GET or POST")));
            return;
        }
        if (!SmartCampusServer.requireRoles(e, "STUDENT")) return;
        String eventId = JsonUtil.val(SmartCampusServer.read(e), "event_id").trim();
        Map<String, String> event = SmartCampusServer.getById("technical_events", eventId);
        if (event == null) {
            SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Technical event not found")));
            return;
        }
        synchronized (SmartCampusServer.LOCK) {
            for (var r : SmartCampusServer.tables.getOrDefault("technical_event_registrations", List.of())) {
                if (user.get("username").equals(r.get("username")) && eventId.equals(r.get("event_id"))) {
                    SmartCampusServer.send(e, 409, SmartCampusServer.obj(SmartCampusServer.m("error", "You are already registered for this technical event")));
                    return;
                }
            }
            Map<String, String> reg = SmartCampusServer.m(
                    "event_id", eventId, "event_title", event.get("title"),
                    "username", user.get("username"), "student_name", user.get("name"),
                    "status", "REGISTERED", "registered_at", LocalDateTime.now().toString()
            );
            SmartCampusServer.add("technical_event_registrations", reg);
            SmartCampusServer.save();
            SmartCampusServer.send(e, 201, SmartCampusServer.obj(SmartCampusServer.m("ok", "true", "id", reg.get("id"))));
        }
    }

    private static void assignmentSubmissions(HttpExchange e) throws Exception {
        if (!SmartCampusServer.requireRoles(e, "STUDENT", "FACULTY", "ADMIN")) return;
        Map<String, String> user = SmartCampusServer.session(e);
        String method = e.getRequestMethod();
        if ("GET".equalsIgnoreCase(method)) {
            List<Map<String, String>> out = new ArrayList<>();
            for (var s : SmartCampusServer.tables.getOrDefault("assignment_submissions", List.of())) {
                if ("STUDENT".equals(user.get("role")) && !user.get("username").equals(s.get("username"))) continue;
                out.add(s);
            }
            SmartCampusServer.send(e, 200, SmartCampusServer.array(out));
            return;
        }
        if ("PUT".equalsIgnoreCase(method)) {
            if (!SmartCampusServer.requireRoles(e, "FACULTY", "ADMIN")) return;
            String body = SmartCampusServer.read(e);
            String id = JsonUtil.val(body, "id").trim();
            String status = JsonUtil.val(body, "status").trim().toUpperCase(Locale.ROOT);
            String grade = JsonUtil.val(body, "grade").trim();
            String feedback = JsonUtil.val(body, "feedback").trim();
            if (id.isBlank() || !Set.of("SUBMITTED", "GRADED", "NEEDS_REVISION").contains(status)) {
                SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Provide submission id and valid status (GRADED or NEEDS_REVISION)")));
                return;
            }
            synchronized (SmartCampusServer.LOCK) {
                Map<String, String> sub = SmartCampusServer.getById("assignment_submissions", id);
                if (sub == null) {
                    SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Submission not found")));
                    return;
                }
                sub.put("status", status);
                if (!grade.isBlank()) sub.put("grade", grade);
                if (!feedback.isBlank()) sub.put("feedback", feedback);
                sub.put("reviewed_by", user.get("name"));
                sub.put("reviewed_at", LocalDateTime.now().toString());
                SmartCampusServer.save();
                SmartCampusServer.send(e, 200, SmartCampusServer.obj(SmartCampusServer.m("ok", "true")));
            }
            return;
        }
        if (!"POST".equalsIgnoreCase(method)) {
            SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Use GET, POST or PUT")));
            return;
        }
        if (!SmartCampusServer.requireRoles(e, "STUDENT")) return;
        String body = SmartCampusServer.read(e);
        String assignmentId = JsonUtil.val(body, "assignment_id").trim();
        String note = JsonUtil.val(body, "submission_note").trim();
        String link = JsonUtil.val(body, "submission_link").trim();
        Map<String, String> assignment = SmartCampusServer.getById("assignments", assignmentId);
        if (assignment == null) {
            SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Assignment not found")));
            return;
        }
        if (note.isBlank() && link.isBlank()) {
            SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Provide submission notes or a file/repository link")));
            return;
        }
        synchronized (SmartCampusServer.LOCK) {
            for (var s : SmartCampusServer.tables.getOrDefault("assignment_submissions", List.of())) {
                if (user.get("username").equals(s.get("username")) && assignmentId.equals(s.get("assignment_id"))) {
                    SmartCampusServer.send(e, 409, SmartCampusServer.obj(SmartCampusServer.m("error", "Assignment already submitted")));
                    return;
                }
            }
            Map<String, String> sub = SmartCampusServer.m(
                    "assignment_id", assignmentId, "assignment_title", assignment.get("title"),
                    "course", assignment.getOrDefault("course", ""),
                    "username", user.get("username"), "student_name", user.get("name"),
                    "submission_note", note, "submission_link", link,
                    "status", "SUBMITTED", "submitted_at", LocalDateTime.now().toString()
            );
            SmartCampusServer.add("assignment_submissions", sub);
            SmartCampusServer.save();
            SmartCampusServer.send(e, 201, SmartCampusServer.obj(SmartCampusServer.m("ok", "true", "id", sub.get("id"))));
        }
    }

    private static void campusAnnouncements(HttpExchange e) throws Exception {
        Map<String, String> user = SmartCampusServer.session(e);
        if (user == null) { SmartCampusServer.send(e, 401, SmartCampusServer.obj(SmartCampusServer.m("error", "Sign in required"))); return; }
        String method = e.getRequestMethod();
        if ("GET".equalsIgnoreCase(method)) {
            SmartCampusServer.send(e, 200, SmartCampusServer.array(new ArrayList<>(SmartCampusServer.tables.getOrDefault("announcements", List.of()))));
            return;
        }
        if (!SmartCampusServer.requireRoles(e, "ADMIN", "FACULTY", "EXAM_CONTROLLER", "HEALTH_DESK")) return;
        if ("POST".equalsIgnoreCase(method)) {
            String body = SmartCampusServer.read(e);
            String title = JsonUtil.val(body, "title").trim();
            String message = JsonUtil.val(body, "message").trim();
            String category = JsonUtil.val(body, "category").isBlank() ? "GENERAL" : JsonUtil.val(body, "category").trim().toUpperCase(Locale.ROOT);
            if (title.isBlank() || message.isBlank()) {
                SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Title and message are required")));
                return;
            }
            synchronized (SmartCampusServer.LOCK) {
                Map<String, String> ann = SmartCampusServer.m(
                        "title", title, "message", message, "category", category,
                        "published_by", user.get("name"), "published_role", user.get("role"),
                        "published_at", LocalDateTime.now().toString()
                );
                SmartCampusServer.add("announcements", ann);
                SmartCampusServer.save();
                SmartCampusServer.send(e, 201, SmartCampusServer.obj(SmartCampusServer.m("ok", "true", "id", ann.get("id"))));
            }
            return;
        }
        if ("DELETE".equalsIgnoreCase(method)) {
            String id = SmartCampusServer.param(e, "id");
            if (id.isBlank()) id = JsonUtil.val(SmartCampusServer.read(e), "id").trim();
            final String targetId = id;
            synchronized (SmartCampusServer.LOCK) {
                boolean removed = SmartCampusServer.tables.getOrDefault("announcements", new ArrayList<>()).removeIf(a ->
                        targetId.equals(a.get("id")) && ("ADMIN".equals(user.get("role")) || user.get("name").equalsIgnoreCase(a.get("published_by"))));
                if (!removed) {
                    SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Announcement not found or not permitted")));
                    return;
                }
                SmartCampusServer.save();
                SmartCampusServer.send(e, 200, SmartCampusServer.obj(SmartCampusServer.m("ok", "true")));
            }
            return;
        }
        SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Use GET, POST or DELETE")));
    }

    private static void hostelOutpass(HttpExchange e) throws Exception {
        if (!SmartCampusServer.requireRoles(e, "HOSTEL_STUDENT", "HOSTEL_WARDEN", "HOSTEL_ADMIN")) return;
        Map<String, String> user = SmartCampusServer.session(e);
        String role = user.get("role");
        String method = e.getRequestMethod();
        if ("GET".equalsIgnoreCase(method)) {
            List<Map<String, String>> out = new ArrayList<>();
            for (var o : SmartCampusServer.tables.getOrDefault("hostel_outpass", List.of())) {
                if ("HOSTEL_STUDENT".equals(role) && !user.get("username").equals(o.get("username"))) continue;
                out.add(o);
            }
            SmartCampusServer.send(e, 200, SmartCampusServer.array(out));
            return;
        }
        String body = SmartCampusServer.read(e);
        if ("POST".equalsIgnoreCase(method)) {
            if (!SmartCampusServer.requireRoles(e, "HOSTEL_STUDENT")) return;
            String destination = JsonUtil.val(body, "destination").trim();
            String reason = JsonUtil.val(body, "reason").trim();
            String outTime = JsonUtil.val(body, "out_time").trim();
            String inTime = JsonUtil.val(body, "in_time").trim();
            if (destination.isBlank() || reason.isBlank() || outTime.isBlank() || inTime.isBlank()) {
                SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Destination, reason, out_time, and in_time are required")));
                return;
            }
            synchronized (SmartCampusServer.LOCK) {
                Map<String, String> row = SmartCampusServer.m(
                        "username", user.get("username"), "student_name", user.get("name"),
                        "destination", destination, "reason", reason,
                        "out_time", outTime, "in_time", inTime,
                        "status", "PENDING", "requested_at", LocalDateTime.now().toString()
                );
                SmartCampusServer.add("hostel_outpass", row);
                SmartCampusServer.save();
                SmartCampusServer.send(e, 201, SmartCampusServer.obj(SmartCampusServer.m("ok", "true", "id", row.get("id"))));
            }
            return;
        }
        if ("PUT".equalsIgnoreCase(method)) {
            if (!SmartCampusServer.requireRoles(e, "HOSTEL_WARDEN", "HOSTEL_ADMIN")) return;
            String id = JsonUtil.val(body, "id").trim();
            String decision = JsonUtil.val(body, "decision").trim().toUpperCase(Locale.ROOT);
            if (!Set.of("APPROVED", "REJECTED", "RETURNED").contains(decision)) {
                SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Decision must be APPROVED, REJECTED, or RETURNED")));
                return;
            }
            synchronized (SmartCampusServer.LOCK) {
                Map<String, String> row = SmartCampusServer.getById("hostel_outpass", id);
                if (row == null) { SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Outpass not found"))); return; }
                row.put("status", decision);
                row.put("reviewed_by", user.get("username"));
                row.put("reviewed_at", LocalDateTime.now().toString());
                SmartCampusServer.save();
                SmartCampusServer.send(e, 200, SmartCampusServer.obj(SmartCampusServer.m("ok", "true")));
            }
            return;
        }
        SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Method not allowed")));
    }

    private static void hostelVisitors(HttpExchange e) throws Exception {
        if (!SmartCampusServer.requireRoles(e, "HOSTEL_WARDEN", "HOSTEL_ADMIN", "HOSTEL_STUDENT")) return;
        Map<String, String> user = SmartCampusServer.session(e);
        String method = e.getRequestMethod();
        if ("GET".equalsIgnoreCase(method)) {
            List<Map<String, String>> out = new ArrayList<>();
            for (var v : SmartCampusServer.tables.getOrDefault("hostel_visitors", List.of())) {
                if ("HOSTEL_STUDENT".equals(user.get("role")) && !user.get("username").equals(v.get("student_username"))) continue;
                out.add(v);
            }
            SmartCampusServer.send(e, 200, SmartCampusServer.array(out));
            return;
        }
        if (!SmartCampusServer.requireRoles(e, "HOSTEL_WARDEN", "HOSTEL_ADMIN")) return;
        String body = SmartCampusServer.read(e);
        if ("POST".equalsIgnoreCase(method)) {
            String visitor = JsonUtil.val(body, "visitor_name").trim();
            String stuUser = JsonUtil.val(body, "student_username").trim();
            String relation = JsonUtil.val(body, "relation").trim();
            String purpose = JsonUtil.val(body, "purpose").trim();
            if (visitor.isBlank() || stuUser.isBlank()) {
                SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Visitor name and student username are required")));
                return;
            }
            synchronized (SmartCampusServer.LOCK) {
                Map<String, String> v = SmartCampusServer.m(
                        "visitor_name", visitor, "student_username", stuUser,
                        "relation", relation, "purpose", purpose,
                        "status", "CHECKED_IN", "check_in", LocalDateTime.now().toString(),
                        "logged_by", user.get("username")
                );
                SmartCampusServer.add("hostel_visitors", v);
                SmartCampusServer.save();
                SmartCampusServer.send(e, 201, SmartCampusServer.obj(SmartCampusServer.m("ok", "true", "id", v.get("id"))));
            }
            return;
        }
        if ("PUT".equalsIgnoreCase(method)) {
            String id = JsonUtil.val(body, "id").trim();
            synchronized (SmartCampusServer.LOCK) {
                Map<String, String> v = SmartCampusServer.getById("hostel_visitors", id);
                if (v == null) { SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Visitor record not found"))); return; }
                v.put("status", "CHECKED_OUT");
                v.put("check_out", LocalDateTime.now().toString());
                SmartCampusServer.save();
                SmartCampusServer.send(e, 200, SmartCampusServer.obj(SmartCampusServer.m("ok", "true")));
            }
            return;
        }
        SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Method not allowed")));
    }

    private static void hostelWardens(HttpExchange e) throws Exception {
        if (!SmartCampusServer.requireRoles(e, "HOSTEL_ADMIN", "ADMIN")) return;
        String method = e.getRequestMethod();
        if ("GET".equalsIgnoreCase(method)) {
            List<Map<String, String>> out = new ArrayList<>();
            for (var u : SmartCampusServer.tables.getOrDefault("users", List.of())) {
                if ("HOSTEL_WARDEN".equals(u.get("role"))) {
                    out.add(SmartCampusServer.m(
                            "id", u.get("id"), "username", u.get("username"),
                            "name", u.get("name"), "hostel_assigned", u.getOrDefault("hostel_assigned", "All Hostels"),
                            "active", u.getOrDefault("active", "true")
                    ));
                }
            }
            SmartCampusServer.send(e, 200, SmartCampusServer.array(out));
            return;
        }
        if ("POST".equalsIgnoreCase(method)) {
            String body = SmartCampusServer.read(e);
            String username = JsonUtil.val(body, "username").trim();
            String name = JsonUtil.val(body, "name").trim();
            String password = JsonUtil.val(body, "password");
            String hostel = JsonUtil.val(body, "hostel_assigned").trim();
            if (username.isBlank() || name.isBlank() || password.length() < 8) {
                SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Username, name, and password (8+ chars) are required")));
                return;
            }
            synchronized (SmartCampusServer.LOCK) {
                for (var u : SmartCampusServer.tables.getOrDefault("users", List.of())) {
                    if (username.equalsIgnoreCase(u.get("username"))) {
                        SmartCampusServer.send(e, 409, SmartCampusServer.obj(SmartCampusServer.m("error", "Username already exists")));
                        return;
                    }
                }
                SmartCampusServer.add("users", SmartCampusServer.m(
                        "username", username, "password", SmartCampusServer.hashPassword(password),
                        "role", "HOSTEL_WARDEN", "name", name,
                        "hostel_assigned", hostel.isBlank() ? "All Hostels" : hostel,
                        "active", "true"
                ));
                logAudit("WARDEN_CREATED", SmartCampusServer.session(e).get("username"), username, name);
                SmartCampusServer.save();
                SmartCampusServer.send(e, 201, SmartCampusServer.obj(SmartCampusServer.m("ok", "true")));
            }
            return;
        }
        SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Use GET or POST")));
    }

    // =========================================================
    // 11. PLACEMENTS & INTERNSHIPS
    // =========================================================
    private static void placements(HttpExchange e) throws Exception {
        if (!SmartCampusServer.requireRoles(e, "STUDENT", "FACULTY", "ADMIN")) return;
        Map<String, String> user = SmartCampusServer.session(e);
        String role = user.get("role");
        String method = e.getRequestMethod();
        if ("GET".equalsIgnoreCase(method)) {
            List<Map<String, String>> drives = new ArrayList<>(SmartCampusServer.tables.getOrDefault("placement_drives", List.of()));
            List<Map<String, String>> apps = new ArrayList<>();
            for (var a : SmartCampusServer.tables.getOrDefault("placement_applications", List.of())) {
                if ("STUDENT".equals(role) && !user.get("username").equals(a.get("username"))) continue;
                apps.add(a);
            }
            SmartCampusServer.send(e, 200, SmartCampusServer.obj2(
                    "drives", SmartCampusServer.array(drives),
                    "applications", SmartCampusServer.array(apps)
            ));
            return;
        }
        if ("POST".equalsIgnoreCase(method)) {
            if (!SmartCampusServer.requireRoles(e, "ADMIN", "FACULTY")) return;
            String body = SmartCampusServer.read(e);
            String company = JsonUtil.val(body, "company").trim();
            String title = JsonUtil.val(body, "title").trim();
            String type = JsonUtil.val(body, "drive_type").isBlank() ? "FULL_TIME" : JsonUtil.val(body, "drive_type").trim().toUpperCase(Locale.ROOT);
            String ctc = JsonUtil.val(body, "package_ctc").trim();
            String minCgpa = JsonUtil.val(body, "min_cgpa").isBlank() ? "6.0" : JsonUtil.val(body, "min_cgpa").trim();
            String location = JsonUtil.val(body, "location").trim();
            String deadline = JsonUtil.val(body, "deadline").trim();
            String desc = JsonUtil.val(body, "description").trim();
            if (company.isBlank() || title.isBlank() || ctc.isBlank()) {
                SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Company, role title, and package/stipend are required")));
                return;
            }
            if (!deadline.isBlank()) {
                try { LocalDate.parse(deadline); } catch (Exception invalid) {
                    SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Deadline must use YYYY-MM-DD")));
                    return;
                }
            }
            synchronized (SmartCampusServer.LOCK) {
                Map<String, String> d = SmartCampusServer.m(
                        "company", company, "title", title, "drive_type", type,
                        "package_ctc", ctc, "min_cgpa", minCgpa,
                        "location", location.isBlank() ? "Campus / Remote" : location,
                        "deadline", deadline.isBlank() ? LocalDate.now().plusDays(20).toString() : deadline,
                        "description", desc, "status", "OPEN",
                        "posted_by", user.get("username"),
                        "created_at", LocalDateTime.now().toString(),
                        "data_origin", "INSTITUTIONAL"
                );
                SmartCampusServer.add("placement_drives", d);
                logAudit("PLACEMENT_POSTED", user.get("username"), d.get("id"), company + " - " + title);
                SmartCampusServer.save();
                SmartCampusServer.send(e, 201, SmartCampusServer.obj(SmartCampusServer.m("ok", "true", "id", d.get("id"))));
            }
            return;
        }
        SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Use GET or POST")));
    }

    private static void placementApply(HttpExchange e) throws Exception {
        if (!"POST".equalsIgnoreCase(e.getRequestMethod())) {
            SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Use POST")));
            return;
        }
        if (!SmartCampusServer.requireRoles(e, "STUDENT")) return;
        Map<String, String> user = SmartCampusServer.session(e);
        String body = SmartCampusServer.read(e);
        String driveId = JsonUtil.val(body, "drive_id").trim();
        String resume = JsonUtil.val(body, "resume_link").trim();
        String note = JsonUtil.val(body, "skills_note").trim();
        Map<String, String> drive = SmartCampusServer.getById("placement_drives", driveId);
        if (drive == null) {
            SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Placement drive not found")));
            return;
        }
        if (!"OPEN".equalsIgnoreCase(drive.getOrDefault("status", "OPEN"))) {
            SmartCampusServer.send(e, 409, SmartCampusServer.obj(SmartCampusServer.m("error", "Applications for this drive are closed")));
            return;
        }
        synchronized (SmartCampusServer.LOCK) {
            for (var a : SmartCampusServer.tables.getOrDefault("placement_applications", List.of())) {
                if (user.get("username").equals(a.get("username")) && driveId.equals(a.get("drive_id"))) {
                    SmartCampusServer.send(e, 409, SmartCampusServer.obj(SmartCampusServer.m("error", "You have already applied to this placement drive")));
                    return;
                }
            }
            Map<String, String> stu = findStudent(user);
            Map<String, String> app = SmartCampusServer.m(
                    "drive_id", driveId,
                    "company", drive.get("company"),
                    "title", drive.get("title"),
                    "username", user.get("username"),
                    "student_name", user.get("name"),
                    "register_number", stu == null ? "" : stu.getOrDefault("register_number", ""),
                    "course", stu == null ? "" : stu.getOrDefault("course", ""),
                    "resume_link", resume,
                    "skills_note", note,
                    "status", "APPLIED",
                    "applied_at", LocalDateTime.now().toString()
            );
            SmartCampusServer.add("placement_applications", app);
            SmartCampusServer.save();
            SmartCampusServer.send(e, 201, SmartCampusServer.obj(SmartCampusServer.m("ok", "true", "id", app.get("id"))));
        }
    }

    private static void placementReview(HttpExchange e) throws Exception {
        if (!"POST".equalsIgnoreCase(e.getRequestMethod())) {
            SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Use POST")));
            return;
        }
        if (!SmartCampusServer.requireRoles(e, "ADMIN", "FACULTY")) return;
        Map<String, String> user = SmartCampusServer.session(e);
        String body = SmartCampusServer.read(e);
        String id = JsonUtil.val(body, "id").trim();
        String status = JsonUtil.val(body, "status").trim().toUpperCase(Locale.ROOT);
        if (!Set.of("SHORTLISTED", "SELECTED", "REJECTED", "APPLIED").contains(status)) {
            SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Status must be SHORTLISTED, SELECTED, or REJECTED")));
            return;
        }
        synchronized (SmartCampusServer.LOCK) {
            Map<String, String> app = SmartCampusServer.getById("placement_applications", id);
            if (app == null) {
                SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "Application not found")));
                return;
            }
            app.put("status", status);
            app.put("reviewed_by", user.get("username"));
            app.put("reviewed_at", LocalDateTime.now().toString());
            logAudit("PLACEMENT_REVIEWED", user.get("username"), id, status);
            SmartCampusServer.save();
            SmartCampusServer.send(e, 200, SmartCampusServer.obj(SmartCampusServer.m("ok", "true", "status", status)));
        }
    }

    private static void auditLogs(HttpExchange e) throws Exception {
        if (!SmartCampusServer.requireRoles(e, "ADMIN")) return;
        List<Map<String, String>> out = new ArrayList<>(SmartCampusServer.tables.getOrDefault("audit_logs", List.of()));
        out.sort((a, b) -> b.getOrDefault("created_at", "").compareTo(a.getOrDefault("created_at", "")));
        SmartCampusServer.send(e, 200, SmartCampusServer.array(out));
    }

    // =========================================================
    // 12. NAVIGATION EMERGENCY SHORTCUTS & ADMIN GOVERNANCE
    // =========================================================
    private static void navEmergency(HttpExchange e) throws Exception {
        if (SmartCampusServer.session(e) == null) {
            SmartCampusServer.send(e, 401, SmartCampusServer.obj(SmartCampusServer.m("error", "Sign in required")));
            return;
        }
        SmartCampusServer.send(e, 200, SmartCampusServer.array(SmartCampusServer.CAMPUS_GRAPH.emergencyShortcuts()));
    }

    private static void adminUsers(HttpExchange e) throws Exception {
        if (!SmartCampusServer.requireRoles(e, "ADMIN")) return;
        Map<String, String> actor = SmartCampusServer.session(e);
        String method = e.getRequestMethod();
        if ("GET".equalsIgnoreCase(method)) {
            List<Map<String, String>> out = new ArrayList<>();
            for (var u : SmartCampusServer.tables.getOrDefault("users", List.of())) {
                out.add(SmartCampusServer.m(
                        "id", u.getOrDefault("id", ""),
                        "username", u.getOrDefault("username", ""),
                        "name", u.getOrDefault("name", ""),
                        "email", u.getOrDefault("email", ""),
                        "role", u.getOrDefault("role", "STUDENT"),
                        "active", u.getOrDefault("active", "true"),
                        "created_at", u.getOrDefault("created_at", "")
                ));
            }
            SmartCampusServer.send(e, 200, SmartCampusServer.array(out));
            return;
        }
        String body = SmartCampusServer.read(e);
        Set<String> validRoles = Set.of("STUDENT", "FACULTY", "ADMIN", "HOSTEL_STUDENT", "HOSTEL_WARDEN", "HOSTEL_ADMIN", "EXAM_CONTROLLER", "HEALTH_DESK", "LIBRARY", "SECURITY");
        if ("POST".equalsIgnoreCase(method)) {
            String username = JsonUtil.val(body, "username").trim();
            String password = JsonUtil.val(body, "password");
            String name = JsonUtil.val(body, "name").trim();
            String email = JsonUtil.val(body, "email").trim().toLowerCase(Locale.ROOT);
            String role = JsonUtil.val(body, "role").trim().toUpperCase(Locale.ROOT);
            if (username.length() < 3 || name.isBlank() || password.length() < 6 || !validRoles.contains(role)) {
                SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Valid username (3+), name, password (6+), and role are required")));
                return;
            }
            synchronized (SmartCampusServer.LOCK) {
                if (SmartCampusServer.findUserByIdentifier(username) != null || (!email.isBlank() && SmartCampusServer.findUserByIdentifier(email) != null)) {
                    SmartCampusServer.send(e, 409, SmartCampusServer.obj(SmartCampusServer.m("error", "Username or email already exists")));
                    return;
                }
                Map<String, String> u = SmartCampusServer.m(
                        "username", username,
                        "password", SmartCampusServer.hashPassword(password),
                        "role", role,
                        "name", name,
                        "email", email,
                        "active", "true",
                        "created_at", LocalDateTime.now().toString()
                );
                SmartCampusServer.add("users", u);
                SmartCampusServer.ensureRoleProfile(u, JsonUtil.val(body, "course").trim(), JsonUtil.val(body, "department").trim());
                CampusDataSeeder.ensureAll();
                logAudit("ADMIN_USER_CREATED", actor.get("username"), username, role + " · " + name);
                SmartCampusServer.save();
                SmartCampusServer.send(e, 201, SmartCampusServer.obj(SmartCampusServer.m("ok", "true", "id", u.get("id"))));
            }
            return;
        }
        if ("PUT".equalsIgnoreCase(method)) {
            String username = JsonUtil.val(body, "username").trim();
            String id = JsonUtil.val(body, "id").trim();
            String newRole = JsonUtil.val(body, "role").trim().toUpperCase(Locale.ROOT);
            String active = JsonUtil.val(body, "active").trim().toLowerCase(Locale.ROOT);
            synchronized (SmartCampusServer.LOCK) {
                Map<String, String> target = null;
                for (var u : SmartCampusServer.tables.getOrDefault("users", List.of())) {
                    if ((!id.isBlank() && id.equals(u.get("id"))) || (!username.isBlank() && username.equalsIgnoreCase(u.get("username")))) {
                        target = u;
                        break;
                    }
                }
                if (target == null) {
                    SmartCampusServer.send(e, 404, SmartCampusServer.obj(SmartCampusServer.m("error", "User account not found")));
                    return;
                }
                if (actor.get("username").equalsIgnoreCase(target.get("username")) && ("false".equals(active) || (!newRole.isBlank() && !"ADMIN".equals(newRole)))) {
                    SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Cannot disable or demote your own active admin account")));
                    return;
                }
                if (!newRole.isBlank()) {
                    if (!validRoles.contains(newRole)) {
                        SmartCampusServer.send(e, 400, SmartCampusServer.obj(SmartCampusServer.m("error", "Invalid role")));
                        return;
                    }
                    target.put("role", newRole);
                }
                if (!active.isBlank()) {
                    target.put("active", "false".equals(active) ? "false" : "true");
                }
                logAudit("ADMIN_USER_UPDATED", actor.get("username"), target.get("username"), "role=" + target.get("role") + ", active=" + target.get("active"));
                SmartCampusServer.save();
                SmartCampusServer.send(e, 200, SmartCampusServer.obj(SmartCampusServer.m("ok", "true")));
            }
            return;
        }
        SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Use GET, POST or PUT")));
    }

    private static void adminAnalytics(HttpExchange e) throws Exception {
        if (!SmartCampusServer.requireRoles(e, "ADMIN")) return;
        int totalAtt = SmartCampusServer.tables.getOrDefault("attendance", List.of()).size();
        long presentAtt = SmartCampusServer.tables.getOrDefault("attendance", List.of()).stream()
                .filter(r -> "Present".equalsIgnoreCase(r.get("status")) || "HACKATHON_CREDIT".equalsIgnoreCase(r.get("status"))).count();
        String attRate = totalAtt == 0 ? "0.0" : String.format(Locale.ROOT, "%.1f", presentAtt * 100.0 / totalAtt);
        long openTickets = SmartCampusServer.tables.getOrDefault("helpdesk", List.of()).stream()
                .filter(t -> !"RESOLVED".equalsIgnoreCase(t.get("status"))).count();
        long activeLoans = SmartCampusServer.tables.getOrDefault("loans", List.of()).stream()
                .filter(l -> !"Returned".equalsIgnoreCase(l.get("status"))).count();
        java.math.BigDecimal feeCollected = java.math.BigDecimal.ZERO;
        for (var tx : SmartCampusServer.tables.getOrDefault("fee_transactions", List.of())) {
            if ("PAID".equalsIgnoreCase(tx.get("status"))) {
                try { feeCollected = feeCollected.add(new java.math.BigDecimal(tx.getOrDefault("amount_rupees", "0"))); } catch (Exception ignored) {}
            }
        }
        SmartCampusServer.send(e, 200, SmartCampusServer.obj(SmartCampusServer.m(
                "users", String.valueOf(SmartCampusServer.tables.getOrDefault("users", List.of()).size()),
                "students", String.valueOf(SmartCampusServer.tables.getOrDefault("students", List.of()).size()),
                "faculty", String.valueOf(SmartCampusServer.tables.getOrDefault("faculty", List.of()).size()),
                "departments", String.valueOf(SmartCampusServer.tables.getOrDefault("departments", List.of()).size()),
                "courses", String.valueOf(SmartCampusServer.tables.getOrDefault("courses", List.of()).size()),
                "campus_locations", String.valueOf(SmartCampusServer.tables.getOrDefault("campus_locations", List.of()).size()),
                "attendance_rate", attRate,
                "open_tickets", String.valueOf(openTickets),
                "active_loans", String.valueOf(activeLoans),
                "placement_drives", String.valueOf(SmartCampusServer.tables.getOrDefault("placement_drives", List.of()).size()),
                "announcements", String.valueOf(SmartCampusServer.tables.getOrDefault("announcements", List.of()).size()),
                "fee_collected_inr", feeCollected.toPlainString(),
                "cloud_persistence", String.valueOf(CloudSyncStore.isConfigured()),
                "cloud_sync_reason", CloudSyncStore.diagnosticReason(),
                "firebase_configured", String.valueOf(SmartCampusServer.firebaseApiKey() != null)
        )));
    }

    private static void adminCloudSync(HttpExchange e) throws Exception {
        if (!SmartCampusServer.requireRoles(e, "ADMIN")) return;
        String method = e.getRequestMethod();
        if (!"GET".equalsIgnoreCase(method) && !"POST".equalsIgnoreCase(method)) {
            SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Use GET or POST")));
            return;
        }
        Map<String, String> res = CloudSyncStore.testReadWrite();
        res.put("last_load_ok", String.valueOf(CloudSyncStore.isLastLoadOk()));
        res.put("last_save_ok", String.valueOf(CloudSyncStore.isLastSaveOk()));
        SmartCampusServer.send(e, "true".equals(res.get("ok")) ? 200 : 503, SmartCampusServer.obj(res));
    }

    private static void adminSettings(HttpExchange e) throws Exception {
        if (!SmartCampusServer.requireRoles(e, "ADMIN")) return;
        String method = e.getRequestMethod();
        List<Map<String, String>> list = SmartCampusServer.tables.computeIfAbsent("system_settings", k -> new ArrayList<>());
        if (list.isEmpty()) {
            SmartCampusServer.add("system_settings", SmartCampusServer.m(
                    "campus_name", "GM University · Smart Campus 360",
                    "academic_term", "2026–27 Odd Semester",
                    "attendance_threshold", "75",
                    "self_registration_enabled", "true",
                    "maintenance_banner", ""
            ));
        }
        Map<String, String> cfg = list.get(0);
        if ("GET".equalsIgnoreCase(method)) {
            Map<String, String> out = new LinkedHashMap<>(cfg);
            out.put("cloud_persistence", String.valueOf(CloudSyncStore.isConfigured()));
            out.put("cloud_sync_reason", CloudSyncStore.diagnosticReason());
            out.put("firebase_auth_configured", String.valueOf(SmartCampusServer.firebaseApiKey() != null));
            out.put("data_version", String.valueOf(SmartCampusServer.DATA_VERSION.get()));
            SmartCampusServer.send(e, 200, SmartCampusServer.obj(out));
            return;
        }
        if ("POST".equalsIgnoreCase(method) || "PUT".equalsIgnoreCase(method)) {
            String body = SmartCampusServer.read(e);
            Map<String, String> actor = SmartCampusServer.session(e);
            synchronized (SmartCampusServer.LOCK) {
                for (String key : List.of("campus_name", "academic_term", "attendance_threshold", "self_registration_enabled", "maintenance_banner")) {
                    String val = JsonUtil.val(body, key).trim();
                    if (!val.isBlank() || "maintenance_banner".equals(key)) {
                        cfg.put(key, val);
                    }
                }
                cfg.put("updated_by", actor.get("username"));
                cfg.put("updated_at", LocalDateTime.now().toString());
                logAudit("SYSTEM_SETTINGS_UPDATED", actor.get("username"), "system_settings", cfg.getOrDefault("academic_term", ""));
                SmartCampusServer.save();
                SmartCampusServer.send(e, 200, SmartCampusServer.obj(SmartCampusServer.m("ok", "true")));
            }
            return;
        }
        SmartCampusServer.send(e, 405, SmartCampusServer.obj(SmartCampusServer.m("error", "Use GET or POST")));
    }

    private static String str(Object o) { return o == null ? "" : String.valueOf(o).trim(); }
    private static int parseIntSafe(String s) { try { return Integer.parseInt(s.trim()); } catch (Exception e) { return 0; } }
    private static double parseDoubleSafe(String s) { try { return Double.parseDouble(s.trim()); } catch (Exception e) { return 0.0; } }
}
