package com.example.stafflink;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class AssignedRoleChatAccessTest {
    @Test
    public void assignedEmployeeCanSendInLegacyRole() {
        AssignedRoleChatAccess access = new AssignedRoleChatAccess(List.of("server"));
        Map<String, Object> role = Map.of();

        boolean canView = access.canView("server", role);
        boolean canSend = access.canSend("server", role);

        assertTrue(canView);
        assertTrue(canSend);
    }

    @Test
    public void assignedEmployeeCanViewReadOnlyChat() {
        AssignedRoleChatAccess access = new AssignedRoleChatAccess(List.of("server"));
        Map<String, Object> role = Map.of("permissions", Map.of("viewChat", true, "sendChat", false));

        boolean canView = access.canView("server", role);
        boolean canSend = access.canSend("server", role);

        assertTrue(canView);
        assertFalse(canSend);
    }

    @Test
    public void sendPermissionDoesNotOverrideDeniedViewPermission() {
        AssignedRoleChatAccess access = new AssignedRoleChatAccess(List.of("server"));
        Map<String, Object> role = Map.of("permissions", Map.of("viewChat", false, "sendChat", true));

        boolean canView = access.canView("server", role);
        boolean canSend = access.canSend("server", role);

        assertFalse(canView);
        assertFalse(canSend);
    }

    @Test
    public void assignedEmployeeCannotOpenArchivedChat() {
        AssignedRoleChatAccess access = new AssignedRoleChatAccess(List.of("server"));
        Map<String, Object> role = Map.of("archived", true,
                "permissions", Map.of("viewChat", true, "sendChat", true));

        boolean canView = access.canView("server", role);
        boolean canSend = access.canSend("server", role);

        assertFalse(canView);
        assertFalse(canSend);
    }

    @Test
    public void missingAssignmentsDenyAccess() {
        AssignedRoleChatAccess access = new AssignedRoleChatAccess(null);
        Map<String, Object> role = Map.of();

        boolean canView = access.canView("server", role);
        boolean canSend = access.canSend("server", role);

        assertFalse(canView);
        assertFalse(canSend);
    }

    @Test
    public void laterChangesToCallerListDoNotChangeAccess() {
        List<String> assignments = new ArrayList<>(List.of("server"));
        AssignedRoleChatAccess access = new AssignedRoleChatAccess(assignments);
        Map<String, Object> role = Map.of();

        assignments.set(0, "cook");
        boolean canViewServerChat = access.canView("server", role);
        boolean canViewCookChat = access.canView("cook", role);

        assertTrue(canViewServerChat);
        assertFalse(canViewCookChat);
    }
}
