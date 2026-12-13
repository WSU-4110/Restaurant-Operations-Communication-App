package com.example.stafflink;
import org.junit.Test;
import static org.junit.Assert.*;
public class TestTask {

    @Test
    public void testSetTitle() {
        Task.Builder builder = new Task.Builder();
        assertSame(builder, builder.setTitle("Wash Dishes"));
        assertEquals("Wash Dishes", builder.build().getTitle());
        builder.setTitle("");
        assertEquals("", builder.build().getTitle());
        builder.setTitle(null);
        assertNull(builder.build().getTitle());
    }

    @Test
    public void testSetDescription() {
        Task.Builder builder = new Task.Builder();
        assertSame(builder, builder.setDescription("Wash all dirty dishes"));
        assertEquals("Wash all dirty dishes", builder.build().getDescription());
        builder.setDescription("");
        assertEquals("", builder.build().getDescription());
        builder.setDescription(null);
        assertNull(builder.build().getDescription());
    }

    @Test
    public void testSetPriority() {
        Task.Builder builder = new Task.Builder();
        assertSame(builder, builder.setPriority("High"));
        assertEquals("High", builder.build().getPriority());
        builder.setPriority("Medium");
        assertEquals("Medium", builder.build().getPriority());
        builder.setPriority("Low");
        assertEquals("Low", builder.build().getPriority());
        builder.setPriority("");
        assertEquals("", builder.build().getPriority());
        builder.setPriority(null);
        assertNull(builder.build().getPriority());
    }

    @Test
    public void testSetCreatedByName() {
        Task.Builder builder = new Task.Builder();
        assertSame(builder, builder.setCreatedByName("Cajoh Thomas"));
        assertEquals("Cajoh Thomas", builder.build().getCreatedByName());
        builder.setCreatedByName("");
        assertEquals("", builder.build().getCreatedByName());
        builder.setCreatedByName(null);
        assertNull(builder.build().getCreatedByName());
    }

    @Test
    public void testSetId() {
        Task.Builder builder = new Task.Builder();
        assertSame(builder, builder.setId("task123"));
        assertEquals("task123", builder.build().getId());
        builder.setId("");
        assertEquals("", builder.build().getId());
        builder.setId(null);
        assertNull(builder.build().getId());
    }

    @Test
    public void testSetStatus() {
        Task.Builder builder = new Task.Builder();
        assertEquals("open", builder.build().getStatus());
        assertSame(builder, builder.setStatus(null));
        assertEquals("open", builder.build().getStatus());
        assertSame(builder, builder.setStatus("completed"));
        assertEquals("completed", builder.build().getStatus());
        builder.setStatus(null);
        assertEquals("completed", builder.build().getStatus());
        builder.setStatus("");
        assertEquals("", builder.build().getStatus());
        builder.setStatus("open");
        assertEquals("open", builder.build().getStatus());
    }
}



