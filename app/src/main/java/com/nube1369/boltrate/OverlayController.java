package com.nube1369.boltrate;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

import java.util.Locale;

public final class OverlayController {

    private static final Handler mainHandler = new Handler(Looper.getMainLooper());
    private static View overlayView = null;
    private static WindowManager.LayoutParams layoutParams = null;
    private static volatile boolean draggablePreview = false;

    private OverlayController() {}

    public static boolean isPreviewActive() {
        return draggablePreview;
    }

    public static void showRate(
            final Context context,
            final double ratePerKm,
            final double greenThreshold,
            final double yellowThreshold,
            final String subLine
    ) {
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (draggablePreview) return;
                if (!Settings.canDrawOverlays(context)) return;

                Context appContext = context.getApplicationContext();
                WindowManager wm = (WindowManager) appContext.getSystemService(Context.WINDOW_SERVICE);
                AppPrefs prefs = new AppPrefs(appContext);

                ensureViewAttached(appContext, wm, prefs, false);
                View view = overlayView;
                if (view == null) return;

                TextView tvRate = view.findViewById(R.id.tvRatePerKm);
                TextView tvSub = view.findViewById(R.id.tvSubRate);
                TextView tvHint = view.findViewById(R.id.tvDragHint);

                tvRate.setText(String.format(Locale.US, "฿%.2f/กม.", ratePerKm));
                if (subLine != null && !subLine.isEmpty()) {
                    tvSub.setText(subLine);
                    tvSub.setVisibility(View.VISIBLE);
                } else {
                    tvSub.setVisibility(View.GONE);
                }
                tvHint.setVisibility(View.GONE);

                int bgColor;
                if (ratePerKm >= greenThreshold) {
                    bgColor = Color.parseColor("#EE16A34A"); // คุ้ม (เขียว)
                } else if (ratePerKm >= yellowThreshold) {
                    bgColor = Color.parseColor("#EED97706"); // กลางๆ (เหลือง)
                } else {
                    bgColor = Color.parseColor("#EEDC2626"); // ถูกเกินไป (แดง)
                }
                applyBadgeColor(view, bgColor);
                view.setVisibility(View.VISIBLE);
            }
        });
    }

    public static void showStandby(final Context context, final String label) {
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (draggablePreview) return;
                if (!Settings.canDrawOverlays(context)) return;

                Context appContext = context.getApplicationContext();
                WindowManager wm = (WindowManager) appContext.getSystemService(Context.WINDOW_SERVICE);
                AppPrefs prefs = new AppPrefs(appContext);

                ensureViewAttached(appContext, wm, prefs, false);
                View view = overlayView;
                if (view == null) return;

                TextView tvRate = view.findViewById(R.id.tvRatePerKm);
                TextView tvSub = view.findViewById(R.id.tvSubRate);
                TextView tvHint = view.findViewById(R.id.tvDragHint);

                tvRate.setText(label);
                tvSub.setVisibility(View.GONE);
                tvHint.setVisibility(View.GONE);
                applyBadgeColor(view, Color.parseColor("#CC1E293B"));
                view.setVisibility(View.VISIBLE);
            }
        });
    }

    public static void showPreviewDraggable(final Context context, final double sampleRate) {
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (!Settings.canDrawOverlays(context)) return;

                Context appContext = context.getApplicationContext();
                WindowManager wm = (WindowManager) appContext.getSystemService(Context.WINDOW_SERVICE);
                AppPrefs prefs = new AppPrefs(appContext);

                removeViewImmediate(wm);
                draggablePreview = true;

                ensureViewAttached(appContext, wm, prefs, true);
                View view = overlayView;
                if (view == null) return;

                TextView tvRate = view.findViewById(R.id.tvRatePerKm);
                TextView tvSub = view.findViewById(R.id.tvSubRate);
                TextView tvHint = view.findViewById(R.id.tvDragHint);

                tvRate.setText(String.format(Locale.US, "฿%.2f/กม.", sampleRate));
                tvSub.setText("รวมรับ+โบ ฿8.58/กม.");
                tvSub.setVisibility(View.VISIBLE);
                tvHint.setVisibility(View.VISIBLE);

                int bgColor;
                if (sampleRate >= prefs.getGreenThreshold()) {
                    bgColor = Color.parseColor("#EE16A34A");
                } else if (sampleRate >= prefs.getYellowThreshold()) {
                    bgColor = Color.parseColor("#EED97706");
                } else {
                    bgColor = Color.parseColor("#EEDC2626");
                }
                applyBadgeColor(view, bgColor);
                view.setVisibility(View.VISIBLE);
            }
        });
    }

    public static void hide(final Context context, final boolean forceClearPreview) {
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (draggablePreview && !forceClearPreview) return;
                draggablePreview = false;
                WindowManager wm = (WindowManager) context.getApplicationContext()
                        .getSystemService(Context.WINDOW_SERVICE);
                removeViewImmediate(wm);
            }
        });
    }

    @SuppressLint("ClickableViewAccessibility")
    private static void ensureViewAttached(
            Context context,
            final WindowManager wm,
            final AppPrefs prefs,
            boolean draggable
    ) {
        if (overlayView != null) return;

        final View view = LayoutInflater.from(context).inflate(R.layout.overlay_badge, null);
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        int defaultX = (int) (metrics.widthPixels * 0.58f);
        int defaultY = (int) (metrics.heightPixels * 0.43f);

        int savedX = prefs.getOverlayX() != AppPrefs.POSITION_UNSET ? prefs.getOverlayX() : defaultX;
        int savedY = prefs.getOverlayY() != AppPrefs.POSITION_UNSET ? prefs.getOverlayY() : defaultY;

        // Locked mode includes FLAG_NOT_TOUCHABLE -> 100% click-through!
        int flags = draggable
                ? (WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
                : (WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN);

        final WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                flags,
                PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = savedX;
        params.y = savedY;

        if (draggable) {
            view.setOnTouchListener(new View.OnTouchListener() {
                private int initialX;
                private int initialY;
                private float initialTouchX;
                private float initialTouchY;

                @Override
                public boolean onTouch(View v, MotionEvent event) {
                    switch (event.getAction()) {
                        case MotionEvent.ACTION_DOWN:
                            initialX = params.x;
                            initialY = params.y;
                            initialTouchX = event.getRawX();
                            initialTouchY = event.getRawY();
                            return true;
                        case MotionEvent.ACTION_MOVE:
                            params.x = initialX + (int) (event.getRawX() - initialTouchX);
                            params.y = initialY + (int) (event.getRawY() - initialTouchY);
                            try {
                                wm.updateViewLayout(view, params);
                            } catch (Exception ignored) {
                            }
                            return true;
                        case MotionEvent.ACTION_UP:
                            prefs.setOverlayX(params.x);
                            prefs.setOverlayY(params.y);
                            return true;
                        default:
                            return false;
                    }
                }
            });
        }

        try {
            wm.addView(view, params);
            overlayView = view;
            layoutParams = params;
        } catch (Exception e) {
            overlayView = null;
            layoutParams = null;
        }
    }

    private static void applyBadgeColor(View view, int argbColor) {
        Drawable bg = view.getBackground();
        if (bg != null) {
            Drawable mutated = bg.mutate();
            if (mutated instanceof GradientDrawable) {
                ((GradientDrawable) mutated).setColor(argbColor);
                view.setBackground(mutated);
                return;
            }
        }
        view.setBackgroundColor(argbColor);
    }

    private static void removeViewImmediate(WindowManager wm) {
        View view = overlayView;
        if (view == null) return;
        try {
            wm.removeView(view);
        } catch (Exception ignored) {
        }
        overlayView = null;
        layoutParams = null;
    }
}
