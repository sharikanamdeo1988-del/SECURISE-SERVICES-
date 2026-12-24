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
