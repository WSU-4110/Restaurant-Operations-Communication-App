# Andrew Haddad — Class Diagram

StaffLink — Accounts, Organizations, Join Codes, Role Page, Task List, Task Detail, and Leave Organization

```mermaid
classDiagram
    direction TB
    class MainActivity {
        -FirebaseAuth mAuth
        #onCreate(Bundle savedInstanceState) void
    }
    class SignUpActivity {
        -FirebaseAuth mAuth
        -FirebaseFirestore db
        #onCreate(Bundle savedInstanceState) void
    }
    class OrganizationsActivity {
        -FirebaseAuth auth
        -FirebaseFirestore db
        -LinearLayout organizationsContainer
        -ScrollView organizationsScrollView
        -TextView noOrganizationsText
        -TextView organizationHelpText
        -LinearLayout currentRow
        -boolean currentRowHasSpace
        #onCreate(Bundle savedInstanceState) void
        #onResume() void
        -confirmLogOut() void
        -loadOrganizations() void
        -addOrganizationToList(String organizationId, String organizationName, boolean owner) void
        -dp(int value) int
        -updateOrganizationVisibility() void
    }
    class CreateOrganizationActivity {
        -EditText organizationNameInput
        -Button createOrganizationButton
        -FirebaseAuth auth
        -FirebaseFirestore db
        #onCreate(Bundle savedInstanceState) void
        ~generateJoinCode() String$
        -createOrganization() void
    }
    class JoinOrganizationActivity {
        -EditText joinCodeInput
        -Button joinOrganizationButton
        -FirebaseAuth auth
        -FirebaseFirestore db
        #onCreate(Bundle savedInstanceState) void
        -joinOrganization() void
        -showError(String message) void
    }
    class OrganizationHomeActivity {
        -String organizationId
        -String organizationName
        -String currentJoinCode
        -FirebaseAuth auth
        -FirebaseFirestore db
        -ListenerRegistration organizationListener
        -ListenerRegistration memberListener
        -ListenerRegistration rolesListener
        -ListenerRegistration unreadListener
        -DocumentSnapshot organizationSnapshot
        -DocumentSnapshot memberSnapshot
        -QuerySnapshot rolesSnapshot
        #onCreate(Bundle savedInstanceState) void
        #onStart() void
        #onStop() void
        -syncMemberDisplayName() void
        -startListeners() void
        -stopListeners() void
        -renderHome() void
        -showRoleStatus(String text) void
        -createStatusView() TextView
        -renderRoleChats(LinearLayout container, TextView status, QuerySnapshot roles, RoleChatAccess access, boolean isAdmin) void
        -openRole(String roleId, String roleName) void
        -dp(int value) int
        -openChat(String roleId) void
        -updateAdminControls(boolean isAdmin, String joinCode) void
        -confirmLeaveOrganization() void
        -leaveOrganization() void
        -regenerateJoinCode() void
    }
    class OrganizationLeavePolicy {
        -OrganizationLeavePolicy()
        +check(String uid, String ownerId, String membershipRole) Result$
        +message(Result result) String$
    }
    class Result {
        <<enumeration>>
        ALLOWED
        NOT_SIGNED_IN
        OWNER_CANNOT_LEAVE
        NOT_A_MEMBER
    }
    class RoleActivity {
        -String organizationId
        -String organizationName
        -String roleId
        #onCreate(Bundle savedInstanceState) void
    }
    class TaskListActivity {
        -long COMPLETED_VISIBLE_MILLIS$
        -FirebaseFirestore db
        -String organizationId
        -String roleId
        -ListenerRegistration taskListener
        -LinearLayout openTasksContainer
        -LinearLayout completedTasksContainer
        -View completedTasksHeader
        -TextView openTasksCount
        -TextView completedTasksCount
        #onCreate(Bundle savedInstanceState) void
        #onStart() void
        #onStop() void
        -renderTasks(QuerySnapshot snapshot) void
        -createTaskView(Task task, LinearLayout parent) View
        ~stylePriorityChip(TextView chip, String priority) void$
        -dp(int value) int
        ~isCompletedVisible(Task task, long now) boolean$
        ~compareOpenTasks(Task a, Task b) int$
        ~openTasksInOrder(List~Task~ tasks) List~Task~$
        ~visibleCompletedTasks(List~Task~ tasks, long now) List~Task~$
        ~nameOrMember(String name) String$
        ~formatDate(Date date) String$
    }
    class TaskDetailActivity {
        -DocumentReference taskReference
        -ListenerRegistration taskListener
        -ListenerRegistration commentsListener
        -Task currentTask
        -Button completeButton
        -String organizationId
        -String roleId
        -String taskId
        -ImageButton postCommentButton
        -EditText commentInput
        -LinearLayout commentsContainer
        #onCreate(Bundle savedInstanceState) void
        #onStart() void
        #onStop() void
        -loadComments() void
        -initials(String name) String$
        -postComment() void
        -completeTask() void
        -showTask(Task task) void
    }
    class Task {
        +fromDocument(DocumentSnapshot document) Task$
        +isCompleted() boolean
        +getCompletedAt() Date
        +getState() TaskState
    }
    class TaskState {
        <<interface>>
        +getStatus() String
    }

    MainActivity ..> SignUpActivity : opens
    MainActivity ..> OrganizationsActivity : opens after log in
    SignUpActivity ..> MainActivity : finish() returns to log in
    OrganizationsActivity ..> CreateOrganizationActivity : opens
    OrganizationsActivity ..> JoinOrganizationActivity : opens
    OrganizationsActivity ..> OrganizationHomeActivity : opens
    OrganizationsActivity ..> MainActivity : log out
    OrganizationHomeActivity ..> OrganizationLeavePolicy : checks before leaving
    OrganizationHomeActivity ..> OrganizationsActivity : after leaving
    OrganizationLeavePolicy +-- Result
    OrganizationLeavePolicy ..> Result : returns
    OrganizationHomeActivity ..> RoleActivity : opens
    RoleActivity ..> TaskListActivity : opens
    TaskListActivity ..> TaskDetailActivity : opens
    TaskListActivity ..> Task : sorts and displays
    TaskDetailActivity --> Task : currentTask
    Task ..> TaskState : getState()
```
