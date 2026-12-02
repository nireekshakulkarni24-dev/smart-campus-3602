package com.smartcampus.model;
import java.util.*;
public class Resource {
    private final String id,name,type,location;
    private final int capacity;
    private final Set<String> equipment = new LinkedHashSet<>();
    private String status;
    public Resource(String id,String name,String type,String location,int capacity,String status){this.id=id;this.name=name;this.type=type;this.location=location;this.capacity=capacity;this.status=status;}
    public void addEquipment(String item){ equipment.add(item); }
    public boolean supports(String item){ return equipment.stream().anyMatch(x->x.equalsIgnoreCase(item)); }
    public String getId(){return id;} public String getName(){return name;} public String getType(){return type;} public String getLocation(){return location;} public int getCapacity(){return capacity;} public String getStatus(){return status;} public void setStatus(String s){status=s;} public Set<String> getEquipment(){return Collections.unmodifiableSet(equipment);}
}
