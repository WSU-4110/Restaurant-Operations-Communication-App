```mermaid
classDiagram
    direction LR

    class ManageRolesActivity {
        -String organizationId
        -String ownerId
        -String userId
        -boolean currentUserIsOwner
        -RoleManagementFacade roleFacade
        -MemberRemovalFacade removalFacade
        -List~RoleRecord~ roles
        -List~MemberRecord~ members
        -Set~String~ pendingRemovals
        #onCreate(Bundle savedInstanceState) void
        -verifyAdminThenLoad() void
        -loadRoles() void
        -loadMembers() void
        -showRoleDialog(RoleRecord role) void
        -showMemberDialog(MemberRecord member) void
        -confirmRemoveMember(MemberRecord member) void
    }

    class RoleManagementFacade {
        -OrganizationPermissionService permissions
        -RoleRepository roles
        -MembershipRepository members
        +verifyAdmin(orgId, actorId, callback) void
        +loadRoles(orgId, callback) void
        +loadMembers(orgId, callback) void
        +createRole(orgId, actorId, name, viewChat, sendChat, callback) void
        +editRole(orgId, actorId, roleId, name, viewChat, sendChat, callback) void
        +archiveRole(orgId, actorId, roleId, callback) void
        +saveMemberRoles(orgId, actorId, memberId, selectedIds, makeManager, callback) void
        ~validatedAssignments(member, activeRoles, selectedIds) List~String~$
    }

    class MemberRemovalFacade {
        -OrganizationPermissionService permissions
        -MembershipRepository members
        +removeMember(orgId, actorId, targetUid, callback) void
    }

    class OrganizationPermissionService {
        -FirebaseFirestore db
        +requireAdmin(organizationId, actorId, callback) void
    }

    class AdminAccess {
        <<nested in OrganizationPermissionService>>
        +String ownerId
        +boolean isOwner
    }

    class RoleRepository {
        -FirebaseFirestore db
        +listActive(orgId, callback) void
        +getRole(orgId, roleId, callback) void
        +nameExists(orgId, proposedName, excludedRoleId, callback) void
        +createRole(orgId, actorId, name, viewChat, sendChat, callback) void
        +updateRole(orgId, roleId, name, viewChat, sendChat, callback) void
        +archiveRole(orgId, roleId, callback) void
    }

    class RoleRecord {
        <<nested in RoleRepository>>
        +String id
        +String name
        +boolean viewChat
        +boolean sendChat
        +boolean archived
    }

    class MembershipRepository {
        -FirebaseFirestore db
        +listMembers(orgId, callback) void
        +getMember(orgId, uid, callback) void
        +updateAssignment(orgId, uid, ids, membershipType, callback) void
        +removeMembership(orgId, uid, callback) void
    }

    class MemberRecord {
        <<nested in MembershipRepository>>
        +String uid
        +String membershipType
        +List~String~ roleIds
        +String displayName
    }

    ManageRolesActivity --> RoleManagementFacade : roleFacade
    ManageRolesActivity --> MemberRemovalFacade : removalFacade
    RoleManagementFacade --> OrganizationPermissionService : permissions
    RoleManagementFacade --> RoleRepository : roles
    RoleManagementFacade --> MembershipRepository : members
    MemberRemovalFacade --> OrganizationPermissionService : permissions
    MemberRemovalFacade --> MembershipRepository : members
    OrganizationPermissionService ..> AdminAccess : returns
    RoleRepository ..> RoleRecord : returns
    MembershipRepository ..> MemberRecord : returns
    ```
