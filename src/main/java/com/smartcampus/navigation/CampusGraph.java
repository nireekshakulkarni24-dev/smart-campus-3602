package com.smartcampus.navigation;

import java.util.*;

/**
 * Configurable campus navigation graph backed by database locations and paths.
 * Uses schematic layout coordinates (x, y) for diagram rendering and optional
 * surveyed GPS coordinates (latitude, longitude) only when configured by Admin.
 */
public final class CampusGraph {
    private final Map<String, Map<String, String>> nodes = new LinkedHashMap<>();
    private final List<Edge> edges = new ArrayList<>();

    private record Edge(String id, String from, String to, double metres, boolean accessible, String mode) {}

    public CampusGraph() {
        loadDefaults();
    }

    public synchronized void loadDefaults() {
        nodes.clear();
        edges.clear();

        // Entrance, Exits & Transport
        node("gate", "Main Gate (Entrance & Security)", "ENTRANCE", "Main Campus", "Ground", 10, 0, "QR-GATE", "Primary campus entrance, ID check & 24/7 security office", "true", "");
        node("east-exit", "East Campus Exit", "EXIT", "East Campus", "Ground", 190, 15, "QR-EXIT-E", "East pedestrian & vehicle exit gate", "true", "");
        node("parking", "Main Parking Area", "PARKING", "West Zone", "Ground", -25, -20, "QR-PARK-W", "Student & visitor two-wheeler / four-wheeler parking", "true", "");
        node("bus", "East Bus Stop", "BUS_STOP", "East Campus", "Ground", 165, -5, "QR-BUS-E", "Campus shuttle and city bus bay", "true", "");

        // Administrative & Governance
        node("admin", "Administrative Office", "ADMIN_OFFICE", "Admin Block", "Ground", 45, 0, "QR-ADMIN-G", "University administration, admissions and fee counter", "true", "");
        node("principal", "Principal Office", "PRINCIPAL_OFFICE", "Admin Block", "1", 45, 28, "QR-PRIN-1", "Office of the Principal & Executive Boardroom", "true", "");
        node("exam-dept", "Examination Department", "EXAM_DEPT", "Admin Block", "1", 72, 28, "QR-EXAM-1", "Controller of Examinations, hall tickets & grade sheets", "true", "");

        // Academic Blocks, Departments & Faculty Rooms
        node("a-g", "Academic Block A (CS & Engg)", "ACADEMIC_BLOCK", "Block A", "Ground", 45, 65, "QR-A-G", "Academic Block A entrance & department notice lobby", "true", "");
        node("dept-cs", "CS Department Building Wing", "DEPARTMENT", "Block A", "1", 20, 95, "QR-DEPT-CS", "Department of Computer Science & Data Science office", "true", "");
        node("a-1", "Computer Lab 1", "COMPUTER_LAB", "Block A", "1", 50, 95, "QR-A-1", "First floor computing laboratory (Room 201)", "true", "");
        node("a-2", "Classroom A201", "CLASSROOM", "Block A", "2", 50, 128, "QR-A-2", "Second floor smart lecture room", "true", "");
        node("faculty-rooms", "Faculty Cabins & Rooms", "FACULTY_ROOMS", "Block A", "2", 80, 128, "QR-FAC-2", "Faculty consultation cabins & staff rooms", "true", "");
        node("a-wc", "Washroom Block A", "WASHROOM", "Block A", "1", 15, 65, "QR-A-WC", "Accessible restroom on Block A", "true", "");

        // Block B: Auditorium, Seminar Hall & Medical
        node("b-g", "Academic Block B", "ACADEMIC_BLOCK", "Block B", "Ground", 115, 65, "QR-B-G", "Block B lobby — Auditorium, Seminar & Medical wing", "true", "");
        node("auditorium", "Main Auditorium", "AUDITORIUM", "Block B", "Ground", 145, 78, "QR-AUD-G", "Central university auditorium for convocation & fests", "true", "");
        node("b-1", "Seminar Hall", "SEMINAR_HALL", "Block B", "1", 130, 108, "QR-B-1", "200-seat seminar hall and technical event venue", "true", "");
        node("health", "Medical Room & Health Desk", "MEDICAL", "Block B", "Ground", 105, 40, "QR-HEALTH-G", "Campus clinic, first-aid & medical consultation desk", "true", "EMERGENCY");

        // Block C: Science Labs & Library
        node("library", "Central Library", "LIBRARY", "Library Block", "Ground", 85, 5, "QR-LIB-G", "Central library, digital catalog & reading hall", "true", "");
        node("sci-lab", "Science & Physics Laboratories", "SCIENCE_LAB", "Block C", "1", 105, 130, "QR-SCI-1", "Applied Physics, Chemistry & Electronics laboratories", "true", "");

        // Student Life, Hostels & Emergency Assembly
        node("canteen", "Campus Canteen", "CANTEEN", "Student Center", "Ground", 75, -35, "QR-CAN-G", "Campus dining hall and student commons", "true", "");
        node("hostel", "Hostel Buildings (Boys & Girls)", "HOSTEL", "Hostel Zone", "Ground", 175, -35, "QR-HOSTEL-G", "Boys and Girls student residence blocks", "true", "");
        node("sports", "Sports Ground", "SPORTS", "South Campus", "Ground", 125, -55, "QR-SPORT-G", "Main cricket, football & athletics ground", "true", "");
        node("assembly-point", "Emergency Assembly Point", "EMERGENCY_ASSEMBLY", "Central Lawn", "Ground", 10, 40, "QR-ASSM-G", "Designated open-air emergency evacuation assembly area", "true", "EMERGENCY");

        // Edges (schematic walking distances in metres)
        edge("e1", "gate", "admin", 35, true, "WALK");
        edge("e2", "gate", "parking", 35, true, "WALK");
        edge("e3", "gate", "assembly-point", 40, true, "WALK");
        edge("e4", "admin", "library", 42, true, "WALK");
        edge("e5", "admin", "principal", 18, false, "STAIRS");
        edge("e6", "admin", "principal", 24, true, "LIFT");
        edge("e7", "principal", "exam-dept", 22, true, "CORRIDOR");
        edge("e8", "library", "bus", 80, true, "WALK");
        edge("e9", "bus", "east-exit", 28, true, "WALK");
        edge("e10", "admin", "canteen", 48, true, "WALK");
        edge("e11", "canteen", "a-g", 95, true, "WALK");
        edge("e12", "admin", "a-g", 65, true, "WALK");
        edge("e13", "assembly-point", "a-g", 38, true, "WALK");
        edge("e14", "a-g", "b-g", 70, true, "WALK");
        edge("e15", "b-g", "bus", 75, true, "WALK");
        edge("e16", "a-g", "a-1", 32, false, "STAIRS");
        edge("e17", "a-g", "a-1", 40, true, "LIFT");
        edge("e18", "a-1", "dept-cs", 28, true, "CORRIDOR");
        edge("e19", "a-1", "a-2", 32, false, "STAIRS");
        edge("e20", "a-1", "a-2", 40, true, "LIFT");
        edge("e21", "a-2", "faculty-rooms", 26, true, "CORRIDOR");
        edge("e22", "a-g", "a-wc", 24, true, "CORRIDOR");
        edge("e23", "b-g", "b-1", 42, false, "STAIRS");
        edge("e24", "b-g", "b-1", 52, true, "LIFT");
        edge("e25", "b-g", "auditorium", 32, true, "WALK");
        edge("e26", "b-g", "health", 25, true, "CORRIDOR");
        edge("e27", "b-1", "sci-lab", 35, true, "CORRIDOR");
        edge("e28", "bus", "hostel", 42, true, "WALK");
        edge("e29", "canteen", "hostel", 98, true, "WALK");
        edge("e30", "canteen", "sports", 52, true, "WALK");
        edge("e31", "sports", "hostel", 55, true, "WALK");
    }

    public synchronized void reload(List<Map<String, String>> locations, List<Map<String, String>> paths) {
        if (locations == null || locations.isEmpty()) {
            loadDefaults();
            return;
        }
        nodes.clear();
        edges.clear();
        for (Map<String, String> loc : locations) {
            String code = loc.getOrDefault("code", loc.getOrDefault("id", "")).trim();
            if (code.isEmpty()) continue;
            Map<String, String> n = new LinkedHashMap<>(loc);
            n.put("id", code);
            n.put("record_id", loc.getOrDefault("id", code));
            n.putIfAbsent("accessible", "true");
            n.putIfAbsent("emergency_tag", "");
            nodes.put(code, n);
        }
        if (paths != null) {
            for (Map<String, String> path : paths) {
                String from = path.getOrDefault("from_code", "").trim();
                String to = path.getOrDefault("to_code", "").trim();
                if (!nodes.containsKey(from) || !nodes.containsKey(to)) continue;
                double metres = 50;
                try { metres = Double.parseDouble(path.getOrDefault("metres", "50")); } catch (NumberFormatException ignored) {}
                boolean accessible = !"false".equalsIgnoreCase(path.getOrDefault("accessible", "true"));
                String mode = path.getOrDefault("mode", "WALK");
                String id = path.getOrDefault("id", from + "-" + to);
                edge(id, from, to, metres, accessible, mode);
            }
        }
    }

    public synchronized List<Map<String, String>> snapshotLocations() {
        List<Map<String, String>> out = new ArrayList<>();
        for (Map<String, String> n : nodes.values()) {
            Map<String, String> row = new LinkedHashMap<>(n);
            row.put("code", n.get("id"));
            out.add(row);
        }
        return out;
    }

    public synchronized List<Map<String, String>> snapshotPaths() {
        List<Map<String, String>> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Edge e : edges) {
            String key = e.from.compareTo(e.to) <= 0 ? e.from + "|" + e.to + "|" + e.mode : e.to + "|" + e.from + "|" + e.mode;
            if (!seen.add(key)) continue;
            Map<String, String> row = new LinkedHashMap<>();
            row.put("from_code", e.from);
            row.put("to_code", e.to);
            row.put("metres", String.valueOf((int) Math.round(e.metres)));
            row.put("accessible", String.valueOf(e.accessible));
            row.put("mode", e.mode);
            out.add(row);
        }
        return out;
    }

    private void node(String id, String name, String type, String building, String floor, int x, int y, String qr, String description, String accessible, String emergencyTag) {
        Map<String, String> n = new LinkedHashMap<>();
        n.put("id", id);
        n.put("code", id);
        n.put("name", name);
        n.put("type", type);
        n.put("building", building);
        n.put("floor", floor);
        n.put("x", String.valueOf(x));
        n.put("y", String.valueOf(y));
        n.put("qr", qr);
        n.put("description", description);
        n.put("accessible", accessible);
        n.put("emergency_tag", emergencyTag);
        nodes.put(id, n);
    }

    private void edge(String id, String a, String b, double d, boolean ac, String mode) {
        edges.add(new Edge(id, a, b, d, ac, mode));
        edges.add(new Edge(id, b, a, d, ac, mode));
    }

    public synchronized List<Map<String, String>> destinations(String q) {
        String s = q == null ? "" : q.toLowerCase(Locale.ROOT);
        return nodes.values().stream()
                .filter(n -> (n.getOrDefault("name", "") + " " + n.getOrDefault("type", "") + " "
                        + n.getOrDefault("building", "") + " " + n.getOrDefault("floor", "") + " "
                        + n.getOrDefault("description", "") + " " + n.getOrDefault("emergency_tag", ""))
                        .toLowerCase(Locale.ROOT).contains(s))
                .map(LinkedHashMap::new)
                .map(m -> (Map<String, String>) m)
                .toList();
    }

    public synchronized List<Map<String, String>> emergencyShortcuts() {
        return nodes.values().stream()
                .filter(n -> "EMERGENCY".equalsIgnoreCase(n.getOrDefault("emergency_tag", ""))
                        || Set.of("MEDICAL", "EMERGENCY_ASSEMBLY", "ENTRANCE", "EXIT").contains(n.getOrDefault("type", "").toUpperCase(Locale.ROOT)))
                .map(LinkedHashMap::new)
                .map(m -> (Map<String, String>) m)
                .toList();
    }

    public synchronized Map<String, String> byQr(String qr) {
        if (qr == null) return null;
        return nodes.values().stream().filter(n -> qr.equalsIgnoreCase(n.getOrDefault("qr", ""))).findFirst().orElse(null);
    }

    public synchronized Map<String, String> byManual(String building, String floor, String room) {
        return nodes.values().stream()
                .filter(n -> n.getOrDefault("building", "").equalsIgnoreCase(building)
                        && n.getOrDefault("floor", "").equalsIgnoreCase(floor)
                        && (room == null || room.isBlank() || n.getOrDefault("name", "").equalsIgnoreCase(room)))
                .findFirst().orElse(null);
    }

    public synchronized List<Map<String, String>> nearby(String id) {
        List<Map<String, String>> o = new ArrayList<>();
        for (Edge e : edges) {
            if (e.from.equals(id)) {
                Map<String, String> target = nodes.get(e.to);
                if (target != null && !o.contains(target)) o.add(target);
            }
        }
        return o;
    }

    public synchronized Map<String, Object> route(String from, String to, boolean accessible) {
        if (!nodes.containsKey(from) || !nodes.containsKey(to)) {
            throw new IllegalArgumentException("Unknown start or destination node");
        }
        if (from.equals(to)) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("distance_metres", 0L);
            r.put("estimated_walk_minutes", 0L);
            r.put("accessible", accessible);
            Map<String, String> single = new LinkedHashMap<>(nodes.get(from));
            single.put("step", "1");
            r.put("steps", List.of(single));
            return r;
        }
        Map<String, Double> d = new HashMap<>();
        Map<String, Edge> prev = new HashMap<>();
        Set<String> done = new HashSet<>();
        for (String id : nodes.keySet()) d.put(id, Double.POSITIVE_INFINITY);
        d.put(from, 0d);
        while (true) {
            String u = null;
            double best = Double.POSITIVE_INFINITY;
            for (var x : d.entrySet()) {
                if (!done.contains(x.getKey()) && x.getValue() < best) {
                    u = x.getKey();
                    best = x.getValue();
                }
            }
            if (u == null || u.equals(to)) break;
            done.add(u);
            for (Edge e : edges) {
                if (e.from.equals(u) && (!accessible || e.accessible)) {
                    double nd = d.get(u) + e.metres;
                    if (nd < d.get(e.to)) {
                        d.put(e.to, nd);
                        prev.put(e.to, e);
                    }
                }
            }
        }
        if (!Double.isFinite(d.get(to))) {
            throw new IllegalArgumentException("No route for the selected accessibility preference");
        }
        List<String> ids = new ArrayList<>();
        for (String at = to; !at.equals(from); ) {
            ids.add(at);
            Edge e = prev.get(at);
            if (e == null) throw new IllegalArgumentException("Route unavailable");
            at = e.from;
        }
        ids.add(from);
        Collections.reverse(ids);
        List<Map<String, String>> path = new ArrayList<>();
        for (int i = 0; i < ids.size(); i++) {
            Map<String, String> n = new LinkedHashMap<>(nodes.get(ids.get(i)));
            n.put("step", String.valueOf(i + 1));
            if (i > 0) {
                Edge e = prev.get(ids.get(i));
                n.put("from_previous_metres", String.valueOf(Math.round(e.metres)));
                n.put("travel_mode", e.mode);
            }
            path.add(n);
        }
        long dist = Math.round(d.get(to));
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("distance_metres", dist);
        r.put("estimated_walk_minutes", Math.max(1L, Math.round(dist / 75.0)));
        r.put("accessible", accessible);
        r.put("steps", path);
        return r;
    }
}
