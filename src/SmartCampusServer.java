import com.sun.net.httpserver.*;
import com.smartcampus.model.*;
import com.smartcampus.service.*;
import com.smartcampus.navigation.CampusGraph;
import com.smartcampus.service.GateFaceService;
import com.google.zxing.BarcodeFormat;import com.google.zxing.EncodeHintType;import com.google.zxing.MultiFormatWriter;import com.google.zxing.common.BitMatrix;
import javax.imageio.ImageIO;import javax.crypto.Cipher;import javax.crypto.Mac;import javax.crypto.spec.GCMParameterSpec;import javax.crypto.spec.SecretKeySpec;
import java.awt.image.BufferedImage;import java.io.*;import java.net.*;import java.nio.*;import java.nio.charset.StandardCharsets;import java.nio.file.*;import java.security.*;import java.time.*;import java.util.*;import java.util.concurrent.*;

public class SmartCampusServer {
 static int PORT=8080; static final Path DATA=Paths.get(System.getenv("SMARTCAMPUS_DATA_DIR")!=null&&!System.getenv("SMARTCAMPUS_DATA_DIR").isBlank()?System.getenv("SMARTCAMPUS_DATA_DIR"):"data"); static final Path DB=DATA.resolve("store.db");
 static final Object LOCK=new Object(); static Map<String,List<Map<String,String>>> tables=new LinkedHashMap<>();
 static final Map<String,Map<String,String>> SESSIONS=new ConcurrentHashMap<>();
 static final long SESSION_TTL=8L*60*60*1000;
 static final BookingService BOOKING_SERVICE=new BookingService();
 static final AttendanceService ATTENDANCE_SERVICE=new AttendanceService();
 static final CampusPulseService PULSE_SERVICE=new CampusPulseService();
 static final WhatIfSimulator WHAT_IF=new WhatIfSimulator();
 static final SkillMatcher SKILL_MATCHER=new SkillMatcher();
 static final ExplanationEngine EXPLANATION_ENGINE=new ExplanationEngine();
 static final CampusGraph CAMPUS_GRAPH=new CampusGraph();
 static final java.util.concurrent.atomic.AtomicLong DATA_VERSION=new java.util.concurrent.atomic.AtomicLong(1);
 public static void main(String[] a)throws Exception{String envPort=System.getenv("PORT");if(envPort!=null&&!envPort.isBlank())PORT=Integer.parseInt(envPort.trim());if(a.length>0)PORT=Integer.parseInt(a[0]);Files.createDirectories(DATA.resolve("notes"));load();seed();HttpServer s=HttpServer.create(new InetSocketAddress("0.0.0.0",PORT),0);s.createContext("/",SmartCampusServer::handle);s.setExecutor(Executors.newFixedThreadPool(16));System.out.println("Smart Campus 360: http://0.0.0.0:"+PORT+" (data="+DATA.toAbsolutePath()+")");s.start();}
 static void load()throws Exception{List<String> lines=CloudSyncStore.loadLines();if(lines!=null&&!lines.isEmpty()){Files.createDirectories(DATA);Files.write(DB,lines,StandardCharsets.UTF_8);}else if(Files.exists(DB)){lines=Files.readAllLines(DB);}else return;for(String line:lines){String[] p=line.split("\\t",-1);if(p.length<3)continue;tables.computeIfAbsent(p[0],k->new ArrayList<>()).add(parse(p[1],p[2]));}long now=System.currentTimeMillis();for(var s:tables.getOrDefault("sessions",List.of())){try{if(Long.parseLong(s.getOrDefault("expires","0"))>=now&&!s.getOrDefault("token","").isBlank())SESSIONS.put(s.get("token"),new LinkedHashMap<>(s));}catch(Exception ignored){}}}
 static void save()throws Exception{List<String> out=new ArrayList<>();for(var e:tables.entrySet())for(var r:e.getValue())out.add(e.getKey()+"\t"+r.getOrDefault("id","")+"\t"+encode(r));Files.createDirectories(DATA);Files.write(DB,out,StandardCharsets.UTF_8);CloudSyncStore.saveLines(out);DATA_VERSION.incrementAndGet();}
 static String encode(Map<String,String> r){StringBuilder b=new StringBuilder();for(var e:r.entrySet()){if(e.getKey().equals("id"))continue;if(b.length()>0)b.append("|");String v=e.getValue()==null?"":e.getValue();b.append(e.getKey()).append("=").append(v.replace("\\","\\\\").replace("|","\\p").replace("=","\\e").replace("\r","").replace("\n","\\n"));}return b.toString();}
 static Map<String,String> parse(String id,String s){Map<String,String> r=new LinkedHashMap<>();r.put("id",id);String[] x=s.split("(?<!\\\\)\\|",-1);for(String q:x){int k=q.indexOf('=');if(k<0)continue;r.put(q.substring(0,k),q.substring(k+1).replace("\\n","\n").replace("\\e","=").replace("\\p","|").replace("\\\\","\\"));}return r;}
 static void seed()throws Exception{if(!tables.isEmpty()){migrate();ensureModuleData();CampusDataSeeder.ensureAll();securePasswords();save();loadBookingObjects();return;}
  add("users",m("username","admin","password","admin","role","ADMIN","name","Administrator"));add("users",m("username","faculty","password","faculty","role","FACULTY","name","Dr. Ananya Rao"));add("users",m("username","student","password","student","role","STUDENT","name","Aditya Verma"));
  add("students",m("name","Aditya Verma","email","aditya@example.com","course","CS-DS","year","2","skills","Java,Python,SQL,Data Science"));add("students",m("name","Rahul Kumar","email","rahul@example.com","course","CS","year","2","skills","Java,Web,DBMS"));add("students",m("name","Sneha Patel","email","sneha@example.com","course","AI-DS","year","3","skills","Python,ML,Statistics"));add("students",m("name","Rohan Desai","email","rohan@example.com","course","CS","year","2","skills","Java,Kotlin,Android"));add("students",m("name","Riya Sharma","email","riya@example.com","course","AI-DS","year","3","skills","Python,TensorFlow,Data Science"));add("students",m("name","Aarav Nair","email","aarav@example.com","course","CS-DS","year","2","skills","Python,SQL,Data Analytics"));
  add("faculty",m("name","Dr. Ananya Rao","email","ananya@example.com","department","Computer Science"));add("faculty",m("name","Prof. Kiran M","email","kiran@example.com","department","Data Science"));
  add("courses",m("code","CS301","name","Object-Oriented Programming","faculty","Dr. Ananya Rao","credits","4"));add("courses",m("code","CS302","name","Operating Systems","faculty","Prof. Kiran M","credits","4"));add("courses",m("code","DS303","name","Data Structures","faculty","Dr. Ananya Rao","credits","3"));add("courses",m("code","DS401","name","Applied Data Science","faculty","Prof. Kiran M","credits","4"));
  add("resources",m("name","Computer Lab 1","type","LAB","location","Block A - 201","capacity","60","equipment","Projector, 30 PCs, Arduino kits","status","AVAILABLE"));add("resources",m("name","Seminar Hall","type","HALL","location","Block B - Ground","capacity","200","equipment","Projector, Audio System","status","AVAILABLE"));add("resources",m("name","Project Lab","type","LAB","location","Block A - 305","capacity","40","equipment","Projector, Raspberry Pi, Arduino","status","AVAILABLE"));add("resources",m("name","Smart Classroom C302","type","CLASSROOM","location","Block C - 302","capacity","50","equipment","Smart Board, Projector","status","AVAILABLE"));
  add("books",m("title","Operating System Concepts","author","Silberschatz","isbn","9781119456339","category","Computer Science","copies","4","available","3","shelf","CS-A4"));add("books",m("title","Java: The Complete Reference","author","Herbert Schildt","isbn","9781260440232","category","Programming","copies","5","available","4","shelf","PG-B2"));add("books",m("title","Data Structures and Algorithms","author","Mark Allen Weiss","isbn","9780132576277","category","Computer Science","copies","3","available","1","shelf","CS-C1"));
  add("events",m("title","Tech Fest 2026","date","2026-10-15","location","Main Auditorium","description","Annual technical festival"));add("events",m("title","Hackathon Orientation","date","2026-10-02","location","Seminar Hall","description","Project and hackathon briefing"));
  add("notes",m("title","OOPS Unit 1 Notes","course","CS301","faculty","Dr. Ananya Rao","file","OOPS_Unit1.pdf","date","2026-09-20"));add("notes",m("title","OS Unit 1 Notes","course","CS302","faculty","Prof. Kiran M","file","OS_Unit1.pdf","date","2026-09-21"));
  add("assignments",m("title","Inheritance Practice","course","CS301","due","2026-10-03","status","Open"));add("assignments",m("title","Process Management Lab","course","CS302","due","2026-10-05","status","Open"));
  add("attendance",m("student","Aditya Verma","course","CS301","date","2026-09-25","status","Present"));add("attendance",m("student","Aditya Verma","course","CS302","date","2026-09-25","status","Present"));add("attendance",m("student","Aditya Verma","course","DS303","date","2026-09-25","status","Absent"));
  add("bookings",m("resource","Computer Lab 1","resource_id",rid("Computer Lab 1"),"user","Dr. Ananya Rao","date","2026-10-01","start","10:00","end","12:00","purpose","OOPS Lab"));
  add("buses",m("bus","BUS-01","route","Hostel → Main Gate → Block A → Block C","status","ON TIME","eta","6 min"));add("buses",m("bus","BUS-02","route","Main Gate → Library → Block B → Hostel","status","DELAYED","eta","14 min"));add("buses",m("bus","BUS-03","route","Hostel → Sports Complex → Block A","status","ON TIME","eta","9 min"));
  add("lostfound",m("item","Black Wallet","type","LOST","location","Library","date","2026-09-26","status","LOST","reported_by","Aditya Verma","description","Black wallet with student card"));add("lostfound",m("item","USB Drive","type","FOUND","location","Computer Lab 1","date","2026-09-26","status","FOUND","reported_by","Rahul Kumar","description","32GB black USB drive"));
  add("maintenance",m("equipment","Projector - Block A 201","resource","Computer Lab 1","usage_hours","188","last_maintenance","2026-07-15","threshold_hours","200","status","HEALTHY"));add("maintenance",m("equipment","AC - Seminar Hall","resource","Seminar Hall","usage_hours","420","last_maintenance","2026-06-01","threshold_hours","400","status","MAINTENANCE DUE"));add("maintenance",m("equipment","Smart Board - C302","resource","Smart Classroom C302","usage_hours","95","last_maintenance","2026-08-20","threshold_hours","300","status","HEALTHY"));
  ensureCityBuses();ensureModuleData();CampusDataSeeder.ensureAll();securePasswords();save(); loadBookingObjects(); }
 static void loadBookingObjects(){ synchronized(BOOKING_SERVICE){ for(var r:tables.getOrDefault("bookings",List.of())){ try{BOOKING_SERVICE.addBooking(new Booking(r.get("resource"),r.get("date"),r.get("start"),r.get("end"),r.get("user"),r.get("purpose")));}catch(Exception ignored){} } } }
 static void migrate()throws Exception{
  for(var entry:tables.entrySet()){for(var row:entry.getValue()){for(var col:row.entrySet()){if(col.getValue()!=null&&col.getValue().contains("Abhilash N A"))col.setValue(col.getValue().replace("Abhilash N A","Aditya Verma"));if(col.getValue()!=null&&col.getValue().contains("abhilash@example.com"))col.setValue(col.getValue().replace("abhilash@example.com","aditya@example.com"));}}}
  if(tables.getOrDefault("students",List.of()).stream().noneMatch(x->"Aditya Verma".equals(x.get("name"))))add("students",m("name","Aditya Verma","email","aditya@example.com","course","CS-DS","year","2","skills","Java,Python,SQL,Data Science"));
  if(tables.getOrDefault("students",List.of()).stream().anyMatch(x->x.get("skills")!=null)==false)for(var x:tables.getOrDefault("students",List.of()))x.put("skills","Java,Python");
  for(var s:tables.getOrDefault("students",List.of()))if(s.get("linkedin")==null||s.get("linkedin").isBlank())s.put("linkedin","https://www.linkedin.com/in/"+s.get("name").toLowerCase().replaceAll("[^a-z0-9]","-"));
  for(var f:tables.getOrDefault("faculty",List.of()))if(f.get("linkedin")==null||f.get("linkedin").isBlank())f.put("linkedin","https://www.linkedin.com/in/"+f.get("name").toLowerCase().replaceAll("[^a-z0-9]","-"));
  for(var fs:tables.getOrDefault("fee_structures",List.of()))if(fs.get("due_date")==null||fs.get("due_date").isBlank())fs.put("due_date",LocalDate.now().plusDays(30).toString());
  if(tables.getOrDefault("resources",List.of()).stream().noneMatch(x->"Smart Classroom C302".equals(x.get("name"))))add("resources",m("name","Smart Classroom C302","type","CLASSROOM","location","Block C - 302","capacity","50","equipment","Smart Board, Projector","status","AVAILABLE"));
  if(tables.getOrDefault("resources",List.of()).stream().noneMatch(x->"Project Lab".equals(x.get("name"))))add("resources",m("name","Project Lab","type","LAB","location","Block A - 305","capacity","40","equipment","Projector, Raspberry Pi, Arduino","status","AVAILABLE"));
  if(tables.getOrDefault("buses",List.of()).isEmpty()){add("buses",m("bus","BUS-01","route","Hostel → Main Gate → Block A → Block C","status","ON TIME","eta","6 min"));add("buses",m("bus","BUS-02","route","Main Gate → Library → Block B → Hostel","status","DELAYED","eta","14 min"));add("buses",m("bus","BUS-03","route","Hostel → Sports Complex → Block A","status","ON TIME","eta","9 min"));}
  if(tables.getOrDefault("lostfound",List.of()).isEmpty()){add("lostfound",m("item","Black Wallet","type","LOST","location","Library","date","2026-09-26","status","LOST","reported_by","Aditya Verma","description","Black wallet with student card"));add("lostfound",m("item","USB Drive","type","FOUND","location","Computer Lab 1","date","2026-09-26","status","FOUND","reported_by","Rahul Kumar","description","32GB black USB drive"));}
  if(tables.getOrDefault("maintenance",List.of()).isEmpty()){add("maintenance",m("equipment","Projector - Block A 201","resource","Computer Lab 1","usage_hours","188","last_maintenance","2026-07-15","threshold_hours","200","status","HEALTHY"));add("maintenance",m("equipment","AC - Seminar Hall","resource","Seminar Hall","usage_hours","420","last_maintenance","2026-06-01","threshold_hours","400","status","MAINTENANCE DUE"));add("maintenance",m("equipment","Smart Board - C302","resource","Smart Classroom C302","usage_hours","95","last_maintenance","2026-08-20","threshold_hours","300","status","HEALTHY"));}
  if(tables.getOrDefault("courses",List.of()).stream().noneMatch(x->"DS401".equals(x.get("code"))))add("courses",m("code","DS401","name","Applied Data Science","faculty","Prof. Kiran M","credits","4"));
  ensureCityBuses();ensureModuleData();securePasswords(); save();
 }
 static void ensureModuleData(){
  if(tables.getOrDefault("gates",List.of()).isEmpty())add("gates",m("gate_number","GATE-01","name","Main Gate","location","Main Entrance","active","true","created_at",LocalDateTime.now().toString()));
  if(tables.getOrDefault("gate_config",List.of()).isEmpty())add("gate_config",m("cosine_threshold",System.getenv().getOrDefault("SMARTCAMPUS_FACE_COSINE_THRESHOLD","0.65"),"duplicate_seconds","30","retention_days","180","access_enabled","true"));
  ensureUser("library","library","LIBRARY","Library Desk");
  ensureUser("hostelstudent","hostelstudent","HOSTEL_STUDENT","Hostel Student");
  ensureUser("warden","warden","HOSTEL_WARDEN","Hostel Warden");
  ensureUser("hosteladmin","hosteladmin","HOSTEL_ADMIN","Hostel Administrator");
  if(tables.getOrDefault("hostel_buildings",List.of()).isEmpty()){
   add("hostel_buildings",m("name","Boys Hostel","gender","BOYS","description","Boys' student residence","status","OPEN"));
   add("hostel_buildings",m("name","Girls Hostel","gender","GIRLS","description","Girls' student residence","status","OPEN"));
   for(var building:tables.get("hostel_buildings"))for(int floor=1;floor<=2;floor++){
    Map<String,String> f=m("building_id",building.get("id"),"floor_number",String.valueOf(floor));add("hostel_floors",f);
    for(int room=1;room<=2;room++){
     String number=(building.get("gender").equals("BOYS")?"B":"G")+floor+"0"+room;
     Map<String,String> r=m("building_id",building.get("id"),"floor_id",f.get("id"),"room_number",number,"capacity","2","status","OPEN");add("hostel_rooms",r);
     for(int bed=1;bed<=2;bed++)add("hostel_beds",m("room_id",r.get("id"),"bed_number",String.valueOf(bed),"status","AVAILABLE"));
    }
   }
  }
  if(tables.getOrDefault("mess_menu",List.of()).isEmpty()){
   String[][] menu={{"Monday","Idli, sambar","Rice, dal, vegetables","Fruit","Chapati, paneer curry"},{"Tuesday","Poha","Rice, sambar, vegetables","Tea, snack","Rice, egg curry"},{"Wednesday","Upma","Rice, dal, vegetables","Fruit","Chapati, mixed vegetables"},{"Thursday","Dosa, chutney","Rice, rasam, vegetables","Tea, snack","Rice, chicken curry"},{"Friday","Pongal","Rice, dal, vegetables","Fruit","Chapati, chana masala"},{"Saturday","Paratha","Rice, sambar, vegetables","Tea, snack","Rice, vegetable curry"},{"Sunday","Bread, omelette","Rice, dal, vegetables","Fruit","Special dinner"}};
   for(String[] day:menu)add("mess_menu",m("day",day[0],"breakfast",day[1],"lunch",day[2],"snacks",day[3],"dinner",day[4],"sample","true"));
  }
  if(tables.getOrDefault("hostel_rules",List.of()).isEmpty()){
   String[] rules={"Follow hostel entry and visitor timings published by the warden.","Keep rooms and shared facilities clean; report damage promptly.","Do not tamper with fire-safety equipment or block exits.","Respect quiet hours and other residents.","Use the leave process and wait for warden approval before departure."};
   for(String rule:rules)add("hostel_rules",m("text",rule));
  }
  ensureCampusSamples();
  ensureDefaultFeeStructures();
   if(tables.getOrDefault("attendance",List.of()).size()<12){
    String[][] attendance={{"Rahul Kumar","CS301","2026-10-01","Present"},{"Sneha Patel","CS301","2026-10-01","Present"},{"Meera Hegde","CS301","2026-10-01","Late"},{"Aditya Verma","CS301","2026-10-03","Present"},{"Rahul Kumar","CS302","2026-10-02","Absent"},{"Sneha Patel","AI-DS","2026-10-02","Present"},{"Meera Hegde","DS303","2026-10-04","Present"},{"Kavya Rao","AI-DS","2026-10-04","Present"},{"Nisha Kulkarni","CS-DS","2026-10-05","Absent"},{"Aditya Verma","DS303","2026-10-06","Present"},{"Rohan Desai","CS301","2026-10-06","Present"},{"Kavya Rao","CS302","2026-10-07","Present"}};
    for(String[] record:attendance)if(tables.getOrDefault("attendance",List.of()).stream().noneMatch(row->record[0].equals(row.get("student"))&&record[1].equals(row.get("course"))&&record[2].equals(row.get("date"))))add("attendance",m("student",record[0],"course",record[1],"date",record[2],"status",record[3]));
   }
 }
 static void ensureDefaultFeeStructures(){
  if(tables.getOrDefault("fee_structures",List.of()).stream().noneMatch(r->"COLLEGE".equals(r.get("type")))){
   Map<String,String>college=m("type","COLLEGE","scope","ALL","semester","ALL","department","","due_date","","installments","1","partial_allowed","true","tuition_fee","70000.00","examination_fee","5000.00","laboratory_fee","10000.00","library_fee","5000.00","other_charges","10000.00","total","100000.00","created_by","system","created_at",LocalDateTime.now().toString());
   add("fee_structures",college);
  }
  if(tables.getOrDefault("fee_structures",List.of()).stream().noneMatch(r->"HOSTEL".equals(r.get("type")))){
   Map<String,String>hostel=m("type","HOSTEL","scope","ALL","semester","ALL","department","","due_date","","installments","1","partial_allowed","true","admission_fee","10000.00","accommodation_fee","50000.00","mess_fee","30000.00","maintenance_fee","5000.00","other_charges","5000.00","total","100000.00","created_by","system","created_at",LocalDateTime.now().toString());
   add("fee_structures",hostel);
  }
 }
 static void ensureCampusSamples(){
  String[][] students={{"Aarav Sharma","aarav@example.com","CS-DS","2","Java,Python"},{"Kavya Rao","kavya@example.com","AI-DS","3","Python,Machine Learning"},{"Rohan Desai","rohan@example.com","CS","1","Java,Web Development"},{"Meera Hegde","meera@example.com","CS-DS","2","SQL,Data Science"},{"Nisha Kulkarni","nisha@example.com","AI-DS","3","Python,Statistics"}};
  for(String[] student:students)if(tables.getOrDefault("students",List.of()).stream().noneMatch(r->student[0].equalsIgnoreCase(r.get("name"))))add("students",m("name",student[0],"email",student[1],"course",student[2],"year",student[3],"skills",student[4]));
  String[][] faculty={{"Dr. Priya Nair","priya@example.com","Computer Science"},{"Prof. Arjun Malhotra","arjun@example.com","Information Technology"},{"Dr. Deepa Shetty","deepa@example.com","Data Science"},{"Prof. Vikram Joshi","vikram@example.com","Electronics"}};
  for(String[] member:faculty)if(tables.getOrDefault("faculty",List.of()).stream().noneMatch(r->member[0].equalsIgnoreCase(r.get("name"))))add("faculty",m("name",member[0],"email",member[1],"department",member[2]));
  String[][] books={{"Clean Code","Robert C. Martin","9780132350884","Programming","PG-C3"},{"Introduction to Algorithms","Thomas H. Cormen","9780262046305","Computer Science","CS-B1"},{"Database System Concepts","Abraham Silberschatz","9780078022159","Databases","DB-A2"},{"Python Crash Course","Eric Matthes","9781718502703","Programming","PG-A1"},{"Computer Networks","Andrew S. Tanenbaum","9780132126953","Networking","NW-B3"}};
  for(String[] book:books)if(tables.getOrDefault("books",List.of()).stream().noneMatch(r->book[0].equalsIgnoreCase(r.get("title"))))add("books",m("title",book[0],"author",book[1],"isbn",book[2],"category",book[3],"copies","4","available","4","shelf",book[4]));
  if(tables.getOrDefault("sports",List.of()).isEmpty()){
   String[][] sports={{"Cricket","Team sport","Main ground","Campus cricket matches and practice.","Aarav Sharma","Dr. Priya Nair"},{"Football","Team sport","Football field","Inter-department football.","Rohan Desai","Prof. Arjun Malhotra"},{"Basketball","Team sport","Indoor court","Basketball practice and friendly games.","Meera Hegde","Dr. Deepa Shetty"},{"Volleyball","Team sport","Outdoor court","Volleyball practice and tournaments.","Nisha Kulkarni","Prof. Vikram Joshi"},{"Badminton","Racquet sport","Indoor court","Singles and doubles badminton.","Kavya Rao","Dr. Priya Nair"},{"Athletics","Track and field","Athletic track","Track events and fitness training.","Rahul Kumar","Prof. Arjun Malhotra"},{"Kabaddi","Team sport","Indoor sports arena","Kabaddi practice and inter-department matches.","Sneha P","Dr. Deepa Shetty"},{"Table Tennis","Racquet sport","Indoor sports room","Singles and doubles table-tennis practice.","Meera Hegde","Prof. Vikram Joshi"},{"Chess","Mind sport","Student commons","Rated chess sessions and campus tournaments.","Rohan Desai","Dr. Priya Nair"},{"Kho-Kho","Team sport","Main ground","Kho-Kho training and competitions.","Nisha Kulkarni","Prof. Arjun Malhotra"},{"Swimming","Aquatic sport","Campus pool","Swimming practice and time trials.","Kavya Rao","Dr. Deepa Shetty"},{"Yoga","Wellness","Yoga hall","Guided yoga and campus wellness sessions.","Rahul Kumar","Prof. Kiran M"},{"Hockey","Team sport","Sports field","Hockey practice and inter-college matches.","Aarav Sharma","Prof. Arjun Malhotra"},{"Throwball","Team sport","Outdoor court","Throwball team practice and tournaments.","Sneha P","Dr. Priya Nair"}};
   for(String[] sport:sports)add("sports",m("name",sport[0],"category",sport[1],"venue",sport[2],"description",sport[3],"student_coordinator",sport[4],"faculty_coordinator",sport[5]));
  }
  if(tables.getOrDefault("sports_events",List.of()).isEmpty()){
   add("sports_events",m("sport","Cricket","title","Inter-Department Cricket Cup","date",LocalDate.now().plusDays(7).toString(),"location","Main Ground","student_coordinator","Aarav Sharma","faculty_coordinator","Dr. Priya Nair","status","SAMPLE"));
   add("sports_events",m("sport","Football","title","Campus Football League","date",LocalDate.now().plusDays(15).toString(),"location","Football Field","student_coordinator","Rohan Desai","faculty_coordinator","Prof. Arjun Malhotra","status","SAMPLE"));
   add("sports_events",m("sport","Badminton","title","Badminton Doubles Invitational","date",LocalDate.now().plusDays(22).toString(),"location","Indoor Court","student_coordinator","Kavya Rao","faculty_coordinator","Dr. Deepa Shetty","status","SAMPLE"));
  }
  if(tables.getOrDefault("technical_events",List.of()).isEmpty()){
   add("technical_events",m("title","Campus Innovation Hackathon","date",LocalDate.now().plusDays(14).toString(),"location","Innovation Lab","description","A sample student hackathon focused on practical campus solutions.","created_by","sample","created_by_name","Dr. Priya Nair","faculty_coordinator","Dr. Priya Nair","student_coordinator","Aarav Sharma","status","SAMPLE"));
   add("technical_events",m("title","Emerging Technologies Seminar","date",LocalDate.now().plusDays(30).toString(),"location","Main Auditorium","description","A sample seminar covering current software and engineering topics.","created_by","sample","created_by_name","Prof. Arjun Malhotra","faculty_coordinator","Prof. Arjun Malhotra","student_coordinator","Meera Hegde","status","SAMPLE"));
  }
 }
 static void ensureUser(String username,String password,String role,String name){if(tables.getOrDefault("users",List.of()).stream().noneMatch(r->username.equals(r.get("username"))))add("users",m("username",username,"password",password,"role",role,"name",name));}
 static void securePasswords(){for(var user:tables.getOrDefault("users",List.of())){String password=user.getOrDefault("password","");if(!password.startsWith("pbkdf2$"))user.put("password",hashPassword(password));}}
 static String hashPassword(String password){
  try{byte[] salt=new byte[16];new java.security.SecureRandom().nextBytes(salt);int iterations=210000;var spec=new javax.crypto.spec.PBEKeySpec(password.toCharArray(),salt,iterations,256);byte[] hash=javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();spec.clearPassword();return "pbkdf2$"+iterations+"$"+Base64.getEncoder().encodeToString(salt)+"$"+Base64.getEncoder().encodeToString(hash);}
  catch(Exception e){throw new IllegalStateException("Unable to secure account passwords",e);}
 }
 static boolean verifyPassword(String password,String encoded){
  try{String[] parts=encoded.split("\\$",4);if(parts.length!=4||!parts[0].equals("pbkdf2"))return false;int iterations=Integer.parseInt(parts[1]);byte[] salt=Base64.getDecoder().decode(parts[2]),expected=Base64.getDecoder().decode(parts[3]);var spec=new javax.crypto.spec.PBEKeySpec(password.toCharArray(),salt,iterations,expected.length*8);byte[] actual=javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();spec.clearPassword();return java.security.MessageDigest.isEqual(expected,actual);}
  catch(Exception e){return false;}
 }
 static void ensureCityBuses(){
  String[][] routes={{"BUS-04","Harihara","Harihar","GM University → Harihara"},{"BUS-05","Batthi","Bathi","GM University → Batthi"},{"BUS-06","Sahmnur","Shamnur","GM University → Sahmnur"}};
  for(String[] route:routes){Map<String,String> bus=null;for(var existing:tables.getOrDefault("buses",List.of()))if(route[0].equals(existing.get("bus"))){bus=existing;break;}
   if(bus==null){bus=m("bus",route[0],"route",route[3],"status","SCHEDULED","eta","Schedule varies");add("buses",bus);}
   bus.put("city",route[1]);bus.put("covered_cities",route[1]);bus.put("city_aliases",route[2]);bus.put("route",route[3]);bus.put("stops","Campus pickup → "+route[1]);
  }
 }
 static String rid(String name){for(var r:tables.getOrDefault("resources",List.of()))if(name.equals(r.get("name")))return r.get("id");return "";}
 static Map<String,String> m(String...x){Map<String,String> r=new LinkedHashMap<>();for(int i=0;i<x.length;i+=2)r.put(x[i],x[i+1]);return r;}
 static void add(String t,Map<String,String> r){r.putIfAbsent("id",UUID.randomUUID().toString());tables.computeIfAbsent(t,k->new ArrayList<>()).add(r);}
 static void applyCors(HttpExchange e){
  String origin=e.getRequestHeaders().getFirst("Origin");
  Set<String> allowed=new HashSet<>(Set.of(
   "https://smartcampus-360-nk24.web.app",
   "https://smartcampus-360-nk24.firebaseapp.com",
   "https://smartcampus360-api.onrender.com"
  ));
  String extra=System.getenv("ALLOWED_ORIGINS");
  if(extra!=null&&!extra.isBlank())for(String o:extra.split(","))if(!o.isBlank())allowed.add(o.trim());
  if(origin!=null&&(allowed.contains(origin)||origin.startsWith("http://localhost:")||origin.startsWith("http://127.0.0.1:"))){
   e.getResponseHeaders().set("Access-Control-Allow-Origin",origin);
   e.getResponseHeaders().set("Vary","Origin");
  }
  e.getResponseHeaders().set("Access-Control-Allow-Headers","Content-Type, Authorization");
  e.getResponseHeaders().set("Access-Control-Allow-Methods","GET, POST, PUT, DELETE, OPTIONS");
 }
 static void handle(HttpExchange e)throws IOException{
  applyCors(e);
  if("OPTIONS".equalsIgnoreCase(e.getRequestMethod())){e.sendResponseHeaders(204,-1);e.close();return;}
  try{
   String p=e.getRequestURI().getPath();
   if(p.equals("/")||p.equals("/index.html")){file(e,"web/index.html","text/html");return;}
   if(p.startsWith("/web/")){String rel=p.substring(1);if(!rel.contains("..")){file(e,rel,mime(p));return;}}
   if(!p.startsWith("/api/")&&!p.contains("..")){Path rootAsset=Paths.get("web",p.substring(1));if(Files.isRegularFile(rootAsset)){file(e,rootAsset.toString(),mime(p));return;}}
   if(CampusModules.handleIfMatched(e,p))return;
   if(p.startsWith("/api/hostel/")){hostelApi(e,p);return;}
   if(p.startsWith("/api/fees/")){feeApi(e,p);return;}
   if(p.startsWith("/api/gate/")){gateApi(e,p);return;}
   if("/api/technical-events".equals(p)){technicalEvents(e);return;}
   if("/api/sports/registrations".equals(p)){sportsRegistrations(e);return;}
   if(p.startsWith("/api/")&&!Set.of("/api/health","/api/login","/api/register","/api/password-reset","/api/forgot-password","/api/auth/firebase","/api/logout","/api/fees/webhook").contains(p)&&!legacyApiAccess(e,p))return;
   switch(p){
    case "/api/health"->send(e,200,obj(m("ok","true","service","Smart Campus 360 API","version","2.0","firebase_configured",String.valueOf(firebaseApiKey()!=null),"persistent_cloud_db",String.valueOf(CloudSyncStore.isConfigured()),"cloud_sync_reason",CloudSyncStore.diagnosticReason())));
    case "/api/login"->login(e);
    case "/api/forgot-password"->forgotPassword(e);
    case "/api/auth/firebase"->authFirebase(e);
    case "/api/auth/session"->authSession(e);
    case "/api/logout"->logout(e);
    case "/api/data"->data(e);
    case "/api/dashboard"->dash(e);
    case "/api/add"->addApi(e);
    case "/api/delete"->del(e);
    case "/api/attendance"->attendance(e);
    case "/api/notifications"->notifications(e);
    case "/api/notes/upload"->upload(e);
    case "/api/assignments"->assignments(e);
    case "/api/borrow"->borrow(e);
    case "/api/booking"->booking(e);
    case "/api/profile"->profile(e);
    case "/api/directory"->directory(e);
    case "/api/profile/update"->profile(e);
    case "/api/loans"->loans(e);
    case "/api/helpdesk"->helpdesk(e);
    case "/api/digital-twin"->digitalTwin(e);
    case "/api/whatif"->whatIf(e);
    case "/api/pulse"->pulse(e);
    case "/api/skills"->skills(e);
    case "/api/lostfound"->lostFound(e);
    case "/api/maintenance"->maintenance(e);
    case "/api/emergency"->emergency(e);
    case "/api/transport"->transport(e);
    case "/api/copilot"->copilot(e);
    case "/api/navigation/destinations"->navDestinations(e);
    case "/api/navigation/route"->navRoute(e);
    case "/api/navigation/locate"->navLocate(e);
    case "/api/navigation/nearby"->navNearby(e);
    default->send(e,404,"{\"error\":\"Not found\"}");
   }
  }catch(Exception x){send(e,500,"{\"error\":\""+esc(x.getMessage())+"\"}");}
 }
 static String createSessionToken(Map<String,String>r)throws Exception{
  byte[] raw=new byte[32];new java.security.SecureRandom().nextBytes(raw);
  String token=Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
  String exp=String.valueOf(System.currentTimeMillis()+SESSION_TTL);
  Map<String,String> principal=m("token",token,"username",r.get("username"),"email",r.getOrDefault("email",""),"name",r.get("name"),"role",r.get("role"),"expires",exp);
  SESSIONS.put(token,principal);
  synchronized(LOCK){
   long now=System.currentTimeMillis();
   tables.computeIfAbsent("sessions",k->new ArrayList<>()).removeIf(s->{try{return Long.parseLong(s.getOrDefault("expires","0"))<now;}catch(Exception ex){return true;}});
   add("sessions",new LinkedHashMap<>(principal));
   save();
  }
  return token;
 }
 static Map<String,String> findUserByIdentifier(String id){
  if(id==null||id.isBlank())return null;
  String q=id.trim();
  for(var r:tables.getOrDefault("users",List.of())){
   if(q.equalsIgnoreCase(r.getOrDefault("username",""))||q.equalsIgnoreCase(r.getOrDefault("email","")))return r;
  }
  return null;
 }
 static void ensureRoleProfile(Map<String,String>user,String course,String dept){
  String role=user.get("role"),name=user.get("name"),email=user.getOrDefault("email",""),username=user.get("username");
  if("STUDENT".equals(role)){
   if(tables.getOrDefault("students",List.of()).stream().noneMatch(s->username.equalsIgnoreCase(s.getOrDefault("username",""))||name.equalsIgnoreCase(s.get("name"))||(!email.isBlank()&&email.equalsIgnoreCase(s.getOrDefault("email","")))))
    add("students",m("username",username,"name",name,"email",email,"course",course.isBlank()?"CS-DS":course,"department",dept.isBlank()?"Computer Science":dept,"semester","1","year","1","skills","Java,Python","data_origin","INSTITUTIONAL"));
  }else if("FACULTY".equals(role)){
   if(tables.getOrDefault("faculty",List.of()).stream().noneMatch(f->name.equalsIgnoreCase(f.get("name"))||(!email.isBlank()&&email.equalsIgnoreCase(f.getOrDefault("email","")))))
    add("faculty",m("name",name,"email",email,"department",dept.isBlank()?"Computer Science":dept));
  }else if("HOSTEL_STUDENT".equals(role)){
   hostelProfile(username,name);
  }
 }
 static void login(HttpExchange e)throws Exception{
  if(!"POST".equalsIgnoreCase(e.getRequestMethod())){send(e,405,obj(m("ok","false","error","Use POST")));return;}
  String b=read(e);
  String rawEmail=val(b,"email").trim(),rawUser=val(b,"username").trim();
  String identifier=!rawEmail.isBlank()?rawEmail:rawUser;
  String p=val(b,"password"),requestedRole=val(b,"role").trim().toUpperCase(Locale.ROOT);
  if(identifier.isBlank()||p.isBlank()){send(e,400,obj(m("ok","false","error","Please enter your email or username and password.")));return;}
  Map<String,String>r=findUserByIdentifier(identifier);
  if(r!=null&&verifyPassword(p,r.getOrDefault("password",""))){
   if("false".equalsIgnoreCase(r.getOrDefault("active","true"))){send(e,403,obj(m("ok","false","error","This account is disabled.")));return;}
   if(!requestedRole.isBlank()&&!requestedRole.equals(r.get("role"))){send(e,403,obj(m("ok","false","error","This account does not have the selected role.")));return;}
   String token=createSessionToken(r);
   send(e,200,obj(m("ok","true","username",r.get("username"),"email",r.getOrDefault("email",""),"role",r.get("role"),"name",r.get("name"),"token",token)));
   return;
  }
  send(e,401,obj(m("ok","false","error","Invalid login credentials. Please check and try again.")));
 }
 static String firebaseApiKey(){String k=System.getenv("FIREBASE_API_KEY");return (k==null||k.isBlank())?null:k.trim();}
 static String firebaseRequest(String endpoint,String jsonBody)throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL("https://identitytoolkit.googleapis.com/v1/"+endpoint).openConnection();
  c.setRequestMethod("POST");c.setConnectTimeout(10000);c.setReadTimeout(12000);
  c.setRequestProperty("Content-Type","application/json; charset=utf-8");c.setDoOutput(true);
  try(OutputStream os=c.getOutputStream()){os.write(jsonBody.getBytes(StandardCharsets.UTF_8));}
  int code=c.getResponseCode();
  InputStream is=code>=200&&code<300?c.getInputStream():c.getErrorStream();
  String body=is==null?"":new String(is.readAllBytes(),StandardCharsets.UTF_8);
  c.disconnect();
  if(code<200||code>=300){
   String msg=jsonField(body,"message");
   throw new IllegalStateException(msg.isBlank()?"Firebase authentication failed (HTTP "+code+")":msg);
  }
  return body;
 }
 static void forgotPassword(HttpExchange e)throws Exception{
  if(!"POST".equalsIgnoreCase(e.getRequestMethod())){send(e,405,obj(m("ok","false","error","Use POST")));return;}
  String email=val(read(e),"email").trim().toLowerCase(Locale.ROOT);
  if(!email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")){send(e,400,obj(m("ok","false","error","Please enter a valid email address.")));return;}
  String fbKey=firebaseApiKey();
  if(fbKey!=null){
   try{
    firebaseRequest("accounts:sendOobCode?key="+URLEncoder.encode(fbKey,StandardCharsets.UTF_8),"{\"requestType\":\"PASSWORD_RESET\",\"email\":\""+esc(email)+"\"}");
    send(e,200,obj(m("ok","true","message","Password reset email sent to "+email+". Check your inbox.")));
    return;
   }catch(Exception ex){
    send(e,400,obj(m("ok","false","error",ex.getMessage())));
    return;
   }
  }
  send(e,503,obj(m("ok","false","error","Password reset email service is not configured yet. Configure FIREBASE_API_KEY or use account password reset.")));
 }
 static void authFirebase(HttpExchange e)throws Exception{
  if(!"POST".equalsIgnoreCase(e.getRequestMethod())){send(e,405,obj(m("ok","false","error","Use POST")));return;}
  String fbKey=firebaseApiKey();
  if(fbKey==null){send(e,503,obj(m("ok","false","error","Firebase backend verification is not configured. Set FIREBASE_API_KEY on the server.")));return;}
  String b=read(e),idToken=val(b,"idToken").trim(),reqName=val(b,"name").trim(),reqRole=val(b,"role").trim().toUpperCase(Locale.ROOT);
  if(idToken.isBlank()){send(e,400,obj(m("ok","false","error","Firebase ID token is required.")));return;}
  String lookup;
  try{lookup=firebaseRequest("accounts:lookup?key="+URLEncoder.encode(fbKey,StandardCharsets.UTF_8),"{\"idToken\":\""+esc(idToken)+"\"}");}
  catch(Exception ex){send(e,401,obj(m("ok","false","error","Unable to verify your Firebase session. Please sign in again.")));return;}
  String email=jsonField(lookup,"email").trim().toLowerCase(Locale.ROOT),uid=jsonField(lookup,"localId").trim(),displayName=jsonField(lookup,"displayName").trim();
  if(email.isBlank()||uid.isBlank()){send(e,401,obj(m("ok","false","error","Verified Firebase account email was not found.")));return;}
  if(displayName.isBlank())displayName=!reqName.isBlank()?reqName:email.substring(0,email.indexOf('@'));
  if(!Set.of("STUDENT","FACULTY","HOSTEL_STUDENT").contains(reqRole))reqRole="STUDENT";
  synchronized(LOCK){
   Map<String,String>user=findUserByIdentifier(email);
   if(user==null){
    String base=email.substring(0,email.indexOf('@')).replaceAll("[^a-z0-9._-]","").toLowerCase(Locale.ROOT);
    if(base.isBlank())base="user";
    String username=base;int suffix=2;
    while(findUserByIdentifier(username)!=null){username=base+suffix;suffix++;}
    user=m("username",username,"email",email,"password",hashPassword(UUID.randomUUID().toString()),"role",reqRole,"name",displayName,"firebase_uid",uid,"active","true","created_at",LocalDateTime.now().toString());
    add("users",user);
    ensureRoleProfile(user,"","");
    CampusDataSeeder.ensureAll();
    save();
   }else{
    if("false".equalsIgnoreCase(user.getOrDefault("active","true"))){send(e,403,obj(m("ok","false","error","This account is disabled.")));return;}
    if(!uid.equals(user.get("firebase_uid"))){user.put("firebase_uid",uid);save();}
   }
   String token=createSessionToken(user);
   send(e,200,obj(m("ok","true","username",user.get("username"),"email",user.getOrDefault("email",email),"role",user.get("role"),"name",user.get("name"),"token",token)));
  }
 }
 static void authSession(HttpExchange e)throws Exception{
  Map<String,String>user=session(e);
  if(user==null){send(e,401,obj(m("ok","false","error","Session expired. Please sign in again.")));return;}
  send(e,200,obj(m("ok","true","username",user.get("username"),"email",user.getOrDefault("email",""),"role",user.get("role"),"name",user.get("name"))));
 }
 static void logout(HttpExchange e)throws Exception{String authorization=e.getRequestHeaders().getFirst("Authorization");if(authorization!=null&&authorization.startsWith("Bearer ")){String tok=authorization.substring(7);SESSIONS.remove(tok);synchronized(LOCK){if(tables.getOrDefault("sessions",new ArrayList<>()).removeIf(s->tok.equals(s.get("token")))){try{save();}catch(Exception ignored){}}}}send(e,200,obj(m("ok","true")));}
 static boolean legacyApiAccess(HttpExchange e,String path)throws IOException{
  Map<String,String>user=session(e);if(user==null){send(e,401,obj(m("error","Sign in to access this API")));return false;}
  String role=user.get("role"),method=e.getRequestMethod(),table=param(e,"table");
  if("ADMIN".equals(role))return true;
  if("/api/copilot".equals(path)||"/api/emergency".equals(path)||"/api/transport".equals(path)||"/api/profile/update".equals(path)||"/api/directory".equals(path)||path.startsWith("/api/navigation/"))return true;
  if("/api/profile".equals(path)&&param(e,"name").isBlank())return true;
  if("LIBRARY".equals(role)){if(("/api/data".equals(path)&&Set.of("books","loans").contains(table))||"/api/loans".equals(path)||"/api/borrow".equals(path))return true;send(e,403,obj(m("error","Library accounts may access library services only")));return false;}
  if("EXAM_CONTROLLER".equals(role)){if("/api/data".equals(path)&&Set.of("courses","students","resources","faculty","departments").contains(table))return true;send(e,403,obj(m("error","Exam controller accounts may access examination and academic catalog routes only")));return false;}
  if("HEALTH_DESK".equals(role)){if("/api/data".equals(path)&&Set.of("students","faculty").contains(table))return true;send(e,403,obj(m("error","Health desk accounts may access health desk services only")));return false;}
  if(role.startsWith("HOSTEL_")){send(e,403,obj(m("error","Use the role-specific hostel services for this account")));return false;}
  if(!Set.of("STUDENT","FACULTY").contains(role)){send(e,403,obj(m("error","This account cannot access the requested service")));return false;}
  if(Set.of("/api/add","/api/delete").contains(path)){send(e,403,obj(m("error","Administrator access is required")));return false;}
  if("/api/attendance".equals(path)&&!"FACULTY".equals(role)){send(e,403,obj(m("error","Faculty access is required")));return false;}
  if("/api/notes/upload".equals(path)&&!"FACULTY".equals(role)){send(e,403,obj(m("error","Faculty access is required")));return false;}
  if("/api/borrow".equals(path)&&!"STUDENT".equals(role)){send(e,403,obj(m("error","Student access is required")));return false;}
  if("/api/loans".equals(path)&&!"STUDENT".equals(role)){send(e,403,obj(m("error","Student access is required")));return false;}
  if("/api/notifications".equals(path)&&!"STUDENT".equals(role)){send(e,403,obj(m("error","Student access is required")));return false;}
  if("/api/skills".equals(path)&&!"STUDENT".equals(role)){send(e,403,obj(m("error","Student access is required")));return false;}
  if("/api/maintenance".equals(path)&&"POST".equalsIgnoreCase(method)){send(e,403,obj(m("error","Administrator access is required")));return false;}
  String reqName=param(e,"name");
  if("/api/profile".equals(path)&&"GET".equalsIgnoreCase(method)&&!reqName.isBlank()&&!user.get("name").equalsIgnoreCase(reqName)&&!user.get("username").equalsIgnoreCase(reqName)){send(e,403,obj(m("error","You cannot access another user's profile")));return false;}
  String reqStu=param(e,"student");
  if("/api/notifications".equals(path)&&!reqStu.isBlank()&&!user.get("name").equalsIgnoreCase(reqStu)){send(e,403,obj(m("error","You cannot access another student's notifications")));return false;}
  if("/api/skills".equals(path)&&!reqStu.isBlank()&&!user.get("name").equalsIgnoreCase(reqStu)){send(e,403,obj(m("error","You cannot access another student's recommendations")));return false;}
  return true;
 }
 static Map<String,String> session(HttpExchange e){String authorization=e.getRequestHeaders().getFirst("Authorization");if(authorization==null||!authorization.startsWith("Bearer "))return null;String token=authorization.substring(7);Map<String,String> principal=SESSIONS.get(token);if(principal==null)return null;if(Long.parseLong(principal.get("expires"))<System.currentTimeMillis()){SESSIONS.remove(token);return null;}return principal;}
 static boolean requireRoles(HttpExchange e,String...roles)throws IOException{Map<String,String> principal=session(e);if(principal==null){send(e,401,obj(m("error","Sign in again to continue")));return false;}for(String role:roles)if(role.equals(principal.get("role")))return true;send(e,403,obj(m("error","Your account is not authorized for this action")));return false;}
 static void data(HttpExchange e)throws Exception{
  String t=param(e,"table");
  if(!Set.of("students","faculty","courses","departments","resources","books","notes","assignments","attendance","bookings","buses","events","sports","sports_events","lostfound","maintenance","loans","helpdesk").contains(t)){send(e,400,obj(m("error","Unknown data table")));return;}
  Map<String,String>user=session(e);
  String role=user.get("role");
  Set<String> facultyCourses=new HashSet<>();
  if("FACULTY".equals(role)){for(var c:tables.getOrDefault("courses",List.of()))if(user.get("name").equalsIgnoreCase(c.get("faculty")))facultyCourses.add(c.getOrDefault("code","").toUpperCase(Locale.ROOT));}
  List<Map<String,String>>rows=new ArrayList<>();
  for(var row:tables.getOrDefault(t,List.of())){
   if("STUDENT".equals(role)&&"students".equals(t)&&!user.get("name").equalsIgnoreCase(row.get("name"))&&!user.get("username").equalsIgnoreCase(row.getOrDefault("username","")))continue;
   if("STUDENT".equals(role)&&"attendance".equals(t)&&!user.get("name").equalsIgnoreCase(row.get("student")))continue;
   if("FACULTY".equals(role)&&"attendance".equals(t)&&!facultyCourses.isEmpty()&&!facultyCourses.contains(row.getOrDefault("course","").toUpperCase(Locale.ROOT)))continue;
   if("STUDENT".equals(role)&&"loans".equals(t)&&!user.get("name").equalsIgnoreCase(row.get("user")))continue;
   if(!"ADMIN".equals(role)&&"helpdesk".equals(t)&&!user.get("name").equalsIgnoreCase(row.get("reported_by")))continue;
   rows.add(row);
  }
  synchronized(LOCK){send(e,200,array(rows));}
 }
 static void technicalEvents(HttpExchange e)throws Exception{
  String method=e.getRequestMethod();if(!Set.of("GET","POST").contains(method)){send(e,405,obj(m("error","Use GET or POST")));return;}
  Map<String,String>user=session(e);if(user==null){requireRoles(e,"STUDENT","FACULTY","ADMIN");return;}
  if("GET".equals(method)){if(!requireRoles(e,"STUDENT","FACULTY","ADMIN"))return;send(e,200,array(new ArrayList<>(tables.getOrDefault("technical_events",List.of()))));return;}
  if(!requireRoles(e,"FACULTY","ADMIN"))return;
  String body=read(e),title=val(body,"title").trim(),date=val(body,"date"),location=val(body,"location").trim(),description=val(body,"description").trim();
  if(title.isBlank()||title.length()>100||location.isBlank()||location.length()>120||description.isBlank()||description.length()>1000){send(e,400,obj(m("error","Provide a title (100 characters max), location (120 characters max), and description (1000 characters max)")));return;}
  try{LocalDate.parse(date);}catch(Exception invalid){send(e,400,obj(m("error","Enter the event date as YYYY-MM-DD")));return;}
  String coordinator=val(body,"student_coordinator").trim();if(coordinator.length()>80){send(e,400,obj(m("error","Student coordinator name cannot exceed 80 characters")));return;}
  synchronized(LOCK){Map<String,String>event=m("title",title,"date",date,"location",location,"description",description,"created_by",user.get("username"),"created_by_name",user.get("name"),"faculty_coordinator",user.get("name"),"student_coordinator",coordinator,"status","PUBLISHED","created_at",LocalDateTime.now().toString());add("technical_events",event);save();send(e,201,obj(m("ok","true","id",event.get("id"))));}
 }
 static void sportsRegistrations(HttpExchange e)throws Exception{
  String method=e.getRequestMethod();
  if("GET".equals(method)){
   if(!requireRoles(e,"STUDENT","FACULTY","ADMIN"))return;
   Map<String,String>principal=session(e);List<Map<String,String>>visible=new ArrayList<>();
   for(var registration:tables.getOrDefault("sports_registrations",List.of()))
    if(!"STUDENT".equals(principal.get("role"))||principal.get("username").equals(registration.get("username")))visible.add(registration);
   send(e,200,array(visible));return;
  }
  if(!"POST".equals(method)){send(e,405,obj(m("error","Use GET or POST")));return;}
  if(!requireRoles(e,"STUDENT"))return;
  String sportId=val(read(e),"sport_id").trim();if(sportId.isBlank()){send(e,400,obj(m("error","Sport ID is required")));return;}
  Map<String,String>principal=session(e),sport=null;
  for(var candidate:tables.getOrDefault("sports",List.of()))if(sportId.equals(candidate.get("id")))sport=candidate;
  if(sport==null){send(e,404,obj(m("error","Sport not found")));return;}
  String username=principal.get("username");
  synchronized(LOCK){
   for(var registration:tables.getOrDefault("sports_registrations",List.of()))
    if(username.equals(registration.get("username"))&&sportId.equals(registration.get("sport_id"))){send(e,409,obj(m("error","You are already registered for this sport")));return;}
   String studentName=principal.get("name");
   Map<String,String>student=null;for(var candidate:tables.getOrDefault("students",List.of()))if(studentName.equals(candidate.get("name")))student=candidate;
   if(student==null){send(e,404,obj(m("error","Student profile not found")));return;}
   Map<String,String>registration=m("username",username,"student_name",studentName,"student_id",student.getOrDefault("id",""),"sport_id",sportId,"sport_name",sport.get("name"),"registered_at",LocalDateTime.now().toString(),"status","REGISTERED");
   add("sports_registrations",registration);save();send(e,201,obj(m("ok","true","id",registration.get("id"))));
  }
 }
 static void gateApi(HttpExchange e,String path)throws Exception{GateModule.handle(e,path);}
 static void dash(HttpExchange e)throws Exception{String role=param(e,"role");Map<String,String>x=m("role",role,"students",n("students"),"faculty",n("faculty"),"courses",n("courses"),"resources",n("resources"),"books",n("books"),"notes",n("notes"),"assignments",n("assignments"),"events",n("events"),"attendance",n("attendance"),"bookings",n("bookings"),"buses",n("buses"),"maintenance",n("maintenance"),"lostfound",n("lostfound"));send(e,200,obj(x));}
 static String n(String t){return String.valueOf(tables.getOrDefault(t,List.of()).size());}
 static void addApi(HttpExchange e)throws Exception{String b=read(e),t=val(b,"table");if(!Set.of("students","faculty","courses","resources","events","assignments","notes","lostfound","maintenance").contains(t)){send(e,400,obj(m("error","Table not allowed")));return;}Map<String,String>r=new LinkedHashMap<>();for(String k:List.of("name","email","course","year","semester","register_number","skills","department","cabin","availability","specialization","code","credits","type","location","capacity","equipment","status","title","date","description","due","faculty","file","item","reported_by","resource","usage_hours","last_maintenance","threshold_hours")){String v=val(b,k);if(!v.isEmpty())r.put(k,v);}r.put("data_origin","INSTITUTIONAL");r.put("id",UUID.randomUUID().toString());synchronized(LOCK){add(t,r);CampusDataSeeder.ensureAll();save();}send(e,200,obj(m("ok","true","id",r.get("id"))));}
 static void del(HttpExchange e)throws Exception{String t=param(e,"table"),id=param(e,"id");if(!Set.of("students","faculty","courses","resources","events","assignments","notes","lostfound","maintenance").contains(t)||id.isBlank()){send(e,400,obj(m("error","Invalid table or missing record id")));return;}synchronized(LOCK){tables.getOrDefault(t,new ArrayList<>()).removeIf(r->id.equals(r.get("id")));save();}send(e,200,obj(m("ok","true")));}
 static void attendance(HttpExchange e)throws Exception{
  String method=e.getRequestMethod();
  if(!Set.of("POST","PUT").contains(method)){send(e,405,obj(m("error","Use POST or PUT")));return;}
  if(!requireRoles(e,"FACULTY","ADMIN"))return;
  Map<String,String>user=session(e);
  String body=read(e),student=val(body,"student").trim(),course=val(body,"course").trim(),date=val(body,"date").trim(),status=val(body,"status").trim();
  if(student.isBlank()||course.isBlank()||student.length()>80||course.length()>80){send(e,400,obj(m("error","Student and course are required")));return;}
  try{LocalDate.parse(date);}catch(Exception invalid){send(e,400,obj(m("error","Attendance date must use YYYY-MM-DD")));return;}
  if(!Set.of("Present","Absent","Late").contains(status)){send(e,400,obj(m("error","Status must be Present, Absent or Late")));return;}
  if("FACULTY".equals(user.get("role"))){
   boolean ownsCourse=tables.getOrDefault("courses",List.of()).stream().anyMatch(c->course.equalsIgnoreCase(c.get("code"))&&user.get("name").equalsIgnoreCase(c.get("faculty")));
   if(!ownsCourse){send(e,403,obj(m("error","Faculty can mark attendance only for their assigned courses")));return;}
  }
  synchronized(LOCK){
   Map<String,String>existing=null;
   for(var row:tables.getOrDefault("attendance",List.of())){
    if(student.equalsIgnoreCase(row.get("student"))&&course.equalsIgnoreCase(row.get("course"))&&date.equals(row.get("date"))){existing=row;break;}
   }
   if("PUT".equals(method)){
    if(existing==null){send(e,404,obj(m("error","Attendance record not found")));return;}
    existing.put("status",status);existing.put("updated_by",user.get("name"));save();
    send(e,200,obj(m("ok","true","message","Attendance updated")));return;
   }
   if(existing!=null){send(e,409,obj(m("error","Duplicate attendance blocked: record already exists for "+student+" in "+course+" on "+date)));return;}
   add("attendance",m("student",student,"course",course.toUpperCase(Locale.ROOT),"date",date,"status",status,"marked_by",user.get("name")));save();
  }
  send(e,201,obj(m("ok","true","message","Attendance saved")));
 }
 static void profile(HttpExchange e)throws Exception{
  String method=e.getRequestMethod();
  if("POST".equalsIgnoreCase(method)||"PUT".equalsIgnoreCase(method)){
   Map<String,String>user=session(e);
   if(user==null){send(e,401,obj(m("error","Authentication required")));return;}
   String body=read(e);
   String linkedin=val(body,"linkedin").trim(),bio=val(body,"bio").trim(),github=val(body,"github").trim(),
    phone=val(body,"phone").trim(),skills=val(body,"skills").trim(),email=val(body,"email").trim(),
    address=val(body,"address").trim(),city=val(body,"city").trim(),pincode=val(body,"pincode").trim(),
    department=val(body,"department").trim(),semester=val(body,"semester").trim(),
    availability=val(body,"availability").trim(),cabin=val(body,"cabin").trim(),specialization=val(body,"specialization").trim(),
    photoData=val(body,"photo_data").trim(),fullName=val(body,"name").trim();
   if(!email.isBlank()&&!email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")){send(e,400,obj(m("error","Enter a valid email address")));return;}
   if(!phone.isBlank()&&!phone.matches("[+0-9 ()-]{7,20}")){send(e,400,obj(m("error","Enter a valid phone number (7-20 digits)")));return;}
   if(!pincode.isBlank()&&!pincode.matches("[A-Za-z0-9 -]{4,10}")){send(e,400,obj(m("error","Enter a valid PIN/postal code")));return;}
   if(photoData.length()>600000){send(e,400,obj(m("error","Profile photo must be smaller than 450 KB")));return;}
   synchronized(LOCK){
    Map<String,String>account=null;
    for(var u:tables.getOrDefault("users",List.of()))if(user.get("username").equals(u.get("username"))){account=u;break;}
    if(account!=null){
     if(!fullName.isBlank())account.put("name",fullName);
     if(!email.isBlank())account.put("email",email);
     if(!phone.isBlank())account.put("phone",phone);
     if(!address.isBlank())account.put("address",address);
     if(!city.isBlank())account.put("city",city);
     if(!pincode.isBlank())account.put("pincode",pincode);
     if(!photoData.isBlank())account.put("photo_data",photoData);
     user.put("name",account.get("name"));
    }
    for(String table:List.of("students","faculty","hostel_students"))for(var r:tables.getOrDefault(table,List.of()))if(user.get("username").equalsIgnoreCase(r.getOrDefault("username",""))||user.get("name").equalsIgnoreCase(r.get("name"))||user.get("username").equalsIgnoreCase(r.getOrDefault("email",""))){
     if(!fullName.isBlank())r.put("name",fullName);
     if(!email.isBlank())r.put("email",email);
     if(!linkedin.isBlank())r.put("linkedin",linkedin);
     if(!bio.isBlank())r.put("bio",bio);
     if(!github.isBlank())r.put("github",github);
     if(!phone.isBlank())r.put("phone",phone);
     if(!skills.isBlank())r.put("skills",skills);
     if(!address.isBlank())r.put("address",address);
     if(!city.isBlank())r.put("city",city);
     if(!pincode.isBlank())r.put("pincode",pincode);
     if(!department.isBlank())r.put("department",department);
     if(!semester.isBlank())r.put("semester",semester);
     if(!availability.isBlank()&&"faculty".equals(table))r.put("availability",availability);
     if(!cabin.isBlank()&&"faculty".equals(table))r.put("cabin",cabin);
     if(!specialization.isBlank()&&"faculty".equals(table))r.put("specialization",specialization);
     if(!photoData.isBlank())r.put("photo_data",photoData);
    }
    save();
    send(e,200,obj(m("ok","true","message","Profile and address saved successfully")));
    return;
   }
  }
  String name=param(e,"name");
  Map<String,String>u=session(e);
  if(name.isBlank()&&u!=null)name=u.get("name");
  Map<String,String>res=new LinkedHashMap<>();
  for(var acct:tables.getOrDefault("users",List.of()))if((u!=null&&u.get("username").equals(acct.get("username"))&&name.equalsIgnoreCase(u.get("name")))||name.equalsIgnoreCase(acct.get("name"))||name.equalsIgnoreCase(acct.get("username"))){
   for(String k:List.of("username","name","role","email","phone","address","city","pincode","photo_data","hostel_assigned"))if(acct.containsKey(k))res.put(k,acct.get(k));
   break;
  }
  for(String table:List.of("students","faculty","hostel_students"))for(var r:tables.getOrDefault(table,List.of()))if(name.equalsIgnoreCase(r.get("name"))||(r.get("email")!=null&&name.equalsIgnoreCase(r.get("email")))||(r.get("username")!=null&&name.equalsIgnoreCase(r.get("username")))){
   res.putAll(r);
   break;
  }
  if(!res.isEmpty()){
   if(u!=null){res.putIfAbsent("username",u.get("username"));res.putIfAbsent("role",u.get("role"));}
   if(!res.containsKey("linkedin")||res.get("linkedin").isBlank())
    res.put("linkedin","https://www.linkedin.com/in/"+res.getOrDefault("name","user").toLowerCase().replaceAll("[^a-z0-9]","-"));
   send(e,200,obj(res));return;
  }
  send(e,404,obj(m("error","Profile not found")));
 }
 static void directory(HttpExchange e)throws Exception{
  List<Map<String,String>>out=new ArrayList<>();
  for(var s:tables.getOrDefault("students",List.of())){
   Map<String,String>row=new LinkedHashMap<>(s);
   row.remove("address");row.remove("city");row.remove("pincode");row.remove("phone");row.remove("photo_data");
   row.put("role","Student");
   row.put("department",s.getOrDefault("department",s.getOrDefault("course","Computer Science")));
   if(!row.containsKey("linkedin")||row.get("linkedin").isBlank())
    row.put("linkedin","https://www.linkedin.com/in/"+row.get("name").toLowerCase().replaceAll("[^a-z0-9]","-"));
   out.add(row);
  }
  for(var f:tables.getOrDefault("faculty",List.of())){
   Map<String,String>row=new LinkedHashMap<>(f);
   row.remove("address");row.remove("city");row.remove("pincode");row.remove("phone");row.remove("photo_data");
   row.put("role","Faculty");
   row.put("course",f.getOrDefault("department","Engineering"));
   if(!row.containsKey("linkedin")||row.get("linkedin").isBlank())
    row.put("linkedin","https://www.linkedin.com/in/"+row.get("name").toLowerCase().replaceAll("[^a-z0-9]","-"));
   out.add(row);
  }
  send(e,200,array(out));
 }
 static void feeDirectPay(HttpExchange e,String body,Map<String,String>user)throws Exception{
  if(testGatewayConfigured()){
   send(e,403,obj(m("error","Direct test bypass is disabled when Razorpay gateway is active. Complete verified Razorpay checkout instead.")));return;
  }
  String type=val(body,"type").toUpperCase(Locale.ROOT);
  if(!Set.of("COLLEGE","HOSTEL").contains(type))type="HOSTEL_STUDENT".equals(user.get("role"))?"HOSTEL":"COLLEGE";
  if(("COLLEGE".equals(type)&&!Set.of("STUDENT","ADMIN").contains(user.get("role")))||("HOSTEL".equals(type)&&!Set.of("HOSTEL_STUDENT","HOSTEL_ADMIN","ADMIN").contains(user.get("role")))){
   send(e,403,obj(m("error","This account cannot pay the selected fee category")));return;
  }
  String amountText=val(body,"amount"),method=val(body,"method");
  if(method.isBlank())method="UPI";
  String category=val(body,"category");
  if(category.isBlank())category="HOSTEL".equals(type)?"Hostel Residence Fee":"College Academic Fee";
  java.math.BigDecimal requested;
  try{requested=new java.math.BigDecimal(amountText);if(requested.signum()<=0||requested.scale()>2)throw new IllegalArgumentException();requested=requested.setScale(2);}
  catch(Exception invalid){send(e,400,obj(m("error","Enter a valid payment amount with up to two decimals")));return;}
  synchronized(LOCK){
   String summary=feeSummaryJson(type,user);
   java.math.BigDecimal due=new java.math.BigDecimal(val(summary,"pending").isBlank()?"0":val(summary,"pending"));
   if(due.signum()<=0||requested.compareTo(due)>0){
    send(e,409,obj(m("error","Payment amount exceeds the outstanding fee balance (INR "+due.toPlainString()+") or no fee is due")));return;
   }
   if(!Boolean.parseBoolean(val(summary,"partial_allowed"))&&requested.compareTo(due)!=0){
    send(e,400,obj(m("error","This fee does not allow partial payment; pay the full balance of INR "+due.toPlainString())));return;
   }
   String txnId="TXN"+System.currentTimeMillis();
   String receiptId="REC-"+(10000+(int)(Math.random()*89999));
   String paymentId="PAY-"+UUID.randomUUID().toString().substring(0,8).toUpperCase();
   String now=LocalDateTime.now().toString();
   Map<String,String>transaction=m("id",txnId,"username",user.get("username"),"student_name",user.get("name"),"fee_type",type,"fee_category",category,"amount_rupees",requested.toPlainString(),"amount_paise",requested.movePointRight(2).toBigInteger().toString(),"currency","INR","status","PAID","payment_method",method,"payment_id",paymentId,"receipt_id",receiptId,"verified_by","TEST_GATEWAY_CONFIRMATION","paid_at",now,"created_at",now);
   add("fee_transactions",transaction);
   save();
   String updatedSummary=feeSummaryJson(type,user);
   send(e,200,obj(m("ok","true","status","PAID","transaction_id",txnId,"receipt_id",receiptId,"payment_id",paymentId,"amount",requested.toPlainString(),"pending_after",val(updatedSummary,"pending"),"fee_status",val(updatedSummary,"status"),"currency","INR","payment_method",method,"fee_type",type,"paid_at",now,"created_at",now,"message","Fee payment of ₹"+requested.toPlainString()+" verified and recorded.")));
  }
 }
 static void helpdesk(HttpExchange e)throws Exception{
  Map<String,String>user=session(e);String method=e.getRequestMethod();
  if("POST".equals(method)){
   String body=read(e),subject=val(body,"subject").trim(),description=val(body,"description").trim(),category=val(body,"category").trim().toUpperCase(Locale.ROOT);
   String location=val(body,"location").trim(),priority=val(body,"priority").trim().toUpperCase(Locale.ROOT);
   if(priority.isBlank()||!Set.of("LOW","NORMAL","HIGH","URGENT").contains(priority))priority="NORMAL";
   Map<String,String>routing=new LinkedHashMap<>();
   routing.put("PLACEMENT_ROADMAP","Placement roadmap");
   routing.put("CAMPUS_SERVICES","Campus services");
   routing.put("ADMINISTRATION_MESSAGE","Administration");
   routing.put("IT_SUPPORT","IT support");
   routing.put("LIBRARY_SUPPORT","Library support");
   routing.put("MAINTENANCE_COMPLAINT","Campus Maintenance");
   routing.put("CAMPUS_COMPLAINT","Campus Complaint Desk");
   routing.put("HOSTEL_ISSUE","Hostel Desk");
   routing.put("ACADEMIC_QUERY","Faculty Academic Query");
   if(!routing.containsKey(category)){send(e,400,obj(m("error","Choose a valid helpdesk or complaint category")));return;}
   if(subject.isBlank()||subject.length()>120||description.isBlank()||description.length()>2000){send(e,400,obj(m("error","Enter a subject (120 characters max) and request description (2000 characters max)")));return;}
   synchronized(LOCK){
    Map<String,String>ticket=m("category",category,"category_label",routing.get(category),"assigned_to",routing.get(category),"subject",subject,"description",description,"location",location,"priority",priority,"reported_by",user.get("name"),"reported_by_username",user.get("username"),"status","OPEN","admin_reply","","created_at",LocalDateTime.now().toString());
    add("helpdesk",ticket);save();send(e,201,obj(m("ok","true","id",ticket.get("id"))));
   }return;
  }
  if("PUT".equals(method)){
   if(!requireRoles(e,"ADMIN","FACULTY"))return;
   String body=read(e),id=val(body,"id").trim(),reply=val(body,"admin_reply").trim(),status=val(body,"status").trim().toUpperCase(Locale.ROOT);
   if(id.isBlank()||reply.length()>2000||!Set.of("OPEN","IN_PROGRESS","RESOLVED").contains(status)){send(e,400,obj(m("error","Provide a ticket ID, reply up to 2000 characters, and a valid status")));return;}
   synchronized(LOCK){
    for(var ticket:tables.getOrDefault("helpdesk",List.of()))if(id.equals(ticket.get("id"))){
     if("FACULTY".equals(user.get("role"))&&!"ACADEMIC_QUERY".equals(ticket.get("category"))){send(e,403,obj(m("error","Faculty can reply only to Academic Queries")));return;}
     ticket.put("admin_reply",reply);ticket.put("status",status);ticket.put("responded_by",user.get("name"));ticket.put("responded_at",LocalDateTime.now().toString());save();send(e,200,obj(m("ok","true")));return;
    }
   }
   send(e,404,obj(m("error","Helpdesk request not found")));return;
  }
  if(!"GET".equals(method)){send(e,405,obj(m("error","Use GET, POST or PUT")));return;}
  List<Map<String,String>>rows=new ArrayList<>();for(var row:tables.getOrDefault("helpdesk",List.of()))if("ADMIN".equals(user.get("role"))||("FACULTY".equals(user.get("role"))&&"ACADEMIC_QUERY".equals(row.get("category")))||user.get("username").equals(row.get("reported_by_username"))||(!row.containsKey("reported_by_username")&&user.get("name").equals(row.get("reported_by"))))rows.add(row);
  rows.sort((a,b)->b.getOrDefault("created_at","").compareTo(a.getOrDefault("created_at","")));
  send(e,200,array(rows));
 }
 static void notifications(HttpExchange e)throws Exception{String student=session(e).get("name");List<Map<String,String>>rows=new ArrayList<>();Map<String,int[]>by=new LinkedHashMap<>();for(Map<String,String>r:tables.getOrDefault("attendance",List.of())){if(!student.equals(r.get("student")))continue;int[]z=by.computeIfAbsent(r.get("course"),k->new int[2]);z[1]++;if("Present".equalsIgnoreCase(r.get("status")))z[0]++;}for(var en:by.entrySet()){int p=en.getValue()[0],t=en.getValue()[1];if(p*4<t*3){double percentage=p*100.0/t;int need=(int)Math.ceil(3.0*t-4.0*p);rows.add(m("type","ATTENDANCE","course",en.getKey(),"percentage",String.format(Locale.ROOT,"%.1f",percentage),"classes_needed",String.valueOf(Math.max(0,need))));}}for(var event:tables.getOrDefault("technical_events",List.of()))addEventNotification(rows,event,"TECHNICAL_EVENT");for(var event:tables.getOrDefault("sports_events",List.of()))addEventNotification(rows,event,"SPORTS_EVENT");send(e,200,array(rows));}
 static void addEventNotification(List<Map<String,String>>rows,Map<String,String>event,String type){try{if(LocalDate.parse(event.getOrDefault("date","")).isBefore(LocalDate.now()))return;}catch(Exception invalid){return;}String title=event.getOrDefault("title",event.getOrDefault("sport","Sports event"));rows.add(m("type",type,"title",title,"date",event.getOrDefault("date",""),"location",event.getOrDefault("location",""),"faculty_coordinator",event.getOrDefault("faculty_coordinator",""),"student_coordinator",event.getOrDefault("student_coordinator",""),"message",title+" is coming up."));}
 static void upload(HttpExchange e)throws Exception{String b=read(e);synchronized(LOCK){add("notes",m("title",val(b,"title"),"course",val(b,"course"),"faculty",session(e).get("name"),"file",val(b,"file"),"date",LocalDate.now().toString()));save();}send(e,200,obj(m("ok","true")));}
 static void assignments(HttpExchange e)throws Exception{
  Map<String,String>user=session(e);
  if("POST".equalsIgnoreCase(e.getRequestMethod())){
   if(!requireRoles(e,"FACULTY","ADMIN"))return;
   String body=read(e),title=val(body,"title").trim(),course=val(body,"course").trim(),due=val(body,"due").trim(),instructions=val(body,"instructions").trim();
   if(title.isBlank()||title.length()>150||course.isBlank()||course.length()>80||instructions.length()>3000){send(e,400,obj(m("error","Provide a title, course and instructions within valid length limits")));return;}
   try{if(!due.isBlank())LocalDate.parse(due);}catch(Exception invalid){send(e,400,obj(m("error","Assignment due date must use YYYY-MM-DD")));return;}
   synchronized(LOCK){Map<String,String>assignment=m("title",title,"course",course,"due",due,"status","Open","instructions",instructions,"faculty",user.get("name"),"created_at",LocalDateTime.now().toString());add("assignments",assignment);save();send(e,201,obj(m("ok","true","id",assignment.get("id"))));}
   return;
  }
  if(!"GET".equalsIgnoreCase(e.getRequestMethod())){send(e,405,obj(m("error","Use GET or POST")));return;}
  send(e,200,array(new ArrayList<>(tables.getOrDefault("assignments",List.of()))));
 }
 static void borrow(HttpExchange e)throws Exception{
  if(!"POST".equals(e.getRequestMethod())){send(e,405,obj(m("error","Use POST")));return;}
  if(!requireRoles(e,"STUDENT"))return;
  String id=val(read(e),"id").trim();if(id.isBlank()){send(e,400,obj(m("error","Book ID is required")));return;}
  Map<String,String>principal=session(e);LocalDate checkout=LocalDate.now(),due=checkout.plusDays(14);
  synchronized(LOCK){
   for(var book:tables.getOrDefault("books",List.of()))if(id.equals(book.get("id"))){
    int available;try{available=Integer.parseInt(book.getOrDefault("available","0"));}catch(NumberFormatException invalid){send(e,500,obj(m("error","Book availability is not configured correctly")));return;}
    if(available<1){send(e,409,obj(m("error","No copies available")));return;}
    book.put("available",String.valueOf(available-1));
    add("loans",m("book",book.get("title"),"book_id",id,"user",principal.get("name"),"username",principal.get("username"),"date",checkout.toString(),"due_date",due.toString(),"status","Borrowed"));
    save();send(e,201,obj(m("ok","true","due_date",due.toString())));return;
   }
  }
  send(e,404,obj(m("error","Book not found")));
 }
 static void loans(HttpExchange e)throws Exception{
  if(!"GET".equals(e.getRequestMethod())){send(e,405,obj(m("error","Use GET")));return;}
  if(!requireRoles(e,"STUDENT","LIBRARY","ADMIN"))return;
  Map<String,String>principal=session(e);List<Map<String,String>>rows=new ArrayList<>();
  for(var loan:tables.getOrDefault("loans",List.of())){
   if("STUDENT".equals(principal.get("role"))&&!principal.get("username").equals(loan.get("username"))&&!principal.get("name").equals(loan.get("user")))continue;
   Map<String,String>visible=new LinkedHashMap<>(loan);String due=visible.get("due_date");
   if(due==null||due.isBlank())try{due=LocalDate.parse(visible.getOrDefault("date","")).plusDays(14).toString();}catch(Exception ignored){due="";}
   visible.put("due_date",due);
   if("Borrowed".equalsIgnoreCase(visible.getOrDefault("status",""))&&!due.isBlank())try{visible.put("display_status",LocalDate.parse(due).isBefore(LocalDate.now())?"Overdue":"Borrowed");}catch(Exception invalid){visible.put("display_status",visible.getOrDefault("status",""));}
   else visible.put("display_status",visible.getOrDefault("status",""));
   rows.add(visible);
  }
  send(e,200,array(rows));
 }
 static void booking(HttpExchange e)throws Exception{
  String method=e.getRequestMethod();
  if("GET".equalsIgnoreCase(method)){synchronized(LOCK){send(e,200,array(new ArrayList<>(tables.getOrDefault("bookings",List.of()))));}return;}
  if("DELETE".equalsIgnoreCase(method)){
   Map<String,String>principal=session(e);String id=param(e,"id");if(id.isBlank())id=val(read(e),"id");
   if(id.isBlank()){send(e,400,obj(m("error","Booking id is required")));return;}
   synchronized(LOCK){
    Map<String,String>existing=getById("bookings",id);
    if(existing==null){send(e,404,obj(m("error","Booking not found")));return;}
    if(!"ADMIN".equals(principal.get("role"))&&!principal.get("name").equalsIgnoreCase(existing.get("user"))){send(e,403,obj(m("error","You can only cancel your own bookings")));return;}
    final String targetBookingId=id;
    tables.getOrDefault("bookings",new ArrayList<>()).removeIf(bk->targetBookingId.equals(bk.get("id")));
    BOOKING_SERVICE.clear();loadBookingObjects();save();
    send(e,200,obj(m("ok","true","message","Booking cancelled")));return;
   }
  }
  if(!"POST".equalsIgnoreCase(method)){send(e,405,obj(m("error","Use GET, POST or DELETE")));return;}
  String b=read(e),resource=val(b,"resource"),user=val(b,"user"),date=val(b,"date"),start=val(b,"start"),end=val(b,"end"),purpose=val(b,"purpose");Map<String,String>principal=session(e);if(!"ADMIN".equals(principal.get("role")))user=principal.get("name");if(resource.isBlank()||user.isBlank()||date.isBlank()||start.isBlank()||end.isBlank()||purpose.isBlank()){send(e,400,obj(m("error","Resource, user, date, start, end and purpose are required")));return;}try{LocalDate.parse(date);LocalTime st=LocalTime.parse(start),en=LocalTime.parse(end);if(!st.isBefore(en))throw new IllegalArgumentException("End time must be after start time");}catch(Exception invalid){send(e,400,obj(m("error","Invalid date or time. Use YYYY-MM-DD and HH:mm; end must be after start.")));return;}boolean known=tables.getOrDefault("resources",List.of()).stream().anyMatch(r->resource.equals(r.get("name")));if(!known){send(e,404,obj(m("error","Unknown campus resource")));return;}Booking request=new Booking(resource,date,start,end,user,purpose); synchronized(LOCK){ try{BOOKING_SERVICE.addBooking(request);}catch(BookingConflictException ex){send(e,409,obj(m("error","Booking conflict","reason",ex.getMessage(),"suggestion",suggest(resource,date,end))));return;} String id=rid(resource); add("bookings",m("resource",resource,"resource_id",id,"user",user,"date",date,"start",start,"end",end,"purpose",purpose));save();send(e,200,obj(m("ok","true","message","Booking confirmed","explanation","Booking object passed conflict validation; synchronized service accepted this request.")));}
 }
 static boolean overlap(String a,String b,String c,String d){return a.compareTo(d)<0&&c.compareTo(b)<0;}
 static String suggest(String resource,String date,String end){for(var r:tables.getOrDefault("resources",List.of())){if(resource.equals(r.get("name")))continue;boolean busy=false;for(var b:tables.getOrDefault("bookings",List.of()))if(r.get("name").equals(b.get("resource"))&&date.equals(b.get("date")))busy=true;if(!busy)return r.get("name");}return "Try another time or resource.";}
 static void digitalTwin(HttpExchange e)throws Exception{List<Map<String,String>>out=new ArrayList<>();for(var r:tables.getOrDefault("resources",List.of())){String status=r.getOrDefault("status","AVAILABLE");String next="No booking";for(var b:tables.getOrDefault("bookings",List.of()))if(r.get("name").equals(b.get("resource"))&&LocalDate.now().toString().equals(b.get("date"))){status="OCCUPIED";next=b.get("start")+"–"+b.get("end");}for(var m:tables.getOrDefault("maintenance",List.of()))if(r.get("name").equals(m.get("resource"))&&"MAINTENANCE DUE".equals(m.get("status")))status="MAINTENANCE";out.add(m("id",r.get("id"),"name",r.get("name"),"location",r.get("location"),"type",r.get("type"),"capacity",r.get("capacity"),"equipment",r.getOrDefault("equipment",""),"status",status,"next_booking",next));}send(e,200,array(out));}
 static void whatIf(HttpExchange e)throws Exception{String resource=param(e,"resource"),date=param(e,"date");List<Map<String,String>>affected=new ArrayList<>();for(var b:tables.getOrDefault("bookings",List.of()))if(resource.equals(b.get("resource"))&&date.equals(b.get("date")))affected.add(b);List<Map<String,String>>alts=new ArrayList<>();for(var r:tables.getOrDefault("resources",List.of()))if(!resource.equals(r.get("name"))&&Integer.parseInt(r.getOrDefault("capacity","0"))>=20)alts.add(m("resource",r.get("name"),"capacity",r.get("capacity"),"equipment",r.getOrDefault("equipment","")));send(e,200,obj2("affected",array(affected),"alternatives",array(alts),"affected_count",String.valueOf(affected.size()),"message",affected.isEmpty()?"No bookings are affected.":affected.size()+" booking(s) would need alternative space."));}
 static void pulse(HttpExchange e)throws Exception{int total=0;Map<String,Integer>counts=new LinkedHashMap<>();for(var b:tables.getOrDefault("bookings",List.of())){total++;counts.put(b.get("resource"),counts.getOrDefault(b.get("resource"),0)+1);}String peak="None";int max=0;for(var x:counts.entrySet())if(x.getValue()>max){max=x.getValue();peak=x.getKey();}int capacity=0;for(var r:tables.getOrDefault("resources",List.of()))capacity+=Integer.parseInt(r.getOrDefault("capacity","0"));int util=capacity==0?0:Math.min(100,total*100/Math.max(1,tables.getOrDefault("resources",List.of()).size()*4));send(e,200,obj(m("total_bookings",String.valueOf(total),"resources",String.valueOf(tables.getOrDefault("resources",List.of()).size()),"peak_resource",peak,"peak_bookings",String.valueOf(max),"utilization",String.valueOf(util),"students",n("students"))));}
 static void skills(HttpExchange e)throws Exception{String student=param(e,"student");String skills="";for(var s:tables.getOrDefault("students",List.of()))if(student.equals(s.get("name")))skills=s.getOrDefault("skills","");List<Map<String,String>>out=new ArrayList<>();for(var c:tables.getOrDefault("courses",List.of())){int score=0;String text=(c.get("name")+" "+c.get("code")).toLowerCase();for(String sk:skills.toLowerCase().split(","))if(!sk.isBlank()&&text.contains(sk.trim()))score+=2;out.add(m("course",c.get("name"),"code",c.get("code"),"match",String.valueOf(Math.min(100,40+score*15)),"reason",score>0?"Matches one or more profile skills":"Broad skill-development opportunity"));}out.sort((a,b)->Integer.compare(Integer.parseInt(b.get("match")),Integer.parseInt(a.get("match"))));send(e,200,array(out));}
 static void lostFound(HttpExchange e)throws Exception{String b=read(e);if("POST".equalsIgnoreCase(e.getRequestMethod())){synchronized(LOCK){add("lostfound",m("item",val(b,"item"),"type",val(b,"type"),"location",val(b,"location"),"date",val(b,"date"),"status",val(b,"type"),"reported_by",val(b,"reported_by"),"description",val(b,"description")));save();}send(e,200,obj(m("ok","true")));return;}String query=param(e,"q").toLowerCase(Locale.ROOT),type=param(e,"type").toUpperCase(Locale.ROOT);List<Map<String,String>>items=new ArrayList<>();for(var item:tables.getOrDefault("lostfound",List.of())){String searchable=(item.getOrDefault("item","")+" "+item.getOrDefault("location","")+" "+item.getOrDefault("description","")).toLowerCase(Locale.ROOT);if((query.isBlank()||searchable.contains(query))&&(type.isBlank()||"ALL".equals(type)||type.equalsIgnoreCase(item.getOrDefault("type",""))))items.add(item);}send(e,200,array(items));}
 static void maintenance(HttpExchange e)throws Exception{if("POST".equalsIgnoreCase(e.getRequestMethod())){String b=read(e);synchronized(LOCK){add("maintenance",m("equipment",val(b,"equipment"),"resource",val(b,"resource"),"usage_hours",val(b,"usage_hours"),"last_maintenance",val(b,"last_maintenance"),"threshold_hours",val(b,"threshold_hours"),"status",val(b,"status")));save();}send(e,200,obj(m("ok","true")));return;}send(e,200,array(tables.getOrDefault("maintenance",List.of())));}
 static void emergency(HttpExchange e)throws Exception{
  List<Map<String,String>>contacts=new ArrayList<>(tables.getOrDefault("emergency_contacts",List.of()));
  List<Map<String,String>>locations=CAMPUS_GRAPH.emergencyShortcuts();
  String json=obj2("status","ACTIVE DIRECTORY","available_exits","Main Gate, East Campus Exit","medical_room","Block B Ground · Health Desk","security","Main Gate Security Control","assembly_point","Central Lawn · Emergency Assembly Point","contacts",array(contacts),"locations",array(locations),"message","Campus emergency contacts and evacuation assembly points.");
  send(e,200,json);
 }
 static void transport(HttpExchange e)throws Exception{
  String method=e.getRequestMethod();
  if("GET".equals(method)){
   String city=param(e,"city").trim().toLowerCase(Locale.ROOT);List<Map<String,String>>buses=new ArrayList<>();
   for(var bus:tables.getOrDefault("buses",List.of())){String covered=(bus.getOrDefault("city","")+" "+bus.getOrDefault("covered_cities","")+" "+bus.getOrDefault("city_aliases","")).toLowerCase(Locale.ROOT);if(city.isBlank()||covered.contains(city))buses.add(bus);}
   send(e,200,array(buses));return;
  }
  if(!requireRoles(e,"ADMIN"))return;
  String body=read(e);
  synchronized(LOCK){
   if("POST".equals(method)){
    String busNumber=val(body,"bus").trim(),city=val(body,"city").trim(),route=val(body,"route").trim();
    if(busNumber.isBlank()||city.isBlank()||route.isBlank()){send(e,400,obj(m("error","Bus number, city and route are required")));return;}
    for(var existing:tables.getOrDefault("buses",List.of()))if(busNumber.equalsIgnoreCase(existing.get("bus"))){send(e,409,obj(m("error","A bus with this number already exists")));return;}
    Map<String,String>bus=m("bus",busNumber,"city",city,"covered_cities",city,"city_aliases",val(body,"city_aliases"),"route",route,"stops",val(body,"stops").isBlank()?route:val(body,"stops"),"status",val(body,"status").isBlank()?"SCHEDULED":val(body,"status").toUpperCase(Locale.ROOT),"eta",val(body,"eta").isBlank()?"Schedule varies":val(body,"eta"));
    add("buses",bus);save();send(e,201,obj(m("ok","true","id",bus.get("id"))));return;
   }
   if("PUT".equals(method)){
    String id=val(body,"id").trim();Map<String,String>bus=getById("buses",id);
    if(bus==null){send(e,404,obj(m("error","Bus not found")));return;}
    for(String key:List.of("bus","city","covered_cities","city_aliases","route","stops","status","eta")){String value=val(body,key);if(!value.isBlank())bus.put(key,key.equals("status")?value.toUpperCase(Locale.ROOT):value);}
    if(val(body,"city").isBlank()==false)bus.put("covered_cities",val(body,"city"));
    save();send(e,200,obj(m("ok","true")));return;
   }
   if("DELETE".equals(method)){
    String id=val(body,"id").trim();boolean removed=tables.getOrDefault("buses",List.of()).removeIf(bus->id.equals(bus.get("id")));
    if(!removed){send(e,404,obj(m("error","Bus not found")));return;}save();send(e,200,obj(m("ok","true")));return;
   }
  }
  send(e,405,obj(m("error","Use GET, POST, PUT or DELETE")));
 }
 static void navDestinations(HttpExchange e)throws Exception{send(e,200,array(CAMPUS_GRAPH.destinations(param(e,"q"))));}
 static void navRoute(HttpExchange e)throws Exception{try{Map<String,Object> r=CAMPUS_GRAPH.route(param(e,"from"),param(e,"to"),"true".equalsIgnoreCase(param(e,"accessible")));StringBuilder b=new StringBuilder("{\"distance_metres\":").append(r.get("distance_metres")).append(",\"estimated_walk_minutes\":").append(r.get("estimated_walk_minutes")).append(",\"accessible\":").append(r.get("accessible")).append(",\"steps\":").append(array((List<Map<String,String>>)r.get("steps"))).append("}");send(e,200,b.toString());}catch(IllegalArgumentException x){send(e,400,obj(m("error",x.getMessage())));}}
 static void navLocate(HttpExchange e)throws Exception{String method=param(e,"method");Map<String,String> n=null;if("QR".equalsIgnoreCase(method))n=CAMPUS_GRAPH.byQr(param(e,"code"));else if("MANUAL".equalsIgnoreCase(method))n=CAMPUS_GRAPH.byManual(param(e,"building"),param(e,"floor"),param(e,"room"));else if("GPS".equalsIgnoreCase(method)){send(e,501,obj(m("error","GPS campus coordinates are not configured. Use QR or manual selection until surveyed campus coordinates are added.")));return;}if(n==null){send(e,404,obj(m("error","Location not recognized")));return;}send(e,200,obj(n));}
 static void navNearby(HttpExchange e)throws Exception{send(e,200,array(CAMPUS_GRAPH.nearby(param(e,"id"))));}
 static void copilot(HttpExchange e)throws Exception{Map<String,String>user=session(e);if(user==null){send(e,401,obj(m("error","Sign in required")));return;}String q=param(e,"q");String answer=CopilotService.answer(user,q);send(e,200,obj(m("answer",answer,"role",user.get("role"),"user",user.get("name"))));}
 static void hostelApi(HttpExchange e,String path)throws Exception{
  Map<String,String> user=session(e);if(user==null){requireRoles(e,"HOSTEL_STUDENT","HOSTEL_WARDEN","HOSTEL_ADMIN");return;}
  String role=user.get("role"),body=read(e),method=e.getRequestMethod();
  switch(path){
   case "/api/hostel/profile"->{if(!requireRoles(e,"HOSTEL_STUDENT","HOSTEL_WARDEN","HOSTEL_ADMIN"))return;hostelProfile(e,user);}
   case "/api/hostel/buildings"->{if(!requireRoles(e,"HOSTEL_STUDENT","HOSTEL_WARDEN","HOSTEL_ADMIN"))return;if("POST".equalsIgnoreCase(method)){if(!requireRoles(e,"HOSTEL_WARDEN","HOSTEL_ADMIN"))return;hostelAddBuilding(e,body);}else send(e,200,array(new ArrayList<>(tables.getOrDefault("hostel_buildings",List.of()))));}
   case "/api/hostel/floors"->{if(!requireRoles(e,"HOSTEL_WARDEN","HOSTEL_ADMIN"))return;if("POST".equalsIgnoreCase(method))hostelAddFloor(e,body);else send(e,200,array(hostelFloors(param(e,"building_id"))));}
   case "/api/hostel/rooms"->{if(!requireRoles(e,"HOSTEL_STUDENT","HOSTEL_WARDEN","HOSTEL_ADMIN"))return;if("POST".equalsIgnoreCase(method)){if(!requireRoles(e,"HOSTEL_WARDEN","HOSTEL_ADMIN"))return;hostelAddRoom(e,body);}else{String gender=param(e,"gender");if("HOSTEL_STUDENT".equals(role)){Map<String,String>profile=hostelProfile(user.get("username"),user.get("name"));gender="UNSPECIFIED".equals(profile.get("gender"))?"__UNSPECIFIED__":profile.get("gender");}send(e,200,hostelRoomsJson(gender));}}
   case "/api/hostel/students"->{if(!requireRoles(e,"HOSTEL_WARDEN","HOSTEL_ADMIN"))return;if("POST".equalsIgnoreCase(method)){if("CREATE".equalsIgnoreCase(val(body,"action"))){if(!requireRoles(e,"HOSTEL_ADMIN"))return;hostelCreateStudent(e,body);}else hostelUpdateStudent(e,body);}else send(e,200,array(hostelStudents()));}
   case "/api/hostel/allocations"->{if(!requireRoles(e,"HOSTEL_STUDENT","HOSTEL_WARDEN","HOSTEL_ADMIN"))return;send(e,200,array(hostelAllocations(user)));}
   case "/api/hostel/history"->{if(!requireRoles(e,"HOSTEL_STUDENT","HOSTEL_WARDEN","HOSTEL_ADMIN"))return;send(e,200,array(hostelHistory(user)));}
   case "/api/hostel/allocate"->{if(!requireRoles(e,"HOSTEL_WARDEN","HOSTEL_ADMIN"))return;hostelAllocate(e,body,user);}
   case "/api/hostel/check-in"->{if(!requireRoles(e,"HOSTEL_WARDEN","HOSTEL_ADMIN"))return;hostelCheckInOut(e,body,true,user);}
   case "/api/hostel/check-out"->{if(!requireRoles(e,"HOSTEL_WARDEN","HOSTEL_ADMIN"))return;hostelCheckInOut(e,body,false,user);}
   case "/api/hostel/transfers"->{if(!requireRoles(e,"HOSTEL_STUDENT","HOSTEL_WARDEN","HOSTEL_ADMIN"))return;if("POST".equalsIgnoreCase(method)){if(!requireRoles(e,"HOSTEL_STUDENT"))return;hostelTransferRequest(e,body,user);}else send(e,200,array(hostelRequests("hostel_transfers",user)));}
   case "/api/hostel/transfers/review"->{if(!requireRoles(e,"HOSTEL_WARDEN","HOSTEL_ADMIN"))return;hostelReviewTransfer(e,body,user);}
   case "/api/hostel/leave"->{if(!requireRoles(e,"HOSTEL_STUDENT","HOSTEL_WARDEN","HOSTEL_ADMIN"))return;if("POST".equalsIgnoreCase(method)){if(!requireRoles(e,"HOSTEL_STUDENT"))return;hostelApplyLeave(e,body,user);}else send(e,200,array(hostelRequests("hostel_leave",user)));}
   case "/api/hostel/leave/review"->{if(!requireRoles(e,"HOSTEL_WARDEN","HOSTEL_ADMIN"))return;hostelReviewLeave(e,body,user);}
   case "/api/hostel/complaints"->{if(!requireRoles(e,"HOSTEL_STUDENT","HOSTEL_WARDEN","HOSTEL_ADMIN"))return;if("POST".equalsIgnoreCase(method)){if(!requireRoles(e,"HOSTEL_STUDENT"))return;hostelCreateRequest(e,body,user,"hostel_complaints","OPEN");}else send(e,200,array(hostelRequests("hostel_complaints",user)));}
   case "/api/hostel/complaints/update"->{if(!requireRoles(e,"HOSTEL_WARDEN","HOSTEL_ADMIN"))return;hostelUpdateRequest(e,body,"hostel_complaints",user);}
   case "/api/hostel/maintenance"->{if(!requireRoles(e,"HOSTEL_STUDENT","HOSTEL_WARDEN","HOSTEL_ADMIN"))return;if("POST".equalsIgnoreCase(method)){if(!requireRoles(e,"HOSTEL_STUDENT"))return;hostelCreateRequest(e,body,user,"hostel_maintenance","OPEN");}else send(e,200,array(hostelRequests("hostel_maintenance",user)));}
   case "/api/hostel/maintenance/update"->{if(!requireRoles(e,"HOSTEL_WARDEN","HOSTEL_ADMIN"))return;hostelUpdateRequest(e,body,"hostel_maintenance",user);}
   case "/api/hostel/announcements"->{if(!requireRoles(e,"HOSTEL_STUDENT","HOSTEL_WARDEN","HOSTEL_ADMIN"))return;if("POST".equalsIgnoreCase(method)){if(!requireRoles(e,"HOSTEL_WARDEN","HOSTEL_ADMIN"))return;hostelPublish(e,body,user,"hostel_announcements");}else if("DELETE".equalsIgnoreCase(method)){if(!requireRoles(e,"HOSTEL_WARDEN","HOSTEL_ADMIN"))return;hostelDeleteAnnouncement(e,body,"hostel_announcements");}else send(e,200,array(new ArrayList<>(tables.getOrDefault("hostel_announcements",List.of()))));}
   case "/api/hostel/mess/announcements"->{if(!requireRoles(e,"HOSTEL_STUDENT","HOSTEL_WARDEN","HOSTEL_ADMIN"))return;if("POST".equalsIgnoreCase(method)){if(!requireRoles(e,"HOSTEL_WARDEN","HOSTEL_ADMIN"))return;hostelPublish(e,body,user,"mess_announcements");}else if("DELETE".equalsIgnoreCase(method)){if(!requireRoles(e,"HOSTEL_WARDEN","HOSTEL_ADMIN"))return;hostelDeleteAnnouncement(e,body,"mess_announcements");}else send(e,200,array(new ArrayList<>(tables.getOrDefault("mess_announcements",List.of()))));}
   case "/api/hostel/mess"->{if(!requireRoles(e,"HOSTEL_STUDENT","HOSTEL_WARDEN","HOSTEL_ADMIN"))return;if("POST".equalsIgnoreCase(method)){if(!requireRoles(e,"HOSTEL_WARDEN","HOSTEL_ADMIN"))return;hostelSaveMess(e,body,user);}else send(e,200,array(new ArrayList<>(tables.getOrDefault("mess_menu",List.of()))));}
   case "/api/hostel/mess/complaints"->{if(!requireRoles(e,"HOSTEL_STUDENT","HOSTEL_WARDEN","HOSTEL_ADMIN"))return;if("POST".equalsIgnoreCase(method)){if(!requireRoles(e,"HOSTEL_STUDENT"))return;hostelCreateRequest(e,body,user,"mess_complaints","OPEN");}else send(e,200,array(hostelRequests("mess_complaints",user)));}
   case "/api/hostel/mess/complaints/update"->{if(!requireRoles(e,"HOSTEL_WARDEN","HOSTEL_ADMIN"))return;hostelUpdateRequest(e,body,"mess_complaints",user);}
   case "/api/hostel/rules"->{if(!requireRoles(e,"HOSTEL_STUDENT","HOSTEL_WARDEN","HOSTEL_ADMIN"))return;if("POST".equalsIgnoreCase(method)){if(!requireRoles(e,"HOSTEL_ADMIN"))return;hostelAddRule(e,body);}else send(e,200,array(new ArrayList<>(tables.getOrDefault("hostel_rules",List.of()))));}
   case "/api/hostel/contacts"->{if(!requireRoles(e,"HOSTEL_STUDENT","HOSTEL_WARDEN","HOSTEL_ADMIN"))return;if("POST".equalsIgnoreCase(method)){if(!requireRoles(e,"HOSTEL_ADMIN"))return;hostelSaveContact(e,body);}else send(e,200,array(new ArrayList<>(tables.getOrDefault("hostel_contacts",List.of()))));}
   default->send(e,404,obj(m("error","Unknown hostel API route")));
  }
 }
 static Map<String,String> hostelProfile(String username,String name){for(var r:tables.getOrDefault("hostel_students",List.of()))if(username.equals(r.get("username")))return r;Map<String,String> profile=m("username",username,"name",name,"gender","UNSPECIFIED","guardian_name","","guardian_contact","");add("hostel_students",profile);return profile;}
 static Map<String,String> activeAllocation(String username){for(var a:tables.getOrDefault("hostel_allocations",List.of()))if(username.equals(a.get("username"))&&"ACTIVE".equals(a.get("status")))return a;return null;}
 static Map<String,String> getById(String table,String id){for(var r:tables.getOrDefault(table,List.of()))if(id.equals(r.get("id")))return r;return null;}
 static void hostelProfile(HttpExchange e,Map<String,String> user)throws Exception{synchronized(LOCK){Map<String,String> profile=hostelProfile(user.get("username"),user.get("name")),allocation=activeAllocation(user.get("username"));String allocationJson="null";if(allocation!=null){Map<String,String> bed=getById("hostel_beds",allocation.get("bed_id")),room=bed==null?null:getById("hostel_rooms",bed.get("room_id")),building=room==null?null:getById("hostel_buildings",room.get("building_id"));allocationJson=obj(m("id",allocation.get("id"),"status",allocation.get("status"),"check_in_date",allocation.getOrDefault("check_in_date",""),"room",room==null?"Unknown":room.get("room_number"),"bed",bed==null?"Unknown":bed.get("bed_number"),"building",building==null?"Unknown":building.get("name")));}save();send(e,200,obj2("profile",obj(profile),"allocation",allocationJson));}}
 static String hostelRoomsJson(String gender){List<String>rooms=new ArrayList<>();String wanted=gender.toUpperCase(Locale.ROOT);for(var room:tables.getOrDefault("hostel_rooms",List.of())){Map<String,String>building=getById("hostel_buildings",room.get("building_id"));if(building==null||(!wanted.isBlank()&&!wanted.equals(building.get("gender"))))continue;List<Map<String,String>>beds=new ArrayList<>();int available=0;for(var bed:tables.getOrDefault("hostel_beds",List.of()))if(room.get("id").equals(bed.get("room_id"))){beds.add(bed);if("AVAILABLE".equals(bed.get("status")))available++;}Map<String,String>floor=getById("hostel_floors",room.get("floor_id"));rooms.add(obj2("id",room.get("id"),"building",building.get("name"),"gender",building.get("gender"),"floor",floor==null?"":floor.get("floor_number"),"room_number",room.get("room_number"),"capacity",room.get("capacity"),"available_beds",String.valueOf(available),"beds",array(beds)));}return "["+String.join(",",rooms)+"]";}
 static void hostelAddBuilding(HttpExchange e,String body)throws Exception{String name=val(body,"name"),gender=val(body,"gender").toUpperCase(Locale.ROOT);if(name.isBlank()||!Set.of("BOYS","GIRLS").contains(gender)){send(e,400,obj(m("error","Building name and gender BOYS or GIRLS are required")));return;}synchronized(LOCK){if(tables.getOrDefault("hostel_buildings",List.of()).stream().anyMatch(x->name.equalsIgnoreCase(x.get("name")))){send(e,409,obj(m("error","A hostel building with this name already exists")));return;}add("hostel_buildings",m("name",name,"gender",gender,"description",val(body,"description"),"status","OPEN"));save();send(e,201,obj(m("ok","true")));}}
 static void hostelAddFloor(HttpExchange e,String body)throws Exception{String buildingId=val(body,"building_id"),number=val(body,"floor_number");if(getById("hostel_buildings",buildingId)==null||number.isBlank()){send(e,400,obj(m("error","Valid building_id and floor_number are required")));return;}synchronized(LOCK){for(var floor:tables.getOrDefault("hostel_floors",List.of()))if(buildingId.equals(floor.get("building_id"))&&number.equals(floor.get("floor_number"))){send(e,409,obj(m("error","This floor already exists in the building")));return;}add("hostel_floors",m("building_id",buildingId,"floor_number",number));save();send(e,201,obj(m("ok","true")));}}
 static void hostelAddRoom(HttpExchange e,String body)throws Exception{String buildingId=val(body,"building_id"),floorId=val(body,"floor_id"),number=val(body,"room_number"),capacity=val(body,"capacity");try{if(getById("hostel_buildings",buildingId)==null||getById("hostel_floors",floorId)==null||!buildingId.equals(getById("hostel_floors",floorId).get("building_id"))||number.isBlank()||Integer.parseInt(capacity)<1||Integer.parseInt(capacity)>12)throw new IllegalArgumentException();}catch(Exception invalid){send(e,400,obj(m("error","Valid building, matching floor, room number and capacity (1-12) are required")));return;}synchronized(LOCK){for(var room:tables.getOrDefault("hostel_rooms",List.of()))if(buildingId.equals(room.get("building_id"))&&number.equalsIgnoreCase(room.get("room_number"))){send(e,409,obj(m("error","This room number already exists in the building")));return;}Map<String,String>room=m("building_id",buildingId,"floor_id",floorId,"room_number",number,"capacity",capacity,"status","OPEN");add("hostel_rooms",room);for(int bed=1;bed<=Integer.parseInt(capacity);bed++)add("hostel_beds",m("room_id",room.get("id"),"bed_number",String.valueOf(bed),"status","AVAILABLE"));save();send(e,201,obj(m("ok","true","room_id",room.get("id"))));}}
 static List<Map<String,String>> hostelStudents(){List<Map<String,String>>out=new ArrayList<>();for(var account:tables.getOrDefault("users",List.of()))if("HOSTEL_STUDENT".equals(account.get("role"))){Map<String,String>profile=hostelProfile(account.get("username"),account.get("name"));Map<String,String>row=m("username",account.get("username"),"name",account.get("name"),"gender",profile.get("gender"),"guardian_name",profile.get("guardian_name"),"guardian_contact",profile.get("guardian_contact"));Map<String,String>allocation=activeAllocation(account.get("username"));row.put("allocation_status",allocation==null?"NOT ALLOCATED":allocation.get("status"));out.add(row);}return out;}
 static List<Map<String,String>> hostelFloors(String buildingId){List<Map<String,String>>floors=new ArrayList<>();for(var floor:tables.getOrDefault("hostel_floors",List.of()))if(buildingId.isBlank()||buildingId.equals(floor.get("building_id"))){Map<String,String>row=new LinkedHashMap<>(floor),building=getById("hostel_buildings",floor.get("building_id"));row.put("building_name",building==null?"":building.get("name"));floors.add(row);}return floors;}
 static void hostelCreateStudent(HttpExchange e,String body)throws Exception{String username=val(body,"username").trim(),password=val(body,"password"),name=val(body,"name").trim(),gender=val(body,"gender").toUpperCase(Locale.ROOT);if(username.isBlank()||name.isBlank()||password.length()<10||!Set.of("BOYS","GIRLS","UNSPECIFIED").contains(gender)){send(e,400,obj(m("error","Name, username, password (at least 10 characters) and a valid gender are required")));return;}synchronized(LOCK){for(var user:tables.getOrDefault("users",List.of()))if(username.equalsIgnoreCase(user.get("username"))){send(e,409,obj(m("error","Username is already in use")));return;}add("users",m("username",username,"password",hashPassword(password),"role","HOSTEL_STUDENT","name",name));add("hostel_students",m("username",username,"name",name,"gender",gender,"guardian_name",val(body,"guardian_name"),"guardian_contact",val(body,"guardian_contact")));save();send(e,201,obj(m("ok","true")));}}
 static void hostelUpdateStudent(HttpExchange e,String body)throws Exception{String username=val(body,"username"),gender=val(body,"gender").toUpperCase(Locale.ROOT);Map<String,String>account=null;for(var user:tables.getOrDefault("users",List.of()))if(username.equals(user.get("username"))&&"HOSTEL_STUDENT".equals(user.get("role")))account=user;if(account==null||!Set.of("BOYS","GIRLS","UNSPECIFIED").contains(gender)){send(e,400,obj(m("error","Select a hostel student and gender BOYS, GIRLS or UNSPECIFIED")));return;}synchronized(LOCK){Map<String,String>profile=hostelProfile(username,account.get("name"));profile.put("gender",gender);if(!val(body,"guardian_name").isBlank())profile.put("guardian_name",val(body,"guardian_name"));if(!val(body,"guardian_contact").isBlank())profile.put("guardian_contact",val(body,"guardian_contact"));save();send(e,200,obj(m("ok","true")));}}
 static List<Map<String,String>> hostelAllocations(Map<String,String>user){List<Map<String,String>>out=new ArrayList<>();for(var allocation:tables.getOrDefault("hostel_allocations",List.of()))if(!"HOSTEL_STUDENT".equals(user.get("role"))||user.get("username").equals(allocation.get("username"))){Map<String,String>row=new LinkedHashMap<>(allocation);Map<String,String>bed=getById("hostel_beds",allocation.get("bed_id")),room=bed==null?null:getById("hostel_rooms",bed.get("room_id")),building=room==null?null:getById("hostel_buildings",room.get("building_id"));row.put("bed_number",bed==null?"":bed.get("bed_number"));row.put("room_number",room==null?"":room.get("room_number"));row.put("building",building==null?"":building.get("name"));out.add(row);}return out;}
 static List<Map<String,String>> hostelHistory(Map<String,String>user){List<Map<String,String>>rows=new ArrayList<>();for(var event:tables.getOrDefault("hostel_allocation_history",List.of()))if(!"HOSTEL_STUDENT".equals(user.get("role"))||user.get("username").equals(event.get("username"))){Map<String,String>item=new LinkedHashMap<>(event),bed=getById("hostel_beds",event.get("bed_id")),room=bed==null?null:getById("hostel_rooms",bed.get("room_id"));item.put("room_number",room==null?"":room.get("room_number"));item.put("bed_number",bed==null?"":bed.get("bed_number"));rows.add(item);}return rows;}
 static boolean validBedForStudent(String username,String bedId){Map<String,String>bed=getById("hostel_beds",bedId),profile=hostelProfileForUsername(username);if(bed==null||!"AVAILABLE".equals(bed.get("status"))||profile==null)return false;Map<String,String>room=getById("hostel_rooms",bed.get("room_id")),building=room==null?null:getById("hostel_buildings",room.get("building_id"));return building!=null&&profile.get("gender").equals(building.get("gender"));}
 static Map<String,String> hostelProfileForUsername(String username){for(var profile:tables.getOrDefault("hostel_students",List.of()))if(username.equals(profile.get("username")))return profile;return null;}
 static void hostelAllocate(HttpExchange e,String body,Map<String,String>warden)throws Exception{String username=val(body,"username"),bedId=val(body,"bed_id");Map<String,String>student=null;for(var account:tables.getOrDefault("users",List.of()))if(username.equals(account.get("username"))&&"HOSTEL_STUDENT".equals(account.get("role")))student=account;if(student==null){send(e,404,obj(m("error","Hostel student account not found")));return;}synchronized(LOCK){Map<String,String>profile=hostelProfile(username,student.get("name"));if("UNSPECIFIED".equals(profile.get("gender"))){send(e,409,obj(m("error","Set the student's gender before allocating a gender-specific room")));return;}if(activeAllocation(username)!=null){send(e,409,obj(m("error","Student already has an active allocation")));return;}if(!validBedForStudent(username,bedId)){send(e,409,obj(m("error","Selected bed is unavailable or does not match the student's hostel")));return;}Map<String,String>bed=getById("hostel_beds",bedId);bed.put("status","OCCUPIED");bed.put("student",username);Map<String,String>allocation=m("username",username,"bed_id",bedId,"status","ACTIVE","allocated_at",LocalDateTime.now().toString(),"check_in_date",val(body,"check_in_date").isBlank()?LocalDate.now().toString():val(body,"check_in_date"),"allocated_by",warden.get("username"));add("hostel_allocations",allocation);add("hostel_allocation_history",m("username",username,"allocation_id",allocation.get("id"),"bed_id",bedId,"event","ALLOCATED","date",LocalDateTime.now().toString(),"performed_by",warden.get("username")));save();send(e,201,obj(m("ok","true","allocation_id",allocation.get("id"))));}}
 static void hostelCheckInOut(HttpExchange e,String body,boolean checkIn,Map<String,String>warden)throws Exception{String id=val(body,"allocation_id");synchronized(LOCK){Map<String,String>allocation=getById("hostel_allocations",id);if(allocation==null||!"ACTIVE".equals(allocation.get("status"))){send(e,404,obj(m("error","Active allocation not found")));return;}if(checkIn){allocation.put("check_in_date",val(body,"date").isBlank()?LocalDate.now().toString():val(body,"date"));allocation.put("check_in_status","CHECKED_IN");}else{Map<String,String>bed=getById("hostel_beds",allocation.get("bed_id"));if(bed!=null){bed.put("status","AVAILABLE");bed.remove("student");}allocation.put("status","CHECKED_OUT");allocation.put("check_out_date",val(body,"date").isBlank()?LocalDate.now().toString():val(body,"date"));}add("hostel_allocation_history",m("username",allocation.get("username"),"allocation_id",id,"bed_id",allocation.get("bed_id"),"event",checkIn?"CHECKED_IN":"CHECKED_OUT","date",LocalDateTime.now().toString(),"performed_by",warden.get("username")));save();send(e,200,obj(m("ok","true")));}}
 static List<Map<String,String>> hostelRequests(String table,Map<String,String>user){List<Map<String,String>>rows=new ArrayList<>();for(var row:tables.getOrDefault(table,List.of()))if(!"HOSTEL_STUDENT".equals(user.get("role"))||user.get("username").equals(row.get("username")))rows.add(row);return rows;}
 static void hostelTransferRequest(HttpExchange e,String body,Map<String,String>user)throws Exception{String bedId=val(body,"bed_id"),reason=val(body,"reason");if(reason.isBlank()){send(e,400,obj(m("error","Transfer reason is required")));return;}synchronized(LOCK){if(activeAllocation(user.get("username"))==null){send(e,409,obj(m("error","An active room allocation is required to request a transfer")));return;}if(!validBedForStudent(user.get("username"),bedId)){send(e,409,obj(m("error","Requested bed is unavailable or belongs to a different hostel")));return;}for(var existing:tables.getOrDefault("hostel_transfers",List.of()))if(user.get("username").equals(existing.get("username"))&&"PENDING".equals(existing.get("status"))){send(e,409,obj(m("error","You already have a pending transfer request")));return;}add("hostel_transfers",m("username",user.get("username"),"bed_id",bedId,"reason",reason,"status","PENDING","requested_at",LocalDateTime.now().toString()));save();send(e,201,obj(m("ok","true")));}}
 static void hostelReviewTransfer(HttpExchange e,String body,Map<String,String>warden)throws Exception{String id=val(body,"id"),decision=val(body,"decision").toUpperCase(Locale.ROOT);if(!Set.of("APPROVED","REJECTED").contains(decision)){send(e,400,obj(m("error","Decision must be APPROVED or REJECTED")));return;}synchronized(LOCK){Map<String,String>request=getById("hostel_transfers",id);if(request==null||!"PENDING".equals(request.get("status"))){send(e,404,obj(m("error","Pending transfer request not found")));return;}if("APPROVED".equals(decision)){Map<String,String>allocation=activeAllocation(request.get("username"));if(allocation==null||!validBedForStudent(request.get("username"),request.get("bed_id"))){send(e,409,obj(m("error","Current allocation or requested bed is no longer available")));return;}Map<String,String>oldBed=getById("hostel_beds",allocation.get("bed_id"));if(oldBed!=null){oldBed.put("status","AVAILABLE");oldBed.remove("student");}Map<String,String>newBed=getById("hostel_beds",request.get("bed_id"));newBed.put("status","OCCUPIED");newBed.put("student",request.get("username"));allocation.put("bed_id",request.get("bed_id"));allocation.put("transferred_at",LocalDateTime.now().toString());add("hostel_allocation_history",m("username",request.get("username"),"allocation_id",allocation.get("id"),"bed_id",request.get("bed_id"),"event","TRANSFERRED","date",LocalDateTime.now().toString(),"performed_by",warden.get("username")));}request.put("status",decision);request.put("reviewed_by",warden.get("username"));request.put("reviewed_at",LocalDateTime.now().toString());request.put("review_note",val(body,"note"));save();send(e,200,obj(m("ok","true")));}}
 static void hostelApplyLeave(HttpExchange e,String body,Map<String,String>user)throws Exception{String reason=val(body,"reason"),destination=val(body,"destination"),depart=val(body,"departure"),ret=val(body,"return"),guardian=val(body,"guardian_name"),contact=val(body,"guardian_contact");if(reason.isBlank()||destination.isBlank()||guardian.isBlank()||!contact.matches("[+0-9 ()-]{7,20}")){send(e,400,obj(m("error","Reason, destination, guardian name and a valid guardian contact are required")));return;}try{if(!LocalDateTime.parse(depart).isBefore(LocalDateTime.parse(ret)))throw new IllegalArgumentException();}catch(Exception invalid){send(e,400,obj(m("error","Departure and return must be valid date-times, and return must be later")));return;}synchronized(LOCK){add("hostel_leave",m("username",user.get("username"),"reason",reason,"destination",destination,"departure",depart,"return",ret,"guardian_name",guardian,"guardian_contact",contact,"status","PENDING","requested_at",LocalDateTime.now().toString()));save();send(e,201,obj(m("ok","true")));}}
 static void hostelReviewLeave(HttpExchange e,String body,Map<String,String>warden)throws Exception{String id=val(body,"id"),decision=val(body,"decision").toUpperCase(Locale.ROOT);if(!Set.of("APPROVED","REJECTED").contains(decision)){send(e,400,obj(m("error","Decision must be APPROVED or REJECTED")));return;}synchronized(LOCK){Map<String,String>request=getById("hostel_leave",id);if(request==null||!"PENDING".equals(request.get("status"))){send(e,404,obj(m("error","Pending leave request not found")));return;}request.put("status",decision);request.put("reviewed_by",warden.get("username"));request.put("reviewed_at",LocalDateTime.now().toString());request.put("review_note",val(body,"note"));save();send(e,200,obj(m("ok","true")));}}
 static void hostelCreateRequest(HttpExchange e,String body,Map<String,String>user,String table,String status)throws Exception{String subject=val(body,"subject"),description=val(body,"description");if(subject.isBlank()||description.isBlank()){send(e,400,obj(m("error","Subject and description are required")));return;}synchronized(LOCK){add(table,m("username",user.get("username"),"subject",subject,"category",val(body,"category"),"description",description,"location",val(body,"location"),"status",status,"created_at",LocalDateTime.now().toString()));save();send(e,201,obj(m("ok","true")));}}
 static void hostelUpdateRequest(HttpExchange e,String body,String table,Map<String,String>warden)throws Exception{String id=val(body,"id"),status=val(body,"status").toUpperCase(Locale.ROOT);if(!Set.of("IN_PROGRESS","RESOLVED","REJECTED").contains(status)){send(e,400,obj(m("error","Status must be IN_PROGRESS, RESOLVED or REJECTED")));return;}synchronized(LOCK){Map<String,String>request=getById(table,id);if(request==null){send(e,404,obj(m("error","Request not found")));return;}request.put("status",status);request.put("updated_by",warden.get("username"));request.put("updated_at",LocalDateTime.now().toString());request.put("staff_note",val(body,"note"));save();send(e,200,obj(m("ok","true")));}}
 static void hostelPublish(HttpExchange e,String body,Map<String,String>warden,String table)throws Exception{String title=val(body,"title"),message=val(body,"message");if(title.isBlank()||message.isBlank()){send(e,400,obj(m("error","Announcement title and message are required")));return;}synchronized(LOCK){add(table,m("title",title,"message",message,"category",val(body,"category"),"published_by",warden.get("username"),"published_at",LocalDateTime.now().toString()));save();send(e,201,obj(m("ok","true")));}}
 static void hostelDeleteAnnouncement(HttpExchange e,String body,String table)throws Exception{String id=val(body,"id").trim();if(id.isBlank()){send(e,400,obj(m("error","Announcement ID is required")));return;}synchronized(LOCK){boolean removed=tables.getOrDefault(table,List.of()).removeIf(row->id.equals(row.get("id")));if(!removed){send(e,404,obj(m("error","Announcement not found")));return;}save();send(e,200,obj(m("ok","true")));}}
 static void hostelSaveMess(HttpExchange e,String body,Map<String,String>warden)throws Exception{String day=val(body,"day");if(!Set.of("Monday","Tuesday","Wednesday","Thursday","Friday","Saturday","Sunday").contains(day)){send(e,400,obj(m("error","Select a valid weekday")));return;}synchronized(LOCK){Map<String,String>entry=null;for(var item:tables.getOrDefault("mess_menu",List.of()))if(day.equals(item.get("day")))entry=item;if(entry==null){entry=m("day",day);add("mess_menu",entry);}for(String meal:List.of("breakfast","lunch","snacks","dinner"))entry.put(meal,val(body,meal));entry.put("updated_by",warden.get("username"));entry.put("sample","false");save();send(e,200,obj(m("ok","true")));}}
 static void hostelAddRule(HttpExchange e,String body)throws Exception{String text=val(body,"text");if(text.isBlank()){send(e,400,obj(m("error","Rule text is required")));return;}synchronized(LOCK){add("hostel_rules",m("text",text));save();send(e,201,obj(m("ok","true")));}}
 static void hostelSaveContact(HttpExchange e,String body)throws Exception{String name=val(body,"name"),phone=val(body,"phone"),description=val(body,"description");if(name.isBlank()||!phone.matches("[+0-9 ()-]{7,20}")){send(e,400,obj(m("error","Contact name and a valid phone number are required")));return;}synchronized(LOCK){Map<String,String>contact=null;for(var row:tables.getOrDefault("hostel_contacts",List.of()))if(name.equalsIgnoreCase(row.get("name")))contact=row;if(contact==null){contact=m("name",name);add("hostel_contacts",contact);}contact.put("phone",phone);contact.put("description",description);save();send(e,200,obj(m("ok","true")));}}
 static void feeApi(HttpExchange e,String path)throws Exception{
  Map<String,String>user=session(e);if(user==null){if("/api/fees/webhook".equals(path)){feeWebhook(e,read(e));return;}requireRoles(e,"STUDENT","HOSTEL_STUDENT","ADMIN","HOSTEL_ADMIN","HOSTEL_WARDEN");return;}
  if("/api/fees/webhook".equals(path)){feeWebhook(e,read(e));return;}
  String role=user.get("role"),method=e.getRequestMethod(),body=read(e),type=param(e,"type").toUpperCase(Locale.ROOT);
  switch(path){
   case "/api/fees/summary"->{if(!Set.of("COLLEGE","HOSTEL").contains(type)){send(e,400,obj(m("error","type must be COLLEGE or HOSTEL")));return;}if("COLLEGE".equals(type)&&!requireRoles(e,"STUDENT","ADMIN"))return;if("HOSTEL".equals(type)&&!requireRoles(e,"HOSTEL_STUDENT","HOSTEL_WARDEN","HOSTEL_ADMIN","ADMIN"))return;Map<String,String>subject=user;String requested=param(e,"username");if(!requested.isBlank()&&Set.of("ADMIN","HOSTEL_ADMIN","HOSTEL_WARDEN").contains(user.get("role"))){if("HOSTEL_WARDEN".equals(user.get("role"))&&!"HOSTEL".equals(type)){send(e,403,obj(m("error","Wardens may view hostel fees only")));return;}for(var account:tables.getOrDefault("users",List.of()))if(requested.equals(account.get("username")))subject=m("username",account.get("username"),"name",account.get("name"),"role",account.get("role"));}send(e,200,feeSummaryJson(type,subject));}
   case "/api/fees/structures"->{if(!requireRoles(e,"ADMIN","HOSTEL_ADMIN"))return;if("POST".equalsIgnoreCase(method)){if(!authorizedFeeManager(role,val(body,"type").toUpperCase(Locale.ROOT))){send(e,403,obj(m("error","Your account cannot edit this fee category")));return;}feeSaveStructure(e,body,user);}else send(e,200,array(feeStructuresForManager(role)));}
   case "/api/fees/concessions"->{if(!requireRoles(e,"ADMIN","HOSTEL_ADMIN"))return;if("POST".equalsIgnoreCase(method)){String concessionType=val(body,"type").toUpperCase(Locale.ROOT);if(!authorizedFeeManager(role,concessionType)){send(e,403,obj(m("error","Your account cannot edit this fee category")));return;}feeSaveConcession(e,body,user);}else send(e,200,array(feeConcessionsForManager(role)));}
   case "/api/fees/student-profile"->{if(!requireRoles(e,"ADMIN"))return;feeSaveStudentProfile(e,body);}
   case "/api/fees/history"->{if(!requireRoles(e,"STUDENT","HOSTEL_STUDENT","ADMIN","HOSTEL_ADMIN","HOSTEL_WARDEN"))return;send(e,200,array(feeHistory(user,type)));}
   case "/api/fees/directory"->{if(!requireRoles(e,"ADMIN","HOSTEL_ADMIN","HOSTEL_WARDEN"))return;if("HOSTEL_WARDEN".equals(role)&&!"HOSTEL".equals(type)){send(e,403,obj(m("error","Wardens may view hostel fees only")));return;}if(!authorizedFeeManager(role,type)&&!"HOSTEL_WARDEN".equals(role)){send(e,403,obj(m("error","Your account cannot view this fee category")));return;}send(e,200,array(feeDirectory(type)));}
   case "/api/fees/orders"->{if(!requireRoles(e,"STUDENT","HOSTEL_STUDENT"))return;feeCreateOrder(e,body,user);}
   case "/api/fees/pay"->{if(!requireRoles(e,"STUDENT","HOSTEL_STUDENT","ADMIN"))return;feeDirectPay(e,body,user);}
   case "/api/fees/verify"->{if(!requireRoles(e,"STUDENT","HOSTEL_STUDENT"))return;feeVerifyPayment(e,body,user);}
   case "/api/fees/failed"->{if(!requireRoles(e,"STUDENT","HOSTEL_STUDENT"))return;feeRecordFailure(e,body,user);}
   case "/api/fees/receipt"->{if(!requireRoles(e,"STUDENT","HOSTEL_STUDENT","ADMIN","HOSTEL_ADMIN","HOSTEL_WARDEN"))return;feeReceipt(e,user);}
   case "/api/fees/notifications"->{if(!requireRoles(e,"STUDENT","HOSTEL_STUDENT","ADMIN","HOSTEL_ADMIN","HOSTEL_WARDEN"))return;send(e,200,array(feeNotifications(user)));}
   case "/api/fees/report"->{if(!requireRoles(e,"ADMIN","HOSTEL_ADMIN"))return;if(!authorizedFeeManager(role,type)){send(e,403,obj(m("error","Your account cannot report this fee category")));return;}feeReport(e,type);}
   default->send(e,404,obj(m("error","Unknown fee API route")));
  }
 }
 static boolean authorizedFeeManager(String role,String type){return ("ADMIN".equals(role)&&"COLLEGE".equals(type))||("HOSTEL_ADMIN".equals(role)&&"HOSTEL".equals(type));}
 static List<String> feeFields(String type){return "HOSTEL".equals(type)?List.of("admission_fee","accommodation_fee","mess_fee","maintenance_fee","other_charges"):List.of("tuition_fee","examination_fee","laboratory_fee","library_fee","other_charges");}
 static String feeLabel(String field){return switch(field){case "admission_fee"->"Admission";case "accommodation_fee"->"Accommodation";case "mess_fee"->"Mess";case "maintenance_fee"->"Maintenance";case "tuition_fee"->"Tuition";case "examination_fee"->"Examination";case "laboratory_fee"->"Laboratory";case "library_fee"->"Library";default->"Other charges";};}
 static List<Map<String,String>> feeStructuresForManager(String role){List<Map<String,String>>rows=new ArrayList<>();String type="ADMIN".equals(role)?"COLLEGE":"HOSTEL";for(var row:tables.getOrDefault("fee_structures",List.of()))if(type.equals(row.get("type")))rows.add(row);return rows;}
 static List<Map<String,String>> feeConcessionsForManager(String role){List<Map<String,String>>rows=new ArrayList<>();String type="ADMIN".equals(role)?"COLLEGE":"HOSTEL";for(var row:tables.getOrDefault("fee_concessions",List.of()))if(type.equals(row.get("type")))rows.add(row);return rows;}
 static void feeSaveStructure(HttpExchange e,String body,Map<String,String>manager)throws Exception{
  String type=val(body,"type").toUpperCase(Locale.ROOT),scope=val(body,"scope").isBlank()?"ALL":val(body,"scope"),semester=val(body,"semester").isBlank()?"ALL":val(body,"semester"),due=val(body,"due_date"),installments=val(body,"installments").isBlank()?"1":val(body,"installments");
  if(!Set.of("HOSTEL","COLLEGE").contains(type)){send(e,400,obj(m("error","Fee type must be HOSTEL or COLLEGE")));return;}try{LocalDate.parse(due);if(Integer.parseInt(installments)<1||Integer.parseInt(installments)>12)throw new IllegalArgumentException();}catch(Exception invalid){send(e,400,obj(m("error","Use a valid YYYY-MM-DD due date and 1-12 installments")));return;}
  String department=val(body,"department").trim();
  Map<String,String>structure=m("type",type,"scope",scope,"semester",semester,"department",department,"due_date",due,"installments",installments,"partial_allowed",String.valueOf(Boolean.parseBoolean(val(body,"partial_allowed"))),"created_by",manager.get("username"),"created_at",LocalDateTime.now().toString());java.math.BigDecimal total=java.math.BigDecimal.ZERO;
  for(String field:feeFields(type)){String value=val(body,field).isBlank()?"0":val(body,field);try{java.math.BigDecimal amount=new java.math.BigDecimal(value);if(amount.signum()<0||amount.scale()>2)throw new IllegalArgumentException();amount=amount.setScale(2);structure.put(field,amount.toPlainString());total=total.add(amount);}catch(Exception invalid){send(e,400,obj(m("error","Invalid fee amount for "+feeLabel(field))));return;}}
  if(total.signum()<=0){send(e,400,obj(m("error","At least one fee amount must be greater than zero")));return;}structure.put("total",total.toPlainString());
  synchronized(LOCK){
   for(var existing:tables.getOrDefault("fee_structures",List.of()))
    if(type.equalsIgnoreCase(existing.getOrDefault("type",""))&&scope.equalsIgnoreCase(existing.getOrDefault("scope","ALL"))&&semester.equalsIgnoreCase(existing.getOrDefault("semester","ALL"))&&department.equalsIgnoreCase(existing.getOrDefault("department",""))){
     structure.put("id",existing.get("id"));existing.clear();existing.putAll(structure);save();send(e,200,obj(m("ok","true","id",existing.get("id"))));return;
    }
   add("fee_structures",structure);save();send(e,201,obj(m("ok","true","id",structure.get("id"))));
  }
 }
 static void feeSaveConcession(HttpExchange e,String body,Map<String,String>manager)throws Exception{String type=val(body,"type").toUpperCase(Locale.ROOT),username=val(body,"username"),reason=val(body,"reason"),amount=val(body,"amount");if(!Set.of("HOSTEL","COLLEGE").contains(type)||username.isBlank()||reason.isBlank()){send(e,400,obj(m("error","Fee type, student username and concession reason are required")));return;}String expectedRole="HOSTEL".equals(type)?"HOSTEL_STUDENT":"STUDENT";if(tables.getOrDefault("users",List.of()).stream().noneMatch(r->username.equals(r.get("username"))&&expectedRole.equals(r.get("role")))){send(e,404,obj(m("error","Fee concession student account not found")));return;}try{java.math.BigDecimal value=new java.math.BigDecimal(amount);if(value.signum()<=0||value.scale()>2)throw new IllegalArgumentException();amount=value.setScale(2).toPlainString();}catch(Exception invalid){send(e,400,obj(m("error","Concession must be a positive amount with at most two decimals")));return;}synchronized(LOCK){add("fee_concessions",m("type",type,"username",username,"amount",amount,"reason",reason,"created_by",manager.get("username"),"created_at",LocalDateTime.now().toString(),"status","ACTIVE"));save();send(e,201,obj(m("ok","true")));}}
 static void feeSaveStudentProfile(HttpExchange e,String body)throws Exception{String username=val(body,"username"),semester=val(body,"semester"),department=val(body,"department");int semesterNumber;try{semesterNumber=Integer.parseInt(semester);if(semesterNumber<1||semesterNumber>12)throw new IllegalArgumentException();}catch(Exception invalid){send(e,400,obj(m("error","Semester must be a number from 1 to 12")));return;}Map<String,String>account=null;for(var user:tables.getOrDefault("users",List.of()))if(username.equals(user.get("username"))&&"STUDENT".equals(user.get("role")))account=user;if(account==null){send(e,404,obj(m("error","College student account not found")));return;}synchronized(LOCK){Map<String,String>student=null;for(var row:tables.getOrDefault("students",List.of()))if(account.get("name").equals(row.get("name")))student=row;if(student==null){send(e,404,obj(m("error","Student profile not found")));return;}student.put("semester",String.valueOf(semesterNumber));student.put("department",department);save();send(e,200,obj(m("ok","true")));}}
 static String feeSummaryJson(String type,Map<String,String>user){
  Map<String,String>account=null;for(var row:tables.getOrDefault("users",List.of()))if(user.get("username").equals(row.get("username")))account=row;
  String scope="ALL",semester="ALL",department="";if("COLLEGE".equals(type)){for(var student:tables.getOrDefault("students",List.of()))if(user.get("username").equalsIgnoreCase(student.getOrDefault("username",""))||(account!=null&&account.get("name").equalsIgnoreCase(student.get("name")))){scope=student.getOrDefault("course","ALL");department=student.getOrDefault("department","");semester=student.getOrDefault("semester","ALL");break;}}
  else{Map<String,String>allocation=activeAllocation(user.get("username"));if(allocation!=null){Map<String,String>bed=getById("hostel_beds",allocation.get("bed_id")),room=bed==null?null:getById("hostel_rooms",bed.get("room_id")),building=room==null?null:getById("hostel_buildings",room.get("building_id"));if(building!=null)scope=building.get("name");}}
  List<Map<String,String>>structures=new ArrayList<>();for(var structure:tables.getOrDefault("fee_structures",List.of()))if(type.equals(structure.get("type"))&&("ALL".equalsIgnoreCase(structure.getOrDefault("scope","ALL"))||scope.equalsIgnoreCase(structure.get("scope")))&&("ALL".equalsIgnoreCase(structure.getOrDefault("semester","ALL"))||semester.equalsIgnoreCase(structure.get("semester")))&&(structure.getOrDefault("department","").isBlank()||(!department.isBlank()&&department.equalsIgnoreCase(structure.get("department")))))structures.add(structure);
  java.math.BigDecimal total=java.math.BigDecimal.ZERO;Map<String,java.math.BigDecimal>items=new LinkedHashMap<>();for(String field:feeFields(type)){java.math.BigDecimal amount=java.math.BigDecimal.ZERO;for(var structure:structures)amount=amount.add(new java.math.BigDecimal(structure.getOrDefault(field,"0")));items.put(field,amount);total=total.add(amount);}
  java.math.BigDecimal concession=java.math.BigDecimal.ZERO;for(var c:tables.getOrDefault("fee_concessions",List.of()))if(type.equals(c.get("type"))&&user.get("username").equals(c.get("username"))&&"ACTIVE".equals(c.get("status")))concession=concession.add(new java.math.BigDecimal(c.getOrDefault("amount","0")));if(concession.compareTo(total)>0)concession=total;total=total.subtract(concession);
  java.math.BigDecimal paid=java.math.BigDecimal.ZERO;for(var t:tables.getOrDefault("fee_transactions",List.of()))if(type.equals(t.get("fee_type"))&&user.get("username").equals(t.get("username"))&&"PAID".equals(t.get("status")))paid=paid.add(new java.math.BigDecimal(t.getOrDefault("amount_rupees","0")));
  java.math.BigDecimal pending=total.subtract(paid).max(java.math.BigDecimal.ZERO);String due=structures.stream().map(s->s.getOrDefault("due_date","")).filter(s->!s.isBlank()).min(String::compareTo).orElse("");int installments=structures.stream().mapToInt(s->{try{return Integer.parseInt(s.getOrDefault("installments","1"));}catch(Exception ignored){return 1;}}).max().orElse(1);boolean partial=structures.stream().anyMatch(s->Boolean.parseBoolean(s.getOrDefault("partial_allowed","false"))||Integer.parseInt(s.getOrDefault("installments","1"))>1);
  String status=total.signum()==0?"Not Configured":pending.signum()==0?"Paid":!due.isBlank()&&LocalDate.parse(due).isBefore(LocalDate.now())?"Overdue":paid.signum()>0?"Partially Paid":"Pending";
  List<Map<String,String>>itemRows=new ArrayList<>();for(var item:items.entrySet())itemRows.add(m("name",feeLabel(item.getKey()),"amount",item.getValue().toPlainString()));String amountPaid=paid.toPlainString(),amountPending=pending.toPlainString();
  return obj2("type",type,"items",array(itemRows),"total",total.toPlainString(),"paid",amountPaid,"pending",amountPending,"concession",concession.toPlainString(),"due_date",due,"installments",String.valueOf(installments),"partial_allowed",String.valueOf(partial),"status",status,"structures",array(structures),"gateway_configured",String.valueOf(testGatewayConfigured()));
 }
 static boolean testGatewayConfigured(){String id=System.getenv("RAZORPAY_KEY_ID"),secret=System.getenv("RAZORPAY_KEY_SECRET");return id!=null&&id.startsWith("rzp_test_")&&secret!=null&&!secret.isBlank();}
 static List<Map<String,String>> feeHistory(Map<String,String>user,String type){List<Map<String,String>>out=new ArrayList<>();String role=user.get("role"),visibleType="ADMIN".equals(role)?"COLLEGE":("HOSTEL_ADMIN".equals(role)||"HOSTEL_WARDEN".equals(role)?"HOSTEL":"");for(var t:tables.getOrDefault("fee_transactions",List.of()))if((Set.of("ADMIN","HOSTEL_ADMIN","HOSTEL_WARDEN").contains(role)?visibleType.equals(t.get("fee_type")):user.get("username").equals(t.get("username")))&&(type.isBlank()||type.equals(t.get("fee_type"))))out.add(t);return out;}
 static List<Map<String,String>> feeDirectory(String type){List<Map<String,String>>out=new ArrayList<>();String studentRole="HOSTEL".equals(type)?"HOSTEL_STUDENT":"STUDENT";for(var account:tables.getOrDefault("users",List.of()))if(studentRole.equals(account.get("role"))){Map<String,String>principal=m("username",account.get("username"),"name",account.get("name"),"role",account.get("role"));String summary=feeSummaryJson(type,principal);out.add(m("username",account.get("username"),"name",account.get("name"),"total",val(summary,"total"),"paid",val(summary,"paid"),"pending",val(summary,"pending"),"due_date",val(summary,"due_date"),"status",val(summary,"status")));}return out;}
 static List<Map<String,String>> feeNotifications(Map<String,String>user){List<Map<String,String>>out=new ArrayList<>();for(String type:List.of("COLLEGE","HOSTEL")){boolean permitted=("COLLEGE".equals(type)&&"STUDENT".equals(user.get("role")))||("HOSTEL".equals(type)&&"HOSTEL_STUDENT".equals(user.get("role")));if(!permitted)continue;String summary=feeSummaryJson(type,user),pending=val(summary,"pending"),due=val(summary,"due_date"),status=val(summary,"status");if(!pending.isBlank()&&!pending.equals("0")&&!due.isBlank()){try{LocalDate deadline=LocalDate.parse(due);if(!deadline.isAfter(LocalDate.now().plusDays(30)))out.add(m("type",type,"amount",pending,"due_date",due,"status",status,"message","Fee payment is pending. Due "+due+"."));}catch(Exception ignored){}}}for(var transaction:tables.getOrDefault("fee_transactions",List.of()))if(user.get("username").equals(transaction.get("username"))){if("PAID".equals(transaction.get("status")))out.add(m("type",transaction.get("fee_type"),"status","PAID","message","Payment verified successfully. Receipt "+transaction.get("id")+" is ready to download."));else if(Set.of("FAILED","PENDING").contains(transaction.get("status")))out.add(m("type",transaction.get("fee_type"),"status",transaction.get("status"),"message","Payment "+transaction.get("status").toLowerCase(Locale.ROOT)+" for transaction "+transaction.get("id")));}return out;}
 static Map<String,String> razorpayConfig(){String key=System.getenv("RAZORPAY_KEY_ID"),secret=System.getenv("RAZORPAY_KEY_SECRET");if(key==null||!key.startsWith("rzp_test_")||secret==null||secret.isBlank())return null;return m("key_id",key,"key_secret",secret);}
 static String razorpayRequest(String method,String path,String body)throws Exception{Map<String,String>config=razorpayConfig();if(config==null)throw new IllegalStateException("Razorpay test mode is not configured. Set RAZORPAY_KEY_ID (rzp_test_...) and RAZORPAY_KEY_SECRET, then restart the backend.");HttpURLConnection connection=(HttpURLConnection)new URL("https://api.razorpay.com/v1"+path).openConnection();connection.setRequestMethod(method);connection.setConnectTimeout(12000);connection.setReadTimeout(20000);String credentials=config.get("key_id")+":"+config.get("key_secret");connection.setRequestProperty("Authorization","Basic "+Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8)));connection.setRequestProperty("Content-Type","application/json");if(body!=null){connection.setDoOutput(true);try(OutputStream out=connection.getOutputStream()){out.write(body.getBytes(StandardCharsets.UTF_8));}}int status=connection.getResponseCode();InputStream stream=status>=200&&status<300?connection.getInputStream():connection.getErrorStream();String response=stream==null?"":new String(stream.readAllBytes(),StandardCharsets.UTF_8);connection.disconnect();if(status<200||status>=300){String description=jsonField(response,"description");throw new IllegalStateException("Razorpay rejected the request (HTTP "+status+")"+(description.isBlank()?".":": "+description));}return response;}
 static String jsonField(String json,String key){var matcher=java.util.regex.Pattern.compile("\""+java.util.regex.Pattern.quote(key)+"\"\\s*:\\s*(?:\"((?:\\\\.|[^\"])*)\"|(-?\\d+))").matcher(json);if(!matcher.find())return"";return matcher.group(1)!=null?matcher.group(1).replace("\\\"","\"").replace("\\\\","\\"):matcher.group(2);}
 static void feeCreateOrder(HttpExchange e,String body,Map<String,String>user)throws Exception{
  String type=val(body,"type").toUpperCase(Locale.ROOT),amountText=val(body,"amount");if(!Set.of("HOSTEL","COLLEGE").contains(type)){send(e,400,obj(m("error","Select HOSTEL or COLLEGE fees")));return;}if(("COLLEGE".equals(type)&&!"STUDENT".equals(user.get("role")))||("HOSTEL".equals(type)&&!"HOSTEL_STUDENT".equals(user.get("role")))){send(e,403,obj(m("error","This account cannot pay the selected fee category")));return;}Map<String,String>config=razorpayConfig();if(config==null){send(e,503,obj(m("error","Test payments are not configured. Set RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET to Razorpay test credentials.")));return;}
  java.math.BigDecimal requested;try{requested=new java.math.BigDecimal(amountText);if(requested.signum()<=0||requested.scale()>2)throw new IllegalArgumentException();requested=requested.setScale(2);}catch(Exception invalid){send(e,400,obj(m("error","Enter a valid payment amount with up to two decimals")));return;}
  synchronized(LOCK){for(var existing:tables.getOrDefault("fee_transactions",List.of()))if(user.get("username").equals(existing.get("username"))&&type.equals(existing.get("fee_type"))&&"PENDING".equals(existing.get("status"))){send(e,200,obj(m("ok","true","order_id",existing.get("order_id"),"amount_paise",existing.get("amount_paise"),"key_id",config.get("key_id"),"transaction_id",existing.get("id"),"reused","true")));return;}
   java.math.BigDecimal due=new java.math.BigDecimal(val(feeSummaryJson(type,user),"pending"));long duePaise;try{duePaise=due.movePointRight(2).longValueExact();}catch(Exception invalid){send(e,500,obj(m("error","Fee balance is not a valid currency amount")));return;}long amountPaise;try{amountPaise=requested.movePointRight(2).longValueExact();}catch(Exception invalid){send(e,400,obj(m("error","Payment amount must use whole paise")));return;}if(duePaise<=0||amountPaise>duePaise){send(e,409,obj(m("error","Payment amount exceeds the outstanding fee balance or no fee is due")));return;}String summary=feeSummaryJson(type,user);if(!Boolean.parseBoolean(val(summary,"partial_allowed"))&&amountPaise!=duePaise){send(e,400,obj(m("error","This fee does not allow partial payment; pay the full outstanding balance")));return;}
   String transactionId=UUID.randomUUID().toString(),request="{\"amount\":"+amountPaise+",\"currency\":\"INR\",\"receipt\":\""+transactionId.replace("-","")+"\",\"notes\":{\"campus_transaction_id\":\""+transactionId+"\"}}";String response=razorpayRequest("POST","/orders",request),orderId=jsonField(response,"id"),providerAmount=jsonField(response,"amount");if(orderId.isBlank()||!String.valueOf(amountPaise).equals(providerAmount)){send(e,502,obj(m("error","Payment gateway returned an invalid order response")));return;}Map<String,String>transaction=m("username",user.get("username"),"fee_type",type,"amount_paise",String.valueOf(amountPaise),"amount_rupees",requested.toPlainString(),"currency","INR","status","PENDING","order_id",orderId,"created_at",LocalDateTime.now().toString(),"test_mode","true");add("fee_transactions",transaction);save();send(e,201,obj(m("ok","true","order_id",orderId,"amount_paise",String.valueOf(amountPaise),"key_id",config.get("key_id"),"transaction_id",transaction.get("id"),"reused","false")));
  }
 }
 static String paymentSignature(String message,String secret)throws Exception{javax.crypto.Mac mac=javax.crypto.Mac.getInstance("HmacSHA256");mac.init(new javax.crypto.spec.SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));byte[] digest=mac.doFinal(message.getBytes(StandardCharsets.UTF_8));StringBuilder result=new StringBuilder();for(byte b:digest)result.append(String.format(Locale.ROOT,"%02x",b));return result.toString();}
 static void feeWebhook(HttpExchange e,String rawBody)throws Exception{
  if(!"POST".equalsIgnoreCase(e.getRequestMethod())){send(e,405,obj(m("error","Use POST")));return;}
  String secret=System.getenv("RAZORPAY_WEBHOOK_SECRET");
  if(secret==null||secret.isBlank()){send(e,503,obj(m("error","Razorpay webhook secret is not configured. Set RAZORPAY_WEBHOOK_SECRET.")));return;}
  String sig=e.getRequestHeaders().getFirst("X-Razorpay-Signature");
  if(sig==null||sig.isBlank()){send(e,401,obj(m("error","Missing X-Razorpay-Signature header")));return;}
  String expected=paymentSignature(rawBody,secret.trim());
  if(!java.security.MessageDigest.isEqual(expected.getBytes(StandardCharsets.US_ASCII),sig.trim().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII))){
   send(e,401,obj(m("error","Invalid Razorpay webhook signature")));return;
  }
  send(e,200,obj(m("ok","true","verified","true")));
 }
 static void feeVerifyPayment(HttpExchange e,String body,Map<String,String>user)throws Exception{
  String orderId=val(body,"razorpay_order_id"),paymentId=val(body,"razorpay_payment_id"),signature=val(body,"razorpay_signature");if(orderId.isBlank()||paymentId.isBlank()||signature.isBlank()){send(e,400,obj(m("error","Order, payment and signature fields are required")));return;}Map<String,String>config=razorpayConfig();if(config==null){send(e,503,obj(m("error","Razorpay test credentials are not configured")));return;}
  synchronized(LOCK){Map<String,String>transaction=null;for(var item:tables.getOrDefault("fee_transactions",List.of()))if(orderId.equals(item.get("order_id"))&&user.get("username").equals(item.get("username")))transaction=item;if(transaction==null){send(e,404,obj(m("error","Payment order not found for this account")));return;}String expected=paymentSignature(orderId+"|"+paymentId,config.get("key_secret"));if(!java.security.MessageDigest.isEqual(expected.getBytes(StandardCharsets.US_ASCII),signature.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII))){send(e,400,obj(m("error","Payment signature verification failed")));return;}if("PAID".equals(transaction.get("status"))){if(paymentId.equals(transaction.get("payment_id")))send(e,200,obj(m("ok","true","message","Payment was already verified","transaction_id",transaction.get("id"))));else send(e,409,obj(m("error","This order has already been processed")));return;}for(var existing:tables.getOrDefault("fee_transactions",List.of()))if(paymentId.equals(existing.get("payment_id"))&&!existing.get("id").equals(transaction.get("id"))){send(e,409,obj(m("error","Payment was already recorded")));return;}
   String payment=razorpayRequest("GET","/payments/"+URLEncoder.encode(paymentId,StandardCharsets.UTF_8),null);if(!orderId.equals(jsonField(payment,"order_id"))||!transaction.get("amount_paise").equals(jsonField(payment,"amount"))||!"INR".equals(jsonField(payment,"currency"))){send(e,400,obj(m("error","Gateway payment does not match the stored order amount and currency")));return;}String status=jsonField(payment,"status");if("authorized".equals(status)){payment=razorpayRequest("POST","/payments/"+URLEncoder.encode(paymentId,StandardCharsets.UTF_8)+"/capture","{\"amount\":"+transaction.get("amount_paise")+",\"currency\":\"INR\"}");status=jsonField(payment,"status");}if(!"captured".equals(status)){send(e,409,obj(m("error","Gateway has not confirmed a captured payment; fee remains unpaid")));return;}
   transaction.put("status","PAID");transaction.put("payment_id",paymentId);transaction.put("paid_at",LocalDateTime.now().toString());transaction.put("verified_by","RAZORPAY_SIGNATURE_AND_CAPTURE");save();send(e,200,obj(m("ok","true","message","Payment verified by Razorpay","transaction_id",transaction.get("id"))));
  }
 }
 static void feeRecordFailure(HttpExchange e,String body,Map<String,String>user)throws Exception{String orderId=val(body,"order_id"),paymentId=val(body,"payment_id");if(orderId.isBlank()||paymentId.isBlank()){send(e,400,obj(m("error","A gateway order_id and payment_id are required to verify a failed payment")));return;}synchronized(LOCK){Map<String,String>transaction=null;for(var item:tables.getOrDefault("fee_transactions",List.of()))if(orderId.equals(item.get("order_id"))&&user.get("username").equals(item.get("username")))transaction=item;if(transaction==null){send(e,404,obj(m("error","Payment order not found")));return;}String payment=razorpayRequest("GET","/payments/"+URLEncoder.encode(paymentId,StandardCharsets.UTF_8),null);if(!orderId.equals(jsonField(payment,"order_id"))||!transaction.get("amount_paise").equals(jsonField(payment,"amount"))||!"INR".equals(jsonField(payment,"currency"))||!"failed".equals(jsonField(payment,"status"))){send(e,409,obj(m("error","Gateway has not verified this order and amount as failed")));return;}if("PAID".equals(transaction.get("status"))){send(e,409,obj(m("error","A paid transaction cannot be changed to failed")));return;}transaction.put("status","FAILED");transaction.put("payment_id",paymentId);transaction.put("failure_reason",val(body,"reason"));transaction.put("updated_at",LocalDateTime.now().toString());save();send(e,200,obj(m("ok","true","status","FAILED")));}}
 static void feeReceipt(HttpExchange e,Map<String,String>user)throws Exception{
  String id=param(e,"id");Map<String,String>transaction=getById("fee_transactions",id);if(transaction==null){send(e,404,obj(m("error","Receipt not found")));return;}
  boolean manager=Set.of("ADMIN","HOSTEL_ADMIN","HOSTEL_WARDEN").contains(user.get("role"));
  if(!manager&&!user.get("username").equals(transaction.get("username"))){send(e,403,obj(m("error","You cannot access another student's receipt")));return;}
  if(!"PAID".equals(transaction.get("status"))){send(e,409,obj(m("error","A receipt is available only after verified payment")));return;}
  String stuName=transaction.getOrDefault("student_name",transaction.get("username"));
  String regNo="";
  for(var s:tables.getOrDefault("students",List.of()))if(transaction.get("username").equalsIgnoreCase(s.getOrDefault("username",""))||stuName.equalsIgnoreCase(s.get("name"))){stuName=s.get("name");regNo=s.getOrDefault("register_number","");break;}
  List<String>lines=new ArrayList<>(List.of("SMART CAMPUS 360 - VERIFIED PAYMENT RECEIPT","Receipt ID: "+transaction.getOrDefault("receipt_id",transaction.get("id")),"Transaction ID: "+transaction.get("id"),"Category: "+transaction.get("fee_type")+" FEES ("+transaction.getOrDefault("fee_category","Fee")+")","Student: "+stuName+(regNo.isBlank()?"":" ("+regNo+")"),"Account: "+transaction.get("username"),"Amount Paid: INR "+transaction.get("amount_rupees"),"Payment Method: "+transaction.getOrDefault("payment_method","Gateway"),"Status: "+transaction.get("status"),"Payment Date: "+transaction.getOrDefault("paid_at",transaction.getOrDefault("created_at","")),"Gateway Ref: "+transaction.getOrDefault("payment_id",""),"Verified By: "+transaction.getOrDefault("verified_by","GATEWAY")));
  sendPdf(e,receiptPdf(lines),"fee-receipt-"+transaction.get("id")+".pdf");
 }
 static byte[] receiptPdf(List<String>lines)throws IOException{StringBuilder content=new StringBuilder("BT /F1 12 Tf 50 780 Td ");for(int i=0;i<lines.size();i++){if(i>0)content.append("0 -24 Td ");content.append('(').append(pdfEscape(lines.get(i))).append(") Tj ");}content.append("ET");String stream=content.toString();List<String>objects=List.of("<< /Type /Catalog /Pages 2 0 R >>","<< /Type /Pages /Kids [3 0 R] /Count 1 >>","<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>","<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>","<< /Length "+stream.getBytes(StandardCharsets.US_ASCII).length+" >>\nstream\n"+stream+"\nendstream");ByteArrayOutputStream out=new ByteArrayOutputStream();out.write("%PDF-1.4\n".getBytes(StandardCharsets.US_ASCII));List<Integer>offsets=new ArrayList<>();for(int i=0;i<objects.size();i++){offsets.add(out.size());out.write((i+1+" 0 obj\n"+objects.get(i)+"\nendobj\n").getBytes(StandardCharsets.US_ASCII));}int xref=out.size();out.write(("xref\n0 "+(objects.size()+1)+"\n0000000000 65535 f \n").getBytes(StandardCharsets.US_ASCII));for(int offset:offsets)out.write(String.format(Locale.ROOT,"%010d 00000 n \n",offset).getBytes(StandardCharsets.US_ASCII));out.write(("trailer\n<< /Size "+(objects.size()+1)+" /Root 1 0 R >>\nstartxref\n"+xref+"\n%%EOF").getBytes(StandardCharsets.US_ASCII));return out.toByteArray();}
 static String pdfEscape(String text){return text.replace("\\","\\\\").replace("(","\\(").replace(")","\\)").replaceAll("[^\\x20-\\x7E]","?");}
 static void feeReport(HttpExchange e,String type)throws Exception{if(!Set.of("COLLEGE","HOSTEL").contains(type)){send(e,400,obj(m("error","Select a fee report type")));return;}StringBuilder csv=new StringBuilder("fee_type,username,status,total,paid,pending,due_date,transaction_id,payment_id\n");for(var account:tables.getOrDefault("users",List.of()))if(("COLLEGE".equals(type)&&"STUDENT".equals(account.get("role")))||("HOSTEL".equals(type)&&"HOSTEL_STUDENT".equals(account.get("role")))){Map<String,String>principal=m("username",account.get("username"),"name",account.get("name"),"role",account.get("role"));String summary=feeSummaryJson(type,principal);csv.append(csvCell(type)).append(',').append(csvCell(account.get("username"))).append(',').append(csvCell(val(summary,"status"))).append(',').append(csvCell(val(summary,"total"))).append(',').append(csvCell(val(summary,"paid"))).append(',').append(csvCell(val(summary,"pending"))).append(',').append(csvCell(val(summary,"due_date"))).append(",,\n");}for(var transaction:tables.getOrDefault("fee_transactions",List.of()))if(type.equals(transaction.get("fee_type")))csv.append(csvCell(type)).append(',').append(csvCell(transaction.get("username"))).append(',').append(csvCell(transaction.get("status"))).append(',').append(csvCell("")).append(',').append(csvCell("")).append(',').append(csvCell("")).append(',').append(csvCell("")).append(',').append(csvCell(transaction.get("id"))).append(',').append(csvCell(transaction.getOrDefault("payment_id",""))).append('\n');byte[]bytes=csv.toString().getBytes(StandardCharsets.UTF_8);e.getResponseHeaders().set("Content-Type","text/csv; charset=utf-8");e.getResponseHeaders().set("Content-Disposition","attachment; filename=\""+type.toLowerCase(Locale.ROOT)+"-fee-report.csv\"");e.sendResponseHeaders(200,bytes.length);try(OutputStream out=e.getResponseBody()){out.write(bytes);}}
 static String csvCell(String value){return "\""+(value==null?"":value.replace("\"","\"\""))+"\"";}
 static void sendPdf(HttpExchange e,byte[]bytes,String filename)throws IOException{e.getResponseHeaders().set("Content-Type","application/pdf");e.getResponseHeaders().set("Content-Disposition","attachment; filename=\""+filename+"\"");e.sendResponseHeaders(200,bytes.length);try(OutputStream out=e.getResponseBody()){out.write(bytes);}}
 static String val(String j,String k){return JsonUtil.val(j,k);}
 static String param(HttpExchange e,String k){String q=e.getRequestURI().getRawQuery();if(q==null)return"";for(String s:q.split("&")){String[]a=s.split("=",2);if(a.length==2&&URLDecoder.decode(a[0],StandardCharsets.UTF_8).equals(k))return URLDecoder.decode(a[1],StandardCharsets.UTF_8);}return"";}
 static String read(HttpExchange e)throws IOException{return new String(e.getRequestBody().readAllBytes(),StandardCharsets.UTF_8);}
 static String obj(Map<String,String>r){StringBuilder b=new StringBuilder("{");boolean f=true;for(var e:r.entrySet()){if(!f)b.append(',');f=false;b.append('"').append(esc(e.getKey())).append("\":");String v=e.getValue()==null?"":e.getValue();if(v.equals("true")||v.equals("false")||v.matches("-?\\d+"))b.append(v);else b.append('"').append(esc(v)).append('"');}return b.append('}').toString();}
 static String obj2(String...x){StringBuilder b=new StringBuilder("{");for(int i=0;i<x.length;i+=2){if(i>0)b.append(',');String value=x[i+1]==null?"":x[i+1];boolean raw=value.matches("-?\\d+")||value.equals("true")||value.equals("false")||value.equals("null")||value.startsWith("[")||value.startsWith("{");b.append('"').append(esc(x[i])).append("\":").append(raw?value:"\""+esc(value)+"\"");}return b.append('}').toString();}
 static String array(List<Map<String,String>>a){StringBuilder b=new StringBuilder("[");boolean f=true;for(var r:a){if(!f)b.append(',');f=false;b.append(obj(r));}return b.append(']').toString();}
 static String esc(String s){return JsonUtil.escape(s);}
 static void send(HttpExchange e,int c,String b)throws IOException{byte[]x=b.getBytes(StandardCharsets.UTF_8);e.getResponseHeaders().set("Content-Type","application/json; charset=utf-8");if("HEAD".equalsIgnoreCase(e.getRequestMethod())){e.sendResponseHeaders(c,-1);e.close();return;}e.sendResponseHeaders(c,x.length);try(OutputStream o=e.getResponseBody()){o.write(x);}}
 static void file(HttpExchange e,String f,String type)throws IOException{Path p=Paths.get(f);if(!Files.exists(p)){send(e,404,"missing file");return;}byte[]x=Files.readAllBytes(p);e.getResponseHeaders().set("Content-Type",type);if("HEAD".equalsIgnoreCase(e.getRequestMethod())){e.sendResponseHeaders(200,-1);e.close();return;}e.sendResponseHeaders(200,x.length);try(OutputStream o=e.getResponseBody()){o.write(x);}}
 static String mime(String p){if(p.endsWith(".css"))return"text/css";if(p.endsWith(".js"))return"application/javascript";if(p.endsWith(".jpg")||p.endsWith(".jpeg"))return"image/jpeg";if(p.endsWith(".png"))return"image/png";if(p.endsWith(".svg"))return"image/svg+xml";if(p.endsWith(".webp"))return"image/webp";return"text/plain";}
}
