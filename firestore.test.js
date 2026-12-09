const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid_001";
const ADMIN_EMAIL = "admin@mytuition.in";
const BOOTSTRAP_UID = "bootstrap_uid_001";
const BOOTSTRAP_EMAIL = "saurabhmaurya.7878@gmail.com";
const TEACHER_UID = "teacher_uid_002";
const TEACHER_EMAIL = "teacher@mytuition.in";
const OUTSIDER_UID = "outsider_uid_999";
const OUTSIDER_EMAIL = "outsider@gmail.com";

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

async function seedCenterAndStaff() {
  const past = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("settings").doc("center").set({
      centerName: "My Tuition Academy",
      ownerUid: ADMIN_UID,
      ownerEmail: ADMIN_EMAIL,
      upiId: "mytuition@upi",
      defaultMonthlyFee: 1500,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("staff").doc(ADMIN_EMAIL).set({
      email: ADMIN_EMAIL,
      name: "Principal Admin",
      phone: "9876543210",
      subject: "All Subjects",
      role: "ADMIN",
      active: true,
      uid: ADMIN_UID,
      addedByUid: ADMIN_UID,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("staff").doc(TEACHER_EMAIL).set({
      email: TEACHER_EMAIL,
      name: "Ravi Sir",
      phone: "9876500001",
      subject: "Mathematics",
      role: "TEACHER",
      active: true,
      uid: TEACHER_UID,
      addedByUid: ADMIN_UID,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("students").doc("stu_1").set({
      name: "Aarav Sharma",
      mobile: "9811122233",
      className: "Class 10",
      rollNumber: "101",
      monthlyFee: 1500,
      admissionDate: Date.now() - 86400000 * 30,
      active: true,
      createdByUid: ADMIN_UID,
      createdAt: past,
      updatedAt: past,
    });
  });
}

test("Unauthenticated user cannot read or write any collection", async () => {
  await seedCenterAndStaff();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("students").get());
  await assertFails(unauthDb.collection("payments").get());
  await assertFails(unauthDb.collection("staff").get());
  await assertFails(unauthDb.collection("settings").doc("center").get());
});

test("Email spoofing test: unverified bootstrap admin email is rejected", async () => {
  const spoofDb = testEnv
    .authenticatedContext(BOOTSTRAP_UID, {
      email: BOOTSTRAP_EMAIL,
      email_verified: false,
    })
    .firestore();

  await assertFails(spoofDb.collection("students").get());
  await assertFails(
    spoofDb.collection("students").doc("stu_spoof").set({
      name: "Fake Student",
      mobile: "9999999999",
      className: "10",
      rollNumber: "1",
      monthlyFee: 1000,
      admissionDate: Date.now() - 10000,
      active: true,
      createdByUid: BOOTSTRAP_UID,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("First-time center initialization atomically creates settings/center and admin staff", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  const now = new Date(Date.now() - 1000);
  const batch = adminDb.batch();
  batch.set(adminDb.collection("settings").doc("center"), {
    centerName: "Vidya Tuition Center",
    ownerUid: ADMIN_UID,
    ownerEmail: ADMIN_EMAIL,
    upiId: "vidya@upi",
    defaultMonthlyFee: 1200,
    createdAt: now,
    updatedAt: now,
  });
  batch.set(adminDb.collection("staff").doc(ADMIN_EMAIL), {
    email: ADMIN_EMAIL,
    name: "Owner Admin",
    role: "ADMIN",
    active: true,
    uid: ADMIN_UID,
    addedByUid: ADMIN_UID,
    createdAt: now,
    updatedAt: now,
  });
  await assertSucceeds(batch.commit());

  // Second user cannot overwrite or re-create settings/center
  const outsiderDb = testEnv
    .authenticatedContext(OUTSIDER_UID, {
      email: OUTSIDER_EMAIL,
      email_verified: true,
    })
    .firestore();
  await assertFails(
    outsiderDb.collection("settings").doc("center").set({
      centerName: "Hijacked Center",
      ownerUid: OUTSIDER_UID,
      ownerEmail: OUTSIDER_EMAIL,
      defaultMonthlyFee: 100,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Outsider authenticated user is denied all student, payment, staff, and initialized settings reads/writes", async () => {
  await seedCenterAndStaff();
  const outsiderDb = testEnv
    .authenticatedContext(OUTSIDER_UID, {
      email: OUTSIDER_EMAIL,
      email_verified: true,
    })
    .firestore();

  await assertFails(outsiderDb.collection("students").get());
  await assertFails(outsiderDb.collection("payments").get());
  await assertFails(outsiderDb.collection("staff").get());
  await assertFails(outsiderDb.collection("settings").doc("center").get());
  // Probing own non-existent staff doc returns null without error (zero PII leak)
  await assertSucceeds(outsiderDb.collection("staff").doc(OUTSIDER_EMAIL).get());
});

test("Admin can create, update, and delete students, staff, and payments", async () => {
  await seedCenterAndStaff();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  const now = new Date(Date.now() - 1000);
  await assertSucceeds(
    adminDb.collection("students").doc("stu_2").set({
      name: "Priya Verma",
      mobile: "9822233344",
      className: "Class 12",
      rollNumber: "1204",
      monthlyFee: 2000,
      admissionDate: Date.now() - 100000,
      active: true,
      createdByUid: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("students").doc("stu_2").update({
      monthlyFee: 2200,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Shadow update with ghost field must fail
  await assertFails(
    adminDb.collection("students").doc("stu_2").update({
      ghostField: "hack",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // @DocumentId `id` field must be rejected
  await assertFails(
    adminDb.collection("students").doc("stu_3").set({
      id: "stu_3",
      name: "Bad Student",
      mobile: "9822233345",
      className: "Class 9",
      rollNumber: "901",
      monthlyFee: 1000,
      admissionDate: Date.now() - 100000,
      active: true,
      createdByUid: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(adminDb.collection("students").doc("stu_2").delete());
});

test("Teacher can read students & payments and record payments, but CANNOT modify students, staff, or delete payments", async () => {
  await seedCenterAndStaff();
  const teacherDb = testEnv
    .authenticatedContext(TEACHER_UID, {
      email: TEACHER_EMAIL,
      email_verified: true,
    })
    .firestore();

  await assertSucceeds(teacherDb.collection("students").get());
  await assertSucceeds(teacherDb.collection("payments").get());
  await assertSucceeds(teacherDb.collection("staff").get());

  // Teacher CANNOT add, edit, or delete students
  const now = new Date(Date.now() - 1000);
  await assertFails(
    teacherDb.collection("students").doc("stu_teacher").set({
      name: "Illegal Student",
      mobile: "9876543210",
      className: "Class 8",
      rollNumber: "801",
      monthlyFee: 1000,
      admissionDate: Date.now() - 10000,
      active: true,
      createdByUid: TEACHER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    teacherDb.collection("students").doc("stu_1").update({
      monthlyFee: 500,
      updatedAt: now,
    })
  );
  await assertFails(teacherDb.collection("students").doc("stu_1").delete());

  // Teacher CANNOT escalate their own role to ADMIN
  await assertFails(
    teacherDb.collection("staff").doc(TEACHER_EMAIL).update({
      role: "ADMIN",
      updatedAt: now,
    })
  );

  // Teacher CAN record a valid payment for an existing student
  await assertSucceeds(
    teacherDb.collection("payments").doc("pay_1").set({
      studentId: "stu_1",
      studentName: "Aarav Sharma",
      studentClass: "Class 10",
      studentMobile: "9811122233",
      month: 12,
      year: 2026,
      amount: 1000,
      paymentMethod: "ONLINE_UPI",
      paymentDate: Date.now() - 1000,
      note: "Partial UPI payment",
      recordedByUid: TEACHER_UID,
      recordedByName: "Ravi Sir",
      recordedByEmail: TEACHER_EMAIL,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Teacher CANNOT record a payment for a non-existent student (orphan check)
  await assertFails(
    teacherDb.collection("payments").doc("pay_orphan").set({
      studentId: "non_existent_student",
      studentName: "Ghost",
      studentClass: "Class 10",
      studentMobile: "9811122233",
      month: 12,
      year: 2026,
      amount: 1000,
      paymentMethod: "CASH",
      paymentDate: Date.now() - 1000,
      recordedByUid: TEACHER_UID,
      recordedByName: "Ravi Sir",
      recordedByEmail: TEACHER_EMAIL,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Teacher CANNOT update or delete payments
  await assertFails(
    teacherDb.collection("payments").doc("pay_1").update({
      amount: 1500,
      updatedAt: now,
    })
  );
  await assertFails(teacherDb.collection("payments").doc("pay_1").delete());
});

test("Tampered future timestamp is rejected", async () => {
  await seedCenterAndStaff();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  const future = new Date(Date.now() + 60000);
  await assertFails(
    adminDb.collection("students").doc("stu_future").set({
      name: "Future Boy",
      mobile: "9811122299",
      className: "Class 10",
      rollNumber: "109",
      monthlyFee: 1500,
      admissionDate: Date.now() - 10000,
      active: true,
      createdByUid: ADMIN_UID,
      createdAt: future,
      updatedAt: future,
    })
  );
});
