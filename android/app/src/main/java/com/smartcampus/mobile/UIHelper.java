package com.smartcampus.mobile;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Frosted Glass & Sapphire Blue UI component builders.
 */
public class UIHelper {
    public enum BadgeTone {
        BLUE, SUCCESS, WARNING, ERROR, NEUTRAL
    }

    public static int dp(Context ctx, int dp) {
        return MuiTheme.dp(ctx, dp);
    }

    public static GradientDrawable shapeDrawable(Context ctx, int bgColor, int borderColor, int radiusDp, int strokeDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(bgColor);
        gd.setCornerRadius(dp(ctx, radiusDp));
        if (borderColor != 0 && strokeDp > 0) {
            gd.setStroke(dp(ctx, strokeDp), borderColor);
        }
        return gd;
    }

    public static GradientDrawable gradientDrawable(Context ctx, int startColor, int endColor, int borderColor, int radiusDp) {
        GradientDrawable gd = new GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            new int[]{startColor, endColor}
        );
        gd.setCornerRadius(dp(ctx, radiusDp));
        if (borderColor != 0) {
            gd.setStroke(dp(ctx, 1), borderColor);
        }
        return gd;
    }

    public static RippleDrawable rippleWrapper(GradientDrawable base, int rippleColor) {
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), base, null);
    }

    /** Primary Frosted Glass Card */
    public static LinearLayout createCard(Context ctx) {
        return createGlassCard(ctx, MuiTheme.Palette.GLASS_LIGHT, MuiTheme.Palette.GLASS_BORDER_LIGHT, MuiTheme.Shape.RADIUS_LG);
    }

    public static LinearLayout createGlassCard(Context ctx, int bgColor, int borderColor, int radiusDp) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        int p = dp(ctx, 16);
        card.setPadding(p, p, p, p);
        card.setBackground(shapeDrawable(ctx, bgColor, borderColor, radiusDp, borderColor != 0 ? 1 : 0));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.setMargins(0, 0, 0, dp(ctx, 12));
        card.setLayoutParams(lp);
        card.setElevation(dp(ctx, 3));
        return card;
    }

    public static TextView createTitle(Context ctx, String text, int sizeSp) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(sizeSp);
        tv.setTextColor(MuiTheme.Palette.INK);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        return tv;
    }

    public static TextView createSubtitle(Context ctx, String text, int sizeSp) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(sizeSp);
        tv.setTextColor(MuiTheme.Palette.MUTED);
        tv.setLineSpacing(dp(ctx, 2), 1.05f);
        tv.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        return tv;
    }

    public static TextView createOverline(Context ctx, String text, int color) {
        TextView tv = new TextView(ctx);
        tv.setText(text.toUpperCase());
        tv.setTextSize(10);
        tv.setTextColor(color);
        tv.setLetterSpacing(0.09f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        return tv;
    }

    private static Button buildPillButton(Context ctx, String text, int bgColor, int textColor, int borderColor, int padHdp, int padVdp, int textSizeSp) {
        Button btn = new Button(ctx);
        btn.setText(text);
        btn.setTextColor(textColor);
        btn.setTextSize(textSizeSp);
        btn.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btn.setAllCaps(false);
        btn.setMinHeight(0);
        btn.setMinimumHeight(0);
        btn.setMinWidth(0);
        btn.setMinimumWidth(0);
        btn.setPadding(dp(ctx, padHdp), dp(ctx, padVdp), dp(ctx, padHdp), dp(ctx, padVdp));

        GradientDrawable shape = shapeDrawable(ctx, bgColor, borderColor, MuiTheme.Shape.RADIUS_PILL, borderColor != 0 ? 1 : 0);
        int rippleColor = Color.parseColor("#26FFFFFF");
        btn.setBackground(rippleWrapper(shape, rippleColor));
        btn.setStateListAnimator(null);
        return btn;
    }

    public static Button createPrimaryButton(Context ctx, String text, int bgColor) {
        return buildPillButton(ctx, text, bgColor, Color.WHITE, 0, 18, 12, 14);
    }

    public static Button createTonalButton(Context ctx, String text, int bgColor, int textColor) {
        return buildPillButton(ctx, text, bgColor, textColor, MuiTheme.Palette.GLASS_BORDER_LIGHT, 14, 10, 13);
    }

    public static Button createOutlinedButton(Context ctx, String text, int textColor) {
        return buildPillButton(ctx, text, MuiTheme.Palette.GLASS_LIGHT_STRONG, textColor, MuiTheme.Palette.SKY_BORDER, 14, 10, 13);
    }

    public static Button createChipButton(Context ctx, String text, boolean active) {
        int bg = active ? MuiTheme.Palette.BLUE_MAIN : MuiTheme.Palette.GLASS_LIGHT;
        int fg = active ? Color.WHITE : MuiTheme.Palette.INK;
        int border = active ? MuiTheme.Palette.BLUE_MAIN : MuiTheme.Palette.GLASS_BORDER_LIGHT;
        return buildPillButton(ctx, text, bg, fg, border, 16, 8, 12);
    }

    public static LinearLayout createGlassCircleButton(Context ctx, int iconRes, int tintColor, String desc, View.OnClickListener onClick) {
        LinearLayout btn = new LinearLayout(ctx);
        btn.setGravity(Gravity.CENTER);
        btn.setContentDescription(desc);
        int size = dp(ctx, 40);
        btn.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        btn.setBackground(rippleWrapper(
            shapeDrawable(ctx, MuiTheme.Palette.GLASS_LIGHT_STRONG, MuiTheme.Palette.GLASS_BORDER_LIGHT, MuiTheme.Shape.RADIUS_PILL, 1),
            Color.parseColor("#222563EB")
        ));
        btn.setClickable(true);
        btn.setFocusable(true);
        btn.setOnClickListener(onClick);

        ImageView iv = new ImageView(ctx);
        iv.setImageResource(iconRes);
        iv.setColorFilter(tintColor, PorterDuff.Mode.SRC_IN);
        int iconPx = dp(ctx, 19);
        iv.setLayoutParams(new LinearLayout.LayoutParams(iconPx, iconPx));
        btn.addView(iv);
        return btn;
    }

    public static TextView createBadge(Context ctx, String text, boolean isSuccess) {
        return createBadge(ctx, text, isSuccess ? BadgeTone.SUCCESS : BadgeTone.WARNING);
    }

    public static TextView createBadge(Context ctx, String text, BadgeTone tone) {
        int fg;
        int bg;
        switch (tone) {
            case BLUE:
                fg = Color.WHITE;
                bg = MuiTheme.Palette.BLUE_MAIN;
                break;
            case SUCCESS:
                fg = MuiTheme.Palette.SUCCESS;
                bg = MuiTheme.Palette.SUCCESS_BG;
                break;
            case ERROR:
                fg = MuiTheme.Palette.ERROR;
                bg = MuiTheme.Palette.ERROR_BG;
                break;
            case NEUTRAL:
                fg = MuiTheme.Palette.BLUE_DARK;
                bg = MuiTheme.Palette.SKY_SOFT;
                break;
            case WARNING:
            default:
                fg = MuiTheme.Palette.WARNING;
                bg = MuiTheme.Palette.WARNING_BG;
                break;
        }
        TextView badge = new TextView(ctx);
        badge.setText(text);
        badge.setTextSize(11);
        badge.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        badge.setTextColor(fg);
        badge.setBackground(shapeDrawable(ctx, bg, 0, MuiTheme.Shape.RADIUS_PILL, 0));
        badge.setPadding(dp(ctx, 10), dp(ctx, 4), dp(ctx, 10), dp(ctx, 4));
        badge.setGravity(Gravity.CENTER);
        return badge;
    }

    public static EditText createInputField(Context ctx, String hint, boolean isPassword) {
        EditText et = new EditText(ctx);
        et.setHint(hint);
        et.setHintTextColor(MuiTheme.Palette.DISABLED);
        et.setTextColor(MuiTheme.Palette.INK);
        et.setTextSize(14);
        int padH = dp(ctx, 16);
        int padV = dp(ctx, 13);
        et.setPadding(padH, padV, padH, padV);
        et.setBackground(shapeDrawable(ctx, MuiTheme.Palette.GLASS_INPUT, MuiTheme.Palette.SKY_BORDER, MuiTheme.Shape.RADIUS_MD, 1));
        if (isPassword) {
            et.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        } else {
            et.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.setMargins(0, 0, 0, dp(ctx, 12));
        et.setLayoutParams(lp);
        return et;
    }

    public static LinearLayout createSearchBar(Context ctx, String hint, EditText[] outField) {
        LinearLayout bar = new LinearLayout(ctx);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(shapeDrawable(ctx, MuiTheme.Palette.GLASS_LIGHT_STRONG, MuiTheme.Palette.GLASS_BORDER_LIGHT, MuiTheme.Shape.RADIUS_PILL, 1));
        bar.setPadding(dp(ctx, 14), dp(ctx, 4), dp(ctx, 14), dp(ctx, 4));
        bar.setElevation(dp(ctx, 2));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        blp.setMargins(0, 0, 0, dp(ctx, 12));
        bar.setLayoutParams(blp);

        ImageView icon = new ImageView(ctx);
        icon.setImageResource(R.drawable.ic_search);
        icon.setColorFilter(MuiTheme.Palette.BLUE_SAPPHIRE, PorterDuff.Mode.SRC_IN);
        int sz = dp(ctx, 18);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(sz, sz);
        ilp.setMargins(0, 0, dp(ctx, 8), 0);
        icon.setLayoutParams(ilp);
        bar.addView(icon);

        EditText et = new EditText(ctx);
        et.setHint(hint);
        et.setHintTextColor(MuiTheme.Palette.DISABLED);
        et.setTextColor(MuiTheme.Palette.INK);
        et.setTextSize(14);
        et.setBackground(null);
        et.setPadding(0, dp(ctx, 9), 0, dp(ctx, 9));
        et.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        bar.addView(et);

        if (outField != null && outField.length > 0) {
            outField[0] = et;
        }
        return bar;
    }

    public static void addLabeledInput(Context ctx, LinearLayout parent, String label, EditText field) {
        TextView lbl = createTitle(ctx, label, 12);
        lbl.setTextColor(MuiTheme.Palette.MUTED);
        lbl.setPadding(dp(ctx, 4), 0, 0, dp(ctx, 5));
        parent.addView(lbl);
        parent.addView(field);
    }

    public static View createDivider(Context ctx) {
        View line = new View(ctx);
        line.setBackgroundColor(MuiTheme.Palette.SKY_BORDER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(ctx, 1)
        );
        lp.setMargins(0, dp(ctx, 10), 0, dp(ctx, 10));
        line.setLayoutParams(lp);
        return line;
    }

    public static TextView createAvatar(Context ctx, String initials, int bgColor, int fgColor, int sizeDp, int radiusDp) {
        TextView avatar = new TextView(ctx);
        avatar.setText(initials);
        avatar.setTextColor(fgColor);
        avatar.setTextSize(sizeDp >= 60 ? 20 : 13);
        avatar.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        avatar.setGravity(Gravity.CENTER);
        avatar.setBackground(shapeDrawable(ctx, bgColor, MuiTheme.Palette.GLASS_BORDER_LIGHT, radiusDp, 1));
        int px = dp(ctx, sizeDp);
        avatar.setLayoutParams(new LinearLayout.LayoutParams(px, px));
        return avatar;
    }

    public static LinearLayout createGlassProgressBar(Context ctx, int percent, int fillColor) {
        int clamped = Math.max(0, Math.min(100, percent));
        LinearLayout track = new LinearLayout(ctx);
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setBackground(shapeDrawable(ctx, MuiTheme.Palette.SKY_SOFT, MuiTheme.Palette.SKY_BORDER, MuiTheme.Shape.RADIUS_PILL, 1));
        LinearLayout.LayoutParams trackLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(ctx, 10)
        );
        trackLp.setMargins(0, dp(ctx, 8), 0, dp(ctx, 6));
        track.setLayoutParams(trackLp);
        track.setPadding(dp(ctx, 1), dp(ctx, 1), dp(ctx, 1), dp(ctx, 1));

        if (clamped > 0) {
            View fill = new View(ctx);
            fill.setBackground(shapeDrawable(ctx, fillColor, 0, MuiTheme.Shape.RADIUS_PILL, 0));
            fill.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, clamped));
            track.addView(fill);
        }

        if (clamped < 100) {
            View rest = new View(ctx);
            rest.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 100 - clamped));
            track.addView(rest);
        }
        return track;
    }

    public static LinearLayout createGlassServiceRow(Context ctx, int iconRes, int circleBg, int iconTint, String title, String subtitle, View.OnClickListener onClick) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        int p = dp(ctx, 14);
        card.setPadding(p, p, p, p);

        GradientDrawable base = shapeDrawable(ctx, MuiTheme.Palette.GLASS_LIGHT, MuiTheme.Palette.GLASS_BORDER_LIGHT, MuiTheme.Shape.RADIUS_LG, 1);
        card.setBackground(rippleWrapper(base, Color.parseColor("#182563EB")));
        card.setElevation(dp(ctx, 2));
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(onClick);

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        clp.setMargins(0, 0, 0, dp(ctx, 10));
        card.setLayoutParams(clp);

        LinearLayout circle = new LinearLayout(ctx);
        circle.setGravity(Gravity.CENTER);
        circle.setBackground(shapeDrawable(ctx, circleBg, 0, MuiTheme.Shape.RADIUS_MD, 0));
        int cSize = dp(ctx, 42);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(cSize, cSize);
        cLp.setMargins(0, 0, dp(ctx, 12), 0);
        circle.setLayoutParams(cLp);

        ImageView iv = new ImageView(ctx);
        iv.setImageResource(iconRes);
        iv.setColorFilter(iconTint, PorterDuff.Mode.SRC_IN);
        int iSize = dp(ctx, 20);
        iv.setLayoutParams(new LinearLayout.LayoutParams(iSize, iSize));
        circle.addView(iv);
        card.addView(circle);

        LinearLayout textCol = new LinearLayout(ctx);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        textCol.addView(createTitle(ctx, title, 14));
        textCol.addView(createSubtitle(ctx, subtitle, 12));
        card.addView(textCol);

        TextView chevron = createTitle(ctx, "›", 18);
        chevron.setTextColor(MuiTheme.Palette.BLUE_SAPPHIRE);
        chevron.setPadding(dp(ctx, 8), 0, dp(ctx, 4), 0);
        card.addView(chevron);

        return card;
    }
}
