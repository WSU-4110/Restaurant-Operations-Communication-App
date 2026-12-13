const { initializeTestEnvironment, assertSucceeds, assertFails } = require('@firebase/rules-unit-testing');
const { doc, setDoc, getDoc, deleteDoc, writeBatch } = require('firebase/firestore');
const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');

const ORG = 'organizations/member-removal-review-test';
const OWNER = 'owner123';
const MANAGER = 'manager123';
const OTHER_MANAGER = 'manager456';
const EMPLOYEE = 'employee123';
const OTHER_EMPLOYEE = 'employee456';

const memberDoc = uid => `${ORG}/members/${uid}`;
const userOrgDoc = uid => `users/${uid}/organizations/member-removal-review-test`;

async function seedMemberships(env) {
  // Clear between cases so a successful deletion cannot affect the next test.
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async context => {
    const db = context.firestore();
    await setDoc(doc(db, ORG), { name: 'Test Restaurant', ownerId: OWNER });
    for (const [uid, role] of [
      [OWNER, 'owner'], [MANAGER, 'manager'],
      [OTHER_MANAGER, 'manager'], [EMPLOYEE, 'employee'],
      [OTHER_EMPLOYEE, 'employee'],
    ]) {
      await setDoc(doc(db, memberDoc(uid)), { role, displayName: uid });
      await setDoc(doc(db, userOrgDoc(uid)), { role });
    }
  });
}

function removeBoth(db, targetUid) {
  // Match MembershipRepository's atomic two-document deletion.
  const batch = writeBatch(db);
  batch.delete(doc(db, memberDoc(targetUid)));
  batch.delete(doc(db, userOrgDoc(targetUid)));
  return batch.commit();
}

async function checkPresent(env, uid, present) {
  // Read without rules to verify the documents themselves, not read privileges.
  await env.withSecurityRulesDisabled(async context => {
    const db = context.firestore();
    const member = await getDoc(doc(db, memberDoc(uid)));
    const userOrg = await getDoc(doc(db, userOrgDoc(uid)));
    assert.equal(member.exists(), present, 'Organization membership differs');
    assert.equal(userOrg.exists(), present, 'User organization list differs');
  });
}

async function runTests() {
  const env = await initializeTestEnvironment({
    projectId: 'demo-stafflink-member-removal-review',
    firestore: {
      host: '127.0.0.1',
      port: 8080,
      rules: fs.readFileSync(path.resolve(__dirname, '../firestore.rules'), 'utf8'),
    },
  });

  let passed = 0;
  async function run(name, actorUid, targetUid, allowed) {
    await seedMemberships(env);
    const db = env.authenticatedContext(actorUid).firestore();
    const operation = removeBoth(db, targetUid);
    if (allowed) await assertSucceeds(operation);
    else await assertFails(operation);
    await checkPresent(env, targetUid, !allowed);
    console.log(`PASS ${++passed}: ${name}`);
  }

  try {
    await run('Owner removes employee', OWNER, EMPLOYEE, true);
    await run('Owner removes manager', OWNER, MANAGER, true);
    await run('Manager removes employee', MANAGER, EMPLOYEE, true);
    await run('Manager cannot remove manager', MANAGER, OTHER_MANAGER, false);
    await run('Manager cannot remove owner', MANAGER, OWNER, false);
    await run('Owner cannot remove self', OWNER, OWNER, false);
    await run('Employee cannot remove employee', EMPLOYEE, OTHER_EMPLOYEE, false);
    await run('Manager cannot remove self', MANAGER, MANAGER, false);

    await seedMemberships(env);
    const ownerDb = env.authenticatedContext(OWNER).firestore();
    await assertFails(deleteDoc(doc(ownerDb, memberDoc(EMPLOYEE))));
    await checkPresent(env, EMPLOYEE, true);
    console.log(`PASS ${++passed}: Single-sided membership deletion is denied`);

    await seedMemberships(env);
    const ownerDb2 = env.authenticatedContext(OWNER).firestore();
    await assertFails(deleteDoc(doc(ownerDb2, userOrgDoc(EMPLOYEE))));
    await checkPresent(env, EMPLOYEE, true);
    console.log(`PASS ${++passed}: Single-sided user organization deletion is denied`);

    console.log(`\nALL ${passed} MEMBER REMOVAL SECURITY TESTS PASSED`);
  } finally {
    await env.cleanup();
  }
}

runTests().catch(err => { console.error(err); process.exitCode = 1; });
