package com.nube1369.boltrate;

import java.util.Arrays;
import java.util.List;

public class BoltOfferParserTest {

    private static void assertClose(String label, double expected, double actual, double eps) {
        if (Math.abs(expected - actual) > eps) {
            throw new AssertionError(label + ": expected=" + expected + " actual=" + actual);
        }
    }

    private static void assertTrue(String label, boolean cond) {
        if (!cond) throw new AssertionError(label);
    }

    public static void main(String[] args) {
        testExactScreenshotTripOnly();
        testMeterUnits();
        testIgnoresNonOfferScreen();
        testCommaFormattedFareEnglishUi();
        testGrabExactScreenshot();
        testIgnoresAcceptedBoltNavigationScreen();
        System.out.println("ALL 6 PARSER TESTS PASSED!");
    }

    private static void testExactScreenshotTripOnly() {
        List<BoltOfferParser.ScreenTextNode> nodes = Arrays.asList(
                new BoltOfferParser.ScreenTextNode("16.3 km · 44 นาที", 80),
                new BoltOfferParser.ScreenTextNode("ปฏิเสธ", 120),
                new BoltOfferParser.ScreenTextNode("Motorbike", 1100),
                new BoltOfferParser.ScreenTextNode("รวม +฿14.53", 1100),
                new BoltOfferParser.ScreenTextNode("฿135.59 (ยอดสุทธิ)", 1220),
                new BoltOfferParser.ScreenTextNode("New • 5.0 ★ (366)", 1350),
                new BoltOfferParser.ScreenTextNode("3 นาที • 1.2 km", 1480),
                new BoltOfferParser.ScreenTextNode("127 ถนน รัชดาภิเษก, กรุงเทพมหานคร 10120", 1540),
                new BoltOfferParser.ScreenTextNode("44 นาที • 16.3 km", 1680),
                new BoltOfferParser.ScreenTextNode("หมอชิต 2, สถานีขนส่งผู้โดยสารกรุงเทพ (จตุจักร)", 1740),
                new BoltOfferParser.ScreenTextNode("รับงาน", 2100)
        );

        BoltOfferParser.BoltOfferResult res = BoltOfferParser.parse(nodes, new RemoteConfig(), false);
        assertTrue("screenshot result not null", res != null);
        assertClose("fare", 135.59, res.fareThb, 0.001);
        assertClose("bonus", 14.53, res.bonusThb, 0.001);
        assertClose("tripKm", 16.3, res.tripDistanceKm, 0.001);
        assertClose("pickupKm", 1.2, res.pickupDistanceKm, 0.001);
        assertClose("effectiveKm", 16.3, res.effectiveDistanceKm, 0.001);
        assertClose("ratePerKm", 135.59 / 16.3, res.ratePerKm, 0.001);
        assertTrue("rateWithPickupAndBonus not null", res.rateWithPickupAndBonus != null);
        assertClose("rateWithPickupAndBonus", (135.59 + 14.53) / (1.2 + 16.3), res.rateWithPickupAndBonus, 0.001);
    }

    private static void testMeterUnits() {
        List<BoltOfferParser.ScreenTextNode> nodes = Arrays.asList(
                new BoltOfferParser.ScreenTextNode("฿45.00 (ยอดสุทธิ)", 1200),
                new BoltOfferParser.ScreenTextNode("2 นาที • 350 m", 1400),
                new BoltOfferParser.ScreenTextNode("8 นาที • 2.5 km", 1600),
                new BoltOfferParser.ScreenTextNode("รับงาน", 2000)
        );

        BoltOfferParser.BoltOfferResult tripOnly = BoltOfferParser.parse(nodes, new RemoteConfig(), false);
        assertTrue("tripOnly not null", tripOnly != null);
        assertClose("tripOnly rate", 18.0, tripOnly.ratePerKm, 0.001);

        BoltOfferParser.BoltOfferResult withPickup = BoltOfferParser.parse(nodes, new RemoteConfig(), true);
        assertTrue("withPickup not null", withPickup != null);
        assertClose("withPickup rate", 45.0 / 2.85, withPickup.ratePerKm, 0.001);
    }

    private static void testIgnoresNonOfferScreen() {
        List<BoltOfferParser.ScreenTextNode> nodes = Arrays.asList(
                new BoltOfferParser.ScreenTextNode("รายได้วันนี้ ฿850.00", 200),
                new BoltOfferParser.ScreenTextNode("ระยะทางรวม 42.5 km", 300)
        );
        BoltOfferParser.BoltOfferResult res = BoltOfferParser.parse(nodes, new RemoteConfig(), false);
        assertTrue("non-offer must be null", res == null);
    }

    private static void testCommaFormattedFareEnglishUi() {
        List<BoltOfferParser.ScreenTextNode> nodes = Arrays.asList(
                new BoltOfferParser.ScreenTextNode("Includes +฿50.00", 1050),
                new BoltOfferParser.ScreenTextNode("฿1,200.00 (Net)", 1200),
                new BoltOfferParser.ScreenTextNode("5 min • 800 m", 1400),
                new BoltOfferParser.ScreenTextNode("60 min • 80 km", 1600),
                new BoltOfferParser.ScreenTextNode("Accept", 2100)
        );
        BoltOfferParser.BoltOfferResult res = BoltOfferParser.parse(nodes, new RemoteConfig(), false);
        assertTrue("english result not null", res != null);
        assertClose("english fare", 1200.0, res.fareThb, 0.001);
        assertClose("english trip", 80.0, res.tripDistanceKm, 0.001);
        assertClose("english rate", 15.0, res.ratePerKm, 0.001);
    }

    private static void testGrabExactScreenshot() {
        List<BoltOfferParser.ScreenTextNode> nodes = Arrays.asList(
                new BoltOfferParser.ScreenTextNode("฿", 210),
                new BoltOfferParser.ScreenTextNode("119", 260),
                new BoltOfferParser.ScreenTextNode("รายได้สุทธิ", 370),
                new BoltOfferParser.ScreenTextNode("การปรับรายได้", 480),
                new BoltOfferParser.ScreenTextNode("เงินสด", 580),
                new BoltOfferParser.ScreenTextNode("Standard (JustGrab)", 810),
                new BoltOfferParser.ScreenTextNode("ChaTraMue (ชาตรามือ) - ...", 950),
                new BoltOfferParser.ScreenTextNode("2.46 กม.", 950),
                new BoltOfferParser.ScreenTextNode("1118 / 3, แขวง สวน หลวง, Rama 9 Rd, Bangkok, 10250", 1020),
                new BoltOfferParser.ScreenTextNode("สยามพารากอน", 1170),
                new BoltOfferParser.ScreenTextNode("13.15 กม.", 1170),
                new BoltOfferParser.ScreenTextNode("991 / 1, Rama 1 Rd, Pathum Wan, Bangkok, 10330", 1230),
                new BoltOfferParser.ScreenTextNode("รับงาน", 2060),
                new BoltOfferParser.ScreenTextNode("10", 2060)
        );

        BoltOfferParser.BoltOfferResult res = BoltOfferParser.parseGrab(nodes, new RemoteConfig(), false);
        assertTrue("grab result not null", res != null);
        assertClose("grab fare", 119.0, res.fareThb, 0.001);
        assertClose("grab pickup", 2.46, res.pickupDistanceKm, 0.001);
        assertClose("grab trip", 13.15, res.tripDistanceKm, 0.001);
        assertClose("grab rate", 119.0 / 13.15, res.ratePerKm, 0.001);
    }

    private static void testIgnoresAcceptedBoltNavigationScreen() {
        List<BoltOfferParser.ScreenTextNode> nodes = Arrays.asList(
                new BoltOfferParser.ScreenTextNode("1.1 กม.", 140),
                new BoltOfferParser.ScreenTextNode("On Nut Road", 140),
                new BoltOfferParser.ScreenTextNode("11 นาที", 1450),
                new BoltOfferParser.ScreenTextNode("6.4 กม. • 16:44 น.", 1530),
                new BoltOfferParser.ScreenTextNode("333 ถนน ศรีนครินทร์, กรุงเทพมหานคร 10240", 1620),
                new BoltOfferParser.ScreenTextNode("Abdelrahman 5.0 ★ • 93 การโดยสาร", 1740),
                new BoltOfferParser.ScreenTextNode("Priority • ยอดสุทธิ • ฿260.55", 1840),
                new BoltOfferParser.ScreenTextNode("มาถึงแล้ว", 2040)
        );
        BoltOfferParser.BoltOfferResult res = BoltOfferParser.parse(nodes, new RemoteConfig(), false);
        assertTrue("accepted trip screen must return null", res == null);
    }
}
