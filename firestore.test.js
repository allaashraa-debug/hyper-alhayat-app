const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_uid_1";
const OWNER_EMAIL = "allaashr.AA@gmail.com";
const STAFF_UID = "staff_uid_1";
const STAFF_EMAIL = "worker@gmail.com";
const STAFF2_UID = "staff_uid_2";
const STAFF2_EMAIL = "clerk@store.com";
const CUSTOMER_UID = "cust_uid_1";
const ATTACKER_UID = "attacker_uid_1";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const SAMPLE_HASH = "a".repeat(64);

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

function ownerDb() {
  return testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
}

function staffGoogleDb() {
  return testEnv
    .authenticatedContext(STAFF_UID, { email: STAFF_EMAIL, email_verified: true })
    .firestore();
}

function staffUidMappedDb() {
  return testEnv
    .authenticatedContext(STAFF2_UID, { email: STAFF2_EMAIL, email_verified: false })
    .firestore();
}

function guestDb() {
  return testEnv.unauthenticatedContext().firestore();
}

test("Guest customer: can browse catalog, place order without login, and decrement stock only", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("products").doc("prod_1").set({
      name: "أرز مصري 1 كجم",
      category: "grocery",
      price: 35.0,
      originalPrice: 40.0,
      isFlashDeal: true,
      flashDeal: true,
      dealBadge: "وفر 5 ج.م",
      weight: "1 كجم",
      stock: 20,
      available: true,
      isAvailable: true,
      imageUrl: "https://example.com/rice.jpg",
    });
  });

  const db = guestDb();

  // Can read products without login
  await assertSucceeds(db.collection("products").get());

  // Can submit order without login (status must be 'new')
  await assertSucceeds(
    db.collection("store_orders").doc("ORD-123456").set({
      userId: "guest",
      customerName: "عميل سريع",
      customerPhone: "01012345678",
      customerAddress: "مدينة بدر - الياسمين",
      paymentMethod: "cash",
      status: "new",
      itemsJson: "prod_1~أرز مصري~35.0~2~1 كجم",
      subtotal: 70.0,
      deliveryFee: 20.0,
      grandTotal: 90.0,
      stockDeducted: true,
      stockRestored: false,
      createdAtTimestamp: Date.now(),
    })
  );

  // Can decrement product stock on checkout
  await assertSucceeds(
    db.collection("products").doc("prod_1").update({
      stock: 18,
      available: true,
      isAvailable: true,
    })
  );

  // CANNOT read or list store_orders
  await assertFails(db.collection("store_orders").get());
  await assertFails(db.collection("store_orders").doc("ORD-123456").get());

  // CANNOT create an order directly with 'completed' status
  await assertFails(
    db.collection("store_orders").doc("ORD-999999").set({
      customerName: "Fake",
      customerPhone: "01012345678",
      customerAddress: "Address",
      paymentMethod: "cash",
      status: "completed",
      itemsJson: "[]",
      subtotal: 0,
      deliveryFee: 0,
      grandTotal: 0,
    })
  );

  // CANNOT change product price or increase stock or create/delete products
  await assertFails(db.collection("products").doc("prod_1").update({ price: 0.01 }));
  await assertFails(db.collection("products").doc("prod_1").update({ stock: 999, available: true, isAvailable: true }));
  await assertFails(
    db.collection("products").doc("prod_fake").set({
      name: "Fake",
      category: "grocery",
      price: 1,
      weight: "1 كجم",
      imageUrl: "https://example.com/a.jpg",
    })
  );
  await assertFails(db.collection("products").doc("prod_1").delete());

  // CANNOT close store or read staff_accounts
  await assertFails(db.collection("store_settings").doc("status").set({ isOpen: false }));
  await assertFails(db.collection("staff_accounts").get());
});

test("Owner Admin: full access to orders, products, store settings, and staff accounts", async () => {
  const db = ownerDb();

  // Can create and update products
  await assertSucceeds(
    db.collection("products").doc("prod_2").set({
      name: "زيت عباد الشمس",
      category: "grocery",
      price: 85.0,
      weight: "800 مل",
      stock: 15,
      available: true,
      isAvailable: true,
      imageUrl: "https://example.com/oil.jpg",
    })
  );

  // Can create staff account & UID mapping
  await assertSucceeds(
    db.collection("staff_accounts").doc(STAFF_EMAIL).set({
      email: STAFF_EMAIL,
      name: "أحمد موظف البضاعة",
      role: "catalog_editor",
      isActive: true,
      passwordSalt: "salt12345678",
      passwordHash: SAMPLE_HASH,
      createdBy: OWNER_EMAIL.toLowerCase(),
      createdAt: Date.now(),
      updatedAt: Date.now(),
    })
  );

  await assertSucceeds(
    db.collection("staff_accounts").doc(STAFF2_EMAIL).set({
      email: STAFF2_EMAIL,
      name: "سارة مدخل بيانات",
      role: "catalog_editor",
      isActive: true,
      passwordSalt: "salt87654321",
      passwordHash: SAMPLE_HASH,
      staffUid: STAFF2_UID,
      createdBy: OWNER_EMAIL.toLowerCase(),
      createdAt: Date.now(),
      updatedAt: Date.now(),
    })
  );

  await assertSucceeds(
    db.collection("staff_by_uid").doc(STAFF2_UID).set({
      email: STAFF2_EMAIL,
      role: "catalog_editor",
      isActive: true,
      updatedAt: Date.now(),
    })
  );

  // Can toggle store open/closed
  await assertSucceeds(db.collection("store_settings").doc("status").set({ isOpen: false, updatedAt: Date.now() }));

  // Can read and update store_orders
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("store_orders").doc("ORD-555555").set({
      userId: "guest",
      customerName: "سعيد",
      customerPhone: "01099887766",
      customerAddress: "حي القرنفل",
      paymentMethod: "cash",
      status: "new",
      itemsJson: "prod_2~زيت~85~1~800 مل",
      subtotal: 85.0,
      deliveryFee: 20.0,
      grandTotal: 105.0,
      stockDeducted: true,
      stockRestored: false,
    });
  });

  await assertSucceeds(db.collection("store_orders").get());
  await assertSucceeds(db.collection("store_orders").doc("ORD-555555").update({ status: "cancelled", stockRestored: true }));
});

test("Active Staff (Google & UID-mapped): can manage products only, blocked from orders/settings/staff management", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const admin = ctx.firestore();
    await admin.collection("staff_accounts").doc(STAFF_EMAIL).set({
      email: STAFF_EMAIL,
      name: "موظف جوجل",
      role: "catalog_editor",
      isActive: true,
      passwordSalt: "salt12345678",
      passwordHash: SAMPLE_HASH,
    });
    await admin.collection("staff_accounts").doc(STAFF2_EMAIL).set({
      email: STAFF2_EMAIL,
      name: "موظف ايميل",
      role: "catalog_editor",
      isActive: true,
      passwordSalt: "salt12345678",
      passwordHash: SAMPLE_HASH,
      staffUid: STAFF2_UID,
    });
    await admin.collection("staff_by_uid").doc(STAFF2_UID).set({
      email: STAFF2_EMAIL,
      role: "catalog_editor",
      isActive: true,
    });
    await admin.collection("store_orders").doc("ORD-777777").set({
      customerName: "عميل سري",
      customerPhone: "01055554444",
      customerAddress: "عمارة 5",
      paymentMethod: "cash",
      status: "new",
      itemsJson: "[]",
      subtotal: 50,
      deliveryFee: 20,
      grandTotal: 70,
    });
  });

  for (const [label, db, myEmail] of [
    ["google-verified staff", staffGoogleDb(), STAFF_EMAIL],
    ["uid-mapped staff", staffUidMappedDb(), STAFF2_EMAIL],
  ]) {
    // Can read own staff_accounts record
    await assertSucceeds(db.collection("staff_accounts").doc(myEmail).get());

    // Can create/update/delete products
    await assertSucceeds(
      db.collection("products").doc("prod_staff_1").set({
        name: "مكرونة ملكة",
        category: "grocery",
        price: 18.5,
        weight: "400 جم",
        stock: 40,
        available: true,
        isAvailable: true,
        imageUrl: "https://example.com/pasta.jpg",
      })
    );
    await assertSucceeds(db.collection("products").doc("prod_staff_1").update({ price: 19.0, stock: 50 }));

    // CANNOT list all staff_accounts or read another staff doc or promote themselves
    await assertFails(db.collection("staff_accounts").get());
    await assertFails(db.collection("staff_accounts").doc("other@gmail.com").set({
      email: "other@gmail.com",
      name: "Hacker",
      role: "catalog_editor",
      isActive: true,
      passwordSalt: "salt12345678",
      passwordHash: SAMPLE_HASH,
    }));

    // CANNOT read, update, or delete store_orders!
    await assertFails(db.collection("store_orders").get());
    await assertFails(db.collection("store_orders").doc("ORD-777777").get());
    await assertFails(db.collection("store_orders").doc("ORD-777777").update({ status: "completed" }));

    // CANNOT toggle store open/closed
    await assertFails(db.collection("store_settings").doc("status").set({ isOpen: false }));
  }
});

test("Email spoofing & deactivated staff: strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const admin = ctx.firestore();
    await admin.collection("staff_accounts").doc(STAFF_EMAIL).set({
      email: STAFF_EMAIL,
      name: "موظف موقوف",
      role: "catalog_editor",
      isActive: false,
      passwordSalt: "salt12345678",
      passwordHash: SAMPLE_HASH,
    });
  });

  // 1. Unverified email trying to spoof owner or staff email -> DENIED
  const spoofOwner = testEnv
    .authenticatedContext(ATTACKER_UID, { email: OWNER_EMAIL, email_verified: false })
    .firestore();
  await assertFails(spoofOwner.collection("store_orders").get());
  await assertFails(spoofOwner.collection("staff_accounts").get());

  const spoofStaff = testEnv
    .authenticatedContext(ATTACKER_UID, { email: STAFF_EMAIL, email_verified: false })
    .firestore();
  await assertFails(spoofStaff.collection("staff_accounts").doc(STAFF_EMAIL).get());
  await assertFails(
    spoofStaff.collection("products").doc("prod_bad").set({
      name: "Spoof",
      category: "grocery",
      price: 1,
      weight: "1",
      imageUrl: "https://example.com/x.jpg",
    })
  );

  // 2. Deactivated staff (isActive: false) -> DENIED even with verified Google email
  const deactivatedDb = staffGoogleDb();
  await assertFails(
    deactivatedDb.collection("products").doc("prod_disabled").set({
      name: "Blocked",
      category: "grocery",
      price: 10,
      weight: "1",
      imageUrl: "https://example.com/x.jpg",
    })
  );
});

test("Authenticated customer: isolated personal orders under /users/{uid}/orders", async () => {
  const custDb = testEnv.authenticatedContext(CUSTOMER_UID, { email: "cust@gmail.com", email_verified: true }).firestore();
  const otherDb = testEnv.authenticatedContext(ATTACKER_UID, { email: "other@gmail.com", email_verified: true }).firestore();

  await assertSucceeds(
    custDb.collection("users").doc(CUSTOMER_UID).collection("orders").doc("ORD-111").set({
      userId: CUSTOMER_UID,
      customerName: "كريم",
      customerPhone: "01011223344",
      customerAddress: "حي الياسمين",
      paymentMethod: "cash",
      status: "new",
      itemsJson: "[]",
      subtotal: 100,
      deliveryFee: 20,
      grandTotal: 120,
    })
  );

  await assertSucceeds(custDb.collection("users").doc(CUSTOMER_UID).collection("orders").get());
  await assertFails(otherDb.collection("users").doc(CUSTOMER_UID).collection("orders").get());
});

test("Order ratings: guests can submit 1-5 star ratings & read averages; invalid payloads and guest deletes rejected", async () => {
  const db = guestDb();
  const owner = ownerDb();
  const created = Date.now() - 5000;

  await assertSucceeds(
    db.collection("order_ratings").doc("ORD-555111").set({
      orderId: "ORD-555111",
      stars: 5,
      comment: "خدمة ممتازة وتوصيل سريع جداً",
      customerName: "أحمد محمود",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Guests can read ratings and update while preserving createdAt
  await assertSucceeds(db.collection("order_ratings").get());
  await assertSucceeds(
    db.collection("order_ratings").doc("ORD-555111").update({
      stars: 4,
      comment: "جيد جداً",
      updatedAt: Date.now(),
    })
  );

  // Invalid stars (0 or 6), extra keys, mutated createdAt, or guest delete must FAIL
  await assertFails(
    db.collection("order_ratings").doc("ORD-555222").set({
      orderId: "ORD-555222",
      stars: 6,
      comment: "خارج النطاق",
      customerName: "زائر",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    db.collection("order_ratings").doc("ORD-555333").set({
      orderId: "ORD-555333",
      stars: 5,
      comment: "محاولة تمرير حقل إضافي",
      customerName: "زائر",
      customerPhone: "01000000000",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    db.collection("order_ratings").doc("ORD-555111").update({
      createdAt: Date.now(),
      updatedAt: Date.now(),
    })
  );
  await assertFails(db.collection("order_ratings").doc("ORD-555111").delete());

  // Only Owner Admin can delete a rating
  await assertSucceeds(owner.collection("order_ratings").doc("ORD-555111").delete());
});

