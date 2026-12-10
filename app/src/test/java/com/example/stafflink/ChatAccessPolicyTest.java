package com.example.stafflink;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

public class ChatAccessPolicyTest {
    @Test
    public void onlyExistingUnarchivedRolesAreActive() {
        Map<String, Object> legacy = Map.of();
        Map<String, Object> active = Map.of("archived", false);
        Map<String, Object> archived = Map.of("archived", true);

        boolean legacyIsActive = ChatAccessPolicy.isActive(legacy);
        boolean activeIsActive = ChatAccessPolicy.isActive(active);
        boolean archivedIsActive = ChatAccessPolicy.isActive(archived);
        boolean missingIsActive = ChatAccessPolicy.isActive(null);

        assertTrue(legacyIsActive);
        assertTrue(activeIsActive);
        assertFalse(archivedIsActive);
        assertFalse(missingIsActive);
    }

    @Test
    public void absentPermissionValuesDefaultToAllowed() {
        Map<String, Object> legacy = Map.of();
        Map<String, Object> malformed = Map.of("permissions", "legacy");
        Map<String, Object> permissions = new HashMap<>();
        permissions.put("sendChat", null);
        Map<String, Object> partial = Map.of("permissions", permissions);

        boolean missingMapAllowed = ChatAccessPolicy.permission(legacy, "viewChat");
        boolean malformedMapAllowed = ChatAccessPolicy.permission(malformed, "viewChat");
        boolean missingKeyAllowed = ChatAccessPolicy.permission(partial, "viewChat");
        boolean nullValueAllowed = ChatAccessPolicy.permission(partial, "sendChat");

        assertTrue(missingMapAllowed);
        assertTrue(malformedMapAllowed);
        assertTrue(missingKeyAllowed);
        assertTrue(nullValueAllowed);
    }

    @Test
    public void explicitPermissionRequiresBooleanTrue() {
        Map<String, Object> allowed = Map.of("permissions", Map.of("viewChat", true));
        Map<String, Object> denied = Map.of("permissions", Map.of("viewChat", false));
        Map<String, Object> malformed = Map.of("permissions", Map.of("viewChat", "true"));

        boolean booleanTrueAllowed = ChatAccessPolicy.permission(allowed, "viewChat");
        boolean booleanFalseAllowed = ChatAccessPolicy.permission(denied, "viewChat");
        boolean stringTrueAllowed = ChatAccessPolicy.permission(malformed, "viewChat");

        assertTrue(booleanTrueAllowed);
        assertFalse(booleanFalseAllowed);
        assertFalse(stringTrueAllowed);
    }
}
