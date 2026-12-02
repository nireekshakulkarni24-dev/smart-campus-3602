package com.smartcampus.model;
import java.util.*;
public class Student extends Person {
    private final String course;
    private final int year;
    private final List<String> skills = new ArrayList<>();
    public Student(String name,String email,String course,int year){ super(name,email); this.course=course; this.year=year; }
    public void addSkill(String skill){ if(skill!=null && !skill.isBlank()) skills.add(skill.trim()); }
    public List<String> getSkills(){ return Collections.unmodifiableList(skills); }
    public String getCourse(){ return course; }
    public int getYear(){ return year; }
    @Override public String getRole(){ return "STUDENT"; }
}
