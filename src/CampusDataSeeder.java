import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Non-destructive dataset integration & relational seeder for Smart Campus 360.
 * Reuses and preserves all existing records in store.db while enriching missing
 * relationships and seeding sample datasets where tables are empty.
 */
public final class CampusDataSeeder {
    private CampusDataSeeder() {}

    public static void ensureAll() {
        ensureAccounts();
        ensureDepartments();
        enrichStudentsAndCourses();
        ensureTimetable();
        ensureHackathons();
        ensureExaminations();
        ensureQuizzes();
        ensureHostelRelations();
        ensureHealthDesk();
        ensurePlacements();
        enrichFacultyProfiles();
        ensureAnnouncementsAndEmergency();
        ensureSystemSettings();
        ensureCampusMap();
        SmartCampusServer.CAMPUS_GRAPH.reload(
                SmartCampusServer.tables.getOrDefault("campus_locations", List.of()),
                SmartCampusServer.tables.getOrDefault("campus_paths", List.of())
        );
    }

    private static void ensureAccounts() {
        SmartCampusServer.ensureUser("examcontroller", "examcontroller", "EXAM_CONTROLLER", "Dr. Rajeshwari Kulkarni");
        SmartCampusServer.ensureUser("healthdesk", "healthdesk", "HEALTH_DESK", "Dr. Meenakshi S");
        SmartCampusServer.ensureUser("student2", "student2", "STUDENT", "Rahul Kumar");
        SmartCampusServer.ensureUser("faculty2", "faculty2", "FACULTY", "Prof. Kiran M");
        if (SmartCampusServer.tables.getOrDefault("users", List.of()).stream().noneMatch(u -> "SECURITY".equals(u.get("role")))) {
            String gateId = "";
            for (var g : SmartCampusServer.tables.getOrDefault("gates", List.of())) {
                if ("true".equalsIgnoreCase(g.getOrDefault("active", "true"))) {
                    gateId = g.get("id");
                    break;
                }
            }
            SmartCampusServer.add("users", SmartCampusServer.m(
                    "username", "security",
                    "password", "security",
                    "role", "SECURITY",
                    "name", "Gate Security Officer",
                    "active", "true"
            ));
            if (!gateId.isBlank()) {
                SmartCampusServer.add("gate_personnel", SmartCampusServer.m(
                        "username", "security",
                        "name", "Gate Security Officer",
                        "gate_id", gateId,
                        "active", "true",
                        "created_at", LocalDateTime.now().toString()
                ));
            }
        }
    }

    private static void ensureDepartments() {
        if (!SmartCampusServer.tables.getOrDefault("departments", List.of()).isEmpty()) return;
        String[][] depts = {
                {"CS", "Computer Science & Engineering", "Dr. Ananya Rao", "Block A", "8"},
                {"CS-DS", "Computer Science (Data Science)", "Prof. Kiran M", "Block A", "8"},
                {"AI-DS", "Artificial Intelligence & Data Science", "Dr. Deepa Shetty", "Block B", "8"},
                {"IT", "Information Technology", "Prof. Arjun Malhotra", "Block C", "8"},
                {"EC", "Electronics & Communication", "Prof. Vikram Joshi", "Block C", "8"}
        };
        for (String[] d : depts) {
            SmartCampusServer.add("departments", SmartCampusServer.m(
                    "code", d[0],
                    "name", d[1],
                    "hod", d[2],
                    "building", d[3],
                    "semesters", d[4],
                    "data_origin", "SAMPLE"
            ));
        }
    }

    private static void enrichStudentsAndCourses() {
        List<Map<String, String>> students = SmartCampusServer.tables.getOrDefault("students", List.of());
        Map<String, String> deptMap = Map.of(
                "CS-DS", "Computer Science (Data Science)",
                "CS", "Computer Science & Engineering",
                "AI-DS", "Artificial Intelligence & Data Science",
                "IT", "Information Technology",
                "EC", "Electronics & Communication"
        );
        Set<String> usedReg = new HashSet<>();
        for (var s : students) {
            if (!s.getOrDefault("register_number", "").isBlank()) {
                usedReg.add(s.get("register_number"));
            }
        }
        int seq = 1;
        for (var s : students) {
            String course = s.getOrDefault("course", "CS");
            if (s.getOrDefault("department", "").isBlank()) {
                s.put("department", deptMap.getOrDefault(course, course));
            }
            if (s.getOrDefault("semester", "").isBlank()) {
                int yr = 2;
                try { yr = Integer.parseInt(s.getOrDefault("year", "2")); } catch (Exception ignored) {}
                s.put("semester", String.valueOf(Math.max(1, Math.min(8, yr * 2 - 1))));
            }
            if (s.getOrDefault("register_number", "").isBlank()) {
                String code = course.replaceAll("[^A-Za-z]", "").toUpperCase(Locale.ROOT);
                if (code.isBlank()) code = "CS";
                String reg;
                do {
                    reg = String.format(Locale.ROOT, "GMU24%s%03d", code.substring(0, Math.min(2, code.length())), seq++);
                } while (usedReg.contains(reg));
                usedReg.add(reg);
                s.put("register_number", reg);
            }
            if (s.getOrDefault("username", "").isBlank()) {
                for (var u : SmartCampusServer.tables.getOrDefault("users", List.of())) {
                    if ("STUDENT".equals(u.get("role")) && u.getOrDefault("name", "").equalsIgnoreCase(s.get("name"))) {
                        s.put("username", u.get("username"));
                        break;
                    }
                }
            }
            if (s.getOrDefault("data_origin", "").isBlank()) {
                s.put("data_origin", "SAMPLE");
            }
        }

        List<Map<String, String>> courses = SmartCampusServer.tables.getOrDefault("courses", List.of());
        Map<String, String[]> courseMeta = Map.of(
                "CS301", new String[]{"CS-DS", "3"},
                "CS302", new String[]{"CS", "3"},
                "DS303", new String[]{"CS-DS", "3"},
                "DS401", new String[]{"AI-DS", "5"}
        );
        for (var c : courses) {
            String[] meta = courseMeta.getOrDefault(c.getOrDefault("code", ""), new String[]{"CS", "3"});
            if (c.getOrDefault("department", "").isBlank()) c.put("department", meta[0]);
            if (c.getOrDefault("semester", "").isBlank()) c.put("semester", meta[1]);
            if (c.getOrDefault("data_origin", "").isBlank()) c.put("data_origin", "SAMPLE");
        }
        String[][] extraCourses = {
                {"AI301", "Machine Learning Foundations", "Dr. Deepa Shetty", "4", "AI-DS", "5"},
                {"IT201", "Database Management Systems", "Prof. Arjun Malhotra", "4", "IT", "3"},
                {"EC201", "Digital Signal Processing", "Prof. Vikram Joshi", "3", "EC", "3"}
        };
        for (String[] ec : extraCourses) {
            if (courses.stream().noneMatch(c -> ec[0].equalsIgnoreCase(c.get("code")))) {
                SmartCampusServer.add("courses", SmartCampusServer.m(
                        "code", ec[0], "name", ec[1], "faculty", ec[2], "credits", ec[3],
                        "department", ec[4], "semester", ec[5], "data_origin", "SAMPLE"
                ));
            }
        }
    }

    private static void ensureTimetable() {
        if (!SmartCampusServer.tables.getOrDefault("timetable", List.of()).isEmpty()) return;
        String[][] slots = {
                {"CS-DS", "3", "Monday", "09:00", "10:00", "CS301", "Object-Oriented Programming", "Dr. Ananya Rao", "Smart Classroom C302"},
                {"CS-DS", "3", "Monday", "10:15", "11:15", "DS303", "Data Structures", "Dr. Ananya Rao", "Computer Lab 1"},
                {"CS-DS", "3", "Tuesday", "09:00", "10:00", "CS302", "Operating Systems", "Prof. Kiran M", "Block A - 201"},
                {"CS-DS", "3", "Wednesday", "11:30", "12:30", "CS301", "Object-Oriented Programming", "Dr. Ananya Rao", "Computer Lab 1"},
                {"CS-DS", "3", "Thursday", "14:00", "15:00", "DS303", "Data Structures", "Dr. Ananya Rao", "Project Lab"},
                {"CS-DS", "3", "Friday", "10:15", "11:15", "CS302", "Operating Systems", "Prof. Kiran M", "Smart Classroom C302"},
                {"CS", "3", "Monday", "09:00", "10:00", "CS301", "Object-Oriented Programming", "Dr. Ananya Rao", "Smart Classroom C302"},
                {"CS", "3", "Tuesday", "11:30", "12:30", "CS302", "Operating Systems", "Prof. Kiran M", "Computer Lab 1"},
                {"CS", "3", "Thursday", "10:15", "11:15", "IT201", "Database Management Systems", "Prof. Arjun Malhotra", "Block C - 302"},
                {"AI-DS", "5", "Monday", "10:15", "11:15", "DS401", "Applied Data Science", "Prof. Kiran M", "Project Lab"},
                {"AI-DS", "5", "Wednesday", "09:00", "10:00", "AI301", "Machine Learning Foundations", "Dr. Deepa Shetty", "Smart Classroom C302"},
                {"AI-DS", "5", "Friday", "14:00", "15:00", "DS401", "Applied Data Science", "Prof. Kiran M", "Computer Lab 1"}
        };
        for (String[] s : slots) {
            SmartCampusServer.add("timetable", SmartCampusServer.m(
                    "department", s[0], "semester", s[1], "day", s[2],
                    "start_time", s[3], "end_time", s[4], "course_code", s[5],
                    "course_name", s[6], "faculty", s[7], "room", s[8], "data_origin", "SAMPLE"
            ));
        }
    }

    private static void ensureHackathons() {
        if (!SmartCampusServer.tables.getOrDefault("hackathon_requests", List.of()).isEmpty()) return;
        SmartCampusServer.add("hackathon_requests", SmartCampusServer.m(
                "username", "student",
                "student_name", "Aditya Verma",
                "register_number", "GMU24CS001",
                "event_title", "Smart India Hackathon Regional Qualifier",
                "organizer", "MoE Innovation Cell",
                "event_date", LocalDate.now().minusDays(10).toString(),
                "course", "CS301",
                "credits_requested", "2",
                "proof_note", "Team finalist participation certificate #SIH-2026-419",
                "status", "PENDING",
                "credits_applied", "false",
                "created_at", LocalDateTime.now().minusDays(2).toString(),
                "data_origin", "SAMPLE"
        ));
        SmartCampusServer.add("hackathon_requests", SmartCampusServer.m(
                "username", "student2",
                "student_name", "Rahul Kumar",
                "register_number", "GMU24CS002",
                "event_title", "GMU 24-Hour Campus Buildathon",
                "organizer", "GM University Coding Club",
                "event_date", LocalDate.now().minusDays(20).toString(),
                "course", "CS301",
                "credits_requested", "1",
                "proof_note", "Verified participation badge",
                "status", "APPROVED",
                "reviewed_by", "Dr. Ananya Rao",
                "reviewed_at", LocalDateTime.now().minusDays(15).toString(),
                "review_note", "Approved 1 attendance credit under hackathon policy.",
                "credits_applied", "true",
                "created_at", LocalDateTime.now().minusDays(18).toString(),
                "data_origin", "SAMPLE"
        ));
    }

    private static void ensureExaminations() {
        if (!SmartCampusServer.tables.getOrDefault("exams", List.of()).isEmpty()) return;
        Map<String, String> exam1 = SmartCampusServer.m(
                "exam_name", "Mid-Semester Examination",
                "course_code", "CS301",
                "course_name", "Object-Oriented Programming",
                "department", "CS-DS",
                "semester", "3",
                "exam_date", LocalDate.now().minusDays(5).toString(),
                "start_time", "09:30",
                "end_time", "12:30",
                "room", "Seminar Hall",
                "max_marks", "100",
                "pass_marks", "40",
                "status", "COMPLETED",
                "results_published", "true",
                "created_by", "examcontroller",
                "data_origin", "SAMPLE"
        );
        Map<String, String> exam2 = SmartCampusServer.m(
                "exam_name", "Mid-Semester Examination",
                "course_code", "DS303",
                "course_name", "Data Structures",
                "department", "CS-DS",
                "semester", "3",
                "exam_date", LocalDate.now().plusDays(12).toString(),
                "start_time", "09:30",
                "end_time", "12:30",
                "room", "Smart Classroom C302",
                "max_marks", "100",
                "pass_marks", "40",
                "status", "SCHEDULED",
                "results_published", "false",
                "created_by", "examcontroller",
                "data_origin", "SAMPLE"
        );
        Map<String, String> exam3 = SmartCampusServer.m(
                "exam_name", "Mid-Semester Examination",
                "course_code", "CS302",
                "course_name", "Operating Systems",
                "department", "CS",
                "semester", "3",
                "exam_date", LocalDate.now().plusDays(14).toString(),
                "start_time", "14:00",
                "end_time", "17:00",
                "room", "Computer Lab 1",
                "max_marks", "100",
                "pass_marks", "40",
                "status", "SCHEDULED",
                "results_published", "false",
                "created_by", "examcontroller",
                "data_origin", "SAMPLE"
        );
        SmartCampusServer.add("exams", exam1);
        SmartCampusServer.add("exams", exam2);
        SmartCampusServer.add("exams", exam3);

        // Generate seating for exam1 & exam2 from actual students
        int seat = 1;
        for (var s : SmartCampusServer.tables.getOrDefault("students", List.of())) {
            if ("CS-DS".equalsIgnoreCase(s.get("course")) || "CS".equalsIgnoreCase(s.get("course"))) {
                SmartCampusServer.add("exam_seating", SmartCampusServer.m(
                        "exam_id", exam1.get("id"),
                        "exam_name", exam1.get("exam_name"),
                        "course_code", exam1.get("course_code"),
                        "exam_date", exam1.get("exam_date"),
                        "room", exam1.get("room"),
                        "seat_number", "SH-" + String.format(Locale.ROOT, "%02d", seat++),
                        "register_number", s.getOrDefault("register_number", ""),
                        "student_name", s.get("name"),
                        "department", s.getOrDefault("course", ""),
                        "semester", s.getOrDefault("semester", "3")
                ));
            }
        }

        // Seed published results for exam1 (CS301) and unpublished draft for exam2 (DS303)
        if (SmartCampusServer.tables.getOrDefault("exam_results", List.of()).isEmpty()) {
            seedResult(exam1, "Aditya Verma", "student", "GMU24CS001", "CS-DS", "3", 28, 60, true);
            seedResult(exam1, "Rahul Kumar", "student2", "GMU24CS002", "CS", "3", 24, 52, true);
            seedResult(exam1, "Meera Hegde", "", "GMU24CS009", "CS-DS", "3", 27, 57, true);
            seedResult(exam2, "Aditya Verma", "student", "GMU24CS001", "CS-DS", "3", 26, 55, false);
        }
    }

    private static void seedResult(Map<String, String> exam, String studentName, String username,
                                   String regNo, String dept, String sem, int internalMarks, int externalMarks, boolean published) {
        int total = internalMarks + externalMarks;
        int maxMarks = Integer.parseInt(exam.getOrDefault("max_marks", "100"));
        int passMarks = Integer.parseInt(exam.getOrDefault("pass_marks", "40"));
        double pct = total * 100.0 / Math.max(1, maxMarks);
        String[] gp = computeGrade(pct, total >= passMarks && externalMarks >= 24);
        SmartCampusServer.add("exam_results", SmartCampusServer.m(
                "exam_id", exam.get("id"),
                "exam_name", exam.get("exam_name"),
                "course_code", exam.get("course_code"),
                "course_name", exam.get("course_name"),
                "department", dept,
                "semester", sem,
                "register_number", regNo,
                "student_name", studentName,
                "username", username,
                "internal_marks", String.valueOf(internalMarks),
                "external_marks", String.valueOf(externalMarks),
                "total_marks", String.valueOf(total),
                "max_marks", String.valueOf(maxMarks),
                "percentage", String.format(Locale.ROOT, "%.1f", pct),
                "grade", gp[0],
                "grade_points", gp[1],
                "result_status", gp[2],
                "published", String.valueOf(published),
                "updated_by", "Dr. Rajeshwari Kulkarni",
                "updated_at", LocalDateTime.now().toString(),
                "data_origin", "SAMPLE"
        ));
    }

    public static String[] computeGrade(double pct, boolean passed) {
        if (!passed || pct < 40.0) return new String[]{"F", "0", "FAIL"};
        if (pct >= 90.0) return new String[]{"O", "10", "PASS"};
        if (pct >= 80.0) return new String[]{"A+", "9", "PASS"};
        if (pct >= 70.0) return new String[]{"A", "8", "PASS"};
        if (pct >= 60.0) return new String[]{"B+", "7", "PASS"};
        if (pct >= 50.0) return new String[]{"B", "6", "PASS"};
        return new String[]{"C", "5", "PASS"};
    }

    private static void ensureQuizzes() {
        if (!SmartCampusServer.tables.getOrDefault("quizzes", List.of()).isEmpty()) return;
        Map<String, String> q1 = SmartCampusServer.m(
                "title", "OOP & Java Fundamentals Quiz",
                "course_code", "CS301",
                "description", "Covers encapsulation, inheritance, polymorphism, and interfaces.",
                "duration_minutes", "15",
                "created_by", "Dr. Ananya Rao",
                "status", "ACTIVE",
                "created_at", LocalDateTime.now().minusDays(4).toString(),
                "data_origin", "SAMPLE"
        );
        Map<String, String> q2 = SmartCampusServer.m(
                "title", "Data Structures & Complexity Check",
                "course_code", "DS303",
                "description", "Stacks, queues, trees, and Big-O analysis.",
                "duration_minutes", "15",
                "created_by", "Dr. Ananya Rao",
                "status", "ACTIVE",
                "created_at", LocalDateTime.now().minusDays(2).toString(),
                "data_origin", "SAMPLE"
        );
        SmartCampusServer.add("quizzes", q1);
        SmartCampusServer.add("quizzes", q2);

        String[][] qs1 = {
                {"Which OOP principle hides internal state and requires interaction through methods?", "Inheritance", "Encapsulation", "Polymorphism", "Compilation", "B", "2"},
                {"Which keyword in Java prevents a method from being overridden?", "static", "private", "final", "abstract", "C", "2"},
                {"What is runtime polymorphism in Java achieved through?", "Method overloading", "Method overriding", "Constructor chaining", "Static blocks", "B", "2"},
                {"Which collection preserves insertion order and allows duplicates?", "HashSet", "TreeSet", "ArrayList", "HashMap", "C", "2"}
        };
        for (String[] q : qs1) {
            SmartCampusServer.add("quiz_questions", SmartCampusServer.m(
                    "quiz_id", q1.get("id"), "question", q[0],
                    "option_a", q[1], "option_b", q[2], "option_c", q[3], "option_d", q[4],
                    "correct_option", q[5], "marks", q[6]
            ));
        }

        String[][] qs2 = {
                {"What is the average time complexity of binary search on a sorted array?", "O(n)", "O(log n)", "O(n log n)", "O(1)", "B", "2"},
                {"Which data structure follows LIFO order?", "Queue", "Stack", "Linked List", "Heap", "B", "2"},
                {"In-order traversal of a Binary Search Tree yields elements in:", "Random order", "Reverse order", "Sorted ascending order", "Level order", "C", "2"}
        };
        for (String[] q : qs2) {
            SmartCampusServer.add("quiz_questions", SmartCampusServer.m(
                    "quiz_id", q2.get("id"), "question", q[0],
                    "option_a", q[1], "option_b", q[2], "option_c", q[3], "option_d", q[4],
                    "correct_option", q[5], "marks", q[6]
            ));
        }

        // Seed 2 realistic past attempts so leaderboard has real DB records
        SmartCampusServer.add("quiz_attempts", SmartCampusServer.m(
                "quiz_id", q1.get("id"),
                "quiz_title", q1.get("title"),
                "course_code", "CS301",
                "username", "student2",
                "student_name", "Rahul Kumar",
                "register_number", "GMU24CS002",
                "score", "6",
                "total_marks", "8",
                "percentage", "75.0",
                "correct_count", "3",
                "total_questions", "4",
                "submitted_at", LocalDateTime.now().minusDays(1).toString()
        ));
    }

    private static void ensureHostelRelations() {
        // Ensure hostelstudent has a complete hostel profile & sample gender so rooms/allocations work smoothly
        Map<String, String> hs = null;
        for (var r : SmartCampusServer.tables.getOrDefault("hostel_students", List.of())) {
            if ("hostelstudent".equals(r.get("username"))) { hs = r; break; }
        }
        if (hs == null) {
            hs = SmartCampusServer.m(
                    "username", "hostelstudent",
                    "name", "Hostel Student",
                    "gender", "BOYS",
                    "guardian_name", "Suresh Rao",
                    "guardian_contact", "+91 9845011223",
                    "register_number", "GMU24HS001",
                    "department", "CS-DS",
                    "semester", "3"
            );
            SmartCampusServer.add("hostel_students", hs);
        } else {
            if ("UNSPECIFIED".equalsIgnoreCase(hs.getOrDefault("gender", "UNSPECIFIED")) || hs.getOrDefault("gender", "").isBlank()) {
                hs.put("gender", "BOYS");
            }
            if (hs.getOrDefault("guardian_name", "").isBlank()) hs.put("guardian_name", "Suresh Rao");
            if (hs.getOrDefault("guardian_contact", "").isBlank()) hs.put("guardian_contact", "+91 9845011223");
            if (hs.getOrDefault("register_number", "").isBlank()) hs.put("register_number", "GMU24HS001");
        }

        if (SmartCampusServer.tables.getOrDefault("hostel_contacts", List.of()).isEmpty()) {
            SmartCampusServer.add("hostel_contacts", SmartCampusServer.m("name", "Boys Hostel Warden Office", "phone", "+91 8192200101", "description", "24/7 Warden Desk · Block A Hostel"));
            SmartCampusServer.add("hostel_contacts", SmartCampusServer.m("name", "Girls Hostel Warden Office", "phone", "+91 8192200102", "description", "24/7 Warden Desk · Girls Residence"));
            SmartCampusServer.add("hostel_contacts", SmartCampusServer.m("name", "Campus Medical Emergency", "phone", "+91 8192200108", "description", "Block B Ground Floor Health Desk"));
            SmartCampusServer.add("hostel_contacts", SmartCampusServer.m("name", "Main Gate Security", "phone", "+91 8192200100", "description", "Campus Entry & Emergency Response"));
        }

        if (SmartCampusServer.tables.getOrDefault("hostel_attendance", List.of()).isEmpty()) {
            SmartCampusServer.add("hostel_attendance", SmartCampusServer.m(
                    "username", "hostelstudent",
                    "student_name", "Hostel Student",
                    "date", LocalDate.now().minusDays(1).toString(),
                    "status", "PRESENT",
                    "room_number", "Unassigned",
                    "marked_by", "warden",
                    "marked_at", LocalDateTime.now().minusDays(1).toString(),
                    "remarks", "Night roll call"
            ));
        }
    }

    private static void ensureHealthDesk() {
        if (!SmartCampusServer.tables.getOrDefault("health_slots", List.of()).isEmpty()) return;
        String today = LocalDate.now().toString();
        String tomorrow = LocalDate.now().plusDays(1).toString();
        Map<String, String> s1 = SmartCampusServer.m(
                "doctor_name", "Dr. Meenakshi S",
                "specialization", "General Medicine",
                "date", today,
                "start_time", "10:00",
                "end_time", "11:00",
                "room", "Block B · Room G04",
                "capacity", "4",
                "booked_count", "1",
                "status", "AVAILABLE"
        );
        Map<String, String> s2 = SmartCampusServer.m(
                "doctor_name", "Dr. Meenakshi S",
                "specialization", "General Medicine",
                "date", today,
                "start_time", "15:00",
                "end_time", "16:00",
                "room", "Block B · Room G04",
                "capacity", "4",
                "booked_count", "0",
                "status", "AVAILABLE"
        );
        Map<String, String> s3 = SmartCampusServer.m(
                "doctor_name", "Dr. Arvind Bhat",
                "specialization", "Wellness & Counseling",
                "date", tomorrow,
                "start_time", "11:00",
                "end_time", "12:00",
                "room", "Block B · Room G06",
                "capacity", "3",
                "booked_count", "0",
                "status", "AVAILABLE"
        );
        SmartCampusServer.add("health_slots", s1);
        SmartCampusServer.add("health_slots", s2);
        SmartCampusServer.add("health_slots", s3);

        if (SmartCampusServer.tables.getOrDefault("health_appointments", List.of()).isEmpty()) {
            Map<String, String> appt = SmartCampusServer.m(
                    "slot_id", s1.get("id"),
                    "doctor_name", s1.get("doctor_name"),
                    "date", s1.get("date"),
                    "start_time", s1.get("start_time"),
                    "end_time", s1.get("end_time"),
                    "username", "student2",
                    "patient_name", "Rahul Kumar",
                    "patient_role", "STUDENT",
                    "reason", "Routine seasonal checkup",
                    "urgency", "ROUTINE",
                    "status", "COMPLETED",
                    "created_at", LocalDateTime.now().minusHours(4).toString(),
                    "data_origin", "SAMPLE"
            );
            SmartCampusServer.add("health_appointments", appt);

            if (SmartCampusServer.tables.getOrDefault("health_records", List.of()).isEmpty()) {
                SmartCampusServer.add("health_records", SmartCampusServer.m(
                        "appointment_id", appt.get("id"),
                        "username", "student2",
                        "patient_name", "Rahul Kumar",
                        "blood_group", "O+",
                        "allergies", "None reported",
                        "vitals", "BP 118/76, Temp 98.4 F",
                        "diagnosis", "Mild seasonal fatigue",
                        "prescription", "Hydration and Vitamin C for 5 days",
                        "confidential_notes", "Follow up if symptoms persist beyond 72 hours.",
                        "recorded_by", "healthdesk",
                        "recorded_at", LocalDateTime.now().minusHours(2).toString(),
                        "data_origin", "SAMPLE"
                ));
            }
        }
    }

    private static void ensurePlacements() {
        if (!SmartCampusServer.tables.getOrDefault("placement_drives", List.of()).isEmpty()) return;
        String[][] drives = {
                {"Google Cloud", "Cloud Software Engineering Intern", "INTERNSHIP", "INR 80,000/month", "7.5", "Bengaluru / Hybrid", LocalDate.now().plusDays(18).toString(), "Build distributed Java/Go backend services and CI/CD pipelines."},
                {"Infosys", "Specialist Programmer (Full-Time)", "FULL_TIME", "INR 9.5 LPA", "7.0", "Mysuru / Bengaluru", LocalDate.now().plusDays(25).toString(), "Full-stack Java, React, SQL, and cloud engineering role."},
                {"TCS", "Data & Analytics Trainee", "FULL_TIME", "INR 7.2 LPA", "6.5", "Bengaluru", LocalDate.now().plusDays(30).toString(), "SQL, Python data pipelines, and enterprise analytics dashboarding."},
                {"IBM Research", "AI & Applied ML Intern", "INTERNSHIP", "INR 65,000/month", "8.0", "Bengaluru", LocalDate.now().plusDays(21).toString(), "LLM evaluation, Python model engineering, and retrieval workflows."}
        };
        for (String[] d : drives) {
            SmartCampusServer.add("placement_drives", SmartCampusServer.m(
                    "company", d[0],
                    "title", d[1],
                    "drive_type", d[2],
                    "package_ctc", d[3],
                    "min_cgpa", d[4],
                    "location", d[5],
                    "deadline", d[6],
                    "description", d[7],
                    "status", "OPEN",
                    "posted_by", "admin",
                    "created_at", LocalDateTime.now().toString(),
                    "data_origin", "SAMPLE"
            ));
        }
    }

    private static void enrichFacultyProfiles() {
        int cabinNum = 201;
        for (var f : SmartCampusServer.tables.getOrDefault("faculty", List.of())) {
            if (f.getOrDefault("cabin", "").isBlank()) {
                f.put("cabin", "Block A · Room " + cabinNum++);
            }
            if (f.getOrDefault("availability", "").isBlank()) {
                f.put("availability", "Mon–Fri · 10:00–16:00 (Available)");
            }
            if (f.getOrDefault("specialization", "").isBlank()) {
                f.put("specialization", f.getOrDefault("department", "Engineering"));
            }
            if (f.getOrDefault("username", "").isBlank()) {
                for (var u : SmartCampusServer.tables.getOrDefault("users", List.of())) {
                    if ("FACULTY".equals(u.get("role")) && u.getOrDefault("name", "").equalsIgnoreCase(f.get("name"))) {
                        f.put("username", u.get("username"));
                        break;
                    }
                }
            }
        }
    }

    private static void ensureAnnouncementsAndEmergency() {
        if (SmartCampusServer.tables.getOrDefault("announcements", List.of()).isEmpty()) {
            SmartCampusServer.add("announcements", SmartCampusServer.m(
                    "title", "Welcome to Smart Campus 360 Cloud Portal",
                    "message", "Attendance, timetable, digital student ID, library loans, placements, and interactive campus navigation are live on the cloud database.",
                    "category", "GENERAL",
                    "published_by", "Administrator",
                    "published_role", "ADMIN",
                    "published_at", LocalDateTime.now().minusDays(1).toString(),
                    "data_origin", "SAMPLE"
            ));
            SmartCampusServer.add("announcements", SmartCampusServer.m(
                    "title", "75% Minimum Attendance Reminder",
                    "message", "Students must maintain at least 75% attendance across each course. Hackathon participation credits can be submitted under Hackathon Credits.",
                    "category", "ACADEMIC",
                    "published_by", "Dr. Ananya Rao",
                    "published_role", "FACULTY",
                    "published_at", LocalDateTime.now().toString(),
                    "data_origin", "SAMPLE"
            ));
        }
        if (SmartCampusServer.tables.getOrDefault("emergency_contacts", List.of()).isEmpty()) {
            SmartCampusServer.add("emergency_contacts", SmartCampusServer.m("title", "Campus Security Control Room", "phone", "+91 8192200100", "location", "Main Gate (Entrance & Security)", "category", "SECURITY", "available", "24/7"));
            SmartCampusServer.add("emergency_contacts", SmartCampusServer.m("title", "Campus Medical Room & First Aid", "phone", "+91 8192200108", "location", "Block B Ground · Health Desk", "category", "MEDICAL", "available", "08:00–20:00 (On-call 24/7)"));
            SmartCampusServer.add("emergency_contacts", SmartCampusServer.m("title", "Fire & Evacuation Helpline", "phone", "101 / +91 8192200112", "location", "Emergency Assembly Point · Central Lawn", "category", "FIRE", "available", "24/7"));
            SmartCampusServer.add("emergency_contacts", SmartCampusServer.m("title", "Chief Warden Emergency Desk", "phone", "+91 8192200101", "location", "Hostel Zone", "category", "HOSTEL", "available", "24/7"));
        }
    }

    private static void ensureSystemSettings() {
        if (!SmartCampusServer.tables.getOrDefault("system_settings", List.of()).isEmpty()) return;
        SmartCampusServer.add("system_settings", SmartCampusServer.m(
                "campus_name", "GM University · Smart Campus 360",
                "academic_term", "2026–27 Odd Semester",
                "attendance_threshold", "75",
                "self_registration_enabled", "true",
                "maintenance_banner", "",
                "updated_by", "system",
                "updated_at", LocalDateTime.now().toString()
        ));
    }

    private static void ensureCampusMap() {
        List<Map<String, String>> existingLocs = SmartCampusServer.tables.computeIfAbsent("campus_locations", k -> new ArrayList<>());
        Set<String> existingCodes = new HashSet<>();
        for (var loc : existingLocs) {
            existingCodes.add(loc.getOrDefault("code", "").toLowerCase(Locale.ROOT));
        }
        if (existingLocs.isEmpty() || existingLocs.stream().anyMatch(l -> "SAMPLE".equals(l.get("data_origin")))) {
            for (var loc : SmartCampusServer.CAMPUS_GRAPH.snapshotLocations()) {
                String code = loc.getOrDefault("code", "").toLowerCase(Locale.ROOT);
                if (!existingCodes.contains(code)) {
                    loc.put("data_origin", "SAMPLE");
                    SmartCampusServer.add("campus_locations", loc);
                    existingCodes.add(code);
                }
            }
        }
        List<Map<String, String>> existingPaths = SmartCampusServer.tables.computeIfAbsent("campus_paths", k -> new ArrayList<>());
        Set<String> existingEdgeKeys = new HashSet<>();
        for (var p : existingPaths) {
            String a = p.getOrDefault("from_code", ""), b = p.getOrDefault("to_code", ""), mode = p.getOrDefault("mode", "WALK");
            existingEdgeKeys.add((a.compareTo(b) <= 0 ? a + "|" + b : b + "|" + a) + "|" + mode);
        }
        if (existingPaths.isEmpty() || existingPaths.stream().anyMatch(p -> "SAMPLE".equals(p.get("data_origin")))) {
            for (var path : SmartCampusServer.CAMPUS_GRAPH.snapshotPaths()) {
                String a = path.getOrDefault("from_code", ""), b = path.getOrDefault("to_code", ""), mode = path.getOrDefault("mode", "WALK");
                String key = (a.compareTo(b) <= 0 ? a + "|" + b : b + "|" + a) + "|" + mode;
                if (!existingEdgeKeys.contains(key)) {
                    path.put("data_origin", "SAMPLE");
                    SmartCampusServer.add("campus_paths", path);
                    existingEdgeKeys.add(key);
                }
            }
        }
    }
}
