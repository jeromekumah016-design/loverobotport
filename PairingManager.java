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
        if (enteredCode.equals(robotId)) {
            isPaired = true;
            System.out.println("Successfully paired with robot: " + robotId);
            return true;
        }
        return false;
    }

    // Receive personality data from phone
    public void receivePersonality(String data
