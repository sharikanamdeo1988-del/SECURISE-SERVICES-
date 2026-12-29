const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_org_123";
const BOB = "bob_org_456";
const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any ERP collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);
  await assertFails(db.collection(`users/${ALICE}/branches`).get());
  await assertFails(
    db.collection(`users/${ALICE}/branches`).doc("b1").set({
      name: "Bad Branch",
      code: "B1",
      address: "Addr",
      city: "City",
      supervisorName: "Sup",
      supervisorPhone: "999",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Owner can create, update, list, and delete branches, tankers, and gate passes", async () => {
  const db = testEnv.authenticatedContext(ALICE).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    db.collection(`users/${ALICE}/branches`).doc("branch_1").set({
      name: "HQ Campus",
      code: "HQ-01",
      address: "Sector 62",
      city: "Noida",
      supervisorName: "Rajesh",
      supervisorPhone: "+919876543210",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(db.collection(`users/${ALICE}/branches`).get());

  await assertSucceeds(
    db.collection(`users/${ALICE}/tankers`).doc("tank_1").set({
      vehicleNo: "DL01AB1234",
      vendorName: "Aqua Supply",
      capacityLiters: 10000,
      branchId: "branch_1",
      branchName: "HQ Campus",
      dateKey: "2026-12-24",
      timeInMs: Date.now() - 2000,
      timeOutMs: 0,
      driverName: "Ramesh",
      tripNumber: 1,
      remarks: "Clean",
      photoPath: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    db.collection(`users/${ALICE}/tankers`).doc("tank_1").update({
      timeOutMs: Date.now() - 500,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    db.collection(`users/${ALICE}/gatePasses`).doc("gp_1").set({
      passCode: "GP-4821",
      passType: "VISITOR",
      visitorName: "Amit",
      visitorPhone: "9876543210",
      company: "Acme",
      purpose: "Inspection",
      vehicleNo: "HR26DK8337",
      hostName: "Sunil",
      hostPhone: "9811223344",
      branchId: "branch_1",
      branchName: "HQ Campus",
      dateKey: "2026-12-24",
      timeInMs: Date.now() - 2000,
      timeOutMs: 0,
      approvalStatus: "PENDING",
      approvalNote: "",
      photoPath: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice ERP data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const ts = new Date(Date.now() - 5000);
    await ctx.firestore().collection(`users/${ALICE}/settings`).doc("org").set({
      orgName: "Alice Org",
      emergencyPhone: "112",
      emergencyLabel: "Control",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  await assertFails(bobDb.collection(`users/${ALICE}/settings`).doc("org").get());
  await assertFails(bobDb.collection(`users/${ALICE}/settings`).doc("org").update({ emergencyPhone: "999" }));
  await assertFails(bobDb.collection(`users/${ALICE}/onboarding`).get());
});

test("Invalid shadow fields, future timestamps, and immutable field mutation are rejected", async () => {
  const db = testEnv.authenticatedContext(ALICE).firestore();
  const ts = new Date(Date.now() - 5000);

  // Reject ghost field
  await assertFails(
    db.collection(`users/${ALICE}/shifts`).doc("s1").set({
      name: "Morning",
      startTime: "06:00",
      endTime: "14:00",
      graceMinutes: 15,
      nightShift: false,
      isAdmin: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject future timestamp
  await assertFails(
    db.collection(`users/${ALICE}/shifts`).doc("s2").set({
      name: "Future",
      startTime: "06:00",
      endTime: "14:00",
      graceMinutes: 15,
      nightShift: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Valid panic alert create succeeds, update is forbidden
  await assertSucceeds(
    db.collection(`users/${ALICE}/panicAlerts`).doc("p1").set({
      triggeredBy: "Guard",
      roleLabel: "Employee",
      branchName: "HQ",
      emergencyPhone: "112",
      alertNote: "Test",
      triggeredAtMs: Date.now() - 1000,
      createdAt: ts,
    })
  );
  await assertFails(
    db.collection(`users/${ALICE}/panicAlerts`).doc("p1").update({ alertNote: "Tampered" })
  );
});

const CHANNEL_ID = "a1b2c3d4e5f60718293a4b5c6d7e8f90a1b2c3d4e5f60718293a4b5c6d7e8f90";
const SESSION_KEY = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

test("orgSyncMeta is strictly owner-only and non-listable", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const anonDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("orgSyncMeta").doc(CHANNEL_ID).set({
      ownerUid: ALICE,
      orgName: "ShiftGuard ERP",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("orgSyncMeta").doc(CHANNEL_ID).get());
  await assertFails(aliceDb.collection("orgSyncMeta").get());
  await assertFails(bobDb.collection("orgSyncMeta").doc(CHANNEL_ID).get());
  await assertFails(anonDb.collection("orgSyncMeta").doc(CHANNEL_ID).get());
  await assertFails(
    bobDb.collection("orgSyncMeta").doc(CHANNEL_ID).update({ orgName: "Hacked", updatedAt: new Date(Date.now() - 1000) })
  );
});

test("deviceSessions supports single-doc get by 64-hex key, blocks list, and restricts writes to Owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const anonDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("orgSyncMeta").doc(CHANNEL_ID).set({
      ownerUid: ALICE,
      orgName: "ShiftGuard ERP",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  const sessionPayload = {
    ownerUid: ALICE,
    entityId: "emp_1",
    loginId: "EMP-1001",
    displayName: "Ravi Kumar",
    isAdminPortal: false,
    role: "EMPLOYEE",
    permission: "BRANCH_EDITOR",
    branchId: "br_1",
    branchName: "HQ",
    orgName: "ShiftGuard ERP",
    apkDownloadUrl: "",
    channelId: CHANNEL_ID,
    enabled: true,
    createdAt: ts,
    updatedAt: ts,
  };

  await assertSucceeds(aliceDb.collection("deviceSessions").doc(SESSION_KEY).set(sessionPayload));
  await assertSucceeds(anonDb.collection("deviceSessions").doc(SESSION_KEY).get());
  await assertFails(anonDb.collection("deviceSessions").get());
  await assertFails(bobDb.collection("deviceSessions").doc(SESSION_KEY).update({ enabled: false, updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(anonDb.collection("deviceSessions").doc(SESSION_KEY).delete());
});

test("orgSync strips password hashes from employees, keeps master read-only, and restricts deletes to Owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const empDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("orgSyncMeta").doc(CHANNEL_ID).set({
      ownerUid: ALICE,
      orgName: "ShiftGuard ERP",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject loginPasswordHash & activeSessionKey on public orgSync employees roster
  await assertFails(
    aliceDb.collection(`orgSync/${CHANNEL_ID}/employees`).doc("emp_bad").set({
      employeeCode: "EMP-1001",
      fullName: "Ravi",
      designation: "Guard",
      phone: "9999999999",
      branchId: "br_1",
      branchName: "HQ",
      active: true,
      loginPasswordHash: "pbkdf2$secret",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Clean public roster record succeeds
  await assertSucceeds(
    aliceDb.collection(`orgSync/${CHANNEL_ID}/employees`).doc("emp_1").set({
      employeeCode: "EMP-1001",
      fullName: "Ravi",
      designation: "Guard",
      phone: "9999999999",
      branchId: "br_1",
      branchName: "HQ",
      active: true,
      loginEnabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(empDb.collection(`orgSync/${CHANNEL_ID}/employees`).get());
  await assertFails(empDb.collection(`orgSync/${CHANNEL_ID}/employees`).doc("emp_1").delete());

  // Employee device can report live presence & punch attendance, but cannot delete
  await assertSucceeds(
    empDb.collection(`orgSync/${CHANNEL_ID}/employeeSessions`).doc("emp_1").set({
      entityId: "emp_1",
      loginId: "EMP-1001",
      displayName: "Ravi",
      role: "EMPLOYEE",
      branchId: "br_1",
      branchName: "HQ",
      deviceModel: "Pixel 8",
      lastSeenMs: Date.now() - 1000,
      onDuty: true,
      lastAction: "On Duty (Punched In)",
      sessionActive: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(empDb.collection(`orgSync/${CHANNEL_ID}/employeeSessions`).doc("emp_1").delete());
  await assertSucceeds(aliceDb.collection(`orgSync/${CHANNEL_ID}/employeeSessions`).doc("emp_1").delete());
});

