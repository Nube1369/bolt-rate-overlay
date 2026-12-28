package com.nube1369.boltrate;

import android.accessibilityservice.AccessibilityService;
import android.graphics.Rect;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayList;
import java.util.List;

public class BoltAccessibilityService extends AccessibilityService {

    private static final int MAX_TREE_DEPTH = 30;
    private AppPrefs prefs;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        prefs = new AppPrefs(this);
        OnlineUpdater.fetchRemoteConfigAsync(this, null);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) return;
        if (prefs == null) prefs = new AppPrefs(this);

        CharSequence pkgSeq = event.getPackageName();
        if (pkgSeq == null) return;
        String pkg = pkgSeq.toString();

        if (pkg.equals(getPackageName())) {
            return;
        }

        RemoteConfig config = prefs.loadRemoteConfig();
        if (!config.targetPackages.contains(pkg)) {
            OverlayController.hide(this, false);
            return;
        }

        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return;

        List<BoltOfferParser.ScreenTextNode> nodes = new ArrayList<>();
        try {
            collectTextNodes(root, nodes, 0);
        } finally {
            root.recycle();
        }

        BoltOfferParser.BoltOfferResult result = BoltOfferParser.parse(
                nodes,
                config,
                prefs.isIncludePickupDistance()
        );

        if (result != null) {
            OverlayController.showRate(
                    this,
                    result.ratePerKm,
                    prefs.getGreenThreshold(),
                    prefs.getYellowThreshold()
            );
        } else {
            OverlayController.hide(this, false);
        }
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
