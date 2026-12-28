package com.nube1369.boltrate;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class RemoteConfig {
    public final int configVersion;
    public final Set<String> targetPackages;
    public final List<String> offerKeywords;
    public final List<String> ignorePriceMarkers;
    public final List<String> preferredFareMarkers;
    public final double defaultGreenThreshold;
    public final double defaultYellowThreshold;

    public static final Set<String> DEFAULT_TARGET_PACKAGES = new HashSet<>(Arrays.asList(
            "ee.mtakso.driver",
            "ee.mtakso.driver.beta"
    ));

    public static final List<String> DEFAULT_OFFER_KEYWORDS = Arrays.asList(
            "รับงาน",
            "ยอมรับการเดินทางถัดไป",
            "ปฏิเสธ",
            "ยอดสุทธิ",
            "Accept",
            "Decline",
            "Net"
    );

    public static final List<String> DEFAULT_IGNORE_PRICE_MARKERS = Arrays.asList(
            "+฿",
            "+ ฿",
            "รวม +",
            "รวม+"
    );

    public static final List<String> DEFAULT_PREFERRED_FARE_MARKERS = Arrays.asList(
            "ยอดสุทธิ",
            "Net",
            "Est."
    );

    public RemoteConfig() {
        this(1, DEFAULT_TARGET_PACKAGES, DEFAULT_OFFER_KEYWORDS,
                DEFAULT_IGNORE_PRICE_MARKERS, DEFAULT_PREFERRED_FARE_MARKERS, 10.0, 7.0);
    }

    public RemoteConfig(
            int configVersion,
            Set<String> targetPackages,
            List<String> offerKeywords,
            List<String> ignorePriceMarkers,
            List<String> preferredFareMarkers,
            double defaultGreenThreshold,
            double defaultYellowThreshold
    ) {
        this.configVersion = configVersion;
        this.targetPackages = targetPackages;
        this.offerKeywords = offerKeywords;
        this.ignorePriceMarkers = ignorePriceMarkers;
        this.preferredFareMarkers = preferredFareMarkers;
        this.defaultGreenThreshold = defaultGreenThreshold;
        this.defaultYellowThreshold = defaultYellowThreshold;
    }

    public static RemoteConfig fromJson(String rawJson) {
        try {
            JSONObject obj = new JSONObject(rawJson);
            Set<String> pkgs = toStringSet(obj.optJSONArray("targetPackages"));
            List<String> keywords = toStringList(obj.optJSONArray("offerKeywords"));
            List<String> ignore = toStringList(obj.optJSONArray("ignorePriceMarkers"));
            List<String> preferred = toStringList(obj.optJSONArray("preferredFareMarkers"));

            return new RemoteConfig(
                    obj.optInt("configVersion", 1),
                    pkgs.isEmpty() ? DEFAULT_TARGET_PACKAGES : pkgs,
                    keywords.isEmpty() ? DEFAULT_OFFER_KEYWORDS : keywords,
                    ignore.isEmpty() ? DEFAULT_IGNORE_PRICE_MARKERS : ignore,
                    preferred.isEmpty() ? DEFAULT_PREFERRED_FARE_MARKERS : preferred,
                    obj.optDouble("defaultGreenThreshold", 10.0),
                    obj.optDouble("defaultYellowThreshold", 7.0)
            );
        } catch (Exception e) {
            return new RemoteConfig();
        }
    }

    private static List<String> toStringList(JSONArray arr) {
        List<String> list = new ArrayList<>();
        if (arr == null) return list;
        for (int i = 0; i < arr.length(); i++) {
            String s = arr.optString(i, "").trim();
            if (!s.isEmpty()) list.add(s);
        }
        return list;
    }

    private static Set<String> toStringSet(JSONArray arr) {
        return new HashSet<>(toStringList(arr));
    }
}
