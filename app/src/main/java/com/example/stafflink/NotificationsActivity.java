
package com.example.stafflink;

import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Button;
import android.widget.Toast;
import android.graphics.Color;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class NotificationsActivity extends AppCompatActivity {

    private FirebaseNotificationService notificationService;
    private ListenerRegistration registration;

    private LinearLayout notificationContainer;
    private TextView unreadCount;
    private String orgId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notifications);

        notificationContainer =
                findViewById(R.id.notificationContainer);

        unreadCount = findViewById(R.id.unreadCount);

        findViewById(R.id.backButton).setOnClickListener(v -> finish());

        orgId = getIntent().getStringExtra("organizationId");

        if (orgId == null || orgId.isEmpty()
                || FirebaseAuth.getInstance().getCurrentUser() == null) {
            Toast.makeText(this,
                    "Unable to open notifications",
                    Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        notificationService = new FirebaseNotificationService();
    }

    @Override
    protected void onStart() {
        super.onStart();

        if (notificationService != null) {
            loadNotifications();
        }
    }

    private void loadNotifications() {

        registration = notificationService.listenForNotifications(
                orgId, (snapshots, error) -> {

                    if (error != null) {
                        notificationContainer.removeAllViews();
                        unreadCount.setText("Unable to load notifications");

                        Toast.makeText(this,
                                error.getMessage(),
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    if (snapshots == null) {
                        return;
                    }

                    notificationContainer.removeAllViews();

                    int count = 0;

                    List<DocumentSnapshot> documents = new ArrayList<>(snapshots.getDocuments());
                    documents.sort((first, second) -> {
                        Date firstDate = first.getDate("createdAt");
                        Date secondDate = second.getDate("createdAt");
                        if (firstDate == null) {
                            return secondDate == null ? 0 : -1;
                        }
                        if (secondDate == null) {
                            return 1;
                        }
                        return secondDate.compareTo(firstDate);
                    });

                    for (DocumentSnapshot document : documents) {

                        boolean read = Boolean.TRUE.equals(
                                document.getBoolean("read"));

                        if (!read) {
                            count++;
                        }

                        displayNotification(document, read);
                    }

                    unreadCount.setText(
                            count + " unread notifications");

                    if (snapshots.isEmpty()) {
                        TextView emptyMessage = new TextView(this);
                        emptyMessage.setText("No notifications yet");
                        emptyMessage.setTextSize(16);

                        notificationContainer.addView(emptyMessage);
                    }
                });
    }

    private void displayNotification(
            DocumentSnapshot document, boolean read) {

        String message = document.getString("message");
        String type = document.getString("type");

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(24, 24, 24, 24);

        card.setBackgroundColor(Color.parseColor(
                read ? "#F1F1F1" : "#E7F1F0"));

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);

        params.setMargins(0, 0, 0, 20);
        card.setLayoutParams(params);

        TextView title = new TextView(this);
        title.setText(type == null ? "GENERAL" : type);
        title.setTextSize(18);
        title.setTextColor(Color.parseColor("#268C87"));

        TextView body = new TextView(this);
        body.setText(message);
        body.setTextSize(16);
        body.setTextColor(Color.BLACK);

        TextView status = new TextView(this);
        status.setText(read ? "Read" : "Unread");
        status.setTextSize(12);

        card.addView(title);
        card.addView(body);
        card.addView(status);

        if (!read) {
            Button markReadButton = new Button(this);
            markReadButton.setText("Mark as read");

            markReadButton.setOnClickListener(v ->
                    notificationService.markAsRead(
                                    orgId, document.getId())
                            .addOnFailureListener(e ->
                                    Toast.makeText(this,
                                            e.getMessage(),
                                            Toast.LENGTH_SHORT).show()));

            card.addView(markReadButton);
        }

        notificationContainer.addView(card);
    }

    @Override
    protected void onStop() {
        super.onStop();

        if (registration != null) {
            registration.remove();
            registration = null;
        }
    }
}

