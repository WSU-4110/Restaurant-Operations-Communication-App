package com.example.stafflink;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

public class RoleManagementFacadeValidationTest {
    private static MembershipRepository.MemberRecord member(List<String> ids) {
        return new MembershipRepository.MemberRecord("member-1", "employee", ids, "Employee");
    }

    private static RoleRepository.RoleRecord active(String id) {
        return new RoleRepository.RoleRecord(id, id, true, true, false);
    }

    @Test
    public void preservesArchivedAssignmentsAndDeDuplicatesSelectedRoles() {
        List<String> selected = RoleManagementFacade.validatedAssignments(
                member(Arrays.asList("archived-1", "active-1")),
                Arrays.asList(active("active-1"), active("active-2")),
                Arrays.asList("active-2", "active-2"));
        assertEquals(Arrays.asList("archived-1", "active-2"), selected);
    }

    @Test
    public void rejectsInactiveSelectedRole() {
        try {
            RoleManagementFacade.validatedAssignments(
                    member(Collections.emptyList()),
                    Collections.singletonList(active("active-1")),
                    Collections.singletonList("retired"));
            fail("An unrecognized role should be rejected");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("Role list changed"));
        }
    }

    @Test
    public void rejectsMoreThanTwentyRoles() {
        List<String> archived = new ArrayList<>();
        for (int i = 0; i < 21; i++) archived.add("archived-" + i);
        try {
            RoleManagementFacade.validatedAssignments(member(archived),
                    Collections.emptyList(), Collections.emptyList());
            fail("The 20-role limit should be enforced");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("at most 20"));
        }
    }

    @Test
    public void archiveRejectsNullRoleIdBeforeAnyDatabaseCall() {
        RoleManagementFacade facade = new RoleManagementFacade(null, null, null);
        final int[] callbacks = {0};
        facade.archiveRole("org", "admin", null, (result, error) -> {
            callbacks[0]++;
            assertTrue(error instanceof IllegalArgumentException);
        });
        assertEquals(1, callbacks[0]);
    }

    @Test
    public void archiveRejectsBlankRoleIdBeforeAnyDatabaseCall() {
        RoleManagementFacade facade = new RoleManagementFacade(null, null, null);
        final int[] callbacks = {0};
        facade.archiveRole("org", "admin", "  ", (result, error) -> {
            callbacks[0]++;
            assertTrue(error instanceof IllegalArgumentException);
        });
        assertEquals(1, callbacks[0]);
    }
}
