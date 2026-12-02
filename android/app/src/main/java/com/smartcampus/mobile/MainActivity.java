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
import android.util.Patterns;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private ApiClient api;
    private FrameLayout rootFrame;
    private ScrollView mainScroll;
    private LinearLayout mainContentArea;
    private LinearLayout floatingNav;
    private View networkStatusDot;
    private String currentTab = "home";
    private String studentName = "Aditya Verma";
    private String userRole = "STUDENT";
    private String userUsername = "student";

    private final List<JSONObject> directoryList = new ArrayList<>();
    private String currentDirectoryFilter = "ALL";
    private Button chipAllBtn, chipStudentBtn, chipFacultyBtn;
    private LinearLayout directoryContainerRef;
    private final List<JSONObject> libraryBooksCache = new ArrayList<>();
    private String academicsFilter = "ALL";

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
        showStartupConnectView();
    }

    private void showStartupConnectView() {
        setTheme(R.style.AppTheme);
        setStatusBarColorSafe(MuiTheme.Palette.BLUE_DEEP, false);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackground(new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{MuiTheme.Palette.BLUE_DEEP, MuiTheme.Palette.BLUE_SAPPHIRE, Color.parseColor("#EEF4FF")}
        ));
        int pad = UIHelper.dp(this, 28);
        root.setPadding(pad, pad, pad, pad);

        ImageView emblem = new ImageView(this);
        emblem.setImageResource(R.drawable.ic_campus_emblem);
        int emblemSize = UIHelper.dp(this, 78);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(emblemSize, emblemSize);
        elp.setMargins(0, 0, 0, UIHelper.dp(this, 16));
        emblem.setLayoutParams(elp);
        root.addView(emblem);

        TextView title = new TextView(this);
        title.setText("Smart Campus 360");
        title.setTextSize(26);
        title.setTextColor(Color.WHITE);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("GM UNIVERSITY DIGITAL CAMPUS");
        sub.setTextSize(11);
        sub.setLetterSpacing(0.12f);
        sub.setTextColor(Color.parseColor("#DBEAFE"));
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, UIHelper.dp(this, 4), 0, UIHelper.dp(this, 24));
        root.addView(sub);

        LinearLayout statusCard = UIHelper.createGlassCard(
            this,
            Color.WHITE,
            MuiTheme.Palette.SKY_BORDER,
            MuiTheme.Shape.RADIUS_XL
        );
        statusCard.setGravity(Gravity.CENTER_HORIZONTAL);
        int cp = UIHelper.dp(this, 22);
        statusCard.setPadding(cp, cp, cp, cp);

        ProgressBar spinner = new ProgressBar(this);
        LinearLayout.LayoutParams splp = new LinearLayout.LayoutParams(UIHelper.dp(this, 36), UIHelper.dp(this, 36));
        splp.setMargins(0, 0, 0, UIHelper.dp(this, 12));
        spinner.setLayoutParams(splp);
        statusCard.addView(spinner);

        TextView statusTv = UIHelper.createTitle(this, "Connecting automatically...", 15);
        statusTv.setGravity(Gravity.CENTER);
        statusCard.addView(statusTv);

        TextView detailTv = UIHelper.createSubtitle(this, "Verifying secure connection to Smart Campus 360", 12);
        detailTv.setGravity(Gravity.CENTER);
        detailTv.setPadding(0, UIHelper.dp(this, 6), 0, UIHelper.dp(this, 14));
        statusCard.addView(detailTv);

        Button retryBtn = UIHelper.createPrimaryButton(this, "Retry Connection", MuiTheme.Palette.BLUE_MAIN);
        retryBtn.setVisibility(View.GONE);
        statusCard.addView(retryBtn);

        Button goLoginBtn = UIHelper.createTonalButton(this, "Continue to Sign In", MuiTheme.Palette.SKY_SOFT, MuiTheme.Palette.BLUE_DARK);
        LinearLayout.LayoutParams gllp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        gllp.setMargins(0, UIHelper.dp(this, 8), 0, 0);
        goLoginBtn.setLayoutParams(gllp);
        goLoginBtn.setVisibility(View.GONE);
        statusCard.addView(goLoginBtn);

        root.addView(statusCard);
        setContentView(root);

        Runnable runConnect = new Runnable() {
            @Override
            public void run() {
                spinner.setVisibility(View.VISIBLE);
                retryBtn.setVisibility(View.GONE);
                goLoginBtn.setVisibility(View.GONE);
                statusTv.setText("Connecting automatically...");
                detailTv.setText("Verifying secure connection to Smart Campus 360");

                if (!api.getToken().isEmpty()) {
                    api.validateSavedSession(new ApiClient.Callback() {
                        @Override public void onSuccess(String response) {
                            studentName = api.getSavedName();
                            userRole = api.getSavedRole();
                            userUsername = api.getSavedUsername();
                            showAppShell();
                        }
                        @Override public void onError(String error) {
                            if (api.getToken().isEmpty()) {
                                showLoginView(error, false);
                            } else {
                                spinner.setVisibility(View.GONE);
                                statusTv.setText("Connection Issue");
                                detailTv.setText(error);
                                retryBtn.setVisibility(View.VISIBLE);
                                goLoginBtn.setVisibility(View.VISIBLE);
                            }
                        }
                    });
                } else {
                    api.connectAutomatically(new ApiClient.Callback() {
                        @Override public void onSuccess(String response) {
                            showLoginView(null, true);
                        }
                        @Override public void onError(String error) {
                            showLoginView(error, false);
                        }
                    });
                }
            }
        };

        retryBtn.setOnClickListener(v -> runConnect.run());
        goLoginBtn.setOnClickListener(v -> {
            api.clearSession();
            showLoginView(null, false);
        });
        runConnect.run();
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
    // MODERN BLUE & WHITE AUTH VIEW (Sign In / Register / Forgot Password)
    // ==========================================
    private void showLoginView() {
        showLoginView(null, false);
    }

    private void showLoginView(String initialBannerError, boolean initiallyConnected) {
        setTheme(R.style.AppTheme);
        setStatusBarColorSafe(MuiTheme.Palette.BLUE_DEEP, false);

        FrameLayout frame = new FrameLayout(this);

        LinearLayout bgGradient = new LinearLayout(this);
        bgGradient.setOrientation(LinearLayout.VERTICAL);
        bgGradient.setBackground(new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{MuiTheme.Palette.BLUE_DEEP, MuiTheme.Palette.BLUE_MAIN, Color.parseColor("#F4F8FF"), Color.WHITE}
        ));
        bgGradient.setLayoutParams(new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ));
        frame.addView(bgGradient);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setLayoutParams(new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ));

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.CENTER_VERTICAL);
        int p = UIHelper.dp(this, 20);
        outer.setPadding(p, UIHelper.dp(this, 28), p, UIHelper.dp(this, 24));

        // Responsive max-width container (520dp max on tablets)
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int screenWidthDp = getResources().getConfiguration().screenWidthDp;
        int maxW = screenWidthDp > 560 ? UIHelper.dp(this, 480) : LinearLayout.LayoutParams.MATCH_PARENT;
        layout.setLayoutParams(new LinearLayout.LayoutParams(maxW, LinearLayout.LayoutParams.WRAP_CONTENT));
        outer.addView(layout);
        scroll.addView(outer);

        // Clean Blue & White Branding Header
        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.VERTICAL);
        brand.setGravity(Gravity.CENTER_HORIZONTAL);
        brand.setPadding(0, 0, 0, UIHelper.dp(this, 18));

        ImageView emblem = new ImageView(this);
        emblem.setImageResource(R.drawable.ic_campus_emblem);
        int emblemSize = UIHelper.dp(this, 64);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(emblemSize, emblemSize);
        elp.setMargins(0, 0, 0, UIHelper.dp(this, 10));
        emblem.setLayoutParams(elp);
        brand.addView(emblem);

        TextView uniPill = UIHelper.createBadge(this, "GM UNIVERSITY", UIHelper.BadgeTone.NEUTRAL);
        brand.addView(uniPill);

        TextView title = new TextView(this);
        title.setText("Smart Campus 360");
        title.setTextSize(26);
        title.setTextColor(Color.WHITE);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, UIHelper.dp(this, 8), 0, UIHelper.dp(this, 2));
        brand.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Unified Student, Faculty & Campus Portal");
        subtitle.setTextSize(13);
        subtitle.setTextColor(Color.parseColor("#DBEAFE"));
        subtitle.setGravity(Gravity.CENTER);
        brand.addView(subtitle);
        layout.addView(brand);

        // Pure White Elevated Auth Card
        LinearLayout card = UIHelper.createGlassCard(
            this,
            Color.WHITE,
            MuiTheme.Palette.SKY_BORDER,
            MuiTheme.Shape.RADIUS_XL
        );
        int cp = UIHelper.dp(this, 22);
        card.setPadding(cp, cp, cp, cp);
        card.setElevation(UIHelper.dp(this, 6));

        // Sign In / Create Account Segmented Toggle
        LinearLayout modeBar = new LinearLayout(this);
        modeBar.setOrientation(LinearLayout.HORIZONTAL);
        modeBar.setBackground(UIHelper.shapeDrawable(this, MuiTheme.Palette.SKY_SOFT, MuiTheme.Palette.SKY_BORDER, MuiTheme.Shape.RADIUS_PILL, 1));
        int mp = UIHelper.dp(this, 4);
        modeBar.setPadding(mp, mp, mp, mp);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        mlp.setMargins(0, 0, 0, UIHelper.dp(this, 16));
        modeBar.setLayoutParams(mlp);

        Button tabSignIn = UIHelper.createChipButton(this, "Sign In", true);
        tabSignIn.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        Button tabRegister = UIHelper.createChipButton(this, "Create Account", false);
        tabRegister.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        modeBar.addView(tabSignIn);
        modeBar.addView(tabRegister);
        card.addView(modeBar);

        TextView authTitle = UIHelper.createTitle(this, "Welcome Back", 20);
        card.addView(authTitle);
        TextView authSub = UIHelper.createSubtitle(this, "Sign in with your university email and password", 12);
        authSub.setPadding(0, UIHelper.dp(this, 2), 0, UIHelper.dp(this, 14));
        card.addView(authSub);

        // Feedback / Error Banner inside card
        TextView messageBanner = new TextView(this);
        messageBanner.setTextSize(12);
        messageBanner.setPadding(UIHelper.dp(this, 12), UIHelper.dp(this, 10), UIHelper.dp(this, 12), UIHelper.dp(this, 10));
        LinearLayout.LayoutParams bnrLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bnrLp.setMargins(0, 0, 0, UIHelper.dp(this, 12));
        messageBanner.setLayoutParams(bnrLp);
        messageBanner.setVisibility(View.GONE);
        card.addView(messageBanner);

        // Registration-only fields container
        LinearLayout registerFields = new LinearLayout(this);
        registerFields.setOrientation(LinearLayout.VERTICAL);
        registerFields.setVisibility(View.GONE);

        EditText fullNameField = UIHelper.createInputField(this, "e.g. Aditya Verma", false);
        UIHelper.addLabeledInput(this, registerFields, "Full Name", fullNameField);

        TextView roleLabel = UIHelper.createTitle(this, "Account Role", 12);
        roleLabel.setTextColor(MuiTheme.Palette.MUTED);
        roleLabel.setPadding(UIHelper.dp(this, 4), 0, 0, UIHelper.dp(this, 6));
        registerFields.addView(roleLabel);

        final String[] selectedRegisterRole = {"STUDENT"};
        LinearLayout regRoleRow = new LinearLayout(this);
        regRoleRow.setOrientation(LinearLayout.HORIZONTAL);
        regRoleRow.setPadding(0, 0, 0, UIHelper.dp(this, 12));
        String[][] regRoles = {
            {"Student", "STUDENT"},
            {"Faculty", "FACULTY"},
            {"Hostel", "HOSTEL_STUDENT"}
        };
        List<Button> regRoleBtns = new ArrayList<>();
        for (int i = 0; i < regRoles.length; i++) {
            final String rLabel = regRoles[i][0];
            final String rCode = regRoles[i][1];
            Button rBtn = UIHelper.createChipButton(this, rLabel, i == 0);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            if (i > 0) rlp.setMargins(UIHelper.dp(this, 6), 0, 0, 0);
            rBtn.setLayoutParams(rlp);
            rBtn.setOnClickListener(v -> {
                selectedRegisterRole[0] = rCode;
                for (Button other : regRoleBtns) {
                    boolean active = other == rBtn;
                    other.setBackground(UIHelper.shapeDrawable(
                        this,
                        active ? MuiTheme.Palette.BLUE_MAIN : MuiTheme.Palette.SKY_SOFT,
                        active ? MuiTheme.Palette.BLUE_MAIN : MuiTheme.Palette.SKY_BORDER,
                        MuiTheme.Shape.RADIUS_PILL,
                        1
                    ));
                    other.setTextColor(active ? Color.WHITE : MuiTheme.Palette.INK);
                }
            });
            regRoleBtns.add(rBtn);
            regRoleRow.addView(rBtn);
        }
        registerFields.addView(regRoleRow);
        card.addView(registerFields);

        // Shared Email / Username input
        EditText emailField = UIHelper.createInputField(this, "student@smartcampus.edu", false);
        emailField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        UIHelper.addLabeledInput(this, card, "Email Address", emailField);

        // Password input with Show/Hide toggle
        TextView passLabel = UIHelper.createTitle(this, "Password", 12);
        passLabel.setTextColor(MuiTheme.Palette.MUTED);
        passLabel.setPadding(UIHelper.dp(this, 4), 0, 0, UIHelper.dp(this, 5));
        card.addView(passLabel);

        LinearLayout passWrap = new LinearLayout(this);
        passWrap.setOrientation(LinearLayout.HORIZONTAL);
        passWrap.setGravity(Gravity.CENTER_VERTICAL);
        passWrap.setBackground(UIHelper.shapeDrawable(this, MuiTheme.Palette.GLASS_INPUT, MuiTheme.Palette.SKY_BORDER, MuiTheme.Shape.RADIUS_MD, 1));
        LinearLayout.LayoutParams pwLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        pwLp.setMargins(0, 0, 0, UIHelper.dp(this, 10));
        passWrap.setLayoutParams(pwLp);

        EditText passField = new EditText(this);
        passField.setHint("Enter your password");
        passField.setHintTextColor(MuiTheme.Palette.DISABLED);
        passField.setTextColor(MuiTheme.Palette.INK);
        passField.setTextSize(14);
        passField.setBackground(null);
        passField.setPadding(UIHelper.dp(this, 16), UIHelper.dp(this, 13), UIHelper.dp(this, 8), UIHelper.dp(this, 13));
        passField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        passField.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        passWrap.addView(passField);

        final boolean[] passwordVisible = {false};
        Button togglePassBtn = UIHelper.createTonalButton(this, "Show", MuiTheme.Palette.SKY_SOFT, MuiTheme.Palette.BLUE_DARK);
        LinearLayout.LayoutParams tpLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tpLp.setMargins(0, 0, UIHelper.dp(this, 6), 0);
        togglePassBtn.setLayoutParams(tpLp);
        togglePassBtn.setPadding(UIHelper.dp(this, 10), UIHelper.dp(this, 6), UIHelper.dp(this, 10), UIHelper.dp(this, 6));
        togglePassBtn.setOnClickListener(v -> {
            passwordVisible[0] = !passwordVisible[0];
            passField.setInputType(InputType.TYPE_CLASS_TEXT | (passwordVisible[0]
                ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                : InputType.TYPE_TEXT_VARIATION_PASSWORD));
            passField.setSelection(passField.getText().length());
            togglePassBtn.setText(passwordVisible[0] ? "Hide" : "Show");
        });
        passWrap.addView(togglePassBtn);
        card.addView(passWrap);

        // Confirm Password (Registration only)
        LinearLayout confirmWrap = new LinearLayout(this);
        confirmWrap.setOrientation(LinearLayout.VERTICAL);
        confirmWrap.setVisibility(View.GONE);
        EditText confirmPassField = UIHelper.createInputField(this, "Re-enter password", true);
        UIHelper.addLabeledInput(this, confirmWrap, "Confirm Password", confirmPassField);
        card.addView(confirmWrap);

        // Forgot Password Link (Sign In only)
        TextView forgotLink = new TextView(this);
        forgotLink.setText("Forgot Password?");
        forgotLink.setTextColor(MuiTheme.Palette.BLUE_MAIN);
        forgotLink.setTextSize(13);
        forgotLink.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        forgotLink.setGravity(Gravity.END);
        forgotLink.setPadding(UIHelper.dp(this, 4), UIHelper.dp(this, 2), UIHelper.dp(this, 4), UIHelper.dp(this, 14));
        card.addView(forgotLink);

        // Loading indicator row
        LinearLayout loadingRow = new LinearLayout(this);
        loadingRow.setOrientation(LinearLayout.HORIZONTAL);
        loadingRow.setGravity(Gravity.CENTER);
        loadingRow.setPadding(0, 0, 0, UIHelper.dp(this, 10));
        loadingRow.setVisibility(View.GONE);
        ProgressBar authProgress = new ProgressBar(this);
        int prSize = UIHelper.dp(this, 20);
        LinearLayout.LayoutParams prLp = new LinearLayout.LayoutParams(prSize, prSize);
        prLp.setMargins(0, 0, UIHelper.dp(this, 8), 0);
        authProgress.setLayoutParams(prLp);
        TextView loadingText = UIHelper.createSubtitle(this, "Signing in securely...", 12);
        loadingRow.addView(authProgress);
        loadingRow.addView(loadingText);
        card.addView(loadingRow);

        Button submitBtn = UIHelper.createPrimaryButton(this, "Sign In", MuiTheme.Palette.BLUE_MAIN);
        LinearLayout.LayoutParams lbp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lbp.setMargins(0, UIHelper.dp(this, 2), 0, UIHelper.dp(this, 8));
        submitBtn.setLayoutParams(lbp);
        card.addView(submitBtn);

        TextView authFootNote = UIHelper.createSubtitle(
            this,
            api.isFirebaseConfigured()
                ? "Protected by Firebase Authentication · Session stays active until logout"
                : "Encrypted campus session · Stays signed in until you log out",
            11
        );
        authFootNote.setGravity(Gravity.CENTER);
        card.addView(authFootNote);
        layout.addView(card);

        // Clean Online Status Strip (No IP addresses, No manual IP configuration)
        LinearLayout statusStrip = UIHelper.createGlassCard(
            this,
            Color.WHITE,
            MuiTheme.Palette.SKY_BORDER,
            MuiTheme.Shape.RADIUS_LG
        );
        statusStrip.setOrientation(LinearLayout.HORIZONTAL);
        statusStrip.setGravity(Gravity.CENTER_VERTICAL);
        statusStrip.setPadding(UIHelper.dp(this, 14), UIHelper.dp(this, 10), UIHelper.dp(this, 14), UIHelper.dp(this, 10));

        View statusDot = new View(this);
        int sdPx = UIHelper.dp(this, 9);
        LinearLayout.LayoutParams sdLp = new LinearLayout.LayoutParams(sdPx, sdPx);
        sdLp.setMargins(0, 0, UIHelper.dp(this, 10), 0);
        statusDot.setLayoutParams(sdLp);

        TextView connStatusTv = UIHelper.createSubtitle(this, "Checking service status...", 12);
        connStatusTv.setTextColor(MuiTheme.Palette.INK);
        connStatusTv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        Button connRetryBtn = UIHelper.createTonalButton(this, "Retry", MuiTheme.Palette.SKY_SOFT, MuiTheme.Palette.BLUE_DARK);
        connRetryBtn.setPadding(UIHelper.dp(this, 12), UIHelper.dp(this, 6), UIHelper.dp(this, 12), UIHelper.dp(this, 6));
        connRetryBtn.setVisibility(View.GONE);

        statusStrip.addView(statusDot);
        statusStrip.addView(connStatusTv);
        statusStrip.addView(connRetryBtn);
        layout.addView(statusStrip);

        frame.addView(scroll);
        setContentView(frame);

        final boolean[] isRegisterMode = {false};

        java.util.function.BiConsumer<String, Boolean> showBanner = (msg, isError) -> {
            if (msg == null || msg.trim().isEmpty()) {
                messageBanner.setVisibility(View.GONE);
                return;
            }
            messageBanner.setText(msg);
            messageBanner.setTextColor(isError ? MuiTheme.Palette.ERROR : MuiTheme.Palette.SUCCESS);
            messageBanner.setBackground(UIHelper.shapeDrawable(
                this,
                isError ? MuiTheme.Palette.ERROR_BG : MuiTheme.Palette.SUCCESS_BG,
                isError ? Color.parseColor("#FECDD3") : Color.parseColor("#BBF7D0"),
                MuiTheme.Shape.RADIUS_MD,
                1
            ));
            messageBanner.setVisibility(View.VISIBLE);
        };

        Runnable applyMode = () -> {
            boolean reg = isRegisterMode[0];
            tabSignIn.setBackground(UIHelper.shapeDrawable(this, !reg ? MuiTheme.Palette.BLUE_MAIN : Color.TRANSPARENT, 0, MuiTheme.Shape.RADIUS_PILL, 0));
            tabSignIn.setTextColor(!reg ? Color.WHITE : MuiTheme.Palette.BLUE_DARK);
            tabRegister.setBackground(UIHelper.shapeDrawable(this, reg ? MuiTheme.Palette.BLUE_MAIN : Color.TRANSPARENT, 0, MuiTheme.Shape.RADIUS_PILL, 0));
            tabRegister.setTextColor(reg ? Color.WHITE : MuiTheme.Palette.BLUE_DARK);

            registerFields.setVisibility(reg ? View.VISIBLE : View.GONE);
            confirmWrap.setVisibility(reg ? View.VISIBLE : View.GONE);
            forgotLink.setVisibility(reg ? View.GONE : View.VISIBLE);
            authTitle.setText(reg ? "Create Campus Account" : "Welcome Back");
            authSub.setText(reg ? "Register with your university email to get started" : "Sign in with your university email and password");
            submitBtn.setText(reg ? "Create Account" : "Sign In");
            showBanner.accept(null, true);
        };

        tabSignIn.setOnClickListener(v -> {
            isRegisterMode[0] = false;
            applyMode.run();
        });
        tabRegister.setOnClickListener(v -> {
            isRegisterMode[0] = true;
            applyMode.run();
        });
        applyMode.run();

        if (initialBannerError != null && !initialBannerError.isEmpty()) {
            showBanner.accept(initialBannerError, true);
        }

        Runnable refreshServiceStatus = () -> {
            statusDot.setBackground(UIHelper.shapeDrawable(this, Color.parseColor("#F59E0B"), 0, MuiTheme.Shape.RADIUS_PILL, 0));
            connStatusTv.setText("Connecting to Smart Campus 360...");
            connRetryBtn.setVisibility(View.GONE);
            api.connectAutomatically(new ApiClient.Callback() {
                @Override public void onSuccess(String response) {
                    statusDot.setBackground(UIHelper.shapeDrawable(MainActivity.this, Color.parseColor("#16A34A"), 0, MuiTheme.Shape.RADIUS_PILL, 0));
                    connStatusTv.setText("Connected to Smart Campus Cloud");
                    connRetryBtn.setVisibility(View.GONE);
                }
                @Override public void onError(String error) {
                    statusDot.setBackground(UIHelper.shapeDrawable(MainActivity.this, MuiTheme.Palette.ERROR, 0, MuiTheme.Shape.RADIUS_PILL, 0));
                    connStatusTv.setText(error);
                    connRetryBtn.setVisibility(View.VISIBLE);
                }
            });
        };

        if (initiallyConnected) {
            statusDot.setBackground(UIHelper.shapeDrawable(this, Color.parseColor("#16A34A"), 0, MuiTheme.Shape.RADIUS_PILL, 0));
            connStatusTv.setText("Connected to Smart Campus Cloud");
        } else if (initialBannerError != null) {
            statusDot.setBackground(UIHelper.shapeDrawable(this, MuiTheme.Palette.ERROR, 0, MuiTheme.Shape.RADIUS_PILL, 0));
            connStatusTv.setText(initialBannerError);
            connRetryBtn.setVisibility(View.VISIBLE);
        } else {
            refreshServiceStatus.run();
        }
        connRetryBtn.setOnClickListener(v -> refreshServiceStatus.run());

        forgotLink.setOnClickListener(v -> showForgotPasswordDialog(emailField.getText().toString().trim(), msg -> showBanner.accept(msg, false)));

        submitBtn.setOnClickListener(v -> {
            showBanner.accept(null, true);
            String email = emailField.getText().toString().trim();
            String password = passField.getText().toString();

            if (isRegisterMode[0]) {
                String fullName = fullNameField.getText().toString().trim();
                String confirm = confirmPassField.getText().toString();
                if (fullName.isEmpty()) {
                    showBanner.accept("Please enter your full name.", true);
                    return;
                }
                if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    showBanner.accept("Please enter a valid email address.", true);
                    return;
                }
                if (password.length() < 6) {
                    showBanner.accept("Password must be at least 6 characters long.", true);
                    return;
                }
                if (!password.equals(confirm)) {
                    showBanner.accept("Passwords do not match. Please re-enter them.", true);
                    return;
                }
                loadingText.setText("Creating your account...");
                loadingRow.setVisibility(View.VISIBLE);
                submitBtn.setEnabled(false);

                api.register(fullName, email, password, selectedRegisterRole[0], new ApiClient.Callback() {
                    @Override public void onSuccess(String response) {
                        loadingRow.setVisibility(View.GONE);
                        submitBtn.setEnabled(true);
                        studentName = api.getSavedName();
                        userRole = api.getSavedRole();
                        userUsername = api.getSavedUsername();
                        showAppShell();
                    }
                    @Override public void onError(String error) {
                        loadingRow.setVisibility(View.GONE);
                        submitBtn.setEnabled(true);
                        showBanner.accept(error, true);
                    }
                });
            } else {
                if (email.isEmpty()) {
                    showBanner.accept("Please enter your email address.", true);
                    return;
                }
                if (password.isEmpty()) {
                    showBanner.accept("Please enter your password.", true);
                    return;
                }
                loadingText.setText("Signing in securely...");
                loadingRow.setVisibility(View.VISIBLE);
                submitBtn.setEnabled(false);

                api.login(email, password, new ApiClient.Callback() {
                    @Override public void onSuccess(String response) {
                        loadingRow.setVisibility(View.GONE);
                        submitBtn.setEnabled(true);
                        studentName = api.getSavedName();
                        userRole = api.getSavedRole();
                        userUsername = api.getSavedUsername();
                        showAppShell();
                    }
                    @Override public void onError(String error) {
                        loadingRow.setVisibility(View.GONE);
                        submitBtn.setEnabled(true);
                        showBanner.accept(error, true);
                    }
                });
            }
        });
    }

    private void showForgotPasswordDialog(String prefillEmail, java.util.function.Consumer<String> onResetSuccess) {
        LinearLayout body = new LinearLayout(this);
        Dialog dialog = createMaterialDialog(body);

        body.addView(UIHelper.createTitle(this, "Reset Password", 19));
        TextView info = UIHelper.createSubtitle(this, "Enter your registered email address to receive password reset instructions.", 12);
        info.setPadding(0, UIHelper.dp(this, 4), 0, UIHelper.dp(this, 14));
        body.addView(info);

        EditText resetEmail = UIHelper.createInputField(this, "student@smartcampus.edu", false);
        resetEmail.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        if (prefillEmail != null && !prefillEmail.isEmpty()) {
            resetEmail.setText(prefillEmail);
        }
        UIHelper.addLabeledInput(this, body, "Email Address", resetEmail);

        TextView resetStatus = new TextView(this);
        resetStatus.setTextSize(12);
        resetStatus.setPadding(0, 0, 0, UIHelper.dp(this, 10));
        resetStatus.setVisibility(View.GONE);
        body.addView(resetStatus);

        Button sendBtn = UIHelper.createPrimaryButton(this, "Send Reset Link", MuiTheme.Palette.BLUE_MAIN);
        sendBtn.setOnClickListener(v -> {
            String email = resetEmail.getText().toString().trim();
            if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                resetStatus.setText("Please enter a valid email address.");
                resetStatus.setTextColor(MuiTheme.Palette.ERROR);
                resetStatus.setVisibility(View.VISIBLE);
                return;
            }
            sendBtn.setText("Sending...");
            sendBtn.setEnabled(false);
            resetStatus.setVisibility(View.GONE);

            api.forgotPassword(email, new ApiClient.Callback() {
                @Override public void onSuccess(String message) {
                    sendBtn.setText("Send Reset Link");
                    sendBtn.setEnabled(true);
                    dialog.dismiss();
                    if (onResetSuccess != null) {
                        onResetSuccess.accept(message);
                    }
                }
                @Override public void onError(String error) {
                    sendBtn.setText("Send Reset Link");
                    sendBtn.setEnabled(true);
                    resetStatus.setText(error);
                    resetStatus.setTextColor(MuiTheme.Palette.ERROR);
                    resetStatus.setVisibility(View.VISIBLE);
                }
            });
        });
        body.addView(sendBtn);

        Button cancelBtn = UIHelper.createTonalButton(this, "Cancel", MuiTheme.Palette.SKY_SOFT, MuiTheme.Palette.BLUE_DARK);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.setMargins(0, UIHelper.dp(this, 8), 0, 0);
        cancelBtn.setLayoutParams(clp);
        cancelBtn.setOnClickListener(v -> dialog.dismiss());
        body.addView(cancelBtn);

        dialog.show();
    }

    // ==========================================
    // APP SHELL (Atmospheric Campus Backdrop + Frosted Glass Pill Nav)
    // ==========================================
    private void showAppShell() {
        setTheme(R.style.AppTheme);
        setStatusBarColorSafe(MuiTheme.Palette.BLUE_DEEP, false);

        rootFrame = new FrameLayout(this);
        rootFrame.setBackground(new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{
                Color.parseColor("#DCE8FF"),
                Color.parseColor("#EEF4FF"),
                Color.parseColor("#E3EEFF")
            }
        ));

        // Subtle atmospheric campus photo behind frosted glass cards
        ImageView bgCampus = new ImageView(this);
        bgCampus.setImageResource(R.drawable.campus_amphitheatre);
        bgCampus.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bgCampus.setAlpha(0.16f);
        bgCampus.setLayoutParams(new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ));
        rootFrame.addView(bgCampus);

        mainScroll = new ScrollView(this);
        mainScroll.setFillViewport(true);
        mainScroll.setLayoutParams(new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ));

        mainContentArea = new LinearLayout(this);
        mainContentArea.setOrientation(LinearLayout.VERTICAL);
        mainContentArea.setPadding(0, 0, 0, UIHelper.dp(this, 96));
        mainScroll.addView(mainContentArea);
        rootFrame.addView(mainScroll);

        // Floating Sapphire Frosted Glass Pill Bottom Nav
        floatingNav = new LinearLayout(this);
        floatingNav.setOrientation(LinearLayout.HORIZONTAL);
        floatingNav.setGravity(Gravity.CENTER_VERTICAL);
        floatingNav.setBackground(UIHelper.shapeDrawable(
            this,
            Color.parseColor("#E60F2B6B"),
            MuiTheme.Palette.GLASS_BORDER_DARK,
            MuiTheme.Shape.RADIUS_PILL,
            1
        ));
        floatingNav.setElevation(UIHelper.dp(this, 12));
        floatingNav.setPadding(UIHelper.dp(this, 8), UIHelper.dp(this, 6), UIHelper.dp(this, 8), UIHelper.dp(this, 6));

        FrameLayout.LayoutParams navLp = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL
        );
        navLp.setMargins(UIHelper.dp(this, 24), 0, UIHelper.dp(this, 24), UIHelper.dp(this, 16));
        floatingNav.setLayoutParams(navLp);

        addFloatingTab("home", R.drawable.ic_nav_grid);
        addFloatingTab("fees", R.drawable.ic_nav_fees);
        addFloatingTab("academics", R.drawable.ic_nav_academics);
        addFloatingTab("connect", R.drawable.ic_nav_connect);

        rootFrame.addView(floatingNav);
        setContentView(rootFrame);

        checkServerStatus();
        switchTab("home");
    }

    private void addFloatingTab(String id, int iconRes) {
        LinearLayout slot = new LinearLayout(this);
        slot.setGravity(Gravity.CENTER);
        slot.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        slot.setTag("tab_" + id);

        LinearLayout pill = new LinearLayout(this);
        pill.setGravity(Gravity.CENTER);
        pill.setLayoutParams(new LinearLayout.LayoutParams(UIHelper.dp(this, 54), UIHelper.dp(this, 42)));
        pill.setTag("pill_" + id);

        ImageView iv = new ImageView(this);
        iv.setImageResource(iconRes);
        int iconPx = UIHelper.dp(this, 21);
        iv.setLayoutParams(new LinearLayout.LayoutParams(iconPx, iconPx));
        iv.setTag("icon_" + id);
        pill.addView(iv);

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

            if (pill != null) {
                pill.setBackground(active
                    ? UIHelper.shapeDrawable(this, Color.WHITE, 0, MuiTheme.Shape.RADIUS_PILL, 0)
                    : null);
            }
            if (iconIv != null) {
                iconIv.setColorFilter(active ? MuiTheme.Palette.BLUE_SAPPHIRE : Color.parseColor("#DBEAFE"), PorterDuff.Mode.SRC_IN);
            }
        }
        if (mainScroll != null) mainScroll.scrollTo(0, 0);
        refreshCurrentTab();
    }

    private void refreshCurrentTab() {
        mainContentArea.removeAllViews();
        if ("home".equals(currentTab)) {
            loadHomeTab();
        } else if ("fees".equals(currentTab)) {
            loadFeesTab();
        } else if ("academics".equals(currentTab)) {
            loadAcademicsTab();
        } else if ("connect".equals(currentTab)) {
            loadConnectTab();
        }
    }

    private void checkServerStatus() {
        api.testConnection(new ApiClient.Callback() {
            @Override public void onSuccess(String response) {
                if (networkStatusDot != null) {
                    networkStatusDot.setBackground(UIHelper.shapeDrawable(MainActivity.this, Color.parseColor("#4ADE80"), 0, MuiTheme.Shape.RADIUS_PILL, 0));
                }
            }
            @Override public void onError(String error) {
                if (networkStatusDot != null) {
                    networkStatusDot.setBackground(UIHelper.shapeDrawable(MainActivity.this, Color.parseColor("#FBBF24"), 0, MuiTheme.Shape.RADIUS_PILL, 0));
                }
            }
        });
    }

    private void logout() {
        api.logout(() -> showLoginView(null, true));
    }

    // ==========================================
    // TAB 1: HOME (College Photo Hero + Frosted Glass Cards)
    // ==========================================
    private void loadHomeTab() {
        setStatusBarColorSafe(MuiTheme.Palette.BLUE_DEEP, false);

        // Top College Photo Banner with Sapphire Glass Overlay
        FrameLayout heroFrame = new FrameLayout(this);
        heroFrame.setLayoutParams(new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ));

        ImageView heroPhoto = new ImageView(this);
        heroPhoto.setImageResource(R.drawable.campus_hero);
        heroPhoto.setScaleType(ImageView.ScaleType.CENTER_CROP);
        heroPhoto.setLayoutParams(new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            UIHelper.dp(this, 240)
        ));
        heroFrame.addView(heroPhoto);

        View heroOverlay = new View(this);
        heroOverlay.setBackground(new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{
                Color.parseColor("#CC0F2B6B"),
                Color.parseColor("#991E56C5"),
                Color.parseColor("#E60F2B6B")
            }
        ));
        heroOverlay.setLayoutParams(new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            UIHelper.dp(this, 240)
        ));
        heroFrame.addView(heroOverlay);

        LinearLayout heroContent = new LinearLayout(this);
        heroContent.setOrientation(LinearLayout.VERTICAL);
        heroContent.setPadding(UIHelper.dp(this, 18), UIHelper.dp(this, 16), UIHelper.dp(this, 18), UIHelper.dp(this, 22));

        // Top Bar inside Hero
        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        topRow.setPadding(0, 0, 0, UIHelper.dp(this, 18));

        LinearLayout titleWrap = new LinearLayout(this);
        titleWrap.setOrientation(LinearLayout.HORIZONTAL);
        titleWrap.setGravity(Gravity.CENTER_VERTICAL);
        titleWrap.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView headerTitle = UIHelper.createTitle(this, "Smart Campus", 20);
        headerTitle.setTextColor(Color.WHITE);
        titleWrap.addView(headerTitle);

        networkStatusDot = new View(this);
        int dotPx = UIHelper.dp(this, 8);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dotPx, dotPx);
        dotLp.setMargins(UIHelper.dp(this, 8), 0, 0, 0);
        networkStatusDot.setLayoutParams(dotLp);
        networkStatusDot.setBackground(UIHelper.shapeDrawable(this, Color.parseColor("#4ADE80"), 0, MuiTheme.Shape.RADIUS_PILL, 0));
        titleWrap.addView(networkStatusDot);
        topRow.addView(titleWrap);

        LinearLayout copilotBtn = UIHelper.createGlassCircleButton(this, R.drawable.ic_sparkles, MuiTheme.Palette.BLUE_SAPPHIRE, "Copilot", v -> showCopilotDialog());
        topRow.addView(copilotBtn);

        LinearLayout logoutBtn = UIHelper.createGlassCircleButton(this, R.drawable.ic_logout, MuiTheme.Palette.INK, "Logout", v -> logout());
        LinearLayout.LayoutParams lglp = (LinearLayout.LayoutParams) logoutBtn.getLayoutParams();
        lglp.setMargins(UIHelper.dp(this, 8), 0, 0, 0);
        logoutBtn.setLayoutParams(lglp);
        topRow.addView(logoutBtn);

        heroContent.addView(topRow);

        // Frosted Glass Student Identity Card over Hero
        LinearLayout idGlass = UIHelper.createGlassCard(
            this,
            Color.parseColor("#38FFFFFF"),
            Color.parseColor("#77FFFFFF"),
            MuiTheme.Shape.RADIUS_LG
        );
        idGlass.setElevation(0);

        LinearLayout profileRow = new LinearLayout(this);
        profileRow.setOrientation(LinearLayout.HORIZONTAL);
        profileRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView avatar = UIHelper.createAvatar(
            this,
            getInitials(studentName),
            MuiTheme.Palette.GLASS_LIGHT_STRONG,
            MuiTheme.Palette.BLUE_DARK,
            54,
            16
        );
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

        TextView subRole = UIHelper.createSubtitle(this, userRole + " · SC-" + Math.abs(studentName.hashCode() % 100000), 12);
        subRole.setTextColor(Color.parseColor("#DBEAFE"));
        subRole.setPadding(0, UIHelper.dp(this, 2), 0, 0);
        infoCol.addView(subRole);
        profileRow.addView(infoCol);

        idGlass.addView(profileRow);

        LinearLayout quickPills = new LinearLayout(this);
        quickPills.setOrientation(LinearLayout.HORIZONTAL);
        quickPills.setPadding(0, UIHelper.dp(this, 14), 0, 0);

        Button btnLeft = UIHelper.createTonalButton(this, "Fees & Pay", MuiTheme.Palette.GLASS_LIGHT_STRONG, MuiTheme.Palette.BLUE_DARK);
        btnLeft.setTextSize(12);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        blp.setMargins(0, 0, UIHelper.dp(this, 8), 0);
        btnLeft.setLayoutParams(blp);
        btnLeft.setOnClickListener(v -> switchTab("fees"));
        quickPills.addView(btnLeft);

        Button btnRight = UIHelper.createPrimaryButton(this, "Study Notes", MuiTheme.Palette.BLUE_MAIN);
        btnRight.setTextSize(12);
        btnRight.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        btnRight.setOnClickListener(v -> showNotesSection());
        quickPills.addView(btnRight);

        idGlass.addView(quickPills);
        heroContent.addView(idGlass);
        heroFrame.addView(heroContent);
        mainContentArea.addView(heroFrame);
        checkServerStatus();

        // Body Container
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int bp = UIHelper.dp(this, 16);
        body.setPadding(bp, UIHelper.dp(this, 16), bp, 0);

        // Two Frosted Glass KPI Cards
        LinearLayout kpiRow = new LinearLayout(this);
        kpiRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        klp.setMargins(0, 0, 0, UIHelper.dp(this, 10));
        kpiRow.setLayoutParams(klp);

        LinearLayout attCard = UIHelper.createGlassCard(this, MuiTheme.Palette.GLASS_SKY, MuiTheme.Palette.GLASS_BORDER_LIGHT, MuiTheme.Shape.RADIUS_LG);
        LinearLayout.LayoutParams aclp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1);
        aclp.setMargins(0, 0, UIHelper.dp(this, 6), 0);
        attCard.setLayoutParams(aclp);
        attCard.setOnClickListener(v -> showAttendanceSection());
        attCard.addView(UIHelper.createOverline(this, "ATTENDANCE", MuiTheme.Palette.BLUE_DARK));
        TextView attVal = UIHelper.createTitle(this, "86.5%", 22);
        attVal.setTextColor(MuiTheme.Palette.BLUE_SAPPHIRE);
        attVal.setPadding(0, UIHelper.dp(this, 6), 0, UIHelper.dp(this, 2));
        attCard.addView(attVal);
        attCard.addView(UIHelper.createGlassProgressBar(this, 87, MuiTheme.Palette.BLUE_MAIN));
        kpiRow.addView(attCard);

        LinearLayout feeCard = UIHelper.createCard(this);
        LinearLayout.LayoutParams fclp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1);
        fclp.setMargins(UIHelper.dp(this, 6), 0, 0, 0);
        feeCard.setLayoutParams(fclp);
        feeCard.setOnClickListener(v -> switchTab("fees"));
        boolean isFacultyRole = "FACULTY".equals(userRole);
        String homeFeeType = userRole.startsWith("HOSTEL_") ? "HOSTEL" : "COLLEGE";
        feeCard.addView(UIHelper.createOverline(this, isFacultyRole ? "COURSES" : ("HOSTEL".equals(homeFeeType) ? "HOSTEL FEES" : "FEES DUE"), MuiTheme.Palette.MUTED));
        TextView feeVal = UIHelper.createTitle(this, "—", 22);
        feeVal.setPadding(0, UIHelper.dp(this, 6), 0, UIHelper.dp(this, 6));
        feeCard.addView(feeVal);
        TextView feeBadge = UIHelper.createBadge(this, "Checking", UIHelper.BadgeTone.WARNING);
        feeBadge.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        feeCard.addView(feeBadge);
        kpiRow.addView(feeCard);

        body.addView(kpiRow);

        if (isFacultyRole) {
            api.get("/api/dashboard?role=FACULTY", new ApiClient.Callback() {
                @Override public void onSuccess(String res) {
                    try {
                        JSONObject j = new JSONObject(res);
                        feeVal.setText(j.optString("courses", "4"));
                        feeBadge.setText("Active");
                        feeBadge.setBackground(UIHelper.shapeDrawable(MainActivity.this, MuiTheme.Palette.SUCCESS_BG, 0, MuiTheme.Shape.RADIUS_PILL, 0));
                        feeBadge.setTextColor(MuiTheme.Palette.SUCCESS);
                    } catch (Exception ignored) {}
                }
                @Override public void onError(String err) {
                    feeVal.setText("—");
                    feeBadge.setText("Offline");
                }
            });
        } else {
            api.get("/api/fees/summary?type=" + homeFeeType, new ApiClient.Callback() {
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
                            feeBadge.setBackground(UIHelper.shapeDrawable(MainActivity.this, MuiTheme.Palette.WARNING_BG, 0, MuiTheme.Shape.RADIUS_PILL, 0));
                            feeBadge.setTextColor(MuiTheme.Palette.WARNING);
                        }
                    } catch (Exception ignored) {}
                }
                @Override public void onError(String err) {
                    feeVal.setText("Pending");
                    feeBadge.setText("Offline");
                }
            });
        }

        TextView secTitle = UIHelper.createTitle(this, "Campus Services", 18);
        secTitle.setPadding(UIHelper.dp(this, 2), UIHelper.dp(this, 6), 0, UIHelper.dp(this, 10));
        body.addView(secTitle);

        EditText[] searchHolder = new EditText[1];
        body.addView(UIHelper.createSearchBar(this, "Search campus services...", searchHolder));

        LinearLayout listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        body.addView(listContainer);

        List<HubModule> modules = buildHubModules();
        renderHubList(listContainer, modules, "");

        searchHolder[0].addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                renderHubList(listContainer, modules, s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        mainContentArea.addView(body);
    }

    private List<HubModule> buildHubModules() {
        int bBg = MuiTheme.Palette.SKY_SOFT, bFg = MuiTheme.Palette.BLUE_SAPPHIRE;
        int gBg = MuiTheme.Palette.GOLD_SOFT, gFg = MuiTheme.Palette.WARNING;
        int sBg = Color.parseColor("#DCFCE7"), sFg = MuiTheme.Palette.SUCCESS;

        return Arrays.asList(
            new HubModule(R.drawable.ic_sparkles, bBg, bFg, "Campus Copilot", "Ask anything about campus", v -> showCopilotDialog()),
            new HubModule(R.drawable.ic_calendar, sBg, sFg, "Bookings", "Reserve labs, halls & venues", v -> showBookingsSection()),
            new HubModule(R.drawable.ic_building, gBg, gFg, "Digital Twin", "Live room & lab occupancy", v -> showDigitalTwinSection()),
            new HubModule(R.drawable.ic_chart, bBg, bFg, "Campus Pulse", "Utilization & peak facilities", v -> showCampusPulseSection()),
            new HubModule(R.drawable.ic_wrench, gBg, gFg, "What-If Planner", "Simulate room conflicts", v -> showWhatIfDialog()),
            new HubModule(R.drawable.ic_bus, sBg, sFg, "Bus Routing", "Shuttles & city routes", v -> showTransportSection()),
            new HubModule(R.drawable.ic_book, bBg, bFg, "Library", "Search & reserve books", v -> showLibrarySection()),
            new HubModule(R.drawable.ic_trophy, gBg, gFg, "Sports", "Tournaments & campus teams", v -> showSportsSection()),
            new HubModule(R.drawable.ic_sparkles, bBg, bFg, "Technical Events", "Hackathons & seminars", v -> showTechnicalEventsSection()),
            new HubModule(R.drawable.ic_tag, sBg, sFg, "Lost & Found", "Report & claim missing items", v -> showLostFoundSection()),
            new HubModule(R.drawable.ic_wrench, gBg, gFg, "Maintenance", "Lab equipment health", v -> showMaintenanceSection()),
            new HubModule(R.drawable.ic_calendar, bBg, bFg, "Events & Fests", "Academic & cultural calendar", v -> showEventsSection()),
            new HubModule(R.drawable.ic_tag, sBg, sFg, "Skill Matching", "Elective recommendations", v -> showSkillMatchingSection()),
            new HubModule(R.drawable.ic_building, bBg, bFg, "Resources", "Labs & auditorium status", v -> showResourcesSection()),
            new HubModule(R.drawable.ic_book, gBg, gFg, "Study Notes", "Download unit PDFs", v -> showNotesSection()),
            new HubModule(R.drawable.ic_calendar, sBg, sFg, "Assignments", "Coursework & deadlines", v -> showAssignmentsSection()),
            new HubModule(R.drawable.ic_nav_academics, bBg, bFg, "My Courses", "Enrolled subjects & credits", v -> showCoursesSection()),
            new HubModule(R.drawable.ic_chart, sBg, sFg, "Attendance", "Subject-wise 75% tracker", v -> showAttendanceSection())
        );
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
            empty.addView(UIHelper.createSubtitle(this, "No services match \"" + query + "\".", 13));
            container.addView(empty);
        }
    }

    private void renderSectionHeader(String title, String subtitle) {
        setStatusBarColorSafe(MuiTheme.Palette.BG_DEFAULT, true);
        mainContentArea.removeAllViews();
        int p = UIHelper.dp(this, 16);
        mainContentArea.setPadding(p, UIHelper.dp(this, 16), p, UIHelper.dp(this, 96));

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        topRow.setPadding(0, 0, 0, UIHelper.dp(this, 12));

        LinearLayout backBtn = UIHelper.createGlassCircleButton(this, R.drawable.ic_back, MuiTheme.Palette.BLUE_DARK, "Back", v -> {
            mainContentArea.setPadding(0, 0, 0, UIHelper.dp(this, 96));
            loadHomeTab();
        });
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
        setStatusBarColorSafe(MuiTheme.Palette.BG_DEFAULT, true);
        int p = UIHelper.dp(this, 16);
        mainContentArea.setPadding(p, UIHelper.dp(this, 16), p, UIHelper.dp(this, 96));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(UIHelper.dp(this, 2), 0, UIHelper.dp(this, 2), UIHelper.dp(this, 14));

        TextView titleTv = UIHelper.createTitle(this, title, 23);
        titleTv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        header.addView(titleTv);

        LinearLayout copilotBtn = UIHelper.createGlassCircleButton(this, R.drawable.ic_sparkles, MuiTheme.Palette.BLUE_SAPPHIRE, "Copilot", v -> showCopilotDialog());
        header.addView(copilotBtn);
        return header;
    }

    private Dialog createMaterialDialog(LinearLayout outLayout) {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        int outerPad = UIHelper.dp(this, 16);
        wrapper.setPadding(outerPad, outerPad, outerPad, outerPad);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackground(UIHelper.shapeDrawable(
            this,
            MuiTheme.Palette.GLASS_LIGHT_STRONG,
            MuiTheme.Palette.GLASS_BORDER_LIGHT,
            MuiTheme.Shape.RADIUS_XL,
            1
        ));
        scroll.setElevation(UIHelper.dp(this, 10));

        outLayout.setOrientation(LinearLayout.VERTICAL);
        int p = UIHelper.dp(this, 22);
        outLayout.setPadding(p, p, p, p);
        scroll.addView(outLayout);
        wrapper.addView(scroll);

        dialog.setContentView(wrapper);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        return dialog;
    }

    // ==========================================
    // MODULE 1: CAMPUS COPILOT
    // ==========================================
    private void showCopilotDialog() {
        LinearLayout layout = new LinearLayout(this);
        Dialog dialog = createMaterialDialog(layout);

        layout.addView(UIHelper.createTitle(this, "Campus Copilot", 19));
        TextView sub = UIHelper.createSubtitle(this, "Ask about attendance, rooms, buses, or library", 12);
        sub.setPadding(0, UIHelper.dp(this, 2), 0, UIHelper.dp(this, 14));
        layout.addView(sub);

        EditText queryInput = UIHelper.createInputField(this, "Ask a question...", false);
        layout.addView(queryInput);

        LinearLayout ansBox = UIHelper.createGlassCard(this, MuiTheme.Palette.SKY_SOFT, MuiTheme.Palette.SKY_BORDER, MuiTheme.Shape.RADIUS_MD);
        TextView ansTv = UIHelper.createSubtitle(this, "Response will appear here.", 13);
        ansTv.setTextColor(MuiTheme.Palette.INK);
        ansBox.addView(ansTv);
        layout.addView(ansBox);

        Button askBtn = UIHelper.createPrimaryButton(this, "Ask Copilot", MuiTheme.Palette.BLUE_MAIN);
        askBtn.setOnClickListener(v -> {
            String q = queryInput.getText().toString().trim();
            if (q.isEmpty()) return;
            ansTv.setText("Thinking...");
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

        Button closeBtn = UIHelper.createTonalButton(this, "Close", MuiTheme.Palette.SKY_SOFT, MuiTheme.Palette.BLUE_DARK);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.setMargins(0, UIHelper.dp(this, 8), 0, 0);
        closeBtn.setLayoutParams(clp);
        closeBtn.setOnClickListener(v -> dialog.dismiss());
        layout.addView(closeBtn);

        dialog.show();
    }

    // ==========================================
    // MODULE 2: DIGITAL TWIN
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
                    list.removeAllViews();
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject item = arr.getJSONObject(i);
                        String status = item.optString("status", "AVAILABLE");
                        boolean avail = status.equals("AVAILABLE");

                        LinearLayout card = UIHelper.createCard(MainActivity.this);
                        LinearLayout top = new LinearLayout(MainActivity.this);
                        top.setOrientation(LinearLayout.HORIZONTAL);
                        top.setGravity(Gravity.CENTER_VERTICAL);

                        TextView name = UIHelper.createTitle(MainActivity.this, item.optString("name", "Facility"), 15);
                        name.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                        top.addView(name);
                        top.addView(UIHelper.createBadge(MainActivity.this, status, avail));
                        card.addView(top);

                        TextView meta = UIHelper.createSubtitle(MainActivity.this, item.optString("location", "") + " · Cap " + item.optString("capacity", "0"), 12);
                        meta.setPadding(0, UIHelper.dp(MainActivity.this, 6), 0, UIHelper.dp(MainActivity.this, 2));
                        card.addView(meta);
                        card.addView(UIHelper.createSubtitle(MainActivity.this, item.optString("equipment", "Standard") + " · Next: " + item.optString("next_booking", "Open"), 12));

                        list.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {
                list.addView(UIHelper.createSubtitle(MainActivity.this, "Failed to load: " + err, 13));
            }
        });
    }

    // ==========================================
    // MODULE 3: WHAT-IF SIMULATOR
    // ==========================================
    private void showWhatIfDialog() {
        LinearLayout layout = new LinearLayout(this);
        Dialog dialog = createMaterialDialog(layout);

        layout.addView(UIHelper.createTitle(this, "What-If Planner", 19));
        TextView sub = UIHelper.createSubtitle(this, "Simulate unavailability and find alternative rooms", 12);
        sub.setPadding(0, UIHelper.dp(this, 2), 0, UIHelper.dp(this, 14));
        layout.addView(sub);

        EditText resInput = UIHelper.createInputField(this, "Resource (e.g. Computer Lab 1)", false);
        resInput.setText("Computer Lab 1");
        UIHelper.addLabeledInput(this, layout, "Target Resource", resInput);

        EditText dateInput = UIHelper.createInputField(this, "Date (YYYY-MM-DD)", false);
        dateInput.setText("2026-10-01");
        UIHelper.addLabeledInput(this, layout, "Date", dateInput);

        LinearLayout resBox = UIHelper.createGlassCard(this, MuiTheme.Palette.SKY_SOFT, MuiTheme.Palette.SKY_BORDER, MuiTheme.Shape.RADIUS_MD);
        TextView resultTv = UIHelper.createSubtitle(this, "Tap Run Simulation to check alternatives.", 13);
        resultTv.setTextColor(MuiTheme.Palette.INK);
        resBox.addView(resultTv);
        layout.addView(resBox);

        Button simBtn = UIHelper.createPrimaryButton(this, "Run Simulation", MuiTheme.Palette.BLUE_MAIN);
        simBtn.setOnClickListener(v -> {
            resultTv.setText("Simulating...");
            try {
                String path = "/api/whatif?resource=" + URLEncoder.encode(resInput.getText().toString(), "UTF-8") +
                    "&date=" + URLEncoder.encode(dateInput.getText().toString(), "UTF-8");
                api.get(path, new ApiClient.Callback() {
                    @Override public void onSuccess(String res) {
                        try {
                            JSONObject j = new JSONObject(res);
                            String msg = j.optString("message", "");
                            JSONArray alts = j.optJSONArray("alternatives");
                            StringBuilder sb = new StringBuilder(msg).append("\n\nAlternatives:\n");
                            if (alts != null) {
                                for (int i = 0; i < alts.length(); i++) {
                                    JSONObject alt = alts.getJSONObject(i);
                                    sb.append("• ").append(alt.optString("resource", "")).append(" (Cap: ").append(alt.optString("capacity", "0")).append(")\n");
                                }
                            }
                            resultTv.setText(sb.toString());
                        } catch (Exception ex) { resultTv.setText(res); }
                    }
                    @Override public void onError(String err) { resultTv.setText("Error: " + err); }
                });
            } catch (Exception ignored) {}
        });
        layout.addView(simBtn);

        Button closeBtn = UIHelper.createTonalButton(this, "Close", MuiTheme.Palette.SKY_SOFT, MuiTheme.Palette.BLUE_DARK);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.setMargins(0, UIHelper.dp(this, 8), 0, 0);
        closeBtn.setLayoutParams(clp);
        closeBtn.setOnClickListener(v -> dialog.dismiss());
        layout.addView(closeBtn);

        dialog.show();
    }

    // ==========================================
    // MODULE 4: CAMPUS PULSE
    // ==========================================
    private void showCampusPulseSection() {
        renderSectionHeader("Campus Pulse", "Facility utilization and campus activity");
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        mainContentArea.addView(list);

        api.get("/api/pulse", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONObject j = new JSONObject(res);
                    list.removeAllViews();

                    int util = (int) Math.round(j.optDouble("utilization", 0));

                    LinearLayout heroCard = UIHelper.createCard(MainActivity.this);
                    heroCard.addView(UIHelper.createBadge(MainActivity.this, "Live Utilization", UIHelper.BadgeTone.BLUE));
                    TextView utilTv = UIHelper.createTitle(MainActivity.this, util + "%", 30);
                    utilTv.setTextColor(MuiTheme.Palette.BLUE_SAPPHIRE);
                    utilTv.setPadding(0, UIHelper.dp(MainActivity.this, 8), 0, 0);
                    heroCard.addView(utilTv);
                    heroCard.addView(UIHelper.createGlassProgressBar(MainActivity.this, util, MuiTheme.Palette.BLUE_MAIN));
                    heroCard.addView(UIHelper.createSubtitle(MainActivity.this, "Peak: " + j.optString("peak_resource", "None") + " (" + j.optString("peak_bookings", "0") + " bookings)", 12));
                    list.addView(heroCard);

                    LinearLayout card = UIHelper.createCard(MainActivity.this);
                    card.addView(createReceiptRow("Active Bookings", j.optString("total_bookings", "0")));
                    card.addView(createReceiptRow("Tracked Resources", j.optString("resources", "0")));
                    card.addView(createReceiptRow("Registered Students", j.optString("students", "0")));
                    list.addView(card);
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {
                list.addView(UIHelper.createSubtitle(MainActivity.this, "Pulse analytics: " + err, 13));
            }
        });
    }

    // ==========================================
    // MODULE 5: BOOKINGS
    // ==========================================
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
                    list.removeAllViews();
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject b = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(MainActivity.this);

                        LinearLayout top = new LinearLayout(MainActivity.this);
                        top.setOrientation(LinearLayout.HORIZONTAL);
                        top.setGravity(Gravity.CENTER_VERTICAL);

                        TextView title = UIHelper.createTitle(MainActivity.this, b.optString("resource", "Facility"), 15);
                        title.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                        top.addView(title);
                        top.addView(UIHelper.createBadge(MainActivity.this, "Confirmed", UIHelper.BadgeTone.SUCCESS));
                        card.addView(top);

                        TextView dt = UIHelper.createSubtitle(MainActivity.this, b.optString("date", "") + " · " + b.optString("start", "") + " – " + b.optString("end", ""), 12);
                        dt.setPadding(0, UIHelper.dp(MainActivity.this, 6), 0, UIHelper.dp(MainActivity.this, 2));
                        card.addView(dt);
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
        TextView sub = UIHelper.createSubtitle(this, "Conflicts are checked automatically", 12);
        sub.setPadding(0, UIHelper.dp(this, 2), 0, UIHelper.dp(this, 14));
        layout.addView(sub);

        EditText resInput = UIHelper.createInputField(this, "Facility (e.g. Computer Lab 1)", false);
        resInput.setText("Computer Lab 1");
        UIHelper.addLabeledInput(this, layout, "Facility", resInput);

        EditText dateInput = UIHelper.createInputField(this, "YYYY-MM-DD", false);
        dateInput.setText("2026-10-02");
        UIHelper.addLabeledInput(this, layout, "Date", dateInput);

        EditText startInput = UIHelper.createInputField(this, "HH:mm", false);
        startInput.setText("14:00");
        UIHelper.addLabeledInput(this, layout, "Start Time", startInput);

        EditText endInput = UIHelper.createInputField(this, "HH:mm", false);
        endInput.setText("16:00");
        UIHelper.addLabeledInput(this, layout, "End Time", endInput);

        EditText purpInput = UIHelper.createInputField(this, "Purpose", false);
        purpInput.setText("Machine Learning Study Group");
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
                    @Override public void onSuccess(String res) {
                        dialog.dismiss();
                        Toast.makeText(MainActivity.this, "Booking confirmed", Toast.LENGTH_SHORT).show();
                        showBookingsSection();
                    }
                    @Override public void onError(String err) {
                        Toast.makeText(MainActivity.this, "Booking conflict: " + err, Toast.LENGTH_LONG).show();
                    }
                });
            } catch (Exception ignored) {}
        });
        layout.addView(submitBtn);

        Button cancelBtn = UIHelper.createTonalButton(this, "Cancel", MuiTheme.Palette.SKY_SOFT, MuiTheme.Palette.BLUE_DARK);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.setMargins(0, UIHelper.dp(this, 8), 0, 0);
        cancelBtn.setLayoutParams(clp);
        cancelBtn.setOnClickListener(v -> dialog.dismiss());
        layout.addView(cancelBtn);

        dialog.show();
    }

    // ==========================================
    // MODULE 6: RESOURCES
    // ==========================================
    private void showResourcesSection() {
        renderSectionHeader("Resources", "Laboratories, auditoriums, and halls");
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        mainContentArea.addView(list);

        api.get("/api/data?table=resources", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    list.removeAllViews();
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject r = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(MainActivity.this);

                        LinearLayout top = new LinearLayout(MainActivity.this);
                        top.setOrientation(LinearLayout.HORIZONTAL);
                        top.setGravity(Gravity.CENTER_VERTICAL);

                        TextView name = UIHelper.createTitle(MainActivity.this, r.optString("name", "Resource"), 15);
                        name.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                        top.addView(name);

                        String st = r.optString("status", "AVAILABLE");
                        top.addView(UIHelper.createBadge(MainActivity.this, st, st.equals("AVAILABLE")));
                        card.addView(top);

                        TextView sub1 = UIHelper.createSubtitle(MainActivity.this, r.optString("type", "") + " · " + r.optString("location", "") + " · " + r.optString("capacity", "0") + " seats", 12);
                        sub1.setPadding(0, UIHelper.dp(MainActivity.this, 6), 0, UIHelper.dp(MainActivity.this, 2));
                        card.addView(sub1);
                        card.addView(UIHelper.createSubtitle(MainActivity.this, "Equipment: " + r.optString("equipment", "None"), 12));

                        list.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
    }

    // ==========================================
    // MODULE 7: SPORTS
    // ==========================================
    private void showSportsSection() {
        renderSectionHeader("Sports", "Tournaments, matches and venues");
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        mainContentArea.addView(list);

        api.get("/api/data?table=sports_events", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject se = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(MainActivity.this);

                        LinearLayout top = new LinearLayout(MainActivity.this);
                        top.setOrientation(LinearLayout.HORIZONTAL);
                        top.setGravity(Gravity.CENTER_VERTICAL);

                        TextView title = UIHelper.createTitle(MainActivity.this, se.optString("title", "Tournament"), 15);
                        title.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                        top.addView(title);
                        top.addView(UIHelper.createBadge(MainActivity.this, se.optString("sport", "Sport"), UIHelper.BadgeTone.BLUE));
                        card.addView(top);

                        TextView meta = UIHelper.createSubtitle(MainActivity.this, se.optString("date", "") + " · " + se.optString("location", ""), 12);
                        meta.setPadding(0, UIHelper.dp(MainActivity.this, 6), 0, UIHelper.dp(MainActivity.this, 2));
                        card.addView(meta);
                        card.addView(UIHelper.createSubtitle(MainActivity.this, "Coordinator: " + se.optString("student_coordinator", ""), 12));

                        Button regBtn = UIHelper.createPrimaryButton(MainActivity.this, "Register", MuiTheme.Palette.BLUE_MAIN);
                        regBtn.setTextSize(12);
                        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                        rlp.setMargins(0, UIHelper.dp(MainActivity.this, 10), 0, 0);
                        regBtn.setLayoutParams(rlp);
                        regBtn.setOnClickListener(v -> Toast.makeText(MainActivity.this, "Registered for " + se.optString("title", ""), Toast.LENGTH_SHORT).show());
                        card.addView(regBtn);

                        list.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });

        api.get("/api/data?table=sports", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    for (int i = 0; i < Math.min(6, arr.length()); i++) {
                        JSONObject s = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(MainActivity.this);
                        card.addView(UIHelper.createTitle(MainActivity.this, s.optString("name", "Sport"), 15));
                        TextView sub = UIHelper.createSubtitle(MainActivity.this, s.optString("venue", "") + " · " + s.optString("category", ""), 12);
                        sub.setPadding(0, UIHelper.dp(MainActivity.this, 4), 0, UIHelper.dp(MainActivity.this, 2));
                        card.addView(sub);
                        card.addView(UIHelper.createSubtitle(MainActivity.this, s.optString("description", ""), 12));
                        list.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
    }

    // ==========================================
    // MODULE 8: TECHNICAL EVENTS
    // ==========================================
    private void showTechnicalEventsSection() {
        renderSectionHeader("Technical Events", "Hackathons, seminars and challenges");
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        mainContentArea.addView(list);

        api.get("/api/technical-events", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    list.removeAllViews();
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject te = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(MainActivity.this);
                        card.addView(UIHelper.createBadge(MainActivity.this, te.optString("date", "Upcoming"), UIHelper.BadgeTone.BLUE));
                        TextView title = UIHelper.createTitle(MainActivity.this, te.optString("title", "Event"), 15);
                        title.setPadding(0, UIHelper.dp(MainActivity.this, 8), 0, UIHelper.dp(MainActivity.this, 2));
                        card.addView(title);

                        card.addView(UIHelper.createSubtitle(MainActivity.this, te.optString("location", "") + " · " + te.optString("description", ""), 12));
                        card.addView(UIHelper.createSubtitle(MainActivity.this, "Coordinators: " + te.optString("faculty_coordinator", "") + ", " + te.optString("student_coordinator", ""), 12));

                        Button regBtn = UIHelper.createPrimaryButton(MainActivity.this, "Participate", MuiTheme.Palette.BLUE_MAIN);
                        regBtn.setTextSize(12);
                        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                        rlp.setMargins(0, UIHelper.dp(MainActivity.this, 10), 0, 0);
                        regBtn.setLayoutParams(rlp);
                        regBtn.setOnClickListener(v -> Toast.makeText(MainActivity.this, "Registered for " + te.optString("title", ""), Toast.LENGTH_SHORT).show());
                        card.addView(regBtn);

                        list.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
    }

    // ==========================================
    // MODULE 9: TRANSPORT
    // ==========================================
    private void showTransportSection() {
        renderSectionHeader("Bus Routing", "Campus shuttles and city bus routes");
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        mainContentArea.addView(list);

        api.get("/api/transport", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    list.removeAllViews();
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject b = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(MainActivity.this);

                        LinearLayout top = new LinearLayout(MainActivity.this);
                        top.setOrientation(LinearLayout.HORIZONTAL);
                        top.setGravity(Gravity.CENTER_VERTICAL);

                        TextView bName = UIHelper.createTitle(MainActivity.this, b.optString("bus", "Shuttle"), 15);
                        bName.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                        top.addView(bName);

                        String st = b.optString("status", "ON TIME");
                        top.addView(UIHelper.createBadge(MainActivity.this, st, st.equals("ON TIME")));
                        card.addView(top);

                        TextView routeTv = UIHelper.createSubtitle(MainActivity.this, "Route: " + b.optString("route", ""), 13);
                        routeTv.setPadding(0, UIHelper.dp(MainActivity.this, 6), 0, UIHelper.dp(MainActivity.this, 2));
                        card.addView(routeTv);
                        card.addView(UIHelper.createSubtitle(MainActivity.this, "ETA: " + b.optString("eta", "5 min"), 12));

                        list.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
    }

    // ==========================================
    // MODULE 10: LIBRARY
    // ==========================================
    private void showLibrarySection() {
        renderSectionHeader("Library", "Search book catalogue and reserve");

        EditText[] searchHolder = new EditText[1];
        mainContentArea.addView(UIHelper.createSearchBar(this, "Search title, author, category or shelf...", searchHolder));

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        mainContentArea.addView(list);

        searchHolder[0].addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                renderLibraryBooks(list, s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        api.get("/api/data?table=books", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    libraryBooksCache.clear();
                    for (int i = 0; i < arr.length(); i++) {
                        libraryBooksCache.add(arr.getJSONObject(i));
                    }
                    renderLibraryBooks(list, searchHolder[0].getText().toString());
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
    }

    private void renderLibraryBooks(LinearLayout list, String query) {
        list.removeAllViews();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.US);
        int shown = 0;
        for (JSONObject book : libraryBooksCache) {
            String title = book.optString("title", "Book");
            String author = book.optString("author", "");
            String shelf = book.optString("shelf", "General");
            String category = book.optString("category", "");
            String isbn = book.optString("isbn", "");

            if (!q.isEmpty()) {
                String hay = (title + " " + author + " " + shelf + " " + category + " " + isbn).toLowerCase(Locale.US);
                if (!hay.contains(q)) continue;
            }
            shown++;

            LinearLayout card = UIHelper.createCard(this);
            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            TextView bTitle = UIHelper.createTitle(this, title, 15);
            bTitle.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            top.addView(bTitle);

            int avail = book.optInt("available", 1);
            top.addView(UIHelper.createBadge(this, avail > 0 ? "Available (" + avail + ")" : "Issued", avail > 0));
            card.addView(top);

            TextView meta = UIHelper.createSubtitle(this, author + " · Shelf " + shelf, 12);
            meta.setPadding(0, UIHelper.dp(this, 6), 0, UIHelper.dp(this, 2));
            card.addView(meta);
            card.addView(UIHelper.createSubtitle(this, category + " · ISBN " + isbn, 12));

            Button borrowBtn = UIHelper.createTonalButton(this, "Reserve Book", MuiTheme.Palette.SKY_SOFT, MuiTheme.Palette.BLUE_DARK);
            borrowBtn.setTextSize(12);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            blp.setMargins(0, UIHelper.dp(this, 10), 0, 0);
            borrowBtn.setLayoutParams(blp);
            borrowBtn.setOnClickListener(v -> Toast.makeText(this, "Reserved. Collect from Shelf " + shelf, Toast.LENGTH_LONG).show());
            card.addView(borrowBtn);

            list.addView(card);
        }
        if (shown == 0 && !libraryBooksCache.isEmpty()) {
            LinearLayout empty = UIHelper.createCard(this);
            empty.addView(UIHelper.createSubtitle(this, "No books match \"" + query + "\".", 13));
            list.addView(empty);
        }
    }

    // ==========================================
    // MODULE 11: LOST & FOUND
    // ==========================================
    private void showLostFoundSection() {
        renderSectionHeader("Lost & Found", "Reported items and claim desk");

        Button repBtn = UIHelper.createPrimaryButton(this, "Report Item", MuiTheme.Palette.BLUE_MAIN);
        repBtn.setOnClickListener(v -> showReportLostFoundDialog());
        mainContentArea.addView(repBtn);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, UIHelper.dp(this, 12), 0, 0);
        mainContentArea.addView(list);

        api.get("/api/data?table=lostfound", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    list.removeAllViews();
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject lf = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(MainActivity.this);

                        LinearLayout top = new LinearLayout(MainActivity.this);
                        top.setOrientation(LinearLayout.HORIZONTAL);
                        top.setGravity(Gravity.CENTER_VERTICAL);

                        TextView t = UIHelper.createTitle(MainActivity.this, lf.optString("item", "Item"), 15);
                        t.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                        top.addView(t);

                        String type = lf.optString("type", "LOST");
                        top.addView(UIHelper.createBadge(MainActivity.this, type, type.equals("FOUND") ? UIHelper.BadgeTone.SUCCESS : UIHelper.BadgeTone.WARNING));
                        card.addView(top);

                        TextView loc = UIHelper.createSubtitle(MainActivity.this, lf.optString("location", "") + " · " + lf.optString("date", ""), 12);
                        loc.setPadding(0, UIHelper.dp(MainActivity.this, 6), 0, UIHelper.dp(MainActivity.this, 2));
                        card.addView(loc);
                        card.addView(UIHelper.createSubtitle(MainActivity.this, lf.optString("description", "") + " (" + lf.optString("reported_by", "") + ")", 12));

                        list.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
    }

    private void showReportLostFoundDialog() {
        LinearLayout layout = new LinearLayout(this);
        Dialog dialog = createMaterialDialog(layout);

        layout.addView(UIHelper.createTitle(this, "Report Lost or Found", 19));
        TextView sub = UIHelper.createSubtitle(this, "Post an item to the campus claim desk", 12);
        sub.setPadding(0, UIHelper.dp(this, 2), 0, UIHelper.dp(this, 14));
        layout.addView(sub);

        EditText itemInput = UIHelper.createInputField(this, "Item Name", false);
        UIHelper.addLabeledInput(this, layout, "Item", itemInput);

        RadioGroup typeGroup = new RadioGroup(this);
        typeGroup.setOrientation(LinearLayout.HORIZONTAL);
        typeGroup.setPadding(0, 0, 0, UIHelper.dp(this, 12));
        RadioButton rbLost = new RadioButton(this);
        rbLost.setText("Lost");
        rbLost.setChecked(true);
        typeGroup.addView(rbLost);
        RadioButton rbFound = new RadioButton(this);
        rbFound.setText("Found");
        typeGroup.addView(rbFound);
        layout.addView(typeGroup);

        EditText locInput = UIHelper.createInputField(this, "Location", false);
        UIHelper.addLabeledInput(this, layout, "Location", locInput);

        EditText descInput = UIHelper.createInputField(this, "Description", false);
        UIHelper.addLabeledInput(this, layout, "Description", descInput);

        Button submit = UIHelper.createPrimaryButton(this, "Submit Report", MuiTheme.Palette.BLUE_MAIN);
        submit.setOnClickListener(v -> {
            try {
                JSONObject r = new JSONObject();
                r.put("item", itemInput.getText().toString());
                r.put("type", rbLost.isChecked() ? "LOST" : "FOUND");
                r.put("location", locInput.getText().toString());
                r.put("description", descInput.getText().toString());
                r.put("reported_by", studentName);
                r.put("date", "2026-10-01");

                api.post("/api/lostfound", r.toString(), new ApiClient.Callback() {
                    @Override public void onSuccess(String res) {
                        dialog.dismiss();
                        Toast.makeText(MainActivity.this, "Report submitted", Toast.LENGTH_SHORT).show();
                        showLostFoundSection();
                    }
                    @Override public void onError(String err) {
                        Toast.makeText(MainActivity.this, "Report failed: " + err, Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception ignored) {}
        });
        layout.addView(submit);

        Button cancel = UIHelper.createTonalButton(this, "Cancel", MuiTheme.Palette.SKY_SOFT, MuiTheme.Palette.BLUE_DARK);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.setMargins(0, UIHelper.dp(this, 8), 0, 0);
        cancel.setLayoutParams(clp);
        cancel.setOnClickListener(v -> dialog.dismiss());
        layout.addView(cancel);

        dialog.show();
    }

    // ==========================================
    // MODULE 12: MAINTENANCE
    // ==========================================
    private void showMaintenanceSection() {
        renderSectionHeader("Maintenance", "Lab equipment health and service logs");
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        mainContentArea.addView(list);

        api.get("/api/data?table=maintenance", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    list.removeAllViews();
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject m = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(MainActivity.this);

                        LinearLayout top = new LinearLayout(MainActivity.this);
                        top.setOrientation(LinearLayout.HORIZONTAL);
                        top.setGravity(Gravity.CENTER_VERTICAL);

                        TextView eq = UIHelper.createTitle(MainActivity.this, m.optString("equipment", "Apparatus"), 15);
                        eq.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                        top.addView(eq);

                        String st = m.optString("status", "HEALTHY");
                        boolean healthy = st.equals("HEALTHY");
                        top.addView(UIHelper.createBadge(MainActivity.this, st, healthy));
                        card.addView(top);

                        int usage = m.optInt("usage_hours", 0);
                        int threshold = Math.max(1, m.optInt("threshold_hours", 100));
                        int pct = Math.min(100, (usage * 100) / threshold);

                        TextView meta = UIHelper.createSubtitle(MainActivity.this, m.optString("resource", "") + " · " + usage + "/" + threshold + " hrs", 12);
                        meta.setPadding(0, UIHelper.dp(MainActivity.this, 6), 0, 0);
                        card.addView(meta);
                        card.addView(UIHelper.createGlassProgressBar(MainActivity.this, pct, healthy ? MuiTheme.Palette.BLUE_MAIN : MuiTheme.Palette.WARNING));
                        card.addView(UIHelper.createSubtitle(MainActivity.this, "Last inspected: " + m.optString("last_maintenance", "Recently"), 12));

                        list.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
    }

    // ==========================================
    // MODULE 13: EVENTS & FESTS
    // ==========================================
    private void showEventsSection() {
        renderSectionHeader("Events & Fests", "Academic and cultural calendar");
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        mainContentArea.addView(list);

        api.get("/api/data?table=events", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    list.removeAllViews();
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject ev = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(MainActivity.this);
                        card.addView(UIHelper.createBadge(MainActivity.this, ev.optString("date", "Event"), UIHelper.BadgeTone.BLUE));
                        TextView title = UIHelper.createTitle(MainActivity.this, ev.optString("title", "Event"), 15);
                        title.setPadding(0, UIHelper.dp(MainActivity.this, 8), 0, UIHelper.dp(MainActivity.this, 2));
                        card.addView(title);
                        card.addView(UIHelper.createSubtitle(MainActivity.this, ev.optString("location", "") + " · " + ev.optString("description", ""), 12));
                        list.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
    }

    // ==========================================
    // MODULE 14: SKILL MATCHING
    // ==========================================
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
                        list.removeAllViews();
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject sk = arr.getJSONObject(i);
                            LinearLayout card = UIHelper.createCard(MainActivity.this);

                            LinearLayout top = new LinearLayout(MainActivity.this);
                            top.setOrientation(LinearLayout.HORIZONTAL);
                            top.setGravity(Gravity.CENTER_VERTICAL);

                            TextView cName = UIHelper.createTitle(MainActivity.this, sk.optString("code", "") + " · " + sk.optString("course", ""), 15);
                            cName.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                            top.addView(cName);

                            int match = sk.optInt("match", 50);
                            top.addView(UIHelper.createBadge(MainActivity.this, match + "% Match", UIHelper.BadgeTone.BLUE));
                            card.addView(top);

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

    // ==========================================
    // MODULE 15: STUDY NOTES
    // ==========================================
    private void showNotesSection() {
        renderSectionHeader("Study Notes", "Class modules and downloadable PDFs");
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        mainContentArea.addView(list);

        api.get("/api/data?table=notes", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    list.removeAllViews();
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject n = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(MainActivity.this);
                        card.addView(UIHelper.createBadge(MainActivity.this, n.optString("course", "Notes"), UIHelper.BadgeTone.BLUE));
                        TextView title = UIHelper.createTitle(MainActivity.this, n.optString("title", "Notes"), 15);
                        title.setPadding(0, UIHelper.dp(MainActivity.this, 8), 0, UIHelper.dp(MainActivity.this, 2));
                        card.addView(title);
                        card.addView(UIHelper.createSubtitle(MainActivity.this, n.optString("faculty", "") + " · " + n.optString("file", "Document.pdf") + " (" + n.optString("date", "") + ")", 12));

                        Button dlBtn = UIHelper.createTonalButton(MainActivity.this, "Download PDF", MuiTheme.Palette.SKY_SOFT, MuiTheme.Palette.BLUE_DARK);
                        dlBtn.setTextSize(12);
                        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                        dlp.setMargins(0, UIHelper.dp(MainActivity.this, 10), 0, 0);
                        dlBtn.setLayoutParams(dlp);
                        dlBtn.setOnClickListener(v -> Toast.makeText(MainActivity.this, "Downloading " + n.optString("file", ""), Toast.LENGTH_SHORT).show());
                        card.addView(dlBtn);

                        list.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
    }

    // ==========================================
    // MODULE 16: ASSIGNMENTS
    // ==========================================
    private void showAssignmentsSection() {
        renderSectionHeader("Assignments", "Coursework and submission deadlines");
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        mainContentArea.addView(list);

        api.get("/api/data?table=assignments", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    list.removeAllViews();
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject a = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(MainActivity.this);

                        String st = a.optString("status", "To do");
                        boolean done = st.equalsIgnoreCase("Submitted");
                        card.addView(UIHelper.createBadge(MainActivity.this, st, done ? UIHelper.BadgeTone.SUCCESS : UIHelper.BadgeTone.WARNING));

                        TextView title = UIHelper.createTitle(MainActivity.this, a.optString("title", "Assignment"), 15);
                        title.setPadding(0, UIHelper.dp(MainActivity.this, 8), 0, UIHelper.dp(MainActivity.this, 2));
                        card.addView(title);

                        TextView sub = UIHelper.createSubtitle(MainActivity.this, a.optString("course", "") + " · Due " + a.optString("due", ""), 12);
                        sub.setPadding(0, 0, 0, UIHelper.dp(MainActivity.this, 10));
                        card.addView(sub);

                        Button subBtn = UIHelper.createPrimaryButton(MainActivity.this, "Submit Work", MuiTheme.Palette.BLUE_MAIN);
                        subBtn.setTextSize(12);
                        subBtn.setOnClickListener(v -> Toast.makeText(MainActivity.this, "Assignment submitted", Toast.LENGTH_SHORT).show());
                        card.addView(subBtn);

                        list.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
    }

    // ==========================================
    // MODULE 17: MY COURSES
    // ==========================================
    private void showCoursesSection() {
        renderSectionHeader("My Courses", "Enrolled subjects and credits");
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        mainContentArea.addView(list);

        api.get("/api/data?table=courses", new ApiClient.Callback() {
            @Override public void onSuccess(String res) {
                try {
                    JSONArray arr = new JSONArray(res);
                    list.removeAllViews();
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject c = arr.getJSONObject(i);
                        LinearLayout card = UIHelper.createCard(MainActivity.this);

                        LinearLayout top = new LinearLayout(MainActivity.this);
                        top.setOrientation(LinearLayout.HORIZONTAL);
                        top.setGravity(Gravity.CENTER_VERTICAL);

                        TextView title = UIHelper.createTitle(MainActivity.this, c.optString("code", "") + " · " + c.optString("name", "Course"), 15);
                        title.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                        top.addView(title);
                        top.addView(UIHelper.createBadge(MainActivity.this, c.optString("credits", "4") + " Cr", UIHelper.BadgeTone.NEUTRAL));
                        card.addView(top);

                        TextView sub = UIHelper.createSubtitle(MainActivity.this, "Faculty: " + c.optString("faculty", ""), 12);
                        sub.setPadding(0, UIHelper.dp(MainActivity.this, 6), 0, 0);
                        card.addView(sub);

                        list.addView(card);
                    }
                } catch (Exception ignored) {}
            }
            @Override public void onError(String err) {}
        });
    }

    // ==========================================
    // MODULE 18: ATTENDANCE
    // ==========================================
    private void showAttendanceSection() {
        renderSectionHeader("Attendance", "Subject-wise attendance and 75% threshold");

        String[][] subs = {
            {"CS301 Object-Oriented Programming", "88", "28/32 classes", "Eligible"},
            {"CS302 Operating Systems", "82", "24/29 classes", "Eligible"},
            {"DS303 Data Structures", "76", "22/29 classes", "Borderline"},
            {"DS401 Applied Data Science", "91", "30/33 classes", "Eligible"}
        };

        for (String[] s : subs) {
            LinearLayout card = UIHelper.createCard(this);
            int pctVal = Integer.parseInt(s[1]);
            boolean ok = !"Borderline".equals(s[3]);

            card.addView(UIHelper.createBadge(this, s[1] + "% · " + s[3], ok));

            TextView title = UIHelper.createTitle(this, s[0], 15);
            title.setPadding(0, UIHelper.dp(this, 8), 0, UIHelper.dp(this, 2));
            card.addView(title);

            card.addView(UIHelper.createSubtitle(this, s[2], 12));
            card.addView(UIHelper.createGlassProgressBar(this, pctVal, ok ? MuiTheme.Palette.BLUE_MAIN : MuiTheme.Palette.WARNING));
            mainContentArea.addView(card);
        }
    }

    // ==========================================
    // TAB 2: FEES (Frosted Glass Sapphire Cards)
    // ==========================================
    private void loadFeesTab() {
        mainContentArea.addView(createPageHeader("Fees & Payments"));

        if ("FACULTY".equals(userRole)) {
            LinearLayout infoCard = UIHelper.createCard(this);
            infoCard.addView(UIHelper.createTitle(this, "Faculty Account", 16));
            infoCard.addView(UIHelper.createSubtitle(this, "Fee payments and student ledgers apply to Student, Hostel Student, and Administrator accounts.", 13));
            mainContentArea.addView(infoCard);
            return;
        }

        final String feeType = userRole.startsWith("HOSTEL_") ? "HOSTEL" : "COLLEGE";

        LinearLayout summaryCard = UIHelper.createGlassCard(
            this,
            MuiTheme.Palette.GLASS_DARK,
            MuiTheme.Palette.GLASS_BORDER_DARK,
            MuiTheme.Shape.RADIUS_XL
        );
        summaryCard.addView(UIHelper.createBadge(this, "HOSTEL".equals(feeType) ? "Hostel Fees 2026" : "Term Fees 2026", UIHelper.BadgeTone.BLUE));

        TextView amountTitle = UIHelper.createTitle(this, "Loading...", 28);
        amountTitle.setTextColor(Color.WHITE);
        amountTitle.setPadding(0, UIHelper.dp(this, 10), 0, UIHelper.dp(this, 14));
        summaryCard.addView(amountTitle);

        LinearLayout statsRow1 = new LinearLayout(this);
        statsRow1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout statsRow2 = new LinearLayout(this);
        statsRow2.setOrientation(LinearLayout.HORIZONTAL);
        statsRow2.setPadding(0, UIHelper.dp(this, 8), 0, UIHelper.dp(this, 14));
        summaryCard.addView(statsRow1);
        summaryCard.addView(statsRow2);

        Button payButton = UIHelper.createTonalButton(this, "Pay Fees Online", Color.WHITE, MuiTheme.Palette.BLUE_DARK);
        payButton.setVisibility(View.GONE);
        summaryCard.addView(payButton);
        mainContentArea.addView(summaryCard);

        LinearLayout breakdownCard = UIHelper.createCard(this);
        breakdownCard.addView(UIHelper.createTitle(this, "Fee Breakdown", 16));
        LinearLayout itemsList = new LinearLayout(this);
        itemsList.setOrientation(LinearLayout.VERTICAL);
        itemsList.setPadding(0, UIHelper.dp(this, 8), 0, 0);
        breakdownCard.addView(itemsList);
        mainContentArea.addView(breakdownCard);

        LinearLayout historyCard = UIHelper.createCard(this);
        historyCard.addView(UIHelper.createTitle(this, "Payment Receipts", 16));
        LinearLayout historyList = new LinearLayout(this);
        historyList.setOrientation(LinearLayout.VERTICAL);
        historyList.setPadding(0, UIHelper.dp(this, 8), 0, 0);
        historyCard.addView(historyList);
        mainContentArea.addView(historyCard);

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
                        payButton.setOnClickListener(v -> showPaymentGatewayDialog(pending, feeType, "HOSTEL".equals(feeType) ? "Hostel Fee" : "Academic Term Fee"));
                    }

                    statsRow1.removeAllViews();
                    statsRow2.removeAllViews();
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
                            row.setGravity(Gravity.CENTER_VERTICAL);
                            row.setPadding(0, UIHelper.dp(MainActivity.this, 5), 0, UIHelper.dp(MainActivity.this, 5));

                            TextView nameTv = UIHelper.createSubtitle(MainActivity.this, item.getString("name"), 13);
                            nameTv.setTextColor(MuiTheme.Palette.INK);
                            nameTv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                            row.addView(nameTv);

                            row.addView(UIHelper.createTitle(MainActivity.this, "₹" + String.format(Locale.US, "%,.0f", item.getDouble("amount")), 13));
                            itemsList.addView(row);
                            if (i < items.length() - 1) itemsList.addView(UIHelper.createDivider(MainActivity.this));
                        }
                    }
                } catch (Exception e) { amountTitle.setText("Error loading fees"); }
            }
            @Override public void onError(String error) { amountTitle.setText("Failed: " + error); }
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
                        String txnId = txn.optString("id", "TXN");
                        String amt = txn.optString("amount_rupees", "0");
                        String date = txn.optString("created_at", "");
                        String method = txn.optString("payment_method", "UPI");
                        String receiptId = txn.optString("receipt_id", txnId);

                        LinearLayout item = new LinearLayout(MainActivity.this);
                        item.setOrientation(LinearLayout.HORIZONTAL);
                        item.setGravity(Gravity.CENTER_VERTICAL);
                        item.setPadding(0, UIHelper.dp(MainActivity.this, 6), 0, UIHelper.dp(MainActivity.this, 6));

                        LinearLayout left = new LinearLayout(MainActivity.this);
                        left.setOrientation(LinearLayout.VERTICAL);
                        left.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                        left.addView(UIHelper.createTitle(MainActivity.this, receiptId, 13));
                        left.addView(UIHelper.createSubtitle(MainActivity.this, method + " · " + (date.length() > 10 ? date.substring(0, 10) : date), 12));
                        item.addView(left);

                        TextView amtTv = UIHelper.createTitle(MainActivity.this, "₹" + amt, 14);
                        amtTv.setTextColor(MuiTheme.Palette.SUCCESS);
                        item.addView(amtTv);

                        Button viewBtn = UIHelper.createTonalButton(MainActivity.this, "View", MuiTheme.Palette.SKY_SOFT, MuiTheme.Palette.BLUE_DARK);
                        viewBtn.setTextSize(12);
                        viewBtn.setPadding(UIHelper.dp(MainActivity.this, 12), UIHelper.dp(MainActivity.this, 6), UIHelper.dp(MainActivity.this, 12), UIHelper.dp(MainActivity.this, 6));
                        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                        vlp.setMargins(UIHelper.dp(MainActivity.this, 8), 0, 0, 0);
                        viewBtn.setLayoutParams(vlp);
                        viewBtn.setOnClickListener(v -> showPaymentSuccessReceipt(receiptId, txnId, amt, method, date));
                        item.addView(viewBtn);

                        historyList.addView(item);
                        if (i < arr.length() - 1) historyList.addView(UIHelper.createDivider(MainActivity.this));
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
        val.setPadding(0, UIHelper.dp(this, 3), 0, 0);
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

        LinearLayout summaryBox = UIHelper.createGlassCard(this, MuiTheme.Palette.SKY_SOFT, MuiTheme.Palette.SKY_BORDER, MuiTheme.Shape.RADIUS_MD);
        summaryBox.addView(UIHelper.createOverline(this, "AMOUNT PAYABLE", MuiTheme.Palette.BLUE_DARK));
        TextView payableTv = UIHelper.createTitle(this, "₹" + String.format(Locale.US, "%,.2f", pendingAmount), 22);
        payableTv.setTextColor(MuiTheme.Palette.BLUE_SAPPHIRE);
        payableTv.setPadding(0, UIHelper.dp(this, 4), 0, 0);
        summaryBox.addView(payableTv);
        layout.addView(summaryBox);

        RadioGroup methodGroup = new RadioGroup(this);
        methodGroup.setOrientation(LinearLayout.VERTICAL);
        RadioButton rbUpi = new RadioButton(this);
        rbUpi.setText("UPI (GPay, PhonePe, Paytm)");
        rbUpi.setChecked(true);
        methodGroup.addView(rbUpi);

        RadioButton rbCard = new RadioButton(this);
        rbCard.setText("Credit / Debit Card");
        methodGroup.addView(rbCard);

        RadioButton rbNet = new RadioButton(this);
        rbNet.setText("Net Banking");
        methodGroup.addView(rbNet);
        layout.addView(methodGroup);

        LinearLayout detailContainer = new LinearLayout(this);
        detailContainer.setOrientation(LinearLayout.VERTICAL);
        detailContainer.setPadding(0, UIHelper.dp(this, 10), 0, UIHelper.dp(this, 6));

        EditText upiInput = UIHelper.createInputField(this, "UPI ID (e.g. student@upi)", false);
        upiInput.setText("student@upi");
        detailContainer.addView(upiInput);

        EditText cardNumInput = UIHelper.createInputField(this, "Card Number", false);
        cardNumInput.setVisibility(View.GONE);
        detailContainer.addView(cardNumInput);

        EditText cardExpInput = UIHelper.createInputField(this, "MM/YY & CVV", false);
        cardExpInput.setVisibility(View.GONE);
        detailContainer.addView(cardExpInput);
        layout.addView(detailContainer);

        methodGroup.setOnCheckedChangeListener((g, checkedId) -> {
            upiInput.setVisibility(checkedId == rbUpi.getId() ? View.VISIBLE : View.GONE);
            int cardVis = checkedId == rbCard.getId() ? View.VISIBLE : View.GONE;
            cardNumInput.setVisibility(cardVis);
            cardExpInput.setVisibility(cardVis);
        });

        Button proceedBtn = UIHelper.createPrimaryButton(this, "Pay ₹" + String.format(Locale.US, "%,.2f", pendingAmount), MuiTheme.Palette.BLUE_MAIN);
        layout.addView(proceedBtn);

        Button cancelBtn = UIHelper.createTonalButton(this, "Cancel", MuiTheme.Palette.SKY_SOFT, MuiTheme.Palette.BLUE_DARK);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.setMargins(0, UIHelper.dp(this, 8), 0, 0);
        cancelBtn.setLayoutParams(clp);
        cancelBtn.setOnClickListener(v -> dialog.dismiss());
        layout.addView(cancelBtn);

        dialog.show();

        proceedBtn.setOnClickListener(v -> {
            proceedBtn.setEnabled(false);
            proceedBtn.setText("Processing...");
            String selectedMethod = rbCard.isChecked() ? "Credit/Debit Card" : (rbNet.isChecked() ? "Net Banking" : "UPI");

            try {
                JSONObject req = new JSONObject();
                req.put("type", feeType);
                req.put("amount", String.format(Locale.US, "%.2f", pendingAmount));
                req.put("method", selectedMethod);
                req.put("category", feeCategory);

                api.post("/api/fees/pay", req.toString(), new ApiClient.Callback() {
                    @Override public void onSuccess(String response) {
                        dialog.dismiss();
                        try {
                            JSONObject res = new JSONObject(response);
                            showPaymentSuccessReceipt(
                                res.optString("receipt_id", "REC-" + (10000 + (int)(Math.random() * 89999))),
                                res.optString("transaction_id", "TXN" + System.currentTimeMillis()),
                                res.optString("amount", String.valueOf(pendingAmount)),
                                selectedMethod,
                                res.optString("created_at", "Just now")
                            );
                            loadFeesTab();
                        } catch (Exception e) {
                            Toast.makeText(MainActivity.this, "Payment recorded", Toast.LENGTH_SHORT).show();
                            loadFeesTab();
                        }
                    }
                    @Override public void onError(String error) {
                        proceedBtn.setEnabled(true);
                        proceedBtn.setText("Pay Now");
                        Toast.makeText(MainActivity.this, "Payment failed: " + error, Toast.LENGTH_LONG).show();
                    }
                });
            } catch (Exception e) { proceedBtn.setEnabled(true); }
        });
    }

    private void showPaymentSuccessReceipt(String receiptId, String txnId, String amount, String method, String date) {
        LinearLayout layout = new LinearLayout(this);
        Dialog dialog = createMaterialDialog(layout);
        layout.setGravity(Gravity.CENTER_HORIZONTAL);

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_check_circle);
        icon.setColorFilter(MuiTheme.Palette.SUCCESS, PorterDuff.Mode.SRC_IN);
        int sz = UIHelper.dp(this, 42);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(sz, sz);
        ilp.setMargins(0, 0, 0, UIHelper.dp(this, 10));
        icon.setLayoutParams(ilp);
        layout.addView(icon);

        TextView title = UIHelper.createTitle(this, "Payment Receipt", 19);
        title.setGravity(Gravity.CENTER);
        layout.addView(title);

        TextView sub = UIHelper.createSubtitle(this, "Recorded in campus database", 12);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, UIHelper.dp(this, 2), 0, UIHelper.dp(this, 14));
        layout.addView(sub);

        LinearLayout detailsBox = UIHelper.createGlassCard(this, MuiTheme.Palette.SKY_SOFT, MuiTheme.Palette.SKY_BORDER, MuiTheme.Shape.RADIUS_MD);
        detailsBox.addView(createReceiptRow("Receipt", receiptId));
        detailsBox.addView(createReceiptRow("Transaction", txnId));
        detailsBox.addView(createReceiptRow("Student", studentName));
        detailsBox.addView(createReceiptRow("Amount", "₹" + amount));
        detailsBox.addView(createReceiptRow("Method", method));
        detailsBox.addView(createReceiptRow("Date", date.length() > 19 ? date.substring(0, 19).replace("T", " ") : date));
        layout.addView(detailsBox);

        Button doneBtn = UIHelper.createPrimaryButton(this, "Done", MuiTheme.Palette.BLUE_MAIN);
        doneBtn.setOnClickListener(v -> {
            dialog.dismiss();
            loadFeesTab();
        });
        layout.addView(doneBtn);

        dialog.show();
    }

    private LinearLayout createReceiptRow(String label, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, UIHelper.dp(this, 5), 0, UIHelper.dp(this, 5));

        TextView lbl = UIHelper.createSubtitle(this, label, 13);
        lbl.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        row.addView(lbl);

        TextView val = UIHelper.createTitle(this, value, 13);
        row.addView(val);
        return row;
    }

    // ==========================================
    // TAB 3: ACADEMICS
    // ==========================================
    private void loadAcademicsTab() {
        mainContentArea.addView(createPageHeader("My Academics"));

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

        Button ntsBtn = UIHelper.createChipButton(this, "Notes", false);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        nlp.setMargins(UIHelper.dp(this, 8), 0, 0, 0);
        ntsBtn.setLayoutParams(nlp);
        ntsBtn.setOnClickListener(v -> showNotesSection());
        filterRow.addView(ntsBtn);

        mainContentArea.addView(filterRow);

        if ("ALL".equals(academicsFilter) || "ATT".equals(academicsFilter)) {
            String[][] subjects = {
                {"CS301 Object-Oriented Programming", "88", "28/32 classes", "Eligible"},
                {"CS302 Operating Systems", "82", "24/29 classes", "Eligible"},
                {"DS303 Data Structures", "76", "22/29 classes", "Borderline"},
                {"DS401 Applied Data Science", "91", "30/33 classes", "Eligible"}
            };

            for (String[] sub : subjects) {
                LinearLayout card = UIHelper.createCard(this);
                int pctVal = Integer.parseInt(sub[1]);
                boolean ok = !"Borderline".equals(sub[3]);

                card.addView(UIHelper.createBadge(this, sub[3], ok));

                TextView title = UIHelper.createTitle(this, sub[0], 15);
                title.setPadding(0, UIHelper.dp(this, 8), 0, UIHelper.dp(this, 2));
                card.addView(title);

                card.addView(UIHelper.createSubtitle(this, sub[2] + " · " + sub[1] + "% attendance", 12));
                card.addView(UIHelper.createGlassProgressBar(this, pctVal, ok ? MuiTheme.Palette.BLUE_MAIN : MuiTheme.Palette.WARNING));
                mainContentArea.addView(card);
            }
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
                            title.setPadding(0, UIHelper.dp(MainActivity.this, 8), 0, UIHelper.dp(MainActivity.this, 2));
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
    // TAB 4: PEOPLE & LINKEDIN
    // ==========================================
    private void loadConnectTab() {
        mainContentArea.addView(createPageHeader("People"));

        LinearLayout myProfileCard = UIHelper.createGlassCard(
            this,
            MuiTheme.Palette.GLASS_SKY,
            MuiTheme.Palette.GLASS_BORDER_LIGHT,
            MuiTheme.Shape.RADIUS_LG
        );
        myProfileCard.addView(UIHelper.createBadge(this, userRole, UIHelper.BadgeTone.BLUE));
        TextView myName = UIHelper.createTitle(this, studentName, 17);
        myName.setPadding(0, UIHelper.dp(this, 8), 0, UIHelper.dp(this, 2));
        myProfileCard.addView(myName);

        TextView myRole = UIHelper.createSubtitle(this, "Campus Directory & LinkedIn", 12);
        myRole.setPadding(0, 0, 0, UIHelper.dp(this, 12));
        myProfileCard.addView(myRole);

        LinearLayout myActions = new LinearLayout(this);
        myActions.setOrientation(LinearLayout.HORIZONTAL);

        Button myLinkedInBtn = UIHelper.createPrimaryButton(this, "Open LinkedIn", MuiTheme.Palette.LINKEDIN);
        myLinkedInBtn.setTextSize(12);
        myLinkedInBtn.setOnClickListener(v -> openLinkedInProfile("https://www.linkedin.com/in/" + studentName.toLowerCase(Locale.US).replaceAll("[^a-z0-9]", "-")));
        myActions.addView(myLinkedInBtn);

        Button editProfileBtn = UIHelper.createOutlinedButton(this, "Edit Profile", MuiTheme.Palette.BLUE_DARK);
        editProfileBtn.setTextSize(12);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        elp.setMargins(UIHelper.dp(this, 8), 0, 0, 0);
        editProfileBtn.setLayoutParams(elp);
        editProfileBtn.setOnClickListener(v -> showEditProfileDialog());
        myActions.addView(editProfileBtn);

        myProfileCard.addView(myActions);
        mainContentArea.addView(myProfileCard);

        EditText[] searchHolder = new EditText[1];
        mainContentArea.addView(UIHelper.createSearchBar(this, "Search name, skills or department...", searchHolder));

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
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                renderDirectoryItems(directoryContainerRef, currentDirectoryFilter, s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        api.get("/api/directory", new ApiClient.Callback() {
            @Override public void onSuccess(String response) {
                try {
                    JSONArray arr = new JSONArray(response);
                    directoryList.clear();
                    for (int i = 0; i < arr.length(); i++) {
                        directoryList.add(arr.getJSONObject(i));
                    }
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
        int bg = active ? MuiTheme.Palette.BLUE_MAIN : MuiTheme.Palette.GLASS_LIGHT;
        int fg = active ? Color.WHITE : MuiTheme.Palette.INK;
        int border = active ? MuiTheme.Palette.BLUE_MAIN : MuiTheme.Palette.GLASS_BORDER_LIGHT;
        btn.setTextColor(fg);
        btn.setBackground(UIHelper.rippleWrapper(
            UIHelper.shapeDrawable(this, bg, border, MuiTheme.Shape.RADIUS_PILL, 1),
            Color.parseColor("#222563EB")
        ));
    }

    private void filterDirectory(String filter, String query) {
        currentDirectoryFilter = filter;
        updateChipStyle(chipAllBtn, "ALL".equals(filter));
        updateChipStyle(chipStudentBtn, "Student".equals(filter));
        updateChipStyle(chipFacultyBtn, "Faculty".equals(filter));
        if (directoryContainerRef != null) {
            renderDirectoryItems(directoryContainerRef, filter, query);
        }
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

            if (!filter.equals("ALL") && !role.equalsIgnoreCase(filter)) continue;
            if (!q.isEmpty()) {
                String searchHaystack = (name + " " + dept + " " + skills + " " + email).toLowerCase(Locale.US);
                if (!searchHaystack.contains(q)) continue;
            }

            matches++;
            LinearLayout card = UIHelper.createCard(this);

            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            boolean isFaculty = role.equalsIgnoreCase("Faculty");
            TextView avatar = UIHelper.createAvatar(
                this,
                getInitials(name),
                isFaculty ? MuiTheme.Palette.GOLD_SOFT : MuiTheme.Palette.SKY_SOFT,
                isFaculty ? MuiTheme.Palette.WARNING : MuiTheme.Palette.BLUE_DARK,
                44,
                14
            );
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

            if (!skills.isEmpty()) {
                TextView skView = UIHelper.createSubtitle(this, skills, 12);
                skView.setPadding(0, UIHelper.dp(this, 8), 0, UIHelper.dp(this, 2));
                card.addView(skView);
            }

            LinearLayout btnRow = new LinearLayout(this);
            btnRow.setOrientation(LinearLayout.HORIZONTAL);
            btnRow.setPadding(0, UIHelper.dp(this, 10), 0, 0);

            Button lnBtn = UIHelper.createTonalButton(this, "LinkedIn", MuiTheme.Palette.LINKEDIN_BG, MuiTheme.Palette.LINKEDIN);
            lnBtn.setTextSize(12);
            final String targetUrl = !linkedin.isEmpty()
                ? linkedin
                : "https://www.linkedin.com/in/" + name.toLowerCase(Locale.US).replaceAll("[^a-z0-9]", "-");
            lnBtn.setOnClickListener(v -> openLinkedInProfile(targetUrl));
            btnRow.addView(lnBtn);

            if (!email.isEmpty()) {
                Button mailBtn = UIHelper.createOutlinedButton(this, "Email", MuiTheme.Palette.BLUE_DARK);
                mailBtn.setTextSize(12);
                LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                mlp.setMargins(UIHelper.dp(this, 8), 0, 0, 0);
                mailBtn.setLayoutParams(mlp);
                mailBtn.setOnClickListener(v -> {
                    Intent intent = new Intent(Intent.ACTION_SENDTO);
                    intent.setData(Uri.parse("mailto:" + email));
                    intent.putExtra(Intent.EXTRA_SUBJECT, "Connect via Smart Campus 360");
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
        if (parts.length >= 2) {
            return (parts[0].substring(0, 1) + parts[1].substring(0, 1)).toUpperCase(Locale.US);
        } else if (parts.length == 1 && !parts[0].isEmpty()) {
            return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase(Locale.US);
        }
        return "SC";
    }

    private void openLinkedInProfile(String url) {
        try {
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                url = "https://" + url;
            }
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Toast.makeText(this, "Unable to open link", Toast.LENGTH_SHORT).show();
        }
    }

    private void showEditProfileDialog() {
        LinearLayout layout = new LinearLayout(this);
        Dialog dialog = createMaterialDialog(layout);

        layout.addView(UIHelper.createTitle(this, "Edit Profile", 19));
        TextView sub = UIHelper.createSubtitle(this, "Update your directory details", 12);
        sub.setPadding(0, UIHelper.dp(this, 2), 0, UIHelper.dp(this, 14));
        layout.addView(sub);

        EditText lnInput = UIHelper.createInputField(this, "https://www.linkedin.com/in/yourname", false);
        lnInput.setText("https://www.linkedin.com/in/" + studentName.toLowerCase(Locale.US).replaceAll("[^a-z0-9]", "-"));
        UIHelper.addLabeledInput(this, layout, "LinkedIn URL", lnInput);

        EditText ghInput = UIHelper.createInputField(this, "https://github.com/yourusername", false);
        ghInput.setText("https://github.com/" + userUsername);
        UIHelper.addLabeledInput(this, layout, "GitHub URL", ghInput);

        EditText skInput = UIHelper.createInputField(this, "Java, Python, Android...", false);
        skInput.setText("Java, Python, Android, SQL, Machine Learning");
        UIHelper.addLabeledInput(this, layout, "Skills", skInput);

        Button saveBtn = UIHelper.createPrimaryButton(this, "Save Changes", MuiTheme.Palette.BLUE_MAIN);
        saveBtn.setOnClickListener(v -> {
            try {
                JSONObject updateReq = new JSONObject();
                updateReq.put("linkedin", lnInput.getText().toString().trim());
                updateReq.put("github", ghInput.getText().toString().trim());
                updateReq.put("skills", skInput.getText().toString().trim());

                api.post("/api/profile/update", updateReq.toString(), new ApiClient.Callback() {
                    @Override public void onSuccess(String response) {
                        dialog.dismiss();
                        Toast.makeText(MainActivity.this, "Profile saved", Toast.LENGTH_SHORT).show();
                        loadConnectTab();
                    }
                    @Override public void onError(String error) {
                        Toast.makeText(MainActivity.this, "Save failed: " + error, Toast.LENGTH_LONG).show();
                    }
                });
            } catch (Exception ignored) {}
        });
        layout.addView(saveBtn);

        Button cancelBtn = UIHelper.createTonalButton(this, "Cancel", MuiTheme.Palette.SKY_SOFT, MuiTheme.Palette.BLUE_DARK);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.setMargins(0, UIHelper.dp(this, 8), 0, 0);
        cancelBtn.setLayoutParams(clp);
        cancelBtn.setOnClickListener(v -> dialog.dismiss());
        layout.addView(cancelBtn);

        dialog.show();
    }
}
