package com.smartcampus.navigation;

import java.util.*;

/**
 * Configurable campus navigation graph backed by database locations and paths.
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
        node("gate", "Main Gate", "BUS_STOP", "Main Campus", "Ground", 0, 0, "QR-GATE", "Campus main entrance and security gate");
        node("admin", "Admin Office", "OFFICE", "Admin Block", "Ground", 35, 0, "QR-ADMIN-G", "University administration and fee counter");
        node("library", "Library", "LIBRARY", "Library Block", "Ground", 75, 10, "QR-LIB-G", "Central library and reading hall");
        node("canteen", "Canteen", "CANTEEN", "Student Center", "Ground", 65, -35, "QR-CAN-G", "Campus dining and student commons");
        node("a-g", "Block A Lobby", "BUILDING", "Block A", "Ground", 35, 45, "QR-A-G", "Computer Science & Engineering block entrance");
        node("a-1", "Computer Lab 1", "LAB", "Block A", "1", 45, 80, "QR-A-1", "First floor computing laboratory (201)");
        node("a-2", "Classroom A201", "CLASSROOM", "Block A", "2", 55, 115, "QR-A-2", "Second floor smart lecture room");
        node("a-wc", "Washroom A1", "WASHROOM", "Block A", "1", 15, 80, "QR-A-WC", "Accessible restroom on Block A floor 1");
        node("b-g", "Block B Lobby", "BUILDING", "Block B", "Ground", 105, 55, "QR-B-G", "Seminar & medical block entrance");
        node("b-1", "Seminar Hall", "CLASSROOM", "Block B", "1", 125, 90, "QR-B-1", "200-seat auditorium and event venue");
        node("health", "Health Desk & Medical Room", "MEDICAL", "Block B", "Ground", 95, 35, "QR-HEALTH-G", "Campus clinic and medical consultation desk");
        node("hostel", "Student Hostels", "HOSTEL", "Hostel Zone", "Ground", 155, -25, "QR-HOSTEL-G", "Boys and Girls residence blocks");
        node("bus", "East Bus Stop", "BUS_STOP", "East Campus", "Ground", 145, 5, "QR-BUS-E", "Campus shuttle and city bus bay");

        edge("e1", "gate", "admin", 35, true, "WALK");
        edge("e2", "admin", "library", 42, true, "WALK");
        edge("e3", "library", "bus", 72, true, "WALK");
        edge("e4", "admin", "canteen", 48, true, "WALK");
        edge("e5", "canteen", "a-g", 88, true, "WALK");
        edge("e6", "admin", "a-g", 48, true, "WALK");
        edge("e7", "a-g", "b-g", 72, true, "WALK");
        edge("e8", "b-g", "bus", 62, true, "WALK");
        edge("e9", "a-g", "a-1", 38, false, "STAIRS");
        edge("e10", "a-g", "a-1", 48, true, "LIFT");
        edge("e11", "a-1", "a-2", 36, false, "STAIRS");
        edge("e12", "a-1", "a-2", 46, true, "LIFT");
        edge("e13", "a-1", "a-wc", 30, true, "CORRIDOR");
        edge("e14", "b-g", "b-1", 42, false, "STAIRS");
        edge("e15", "b-g", "b-1", 55, true, "LIFT");
        edge("e16", "b-g", "health", 24, true, "CORRIDOR");
        edge("e17", "bus", "hostel", 45, true, "WALK");
        edge("e18", "canteen", "hostel", 92, true, "WALK");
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

    private void node(String id, String name, String type, String building, String floor, int x, int y, String qr, String description) {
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
                        + n.getOrDefault("building", "") + " " + n.getOrDefault("description", ""))
                        .toLowerCase(Locale.ROOT).contains(s))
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
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("distance_metres", Math.round(d.get(to)));
        r.put("accessible", accessible);
        r.put("steps", path);
        return r;
    }
}
