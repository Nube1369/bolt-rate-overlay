package com.nube1369.boltrate;

import android.accessibilityservice.AccessibilityService;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class BoltAccessibilityService extends AccessibilityService {

    private static final int MAX_TREE_DEPTH = 32;
    private static final long MIN_SCAN_INTERVAL_MS = 250L;
    private static final long PERIODIC_SCAN_MS = 800L;

    private static final Set<String> IGNORED_TRANSIENT_PACKAGES = new HashSet<>(Arrays.asList(
            "com.android.systemui",
            "android",
            "com.samsung.android.app.cocktailbarservice",
            "com.samsung.android.honeyboard"
    ));

    private static final Set<String> NON_OFFER_PACKAGES = new HashSet<>(Arrays.asList(
            "com.sec.android.gallery3d",
            "com.google.android.apps.photos",
            "com.android.chrome",
            "com.sec.android.app.sbrowser"
    ));

    private static volatile BoltAccessibilityService activeInstance = null;

    private AppPrefs prefs;
    private long lastScanMs = 0L;
    private String lastLoggedSignature = "";
    private final Handler periodicHandler = new Handler(Looper.getMainLooper());
    private boolean periodicRunning = false;

    public static void stopCompletely(android.content.Context context) {
        AppPrefs p = new AppPrefs(context);
        p.setMonitoringEnabled(false);
        OverlayController.hide(context, true);
        NotificationHelper.cancelStatusNotification(context);

        BoltAccessibilityService svc = activeInstance;
        if (svc != null) {
            svc.periodicRunning = false;
            svc.periodicHandler.removeCallbacks(svc.periodicScanRunnable);
            try {
                // Programmatically disables this AccessibilityService in Android Settings
                // so banking apps will no longer detect an active AccessibilityService.
                svc.disableSelf();
            } catch (Exception ignored) {
            }
        }
        DebugLog.add("ปิดแอพและปลดสิทธิ์ Accessibility แล้ว (พร้อมเข้าแอพธนาคาร)");
    }

    private final Runnable periodicScanRunnable = new Runnable() {
        @Override
        public void run() {
            if (!periodicRunning) return;
            runScan("timer");
            periodicHandler.postDelayed(this, PERIODIC_SCAN_MS);
        }
    };

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        activeInstance = this;
        prefs = new AppPrefs(this);
        prefs.setMonitoringEnabled(true);
        DebugLog.add("Service เชื่อมต่อแล้ว (v" + AppConfig.VERSION_NAME + ")");
        OnlineUpdater.fetchRemoteConfigAsync(this, null);
        NotificationHelper.updateStatusNotification(this);

        if (prefs.isMonitoringEnabled() && prefs.isAlwaysShowOverlay()) {
            OverlayController.showStandby(this, "รอรับงาน...");
        } else if (!prefs.isMonitoringEnabled()) {
            OverlayController.hide(this, false);
        }

        periodicRunning = true;
        periodicHandler.removeCallbacks(periodicScanRunnable);
        periodicHandler.postDelayed(periodicScanRunnable, PERIODIC_SCAN_MS);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) return;
        String eventPkg = event.getPackageName() != null ? event.getPackageName().toString() : "";
        if (eventPkg.equals(getPackageName()) || IGNORED_TRANSIENT_PACKAGES.contains(eventPkg)) {
            return;
        }
        runScan("event:" + eventPkg);
    }

    private void runScan(String source) {
        if (prefs == null) prefs = new AppPrefs(this);

        if (!prefs.isMonitoringEnabled()) {
            OverlayController.hide(this, false);
            return;
        }

        long now = System.currentTimeMillis();
        if (now - lastScanMs < MIN_SCAN_INTERVAL_MS) {
            return;
        }
        lastScanMs = now;

        RemoteConfig config = prefs.loadRemoteConfig();
        ScanOutcome outcome = scanVisibleWindows(config);

        if (outcome.result != null) {
            String subLine = null;
            if (outcome.result.isBolt && outcome.result.rateWithPickupAndBonus != null) {
                if (outcome.result.bonusThb > 0.0) {
                    subLine = String.format(Locale.US, "รวมรับ+โบ ฿%.2f/กม.", outcome.result.rateWithPickupAndBonus);
                } else {
                    subLine = String.format(Locale.US, "รวมรับ ฿%.2f/กม.", outcome.result.rateWithPickupAndBonus);
                }
            }
            OverlayController.showRate(
                    this,
                    outcome.result.ratePerKm,
                    prefs.getGreenThreshold(),
                    prefs.getYellowThreshold(),
                    subLine
            );
            String sig = String.format(
                    Locale.US,
                    "MATCH pkg=%s fare=%.2f bonus=%.2f trip=%.2fkm rate=%.2f",
                    outcome.matchedPackage,
                    outcome.result.fareThb,
                    outcome.result.bonusThb,
                    outcome.result.effectiveDistanceKm,
                    outcome.result.ratePerKm
            );
            logIfChanged(sig);
        } else {
            if (prefs.isAlwaysShowOverlay()) {
                OverlayController.showStandby(this, "รอรับงาน...");
            } else {
                OverlayController.hide(this, false);
            }

            if (outcome.primaryPackage != null && !outcome.primaryPackage.isEmpty()
                    && !outcome.primaryPackage.equals(getPackageName())) {
                logIfChanged("SCAN(" + source + ") pkg=" + outcome.primaryPackage
                        + " nodes=" + outcome.primaryNodeCount
                        + " sample=[" + outcome.primarySample + "]");
            }
        }
    }

    private static class ScanOutcome {
        BoltOfferParser.BoltOfferResult result;
        String matchedPackage = "";
        String primaryPackage = "";
        int primaryNodeCount = 0;
        String primarySample = "";
    }

    private ScanOutcome scanVisibleWindows(RemoteConfig config) {
        ScanOutcome outcome = new ScanOutcome();
        List<AccessibilityNodeInfo> candidateRoots = new ArrayList<>();

        List<AccessibilityWindowInfo> windows = getWindows();
        if (windows != null && !windows.isEmpty()) {
            for (AccessibilityWindowInfo w : windows) {
                if (w == null) continue;
                int type = w.getType();
                if (type != AccessibilityWindowInfo.TYPE_APPLICATION
                        && type != AccessibilityWindowInfo.TYPE_SYSTEM) {
                    continue;
                }
                AccessibilityNodeInfo root = w.getRoot();
                if (root != null) {
                    candidateRoots.add(root);
                }
            }
        }

        if (candidateRoots.isEmpty()) {
            AccessibilityNodeInfo activeRoot = getRootInActiveWindow();
            if (activeRoot != null) {
                candidateRoots.add(activeRoot);
            }
        }

        boolean boltOn = prefs.isBoltEnabled();
        boolean grabOn = prefs.isGrabEnabled();

        try {
            // Pass 1: Configured Bolt Driver packages (if Bolt toggle is ON)
            if (boltOn) {
                for (AccessibilityNodeInfo root : candidateRoots) {
                    String pkg = root.getPackageName() != null ? root.getPackageName().toString() : "";
                    if (!config.targetPackages.contains(pkg)) continue;

                    List<BoltOfferParser.ScreenTextNode> nodes = new ArrayList<>();
                    collectTextNodes(root, nodes, 0);

                    outcome.primaryPackage = pkg;
                    outcome.primaryNodeCount = nodes.size();
                    outcome.primarySample = buildSample(nodes);

                    BoltOfferParser.BoltOfferResult parsed = BoltOfferParser.parse(
                            nodes,
                            config,
                            prefs.isIncludePickupDistance()
                    );
                    if (parsed != null) {
                        outcome.matchedPackage = pkg;
                        outcome.result = parsed;
                        return outcome;
                    }
                }
            }

            // Pass 2: Configured Grab Driver packages (if Grab toggle is ON)
            if (grabOn) {
                for (AccessibilityNodeInfo root : candidateRoots) {
                    String pkg = root.getPackageName() != null ? root.getPackageName().toString() : "";
                    if (!config.grabPackages.contains(pkg)) continue;

                    List<BoltOfferParser.ScreenTextNode> nodes = new ArrayList<>();
                    collectTextNodes(root, nodes, 0);

                    outcome.primaryPackage = pkg;
                    outcome.primaryNodeCount = nodes.size();
                    outcome.primarySample = buildSample(nodes);

                    BoltOfferParser.BoltOfferResult parsed = BoltOfferParser.parseGrab(
                            nodes,
                            config,
                            prefs.isIncludePickupDistance()
                    );
                    if (parsed != null) {
                        outcome.matchedPackage = pkg;
                        outcome.result = parsed;
                        return outcome;
                    }
                }
            }

            // Pass 3: Fallback for unlisted package names (only for enabled apps, excluding system/gallery/browser)
            for (AccessibilityNodeInfo root : candidateRoots) {
                String pkg = root.getPackageName() != null ? root.getPackageName().toString() : "";
                if (pkg.isEmpty()
                        || pkg.equals(getPackageName())
                        || config.targetPackages.contains(pkg)
                        || config.grabPackages.contains(pkg)
                        || IGNORED_TRANSIENT_PACKAGES.contains(pkg)) {
                    continue;
                }

                List<BoltOfferParser.ScreenTextNode> nodes = new ArrayList<>();
                collectTextNodes(root, nodes, 0);

                if (outcome.primaryPackage.isEmpty()) {
                    outcome.primaryPackage = pkg;
                    outcome.primaryNodeCount = nodes.size();
                    outcome.primarySample = buildSample(nodes);
                }

                if (NON_OFFER_PACKAGES.contains(pkg)) continue;

                if (boltOn) {
                    BoltOfferParser.BoltOfferResult parsed = BoltOfferParser.parse(
                            nodes,
                            config,
                            prefs.isIncludePickupDistance()
                    );
                    if (parsed != null) {
                        outcome.matchedPackage = pkg;
                        outcome.result = parsed;
                        return outcome;
                    }
                }
                if (grabOn) {
                    BoltOfferParser.BoltOfferResult parsedGrab = BoltOfferParser.parseGrab(
                            nodes,
                            config,
                            prefs.isIncludePickupDistance()
                    );
                    if (parsedGrab != null) {
                        outcome.matchedPackage = pkg;
                        outcome.result = parsedGrab;
                        return outcome;
                    }
                }
            }
        } finally {
            for (AccessibilityNodeInfo root : candidateRoots) {
                try {
                    root.recycle();
                } catch (Exception ignored) {
                }
            }
        }

        return outcome;
    }

    private void logIfChanged(String line) {
        if (!line.equals(lastLoggedSignature)) {
            lastLoggedSignature = line;
            DebugLog.add(line);
        }
    }

    private String buildSample(List<BoltOfferParser.ScreenTextNode> nodes) {
        StringBuilder sb = new StringBuilder();
        int count = Math.min(nodes.size(), 10);
        for (int i = 0; i < count; i++) {
            if (i > 0) sb.append(" | ");
            String t = nodes.get(i).text;
            if (t.length() > 26) t = t.substring(0, 26) + "…";
            sb.append(t);
        }
        return sb.toString();
    }

    @Override
    public void onInterrupt() {
        periodicRunning = false;
        periodicHandler.removeCallbacks(periodicScanRunnable);
        OverlayController.hide(this, false);
    }

    @Override
    public void onDestroy() {
        if (activeInstance == this) {
            activeInstance = null;
        }
        periodicRunning = false;
        periodicHandler.removeCallbacks(periodicScanRunnable);
        OverlayController.hide(this, true);
        NotificationHelper.cancelStatusNotification(this);
        super.onDestroy();
    }

    private void collectTextNodes(
            AccessibilityNodeInfo node,
            List<BoltOfferParser.ScreenTextNode> out,
            int depth
    ) {
        if (depth > MAX_TREE_DEPTH || node == null) return;

        CharSequence textSeq = node.getText();
        CharSequence descSeq = node.getContentDescription();
        Rect rect = new Rect();
        node.getBoundsInScreen(rect);

        if (textSeq != null) {
            String t = textSeq.toString().trim();
            if (!t.isEmpty()) {
                out.add(new BoltOfferParser.ScreenTextNode(t, rect.top));
            }
        } else if (descSeq != null) {
            String d = descSeq.toString().trim();
            if (!d.isEmpty()) {
                out.add(new BoltOfferParser.ScreenTextNode(d, rect.top));
            }
        }

        int childCount = node.getChildCount();
        for (int i = 0; i < childCount; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child == null) continue;
            try {
                collectTextNodes(child, out, depth + 1);
            } finally {
                child.recycle();
            }
        }
    }
}
