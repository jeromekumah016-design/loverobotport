package com.companionport.pairing;

import static org.junit.Assert.*;

import java.security.SecureRandom;
import org.junit.Test;

public class PairingManagerTest {

    private long now = 1_000_000L;
    private PairingManager pm() {
        return new PairingManager(new SecureRandom(), () -> now);
    }

    @Test
    public void codesUseTheUnambiguousAlphabetAndTheRightLength() {
        PairingManager p = pm();
        for (int i = 0; i < 200; i++) {
            String c = p.generatePairingCode();
            assertEquals(PairingManager.CODE_LENGTH, c.length());
            for (char ch : c.toCharArray()) assertTrue(c, PairingManager.ALPHABET.indexOf(ch) >= 0);
        }
    }

    @Test
    public void enteringACodeBeforeOneExistsDoesNotCrash() {
        // Used to throw NullPointerException.
        assertEquals(PairingManager.Result.NO_CODE, pm().startPairing("ABCD2345"));
    }

    @Test
    public void theRightCodePairsAndIsSingleUse() {
        PairingManager p = pm();
        String code = p.generatePairingCode();
        assertEquals(PairingManager.Result.PAIRED, p.startPairing(code));
        assertTrue(p.isPaired());
        assertEquals(PairingManager.Result.NO_CODE, p.startPairing(code));
    }

    @Test
    public void entryIgnoresCaseSpacesAndDashes() {
        PairingManager p = pm();
        String code = p.generatePairingCode();
        String typed = " " + code.substring(0, 4).toLowerCase() + "-" + code.substring(4) + " ";
        assertEquals(PairingManager.Result.PAIRED, p.startPairing(typed));
    }

    @Test
    public void nullAndWrongCodesAreRefused() {
        PairingManager p = pm();
        p.generatePairingCode();
        assertEquals(PairingManager.Result.WRONG_CODE, p.startPairing(null));
        assertEquals(PairingManager.Result.WRONG_CODE, p.startPairing("nope"));
        assertFalse(p.isPaired());
    }

    @Test
    public void fiveWrongGuessesBurnTheCode() {
        PairingManager p = pm();
        String code = p.generatePairingCode();
        for (int i = 0; i < PairingManager.MAX_ATTEMPTS; i++) assertEquals(PairingManager.Result.WRONG_CODE, p.startPairing("WRONG234"));
        assertEquals(PairingManager.Result.NO_CODE, p.startPairing(code));
        assertFalse(p.isPaired());
    }

    @Test
    public void codesExpireAfterFiveMinutes() {
        PairingManager p = pm();
        String code = p.generatePairingCode();
        now += PairingManager.CODE_TTL_MS + 1;
        assertEquals(PairingManager.Result.EXPIRED, p.startPairing(code));
        assertFalse(p.isPaired());
    }

    @Test
    public void personalityIsAcceptedOnlyWhenPairedAndWithinLimits() {
        PairingManager p = pm();
        try {
            p.receivePersonality("{\"name\":\"Ava\"}");
            fail("must refuse while unpaired");
        } catch (IllegalStateException expected) {
            // ok
        }
        p.startPairing(p.generatePairingCode());
        p.receivePersonality("{\"name\":\"Ava\"}");
        assertEquals("{\"name\":\"Ava\"}", p.getPersonalityData());
        try {
            p.receivePersonality("   ");
            fail("empty data");
        } catch (IllegalArgumentException expected) {
            // ok
        }
        char[] big = new char[PairingManager.MAX_PERSONALITY_BYTES + 1];
        java.util.Arrays.fill(big, 'x');
        try {
            p.receivePersonality(new String(big));
            fail("too large");
        } catch (IllegalArgumentException expected) {
            // ok
        }
        p.unpair();
        assertFalse(p.isPaired());
        assertNull(p.getPersonalityData());
    }

    @Test
    public void generatingANewCodeEndsTheOldPairing() {
        PairingManager p = pm();
        p.startPairing(p.generatePairingCode());
        p.generatePairingCode();
        assertFalse(p.isPaired());
    }
}
