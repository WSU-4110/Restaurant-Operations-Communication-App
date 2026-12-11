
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
const ORG_ID = "issue-reported-test-org";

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

            await setDoc(doc(db, "users", uid), {
                firstName: "Test",
                lastName: "User"
            });
        }
    });
}

async function resetData() {
    await testEnv.clearFirestore();
    await seedData();
}

function reportIssue(db, senderId, options = {}) {

    const batch = writeBatch(db);

    const issueRef = doc(
        db, "organizations", ORG_ID, "issues", "issue1"
    );

    const notificationRef = doc(
        db, "organizations", ORG_ID, "notifications",
        "issue_reported_issue1"
    );

    if (options.createIssue !== false) {
        batch.set(issueRef, {
            title: "Broken refrigerator",
            description: "Refrigerator is not cooling",
            category: options.category ?? "Equipment",
            createdBy: senderId,
            createdByName: options.createdByName ?? "Test User",
            createdAt: serverTimestamp(),
            status: "open"
        });
    }

    if (options.createNotification !== false) {
        batch.set(notificationRef, {
        recipientId: "owner123",
        senderId: senderId,
        message: "New issue reported: Broken refrigerator",
        type: "ISSUE",
        read: false,
        createdAt: serverTimestamp(),
        issueId: "issue1",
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

        const manager = testEnv
            .authenticatedContext("manager456").firestore();

        const owner = testEnv
            .authenticatedContext("owner123").firestore();

        const outsider = testEnv
            .authenticatedContext("outsider123").firestore();

        // Test 1
        await resetData();

        await assertSucceeds(
            reportIssue(employee, "employee789")
        );

        console.log("PASS 1: Employee reports issue and notifies owner");

        // Test 2
        await resetData();

        await assertSucceeds(
            reportIssue(manager, "manager456")
        );

        console.log("PASS 2: Manager reports issue and notifies owner");

        // Test 3
        await resetData();

        await assertSucceeds(
            reportIssue(owner, "owner123")
        );

        console.log("PASS 3: Owner can report issue");

        // Test 4
        await resetData();

        await assertFails(
            reportIssue(employee, "employee789", {
                createIssue: false
            })
        );

        console.log("PASS 4: Notification without issue denied");

        // Test 5
        await resetData();

        await assertFails(
            reportIssue(employee, "employee789", {
                notification: {
                    recipientId: "employee999"
                }
            })
        );

        console.log("PASS 5: Incorrect recipient denied");

        // Test 6
        await resetData();

        await assertFails(
            reportIssue(employee, "employee789", {
                notification: {
                    message: "Fake notification"
                }
            })
        );

        console.log("PASS 6: Fabricated message denied");

        // Test 7
        await resetData();

        await assertFails(
            reportIssue(employee, "employee789", {
                notification: {
                    senderId: "owner123"
                }
            })
        );

        console.log("PASS 7: Sender impersonation denied");

        // Test 8
        await resetData();

        await assertSucceeds(
            reportIssue(employee, "employee789")
        );

        await assertFails(
            reportIssue(employee, "employee789", {
                createIssue: false
            })
        );

        console.log("PASS 8: Duplicate notification denied");

        // Test 9
        await resetData();

        await assertFails(
            reportIssue(outsider, "outsider123")
        );

        console.log("PASS 9: Unauthorized outsider denied");

        // Test 10
        await resetData();

        await assertSucceeds(
            reportIssue(employee, "employee789")
        );

        await assertSucceeds(
            getDoc(doc(
                owner,
                "organizations", ORG_ID,
                "notifications", "issue_reported_issue1"
            ))
        );

        console.log("PASS 10: Owner can read notification");

        // Test 11
        await resetData();

        await assertSucceeds(
            reportIssue(employee, "employee789", {
                category: "Safety"
            })
        );

        console.log("PASS 11: Valid category allowed");

        // Test 12
        await resetData();

        await assertFails(
            reportIssue(employee, "employee789", {
                category: "Invalid Category"
            })
        );

        console.log("PASS 12: Invalid category denied");

        // Test 13
        await resetData();

        await assertFails(
            reportIssue(employee, "employee789", {
                createNotification: false
            })
        );

        console.log("PASS 13: Issue without notification denied");

        // Test 14
        await resetData();

        await assertSucceeds(
            reportIssue(employee, "employee789", {
                createdByName: "Test User"
            })
        );

        console.log("PASS 14: Correct reporter name allowed");

        // Test 15
        await resetData();

        await assertFails(
            reportIssue(employee, "employee789", {
                createdByName: "Fake Name"
            })
        );

        console.log("PASS 15: Fabricated reporter name denied");

        // Test 16
        await resetData();

        await testEnv.withSecurityRulesDisabled(async context => {
            await setDoc(
                doc(context.firestore(), "users", "employee789"),
                {}
            );
        });

        await assertFails(
            reportIssue(employee, "employee789")
        );

        console.log("PASS 16: Missing profile name denied");

        console.log(
            "\nALL 16 ISSUE REPORTED SECURITY TESTS PASSED"
        );

    } finally {
        await testEnv.cleanup();
    }
}

runTests().catch(error => {
    console.error("TEST FAILED:", error);
    process.exitCode = 1;
});
