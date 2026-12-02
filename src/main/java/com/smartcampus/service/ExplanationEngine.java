package com.smartcampus.service;
import com.smartcampus.model.*; import java.util.*;
public class ExplanationEngine {
    public String explainRoom(Resource r,int capacity,String equipment){ List<String> reasons=new ArrayList<>(); if(r.getCapacity()>=capacity)reasons.add("capacity matches"); if(equipment==null||equipment.isBlank()||r.supports(equipment))reasons.add("required equipment available"); if(r.getStatus().equalsIgnoreCase("AVAILABLE"))reasons.add("currently available"); return String.join(", ",reasons); }
}
