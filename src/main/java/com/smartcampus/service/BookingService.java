package com.smartcampus.service;
import com.smartcampus.model.*; import java.util.*;
public class BookingService {
    private final List<Booking> bookings = new ArrayList<>();
    public synchronized void addBooking(Booking booking) throws BookingConflictException {
        for(Booking existing: bookings) if(existing.overlaps(booking)) throw new BookingConflictException("Resource is already booked for the requested time.");
        bookings.add(booking);
    }
    public synchronized void clear(){ bookings.clear(); }
    public synchronized List<Booking> getBookings(){ return List.copyOf(bookings); }
}
