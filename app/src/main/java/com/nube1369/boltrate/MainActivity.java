package com.nube1369.boltrate;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private AppPrefs prefs;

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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        prefs = new AppPrefs(this);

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
        refreshVersionLabel();
        checkOnlineUpdates(true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshPermissionStatus();
        refreshAdjustButtonLabel();
        tvDebugLog.setText(DebugLog.dump());
    }

    private void loadSettingsIntoUi() {
        etGreenThreshold.setText(String.valueOf(prefs.getGreenThreshold()));
        etYellowThreshold.setText(String.valueOf(prefs.getYellowThreshold()));
        switchIncludePickup.setChecked(prefs.isIncludePickupDistance());
        switchAlwaysShowOverlay.setChecked(prefs.isAlwaysShowOverlay());
    }

    private void setupListeners() {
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

        switchAlwaysShowOverlay.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                prefs.setAlwaysShowOverlay(isChecked);
                if (!OverlayController.isPreviewActive()) {
                    if (isChecked && Settings.canDrawOverlays(MainActivity.this)) {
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
                    if (prefs.isAlwaysShowOverlay()) {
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
