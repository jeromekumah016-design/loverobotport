package com.companionport.extractor;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class MessageStoreTest {

    private static List<String[]> screen(String... senderTextPairs) {
        String[][] out = new String[senderTextPairs.length / 2][];
        for (int i = 0; i < out.length; i++) out[i] = new String[] {senderTextPairs[2 * i], senderTextPairs[2 * i + 1]};
        return Arrays.asList(out);
    }

    @Test
    public void rereadingTheSameScreenAddsNothing() {
        MessageStore s = new MessageStore();
        List<String[]> view = screen("User", "hi there", "AI", "hello you");
        assertEquals(2, s.addScreen("ai.replika.app", view, "t1"));
        assertEquals(0, s.addScreen("ai.replika.app", view, "t2"));
        assertEquals(2, s.size());
    }

    @Test
    public void aRepeatedMessageOnOneScreenIsKeptTwice() {
        // The old dedupe dropped the second "lol" for good.
        MessageStore s = new MessageStore();
        assertEquals(3, s.addScreen("ai.replika.app", screen("User", "lol", "AI", "haha", "User", "lol"), "t"));
    }

    @Test
    public void theSameTextInAnotherAppOrFromAnotherSenderIsADifferentMessage() {
        MessageStore s = new MessageStore();
        s.addScreen("ai.replika.app", screen("User", "good night"), "t");
        assertEquals(1, s.addScreen("com.characterai.app", screen("User", "good night"), "t"));
        assertEquals(1, s.addScreen("ai.replika.app", screen("AI", "good night"), "t"));
        assertEquals(3, s.size());
        assertEquals(2, s.packages().size());
    }

    @Test
    public void uiNoiseIsSkipped() {
        MessageStore s = new MessageStore();
        assertEquals(1, s.addScreen("p.q", screen("AI", "Send", "AI", "Type a message", "AI", "2:45 PM", "AI", "12:05", "AI", "x", "AI", "  ", "AI", "real words"), "t"));
        assertFalse(MessageStore.isLikelyMessage(null));
        assertTrue(MessageStore.isLikelyMessage("ok"));
    }

    @Test
    public void storeIsBoundedAndDropsTheOldestFirst() {
        MessageStore s = new MessageStore(3);
        s.addScreen("p.q", screen("U", "one", "U", "two", "U", "three", "U", "four", "U", "five"), "t");
        assertEquals(3, s.size());
        List<String> texts = new java.util.ArrayList<>();
        for (java.util.Map<String, String> m : s.snapshot()) texts.add(m.get("text"));
        assertEquals(Arrays.asList("three", "four", "five"), texts);
    }

    @Test
    public void malformedEntriesAreIgnoredAndNullSenderBecomesUnknown() {
        MessageStore s = new MessageStore();
        List<String[]> view = Arrays.asList(null, new String[] {"only one"}, new String[] {null, "hello there"});
        assertEquals(1, s.addScreen("p.q", view, "t"));
        assertEquals("Unknown", s.snapshot().get(0).get("sender"));
    }

    @Test(expected = UnsupportedOperationException.class)
    public void snapshotsCannotChangeTheStore() {
        MessageStore s = new MessageStore();
        s.addScreen("p.q", screen("U", "hello"), "t");
        s.snapshot().get(0).put("text", "edited");
    }

    @Test(expected = IllegalArgumentException.class)
    public void capacityMustBePositive() {
        new MessageStore(0);
    }

    @Test
    public void clearEmptiesTheStore() {
        MessageStore s = new MessageStore();
        s.addScreen("p.q", screen("U", "hello"), "t");
        s.clear();
        assertEquals(Collections.emptyList(), s.snapshot());
    }
}
