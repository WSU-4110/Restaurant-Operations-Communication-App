# Jaafar Yazbek — Class Diagrams

StaffLink — Add Inventory Item and Task Comments

## 1. Add Inventory Item — Inventory Management

```mermaid
classDiagram
    direction TB
    class OrganizationHomeActivity {
        -String organizationId
        #onCreate(Bundle savedInstanceState) void
    }
    class InventoryActivity {
        -CollectionReference inventoryReference
        -ListenerRegistration inventoryListener
        -int PAGE_SIZE$
        -int inventoryLimit
        -LinearLayout addItemForm
        -LinearLayout inventoryItemsContainer
        -EditText nameInput
        -EditText quantityInput
        -EditText categoryInput
        -EditText descriptionInput
        -Button saveButton
        -Task~?~ pendingSave
        #onCreate(Bundle savedInstanceState) void
        #onStart() void
        #onStop() void
        -saveInventoryItem() void
        -observePendingSave() void
        -loadInventory() void
        -showMessage(String message) void
    }
    class InventoryIssueNotificationHelper {
        -long LOW_STOCK_THRESHOLD$
        +isLowStock(long quantity) boolean$
        +lowStockMessage(String itemName) String$
    }
    class FirebaseFirestore {
        <<external>>
    }
    class CollectionReference {
        <<external>>
    }
    class ListenerRegistration {
        <<external>>
        +remove() void
    }
    class WriteBatch {
        <<external>>
    }
    OrganizationHomeActivity ..> InventoryActivity : opens
    InventoryActivity --> CollectionReference : inventoryReference
    InventoryActivity --> ListenerRegistration : inventoryListener
    InventoryActivity ..> FirebaseFirestore : accesses inventory
    InventoryActivity ..> WriteBatch : saves item and optional notification
    InventoryActivity ..> InventoryIssueNotificationHelper : checks low stock
```

OrganizationHomeActivity opens InventoryActivity and passes the organization ID. InventoryActivity validates the item name, quantity, category and description before saving. Inventory items are represented as maps and Firestore documents, rather than a separate Java model in this implementation. A snapshot listener refreshes the inventory list when data changes. The list initially displays up to 20 items and supports loading more. The save button is disabled during a pending save to prevent repeated submissions.

The merged implementation also uses the shared notification helper to detect quantities from 0 to 5 and includes the notification in the same Firestore batch as the item. This is an integration with Yen's notification feature, not a separate contribution of mine. Low-stock saves currently encounter a Firestore permission error in the shared deployed database; a quantity of 10 saved successfully during manual testing. The notification integration is shown as implemented in the source, not as a verified successful runtime behavior.

## 2. Task Comments — Real-Time Updates

```mermaid
classDiagram
    direction TB
    class TaskListActivity {
        -String organizationId
        -String roleId
    }
    class TaskDetailActivity {
        -DocumentReference taskReference
        -ListenerRegistration taskListener
        -ListenerRegistration commentsListener
        -String organizationId
        -String roleId
        -String taskId
        -Button postCommentButton
        -EditText commentInput
        -LinearLayout commentsContainer
        #onCreate(Bundle savedInstanceState) void
        #onStart() void
        #onStop() void
        -loadComments() void
        -postComment() void
    }
    class ProfileName {
        +load(FirebaseFirestore db, String uid, Consumer~String~ onLoaded) void$
    }
    class DocumentReference {
        <<external>>
    }
    class FirebaseFirestore {
        <<external>>
    }
    class FirebaseAuth {
        <<external>>
    }
    class ListenerRegistration {
        <<external>>
        +remove() void
    }
    TaskListActivity ..> TaskDetailActivity : opens task details
    TaskDetailActivity --> DocumentReference : taskReference
    TaskDetailActivity --> ListenerRegistration : commentsListener and taskListener
    TaskDetailActivity ..> ProfileName : loads author name
    TaskDetailActivity ..> FirebaseAuth : identifies signed-in user
    TaskDetailActivity ..> FirebaseFirestore : accesses task and comments
    ProfileName ..> FirebaseFirestore : reads user profile
```

TaskDetailActivity lets signed-in users post comments on a task and view existing comments. The postComment method checks that the comment is not empty, loads the author's display name through ProfileName and saves the comment in the task's Firestore comments collection. The loadComments method registers a snapshot listener and displays comments in creation order. The listener is removed in onStop. The snapshot listener provides observer-style updates without requiring a custom observer interface or a separate Comment class.

## Source References

- [Add Inventory Item feature — PR #37](https://github.com/WSU-4110/Restaurant-Operations-Communication-App/pull/37)
- [Add task comments feature — PR #29](https://github.com/WSU-4110/Restaurant-Operations-Communication-App/pull/29)
- [InventoryActivity.java](https://github.com/WSU-4110/Restaurant-Operations-Communication-App/blob/main/app/src/main/java/com/example/stafflink/InventoryActivity.java)
- [OrganizationHomeActivity.java](https://github.com/WSU-4110/Restaurant-Operations-Communication-App/blob/main/app/src/main/java/com/example/stafflink/OrganizationHomeActivity.java)
- [TaskDetailActivity.java](https://github.com/WSU-4110/Restaurant-Operations-Communication-App/blob/main/app/src/main/java/com/example/stafflink/TaskDetailActivity.java)

Only members relevant to these features are shown in shared and external classes. Android XML layouts and Firestore security rules are not Java classes and are excluded from the diagrams. The pendingSave Task type refers to Google Play Services, not the StaffLink Task model.
