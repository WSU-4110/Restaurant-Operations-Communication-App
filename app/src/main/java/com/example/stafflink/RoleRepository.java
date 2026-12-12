package com.example.stafflink;

import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RoleRepository {
    public static class RoleRecord {
        public final String id;
        public final String name;
        public final boolean viewChat;
        public final boolean sendChat;
        public final boolean archived;

        RoleRecord(String id, String name, boolean viewChat, boolean sendChat, boolean archived) {
            this.id = id;
            this.name = name;
            this.viewChat = viewChat;
            this.sendChat = sendChat;
            this.archived = archived;
        }
    }

    private final FirebaseFirestore db;

    public RoleRepository(FirebaseFirestore db) {
        this.db = db;
    }

    private CollectionReference rolesRef(String orgId) {
        return db.collection("organizations").document(orgId).collection("roles");
    }

    private static RoleRecord fromDocument(DocumentSnapshot doc) {
        String name = doc.getString("name");
        if (name == null || name.trim().isEmpty()) return null;
        Object raw = doc.get("permissions");
        Map<?, ?> p = raw instanceof Map ? (Map<?, ?>) raw : null;
        // Preserve the pre-existing behavior for roles without permission fields.
        boolean view = readPermission(p, "viewChat", true);
        boolean send = readPermission(p, "sendChat", true);
        return new RoleRecord(doc.getId(), name, view, send,
                Boolean.TRUE.equals(doc.getBoolean("archived")));
    }

    private static boolean readPermission(Map<?, ?> p, String key, boolean fallback) {
        if (p == null) return fallback;
        Object value = p.get(key);
        return value instanceof Boolean ? (Boolean) value : fallback;
    }

    public void listActive(String orgId, OperationCallback<List<RoleRecord>> callback) {
        rolesRef(orgId).get(Source.SERVER)
                .addOnSuccessListener(snapshot -> {
                    List<RoleRecord> items = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        RoleRecord role = fromDocument(doc);
                        if (role != null && !role.archived) items.add(role);
                    }
                    Collections.sort(items, (a, b) -> a.name.compareToIgnoreCase(b.name));
                    callback.onComplete(items, null);
                }).addOnFailureListener(error -> callback.onComplete(null, error));
    }

    public void getRole(String orgId, String roleId, OperationCallback<RoleRecord> callback) {
        rolesRef(orgId).document(roleId).get(Source.SERVER)
                .addOnSuccessListener(doc -> callback.onComplete(
                        doc.exists() ? fromDocument(doc) : null, null))
                .addOnFailureListener(error -> callback.onComplete(null, error));
    }

    public void nameExists(String orgId, String proposedName, String excludedRoleId,
                           OperationCallback<Boolean> callback) {
        rolesRef(orgId).get(Source.SERVER)
                .addOnSuccessListener(snapshot -> {
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        if (doc.getId().equals(excludedRoleId)
                                || Boolean.TRUE.equals(doc.getBoolean("archived"))) continue;
                        String saved = doc.getString("name");
                        if (saved != null && saved.trim().replaceAll("\\s+", " ")
                                .equalsIgnoreCase(proposedName)) {
                            callback.onComplete(true, null);
                            return;
                        }
                    }
                    callback.onComplete(false, null);
                }).addOnFailureListener(error -> callback.onComplete(null, error));
    }

    private static Map<String, Object> permissionMap(boolean viewChat, boolean sendChat) {
        Map<String, Object> result = new HashMap<>();
        result.put("viewChat", viewChat);
        result.put("sendChat", viewChat && sendChat);
        return result;
    }

    public void createRole(String orgId, String actorId, String name,
                           boolean viewChat, boolean sendChat, OperationCallback<Void> callback) {
        Map<String, Object> data = new HashMap<>();
        data.put("name", name);
        data.put("createdBy", actorId);
        data.put("createdAt", FieldValue.serverTimestamp());
        data.put("archived", false);
        data.put("permissions", permissionMap(viewChat, sendChat));
        rolesRef(orgId).add(data)
                .addOnSuccessListener(unused -> callback.onComplete(null, null))
                .addOnFailureListener(error -> callback.onComplete(null, error));
    }

    public void updateRole(String orgId, String roleId, String name,
                           boolean viewChat, boolean sendChat, OperationCallback<Void> callback) {
        Map<String, Object> changes = new HashMap<>();
        changes.put("name", name);
        changes.put("permissions", permissionMap(viewChat, sendChat));
        changes.put("updatedAt", FieldValue.serverTimestamp());
        rolesRef(orgId).document(roleId).update(changes)
                .addOnSuccessListener(unused -> callback.onComplete(null, null))
                .addOnFailureListener(error -> callback.onComplete(null, error));
    }

    public void archiveRole(String orgId, String roleId, OperationCallback<Void> callback) {
        Map<String, Object> changes = new HashMap<>();
        changes.put("archived", true);
        changes.put("archivedAt", FieldValue.serverTimestamp());
        changes.put("updatedAt", FieldValue.serverTimestamp());
        rolesRef(orgId).document(roleId).update(changes)
                .addOnSuccessListener(unused -> callback.onComplete(null, null))
                .addOnFailureListener(error -> callback.onComplete(null, error));
    }
}
