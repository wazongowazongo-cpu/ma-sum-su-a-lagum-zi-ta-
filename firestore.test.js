const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_admin_123";
const BOB_UID = "bob_other_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function nowPast(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

function sampleMemberPayload(ts = nowPast(10000)) {
  return {
    fullName: "Kwame Mensah",
    phone: "0244123456",
    memberCode: "MEM-001",
    roleTitle: "MEMBER",
    status: "ACTIVE",
    savingsBalancePesewas: 25000,
    totalDepositedPesewas: 25000,
    totalSupportContributedPesewas: 0,
    totalSupportReceivedPesewas: 0,
    notes: "Founding member",
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const base = unauthDb.collection("users").doc(ALICE_UID);

  await assertFails(base.collection("members").get());
  await assertFails(base.collection("members").doc("mem_1").set(sampleMemberPayload()));
  await assertFails(base.collection("weekly_dues").get());
  await assertFails(base.collection("support_cycles").get());
  await assertFails(base.collection("support_contributions").get());
  await assertFails(base.collection("support_payouts").get());
  await assertFails(base.collection("meetings").get());
  await assertFails(base.collection("attendance").get());
  await assertFails(base.collection("announcements").get());
});

test("Cross-user isolation: Bob cannot read or mutate Alice's group data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const aliceBase = ctx.firestore().collection("users").doc(ALICE_UID);
    await aliceBase.collection("members").doc("mem_1").set(sampleMemberPayload());
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceBase = bobDb.collection("users").doc(ALICE_UID);
  await assertFails(aliceBase.collection("members").doc("mem_1").get());
  await assertFails(aliceBase.collection("members").get());
  await assertFails(aliceBase.collection("members").doc("mem_1").update({ fullName: "Hijacked", updatedAt: nowPast() }));
  await assertFails(aliceBase.collection("members").doc("mem_1").delete());
});

test("Members: valid Kotlin create, partial update, shadow field & ID rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const membersCol = aliceDb.collection("users").doc(ALICE_UID).collection("members");
  const created = nowPast(10000);

  await assertSucceeds(membersCol.doc("mem_1").set(sampleMemberPayload(created)));
  await assertSucceeds(membersCol.get());
  await assertSucceeds(
    membersCol.doc("mem_1").update({
      fullName: "Kwame Boateng",
      savingsBalancePesewas: 30000,
      updatedAt: nowPast(1000),
    })
  );

  // Reject ghost field on create
  await assertFails(
    membersCol.doc("mem_2").set({ ...sampleMemberPayload(created), isAdmin: true })
  );

  // Reject explicit @DocumentId "id" field
  await assertFails(
    membersCol.doc("mem_3").set({ ...sampleMemberPayload(created), id: "mem_3" })
  );

  // Reject future timestamp
  await assertFails(
    membersCol.doc("mem_4").set(sampleMemberPayload(new Date(Date.now() + 60000)))
  );

  // Reject negative savings balance
  await assertFails(
    membersCol.doc("mem_1").update({
      savingsBalancePesewas: -100,
      updatedAt: nowPast(500),
    })
  );

  // Reject immutable createdAt change
  await assertFails(
    membersCol.doc("mem_1").update({
      createdAt: nowPast(500),
      updatedAt: nowPast(500),
    })
  );
});

test("Weekly dues & monthly support system: full parity & integrity checks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const base = aliceDb.collection("users").doc(ALICE_UID);
  const ts = nowPast(10000);

  // Weekly due record
  await assertSucceeds(
    base.collection("weekly_dues").doc("2026-12-20_mem_1").set({
      sundayDate: "2026-12-20",
      monthKey: "2026-12",
      memberId: "mem_1",
      memberName: "Kwame Mensah",
      amountPesewas: 5000,
      status: "PAID",
      paymentMethod: "CASH",
      notes: "Sunday dues",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Support cycle
  await assertSucceeds(
    base.collection("support_cycles").doc("2026-12").set({
      monthKey: "2026-12",
      savingsDeductionPesewas: 10000,
      pocketContributionPesewas: 5000,
      totalCollectedPesewas: 15000,
      totalDisbursedPesewas: 0,
      participatingCount: 1,
      status: "OPEN",
      notes: "December support cycle",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid present contribution: GH₵100 savings + GH₵50 pocket = GH₵150
  await assertSucceeds(
    base.collection("support_contributions").doc("2026-12_mem_1").set({
      monthKey: "2026-12",
      memberId: "mem_1",
      memberName: "Kwame Mensah",
      savingsDeductionPesewas: 10000,
      extraPocketPesewas: 5000,
      absentSavingsDeductionPesewas: 0,
      totalContributionPesewas: 15000,
      absent: false,
      deductionApplied: true,
      notes: "Paid GH₵50 in pocket",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Invalid totalContributionPesewas math MUST fail
  await assertFails(
    base.collection("support_contributions").doc("2026-12_mem_2").set({
      monthKey: "2026-12",
      memberId: "mem_2",
      memberName: "Ama Serwaa",
      savingsDeductionPesewas: 10000,
      extraPocketPesewas: 0,
      absentSavingsDeductionPesewas: 5000,
      totalContributionPesewas: 10000,
      absent: true,
      deductionApplied: true,
      notes: "Wrong math",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid absent contribution: GH₵100 savings + GH₵50 absent savings deduction = GH₵150
  await assertSucceeds(
    base.collection("support_contributions").doc("2026-12_mem_2").set({
      monthKey: "2026-12",
      memberId: "mem_2",
      memberName: "Ama Serwaa",
      savingsDeductionPesewas: 10000,
      extraPocketPesewas: 0,
      absentSavingsDeductionPesewas: 5000,
      totalContributionPesewas: 15000,
      absent: true,
      deductionApplied: true,
      notes: "Absent: GH₵50 deducted from savings",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid payout (> 0)
  await assertSucceeds(
    base.collection("support_payouts").doc("payout_1").set({
      monthKey: "2026-12",
      memberId: "mem_1",
      memberName: "Kwame Mensah",
      amountPesewas: 15000,
      payoutDate: "2026-12-27",
      reason: "End-of-month member support",
      paymentMethod: "MOMO",
      notes: "Disbursed via MoMo",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Zero-amount payout must fail
  await assertFails(
    base.collection("support_payouts").doc("payout_bad").set({
      monthKey: "2026-12",
      memberId: "mem_1",
      memberName: "Kwame Mensah",
      amountPesewas: 0,
      payoutDate: "2026-12-27",
      reason: "Zero payout",
      paymentMethod: "CASH",
      notes: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Settings, Meetings, Attendance, and Announcements CRUD validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const base = aliceDb.collection("users").doc(ALICE_UID);
  const ts = nowPast(8000);

  await assertSucceeds(
    base.collection("settings").doc("group").set({
      groupName: "Unity Sunday Welfare",
      defaultWeeklyDuePesewas: 5000,
      monthlySavingsDeductionPesewas: 10000,
      monthlyPocketContributionPesewas: 5000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    base.collection("meetings").doc("meeting_2026-12-20").set({
      meetingDate: "2026-12-20",
      title: "Sunday General Meeting",
      location: "Community Hall",
      agenda: "Weekly dues and end-of-month support review",
      minutesSummary: "",
      status: "SCHEDULED",
      presentCount: 0,
      absentCount: 0,
      excusedCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    base.collection("attendance").doc("meeting_2026-12-20_mem_1").set({
      meetingId: "meeting_2026-12-20",
      meetingDate: "2026-12-20",
      memberId: "mem_1",
      memberName: "Kwame Mensah",
      status: "PRESENT",
      notes: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    base.collection("announcements").doc("ann_1").set({
      title: "December Support Selection",
      body: "Two members will receive monthly support this Sunday after dues collection.",
      category: "SUPPORT",
      pinned: true,
      authorName: "Administrator",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Invalid category must fail
  await assertFails(
    base.collection("announcements").doc("ann_bad").set({
      title: "Bad Category",
      body: "Should fail rules validation.",
      category: "RANDOM",
      pinned: false,
      authorName: "Administrator",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Empty list query succeeds on user-scoped subcollections
  await assertSucceeds(base.collection("meetings").get());
  await assertSucceeds(base.collection("announcements").get());
});
