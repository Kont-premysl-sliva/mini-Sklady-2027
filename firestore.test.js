const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_owner_123";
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

// --- 1. Unauthenticated access denied across all collections ---
test("Unauthenticated user cannot read or write any Minisklady collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const base = unauthDb.collection("users").doc(ALICE_UID);

  await assertFails(base.collection("sklady").get());
  await assertFails(base.collection("koje").get());
  await assertFails(base.collection("rezervace").get());
  await assertFails(base.collection("udalosti").get());

  await assertFails(
    base.collection("sklady").doc("sklad_1").set({
      oznaceni: "Sklad A",
      barva: "#B71C1C",
      popis: "Test",
      createdAt: nowPast(),
      updatedAt: nowPast(),
    })
  );
});

// --- 2. Sklad create, partial update, list, delete & guards ---
test("Owner can create, list, partially update, and delete Sklad; guards reject bad payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const sklady = aliceDb.collection("users").doc(ALICE_UID).collection("sklady");
  const created = nowPast(10000);

  // Empty list query succeeds
  await assertSucceeds(sklady.get());

  // Valid create (no @DocumentId `id` field)
  await assertSucceeds(
    sklady.doc("sklad_1").set({
      oznaceni: "Sklad A - Centrální",
      barva: "#8c1435",
      popis: "Průmyslová 12, Praha",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid partial update (preserves createdAt)
  await assertSucceeds(
    sklady.doc("sklad_1").update({
      popis: "Průmyslová 14, Praha",
      obrazekUri: "data:image/jpeg;base64,AAAA",
      updatedAt: nowPast(1000),
    })
  );

  // Reject mutating createdAt
  await assertFails(
    sklady.doc("sklad_1").update({
      createdAt: nowPast(500),
      updatedAt: nowPast(500),
    })
  );

  // Reject ghost field / @DocumentId `id` key on create
  await assertFails(
    sklady.doc("sklad_2").set({
      id: "sklad_2",
      oznaceni: "Bad Sklad",
      barva: "#000000",
      popis: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    sklady.doc("sklad_3").set({
      oznaceni: "Future Sklad",
      barva: "#000000",
      popis: "",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Delete succeeds
  await assertSucceeds(sklady.doc("sklad_1").delete());
});

// --- 3. Koje create, update, delete & cross-user denial ---
test("Owner can manage Koje; another user cannot read or write Alice's Koje", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceKoje = aliceDb.collection("users").doc(ALICE_UID).collection("koje");
  const bobViewOfAliceKoje = bobDb.collection("users").doc(ALICE_UID).collection("koje");
  const created = nowPast(10000);

  await assertSucceeds(
    aliceKoje.doc("koje_1").set({
      znaceni: "A01",
      kod: "",
      typ: "M",
      popis: "Přízemí, 4 m2",
      stav: "Volná",
      obsazeno: false,
      najemci: [
        { nazev: "Lachovski Mateusz", predano: "17.08.2018", vraceno: "16.04.2023", kontejner: "S 17003" }
      ],
      skladId: "sklad_1",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceKoje.doc("koje_1").update({
      stav: "Obsazeno",
      obsazeno: true,
      najemceJmeno: "Brady Martina",
      najemceKontakt: "+420 777 111 222",
      najemci: [
        { nazev: "Lachovski Mateusz", predano: "17.08.2018", vraceno: "16.04.2023", kontejner: "S 17003" },
        { nazev: "Brady Martina", predano: "23.05.2023", vraceno: "", kontejner: "Skladový S 17003" }
      ],
      updatedAt: nowPast(1000),
    })
  );

  // Reject wrong type for najemci
  await assertFails(
    aliceKoje.doc("koje_1").update({
      najemci: "not-a-list",
      updatedAt: nowPast(500),
    })
  );

  // Cross-user read/list/update/delete denied
  await assertFails(bobViewOfAliceKoje.get());
  await assertFails(bobViewOfAliceKoje.doc("koje_1").get());
  await assertFails(
    bobViewOfAliceKoje.doc("koje_1").update({
      kod: "9999",
      updatedAt: nowPast(500),
    })
  );
  await assertFails(bobViewOfAliceKoje.doc("koje_1").delete());
});

// --- 4. Rezervace create, optional int fields & update ---
test("Owner can create and update Rezervace with optional dates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const rez = aliceDb.collection("users").doc(ALICE_UID).collection("rezervace");
  const created = nowPast(10000);

  await assertSucceeds(
    rez.doc("rez_1").set({
      jmeno: "Petr Svoboda",
      email: "petr@svoboda.cz",
      telefon: "+420 721 333 444",
      pozadovanyTyp: "M",
      zprava: "Zájem o pronájem",
      op: "",
      platceDph: false,
      smlouvaOdeslana: false,
      stav: "Nová",
      datumVytvoreni: Date.now() - 5000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    rez.doc("rez_1").update({
      stav: "Vyřizuje se",
      datumZahajeni: Date.now(),
      smlouvaOdeslana: true,
      updatedAt: nowPast(1000),
    })
  );

  // Reject wrong type on platceDph
  await assertFails(
    rez.doc("rez_1").update({
      platceDph: "Ano",
      updatedAt: nowPast(500),
    })
  );
});

// --- 5. Udalost create, list, delete & immutability ---
test("Owner can create, list, and delete Udalost; update is forbidden", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const udalosti = aliceDb.collection("users").doc(ALICE_UID).collection("udalosti");

  await assertSucceeds(
    udalosti.doc("ud_1").set({
      uzivatel: "Správce",
      typZmeny: "Synchronizace",
      popis: "Propojeno s Firebase",
      datumCas: Date.now() - 1000,
      createdAt: nowPast(2000),
    })
  );

  await assertSucceeds(udalosti.get());
  await assertFails(
    udalosti.doc("ud_1").update({
      popis: "Tampered history",
    })
  );
  await assertSucceeds(udalosti.doc("ud_1").delete());
});
