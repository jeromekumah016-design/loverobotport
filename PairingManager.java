package com.companionport.pairing;

import java.util.UUID;

public class PairingManager {

    private String robotId;
    private String personalityData;
    private boolean isPaired = false;

    // Generate a unique pairing code for the robot
    public String generatePairingCode() {
        robotId = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        return robotId;
    }

    // Start pairing process
    public boolean startPairing(String enteredCode) {
        if (robotId != null && robotId.equals(enteredCode)) {
            isPaired = true;
            System.out.println("Successfully paired with robot: " + robotId);
            return true;
        }
        return false;
    }

    // Receive personality data from phone
    public void receivePersonality(String data) {
        if (!isPaired) {
            throw new IllegalStateException("Pair with a robot before receiving personality data");
        }
        personalityData = data;
    }

    /** Returns the paired robot's personality data, or null when none was received. */
    public String getPersonalityData() {
        return personalityData;
    }

    /** Returns whether this manager completed a pairing successfully. */
    public boolean isPaired() {
        return isPaired;
    }

    /** Returns the generated robot identifier, or null before a code is generated. */
    public String getRobotId() {
        return robotId;
    }
}
