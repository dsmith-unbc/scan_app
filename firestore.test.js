const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validGasReceiptPayload(overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: ALICE_UID,
    merchantName: "Petro-Canada",
    receiptType: "GAS",
    purchaseDate: "2026-12-15",
    subtotal: 68.5,
    tax: 3.43,
    total: 71.93,
    paymentMethod: "Visa",
    merchantAddress: "100 King St, Toronto, ON",
    notes: "Highway fill-up",
    gallons: 11.89,
    pricePerGallon: 6.05,
    fuelGrade: "Regular 87",
    odometer: 94210.5,
    lineItems: [],
    source: "AI_SCAN",
    fuelUnit: "L",
    distanceUnit: "KM",
    fuelVolume: 45.0,
    pricePerUnit: 1.599,
    vehicleId: "veh_civic",
    vehicleName: "2022 Honda Civic",
    cardLast4: "4242",
    buyerInitials: "DS",
    buyerName: "Devon Smith",
    region: "Toronto",
    provinceState: "ON",
    country: "Canada",
    distanceTraveled: 485.5,
    hasImage: true,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validReceiptImagePayload(overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: ALICE_UID,
    mimeType: "image/jpeg",
    imageBase64: "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRof",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validLegacyReceiptPayload() {
  const now = new Date(Date.now() - 2000);
  return {
    userId: ALICE_UID,
    merchantName: "Trader Joe's",
    receiptType: "GROCERY",
    purchaseDate: "2026-12-10",
    subtotal: 32.45,
    tax: 1.95,
    total: 34.4,
    paymentMethod: "Apple Pay",
    merchantAddress: "2800 Bee Cave Rd",
    notes: "",
    gallons: 0.0,
    pricePerGallon: 0.0,
    fuelGrade: "",
    odometer: 0,
    lineItems: [
      {
        name: "Organic Whole Milk",
        quantity: 1.0,
        unitPrice: 4.99,
        lineTotal: 4.99,
        itemCategory: "Dairy",
      },
    ],
    source: "AI_SCAN",
    createdAt: now,
    updatedAt: now,
  };
}

function validVehiclePayload(overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: ALICE_UID,
    name: "2022 Honda Civic",
    make: "Honda",
    model: "Civic",
    year: 2022,
    licensePlate: "ABCD 123",
    preferredDistanceUnit: "KM",
    preferredFuelUnit: "L",
    defaultFuelGrade: "Regular 87",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validCardProfilePayload(overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: ALICE_UID,
    cardLast4: "4242",
    cardLabel: "RBC Visa",
    personInitials: "DS",
    personName: "Devon Smith",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated access denied across receipts, vehicles, and cardProfiles", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const base = unauthDb.collection("users").doc(ALICE_UID);
  await assertFails(base.collection("receipts").get());
  await assertFails(base.collection("vehicles").get());
  await assertFails(base.collection("cardProfiles").get());
  await assertFails(base.collection("vehicles").doc("v1").set(validVehiclePayload()));
  await assertFails(base.collection("cardProfiles").doc("c1").set(validCardProfilePayload()));
});

test("Owner CRUD works for extended receipts, legacy receipts, vehicles, and cardProfiles", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const base = aliceDb.collection("users").doc(ALICE_UID);

  // Extended + legacy receipts
  await assertSucceeds(base.collection("receipts").doc("gas_ext").set(validGasReceiptPayload()));
  await assertSucceeds(base.collection("receipts").doc("groc_leg").set(validLegacyReceiptPayload()));
  await assertSucceeds(
    base.collection("receipts").doc("groc_leg").update({
      cardLast4: "8899",
      buyerInitials: "AS",
      buyerName: "Alex Smith",
      region: "Ottawa",
      provinceState: "ON",
      country: "Canada",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Vehicles
  await assertSucceeds(base.collection("vehicles").get());
  await assertSucceeds(base.collection("vehicles").doc("veh_1").set(validVehiclePayload()));
  await assertSucceeds(
    base.collection("vehicles").doc("veh_1").update({
      preferredDistanceUnit: "MI",
      preferredFuelUnit: "GAL",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(base.collection("vehicles").doc("veh_1").delete());

  // Card Profiles
  await assertSucceeds(base.collection("cardProfiles").get());
  await assertSucceeds(base.collection("cardProfiles").doc("card_1").set(validCardProfilePayload()));
  await assertSucceeds(
    base.collection("cardProfiles").doc("card_1").update({
      personInitials: "DJS",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(base.collection("cardProfiles").doc("card_1").delete());
});

test("Validation rejects bad card digits, bad units, bad year, ghost fields, and cross-user writes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const base = aliceDb.collection("users").doc(ALICE_UID);

  await assertFails(
    base.collection("receipts").doc("bad_card").set(validGasReceiptPayload({ cardLast4: "12AB" }))
  );
  await assertFails(
    base.collection("receipts").doc("bad_unit").set(validGasReceiptPayload({ fuelUnit: "PINTS" }))
  );
  await assertFails(
    base.collection("receipts").doc("bad_dist").set(validGasReceiptPayload({ distanceUnit: "YARDS" }))
  );
  await assertFails(
    base.collection("receipts").doc("bad_trip_neg").set(validGasReceiptPayload({ distanceTraveled: -10 }))
  );
  await assertFails(
    base.collection("receipts").doc("bad_trip_big").set(validGasReceiptPayload({ distanceTraveled: 60000 }))
  );
  await assertFails(
    base.collection("receipts").doc("bad_odo_neg").set(validGasReceiptPayload({ odometer: -1.5 }))
  );
  await assertFails(
    base.collection("vehicles").doc("bad_yr").set(validVehiclePayload({ year: 1850 }))
  );
  await assertFails(
    base.collection("vehicles").doc("bad_ghost").set(validVehiclePayload({ isAdmin: true }))
  );
  await assertFails(
    base.collection("cardProfiles").doc("bad_digits").set(validCardProfilePayload({ cardLast4: "123" }))
  );
  await assertFails(
    base.collection("cardProfiles").doc("bad_init").set(validCardProfilePayload({ personInitials: "" }))
  );

  // Cross-user isolation
  const bobBase = aliceDb.collection("users").doc(BOB_UID);
  await assertFails(bobBase.collection("vehicles").get());
  await assertFails(bobBase.collection("cardProfiles").get());
  await assertFails(bobBase.collection("receiptImages").doc("r1").get());
  await assertFails(
    bobBase.collection("vehicles").doc("v1").set(validVehiclePayload({ userId: BOB_UID }))
  );
  await assertFails(
    bobBase.collection("receiptImages").doc("r1").set(validReceiptImagePayload({ userId: BOB_UID }))
  );
});

test("Receipt images enforce owner get/create/update/delete, deny list, and validate size/mime", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceImgs = aliceDb.collection("users").doc(ALICE_UID).collection("receiptImages");

  // Unauthenticated denied
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("receiptImages").doc("r1").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("receiptImages").doc("r1").set(validReceiptImagePayload())
  );

  // List denied even for owner
  await assertFails(aliceImgs.get());

  // Owner CRUD succeeds
  await assertSucceeds(aliceImgs.doc("r1").set(validReceiptImagePayload()));
  await assertSucceeds(aliceImgs.doc("r1").get());
  await assertSucceeds(
    aliceImgs.doc("r1").update({
      imageBase64: "/9j/4AAQSkZJRgABAQEASABIAAD/2wBDAP/",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(aliceImgs.doc("r1").delete());

  // Validation rejects wrong mimeType, empty/oversized payload, ghost field
  await assertFails(aliceImgs.doc("bad_mime").set(validReceiptImagePayload({ mimeType: "image/png" })));
  await assertFails(aliceImgs.doc("bad_empty").set(validReceiptImagePayload({ imageBase64: "" })));
  await assertFails(aliceImgs.doc("bad_big").set(validReceiptImagePayload({ imageBase64: "A".repeat(650001) })));
  await assertFails(aliceImgs.doc("bad_ghost").set(validReceiptImagePayload({ extraField: "nope" })));
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("receipts").doc("bad_hasimg").set(
      validGasReceiptPayload({ hasImage: "yes" })
    )
  );
});

test("Shared households enforce invite-based join, member sync CRUD, non-member denial, and leave", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_789").firestore();

  const hid = "hh_smith_family";
  const code = "SNAP7K2M";
  const now = new Date(Date.now() - 2000);

  // Alice creates household + invite
  await assertSucceeds(
    aliceDb.collection("households").doc(hid).set({
      name: "Smith Household",
      ownerUid: ALICE_UID,
      memberUids: [ALICE_UID],
      memberEmails: ["alice@example.com"],
      inviteCode: code,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("householdInvites").doc(code).set({
      householdId: hid,
      householdName: "Smith Household",
      ownerUid: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Unauthenticated and non-member access denied
  await assertFails(unauthDb.collection("householdInvites").doc(code).get());
  await assertFails(aliceDb.collection("householdInvites").get()); // No listing invites
  await assertFails(bobDb.collection("households").doc(hid).get());
  await assertFails(bobDb.collection("households").doc(hid).collection("receipts").get());

  // Bob can look up exact invite code and join
  await assertSucceeds(bobDb.collection("householdInvites").doc(code).get());
  await assertSucceeds(
    bobDb.collection("households").doc(hid).update({
      memberUids: [ALICE_UID, BOB_UID],
      memberEmails: ["alice@example.com", "bob@example.com"],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Both Alice and Bob can query their household and sync receipts/vehicles/cards/images
  await assertSucceeds(
    bobDb.collection("households").where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    aliceDb.collection("households").doc(hid).collection("vehicles").doc("v1").set(
      validVehiclePayload({ userId: ALICE_UID })
    )
  );
  await assertSucceeds(
    bobDb.collection("households").doc(hid).collection("vehicles").get()
  );
  await assertSucceeds(
    bobDb.collection("households").doc(hid).collection("receipts").doc("r1").set(
      validGasReceiptPayload({ userId: BOB_UID })
    )
  );
  await assertSucceeds(
    aliceDb.collection("households").doc(hid).collection("receipts").doc("r1").update({
      notes: "Confirmed by Alice",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertSucceeds(
    bobDb.collection("households").doc(hid).collection("receiptImages").doc("r1").set(
      validReceiptImagePayload({ userId: BOB_UID })
    )
  );
  await assertSucceeds(
    aliceDb.collection("households").doc(hid).collection("receiptImages").doc("r1").get()
  );
  await assertFails(
    aliceDb.collection("households").doc(hid).collection("receiptImages").get()
  );

  // Charlie (non-member) still denied
  await assertFails(charlieDb.collection("households").doc(hid).collection("receipts").get());

  // Bob can leave, and immediately loses access
  await assertSucceeds(
    bobDb.collection("households").doc(hid).update({
      memberUids: [ALICE_UID],
      memberEmails: ["alice@example.com"],
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(bobDb.collection("households").doc(hid).collection("receipts").get());

  // Revoking invite blocks new joins
  await assertSucceeds(aliceDb.collection("householdInvites").doc(code).delete());
  await assertFails(
    charlieDb.collection("households").doc(hid).update({
      memberUids: [ALICE_UID, "charlie_789"],
      memberEmails: ["alice@example.com", "charlie@example.com"],
      updatedAt: new Date(Date.now() - 50),
    })
  );
});

test("Personal vaultGroups, settings preferences, and receipt groupIds enforce owner isolation and validation", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const aliceBase = aliceDb.collection("users").doc(ALICE_UID);

  // Unauthenticated and cross-user denied
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("vaultGroups").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("vaultGroups").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").get());

  // Vault groups CRUD
  await assertSucceeds(
    aliceBase.collection("vaultGroups").doc("grp_work").set({
      userId: ALICE_UID,
      name: "Work Expenses",
      colorKey: "BLUE",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceBase.collection("vaultGroups").get());
  await assertSucceeds(
    aliceBase.collection("vaultGroups").doc("grp_work").update({
      name: "Work & Tax",
      colorKey: "AMBER",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceBase.collection("vaultGroups").doc("grp_bad").set({
      userId: ALICE_UID,
      name: "Bad Color",
      colorKey: "NEON",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Receipt with multiple groupIds succeeds; non-string or oversized fails
  await assertSucceeds(
    aliceBase.collection("receipts").doc("r_grouped").set(
      validGasReceiptPayload({ groupIds: ["grp_work", "grp_trip"] })
    )
  );
  await assertFails(
    aliceBase.collection("receipts").doc("r_bad_grp").set(
      validGasReceiptPayload({ groupIds: [123] })
    )
  );
  await assertFails(
    aliceBase.collection("receipts").doc("r_too_many_grp").set(
      validGasReceiptPayload({ groupIds: Array.from({ length: 21 }, (_, i) => `g_${i}`) })
    )
  );

  // Receipt with TRANSIT type succeeds; invalid type fails
  await assertSucceeds(
    aliceBase.collection("receipts").doc("r_transit").set(
      validGasReceiptPayload({
        merchantName: "BC Ferries",
        receiptType: "TRANSIT",
        gallons: 0,
        pricePerGallon: 0,
        fuelVolume: 0,
        pricePerUnit: 0,
        odometer: 0,
        distanceTraveled: 0,
        fuelGrade: "",
        vehicleId: "",
        vehicleName: "",
      })
    )
  );
  await assertFails(
    aliceBase.collection("receipts").doc("r_bad_type").set(
      validGasReceiptPayload({ receiptType: "FLIGHT" })
    )
  );

  // PRESCRIPTION and MISC receipts with customCategory succeed; oversized customCategory fails
  await assertSucceeds(
    aliceBase.collection("receipts").doc("r_rx").set(
      validGasReceiptPayload({
        merchantName: "Shoppers Drug Mart",
        receiptType: "PRESCRIPTION",
        gallons: 0,
        pricePerGallon: 0,
        fuelVolume: 0,
        pricePerUnit: 0,
        odometer: 0,
        distanceTraveled: 0,
        fuelGrade: "",
        vehicleId: "",
        vehicleName: "",
        customCategory: "",
      })
    )
  );
  await assertSucceeds(
    aliceBase.collection("receipts").doc("r_misc").set(
      validGasReceiptPayload({
        merchantName: "Home Depot",
        receiptType: "MISC",
        customCategory: "Home Repair",
        gallons: 0,
        pricePerGallon: 0,
        fuelVolume: 0,
        pricePerUnit: 0,
        odometer: 0,
        distanceTraveled: 0,
        fuelGrade: "",
        vehicleId: "",
        vehicleName: "",
      })
    )
  );
  await assertSucceeds(
    aliceBase.collection("receipts").doc("r_misc").update({
      customCategory: "Hardware",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceBase.collection("receipts").doc("r_bad_custom_cat").set(
      validGasReceiptPayload({
        receiptType: "MISC",
        customCategory: "X".repeat(61),
      })
    )
  );

  // Preferences CRUD; listing denied
  await assertFails(aliceBase.collection("settings").get());
  await assertSucceeds(
    aliceBase.collection("settings").doc("preferences").set({
      userId: ALICE_UID,
      defaultGasTargets: ["SHARED", "GROUP:grp_work"],
      defaultGroceryTargets: ["SHARED"],
      defaultTransitTargets: ["PERSONAL", "GROUP:grp_work"],
      defaultPrescriptionTargets: ["PERSONAL"],
      defaultMiscTargets: ["PERSONAL"],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceBase.collection("settings").doc("preferences").get());
  await assertSucceeds(
    aliceBase.collection("settings").doc("preferences").update({
      defaultGasTargets: ["PERSONAL"],
      defaultTransitTargets: ["SHARED"],
      defaultPrescriptionTargets: ["PERSONAL", "GROUP:grp_work"],
      defaultMiscTargets: ["SHARED"],
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceBase.collection("settings").doc("other_doc").set({
      userId: ALICE_UID,
      defaultGasTargets: ["PERSONAL"],
      defaultGroceryTargets: ["PERSONAL"],
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Multi-photo slots, imageCount, EYE_CARE prescriptions, WARRANTY receipts, and defaultWarrantyTargets validate properly", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceBase = aliceDb.collection("users").doc(ALICE_UID);
  const aliceImgs = aliceBase.collection("receiptImages");
  const now = new Date(Date.now() - 2000);

  // Extra photo slots (1..4) in receiptImages succeed for owner and are denied to non-owner
  for (let i = 1; i <= 4; i++) {
    await assertSucceeds(aliceImgs.doc(`r1__${i}`).set(validReceiptImagePayload()));
    await assertSucceeds(aliceImgs.doc(`r1__${i}`).get());
  }
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("receiptImages").doc("r1__1").get());

  // imageCount bounds (0..5 allowed, >5 or wrong type rejected)
  await assertSucceeds(
    aliceBase.collection("receipts").doc("r_multi_img").set(
      validGasReceiptPayload({ hasImage: true, imageCount: 5 })
    )
  );
  await assertFails(
    aliceBase.collection("receipts").doc("r_img_6").set(
      validGasReceiptPayload({ hasImage: true, imageCount: 6 })
    )
  );
  await assertFails(
    aliceBase.collection("receipts").doc("r_img_str").set(
      validGasReceiptPayload({ hasImage: true, imageCount: "2" })
    )
  );

  // PRESCRIPTION with EYE_CARE / PHARMACY / "" allowed; invalid category rejected
  await assertSucceeds(
    aliceBase.collection("receipts").doc("r_eye").set(
      validGasReceiptPayload({
        merchantName: "Costco Optical",
        receiptType: "PRESCRIPTION",
        prescriptionCategory: "EYE_CARE",
        gallons: 0,
        pricePerGallon: 0,
        fuelVolume: 0,
        pricePerUnit: 0,
        odometer: 0,
        distanceTraveled: 0,
        fuelGrade: "",
        vehicleId: "",
        vehicleName: "",
      })
    )
  );
  await assertSucceeds(
    aliceBase.collection("receipts").doc("r_eye").update({
      prescriptionCategory: "PHARMACY",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceBase.collection("receipts").doc("r_bad_rx_cat").set(
      validGasReceiptPayload({
        receiptType: "PRESCRIPTION",
        prescriptionCategory: "DENTAL",
      })
    )
  );

  // WARRANTY receipt create/update/validation
  await assertSucceeds(
    aliceBase.collection("receipts").doc("r_warranty").set(
      validGasReceiptPayload({
        merchantName: "Best Buy",
        receiptType: "WARRANTY",
        warrantyProduct: "Samsung 65\" OLED TV",
        warrantySerial: "SN-99887766",
        warrantyMonths: 24,
        warrantyLifetime: false,
        warrantyExpiryDate: "2028-12-15",
        imageCount: 2,
        gallons: 0,
        pricePerGallon: 0,
        fuelVolume: 0,
        pricePerUnit: 0,
        odometer: 0,
        distanceTraveled: 0,
        fuelGrade: "",
        vehicleId: "",
        vehicleName: "",
      })
    )
  );
  await assertSucceeds(
    aliceBase.collection("receipts").doc("r_warranty").update({
      warrantyLifetime: true,
      warrantyMonths: 0,
      warrantyExpiryDate: "",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceBase.collection("receipts").doc("r_bad_war_mo").set(
      validGasReceiptPayload({ receiptType: "WARRANTY", warrantyMonths: 1201 })
    )
  );
  await assertFails(
    aliceBase.collection("receipts").doc("r_bad_war_date").set(
      validGasReceiptPayload({ receiptType: "WARRANTY", warrantyExpiryDate: "12/15/2028" })
    )
  );
  await assertFails(
    aliceBase.collection("receipts").doc("r_bad_war_life").set(
      validGasReceiptPayload({ receiptType: "WARRANTY", warrantyLifetime: "yes" })
    )
  );
  await assertFails(
    aliceBase.collection("receipts").doc("r_bad_war_prod").set(
      validGasReceiptPayload({ receiptType: "WARRANTY", warrantyProduct: "P".repeat(121) })
    )
  );
  await assertFails(
    aliceBase.collection("receipts").doc("r_bad_war_serial").set(
      validGasReceiptPayload({ receiptType: "WARRANTY", warrantySerial: "S".repeat(81) })
    )
  );

  // UserPreferences defaultWarrantyTargets
  await assertSucceeds(
    aliceBase.collection("settings").doc("preferences").set({
      userId: ALICE_UID,
      defaultGasTargets: ["SHARED"],
      defaultGroceryTargets: ["SHARED"],
      defaultWarrantyTargets: ["PERSONAL", "GROUP:grp_warranty"],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceBase.collection("settings").doc("preferences").update({
      defaultWarrantyTargets: ["SHARED"],
      updatedAt: new Date(Date.now() - 100),
    })
  );
});
