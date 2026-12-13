package com.example.stafflink;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class IssueListActivity extends AppCompatActivity {
    private FirebaseFirestore db;
    private String organizationId;
    private ListenerRegistration issueListener;
    private LinearLayout issuesContainer;
    private Button filterAll;
    private Button filterOpen;
    private Button filterResolved;
    private String selectedFilter = "all";
    private final List<Issue> issues = new ArrayList<>();
    private boolean issuesLoaded = false;
    private boolean loadFailed = false;
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_issue_list);
        findViewById(R.id.backButton).setOnClickListener(v -> finish());

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.issueListMain), (v, insets) -> {
                    Insets systemBars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars());
                    v.setPadding(systemBars.left, systemBars.top,
                            systemBars.right, systemBars.bottom);
                    return insets;
                });

        db = FirebaseFirestore.getInstance();
        organizationId = getIntent().getStringExtra("organizationId");

        if (organizationId == null || organizationId.trim().isEmpty()) {
            Toast.makeText(this, "Organization not found",
                    Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        issuesContainer = findViewById(R.id.issuesContainer);

        filterAll = findViewById(R.id.filterAll);
        filterOpen = findViewById(R.id.filterOpen);
        filterResolved = findViewById(R.id.filterResolved);

        Button reportIssueButton = findViewById(R.id.reportIssueButton);

        reportIssueButton.setOnClickListener(v -> {
            Intent intent = new Intent(this, CreateIssueActivity.class);
            intent.putExtra("organizationId", organizationId);
            startActivity(intent);
        });

        filterAll.setOnClickListener(v -> selectFilter("all"));
        filterOpen.setOnClickListener(v -> selectFilter("open"));
        filterResolved.setOnClickListener(v -> selectFilter("resolved"));

        selectFilter("all");
    }

    @Override
    protected void onStart() {
        super.onStart();
        loadIssues();
    }

    private void loadIssues() {
        if (organizationId == null || organizationId.trim().isEmpty()) {
            return;
        }

        if (issueListener != null) {
            issueListener.remove();
            issueListener = null;
        }

        issuesLoaded = false;
        loadFailed = false;
        renderIssues();

        issueListener = db.collection("organizations")
                .document(organizationId)
                .collection("issues")
                .addSnapshotListener((snapshot, error) -> {

                    if (error != null) {
                        loadFailed = true;
                        issuesLoaded = false;
                        renderIssues();
                        return;
                    }

                    if (snapshot != null) {
                        issues.clear();

                        for (DocumentSnapshot document : snapshot.getDocuments()) {
                            issues.add(Issue.fromDocument(document));
                        }

                        issues.sort(Comparator
                                .comparing(Issue::isResolved)
                                .thenComparing(Issue::getCreatedAt,
                                        Comparator.nullsLast(
                                                Comparator.reverseOrder())));

                        loadFailed = false;
                        issuesLoaded = true;
                        renderIssues();
                    }
                });
    }

    @Override
    protected void onStop() {
        if (issueListener != null) {
            issueListener.remove();
            issueListener = null;
        }

        super.onStop();
    }
    private void selectFilter(String filter) {
        selectedFilter = filter;

        updateFilterButton(filterAll, "all".equals(filter));
        updateFilterButton(filterOpen, "open".equals(filter));
        updateFilterButton(filterResolved, "resolved".equals(filter));

        renderIssues();
    }
    private void updateFilterButton(Button button, boolean selected) {
        int teal = ContextCompat.getColor(this, R.color.stafflink_1);

        button.setSelected(selected);

        if (selected) {
            button.setBackgroundTintList(ColorStateList.valueOf(teal));
            button.setTextColor(Color.WHITE);
        } else {
            button.setBackgroundTintList(null);
            button.setTextColor(teal);
        }
    }
    private void renderIssues() {
        issuesContainer.removeAllViews();
        if (loadFailed) {
            TextView errorMessage = new TextView(this);
            errorMessage.setText("Could not load issues. Please try again.");
            errorMessage.setTextColor(Color.RED);
            errorMessage.setTextSize(16);
            issuesContainer.addView(errorMessage);

            Button retryButton = new Button(this);
            retryButton.setText("Retry");
            retryButton.setOnClickListener(v -> loadIssues());
            issuesContainer.addView(retryButton);

            return;
        }
        if (!issuesLoaded) {
            TextView loading = new TextView(this);
            loading.setText("Loading issues...");
            issuesContainer.addView(loading);
            return;
        }

        int visibleCount = 0;

        for (Issue issue : issues) {

            if ("open".equals(selectedFilter) && issue.isResolved()) {
                continue;
            }

            if ("resolved".equals(selectedFilter) && !issue.isResolved()) {
                continue;
            }

            issuesContainer.addView(createIssueView(issue));
            visibleCount++;
        }

        if (visibleCount == 0) {
            TextView empty = new TextView(this);

            if ("open".equals(selectedFilter)) {
                empty.setText("No open issues.");
            } else if ("resolved".equals(selectedFilter)) {
                empty.setText("No resolved issues.");
            } else {
                empty.setText("No reported issues.");
            }

            empty.setTextColor(Color.BLACK);
            empty.setTextSize(16);
            issuesContainer.addView(empty);
        }
    }
    private View createIssueView(Issue issue) {
        View view = LayoutInflater.from(this)
                .inflate(R.layout.item_issue, issuesContainer, false);

        TextView titleView = view.findViewById(R.id.issueItemTitle);
        TextView statusView = view.findViewById(R.id.issueItemStatus);
        TextView categoryView = view.findViewById(R.id.issueItemCategory);
        TextView descriptionView = view.findViewById(R.id.issueItemDescription);
        TextView infoView = view.findViewById(R.id.issueItemInfo);

        titleView.setText(issue.getTitle());
        categoryView.setText(issue.getCategory());
        descriptionView.setText(issue.getDescription());

        if (issue.isResolved()) {
            statusView.setText("Resolved");
            statusView.setTextColor(Color.parseColor("#15803D"));
        } else {
            statusView.setText("Open");
            statusView.setTextColor(Color.parseColor("#DC2626"));
        }

        infoView.setText("Reported by "
                + nameOrMember(issue.getCreatedByName())
                + " on "
                + formatDate(issue.getCreatedAt()));

        view.setOnClickListener(v -> {
            Intent intent = new Intent(this, IssueDetailActivity.class);
            intent.putExtra("organizationId", organizationId);
            intent.putExtra("issueId", issue.getId());
            startActivity(intent);
        });

        return view;
    }
    static String nameOrMember(String name) {
        return name == null || name.trim().isEmpty()
                ? "Member" : name;
    }
    static String formatDate(Date date) {
        return date == null
                ? "..."
                : new SimpleDateFormat("MMM d, yyyy, h:mm a",
                Locale.getDefault()).format(date);
    }
}