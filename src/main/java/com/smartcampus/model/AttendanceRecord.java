package com.smartcampus.model;
public class AttendanceRecord {
    private final String student,course; private int present,total;
    public AttendanceRecord(String student,String course,int present,int total){this.student=student;this.course=course;this.present=present;this.total=total;}
    public void mark(boolean wasPresent){ total++; if(wasPresent)present++; }
    public double percentage(){ return total==0?100.0:(present*100.0/total); }
    public boolean needsWarning(){ return percentage()<75.0; }
    public int classesNeededFor75(){ int p=present,t=total; int n=0; while(t+n>0 && p*100.0/(t+n)<75.0){p++;n++;} return n; }
    public String getStudent(){return student;} public String getCourse(){return course;}
}
