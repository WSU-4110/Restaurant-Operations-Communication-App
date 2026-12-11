
const fs = require("fs");
const path = require("path");

const {
    initializeTestEnvironment,
    assertSucceeds,
    assertFails
} = require("@firebase/rules-unit-testing");

const {
    doc,
    setDoc,
    getDoc,
    writeBatch,
    serverTimestamp
} = require("firebase/firestore");

const PROJECT_ID = "demo-stafflink";
const ORG_ID = "inventory-test-org";

let testEnv;

async function seedData() {
    await testEnv.withSecurityRulesDisabled(async context => {
        const db = context.firestore();

        await setDoc(doc(db, "organizations", ORG_ID), {
            name: "Test Restaurant",
            ownerId: "owner123"
        });

        const members = {
            owner123: "owner",
            manager456: "manager",
            employee789: "employee",
            employee999: "employee"
        };

        for (const [uid, role] of Object.entries(members)) {
            await setDoc(
                doc(db, "organizations", ORG_ID, "members", uid),
                { role: role }
            );
        }
    });
}

async function resetData() {
    await testEnv.clearFirestore();
    await seedData();
}

function addInventory(db, senderId, quantity, options = {}) {

    const batch = writeBatch(db);

    const itemRef = doc(
        db, "organizations", ORG_ID,
        "inventory", "item1"
    );

    const notificationRef = doc(
        db, "organizations", ORG_ID,
        "notifications", "inventory_low_item1"
    );

    if (options.createItem !== false) {
        batch.set(itemRef, {
            name: "Chicken",
            quantity: quantity,
            category: "Food",
            description: "Kitchen inventory",
            createdBy: senderId,
            createdAt: serverTimestamp()
        });
    }

    if (options.sendNotification !== false) {
        batch.set(notificationRef, {
            recipientId: "owner123",
            senderId: senderId,
            message: "Low stock alert: Chicken",
            type: "INVENTORY",
            read: false,
            createdAt: serverTimestamp(),
            inventoryId: "item1",
            ...options.notification
        });
    }

    return batch.commit();
}

async function runTests() {

    testEnv = await initializeTestEnvironment({
        projectId: PROJECT_ID,
        firestore: {
            host: "127.0.0.1",
            port: 8080,
            rules: fs.readFileSync(
                path.join(__dirname, "../firestore.rules"),
                "utf8"
            )
        }
    });

    try {

        const employee = testEnv
            .authenticatedContext("employee789").firestore();

        const owner = testEnv
            .authenticatedContext("owner123").firestore();

        const outsider = testEnv
            .authenticatedContext("outsider123").firestore();

        // Test 1
        await resetData();

        await assertSucceeds(
            addInventory(employee, "employee789", 0)
        );

        console.log("PASS 1: Zero stock notification allowed");

        // Test 2
        await resetData();

        await assertSucceeds(
            addInventory(employee, "employee789", 5)
        );

        console.log("PASS 2: Low stock notification allowed");

        // Test 3
        await resetData();

        await assertFails(
            addInventory(employee, "employee789", 6)
        );

        console.log("PASS 3: Above-threshold notification denied");

        // Test 4
        await resetData();

        await assertSucceeds(
            addInventory(employee, "employee789", 10, {
                sendNotification: false
            })
        );

        console.log("PASS 4: Normal inventory creation allowed");

        // Test 5
        await resetData();

        await assertFails(
            addInventory(employee, "employee789", -1, {
                sendNotification: false
            })
        );

        console.log("PASS 5: Negative quantity denied");

        // Test 6
        await resetData();

        await assertFails(
            addInventory(employee, "employee789", 2, {
                createItem: false
            })
        );

        console.log("PASS 6: Notification without inventory denied");

        // Test 7
        await resetData();

        await assertFails(
            addInventory(employee, "employee789", 2, {
                notification: {
                    recipientId: "employee999"
                }
            })
        );

        console.log("PASS 7: Incorrect recipient denied");

        // Test 8
        await resetData();

        await assertFails(
            addInventory(employee, "employee789", 2, {
                notification: {
                    message: "Fake inventory alert"
                }
            })
        );

        console.log("PASS 8: Fabricated message denied");

        // Test 9
        await resetData();

        await assertFails(
            addInventory(employee, "employee789", 2, {
                notification: {
                    senderId: "owner123"
                }
            })
        );

        console.log("PASS 9: Sender impersonation denied");

        // Test 10
        await resetData();

        await assertSucceeds(
            addInventory(employee, "employee789", 2)
        );

        await assertFails(
            addInventory(employee, "employee789", 2, {
                createItem: false
            })
        );

        console.log("PASS 10: Duplicate notification denied");

        // Test 11
        await resetData();

        await assertFails(
            addInventory(outsider, "outsider123", 2)
        );

        console.log("PASS 11: Unauthorized outsider denied");

        // Test 12
        await resetData();

        await assertSucceeds(
            addInventory(employee, "employee789", 2)
        );

        await assertSucceeds(
            getDoc(doc(
                owner,
                "organizations", ORG_ID,
                "notifications", "inventory_low_item1"
            ))
        );

        console.log("PASS 12: Owner can read inventory notification");

        console.log(
            "\nALL 12 INVENTORY NOTIFICATION SECURITY TESTS PASSED"
        );

    } finally {
        await testEnv.cleanup();
    }
}

runTests().catch(error => {
    console.error("TEST FAILED:", error);
    process.exitCode = 1;
});
