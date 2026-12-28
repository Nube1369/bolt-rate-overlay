package com.nube1369.boltrate;

import android.content.Context;
import android.content.SharedPreferences;

public class AppPrefs {
    private static final String PREFS_NAME = "bolt_rate_overlay_prefs";
    private static final String KEY_GREEN_THRESHOLD = "green_threshold";
    private static final String KEY_YELLOW_THRESHOLD = "yellow_threshold";
    private static final String KEY_INCLUDE_PICKUP = "include_pickup";
    private static final String KEY_ALWAYS_SHOW_OVERLAY = "always_show_overlay";
    private static final String KEY_MONITORING_ENABLED = "monitoring_enabled";
    private static final String KEY_BOLT_ENABLED = "bolt_enabled";
    private static final String KEY_GRAB_ENABLED = "grab_enabled";
    private static final String KEY_OVERLAY_X = "overlay_x";
    private static final String KEY_OVERLAY_Y = "overlay_y";
    private static final String KEY_REMOTE_CONFIG_JSON = "remote_config_json";
    public static final int POSITION_UNSET = Integer.MIN_VALUE;

    private final SharedPreferences prefs;

    public AppPrefs(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public double getGreenThreshold() {
        return Double.longBitsToDouble(
                prefs.getLong(KEY_GREEN_THRESHOLD, Double.doubleToRawLongBits(10.0))
        );
    }

    public void setGreenThreshold(double value) {
        prefs.edit().putLong(KEY_GREEN_THRESHOLD, Double.doubleToRawLongBits(value)).apply();
    }

    public double getYellowThreshold() {
        return Double.longBitsToDouble(
                prefs.getLong(KEY_YELLOW_THRESHOLD, Double.doubleToRawLongBits(7.0))
        );
    }

    public void setYellowThreshold(double value) {
        prefs.edit().putLong(KEY_YELLOW_THRESHOLD, Double.doubleToRawLongBits(value)).apply();
    }

    /** Default false = trip distance only (เฉพาะระยะไปส่ง). */
    public boolean isIncludePickupDistance() {
        return prefs.getBoolean(KEY_INCLUDE_PICKUP, false);
    }

    public void setIncludePickupDistance(boolean include) {
        prefs.edit().putBoolean(KEY_INCLUDE_PICKUP, include).apply();
    }

    public boolean isAlwaysShowOverlay() {
        return prefs.getBoolean(KEY_ALWAYS_SHOW_OVERLAY, true);
    }

    public void setAlwaysShowOverlay(boolean alwaysShow) {
        prefs.edit().putBoolean(KEY_ALWAYS_SHOW_OVERLAY, alwaysShow).apply();
    }

    public boolean isMonitoringEnabled() {
        return prefs.getBoolean(KEY_MONITORING_ENABLED, true);
    }

    public void setMonitoringEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_MONITORING_ENABLED, enabled).apply();
    }

    public boolean isBoltEnabled() {
        return prefs.getBoolean(KEY_BOLT_ENABLED, true);
    }

    public void setBoltEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_BOLT_ENABLED, enabled).apply();
    }

    public boolean isGrabEnabled() {
        return prefs.getBoolean(KEY_GRAB_ENABLED, true);
    }

    public void setGrabEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_GRAB_ENABLED, enabled).apply();
    }

    public int getOverlayX() {
        return prefs.getInt(KEY_OVERLAY_X, POSITION_UNSET);
    }

    public void setOverlayX(int x) {
        prefs.edit().putInt(KEY_OVERLAY_X, x).apply();
    }

    public int getOverlayY() {
        return prefs.getInt(KEY_OVERLAY_Y, POSITION_UNSET);
    }

    public void setOverlayY(int y) {
        prefs.edit().putInt(KEY_OVERLAY_Y, y).apply();
    }

    public void resetOverlayPosition() {
        prefs.edit().remove(KEY_OVERLAY_X).remove(KEY_OVERLAY_Y).apply();
    }

    public void saveRemoteConfigJson(String rawJson) {
        prefs.edit().putString(KEY_REMOTE_CONFIG_JSON, rawJson).apply();
    }

    public RemoteConfig loadRemoteConfig() {
        String raw = prefs.getString(KEY_REMOTE_CONFIG_JSON, null);
        if (raw == null || raw.trim().isEmpty()) {
            return new RemoteConfig();
        }
        return RemoteConfig.fromJson(raw);
    }
}
