package com.companionport.extractor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * In-memory store for extracted chat messages, separate from Android so it can be tested.
 *
 * - Bounded: at most {@code capacity} messages; the oldest are dropped first. The list
 *   used to grow for as long as the service ran.
 * - Deduplicated by what is on screen, not by text alone: the same text from the same
 *   sender in another app, or a repeated "lol" in a later screen, is a different message.
 *   A message is identified by (package, sender, text, onScreenOrdinal), where the ordinal
 *   is its position among identical texts in the current screen read.
 */
public final class MessageStore {

    public static final int DEFAULT_CAPACITY = 5_000;

    private final int capacity;
    private final LinkedHashMap<String, Map<String, String>> byKey = new LinkedHashMap<>();

    public MessageStore() {
        this(DEFAULT_CAPACITY);
    }

    public MessageStore(int capacity) {
        if (capacity <= 0) throw new IllegalArgumentException("capacity must be positive");
        this.capacity = capacity;
    }

    /** Text that is UI chrome rather than a message. */
    public static boolean isLikelyMessage(String text) {
        if (text == null) return false;
        String t = text.trim();
        if (t.length() < 2) return false;
        if (t.matches("^[0-9:]+( ?[AaPp][Mm])?$")) return false; // bare timestamps
        String lower = t.toLowerCase();
        return !(lower.equals("send") || lower.equals("type a message") || lower.equals("message"));
    }

    /**
     * Add the messages visible in one read of a chat screen, in order.
     * Returns how many were new.
     */
    public synchronized int addScreen(String packageName, List<String[]> senderAndText, String nowStamp) {
        Map<String, Integer> seenThisScreen = new LinkedHashMap<>();
        int added = 0;
        for (String[] pair : senderAndText) {
            if (pair == null || pair.length != 2) continue;
            String sender = pair[0] == null ? "Unknown" : pair[0];
            String text = pair[1] == null ? "" : pair[1].trim();
            if (!isLikelyMessage(text)) continue;
            String base = packageName + "\u0000" + sender + "\u0000" + text;
            int ordinal = seenThisScreen.merge(base, 1, Integer::sum);
            String key = base + "\u0000" + ordinal;
            if (byKey.containsKey(key)) continue;
            Map<String, String> m = new LinkedHashMap<>();
            m.put("sender", sender);
            m.put("text", text);
            m.put("package", packageName);
            m.put("extracted_at", nowStamp);
            byKey.put(key, m);
            added++;
            while (byKey.size() > capacity) {
                String oldest = byKey.keySet().iterator().next();
                byKey.remove(oldest);
            }
        }
        return added;
    }

    public synchronized List<Map<String, String>> snapshot() {
        List<Map<String, String>> out = new ArrayList<>();
        for (Map<String, String> m : byKey.values()) out.add(Collections.unmodifiableMap(new LinkedHashMap<>(m)));
        return out;
    }

    public synchronized int size() {
        return byKey.size();
    }

    public synchronized void clear() {
        byKey.clear();
    }

    /** Distinct packages present, for display. */
    public synchronized Set<String> packages() {
        Set<String> out = new LinkedHashSet<>();
        for (Map<String, String> m : byKey.values()) out.add(m.get("package"));
        return out;
    }
}
