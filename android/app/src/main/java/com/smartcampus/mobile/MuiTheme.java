package com.smartcampus.mobile;

import android.content.Context;
import android.graphics.Color;
import android.util.TypedValue;

/**
 * Sapphire Blue & Frosted Glass Design Token System.
 */
public final class MuiTheme {
    private MuiTheme() {}

    public static final class Palette {
        // Sapphire & Cobalt Blue (from college glass facade)
        public static final int BLUE_MAIN = Color.parseColor("#2563EB");
        public static final int BLUE_SAPPHIRE = Color.parseColor("#1E56C5");
        public static final int BLUE_DARK = Color.parseColor("#133B8F");
        public static final int BLUE_DEEP = Color.parseColor("#0F2B6B");

        // Sky & Gold Accents
        public static final int SKY_SOFT = Color.parseColor("#EBF2FF");
        public static final int SKY_BORDER = Color.parseColor("#C7DAFA");
        public static final int GOLD = Color.parseColor("#D4A853");
        public static final int GOLD_SOFT = Color.parseColor("#FEF6E6");

        // Frosted Glass Surfaces
        public static final int GLASS_LIGHT = Color.parseColor("#D6FFFFFF");       // 84% white
        public static final int GLASS_LIGHT_STRONG = Color.parseColor("#EBFFFFFF"); // 92% white
        public static final int GLASS_BORDER_LIGHT = Color.parseColor("#CCFFFFFF");
        public static final int GLASS_SKY = Color.parseColor("#CCEBF2FF");
        public static final int GLASS_DARK = Color.parseColor("#CC0F2B6B");        // 80% deep sapphire
        public static final int GLASS_BORDER_DARK = Color.parseColor("#59FFFFFF");
        public static final int GLASS_INPUT = Color.parseColor("#E6FFFFFF");

        // Background & Text
        public static final int BG_DEFAULT = Color.parseColor("#EAF1FF");
        public static final int INK = Color.parseColor("#0F172A");
        public static final int MUTED = Color.parseColor("#526077");
        public static final int DISABLED = Color.parseColor("#94A3B8");

        // Semantic Status
        public static final int SUCCESS = Color.parseColor("#15803D");
        public static final int SUCCESS_BG = Color.parseColor("#D9DCFCE7");
        public static final int WARNING = Color.parseColor("#B45309");
        public static final int WARNING_BG = Color.parseColor("#D9FEF3C7");
        public static final int ERROR = Color.parseColor("#BE123C");
        public static final int ERROR_BG = Color.parseColor("#D9FFE4E6");
        public static final int LINKEDIN = Color.parseColor("#0A66C2");
        public static final int LINKEDIN_BG = Color.parseColor("#DBEAFE");
    }

    public static final class Shape {
        public static final int RADIUS_SM = 10;
        public static final int RADIUS_MD = 14;
        public static final int RADIUS_LG = 20;
        public static final int RADIUS_XL = 26;
        public static final int RADIUS_PILL = 999;
    }

    public static int dp(Context ctx, int dp) {
        return (int) TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp,
            ctx.getResources().getDisplayMetrics()
        );
    }
}
