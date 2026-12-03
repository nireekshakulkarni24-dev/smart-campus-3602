package com.smartcampus.mobile;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Database-connected mobile screens for Smart Campus 360:
 * Registration, Password Reset, Profile & Address, Timetable, Hackathons,
 * Examinations, Quizzes, Health Desk, Hostel Portals, and Interactive Campus Map.
 */
public final class MobileModules {
    private MobileModules() {}

    public static Dialog createDialog(Activity act, LinearLayout body) {
        Dialog dialog = new Dialog(act);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
        ScrollView sv = new ScrollView(act);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setBackground(UIHelper.shapeDrawable(act, MuiTheme.Palette.GLASS_LIGHT_STRONG, MuiTheme.Palette.GLASS_BORDER_LIGHT, MuiTheme.Shape.RADIUS_XL, 1));
        int p = UIHelper.dp(act, 20);
        body.setPadding(p, p, p, p);
        sv.addView(body);
        dialog.setContentView(sv);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        return dialog;
    }

    public static void showRegisterDialog(Activity act, ApiClient api, EditText loginUserField) {
        LinearLayout body = new LinearLayout(act);
        Dialog dialog = createDialog(act, body);
        body.addView(UIHelper.createTitle(act, "Create Student Account", 19));
        TextView sub = UIHelper.createSubtitle(act, "Register with your university details", 12);
        sub.setPadding(0, UIHelper.dp(act, 2), 0, UIHelper.dp(act, 12));
        body.addView(sub);

        EditText nameF = UIHelper.createInputField(act, "Full name", false);
        EditText userF = UIHelper.createInputField(act, "Username (3+ chars)", false);
        EditText emailF = UIHelper.createInputField(act, "University email", false);
        EditText regF = UIHelper.createInputField(act, "Register number (optional)", false);
        EditText courseF = UIHelper.createInputField(act, "Course (CS-DS, CS, AI-DS)", false);
        courseF.setText("CS-DS");
        EditText semF = UIHelper.createInputField(act, "Semester (1-8)", false);
        semF.setText("1");
        EditText phoneF = UIHelper.createInputField(act, "Phone number", false);
        EditText addrF = UIHelper.createInputField(act, "Residential address", false);
        EditText passF = UIHelper.createInputField(act, "Password (6+ chars)", true);

        UIHelper.addLabeledInput(act, body, "Full Name", nameF);
        UIHelper.addLabeledInput(act, body, "Username", userF);
        UIHelper.addLabeledInput(act, body, "Email", emailF);
        UIHelper.addLabeledInput(act, body, "Register Number", regF);
        UIHelper.addLabeledInput(act, body, "Course", courseF);
        UIHelper.addLabeledInput(act, body, "Semester", semF);
        UIHelper.addLabeledInput(act, body, "Phone", phoneF);
        UIHelper.addLabeledInput(act, body, "Address", addrF);
        UIHelper.addLabeledInput(act, body, "Password", passF);

        Button submit = UIHelper.createPrimaryButton(act, "Create Account", MuiTheme.Palette.BLUE_MAIN);
        submit.setOnClickListener(v -> {
            submit.setEnabled(false);
            submit.setText("Creating...");
            try {
                JSONObject req = new JSONObject();
                req.put("name", nameF.getText().toString().trim());
                req.put("username", userF.getText().toString().trim());
                req.put("email", emailF.getText().toString().trim());
                req.put("register_number", regF.getText().toString().trim());
                req.put("course", courseF.getText().toString().trim());
                req.put("semester", semF.getText().toString().trim());
                req.put("phone", phoneF.getText().toString().trim());
                req.put("address", addrF.getText().toString().trim());
                req.put("password", passF.getText().toString());
                api.post("/api/register", req.toString(), new ApiClient.Callback() {
                    @Override public void onSuccess(String response) {
                        dialog.dismiss();
                        if (loginUserField != null) loginUserField.setText(userF.getText().toString().trim());
                        Toast.makeText(act, "Account created. You can now sign in.", Toast.LENGTH_LONG).show();
                    }
                    @Override public void onError(String error) {
                        submit.setEnabled(true);
                        submit.setText("Create Account");
                        Toast.makeText(act, error, Toast.LENGTH_LONG).show();
                    }
                });
            } catch (Exception e) {
                submit.setEnabled(true);
                submit.setText("Create Account");
            }
        });
        body.addView(submit);
        dialog.show();
    }

    public static void showForgotPasswordDialog(Activity act, ApiClient api) {
        LinearLayout body = new LinearLayout(act);
        Dialog dialog = createDialog(act, body);
        body.addView(UIHelper.createTitle(act, "Reset Password", 19));
        TextView sub = UIHelper.createSubtitle(act, "Verify with your registered email or register number", 12);
        sub.setPadding(0, UIHelper.dp(act, 2), 0, UIHelper.dp(act, 12));
        body.addView(sub);

        EditText userF = UIHelper.createInputField(act, "Username", false);
        EditText emailF = UIHelper.createInputField(act, "Registered Email", false);
        EditText regF = UIHelper.createInputField(act, "Register Number (optional)", false);
        EditText newPassF = UIHelper.createInputField(act, "New Password (6+ chars)", true);
        UIHelper.addLabeledInput(act, body, "Username", userF);
        UIHelper.addLabeledInput(act, body, "Email", emailF);
        UIHelper.addLabeledInput(act, body, "Register Number", regF);
        UIHelper.addLabeledInput(act, body, "New Password", newPassF);

        Button btn = UIHelper.createPrimaryButton(act, "Reset Password", MuiTheme.Palette.BLUE_MAIN);
        btn.setOnClickListener(v -> {
            btn.setEnabled(false);
            try {
                JSONObject req = new JSONObject();
                req.put("username", userF.getText().toString().trim());
                req.put("email", emailF.getText().toString().trim());
                req.put("register_number", regF.getText().toString().trim());
                req.put("new_password", newPassF.getText().toString());
                api.post("/api/password-reset", req.toString(), new ApiClient.Callback() {
                    @Override public void onSuccess(String res) {
                        dialog.dismiss();
                        Toast.makeText(act, "Password updated successfully.", Toast.LENGTH_LONG).show();
                    }
                    @Override public void onError(String err) {
                        btn.setEnabled(true);
                        Toast.makeText(act, err, Toast.LENGTH_LONG).show();
                    }
                });
            } catch (Exception e) { btn.setEnabled(true); }
        });
        body.addView(btn);
        dialog.show();
    }

    public static void showFullProfileDialog(Activity act, ApiClient api, String name, String username, Runnable onSaved) {
        LinearLayout body = new LinearLayout(act);
        Dialog dialog = createDialog(act, body);
        body.addView(UIHelper.createTitle(act, "Edit Profile & Address", 19));
        TextView infoTv = UIHelper.createSubtitle(act, "Loading profile from database...", 12);
        infoTv.setPadding(0, UIHelper.dp(act, 2), 0, UIHelper.dp(act, 10));
        body.addView(infoTv);

        EditText nameF = UIHelper.createInputField(act, "Full name", false);
        EditText emailF = UIHelper.createInputField(act, "Email", false);
        EditText phoneF = UIHelper.createInputField(act, "Phone number", false);
        EditText deptF = UIHelper.createInputField(act, "Department", false);
        EditText semF = UIHelper.createInputField(act, "Semester", false);
        EditText addrF = UIHelper.createInputField(act, "Street / Area Address", false);
        EditText cityF = UIHelper.createInputField(act, "City", false);
        EditText pinF = UIHelper.createInputField(act, "PIN Code", false);
        EditText skillsF = UIHelper.createInputField(act, "Skills", false);
        EditText lnF = UIHelper.createInputField(act, "LinkedIn URL", false);
        EditText ghF = UIHelper.createInputField(act, "GitHub URL", false);

        UIHelper.addLabeledInput(act, body, "Full Name", nameF);
        UIHelper.addLabeledInput(act, body, "Email", emailF);
        UIHelper.addLabeledInput(act, body, "Phone", phoneF);
        UIHelper.addLabeledInput(act, body, "Department", deptF);
        UIHelper.addLabeledInput(act, body, "Semester", semF);
        UIHelper.addLabeledInput(act, body, "Address", addrF);
        UIHelper.addLabeledInput(act, body, "City", cityF);
        UIHelper.addLabeledInput(act, body, "PIN Code", pinF);
        UIHelper.addLabeledInput(act, body, "Skills", skillsF);
        UIHelper.addLabeledInput(act, body, "LinkedIn", lnF);
        UIHelper.addLabeledInput(act, body, "GitHub", ghF);

        nameF.setText(name);
        api.get("/api/profile", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONObject p = new JSONObject(res);
                    infoTv.setText("Reg No: " + p.optString("register_number", "N/A") + " · @" + p.optString("username", username));
                    nameF.setText(p.optString("name", name));
                    emailF.setText(p.optString("email", ""));
                    phoneF.setText(p.optString("phone", ""));
                    deptF.setText(p.optString("department", p.optString("course", "")));
                    semF.setText(p.optString("semester", ""));
                    addrF.setText(p.optString("address", ""));
                    cityF.setText(p.optString("city", ""));
                    pinF.setText(p.optString("pincode", ""));
                    skillsF.setText(p.optString("skills", ""));
                    lnF.setText(p.optString("linkedin", ""));
                    ghF.setText(p.optString("github", ""));
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {
                infoTv.setText("Could not load existing profile: " + err);
            }
        });

        Button saveBtn = UIHelper.createPrimaryButton(act, "Save Profile & Address", MuiTheme.Palette.BLUE_MAIN);
        saveBtn.setOnClickListener(v -> {
            saveBtn.setEnabled(false);
            saveBtn.setText("Saving...");
            try {
                JSONObject req = new JSONObject();
                req.put("name", nameF.getText().toString().trim());
                req.put("email", emailF.getText().toString().trim());
                req.put("phone", phoneF.getText().toString().trim());
                req.put("department", deptF.getText().toString().trim());
                req.put("semester", semF.getText().toString().trim());
                req.put("address", addrF.getText().toString().trim());
                req.put("city", cityF.getText().toString().trim());
                req.put("pincode", pinF.getText().toString().trim());
                req.put("skills", skillsF.getText().toString().trim());
                req.put("linkedin", lnF.getText().toString().trim());
                req.put("github", ghF.getText().toString().trim());
                api.post("/api/profile/update", req.toString(), new ApiClient.Callback() {
                    @Override public void onSuccess(String res) {
                        dialog.dismiss();
                        Toast.makeText(act, "Profile & address saved to database", Toast.LENGTH_SHORT).show();
                        if (onSaved != null) onSaved.run();
                    }
                    @Override public void onError(String err) {
                        saveBtn.setEnabled(true);
                        saveBtn.setText("Save Profile & Address");
                        Toast.makeText(act, "Save failed: " + err, Toast.LENGTH_LONG).show();
                    }
                });
            } catch (Exception e) { saveBtn.setEnabled(true); }
        });
        body.addView(saveBtn);
        dialog.show();
    }

    public static void renderTimetable(Activity act, ApiClient api, LinearLayout container) {
        LinearLayout loading = UIHelper.createCard(act);
        loading.addView(UIHelper.createSubtitle(act, "Loading timetable from database...", 13));
        container.addView(loading);
        api.get("/api/timetable", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                container.removeView(loading);
                try {
                    JSONArray arr = new JSONArray(res);
                    if (arr.length() == 0) {
                        LinearLayout empty = UIHelper.createCard(act);
                        empty.addView(UIHelper.createSubtitle(act, "No timetable slots scheduled yet.", 13));
                        container.addView(empty);
                        return;
                    }
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject s = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(act);
                        card.addView(UIHelper.createBadge(act, s.optString("day", "") + " · " + s.optString("start_time", "") + "–" + s.optString("end_time", ""), UIHelper.BadgeTone.BLUE));
                        TextView t = UIHelper.createTitle(act, s.optString("course_code", "") + " · " + s.optString("course_name", ""), 15);
                        t.setPadding(0, UIHelper.dp(act, 6), 0, UIHelper.dp(act, 2));
                        card.addView(t);
                        card.addView(UIHelper.createSubtitle(act, s.optString("room", "") + " · " + s.optString("faculty", ""), 12));
                        container.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {
                loading.removeAllViews();
                loading.addView(UIHelper.createSubtitle(act, "Failed to load timetable: " + err, 13));
            }
        });
    }

    public static void renderHackathons(Activity act, ApiClient api, LinearLayout container, String role, Runnable reload) {
        if ("STUDENT".equals(role)) {
            Button submitBtn = UIHelper.createPrimaryButton(act, "Submit Hackathon Credit Request", MuiTheme.Palette.BLUE_MAIN);
            submitBtn.setOnClickListener(v -> {
                LinearLayout body = new LinearLayout(act);
                Dialog dialog = createDialog(act, body);
                body.addView(UIHelper.createTitle(act, "Hackathon Attendance Credit", 18));
                EditText titleF = UIHelper.createInputField(act, "Hackathon title", false);
                EditText orgF = UIHelper.createInputField(act, "Organizer", false);
                EditText dateF = UIHelper.createInputField(act, "Date (YYYY-MM-DD)", false);
                EditText courseF = UIHelper.createInputField(act, "Course code (e.g. CS301)", false);
                courseF.setText("CS301");
                EditText creditsF = UIHelper.createInputField(act, "Credits (1-5)", false);
                creditsF.setText("2");
                EditText proofF = UIHelper.createInputField(act, "Certificate / proof details", false);
                UIHelper.addLabeledInput(act, body, "Event Title", titleF);
                UIHelper.addLabeledInput(act, body, "Organizer", orgF);
                UIHelper.addLabeledInput(act, body, "Event Date", dateF);
                UIHelper.addLabeledInput(act, body, "Course", courseF);
                UIHelper.addLabeledInput(act, body, "Credits", creditsF);
                UIHelper.addLabeledInput(act, body, "Proof", proofF);
                Button send = UIHelper.createPrimaryButton(act, "Submit for Approval", MuiTheme.Palette.BLUE_MAIN);
                send.setOnClickListener(x -> {
                    try {
                        JSONObject req = new JSONObject();
                        req.put("event_title", titleF.getText().toString().trim());
                        req.put("organizer", orgF.getText().toString().trim());
                        req.put("event_date", dateF.getText().toString().trim());
                        req.put("course", courseF.getText().toString().trim());
                        req.put("credits_requested", creditsF.getText().toString().trim());
                        req.put("proof_note", proofF.getText().toString().trim());
                        api.post("/api/hackathons", req.toString(), new ApiClient.Callback() {
                            @Override public void onSuccess(String r) { dialog.dismiss(); Toast.makeText(act, "Submitted for verification", Toast.LENGTH_SHORT).show(); reload.run(); }
                            @Override public void onError(String e) { Toast.makeText(act, e, Toast.LENGTH_LONG).show(); }
                        });
                    } catch (Exception ignored) {}
                });
                body.addView(send);
                dialog.show();
            });
            container.addView(submitBtn);
        }

        api.get("/api/hackathons", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject h = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(act);
                        String st = h.optString("status", "PENDING");
                        card.addView(UIHelper.createBadge(act, st, "APPROVED".equals(st) ? UIHelper.BadgeTone.SUCCESS : "REJECTED".equals(st) ? UIHelper.BadgeTone.ERROR : UIHelper.BadgeTone.WARNING));
                        TextView t = UIHelper.createTitle(act, h.optString("event_title", "Hackathon"), 15);
                        t.setPadding(0, UIHelper.dp(act, 6), 0, UIHelper.dp(act, 2));
                        card.addView(t);
                        card.addView(UIHelper.createSubtitle(act, h.optString("student_name", "") + " · " + h.optString("course", "") + " · " + h.optString("credits_requested", "1") + " credit(s)", 12));
                        if (("FACULTY".equals(role) || "ADMIN".equals(role)) && "PENDING".equals(st)) {
                            Button appBtn = UIHelper.createPrimaryButton(act, "Approve & Credit Attendance", MuiTheme.Palette.BLUE_MAIN);
                            appBtn.setOnClickListener(v -> {
                                try {
                                    JSONObject r = new JSONObject();
                                    r.put("id", h.optString("id"));
                                    r.put("decision", "APPROVED");
                                    r.put("review_note", "Approved from mobile app");
                                    api.post("/api/hackathons/review", r.toString(), new ApiClient.Callback() {
                                        @Override public void onSuccess(String ok) { Toast.makeText(act, "Approved and attendance credited", Toast.LENGTH_SHORT).show(); reload.run(); }
                                        @Override public void onError(String err) { Toast.makeText(act, err, Toast.LENGTH_LONG).show(); }
                                    });
                                } catch (Exception ignored) {}
                            });
                            card.addView(appBtn);
                        }
                        container.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
    }

    public static void renderExams(Activity act, ApiClient api, LinearLayout container) {
        api.get("/api/exams", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    container.addView(UIHelper.createTitle(act, "Exam Timetable", 16));
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject ex = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(act);
                        boolean pub = "true".equalsIgnoreCase(ex.optString("results_published"));
                        card.addView(UIHelper.createBadge(act, pub ? "RESULTS PUBLISHED" : ex.optString("status", "SCHEDULED"), pub));
                        TextView t = UIHelper.createTitle(act, ex.optString("course_code", "") + " · " + ex.optString("course_name", ""), 15);
                        t.setPadding(0, UIHelper.dp(act, 6), 0, UIHelper.dp(act, 2));
                        card.addView(t);
                        card.addView(UIHelper.createSubtitle(act, ex.optString("exam_date", "") + " (" + ex.optString("start_time", "") + "–" + ex.optString("end_time", "") + ") · " + ex.optString("room", ""), 12));
                        container.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
        api.get("/api/exams/seating", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    if (arr.length() > 0) container.addView(UIHelper.createTitle(act, "Hall Seating", 16));
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject s = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(act);
                        card.addView(UIHelper.createTitle(act, s.optString("course_code", "") + " · Seat " + s.optString("seat_number", ""), 15));
                        card.addView(UIHelper.createSubtitle(act, s.optString("room", "") + " · " + s.optString("exam_date", "") + " · " + s.optString("student_name", ""), 12));
                        container.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
        api.get("/api/exams/results", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    container.addView(UIHelper.createTitle(act, "Published Results", 16));
                    if (arr.length() == 0) {
                        LinearLayout empty = UIHelper.createCard(act);
                        empty.addView(UIHelper.createSubtitle(act, "No published results available yet.", 13));
                        container.addView(empty);
                        return;
                    }
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject r = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(act);
                        boolean pass = "PASS".equalsIgnoreCase(r.optString("result_status"));
                        card.addView(UIHelper.createBadge(act, "Grade " + r.optString("grade", "") + " · " + r.optString("result_status", ""), pass));
                        TextView t = UIHelper.createTitle(act, r.optString("course_code", "") + " · " + r.optString("course_name", ""), 15);
                        t.setPadding(0, UIHelper.dp(act, 6), 0, UIHelper.dp(act, 2));
                        card.addView(t);
                        card.addView(UIHelper.createSubtitle(act, "Marks: " + r.optString("total_marks", "0") + "/" + r.optString("max_marks", "100") + " (" + r.optString("percentage", "0") + "%)", 12));
                        container.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
    }

    public static void renderQuizzes(Activity act, ApiClient api, LinearLayout container, String role, Runnable reload) {
        api.get("/api/quizzes", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject q = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(act);
                        card.addView(UIHelper.createBadge(act, q.optString("course_code", "QUIZ"), UIHelper.BadgeTone.BLUE));
                        TextView t = UIHelper.createTitle(act, q.optString("title", "Quiz"), 15);
                        t.setPadding(0, UIHelper.dp(act, 6), 0, UIHelper.dp(act, 2));
                        card.addView(t);
                        card.addView(UIHelper.createSubtitle(act, q.optString("question_count", "0") + " questions · " + q.optString("duration_minutes", "15") + " min", 12));
                        if ("STUDENT".equals(role) && q.optInt("question_count", 0) > 0) {
                            Button startBtn = UIHelper.createPrimaryButton(act, "Take Quiz", MuiTheme.Palette.BLUE_MAIN);
                            startBtn.setOnClickListener(v -> openQuizDialog(act, api, q.optString("id"), q.optString("title"), reload));
                            card.addView(startBtn);
                        }
                        container.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
        api.get("/api/quizzes/leaderboard", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    if (arr.length() > 0) container.addView(UIHelper.createTitle(act, "Leaderboard", 16));
                    for (int i = 0; i < Math.min(8, arr.length()); i++) {
                        JSONObject l = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(act);
                        card.addView(UIHelper.createTitle(act, "#" + l.optString("rank", "1") + " · " + l.optString("student_name", ""), 14));
                        card.addView(UIHelper.createSubtitle(act, l.optString("quiz_title", "") + " · " + l.optString("percentage", "0") + "% (" + l.optString("score", "0") + "/" + l.optString("total_marks", "0") + ")", 12));
                        container.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
    }

    private static void openQuizDialog(Activity act, ApiClient api, String quizId, String title, Runnable reload) {
        api.get("/api/quizzes/questions?quiz_id=" + quizId, new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray qs = new JSONArray(res);
                    LinearLayout body = new LinearLayout(act);
                    Dialog dialog = createDialog(act, body);
                    body.addView(UIHelper.createTitle(act, title, 18));
                    Map<String, RadioGroup> groups = new LinkedHashMap<>();
                    for (int i = 0; i < qs.length(); i++) {
                        JSONObject q = qs.getJSONObject(i);
                        TextView qt = UIHelper.createTitle(act, "Q" + (i + 1) + ". " + q.optString("question"), 14);
                        qt.setPadding(0, UIHelper.dp(act, 10), 0, UIHelper.dp(act, 4));
                        body.addView(qt);
                        RadioGroup rg = new RadioGroup(act);
                        for (String opt : new String[]{"A", "B", "C", "D"}) {
                            String txt = q.optString("option_" + opt.toLowerCase(Locale.US), "");
                            if (txt.isEmpty()) continue;
                            RadioButton rb = new RadioButton(act);
                            rb.setText(opt + ". " + txt);
                            rb.setTag(opt);
                            rg.addView(rb);
                        }
                        groups.put(q.optString("id"), rg);
                        body.addView(rg);
                    }
                    Button submit = UIHelper.createPrimaryButton(act, "Submit & Grade", MuiTheme.Palette.BLUE_MAIN);
                    submit.setOnClickListener(v -> {
                        try {
                            JSONObject ans = new JSONObject();
                            for (var entry : groups.entrySet()) {
                                int id = entry.getValue().getCheckedRadioButtonId();
                                if (id != -1) {
                                    View rb = entry.getValue().findViewById(id);
                                    if (rb != null && rb.getTag() != null) ans.put(entry.getKey(), rb.getTag().toString());
                                }
                            }
                            JSONObject req = new JSONObject();
                            req.put("quiz_id", quizId);
                            req.put("answers", ans);
                            api.post("/api/quizzes/attempt", req.toString(), new ApiClient.Callback() {
                                @Override public void onSuccess(String r) {
                                    dialog.dismiss();
                                    try {
                                        JSONObject resObj = new JSONObject(r);
                                        Toast.makeText(act, "Score: " + resObj.optString("score") + "/" + resObj.optString("total_marks") + " (" + resObj.optString("percentage") + "%)", Toast.LENGTH_LONG).show();
                                    } catch (Exception ignored) {}
                                    reload.run();
                                }
                                @Override public void onError(String err) { Toast.makeText(act, err, Toast.LENGTH_LONG).show(); }
                            });
                        } catch (Exception ignored) {}
                    });
                    body.addView(submit);
                    dialog.show();
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) { Toast.makeText(act, err, Toast.LENGTH_LONG).show(); }
        });
    }

    public static void renderHealthDesk(Activity act, ApiClient api, LinearLayout container, String role, Runnable reload) {
        api.get("/api/health-desk/slots", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    container.addView(UIHelper.createTitle(act, "Medical Consultation Slots", 16));
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject s = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(act);
                        boolean avail = "AVAILABLE".equalsIgnoreCase(s.optString("status")) && s.optInt("available_count", 0) > 0;
                        card.addView(UIHelper.createBadge(act, s.optString("status", "AVAILABLE") + " (" + s.optString("available_count", "0") + " left)", avail));
                        card.addView(UIHelper.createTitle(act, s.optString("doctor_name", "Doctor"), 15));
                        card.addView(UIHelper.createSubtitle(act, s.optString("specialization", "") + " · " + s.optString("date", "") + " " + s.optString("start_time", "") + "–" + s.optString("end_time", ""), 12));
                        if (avail && ("STUDENT".equals(role) || "HOSTEL_STUDENT".equals(role) || "FACULTY".equals(role))) {
                            Button bookBtn = UIHelper.createPrimaryButton(act, "Book Slot", MuiTheme.Palette.BLUE_MAIN);
                            bookBtn.setOnClickListener(v -> {
                                LinearLayout b = new LinearLayout(act);
                                Dialog d = createDialog(act, b);
                                b.addView(UIHelper.createTitle(act, "Book Health Appointment", 18));
                                EditText reasonF = UIHelper.createInputField(act, "Reason / symptoms", false);
                                UIHelper.addLabeledInput(act, b, "Reason", reasonF);
                                Button go = UIHelper.createPrimaryButton(act, "Confirm Booking", MuiTheme.Palette.BLUE_MAIN);
                                go.setOnClickListener(x -> {
                                    try {
                                        JSONObject req = new JSONObject();
                                        req.put("slot_id", s.optString("id"));
                                        req.put("reason", reasonF.getText().toString().trim());
                                        req.put("urgency", "ROUTINE");
                                        api.post("/api/health-desk/appointments", req.toString(), new ApiClient.Callback() {
                                            @Override public void onSuccess(String ok) { d.dismiss(); Toast.makeText(act, "Appointment booked", Toast.LENGTH_SHORT).show(); reload.run(); }
                                            @Override public void onError(String err) { Toast.makeText(act, err, Toast.LENGTH_LONG).show(); }
                                        });
                                    } catch (Exception ignored) {}
                                });
                                b.addView(go);
                                d.show();
                            });
                            card.addView(bookBtn);
                        }
                        container.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
        api.get("/api/health-desk/appointments", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    if (arr.length() > 0) container.addView(UIHelper.createTitle(act, "My Appointments", 16));
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject a = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(act);
                        card.addView(UIHelper.createBadge(act, a.optString("status", "BOOKED"), "COMPLETED".equals(a.optString("status"))));
                        card.addView(UIHelper.createTitle(act, a.optString("doctor_name", "") + " · " + a.optString("date", ""), 14));
                        card.addView(UIHelper.createSubtitle(act, a.optString("patient_name", "") + ": " + a.optString("reason", ""), 12));
                        container.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
    }

    public static void renderHostelPortal(Activity act, ApiClient api, LinearLayout container, String role, Runnable reload) {
        if ("HOSTEL_STUDENT".equals(role)) {
            api.get("/api/hostel/profile", new ApiClient.Callback() {
                @Override public void onSuccess(String res) {
                    try {
                        JSONObject j = new JSONObject(res);
                        JSONObject p = j.optJSONObject("profile");
                        JSONObject a = j.optJSONObject("allocation");
                        LinearLayout card = UIHelper.createCard(act);
                        card.addView(UIHelper.createTitle(act, p != null ? p.optString("name", "Resident") : "Hostel Resident", 16));
                        card.addView(UIHelper.createSubtitle(act, a != null
                                ? a.optString("building") + " · Room " + a.optString("room") + " · Bed " + a.optString("bed")
                                : "Room not allocated yet. Contact warden.", 13));
                        container.addView(card);
                    } catch (Exception ignored) {}
                }
                @Override public void onError(String err) {}
            });
            Button leaveBtn = UIHelper.createPrimaryButton(act, "Apply Leave / Complaint", MuiTheme.Palette.BLUE_MAIN);
            leaveBtn.setOnClickListener(v -> {
                LinearLayout b = new LinearLayout(act);
                Dialog d = createDialog(act, b);
                b.addView(UIHelper.createTitle(act, "Submit Hostel Complaint", 18));
                EditText subj = UIHelper.createInputField(act, "Subject", false);
                EditText desc = UIHelper.createInputField(act, "Description", false);
                UIHelper.addLabeledInput(act, b, "Subject", subj);
                UIHelper.addLabeledInput(act, b, "Description", desc);
                Button go = UIHelper.createPrimaryButton(act, "Submit Complaint", MuiTheme.Palette.BLUE_MAIN);
                go.setOnClickListener(x -> {
                    try {
                        JSONObject req = new JSONObject();
                        req.put("subject", subj.getText().toString().trim());
                        req.put("description", desc.getText().toString().trim());
                        req.put("category", "Maintenance");
                        api.post("/api/hostel/complaints", req.toString(), new ApiClient.Callback() {
                            @Override public void onSuccess(String ok) { d.dismiss(); Toast.makeText(act, "Complaint submitted", Toast.LENGTH_SHORT).show(); reload.run(); }
                            @Override public void onError(String err) { Toast.makeText(act, err, Toast.LENGTH_LONG).show(); }
                        });
                    } catch (Exception ignored) {}
                });
                b.addView(go);
                d.show();
            });
            container.addView(leaveBtn);
        }
        api.get("/api/hostel/rooms", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    container.addView(UIHelper.createTitle(act, "Hostel Rooms & Occupancy", 16));
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject r = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(act);
                        card.addView(UIHelper.createTitle(act, r.optString("building", "") + " · Room " + r.optString("room_number", ""), 14));
                        card.addView(UIHelper.createSubtitle(act, r.optString("available_beds", "0") + " of " + r.optString("capacity", "2") + " beds available · Floor " + r.optString("floor", "1"), 12));
                        container.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
    }

    public static void renderCampusMap(Activity act, ApiClient api, LinearLayout container) {
        LinearLayout routeCard = UIHelper.createCard(act);
        routeCard.addView(UIHelper.createTitle(act, "Campus Navigation & Locations", 16));
        EditText fromF = UIHelper.createInputField(act, "Start code (e.g. gate)", false);
        fromF.setText("gate");
        EditText toF = UIHelper.createInputField(act, "Destination code (e.g. a-1, library, health)", false);
        toF.setText("library");
        CheckBox accCb = new CheckBox(act);
        accCb.setText("Accessible / Lift-only route");
        TextView routeOut = UIHelper.createSubtitle(act, "Tap Get Directions to compute shortest campus path.", 12);
        Button go = UIHelper.createPrimaryButton(act, "Get Directions", MuiTheme.Palette.BLUE_MAIN);
        go.setOnClickListener(v -> {
            try {
                String q = "/api/navigation/route?from=" + URLEncoder.encode(fromF.getText().toString().trim(), "UTF-8")
                        + "&to=" + URLEncoder.encode(toF.getText().toString().trim(), "UTF-8")
                        + "&accessible=" + accCb.isChecked();
                api.get(q, new ApiClient.Callback() {
                    @Override public void onSuccess(String res) {
                        try {
                            JSONObject j = new JSONObject(res);
                            JSONArray steps = j.optJSONArray("steps");
                            StringBuilder sb = new StringBuilder("Distance: " + j.optLong("distance_metres") + " m\n");
                            if (steps != null) {
                                for (int i = 0; i < steps.length(); i++) {
                                    JSONObject s = steps.getJSONObject(i);
                                    sb.append(i + 1).append(". ").append(s.optString("name")).append(" (").append(s.optString("building")).append(")\n");
                                }
                            }
                            routeOut.setText(sb.toString());
                        } catch (Exception ignored) {}
                    }
                    @Override public void onError(String err) { routeOut.setText("Route error: " + err); }
                });
            } catch (Exception ignored) {}
        });
        UIHelper.addLabeledInput(act, routeCard, "From", fromF);
        UIHelper.addLabeledInput(act, routeCard, "To", toF);
        routeCard.addView(accCb);
        routeCard.addView(go);
        routeCard.addView(routeOut);
        container.addView(routeCard);

        api.get("/api/navigation/locations", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject l = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(act);
                        card.addView(UIHelper.createBadge(act, l.optString("type", "FACILITY") + " · " + l.optString("code", ""), UIHelper.BadgeTone.BLUE));
                        card.addView(UIHelper.createTitle(act, l.optString("name", ""), 14));
                        card.addView(UIHelper.createSubtitle(act, l.optString("building", "") + " Floor " + l.optString("floor", "") + " · " + l.optString("description", ""), 12));
                        card.setOnClickListener(v -> toF.setText(l.optString("code", "")));
                        container.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
    }

    public static void renderPlacements(Activity act, ApiClient api, LinearLayout container, String role, Runnable reloader) {
        api.get("/api/placements", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    container.removeAllViews();
                    JSONObject j = new JSONObject(res);
                    JSONArray drives = j.optJSONArray("drives");
                    JSONArray apps = j.optJSONArray("applications");

                    if ("ADMIN".equals(role) || "FACULTY".equals(role)) {
                        LinearLayout formCard = UIHelper.createCard(act);
                        formCard.addView(UIHelper.createTitle(act, "Post Placement / Internship Drive", 15));
                        EditText compF = UIHelper.createInputField(act, "Company Name", false);
                        EditText roleF = UIHelper.createInputField(act, "Job / Intern Title", false);
                        EditText ctcF = UIHelper.createInputField(act, "Package / Stipend", false);
                        UIHelper.addLabeledInput(act, formCard, "Company", compF);
                        UIHelper.addLabeledInput(act, formCard, "Role Title", roleF);
                        UIHelper.addLabeledInput(act, formCard, "Package / Stipend", ctcF);
                        Button postBtn = UIHelper.createPrimaryButton(act, "Publish Drive", MuiTheme.Palette.BLUE_MAIN);
                        postBtn.setOnClickListener(v -> {
                            try {
                                JSONObject req = new JSONObject();
                                req.put("company", compF.getText().toString().trim());
                                req.put("title", roleF.getText().toString().trim());
                                req.put("package_ctc", ctcF.getText().toString().trim());
                                api.post("/api/placements", req.toString(), new ApiClient.Callback() {
                                    @Override public void onSuccess(String r) {
                                        Toast.makeText(act, "Placement drive published", Toast.LENGTH_SHORT).show();
                                        if (reloader != null) reloader.run();
                                    }
                                    @Override public void onError(String err) { Toast.makeText(act, err, Toast.LENGTH_LONG).show(); }
                                });
                            } catch (Exception ignored) {}
                        });
                        formCard.addView(postBtn);
                        container.addView(formCard);
                    }

                    container.addView(UIHelper.createTitle(act, "Campus Placement & Internship Drives", 16));
                    if (drives != null) {
                        for (int i = 0; i < drives.length(); i++) {
                            JSONObject d = drives.getJSONObject(i);
                            String driveId = d.optString("id", "");
                            boolean applied = false;
                            if (apps != null) {
                                for (int k = 0; k < apps.length(); k++) {
                                    if (driveId.equals(apps.getJSONObject(k).optString("drive_id"))) {
                                        applied = true;
                                        break;
                                    }
                                }
                            }
                            LinearLayout card = UIHelper.createCard(act);
                            card.addView(UIHelper.createBadge(act, d.optString("drive_type", "FULL_TIME") + " · " + d.optString("status", "OPEN"), UIHelper.BadgeTone.BLUE));
                            card.addView(UIHelper.createTitle(act, d.optString("company", "") + " — " + d.optString("title", ""), 15));
                            card.addView(UIHelper.createSubtitle(act, d.optString("package_ctc", "") + " · Min CGPA " + d.optString("min_cgpa", "6.0") + " · " + d.optString("location", ""), 12));
                            card.addView(UIHelper.createSubtitle(act, "Deadline: " + d.optString("deadline", "-"), 11));
                            if ("STUDENT".equals(role)) {
                                if (applied) {
                                    card.addView(UIHelper.createBadge(act, "Applied", UIHelper.BadgeTone.SUCCESS));
                                } else {
                                    EditText resF = UIHelper.createInputField(act, "Resume / Portfolio URL (optional)", false);
                                    Button applyBtn = UIHelper.createPrimaryButton(act, "Apply Now", MuiTheme.Palette.BLUE_MAIN);
                                    applyBtn.setOnClickListener(v -> {
                                        try {
                                            JSONObject req = new JSONObject();
                                            req.put("drive_id", driveId);
                                            req.put("resume_link", resF.getText().toString().trim());
                                            req.put("skills_note", "Applied from Android App");
                                            api.post("/api/placements/apply", req.toString(), new ApiClient.Callback() {
                                                @Override public void onSuccess(String r) {
                                                    Toast.makeText(act, "Application submitted", Toast.LENGTH_SHORT).show();
                                                    if (reloader != null) reloader.run();
                                                }
                                                @Override public void onError(String err) { Toast.makeText(act, err, Toast.LENGTH_LONG).show(); }
                                            });
                                        } catch (Exception ignored) {}
                                    });
                                    card.addView(resF);
                                    card.addView(applyBtn);
                                }
                            }
                            container.addView(card);
                        }
                    }

                    if (apps != null && apps.length() > 0) {
                        container.addView(UIHelper.createTitle(act, "Applications (" + apps.length() + ")", 15));
                        for (int i = 0; i < apps.length(); i++) {
                            JSONObject a = apps.getJSONObject(i);
                            LinearLayout card = UIHelper.createCard(act);
                            card.addView(UIHelper.createTitle(act, a.optString("company", "") + " — " + a.optString("title", ""), 14));
                            card.addView(UIHelper.createSubtitle(act, a.optString("student_name", a.optString("username", "")) + " · Status: " + a.optString("status", "APPLIED"), 12));
                            container.addView(card);
                        }
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {
                Toast.makeText(act, err, Toast.LENGTH_SHORT).show();
            }
        });
    }
}
