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
const ORG_ID = "issue-test-org";

let testEnv;

async function seedData() {
    await testEnv.withSecurityRulesDisabled(async (context) => {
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

        await setDoc(
            doc(db, "organizations", ORG_ID, "issues", "issue1"),
            {
                title: "Broken refrigerator",
                description: "Refrigerator is not cooling",
                category: "Equipment",
                createdBy: "employee789",
                createdByName: "Employee",
                createdAt: serverTimestamp(),
                status: "open"
            }
        );
    });
}

function resolveIssue(db, senderId, options = {}) {
    const batch = writeBatch(db);

    const issueRef = doc(
        db, "organizations", ORG_ID, "issues", "issue1"
    );

    const notificationRef = doc(
        db, "organizations", ORG_ID, "notifications",
        "issue_resolved_issue1"
    );

    if (options.resolve !== false) {
        batch.update(issueRef, {
            status: "resolved",
            resolvedBy: senderId,
            resolvedByName: "Test User",
            resolvedAt: serverTimestamp()
        });
    }

    batch.set(notificationRef, {
        recipientId: "employee789",
        senderId: senderId,
        message: "Issue resolved: Broken refrigerator",
        type: "ISSUE",
        read: false,
        createdAt: serverTimestamp(),
        issueId: "issue1",
        ...options.notification
    });

    return batch.commit();
}

async function resetData() {
    await testEnv.clearFirestore();
    await seedData();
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
        const manager = testEnv
            .authenticatedContext("manager456").firestore();

        const owner = testEnv
            .authenticatedContext("owner123").firestore();

        const employee = testEnv
            .authenticatedContext("employee789").firestore();

        const otherEmployee = testEnv
            .authenticatedContext("employee999").firestore();

        // Test 1
        await resetData();
        await assertSucceeds(
            resolveIssue(manager, "manager456")
        );
        console.log("PASS 1: Manager can resolve and notify");

        // Test 2
        await resetData();
        await assertSucceeds(
            resolveIssue(owner, "owner123")
        );
        console.log("PASS 2: Owner can resolve and notify");

        // Test 3
        await resetData();
        await assertFails(
            resolveIssue(employee, "employee789")
        );
        console.log("PASS 3: Employee cannot resolve issue");

        // Test 4
        await resetData();
        await assertFails(
            resolveIssue(manager, "manager456", {
                resolve: false
            })
        );
        console.log("PASS 4: Notification without resolution denied");

        // Test 5
        await resetData();
        await assertFails(
            resolveIssue(manager, "manager456", {
                notification: {
                    recipientId: "employee999"
                }
            })
        );
        console.log("PASS 5: Incorrect recipient denied");

        // Test 6
        await resetData();
        await assertFails(
            resolveIssue(manager, "manager456", {
                notification: {
                    message: "Fake notification"
                }
            })
        );
        console.log("PASS 6: Fabricated message denied");

        // Test 7
        await resetData();
        await assertSucceeds(
            resolveIssue(manager, "manager456")
        );

        await assertFails(
            resolveIssue(manager, "manager456")
        );
        console.log("PASS 7: Duplicate resolution denied");

        // Test 8
        const recipientRef = doc(
            employee,
            "organizations", ORG_ID,
            "notifications", "issue_resolved_issue1"
        );

        await assertSucceeds(getDoc(recipientRef));
        console.log("PASS 8: Reporter can read notification");

        // Test 9
        const unauthorizedRef = doc(
            otherEmployee,
            "organizations", ORG_ID,
            "notifications", "issue_resolved_issue1"
        );

        await assertFails(getDoc(unauthorizedRef));
        console.log("PASS 9: Other employee cannot read notification");

        // Test 10
        await resetData();
        await assertFails(
            resolveIssue(manager, "manager456", {
                notification: {
                    senderId: "owner123"
                }
            })
        );
        console.log("PASS 10: Sender impersonation denied");

        console.log("\nALL 10 ISSUE NOTIFICATION SECURITY TESTS PASSED");

    } finally {
        await testEnv.cleanup();
    }
}

runTests().catch(error => {
    console.error("TEST FAILED:", error);
    process.exitCode = 1;
});
