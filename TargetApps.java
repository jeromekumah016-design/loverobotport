package com.companionport.extractor;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The only apps whose screens the service may read or scroll.
 *
 * Android delivers events only for these packages (info.packageNames), but
 * getRootInActiveWindow() returns whatever window is active NOW. After the user leaves a
 * companion app the periodic task kept running, so it read and auto-scrolled the next app
 * (banking, email, anything). Every read and every scroll must first pass
 * {@link #isTarget(CharSequence)} on the window's own package.
 */
public final class TargetApps {

    /** Package names are best-effort and must be confirmed against the real apps. */
    public static final String[] PACKAGES = {
            "com.characterai.app",   // Character.AI
            "ai.replika.app",        // Replika
            "com.soulapp.android",   // Soulmate / Soul
            "com.animaapp",          // Anima
            "com.paradot",           // Paradot
    };

    private static final Set<String> SET = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(PACKAGES)));

    private TargetApps() {}

    public static boolean isTarget(CharSequence packageName) {
        return packageName != null && SET.contains(packageName.toString());
    }
}
