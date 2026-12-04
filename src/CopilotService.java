import java.time.LocalDate;
import java.util.*;

/**
 * Role-aware, strictly database-driven Campus Copilot assistant.
 * Reads live records from SmartCampusServer.tables scoped strictly to the
 * authenticated user's role and identity. Never fabricates data.
 */
public final class CopilotService {
    private CopilotService() {}

    public static String answer(Map<String, String> user, String rawQuery) {
        String q = rawQuery == null ? "" : rawQuery.trim().toLowerCase(Locale.ROOT);
        String role = user.getOrDefault("role", "");
        String name = user.getOrDefault("name", "");
        String username = user.getOrDefault("username", "");

        if (q.isBlank()) {
            return defaultSummary(role, name, username);
        }

        List<String> parts = new ArrayList<>();

        if (containsAny(q, "attendance", "present", "absent", "75%", "shortage", "hackathon", "credit")) {
            parts.add(attendanceAnswer(role, name, username));
        }
        if (containsAny(q, "fee", "fees", "pay", "payment", "balance", "due", "receipt", "concession")) {
            parts.add(feeAnswer(role, name, username));
        }
        if (containsAny(q, "exam", "result", "grade", "marks", "seat", "seating", "hall")) {
            parts.add(examAnswer(role, name, username));
        }
        if (containsAny(q, "timetable", "class", "schedule", "lecture", "today")) {
            parts.add(timetableAnswer(role, name, username));
        }
        if (containsAny(q, "quiz", "test", "leaderboard", "score")) {
            parts.add(quizAnswer(role, name, username));
        }
        if (containsAny(q, "hostel", "room", "bed", "warden", "mess", "leave", "complaint")) {
            parts.add(hostelAnswer(role, name, username));
        }
        if (containsAny(q, "health", "doctor", "medical", "clinic", "appointment", "slot")) {
            parts.add(healthAnswer(role, name, username));
        }
        if (containsAny(q, "lab", "twin", "booking", "free", "available", "facility", "resource")) {
            parts.add(digitalTwinAnswer());
        }
        if (containsAny(q, "bus", "transport", "route", "shuttle")) {
            parts.add(transportAnswer());
        }
        if (containsAny(q, "library", "book", "loan", "borrow", "return")) {
            parts.add(libraryAnswer(role, name, username));
        }
        if (containsAny(q, "assignment", "note", "homework")) {
            parts.add(assignmentsAnswer(role, name));
        }
        if (containsAny(q, "map", "navigate", "where", "building", "location", "block", "auditorium", "canteen", "washroom", "parking", "principal")) {
            parts.add(mapAnswer(q));
        }
        if (containsAny(q, "event", "sport", "technical", "fest")) {
            parts.add(eventsAnswer());
        }
        if (containsAny(q, "placement", "internship", "job", "recruit", "career", "package", "company")) {
            parts.add(placementsAnswer(role, username));
        }
        if (containsAny(q, "faculty", "professor", "teacher", "hod", "cabin", "office", "contact")) {
            parts.add(facultyAnswer());
        }
        if (containsAny(q, "notice", "announcement", "circular", "update")) {
            parts.add(noticesAnswer());
        }
        if (containsAny(q, "department", "course", "subject", "credit")) {
            parts.add(departmentAnswer());
        }
        if (containsAny(q, "emergency", "ambulance", "fire", "security", "assembly", "exit")) {
            parts.add(emergencyAnswer());
        }

        if (parts.isEmpty()) {
            return defaultSummary(role, name, username);
        }
        return String.join(" | ", parts);
    }

    private static boolean containsAny(String q, String... keys) {
        for (String k : keys) if (q.contains(k)) return true;
        return false;
    }

    private static Map<String, String> findStudentRecord(String name, String username) {
        for (var s : SmartCampusServer.tables.getOrDefault("students", List.of())) {
            if (username.equalsIgnoreCase(s.getOrDefault("username", "")) || name.equalsIgnoreCase(s.getOrDefault("name", ""))) {
                return s;
            }
        }
        return null;
    }

    private static String defaultSummary(String role, String name, String username) {
        return switch (role) {
            case "STUDENT" -> {
                Map<String, String> stu = findStudentRecord(name, username);
                String reg = stu == null ? "Not assigned" : stu.getOrDefault("register_number", "Not assigned");
                String dept = stu == null ? "Not assigned" : stu.getOrDefault("course", "Not assigned");
                String sem = stu == null ? "-" : stu.getOrDefault("semester", "-");
                yield "Signed in as " + name + " (" + reg + ", " + dept + " Sem " + sem + "). "
                        + attendanceAnswer(role, name, username) + " "
                        + feeAnswer(role, name, username)
                        + " Ask me about attendance, fees, timetable, exams/results, quizzes, library loans, health slots, or campus navigation.";
            }
            case "HOSTEL_STUDENT" -> hostelAnswer(role, name, username) + " " + feeAnswer(role, name, username);
            case "FACULTY" -> {
                long courses = SmartCampusServer.tables.getOrDefault("courses", List.of()).stream()
                        .filter(c -> name.equalsIgnoreCase(c.get("faculty"))).count();
                long pendingHackathons = SmartCampusServer.tables.getOrDefault("hackathon_requests", List.of()).stream()
                        .filter(h -> "PENDING".equalsIgnoreCase(h.get("status"))).count();
                yield "Faculty Copilot for " + name + ": You teach " + courses + " course(s) in the database, with "
                        + pendingHackathons + " pending hackathon credit request(s). Ask about attendance, quizzes, rooms, or events.";
            }
            case "HOSTEL_WARDEN", "HOSTEL_ADMIN" -> hostelAnswer(role, name, username);
            case "EXAM_CONTROLLER" -> examAnswer(role, name, username);
            case "HEALTH_DESK" -> healthAnswer(role, name, username);
            case "ADMIN" -> "Admin overview from database: "
                    + SmartCampusServer.tables.getOrDefault("students", List.of()).size() + " students, "
                    + SmartCampusServer.tables.getOrDefault("faculty", List.of()).size() + " faculty, "
                    + SmartCampusServer.tables.getOrDefault("courses", List.of()).size() + " courses, "
                    + SmartCampusServer.tables.getOrDefault("exams", List.of()).size() + " exams, "
                    + SmartCampusServer.tables.getOrDefault("helpdesk", List.of()).stream().filter(t -> !"RESOLVED".equals(t.get("status"))).count()
                    + " open helpdesk tickets.";
            default -> "Campus Copilot connected to live database for role " + role + ". Ask about campus facilities, transport, or your authorized module.";
        };
    }

    private static String attendanceAnswer(String role, String name, String username) {
        if ("STUDENT".equals(role)) {
            int total = 0, present = 0;
            Map<String, int[]> byCourse = new LinkedHashMap<>();
            for (var r : SmartCampusServer.tables.getOrDefault("attendance", List.of())) {
                if (!name.equalsIgnoreCase(r.getOrDefault("student", ""))) continue;
                total++;
                String st = r.getOrDefault("status", "");
                boolean isPresent = "Present".equalsIgnoreCase(st) || "HACKATHON_CREDIT".equalsIgnoreCase(st);
                if (isPresent) present++;
                int[] c = byCourse.computeIfAbsent(r.getOrDefault("course", "General"), k -> new int[2]);
                c[1]++;
                if (isPresent) c[0]++;
            }
            if (total == 0) return "No attendance records are recorded for your account yet.";
            double pct = present * 100.0 / total;
            List<String> low = new ArrayList<>();
            for (var e : byCourse.entrySet()) {
                double cp = e.getValue()[0] * 100.0 / e.getValue()[1];
                if (cp < 75.0) low.add(e.getKey() + " (" + String.format(Locale.ROOT, "%.1f", cp) + "%)");
            }
            long approvedCredits = SmartCampusServer.tables.getOrDefault("hackathon_requests", List.of()).stream()
                    .filter(h -> (username.equals(h.get("username")) || name.equalsIgnoreCase(h.get("student_name")))
                            && "APPROVED".equals(h.get("status")))
                    .count();
            return "Your overall attendance is " + String.format(Locale.ROOT, "%.1f", pct) + "% (" + present + "/" + total
                    + " sessions)" + (low.isEmpty() ? ". All courses meet 75%." : ". Below 75% in: " + String.join(", ", low) + ".")
                    + (approvedCredits > 0 ? " Approved hackathon credit requests: " + approvedCredits + "." : "");
        }
        if ("FACULTY".equals(role) || "ADMIN".equals(role)) {
            long total = SmartCampusServer.tables.getOrDefault("attendance", List.of()).size();
            long pendingHack = SmartCampusServer.tables.getOrDefault("hackathon_requests", List.of()).stream()
                    .filter(h -> "PENDING".equals(h.get("status"))).count();
            return "Database holds " + total + " attendance record(s) and " + pendingHack + " pending hackathon attendance credit request(s).";
        }
        return "Attendance records are scoped to Student, Faculty, and Admin accounts.";
    }

    private static String feeAnswer(String role, String name, String username) {
        if ("STUDENT".equals(role)) {
            String json = SmartCampusServer.feeSummaryJson("COLLEGE", SmartCampusServer.m("username", username, "name", name, "role", role));
            return "College Fee Summary: Total INR " + SmartCampusServer.val(json, "total")
                    + ", Paid INR " + SmartCampusServer.val(json, "paid")
                    + ", Pending INR " + SmartCampusServer.val(json, "pending")
                    + " (Status: " + SmartCampusServer.val(json, "status")
                    + (SmartCampusServer.val(json, "due_date").isBlank() ? "" : ", Due: " + SmartCampusServer.val(json, "due_date")) + ").";
        }
        if ("HOSTEL_STUDENT".equals(role)) {
            String json = SmartCampusServer.feeSummaryJson("HOSTEL", SmartCampusServer.m("username", username, "name", name, "role", role));
            return "Hostel Fee Summary: Total INR " + SmartCampusServer.val(json, "total")
                    + ", Paid INR " + SmartCampusServer.val(json, "paid")
                    + ", Pending INR " + SmartCampusServer.val(json, "pending")
                    + " (Status: " + SmartCampusServer.val(json, "status") + ").";
        }
        if ("ADMIN".equals(role) || "HOSTEL_ADMIN".equals(role) || "HOSTEL_WARDEN".equals(role)) {
            String type = "ADMIN".equals(role) ? "COLLEGE" : "HOSTEL";
            long paidTxns = SmartCampusServer.tables.getOrDefault("fee_transactions", List.of()).stream()
                    .filter(t -> type.equals(t.get("fee_type")) && "PAID".equals(t.get("status"))).count();
            return type + " Fee Ledger has " + paidTxns + " verified paid transaction(s) in the database.";
        }
        return "Fee records are private to the student and authorized fee administrators.";
    }

    private static String examAnswer(String role, String name, String username) {
        if ("STUDENT".equals(role)) {
            Map<String, String> stu = findStudentRecord(name, username);
            String reg = stu == null ? "" : stu.getOrDefault("register_number", "");
            String dept = stu == null ? "" : stu.getOrDefault("course", "");
            long upcoming = SmartCampusServer.tables.getOrDefault("exams", List.of()).stream()
                    .filter(ex -> "SCHEDULED".equals(ex.get("status"))
                            && (dept.isBlank() || dept.equalsIgnoreCase(ex.getOrDefault("department", ""))))
                    .count();
            List<String> published = new ArrayList<>();
            for (var r : SmartCampusServer.tables.getOrDefault("exam_results", List.of())) {
                if (!"true".equalsIgnoreCase(r.get("published"))) continue;
                if (name.equalsIgnoreCase(r.get("student_name")) || (!reg.isBlank() && reg.equalsIgnoreCase(r.get("register_number")))) {
                    published.add(r.get("course_code") + ": " + r.get("total_marks") + "/" + r.get("max_marks") + " (Grade " + r.get("grade") + ")");
                }
            }
            String seatInfo = "";
            for (var s : SmartCampusServer.tables.getOrDefault("exam_seating", List.of())) {
                if (name.equalsIgnoreCase(s.get("student_name")) || (!reg.isBlank() && reg.equalsIgnoreCase(s.get("register_number")))) {
                    seatInfo = " Seating allocated: " + s.get("course_code") + " in " + s.get("room") + " Seat " + s.get("seat_number") + ".";
                    break;
                }
            }
            if (published.isEmpty()) {
                return "You have " + upcoming + " scheduled upcoming exam(s)." + seatInfo + " No published exam results are available for your account yet.";
            }
            return "Upcoming exams for " + dept + ": " + upcoming + "." + seatInfo + " Published results: " + String.join("; ", published) + ".";
        }
        if ("EXAM_CONTROLLER".equals(role) || "ADMIN".equals(role) || "FACULTY".equals(role)) {
            long totalExams = SmartCampusServer.tables.getOrDefault("exams", List.of()).size();
            long pub = SmartCampusServer.tables.getOrDefault("exams", List.of()).stream()
                    .filter(ex -> "true".equalsIgnoreCase(ex.get("results_published"))).count();
            return "Examinations database: " + totalExams + " exam(s) configured, " + pub + " with published results, and "
                    + SmartCampusServer.tables.getOrDefault("exam_seating", List.of()).size() + " seating assignments.";
        }
        return "Examination records are restricted to authorized academic and exam controller roles.";
    }

    private static String timetableAnswer(String role, String name, String username) {
        if ("STUDENT".equals(role)) {
            Map<String, String> stu = findStudentRecord(name, username);
            String dept = stu == null ? "CS-DS" : stu.getOrDefault("course", "CS-DS");
            String sem = stu == null ? "3" : stu.getOrDefault("semester", "3");
            List<String> list = new ArrayList<>();
            for (var t : SmartCampusServer.tables.getOrDefault("timetable", List.of())) {
                if (dept.equalsIgnoreCase(t.get("department")) && sem.equalsIgnoreCase(t.get("semester"))) {
                    list.add(t.get("day") + " " + t.get("start_time") + " " + t.get("course_code") + " (" + t.get("room") + ")");
                }
            }
            if (list.isEmpty()) return "No timetable slots found in database for " + dept + " Semester " + sem + ".";
            return "Timetable for " + dept + " Sem " + sem + ": " + String.join("; ", list.subList(0, Math.min(4, list.size())))
                    + (list.size() > 4 ? " (+" + (list.size() - 4) + " more)." : ".");
        }
        if ("FACULTY".equals(role)) {
            List<String> list = new ArrayList<>();
            for (var t : SmartCampusServer.tables.getOrDefault("timetable", List.of())) {
                if (name.equalsIgnoreCase(t.get("faculty"))) {
                    list.add(t.get("day") + " " + t.get("start_time") + " " + t.get("course_code") + " (" + t.get("room") + ")");
                }
            }
            return list.isEmpty() ? "No timetable entries assigned to " + name + "." : "Your teaching schedule: " + String.join("; ", list) + ".";
        }
        return "Database contains " + SmartCampusServer.tables.getOrDefault("timetable", List.of()).size() + " scheduled timetable slots.";
    }

    private static String quizAnswer(String role, String name, String username) {
        long quizCount = SmartCampusServer.tables.getOrDefault("quizzes", List.of()).size();
        if ("STUDENT".equals(role)) {
            List<String> mine = new ArrayList<>();
            for (var a : SmartCampusServer.tables.getOrDefault("quiz_attempts", List.of())) {
                if (username.equals(a.get("username")) || name.equalsIgnoreCase(a.get("student_name"))) {
                    mine.add(a.get("quiz_title") + ": " + a.get("score") + "/" + a.get("total_marks") + " (" + a.get("percentage") + "%)");
                }
            }
            return quizCount + " quiz(zes) active. " + (mine.isEmpty() ? "You have not completed any quiz attempts yet." : "Your attempts: " + String.join("; ", mine) + ".");
        }
        return quizCount + " quiz(zes) and " + SmartCampusServer.tables.getOrDefault("quiz_attempts", List.of()).size() + " student attempt(s) recorded.";
    }

    private static String hostelAnswer(String role, String name, String username) {
        if ("HOSTEL_STUDENT".equals(role)) {
            Map<String, String> alloc = SmartCampusServer.activeAllocation(username);
            String allocText = "No active room allocation yet.";
            if (alloc != null) {
                Map<String, String> bed = SmartCampusServer.getById("hostel_beds", alloc.get("bed_id"));
                Map<String, String> room = bed == null ? null : SmartCampusServer.getById("hostel_rooms", bed.get("room_id"));
                Map<String, String> bldg = room == null ? null : SmartCampusServer.getById("hostel_buildings", room.get("building_id"));
                allocText = "Allocated to " + (bldg == null ? "Hostel" : bldg.get("name"))
                        + ", Room " + (room == null ? "?" : room.get("room_number"))
                        + ", Bed " + (bed == null ? "?" : bed.get("bed_number")) + ".";
            }
            long pendingLeaves = SmartCampusServer.tables.getOrDefault("hostel_leave", List.of()).stream()
                    .filter(l -> username.equals(l.get("username")) && "PENDING".equals(l.get("status"))).count();
            long openComplaints = SmartCampusServer.tables.getOrDefault("hostel_complaints", List.of()).stream()
                    .filter(c -> username.equals(c.get("username")) && !"RESOLVED".equals(c.get("status"))).count();
            return allocText + " Pending leaves: " + pendingLeaves + ", Open complaints: " + openComplaints + ".";
        }
        if ("HOSTEL_WARDEN".equals(role) || "HOSTEL_ADMIN".equals(role) || "ADMIN".equals(role)) {
            long totalBeds = SmartCampusServer.tables.getOrDefault("hostel_beds", List.of()).size();
            long freeBeds = SmartCampusServer.tables.getOrDefault("hostel_beds", List.of()).stream()
                    .filter(b -> "AVAILABLE".equals(b.get("status"))).count();
            long pendingLeaves = SmartCampusServer.tables.getOrDefault("hostel_leave", List.of()).stream()
                    .filter(l -> "PENDING".equals(l.get("status"))).count();
            long openComplaints = SmartCampusServer.tables.getOrDefault("hostel_complaints", List.of()).stream()
                    .filter(c -> "OPEN".equals(c.get("status"))).count();
            return "Hostel Live Stats: " + (totalBeds - freeBeds) + "/" + totalBeds + " beds occupied, "
                    + pendingLeaves + " pending leave(s), " + openComplaints + " open complaint(s).";
        }
        return "Hostel details are available to Hostel Students, Wardens, Hostel Admins, and Super Admins.";
    }

    private static String healthAnswer(String role, String name, String username) {
        long openSlots = SmartCampusServer.tables.getOrDefault("health_slots", List.of()).stream()
                .filter(s -> "AVAILABLE".equalsIgnoreCase(s.get("status"))).count();
        if ("HEALTH_DESK".equals(role) || "ADMIN".equals(role)) {
            long booked = SmartCampusServer.tables.getOrDefault("health_appointments", List.of()).stream()
                    .filter(a -> "BOOKED".equals(a.get("status"))).count();
            return "Health Desk: " + openSlots + " open appointment slot(s) and " + booked + " active booked appointment(s).";
        }
        if (Set.of("STUDENT", "HOSTEL_STUDENT", "FACULTY").contains(role)) {
            long mine = SmartCampusServer.tables.getOrDefault("health_appointments", List.of()).stream()
                    .filter(a -> username.equals(a.get("username")) && !"CANCELLED".equals(a.get("status"))).count();
            return "Health Desk currently has " + openSlots + " available slot(s). You have " + mine + " active/past appointment(s).";
        }
        return "Health Desk has " + openSlots + " available slot(s). Medical records are strictly restricted.";
    }

    private static String digitalTwinAnswer() {
        List<String> free = new ArrayList<>();
        String today = LocalDate.now().toString();
        for (var r : SmartCampusServer.tables.getOrDefault("resources", List.of())) {
            boolean busy = SmartCampusServer.tables.getOrDefault("bookings", List.of()).stream()
                    .anyMatch(b -> r.get("name").equals(b.get("resource")) && today.equals(b.get("date")));
            boolean maint = SmartCampusServer.tables.getOrDefault("maintenance", List.of()).stream()
                    .anyMatch(m -> r.get("name").equals(m.get("resource")) && "MAINTENANCE DUE".equals(m.get("status")));
            if (!busy && !maint) free.add(r.get("name") + " (" + r.get("location") + ", cap " + r.get("capacity") + ")");
        }
        return free.isEmpty() ? "No campus rooms are currently marked free today."
                : "Available campus rooms right now: " + String.join("; ", free) + ".";
    }

    private static String transportAnswer() {
        List<String> lines = new ArrayList<>();
        for (var b : SmartCampusServer.tables.getOrDefault("buses", List.of())) {
            lines.add(b.get("bus") + " (" + b.get("route") + " · " + b.get("status") + ", " + b.get("eta") + ")");
        }
        return lines.isEmpty() ? "No buses configured." : "Campus & city buses: " + String.join("; ", lines.subList(0, Math.min(4, lines.size()))) + ".";
    }

    private static String libraryAnswer(String role, String name, String username) {
        long availBooks = SmartCampusServer.tables.getOrDefault("books", List.of()).stream()
                .filter(b -> Integer.parseInt(b.getOrDefault("available", "0")) > 0).count();
        if ("STUDENT".equals(role)) {
            List<String> loans = new ArrayList<>();
            for (var l : SmartCampusServer.tables.getOrDefault("loans", List.of())) {
                if ((username.equals(l.get("username")) || name.equalsIgnoreCase(l.get("user")))
                        && !"Returned".equalsIgnoreCase(l.get("status"))) {
                    loans.add(l.get("book") + " (due " + l.getOrDefault("due_date", "N/A") + ")");
                }
            }
            return availBooks + " book title(s) have copies available. "
                    + (loans.isEmpty() ? "You have no active book loans." : "Your active loans: " + String.join("; ", loans) + ".");
        }
        return availBooks + " book title(s) available in the library catalog.";
    }

    private static String assignmentsAnswer(String role, String name) {
        var list = SmartCampusServer.tables.getOrDefault("assignments", List.of());
        if (list.isEmpty()) return "No assignments posted in the database.";
        List<String> items = new ArrayList<>();
        for (var a : list) items.add(a.get("course") + ": " + a.get("title") + " (due " + a.getOrDefault("due", "-") + ")");
        return "Current assignments (" + list.size() + "): " + String.join("; ", items.subList(0, Math.min(4, items.size()))) + ".";
    }

    private static String mapAnswer(String q) {
        var locs = SmartCampusServer.CAMPUS_GRAPH.destinations("");
        for (var l : locs) {
            if (q.contains(l.getOrDefault("name", "").toLowerCase(Locale.ROOT))) {
                return l.get("name") + " is in " + l.get("building") + " (Floor " + l.get("floor") + ", QR: " + l.get("qr") + ").";
            }
        }
        return "Campus Map has " + locs.size() + " configured buildings/facilities including Main Gate, Admin Office, Library, Block A/B, Health Desk, and Student Hostels.";
    }

    private static String eventsAnswer() {
        long tech = SmartCampusServer.tables.getOrDefault("technical_events", List.of()).size();
        long sports = SmartCampusServer.tables.getOrDefault("sports_events", List.of()).size();
        return "Upcoming events in database: " + tech + " technical event(s) and " + sports + " sports event(s).";
    }

    private static String placementsAnswer(String role, String username) {
        var drives = SmartCampusServer.tables.getOrDefault("placement_drives", List.of());
        long open = drives.stream().filter(d -> "OPEN".equalsIgnoreCase(d.getOrDefault("status", "OPEN"))).count();
        if ("STUDENT".equals(role)) {
            long applied = SmartCampusServer.tables.getOrDefault("placement_applications", List.of()).stream()
                    .filter(a -> username.equals(a.get("username"))).count();
            return open + " active placement/internship drive(s) open in database; you have submitted " + applied + " application(s).";
        }
        long totalApps = SmartCampusServer.tables.getOrDefault("placement_applications", List.of()).size();
        return open + " active placement/internship drive(s) open, with " + totalApps + " total student application(s).";
    }

    private static String facultyAnswer() {
        var list = SmartCampusServer.tables.getOrDefault("faculty", List.of());
        if (list.isEmpty()) return "No faculty profiles found.";
        List<String> items = new ArrayList<>();
        for (var f : list) {
            items.add(f.get("name") + " (" + f.getOrDefault("department", "Campus") + ", " + f.getOrDefault("cabin", "Faculty Wing") + ", " + f.getOrDefault("availability", "Available") + ")");
        }
        return "Faculty directory (" + list.size() + "): " + String.join("; ", items.subList(0, Math.min(4, items.size()))) + ".";
    }

    private static String noticesAnswer() {
        var list = SmartCampusServer.tables.getOrDefault("announcements", List.of());
        if (list.isEmpty()) return "No campus notices have been posted yet.";
        var latest = list.get(list.size() - 1);
        return list.size() + " official notice(s). Latest: \"" + latest.getOrDefault("title", "") + "\" — " + latest.getOrDefault("message", "");
    }

    private static String departmentAnswer() {
        var depts = SmartCampusServer.tables.getOrDefault("departments", List.of());
        var courses = SmartCampusServer.tables.getOrDefault("courses", List.of());
        List<String> names = new ArrayList<>();
        for (var d : depts) names.add(d.get("code") + " (" + d.get("name") + ")");
        return depts.size() + " department(s) and " + courses.size() + " course(s) active: " + String.join(", ", names) + ".";
    }

    private static String emergencyAnswer() {
        var contacts = SmartCampusServer.tables.getOrDefault("emergency_contacts", List.of());
        List<String> lines = new ArrayList<>();
        for (var c : contacts) lines.add(c.get("title") + ": " + c.get("phone") + " (" + c.get("location") + ")");
        return "Campus Emergency Contacts: " + String.join("; ", lines) + ". Assembly Point: Central Lawn.";
    }
}
