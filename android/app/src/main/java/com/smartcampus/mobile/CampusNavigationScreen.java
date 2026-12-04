package com.smartcampus.mobile;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.graphics.Color;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Full Interactive Campus Navigation System:
 * - Interactive 2D Campus Map with tap-to-select pins and route polyline
 * - Search locations, filter by building/category & floor
 * - Turn-by-turn directions with distance, walk time, and accessible/lift mode
 * - Emergency shortcuts (Medical Room, Assembly Point, Exits)
 * - Admin interface to add, edit, and remove campus locations & paths
 */
public final class CampusNavigationScreen {
    private static final String[] LOCATION_TYPES = {
        "ACADEMIC_BLOCK", "DEPARTMENT", "COMPUTER_LAB", "SCIENCE_LAB", "CLASSROOM",
        "LIBRARY", "AUDITORIUM", "SEMINAR_HALL", "EXAM_DEPT", "PRINCIPAL_OFFICE",
        "FACULTY_ROOMS", "ADMIN_OFFICE", "CANTEEN", "SPORTS", "PARKING",
        "HOSTEL", "MEDICAL", "WASHROOM", "ENTRANCE", "EXIT", "EMERGENCY_ASSEMBLY", "BUS_STOP"
    };

    private CampusNavigationScreen() {}

    public static void render(Activity act, ApiClient api, LinearLayout container, String role, String preselectToCode, Runnable reload) {
        LinearLayout loading = UIHelper.createCard(act);
        loading.addView(UIHelper.createSubtitle(act, "Loading interactive campus map...", 13));
        container.addView(loading);

        api.get("/api/navigation/locations", new ApiClient.Callback() {
            @Override public void onSuccess(String locRes) {
                api.get("/api/navigation/paths", new ApiClient.Callback() {
                    @Override public void onSuccess(String pathRes) {
                        container.removeView(loading);
                        buildUi(act, api, container, role, locRes, pathRes, preselectToCode, reload);
                    }
                    @Override public void onError(String err) {
                        container.removeView(loading);
                        buildUi(act, api, container, role, locRes, "[]", preselectToCode, reload);
                    }
                });
            }
            @Override public void onError(String err) {
                loading.removeAllViews();
                loading.addView(UIHelper.createSubtitle(act, "Unable to load campus locations: " + err, 13));
            }
        });
    }

    private static void buildUi(Activity act, ApiClient api, LinearLayout container, String role,
                                String locRes, String pathRes, String preselectToCode, Runnable reload) {
        final List<JSONObject> locations = new ArrayList<>();
        final List<JSONObject> paths = new ArrayList<>();
        try {
            JSONArray la = new JSONArray(locRes);
            for (int i = 0; i < la.length(); i++) locations.add(la.getJSONObject(i));
            JSONArray pa = new JSONArray(pathRes);
            for (int i = 0; i < pa.length(); i++) paths.add(pa.getJSONObject(i));
        } catch (Exception ignored) {}

        // 1. Emergency Location Shortcuts
        LinearLayout shortcutCard = UIHelper.createGlassCard(act, MuiTheme.skySoft(act), MuiTheme.skyBorder(act), MuiTheme.Shape.RADIUS_LG);
        shortcutCard.addView(UIHelper.createOverline(act, "EMERGENCY & QUICK SHORTCUTS", MuiTheme.accentText(act)));
        HorizontalScrollView hsv = new HorizontalScrollView(act);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setPadding(0, UIHelper.dp(act, 8), 0, 0);
        LinearLayout shortcutRow = new LinearLayout(act);
        shortcutRow.setOrientation(LinearLayout.HORIZONTAL);
        hsv.addView(shortcutRow);
        shortcutCard.addView(hsv);
        container.addView(shortcutCard);

        // 2. Interactive Map Canvas
        LinearLayout mapCard = UIHelper.createCard(act);
        mapCard.addView(UIHelper.createTitle(act, "Interactive Campus Map", 16));
        TextView tapHint = UIHelper.createSubtitle(act, "Tap any pin on the map to view building/floor info or set destination", 12);
        tapHint.setPadding(0, UIHelper.dp(act, 2), 0, UIHelper.dp(act, 10));
        mapCard.addView(tapHint);

        CampusMapView mapView = new CampusMapView(act);
        mapView.setLayoutParams(new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            UIHelper.dp(act, 240)
        ));
        mapView.setData(locations, paths);
        mapCard.addView(mapView);

        TextView selectedInfoTv = UIHelper.createSubtitle(act, "No pin selected yet.", 12);
        selectedInfoTv.setPadding(0, UIHelper.dp(act, 8), 0, 0);
        mapCard.addView(selectedInfoTv);
        container.addView(mapCard);

        // 3. Route Planner Card
        LinearLayout routeCard = UIHelper.createCard(act);
        routeCard.addView(UIHelper.createTitle(act, "Directions & Accessible Route", 16));

        List<String> labels = new ArrayList<>();
        List<String> codes = new ArrayList<>();
        for (JSONObject l : locations) {
            String code = l.optString("code", l.optString("id", ""));
            codes.add(code);
            labels.add(l.optString("name", code) + " (" + l.optString("building", "") + " · Fl " + l.optString("floor", "") + ")");
        }

        Spinner fromSpinner = new Spinner(act);
        Spinner toSpinner = new Spinner(act);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(act, android.R.layout.simple_spinner_dropdown_item, labels);
        fromSpinner.setAdapter(adapter);
        toSpinner.setAdapter(adapter);
        if (codes.size() > 1) toSpinner.setSelection(1);
        if (preselectToCode != null && !preselectToCode.isEmpty()) {
            int idx = codes.indexOf(preselectToCode);
            if (idx >= 0) toSpinner.setSelection(idx);
        }

        TextView fromLbl = UIHelper.createSubtitle(act, "From Location", 12);
        fromLbl.setPadding(0, UIHelper.dp(act, 8), 0, UIHelper.dp(act, 2));
        routeCard.addView(fromLbl);
        routeCard.addView(fromSpinner);

        TextView toLbl = UIHelper.createSubtitle(act, "Destination", 12);
        toLbl.setPadding(0, UIHelper.dp(act, 8), 0, UIHelper.dp(act, 2));
        routeCard.addView(toLbl);
        routeCard.addView(toSpinner);

        CheckBox accCb = new CheckBox(act);
        accCb.setText("Accessible / Lift-only route");
        accCb.setTextColor(MuiTheme.ink(act));
        accCb.setPadding(0, UIHelper.dp(act, 6), 0, UIHelper.dp(act, 6));
        routeCard.addView(accCb);

        TextView routeOut = UIHelper.createSubtitle(act, "Tap Get Directions to view route steps and walking distance.", 12);
        routeOut.setPadding(0, UIHelper.dp(act, 8), 0, 0);

        Runnable computeRoute = () -> {
            if (codes.isEmpty()) return;
            String fromCode = codes.get(Math.max(0, fromSpinner.getSelectedItemPosition()));
            String toCode = codes.get(Math.max(0, toSpinner.getSelectedItemPosition()));
            routeOut.setText("Calculating route...");
            try {
                String q = "/api/navigation/route?from=" + URLEncoder.encode(fromCode, "UTF-8")
                    + "&to=" + URLEncoder.encode(toCode, "UTF-8")
                    + "&accessible=" + accCb.isChecked();
                api.get(q, new ApiClient.Callback() {
                    @Override public void onSuccess(String res) {
                        try {
                            JSONObject j = new JSONObject(res);
                            JSONArray steps = j.optJSONArray("steps");
                            List<String> pathCodes = new ArrayList<>();
                            StringBuilder sb = new StringBuilder();
                            sb.append("Distance: ~").append(j.optLong("distance_metres")).append(" m");
                            long mins = j.optLong("estimated_walk_minutes", 0);
                            if (mins > 0) sb.append(" · ~").append(mins).append(" min walk");
                            sb.append(j.optBoolean("accessible") ? " (Accessible)\n\n" : "\n\n");
                            if (steps != null) {
                                for (int i = 0; i < steps.length(); i++) {
                                    JSONObject s = steps.getJSONObject(i);
                                    pathCodes.add(s.optString("code", s.optString("id", "")));
                                    sb.append(i + 1).append(". ").append(s.optString("name"))
                                      .append(" (").append(s.optString("building")).append(", Fl ").append(s.optString("floor")).append(")");
                                    String mode = s.optString("travel_mode", "");
                                    if (!mode.isEmpty()) {
                                        sb.append(" — ").append(mode).append(" ").append(s.optString("from_previous_metres", "0")).append("m");
                                    }
                                    sb.append("\n");
                                }
                            }
                            mapView.setActiveRoute(pathCodes);
                            routeOut.setTextColor(MuiTheme.ink(act));
                            routeOut.setText(sb.toString().trim());
                        } catch (Exception ignored) {}
                    }
                    @Override public void onError(String err) {
                        mapView.setActiveRoute(null);
                        routeOut.setTextColor(MuiTheme.Palette.ERROR);
                        routeOut.setText("Route error: " + err);
                    }
                });
            } catch (Exception ignored) {}
        };

        Button dirBtn = UIHelper.createPrimaryButton(act, "Get Directions", MuiTheme.Palette.BLUE_MAIN);
        dirBtn.setOnClickListener(v -> computeRoute.run());
        routeCard.addView(dirBtn);
        routeCard.addView(routeOut);
        container.addView(routeCard);

        // Wire shortcut buttons
        String[][] shortcuts = {
            {"🏥 Medical Room", "health"},
            {"🚨 Assembly Point", "assembly-point"},
            {"🛡️ Main Gate", "gate"},
            {"🚪 East Exit", "east-exit"},
            {"📚 Library", "library"}
        };
        for (String[] sc : shortcuts) {
            Button b = UIHelper.createChipButton(act, sc[0], false);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            blp.setMargins(0, 0, UIHelper.dp(act, 8), 0);
            b.setLayoutParams(blp);
            b.setOnClickListener(v -> {
                int idx = codes.indexOf(sc[1]);
                if (idx >= 0) {
                    toSpinner.setSelection(idx);
                    mapView.setSelectedCode(sc[1]);
                    computeRoute.run();
                } else {
                    Toast.makeText(act, "Configure '" + sc[1] + "' in campus locations first.", Toast.LENGTH_SHORT).show();
                }
            });
            shortcutRow.addView(b);
        }

        mapView.setOnNodeTapListener(node -> {
            String code = node.optString("code", node.optString("id", ""));
            int idx = codes.indexOf(code);
            if (idx >= 0) toSpinner.setSelection(idx);
            String acc = "false".equalsIgnoreCase(node.optString("accessible", "true")) ? "Stairs/Limited" : "Accessible";
            selectedInfoTv.setText(node.optString("name") + " · " + node.optString("building")
                + " (Floor " + node.optString("floor") + ") · " + acc + " · QR: " + node.optString("qr"));
        });

        // 4. Admin Controls (Add Location & Add Path)
        if ("ADMIN".equals(role)) {
            LinearLayout adminRow = new LinearLayout(act);
            adminRow.setOrientation(LinearLayout.HORIZONTAL);
            adminRow.setPadding(0, 0, 0, UIHelper.dp(act, 10));

            Button addLocBtn = UIHelper.createPrimaryButton(act, "+ Add Location", MuiTheme.Palette.BLUE_MAIN);
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            alp.setMargins(0, 0, UIHelper.dp(act, 8), 0);
            addLocBtn.setLayoutParams(alp);
            addLocBtn.setOnClickListener(v -> showEditLocationDialog(act, api, null, reload));
            adminRow.addView(addLocBtn);

            Button addPathBtn = UIHelper.createTonalButton(act, "+ Connect Path", MuiTheme.skySoft(act), MuiTheme.accentText(act));
            addPathBtn.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            addPathBtn.setOnClickListener(v -> showAddPathDialog(act, api, locations, reload));
            adminRow.addView(addPathBtn);
            container.addView(adminRow);
        }

        // 5. Search & Filter Directory
        EditText[] searchHolder = new EditText[1];
        container.addView(UIHelper.createSearchBar(act, "Search blocks, labs, rooms, washrooms...", searchHolder));

        final String[] selectedCat = {"ALL"};
        final String[] selectedFloor = {"ALL"};

        HorizontalScrollView catScroll = new HorizontalScrollView(act);
        catScroll.setHorizontalScrollBarEnabled(false);
        catScroll.setPadding(0, 0, 0, UIHelper.dp(act, 8));
        LinearLayout catRow = new LinearLayout(act);
        catRow.setOrientation(LinearLayout.HORIZONTAL);
        catScroll.addView(catRow);
        container.addView(catScroll);

        HorizontalScrollView floorScroll = new HorizontalScrollView(act);
        floorScroll.setHorizontalScrollBarEnabled(false);
        floorScroll.setPadding(0, 0, 0, UIHelper.dp(act, 10));
        LinearLayout floorRow = new LinearLayout(act);
        floorRow.setOrientation(LinearLayout.HORIZONTAL);
        floorScroll.addView(floorRow);
        container.addView(floorScroll);

        LinearLayout listWrap = new LinearLayout(act);
        listWrap.setOrientation(LinearLayout.VERTICAL);
        container.addView(listWrap);

        Set<String> floorSet = new LinkedHashSet<>();
        floorSet.add("ALL");
        for (JSONObject l : locations) {
            String fl = l.optString("floor", "").trim();
            if (!fl.isEmpty()) floorSet.add(fl);
        }

        String[][] catBuckets = {
            {"All", "ALL"},
            {"Academic", "ACADEMIC"},
            {"Labs", "LAB"},
            {"Admin & Offices", "ADMIN"},
            {"Facilities", "FACILITY"},
            {"Emergency", "EMERGENCY"}
        };

        Runnable renderList = new Runnable() {
            @Override public void run() {
                // rebuild filter chips active styling
                catRow.removeAllViews();
                for (String[] cb : catBuckets) {
                    Button chip = UIHelper.createChipButton(act, cb[0], cb[1].equals(selectedCat[0]));
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                    lp.setMargins(0, 0, UIHelper.dp(act, 6), 0);
                    chip.setLayoutParams(lp);
                    chip.setOnClickListener(v -> { selectedCat[0] = cb[1]; this.run(); });
                    catRow.addView(chip);
                }
                floorRow.removeAllViews();
                for (String fl : floorSet) {
                    Button chip = UIHelper.createChipButton(act, "ALL".equals(fl) ? "All Floors" : "Floor " + fl, fl.equals(selectedFloor[0]));
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                    lp.setMargins(0, 0, UIHelper.dp(act, 6), 0);
                    chip.setLayoutParams(lp);
                    chip.setOnClickListener(v -> { selectedFloor[0] = fl; this.run(); });
                    floorRow.addView(chip);
                }

                listWrap.removeAllViews();
                String q = searchHolder[0].getText().toString().trim().toLowerCase(Locale.US);
                int shown = 0;
                for (JSONObject l : locations) {
                    String type = l.optString("type", "").toUpperCase(Locale.US);
                    String floor = l.optString("floor", "");
                    if (!"ALL".equals(selectedFloor[0]) && !selectedFloor[0].equalsIgnoreCase(floor)) continue;
                    if (!matchesCatBucket(type, selectedCat[0])) continue;
                    if (!q.isEmpty()) {
                        String hay = (l.optString("name") + " " + type + " " + l.optString("building") + " " + floor + " " + l.optString("description")).toLowerCase(Locale.US);
                        if (!hay.contains(q)) continue;
                    }
                    shown++;
                    String code = l.optString("code", l.optString("id", ""));
                    LinearLayout card = UIHelper.createCard(act);
                    card.addView(UIHelper.createBadge(act, type + " · Floor " + floor,
                        ("MEDICAL".equals(type) || "EMERGENCY_ASSEMBLY".equals(type)) ? UIHelper.BadgeTone.ERROR : UIHelper.BadgeTone.BLUE));
                    TextView nameTv = UIHelper.createTitle(act, l.optString("name", ""), 15);
                    nameTv.setPadding(0, UIHelper.dp(act, 6), 0, UIHelper.dp(act, 2));
                    card.addView(nameTv);
                    card.addView(UIHelper.createSubtitle(act, l.optString("building", "") + " · QR " + l.optString("qr", "")
                        + ("false".equalsIgnoreCase(l.optString("accessible", "true")) ? " · Stairs only" : " · Accessible"), 12));
                    if (!l.optString("description", "").isEmpty()) {
                        card.addView(UIHelper.createSubtitle(act, l.optString("description", ""), 12));
                    }
                    if (!l.optString("latitude", "").isEmpty()) {
                        card.addView(UIHelper.createSubtitle(act, "Surveyed GPS: " + l.optString("latitude") + ", " + l.optString("longitude"), 11));
                    }

                    LinearLayout btnRow = new LinearLayout(act);
                    btnRow.setOrientation(LinearLayout.HORIZONTAL);
                    btnRow.setPadding(0, UIHelper.dp(act, 10), 0, 0);

                    Button navHere = UIHelper.createTonalButton(act, "Navigate Here", MuiTheme.skySoft(act), MuiTheme.accentText(act));
                    navHere.setTextSize(12);
                    navHere.setOnClickListener(v -> {
                        int idx = codes.indexOf(code);
                        if (idx >= 0) {
                            toSpinner.setSelection(idx);
                            mapView.setSelectedCode(code);
                            computeRoute.run();
                        }
                    });
                    btnRow.addView(navHere);

                    if ("ADMIN".equals(role)) {
                        Button editBtn = UIHelper.createOutlinedButton(act, "Edit", MuiTheme.Palette.BLUE_DARK);
                        editBtn.setTextSize(12);
                        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                        elp.setMargins(UIHelper.dp(act, 8), 0, 0, 0);
                        editBtn.setLayoutParams(elp);
                        editBtn.setOnClickListener(v -> showEditLocationDialog(act, api, l, reload));
                        btnRow.addView(editBtn);

                        Button delBtn = UIHelper.createTonalButton(act, "Delete", MuiTheme.Palette.ERROR_BG, MuiTheme.Palette.ERROR);
                        delBtn.setTextSize(12);
                        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                        dlp.setMargins(UIHelper.dp(act, 8), 0, 0, 0);
                        delBtn.setLayoutParams(dlp);
                        String locId = l.optString("id", code);
                        delBtn.setOnClickListener(v -> new AlertDialog.Builder(act)
                            .setTitle("Delete Location")
                            .setMessage("Remove " + l.optString("name") + " from campus map?")
                            .setPositiveButton("Delete", (d, w) -> api.delete("/api/navigation/locations?id=" + locId, new ApiClient.Callback() {
                                @Override public void onSuccess(String r) { Toast.makeText(act, "Location removed", Toast.LENGTH_SHORT).show(); if (reload != null) reload.run(); }
                                @Override public void onError(String err) { Toast.makeText(act, err, Toast.LENGTH_LONG).show(); }
                            }))
                            .setNegativeButton("Cancel", null).show());
                        btnRow.addView(delBtn);
                    }
                    card.addView(btnRow);
                    listWrap.addView(card);
                }
                if (shown == 0) {
                    LinearLayout empty = UIHelper.createCard(act);
                    empty.addView(UIHelper.createSubtitle(act, "No campus locations match this filter.", 13));
                    listWrap.addView(empty);
                }
            }
        };

        searchHolder[0].addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { renderList.run(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        renderList.run();

        if (preselectToCode != null && !preselectToCode.isEmpty()) {
            computeRoute.run();
        }
    }

    private static boolean matchesCatBucket(String type, String bucket) {
        if ("ALL".equals(bucket)) return true;
        if ("ACADEMIC".equals(bucket)) return type.contains("ACADEMIC") || type.contains("DEPARTMENT") || type.contains("CLASSROOM") || type.contains("LIBRARY") || type.contains("AUDITORIUM") || type.contains("SEMINAR");
        if ("LAB".equals(bucket)) return type.contains("LAB");
        if ("ADMIN".equals(bucket)) return type.contains("ADMIN") || type.contains("PRINCIPAL") || type.contains("EXAM") || type.contains("FACULTY") || type.contains("OFFICE");
        if ("EMERGENCY".equals(bucket)) return type.contains("MEDICAL") || type.contains("EMERGENCY") || type.contains("EXIT") || type.contains("ENTRANCE");
        if ("FACILITY".equals(bucket)) return type.contains("CANTEEN") || type.contains("HOSTEL") || type.contains("SPORTS") || type.contains("PARKING") || type.contains("WASHROOM") || type.contains("BUS");
        return true;
    }

    private static void showEditLocationDialog(Activity act, ApiClient api, JSONObject existing, Runnable reload) {
        LinearLayout body = new LinearLayout(act);
        Dialog dialog = MobileModules.createDialog(act, body);
        body.addView(UIHelper.createTitle(act, existing == null ? "Add Campus Location" : "Edit Campus Location", 18));

        EditText codeF = UIHelper.createInputField(act, "Unique code (e.g. robotics-lab)", false);
        EditText nameF = UIHelper.createInputField(act, "Location Name", false);
        Spinner typeSpinner = new Spinner(act);
        typeSpinner.setAdapter(new ArrayAdapter<>(act, android.R.layout.simple_spinner_dropdown_item, LOCATION_TYPES));
        EditText bldgF = UIHelper.createInputField(act, "Building (e.g. Block A)", false);
        EditText floorF = UIHelper.createInputField(act, "Floor (e.g. Ground, 1, 2)", false);
        EditText xF = UIHelper.createInputField(act, "Diagram X (-40 to 220)", false);
        EditText yF = UIHelper.createInputField(act, "Diagram Y (-60 to 160)", false);
        EditText latF = UIHelper.createInputField(act, "Real Surveyed Latitude (optional)", false);
        EditText lngF = UIHelper.createInputField(act, "Real Surveyed Longitude (optional)", false);
        EditText descF = UIHelper.createInputField(act, "Description / Room details", false);
        CheckBox accCb = new CheckBox(act);
        accCb.setText("Wheelchair / Lift Accessible");
        accCb.setTextColor(MuiTheme.ink(act));
        accCb.setChecked(true);

        if (existing != null) {
            codeF.setText(existing.optString("code", ""));
            nameF.setText(existing.optString("name", ""));
            String t = existing.optString("type", "ACADEMIC_BLOCK");
            for (int i = 0; i < LOCATION_TYPES.length; i++) {
                if (LOCATION_TYPES[i].equalsIgnoreCase(t)) { typeSpinner.setSelection(i); break; }
            }
            bldgF.setText(existing.optString("building", ""));
            floorF.setText(existing.optString("floor", "Ground"));
            xF.setText(existing.optString("x", "50"));
            yF.setText(existing.optString("y", "50"));
            latF.setText(existing.optString("latitude", ""));
            lngF.setText(existing.optString("longitude", ""));
            descF.setText(existing.optString("description", ""));
            accCb.setChecked(!"false".equalsIgnoreCase(existing.optString("accessible", "true")));
        } else {
            floorF.setText("Ground");
            xF.setText("80");
            yF.setText("50");
        }

        UIHelper.addLabeledInput(act, body, "Code", codeF);
        UIHelper.addLabeledInput(act, body, "Name", nameF);
        TextView tLbl = UIHelper.createSubtitle(act, "Category", 12);
        body.addView(tLbl);
        body.addView(typeSpinner);
        UIHelper.addLabeledInput(act, body, "Building", bldgF);
        UIHelper.addLabeledInput(act, body, "Floor", floorF);
        UIHelper.addLabeledInput(act, body, "Diagram X", xF);
        UIHelper.addLabeledInput(act, body, "Diagram Y", yF);
        UIHelper.addLabeledInput(act, body, "Surveyed Latitude (Optional)", latF);
        UIHelper.addLabeledInput(act, body, "Surveyed Longitude (Optional)", lngF);
        UIHelper.addLabeledInput(act, body, "Description", descF);
        body.addView(accCb);

        Button saveBtn = UIHelper.createPrimaryButton(act, "Save Location", MuiTheme.Palette.BLUE_MAIN);
        saveBtn.setOnClickListener(v -> {
            try {
                JSONObject req = new JSONObject();
                if (existing != null) req.put("id", existing.optString("id", ""));
                req.put("code", codeF.getText().toString().trim());
                req.put("name", nameF.getText().toString().trim());
                req.put("type", typeSpinner.getSelectedItem().toString());
                req.put("building", bldgF.getText().toString().trim());
                req.put("floor", floorF.getText().toString().trim());
                req.put("x", xF.getText().toString().trim());
                req.put("y", yF.getText().toString().trim());
                req.put("latitude", latF.getText().toString().trim());
                req.put("longitude", lngF.getText().toString().trim());
                req.put("accessible", String.valueOf(accCb.isChecked()));
                req.put("description", descF.getText().toString().trim());
                api.post("/api/navigation/locations", req.toString(), new ApiClient.Callback() {
                    @Override public void onSuccess(String r) {
                        dialog.dismiss();
                        Toast.makeText(act, "Campus location saved", Toast.LENGTH_SHORT).show();
                        if (reload != null) reload.run();
                    }
                    @Override public void onError(String err) { Toast.makeText(act, err, Toast.LENGTH_LONG).show(); }
                });
            } catch (Exception ignored) {}
        });
        body.addView(saveBtn);
        dialog.show();
    }

    private static void showAddPathDialog(Activity act, ApiClient api, List<JSONObject> locations, Runnable reload) {
        if (locations.size() < 2) {
            Toast.makeText(act, "Add at least two locations first.", Toast.LENGTH_SHORT).show();
            return;
        }
        LinearLayout body = new LinearLayout(act);
        Dialog dialog = MobileModules.createDialog(act, body);
        body.addView(UIHelper.createTitle(act, "Connect Campus Path", 18));

        List<String> names = new ArrayList<>();
        List<String> codes = new ArrayList<>();
        for (JSONObject l : locations) {
            codes.add(l.optString("code", l.optString("id", "")));
            names.add(l.optString("name", ""));
        }
        Spinner fromSp = new Spinner(act);
        Spinner toSp = new Spinner(act);
        ArrayAdapter<String> ad = new ArrayAdapter<>(act, android.R.layout.simple_spinner_dropdown_item, names);
        fromSp.setAdapter(ad);
        toSp.setAdapter(ad);
        toSp.setSelection(1);

        EditText metresF = UIHelper.createInputField(act, "Walking distance in metres", false);
        metresF.setText("45");
        String[] modes = {"WALK", "CORRIDOR", "LIFT", "STAIRS"};
        Spinner modeSp = new Spinner(act);
        modeSp.setAdapter(new ArrayAdapter<>(act, android.R.layout.simple_spinner_dropdown_item, modes));
        CheckBox accCb = new CheckBox(act);
        accCb.setText("Accessible / Step-free path");
        accCb.setTextColor(MuiTheme.ink(act));
        accCb.setChecked(true);

        body.addView(UIHelper.createSubtitle(act, "From", 12));
        body.addView(fromSp);
        body.addView(UIHelper.createSubtitle(act, "To", 12));
        body.addView(toSp);
        UIHelper.addLabeledInput(act, body, "Distance (metres)", metresF);
        body.addView(UIHelper.createSubtitle(act, "Travel Mode", 12));
        body.addView(modeSp);
        body.addView(accCb);

        Button saveBtn = UIHelper.createPrimaryButton(act, "Add Route Edge", MuiTheme.Palette.BLUE_MAIN);
        saveBtn.setOnClickListener(v -> {
            try {
                JSONObject req = new JSONObject();
                req.put("from_code", codes.get(fromSp.getSelectedItemPosition()));
                req.put("to_code", codes.get(toSp.getSelectedItemPosition()));
                req.put("metres", metresF.getText().toString().trim());
                req.put("mode", modeSp.getSelectedItem().toString());
                req.put("accessible", String.valueOf(accCb.isChecked()));
                api.post("/api/navigation/paths", req.toString(), new ApiClient.Callback() {
                    @Override public void onSuccess(String r) {
                        dialog.dismiss();
                        Toast.makeText(act, "Campus path added", Toast.LENGTH_SHORT).show();
                        if (reload != null) reload.run();
                    }
                    @Override public void onError(String err) { Toast.makeText(act, err, Toast.LENGTH_LONG).show(); }
                });
            } catch (Exception ignored) {}
        });
        body.addView(saveBtn);
        dialog.show();
    }
}
