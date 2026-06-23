package com.companionport.extractor;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * ChatExtractorService
 *
 * An AccessibilityService that monitors AI companion chat applications
 * (Character.AI, Replika, etc.), automatically scrolls through conversations,
 * extracts messages (sender, text, timestamp), and stores them in memory.
 *
 * Modern Android practices used:
 * - Proper node recycling to prevent memory leaks
 * - Structured logging with TAG
 * - Try-catch error handling at every critical path
 * - Handler for periodic extraction/scrolling
 * - Clean separation of concerns
 *
 * NOTE: This service requires the user to grant Accessibility permission.
 * Target package names must be declared in the service info and in AndroidManifest.xml.
 */
public class ChatExtractorService extends AccessibilityService {

    private static final String TAG = "ChatExtractorService";

    // ============================================================
    // CONFIGURATION - Add/remove target AI companion apps here
    // ============================================================
    private static final String[] TARGET_PACKAGES = {
            "com.characterai.app",           // Character.AI
            "ai.replika.app",                // Replika
            "com.soulapp.android",           // Soulmate / Soul
            "com.animaapp",                  // Anima
            "com.paradot",                   // Paradot
            // Add more companion app package names as needed
    };

    // ============================================================
    // DATA STORAGE
    // ============================================================
    private final List<Map<String, String>> extractedMessages = new ArrayList<>();
    private String currentForegroundPackage = null;

    // Periodic extraction handler (runs every 3 seconds while app is foreground)
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable extractionRunnable;
    private boolean isExtracting = false;

    // ============================================================
    // SERVICE LIFECYCLE
    // ============================================================

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        Log.i(TAG, "ChatExtractorService connected and initialized");

        try {
            AccessibilityServiceInfo info = new AccessibilityServiceInfo();

            // Listen for window changes, content updates, and scrolls
            info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                    | AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                    | AccessibilityEvent.TYPE_VIEW_SCROLLED;

            info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC;
            info.flags = AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
                    | AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
                    | AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS;

            info.packageNames = TARGET_PACKAGES;

            setServiceInfo(info);

            Log.d(TAG, "ServiceInfo configured for " + TARGET_PACKAGES.length + " target apps");

        } catch (Exception e) {
            Log.e(TAG, "Failed to configure AccessibilityServiceInfo", e);
        }
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getPackageName() == null) {
            return;
        }

        final String packageName = event.getPackageName().toString();

        try {
            if (!isTargetPackage(packageName)) {
                return;
            }

            int eventType = event.getEventType();

            switch (eventType) {
                case AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED:
                    handleAppForeground(packageName);
                    break;

                case AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED:
                case AccessibilityEvent.TYPE_VIEW_SCROLLED:
                    if (packageName.equals(currentForegroundPackage)) {
                        // Trigger extraction on content/scroll updates
                        scheduleExtraction();
                    }
                    break;

                default:
                    break;
            }
        } catch (Exception e) {
            Log.e(TAG, "Error processing accessibility event for " + packageName, e);
        }
    }

    @Override
    public void onInterrupt() {
        Log.w(TAG, "Service interrupted by system");
        stopPeriodicExtraction();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        stopPeriodicExtraction();
        Log.i(TAG, "ChatExtractorService destroyed");
    }

    // ============================================================
    // FOREGROUND APP HANDLING
    // ============================================================

    private void handleAppForeground(String packageName) {
        if (!packageName.equals(currentForegroundPackage)) {
            currentForegroundPackage = packageName;
            Log.i(TAG, "Target app brought to foreground: " + packageName);

            // Clear previous messages when switching apps (optional)
            // extractedMessages.clear();

            // Start periodic extraction + auto-scroll
            startPeriodicExtraction();
        }
    }

    private boolean isTargetPackage(String packageName) {
        for (String target : TARGET_PACKAGES) {
            if (target.equals(packageName)) {
                return true;
            }
        }
        return false;
    }

    // ============================================================
    // PERIODIC EXTRACTION & SCROLLING
    // ============================================================

    private void startPeriodicExtraction() {
        if (isExtracting) return;

        isExtracting = true;
        extractionRunnable = new Runnable() {
            @Override
            public void run() {
                try {
                    if (currentForegroundPackage != null) {
                        extractChatMessages();
                        autoScrollIfPossible();
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error during periodic extraction", e);
                }

                // Schedule next run in 3 seconds
                if (isExtracting) {
                    handler.postDelayed(this, 3000);
                }
            }
        };

        handler.post(extractionRunnable);
        Log.d(TAG, "Periodic extraction started");
    }

    private void stopPeriodicExtraction() {
        isExtracting = false;
        if (extractionRunnable != null) {
            handler.removeCallbacks(extractionRunnable);
        }
        Log.d(TAG, "Periodic extraction stopped");
    }

    private void scheduleExtraction() {
        handler.postDelayed(() -> {
            if (currentForegroundPackage != null) {
                extractChatMessages();
            }
        }, 500); // Small debounce
    }

    // ============================================================
    // CORE EXTRACTION LOGIC
    // ============================================================

    private void extractChatMessages() {
        AccessibilityNodeInfo rootNode = null;

        try {
            rootNode = getRootInActiveWindow();
            if (rootNode == null) {
                Log.w(TAG, "Root node is null - cannot extract");
                return;
            }

            // Strategy 1: Try known view IDs for popular apps
            boolean found = tryAppSpecificExtraction(rootNode);

            // Strategy 2: Generic tree traversal fallback
            if (!found) {
                findMessagesInNode(rootNode);
            }

        } catch (Exception e) {
            Log.e(TAG, "Critical error during message extraction", e);
        } finally {
            if (rootNode != null) {
                rootNode.recycle();
            }
        }
    }

    /**
     * App-specific extraction using known resource IDs.
     * Customize these IDs by inspecting each app with Layout Inspector or uiautomator.
     */
    private boolean tryAppSpecificExtraction(AccessibilityNodeInfo root) {
        String pkg = currentForegroundPackage;

        // Character.AI example IDs (update as app changes)
        if ("com.characterai.app".equals(pkg)) {
            List<AccessibilityNodeInfo> containers = root.findAccessibilityNodeInfosByViewId(
                    "com.characterai.app:id/message_list");
            if (!containers.isEmpty()) {
                for (AccessibilityNodeInfo container : containers) {
                    findMessagesInNode(container);
                    container.recycle();
                }
                return true;
            }
        }

        // Replika example
        if ("ai.replika.app".equals(pkg)) {
            List<AccessibilityNodeInfo> containers = root.findAccessibilityNodeInfosByViewId(
                    "ai.replika.app:id/chat_recycler_view");
            if (!containers.isEmpty()) {
                for (AccessibilityNodeInfo container : containers) {
                    findMessagesInNode(container);
                    container.recycle();
                }
                return true;
            }
        }

        return false;
    }

    /**
     * Recursively traverses the accessibility tree looking for message-like nodes.
     */
    private void findMessagesInNode(AccessibilityNodeInfo node) {
        if (node == null) return;

        try {
            // Heuristic: Nodes with visible text that are not too short
            CharSequence text = node.getText();
            if (text != null && text.length() > 1) {

                // Skip obvious non-message text (buttons, headers, etc.)
                String textStr = text.toString().trim();
                if (isLikelyMessage(textStr)) {

                    String sender = determineSender(node);
                    String timestamp = extractTimestamp(node);

                    Map<String, String> message = new HashMap<>();
                    message.put("sender", sender);
                    message.put("text", textStr);
                    message.put("timestamp", timestamp != null ? timestamp : getCurrentTime());
                    message.put("package", currentForegroundPackage != null ? currentForegroundPackage : "unknown");
                    message.put("extracted_at", getCurrentTime());

                    if (!isDuplicate(message)) {
                        extractedMessages.add(message);
                        Log.d(TAG, "New message extracted [" + sender + "]: " + truncate(textStr, 60));
                    }
                }
            }

            // Recurse into children
            for (int i = 0; i < node.getChildCount(); i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) {
                    findMessagesInNode(child);
                    child.recycle(); // Important: recycle after processing
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error while traversing node", e);
        }
    }

    private boolean isLikelyMessage(String text) {
        // Filter out common UI noise
        if (text.length() < 2) return false;
        if (text.matches("^[0-9:]+( AM| PM)?$")) return false; // pure timestamps
        if (text.equalsIgnoreCase("send") || text.equalsIgnoreCase("type a message")) return false;
        return true;
    }

    /**
     * Determines sender using multiple heuristics.
     * Customize per app using node bounds, contentDescription, or parent structure.
     */
    private String determineSender(AccessibilityNodeInfo node) {
        try {
            // 1. Content description often contains role info
            CharSequence desc = node.getContentDescription();
            if (desc != null) {
                String d = desc.toString().toLowerCase();
                if (d.contains("user") || d.contains("you")) return "User";
                if (d.contains("ai") || d.contains("character") || d.contains("bot")) return "AI";
            }

            // 2. Check view ID hints
            String viewId = node.getViewIdResourceName();
            if (viewId != null) {
                if (viewId.toLowerCase().contains("user")) return "User";
                if (viewId.toLowerCase().contains("bot") || viewId.toLowerCase().contains("ai")) return "AI";
            }

            // 3. Positional heuristic (right-aligned = user on most chat UIs)
            // This requires getting bounds - simplified here
            // For production, use node.getBoundsInScreen() and compare to screen width

            // Default fallback
            return "AI"; // Most companion apps are AI-heavy

        } catch (Exception e) {
            return "Unknown";
        }
    }

    private String extractTimestamp(AccessibilityNodeInfo node) {
        // Placeholder - implement by looking at sibling nodes or contentDescription
        // Example: search nearby nodes for time patterns like "2:45 PM"
        return null;
    }

    private boolean isDuplicate(Map<String, String> newMsg) {
        String newText = newMsg.get("text");
        String newSender = newMsg.get("sender");

        for (Map<String, String> existing : extractedMessages) {
            if (existing.get("text").equals(newText) && existing.get("sender").equals(newSender)) {
                return true;
            }
        }
        return false;
    }

    // ============================================================
    // AUTO-SCROLLING
    // ============================================================

    private void autoScrollIfPossible() {
        AccessibilityNodeInfo root = null;
        try {
            root = getRootInActiveWindow();
            if (root == null) return;

            AccessibilityNodeInfo scrollable = findFirstScrollableNode(root);
            if (scrollable != null) {
                boolean scrolled = scrollable.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);
                if (scrolled) {
                    Log.d(TAG, "Auto-scrolled chat");
                }
                scrollable.recycle();
            }
        } catch (Exception e) {
            Log.e(TAG, "Auto-scroll failed", e);
        } finally {
            if (root != null) root.recycle();
        }
    }

    private AccessibilityNodeInfo findFirstScrollableNode(AccessibilityNodeInfo node) {
        if (node == null) return null;
        if (node.isScrollable()) return node;

        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                AccessibilityNodeInfo result = findFirstScrollableNode(child);
                if (result != null) {
                    return result;
                }
                child.recycle();
            }
        }
        return null;
    }

    // ============================================================
    // PUBLIC API
    // ============================================================

    /**
     * Returns a copy of all extracted messages.
     */
    public List<Map<String, String>> getExtractedMessages() {
        return new ArrayList<>(extractedMessages);
    }

    /**
     * Clears the in-memory message store.
     */
    public void clearMessages() {
        extractedMessages.clear();
        Log.i(TAG, "Message store cleared");
    }

    // ============================================================
    // UTILITIES
    // ============================================================

    private String getCurrentTime() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date());
    }

    private String truncate(String text, int maxLength) {
        if (text.length() <= maxLength) return text;
        return text.substring(0, maxLength - 3) + "...";
    }
}
