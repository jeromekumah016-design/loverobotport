package com.companionport.pairing;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.nio.charset.StandardCharsets;

/**
 * Pairs a phone with a robot using a short one-time code shown on the robot.
 *
 * The committed version was cut off mid-method and did not compile. It also used the
 * first 8 characters of a UUID as the code, threw NullPointerException when a code was
 * entered before one existed, allowed unlimited guesses, and never expired.
 *
 * Now: 8 characters from a 31-symbol alphabet with no look-alikes (0/O, 1/I/L) drawn with
 * SecureRandom (~39 bits), 5 attempts, a 5-minute lifetime, constant-time comparison, and
 * case/space-insensitive entry. A code is single-use: pairing consumes it.
 */
public class PairingManager {

    public static final int CODE_LENGTH = 8;
    public static final int MAX_ATTEMPTS = 5;
    public static final long CODE_TTL_MS = 5 * 60 * 1000L;
    public static final int MAX_PERSONALITY_BYTES = 1_000_000;
    static final String ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ";

    public interface Clock {
        long nowMs();
    }

    private final SecureRandom random;
    private final Clock clock;

    private String code;
    private long issuedAtMs;
    private int attempts;
    private boolean paired;
    private String personalityData;

    public PairingManager() {
        this(new SecureRandom(), System::currentTimeMillis);
    }

    PairingManager(SecureRandom random, Clock clock) {
        this.random = random;
        this.clock = clock;
    }

    /** Generate a fresh code (shown on the robot). Resets attempts and any earlier pairing. */
    public synchronized String generatePairingCode() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        code = sb.toString();
        issuedAtMs = clock.nowMs();
        attempts = 0;
        paired = false;
        personalityData = null;
        return code;
    }

    public enum Result { PAIRED, WRONG_CODE, NO_CODE, EXPIRED, LOCKED }

    /** Check a code typed on the phone. */
    public synchronized Result startPairing(String enteredCode) {
        if (code == null) return Result.NO_CODE;
        if (clock.nowMs() - issuedAtMs > CODE_TTL_MS) {
            code = null;
            return Result.EXPIRED;
        }
        if (attempts >= MAX_ATTEMPTS) {
            code = null;
            return Result.LOCKED;
        }
        attempts++;
        String normalized = enteredCode == null ? "" : enteredCode.replaceAll("[\\s-]", "").toUpperCase();
        boolean match = MessageDigest.isEqual(
                normalized.getBytes(StandardCharsets.US_ASCII), code.getBytes(StandardCharsets.US_ASCII));
        if (!match) {
            if (attempts >= MAX_ATTEMPTS) code = null;
            return Result.WRONG_CODE;
        }
        paired = true;
        code = null; // single use
        return Result.PAIRED;
    }

    public synchronized boolean isPaired() {
        return paired;
    }

    /** Accept personality data from the paired phone only. */
    public synchronized void receivePersonality(String data) {
        if (!paired) throw new IllegalStateException("not paired");
        if (data == null || data.trim().isEmpty()) throw new IllegalArgumentException("personality data is empty");
        if (data.getBytes(StandardCharsets.UTF_8).length > MAX_PERSONALITY_BYTES) {
            throw new IllegalArgumentException("personality data is larger than " + MAX_PERSONALITY_BYTES + " bytes");
        }
        personalityData = data;
    }

    public synchronized String getPersonalityData() {
        return personalityData;
    }

    public synchronized void unpair() {
        paired = false;
        personalityData = null;
        code = null;
    }
}
