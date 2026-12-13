
package com.example.stafflink;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.WriteBatch;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.HashMap;
import java.util.Map;

public class InventoryActivity extends AppCompatActivity {

    private CollectionReference inventoryReference;
    private ListenerRegistration inventoryListener;
    private static final int PAGE_SIZE = 20;
    private int inventoryLimit = PAGE_SIZE;
    private LinearLayout addItemForm;
    private LinearLayout inventoryItemsContainer;

    private EditText nameInput;
    private EditText quantityInput;
    private EditText categoryInput;
    private EditText descriptionInput;

    private Button saveButton;
    private com.google.android.gms.tasks.Task<?> pendingSave;
    private void observePendingSave() {
        if (pendingSave == null) return;

        saveButton.setEnabled(false);

        pendingSave.addOnCompleteListener(this, task -> {
            pendingSave = null;
            saveButton.setEnabled(true);

            if (task.isSuccessful()) {
                nameInput.setText("");
                quantityInput.setText("");
                categoryInput.setText("");
                descriptionInput.setText("");
                addItemForm.setVisibility(View.GONE);

                Toast.makeText(this,
                        "Inventory item added successfully",
                        Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this,
                        "Couldn't save the item. Please try again.",
                        Toast.LENGTH_LONG).show();
            }
        });
    }



    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_inventory);

        String organizationId =
                getIntent().getStringExtra("organizationId");

        if (organizationId == null ||
                organizationId.trim().isEmpty()) {
            Toast.makeText(this,
                    "Organization not found",
                    Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        inventoryReference = FirebaseFirestore.getInstance()
                .collection("organizations")
                .document(organizationId)
                .collection("inventory");

        addItemForm = findViewById(R.id.addItemForm);
        inventoryItemsContainer =
                findViewById(R.id.inventoryItemsContainer);

        nameInput = findViewById(R.id.inventoryNameInput);
        quantityInput = findViewById(R.id.inventoryQuantityInput);
        categoryInput = findViewById(R.id.inventoryCategoryInput);
        descriptionInput =
                findViewById(R.id.inventoryDescriptionInput);

        saveButton = findViewById(R.id.saveInventoryItemButton);

        Button addButton =
                findViewById(R.id.addInventoryItemButton);

        addButton.setOnClickListener(v -> {
            if (addItemForm.getVisibility() == View.GONE) {
                addItemForm.setVisibility(View.VISIBLE);
            } else {
                addItemForm.setVisibility(View.GONE);
            }
        });

        saveButton.setOnClickListener(v -> saveInventoryItem());
        findViewById(R.id.backButton).setOnClickListener(v -> finish());
    }

    private void saveInventoryItem() {

        String name = nameInput.getText().toString().trim();
        String quantityText =
                quantityInput.getText().toString().trim();
        String category =
                categoryInput.getText().toString().trim();
        String description =
                descriptionInput.getText().toString().trim();

        if (name.isEmpty()) {
            nameInput.setError("Enter item name");
            return;
        }

        if (name.length() > 100) {
            nameInput.setError("Maximum 100 characters");
            return;
        }

        if (category.isEmpty()) {
            categoryInput.setError("Enter category");
            return;
        }

        if (category.length() > 100) {
            categoryInput.setError("Maximum 100 characters");
            return;
        }

        if (description.length() > 2000) {
            descriptionInput.setError("Maximum 2000 characters");
            return;
        }

        long quantity;

        try {
            quantity = Long.parseLong(quantityText);

            if (quantity < 0 || quantity > 10000) {
                quantityInput.setError("Enter a quantity between 0 and 10000");
                return;
            }

        } catch (NumberFormatException e) {
            quantityInput.setError("Enter a valid quantity");
            return;
        }

        FirebaseUser user =
                FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            Toast.makeText(this,
                    "Please log in first",
                    Toast.LENGTH_LONG).show();
            return;
        }

        Map<String, Object> item = new HashMap<>();

        item.put("name", name);
        item.put("quantity", quantity);
        item.put("category", category);
        item.put("description", description);
        item.put("createdBy", user.getUid());
        item.put("createdAt", FieldValue.serverTimestamp());

        saveButton.setEnabled(false);


        FirebaseFirestore db = FirebaseFirestore.getInstance();

        DocumentReference orgRef = inventoryReference.getParent();
        DocumentReference itemRef = inventoryReference.document();

        pendingSave = orgRef.get().continueWithTask(task -> {

                    String ownerId = task.getResult().getString("ownerId");

                    WriteBatch batch = db.batch();
                    batch.set(itemRef, item);

                    if (InventoryIssueNotificationHelper.isLowStock(quantity)) {

                        DocumentReference notificationRef = orgRef
                                .collection("notifications")
                                .document("inventory_low_" + itemRef.getId());

                        Map<String, Object> notification = new HashMap<>();

                        notification.put("recipientId", ownerId);
                        notification.put("senderId", user.getUid());
                        notification.put("message",
                                InventoryIssueNotificationHelper.lowStockMessage(name));
                        notification.put("type", "INVENTORY");
                        notification.put("read", false);
                        notification.put("createdAt", FieldValue.serverTimestamp());
                        notification.put("inventoryId", itemRef.getId());

                        batch.set(notificationRef, notification);
                    }

                    return batch.commit();
                });
        observePendingSave();
    }

    @Override
    protected void onStart() {
        super.onStart();
        observePendingSave();
        loadInventory();
    }

    private void loadInventory() {
        if (inventoryReference == null) {
            return;
        }

        if (inventoryListener != null) {
            inventoryListener.remove();
            inventoryListener = null;
        }

        inventoryListener = inventoryReference
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(inventoryLimit + 1)
                .addSnapshotListener((snapshot, error) -> {

                    if (error != null) {
                        showMessage("Couldn't load inventory. Please try again.");
                        return;
                    }

                    inventoryItemsContainer.removeAllViews();

                    if (snapshot == null || snapshot.isEmpty()) {
                        showMessage("No inventory items yet.");
                        return;
                    }

                    int displayedCount = 0;

                    for (DocumentSnapshot document :
                            snapshot.getDocuments()) {

                        if (displayedCount >= inventoryLimit) {
                            break;
                        }

                        displayedCount++;

                        String name = document.getString("name");
                        String category =
                                document.getString("category");
                        String description =
                                document.getString("description");
                        Long quantity =
                                document.getLong("quantity");

                        if (name == null) {
                            continue;
                        }

                        TextView itemView = new TextView(this);

                        itemView.setText(
                                name
                                        + "\nQuantity: "
                                        + (quantity == null ? "Unavailable" : quantity.toString())
                                        + "\nCategory: "
                                        + (category == null ? "" : category)
                                        + "\nDescription: "
                                        + (description == null ? "" : description)
                        );

                        itemView.setTextSize(15);
                        itemView.setTextColor(getColor(R.color.text_primary));
                        int padding = Math.round(16 * getResources().getDisplayMetrics().density);
                        itemView.setPadding(padding, padding, padding, padding);
                        itemView.setBackgroundResource(R.drawable.organization_button_background);

                        LinearLayout.LayoutParams params =
                                new LinearLayout.LayoutParams(
                                        LinearLayout.LayoutParams.MATCH_PARENT,
                                        LinearLayout.LayoutParams.WRAP_CONTENT
                                );

                        params.bottomMargin = Math.round(10 * getResources().getDisplayMetrics().density);

                        inventoryItemsContainer.addView(
                                itemView, params);
                    }
                    if (snapshot.size() > inventoryLimit) {
                        Button loadMoreButton = new Button(this);
                        loadMoreButton.setText("Load More");

                        loadMoreButton.setOnClickListener(v -> {
                            inventoryLimit += PAGE_SIZE;
                            loadInventory();
                        });

                        inventoryItemsContainer.addView(loadMoreButton);
                    }
                });
    }

    private void showMessage(String message) {
        TextView textView = new TextView(this);
        textView.setText(message);
        textView.setTextSize(16);
        inventoryItemsContainer.addView(textView);
    }

    @Override
    protected void onStop() {
        if (inventoryListener != null) {
            inventoryListener.remove();
            inventoryListener = null;
        }

        super.onStop();
    }
}
