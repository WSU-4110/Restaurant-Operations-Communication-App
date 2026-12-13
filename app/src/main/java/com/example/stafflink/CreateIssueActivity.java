package com.example.stafflink;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.Toast;
import android.widget.Button;
import android.widget.EditText;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.WriteBatch;
import com.google.firebase.firestore.FieldValue;
import java.util.HashMap;
import java.util.Map;

public class CreateIssueActivity extends AppCompatActivity {
    private Spinner issueCategorySpinner;
    private EditText issueTitleInput;
    private EditText issueDescriptionInput;
    private Button createIssueButton;
    private FirebaseFirestore db;
    private String organizationId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_issue);
        findViewById(R.id.backButton).setOnClickListener(v -> finish());

        db = FirebaseFirestore.getInstance();
        organizationId = getIntent().getStringExtra("organizationId");

        if (organizationId == null || organizationId.trim().isEmpty()) {
            Toast.makeText(this, "Organization not found",
                    Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        issueTitleInput = findViewById(R.id.issueTitleInput);
        issueDescriptionInput = findViewById(R.id.issueDescriptionInput);
        issueCategorySpinner = findViewById(R.id.issueCategorySpinner);
        createIssueButton = findViewById(R.id.createIssueButton);

        String[] categories = {
                "Select a category",
                "Equipment",
                "Safety",
                "Maintenance",
                "Sanitation",
                "Customer Incident",
                "Other"
        };

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                categories
        );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        issueCategorySpinner.setAdapter(adapter);

        createIssueButton.setOnClickListener(v -> {

            String title = issueTitleInput.getText().toString().trim();
            String description = issueDescriptionInput.getText().toString().trim();

            if (title.isEmpty()) {
                issueTitleInput.setError("Enter an issue title");
                return;
            }

            if (description.isEmpty()) {
                issueDescriptionInput.setError("Enter an issue description");
                return;
            }

            if (issueCategorySpinner.getSelectedItemPosition() == 0) {
                Toast.makeText(this, "Select a category",
                        Toast.LENGTH_SHORT).show();
                return;
            }

            String category = issueCategorySpinner.getSelectedItem().toString();

            FirebaseUser currentUser =
                    FirebaseAuth.getInstance().getCurrentUser();

            if (currentUser == null) {
                Toast.makeText(this, "Please log in first",
                        Toast.LENGTH_SHORT).show();
                return;
            }

            createIssueButton.setEnabled(false);

            saveIssue(title, description, category, currentUser.getUid());
        });
    }
    private void saveIssue(String title, String description,
                           String category, String creatorId) {

        db.collection("users")
                .document(creatorId)
                .get()
                .addOnSuccessListener(profile -> {

                    String first = profile.getString("firstName");
                    String last = profile.getString("lastName");

                    if (first == null || last == null
                            || first.trim().isEmpty()
                            || last.trim().isEmpty()) {

                        createIssueButton.setEnabled(true);

                        Toast.makeText(this,
                                "Your profile name is missing.",
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    String name = first + " " + last;

                    if (name.length() > 100) {
                        createIssueButton.setEnabled(true);

                        Toast.makeText(this,
                                "Your profile name exceeds 100 characters.",
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    writeIssue(title, description, category,
                            creatorId, name);
                })
                .addOnFailureListener(error -> {
                    createIssueButton.setEnabled(true);

                    Toast.makeText(this,
                            "Could not load your profile. Please try again.",
                            Toast.LENGTH_LONG).show();
                });
    }

    private void writeIssue(String title, String description,
                            String category, String creatorId,
                            String creatorName) {

        Issue issue = new Issue.Builder()
                .setTitle(title)
                .setDescription(description)
                .setCategory(category)
                .setCreatedBy(creatorId)
                .setCreatedByName(creatorName)
                .build();

        DocumentReference orgRef = db.collection("organizations")
                .document(organizationId);

        orgRef.get().addOnSuccessListener(orgDocument -> {

            String ownerId = orgDocument.getString("ownerId");

            if (ownerId == null || ownerId.trim().isEmpty()) {
                createIssueButton.setEnabled(true);
                Toast.makeText(this, "Organization owner not found",
                        Toast.LENGTH_LONG).show();
                return;
            }

            DocumentReference issueRef = orgRef
                    .collection("issues").document();

            DocumentReference notificationRef = orgRef
                    .collection("notifications")
                    .document("issue_reported_" + issueRef.getId());

            Map<String, Object> notification = new HashMap<>();

            notification.put("recipientId", ownerId);
            notification.put("senderId", creatorId);
            notification.put("message",
                    InventoryIssueNotificationHelper
                            .issueReportedMessage(title));
            notification.put("type", "ISSUE");
            notification.put("read", false);
            notification.put("createdAt", FieldValue.serverTimestamp());
            notification.put("issueId", issueRef.getId());

            WriteBatch batch = db.batch();

            batch.set(issueRef, issue.toMap());
            batch.set(notificationRef, notification);

            batch.commit()
                    .addOnSuccessListener(unused -> {
                        Toast.makeText(this,
                                "Issue reported successfully!",
                                Toast.LENGTH_SHORT).show();
                        finish();
                    })
                    .addOnFailureListener(e -> {
                        createIssueButton.setEnabled(true);
                        Toast.makeText(this,
                                "Could not report issue: " + e.getMessage(),
                                Toast.LENGTH_LONG).show();
                    });

        }).addOnFailureListener(e -> {
            createIssueButton.setEnabled(true);
            Toast.makeText(this,
                    "Could not load organization: " + e.getMessage(),
                    Toast.LENGTH_LONG).show();
        });
    }
}