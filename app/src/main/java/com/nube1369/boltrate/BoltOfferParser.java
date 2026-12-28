package com.nube1369.boltrate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class BoltOfferParser {

    public static class ScreenTextNode {
        public final String text;
        public final int top;

        public ScreenTextNode(String text, int top) {
            this.text = text;
            this.top = top;
        }
    }

    public static class BoltOfferResult {
        public final double fareThb;
        public final double tripDistanceKm;
        public final Double pickupDistanceKm;
        public final double effectiveDistanceKm;
        public final double ratePerKm;

        public BoltOfferResult(
                double fareThb,
                double tripDistanceKm,
                Double pickupDistanceKm,
                double effectiveDistanceKm,
                double ratePerKm
        ) {
            this.fareThb = fareThb;
            this.tripDistanceKm = tripDistanceKm;
            this.pickupDistanceKm = pickupDistanceKm;
            this.effectiveDistanceKm = effectiveDistanceKm;
            this.ratePerKm = ratePerKm;
        }
    }

    private static class FareCandidate {
        final double amount;
        final int top;
        final boolean preferred;

        FareCandidate(double amount, int top, boolean preferred) {
            this.amount = amount;
            this.top = top;
            this.preferred = preferred;
        }
    }

    private static class DistanceCandidate {
        final double km;
        final int top;

        DistanceCandidate(double km, int top) {
            this.km = km;
            this.top = top;
        }
    }

    private static final Pattern FARE_PREFIX = Pattern.compile(
            "(?:฿|THB)\\s*([0-9][0-9,]*(?:\\.[0-9]+)?)",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern FARE_SUFFIX = Pattern.compile(
            "([0-9][0-9,]*(?:\\.[0-9]+)?)\\s*(?:฿|บาท|THB)",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern DISTANCE_PATTERN = Pattern.compile(
            "([0-9][0-9,]*(?:\\.[0-9]+)?)\\s*(km|กม\\.?|m|ม\\.?)(?![a-zA-Zก-๙])",
            Pattern.CASE_INSENSITIVE
    );

    private BoltOfferParser() {}

    public static BoltOfferResult parse(
            List<ScreenTextNode> nodes,
            RemoteConfig config,
            boolean includePickupDistance
    ) {
        if (nodes == null || nodes.isEmpty()) return null;
        if (config == null) config = new RemoteConfig();

        // 1. Verify this is a Bolt job offer screen
        boolean hasOfferKeyword = false;
        for (ScreenTextNode node : nodes) {
            if (node.text == null) continue;
            for (String kw : config.offerKeywords) {
                if (containsIgnoreCase(node.text, kw)) {
                    hasOfferKeyword = true;
                    break;
                }
            }
            if (hasOfferKeyword) break;
        }
        if (!hasOfferKeyword) return null;

        // 2. Extract net fare (ignoring surge/bonus badges like "รวม +฿14.53")
        List<FareCandidate> fareCandidates = new ArrayList<>();
        for (ScreenTextNode node : nodes) {
            if (node.text == null) continue;
            String text = node.text.trim();
            if (text.isEmpty()) continue;
            if (isIgnoredPriceText(text, config.ignorePriceMarkers)) continue;

            Double amount = extractFareAmount(text);
            if (amount == null || amount <= 0.0) continue;

            boolean preferred = false;
            for (String marker : config.preferredFareMarkers) {
                if (containsIgnoreCase(text, marker)) {
                    preferred = true;
                    break;
                }
            }
            fareCandidates.add(new FareCandidate(amount, node.top, preferred));
        }

        if (fareCandidates.isEmpty()) return null;

        Collections.sort(fareCandidates, new Comparator<FareCandidate>() {
            @Override
            public int compare(FareCandidate a, FareCandidate b) {
                if (a.preferred != b.preferred) {
                    return a.preferred ? -1 : 1;
                }
                return Double.compare(b.amount, a.amount);
            }
        });
        FareCandidate bestFare = fareCandidates.get(0);

        // 3. Extract distances
        List<DistanceCandidate> allDistances = new ArrayList<>();
        for (ScreenTextNode node : nodes) {
            if (node.text == null) continue;
            String text = node.text.trim();
            if (text.isEmpty()) continue;
            Matcher m = DISTANCE_PATTERN.matcher(text);
            while (m.find()) {
                try {
                    double val = Double.parseDouble(m.group(1).replace(",", ""));
                    String unit = m.group(2).toLowerCase(Locale.US);
                    double km = (unit.startsWith("km") || unit.startsWith("กม")) ? val : (val / 1000.0);
                    if (km > 0.0) {
                        allDistances.add(new DistanceCandidate(km, node.top));
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }
        if (allDistances.isEmpty()) return null;

        List<DistanceCandidate> cardDistances = new ArrayList<>();
        for (DistanceCandidate dc : allDistances) {
            if (dc.top >= bestFare.top) {
                cardDistances.add(dc);
            }
        }

        Comparator<DistanceCandidate> byTop = new Comparator<DistanceCandidate>() {
            @Override
            public int compare(DistanceCandidate a, DistanceCandidate b) {
                return Integer.compare(a.top, b.top);
            }
        };
        Collections.sort(cardDistances, byTop);

        Double pickupKm;
        double tripKm;

        if (cardDistances.size() >= 2) {
            pickupKm = cardDistances.get(0).km;
            tripKm = cardDistances.get(cardDistances.size() - 1).km;
        } else if (cardDistances.size() == 1) {
            pickupKm = null;
            tripKm = cardDistances.get(0).km;
        } else {
            Collections.sort(allDistances, byTop);
            if (allDistances.size() >= 2) {
                pickupKm = allDistances.get(0).km;
                tripKm = allDistances.get(allDistances.size() - 1).km;
            } else {
                pickupKm = null;
                tripKm = allDistances.get(0).km;
            }
        }

        double effectiveDistance = (includePickupDistance && pickupKm != null)
                ? (pickupKm + tripKm)
                : tripKm;

        if (effectiveDistance <= 0.01) return null;

        double ratePerKm = bestFare.amount / effectiveDistance;
        return new BoltOfferResult(bestFare.amount, tripKm, pickupKm, effectiveDistance, ratePerKm);
    }

    private static boolean isIgnoredPriceText(String text, List<String> ignoreMarkers) {
        for (String marker : ignoreMarkers) {
            if (containsIgnoreCase(text, marker)) return true;
        }
        return text.trim().startsWith("+");
    }

    private static Double extractFareAmount(String text) {
        Matcher prefix = FARE_PREFIX.matcher(text);
        if (prefix.find()) {
            int start = prefix.start();
            if (start > 0 && text.charAt(start - 1) == '+') return null;
            return parseNumber(prefix.group(1));
        }
        Matcher suffix = FARE_SUFFIX.matcher(text);
        if (suffix.find()) {
            int start = suffix.start();
            if (start > 0 && text.charAt(start - 1) == '+') return null;
            return parseNumber(suffix.group(1));
        }
        return null;
    }

    private static Double parseNumber(String raw) {
        if (raw == null) return null;
        try {
            return Double.parseDouble(raw.replace(",", ""));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static boolean containsIgnoreCase(String haystack, String needle) {
        if (haystack == null || needle == null) return false;
        return haystack.toLowerCase(Locale.ROOT).contains(needle.toLowerCase(Locale.ROOT));
    }
}
