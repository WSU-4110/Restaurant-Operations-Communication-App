package com.example.stafflink;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class RoleManagementFacade {
    private final OrganizationPermissionService permissions;
    private final RoleRepository roles;
    private final MembershipRepository members;

    public RoleManagementFacade(OrganizationPermissionService permissions,
                                RoleRepository roles, MembershipRepository members) {
        this.permissions = permissions;
        this.roles = roles;
        this.members = members;
    }

    public void verifyAdmin(String orgId, String actorId,
                            OperationCallback<OrganizationPermissionService.AdminAccess> callback) {
        permissions.requireAdmin(orgId, actorId, callback);
    }

    public void loadRoles(String orgId, OperationCallback<List<RoleRepository.RoleRecord>> callback) {
        roles.listActive(orgId, callback);
    }

    public void loadMembers(String orgId,
                            OperationCallback<List<MembershipRepository.MemberRecord>> callback) {
        members.listMembers(orgId, callback);
    }

    private static String validatedName(String name) {
        String normalized = name == null ? "" : name.trim().replaceAll("\\s+", " ");
        if (normalized.isEmpty()) throw new IllegalArgumentException("Enter a name");
        if (normalized.length() > 40) {
            throw new IllegalArgumentException("Role name must be 40 characters or less");
        }
        if (normalized.equalsIgnoreCase("owner") || normalized.equalsIgnoreCase("manager")) {
            throw new IllegalArgumentException("Role name already exists or is reserved");
        }
        return normalized;
    }

    private void saveRole(String orgId, String actorId, String roleIdOrNull,
                          String rawName, boolean viewChat, boolean sendChat,
                          OperationCallback<Void> callback) {
        final String name;
        try {
            name = validatedName(rawName);
        } catch (IllegalArgumentException e) {
            callback.onComplete(null, e);
            return;
        }
        permissions.requireAdmin(orgId, actorId, (access, authError) -> {
            if (authError != null) {
                callback.onComplete(null, authError);
                return;
            }
            OperationCallback<Void> checkedSave = (unused, lookupError) -> {
                if (lookupError != null) {
                    callback.onComplete(null, lookupError);
                    return;
                }
                roles.nameExists(orgId, name, roleIdOrNull, (exists, duplicateError) -> {
                    if (duplicateError != null) {
                        callback.onComplete(null, duplicateError);
                    } else if (Boolean.TRUE.equals(exists)) {
                        callback.onComplete(null, new IllegalArgumentException(
                                "Role name already exists or is reserved"));
                    } else if (roleIdOrNull == null) {
                        roles.createRole(orgId, actorId, name, viewChat, sendChat, callback);
                    } else {
                        roles.updateRole(orgId, roleIdOrNull, name, viewChat, sendChat, callback);
                    }
                });
            };

            if (roleIdOrNull == null) {
                checkedSave.onComplete(null, null);
            } else {
                // Editing an archived or removed role is not allowed.
                roles.getRole(orgId, roleIdOrNull, (role, lookupError) -> {
                    if (lookupError != null) checkedSave.onComplete(null, lookupError);
                    else if (role == null || role.archived) {
                        checkedSave.onComplete(null, new IllegalStateException("Role is no longer active"));
                    } else checkedSave.onComplete(null, null);
                });
            }
        });
    }

    public void createRole(String orgId, String actorId, String name,
                           boolean viewChat, boolean sendChat, OperationCallback<Void> callback) {
        saveRole(orgId, actorId, null, name, viewChat, sendChat, callback);
    }

    public void editRole(String orgId, String actorId, String roleId, String name,
                         boolean viewChat, boolean sendChat, OperationCallback<Void> callback) {
        if (roleId == null || roleId.trim().isEmpty()) {
            callback.onComplete(null, new IllegalArgumentException("Missing role ID"));
            return;
        }
        saveRole(orgId, actorId, roleId, name, viewChat, sendChat, callback);
    }

    public void archiveRole(String orgId, String actorId, String roleId,
                            OperationCallback<Void> callback) {
        // Review #6: Match editRole's input validation before the Firestore lookup.
        if (roleId == null || roleId.trim().isEmpty()) {
            callback.onComplete(null, new IllegalArgumentException("Missing role ID"));
            return;
        }
        permissions.requireAdmin(orgId, actorId, (access, authError) -> {
            if (authError != null) {
                callback.onComplete(null, authError);
                return;
            }
            roles.getRole(orgId, roleId, (record, lookupError) -> {
                if (lookupError != null) callback.onComplete(null, lookupError);
                else if (record == null || record.archived) {
                    callback.onComplete(null, new IllegalStateException("Role is no longer active"));
                } else roles.archiveRole(orgId, roleId, callback);
            });
        });
    }

    public void saveMemberRoles(String orgId, String actorId, String memberId,
                                List<String> selectedActiveRoleIds, boolean makeManager,
                                OperationCallback<Void> callback) {
        permissions.requireAdmin(orgId, actorId, (admin, authError) -> {
            if (authError != null) {
                callback.onComplete(null, authError);
                return;
            }
            if (memberId == null || memberId.equals(admin.ownerId)) {
                callback.onComplete(null, new SecurityException("The organization owner cannot be modified"));
                return;
            }
            members.getMember(orgId, memberId, (member, memberError) -> {
                if (memberError != null) {
                    callback.onComplete(null, memberError);
                    return;
                }
                if (member == null || "owner".equals(member.membershipType)) {
                    callback.onComplete(null, new IllegalStateException("Member is not available"));
                    return;
                }
                roles.listActive(orgId, (activeRoles, rolesError) -> {
                    if (rolesError != null) {
                        callback.onComplete(null, rolesError);
                        return;
                    }
                    final List<String> ids;
                    try {
                        // Review #5: Keep async database calls here, and isolate
                        // role-selection validation in a single testable helper.
                        ids = validatedAssignments(member, activeRoles, selectedActiveRoleIds);
                    } catch (IllegalArgumentException e) {
                        callback.onComplete(null, e);
                        return;
                    }
                    String membershipType = admin.isOwner
                            ? (makeManager ? "manager" : "employee") : null;
                    members.updateAssignment(orgId, memberId, ids, membershipType, callback);
                });
            });
        });
    }

    static List<String> validatedAssignments(MembershipRepository.MemberRecord member,
                                             List<RoleRepository.RoleRecord> activeRoles,
                                             List<String> selectedActiveRoleIds) {
        Set<String> validActive = new HashSet<>();
        for (RoleRepository.RoleRecord role : activeRoles) validActive.add(role.id);

        LinkedHashSet<String> ids = new LinkedHashSet<>();
        for (String id : member.roleIds) {
            if (!validActive.contains(id)) ids.add(id);
        }
        if (selectedActiveRoleIds != null) {
            for (String id : selectedActiveRoleIds) {
                if (!validActive.contains(id)) {
                    throw new IllegalArgumentException(
                            "Role list changed. Reopen the member and try again.");
                }
                ids.add(id);
            }
        }
        if (ids.size() > 20) {
            throw new IllegalArgumentException("A member can have at most 20 roles");
        }
        return new ArrayList<>(ids);
    }
}
