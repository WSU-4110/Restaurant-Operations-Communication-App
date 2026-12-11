package com.example.stafflink;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;

public class OrganizationPermissionService {
    public static class AdminAccess {
        public final String ownerId;
        public final boolean isOwner;

        AdminAccess(String ownerId, boolean isOwner) {
            this.ownerId = ownerId;
            this.isOwner = isOwner;
        }
    }

    private final FirebaseFirestore db;

    public OrganizationPermissionService(FirebaseFirestore db) {
        this.db = db;
    }

    public void requireAdmin(String organizationId, String actorId,
                             OperationCallback<AdminAccess> callback) {
        FirebaseUser signedIn = FirebaseAuth.getInstance().getCurrentUser();
        if (organizationId == null || organizationId.trim().isEmpty()
                || signedIn == null || actorId == null
                || !actorId.equals(signedIn.getUid())) {
            callback.onComplete(null, new SecurityException("Missing or invalid login/organization"));
            return;
        }

        db.collection("organizations").document(organizationId)
                .get(Source.SERVER)
                .addOnSuccessListener(org -> {
                    if (!org.exists()) {
                        callback.onComplete(null, new IllegalStateException("Organization not found"));
                        return;
                    }
                    String ownerId = org.getString("ownerId");
                    if (ownerId == null || ownerId.trim().isEmpty()) {
                        callback.onComplete(null,
                                new IllegalStateException("Organization has no valid owner"));
                        return;
                    }
                    if (actorId.equals(ownerId)) {
                        callback.onComplete(new AdminAccess(ownerId, true), null);
                        return;
                    }
                    db.collection("organizations").document(organizationId)
                            .collection("members").document(actorId)
                            .get(Source.SERVER)
                            .addOnSuccessListener(member -> {
                                if (member.exists() && "manager".equals(member.getString("role"))) {
                                    callback.onComplete(new AdminAccess(ownerId, false), null);
                                } else {
                                    callback.onComplete(null, new SecurityException(
                                            "Only organization owners and managers can manage members and roles"));
                                }
                            })
                            .addOnFailureListener(error -> callback.onComplete(null, error));
                })
                .addOnFailureListener(error -> callback.onComplete(null, error));
    }
}
