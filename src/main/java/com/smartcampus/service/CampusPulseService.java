package com.smartcampus.service;
import com.smartcampus.model.*; import java.util.*;
public class CampusPulseService {
    public double utilization(Collection<Booking> bookings, Collection<Resource> resources){ if(resources.isEmpty()) return 0; return Math.min(100.0, bookings.size()*100.0/(resources.size()*4)); }
    public Optional<Resource> mostSuitable(Collection<Resource> resources,int capacity,String equipment){ return resources.stream().filter(r->r.getCapacity()>=capacity&&r.getStatus().equalsIgnoreCase("AVAILABLE")&&(equipment==null||equipment.isBlank()||r.supports(equipment))).findFirst(); }
}
