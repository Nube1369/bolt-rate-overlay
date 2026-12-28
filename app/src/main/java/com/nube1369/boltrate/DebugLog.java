package com.nube1369.boltrate;

import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Deque;
import java.util.Locale;

public final class DebugLog {
    private static final int MAX_ENTRIES = 25;
    private static final Deque<String> entries = new ArrayDeque<>();
    private static final SimpleDateFormat TIME_FMT = new SimpleDateFormat("HH:mm:ss", Locale.US);

    private DebugLog() {}

    public static synchronized void add(String message) {
        String ts = TIME_FMT.format(new Date());
        entries.addFirst("[" + ts + "] " + message);
        while (entries.size() > MAX_ENTRIES) {
            entries.removeLast();
        }
    }

    public static synchronized String dump() {
        if (entries.isEmpty()) {
            return "ยังไม่มีบันทึก (ลองเปิดหน้างาน Bolt แล้วกลับมาดู)";
        }
        StringBuilder sb = new StringBuilder();
        for (String line : entries) {
            sb.append(line).append('\n');
        }
        return sb.toString().trim();
    }

    public static synchronized void clear() {
        entries.clear();
    }
}
