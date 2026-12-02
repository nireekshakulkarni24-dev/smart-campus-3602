package com.smartcampus.service;
import com.smartcampus.model.*; import java.util.*;
public class WhatIfSimulator {
    public List<Booking> affected(String unavailableResource,String date,Collection<Booking> bookings){ return bookings.stream().filter(b->b.getResource().equalsIgnoreCase(unavailableResource)&&b.getDate().equals(date)).toList(); }
    public List<Resource> alternatives(Collection<Resource> resources,String unavailableResource,int requiredCapacity){ return resources.stream().filter(r->!r.getName().equalsIgnoreCase(unavailableResource)&&r.getCapacity()>=requiredCapacity&&r.getStatus().equalsIgnoreCase("AVAILABLE")).toList(); }
}
