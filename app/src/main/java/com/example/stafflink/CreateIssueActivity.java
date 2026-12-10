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

        ProfileName.load(db, creatorId, name ->
                writeIssue(title, description, category, creatorId, name));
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

        db.collection("organizations")
                .document(organizationId)
                .collection("issues")
                .add(issue.toMap())
                .addOnSuccessListener(documentReference -> {
                    Toast.makeText(this, "Issue reported successfully!",
                            Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e -> {
                    createIssueButton.setEnabled(true);

                    Toast.makeText(this,
                            "Could not report issue: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }
}