package com.nube1369.boltrate;

import android.accessibilityservice.AccessibilityService;
import android.graphics.Rect;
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
    private static final long MIN_SCAN_INTERVAL_MS = 180L;

    // System & gallery packages that should never trigger or hide Bolt overlay on transient events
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

    private AppPrefs prefs;
    private long lastScanMs = 0L;
    private String lastLoggedSignature = "";

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        prefs = new AppPrefs(this);
        DebugLog.add("Service เชื่อมต่อแล้ว (v" + AppConfig.VERSION_NAME + ")");
        OnlineUpdater.fetchRemoteConfigAsync(this, null);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) return;
        if (prefs == null) prefs = new AppPrefs(this);

        String eventPkg = event.getPackageName() != null ? event.getPackageName().toString() : "";
        if (eventPkg.equals(getPackageName()) || IGNORED_TRANSIENT_PACKAGES.contains(eventPkg)) {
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
            OverlayController.showRate(
                    this,
                    outcome.result.ratePerKm,
                    prefs.getGreenThreshold(),
                    prefs.getYellowThreshold()
            );
            String sig = String.format(
                    Locale.US,
                    "MATCH pkg=%s fare=%.2f trip=%.2fkm rate=%.2f",
                    outcome.matchedPackage,
                    outcome.result.fareThb,
                    outcome.result.effectiveDistanceKm,
                    outcome.result.ratePerKm
            );
            logIfChanged(sig);
        } else {
            OverlayController.hide(this, false);
            if (outcome.sawTargetPackage) {
                logIfChanged("BOLT_NO_OFFER pkg=" + outcome.matchedPackage
                        + " nodes=" + outcome.nodeCount
                        + " sample=[" + outcome.sampleTexts + "]");
            }
        }
    }

    private static class ScanOutcome {
        BoltOfferParser.BoltOfferResult result;
        String matchedPackage = "";
        boolean sawTargetPackage = false;
        int nodeCount = 0;
        String sampleTexts = "";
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

        try {
            // Pass 1: Prioritize configured Bolt Driver packages
            for (AccessibilityNodeInfo root : candidateRoots) {
                String pkg = root.getPackageName() != null ? root.getPackageName().toString() : "";
                if (!config.targetPackages.contains(pkg)) continue;

                outcome.sawTargetPackage = true;
                outcome.matchedPackage = pkg;

                List<BoltOfferParser.ScreenTextNode> nodes = new ArrayList<>();
                collectTextNodes(root, nodes, 0);
                outcome.nodeCount = nodes.size();
                outcome.sampleTexts = buildSample(nodes);

                BoltOfferParser.BoltOfferResult parsed = BoltOfferParser.parse(
                        nodes,
                        config,
                        prefs.isIncludePickupDistance()
                );
                if (parsed != null) {
                    outcome.result = parsed;
                    return outcome;
                }
            }

            // Pass 2: Fallback if Bolt uses an unlisted package name (excluding gallery/browser/system)
            for (AccessibilityNodeInfo root : candidateRoots) {
                String pkg = root.getPackageName() != null ? root.getPackageName().toString() : "";
                if (pkg.isEmpty()
                        || pkg.equals(getPackageName())
                        || config.targetPackages.contains(pkg)
                        || IGNORED_TRANSIENT_PACKAGES.contains(pkg)
                        || NON_OFFER_PACKAGES.contains(pkg)) {
                    continue;
                }

                List<BoltOfferParser.ScreenTextNode> nodes = new ArrayList<>();
                collectTextNodes(root, nodes, 0);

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
        int count = Math.min(nodes.size(), 8);
        for (int i = 0; i < count; i++) {
            if (i > 0) sb.append(" | ");
            String t = nodes.get(i).text;
            if (t.length() > 24) t = t.substring(0, 24) + "…";
            sb.append(t);
        }
        return sb.toString();
    }

    @Override
    public void onInterrupt() {
        OverlayController.hide(this, false);
    }

    @Override
    public void onDestroy() {
        OverlayController.hide(this, false);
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
