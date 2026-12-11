package com.example.stafflink;

public final class InventoryIssueNotificationHelper {

    public static final String INVENTORY = "INVENTORY";
    public static final String ISSUE = "ISSUE";

    private static final long LOW_STOCK_THRESHOLD = 5;

    private InventoryIssueNotificationHelper() {
    }

    // Check whether inventory stock is low
    public static boolean isLowStock(long quantity) {
        return quantity >= 0
                && quantity <= LOW_STOCK_THRESHOLD;
    }

    // Low inventory notification
    public static String lowStockMessage(String itemName) {
        return "Low stock alert: " + itemName;
    }

    // Flagged inventory notification
    public static String flaggedInventoryMessage(String itemName) {
        return "Inventory flagged: " + itemName;
    }

    // New issue notification
    public static String issueReportedMessage(String issueTitle) {
        return "New issue reported: " + issueTitle;
    }

    // Resolved issue notification
    public static String issueResolvedMessage(String issueTitle) {
        return "Issue resolved: " + issueTitle;
    }
}
