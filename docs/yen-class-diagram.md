# Yen Vo — Class Diagrams

StaffLink — Task Completion and FR10 Receive Notifications

## 1. Task Completion — State Pattern

```mermaid
classDiagram
    class Task {
        -String status
        -String createdBy
        -String title
        +isCompleted() boolean
        +getState() TaskState
        +markCompleted(String completedBy, String completedByName) Map~String,Object~
        +getCreatedBy() String
        +getTitle() String
    }
    class TaskState {
        <<interface>>
        +complete(String completedBy, String completedByName) Map~String,Object~
        +getStatus() String
    }
    class PendingState {
        +complete(String completedBy, String completedByName) Map~String,Object~
        +getStatus() String
    }
    class CompletedState {
        +complete(String completedBy, String completedByName) Map~String,Object~
        +getStatus() String
    }
    class TaskDetailActivity {
        -Task currentTask
        -String organizationId
        -String roleId
        -String taskId
        -completeTask() void
    }
    TaskState <|.. PendingState
    TaskState <|.. CompletedState
    Task ..> TaskState : delegates completion
    Task ..> PendingState : creates
    Task ..> CompletedState : creates
    TaskDetailActivity --> Task : currentTask
```

Task chooses its state from the stored status when getState() is called. PendingState returns completion updates; CompletedState returns null to prevent repeated completion. TaskDetailActivity writes the completion and notification together in a Firestore batch. Task does not store a persistent TaskState field.

## 2. FR10 — Notification Model and Manager

```mermaid
classDiagram
    class Notification {
        -String id
        -String recipientId
        -String message
        -String type
        -boolean read
        +Notification(String id, String recipientId, String message, String type)
        +getId() String
        +getRecipientId() String
        +getMessage() String
        +getType() String
        +isRead() boolean
        +markAsRead() void
    }
    class NotificationManager {
        -List~Notification~ notifications
        +addNotification(Notification notification) void
        +getNotifications(String recipientId) List~Notification~
        +markAsRead(String notificationId) boolean
        +getUnreadCount(String recipientId) int
        +filterNotifications(String recipientId, String type) List~Notification~
        +clearNotifications(String recipientId) void
    }
    NotificationManager "1" o-- "0..*" Notification : stores
```

Notification represents a message and its read status. NotificationManager maintains an in-memory list, filters notifications, counts unread messages and marks messages as read. NotificationManagerTest tests six manager methods using JUnit. These classes are separate from the live Firestore notification screen.

## 3. FR10 — Live Notifications and Feature Integration

```mermaid
classDiagram
    direction TB
    class FirebaseNotificationService {
        -FirebaseFirestore db
        -FirebaseAuth auth
        -getCollection(String orgId) CollectionReference
        +sendNotification(String orgId, String recipientId, String message, String type) Task~DocumentReference~
        +listenForNotifications(String orgId, EventListener~QuerySnapshot~ listener) ListenerRegistration
        +markAsRead(String orgId, String notificationId) Task~Void~
        +deleteNotification(String orgId, String notificationId) Task~Void~
    }
    class NotificationsActivity {
        -FirebaseNotificationService notificationService
        -ListenerRegistration registration
        -LinearLayout notificationContainer
        -TextView unreadCount
        -String orgId
        #onCreate(Bundle savedInstanceState) void
        #onStart() void
        -loadNotifications() void
        -displayNotification(DocumentSnapshot document, boolean read) void
        #onStop() void
    }
    class InventoryIssueNotificationHelper {
        +String INVENTORY$
        +String ISSUE$
        -long LOW_STOCK_THRESHOLD$
        +isLowStock(long quantity) boolean$
        +lowStockMessage(String itemName) String$
        +flaggedInventoryMessage(String itemName) String$
        +issueReportedMessage(String issueTitle) String$
        +issueResolvedMessage(String issueTitle) String$
    }
    class CreateTaskActivity {
        -String organizationId
    }
    class OrganizationHomeActivity {
        -String organizationId
        #onCreate(Bundle savedInstanceState) void
    }
    class InventoryActivity {
        -saveInventoryItem() void
    }
    class CreateIssueActivity {
        -writeIssue(String title, String description, String category, String creatorId, String creatorName) void
    }
    class IssueDetailActivity {
        -resolveIssue() void
    }
    class TaskDetailActivity {
        -completeTask() void
    }
    class FirebaseFirestore {
        <<external>>
    }
    OrganizationHomeActivity ..> NotificationsActivity : opens
    NotificationsActivity --> FirebaseNotificationService : notificationService
    CreateTaskActivity ..> FirebaseNotificationService : sends assignment
    InventoryActivity ..> InventoryIssueNotificationHelper : checks stock and formats message
    CreateIssueActivity ..> InventoryIssueNotificationHelper : formats reported message
    IssueDetailActivity ..> InventoryIssueNotificationHelper : formats resolved message
    FirebaseNotificationService --> FirebaseFirestore : db
    TaskDetailActivity ..> FirebaseFirestore : completion batch
    InventoryActivity ..> FirebaseFirestore : inventory batch
    CreateIssueActivity ..> FirebaseFirestore : issue report batch
    IssueDetailActivity ..> FirebaseFirestore : resolution transaction
```

The service listens for notifications belonging to the signed-in recipient and updates their read status. NotificationsActivity displays Firestore documents directly and calculates the unread count. The Task return types in FirebaseNotificationService are Google Play Services asynchronous tasks, not the StaffLink Task model.

Task assignment uses the service. Task completion, low inventory, issue reporting and issue resolution write notifications directly alongside the corresponding Firestore operation. The helper detects quantities from 0 through 5 inclusive and formats messages. Issue reporting and low inventory notify the owner; issue resolution notifies the original reporter. The flaggedInventoryMessage method exists, but this diagram does not claim a working flagged-inventory trigger. InventoryIssueNotificationHelperTest covers the threshold and message formatting. Firestore rules provide authorization and data validation but are not Java classes.

## Source References

- [Task assignment and completion notifications — PR #34](https://github.com/WSU-4110/Restaurant-Operations-Communication-App/pull/34)
- [Inventory and issue notifications — PR #43](https://github.com/WSU-4110/Restaurant-Operations-Communication-App/pull/43)
- [Java source on main](https://github.com/WSU-4110/Restaurant-Operations-Communication-App/tree/main/app/src/main/java/com/example/stafflink)
- [JUnit tests on main](https://github.com/WSU-4110/Restaurant-Operations-Communication-App/tree/main/app/src/test/java/com/example/stafflink)
