package com.example.stafflink;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Map;

public class AdminChatAccessTest {
    @Test
    public void adminCanViewAndSendInActiveRoleWithBothPermissionsDisabled() {
        AdminChatAccess access = new AdminChatAccess();
        Map<String, Object> role = Map.of("archived", false,
                "permissions", Map.of("viewChat", false, "sendChat", false));

        boolean canView = access.canView("server", role);
        boolean canSend = access.canSend("server", role);

        assertTrue(canView);
        assertTrue(canSend);
    }

    @Test
    public void adminCannotViewOrSendInArchivedRole() {
        AdminChatAccess access = new AdminChatAccess();
        Map<String, Object> role = Map.of("archived", true,
                "permissions", Map.of("viewChat", true, "sendChat", true));

        boolean canView = access.canView("server", role);
        boolean canSend = access.canSend("server", role);

        assertFalse(canView);
        assertFalse(canSend);
    }

    @Test
    public void adminCannotViewOrSendInMissingRole() {
        AdminChatAccess access = new AdminChatAccess();

        boolean canView = access.canView("server", null);
        boolean canSend = access.canSend("server", null);

        assertFalse(canView);
        assertFalse(canSend);
    }
}
