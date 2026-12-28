package com.nube1369.bolttest;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.text.DecimalFormat;
import java.util.Locale;
import java.util.Random;

public class SimMainActivity extends Activity {

    private static final String[] CATEGORIES = {
            "Motorbike", "Comfort", "Economy", "Wait and Save"
    };

    private static final String[] PICKUP_ADDRESSES = {
            "127 ถนน รัชดาภิเษก, กรุงเทพมหานคร 10120",
            "102 ซอย พร้อมพรรค, กรุงเทพมหานคร 10110",
            "614 ถนน อโศก - ดินแดง, กรุงเทพมหานคร 10400",
            "68 ซอย บางนา-ตราด 23, กรุงเทพมหานคร 10260"
    };

    private static final String[] DROPOFF_ADDRESSES = {
            "หมอชิต 2, สถานีขนส่งผู้โดยสารกรุงเทพ (จตุจักร)",
            "แม็คโคร ฟูด เซอร์วิส ซอยสุขุมวิท 22, กรุงเทพมหานคร 10110",
            "เซ็นทรัลเวิลด์, ราชดำริ ปทุมวัน กรุงเทพมหานคร",
            "สนามบินสุวรรณภูมิ, บางพลี สมุทรปราการ 10540"
    };

    private final Random random = new Random();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final DecimalFormat fareFmt = new DecimalFormat("#,##0.00");

    private LinearLayout topOfferBar;
    private LinearLayout offerBottomContainer;
    private LinearLayout standbyContainer;
    private TextView tvTopPill;
    private TextView tvExpectedHint;
    private TextView tvCategory;
    private TextView tvSurge;
    private TextView tvFare;
    private TextView tvRating;
    private TextView tvPickup;
    private TextView tvPickupAddr;
    private TextView tvDropoff;
    private TextView tvDropoffAddr;
    private TextView btnAccept;

    private int tierCycle = 0;

    private final Runnable showNextOfferRunnable = new Runnable() {
        @Override
        public void run() {
            showRandomOffer();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sim_main);

        topOfferBar = findViewById(R.id.topOfferBar);
        offerBottomContainer = findViewById(R.id.offerBottomContainer);
        standbyContainer = findViewById(R.id.standbyContainer);
        tvTopPill = findViewById(R.id.tvTopPill);
        tvExpectedHint = findViewById(R.id.tvExpectedHint);
        tvCategory = findViewById(R.id.tvCategory);
        tvSurge = findViewById(R.id.tvSurge);
        tvFare = findViewById(R.id.tvFare);
        tvRating = findViewById(R.id.tvRating);
        tvPickup = findViewById(R.id.tvPickup);
        tvPickupAddr = findViewById(R.id.tvPickupAddr);
        tvDropoff = findViewById(R.id.tvDropoff);
        tvDropoffAddr = findViewById(R.id.tvDropoffAddr);
        btnAccept = findViewById(R.id.btnAccept);

        findViewById(R.id.btnRandomNow).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showRandomOffer();
            }
        });

        findViewById(R.id.btnDecline).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Toast.makeText(SimMainActivity.this, "กด ปฏิเสธ ได้ปกติ!", Toast.LENGTH_SHORT).show();
                enterStandbyThenNextOffer();
            }
        });

        btnAccept.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Toast.makeText(SimMainActivity.this, "กด รับงาน สำเร็จ! (ป้ายไม่บังการกด)", Toast.LENGTH_SHORT).show();
                enterStandbyThenNextOffer();
            }
        });

        Button btnTrigger = findViewById(R.id.btnTriggerJobNow);
        btnTrigger.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                handler.removeCallbacks(showNextOfferRunnable);
                showRandomOffer();
            }
        });

        showRandomOffer();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(showNextOfferRunnable);
        super.onDestroy();
    }

    private void enterStandbyThenNextOffer() {
        topOfferBar.setVisibility(View.GONE);
        offerBottomContainer.setVisibility(View.GONE);
        tvExpectedHint.setVisibility(View.GONE);
        standbyContainer.setVisibility(View.VISIBLE);

        handler.removeCallbacks(showNextOfferRunnable);
        handler.postDelayed(showNextOfferRunnable, 2000L);
    }

    private void showRandomOffer() {
        standbyContainer.setVisibility(View.GONE);
        topOfferBar.setVisibility(View.VISIBLE);
        offerBottomContainer.setVisibility(View.VISIBLE);
        tvExpectedHint.setVisibility(View.VISIBLE);

        // Cycle through Green -> Yellow -> Red so user can verify all 3 colors easily
        int tier = tierCycle % 3;
        tierCycle++;

        double tripKm = Math.round((2.0 + random.nextDouble() * 28.0) * 10.0) / 10.0;
        double targetRate;
        String tierLabel;
        if (tier == 0) {
            targetRate = 11.0 + random.nextDouble() * 14.0; // Green (>= 10)
            tierLabel = "ควรขึ้นสีเขียว";
        } else if (tier == 1) {
            targetRate = 7.2 + random.nextDouble() * 2.5; // Yellow (7 - 9.99)
            tierLabel = "ควรขึ้นสีเหลือง";
        } else {
            targetRate = 4.2 + random.nextDouble() * 2.4; // Red (< 7)
            tierLabel = "ควรขึ้นสีแดง";
        }

        double fare = Math.round(tripKm * targetRate * 100.0) / 100.0;
        int tripMin = Math.max(5, (int) Math.round(tripKm * (2.2 + random.nextDouble())));

        boolean pickupInMeters = random.nextBoolean();
        String pickupDistText;
        int pickupMin;
        if (pickupInMeters) {
            int meters = 200 + random.nextInt(700);
            pickupDistText = meters + " m";
            pickupMin = 2 + random.nextInt(3);
        } else {
            double pickupKm = Math.round((1.0 + random.nextDouble() * 3.5) * 10.0) / 10.0;
            pickupDistText = String.format(Locale.US, "%.1f km", pickupKm);
            pickupMin = 4 + random.nextInt(8);
        }

        tvCategory.setText(CATEGORIES[random.nextInt(CATEGORIES.length)]);

        if (random.nextBoolean()) {
            double surge = Math.round((10.0 + random.nextDouble() * 45.0) * 100.0) / 100.0;
            tvSurge.setText("รวม +฿" + fareFmt.format(surge));
            tvSurge.setVisibility(View.VISIBLE);
        } else {
            tvSurge.setVisibility(View.GONE);
        }

        tvTopPill.setText(String.format(Locale.US, "%.1f km · %d นาที", tripKm, tripMin));
        tvFare.setText("฿" + fareFmt.format(fare) + " (ยอดสุทธิ)");
        tvRating.setText("New • 5.0 ★ (" + (100 + random.nextInt(700)) + ")");
        tvPickup.setText("●  " + pickupMin + " นาที • " + pickupDistText);
        tvPickupAddr.setText(PICKUP_ADDRESSES[random.nextInt(PICKUP_ADDRESSES.length)]);
        tvDropoff.setText(String.format(Locale.US, "●  %d นาที • %.1f km", tripMin, tripKm));
        tvDropoffAddr.setText(DROPOFF_ADDRESSES[random.nextInt(DROPOFF_ADDRESSES.length)]);

        btnAccept.setText(random.nextInt(4) == 0 ? "ยอมรับการเดินทางถัดไป" : "รับงาน");

        tvExpectedHint.setText("โหมดจำลอง Bolt • " + tierLabel + " (กด รับงาน / ปฏิเสธ เพื่อสุ่มงานถัดไป)");
    }
}
