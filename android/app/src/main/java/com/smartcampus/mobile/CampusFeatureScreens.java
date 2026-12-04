package com.smartcampus.mobile;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.common.BitMatrix;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Modular database-connected screens for Digital Student ID, Notice Board,
 * Faculty Connect, Campus Complaints & Helpdesk, Emergency Assistance,
 * Library Loans, Attendance Management, and Admin Governance.
 */
public final class CampusFeatureScreens {
    public interface NavigateCallback {
        void onNavigate(String locationCode);
    }

    private CampusFeatureScreens() {}

    // =========================================================
    // 1. DIGITAL STUDENT / FACULTY ID (QR-BASED)
    // =========================================================
    public static void renderDigitalId(Activity act, ApiClient api, LinearLayout container) {
        LinearLayout loading = UIHelper.createCard(act);
        loading.addView(UIHelper.createSubtitle(act, "Loading your digital campus ID...", 13));
        container.addView(loading);

        api.get("/api/gate/me", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                container.removeView(loading);
                try {
                    JSONObject person = new JSONObject(res);
                    String campusId = person.optString("campus_id", "SC-" + api.getSavedUsername().toUpperCase(Locale.US));
                    String name = person.optString("name", api.getSavedName());
                    String role = person.optString("role", api.getSavedRole());
                    String dept = person.optString("department", "GM University");

                    LinearLayout idCard = UIHelper.createGlassCard(act, MuiTheme.Palette.GLASS_DARK, MuiTheme.Palette.GLASS_BORDER_DARK, MuiTheme.Shape.RADIUS_XL);
                    idCard.setGravity(Gravity.CENTER_HORIZONTAL);
                    idCard.addView(UIHelper.createBadge(act, "GM UNIVERSITY · DIGITAL ID", UIHelper.BadgeTone.BLUE));

                    TextView nameTv = UIHelper.createTitle(act, name, 21);
                    nameTv.setTextColor(Color.WHITE);
                    nameTv.setGravity(Gravity.CENTER);
                    nameTv.setPadding(0, UIHelper.dp(act, 10), 0, UIHelper.dp(act, 4));
                    idCard.addView(nameTv);

                    TextView metaTv = UIHelper.createSubtitle(act, role + " · " + dept, 13);
                    metaTv.setTextColor(Color.parseColor("#DBEAFE"));
                    metaTv.setGravity(Gravity.CENTER);
                    idCard.addView(metaTv);

                    TextView cidTv = UIHelper.createTitle(act, "ID: " + campusId, 15);
                    cidTv.setTextColor(Color.parseColor("#93C5FD"));
                    cidTv.setGravity(Gravity.CENTER);
                    cidTv.setPadding(0, UIHelper.dp(act, 6), 0, UIHelper.dp(act, 14));
                    idCard.addView(cidTv);

                    ImageView qrView = new ImageView(act);
                    int qrPx = UIHelper.dp(act, 210);
                    LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(qrPx, qrPx);
                    qlp.gravity = Gravity.CENTER_HORIZONTAL;
                    qrView.setLayoutParams(qlp);
                    qrView.setPadding(UIHelper.dp(act, 10), UIHelper.dp(act, 10), UIHelper.dp(act, 10), UIHelper.dp(act, 10));
                    qrView.setBackground(UIHelper.shapeDrawable(act, Color.WHITE, 0, MuiTheme.Shape.RADIUS_LG, 0));
                    idCard.addView(qrView);

                    TextView qrStatusTv = UIHelper.createSubtitle(act, "Fetching signed campus QR token...", 11);
                    qrStatusTv.setTextColor(Color.parseColor("#CBD5E1"));
                    qrStatusTv.setGravity(Gravity.CENTER);
                    qrStatusTv.setPadding(0, UIHelper.dp(act, 10), 0, 0);
                    idCard.addView(qrStatusTv);
                    container.addView(idCard);

                    api.get("/api/gate/my-qr", new ApiClient.Callback() {
                        @Override public void onSuccess(String qrRes) {
                            try {
                                JSONObject qj = new JSONObject(qrRes);
                                String token = qj.optString("token", campusId);
                                Bitmap bmp = generateQrBitmap(token, 520);
                                if (bmp != null) qrView.setImageBitmap(bmp);
                                qrStatusTv.setText("Cryptographically signed campus QR · Present at gate or library");
                            } catch (Exception ex) {
                                Bitmap bmp = generateQrBitmap(campusId, 520);
                                if (bmp != null) qrView.setImageBitmap(bmp);
                                qrStatusTv.setText("Campus ID QR: " + campusId);
                            }
                        }
                        @Override public void onError(String err) {
                            Bitmap bmp = generateQrBitmap(campusId, 520);
                            if (bmp != null) qrView.setImageBitmap(bmp);
                            qrStatusTv.setText("Campus ID QR (" + campusId + ") · " + err);
                        }
                    });
                } catch (Exception e) {
                    LinearLayout card = UIHelper.createCard(act);
                    card.addView(UIHelper.createSubtitle(act, "Unable to parse Digital ID response.", 13));
                    container.addView(card);
                }
            }
            @Override public void onError(String err) {
                loading.removeAllViews();
                loading.addView(UIHelper.createTitle(act, api.getSavedName(), 17));
                loading.addView(UIHelper.createSubtitle(act, api.getSavedRole() + " · @" + api.getSavedUsername(), 13));
                loading.addView(UIHelper.createSubtitle(act, "Digital ID note: " + err, 12));
            }
        });
    }

    private static Bitmap generateQrBitmap(String content, int size) {
        try {
            BitMatrix matrix = new MultiFormatWriter().encode(content, BarcodeFormat.QR_CODE, size, size);
            Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565);
            for (int x = 0; x < size; x++) {
                for (int y = 0; y < size; y++) {
                    bmp.setPixel(x, y, matrix.get(x, y) ? Color.BLACK : Color.WHITE);
                }
            }
            return bmp;
        } catch (Exception e) {
            return null;
        }
    }

    // =========================================================
    // 2. NOTICE BOARD (ANNOUNCEMENTS)
    // =========================================================
    public static void renderNoticeBoard(Activity act, ApiClient api, LinearLayout container, String role, Runnable reload) {
        boolean canPost = "ADMIN".equals(role) || "FACULTY".equals(role) || "EXAM_CONTROLLER".equals(role) || "HEALTH_DESK".equals(role);
        if (canPost) {
            Button postBtn = UIHelper.createPrimaryButton(act, "+ Publish Official Notice", MuiTheme.Palette.BLUE_MAIN);
            postBtn.setOnClickListener(v -> {
                LinearLayout body = new LinearLayout(act);
                Dialog d = MobileModules.createDialog(act, body);
                body.addView(UIHelper.createTitle(act, "Publish Notice", 18));
                EditText titleF = UIHelper.createInputField(act, "Notice title", false);
                String[] cats = {"GENERAL", "ACADEMIC", "EXAM", "HACKATHON", "HEALTH"};
                Spinner catSp = new Spinner(act);
                catSp.setAdapter(new ArrayAdapter<>(act, android.R.layout.simple_spinner_dropdown_item, cats));
                EditText msgF = UIHelper.createInputField(act, "Notice details", false);
                UIHelper.addLabeledInput(act, body, "Title", titleF);
                body.addView(UIHelper.createSubtitle(act, "Category", 12));
                body.addView(catSp);
                UIHelper.addLabeledInput(act, body, "Message", msgF);
                Button send = UIHelper.createPrimaryButton(act, "Publish Notice", MuiTheme.Palette.BLUE_MAIN);
                send.setOnClickListener(x -> {
                    try {
                        JSONObject req = new JSONObject();
                        req.put("title", titleF.getText().toString().trim());
                        req.put("category", catSp.getSelectedItem().toString());
                        req.put("message", msgF.getText().toString().trim());
                        api.post("/api/announcements", req.toString(), new ApiClient.Callback() {
                            @Override public void onSuccess(String r) { d.dismiss(); Toast.makeText(act, "Notice published", Toast.LENGTH_SHORT).show(); if (reload != null) reload.run(); }
                            @Override public void onError(String err) { Toast.makeText(act, err, Toast.LENGTH_LONG).show(); }
                        });
                    } catch (Exception ignored) {}
                });
                body.addView(send);
                d.show();
            });
            container.addView(postBtn);
        }

        LinearLayout list = new LinearLayout(act);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, UIHelper.dp(act, 10), 0, 0);
        container.addView(list);

        api.get("/api/announcements", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    if (arr.length() == 0) {
                        LinearLayout empty = UIHelper.createCard(act);
                        empty.addView(UIHelper.createSubtitle(act, "No campus notices posted yet.", 13));
                        list.addView(empty);
                        return;
                    }
                    for (int i = arr.length() - 1; i >= 0; i--) {
                        JSONObject a = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(act);
                        card.addView(UIHelper.createBadge(act, a.optString("category", "GENERAL"), UIHelper.BadgeTone.BLUE));
                        TextView t = UIHelper.createTitle(act, a.optString("title", "Notice"), 15);
                        t.setPadding(0, UIHelper.dp(act, 6), 0, UIHelper.dp(act, 4));
                        card.addView(t);
                        card.addView(UIHelper.createSubtitle(act, a.optString("message", ""), 13));
                        String pub = a.optString("published_at", "");
                        if (pub.length() > 16) pub = pub.substring(0, 16).replace("T", " ");
                        card.addView(UIHelper.createSubtitle(act, "By " + a.optString("published_by", "Admin") + " · " + pub, 11));
                        if ("ADMIN".equals(role) || a.optString("published_by", "").equalsIgnoreCase(api.getSavedName())) {
                            Button del = UIHelper.createTonalButton(act, "Remove", MuiTheme.Palette.ERROR_BG, MuiTheme.Palette.ERROR);
                            del.setTextSize(11);
                            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                            dlp.setMargins(0, UIHelper.dp(act, 8), 0, 0);
                            del.setLayoutParams(dlp);
                            String id = a.optString("id", "");
                            del.setOnClickListener(v -> api.delete("/api/announcements?id=" + id, new ApiClient.Callback() {
                                @Override public void onSuccess(String r) { Toast.makeText(act, "Notice removed", Toast.LENGTH_SHORT).show(); if (reload != null) reload.run(); }
                                @Override public void onError(String err) { Toast.makeText(act, err, Toast.LENGTH_LONG).show(); }
                            }));
                            card.addView(del);
                        }
                        list.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {
                LinearLayout card = UIHelper.createCard(act);
                card.addView(UIHelper.createSubtitle(act, "Unable to load notices: " + err, 13));
                list.addView(card);
            }
        });
    }

    // =========================================================
    // 3. FACULTY CONNECT
    // =========================================================
    public static void renderFacultyConnect(Activity act, ApiClient api, LinearLayout container, String role,
                                            Runnable openQueries, Runnable openEditProfile) {
        if ("FACULTY".equals(role) && openEditProfile != null) {
            Button updBtn = UIHelper.createPrimaryButton(act, "Update My Cabin & Availability", MuiTheme.Palette.BLUE_MAIN);
            updBtn.setOnClickListener(v -> openEditProfile.run());
            container.addView(updBtn);
        }

        EditText[] searchHolder = new EditText[1];
        LinearLayout searchWrap = UIHelper.createSearchBar(act, "Search faculty, department, or cabin...", searchHolder);
        ((LinearLayout.LayoutParams) searchWrap.getLayoutParams()).topMargin = UIHelper.dp(act, 8);
        container.addView(searchWrap);

        LinearLayout list = new LinearLayout(act);
        list.setOrientation(LinearLayout.VERTICAL);
        container.addView(list);

        final List<JSONObject> facultyList = new ArrayList<>();
        Runnable draw = () -> {
            list.removeAllViews();
            String q = searchHolder[0].getText().toString().trim().toLowerCase(Locale.US);
            int shown = 0;
            for (JSONObject f : facultyList) {
                String hay = (f.optString("name") + " " + f.optString("department") + " " + f.optString("cabin") + " " + f.optString("availability")).toLowerCase(Locale.US);
                if (!q.isEmpty() && !hay.contains(q)) continue;
                shown++;
                LinearLayout card = UIHelper.createCard(act);
                card.addView(UIHelper.createBadge(act, f.optString("department", "Faculty"), UIHelper.BadgeTone.BLUE));
                TextView n = UIHelper.createTitle(act, f.optString("name", "Faculty"), 16);
                n.setPadding(0, UIHelper.dp(act, 6), 0, UIHelper.dp(act, 2));
                card.addView(n);
                card.addView(UIHelper.createSubtitle(act, "Cabin: " + f.optString("cabin", "Academic Block"), 12));
                card.addView(UIHelper.createSubtitle(act, "Availability: " + f.optString("availability", "Mon–Fri · Campus Hours"), 12));
                String email = f.optString("email", "");
                if (!email.isEmpty()) card.addView(UIHelper.createSubtitle(act, "Email: " + email, 12));

                LinearLayout row = new LinearLayout(act);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setPadding(0, UIHelper.dp(act, 10), 0, 0);
                if (!email.isEmpty()) {
                    Button mailBtn = UIHelper.createTonalButton(act, "Email", MuiTheme.skySoft(act), MuiTheme.accentText(act));
                    mailBtn.setTextSize(12);
                    mailBtn.setOnClickListener(v -> {
                        Intent intent = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + email));
                        try { act.startActivity(intent); } catch (Exception ignored) {}
                    });
                    row.addView(mailBtn);
                }
                if (openQueries != null) {
                    Button askBtn = UIHelper.createOutlinedButton(act, "Ask Query", MuiTheme.Palette.BLUE_DARK);
                    askBtn.setTextSize(12);
                    LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                    qlp.setMargins(email.isEmpty() ? 0 : UIHelper.dp(act, 8), 0, 0, 0);
                    askBtn.setLayoutParams(qlp);
                    askBtn.setOnClickListener(v -> openQueries.run());
                    row.addView(askBtn);
                }
                card.addView(row);
                list.addView(card);
            }
            if (shown == 0) {
                LinearLayout empty = UIHelper.createCard(act);
                empty.addView(UIHelper.createSubtitle(act, "No matching faculty profiles found.", 13));
                list.addView(empty);
            }
        };

        searchHolder[0].addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { draw.run(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        api.get("/api/directory", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    facultyList.clear();
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject p = arr.getJSONObject(i);
                        if ("Faculty".equalsIgnoreCase(p.optString("role"))) facultyList.add(p);
                    }
                    draw.run();
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {
                LinearLayout card = UIHelper.createCard(act);
                card.addView(UIHelper.createSubtitle(act, "Unable to load faculty directory: " + err, 13));
                list.addView(card);
            }
        });
    }

    // =========================================================
    // 4. CAMPUS COMPLAINT PORTAL & SMART HELPDESK
    // =========================================================
    public static void renderComplaintsAndHelpdesk(Activity act, ApiClient api, LinearLayout container, String role, Runnable reload) {
        Button newBtn = UIHelper.createPrimaryButton(act, "+ Report Issue / Submit Query", MuiTheme.Palette.BLUE_MAIN);
        newBtn.setOnClickListener(v -> {
            LinearLayout body = new LinearLayout(act);
            Dialog d = MobileModules.createDialog(act, body);
            body.addView(UIHelper.createTitle(act, "Submit Complaint / Ticket", 18));

            String[] catLabels = {
                "Campus Maintenance Complaint",
                "General Campus Complaint",
                "Academic Query (to Faculty)",
                "IT / Wi-Fi / Login Support",
                "Library Support",
                "Campus Services",
                "Message to Administration"
            };
            String[] catCodes = {
                "MAINTENANCE_COMPLAINT", "CAMPUS_COMPLAINT", "ACADEMIC_QUERY",
                "IT_SUPPORT", "LIBRARY_SUPPORT", "CAMPUS_SERVICES", "ADMINISTRATION_MESSAGE"
            };
            Spinner catSp = new Spinner(act);
            catSp.setAdapter(new ArrayAdapter<>(act, android.R.layout.simple_spinner_dropdown_item, catLabels));

            EditText locF = UIHelper.createInputField(act, "Location / Block / Room (optional)", false);
            EditText subjF = UIHelper.createInputField(act, "Subject (e.g. Projector issue in A201)", false);
            EditText descF = UIHelper.createInputField(act, "Describe the issue or question", false);

            body.addView(UIHelper.createSubtitle(act, "Category", 12));
            body.addView(catSp);
            UIHelper.addLabeledInput(act, body, "Location", locF);
            UIHelper.addLabeledInput(act, body, "Subject", subjF);
            UIHelper.addLabeledInput(act, body, "Description", descF);

            Button go = UIHelper.createPrimaryButton(act, "Submit to Desk", MuiTheme.Palette.BLUE_MAIN);
            go.setOnClickListener(x -> {
                try {
                    JSONObject req = new JSONObject();
                    req.put("category", catCodes[catSp.getSelectedItemPosition()]);
                    req.put("location", locF.getText().toString().trim());
                    req.put("subject", subjF.getText().toString().trim());
                    req.put("description", descF.getText().toString().trim());
                    api.post("/api/helpdesk", req.toString(), new ApiClient.Callback() {
                        @Override public void onSuccess(String r) { d.dismiss(); Toast.makeText(act, "Ticket submitted", Toast.LENGTH_SHORT).show(); if (reload != null) reload.run(); }
                        @Override public void onError(String err) { Toast.makeText(act, err, Toast.LENGTH_LONG).show(); }
                    });
                } catch (Exception ignored) {}
            });
            body.addView(go);
            d.show();
        });
        container.addView(newBtn);

        LinearLayout list = new LinearLayout(act);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, UIHelper.dp(act, 10), 0, 0);
        container.addView(list);

        api.get("/api/helpdesk", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    if (arr.length() == 0) {
                        LinearLayout empty = UIHelper.createCard(act);
                        empty.addView(UIHelper.createSubtitle(act, "No complaints or helpdesk tickets yet.", 13));
                        list.addView(empty);
                        return;
                    }
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject t = arr.getJSONObject(i);
                        String st = t.optString("status", "OPEN");
                        LinearLayout card = UIHelper.createCard(act);
                        card.addView(UIHelper.createBadge(act, st + " · " + t.optString("category_label", t.optString("category", "")),
                            "RESOLVED".equals(st) ? UIHelper.BadgeTone.SUCCESS : "IN_PROGRESS".equals(st) ? UIHelper.BadgeTone.BLUE : UIHelper.BadgeTone.WARNING));
                        TextView subj = UIHelper.createTitle(act, t.optString("subject", ""), 15);
                        subj.setPadding(0, UIHelper.dp(act, 6), 0, UIHelper.dp(act, 2));
                        card.addView(subj);
                        if (!t.optString("location", "").isEmpty()) {
                            card.addView(UIHelper.createSubtitle(act, "Location: " + t.optString("location"), 12));
                        }
                        card.addView(UIHelper.createSubtitle(act, t.optString("description", ""), 12));
                        card.addView(UIHelper.createSubtitle(act, "Reported by: " + t.optString("reported_by", ""), 11));
                        if (!t.optString("admin_reply", "").isEmpty()) {
                            LinearLayout rep = UIHelper.createGlassCard(act, MuiTheme.skySoft(act), MuiTheme.skyBorder(act), MuiTheme.Shape.RADIUS_MD);
                            ((LinearLayout.LayoutParams) rep.getLayoutParams()).topMargin = UIHelper.dp(act, 8);
                            rep.addView(UIHelper.createOverline(act, "STAFF RESPONSE", MuiTheme.accentText(act)));
                            rep.addView(UIHelper.createSubtitle(act, t.optString("admin_reply", ""), 12));
                            card.addView(rep);
                        }
                        boolean canRespond = "ADMIN".equals(role) || ("FACULTY".equals(role) && "ACADEMIC_QUERY".equals(t.optString("category")));
                        if (canRespond) {
                            Button respBtn = UIHelper.createTonalButton(act, "Reply / Update Status", MuiTheme.skySoft(act), MuiTheme.accentText(act));
                            respBtn.setTextSize(12);
                            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                            rlp.setMargins(0, UIHelper.dp(act, 8), 0, 0);
                            respBtn.setLayoutParams(rlp);
                            respBtn.setOnClickListener(v -> {
                                LinearLayout b = new LinearLayout(act);
                                Dialog dlg = MobileModules.createDialog(act, b);
                                b.addView(UIHelper.createTitle(act, "Respond to Ticket", 18));
                                EditText replyF = UIHelper.createInputField(act, "Response message", false);
                                replyF.setText(t.optString("admin_reply", ""));
                                String[] sts = {"OPEN", "IN_PROGRESS", "RESOLVED"};
                                Spinner stSp = new Spinner(act);
                                stSp.setAdapter(new ArrayAdapter<>(act, android.R.layout.simple_spinner_dropdown_item, sts));
                                for (int k = 0; k < sts.length; k++) if (sts[k].equals(st)) stSp.setSelection(k);
                                UIHelper.addLabeledInput(act, b, "Reply", replyF);
                                b.addView(UIHelper.createSubtitle(act, "Status", 12));
                                b.addView(stSp);
                                Button save = UIHelper.createPrimaryButton(act, "Save Response", MuiTheme.Palette.BLUE_MAIN);
                                save.setOnClickListener(x -> {
                                    try {
                                        JSONObject req = new JSONObject();
                                        req.put("id", t.optString("id"));
                                        req.put("admin_reply", replyF.getText().toString().trim());
                                        req.put("status", stSp.getSelectedItem().toString());
                                        api.put("/api/helpdesk", req.toString(), new ApiClient.Callback() {
                                            @Override public void onSuccess(String ok) { dlg.dismiss(); Toast.makeText(act, "Ticket updated", Toast.LENGTH_SHORT).show(); if (reload != null) reload.run(); }
                                            @Override public void onError(String err) { Toast.makeText(act, err, Toast.LENGTH_LONG).show(); }
                                        });
                                    } catch (Exception ignored) {}
                                });
                                b.addView(save);
                                dlg.show();
                            });
                            card.addView(respBtn);
                        }
                        list.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {
                LinearLayout card = UIHelper.createCard(act);
                card.addView(UIHelper.createSubtitle(act, "Unable to load tickets: " + err, 13));
                list.addView(card);
            }
        });
    }

    // =========================================================
    // 5. EMERGENCY ASSISTANCE
    // =========================================================
    public static void renderEmergencyAssistance(Activity act, ApiClient api, LinearLayout container, NavigateCallback navCb) {
        LinearLayout loading = UIHelper.createCard(act);
        loading.addView(UIHelper.createSubtitle(act, "Loading campus emergency contacts and safe locations...", 13));
        container.addView(loading);

        api.get("/api/emergency", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                container.removeView(loading);
                try {
                    JSONObject j = new JSONObject(res);
                    LinearLayout hero = UIHelper.createGlassCard(act, MuiTheme.Palette.ERROR_BG, MuiTheme.Palette.ERROR, MuiTheme.Shape.RADIUS_LG);
                    hero.addView(UIHelper.createBadge(act, "CAMPUS EMERGENCY DIRECTORY", UIHelper.BadgeTone.ERROR));
                    TextView hTitle = UIHelper.createTitle(act, "Quick Emergency Access", 17);
                    hTitle.setPadding(0, UIHelper.dp(act, 6), 0, UIHelper.dp(act, 4));
                    hero.addView(hTitle);
                    hero.addView(UIHelper.createSubtitle(act, "Medical Room: " + j.optString("medical_room")
                        + "\nAssembly Point: " + j.optString("assembly_point")
                        + "\nExits: " + j.optString("available_exits"), 12));
                    container.addView(hero);

                    JSONArray contacts = j.optJSONArray("contacts");
                    if (contacts != null && contacts.length() > 0) {
                        container.addView(UIHelper.createTitle(act, "Emergency Contacts", 16));
                        for (int i = 0; i < contacts.length(); i++) {
                            JSONObject ct = contacts.getJSONObject(i);
                            LinearLayout card = UIHelper.createCard(act);
                            card.addView(UIHelper.createBadge(act, ct.optString("category", "EMERGENCY"), UIHelper.BadgeTone.ERROR));
                            TextView t = UIHelper.createTitle(act, ct.optString("title", "Helpline"), 15);
                            t.setPadding(0, UIHelper.dp(act, 6), 0, UIHelper.dp(act, 2));
                            card.addView(t);
                            String phone = ct.optString("phone", "");
                            card.addView(UIHelper.createSubtitle(act, ct.optString("location", "") + " · " + ct.optString("available", "24/7"), 12));
                            Button dialBtn = UIHelper.createPrimaryButton(act, "Call " + phone, MuiTheme.Palette.ERROR);
                            dialBtn.setTextSize(12);
                            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                            dlp.setMargins(0, UIHelper.dp(act, 8), 0, 0);
                            dialBtn.setLayoutParams(dlp);
                            dialBtn.setOnClickListener(v -> {
                                String dial = phone.split("/")[0].trim();
                                try { act.startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + dial))); }
                                catch (Exception ignored) {}
                            });
                            card.addView(dialBtn);
                            container.addView(card);
                        }
                    }

                    JSONArray locs = j.optJSONArray("locations");
                    if (locs != null && locs.length() > 0 && navCb != null) {
                        container.addView(UIHelper.createTitle(act, "Emergency Map Locations", 16));
                        for (int i = 0; i < locs.length(); i++) {
                            JSONObject loc = locs.getJSONObject(i);
                            String code = loc.optString("code", loc.optString("id", ""));
                            LinearLayout card = UIHelper.createCard(act);
                            card.addView(UIHelper.createTitle(act, loc.optString("name", ""), 14));
                            card.addView(UIHelper.createSubtitle(act, loc.optString("building", "") + " · Floor " + loc.optString("floor", ""), 12));
                            Button navBtn = UIHelper.createTonalButton(act, "Get Directions", MuiTheme.skySoft(act), MuiTheme.accentText(act));
                            navBtn.setTextSize(12);
                            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                            nlp.setMargins(0, UIHelper.dp(act, 8), 0, 0);
                            navBtn.setLayoutParams(nlp);
                            navBtn.setOnClickListener(v -> navCb.onNavigate(code));
                            card.addView(navBtn);
                            container.addView(card);
                        }
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {
                loading.removeAllViews();
                loading.addView(UIHelper.createSubtitle(act, "Unable to load emergency directory: " + err, 13));
            }
        });
    }

    // =========================================================
    // 6. LIBRARY WITH ISSUE RECORDS, DUE DATES & RETURNS
    // =========================================================
    public static void renderLibraryWithLoans(Activity act, ApiClient api, LinearLayout container, String role, Runnable reload) {
        if ("STUDENT".equals(role) || "LIBRARY".equals(role) || "ADMIN".equals(role)) {
            LinearLayout loansWrap = new LinearLayout(act);
            loansWrap.setOrientation(LinearLayout.VERTICAL);
            container.addView(loansWrap);

            api.get("/api/loans", new ApiClient.Callback() {
                @Override public void onSuccess(String res) {
                    try {
                        JSONArray arr = new JSONArray(res);
                        if (arr.length() == 0) return;
                        loansWrap.addView(UIHelper.createTitle(act, "STUDENT".equals(role) ? "My Issued Books" : "Issued Book Records", 16));
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject l = arr.getJSONObject(i);
                            String st = l.optString("display_status", l.optString("status", "Borrowed"));
                            LinearLayout card = UIHelper.createCard(act);
                            card.addView(UIHelper.createBadge(act, st, "Returned".equalsIgnoreCase(st) ? UIHelper.BadgeTone.SUCCESS : "Overdue".equalsIgnoreCase(st) ? UIHelper.BadgeTone.ERROR : UIHelper.BadgeTone.WARNING));
                            TextView bt = UIHelper.createTitle(act, l.optString("book", "Book"), 14);
                            bt.setPadding(0, UIHelper.dp(act, 6), 0, UIHelper.dp(act, 2));
                            card.addView(bt);
                            card.addView(UIHelper.createSubtitle(act, "Issued: " + l.optString("date", "") + " · Due: " + l.optString("due_date", "—"), 12));
                            if (!"Returned".equalsIgnoreCase(l.optString("status"))) {
                                Button retBtn = UIHelper.createTonalButton(act, "Return Book", MuiTheme.skySoft(act), MuiTheme.accentText(act));
                                retBtn.setTextSize(12);
                                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                                rlp.setMargins(0, UIHelper.dp(act, 8), 0, 0);
                                retBtn.setLayoutParams(rlp);
                                String loanId = l.optString("id", "");
                                retBtn.setOnClickListener(v -> {
                                    try {
                                        JSONObject req = new JSONObject();
                                        req.put("loan_id", loanId);
                                        api.post("/api/return", req.toString(), new ApiClient.Callback() {
                                            @Override public void onSuccess(String ok) { Toast.makeText(act, "Book returned", Toast.LENGTH_SHORT).show(); if (reload != null) reload.run(); }
                                            @Override public void onError(String err) { Toast.makeText(act, err, Toast.LENGTH_LONG).show(); }
                                        });
                                    } catch (Exception ignored) {}
                                });
                                card.addView(retBtn);
                            }
                            loansWrap.addView(card);
                        }
                    } catch (Exception ignored) {}
                }
                @Override public void onError(String err) {}
            });
        }

        EditText[] searchHolder = new EditText[1];
        container.addView(UIHelper.createTitle(act, "Library Book Catalog", 16));
        container.addView(UIHelper.createSearchBar(act, "Search title, author, category or shelf...", searchHolder));
        LinearLayout bookList = new LinearLayout(act);
        bookList.setOrientation(LinearLayout.VERTICAL);
        container.addView(bookList);

        final List<JSONObject> cache = new ArrayList<>();
        Runnable drawBooks = () -> {
            bookList.removeAllViews();
            String q = searchHolder[0].getText().toString().trim().toLowerCase(Locale.US);
            for (JSONObject book : cache) {
                String title = book.optString("title", "Book");
                String author = book.optString("author", "");
                String shelf = book.optString("shelf", "General");
                String category = book.optString("category", "");
                String isbn = book.optString("isbn", "");
                if (!q.isEmpty() && !(title + " " + author + " " + shelf + " " + category + " " + isbn).toLowerCase(Locale.US).contains(q)) continue;

                LinearLayout card = UIHelper.createCard(act);
                int avail = book.optInt("available", 0);
                card.addView(UIHelper.createBadge(act, avail > 0 ? "Available (" + avail + "/" + book.optString("copies", "1") + ")" : "Issued", avail > 0));
                TextView t = UIHelper.createTitle(act, title, 15);
                t.setPadding(0, UIHelper.dp(act, 6), 0, UIHelper.dp(act, 2));
                card.addView(t);
                card.addView(UIHelper.createSubtitle(act, author + " · Shelf " + shelf + " · " + category, 12));
                if ("STUDENT".equals(role)) {
                    Button borrowBtn = UIHelper.createPrimaryButton(act, avail > 0 ? "Borrow Book (14 Days)" : "Unavailable", MuiTheme.Palette.BLUE_MAIN);
                    borrowBtn.setEnabled(avail > 0);
                    borrowBtn.setTextSize(12);
                    LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                    blp.setMargins(0, UIHelper.dp(act, 8), 0, 0);
                    borrowBtn.setLayoutParams(blp);
                    String bookId = book.optString("id", "");
                    borrowBtn.setOnClickListener(v -> {
                        try {
                            JSONObject req = new JSONObject();
                            req.put("id", bookId);
                            api.post("/api/borrow", req.toString(), new ApiClient.Callback() {
                                @Override public void onSuccess(String r) { Toast.makeText(act, "Checked out! Collect from Shelf " + shelf, Toast.LENGTH_LONG).show(); if (reload != null) reload.run(); }
                                @Override public void onError(String err) { Toast.makeText(act, err, Toast.LENGTH_LONG).show(); }
                            });
                        } catch (Exception ignored) {}
                    });
                    card.addView(borrowBtn);
                }
                bookList.addView(card);
            }
        };

        searchHolder[0].addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { drawBooks.run(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        api.get("/api/data?table=books", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    cache.clear();
                    for (int i = 0; i < arr.length(); i++) cache.add(arr.getJSONObject(i));
                    drawBooks.run();
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
    }

    // =========================================================
    // 7. FACULTY & ADMIN ATTENDANCE MANAGER
    // =========================================================
    public static void renderAttendanceManager(Activity act, ApiClient api, LinearLayout container, String role, Runnable reload) {
        LinearLayout formCard = UIHelper.createCard(act);
        formCard.addView(UIHelper.createTitle(act, "Mark Student Attendance", 16));
        Spinner stuSp = new Spinner(act);
        Spinner crsSp = new Spinner(act);
        EditText dateF = UIHelper.createInputField(act, "YYYY-MM-DD", false);
        dateF.setText(new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()));
        String[] statuses = {"Present", "Absent", "Late"};
        Spinner stSp = new Spinner(act);
        stSp.setAdapter(new ArrayAdapter<>(act, android.R.layout.simple_spinner_dropdown_item, statuses));

        final List<String> studentNames = new ArrayList<>();
        final List<String> courseCodes = new ArrayList<>();

        formCard.addView(UIHelper.createSubtitle(act, "Student", 12));
        formCard.addView(stuSp);
        formCard.addView(UIHelper.createSubtitle(act, "Course", 12));
        formCard.addView(crsSp);
        UIHelper.addLabeledInput(act, formCard, "Date", dateF);
        formCard.addView(UIHelper.createSubtitle(act, "Status", 12));
        formCard.addView(stSp);

        Button markBtn = UIHelper.createPrimaryButton(act, "Save Attendance", MuiTheme.Palette.BLUE_MAIN);
        markBtn.setOnClickListener(v -> {
            if (studentNames.isEmpty() || courseCodes.isEmpty()) return;
            try {
                JSONObject req = new JSONObject();
                req.put("student", studentNames.get(stuSp.getSelectedItemPosition()));
                req.put("course", courseCodes.get(crsSp.getSelectedItemPosition()));
                req.put("date", dateF.getText().toString().trim());
                req.put("status", stSp.getSelectedItem().toString());
                api.post("/api/attendance", req.toString(), new ApiClient.Callback() {
                    @Override public void onSuccess(String r) { Toast.makeText(act, "Attendance recorded", Toast.LENGTH_SHORT).show(); if (reload != null) reload.run(); }
                    @Override public void onError(String err) { Toast.makeText(act, err, Toast.LENGTH_LONG).show(); }
                });
            } catch (Exception ignored) {}
        });
        formCard.addView(markBtn);
        container.addView(formCard);

        api.get("/api/data?table=students", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    List<String> disp = new ArrayList<>();
                    studentNames.clear();
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject s = arr.getJSONObject(i);
                        studentNames.add(s.optString("name"));
                        disp.add(s.optString("name") + " (" + s.optString("register_number", s.optString("course")) + ")");
                    }
                    stuSp.setAdapter(new ArrayAdapter<>(act, android.R.layout.simple_spinner_dropdown_item, disp));
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });

        api.get("/api/data?table=courses", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    List<String> disp = new ArrayList<>();
                    courseCodes.clear();
                    String myName = api.getSavedName();
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject c = arr.getJSONObject(i);
                        if ("FACULTY".equals(role) && !myName.equalsIgnoreCase(c.optString("faculty"))) continue;
                        courseCodes.add(c.optString("code"));
                        disp.add(c.optString("code") + " · " + c.optString("name"));
                    }
                    if (courseCodes.isEmpty()) {
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject c = arr.getJSONObject(i);
                            courseCodes.add(c.optString("code"));
                            disp.add(c.optString("code") + " · " + c.optString("name"));
                        }
                    }
                    crsSp.setAdapter(new ArrayAdapter<>(act, android.R.layout.simple_spinner_dropdown_item, disp));
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });

        LinearLayout histWrap = new LinearLayout(act);
        histWrap.setOrientation(LinearLayout.VERTICAL);
        container.addView(histWrap);
        api.get("/api/data?table=attendance", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    histWrap.addView(UIHelper.createTitle(act, "Recent Attendance Register (" + arr.length() + ")", 16));
                    for (int i = arr.length() - 1; i >= Math.max(0, arr.length() - 25); i--) {
                        JSONObject a = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(act);
                        String st = a.optString("status", "Present");
                        card.addView(UIHelper.createBadge(act, st, "Present".equalsIgnoreCase(st) || "HACKATHON_CREDIT".equalsIgnoreCase(st)));
                        TextView t = UIHelper.createTitle(act, a.optString("student", "") + " · " + a.optString("course", ""), 14);
                        t.setPadding(0, UIHelper.dp(act, 4), 0, UIHelper.dp(act, 2));
                        card.addView(t);
                        card.addView(UIHelper.createSubtitle(act, a.optString("date", "") + " · " + a.optString("marked_by", "Roll"), 12));
                        histWrap.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
    }

    // =========================================================
    // 8. ADMIN GOVERNANCE SCREENS (ANALYTICS, STUDENTS, FACULTY, DEPTS, USERS, SETTINGS)
    // =========================================================
    public static void renderAdminAnalytics(Activity act, ApiClient api, LinearLayout container) {
        LinearLayout loading = UIHelper.createCard(act);
        loading.addView(UIHelper.createSubtitle(act, "Loading live institutional analytics...", 13));
        container.addView(loading);
        api.get("/api/admin/analytics", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                container.removeView(loading);
                try {
                    JSONObject a = new JSONObject(res);
                    String[][] rows = {
                        {"Total User Accounts", a.optString("users", "0")},
                        {"Enrolled Students", a.optString("students", "0")},
                        {"Faculty Members", a.optString("faculty", "0")},
                        {"Departments", a.optString("departments", "0")},
                        {"Courses", a.optString("courses", "0")},
                        {"Campus Locations", a.optString("campus_locations", "0")},
                        {"Overall Attendance Rate", a.optString("attendance_rate", "0") + "%"},
                        {"Open Complaints / Tickets", a.optString("open_tickets", "0")},
                        {"Active Library Loans", a.optString("active_loans", "0")},
                        {"Placement Drives", a.optString("placement_drives", "0")},
                        {"Published Notices", a.optString("announcements", "0")},
                        {"Verified Fees Collected", "₹" + a.optString("fee_collected_inr", "0")}
                    };
                    LinearLayout card = UIHelper.createCard(act);
                    card.addView(UIHelper.createTitle(act, "Institution Live Metrics", 16));
                    for (String[] r : rows) {
                        LinearLayout row = new LinearLayout(act);
                        row.setOrientation(LinearLayout.HORIZONTAL);
                        row.setPadding(0, UIHelper.dp(act, 6), 0, UIHelper.dp(act, 6));
                        TextView k = UIHelper.createSubtitle(act, r[0], 13);
                        k.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                        row.addView(k);
                        row.addView(UIHelper.createTitle(act, r[1], 14));
                        card.addView(row);
                        card.addView(UIHelper.createDivider(act));
                    }
                    container.addView(card);
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {
                loading.removeAllViews();
                loading.addView(UIHelper.createSubtitle(act, "Analytics error: " + err, 13));
            }
        });
    }

    public static void renderAdminCatalog(Activity act, ApiClient api, LinearLayout container, String mode, Runnable reload) {
        // mode: "students", "faculty", or "departments"
        String btnLabel = "students".equals(mode) ? "+ Add Student" : "faculty".equals(mode) ? "+ Add Faculty" : "+ Add Department";
        Button addBtn = UIHelper.createPrimaryButton(act, btnLabel, MuiTheme.Palette.BLUE_MAIN);
        addBtn.setOnClickListener(v -> {
            LinearLayout body = new LinearLayout(act);
            Dialog d = MobileModules.createDialog(act, body);
            body.addView(UIHelper.createTitle(act, btnLabel.replace("+ ", ""), 18));
            if ("departments".equals(mode)) {
                EditText codeF = UIHelper.createInputField(act, "Code (e.g. ME)", false);
                EditText nameF = UIHelper.createInputField(act, "Department Name", false);
                EditText hodF = UIHelper.createInputField(act, "HOD Name", false);
                EditText bldgF = UIHelper.createInputField(act, "Building", false);
                UIHelper.addLabeledInput(act, body, "Code", codeF);
                UIHelper.addLabeledInput(act, body, "Name", nameF);
                UIHelper.addLabeledInput(act, body, "HOD", hodF);
                UIHelper.addLabeledInput(act, body, "Building", bldgF);
                Button save = UIHelper.createPrimaryButton(act, "Save Department", MuiTheme.Palette.BLUE_MAIN);
                save.setOnClickListener(x -> {
                    try {
                        JSONObject req = new JSONObject();
                        req.put("code", codeF.getText().toString().trim());
                        req.put("name", nameF.getText().toString().trim());
                        req.put("hod", hodF.getText().toString().trim());
                        req.put("building", bldgF.getText().toString().trim());
                        api.post("/api/departments", req.toString(), new ApiClient.Callback() {
                            @Override public void onSuccess(String ok) { d.dismiss(); Toast.makeText(act, "Department added", Toast.LENGTH_SHORT).show(); reload.run(); }
                            @Override public void onError(String err) { Toast.makeText(act, err, Toast.LENGTH_LONG).show(); }
                        });
                    } catch (Exception ignored) {}
                });
                body.addView(save);
            } else {
                EditText nameF = UIHelper.createInputField(act, "Full Name", false);
                EditText emailF = UIHelper.createInputField(act, "Email", false);
                EditText deptF = UIHelper.createInputField(act, "students".equals(mode) ? "Course (e.g. CS-DS)" : "Department", false);
                EditText extraF = UIHelper.createInputField(act, "students".equals(mode) ? "Semester (1-8)" : "Cabin / Room", false);
                UIHelper.addLabeledInput(act, body, "Name", nameF);
                UIHelper.addLabeledInput(act, body, "Email", emailF);
                UIHelper.addLabeledInput(act, body, "students".equals(mode) ? "Course" : "Department", deptF);
                UIHelper.addLabeledInput(act, body, "students".equals(mode) ? "Semester" : "Cabin", extraF);
                Button save = UIHelper.createPrimaryButton(act, "Save Record", MuiTheme.Palette.BLUE_MAIN);
                save.setOnClickListener(x -> {
                    try {
                        JSONObject req = new JSONObject();
                        req.put("table", mode);
                        req.put("name", nameF.getText().toString().trim());
                        req.put("email", emailF.getText().toString().trim());
                        if ("students".equals(mode)) {
                            req.put("course", deptF.getText().toString().trim());
                            req.put("semester", extraF.getText().toString().trim());
                        } else {
                            req.put("department", deptF.getText().toString().trim());
                            req.put("cabin", extraF.getText().toString().trim());
                        }
                        api.post("/api/add", req.toString(), new ApiClient.Callback() {
                            @Override public void onSuccess(String ok) { d.dismiss(); Toast.makeText(act, "Saved", Toast.LENGTH_SHORT).show(); reload.run(); }
                            @Override public void onError(String err) { Toast.makeText(act, err, Toast.LENGTH_LONG).show(); }
                        });
                    } catch (Exception ignored) {}
                });
                body.addView(save);
            }
            d.show();
        });
        container.addView(addBtn);

        LinearLayout list = new LinearLayout(act);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, UIHelper.dp(act, 10), 0, 0);
        container.addView(list);

        String endpoint = "departments".equals(mode) ? "/api/departments" : "/api/data?table=" + mode;
        api.get(endpoint, new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject r = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(act);
                        String title = "departments".equals(mode) ? (r.optString("code") + " · " + r.optString("name")) : r.optString("name");
                        card.addView(UIHelper.createTitle(act, title, 15));
                        String sub = "departments".equals(mode)
                            ? ("HOD: " + r.optString("hod", "TBA") + " · " + r.optString("building", ""))
                            : ("students".equals(mode)
                                ? (r.optString("register_number", "") + " · " + r.optString("course", "") + " Sem " + r.optString("semester", ""))
                                : (r.optString("department", "") + " · " + r.optString("cabin", "")));
                        card.addView(UIHelper.createSubtitle(act, sub, 12));
                        String id = r.optString("id", "");
                        Button delBtn = UIHelper.createTonalButton(act, "Delete", MuiTheme.Palette.ERROR_BG, MuiTheme.Palette.ERROR);
                        delBtn.setTextSize(11);
                        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                        dlp.setMargins(0, UIHelper.dp(act, 8), 0, 0);
                        delBtn.setLayoutParams(dlp);
                        delBtn.setOnClickListener(v -> {
                            if ("departments".equals(mode)) {
                                api.delete("/api/departments?id=" + id, new ApiClient.Callback() {
                                    @Override public void onSuccess(String ok) { reload.run(); }
                                    @Override public void onError(String err) { Toast.makeText(act, err, Toast.LENGTH_LONG).show(); }
                                });
                            } else {
                                api.post("/api/delete?table=" + mode + "&id=" + id, "{}", new ApiClient.Callback() {
                                    @Override public void onSuccess(String ok) { reload.run(); }
                                    @Override public void onError(String err) { Toast.makeText(act, err, Toast.LENGTH_LONG).show(); }
                                });
                            }
                        });
                        card.addView(delBtn);
                        list.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
    }

    public static void renderAdminUserPermissions(Activity act, ApiClient api, LinearLayout container, Runnable reload) {
        String[] roles = {"STUDENT", "FACULTY", "ADMIN", "HOSTEL_STUDENT", "HOSTEL_WARDEN", "HOSTEL_ADMIN", "EXAM_CONTROLLER", "HEALTH_DESK", "LIBRARY", "SECURITY"};
        Button addBtn = UIHelper.createPrimaryButton(act, "+ Create Campus Account", MuiTheme.Palette.BLUE_MAIN);
        addBtn.setOnClickListener(v -> {
            LinearLayout b = new LinearLayout(act);
            Dialog d = MobileModules.createDialog(act, b);
            b.addView(UIHelper.createTitle(act, "Create User Account", 18));
            EditText nameF = UIHelper.createInputField(act, "Full Name", false);
            EditText userF = UIHelper.createInputField(act, "Username (3+ chars)", false);
            EditText emailF = UIHelper.createInputField(act, "Email", false);
            EditText passF = UIHelper.createInputField(act, "Password (6+ chars)", true);
            Spinner roleSp = new Spinner(act);
            roleSp.setAdapter(new ArrayAdapter<>(act, android.R.layout.simple_spinner_dropdown_item, roles));
            UIHelper.addLabeledInput(act, b, "Name", nameF);
            UIHelper.addLabeledInput(act, b, "Username", userF);
            UIHelper.addLabeledInput(act, b, "Email", emailF);
            UIHelper.addLabeledInput(act, b, "Password", passF);
            b.addView(UIHelper.createSubtitle(act, "Role", 12));
            b.addView(roleSp);
            Button save = UIHelper.createPrimaryButton(act, "Create Account", MuiTheme.Palette.BLUE_MAIN);
            save.setOnClickListener(x -> {
                try {
                    JSONObject req = new JSONObject();
                    req.put("name", nameF.getText().toString().trim());
                    req.put("username", userF.getText().toString().trim());
                    req.put("email", emailF.getText().toString().trim());
                    req.put("password", passF.getText().toString());
                    req.put("role", roleSp.getSelectedItem().toString());
                    api.post("/api/admin/users", req.toString(), new ApiClient.Callback() {
                        @Override public void onSuccess(String ok) { d.dismiss(); Toast.makeText(act, "User created", Toast.LENGTH_SHORT).show(); reload.run(); }
                        @Override public void onError(String err) { Toast.makeText(act, err, Toast.LENGTH_LONG).show(); }
                    });
                } catch (Exception ignored) {}
            });
            b.addView(save);
            d.show();
        });
        container.addView(addBtn);

        LinearLayout list = new LinearLayout(act);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, UIHelper.dp(act, 10), 0, 0);
        container.addView(list);

        api.get("/api/admin/users", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject u = arr.getJSONObject(i);
                        boolean active = !"false".equalsIgnoreCase(u.optString("active", "true"));
                        String uname = u.optString("username");
                        String urole = u.optString("role");
                        LinearLayout card = UIHelper.createCard(act);
                        card.addView(UIHelper.createBadge(act, urole + " · " + (active ? "ACTIVE" : "DISABLED"), active));
                        TextView t = UIHelper.createTitle(act, u.optString("name", uname), 15);
                        t.setPadding(0, UIHelper.dp(act, 6), 0, UIHelper.dp(act, 2));
                        card.addView(t);
                        card.addView(UIHelper.createSubtitle(act, "@" + uname + (u.optString("email", "").isEmpty() ? "" : " · " + u.optString("email")), 12));
                        LinearLayout row = new LinearLayout(act);
                        row.setOrientation(LinearLayout.HORIZONTAL);
                        row.setPadding(0, UIHelper.dp(act, 8), 0, 0);
                        Button toggleBtn = UIHelper.createTonalButton(act, active ? "Disable" : "Enable", active ? MuiTheme.Palette.ERROR_BG : MuiTheme.Palette.SUCCESS_BG, active ? MuiTheme.Palette.ERROR : MuiTheme.Palette.SUCCESS);
                        toggleBtn.setTextSize(12);
                        toggleBtn.setOnClickListener(v -> {
                            try {
                                JSONObject req = new JSONObject();
                                req.put("username", uname);
                                req.put("active", String.valueOf(!active));
                                api.put("/api/admin/users", req.toString(), new ApiClient.Callback() {
                                    @Override public void onSuccess(String ok) { reload.run(); }
                                    @Override public void onError(String err) { Toast.makeText(act, err, Toast.LENGTH_LONG).show(); }
                                });
                            } catch (Exception ignored) {}
                        });
                        row.addView(toggleBtn);
                        card.addView(row);
                        list.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
    }

    public static void renderAdminSettings(Activity act, ApiClient api, LinearLayout container, Runnable reload) {
        LinearLayout card = UIHelper.createCard(act);
        card.addView(UIHelper.createTitle(act, "System Settings", 16));
        EditText campusF = UIHelper.createInputField(act, "Campus Name", false);
        EditText termF = UIHelper.createInputField(act, "Academic Term", false);
        EditText attF = UIHelper.createInputField(act, "Attendance Threshold (%)", false);
        EditText bannerF = UIHelper.createInputField(act, "System Banner (optional)", false);
        UIHelper.addLabeledInput(act, card, "Campus Name", campusF);
        UIHelper.addLabeledInput(act, card, "Academic Term", termF);
        UIHelper.addLabeledInput(act, card, "Min Attendance (%)", attF);
        UIHelper.addLabeledInput(act, card, "Maintenance Banner", bannerF);

        Button saveBtn = UIHelper.createPrimaryButton(act, "Save System Settings", MuiTheme.Palette.BLUE_MAIN);
        saveBtn.setOnClickListener(v -> {
            try {
                JSONObject req = new JSONObject();
                req.put("campus_name", campusF.getText().toString().trim());
                req.put("academic_term", termF.getText().toString().trim());
                req.put("attendance_threshold", attF.getText().toString().trim());
                req.put("maintenance_banner", bannerF.getText().toString().trim());
                api.post("/api/admin/settings", req.toString(), new ApiClient.Callback() {
                    @Override public void onSuccess(String ok) { Toast.makeText(act, "System settings saved", Toast.LENGTH_SHORT).show(); reload.run(); }
                    @Override public void onError(String err) { Toast.makeText(act, err, Toast.LENGTH_LONG).show(); }
                });
            } catch (Exception ignored) {}
        });
        card.addView(saveBtn);
        container.addView(card);

        LinearLayout diagCard = UIHelper.createCard(act);
        diagCard.addView(UIHelper.createTitle(act, "Admin Diagnostics & Cloud Status", 16));
        TextView diagTv = UIHelper.createSubtitle(act, "Loading cloud diagnostics...", 12);
        diagTv.setPadding(0, UIHelper.dp(act, 6), 0, UIHelper.dp(act, 10));
        diagCard.addView(diagTv);

        Button testSyncBtn = UIHelper.createTonalButton(act, "Test Firebase Cloud DB (Read/Write)", MuiTheme.skySoft(act), MuiTheme.accentText(act));
        TextView probeTv = UIHelper.createSubtitle(act, "", 12);
        probeTv.setPadding(0, UIHelper.dp(act, 8), 0, 0);
        testSyncBtn.setOnClickListener(v -> {
            testSyncBtn.setEnabled(false);
            probeTv.setText("Testing Firebase RTDB OAuth2 write & read...");
            api.post("/api/admin/cloud-sync", "{}", new ApiClient.Callback() {
                @Override public void onSuccess(String res) {
                    testSyncBtn.setEnabled(true);
                    try {
                        JSONObject j = new JSONObject(res);
                        probeTv.setText("Verified: " + j.optString("message", "Firebase RTDB read/write succeeded."));
                        probeTv.setTextColor(MuiTheme.Palette.SUCCESS);
                    } catch (Exception ignored) { probeTv.setText(res); }
                }
                @Override public void onError(String err) {
                    testSyncBtn.setEnabled(true);
                    probeTv.setText("Cloud Sync Check Failed: " + err);
                    probeTv.setTextColor(MuiTheme.Palette.ERROR);
                }
            });
        });
        diagCard.addView(testSyncBtn);
        diagCard.addView(probeTv);
        container.addView(diagCard);

        api.get("/api/admin/settings", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONObject s = new JSONObject(res);
                    campusF.setText(s.optString("campus_name", ""));
                    termF.setText(s.optString("academic_term", ""));
                    attF.setText(s.optString("attendance_threshold", "75"));
                    bannerF.setText(s.optString("maintenance_banner", ""));
                    boolean cloudOk = "true".equals(s.optString("cloud_persistence"));
                    String reason = s.optString("cloud_sync_reason", "");
                    diagTv.setText(
                        "Backend Endpoint: " + api.getServerUrl() + "\n"
                        + "Firebase Auth: " + ("true".equals(s.optString("firebase_auth_configured")) ? "Configured" : "Not configured") + "\n"
                        + "Firebase RTDB Sync: " + (cloudOk ? "Configured" : "Not configured (Local DB only)") + "\n"
                        + (reason.isEmpty() ? "" : "Cloud Sync Detail: " + reason + "\n")
                        + "DB Version: " + s.optString("data_version", "1")
                    );
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) { diagTv.setText("Error: " + err); }
        });
    }
}
