package com.example.stafflink;

import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MembershipRepository {
    public static class MemberRecord {
        public final String uid;
        public final String membershipType;
        public final List<String> roleIds;
        public final String displayName;

        MemberRecord(String uid, String membershipType, List<String> roleIds, String displayName) {
            this.uid = uid;
            this.membershipType = membershipType;
            this.roleIds = roleIds;
            this.displayName = displayName;
        }
    }

    private final FirebaseFirestore db;

    public MembershipRepository(FirebaseFirestore db) {
        this.db = db;
    }

    private CollectionReference membersRef(String orgId) {
        return db.collection("organizations").document(orgId).collection("members");
    }

    private static MemberRecord fromDocument(DocumentSnapshot doc) {
        List<String> ids = new ArrayList<>();
        Object raw = doc.get("roleIds");
        if (raw instanceof List<?>) {
            for (Object id : (List<?>) raw) {
                if (id instanceof String) ids.add((String) id);
            }
        }
        String name = doc.getString("displayName");
        if (name == null || name.trim().isEmpty()) {
            String id = doc.getId();
            name = "Member " + id.substring(0, Math.min(id.length(), 8));
        }
        return new MemberRecord(doc.getId(), doc.getString("role"), ids, name);
    }

    public void listMembers(String orgId, OperationCallback<List<MemberRecord>> callback) {
        membersRef(orgId).get(Source.SERVER)
                .addOnSuccessListener(snapshot -> {
                    List<MemberRecord> items = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        items.add(fromDocument(doc));
                    }
                    Collections.sort(items, (a, b) -> a.displayName.compareToIgnoreCase(b.displayName));
                    callback.onComplete(items, null);
                })
                .addOnFailureListener(error -> callback.onComplete(null, error));
    }

    public void getMember(String orgId, String uid, OperationCallback<MemberRecord> callback) {
        if (uid == null || uid.trim().isEmpty()) {
            callback.onComplete(null, new IllegalArgumentException("Missing member ID"));
            return;
        }
        membersRef(orgId).document(uid).get(Source.SERVER)
                .addOnSuccessListener(doc -> callback.onComplete(
                        doc.exists() ? fromDocument(doc) : null, null))
                .addOnFailureListener(error -> callback.onComplete(null, error));
    }

    public void updateAssignment(String orgId, String uid, List<String> ids,
                                 String newMembershipTypeOrNull, OperationCallback<Void> callback) {
        Map<String, Object> changes = new HashMap<>();
        changes.put("roleIds", ids);
        if (newMembershipTypeOrNull != null) {
            changes.put("role", newMembershipTypeOrNull);
        }
        membersRef(orgId).document(uid).update(changes)
                .addOnSuccessListener(unused -> callback.onComplete(null, null))
                .addOnFailureListener(error -> callback.onComplete(null, error));
    }

    public void removeMembership(String orgId, String uid, OperationCallback<Void> callback) {
        if (uid == null || uid.trim().isEmpty()) {
            callback.onComplete(null, new IllegalArgumentException("Missing member ID"));
            return;
        }
        DocumentReference memberRef = membersRef(orgId).document(uid);
        DocumentReference userOrgRef = db.collection("users").document(uid)
                .collection("organizations").document(orgId);

        WriteBatch batch = db.batch();
        batch.delete(memberRef);
        batch.delete(userOrgRef);
        batch.commit().addOnSuccessListener(unused -> callback.onComplete(null, null))
                .addOnFailureListener(error -> callback.onComplete(null, error));
    }
}
