package com.example.stafflink;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class TaskListActivityTest {

    private static final long HOUR = 60L * 60 * 1000;
    private static final long NOW = 1794578700000L;

    private Locale originalLocale;
    private TimeZone originalTimeZone;

    @Before
    public void setUp() {
        originalLocale = Locale.getDefault();
        originalTimeZone = TimeZone.getDefault();
        Locale.setDefault(Locale.US);
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
    }

    @After
    public void tearDown() {
        Locale.setDefault(originalLocale);
        TimeZone.setDefault(originalTimeZone);
    }

    private static Task openTask(String title, String priority, Long createdAt) {
        return new Task.Builder()
                .setTitle(title)
                .setPriority(priority)
                .setCreatedAt(createdAt == null ? null : new Date(createdAt))
                .build();
    }

    private static Task completedTask(String title, Long completedAt) {
        return new Task.Builder()
                .setTitle(title)
                .setPriority("Medium")
                .setStatus("completed")
                .setCompletedAt(completedAt == null ? null : new Date(completedAt))
                .build();
    }

    private static List<String> titles(List<Task> tasks) {
        List<String> result = new ArrayList<>();
        for (Task task : tasks) {
            result.add(task.getTitle());
        }
        return result;
    }

    @Test
    public void testNameOrMember() {
        assertEquals("John Smith", TaskListActivity.nameOrMember("John Smith"));
        assertEquals(" Mark ", TaskListActivity.nameOrMember(" Mark "));
        assertEquals("Member", TaskListActivity.nameOrMember(null));
        assertEquals("Member", TaskListActivity.nameOrMember(""));
        assertEquals("Member", TaskListActivity.nameOrMember("   "));
        assertEquals("Member", TaskListActivity.nameOrMember("\t\n"));
    }

    @Test
    public void testFormatDate() {
        assertEquals("...", TaskListActivity.formatDate(null));
        assertEquals("Nov 13, 2:05 PM",
                normalizeSpaces(TaskListActivity.formatDate(new Date(NOW))));
        assertEquals("Mar 4, 9:30 AM",
                normalizeSpaces(TaskListActivity.formatDate(new Date(1772616600000L))));
        assertEquals("Jan 1, 12:00 AM",
                normalizeSpaces(TaskListActivity.formatDate(new Date(0L))));
    }

    private static String normalizeSpaces(String text) {
        return text.replace(' ', ' ').replace(' ', ' ');
    }

    @Test
    public void testIsCompletedVisible() {
        assertTrue(TaskListActivity.isCompletedVisible(completedTask("A", NOW), NOW));
        assertTrue(TaskListActivity.isCompletedVisible(completedTask("B", NOW - HOUR), NOW));
        assertTrue(TaskListActivity.isCompletedVisible(
                completedTask("C", NOW - 24 * HOUR + 1), NOW));
        assertFalse(TaskListActivity.isCompletedVisible(
                completedTask("D", NOW - 24 * HOUR), NOW));
        assertFalse(TaskListActivity.isCompletedVisible(
                completedTask("E", NOW - 25 * HOUR), NOW));
        assertFalse(TaskListActivity.isCompletedVisible(completedTask("F", null), NOW));

        Task openWithDate = new Task.Builder()
                .setTitle("G")
                .setCompletedAt(new Date(NOW - HOUR))
                .build();
        assertFalse(TaskListActivity.isCompletedVisible(openWithDate, NOW));
    }

    @Test
    public void testCompareOpenTasks() {
        Task high = openTask("High", "High", NOW);
        Task medium = openTask("Medium", "Medium", NOW);
        Task low = openTask("Low", "Low", NOW);

        assertTrue(TaskListActivity.compareOpenTasks(high, medium) < 0);
        assertTrue(TaskListActivity.compareOpenTasks(medium, low) < 0);
        assertTrue(TaskListActivity.compareOpenTasks(low, high) > 0);

        Task newer = openTask("Newer", "High", NOW);
        Task older = openTask("Older", "High", NOW - HOUR);
        assertTrue(TaskListActivity.compareOpenTasks(newer, older) < 0);
        assertTrue(TaskListActivity.compareOpenTasks(older, newer) > 0);

        Task noDate = openTask("No date", "High", null);
        assertTrue(TaskListActivity.compareOpenTasks(noDate, newer) < 0);

        Task unknown = openTask("Unknown", "Urgent", NOW);
        Task missing = openTask("Missing", null, NOW);
        assertEquals(0, TaskListActivity.compareOpenTasks(unknown, low));
        assertEquals(0, TaskListActivity.compareOpenTasks(missing, low));
        assertEquals(0, TaskListActivity.compareOpenTasks(high, openTask("Same", "High", NOW)));
    }

    @Test
    public void testOpenTasksInOrder() {
        List<Task> tasks = Arrays.asList(
                openTask("Low old", "Low", NOW - 2 * HOUR),
                completedTask("Done", NOW - HOUR),
                openTask("High old", "High", NOW - 3 * HOUR),
                openTask("Medium", "Medium", NOW),
                openTask("High new", "High", NOW - HOUR),
                openTask("Low new", "Low", NOW));
        List<String> before = titles(tasks);

        List<Task> result = TaskListActivity.openTasksInOrder(tasks);

        assertEquals(Arrays.asList("High new", "High old", "Medium", "Low new", "Low old"),
                titles(result));
        assertEquals(before, titles(tasks));
        assertTrue(TaskListActivity.openTasksInOrder(Collections.emptyList()).isEmpty());
        assertTrue(TaskListActivity.openTasksInOrder(
                Collections.singletonList(completedTask("Only done", NOW))).isEmpty());
    }

    @Test
    public void testVisibleCompletedTasks() {
        List<Task> tasks = Arrays.asList(
                completedTask("Two hours ago", NOW - 2 * HOUR),
                openTask("Open", "High", NOW),
                completedTask("Yesterday", NOW - 30 * HOUR),
                completedTask("Just now", NOW),
                completedTask("No date", null),
                completedTask("Ten hours ago", NOW - 10 * HOUR));

        List<Task> result = TaskListActivity.visibleCompletedTasks(tasks, NOW);

        assertEquals(Arrays.asList("Just now", "Two hours ago", "Ten hours ago"),
                titles(result));
        assertTrue(TaskListActivity.visibleCompletedTasks(Collections.emptyList(), NOW).isEmpty());
        assertTrue(TaskListActivity.visibleCompletedTasks(
                Collections.singletonList(openTask("Open only", "Low", NOW)), NOW).isEmpty());
    }
}
