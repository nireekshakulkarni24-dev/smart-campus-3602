package com.smartcampus.mobile;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Interactive 2D schematic campus map rendering configurable locations, paths,
 * active navigation route polylines, and tap-to-inspect markers.
 */
public class CampusMapView extends View {
    public interface OnNodeTapListener {
        void onNodeTapped(JSONObject node);
    }

    private final List<JSONObject> locations = new ArrayList<>();
    private final List<JSONObject> paths = new ArrayList<>();
    private final List<String> routeCodes = new ArrayList<>();
    private final Map<String, float[]> screenPositions = new HashMap<>();
    private String selectedCode = "";
    private OnNodeTapListener tapListener;

    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stairsPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint routePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint nodePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public CampusMapView(Context context) {
        super(context);
        gridPaint.setStrokeWidth(1.5f);
        edgePaint.setStrokeWidth(4f);
        edgePaint.setStrokeCap(Paint.Cap.ROUND);
        stairsPaint.setStrokeWidth(3.5f);
        stairsPaint.setPathEffect(new DashPathEffect(new float[]{10f, 8f}, 0));
        routePaint.setStrokeWidth(9f);
        routePaint.setStrokeCap(Paint.Cap.ROUND);
        routePaint.setColor(Color.parseColor("#2563EB"));
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(5f);
        labelPaint.setTextSize(MuiTheme.dp(context, 10));
        labelPaint.setFakeBoldText(true);
    }

    public void setData(List<JSONObject> locs, List<JSONObject> edgeList) {
        locations.clear();
        if (locs != null) locations.addAll(locs);
        paths.clear();
        if (edgeList != null) paths.addAll(edgeList);
        invalidate();
    }

    public void setActiveRoute(List<String> codes) {
        routeCodes.clear();
        if (codes != null) routeCodes.addAll(codes);
        invalidate();
    }

    public void setSelectedCode(String code) {
        this.selectedCode = code != null ? code : "";
        invalidate();
    }

    public void setOnNodeTapListener(OnNodeTapListener listener) {
        this.tapListener = listener;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        boolean dark = MuiTheme.isDark(getContext());
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        bgPaint.setColor(dark ? Color.parseColor("#0F1B33") : Color.parseColor("#F0F6FF"));
        canvas.drawRoundRect(new RectF(0, 0, w, h), MuiTheme.dp(getContext(), 16), MuiTheme.dp(getContext(), 16), bgPaint);

        gridPaint.setColor(dark ? Color.parseColor("#1E293B") : Color.parseColor("#DCE8FA"));
        int step = MuiTheme.dp(getContext(), 28);
        for (int gx = step; gx < w; gx += step) canvas.drawLine(gx, 0, gx, h, gridPaint);
        for (int gy = step; gy < h; gy += step) canvas.drawLine(0, gy, w, gy, gridPaint);

        if (locations.isEmpty()) return;

        double minX = Double.POSITIVE_INFINITY, maxX = Double.NEGATIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY;
        for (JSONObject loc : locations) {
            double x = parseDouble(loc.optString("x", "0"), 0);
            double y = parseDouble(loc.optString("y", "0"), 0);
            if (x < minX) minX = x;
            if (x > maxX) maxX = x;
            if (y < minY) minY = y;
            if (y > maxY) maxY = y;
        }
        double spanX = Math.max(40, maxX - minX);
        double spanY = Math.max(40, maxY - minY);
        float padX = MuiTheme.dp(getContext(), 34);
        float padY = MuiTheme.dp(getContext(), 28);
        float usableW = Math.max(1f, w - 2 * padX);
        float usableH = Math.max(1f, h - 2 * padY);

        screenPositions.clear();
        Map<String, JSONObject> byCode = new HashMap<>();
        for (JSONObject loc : locations) {
            String code = loc.optString("code", loc.optString("id", ""));
            double x = parseDouble(loc.optString("x", "0"), 0);
            double y = parseDouble(loc.optString("y", "0"), 0);
            float sx = padX + (float) ((x - minX) / spanX * usableW);
            float sy = h - padY - (float) ((y - minY) / spanY * usableH);
            screenPositions.put(code, new float[]{sx, sy});
            byCode.put(code, loc);
        }

        edgePaint.setColor(dark ? Color.parseColor("#334155") : Color.parseColor("#BFDBFE"));
        stairsPaint.setColor(Color.parseColor("#F59E0B"));
        for (JSONObject p : paths) {
            float[] a = screenPositions.get(p.optString("from_code", ""));
            float[] b = screenPositions.get(p.optString("to_code", ""));
            if (a == null || b == null) continue;
            boolean acc = !"false".equalsIgnoreCase(p.optString("accessible", "true"));
            canvas.drawLine(a[0], a[1], b[0], b[1], acc ? edgePaint : stairsPaint);
        }

        Set<String> routeSet = new HashSet<>(routeCodes);
        if (routeCodes.size() >= 2) {
            for (int i = 0; i < routeCodes.size() - 1; i++) {
                float[] a = screenPositions.get(routeCodes.get(i));
                float[] b = screenPositions.get(routeCodes.get(i + 1));
                if (a != null && b != null) {
                    canvas.drawLine(a[0], a[1], b[0], b[1], routePaint);
                }
            }
        }

        float rNormal = MuiTheme.dp(getContext(), 7);
        float rActive = MuiTheme.dp(getContext(), 9);
        labelPaint.setColor(dark ? Color.parseColor("#E2E8F0") : Color.parseColor("#0F172A"));
        labelBgPaint.setColor(dark ? Color.parseColor("#CC0F172A") : Color.parseColor("#CCFFFFFF"));

        for (JSONObject loc : locations) {
            String code = loc.optString("code", loc.optString("id", ""));
            float[] pt = screenPositions.get(code);
            if (pt == null) continue;
            String type = loc.optString("type", "").toUpperCase();
            int fill;
            if ("MEDICAL".equals(type) || "EMERGENCY_ASSEMBLY".equals(type)) {
                fill = Color.parseColor("#EF4444");
            } else if ("HOSTEL".equals(type) || "SPORTS".equals(type)) {
                fill = Color.parseColor("#10B981");
            } else if ("BUS_STOP".equals(type) || "EXIT".equals(type) || "ENTRANCE".equals(type) || "PARKING".equals(type)) {
                fill = Color.parseColor("#F59E0B");
            } else {
                fill = Color.parseColor("#2563EB");
            }

            boolean isSel = code.equals(selectedCode) || routeSet.contains(code);
            if (isSel) {
                ringPaint.setColor(code.equals(selectedCode) ? Color.parseColor("#F59E0B") : Color.parseColor("#38BDF8"));
                canvas.drawCircle(pt[0], pt[1], rActive + MuiTheme.dp(getContext(), 3), ringPaint);
            }

            nodePaint.setColor(Color.WHITE);
            canvas.drawCircle(pt[0], pt[1], (isSel ? rActive : rNormal) + MuiTheme.dp(getContext(), 2), nodePaint);
            nodePaint.setColor(fill);
            canvas.drawCircle(pt[0], pt[1], isSel ? rActive : rNormal, nodePaint);

            String shortName = loc.optString("name", code);
            if (shortName.length() > 16) shortName = shortName.substring(0, 14) + "…";
            float tw = labelPaint.measureText(shortName);
            float lx = Math.min(w - tw - 8, Math.max(6, pt[0] - tw / 2f));
            float ly = pt[1] - (isSel ? rActive : rNormal) - MuiTheme.dp(getContext(), 6);
            if (ly < MuiTheme.dp(getContext(), 14)) ly = pt[1] + (isSel ? rActive : rNormal) + MuiTheme.dp(getContext(), 13);
            canvas.drawRoundRect(new RectF(lx - 4, ly - MuiTheme.dp(getContext(), 10), lx + tw + 4, ly + 4), 6, 6, labelBgPaint);
            canvas.drawText(shortName, lx, ly, labelPaint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_UP && tapListener != null) {
            float tx = event.getX(), ty = event.getY();
            String bestCode = null;
            float bestDist = MuiTheme.dp(getContext(), 28);
            for (var entry : screenPositions.entrySet()) {
                float dx = entry.getValue()[0] - tx;
                float dy = entry.getValue()[1] - ty;
                float d = (float) Math.hypot(dx, dy);
                if (d < bestDist) {
                    bestDist = d;
                    bestCode = entry.getKey();
                }
            }
            if (bestCode != null) {
                for (JSONObject loc : locations) {
                    if (bestCode.equals(loc.optString("code", loc.optString("id", "")))) {
                        selectedCode = bestCode;
                        invalidate();
                        tapListener.onNodeTapped(loc);
                        return true;
                    }
                }
            }
        }
        return true;
    }

    private static double parseDouble(String s, double fallback) {
        try { return Double.parseDouble(s.trim()); } catch (Exception e) { return fallback; }
    }
}
