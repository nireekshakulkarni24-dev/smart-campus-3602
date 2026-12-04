package com.smartcampus.mobile;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {
    private ApiClient api;
    private FrameLayout rootFrame;
    private ScrollView mainScroll;
    private LinearLayout mainContentArea;
    private LinearLayout floatingNav;
    private String currentTab = "home";
    private String studentName = "Campus User";
    private String userRole = "STUDENT";
    private String userUsername = "";

    private final List<JSONObject> directoryList = new ArrayList<>();
    private String currentDirectoryFilter = "ALL";
    private Button chipAllBtn, chipStudentBtn, chipFacultyBtn;
    private LinearLayout directoryContainerRef;
    private String academicsFilter = "ALL";
    private boolean inRootTab = true;

    private static final class HubModule {
        final int iconRes;
        final int circleBg;
        final int iconTint;
        final String title;
        final String subtitle;
        final View.OnClickListener action;

        HubModule(int iconRes, int circleBg, int iconTint, String title, String subtitle, View.OnClickListener action) {
            this.iconRes = iconRes;
            this.circleBg = circleBg;
            this.iconTint = iconTint;
            this.title = title;
            this.subtitle = subtitle;
            this.action = action;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        api = new ApiClient(this);
        api.setSessionExpiredListener(reason -> runOnUiThread(() -> {
            Toast.makeText(MainActivity.this, "Session expired. Please sign in again.", Toast.LENGTH_LONG).show();
            showLoginView();
        }));
        showSplashAndConnect();
    }

    @Override
    public void onBackPressed() {
        if (floatingNav != null && !inRootTab) {
            inRootTab = true;
            refreshCurrentTab();
            return;
        }
        super.onBackPressed();
    }

    private void setStatusBarColorSafe(int color, boolean lightIcons) {
        if (getWindow() != null) {
            getWindow().setStatusBarColor(color);
            View decor = getWindow().getDecorView();
            int flags = decor.getSystemUiVisibility();
            if (lightIcons) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            } else {
                flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            }
            decor.setSystemUiVisibility(flags);
        }
    }

    // ==========================================
    // 1. SPLASH SCREEN & AUTOMATIC CLOUD CONNECT
    // ==========================================
    private void showSplashAndConnect() {
        setTheme(R.style.AppTheme);
        setStatusBarColorSafe(MuiTheme.Palette.BLUE_DEEP, false);

        FrameLayout frame = new FrameLayout(this);
        frame.setBackground(new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{Color.parseColor("#0B1F52"), MuiTheme.Palette.BLUE_SAPPHIRE, MuiTheme.Palette.BLUE_DEEP}
        ));

        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER);
        int pad = UIHelper.dp(this, 28);
        center.setPadding(pad, pad, pad, pad);
        center.setLayoutParams(new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        ImageView emblem = new ImageView(this);
        emblem.setImageResource(R.drawable.ic_campus_emblem);
        int eSize = UIHelper.dp(this, 92);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(eSize, eSize);
        elp.setMargins(0, 0, 0, UIHelper.dp(this, 16));
        emblem.setLayoutParams(elp);
        center.addView(emblem);

        TextView uni = UIHelper.createBadge(this, "GM UNIVERSITY", UIHelper.BadgeTone.BLUE);
        center.addView(uni);

        TextView title = new TextView(this);
        title.setText("SMART CAMPUS 360");
        title.setTextSize(26);
        title.setTextColor(Color.WHITE);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, UIHelper.dp(this, 12), 0, UIHelper.dp(this, 4));
        center.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Unified Campus & Navigation Platform");
        sub.setTextSize(13);
        sub.setTextColor(Color.parseColor("#DBEAFE"));
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, 0, 0, UIHelper.dp(this, 28));
        center.addView(sub);

        ProgressBar spinner = new ProgressBar(this);
        spinner.getIndeterminateDrawable().setColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN);
        center.addView(spinner);

        TextView statusTv = new TextView(this);
        statusTv.setText("Connecting to Smart Campus Cloud...");
        statusTv.setTextSize(13);
        statusTv.setTextColor(Color.parseColor("#E2E8F0"));
        statusTv.setGravity(Gravity.CENTER);
        statusTv.setPadding(0, UIHelper.dp(this, 14), 0, UIHelper.dp(this, 16));
        center.addView(statusTv);

        Button retryBtn = UIHelper.createTonalButton(this, "Retry Connection", Color.WHITE, MuiTheme.Palette.BLUE_DARK);
        retryBtn.setVisibility(View.GONE);
        center.addView(retryBtn);

        frame.addView(center);
        setContentView(frame);
        UIHelper.fadeIn(center);

        Runnable attemptConnect = new Runnable() {
            @Override public void run() {
                spinner.setVisibility(View.VISIBLE);
                retryBtn.setVisibility(View.GONE);
                statusTv.setText("Connecting to Smart Campus Cloud...");
                api.checkBackendHealth(new ApiClient.Callback() {
                    @Override public void onSuccess(String response) {
                        if (!api.getToken().isEmpty() && api.isRememberMe()) {
                            statusTv.setText("Restoring your campus session...");
                            api.refreshSession(new ApiClient.Callback() {
                                @Override public void onSuccess(String res) {
                                    try {
                                        JSONObject j = new JSONObject(res);
                                        studentName = j.optString("name", api.getSavedName());
                                        userRole = j.optString("role", api.getSavedRole());
                                        userUsername = j.optString("username", api.getSavedUsername());
                                    } catch (Exception ignored) {
                                        studentName = api.getSavedName();
                                        userRole = api.getSavedRole();
                                        userUsername = api.getSavedUsername();
                                    }
                                    showAppShell();
                                }
                                @Override public void onError(String err) {
                                    api.clearSession();
                                    showLoginView();
                                }
                            });
                        } else {
                            api.clearSession();
                            showLoginView();
                        }
                    }

                    @Override public void onError(String error) {
                        spinner.setVisibility(View.GONE);
                        statusTv.setText(error);
                        retryBtn.setVisibility(View.VISIBLE);
                    }
                });
            }
        };

        retryBtn.setOnClickListener(v -> attemptConnect.run());
        attemptConnect.run();
    }

    // ==========================================
    // 2. DIRECT LOGIN SCREEN (Zero Server/IP Config)
    // ==========================================
    private void showLoginView() {
        setTheme(R.style.AppTheme);
        setStatusBarColorSafe(MuiTheme.Palette.BLUE_DEEP, false);

        FrameLayout frame = new FrameLayout(this);

        ImageView bgPhoto = new ImageView(this);
        bgPhoto.setImageResource(R.drawable.campus_hero);
        bgPhoto.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bgPhoto.setLayoutParams(new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        frame.addView(bgPhoto);

        View tintOverlay = new View(this);
        tintOverlay.setBackground(new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{Color.parseColor("#BF0F2B6B"), Color.parseColor("#8C1E56C5"), Color.parseColor("#E60B1F4D")}
        ));
        tintOverlay.setLayoutParams(new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        frame.addView(tintOverlay);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setLayoutParams(new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        int p = UIHelper.dp(this, 22);
        layout.setPadding(p, UIHelper.dp(this, 36), p, UIHelper.dp(this, 28));
        scroll.addView(layout);

        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.VERTICAL);
        brand.setGravity(Gravity.CENTER_HORIZONTAL);
        brand.setPadding(0, 0, 0, UIHelper.dp(this, 22));

        ImageView emblem = new ImageView(this);
        emblem.setImageResource(R.drawable.ic_campus_emblem);
        int emblemSize = UIHelper.dp(this, 72);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(emblemSize, emblemSize);
        elp.setMargins(0, 0, 0, UIHelper.dp(this, 12));
        emblem.setLayoutParams(elp);
        brand.addView(emblem);

        brand.addView(UIHelper.createBadge(this, "GM UNIVERSITY", UIHelper.BadgeTone.BLUE));

        TextView title = new TextView(this);
        title.setText("Smart Campus 360");
        title.setTextSize(27);
        title.setTextColor(Color.WHITE);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, UIHelper.dp(this, 8), 0, UIHelper.dp(this, 2));
        brand.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Sign in to access your university dashboard");
        subtitle.setTextSize(13);
        subtitle.setTextColor(Color.parseColor("#DBEAFE"));
        subtitle.setGravity(Gravity.CENTER);
        brand.addView(subtitle);
        layout.addView(brand);

        LinearLayout card = UIHelper.createGlassCard(this, MuiTheme.cardStrongSurface(this), MuiTheme.cardBorder(this), MuiTheme.Shape.RADIUS_XL);
        int cp = UIHelper.dp(this, 22);
        card.setPadding(cp, cp, cp, cp);

        card.addView(UIHelper.createTitle(this, "Campus Sign In", 20));
        TextView loginSub = UIHelper.createSubtitle(this, "Enter your university email, username, or student ID", 12);
        loginSub.setPadding(0, UIHelper.dp(this, 2), 0, UIHelper.dp(this, 16));
        card.addView(loginSub);

        EditText userField = UIHelper.createInputField(this, "Email or Student ID", false);
        UIHelper.addLabeledInput(this, card, "Email / Student ID", userField);

        EditText passField = UIHelper.createInputField(this, "Password", true);
        LinearLayout passRow = new LinearLayout(this);
        passRow.setOrientation(LinearLayout.HORIZONTAL);
        passRow.setGravity(Gravity.CENTER_VERTICAL);
        passField.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        Button togglePassBtn = UIHelper.createTonalButton(this, "Show", MuiTheme.skySoft(this), MuiTheme.accentText(this));
        togglePassBtn.setTextSize(12);
        LinearLayout.LayoutParams tpLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tpLp.setMargins(UIHelper.dp(this, 8), 0, 0, UIHelper.dp(this, 10));
        togglePassBtn.setLayoutParams(tpLp);
        final boolean[] passVisible = {false};
        togglePassBtn.setOnClickListener(v -> {
            passVisible[0] = !passVisible[0];
            passField.setInputType(passVisible[0]
                ? (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
                : (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD));
            passField.setSelection(passField.getText().length());
            togglePassBtn.setText(passVisible[0] ? "Hide" : "Show");
        });
        passRow.addView(passField);
        passRow.addView(togglePassBtn);
        TextView passLbl = UIHelper.createTitle(this, "Password", 12);
        passLbl.setTextColor(MuiTheme.muted(this));
        passLbl.setPadding(UIHelper.dp(this, 4), 0, 0, UIHelper.dp(this, 5));
        card.addView(passLbl);
        card.addView(passRow);

        LinearLayout optsRow = new LinearLayout(this);
        optsRow.setOrientation(LinearLayout.HORIZONTAL);
        optsRow.setGravity(Gravity.CENTER_VERTICAL);
        optsRow.setPadding(0, 0, 0, UIHelper.dp(this, 12));
        CheckBox rememberCheck = new CheckBox(this);
        rememberCheck.setText("Keep me signed in");
        rememberCheck.setChecked(api.isRememberMe());
        rememberCheck.setTextColor(MuiTheme.ink(this));
        rememberCheck.setTextSize(12);
        rememberCheck.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        optsRow.addView(rememberCheck);

        TextView forgotLink = UIHelper.createSubtitle(this, "Forgot Password?", 12);
        forgotLink.setTextColor(MuiTheme.Palette.BLUE_MAIN);
        forgotLink.setOnClickListener(v -> MobileModules.showForgotPasswordDialog(this, api));
        optsRow.addView(forgotLink);
        card.addView(optsRow);

        Button loginBtn = UIHelper.createPrimaryButton(this, "Sign In", MuiTheme.Palette.BLUE_MAIN);
        LinearLayout.LayoutParams lbp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lbp.setMargins(0, UIHelper.dp(this, 4), 0, UIHelper.dp(this, 10));
        loginBtn.setLayoutParams(lbp);
        card.addView(loginBtn);

        Button registerBtn = UIHelper.createOutlinedButton(this, "New Student? Create Account", MuiTheme.Palette.BLUE_DARK);
        registerBtn.setLayoutParams(lbp);
        registerBtn.setOnClickListener(v -> MobileModules.showRegisterDialog(this, api, userField));
        card.addView(registerBtn);

        layout.addView(card);
        frame.addView(scroll);
        setContentView(frame);
        UIHelper.fadeIn(card);

        loginBtn.setOnClickListener(v -> {
            String u = userField.getText().toString().trim();
            String pStr = passField.getText().toString();
            if (u.isEmpty() || pStr.isEmpty()) {
                Toast.makeText(this, "Please enter your email or student ID and password.", Toast.LENGTH_SHORT).show();
                return;
            }
            if (!api.isNetworkAvailable()) {
                new AlertDialog.Builder(this)
                    .setTitle("No Internet Connection")
                    .setMessage("Please connect to Wi-Fi or mobile data and try again.")
                    .setPositiveButton("Retry", (d, w) -> loginBtn.performClick())
                    .setNegativeButton("Cancel", null)
                    .show();
                return;
            }
            api.setRememberMe(rememberCheck.isChecked());
            loginBtn.setText("Signing in...");
            loginBtn.setEnabled(false);

            api.loginWithIdentifier(u, pStr, rememberCheck.isChecked(), new ApiClient.Callback() {
                @Override public void onSuccess(String response) {
                    try {
                        JSONObject res = new JSONObject(response);
                        studentName = res.optString("name", "Campus User");
                        userRole = res.optString("role", "STUDENT");
                        userUsername = res.optString("username", u);
                        showAppShell();
                    } catch (Exception ex) {
                        loginBtn.setText("Sign In");
                        loginBtn.setEnabled(true);
                        Toast.makeText(MainActivity.this, "Login error: " + ex.getMessage(), Toast.LENGTH_LONG).show();
                    }
                }

                @Override public void onError(String error) {
                    loginBtn.setText("Sign In");
                    loginBtn.setEnabled(true);
                    new AlertDialog.Builder(MainActivity.this)
                        .setTitle("Sign-In Failed")
                        .setMessage(error)
                        .setPositiveButton("Try Again", null)
                        .show();
                }
            });
        });
    }

    // ==========================================
    // 3. ROLE-ADAPTIVE APP SHELL & BOTTOM NAV
    // ==========================================
    private void showAppShell() {
        setTheme(R.style.AppTheme);
        setStatusBarColorSafe(MuiTheme.Palette.BLUE_DEEP, false);

        rootFrame = new FrameLayout(this);
        rootFrame.setBackground(new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            MuiTheme.bgGradient(this)
        ));

        ImageView bgCampus = new ImageView(this);
        bgCampus.setImageResource(R.drawable.campus_amphitheatre);
        bgCampus.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bgCampus.setAlpha(MuiTheme.isDark(this) ? 0.08f : 0.14f);
        bgCampus.setLayoutParams(new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        rootFrame.addView(bgCampus);

        mainScroll = new ScrollView(this);
        mainScroll.setFillViewport(true);
        mainScroll.setLayoutParams(new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        mainContentArea = new LinearLayout(this);
        mainContentArea.setOrientation(LinearLayout.VERTICAL);
        mainContentArea.setPadding(0, 0, 0, UIHelper.dp(this, 96));
        mainScroll.addView(mainContentArea);
        rootFrame.addView(mainScroll);

        floatingNav = new LinearLayout(this);
        floatingNav.setOrientation(LinearLayout.HORIZONTAL);
        floatingNav.setGravity(Gravity.CENTER_VERTICAL);
        floatingNav.setBackground(UIHelper.shapeDrawable(
            this,
            MuiTheme.isDark(this) ? Color.parseColor("#F00F172A") : Color.parseColor("#EB0F2B6B"),
            MuiTheme.Palette.GLASS_BORDER_DARK,
            MuiTheme.Shape.RADIUS_PILL,
            1
        ));
        floatingNav.setElevation(UIHelper.dp(this, 12));
        floatingNav.setPadding(UIHelper.dp(this, 6), UIHelper.dp(this, 6), UIHelper.dp(this, 6), UIHelper.dp(this, 6));

        FrameLayout.LayoutParams navLp = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL
        );
        navLp.setMargins(UIHelper.dp(this, 16), 0, UIHelper.dp(this, 16), UIHelper.dp(this, 14));
        floatingNav.setLayoutParams(navLp);

        if ("ADMIN".equals(userRole)) {
            addFloatingTab("home", "Home", R.drawable.ic_nav_grid);
            addFloatingTab("analytics", "Stats", R.drawable.ic_chart);
            addFloatingTab("navigate", "Map", R.drawable.ic_building);
            addFloatingTab("manage", "Users", R.drawable.ic_nav_connect);
            addFloatingTab("settings", "System", R.drawable.ic_wrench);
        } else if ("FACULTY".equals(userRole)) {
            addFloatingTab("home", "Home", R.drawable.ic_nav_grid);
            addFloatingTab("academics", "Classes", R.drawable.ic_nav_academics);
            addFloatingTab("navigate", "Map", R.drawable.ic_building);
            addFloatingTab("queries", "Queries", R.drawable.ic_sparkles);
            addFloatingTab("connect", "People", R.drawable.ic_nav_connect);
        } else if ("LIBRARY".equals(userRole)) {
            addFloatingTab("home", "Home", R.drawable.ic_nav_grid);
            addFloatingTab("library", "Library", R.drawable.ic_book);
            addFloatingTab("navigate", "Map", R.drawable.ic_building);
            addFloatingTab("connect", "Directory", R.drawable.ic_nav_connect);
        } else if ("HOSTEL_WARDEN".equals(userRole) || "HOSTEL_ADMIN".equals(userRole)) {
            addFloatingTab("home", "Home", R.drawable.ic_nav_grid);
            addFloatingTab("hostel", "Hostel", R.drawable.ic_building);
            addFloatingTab("navigate", "Map", R.drawable.ic_nav_academics);
            addFloatingTab("queries", "Complaints", R.drawable.ic_wrench);
            addFloatingTab("connect", "Directory", R.drawable.ic_nav_connect);
        } else {
            addFloatingTab("home", "Home", R.drawable.ic_nav_grid);
            addFloatingTab("academics", "Study", R.drawable.ic_nav_academics);
            addFloatingTab("navigate", "Map", R.drawable.ic_building);
            addFloatingTab("fees", "Fees", R.drawable.ic_nav_fees);
            addFloatingTab("connect", "Connect", R.drawable.ic_nav_connect);
        }

        rootFrame.addView(floatingNav);
        setContentView(rootFrame);
        switchTab("home");
    }

    private void addFloatingTab(String id, String label, int iconRes) {
        LinearLayout slot = new LinearLayout(this);
        slot.setOrientation(LinearLayout.VERTICAL);
        slot.setGravity(Gravity.CENTER);
        slot.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        slot.setTag("tab_" + id);

        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.VERTICAL);
        pill.setGravity(Gravity.CENTER);
        pill.setLayoutParams(new LinearLayout.LayoutParams(UIHelper.dp(this, 56), UIHelper.dp(this, 44)));
        pill.setTag("pill_" + id);

        ImageView iv = new ImageView(this);
        iv.setImageResource(iconRes);
        int iconPx = UIHelper.dp(this, 18);
        iv.setLayoutParams(new LinearLayout.LayoutParams(iconPx, iconPx));
        iv.setTag("icon_" + id);
        pill.addView(iv);

        TextView lbl = new TextView(this);
        lbl.setText(label);
        lbl.setTextSize(9);
        lbl.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        lbl.setGravity(Gravity.CENTER);
        lbl.setTag("lbl_" + id);
        pill.addView(lbl);

        slot.addView(pill);
        slot.setOnClickListener(v -> switchTab(id));
        floatingNav.addView(slot);
    }

    private void switchTab(String tabId) {
        currentTab = tabId;
        for (int i = 0; i < floatingNav.getChildCount(); i++) {
            View slot = floatingNav.getChildAt(i);
            String tag = (String) slot.getTag();
            if (tag == null) continue;
            String id = tag.replace("tab_", "");
            boolean active = id.equals(tabId);
            LinearLayout pill = slot.findViewWithTag("pill_" + id);
            ImageView iconIv = slot.findViewWithTag("icon_" + id);
            TextView lblTv = slot.findViewWithTag("lbl_" + id);
            if (pill != null) {
                pill.setBackground(active
                    ? UIHelper.shapeDrawable(this, Color.WHITE, 0, MuiTheme.Shape.RADIUS_PILL, 0)
                    : null);
            }
            int fg = active ? MuiTheme.Palette.BLUE_SAPPHIRE : Color.parseColor("#DBEAFE");
            if (iconIv != null) iconIv.setColorFilter(fg, PorterDuff.Mode.SRC_IN);
            if (lblTv != null) lblTv.setTextColor(fg);
        }
        if (mainScroll != null) mainScroll.scrollTo(0, 0);
        refreshCurrentTab();
    }

    private void refreshCurrentTab() {
        inRootTab = true;
        mainContentArea.removeAllViews();
        mainContentArea.setPadding(0, 0, 0, UIHelper.dp(this, 96));
        if ("home".equals(currentTab)) {
            loadHomeTab();
        } else if ("navigate".equals(currentTab)) {
            mainContentArea.addView(createPageHeader("Campus Navigation"));
            CampusNavigationScreen.render(this, api, mainContentArea, userRole, "", this::refreshCurrentTab);
        } else if ("fees".equals(currentTab)) {
            loadFeesTab();
        } else if ("academics".equals(currentTab)) {
            loadAcademicsTab();
        } else if ("connect".equals(currentTab)) {
            loadConnectTab();
        } else if ("analytics".equals(currentTab)) {
            mainContentArea.addView(createPageHeader("System Analytics"));
            CampusFeatureScreens.renderAdminAnalytics(this, api, mainContentArea);
        } else if ("manage".equals(currentTab)) {
            mainContentArea.addView(createPageHeader("User Permissions"));
            CampusFeatureScreens.renderAdminUserPermissions(this, api, mainContentArea, this::refreshCurrentTab);
        } else if ("settings".equals(currentTab)) {
            mainContentArea.addView(createPageHeader("System Settings"));
            CampusFeatureScreens.renderAdminSettings(this, api, mainContentArea, this::refreshCurrentTab);
        } else if ("queries".equals(currentTab)) {
            mainContentArea.addView(createPageHeader("Student Queries"));
            CampusFeatureScreens.renderComplaintsAndHelpdesk(this, api, mainContentArea, userRole, this::refreshCurrentTab);
        } else if ("library".equals(currentTab)) {
            mainContentArea.addView(createPageHeader("Library Desk"));
            CampusFeatureScreens.renderLibraryWithLoans(this, api, mainContentArea, userRole, this::refreshCurrentTab);
        } else if ("hostel".equals(currentTab)) {
            mainContentArea.addView(createPageHeader("Hostel Management"));
            MobileModules.renderHostelPortal(this, api, mainContentArea, userRole, this::refreshCurrentTab);
        }
        UIHelper.fadeIn(mainContentArea);
    }

    private void logout() {
        api.logout(this::showLoginView);
    }

    private void toggleDarkMode() {
        MuiTheme.setDark(this, !MuiTheme.isDark(this));
        showAppShell();
    }

    // ==========================================
    // 4. ROLE-BASED HOME DASHBOARD
    // ==========================================
    private void loadHomeTab() {
        setStatusBarColorSafe(MuiTheme.Palette.BLUE_DEEP, false);

        FrameLayout heroFrame = new FrameLayout(this);
        heroFrame.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        ImageView heroPhoto = new ImageView(this);
        heroPhoto.setImageResource(R.drawable.campus_hero);
        heroPhoto.setScaleType(ImageView.ScaleType.CENTER_CROP);
        heroPhoto.setLayoutParams(new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, UIHelper.dp(this, 236)));
        heroFrame.addView(heroPhoto);

        View heroOverlay = new View(this);
        heroOverlay.setBackground(new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{Color.parseColor("#CC0F2B6B"), Color.parseColor("#991E56C5"), Color.parseColor("#E60F2B6B")}
        ));
        heroOverlay.setLayoutParams(new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, UIHelper.dp(this, 236)));
        heroFrame.addView(heroOverlay);

        LinearLayout heroContent = new LinearLayout(this);
        heroContent.setOrientation(LinearLayout.VERTICAL);
        heroContent.setPadding(UIHelper.dp(this, 18), UIHelper.dp(this, 16), UIHelper.dp(this, 18), UIHelper.dp(this, 20));

        // Top Bar: Brand + AI Assistant + Theme Toggle + Logout (NO Server IP button!)
        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        topRow.setPadding(0, 0, 0, UIHelper.dp(this, 16));

        TextView headerTitle = UIHelper.createTitle(this, "Smart Campus 360", 19);
        headerTitle.setTextColor(Color.WHITE);
        headerTitle.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        topRow.addView(headerTitle);

        LinearLayout copilotBtn = UIHelper.createGlassCircleButton(this, R.drawable.ic_sparkles, MuiTheme.Palette.BLUE_SAPPHIRE, "AI Assistant", v -> showCopilotDialog());
        topRow.addView(copilotBtn);

        Button themeBtn = UIHelper.createTonalButton(this, MuiTheme.isDark(this) ? "☀" : "🌙", MuiTheme.cardStrongSurface(this), MuiTheme.ink(this));
        themeBtn.setTextSize(14);
        themeBtn.setPadding(UIHelper.dp(this, 11), UIHelper.dp(this, 7), UIHelper.dp(this, 11), UIHelper.dp(this, 7));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tlp.setMargins(UIHelper.dp(this, 8), 0, 0, 0);
        themeBtn.setLayoutParams(tlp);
        themeBtn.setOnClickListener(v -> toggleDarkMode());
        topRow.addView(themeBtn);

        LinearLayout logoutBtn = UIHelper.createGlassCircleButton(this, R.drawable.ic_logout, MuiTheme.Palette.INK, "Logout", v -> logout());
        LinearLayout.LayoutParams lglp = (LinearLayout.LayoutParams) logoutBtn.getLayoutParams();
        lglp.setMargins(UIHelper.dp(this, 8), 0, 0, 0);
        logoutBtn.setLayoutParams(lglp);
        topRow.addView(logoutBtn);
        heroContent.addView(topRow);

        // Identity Glass Card
        LinearLayout idGlass = UIHelper.createGlassCard(this, Color.parseColor("#38FFFFFF"), Color.parseColor("#77FFFFFF"), MuiTheme.Shape.RADIUS_LG);
        idGlass.setElevation(0);

        LinearLayout profileRow = new LinearLayout(this);
        profileRow.setOrientation(LinearLayout.HORIZONTAL);
        profileRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView avatar = UIHelper.createAvatar(this, getInitials(studentName), MuiTheme.Palette.GLASS_LIGHT_STRONG, MuiTheme.Palette.BLUE_DARK, 52, 16);
        LinearLayout.LayoutParams avLp = (LinearLayout.LayoutParams) avatar.getLayoutParams();
        avLp.setMargins(0, 0, UIHelper.dp(this, 14), 0);
        avatar.setLayoutParams(avLp);
        profileRow.addView(avatar);

        LinearLayout infoCol = new LinearLayout(this);
        infoCol.setOrientation(LinearLayout.VERTICAL);
        infoCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView nameTv = UIHelper.createTitle(this, studentName, 19);
        nameTv.setTextColor(Color.WHITE);
        infoCol.addView(nameTv);

        String roleTitle = "ADMIN".equals(userRole) ? "Administrator Portal"
            : "FACULTY".equals(userRole) ? "Faculty Portal"
            : "STUDENT".equals(userRole) ? "Student Portal"
            : userRole.replace("_", " ");
        TextView subRole = UIHelper.createSubtitle(this, roleTitle + " · @" + userUsername, 12);
        subRole.setTextColor(Color.parseColor("#DBEAFE"));
        subRole.setPadding(0, UIHelper.dp(this, 2), 0, 0);
        infoCol.addView(subRole);
        profileRow.addView(infoCol);
        idGlass.addView(profileRow);

        // Quick Action Pills inside Hero (Role-specific)
        LinearLayout quickPills = new LinearLayout(this);
        quickPills.setOrientation(LinearLayout.HORIZONTAL);
        quickPills.setPadding(0, UIHelper.dp(this, 14), 0, 0);

        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        blp.setMargins(0, 0, UIHelper.dp(this, 8), 0);

        if ("ADMIN".equals(userRole)) {
            Button b1 = UIHelper.createTonalButton(this, "Campus Map", Color.WHITE, MuiTheme.Palette.BLUE_DARK);
            b1.setTextSize(12);
            b1.setLayoutParams(blp);
            b1.setOnClickListener(v -> switchTab("navigate"));
            quickPills.addView(b1);

            Button b2 = UIHelper.createPrimaryButton(this, "Manage Users", MuiTheme.Palette.BLUE_MAIN);
            b2.setTextSize(12);
            b2.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            b2.setOnClickListener(v -> switchTab("manage"));
            quickPills.addView(b2);
        } else if ("FACULTY".equals(userRole)) {
            Button b1 = UIHelper.createTonalButton(this, "Mark Attendance", Color.WHITE, MuiTheme.Palette.BLUE_DARK);
            b1.setTextSize(12);
            b1.setLayoutParams(blp);
            b1.setOnClickListener(v -> openMobileSection("Attendance Manager", "Record student class attendance", () -> CampusFeatureScreens.renderAttendanceManager(this, api, mainContentArea, userRole, () -> openMobileSection("Attendance Manager", "Record student class attendance", () -> CampusFeatureScreens.renderAttendanceManager(this, api, mainContentArea, userRole, null)))));
            quickPills.addView(b1);

            Button b2 = UIHelper.createPrimaryButton(this, "Notice Board", MuiTheme.Palette.BLUE_MAIN);
            b2.setTextSize(12);
            b2.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            b2.setOnClickListener(v -> showNoticeBoardSection());
            quickPills.addView(b2);
        } else if ("LIBRARY".equals(userRole)) {
            Button b1 = UIHelper.createTonalButton(this, "Book Catalog & Loans", Color.WHITE, MuiTheme.Palette.BLUE_DARK);
            b1.setTextSize(12);
            b1.setLayoutParams(blp);
            b1.setOnClickListener(v -> switchTab("library"));
            quickPills.addView(b1);

            Button b2 = UIHelper.createPrimaryButton(this, "Emergency", MuiTheme.Palette.ERROR);
            b2.setTextSize(12);
            b2.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            b2.setOnClickListener(v -> showEmergencySection());
            quickPills.addView(b2);
        } else if ("HOSTEL_WARDEN".equals(userRole) || "HOSTEL_ADMIN".equals(userRole)) {
            Button b1 = UIHelper.createTonalButton(this, "Hostel Portal", Color.WHITE, MuiTheme.Palette.BLUE_DARK);
            b1.setTextSize(12);
            b1.setLayoutParams(blp);
            b1.setOnClickListener(v -> switchTab("hostel"));
            quickPills.addView(b1);

            Button b2 = UIHelper.createPrimaryButton(this, "Notice Board", MuiTheme.Palette.BLUE_MAIN);
            b2.setTextSize(12);
            b2.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            b2.setOnClickListener(v -> showNoticeBoardSection());
            quickPills.addView(b2);
        } else {
            Button b1 = UIHelper.createTonalButton(this, "Digital ID", Color.WHITE, MuiTheme.Palette.BLUE_DARK);
            b1.setTextSize(12);
            b1.setLayoutParams(blp);
            b1.setOnClickListener(v -> openMobileSection("Digital Student ID", "QR-verified university identity", () -> CampusFeatureScreens.renderDigitalId(this, api, mainContentArea)));
            quickPills.addView(b1);

            Button b2 = UIHelper.createPrimaryButton(this, "Emergency", MuiTheme.Palette.ERROR);
            b2.setTextSize(12);
            b2.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            b2.setOnClickListener(v -> showEmergencySection());
            quickPills.addView(b2);
        }

        idGlass.addView(quickPills);
        heroContent.addView(idGlass);
        heroFrame.addView(heroContent);
        mainContentArea.addView(heroFrame);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int bp = UIHelper.dp(this, 16);
        body.setPadding(bp, UIHelper.dp(this, 16), bp, 0);

        renderRoleKpiRow(body);

        TextView secTitle = UIHelper.createTitle(this, "ADMIN".equals(userRole) ? "Administration Console" : "FACULTY".equals(userRole) ? "Faculty Workspace" : "Campus Services", 18);
        secTitle.setPadding(UIHelper.dp(this, 2), UIHelper.dp(this, 6), 0, UIHelper.dp(this, 10));
        body.addView(secTitle);

        EditText[] searchHolder = new EditText[1];
        body.addView(UIHelper.createSearchBar(this, "Search modules...", searchHolder));

        LinearLayout listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        body.addView(listContainer);

        List<HubModule> modules = buildRoleModules();
        renderHubList(listContainer, modules, "");

        searchHolder[0].addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { renderHubList(listContainer, modules, s.toString()); }
            @Override public void afterTextChanged(Editable s) {}
        });

        mainContentArea.addView(body);
    }

    private void renderRoleKpiRow(LinearLayout body) {
        LinearLayout kpiRow = new LinearLayout(this);
        kpiRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        klp.setMargins(0, 0, 0, UIHelper.dp(this, 10));
        kpiRow.setLayoutParams(klp);

        LinearLayout leftCard = UIHelper.createGlassCard(this, MuiTheme.skySoft(this), MuiTheme.cardBorder(this), MuiTheme.Shape.RADIUS_LG);
        LinearLayout.LayoutParams aclp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1);
        aclp.setMargins(0, 0, UIHelper.dp(this, 6), 0);
        leftCard.setLayoutParams(aclp);

        LinearLayout rightCard = UIHelper.createCard(this);
        LinearLayout.LayoutParams fclp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1);
        fclp.setMargins(UIHelper.dp(this, 6), 0, 0, 0);
        rightCard.setLayoutParams(fclp);

        if ("ADMIN".equals(userRole)) {
            leftCard.addView(UIHelper.createOverline(this, "STUDENTS · FACULTY", MuiTheme.accentText(this)));
            TextView lVal = UIHelper.createTitle(this, "—", 20);
            lVal.setTextColor(MuiTheme.Palette.BLUE_MAIN);
            lVal.setPadding(0, UIHelper.dp(this, 6), 0, 0);
            leftCard.addView(lVal);
            leftCard.setOnClickListener(v -> switchTab("analytics"));

            rightCard.addView(UIHelper.createOverline(this, "OPEN TICKETS", MuiTheme.muted(this)));
            TextView rVal = UIHelper.createTitle(this, "—", 20);
            rVal.setPadding(0, UIHelper.dp(this, 6), 0, 0);
            rightCard.addView(rVal);
            rightCard.setOnClickListener(v -> showHelpdeskSection());

            api.get("/api/admin/analytics", new ApiClient.Callback() {
                @Override public void onSuccess(String res) {
                    try {
                        JSONObject a = new JSONObject(res);
                        lVal.setText(a.optString("students", "0") + " · " + a.optString("faculty", "0"));
                        rVal.setText(a.optString("open_tickets", "0") + " Open");
                    } catch (Exception ignored) {}
                }
                @Override public void onError(String err) { lVal.setText("Live"); }
            });
        } else if ("FACULTY".equals(userRole)) {
            leftCard.addView(UIHelper.createOverline(this, "MY COURSES", MuiTheme.accentText(this)));
            TextView lVal = UIHelper.createTitle(this, "—", 22);
            lVal.setTextColor(MuiTheme.Palette.BLUE_MAIN);
            lVal.setPadding(0, UIHelper.dp(this, 6), 0, 0);
            leftCard.addView(lVal);
            leftCard.setOnClickListener(v -> showCoursesSection());

            rightCard.addView(UIHelper.createOverline(this, "STUDENT QUERIES", MuiTheme.muted(this)));
            TextView rVal = UIHelper.createTitle(this, "—", 22);
            rVal.setPadding(0, UIHelper.dp(this, 6), 0, 0);
            rightCard.addView(rVal);
            rightCard.setOnClickListener(v -> switchTab("queries"));

            api.get("/api/data?table=courses", new ApiClient.Callback() {
                @Override public void onSuccess(String res) {
                    try {
                        JSONArray arr = new JSONArray(res);
                        int mine = 0;
                        for (int i = 0; i < arr.length(); i++) {
                            if (studentName.equalsIgnoreCase(arr.getJSONObject(i).optString("faculty"))) mine++;
                        }
                        lVal.setText(String.valueOf(mine > 0 ? mine : arr.length()));
                    } catch (Exception ignored) {}
                }
                @Override public void onError(String err) {}
            });
            api.get("/api/helpdesk", new ApiClient.Callback() {
                @Override public void onSuccess(String res) {
                    try {
                        JSONArray arr = new JSONArray(res);
                        int open = 0;
                        for (int i = 0; i < arr.length(); i++) {
                            if (!"RESOLVED".equalsIgnoreCase(arr.getJSONObject(i).optString("status"))) open++;
                        }
                        rVal.setText(open + " Open");
                    } catch (Exception ignored) {}
                }
                @Override public void onError(String err) {}
            });
        } else if ("LIBRARY".equals(userRole)) {
            leftCard.addView(UIHelper.createOverline(this, "BOOK CATALOG", MuiTheme.accentText(this)));
            TextView lVal = UIHelper.createTitle(this, "—", 22);
            lVal.setTextColor(MuiTheme.Palette.BLUE_MAIN);
            lVal.setPadding(0, UIHelper.dp(this, 6), 0, 0);
            leftCard.addView(lVal);
            leftCard.setOnClickListener(v -> switchTab("library"));

            rightCard.addView(UIHelper.createOverline(this, "ISSUED LOANS", MuiTheme.muted(this)));
            TextView rVal = UIHelper.createTitle(this, "—", 22);
            rVal.setPadding(0, UIHelper.dp(this, 6), 0, 0);
            rightCard.addView(rVal);
            rightCard.setOnClickListener(v -> switchTab("library"));

            api.get("/api/data?table=books", new ApiClient.Callback() {
                @Override public void onSuccess(String res) {
                    try { lVal.setText(new JSONArray(res).length() + " Books"); } catch (Exception ignored) {}
                }
                @Override public void onError(String err) {}
            });
            api.get("/api/loans", new ApiClient.Callback() {
                @Override public void onSuccess(String res) {
                    try {
                        JSONArray arr = new JSONArray(res);
                        int active = 0;
                        for (int i = 0; i < arr.length(); i++) {
                            if (!"Returned".equalsIgnoreCase(arr.getJSONObject(i).optString("status"))) active++;
                        }
                        rVal.setText(active + " Active");
                    } catch (Exception ignored) {}
                }
                @Override public void onError(String err) {}
            });
        } else if ("HOSTEL_WARDEN".equals(userRole) || "HOSTEL_ADMIN".equals(userRole)) {
            leftCard.addView(UIHelper.createOverline(this, "HOSTEL BEDS", MuiTheme.accentText(this)));
            TextView lVal = UIHelper.createTitle(this, "—", 22);
            lVal.setTextColor(MuiTheme.Palette.BLUE_MAIN);
            lVal.setPadding(0, UIHelper.dp(this, 6), 0, 0);
            leftCard.addView(lVal);
            leftCard.setOnClickListener(v -> switchTab("hostel"));

            rightCard.addView(UIHelper.createOverline(this, "HOSTEL DESK", MuiTheme.muted(this)));
            TextView rVal = UIHelper.createTitle(this, "Active", 20);
            rVal.setPadding(0, UIHelper.dp(this, 6), 0, 0);
            rightCard.addView(rVal);
            rightCard.setOnClickListener(v -> switchTab("queries"));

            api.get("/api/hostel/rooms", new ApiClient.Callback() {
                @Override public void onSuccess(String res) {
                    try {
                        JSONArray arr = new JSONArray(res);
                        int free = 0;
                        for (int i = 0; i < arr.length(); i++) free += arr.getJSONObject(i).optInt("available_beds", 0);
                        lVal.setText(free + " Free");
                    } catch (Exception ignored) {}
                }
                @Override public void onError(String err) {}
            });
        } else {
            leftCard.addView(UIHelper.createOverline(this, userRole.startsWith("HOSTEL_") ? "HOSTEL BEDS" : "ATTENDANCE", MuiTheme.accentText(this)));
            TextView attVal = UIHelper.createTitle(this, "—", 22);
            attVal.setTextColor(MuiTheme.Palette.BLUE_MAIN);
            attVal.setPadding(0, UIHelper.dp(this, 6), 0, UIHelper.dp(this, 2));
            leftCard.addView(attVal);
            leftCard.setOnClickListener(v -> showAttendanceSection());

            rightCard.addView(UIHelper.createOverline(this, "FEES DUE", MuiTheme.muted(this)));
            TextView feeVal = UIHelper.createTitle(this, "—", 22);
            feeVal.setPadding(0, UIHelper.dp(this, 6), 0, UIHelper.dp(this, 6));
            rightCard.addView(feeVal);
            TextView feeBadge = UIHelper.createBadge(this, "Checking", UIHelper.BadgeTone.WARNING);
            feeBadge.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            rightCard.addView(feeBadge);
            rightCard.setOnClickListener(v -> switchTab("fees"));

            if ("STUDENT".equals(userRole)) {
                api.get("/api/data?table=attendance", new ApiClient.Callback() {
                    @Override public void onSuccess(String res) {
                        try {
                            JSONArray arr = new JSONArray(res);
                            int present = 0;
                            for (int i = 0; i < arr.length(); i++) {
                                String st = arr.getJSONObject(i).optString("status", "");
                                if ("Present".equalsIgnoreCase(st) || "HACKATHON_CREDIT".equalsIgnoreCase(st)) present++;
                            }
                            if (arr.length() == 0) {
                                attVal.setText("No data");
                            } else {
                                int pct = Math.round(present * 100f / arr.length());
                                attVal.setText(pct + "%");
                                leftCard.addView(UIHelper.createGlassProgressBar(MainActivity.this, pct, pct >= 75 ? MuiTheme.Palette.BLUE_MAIN : MuiTheme.Palette.WARNING));
                            }
                        } catch (Exception ignored) {}
                    }
                    @Override public void onError(String err) { attVal.setText("—"); }
                });
            } else if (userRole.startsWith("HOSTEL_")) {
                api.get("/api/hostel/rooms", new ApiClient.Callback() {
                    @Override public void onSuccess(String res) {
                        try {
                            JSONArray arr = new JSONArray(res);
                            int free = 0;
                            for (int i = 0; i < arr.length(); i++) free += arr.getJSONObject(i).optInt("available_beds", 0);
                            attVal.setText(free + " Free");
                        } catch (Exception ignored) {}
                    }
                    @Override public void onError(String err) {}
                });
            } else {
                attVal.setText("Active");
            }

            String feeEndpointType = userRole.startsWith("HOSTEL_") ? "HOSTEL" : "COLLEGE";
            api.get("/api/fees/summary?type=" + feeEndpointType, new ApiClient.Callback() {
                @Override public void onSuccess(String res) {
                    try {
                        JSONObject j = new JSONObject(res);
                        double pending = j.optDouble("pending", 0.0);
                        if (pending <= 0) {
                            feeVal.setText("₹0");
                            feeBadge.setText("Paid");
                            feeBadge.setBackground(UIHelper.shapeDrawable(MainActivity.this, MuiTheme.Palette.SUCCESS_BG, 0, MuiTheme.Shape.RADIUS_PILL, 0));
                            feeBadge.setTextColor(MuiTheme.Palette.SUCCESS);
                        } else {
                            feeVal.setText("₹" + String.format(Locale.US, "%,.0f", pending));
                            feeBadge.setText("Pay now");
                        }
                    } catch (Exception ignored) {}
                }
                @Override public void onError(String err) { feeVal.setText("—"); feeBadge.setText("Unavailable"); }
            });
        }

        kpiRow.addView(leftCard);
        kpiRow.addView(rightCard);
        body.addView(kpiRow);
    }

    private List<HubModule> buildRoleModules() {
        int bBg = MuiTheme.Palette.SKY_SOFT, bFg = MuiTheme.Palette.BLUE_SAPPHIRE;
        int gBg = MuiTheme.Palette.GOLD_SOFT, gFg = MuiTheme.Palette.WARNING;
        int sBg = Color.parseColor("#DCFCE7"), sFg = MuiTheme.Palette.SUCCESS;
        int eBg = MuiTheme.Palette.ERROR_BG, eFg = MuiTheme.Palette.ERROR;

        if ("ADMIN".equals(userRole)) {
            return Arrays.asList(
                new HubModule(R.drawable.ic_chart, bBg, bFg, "System Analytics", "Live database metrics & utilization", v -> switchTab("analytics")),
                new HubModule(R.drawable.ic_nav_connect, bBg, bFg, "Manage User Permissions", "Create accounts, roles & access control", v -> switchTab("manage")),
                new HubModule(R.drawable.ic_building, gBg, gFg, "Manage Campus Locations", "Add, edit & remove map blocks & paths", v -> switchTab("navigate")),
                new HubModule(R.drawable.ic_nav_connect, sBg, sFg, "Manage Students", "View, add & remove student records", v -> openMobileSection("Manage Students", "Institutional student registry", () -> CampusFeatureScreens.renderAdminCatalog(this, api, mainContentArea, "students", () -> openMobileSection("Manage Students", "Institutional student registry", () -> CampusFeatureScreens.renderAdminCatalog(this, api, mainContentArea, "students", null))))),
                new HubModule(R.drawable.ic_nav_academics, bBg, bFg, "Manage Faculty", "View, add & update faculty directory", v -> openMobileSection("Manage Faculty", "University faculty registry", () -> CampusFeatureScreens.renderAdminCatalog(this, api, mainContentArea, "faculty", () -> openMobileSection("Manage Faculty", "University faculty registry", () -> CampusFeatureScreens.renderAdminCatalog(this, api, mainContentArea, "faculty", null))))),
                new HubModule(R.drawable.ic_building, gBg, gFg, "Manage Departments", "Academic departments & HODs", v -> openMobileSection("Manage Departments", "Academic departments", () -> CampusFeatureScreens.renderAdminCatalog(this, api, mainContentArea, "departments", () -> openMobileSection("Manage Departments", "Academic departments", () -> CampusFeatureScreens.renderAdminCatalog(this, api, mainContentArea, "departments", null))))),
                new HubModule(R.drawable.ic_sparkles, bBg, bFg, "Manage Announcements", "Publish & remove campus notices", v -> showNoticeBoardSection()),
                new HubModule(R.drawable.ic_chart, sBg, sFg, "Manage Attendance", "Record & audit class attendance", v -> openMobileSection("Attendance Manager", "Mark and review attendance", () -> CampusFeatureScreens.renderAttendanceManager(this, api, mainContentArea, userRole, () -> openMobileSection("Attendance Manager", "Mark and review attendance", () -> CampusFeatureScreens.renderAttendanceManager(this, api, mainContentArea, userRole, null))))),
                new HubModule(R.drawable.ic_wrench, gBg, gFg, "Complaints & Helpdesk", "Respond to student & campus tickets", v -> showHelpdeskSection()),
                new HubModule(R.drawable.ic_server, bBg, bFg, "System Settings & Diagnostics", "Campus parameters & cloud sync status", v -> switchTab("settings")),
                new HubModule(R.drawable.ic_trophy, gBg, gFg, "Placements & Internships", "Publish drives & shortlist candidates", v -> openMobileSection("Placements & Internships", "Campus recruitment drives", () -> MobileModules.renderPlacements(this, api, mainContentArea, userRole, () -> openMobileSection("Placements & Internships", "Campus recruitment drives", () -> MobileModules.renderPlacements(this, api, mainContentArea, userRole, null))))),
                new HubModule(R.drawable.ic_nav_academics, bBg, bFg, "Examination Portal", "Exam schedules, seating & results", v -> openMobileSection("Examination Portal", "Schedules, seating & results", () -> MobileModules.renderExams(this, api, mainContentArea))),
                new HubModule(R.drawable.ic_building, sBg, sFg, "Digital Twin & Bookings", "Live room status & reservations", v -> showDigitalTwinSection()),
                new HubModule(R.drawable.ic_sparkles, bBg, bFg, "AI Campus Assistant", "Query live institutional database", v -> showCopilotDialog()),
                new HubModule(R.drawable.ic_check_circle, eBg, eFg, "Emergency Assistance", "Contacts & assembly points", v -> showEmergencySection())
            );
        }

        if ("FACULTY".equals(userRole)) {
            return Arrays.asList(
                new HubModule(R.drawable.ic_chart, sBg, sFg, "Student Attendance Management", "Mark & review course attendance", v -> openMobileSection("Attendance Manager", "Mark & audit student attendance", () -> CampusFeatureScreens.renderAttendanceManager(this, api, mainContentArea, userRole, () -> openMobileSection("Attendance Manager", "Mark & audit student attendance", () -> CampusFeatureScreens.renderAttendanceManager(this, api, mainContentArea, userRole, null))))),
                new HubModule(R.drawable.ic_calendar, bBg, bFg, "Smart Timetable", "Your teaching schedule", v -> openMobileSection("Teaching Timetable", "Scheduled classes & rooms", () -> MobileModules.renderTimetable(this, api, mainContentArea))),
                new HubModule(R.drawable.ic_calendar, gBg, gFg, "Assignments & Submissions", "Publish coursework & grade submissions", v -> showAssignmentsSection()),
                new HubModule(R.drawable.ic_nav_connect, bBg, bFg, "Student Information", "Search enrolled student directory", v -> switchTab("connect")),
                new HubModule(R.drawable.ic_sparkles, gBg, gFg, "Notice Board", "Publish & view announcements", v -> showNoticeBoardSection()),
                new HubModule(R.drawable.ic_nav_connect, sBg, sFg, "Faculty Profile & Availability", "Update office cabin & hours", v -> MobileModules.showFullProfileDialog(this, api, studentName, userUsername, this::refreshCurrentTab)),
                new HubModule(R.drawable.ic_wrench, bBg, bFg, "Student Queries", "Answer student academic queries", v -> switchTab("queries")),
                new HubModule(R.drawable.ic_trophy, gBg, gFg, "Hackathon Attendance Credits", "Approve student credit requests", v -> openMobileSection("Hackathon Credits", "Verify student participation", () -> MobileModules.renderHackathons(this, api, mainContentArea, userRole, () -> openMobileSection("Hackathon Credits", "Verify student participation", () -> MobileModules.renderHackathons(this, api, mainContentArea, userRole, null))))),
                new HubModule(R.drawable.ic_building, bBg, bFg, "Campus Navigation", "Interactive campus map & routes", v -> switchTab("navigate")),
                new HubModule(R.drawable.ic_nav_academics, sBg, sFg, "Examination Portal", "Schedules, seating & results", v -> openMobileSection("Examination Portal", "Schedules, seating & results", () -> MobileModules.renderExams(this, api, mainContentArea))),
                new HubModule(R.drawable.ic_sparkles, bBg, bFg, "Quizzes & Leaderboard", "Assessments & scores", v -> openMobileSection("Quizzes", "Online quizzes & leaderboards", () -> MobileModules.renderQuizzes(this, api, mainContentArea, userRole, null))),
                new HubModule(R.drawable.ic_trophy, gBg, gFg, "Placements & Internships", "Drives & shortlisting", v -> openMobileSection("Placements", "Campus placement portal", () -> MobileModules.renderPlacements(this, api, mainContentArea, userRole, null))),
                new HubModule(R.drawable.ic_sparkles, bBg, bFg, "AI Campus Assistant", "Ask Copilot anything", v -> showCopilotDialog()),
                new HubModule(R.drawable.ic_check_circle, eBg, eFg, "Emergency Assistance", "Campus contacts & assembly points", v -> showEmergencySection())
            );
        }

        if ("LIBRARY".equals(userRole)) {
            return Arrays.asList(
                new HubModule(R.drawable.ic_book, bBg, bFg, "Library Management", "Book catalog, loans & returns", v -> switchTab("library")),
                new HubModule(R.drawable.ic_building, bBg, bFg, "Campus Navigation", "Interactive map, search & accessible routes", v -> switchTab("navigate")),
                new HubModule(R.drawable.ic_sparkles, bBg, bFg, "AI Campus Assistant", "Ask about books, timings & facilities", v -> showCopilotDialog()),
                new HubModule(R.drawable.ic_nav_connect, sBg, sFg, "Campus Directory", "Student & faculty directory", v -> switchTab("connect")),
                new HubModule(R.drawable.ic_check_circle, eBg, eFg, "Emergency Assistance", "24/7 contacts, clinic & assembly routes", v -> showEmergencySection())
            );
        }

        if ("HOSTEL_WARDEN".equals(userRole) || "HOSTEL_ADMIN".equals(userRole)) {
            return Arrays.asList(
                new HubModule(R.drawable.ic_building, gBg, gFg, "Hostel Portal", "Rooms, attendance, outpass & visitors", v -> switchTab("hostel")),
                new HubModule(R.drawable.ic_wrench, gBg, gFg, "Complaints & Helpdesk", "Hostel maintenance & student issues", v -> switchTab("queries")),
                new HubModule(R.drawable.ic_sparkles, bBg, bFg, "Notice Board", "Official university & hostel announcements", v -> showNoticeBoardSection()),
                new HubModule(R.drawable.ic_building, bBg, bFg, "Campus Navigation", "Interactive map & emergency routes", v -> switchTab("navigate")),
                new HubModule(R.drawable.ic_nav_connect, sBg, sFg, "Campus Directory", "Student & faculty contact profiles", v -> switchTab("connect")),
                new HubModule(R.drawable.ic_sparkles, bBg, bFg, "AI Campus Assistant", "Ask Copilot anything", v -> showCopilotDialog()),
                new HubModule(R.drawable.ic_check_circle, eBg, eFg, "Emergency Assistance", "24/7 contacts, clinic & assembly routes", v -> showEmergencySection())
            );
        }

        // STUDENT (and Hostel Student / General roles)
        return Arrays.asList(
            new HubModule(R.drawable.ic_building, bBg, bFg, "Campus Navigation", "Interactive map, search & accessible routes", v -> switchTab("navigate")),
            new HubModule(R.drawable.ic_sparkles, bBg, bFg, "AI Campus Assistant", "Ask about classes, faculty, exams & campus", v -> showCopilotDialog()),
            new HubModule(R.drawable.ic_chart, sBg, sFg, "Smart Attendance", "Percentage, subject breakdown & history", v -> showAttendanceSection()),
            new HubModule(R.drawable.ic_tag, bBg, bFg, "Digital Student ID", "QR-based campus identification", v -> openMobileSection("Digital Student ID", "QR-verified university identity", () -> CampusFeatureScreens.renderDigitalId(this, api, mainContentArea))),
            new HubModule(R.drawable.ic_nav_connect, sBg, sFg, "Faculty Connect", "Faculty profiles, cabins & availability", v -> openMobileSection("Faculty Connect", "Department cabins & office hours", () -> CampusFeatureScreens.renderFacultyConnect(this, api, mainContentArea, userRole, this::showHelpdeskSection, null))),
            new HubModule(R.drawable.ic_calendar, bBg, bFg, "Smart Timetable", "Personal weekly class schedule", v -> openMobileSection("Smart Timetable", "Department & semester classes", () -> MobileModules.renderTimetable(this, api, mainContentArea))),
            new HubModule(R.drawable.ic_sparkles, gBg, gFg, "Notice Board", "Official university announcements", v -> showNoticeBoardSection()),
            new HubModule(R.drawable.ic_calendar, sBg, sFg, "Assignment Management", "Deadlines, instructions & submissions", v -> showAssignmentsSection()),
            new HubModule(R.drawable.ic_nav_academics, bBg, bFg, "Examination Portal", "Exam schedules, hall seating & results", v -> openMobileSection("Examination Portal", "Timetable, seating & results", () -> MobileModules.renderExams(this, api, mainContentArea))),
            new HubModule(R.drawable.ic_book, bBg, bFg, "Library Management", "Book availability, loans & due dates", v -> showLibrarySection()),
            new HubModule(R.drawable.ic_wrench, gBg, gFg, "Complaints & Smart Helpdesk", "Report campus issues & track resolution", v -> showHelpdeskSection()),
            new HubModule(R.drawable.ic_tag, sBg, sFg, "Lost & Found", "Report, search & claim missing items", v -> showLostFoundSection()),
            new HubModule(R.drawable.ic_trophy, gBg, gFg, "Event Management", "College fests, technical events & sports", v -> showEventsSection()),
            new HubModule(R.drawable.ic_trophy, bBg, bFg, "Placement Portal", "Job opportunities & application status", v -> openMobileSection("Placement Portal", "Drives & internship applications", () -> MobileModules.renderPlacements(this, api, mainContentArea, userRole, () -> openMobileSection("Placement Portal", "Drives & internship applications", () -> MobileModules.renderPlacements(this, api, mainContentArea, userRole, null))))),
            new HubModule(R.drawable.ic_check_circle, eBg, eFg, "Emergency Assistance", "24/7 contacts, clinic & assembly routes", v -> showEmergencySection()),
            new HubModule(R.drawable.ic_trophy, gBg, gFg, "Hackathon Attendance Credits", "Apply participation credits", v -> openMobileSection("Hackathon Credits", "Attendance exemption workflow", () -> MobileModules.renderHackathons(this, api, mainContentArea, userRole, null))),
            new HubModule(R.drawable.ic_sparkles, bBg, bFg, "Quizzes & Leaderboard", "Timed MCQ tests & live rankings", v -> openMobileSection("Quizzes", "Assessments & leaderboards", () -> MobileModules.renderQuizzes(this, api, mainContentArea, userRole, null))),
            new HubModule(R.drawable.ic_check_circle, sBg, sFg, "Health Desk", "Medical slots & appointments", v -> openMobileSection("Health Desk", "Clinic slots & appointments", () -> MobileModules.renderHealthDesk(this, api, mainContentArea, userRole, null))),
            new HubModule(R.drawable.ic_building, gBg, gFg, "Hostel Portal", "Hostel rooms, leave & complaints", v -> openMobileSection("Hostel Portal", "Residence services", () -> MobileModules.renderHostelPortal(this, api, mainContentArea, userRole, null))),
            new HubModule(R.drawable.ic_bus, sBg, sFg, "Bus Routing", "Campus shuttles & city routes", v -> showTransportSection()),
            new HubModule(R.drawable.ic_book, gBg, gFg, "Study Notes", "Course materials & PDFs", v -> showNotesSection()),
            new HubModule(R.drawable.ic_building, bBg, bFg, "Digital Twin & Bookings", "Live room occupancy & reservations", v -> showBookingsSection()),
            new HubModule(R.drawable.ic_tag, sBg, sFg, "Skill Matching", "Elective recommendations", v -> showSkillMatchingSection())
        );
    }

    private void openMobileSection(String title, String subtitle, Runnable renderer) {
        renderSectionHeader(title, subtitle);
        if (renderer != null) renderer.run();
    }

    private void showNoticeBoardSection() {
        openMobileSection("Notice Board", "Official university announcements", () ->
            CampusFeatureScreens.renderNoticeBoard(this, api, mainContentArea, userRole, this::showNoticeBoardSection));
    }

    private void showHelpdeskSection() {
        openMobileSection("Complaints & Helpdesk", "Report campus issues, academic queries & track status", () ->
            CampusFeatureScreens.renderComplaintsAndHelpdesk(this, api, mainContentArea, userRole, this::showHelpdeskSection));
    }

    private void showEmergencySection() {
        openMobileSection("Emergency Assistance", "Campus emergency contacts & evacuation routes", () ->
            CampusFeatureScreens.renderEmergencyAssistance(this, api, mainContentArea, code ->
                openMobileSection("Campus Navigation", "Route to emergency location", () ->
                    CampusNavigationScreen.render(this, api, mainContentArea, userRole, code, null))));
    }

    private void renderHubList(LinearLayout container, List<HubModule> allModules, String query) {
        container.removeAllViews();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.US);
        int count = 0;
        for (HubModule m : allModules) {
            if (!q.isEmpty() && !m.title.toLowerCase(Locale.US).contains(q) && !m.subtitle.toLowerCase(Locale.US).contains(q)) {
                continue;
            }
            count++;
            container.addView(UIHelper.createGlassServiceRow(this, m.iconRes, m.circleBg, m.iconTint, m.title, m.subtitle, m.action));
        }
        if (count == 0) {
            LinearLayout empty = UIHelper.createCard(this);
            empty.addView(UIHelper.createSubtitle(this, "No modules match \"" + query + "\".", 13));
            container.addView(empty);
        }
    }

    private void renderSectionHeader(String title, String subtitle) {
        inRootTab = false;
        setStatusBarColorSafe(MuiTheme.bgDefault(this), !MuiTheme.isDark(this));
        mainContentArea.removeAllViews();
        int p = UIHelper.dp(this, 16);
        mainContentArea.setPadding(p, UIHelper.dp(this, 16), p, UIHelper.dp(this, 96));

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        topRow.setPadding(0, 0, 0, UIHelper.dp(this, 10));

        LinearLayout backBtn = UIHelper.createGlassCircleButton(this, R.drawable.ic_back, MuiTheme.Palette.BLUE_DARK, "Back", v -> refreshCurrentTab());
        LinearLayout.LayoutParams blp = (LinearLayout.LayoutParams) backBtn.getLayoutParams();
        blp.setMargins(0, 0, UIHelper.dp(this, 12), 0);
        backBtn.setLayoutParams(blp);
        topRow.addView(backBtn);

        TextView t = UIHelper.createTitle(this, title, 21);
        topRow.addView(t);
        mainContentArea.addView(topRow);

        TextView s = UIHelper.createSubtitle(this, subtitle, 13);
        s.setPadding(UIHelper.dp(this, 4), 0, 0, UIHelper.dp(this, 14));
        mainContentArea.addView(s);
    }

    private LinearLayout createPageHeader(String title) {
        setStatusBarColorSafe(MuiTheme.bgDefault(this), !MuiTheme.isDark(this));
        int p = UIHelper.dp(this, 16);
        mainContentArea.setPadding(p, UIHelper.dp(this, 16), p, UIHelper.dp(this, 96));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(UIHelper.dp(this, 2), 0, UIHelper.dp(this, 2), UIHelper.dp(this, 14));

        TextView titleTv = UIHelper.createTitle(this, title, 23);
        titleTv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        header.addView(titleTv);

        LinearLayout copilotBtn = UIHelper.createGlassCircleButton(this, R.drawable.ic_sparkles, MuiTheme.Palette.BLUE_SAPPHIRE, "AI Assistant", v -> showCopilotDialog());
        header.addView(copilotBtn);
        return header;
    }

    private Dialog createMaterialDialog(LinearLayout outLayout) {
        return MobileModules.createDialog(this, outLayout);
    }

    // ==========================================
    // AI CAMPUS ASSISTANT DIALOG
    // ==========================================
    private void showCopilotDialog() {
        LinearLayout layout = new LinearLayout(this);
        Dialog dialog = createMaterialDialog(layout);

        layout.addView(UIHelper.createTitle(this, "AI Campus Assistant", 19));
        TextView sub = UIHelper.createSubtitle(this, "Ask about departments, classes, faculty, exams, or campus facilities", 12);
        sub.setPadding(0, UIHelper.dp(this, 2), 0, UIHelper.dp(this, 12));
        layout.addView(sub);

        EditText queryInput = UIHelper.createInputField(this, "Ask a question...", false);
        layout.addView(queryInput);

        LinearLayout ansBox = UIHelper.createGlassCard(this, MuiTheme.skySoft(this), MuiTheme.skyBorder(this), MuiTheme.Shape.RADIUS_MD);
        TextView ansTv = UIHelper.createSubtitle(this, "Ask any campus question below.", 13);
        ansTv.setTextColor(MuiTheme.ink(this));
        ansBox.addView(ansTv);
        layout.addView(ansBox);

        Button askBtn = UIHelper.createPrimaryButton(this, "Ask Assistant", MuiTheme.Palette.BLUE_MAIN);
        askBtn.setOnClickListener(v -> {
            String q = queryInput.getText().toString().trim();
            if (q.isEmpty()) return;
            ansTv.setText("Checking live campus database...");
            try {
                api.get("/api/copilot?q=" + URLEncoder.encode(q, "UTF-8"), new ApiClient.Callback() {
                    @Override public void onSuccess(String res) {
                        try {
                            JSONObject j = new JSONObject(res);
                            ansTv.setText(j.optString("answer", res));
                        } catch (Exception ex) { ansTv.setText(res); }
                    }
                    @Override public void onError(String err) { ansTv.setText("Error: " + err); }
                });
            } catch (Exception ignored) {}
        });
        layout.addView(askBtn);

        Button closeBtn = UIHelper.createTonalButton(this, "Close", MuiTheme.skySoft(this), MuiTheme.accentText(this));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.setMargins(0, UIHelper.dp(this, 8), 0, 0);
        closeBtn.setLayoutParams(clp);
        closeBtn.setOnClickListener(v -> dialog.dismiss());
        layout.addView(closeBtn);
        dialog.show();
    }

    // ==========================================
    // DIGITAL TWIN / BOOKINGS / TRANSPORT / LIBRARY / LOST&FOUND / EVENTS / NOTES / ASSIGNMENTS / ATTENDANCE
    // ==========================================
    private void showDigitalTwinSection() {
        renderSectionHeader("Digital Twin", "Live room occupancy and equipment status");
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        mainContentArea.addView(list);

        api.get("/api/digital-twin", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject item = arr.getJSONObject(i);
                        String status = item.optString("status", "AVAILABLE");
                        LinearLayout card = UIHelper.createCard(MainActivity.this);
                        card.addView(UIHelper.createBadge(MainActivity.this, status, "AVAILABLE".equals(status)));
                        TextView name = UIHelper.createTitle(MainActivity.this, item.optString("name", "Facility"), 15);
                        name.setPadding(0, UIHelper.dp(MainActivity.this, 6), 0, UIHelper.dp(MainActivity.this, 2));
                        card.addView(name);
                        card.addView(UIHelper.createSubtitle(MainActivity.this, item.optString("location", "") + " · Cap " + item.optString("capacity", "0"), 12));
                        card.addView(UIHelper.createSubtitle(MainActivity.this, item.optString("equipment", "Standard") + " · Next: " + item.optString("next_booking", "Open"), 12));
                        list.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) { list.addView(UIHelper.createSubtitle(MainActivity.this, "Failed: " + err, 13)); }
        });
    }

    private void showBookingsSection() {
        renderSectionHeader("Facility Bookings", "Lab and seminar hall reservations");
        Button newBookBtn = UIHelper.createPrimaryButton(this, "Reserve a Facility", MuiTheme.Palette.BLUE_MAIN);
        newBookBtn.setOnClickListener(v -> showNewBookingDialog());
        mainContentArea.addView(newBookBtn);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, UIHelper.dp(this, 12), 0, 0);
        mainContentArea.addView(list);

        api.get("/api/booking", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject b = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(MainActivity.this);
                        card.addView(UIHelper.createBadge(MainActivity.this, "Confirmed", UIHelper.BadgeTone.SUCCESS));
                        TextView title = UIHelper.createTitle(MainActivity.this, b.optString("resource", "Facility"), 15);
                        title.setPadding(0, UIHelper.dp(MainActivity.this, 6), 0, UIHelper.dp(MainActivity.this, 2));
                        card.addView(title);
                        card.addView(UIHelper.createSubtitle(MainActivity.this, b.optString("date", "") + " · " + b.optString("start", "") + " – " + b.optString("end", ""), 12));
                        card.addView(UIHelper.createSubtitle(MainActivity.this, b.optString("user", "") + " · " + b.optString("purpose", ""), 12));
                        list.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
    }

    private void showNewBookingDialog() {
        LinearLayout layout = new LinearLayout(this);
        Dialog dialog = createMaterialDialog(layout);
        layout.addView(UIHelper.createTitle(this, "Reserve Facility", 19));
        EditText resInput = UIHelper.createInputField(this, "Facility (e.g. Computer Lab 1)", false);
        resInput.setText("Computer Lab 1");
        EditText dateInput = UIHelper.createInputField(this, "YYYY-MM-DD", false);
        dateInput.setText(new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()));
        EditText startInput = UIHelper.createInputField(this, "HH:mm", false);
        startInput.setText("14:00");
        EditText endInput = UIHelper.createInputField(this, "HH:mm", false);
        endInput.setText("16:00");
        EditText purpInput = UIHelper.createInputField(this, "Purpose", false);
        UIHelper.addLabeledInput(this, layout, "Facility", resInput);
        UIHelper.addLabeledInput(this, layout, "Date", dateInput);
        UIHelper.addLabeledInput(this, layout, "Start Time", startInput);
        UIHelper.addLabeledInput(this, layout, "End Time", endInput);
        UIHelper.addLabeledInput(this, layout, "Purpose", purpInput);
        Button submitBtn = UIHelper.createPrimaryButton(this, "Confirm Booking", MuiTheme.Palette.BLUE_MAIN);
        submitBtn.setOnClickListener(v -> {
            try {
                JSONObject bReq = new JSONObject();
                bReq.put("resource", resInput.getText().toString().trim());
                bReq.put("user", studentName);
                bReq.put("date", dateInput.getText().toString().trim());
                bReq.put("start", startInput.getText().toString().trim());
                bReq.put("end", endInput.getText().toString().trim());
                bReq.put("purpose", purpInput.getText().toString().trim());
                api.post("/api/booking", bReq.toString(), new ApiClient.Callback() {
                    @Override public void onSuccess(String res) { dialog.dismiss(); Toast.makeText(MainActivity.this, "Booking confirmed", Toast.LENGTH_SHORT).show(); showBookingsSection(); }
                    @Override public void onError(String err) { Toast.makeText(MainActivity.this, err, Toast.LENGTH_LONG).show(); }
                });
            } catch (Exception ignored) {}
        });
        layout.addView(submitBtn);
        dialog.show();
    }

    private void showTransportSection() {
        renderSectionHeader("Bus Routing", "Campus shuttles and city bus routes");
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        mainContentArea.addView(list);
        api.get("/api/transport", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject b = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(MainActivity.this);
                        String st = b.optString("status", "ON TIME");
                        card.addView(UIHelper.createBadge(MainActivity.this, st, "ON TIME".equals(st)));
                        TextView bn = UIHelper.createTitle(MainActivity.this, b.optString("bus", "Shuttle"), 15);
                        bn.setPadding(0, UIHelper.dp(MainActivity.this, 6), 0, UIHelper.dp(MainActivity.this, 2));
                        card.addView(bn);
                        card.addView(UIHelper.createSubtitle(MainActivity.this, "Route: " + b.optString("route", ""), 13));
                        card.addView(UIHelper.createSubtitle(MainActivity.this, "ETA: " + b.optString("eta", "Schedule varies"), 12));
                        list.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
    }

    private void showLibrarySection() {
        openMobileSection("Library Management", "Book availability, active loans & due dates", () ->
            CampusFeatureScreens.renderLibraryWithLoans(this, api, mainContentArea, userRole, this::showLibrarySection));
    }

    private void showLostFoundSection() {
        renderSectionHeader("Lost & Found", "Report, search, and claim missing items");
        Button repBtn = UIHelper.createPrimaryButton(this, "+ Report Lost or Found Item", MuiTheme.Palette.BLUE_MAIN);
        repBtn.setOnClickListener(v -> showReportLostFoundDialog());
        mainContentArea.addView(repBtn);

        EditText[] searchHolder = new EditText[1];
        LinearLayout sb = UIHelper.createSearchBar(this, "Search lost or found items...", searchHolder);
        ((LinearLayout.LayoutParams) sb.getLayoutParams()).topMargin = UIHelper.dp(this, 10);
        mainContentArea.addView(sb);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        mainContentArea.addView(list);

        final List<JSONObject> cache = new ArrayList<>();
        Runnable draw = () -> {
            list.removeAllViews();
            String q = searchHolder[0].getText().toString().trim().toLowerCase(Locale.US);
            for (JSONObject lf : cache) {
                String hay = (lf.optString("item") + " " + lf.optString("location") + " " + lf.optString("description")).toLowerCase(Locale.US);
                if (!q.isEmpty() && !hay.contains(q)) continue;
                LinearLayout card = UIHelper.createCard(MainActivity.this);
                String st = lf.optString("status", lf.optString("type", "LOST"));
                card.addView(UIHelper.createBadge(MainActivity.this, st, "CLAIMED".equals(st) || "FOUND".equals(st) ? UIHelper.BadgeTone.SUCCESS : UIHelper.BadgeTone.WARNING));
                TextView t = UIHelper.createTitle(MainActivity.this, lf.optString("item", "Item"), 15);
                t.setPadding(0, UIHelper.dp(MainActivity.this, 6), 0, UIHelper.dp(MainActivity.this, 2));
                card.addView(t);
                card.addView(UIHelper.createSubtitle(MainActivity.this, lf.optString("location", "") + " · " + lf.optString("date", ""), 12));
                card.addView(UIHelper.createSubtitle(MainActivity.this, lf.optString("description", "") + " (" + lf.optString("reported_by", "") + ")", 12));
                if (!"CLAIMED".equals(st) && ("ADMIN".equals(userRole) || studentName.equalsIgnoreCase(lf.optString("reported_by")))) {
                    Button claimBtn = UIHelper.createTonalButton(MainActivity.this, "Mark Claimed", MuiTheme.skySoft(MainActivity.this), MuiTheme.accentText(MainActivity.this));
                    claimBtn.setTextSize(12);
                    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                    clp.setMargins(0, UIHelper.dp(MainActivity.this, 8), 0, 0);
                    claimBtn.setLayoutParams(clp);
                    String id = lf.optString("id", "");
                    claimBtn.setOnClickListener(v -> {
                        try {
                            JSONObject req = new JSONObject();
                            req.put("id", id);
                            api.post("/api/lostfound/resolve", req.toString(), new ApiClient.Callback() {
                                @Override public void onSuccess(String r) { Toast.makeText(MainActivity.this, "Marked as claimed", Toast.LENGTH_SHORT).show(); showLostFoundSection(); }
                                @Override public void onError(String err) { Toast.makeText(MainActivity.this, err, Toast.LENGTH_LONG).show(); }
                            });
                        } catch (Exception ignored) {}
                    });
                    card.addView(claimBtn);
                }
                list.addView(card);
            }
        };
        searchHolder[0].addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { draw.run(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        api.get("/api/data?table=lostfound", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    cache.clear();
                    for (int i = 0; i < arr.length(); i++) cache.add(arr.getJSONObject(i));
                    draw.run();
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
    }

    private void showReportLostFoundDialog() {
        LinearLayout layout = new LinearLayout(this);
        Dialog dialog = createMaterialDialog(layout);
        layout.addView(UIHelper.createTitle(this, "Report Lost or Found", 19));
        EditText itemInput = UIHelper.createInputField(this, "Item Name", false);
        RadioGroup typeGroup = new RadioGroup(this);
        typeGroup.setOrientation(LinearLayout.HORIZONTAL);
        RadioButton rbLost = new RadioButton(this); rbLost.setText("Lost"); rbLost.setChecked(true); rbLost.setTextColor(MuiTheme.ink(this));
        RadioButton rbFound = new RadioButton(this); rbFound.setText("Found"); rbFound.setTextColor(MuiTheme.ink(this));
        typeGroup.addView(rbLost); typeGroup.addView(rbFound);
        EditText locInput = UIHelper.createInputField(this, "Location", false);
        EditText descInput = UIHelper.createInputField(this, "Description", false);
        UIHelper.addLabeledInput(this, layout, "Item", itemInput);
        layout.addView(typeGroup);
        UIHelper.addLabeledInput(this, layout, "Location", locInput);
        UIHelper.addLabeledInput(this, layout, "Description", descInput);
        Button submit = UIHelper.createPrimaryButton(this, "Submit Report", MuiTheme.Palette.BLUE_MAIN);
        submit.setOnClickListener(v -> {
            try {
                JSONObject r = new JSONObject();
                r.put("item", itemInput.getText().toString().trim());
                r.put("type", rbLost.isChecked() ? "LOST" : "FOUND");
                r.put("location", locInput.getText().toString().trim());
                r.put("description", descInput.getText().toString().trim());
                r.put("reported_by", studentName);
                r.put("date", new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()));
                api.post("/api/lostfound", r.toString(), new ApiClient.Callback() {
                    @Override public void onSuccess(String res) { dialog.dismiss(); Toast.makeText(MainActivity.this, "Report submitted", Toast.LENGTH_SHORT).show(); showLostFoundSection(); }
                    @Override public void onError(String err) { Toast.makeText(MainActivity.this, err, Toast.LENGTH_SHORT).show(); }
                });
            } catch (Exception ignored) {}
        });
        layout.addView(submit);
        dialog.show();
    }

    private void showEventsSection() {
        renderSectionHeader("Event Management", "College events, technical fests & registrations");
        if ("FACULTY".equals(userRole) || "ADMIN".equals(userRole)) {
            Button postBtn = UIHelper.createPrimaryButton(this, "+ Publish Technical Event", MuiTheme.Palette.BLUE_MAIN);
            postBtn.setOnClickListener(v -> {
                LinearLayout b = new LinearLayout(this);
                Dialog d = createMaterialDialog(b);
                b.addView(UIHelper.createTitle(this, "Publish Event", 18));
                EditText titleF = UIHelper.createInputField(this, "Event Title", false);
                EditText dateF = UIHelper.createInputField(this, "YYYY-MM-DD", false);
                dateF.setText(new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()));
                EditText locF = UIHelper.createInputField(this, "Venue", false);
                EditText descF = UIHelper.createInputField(this, "Description", false);
                UIHelper.addLabeledInput(this, b, "Title", titleF);
                UIHelper.addLabeledInput(this, b, "Date", dateF);
                UIHelper.addLabeledInput(this, b, "Venue", locF);
                UIHelper.addLabeledInput(this, b, "Description", descF);
                Button go = UIHelper.createPrimaryButton(this, "Publish", MuiTheme.Palette.BLUE_MAIN);
                go.setOnClickListener(x -> {
                    try {
                        JSONObject req = new JSONObject();
                        req.put("title", titleF.getText().toString().trim());
                        req.put("date", dateF.getText().toString().trim());
                        req.put("location", locF.getText().toString().trim());
                        req.put("description", descF.getText().toString().trim());
                        api.post("/api/technical-events", req.toString(), new ApiClient.Callback() {
                            @Override public void onSuccess(String ok) { d.dismiss(); Toast.makeText(MainActivity.this, "Event published", Toast.LENGTH_SHORT).show(); showEventsSection(); }
                            @Override public void onError(String err) { Toast.makeText(MainActivity.this, err, Toast.LENGTH_LONG).show(); }
                        });
                    } catch (Exception ignored) {}
                });
                b.addView(go);
                d.show();
            });
            mainContentArea.addView(postBtn);
        }

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, UIHelper.dp(this, 10), 0, 0);
        mainContentArea.addView(list);

        api.get("/api/technical-events", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    if (arr.length() > 0) list.addView(UIHelper.createTitle(MainActivity.this, "Technical Events & Hackathons", 16));
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject te = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(MainActivity.this);
                        card.addView(UIHelper.createBadge(MainActivity.this, te.optString("date", "Event"), UIHelper.BadgeTone.BLUE));
                        TextView title = UIHelper.createTitle(MainActivity.this, te.optString("title", "Event"), 15);
                        title.setPadding(0, UIHelper.dp(MainActivity.this, 6), 0, UIHelper.dp(MainActivity.this, 2));
                        card.addView(title);
                        card.addView(UIHelper.createSubtitle(MainActivity.this, te.optString("location", "") + " · " + te.optString("description", ""), 12));
                        if ("STUDENT".equals(userRole)) {
                            Button regBtn = UIHelper.createPrimaryButton(MainActivity.this, "Register for Event", MuiTheme.Palette.BLUE_MAIN);
                            regBtn.setTextSize(12);
                            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                            rlp.setMargins(0, UIHelper.dp(MainActivity.this, 8), 0, 0);
                            regBtn.setLayoutParams(rlp);
                            regBtn.setOnClickListener(v -> {
                                regBtn.setEnabled(false);
                                try {
                                    JSONObject req = new JSONObject();
                                    req.put("event_id", te.optString("id", ""));
                                    api.post("/api/technical-events/registrations", req.toString(), new ApiClient.Callback() {
                                        @Override public void onSuccess(String r) { regBtn.setText("Registered"); Toast.makeText(MainActivity.this, "Registered!", Toast.LENGTH_SHORT).show(); }
                                        @Override public void onError(String err) { regBtn.setEnabled(true); Toast.makeText(MainActivity.this, err, Toast.LENGTH_LONG).show(); }
                                    });
                                } catch (Exception ignored) { regBtn.setEnabled(true); }
                            });
                            card.addView(regBtn);
                        }
                        list.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });

        api.get("/api/data?table=events", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    if (arr.length() > 0) list.addView(UIHelper.createTitle(MainActivity.this, "Campus Calendar", 16));
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject ev = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(MainActivity.this);
                        card.addView(UIHelper.createBadge(MainActivity.this, ev.optString("date", "Event"), UIHelper.BadgeTone.NEUTRAL));
                        TextView title = UIHelper.createTitle(MainActivity.this, ev.optString("title", "Event"), 15);
                        title.setPadding(0, UIHelper.dp(MainActivity.this, 6), 0, UIHelper.dp(MainActivity.this, 2));
                        card.addView(title);
                        card.addView(UIHelper.createSubtitle(MainActivity.this, ev.optString("location", "") + " · " + ev.optString("description", ""), 12));
                        list.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
    }

    private void showSkillMatchingSection() {
        renderSectionHeader("Skill Matching", "Recommended electives based on your profile");
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        mainContentArea.addView(list);
        try {
            api.get("/api/skills?student=" + URLEncoder.encode(studentName, "UTF-8"), new ApiClient.Callback() {
                @Override public void onSuccess(String res) {
                    try {
                        JSONArray arr = new JSONArray(res);
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject sk = arr.getJSONObject(i);
                            LinearLayout card = UIHelper.createCard(MainActivity.this);
                            int match = sk.optInt("match", 50);
                            card.addView(UIHelper.createBadge(MainActivity.this, match + "% Match", UIHelper.BadgeTone.BLUE));
                            TextView cName = UIHelper.createTitle(MainActivity.this, sk.optString("code", "") + " · " + sk.optString("course", ""), 15);
                            cName.setPadding(0, UIHelper.dp(MainActivity.this, 6), 0, UIHelper.dp(MainActivity.this, 2));
                            card.addView(cName);
                            card.addView(UIHelper.createGlassProgressBar(MainActivity.this, match, MuiTheme.Palette.BLUE_MAIN));
                            card.addView(UIHelper.createSubtitle(MainActivity.this, sk.optString("reason", ""), 12));
                            list.addView(card);
                        }
                    } catch (Exception ignored) {}
                }
                @Override public void onError(String err) {}
            });
        } catch (Exception ignored) {}
    }

    private void showNotesSection() {
        renderSectionHeader("Study Notes", "Class modules and study materials");
        if ("FACULTY".equals(userRole) || "ADMIN".equals(userRole)) {
            Button upBtn = UIHelper.createPrimaryButton(this, "+ Upload Study Note", MuiTheme.Palette.BLUE_MAIN);
            upBtn.setOnClickListener(v -> {
                LinearLayout b = new LinearLayout(this);
                Dialog d = createMaterialDialog(b);
                b.addView(UIHelper.createTitle(this, "Upload Study Note", 18));
                EditText titleF = UIHelper.createInputField(this, "Note Title", false);
                EditText crsF = UIHelper.createInputField(this, "Course Code (e.g. CS301)", false);
                EditText fileF = UIHelper.createInputField(this, "File Name (e.g. Unit2.pdf)", false);
                UIHelper.addLabeledInput(this, b, "Title", titleF);
                UIHelper.addLabeledInput(this, b, "Course", crsF);
                UIHelper.addLabeledInput(this, b, "File", fileF);
                Button go = UIHelper.createPrimaryButton(this, "Publish Note", MuiTheme.Palette.BLUE_MAIN);
                go.setOnClickListener(x -> {
                    try {
                        JSONObject req = new JSONObject();
                        req.put("title", titleF.getText().toString().trim());
                        req.put("course", crsF.getText().toString().trim());
                        req.put("file", fileF.getText().toString().trim());
                        api.post("/api/notes/upload", req.toString(), new ApiClient.Callback() {
                            @Override public void onSuccess(String ok) { d.dismiss(); Toast.makeText(MainActivity.this, "Note published", Toast.LENGTH_SHORT).show(); showNotesSection(); }
                            @Override public void onError(String err) { Toast.makeText(MainActivity.this, err, Toast.LENGTH_LONG).show(); }
                        });
                    } catch (Exception ignored) {}
                });
                b.addView(go);
                d.show();
            });
            mainContentArea.addView(upBtn);
        }

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, UIHelper.dp(this, 10), 0, 0);
        mainContentArea.addView(list);

        api.get("/api/data?table=notes", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject n = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(MainActivity.this);
                        card.addView(UIHelper.createBadge(MainActivity.this, n.optString("course", "Notes"), UIHelper.BadgeTone.BLUE));
                        TextView title = UIHelper.createTitle(MainActivity.this, n.optString("title", "Notes"), 15);
                        title.setPadding(0, UIHelper.dp(MainActivity.this, 6), 0, UIHelper.dp(MainActivity.this, 2));
                        card.addView(title);
                        card.addView(UIHelper.createSubtitle(MainActivity.this, n.optString("faculty", "") + " · " + n.optString("file", "Document.pdf") + " (" + n.optString("date", "") + ")", 12));
                        list.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
    }

    private void showAssignmentsSection() {
        renderSectionHeader("Assignment Management", "Coursework, deadlines & submission status");
        if ("FACULTY".equals(userRole) || "ADMIN".equals(userRole)) {
            Button pubBtn = UIHelper.createPrimaryButton(this, "+ Publish Assignment", MuiTheme.Palette.BLUE_MAIN);
            pubBtn.setOnClickListener(v -> {
                LinearLayout b = new LinearLayout(this);
                Dialog d = createMaterialDialog(b);
                b.addView(UIHelper.createTitle(this, "Publish Assignment", 18));
                EditText tF = UIHelper.createInputField(this, "Assignment Title", false);
                EditText cF = UIHelper.createInputField(this, "Course Code (e.g. CS301)", false);
                EditText dF = UIHelper.createInputField(this, "Due Date (YYYY-MM-DD)", false);
                EditText iF = UIHelper.createInputField(this, "Instructions", false);
                UIHelper.addLabeledInput(this, b, "Title", tF);
                UIHelper.addLabeledInput(this, b, "Course", cF);
                UIHelper.addLabeledInput(this, b, "Due Date", dF);
                UIHelper.addLabeledInput(this, b, "Instructions", iF);
                Button go = UIHelper.createPrimaryButton(this, "Publish", MuiTheme.Palette.BLUE_MAIN);
                go.setOnClickListener(x -> {
                    try {
                        JSONObject req = new JSONObject();
                        req.put("title", tF.getText().toString().trim());
                        req.put("course", cF.getText().toString().trim());
                        req.put("due", dF.getText().toString().trim());
                        req.put("instructions", iF.getText().toString().trim());
                        api.post("/api/assignments", req.toString(), new ApiClient.Callback() {
                            @Override public void onSuccess(String ok) { d.dismiss(); Toast.makeText(MainActivity.this, "Assignment published", Toast.LENGTH_SHORT).show(); showAssignmentsSection(); }
                            @Override public void onError(String err) { Toast.makeText(MainActivity.this, err, Toast.LENGTH_LONG).show(); }
                        });
                    } catch (Exception ignored) {}
                });
                b.addView(go);
                d.show();
            });
            mainContentArea.addView(pubBtn);
        }

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, UIHelper.dp(this, 10), 0, 0);
        mainContentArea.addView(list);

        api.get("/api/assignments/submissions", new ApiClient.Callback() {
            @Override public void onSuccess(String subRes) {
                Map<String, JSONObject> mySubs = new HashMap<>();
                JSONArray allSubs = new JSONArray();
                try {
                    allSubs = new JSONArray(subRes);
                    for (int i = 0; i < allSubs.length(); i++) {
                        JSONObject s = allSubs.getJSONObject(i);
                        mySubs.put(s.optString("assignment_id"), s);
                    }
                } catch (Exception ignored) {}
                final JSONArray subsFinal = allSubs;
                loadAssignmentCards(list, mySubs, subsFinal);
            }
            @Override public void onError(String err) {
                loadAssignmentCards(list, new HashMap<>(), new JSONArray());
            }
        });
    }

    private void loadAssignmentCards(LinearLayout list, Map<String, JSONObject> mySubs, JSONArray allSubs) {
        api.get("/api/assignments", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject a = arr.getJSONObject(i);
                        String aid = a.optString("id", "");
                        JSONObject subObj = mySubs.get(aid);
                        boolean submitted = subObj != null;
                        LinearLayout card = UIHelper.createCard(MainActivity.this);
                        String badgeText = submitted ? subObj.optString("status", "SUBMITTED") : a.optString("status", "Open");
                        card.addView(UIHelper.createBadge(MainActivity.this, badgeText, submitted ? UIHelper.BadgeTone.SUCCESS : UIHelper.BadgeTone.WARNING));
                        TextView title = UIHelper.createTitle(MainActivity.this, a.optString("title", "Assignment"), 15);
                        title.setPadding(0, UIHelper.dp(MainActivity.this, 6), 0, UIHelper.dp(MainActivity.this, 2));
                        card.addView(title);
                        card.addView(UIHelper.createSubtitle(MainActivity.this, a.optString("course", "") + " · Due " + a.optString("due", ""), 12));
                        if (!a.optString("instructions", "").isEmpty()) {
                            card.addView(UIHelper.createSubtitle(MainActivity.this, a.optString("instructions", ""), 12));
                        }
                        if ("STUDENT".equals(userRole) && !submitted) {
                            Button subBtn = UIHelper.createPrimaryButton(MainActivity.this, "Submit Work", MuiTheme.Palette.BLUE_MAIN);
                            subBtn.setTextSize(12);
                            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                            slp.setMargins(0, UIHelper.dp(MainActivity.this, 8), 0, 0);
                            subBtn.setLayoutParams(slp);
                            subBtn.setOnClickListener(v -> {
                                LinearLayout b = new LinearLayout(MainActivity.this);
                                Dialog d = createMaterialDialog(b);
                                b.addView(UIHelper.createTitle(MainActivity.this, "Submit: " + a.optString("title", ""), 17));
                                EditText noteF = UIHelper.createInputField(MainActivity.this, "Submission notes", false);
                                EditText linkF = UIHelper.createInputField(MainActivity.this, "GitHub / Drive URL", false);
                                UIHelper.addLabeledInput(MainActivity.this, b, "Notes", noteF);
                                UIHelper.addLabeledInput(MainActivity.this, b, "Link", linkF);
                                Button send = UIHelper.createPrimaryButton(MainActivity.this, "Submit Assignment", MuiTheme.Palette.BLUE_MAIN);
                                send.setOnClickListener(x -> {
                                    try {
                                        JSONObject req = new JSONObject();
                                        req.put("assignment_id", aid);
                                        req.put("submission_note", noteF.getText().toString().trim());
                                        req.put("submission_link", linkF.getText().toString().trim());
                                        api.post("/api/assignments/submissions", req.toString(), new ApiClient.Callback() {
                                            @Override public void onSuccess(String ok) { d.dismiss(); Toast.makeText(MainActivity.this, "Submitted!", Toast.LENGTH_SHORT).show(); showAssignmentsSection(); }
                                            @Override public void onError(String err) { Toast.makeText(MainActivity.this, err, Toast.LENGTH_LONG).show(); }
                                        });
                                    } catch (Exception ignored) {}
                                });
                                b.addView(send);
                                d.show();
                            });
                            card.addView(subBtn);
                        }
                        list.addView(card);
                    }
                    if (("FACULTY".equals(userRole) || "ADMIN".equals(userRole)) && allSubs.length() > 0) {
                        list.addView(UIHelper.createTitle(MainActivity.this, "Student Submissions (" + allSubs.length() + ")", 16));
                        for (int i = 0; i < allSubs.length(); i++) {
                            JSONObject s = allSubs.getJSONObject(i);
                            LinearLayout sc = UIHelper.createCard(MainActivity.this);
                            sc.addView(UIHelper.createBadge(MainActivity.this, s.optString("status", "SUBMITTED"), "GRADED".equals(s.optString("status"))));
                            sc.addView(UIHelper.createTitle(MainActivity.this, s.optString("student_name", "") + " · " + s.optString("assignment_title", ""), 14));
                            sc.addView(UIHelper.createSubtitle(MainActivity.this, s.optString("submission_note", "") + " " + s.optString("submission_link", ""), 12));
                            list.addView(sc);
                        }
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
    }

    private void showCoursesSection() {
        renderSectionHeader("My Courses", "Subjects and credits");
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        mainContentArea.addView(list);
        api.get("/api/data?table=courses", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject c = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(MainActivity.this);
                        card.addView(UIHelper.createBadge(MainActivity.this, c.optString("credits", "4") + " Credits", UIHelper.BadgeTone.BLUE));
                        TextView title = UIHelper.createTitle(MainActivity.this, c.optString("code", "") + " · " + c.optString("name", "Course"), 15);
                        title.setPadding(0, UIHelper.dp(MainActivity.this, 6), 0, UIHelper.dp(MainActivity.this, 2));
                        card.addView(title);
                        card.addView(UIHelper.createSubtitle(MainActivity.this, "Faculty: " + c.optString("faculty", ""), 12));
                        list.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
    }

    private void showAttendanceSection() {
        renderSectionHeader("Smart Attendance", "Live database attendance, percentage & history");
        if ("FACULTY".equals(userRole) || "ADMIN".equals(userRole)) {
            CampusFeatureScreens.renderAttendanceManager(this, api, mainContentArea, userRole, this::showAttendanceSection);
            return;
        }
        Button hkBtn = UIHelper.createPrimaryButton(this, "Hackathon Attendance Credits", MuiTheme.Palette.BLUE_MAIN);
        hkBtn.setOnClickListener(v -> openMobileSection("Hackathon Credits", "Submit & verify hackathon exemptions", () -> MobileModules.renderHackathons(this, api, mainContentArea, userRole, this::showAttendanceSection)));
        mainContentArea.addView(hkBtn);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, UIHelper.dp(this, 10), 0, 0);
        mainContentArea.addView(list);

        api.get("/api/data?table=attendance", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    Map<String, int[]> byCourse = new LinkedHashMap<>();
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject r = arr.getJSONObject(i);
                        String course = r.optString("course", "General");
                        int[] counts = byCourse.computeIfAbsent(course, k -> new int[2]);
                        counts[1]++;
                        String st = r.optString("status", "");
                        if ("Present".equalsIgnoreCase(st) || "HACKATHON_CREDIT".equalsIgnoreCase(st)) counts[0]++;
                    }
                    if (byCourse.isEmpty()) {
                        LinearLayout empty = UIHelper.createCard(MainActivity.this);
                        empty.addView(UIHelper.createSubtitle(MainActivity.this, "No attendance records recorded yet.", 13));
                        list.addView(empty);
                        return;
                    }
                    for (var entry : byCourse.entrySet()) {
                        int p = entry.getValue()[0], t = entry.getValue()[1];
                        int pctVal = Math.round(p * 100f / Math.max(1, t));
                        boolean ok = pctVal >= 75;
                        LinearLayout card = UIHelper.createCard(MainActivity.this);
                        card.addView(UIHelper.createBadge(MainActivity.this, pctVal + "% · " + (ok ? "Eligible" : "Below 75%"), ok));
                        TextView title = UIHelper.createTitle(MainActivity.this, entry.getKey(), 15);
                        title.setPadding(0, UIHelper.dp(MainActivity.this, 6), 0, UIHelper.dp(MainActivity.this, 2));
                        card.addView(title);
                        card.addView(UIHelper.createSubtitle(MainActivity.this, p + "/" + t + " sessions present", 12));
                        card.addView(UIHelper.createGlassProgressBar(MainActivity.this, pctVal, ok ? MuiTheme.Palette.BLUE_MAIN : MuiTheme.Palette.WARNING));
                        list.addView(card);
                    }

                    list.addView(UIHelper.createTitle(MainActivity.this, "Attendance History", 16));
                    for (int i = arr.length() - 1; i >= Math.max(0, arr.length() - 20); i--) {
                        JSONObject r = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(MainActivity.this);
                        String st = r.optString("status", "");
                        card.addView(UIHelper.createBadge(MainActivity.this, st, "Present".equalsIgnoreCase(st) || "HACKATHON_CREDIT".equalsIgnoreCase(st)));
                        card.addView(UIHelper.createTitle(MainActivity.this, r.optString("course", "") + " · " + r.optString("date", ""), 14));
                        list.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {
                LinearLayout card = UIHelper.createCard(MainActivity.this);
                card.addView(UIHelper.createSubtitle(MainActivity.this, "Could not load attendance: " + err, 13));
                list.addView(card);
            }
        });
    }

    // ==========================================
    // FEES TAB
    // ==========================================
    private void loadFeesTab() {
        mainContentArea.addView(createPageHeader("Fees & Payments"));

        LinearLayout summaryCard = UIHelper.createGlassCard(this, MuiTheme.Palette.GLASS_DARK, MuiTheme.Palette.GLASS_BORDER_DARK, MuiTheme.Shape.RADIUS_XL);
        summaryCard.addView(UIHelper.createBadge(this, "Term Fees 2026", UIHelper.BadgeTone.BLUE));

        TextView amountTitle = UIHelper.createTitle(this, "Loading...", 28);
        amountTitle.setTextColor(Color.WHITE);
        amountTitle.setPadding(0, UIHelper.dp(this, 10), 0, UIHelper.dp(this, 14));
        summaryCard.addView(amountTitle);

        LinearLayout statsRow1 = new LinearLayout(this); statsRow1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout statsRow2 = new LinearLayout(this); statsRow2.setOrientation(LinearLayout.HORIZONTAL);
        statsRow2.setPadding(0, UIHelper.dp(this, 8), 0, UIHelper.dp(this, 14));
        summaryCard.addView(statsRow1);
        summaryCard.addView(statsRow2);

        Button payButton = UIHelper.createTonalButton(this, "Pay Fees Online", Color.WHITE, MuiTheme.Palette.BLUE_DARK);
        payButton.setVisibility(View.GONE);
        summaryCard.addView(payButton);
        mainContentArea.addView(summaryCard);

        LinearLayout breakdownCard = UIHelper.createCard(this);
        breakdownCard.addView(UIHelper.createTitle(this, "Fee Breakdown", 16));
        LinearLayout itemsList = new LinearLayout(this); itemsList.setOrientation(LinearLayout.VERTICAL);
        breakdownCard.addView(itemsList);
        mainContentArea.addView(breakdownCard);

        LinearLayout historyCard = UIHelper.createCard(this);
        historyCard.addView(UIHelper.createTitle(this, "Payment Receipts", 16));
        LinearLayout historyList = new LinearLayout(this); historyList.setOrientation(LinearLayout.VERTICAL);
        historyCard.addView(historyList);
        mainContentArea.addView(historyCard);

        final String feeType = userRole.startsWith("HOSTEL_") ? "HOSTEL" : "COLLEGE";
        api.get("/api/fees/summary?type=" + feeType, new ApiClient.Callback() {
            @Override public void onSuccess(String response) {
                try {
                    JSONObject res = new JSONObject(response);
                    double total = res.optDouble("total", 0.0);
                    double paid = res.optDouble("paid", 0.0);
                    double pending = res.optDouble("pending", 0.0);
                    String dueDate = res.optString("due_date", "30 days");
                    String status = res.optString("status", "Pending");

                    if (pending <= 0) {
                        amountTitle.setText("₹0.00 Paid");
                        payButton.setVisibility(View.GONE);
                    } else {
                        amountTitle.setText("₹" + String.format(Locale.US, "%,.2f", pending));
                        payButton.setVisibility(View.VISIBLE);
                        payButton.setText("Pay ₹" + String.format(Locale.US, "%,.0f", pending));
                        payButton.setOnClickListener(v -> showPaymentGatewayDialog(pending, feeType, "HOSTEL".equals(feeType) ? "Hostel Fee" : "College Fee"));
                    }
                    statsRow1.removeAllViews(); statsRow2.removeAllViews();
                    statsRow1.addView(createDarkStatTile("TOTAL", "₹" + String.format(Locale.US, "%,.0f", total), true));
                    statsRow1.addView(createDarkStatTile("PAID", "₹" + String.format(Locale.US, "%,.0f", paid), false));
                    statsRow2.addView(createDarkStatTile("STATUS", status, true));
                    statsRow2.addView(createDarkStatTile("DUE DATE", dueDate, false));

                    itemsList.removeAllViews();
                    JSONArray items = res.optJSONArray("items");
                    if (items != null) {
                        for (int i = 0; i < items.length(); i++) {
                            JSONObject item = items.getJSONObject(i);
                            LinearLayout row = new LinearLayout(MainActivity.this);
                            row.setOrientation(LinearLayout.HORIZONTAL);
                            row.setPadding(0, UIHelper.dp(MainActivity.this, 5), 0, UIHelper.dp(MainActivity.this, 5));
                            TextView nTv = UIHelper.createSubtitle(MainActivity.this, item.getString("name"), 13);
                            nTv.setTextColor(MuiTheme.ink(MainActivity.this));
                            nTv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                            row.addView(nTv);
                            row.addView(UIHelper.createTitle(MainActivity.this, "₹" + String.format(Locale.US, "%,.0f", item.getDouble("amount")), 13));
                            itemsList.addView(row);
                            if (i < items.length() - 1) itemsList.addView(UIHelper.createDivider(MainActivity.this));
                        }
                    }
                } catch (Exception e) { amountTitle.setText("Error loading fees"); }
            }
            @Override public void onError(String error) { amountTitle.setText("Unavailable"); }
        });

        api.get("/api/fees/history?type=" + feeType, new ApiClient.Callback() {
            @Override public void onSuccess(String response) {
                try {
                    JSONArray arr = new JSONArray(response);
                    historyList.removeAllViews();
                    if (arr.length() == 0) {
                        historyList.addView(UIHelper.createSubtitle(MainActivity.this, "No payments yet.", 13));
                        return;
                    }
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject txn = arr.getJSONObject(i);
                        LinearLayout row = new LinearLayout(MainActivity.this);
                        row.setOrientation(LinearLayout.HORIZONTAL);
                        row.setPadding(0, UIHelper.dp(MainActivity.this, 5), 0, UIHelper.dp(MainActivity.this, 5));
                        TextView l = UIHelper.createTitle(MainActivity.this, txn.optString("receipt_id", txn.optString("id", "TXN")), 13);
                        l.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                        row.addView(l);
                        TextView a = UIHelper.createTitle(MainActivity.this, "₹" + txn.optString("amount_rupees", "0"), 14);
                        a.setTextColor(MuiTheme.Palette.SUCCESS);
                        row.addView(a);
                        historyList.addView(row);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String error) {}
        });
    }

    private LinearLayout createDarkStatTile(String label, String value, boolean rightMargin) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(UIHelper.shapeDrawable(this, Color.parseColor("#29FFFFFF"), Color.parseColor("#3DFFFFFF"), MuiTheme.Shape.RADIUS_MD, 1));
        box.setPadding(UIHelper.dp(this, 12), UIHelper.dp(this, 10), UIHelper.dp(this, 12), UIHelper.dp(this, 10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        if (rightMargin) lp.setMargins(0, 0, UIHelper.dp(this, 8), 0);
        box.setLayoutParams(lp);
        box.addView(UIHelper.createOverline(this, label, Color.parseColor("#BFDBFE")));
        TextView val = UIHelper.createTitle(this, value, 14);
        val.setTextColor(Color.WHITE);
        box.addView(val);
        return box;
    }

    private void showPaymentGatewayDialog(double pendingAmount, String feeType, String feeCategory) {
        LinearLayout layout = new LinearLayout(this);
        Dialog dialog = createMaterialDialog(layout);
        layout.addView(UIHelper.createTitle(this, "Pay Fees", 19));
        TextView sub = UIHelper.createSubtitle(this, feeCategory + " · " + studentName, 12);
        sub.setPadding(0, UIHelper.dp(this, 2), 0, UIHelper.dp(this, 12));
        layout.addView(sub);

        RadioGroup methodGroup = new RadioGroup(this);
        RadioButton rbUpi = new RadioButton(this); rbUpi.setText("UPI"); rbUpi.setChecked(true); rbUpi.setTextColor(MuiTheme.ink(this));
        RadioButton rbCard = new RadioButton(this); rbCard.setText("Credit / Debit Card"); rbCard.setTextColor(MuiTheme.ink(this));
        RadioButton rbNet = new RadioButton(this); rbNet.setText("Net Banking"); rbNet.setTextColor(MuiTheme.ink(this));
        methodGroup.addView(rbUpi); methodGroup.addView(rbCard); methodGroup.addView(rbNet);
        layout.addView(methodGroup);

        Button proceedBtn = UIHelper.createPrimaryButton(this, "Pay ₹" + String.format(Locale.US, "%,.2f", pendingAmount), MuiTheme.Palette.BLUE_MAIN);
        proceedBtn.setOnClickListener(v -> {
            proceedBtn.setEnabled(false);
            String selectedMethod = rbCard.isChecked() ? "Credit/Debit Card" : (rbNet.isChecked() ? "Net Banking" : "UPI");
            try {
                JSONObject req = new JSONObject();
                req.put("type", feeType);
                req.put("amount", String.format(Locale.US, "%.2f", pendingAmount));
                req.put("method", selectedMethod);
                req.put("category", feeCategory);
                api.post("/api/fees/pay", req.toString(), new ApiClient.Callback() {
                    @Override public void onSuccess(String response) { dialog.dismiss(); Toast.makeText(MainActivity.this, "Payment recorded", Toast.LENGTH_SHORT).show(); loadFeesTab(); }
                    @Override public void onError(String error) { proceedBtn.setEnabled(true); Toast.makeText(MainActivity.this, error, Toast.LENGTH_LONG).show(); }
                });
            } catch (Exception e) { proceedBtn.setEnabled(true); }
        });
        layout.addView(proceedBtn);
        dialog.show();
    }

    // ==========================================
    // ACADEMICS TAB (100% LIVE DATABASE — ZERO FAKE DATA)
    // ==========================================
    private void loadAcademicsTab() {
        mainContentArea.addView(createPageHeader("FACULTY".equals(userRole) ? "My Classes" : "My Academics"));

        LinearLayout filterRow = new LinearLayout(this);
        filterRow.setOrientation(LinearLayout.HORIZONTAL);
        filterRow.setPadding(0, 0, 0, UIHelper.dp(this, 14));

        Button allBtn = UIHelper.createChipButton(this, "All", "ALL".equals(academicsFilter));
        allBtn.setOnClickListener(v -> { academicsFilter = "ALL"; refreshCurrentTab(); });
        filterRow.addView(allBtn);

        Button attBtn = UIHelper.createChipButton(this, "Attendance", "ATT".equals(academicsFilter));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        alp.setMargins(UIHelper.dp(this, 8), 0, 0, 0);
        attBtn.setLayoutParams(alp);
        attBtn.setOnClickListener(v -> { academicsFilter = "ATT"; refreshCurrentTab(); });
        filterRow.addView(attBtn);

        Button crsBtn = UIHelper.createChipButton(this, "Courses", "CRS".equals(academicsFilter));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.setMargins(UIHelper.dp(this, 8), 0, 0, 0);
        crsBtn.setLayoutParams(clp);
        crsBtn.setOnClickListener(v -> { academicsFilter = "CRS"; refreshCurrentTab(); });
        filterRow.addView(crsBtn);

        Button ttBtn = UIHelper.createChipButton(this, "Timetable", false);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tlp.setMargins(UIHelper.dp(this, 8), 0, 0, 0);
        ttBtn.setLayoutParams(tlp);
        ttBtn.setOnClickListener(v -> openMobileSection("Smart Timetable", "Weekly schedule", () -> MobileModules.renderTimetable(this, api, mainContentArea)));
        filterRow.addView(ttBtn);

        mainContentArea.addView(filterRow);

        if ("ALL".equals(academicsFilter) || "ATT".equals(academicsFilter)) {
            LinearLayout attWrap = new LinearLayout(this);
            attWrap.setOrientation(LinearLayout.VERTICAL);
            mainContentArea.addView(attWrap);

            if ("FACULTY".equals(userRole) || "ADMIN".equals(userRole)) {
                Button markBtn = UIHelper.createPrimaryButton(this, "Mark Student Attendance", MuiTheme.Palette.BLUE_MAIN);
                markBtn.setOnClickListener(v -> showAttendanceSection());
                attWrap.addView(markBtn);
            }

            api.get("/api/data?table=attendance", new ApiClient.Callback() {
                @Override public void onSuccess(String res) {
                    try {
                        JSONArray arr = new JSONArray(res);
                        Map<String, int[]> byCourse = new LinkedHashMap<>();
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject r = arr.getJSONObject(i);
                            String course = r.optString("course", "General");
                            int[] counts = byCourse.computeIfAbsent(course, k -> new int[2]);
                            counts[1]++;
                            String st = r.optString("status", "");
                            if ("Present".equalsIgnoreCase(st) || "HACKATHON_CREDIT".equalsIgnoreCase(st)) counts[0]++;
                        }
                        if (byCourse.isEmpty()) {
                            LinearLayout empty = UIHelper.createCard(MainActivity.this);
                            empty.addView(UIHelper.createSubtitle(MainActivity.this, "No attendance records found in database yet.", 13));
                            attWrap.addView(empty);
                            return;
                        }
                        for (var entry : byCourse.entrySet()) {
                            int p = entry.getValue()[0], t = entry.getValue()[1];
                            int pctVal = Math.round(p * 100f / Math.max(1, t));
                            boolean ok = pctVal >= 75;
                            LinearLayout card = UIHelper.createCard(MainActivity.this);
                            card.addView(UIHelper.createBadge(MainActivity.this, ok ? "Eligible" : "Below 75%", ok));
                            TextView title = UIHelper.createTitle(MainActivity.this, entry.getKey(), 15);
                            title.setPadding(0, UIHelper.dp(MainActivity.this, 6), 0, UIHelper.dp(MainActivity.this, 2));
                            card.addView(title);
                            card.addView(UIHelper.createSubtitle(MainActivity.this, p + "/" + t + " classes · " + pctVal + "%", 12));
                            card.addView(UIHelper.createGlassProgressBar(MainActivity.this, pctVal, ok ? MuiTheme.Palette.BLUE_MAIN : MuiTheme.Palette.WARNING));
                            attWrap.addView(card);
                        }
                    } catch (Exception ignored) {}
                }
                @Override public void onError(String err) {}
            });
        }

        if ("ALL".equals(academicsFilter) || "CRS".equals(academicsFilter)) {
            LinearLayout coursesWrap = new LinearLayout(this);
            coursesWrap.setOrientation(LinearLayout.VERTICAL);
            mainContentArea.addView(coursesWrap);

            api.get("/api/data?table=courses", new ApiClient.Callback() {
                @Override public void onSuccess(String response) {
                    try {
                        JSONArray arr = new JSONArray(response);
                        coursesWrap.removeAllViews();
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject c = arr.getJSONObject(i);
                            LinearLayout card = UIHelper.createCard(MainActivity.this);
                            card.addView(UIHelper.createBadge(MainActivity.this, c.optString("credits", "4") + " Credits", UIHelper.BadgeTone.BLUE));
                            TextView title = UIHelper.createTitle(MainActivity.this, c.optString("code", "") + " · " + c.optString("name", ""), 15);
                            title.setPadding(0, UIHelper.dp(MainActivity.this, 6), 0, UIHelper.dp(MainActivity.this, 2));
                            card.addView(title);
                            card.addView(UIHelper.createSubtitle(MainActivity.this, "Faculty: " + c.optString("faculty", ""), 12));
                            coursesWrap.addView(card);
                        }
                    } catch (Exception ignored) {}
                }
                @Override public void onError(String error) {}
            });
        }
    }

    // ==========================================
    // CONNECT / DIRECTORY TAB
    // ==========================================
    private void loadConnectTab() {
        mainContentArea.addView(createPageHeader("Campus Directory"));

        LinearLayout myProfileCard = UIHelper.createGlassCard(this, MuiTheme.skySoft(this), MuiTheme.cardBorder(this), MuiTheme.Shape.RADIUS_LG);
        myProfileCard.addView(UIHelper.createBadge(this, userRole, UIHelper.BadgeTone.BLUE));
        TextView myName = UIHelper.createTitle(this, studentName, 17);
        myName.setPadding(0, UIHelper.dp(this, 8), 0, UIHelper.dp(this, 2));
        myProfileCard.addView(myName);

        TextView myRole = UIHelper.createSubtitle(this, "Students, Faculty Connect & LinkedIn", 12);
        myRole.setPadding(0, 0, 0, UIHelper.dp(this, 12));
        myProfileCard.addView(myRole);

        LinearLayout myActions = new LinearLayout(this);
        myActions.setOrientation(LinearLayout.HORIZONTAL);
        Button editProfileBtn = UIHelper.createPrimaryButton(this, "Edit My Profile", MuiTheme.Palette.BLUE_MAIN);
        editProfileBtn.setTextSize(12);
        editProfileBtn.setOnClickListener(v -> MobileModules.showFullProfileDialog(this, api, studentName, userUsername, this::loadConnectTab));
        myActions.addView(editProfileBtn);

        Button myLinkedInBtn = UIHelper.createTonalButton(this, "LinkedIn", MuiTheme.Palette.LINKEDIN_BG, MuiTheme.Palette.LINKEDIN);
        myLinkedInBtn.setTextSize(12);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        llp.setMargins(UIHelper.dp(this, 8), 0, 0, 0);
        myLinkedInBtn.setLayoutParams(llp);
        myLinkedInBtn.setOnClickListener(v -> openLinkedInProfile("https://www.linkedin.com/in/" + studentName.toLowerCase(Locale.US).replaceAll("[^a-z0-9]", "-")));
        myActions.addView(myLinkedInBtn);

        myProfileCard.addView(myActions);
        mainContentArea.addView(myProfileCard);

        EditText[] searchHolder = new EditText[1];
        mainContentArea.addView(UIHelper.createSearchBar(this, "Search name, skills, cabin or department...", searchHolder));

        LinearLayout filterRow = new LinearLayout(this);
        filterRow.setOrientation(LinearLayout.HORIZONTAL);
        filterRow.setPadding(0, 0, 0, UIHelper.dp(this, 12));

        currentDirectoryFilter = "ALL";
        chipAllBtn = UIHelper.createChipButton(this, "All", true);
        chipAllBtn.setOnClickListener(v -> filterDirectory("ALL", searchHolder[0].getText().toString()));
        filterRow.addView(chipAllBtn);

        chipStudentBtn = UIHelper.createChipButton(this, "Students", false);
        LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        stlp.setMargins(UIHelper.dp(this, 8), 0, 0, 0);
        chipStudentBtn.setLayoutParams(stlp);
        chipStudentBtn.setOnClickListener(v -> filterDirectory("Student", searchHolder[0].getText().toString()));
        filterRow.addView(chipStudentBtn);

        chipFacultyBtn = UIHelper.createChipButton(this, "Faculty", false);
        LinearLayout.LayoutParams fclp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        fclp.setMargins(UIHelper.dp(this, 8), 0, 0, 0);
        chipFacultyBtn.setLayoutParams(fclp);
        chipFacultyBtn.setOnClickListener(v -> filterDirectory("Faculty", searchHolder[0].getText().toString()));
        filterRow.addView(chipFacultyBtn);
        mainContentArea.addView(filterRow);

        directoryContainerRef = new LinearLayout(this);
        directoryContainerRef.setOrientation(LinearLayout.VERTICAL);
        mainContentArea.addView(directoryContainerRef);

        searchHolder[0].addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { renderDirectoryItems(directoryContainerRef, currentDirectoryFilter, s.toString()); }
            @Override public void afterTextChanged(Editable s) {}
        });

        api.get("/api/directory", new ApiClient.Callback() {
            @Override public void onSuccess(String response) {
                try {
                    JSONArray arr = new JSONArray(response);
                    directoryList.clear();
                    for (int i = 0; i < arr.length(); i++) directoryList.add(arr.getJSONObject(i));
                    renderDirectoryItems(directoryContainerRef, currentDirectoryFilter, searchHolder[0].getText().toString());
                } catch (Exception ignored) {}
            }
            @Override public void onError(String error) {
                directoryContainerRef.addView(UIHelper.createSubtitle(MainActivity.this, "Failed to load directory: " + error, 13));
            }
        });
    }

    private void updateChipStyle(Button btn, boolean active) {
        if (btn == null) return;
        int bg = active ? MuiTheme.Palette.BLUE_MAIN : MuiTheme.cardSurface(this);
        int fg = active ? Color.WHITE : MuiTheme.ink(this);
        int border = active ? MuiTheme.Palette.BLUE_MAIN : MuiTheme.cardBorder(this);
        btn.setTextColor(fg);
        btn.setBackground(UIHelper.rippleWrapper(UIHelper.shapeDrawable(this, bg, border, MuiTheme.Shape.RADIUS_PILL, 1), Color.parseColor("#222563EB")));
    }

    private void filterDirectory(String filter, String query) {
        currentDirectoryFilter = filter;
        updateChipStyle(chipAllBtn, "ALL".equals(filter));
        updateChipStyle(chipStudentBtn, "Student".equals(filter));
        updateChipStyle(chipFacultyBtn, "Faculty".equals(filter));
        if (directoryContainerRef != null) renderDirectoryItems(directoryContainerRef, filter, query);
    }

    private void renderDirectoryItems(LinearLayout container, String filter, String query) {
        container.removeAllViews();
        String q = query.toLowerCase(Locale.US).trim();
        int matches = 0;
        for (JSONObject person : directoryList) {
            String name = person.optString("name", "");
            String role = person.optString("role", "Student");
            String dept = person.optString("department", person.optString("course", "Engineering"));
            String skills = person.optString("skills", "");
            String email = person.optString("email", "");
            String linkedin = person.optString("linkedin", "");
            String cabin = person.optString("cabin", "");
            String avail = person.optString("availability", "");

            if (!"ALL".equals(filter) && !role.equalsIgnoreCase(filter)) continue;
            if (!q.isEmpty() && !(name + " " + dept + " " + skills + " " + email + " " + cabin).toLowerCase(Locale.US).contains(q)) continue;

            matches++;
            LinearLayout card = UIHelper.createCard(this);
            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            boolean isFaculty = "Faculty".equalsIgnoreCase(role);
            TextView avatar = UIHelper.createAvatar(this, getInitials(name), isFaculty ? MuiTheme.Palette.GOLD_SOFT : MuiTheme.Palette.SKY_SOFT, isFaculty ? MuiTheme.Palette.WARNING : MuiTheme.Palette.BLUE_DARK, 44, 14);
            LinearLayout.LayoutParams avlp = (LinearLayout.LayoutParams) avatar.getLayoutParams();
            avlp.setMargins(0, 0, UIHelper.dp(this, 12), 0);
            avatar.setLayoutParams(avlp);
            top.addView(avatar);

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            info.addView(UIHelper.createTitle(this, name, 15));
            info.addView(UIHelper.createSubtitle(this, role + " · " + dept, 12));
            top.addView(info);
            card.addView(top);

            if (isFaculty && (!cabin.isEmpty() || !avail.isEmpty())) {
                card.addView(UIHelper.createSubtitle(this, cabin + (avail.isEmpty() ? "" : " · " + avail), 12));
            } else if (!skills.isEmpty()) {
                card.addView(UIHelper.createSubtitle(this, skills, 12));
            }

            LinearLayout btnRow = new LinearLayout(this);
            btnRow.setOrientation(LinearLayout.HORIZONTAL);
            btnRow.setPadding(0, UIHelper.dp(this, 10), 0, 0);

            Button lnBtn = UIHelper.createTonalButton(this, "LinkedIn", MuiTheme.Palette.LINKEDIN_BG, MuiTheme.Palette.LINKEDIN);
            lnBtn.setTextSize(12);
            final String targetUrl = !linkedin.isEmpty() ? linkedin : "https://www.linkedin.com/in/" + name.toLowerCase(Locale.US).replaceAll("[^a-z0-9]", "-");
            lnBtn.setOnClickListener(v -> openLinkedInProfile(targetUrl));
            btnRow.addView(lnBtn);

            if (!email.isEmpty()) {
                Button mailBtn = UIHelper.createOutlinedButton(this, "Email", MuiTheme.Palette.BLUE_DARK);
                mailBtn.setTextSize(12);
                LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                mlp.setMargins(UIHelper.dp(this, 8), 0, 0, 0);
                mailBtn.setLayoutParams(mlp);
                mailBtn.setOnClickListener(v -> {
                    Intent intent = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + email));
                    try { startActivity(intent); } catch (Exception ignored) {}
                });
                btnRow.addView(mailBtn);
            }
            card.addView(btnRow);
            container.addView(card);
        }
        if (matches == 0) {
            LinearLayout emptyCard = UIHelper.createCard(this);
            emptyCard.addView(UIHelper.createSubtitle(this, "No matching profiles found.", 13));
            container.addView(emptyCard);
        }
    }

    private String getInitials(String name) {
        String[] parts = name.trim().split("\\s+");
        if (parts.length >= 2) return (parts[0].substring(0, 1) + parts[1].substring(0, 1)).toUpperCase(Locale.US);
        if (parts.length == 1 && !parts[0].isEmpty()) return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase(Locale.US);
        return "SC";
    }

    private void openLinkedInProfile(String url) {
        try {
            if (!url.startsWith("http://") && !url.startsWith("https://")) url = "https://" + url;
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) { Toast.makeText(this, "Unable to open link", Toast.LENGTH_SHORT).show(); }
    }
}
