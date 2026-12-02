import javax.swing.*;
import java.awt.*;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/** Java Swing desktop client for Smart Campus 360. Connects to the shared Java backend. */
public class SmartCampusAdminDesktop {
    private static final Color MAROON = new Color(91, 18, 43);
    private static final Color GOLD = new Color(202, 164, 85);
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
    private JFrame frame; private JTextArea output; private JTextField baseUrl; private String username="admin",sessionToken="";

    public static void main(String[] args) { SwingUtilities.invokeLater(() -> new SmartCampusAdminDesktop().showLogin()); }

    private void showLogin() {
        frame = new JFrame("SMART CAMPUS 360 — Desktop Admin"); frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(680, 480); frame.setLocationRelativeTo(null);
        JPanel p = new JPanel(new GridBagLayout()); p.setBackground(MAROON); GridBagConstraints c=new GridBagConstraints(); c.insets=new Insets(8,12,8,12); c.fill=GridBagConstraints.HORIZONTAL;
        JLabel title=new JLabel("SMART CAMPUS 360",SwingConstants.CENTER); title.setForeground(GOLD); title.setFont(new Font("SansSerif",Font.BOLD,25)); c.gridx=0;c.gridy=0;c.gridwidth=2;p.add(title,c);
        JTextField user=new JTextField("admin"), pass=new JPasswordField("admin"); baseUrl=new JTextField("http://localhost:8080");
        addField(p,c,1,"Backend URL",baseUrl); addField(p,c,2,"Username",user); addField(p,c,3,"Password",pass);
        JButton login=new JButton("Sign in"); login.addActionListener(e->{try{username=user.getText().trim();String res=request("POST","/api/login",json("username",username,"password",pass.getText(),"role","ADMIN"));if(!res.contains("\"ok\":true"))throw new RuntimeException("Login failed: "+res);var matcher=java.util.regex.Pattern.compile("\"token\":\"([^\"]+)\"").matcher(res);if(!matcher.find())throw new RuntimeException("Login response did not contain a session token");sessionToken=matcher.group(1);showDashboard();}catch(Exception ex){error(ex);}}); c.gridy=4;c.gridx=0;c.gridwidth=2;p.add(login,c);
        JLabel demo=new JLabel("Demo: admin/admin · faculty/faculty · student/student",SwingConstants.CENTER);demo.setForeground(Color.WHITE);c.gridy=5;p.add(demo,c);
        frame.setContentPane(p);frame.setVisible(true);
    }
    private void addField(JPanel p,GridBagConstraints c,int row,String label,JTextField field){c.gridy=row;c.gridx=0;c.gridwidth=1;JLabel l=new JLabel(label);l.setForeground(Color.WHITE);p.add(l,c);c.gridx=1;p.add(field,c);}
    private void showDashboard(){
        frame.getContentPane().removeAll(); frame.setLayout(new BorderLayout());
        JPanel top=new JPanel(new BorderLayout());top.setBackground(MAROON);JLabel t=new JLabel("  SMART CAMPUS 360  |  ADMIN COMMAND CENTER");t.setForeground(GOLD);t.setFont(new Font("SansSerif",Font.BOLD,18));top.add(t,BorderLayout.CENTER);JButton logout=new JButton("Logout");logout.addActionListener(e->{try{request("POST","/api/logout",null);}catch(Exception ex){error(ex);}finally{sessionToken="";showLogin();}});top.add(logout,BorderLayout.EAST);frame.add(top,BorderLayout.NORTH);
        JPanel nav=new JPanel(new GridLayout(0,1,5,5));nav.setBorder(BorderFactory.createEmptyBorder(10,10,10,10));nav.setPreferredSize(new Dimension(190,0));
        Map<String,Runnable> actions=new LinkedHashMap<>();
        actions.put("Overview",()->load("/api/dashboard?role=ADMIN")); actions.put("Students",()->load("/api/data?table=students"));actions.put("Faculty",()->load("/api/data?table=faculty"));actions.put("Courses",()->load("/api/data?table=courses"));actions.put("Attendance",()->load("/api/data?table=attendance"));actions.put("Assignments",()->load("/api/data?table=assignments"));actions.put("Library",()->load("/api/data?table=books"));actions.put("Notes",()->load("/api/data?table=notes"));actions.put("Resources",()->load("/api/data?table=resources"));actions.put("Bookings",()->load("/api/data?table=bookings"));actions.put("Digital Twin",()->load("/api/digital-twin"));actions.put("What-If Simulator",()->load("/api/whatif?resource=Computer%20Lab%201&date=2026-10-01"));actions.put("Skill Matching",()->load("/api/skills?student=Aditya%20Verma"));actions.put("Campus Pulse",()->load("/api/pulse"));actions.put("Transport",()->load("/api/transport"));actions.put("Maintenance",()->load("/api/maintenance"));actions.put("Lost & Found",()->load("/api/lostfound"));actions.put("Emergency Mode",()->load("/api/emergency"));actions.put("Campus Copilot",()->load("/api/copilot?q=Which%20rooms%20are%20available"));actions.put("Navigation map",()->load("/api/navigation/destinations"));
        actions.forEach((name,run)->{JButton b=new JButton(name);b.addActionListener(e->run.run());nav.add(b);});
        output=new JTextArea();output.setEditable(false);output.setFont(new Font(Font.MONOSPACED,Font.PLAIN,13));output.setText("Connected to shared Smart Campus 360 backend.\nChoose a module from the left.");
        JPanel tools=new JPanel(new FlowLayout(FlowLayout.LEFT));JButton addStudent=new JButton("Add student");addStudent.addActionListener(e->addStudent());JButton refresh=new JButton("Refresh overview");refresh.addActionListener(e->load("/api/dashboard?role=ADMIN"));tools.add(addStudent);tools.add(refresh);
        frame.add(nav,BorderLayout.WEST);JPanel center=new JPanel(new BorderLayout());center.add(tools,BorderLayout.NORTH);center.add(new JScrollPane(output),BorderLayout.CENTER);frame.add(center,BorderLayout.CENTER);
        frame.setSize(1180, 780); frame.setLocationRelativeTo(null); frame.revalidate();frame.repaint();load("/api/dashboard?role=ADMIN");
    }
    private void addStudent(){String name=JOptionPane.showInputDialog(frame,"Student full name:");if(name==null||name.isBlank())return;String email=JOptionPane.showInputDialog(frame,"Email:");try{request("POST","/api/add",json("table","students","name",name,"email",email==null?"":email,"course","CS-DS","year","1","skills","Java"));load("/api/data?table=students");}catch(Exception ex){error(ex);}}
    private void load(String path){try{output.setText(prettyJson(request("GET",path,null))); output.setCaretPosition(0);}catch(Exception ex){error(ex);}}
    private String prettyJson(String input){
        StringBuilder out=new StringBuilder(); int indent=0; boolean inString=false, escaped=false;
        for(int i=0;i<input.length();i++){char ch=input.charAt(i);
            if(inString){out.append(ch);if(escaped)escaped=false;else if(ch=='\\')escaped=true;else if(ch=='"')inString=false;continue;}
            if(ch=='"'){inString=true;out.append(ch);} else if(ch=='{'||ch=='['){out.append(ch);if(i+1<input.length()&&input.charAt(i+1)!=(ch=='{'?'}':']')){indent++;out.append('\n').append("  ".repeat(indent));}}
            else if(ch=='}'||ch==']'){if(i>0&&input.charAt(i-1)!=(ch=='}'?'{' :'[')){indent=Math.max(0,indent-1);out.append('\n').append("  ".repeat(indent));}out.append(ch);}
            else if(ch==',')out.append(ch).append('\n').append("  ".repeat(indent)); else if(ch==':')out.append(": "); else if(!Character.isWhitespace(ch))out.append(ch);
        } return out.toString();
    }
    private String request(String method,String path,String body)throws Exception{String base=baseUrl.getText().trim().replaceAll("/$","");HttpRequest.Builder b=HttpRequest.newBuilder(URI.create(base+path)).timeout(Duration.ofSeconds(12));if(!sessionToken.isBlank())b.header("Authorization","Bearer "+sessionToken);if(body!=null)b.header("Content-Type","application/json");b.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(body,StandardCharsets.UTF_8));HttpResponse<String>r=client.send(b.build(),HttpResponse.BodyHandlers.ofString());if(r.statusCode()>=400)throw new RuntimeException("HTTP "+r.statusCode()+": "+r.body());return r.body();}
    private String json(String...kv){StringBuilder s=new StringBuilder("{");for(int i=0;i<kv.length;i+=2){if(i>0)s.append(',');s.append('"').append(esc(kv[i])).append("\":\"").append(esc(kv[i+1])).append('"');}return s.append('}').toString();}
    private String esc(String s){return s.replace("\\","\\\\").replace("\"","\\\"");}
    private void error(Exception e){JOptionPane.showMessageDialog(frame,e.getMessage()+"\nStart the backend first using run.bat.","Smart Campus 360",JOptionPane.ERROR_MESSAGE);}
}
