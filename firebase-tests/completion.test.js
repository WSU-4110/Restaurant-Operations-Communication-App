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

const assert = require("node:assert/strict");

async function runTests() {

    const env = await initializeTestEnvironment({
        projectId: "demo-stafflink",
        firestore: {
            host: "127.0.0.1",
            port: 8080,
            rules: require("fs").readFileSync(
                "../firestore.rules", "utf8")
        }
    });

    try {
        const org = "organizations/completion-test-org";
        const role = org + "/roles/servers";

        await env.withSecurityRulesDisabled(async context => {
            const db = context.firestore();

            await setDoc(doc(db, org), {
                name: "Test Restaurant",
                ownerId: "owner123"
            });

            await setDoc(doc(db, org + "/members/owner123"), {
                role: "owner"
            });

            await setDoc(doc(db, org + "/members/employee123"), {
                role: "employee",
                roleIds: ["servers"]
            });

            await setDoc(doc(db, org + "/members/other123"), {
                role: "employee",
                roleIds: []
            });

            await setDoc(doc(db, role), {
                name: "Servers",
                archived: false
            });

            for (let i = 1; i <= 7; i++) {
                await setDoc(doc(db, role + "/tasks/task" + i), {
                    title: "Clean tables",
                    description: "Clean all tables",
                    priority: "High",
                    assignedRoleId: "servers",
                    createdBy: "owner123",
                    createdByName: "Owner",
                    createdAt: serverTimestamp(),
                    status: "open"
                });
            }
        });

        const employee =
            env.authenticatedContext("employee123").firestore();

        const other =
            env.authenticatedContext("other123").firestore();

        const owner =
            env.authenticatedContext("owner123").firestore();

        function notificationPath(taskId) {
            return org + "/notifications/completion_servers_" + taskId;
        }

        function notification(taskId, changes = {}) {
            return {
                recipientId: "owner123",
                senderId: "employee123",
                message: "Task completed: Clean tables",
                type: "TASK",
                read: false,
                roleId: "servers",
                taskId: taskId,
                createdAt: serverTimestamp(),
                ...changes
            };
        }

        function complete(db, taskId, uid, changes = {}) {
            const batch = writeBatch(db);

            batch.update(doc(db, role + "/tasks/" + taskId), {
                status: "completed",
                completedBy: uid,
                completedByName: "Employee",
                completedAt: serverTimestamp()
            });

            batch.set(
                doc(db, notificationPath(taskId)),
                notification(taskId, changes)
            );

            return batch.commit();
        }

        // Test 1: Valid task completion
        await assertSucceeds(
            complete(employee, "task1", "employee123")
        );
        console.log("PASS 1: Valid completion batch");

        // Test 2: Notification without completing a task
        await assertFails(setDoc(
            doc(employee, notificationPath("task2")),
            notification("task2")
        ));
        console.log("PASS 2: Notification without completion denied");

        // Test 3: Incorrect recipient
        await assertFails(
            complete(employee, "task3", "employee123", {
                recipientId: "other123"
            })
        );
        console.log("PASS 3: Incorrect recipient denied");

        // Test 4: Unauthorized employee
        await assertFails(
            complete(other, "task4", "other123", {
                senderId: "other123"
            })
        );
        console.log("PASS 4: Unauthorized employee denied");

        // Test 5: Sender impersonation
        await assertFails(
            complete(employee, "task5", "employee123", {
                senderId: "owner123"
            })
        );
        console.log("PASS 5: Sender impersonation denied");

        // Test 6: Duplicate completion
        await assertFails(
            complete(employee, "task1", "employee123")
        );
        console.log("PASS 6: Duplicate completion denied");

        // Test 7: Invalid notification message
        await assertFails(
            complete(employee, "task7", "employee123", {
                message: "Unauthorized message"
            })
        );
        console.log("PASS 7: Invalid message denied");

        // Test 8: Owner receives completion notification
        const result = await assertSucceeds(
            getDoc(doc(owner, notificationPath("task1")))
        );

        assert.equal(result.exists(), true);
        assert.equal(result.data().recipientId, "owner123");
        assert.equal(result.data().read, false);

        console.log("PASS 8: Owner receives notification");

        // Test 9: Failed batch does not complete task
        const task = await assertSucceeds(
            getDoc(doc(owner, role + "/tasks/task3"))
        );

        assert.equal(task.data().status, "open");

        console.log("PASS 9: Failed batch preserves task status");

        console.log("\nALL 9 COMPLETION SECURITY TESTS PASSED");

    } finally {
        await env.cleanup();
    }
}

runTests().catch(error => {
    console.error(error);
    process.exitCode = 1;
});
