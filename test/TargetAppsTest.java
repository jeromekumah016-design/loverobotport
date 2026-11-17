package com.companionport.extractor;

import static org.junit.Assert.*;

import org.junit.Test;

public class TargetAppsTest {
    @Test
    public void onlyListedCompanionAppsAreTargets() {
        assertTrue(TargetApps.isTarget("ai.replika.app"));
        assertTrue(TargetApps.isTarget("com.characterai.app"));
        assertFalse(TargetApps.isTarget("com.chase.sig.android"));
        assertFalse(TargetApps.isTarget("com.google.android.gm"));
        assertFalse(TargetApps.isTarget("ai.replika.app.evil"));
        assertFalse(TargetApps.isTarget(""));
        assertFalse(TargetApps.isTarget(null));
    }

    @Test
    public void theServiceSubscribesToExactlyTheTargetList() {
        assertEquals(5, TargetApps.PACKAGES.length);
        for (String p : TargetApps.PACKAGES) assertTrue(p, TargetApps.isTarget(p));
    }
}
