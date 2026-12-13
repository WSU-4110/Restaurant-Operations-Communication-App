package com.example.stafflink;

import org.junit.Test;
import static org.junit.Assert.*;

public class TestIssue {

    private Issue.Builder createBuilder() {
        return new Issue.Builder()
                .setTitle("Broken Dishwasher")
                .setDescription("Dishwasher is not working")
                .setCategory("Equipment")
                .setCreatedBy("user123")
                .setCreatedByName("Cajoh");
    }

    @Test
    public void testCreateIssue() {
        Issue issue = createBuilder().build();

        assertEquals("Broken Dishwasher", issue.getTitle());
        assertEquals("Equipment", issue.getCategory());
    }

    @Test
    public void testDefaultStatus() {
        Issue issue = createBuilder().build();

        assertEquals("open", issue.getStatus());
        assertFalse(issue.isResolved());
    }

    @Test
    public void testInvalidStatus() {
        Issue issue = createBuilder()
                .setStatus("invalid")
                .build();

        assertEquals("open", issue.getStatus());
    }

    @Test(expected = IllegalArgumentException.class)
    public void testMissingTitle() {
        createBuilder().setTitle("").build();
    }

    @Test(expected = IllegalArgumentException.class)
    public void testMissingDescription() {
        createBuilder().setDescription("").build();
    }

    @Test(expected = IllegalArgumentException.class)
    public void testMissingCategory() {
        createBuilder().setCategory("").build();
    }

    @Test
    public void testResolvedIssue() {
        Issue issue = createBuilder()
                .setStatus("resolved")
                .setResolvedBy("manager123")
                .setResolvedByName("Manager")
                .build();

        assertTrue(issue.isResolved());
        assertEquals("manager123", issue.getResolvedBy());
    }
}