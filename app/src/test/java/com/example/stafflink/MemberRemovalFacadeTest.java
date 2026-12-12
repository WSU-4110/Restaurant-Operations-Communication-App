package com.example.stafflink;

import org.junit.Before;
import org.junit.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;


public class MemberRemovalFacadeTest {
    private static final String ORG_ID = "test-restaurant";
    private static final String OWNER_ID = "owner-1";
    private static final String MANAGER_ID = "manager-1";
    private static final String OTHER_MANAGER_ID = "manager-2";
    private static final String EMPLOYEE_ID = "employee-1";
    private static final String OUTSIDER_ID = "outsider-1";

    private FakePermissionService permissions;
    private FakeMembershipRepository members;
    private MemberRemovalFacade facade;

    @Before
    public void setUp() {
        permissions = new FakePermissionService();
        members = new FakeMembershipRepository();
        facade = new MemberRemovalFacade(permissions, members);

        members.add(OWNER_ID, "owner");
        members.add(MANAGER_ID, "manager");
        members.add(OTHER_MANAGER_ID, "manager");
        members.add(EMPLOYEE_ID, "employee");
    }

    @Test
    public void ownerCanRemoveEmployee() {
        Result result = remove(OWNER_ID, EMPLOYEE_ID);

        assertSuccess(result);
        assertFalse(members.exists(EMPLOYEE_ID));
        assertEquals(1, members.removeCalls);
        assertEquals(ORG_ID, members.lastRemovedOrgId);
        assertEquals(EMPLOYEE_ID, members.lastRemovedUid);
    }

    @Test
    public void ownerCanRemoveManager() {
        Result result = remove(OWNER_ID, OTHER_MANAGER_ID);

        assertSuccess(result);
        assertFalse(members.exists(OTHER_MANAGER_ID));
        assertEquals(1, members.removeCalls);
    }

    @Test
    public void managerCanRemoveEmployee() {
        Result result = remove(MANAGER_ID, EMPLOYEE_ID);

        assertSuccess(result);
        assertFalse(members.exists(EMPLOYEE_ID));
        assertEquals(1, members.removeCalls);
    }

    @Test
    public void managerCannotRemoveOtherManager() {
        Result result = remove(MANAGER_ID, OTHER_MANAGER_ID);

        assertRejected(result, SecurityException.class);
        assertTrue(members.exists(OTHER_MANAGER_ID));
        assertEquals(0, members.removeCalls);
    }

    @Test
    public void ownerCannotRemoveThemselves() {
        Result result = remove(OWNER_ID, OWNER_ID);

        assertRejected(result, SecurityException.class);
        assertTrue(members.exists(OWNER_ID));
        assertEquals(0, members.getCalls);
        assertEquals(0, members.removeCalls);
    }

    @Test
    public void managerCannotRemoveThemselves() {
        Result result = remove(MANAGER_ID, MANAGER_ID);

        assertRejected(result, SecurityException.class);
        assertTrue(members.exists(MANAGER_ID));
        assertEquals(0, members.removeCalls);
    }

    @Test
    public void managerCannotRemoveOrganizationOwner() {
        Result result = remove(MANAGER_ID, OWNER_ID);

        assertRejected(result, SecurityException.class);
        assertTrue(members.exists(OWNER_ID));
        assertEquals(0, members.removeCalls);
    }

    @Test
    public void missingMemberCannotBeRemoved() {
        Result result = remove(OWNER_ID, "former-employee");

        assertRejected(result, IllegalStateException.class);
        assertEquals(1, members.getCalls);
        assertEquals(0, members.removeCalls);
    }

    @Test
    public void managerCannotRemoveRecentlyPromotedEmployee() {
        members.add(EMPLOYEE_ID, "manager");

        Result result = remove(MANAGER_ID, EMPLOYEE_ID);

        assertRejected(result, SecurityException.class);
        assertEquals(1, members.getCalls);
        assertTrue(members.exists(EMPLOYEE_ID));
        assertEquals(0, members.removeCalls);
    }

    @Test
    public void ordinaryEmployeeCannotRemoveAnyone() {
        Result result = remove(EMPLOYEE_ID, OTHER_MANAGER_ID);

        assertRejected(result, SecurityException.class);
        assertEquals(0, members.getCalls);
        assertEquals(0, members.removeCalls);
    }

    @Test
    public void failedMembershipLookupDoesNotRemoveMember() {
        members.lookupError = new IllegalStateException("Database read failed");

        Result result = remove(OWNER_ID, EMPLOYEE_ID);

        assertRejected(result, IllegalStateException.class);
        assertEquals("Database read failed", result.error.getMessage());
        assertTrue(members.exists(EMPLOYEE_ID));
        assertEquals(0, members.removeCalls);
    }

    @Test
    public void failedRemovalIsReportedToCaller() {
        members.removalError = new IllegalStateException("Database write failed");

        Result result = remove(OWNER_ID, EMPLOYEE_ID);

        assertRejected(result, IllegalStateException.class);
        assertEquals("Database write failed", result.error.getMessage());
        assertTrue(members.exists(EMPLOYEE_ID));
        assertEquals(1, members.removeCalls);
    }

    @Test
    public void nullTargetIdIsRejectedBeforeMemberLookup() {
        Result result = remove(OWNER_ID, null);

        assertRejected(result, IllegalArgumentException.class);
        assertEquals(0, members.getCalls);
        assertEquals(0, members.removeCalls);
    }

    // Review #2: Empty and whitespace-only identifiers must never reach Firestore.
    @Test
    public void emptyTargetIdIsRejectedBeforeMemberLookup() {
        Result result = remove(OWNER_ID, "");
        assertRejected(result, IllegalArgumentException.class);
        assertEquals(0, members.getCalls);
        assertEquals(0, members.removeCalls);
    }

    @Test
    public void whitespaceTargetIdIsRejectedBeforeMemberLookup() {
        Result result = remove(OWNER_ID, "   ");
        assertRejected(result, IllegalArgumentException.class);
        assertEquals(0, members.getCalls);
        assertEquals(0, members.removeCalls);
    }

    @Test
    public void unauthorizedUserCannotRemoveAnEmployee() {
        Result result = remove(OUTSIDER_ID, EMPLOYEE_ID);

        assertRejected(result, SecurityException.class);
        assertEquals(0, members.getCalls);
        assertTrue(members.exists(EMPLOYEE_ID));
        assertEquals(0, members.removeCalls);
    }

    private Result remove(String actorId, String targetId) {
        Result result = new Result();
        facade.removeMember(ORG_ID, actorId, targetId, result);
        assertEquals("Facade must complete the callback once", 1, result.callbackCount);
        return result;
    }

    private static void assertSuccess(Result result) {
        assertNull("Successful removal should not report an error", result.error);
    }

    private static void assertRejected(Result result,
                                       Class<? extends Exception> expectedType) {
        assertNotNull("Rejected removal should return an error", result.error);
        assertTrue("Expected " + expectedType.getSimpleName() + ", got " + result.error,
                expectedType.isInstance(result.error));
    }

    private static class Result implements OperationCallback<Void> {
        int callbackCount;
        Exception error;

        @Override
        public void onComplete(Void ignored, Exception error) {
            callbackCount++;
            this.error = error;
        }
    }

    private static class FakePermissionService extends OrganizationPermissionService {
        FakePermissionService() {
            // All Firebase-dependent operations are overridden, so no Firestore is used.
            super(null);
        }

        @Override
        public void requireAdmin(String organizationId, String actorId,
                                 OperationCallback<AdminAccess> callback) {
            if (!ORG_ID.equals(organizationId)) {
                callback.onComplete(null, new SecurityException("Wrong organization"));
            } else if (OWNER_ID.equals(actorId)) {
                callback.onComplete(new AdminAccess(OWNER_ID, true), null);
            } else if (MANAGER_ID.equals(actorId) || OTHER_MANAGER_ID.equals(actorId)) {
                callback.onComplete(new AdminAccess(OWNER_ID, false), null);
            } else {
                callback.onComplete(null, new SecurityException("Not an owner or manager"));
            }
        }
    }

    private static class FakeMembershipRepository extends MembershipRepository {
        final Map<String, MemberRecord> data = new HashMap<>();
        Exception lookupError;
        Exception removalError;
        int getCalls;
        int removeCalls;
        String lastRemovedOrgId;
        String lastRemovedUid;

        FakeMembershipRepository() {
            super(null);
        }

        void add(String uid, String type) {
            data.put(uid, new MemberRecord(uid, type, Collections.emptyList(), uid));
        }

        boolean exists(String uid) {
            return data.containsKey(uid);
        }

        @Override
        public void getMember(String orgId, String uid, OperationCallback<MemberRecord> callback) {
            getCalls++;
            if (lookupError != null) {
                callback.onComplete(null, lookupError);
            } else {
                callback.onComplete(data.get(uid), null);
            }
        }

        @Override
        public void removeMembership(String orgId, String uid, OperationCallback<Void> callback) {
            removeCalls++;
            lastRemovedOrgId = orgId;
            lastRemovedUid = uid;
            if (removalError != null) {
                callback.onComplete(null, removalError);
            } else {
                data.remove(uid);
                callback.onComplete(null, null);
            }
        }
    }
}
