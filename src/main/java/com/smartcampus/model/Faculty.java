package com.smartcampus.model;
public class Faculty extends Person {
    private final String department;
    public Faculty(String name,String email,String department){ super(name,email); this.department=department; }
    public String getDepartment(){ return department; }
    @Override public String getRole(){ return "FACULTY"; }
}
