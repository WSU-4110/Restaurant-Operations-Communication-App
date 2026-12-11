package com.example.stafflink;

import org.junit.Test;
import static org.junit.Assert.*;

public class MembershipRepositoryValidationTest {
    private final MembershipRepository repo = new MembershipRepository(null);

    @Test
    public void getMemberRejectsNullId() {
        final int[] calls = {0};
        repo.getMember("test-org", null, (result, error) -> {
            calls[0]++;
            assertTrue(error instanceof IllegalArgumentException);
        });
        assertEquals(1, calls[0]);
    }

    @Test
    public void getMemberRejectsBlankId() {
        final int[] calls = {0};
        repo.getMember("test-org", "  ", (result, error) -> {
            calls[0]++;
            assertTrue(error instanceof IllegalArgumentException);
        });
        assertEquals(1, calls[0]);
    }

    @Test
    public void removeMembershipRejectsBlankId() {
        final int[] calls = {0};
        repo.removeMembership("test-org", "", (result, error) -> {
            calls[0]++;
            assertTrue(error instanceof IllegalArgumentException);
        });
        assertEquals(1, calls[0]);
    }
}
