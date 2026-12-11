const {
    initializeTestEnvironment,
    assertSucceeds,
    assertFails
} = require("@firebase/rules-unit-testing");

const {
    doc,
    setDoc,
    getDoc,
    updateDoc,
    collection,
    query,
    where,
    getDocs,
    serverTimestamp
} = require("firebase/firestore");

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
        await env.clearFirestore();

        const path = "organizations/test-org";

        await env.withSecurityRulesDisabled(async context => {
            const db = context.firestore();

            await setDoc(doc(db, path), {
                name: "Test Restaurant",
                ownerId: "owner123"
            });

            await setDoc(doc(db, path + "/members/owner123"), {
                role: "owner"
            });

            await setDoc(doc(db, path + "/members/employee123"), {
                role: "employee"
            });

            await setDoc(doc(db, path + "/members/manager123"), {
                role: "manager"
            });
        });

        const owner = env.authenticatedContext("owner123").firestore();
        const employee = env.authenticatedContext("employee123").firestore();
        const manager = env.authenticatedContext("manager123").firestore();
        const outsider = env.authenticatedContext("outsider123").firestore();
        const guest = env.unauthenticatedContext().firestore();

        const notificationPath =
            path + "/notifications/test-notification";

        function notification(senderId) {
            return {
                recipientId: "employee123",
                senderId: senderId,
                message: "New task assigned",
                type: "TASK",
                read: false,
                createdAt: serverTimestamp()
            };
        }

        await assertSucceeds(setDoc(
            doc(owner, notificationPath),
            notification("owner123")
        ));
        console.log("PASS 1: Owner can send notifications");

        await assertSucceeds(setDoc(
            doc(manager, path + "/notifications/manager-test"),
            notification("manager123")
        ));
        console.log("PASS 2: Manager can send notifications");

        await assertFails(setDoc(
            doc(employee, path + "/notifications/employee-test"),
            notification("employee123")
        ));
        console.log("PASS 3: Unauthorized employee cannot send");

        await assertSucceeds(getDoc(
            doc(employee, notificationPath)
        ));
        console.log("PASS 4: Recipient can read notification");

        await assertFails(getDoc(
            doc(manager, notificationPath)
        ));
        await assertFails(getDoc(
            doc(outsider, notificationPath)
        ));
        console.log("PASS 5: Other users cannot read notification");

        await assertSucceeds(updateDoc(
            doc(employee, notificationPath),
            { read: true }
        ));
        console.log("PASS 6: Recipient can mark as read");

        await assertFails(getDoc(
            doc(guest, notificationPath)
        ));
        console.log("PASS 7: Guest access denied");

        await assertSucceeds(getDocs(query(
            collection(employee, path + "/notifications"),
            where("recipientId", "==", "employee123")
        )));
        console.log("PASS 8: Recipient notification query works");

        console.log("\nALL 8 SECURITY TESTS PASSED");

    } finally {
        await env.cleanup();
    }
}

runTests().catch(error => {
    console.error(error);
    process.exitCode = 1;
});
