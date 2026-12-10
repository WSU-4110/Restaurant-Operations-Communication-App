package com.example.stafflink;

public class MemberRemovalFacade {
    private final OrganizationPermissionService permissions;
    private final MembershipRepository members;

    public MemberRemovalFacade(OrganizationPermissionService permissions,
                               MembershipRepository members) {
        this.permissions = permissions;
        this.members = members;
    }

    public void removeMember(String orgId, String actorId, String targetUid,
                             OperationCallback<Void> callback) {
        permissions.requireAdmin(orgId, actorId, (admin, authError) -> {
            if (authError != null) {
                callback.onComplete(null, authError);
                return;
            }
            if (targetUid == null || targetUid.equals(actorId)
                    || targetUid.equals(admin.ownerId)) {
                callback.onComplete(null, new SecurityException(
                        "You cannot remove yourself or the organization owner"));
                return;
            }
            // Re-read the target's current membership from the server, so a recently
            // promoted manager is not accidentally removed by a stale manager UI.
            members.getMember(orgId, targetUid, (target, memberError) -> {
                if (memberError != null) {
                    callback.onComplete(null, memberError);
                } else if (target == null) {
                    callback.onComplete(null, new IllegalStateException("Member is already removed"));
                } else if ("owner".equals(target.membershipType)
                        || (!admin.isOwner && !"employee".equals(target.membershipType))) {
                    callback.onComplete(null, new SecurityException(
                            "You do not have permission to remove this member"));
                } else {
                    members.removeMembership(orgId, targetUid, callback);
                }
            });
        });
    }
}
