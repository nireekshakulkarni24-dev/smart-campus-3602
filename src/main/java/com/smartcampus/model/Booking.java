package com.smartcampus.model;
public class Booking {
    private final String resource,date,start,end,user,purpose;
    public Booking(String resource,String date,String start,String end,String user,String purpose){this.resource=resource;this.date=date;this.start=start;this.end=end;this.user=user;this.purpose=purpose;}
    public boolean overlaps(Booking other){return resource.equals(other.resource)&&date.equals(other.date)&&start.compareTo(other.end)<0&&other.start.compareTo(end)<0;}
    public String getResource(){return resource;} public String getDate(){return date;} public String getStart(){return start;} public String getEnd(){return end;} public String getUser(){return user;} public String getPurpose(){return purpose;}
}
