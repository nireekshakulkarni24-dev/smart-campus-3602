package com.smartcampus.service;
import com.smartcampus.model.*; import java.util.*;
public class SkillMatcher {
    public int score(Student student,String courseName,String code){ String text=(courseName+" "+code).toLowerCase(); return Math.min(100,40+(int)student.getSkills().stream().filter(s->text.contains(s.toLowerCase())).count()*15); }
}
