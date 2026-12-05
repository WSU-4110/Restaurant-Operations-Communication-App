
package com.example.stafflink;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.EventListener;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;

import java.util.HashMap;
import java.util.Map;

public class FirebaseNotificationService {

    private final FirebaseFirestore db =
            FirebaseFirestore.getInstance();

    private final FirebaseAuth auth =
            FirebaseAuth.getInstance();

    private CollectionReference getCollection(String orgId) {
        return db.collection("organizations")
                .document(orgId)
                .collection("notifications");
    }

    // Send a notification
    public Task<DocumentReference> sendNotification(
            String orgId,
            String recipientId,
            String message,
            String type) {

        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            return Tasks.forException(
                    new IllegalStateException("User not signed in"));
        }

        Map<String, Object> notification = new HashMap<>();

        notification.put("recipientId", recipientId);
        notification.put("senderId", user.getUid());
        notification.put("message", message);
        notification.put("type", type);
        notification.put("read", false);
        notification.put("createdAt",
                FieldValue.serverTimestamp());

        return getCollection(orgId).add(notification);
    }

    // Receive notifications in real time
    public ListenerRegistration listenForNotifications(
            String orgId,
            EventListener<QuerySnapshot> listener) {

        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            throw new IllegalStateException("User not signed in");
        }

        return getCollection(orgId)
                .whereEqualTo("recipientId", user.getUid())
                .addSnapshotListener(listener);
    }

    // Mark a notification as read
    public Task<Void> markAsRead(
            String orgId, String notificationId) {

        return getCollection(orgId)
                .document(notificationId)
                .update("read", true);
    }

    // Delete a notification
    public Task<Void> deleteNotification(
            String orgId, String notificationId) {

        return getCollection(orgId)
                .document(notificationId)
                .delete();
    }
}
