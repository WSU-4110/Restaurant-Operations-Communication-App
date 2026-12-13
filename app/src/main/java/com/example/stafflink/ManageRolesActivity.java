package com.example.stafflink;

import android.os.Bundle;
import android.text.InputFilter;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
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
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ManageRolesActivity extends AppCompatActivity {
    private String organizationId;
    private String ownerId;
    private String userId;
    private boolean currentUserIsOwner;

    private RoleManagementFacade roleFacade;
    private MemberRemovalFacade removalFacade;

    private LinearLayout rolesContainer;
    private LinearLayout membersContainer;
    private TextView statusText;
    private Button createRoleButton;

    private final List<RoleRepository.RoleRecord> roles = new ArrayList<>();
    private final List<MembershipRepository.MemberRecord> members = new ArrayList<>();
    private final Set<String> pendingRemovals = new HashSet<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_manage_roles);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        findViewById(R.id.backButton).setOnClickListener(v -> finish());

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        organizationId = getIntent().getStringExtra("organizationId");
        if (user == null || organizationId == null || organizationId.trim().isEmpty()) {
            Toast.makeText(this, "Missing login or organization", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        userId = user.getUid();
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        OrganizationPermissionService access = new OrganizationPermissionService(db);
        MembershipRepository membersRepo = new MembershipRepository(db);
        roleFacade = new RoleManagementFacade(access, new RoleRepository(db), membersRepo);
        removalFacade = new MemberRemovalFacade(access, membersRepo);

        rolesContainer = findViewById(R.id.rolesContainer);
        membersContainer = findViewById(R.id.membersContainer);
        statusText = findViewById(R.id.rolesStatusText);
        createRoleButton = findViewById(R.id.createRoleButton);
        createRoleButton.setEnabled(false);
        createRoleButton.setOnClickListener(v -> showRoleDialog(null));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (roleFacade != null) verifyAdminThenLoad();
    }

    private void verifyAdminThenLoad() {
        statusText.setText("Checking organization permissions...");
        createRoleButton.setEnabled(false);
        roleFacade.verifyAdmin(organizationId, userId, (admin, error) -> {
            if (error != null) {
                denyAccess(error.getMessage());
                return;
            }
            ownerId = admin.ownerId;
            currentUserIsOwner = admin.isOwner;
            loadForAdmin();
        });
    }

    private void loadForAdmin() {
        createRoleButton.setEnabled(true);
        statusText.setText(currentUserIsOwner
                ? "Manage job roles, member assignments, manager access, and organization membership."
                : "Manage job roles and employee assignments, or remove employees.");
        loadRoles();
        loadMembers();
    }

    private void denyAccess(String reason) {
        Toast.makeText(this, reason == null ? "Access denied" : reason,
                Toast.LENGTH_LONG).show();
        finish();
    }

    private void loadRoles() {
        roleFacade.loadRoles(organizationId, (items, error) -> {
            if (error != null) {
                showError("Loading roles", error);
                return;
            }
            roles.clear();
            roles.addAll(items);
            renderRoles();
            renderMembers();
        });
    }

    private void loadMembers() {
        roleFacade.loadMembers(organizationId, (items, error) -> {
            if (error != null) {
                showError("Loading members", error);
                return;
            }
            members.clear();
            members.addAll(items);
            renderMembers();
        });
    }

    private void renderRoles() {
        rolesContainer.removeAllViews();
        if (roles.isEmpty()) {
            addEmptyLabel(rolesContainer, "No job roles yet. Create one above.");
        }
        for (RoleRepository.RoleRecord role : roles) {
            String chat = !role.viewChat ? "Chat off"
                    : role.sendChat ? "Chat: view and send" : "Chat: view only";
            View row = addRow(rolesContainer, initial(role.name), role.name, chat, null);
            row.setOnClickListener(v -> showRoleDialog(role));
        }
    }

    private void renderMembers() {
        membersContainer.removeAllViews();
        if (members.isEmpty()) {
            addEmptyLabel(membersContainer, "No members found.");
            return;
        }
        for (MembershipRepository.MemberRecord member : members) {
            boolean isOwner = member.uid.equals(ownerId);
            boolean isManager = "manager".equals(member.membershipType);
            String assigned = roleNames(member.roleIds);
            View row = addRow(membersContainer, ChatMessageRenderer.initials(member.displayName),
                    member.displayName,
                    isOwner ? "Owns this organization"
                            : "None".equals(assigned) ? "No roles assigned" : assigned,
                    isOwner ? "Owner" : (isManager ? "Manager" : null));
            if (isOwner || pendingRemovals.contains(member.uid)) {
                row.setClickable(false);
                row.setBackground(null);
                row.findViewById(R.id.manageRowChevron).setVisibility(View.INVISIBLE);
            } else {
                row.setOnClickListener(v -> showMemberDialog(member));
            }
        }
    }

    private View addRow(LinearLayout container, String initial, String title,
                        String subtitle, String badge) {
        if (container.getChildCount() > 0) {
            View divider = new View(this);
            divider.setBackgroundColor(getColor(R.color.divider));
            container.addView(divider, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
        }
        View row = getLayoutInflater().inflate(R.layout.item_manage_row, container, false);
        TextView initialView = row.findViewById(R.id.manageRowInitial);
        TextView titleView = row.findViewById(R.id.manageRowTitle);
        TextView subtitleView = row.findViewById(R.id.manageRowSubtitle);
        TextView badgeView = row.findViewById(R.id.manageRowBadge);
        initialView.setText(initial);
        titleView.setText(title);
        subtitleView.setText(subtitle);
        if (badge != null) {
            badgeView.setText(badge);
            badgeView.setVisibility(View.VISIBLE);
        }
        container.addView(row);
        return row;
    }

    private void addEmptyLabel(LinearLayout container, String value) {
        TextView label = new TextView(this);
        label.setText(value);
        label.setTextSize(14);
        label.setTextColor(getColor(R.color.text_secondary));
        label.setPadding(dp(16), dp(16), dp(16), dp(16));
        container.addView(label);
    }

    private String initial(String name) {
        return name == null || name.trim().isEmpty()
                ? "?" : name.trim().substring(0, 1).toUpperCase();
    }

    private String roleNames(List<String> ids) {
        List<String> names = new ArrayList<>();
        for (String id : ids) {
            for (RoleRepository.RoleRecord role : roles) {
                if (role.id.equals(id)) {
                    names.add(role.name);
                    break;
                }
            }
        }
        return names.isEmpty() ? "None" : android.text.TextUtils.join(", ", names);
    }

    private void addLabel(LinearLayout container, String value) {
        TextView label = new TextView(this);
        label.setText(value);
        label.setTextSize(16);
        int padding = dp(10);
        label.setPadding(0, padding, 0, padding);
        container.addView(label);
    }

    private int dp(int size) {
        return (int) (size * getResources().getDisplayMetrics().density + 0.5f);
    }

    private ScrollView scrollForm(LinearLayout content) {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        scroll.addView(content);
        return scroll;
    }

    private LinearLayout formContainer() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20), dp(8), dp(20), dp(8));
        return layout;
    }

    private void showRoleDialog(RoleRepository.RoleRecord existing) {
        LinearLayout form = formContainer();
        EditText name = new EditText(this);
        name.setSingleLine(true);
        name.setHint("Role name (e.g., Server)");
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(40)});
        if (existing != null) name.setText(existing.name);
        form.addView(name);

        CheckBox viewChat = new CheckBox(this);
        viewChat.setText("Members can view this role's chat");
        viewChat.setChecked(existing == null || existing.viewChat);
        form.addView(viewChat);

        CheckBox sendChat = new CheckBox(this);
        sendChat.setText("Members can send messages in this chat");
        sendChat.setChecked(existing == null || existing.sendChat);
        sendChat.setEnabled(viewChat.isChecked());
        form.addView(sendChat);

        viewChat.setOnCheckedChangeListener((button, checked) -> {
            if (!checked) sendChat.setChecked(false);
            sendChat.setEnabled(checked);
        });

        TextView note = new TextView(this);
        note.setText("Assigned employees can open chats with View enabled. "
                + "Send controls posting. Managers have full access to active role chats.");
        note.setPadding(0, dp(12), 0, 0);
        form.addView(note);

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(existing == null ? "Create job role" : "Edit " + existing.name)
                .setView(scrollForm(form))
                .setPositiveButton(existing == null ? "Create" : "Save", null)
                .setNegativeButton("Cancel", null);
        if (existing != null) {
            builder.setNeutralButton("Archive", (dialog, which) -> confirmArchive(existing));
        }
        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(unused -> {
            Button save = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            save.setOnClickListener(v -> {
                save.setEnabled(false);
                String requested = name.getText().toString();
                OperationCallback<Void> callback = (result, error) -> {
                    if (error == null) {
                        dialog.dismiss();
                        Toast.makeText(this, existing == null ? "Role created" : "Role updated",
                                Toast.LENGTH_SHORT).show();
                        loadRoles();
                    } else {
                        save.setEnabled(true);
                        if (error instanceof IllegalArgumentException) {
                            name.setError(error.getMessage());
                        } else {
                            showError(existing == null ? "Creating role" : "Saving role", error);
                        }
                    }
                };
                if (existing == null) {
                    roleFacade.createRole(organizationId, userId, requested,
                            viewChat.isChecked(), sendChat.isChecked(), callback);
                } else {
                    roleFacade.editRole(organizationId, userId, existing.id, requested,
                            viewChat.isChecked(), sendChat.isChecked(), callback);
                }
            });
        });
        dialog.show();
    }

    private void confirmArchive(RoleRepository.RoleRecord role) {
        new AlertDialog.Builder(this)
                .setTitle("Archive " + role.name + "?")
                .setMessage("The role will disappear from active lists and members will lose "
                        + "access to its chat. Existing role IDs and any chat history "
                        + "will be retained in Firestore.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Archive", (dialog, which) ->
                        roleFacade.archiveRole(organizationId, userId, role.id, (result, error) -> {
                            if (error != null) showError("Archiving role", error);
                            else {
                                Toast.makeText(this, "Role archived", Toast.LENGTH_SHORT).show();
                                loadRoles();
                            }
                        }))
                .show();
    }

    private void showMemberDialog(MembershipRepository.MemberRecord member) {
        if (member.uid.equals(ownerId)) return;

        LinearLayout form = formContainer();
        TextView hint = new TextView(this);
        hint.setText("Assign job roles to " + member.displayName);
        hint.setTextSize(16);
        hint.setPadding(0, 0, 0, dp(8));
        form.addView(hint);

        Set<String> selectedIds = new HashSet<>(member.roleIds);
        List<CheckBox> roleBoxes = new ArrayList<>();
        for (RoleRepository.RoleRecord role : roles) {
            CheckBox choice = new CheckBox(this);
            choice.setText(role.name);
            choice.setTag(role.id);
            choice.setChecked(selectedIds.contains(role.id));
            form.addView(choice);
            roleBoxes.add(choice);
        }
        if (roles.isEmpty()) addLabel(form, "No active job roles yet.");

        CheckBox managerBox = new CheckBox(this);
        managerBox.setText("Manager: access all chats, join code, and role management");
        managerBox.setChecked("manager".equals(member.membershipType));
        managerBox.setEnabled(currentUserIsOwner);
        managerBox.setPadding(0, dp(10), 0, 0);
        form.addView(managerBox);
        if (!currentUserIsOwner) {
            addLabel(form, "Only the organization owner can grant or remove Manager access.");
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle("Manage " + member.displayName)
                .setView(scrollForm(form))
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", null);
        if (canShowRemoveMember(member)) {
            builder.setNeutralButton("Remove Member",
                    (dialog, which) -> confirmRemoveMember(member));
        }
        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(unused -> {
            Button save = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            save.setOnClickListener(v -> {
                List<String> selectedActiveIds = new ArrayList<>();
                for (CheckBox box : roleBoxes) {
                    if (box.isChecked()) selectedActiveIds.add((String) box.getTag());
                }
                save.setEnabled(false);
                roleFacade.saveMemberRoles(organizationId, userId, member.uid,
                        selectedActiveIds, managerBox.isChecked(), (result, error) -> {
                            save.setEnabled(true);
                            if (error != null) showError("Saving member roles", error);
                            else {
                                dialog.dismiss();
                                Toast.makeText(this, "Member roles saved", Toast.LENGTH_SHORT).show();
                                loadMembers();
                            }
                        });
            });
        });
        dialog.show();
    }

    private boolean canShowRemoveMember(MembershipRepository.MemberRecord member) {
        if (pendingRemovals.contains(member.uid)) return false;
        if (member.uid.equals(ownerId) || member.uid.equals(userId)) return false;
        return currentUserIsOwner || "employee".equals(member.membershipType);
    }

    private void confirmRemoveMember(MembershipRepository.MemberRecord member) {
        if (!canShowRemoveMember(member)) {
            Toast.makeText(this, "You cannot remove this member", Toast.LENGTH_LONG).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Remove " + member.displayName + "?")
                .setMessage("This removes " + member.displayName
                        + " from this organization and revokes access to its chats and tasks. "
                        + "Their account and existing message/task history will remain.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Remove", (dialog, which) -> {
                    if (!pendingRemovals.add(member.uid)) return;
                    renderMembers();
                    removalFacade.removeMember(organizationId, userId, member.uid,
                            (result, error) -> {
                                pendingRemovals.remove(member.uid);
                                if (error != null) {
                                    renderMembers();
                                    showError("Removing member", error);
                                } else {
                                    members.removeIf(item -> member.uid.equals(item.uid));
                                    renderMembers();
                                    Toast.makeText(this, member.displayName
                                            + " removed from organization", Toast.LENGTH_SHORT).show();
                                    loadMembers();
                                }
                            });
                })
                .show();
    }

    private void showError(String action, Exception error) {
        Toast.makeText(this, action + " failed: " + error.getMessage(),
                Toast.LENGTH_LONG).show();
    }
}
