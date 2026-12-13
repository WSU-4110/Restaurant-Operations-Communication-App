package com.example.stafflink;

public final class OrganizationLeavePolicy {

    public enum Result {
        ALLOWED,
        NOT_SIGNED_IN,
        OWNER_CANNOT_LEAVE,
        NOT_A_MEMBER
    }

    private OrganizationLeavePolicy() {
    }

    public static Result check(String uid, String ownerId, String membershipRole) {
        if (uid == null || uid.trim().isEmpty()) {
            return Result.NOT_SIGNED_IN;
        }
        if (uid.equals(ownerId) || "owner".equals(membershipRole)) {
            return Result.OWNER_CANNOT_LEAVE;
        }
        if (membershipRole == null || membershipRole.trim().isEmpty()) {
            return Result.NOT_A_MEMBER;
        }
        return Result.ALLOWED;
    }

    public static String message(Result result) {
        switch (result) {
            case NOT_SIGNED_IN:
                return "Please log in again.";
            case OWNER_CANNOT_LEAVE:
                return "Owners can't leave their own organization.";
            case NOT_A_MEMBER:
                return "You are no longer a member of this organization.";
            default:
                return "";
        }
    }
}