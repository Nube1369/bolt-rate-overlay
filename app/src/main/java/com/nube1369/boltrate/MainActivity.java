package com.nube1369.boltrate;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private static final int REQ_POST_NOTIFICATIONS = 2001;

    private AppPrefs prefs;

    private TextView tvMasterStatus;
    private Button btnMasterToggle;
    private Button btnBoltToggle;
    private Button btnGrabToggle;
    private TextView tvOverlayStatus;
    private TextView tvAccessibilityStatus;
    private Button btnToggleAdjustPosition;
    private EditText etGreenThreshold;
    private EditText etYellowThreshold;
    private Switch switchIncludePickup;
    private Switch switchAlwaysShowOverlay;
    private TextView tvVersionInfo;
    private TextView tvUpdateStatus;
    private TextView tvDebugLog;

    private final BroadcastReceiver stateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refreshMasterToggleUi();
            tvDebugLog.setText(DebugLog.dump());
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        prefs = new AppPrefs(this);

        tvMasterStatus = findViewById(R.id.tvMasterStatus);
        btnMasterToggle = findViewById(R.id.btnMasterToggle);
        btnBoltToggle = findViewById(R.id.btnBoltToggle);
        btnGrabToggle = findViewById(R.id.btnGrabToggle);
        tvOverlayStatus = findViewById(R.id.tvOverlayStatus);
        tvAccessibilityStatus = findViewById(R.id.tvAccessibilityStatus);
        btnToggleAdjustPosition = findViewById(R.id.btnToggleAdjustPosition);
        etGreenThreshold = findViewById(R.id.etGreenThreshold);
        etYellowThreshold = findViewById(R.id.etYellowThreshold);
        switchIncludePickup = findViewById(R.id.switchIncludePickup);
        switchAlwaysShowOverlay = findViewById(R.id.switchAlwaysShowOverlay);
        tvVersionInfo = findViewById(R.id.tvVersionInfo);
        tvUpdateStatus = findViewById(R.id.tvUpdateStatus);
        tvDebugLog = findViewById(R.id.tvDebugLog);

        loadSettingsIntoUi();
        setupListeners();
        refreshMasterToggleUi();
        refreshAppToggleButtons();
        refreshVersionLabel();
        ensureNotificationPermissionAndShow();
        checkOnlineUpdates(true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        IntentFilter filter = new IntentFilter(NotificationHelper.ACTION_STATE_CHANGED);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(stateReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(stateReceiver, filter);
        }
        refreshMasterToggleUi();
        refreshAppToggleButtons();
        refreshPermissionStatus();
        refreshAdjustButtonLabel();
        if (isAccessibilityServiceEnabled()) {
            NotificationHelper.updateStatusNotification(this);
        } else {
            NotificationHelper.cancelStatusNotification(this);
        }
        tvDebugLog.setText(DebugLog.dump());
    }

    @Override
    protected void onPause() {
        try {
            unregisterReceiver(stateReceiver);
        } catch (Exception ignored) {
        }
        super.onPause();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_POST_NOTIFICATIONS) {
            NotificationHelper.updateStatusNotification(this);
        }
    }

    private void ensureNotificationPermissionAndShow() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_POST_NOTIFICATIONS);
                return;
            }
        }
        NotificationHelper.updateStatusNotification(this);
    }

    private void loadSettingsIntoUi() {
        etGreenThreshold.setText(String.valueOf(prefs.getGreenThreshold()));
        etYellowThreshold.setText(String.valueOf(prefs.getYellowThreshold()));
        switchIncludePickup.setChecked(prefs.isIncludePickupDistance());
        switchAlwaysShowOverlay.setChecked(prefs.isAlwaysShowOverlay());
    }

    private void refreshAppToggleButtons() {
        styleToggleButton(btnBoltToggle, prefs.isBoltEnabled());
        styleToggleButton(btnGrabToggle, prefs.isGrabEnabled());
    }

    private void styleToggleButton(Button btn, boolean enabled) {
        if (enabled) {
            btn.setText("เปิดอยู่");
            btn.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#16A34A")));
        } else {
            btn.setText("ปิดอยู่");
            btn.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#DC2626")));
        }
    }

    private void setupListeners() {
        btnBoltToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean next = !prefs.isBoltEnabled();
                prefs.setBoltEnabled(next);
                refreshAppToggleButtons();
                DebugLog.add(next ? "เปิดคำนวณ Bolt Driver" : "ปิดคำนวณ Bolt Driver");
                tvDebugLog.setText(DebugLog.dump());
            }
        });

        btnGrabToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean next = !prefs.isGrabEnabled();
                prefs.setGrabEnabled(next);
                refreshAppToggleButtons();
                DebugLog.add(next ? "เปิดคำนวณ Grab Driver" : "ปิดคำนวณ Grab Driver");
                tvDebugLog.setText(DebugLog.dump());
            }
        });

        btnMasterToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!isAccessibilityServiceEnabled()) {
                    Toast.makeText(
                            MainActivity.this,
                            "กรุณาเปิดสิทธิ์ Accessibility (Bolt Rate) เพื่อเริ่มทำงานครับ",
                            Toast.LENGTH_LONG
                    ).show();
                    startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                    return;
                }

                boolean newState = !prefs.isMonitoringEnabled();
                prefs.setMonitoringEnabled(newState);
                DebugLog.add(newState ? "เปิดทำงานจากในแอพ" : "ปิดชั่วคราวจากในแอพ");

                if (newState) {
                    if (prefs.isAlwaysShowOverlay() && Settings.canDrawOverlays(MainActivity.this)) {
                        OverlayController.showStandby(MainActivity.this, "รอรับงาน...");
                    }
                    Toast.makeText(MainActivity.this, "เปิดการทำงานแล้ว", Toast.LENGTH_SHORT).show();
                } else {
                    OverlayController.hide(MainActivity.this, true);
                    Toast.makeText(MainActivity.this, "หยุดชั่วคราวแล้ว", Toast.LENGTH_SHORT).show();
                }

                refreshMasterToggleUi();
                refreshAdjustButtonLabel();
                NotificationHelper.updateStatusNotification(MainActivity.this);
                tvDebugLog.setText(DebugLog.dump());
            }
        });

        findViewById(R.id.btnStopForBanking).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                BoltAccessibilityService.stopCompletely(MainActivity.this);
                Toast.makeText(
                        MainActivity.this,
                        "ปิดแอพและปลดสิทธิ์ Accessibility แล้ว เข้าแอพธนาคารได้เลยครับ",
                        Toast.LENGTH_LONG
                ).show();
                finishAndRemoveTask();
            }
        });

        findViewById(R.id.btnOverlayPermission).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName())
                );
                startActivity(intent);
            }
        });

        findViewById(R.id.btnAccessibilityPermission).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            }
        });

        switchAlwaysShowOverlay.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                prefs.setAlwaysShowOverlay(isChecked);
                if (!OverlayController.isPreviewActive()) {
                    if (isChecked && prefs.isMonitoringEnabled() && Settings.canDrawOverlays(MainActivity.this)) {
                        OverlayController.showStandby(MainActivity.this, "รอรับงาน...");
                    } else if (!isChecked) {
                        OverlayController.hide(MainActivity.this, false);
                    }
                }
            }
        });

        btnToggleAdjustPosition.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!Settings.canDrawOverlays(MainActivity.this)) {
                    Toast.makeText(MainActivity.this, "กรุณาเปิดสิทธิ์แสดงทับแอพอื่นก่อนครับ", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (OverlayController.isPreviewActive()) {
                    OverlayController.hide(MainActivity.this, true);
                    if (prefs.isMonitoringEnabled() && prefs.isAlwaysShowOverlay()) {
                        OverlayController.showStandby(MainActivity.this, "รอรับงาน...");
                    }
                    Toast.makeText(MainActivity.this, "ล็อกตำแหน่งแล้ว (โหมดกดทะลุ 100%)", Toast.LENGTH_SHORT).show();
                } else {
                    OverlayController.showPreviewDraggable(MainActivity.this, 8.32);
                    Toast.makeText(MainActivity.this, "ลากป้ายไปวางตำแหน่งที่ต้องการ แล้วกลับมากดล็อก", Toast.LENGTH_LONG).show();
                }
                btnToggleAdjustPosition.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        refreshAdjustButtonLabel();
                    }
                }, 120);
            }
        });

        findViewById(R.id.btnResetPosition).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.resetOverlayPosition();
                if (OverlayController.isPreviewActive()) {
                    OverlayController.showPreviewDraggable(MainActivity.this, 8.32);
                }
                Toast.makeText(MainActivity.this, "รีเซ็ตตำแหน่งกลับขวาบนการ์ดแล้ว", Toast.LENGTH_SHORT).show();
            }
        });

        findViewById(R.id.btnSaveSettings).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Double green = parseDouble(etGreenThreshold.getText().toString());
                Double yellow = parseDouble(etYellowThreshold.getText().toString());
                if (green == null || yellow == null || green <= 0 || yellow <= 0 || yellow >= green) {
                    Toast.makeText(
                            MainActivity.this,
                            "กรุณาใส่ตัวเลขให้ถูกต้อง (เกณฑ์สีเขียวต้องมากกว่าสีเหลือง)",
                            Toast.LENGTH_LONG
                    ).show();
                    return;
                }

                prefs.setGreenThreshold(green);
                prefs.setYellowThreshold(yellow);
                prefs.setIncludePickupDistance(switchIncludePickup.isChecked());

                if (OverlayController.isPreviewActive()) {
                    OverlayController.showPreviewDraggable(MainActivity.this, 8.32);
                }
                Toast.makeText(MainActivity.this, "บันทึกการตั้งค่าเรียบร้อย", Toast.LENGTH_SHORT).show();
            }
        });

        findViewById(R.id.btnCheckUpdate).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                checkOnlineUpdates(false);
            }
        });

        findViewById(R.id.btnRefreshLog).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                tvDebugLog.setText(DebugLog.dump());
            }
        });

        findViewById(R.id.btnCopyLog).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String logText = DebugLog.dump();
                tvDebugLog.setText(logText);
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("BoltRateLog", logText));
                    Toast.makeText(MainActivity.this, "คัดลอก Log แล้ว ส่งวางในแชทได้เลยครับ", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void refreshMasterToggleUi() {
        if (!isAccessibilityServiceEnabled()) {
            tvMasterStatus.setText("🔴 สถานะ: ปิดอยู่ (ต้องเปิดสิทธิ์ Accessibility ก่อน)");
            btnMasterToggle.setText("เปิดสิทธิ์ Accessibility เพื่อเริ่มทำงาน");
            btnMasterToggle.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#16A34A")));
            OverlayController.hide(this, false);
            return;
        }
        boolean enabled = prefs.isMonitoringEnabled();
        if (enabled) {
            tvMasterStatus.setText("🟢 สถานะ: กำลังทำงานอยู่");
            btnMasterToggle.setText("หยุดชั่วคราว");
            btnMasterToggle.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#D97706")));
        } else {
            tvMasterStatus.setText("⚪ สถานะ: ปิดอยู่ (หยุดชั่วคราว)");
            btnMasterToggle.setText("เปิดทำงานต่อ");
            btnMasterToggle.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#16A34A")));
        }
    }

    private void refreshPermissionStatus() {
        boolean overlayOk = Settings.canDrawOverlays(this);
        tvOverlayStatus.setText(overlayOk
                ? "สิทธิ์แสดงทับแอพอื่น: ✅ เปิดใช้งานแล้ว"
                : "สิทธิ์แสดงทับแอพอื่น: ❌ ยังไม่ได้เปิด");

        boolean accOk = isAccessibilityServiceEnabled();
        tvAccessibilityStatus.setText(accOk
                ? "สิทธิ์อ่านหน้าจอ Bolt: ✅ เปิดใช้งานแล้ว"
                : "สิทธิ์อ่านหน้าจอ Bolt: ❌ ยังไม่ได้เปิด");
    }

    private void refreshAdjustButtonLabel() {
        btnToggleAdjustPosition.setText(OverlayController.isPreviewActive()
                ? "ล็อกตำแหน่งป้าย (กลับโหมดกดทะลุ)"
                : "ปลดล็อกเพื่อปรับตำแหน่งป้าย");
    }

    private void refreshVersionLabel() {
        RemoteConfig config = prefs.loadRemoteConfig();
        tvVersionInfo.setText("เวอร์ชันแอพ: " + AppConfig.VERSION_NAME
                + " | Config ออนไลน์: v" + config.configVersion);
    }

    private void checkOnlineUpdates(final boolean silentIfUpToDate) {
        tvUpdateStatus.setText("สถานะ: กำลังเช็คอัพเดทออนไลน์...");

        OnlineUpdater.fetchRemoteConfigAsync(this, new OnlineUpdater.ConfigCallback() {
            @Override
            public void onResult(RemoteConfig config) {
                if (config != null) {
                    refreshVersionLabel();
                }
            }
        });

        OnlineUpdater.checkVersionAsync(new OnlineUpdater.VersionCallback() {
            @Override
            public void onResult(OnlineUpdater.RemoteVersionInfo info, String error) {
                if (error != null || info == null) {
                    tvUpdateStatus.setText("สถานะ: เช็คอัพเดทไม่สำเร็จ (ใช้งานออฟไลน์ได้ปกติ)");
                    return;
                }
                if (info.versionCode > AppConfig.VERSION_CODE && info.apkUrl != null && !info.apkUrl.isEmpty()) {
                    tvUpdateStatus.setText("สถานะ: พบเวอร์ชันใหม่ v" + info.versionName + "!");
                    showUpdateDialog(info);
                } else {
                    tvUpdateStatus.setText("สถานะ: เป็นเวอร์ชันล่าสุดแล้ว (v" + AppConfig.VERSION_NAME + ")");
                    if (!silentIfUpToDate) {
                        Toast.makeText(MainActivity.this,
                                "อัพเดท Config ล่าสุดแล้ว แอพเป็นเวอร์ชันล่าสุด",
                                Toast.LENGTH_SHORT).show();
                    }
                }
            }
        });
    }

    private void showUpdateDialog(final OnlineUpdater.RemoteVersionInfo info) {
        String msg = (info.releaseNotes != null && !info.releaseNotes.trim().isEmpty())
                ? info.releaseNotes
                : "มีเวอร์ชันใหม่พร้อมให้ดาวน์โหลดและติดตั้ง";

        new AlertDialog.Builder(this)
                .setTitle("พบอัพเดทเวอร์ชัน " + info.versionName)
                .setMessage(msg)
                .setPositiveButton("อัพเดทเลย", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        OnlineUpdater.downloadAndInstallApk(
                                MainActivity.this,
                                info.apkUrl,
                                new OnlineUpdater.DownloadCallback() {
                                    @Override
                                    public void onProgress(String message) {
                                        tvUpdateStatus.setText("สถานะ: " + message);
                                    }

                                    @Override
                                    public void onError(String error) {
                                        tvUpdateStatus.setText("สถานะ: " + error);
                                        Toast.makeText(MainActivity.this, error, Toast.LENGTH_LONG).show();
                                    }
                                }
                        );
                    }
                })
                .setNegativeButton("ไว้ทีหลัง", null)
                .show();
    }

    private boolean isAccessibilityServiceEnabled() {
        String expected = new ComponentName(this, BoltAccessibilityService.class).flattenToString();
        String enabledServices = Settings.Secure.getString(
                getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        );
        if (enabledServices == null) return false;

        TextUtils.SimpleStringSplitter splitter = new TextUtils.SimpleStringSplitter(':');
        splitter.setString(enabledServices);
        while (splitter.hasNext()) {
            String component = splitter.next();
            if (component.equalsIgnoreCase(expected)) {
                return true;
            }
        }
        return false;
    }

    private static Double parseDouble(String raw) {
        try {
            return Double.parseDouble(raw.trim());
        } catch (Exception e) {
            return null;
        }
    }
}
