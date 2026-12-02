package com.smartcampus.service;
import com.smartcampus.model.*; import java.util.*;
public class AttendanceService {
    public String status(AttendanceRecord record){ return record.needsWarning()?"WARNING":"GOOD"; }
    public List<AttendanceRecord> warnings(Collection<AttendanceRecord> records){ return records.stream().filter(AttendanceRecord::needsWarning).toList(); }
}
