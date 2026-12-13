package com.example.stafflink;
import android.os.Bundle;
import android.graphics.Color;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class IssueDetailActivity extends AppCompatActivity {
    private FirebaseFirestore db;
    private DocumentReference issueRef;
    private String organizationId;
    private String issueId;
    private String userId;
    private boolean isManager = false;
    private boolean activityActive = false;
    private int permissionCheckVersion = 0;
    private Issue currentIssue;
    private ListenerRegistration issueListener;
    private ListenerRegistration commentsListener;
    private ListenerRegistration memberListener;
    private TextView issueTitle;
    private TextView issueStatus;
    private TextView issueCategory;
    private TextView issueDescription;
    private TextView issueReporter;
    private TextView issueDate;
    private TextView resolvedInfo;
    private Button resolveButton;
    private Button postCommentButton;
    private EditText commentInput;
    private LinearLayout commentsContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_issue_detail);
        findViewById(R.id.backButton).setOnClickListener(v -> finish());

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.issueDetailMain), (v, insets) -> {
                    Insets systemBars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars());
                    v.setPadding(systemBars.left, systemBars.top,
                            systemBars.right, systemBars.bottom);
                    return insets;
                });

        db = FirebaseFirestore.getInstance();

        organizationId = getIntent().getStringExtra("organizationId");
        issueId = getIntent().getStringExtra("issueId");
        userId = FirebaseAuth.getInstance().getUid();

        if (organizationId == null || organizationId.trim().isEmpty()
                || issueId == null || issueId.trim().isEmpty()
                || userId == null || userId.trim().isEmpty()) {
            finish();
            return;
        }

        issueRef = db.collection("organizations")
                .document(organizationId)
                .collection("issues")
                .document(issueId);

        issueTitle = findViewById(R.id.issueDetailTitle);
        issueStatus = findViewById(R.id.issueDetailStatus);
        issueCategory = findViewById(R.id.issueDetailCategory);
        issueDescription = findViewById(R.id.issueDetailDescription);
        issueReporter = findViewById(R.id.issueDetailReporter);
        issueDate = findViewById(R.id.issueDetailDate);
        resolvedInfo = findViewById(R.id.issueResolvedInfo);
        resolveButton = findViewById(R.id.resolveIssueButton);
        postCommentButton = findViewById(R.id.postCommentButton);
        commentInput = findViewById(R.id.issueCommentInput);
        commentsContainer = findViewById(R.id.issueCommentsContainer);
        resolveButton.setOnClickListener(v -> confirmResolution());
        postCommentButton.setOnClickListener(v -> postComment());
    }

    @Override
    protected void onStart() {
        super.onStart();

        if (issueRef == null) {
            return;
        }

        activityActive = true;
        isManager = false;
        updateResolveButton();

        checkManager();
        loadIssue();
        loadComments();
    }

    @Override
    protected void onStop() {
        activityActive = false;
        permissionCheckVersion++;

        if (issueListener != null) {
            issueListener.remove();
            issueListener = null;
        }

        if (commentsListener != null) {
            commentsListener.remove();
            commentsListener = null;
        }

        if (memberListener != null) {
            memberListener.remove();
            memberListener = null;
        }

        isManager = false;

        if (resolveButton != null) {
            updateResolveButton();
        }

        super.onStop();
    }
    private void checkManager() {
        DocumentReference organization = db.collection("organizations")
                .document(organizationId);

        memberListener = organization.collection("members")
                .document(userId)
                .addSnapshotListener((document, error) -> {

                    if (!activityActive || isFinishing() || isDestroyed()) {
                        return;
                    }

                    final int checkVersion = ++permissionCheckVersion;

                    isManager = false;
                    updateResolveButton();

                    boolean hasManagerRole = error == null
                            && document != null
                            && document.exists()
                            && "manager".equals(document.getString("role"));

                    organization.get().addOnCompleteListener(task -> {

                        if (!activityActive
                                || isFinishing()
                                || isDestroyed()
                                || checkVersion != permissionCheckVersion) {
                            return;
                        }

                        boolean isOwner = task.isSuccessful()
                                && task.getResult() != null
                                && userId.equals(
                                task.getResult().getString("ownerId"));

                        isManager = isOwner || hasManagerRole;

                        updateResolveButton();
                    });
                });
    }
    private void loadIssue() {
        issueListener = issueRef.addSnapshotListener((document, error) -> {

            if (error != null) {
                showMessage("Unable to load issue.");
                return;
            }

            if (document == null || !document.exists()) {
                showMessage("Issue not found.");
                finish();
                return;
            }
            currentIssue = Issue.fromDocument(document);
            displayIssue();
        });
    }

    private void displayIssue() {
        issueTitle.setText(currentIssue.getTitle());
        issueCategory.setText("Category: " + currentIssue.getCategory());
        issueDescription.setText(currentIssue.getDescription());
        issueReporter.setText("Reported by "
                + nameOrMember(currentIssue.getCreatedByName()));
        issueDate.setText(formatDate(currentIssue.getCreatedAt()));

        if (currentIssue.isResolved()) {
            issueStatus.setText("Resolved");
            issueStatus.setTextColor(Color.parseColor("#15803D"));
            resolvedInfo.setVisibility(View.VISIBLE);
            resolvedInfo.setText(
                    "Resolved by "
                            + nameOrMember(currentIssue.getResolvedByName())
                            + "\n"
                            + formatDate(currentIssue.getResolvedAt()));

        } else {
            issueStatus.setText("Open");
            issueStatus.setTextColor(Color.parseColor("#DC2626"));
            resolvedInfo.setVisibility(View.GONE);
        }

        updateResolveButton();
    }
    private void updateResolveButton() {
        boolean canResolve = isManager
                && currentIssue != null
                && "open".equals(currentIssue.getStatus());

        resolveButton.setVisibility(
                canResolve ? View.VISIBLE : View.GONE);
    }
    private void confirmResolution() {
        if (!isManager || currentIssue == null
                || !"open".equals(currentIssue.getStatus())) {
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Resolve Issue?")
                .setMessage("Are you sure you want to mark this issue "
                        + "as resolved? This action cannot be undone.")
                .setNegativeButton("Cancel", (dialog, which) ->
                        dialog.dismiss())
                .setPositiveButton("Resolve", (dialog, which) ->
                        resolveIssue())
                .show();
    }
    private void resolveIssue() {
        if (!isManager || currentIssue == null
                || !"open".equals(currentIssue.getStatus())) {
            return;
        }

        resolveButton.setEnabled(false);

        ProfileName.load(db, userId, name -> {

            Map<String, Object> updates = new HashMap<>();
            updates.put("status", "resolved");
            updates.put("resolvedBy", userId);
            updates.put("resolvedByName", nameOrMember(name));
            updates.put("resolvedAt", FieldValue.serverTimestamp());

            db.runTransaction(transaction -> {

                DocumentSnapshot document = transaction.get(issueRef);

                if (!document.exists()
                        || !"open".equals(document.getString("status"))) {
                    return false;
                }

                transaction.update(issueRef, updates);

                String recipientId = document.getString("createdBy");
                String title = document.getString("title");

                DocumentReference notificationRef = db
                        .collection("organizations")
                        .document(organizationId)
                        .collection("notifications")
                        .document("issue_resolved_" + issueId);

                Map<String, Object> notification = new HashMap<>();

                notification.put("recipientId", recipientId);
                notification.put("senderId", userId);
                notification.put("message",
                        InventoryIssueNotificationHelper.issueResolvedMessage(title));
                notification.put("type", "ISSUE");
                notification.put("read", false);
                notification.put("createdAt", FieldValue.serverTimestamp());
                notification.put("issueId", issueId);

                transaction.set(notificationRef, notification);
                return true;

            }).addOnSuccessListener(updated -> {
                resolveButton.setEnabled(true);

                if (updated) {
                    showMessage("Issue resolved successfully!");
                } else {
                    showMessage("This issue is no longer open.");
                }

            }).addOnFailureListener(error -> {
                resolveButton.setEnabled(true);
                showMessage("Unable to resolve issue.");
            });
        });
    }
    private void loadComments() {
        commentsListener = issueRef.collection("comments")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .addSnapshotListener((documents, error) -> {

                    if (error != null) {
                        showMessage("Unable to load comments.");
                        return;
                    }

                    commentsContainer.removeAllViews();

                    if (documents == null || documents.isEmpty()) {
                        TextView emptyMessage = new TextView(this);
                        emptyMessage.setText("No comments yet.");
                        emptyMessage.setTextColor(
                                Color.parseColor("#666666"));
                        commentsContainer.addView(emptyMessage);
                        return;
                    }

                    for (DocumentSnapshot document : documents) {
                        displayComment(document);
                    }
                });
    }
    private void displayComment(DocumentSnapshot document) {
        View commentView = getLayoutInflater().inflate(
                R.layout.item_issue_comment,
                commentsContainer,
                false);

        TextView author = commentView.findViewById(
                R.id.issueCommentAuthor);

        TextView text = commentView.findViewById(
                R.id.issueCommentText);

        TextView date = commentView.findViewById(
                R.id.issueCommentDate);

        author.setText(nameOrMember(
                document.getString("createdByName")));

        text.setText(document.getString("text"));

        date.setText(formatDate(document.getDate(
                "createdAt",
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)));

        commentsContainer.addView(commentView);
    }
    private void postComment() {
        String text = commentInput.getText().toString().trim();

        if (text.isEmpty()) {
            commentInput.setError("Please enter a comment.");
            return;
        }

        if (text.length() > 1000) {
            commentInput.setError("Comment is too long.");
            return;
        }

        postCommentButton.setEnabled(false);

        ProfileName.load(db, userId, name -> {

            Map<String, Object> comment = new HashMap<>();
            comment.put("text", text);
            comment.put("createdBy", userId);
            comment.put("createdByName", nameOrMember(name));
            comment.put("createdAt", FieldValue.serverTimestamp());

            issueRef.collection("comments")
                    .add(comment)
                    .addOnSuccessListener(document -> {
                        if (commentInput.getText().toString().trim()
                                .equals(text)) {
                            commentInput.setText("");
                        }

                        postCommentButton.setEnabled(true);
                        showMessage("Comment posted.");
                    })
                    .addOnFailureListener(error -> {
                        postCommentButton.setEnabled(true);
                        showMessage("Unable to post comment.");
                    });
        });
    }
    private String nameOrMember(String name) {
        return name == null || name.trim().isEmpty()
                ? "Member" : name;
    }
    private String formatDate(Date date) {
        if (date == null) {
            return "";
        }

        return new SimpleDateFormat(
                "MMM d, yyyy, h:mm a",
                Locale.getDefault()).format(date);
    }
    private void showMessage(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}