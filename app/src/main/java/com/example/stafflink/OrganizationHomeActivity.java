package com.example.stafflink;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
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
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;

import java.util.HashMap;
import java.util.Map;

public class OrganizationHomeActivity extends AppCompatActivity {

    private String organizationId;
    private String organizationName;
    private String currentJoinCode;

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_organization_home);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        organizationId = getIntent().getStringExtra("organizationId");
        organizationName = getIntent().getStringExtra("organizationName");

        if (organizationId == null || organizationName == null) {
            finish();
            return;
        }

        findViewById(R.id.notificationsButton)
                .setOnClickListener(v -> {
                    android.content.Intent intent =
                            new android.content.Intent(
                                    OrganizationHomeActivity.this,
                                    NotificationsActivity.class);

                    intent.putExtra("organizationId", organizationId);
                    startActivity(intent);
                });

        TextView organizationNameTitle = findViewById(R.id.organizationNameTitle);
        organizationNameTitle.setText(organizationName);

        Button manageRolesButton = findViewById(R.id.manageRolesButton);
        manageRolesButton.setVisibility(View.GONE);
        manageRolesButton.setOnClickListener(v -> {
            Intent intent = new Intent(this, ManageRolesActivity.class);
            intent.putExtra("organizationId", organizationId);
            startActivity(intent);
        });

        Button leaveOrganizationButton = findViewById(R.id.leaveOrganizationButton);
        leaveOrganizationButton.setOnClickListener(v -> confirmLeaveOrganization());

        syncMemberDisplayName();

        Button generalButton = findViewById(R.id.generalButton);
        generalButton.setOnClickListener(v -> openChat(null));

        Button inventoryButton = findViewById(R.id.inventoryButton);
        inventoryButton.setOnClickListener(v -> {
            Intent intent = new Intent(this, InventoryActivity.class);
            intent.putExtra("organizationId", organizationId);
            startActivity(intent);
        });


        Button issuesButton = findViewById(R.id.issuesButton);
        issuesButton.setOnClickListener(v -> {
            Intent intent = new Intent(this, IssueListActivity.class);
            intent.putExtra("organizationId", organizationId);
            startActivity(intent);
        });
    }

    private void syncMemberDisplayName() {
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            return;
        }

        String uid = currentUser.getUid();
        db.collection("users").document(uid).get()
                .addOnSuccessListener(profile -> {
                    if (!profile.exists()) {
                        return;
                    }

                    String firstName = profile.getString("firstName");
                    String lastName = profile.getString("lastName");
                    String displayName = (
                            (firstName == null ? "" : firstName.trim()) + " " +
                            (lastName == null ? "" : lastName.trim())
                    ).trim();
                    displayName = displayName.replaceAll("\\s+", " ");

                    if (displayName.isEmpty() || displayName.length() > 100) {
                        Log.w("StaffLink", "Profile name is missing or too long");
                        return;
                    }

                    final String nameToSave = displayName;
                    db.collection("organizations")
                            .document(organizationId)
                            .collection("members")
                            .document(uid)
                            .get()
                            .addOnSuccessListener(membership -> {
                                if (!membership.exists()) {
                                    return;
                                }
                                if (nameToSave.equals(membership.getString("displayName"))) {
                                    return;
                                }
                                membership.getReference().update("displayName", nameToSave)
                                        .addOnFailureListener(error -> Log.w(
                                                "StaffLink", "Unable to sync member display name", error));
                            })
                            .addOnFailureListener(error -> Log.w(
                                    "StaffLink", "Unable to read membership for display name", error));
                })
                .addOnFailureListener(error -> Log.w(
                        "StaffLink", "Unable to read own user profile", error));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (db != null && organizationId != null) {
            loadJoinCode();
            loadRoleChats();
        }
    }

    private void loadRoleChats() {
        LinearLayout container = findViewById(R.id.roleChatsContainer);
        container.removeAllViews();
        TextView status = new TextView(this);
        status.setText("Loading role...");
        status.setPadding(0, dp(16), 0, 0);
        container.addView(status);

        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            return;
        }

        DocumentReference organization = db.collection("organizations").document(organizationId);
        organization.get()
                .addOnSuccessListener(organizationSnapshot -> {
                    organization.collection("members").document(user.getUid()).get()
                            .addOnSuccessListener(member -> {
                                RoleChatAccess access = new RoleChatAccess(user.getUid(),
                                        organizationSnapshot.getString("ownerId"), member.getData());
                                boolean isAdmin = user.getUid().equals(organizationSnapshot.getString("ownerId")) || "manager".equals(member.getString("role"));
                                organization.collection("roles").get()
                                        .addOnSuccessListener(roles -> renderRoleChats(
                                                container, status, roles, access, isAdmin))
                                        .addOnFailureListener(error -> status.setText(
                                                "Unable to load role. Reopen this organization to retry."));
                            })
                            .addOnFailureListener(error -> status.setText(
                                    "Unable to verify role access."));
                })
                .addOnFailureListener(error -> status.setText("Unable to load organization."));
    }

    private void renderRoleChats(LinearLayout container, TextView status,
                                 QuerySnapshot roles, RoleChatAccess access, boolean isAdmin) {
        container.removeAllViews();
        for (DocumentSnapshot role : roles) {
            if (!access.canView(role.getId(), role.getData())) {
                continue;
            }

            Button button = new Button(this);
            button.setAllCaps(false);
            button.setText(role.getString("name"));
            button.setTextSize(20);
            button.setTextColor(Color.BLACK);
            button.setBackgroundResource(R.drawable.organization_button_background);
            button.setBackgroundTintList(null);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(72));
            params.topMargin = dp(16);
            button.setLayoutParams(params);
            button.setOnClickListener(v -> openRole(role.getId(), role.getString("name")));
            container.addView(button);
        }

        if (container.getChildCount() == 0) {
            status.setText(isAdmin
                    ? "No roles yet. Use Manage Roles to create one."
                    : "No role assigned yet. Ask a manager to assign you one.");
            container.addView(status);
        }
    }

    private void openRole(String roleId, String roleName) {
        Intent intent = new Intent(this, RoleActivity.class);
        intent.putExtra("organizationId", organizationId);
        intent.putExtra("organizationName", organizationName);
        intent.putExtra("roleId", roleId);
        intent.putExtra("roleName", roleName);
        startActivity(intent);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
    private void openChat(String roleId) {
        Intent intent = new Intent(this, GeneralChatActivity.class);
        intent.putExtra("organizationId", organizationId);
        intent.putExtra("organizationName", organizationName);
        intent.putExtra("roleId", roleId);
        startActivity(intent);
    }

    private void loadJoinCode() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            finish();
            return;
        }

        findViewById(R.id.leaveOrganizationButton).setVisibility(View.GONE);
        findViewById(R.id.manageRolesButton).setVisibility(View.GONE);
        findViewById(R.id.joinCodeSection).setVisibility(View.GONE);

        db.collection("organizations").document(organizationId).get()
                .addOnSuccessListener(organization -> {
                    if (!organization.exists()) {
                        return;
                    }
                    String ownerId = organization.getString("ownerId");
                    String joinCode = organization.getString("joinCode");
                    if (user.getUid().equals(ownerId)) {
                        showAdminControls(joinCode);
                    } else {
                        db.collection("organizations").document(organizationId)
                                .collection("members").document(user.getUid()).get()
                                .addOnSuccessListener(member -> {
                                    if (member.exists()) {
                                        findViewById(R.id.leaveOrganizationButton)
                                                .setVisibility(View.VISIBLE);
                                    }
                                    if (member.exists() && "manager".equals(member.getString("role"))) {
                                        showAdminControls(joinCode);
                                    }
                                })
                                .addOnFailureListener(error -> Log.w("StaffLink", "Could not verify manager", error));
                    }
                })
                .addOnFailureListener(error -> Toast.makeText(this,
                        "Error loading organization: " + error.getMessage(),
                        Toast.LENGTH_LONG).show());
    }

    private void showAdminControls(String joinCode) {
        findViewById(R.id.manageRolesButton).setVisibility(View.VISIBLE);
        if (joinCode == null || joinCode.trim().isEmpty()) {
            return;
        }

        currentJoinCode = joinCode;
        LinearLayout joinCodeSection = findViewById(R.id.joinCodeSection);
        TextView joinCodeText = findViewById(R.id.joinCodeText);
        Button copyJoinCodeButton = findViewById(R.id.copyJoinCodeButton);
        Button newJoinCodeButton = findViewById(R.id.newJoinCodeButton);
        joinCodeText.setText(joinCode);
        joinCodeSection.setVisibility(View.VISIBLE);
        copyJoinCodeButton.setOnClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager)
                    getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard != null) {
                clipboard.setPrimaryClip(ClipData.newPlainText("StaffLink Join Code", currentJoinCode));
                Toast.makeText(this, "Join code copied!", Toast.LENGTH_SHORT).show();
            }
        });

        newJoinCodeButton.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Generate a new join code?")
                .setMessage("The current code will stop working. Members who already joined stay in the organization.")
                .setPositiveButton("Generate", (dialog, which) -> regenerateJoinCode())
                .setNegativeButton("Cancel", null)
                .show());
    }

    private void confirmLeaveOrganization() {
        new AlertDialog.Builder(this)
                .setTitle("Leave " + organizationName + "?")
                .setMessage("You will lose access to its roles, tasks and chats. "
                        + "To come back, you will need a valid join code.")
                .setPositiveButton("Leave", (dialog, which) -> leaveOrganization())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void leaveOrganization() {
        FirebaseUser user = auth.getCurrentUser();
        Button leaveOrganizationButton = findViewById(R.id.leaveOrganizationButton);
        if (user == null) {
            Toast.makeText(this, OrganizationLeavePolicy.message(
                    OrganizationLeavePolicy.Result.NOT_SIGNED_IN), Toast.LENGTH_LONG).show();
            return;
        }

        String uid = user.getUid();
        DocumentReference organization = db.collection("organizations").document(organizationId);
        DocumentReference membership = organization.collection("members").document(uid);
        DocumentReference userOrganization = db.collection("users").document(uid)
                .collection("organizations").document(organizationId);

        leaveOrganizationButton.setEnabled(false);
        organization.get()
                .addOnSuccessListener(organizationSnapshot -> membership.get()
                        .addOnSuccessListener(member -> {
                            OrganizationLeavePolicy.Result result = OrganizationLeavePolicy.check(
                                    uid,
                                    organizationSnapshot.getString("ownerId"),
                                    member.exists() ? member.getString("role") : null);
                            if (result != OrganizationLeavePolicy.Result.ALLOWED) {
                                leaveOrganizationButton.setEnabled(true);
                                Toast.makeText(this, OrganizationLeavePolicy.message(result),
                                        Toast.LENGTH_LONG).show();
                                return;
                            }

                            WriteBatch batch = db.batch();
                            batch.delete(membership);
                            batch.delete(userOrganization);
                            batch.commit()
                                    .addOnSuccessListener(unused -> {
                                        Toast.makeText(this, "You left " + organizationName,
                                                Toast.LENGTH_SHORT).show();
                                        Intent intent = new Intent(this, OrganizationsActivity.class);
                                        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP
                                                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                                        startActivity(intent);
                                        finish();
                                    })
                                    .addOnFailureListener(error -> {
                                        leaveOrganizationButton.setEnabled(true);
                                        Toast.makeText(this, "Could not leave: " + error.getMessage(),
                                                Toast.LENGTH_LONG).show();
                                    });
                        })
                        .addOnFailureListener(error -> {
                            leaveOrganizationButton.setEnabled(true);
                            Toast.makeText(this, "Could not check your membership: "
                                    + error.getMessage(), Toast.LENGTH_LONG).show();
                        }))
                .addOnFailureListener(error -> {
                    leaveOrganizationButton.setEnabled(true);
                    Toast.makeText(this, "Could not load organization: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void regenerateJoinCode() {
        String oldCode = currentJoinCode;
        String newCode = CreateOrganizationActivity.generateJoinCode();
        Button newJoinCodeButton = findViewById(R.id.newJoinCodeButton);
        newJoinCodeButton.setEnabled(false);

        Map<String, Object> joinCodeData = new HashMap<>();
        joinCodeData.put("organizationId", organizationId);
        joinCodeData.put("createdAt", FieldValue.serverTimestamp());

        WriteBatch batch = db.batch();
        batch.set(db.collection("joinCodes").document(newCode), joinCodeData);
        batch.update(db.collection("organizations").document(organizationId), "joinCode", newCode);
        batch.delete(db.collection("joinCodes").document(oldCode));
        batch.commit()
                .addOnSuccessListener(unused -> {
                    currentJoinCode = newCode;
                    TextView joinCodeText = findViewById(R.id.joinCodeText);
                    joinCodeText.setText(newCode);
                    newJoinCodeButton.setEnabled(true);
                    Toast.makeText(this, "New join code created", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(error -> {
                    newJoinCodeButton.setEnabled(true);
                    Toast.makeText(this, "Could not create a new code: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }
}