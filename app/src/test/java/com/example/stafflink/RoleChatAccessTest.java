package com.example.stafflink;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;
import java.util.Map;

public class RoleChatAccessTest {
    @Test
    public void ownerWithNoMemberRecordCanSendInRestrictedActiveChat() {
        RoleChatAccess access = new RoleChatAccess("owner", "owner", null);
        Map<String, Object> role = Map.of("permissions", Map.of("viewChat", false, "sendChat", false));

        boolean canSend = access.canSend("server", role);

        assertTrue(canSend);
    }

    @Test
    public void managerWithNoAssignmentsCanViewRestrictedActiveChat() {
        RoleChatAccess access = new RoleChatAccess("manager-id", "owner", Map.of("role", "manager"));
        Map<String, Object> role = Map.of("permissions", Map.of("viewChat", false));

        boolean canView = access.canView("server", role);

        assertTrue(canView);
    }

    @Test
    public void employeeCanSendOnlyToAssignedRole() {
        RoleChatAccess access = new RoleChatAccess("employee", "owner",
                Map.of("role", "employee", "roleIds", List.of("server")));
        Map<String, Object> role = Map.of("permissions", Map.of("viewChat", true, "sendChat", true));

        boolean canSendToAssignedRole = access.canSend("server", role);
        boolean canSendToUnassignedRole = access.canSend("cook", role);

        assertTrue(canSendToAssignedRole);
        assertFalse(canSendToUnassignedRole);
    }

    @Test
    public void employeeWithMalformedAssignmentsCannotViewChat() {
        RoleChatAccess access = new RoleChatAccess("employee", "owner", Map.of("roleIds", "server"));
        Map<String, Object> role = Map.of();

        boolean canView = access.canView("server", role);

        assertFalse(canView);
    }

    @Test
    public void missingMembershipDeniesNonOwnerAccess() {
        RoleChatAccess access = new RoleChatAccess("outsider", "owner", null);
        Map<String, Object> role = Map.of();

        boolean canView = access.canView("server", role);

        assertFalse(canView);
    }

    @Test
    public void missingUserIdDoesNotGrantManagerAccess() {
        RoleChatAccess access = new RoleChatAccess(null, "owner", Map.of("role", "manager"));
        Map<String, Object> role = Map.of();

        boolean canView = access.canView("server", role);

        assertFalse(canView);
    }
}
