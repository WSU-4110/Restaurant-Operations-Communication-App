package com.example.stafflink;

import org.junit.Test;

import static org.junit.Assert.*;

public class InventoryIssueNotificationHelperTest {

    @Test
    public void testZeroStock() {
        assertTrue(
                InventoryIssueNotificationHelper.isLowStock(0));
    }

    @Test
    public void testLowStock() {
        assertTrue(
                InventoryIssueNotificationHelper.isLowStock(3));
    }

    @Test
    public void testLowStockBoundary() {
        assertTrue(
                InventoryIssueNotificationHelper.isLowStock(5));
    }

    @Test
    public void testAboveThreshold() {
        assertFalse(
                InventoryIssueNotificationHelper.isLowStock(6));
    }

    @Test
    public void testNegativeQuantity() {
        assertFalse(
                InventoryIssueNotificationHelper.isLowStock(-1));
    }

    @Test
    public void testLowStockMessage() {
        assertEquals(
                "Low stock alert: Chicken",
                InventoryIssueNotificationHelper
                        .lowStockMessage("Chicken"));
    }

    @Test
    public void testIssueReportedMessage() {
        assertEquals(
                "New issue reported: Broken refrigerator",
                InventoryIssueNotificationHelper
                        .issueReportedMessage("Broken refrigerator"));
    }

    @Test
    public void testIssueResolvedMessage() {
        assertEquals(
                "Issue resolved: Broken refrigerator",
                InventoryIssueNotificationHelper
                        .issueResolvedMessage("Broken refrigerator"));
    }
}

