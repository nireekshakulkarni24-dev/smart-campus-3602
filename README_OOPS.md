# Smart Campus 360 - OOPS Implementation Notes

This project intentionally demonstrates Java OOPS concepts in the backend.

## OOPS concepts used
- **Classes & Objects:** `Student`, `Faculty`, `Resource`, `Booking`, `Bus`, `LibraryBook`, `AttendanceRecord`, `MaintenanceItem`, `LostFoundItem`.
- **Encapsulation:** private fields with public methods/getters/setters.
- **Inheritance:** abstract `Person` -> `Student` and `Faculty`.
- **Polymorphism:** `getRole()` is overridden by `Student` and `Faculty`.
- **Abstraction:** `Person` defines common identity while subclasses provide their roles.
- **Methods:** booking validation, attendance calculation, maintenance checks, skill matching, lost/found matching, etc.
- **Collections:** `List`, `Set`, `Map`, streams and immutable views.
- **Exception handling:** `BookingConflictException` handles booking conflicts.
- **Multithreading:** the HTTP server uses a fixed thread pool; booking operations are protected by synchronized service methods / lock.
- **Streams & Lambda:** attendance warnings, skill matching and resource filtering use Java collections operations.

## Main service classes
- `BookingService` - synchronized conflict-safe booking.
- `AttendanceService` - attendance warning logic.
- `CampusPulseService` - utilization and resource matching.
- `WhatIfSimulator` - affected bookings and alternative resources.
- `SkillMatcher` - skill-to-course matching.
- `ExplanationEngine` - explains why a resource fits.

These classes are used by `SmartCampusServer`, not just stored as unused example code.

## Added navigation OOPS / algorithm module
- `CampusGraph` encapsulates campus nodes and weighted edges.
- Dijkstra shortest-path calculation selects a shortest walking route.
- Accessible routing filters out stair-only edges and can use lift/corridor edges.
- QR and manual location resolvers identify a node in the configured graph.
- The graph is demonstration data and must be replaced with surveyed GM University paths before real use.
