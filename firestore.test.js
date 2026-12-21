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
        { nazev: "Novák Petr", predano: "17.08.2018", vraceno: "16.04.2023", kontejner: "S 17003" }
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
      najemceJmeno: "Dvořáková Jana",
      najemceKontakt: "+420 777 111 222",
      najemci: [
        { nazev: "Novák Petr", predano: "17.08.2018", vraceno: "16.04.2023", kontejner: "S 17003" },
        { nazev: "Dvořáková Jana", predano: "23.05.2023", vraceno: "", kontejner: "Skladový S 17003" }
      ],
      fotografie: [
        "data:image/jpeg;base64,AAA1",
        "data:image/jpeg;base64,AAA2",
        "data:image/jpeg;base64,AAA3",
        "data:image/jpeg;base64,AAA4"
      ],
      mapaX: 600,
      mapaY: 1000,
      mapaSirka: 400,
      mapaVyska: 200,
      updatedAt: nowPast(1000),
    })
  );

  // Partial photo-only auto-save update (used by mobile immediate photo save)
  await assertSucceeds(
    aliceKoje.doc("koje_1").update({
      fotografie: [
        "data:image/jpeg;base64," + "A".repeat(80),
        "data:image/jpeg;base64," + "B".repeat(80)
      ],
      obrazekUri: "data:image/jpeg;base64," + "A".repeat(80),
      updatedAt: nowPast(800),
    })
  );

  // Partial photo-only clear update (removing all photos sets obrazekUri to null)
  await assertSucceeds(
    aliceKoje.doc("koje_1").update({
      fotografie: [],
      obrazekUri: null,
      updatedAt: nowPast(600),
    })
  );

  // Reject wrong type for najemci, >4 photos for fotografie, and out-of-bounds map coordinates
  await assertFails(
    aliceKoje.doc("koje_1").update({
      najemci: "not-a-list",
      updatedAt: nowPast(500),
    })
  );
  await assertFails(
    aliceKoje.doc("koje_1").update({
      fotografie: ["p1", "p2", "p3", "p4", "p5"],
      updatedAt: nowPast(500),
    })
  );
  await assertFails(
    aliceKoje.doc("koje_1").update({
      mapaX: -200,
      updatedAt: nowPast(500),
    })
  );
  await assertFails(
    aliceKoje.doc("koje_1").update({
      mapaSirka: 10,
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
      jmeno: "Novák Jan",
      adresa: "Nádražní 10, Ostrava 702 00",
      email: "jan.novak@example.cz",
      telefon: "+420 777 000 000",
      pozadovanyTyp: "L+",
      delkaNajmu: "6 měsíců",
      cena: "2 990 Kč s DPH / měsíc (2 471 Kč bez DPH)",
      zprava: "Možné prodloužení",
      datumZahajeni: Date.UTC(2026, 11, 9, 12, 0, 0),
      ukonceniPronajmu: Date.UTC(2027, 5, 9, 12, 0, 0),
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
      jmeno: "Ukázková Firma s.r.o.",
      adresa: "Nádražní 10, Ostrava 702 00",
      ico: "27082440",
      dic: "CZ27082440",
      platceDph: true,
      delkaNajmu: "12 měsíců",
      cena: "2 690 Kč s DPH / měsíc",
      datumZahajeni: Date.now(),
      smlouvaOdeslana: true,
      updatedAt: nowPast(1000),
    })
  );

  // Reject wrong type on platceDph, adresa, ico, and overlong dic
  await assertFails(
    rez.doc("rez_1").update({
      platceDph: "Ano",
      updatedAt: nowPast(500),
    })
  );
  await assertFails(
    rez.doc("rez_1").update({
      adresa: 12345,
      updatedAt: nowPast(500),
    })
  );
  await assertFails(
    rez.doc("rez_1").update({
      ico: 27082440,
      updatedAt: nowPast(500),
    })
  );
  await assertFails(
    rez.doc("rez_1").update({
      dic: "CZ1234567890123456789012345678901",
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

// --- 6. Areal 65-unit catalog batch create & coordinate update payloads ---
test("Owner can batch-create and layout-update real AREAL_KOJE_CATALOG units (001-065)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const koje = aliceDb.collection("users").doc(ALICE_UID).collection("koje");
  const sklady = aliceDb.collection("users").doc(ALICE_UID).collection("sklady");
  const created = nowPast(10000);

  const batch = aliceDb.batch();
  batch.set(sklady.doc("sklad_1"), {
    oznaceni: "Minisklady – Hlavní areál",
    barva: "#8c1435",
    popis: "Hlavní skladovací areál Minisklady",
    createdAt: created,
    updatedAt: created,
  });
  batch.set(koje.doc("koje_001"), {
    znaceni: "SKLAD. KON994051-4",
    kod: "001",
    typ: "XL",
    popis: "Skladový kontejner SKLAD. KON994051-4 (typ XL, 200×600) – horní levá sekce • ev. č. 183",
    stav: "Obsazeno",
    obsazeno: true,
    najemceJmeno: "Ukázková Firma s.r.o.",
    najemci: [{ nazev: "Ukázková Firma s.r.o.", predano: "", vraceno: "", kontejner: "SKLAD. KON994051-4" }],
    fotografie: [],
    skladId: "sklad_1",
    mapaX: 0,
    mapaY: 0,
    mapaSirka: 200,
    mapaVyska: 600,
    createdAt: created,
    updatedAt: created,
  });
  batch.set(koje.doc("koje_002"), {
    znaceni: "XL584984-9",
    kod: "002",
    typ: "XL",
    popis: "Skladový kontejner XL584984-9 (typ XL, 200×600) – horní levá sekce",
    stav: "Volná",
    obsazeno: false,
    najemci: [],
    fotografie: [],
    skladId: "sklad_1",
    mapaX: 200,
    mapaY: 0,
    mapaSirka: 200,
    mapaVyska: 600,
    createdAt: created,
    updatedAt: created,
  });
  batch.set(koje.doc("koje_065"), {
    znaceni: "L20034",
    kod: "065",
    typ: "L",
    popis: "Skladový kontejner L20034 (typ L, 600×200) – pravý blok • příznak F",
    stav: "Obsazeno",
    obsazeno: true,
    najemci: [],
    fotografie: [],
    skladId: "sklad_1",
    mapaX: 5000,
    mapaY: 2200,
    mapaSirka: 600,
    mapaVyska: 200,
    createdAt: created,
    updatedAt: created,
  });
  await assertSucceeds(batch.commit());

  // Layout reset update preserves immutable createdAt and writes null for cleared optional fields
  await assertSucceeds(
    koje.doc("koje_002").update({
      znaceni: "XL584984-9",
      kod: "002",
      typ: "XL",
      popis: "Skladový kontejner XL584984-9 (typ XL, 200×600) – horní levá sekce",
      stav: "Volná",
      obsazeno: false,
      najemceJmeno: null,
      najemceKontakt: null,
      najemci: [],
      fotografie: [],
      obrazekUri: null,
      skladId: "sklad_1",
      mapaX: 200,
      mapaY: 0,
      mapaSirka: 200,
      mapaVyska: 600,
      updatedAt: nowPast(1000),
    })
  );
});

// --- 7. Dokumenty (editable contract & VOP templates) ---
test("Owner can manage editable contract and VOP templates; unauth and cross-user denied", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceDocs = aliceDb.collection("users").doc(ALICE_UID).collection("dokumenty");
  const bobView = bobDb.collection("users").doc(ALICE_UID).collection("dokumenty");
  const created = nowPast(10000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("dokumenty").get());
  await assertSucceeds(aliceDocs.get());

  await assertSucceeds(
    aliceDocs.doc("vzor_smlouvy").set({
      typ: "vzor_smlouvy",
      nazev: "Vzor nájemní smlouvy MiniSklady Ostrava",
      obsahJson: JSON.stringify({ headerTitle: "SMLOUVA O PRONÁJMU" }),
      upraveno: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDocs.doc("vzor_smlouvy").update({
      obsahJson: JSON.stringify({ headerTitle: "SMLOUVA O PRONÁJMU – UPRAVENÁ" }),
      upraveno: true,
      updatedAt: nowPast(1000),
    })
  );

  // Reject mutating createdAt or injecting unexpected key
  await assertFails(
    aliceDocs.doc("vzor_smlouvy").update({
      createdAt: nowPast(500),
      updatedAt: nowPast(500),
    })
  );
  await assertFails(
    aliceDocs.doc("vzor_vop").set({
      id: "vzor_vop",
      typ: "vzor_vop",
      nazev: "VOP",
      obsahJson: "{}",
      upraveno: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(bobView.get());
  await assertFails(bobView.doc("vzor_smlouvy").delete());
  await assertSucceeds(aliceDocs.doc("vzor_smlouvy").delete());
});

// --- 8. Smlouvy (saved rental contracts archive) ---
test("Owner can create, list, update, and delete saved contracts; guards reject bad payloads and cross-user access", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceSmlouvy = aliceDb.collection("users").doc(ALICE_UID).collection("smlouvy");
  const bobView = bobDb.collection("users").doc(ALICE_UID).collection("smlouvy");
  const created = nowPast(10000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("smlouvy").get());
  await assertSucceeds(aliceSmlouvy.get());

  await assertSucceeds(
    aliceSmlouvy.doc("sml_1700000001").set({
      cisloSmlouvy: "SML-2026-001",
      kojeId: "koje_001",
      kojeOznaceni: "M24085",
      kojeTyp: "M",
      rezervaceId: "rez_1",
      najemceJmeno: "Jan Novák",
      najemceAdresa: "Nádražní 10, Ostrava",
      najemceIco: "27082440",
      najemceTelefon: "+420 777 000 000",
      najemceEmail: "jan.novak@example.cz",
      cipCislo: "4821",
      cipPocetKs: "1",
      dobaNajmu: "01.01.2027 – 30.06.2027",
      cenaNajmu: "2 490 Kč za měsíc",
      kauce: "5.000,- Kč",
      datumPodpisu: "20.12.2026",
      smsCode: "8421",
      includeLetterhead: true,
      attachVop: true,
      podepsano: true,
      podpisBase64: "data:image/png;base64,AAAA",
      stav: "Podepsána",
      poznamka: "Včetně VOP",
      datumVytvoreni: Date.now() - 2000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceSmlouvy.doc("sml_1700000001").update({
      stav: "Odeslána",
      poznamka: "Odesláno e-mailem",
      updatedAt: nowPast(1000),
    })
  );

  // Reject empty najemceJmeno or non-boolean attachVop
  await assertFails(
    aliceSmlouvy.doc("sml_1700000001").update({
      najemceJmeno: "",
      updatedAt: nowPast(500),
    })
  );
  await assertFails(
    aliceSmlouvy.doc("sml_1700000001").update({
      attachVop: "ano",
      updatedAt: nowPast(500),
    })
  );

  await assertFails(bobView.get());
  await assertFails(bobView.doc("sml_1700000001").get());
  await assertFails(bobView.doc("sml_1700000001").delete());
  await assertSucceeds(aliceSmlouvy.doc("sml_1700000001").delete());
});

// --- 9. Zakazky (orders: Nová, Aktuální, Ukončená) & contract dispatch/signature tracking ---
test("Owner can create, list, update, and delete Zakazka; invalid stav, bad payloads, and cross-user denied", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceZakazky = aliceDb.collection("users").doc(ALICE_UID).collection("zakazky");
  const bobView = bobDb.collection("users").doc(ALICE_UID).collection("zakazky");
  const created = nowPast(10000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("zakazky").get());
  await assertSucceeds(aliceZakazky.get());

  await assertSucceeds(
    aliceZakazky.doc("zak_453").set({
      cisloZakazky: "453",
      stav: "Nová",
      rezervaceId: "rez_1",
      kojeId: "koje_001",
      smlouvaId: "sml_453",
      smlouvaCislo: "SML-2026-453",
      zakaznikJmeno: "Štok Pavel",
      zakaznikEmail: "pavel.stok@example.cz",
      zakaznikEmailFaktura: "fakturace@stok.cz",
      zakaznikTelefon: "731614623",
      lokalita: "Ostrava – Vítkovice",
      osobaKPrevzeti: "Štok Pavel",
      kontakt: "731614623",
      poznamkaObjednavka: "Měsíční fakturace",
      interniPoznamka: "POHODA 2026",
      splatnostDni: 14,
      obdobiOd: "01.07.2026",
      obdobiDo: "31.05.2027",
      dodano: "01.07.2026",
      vraceno: "",
      fakturaceDatum: "31.12.2026",
      cipCislo: "4821",
      cipPocetKs: "1",
      kauceDatum: "01.07.2026",
      kauceCastka: "5000",
      smlouvaOdeslana: true,
      smlouvaOdeslanaKdy: "25.06.2026 15:10",
      smlouvaOdeslanaKanal: "E-mail",
      smlouvaOdeslanaKam: "pavel.stok@example.cz",
      smlouvaPodepsana: false,
      vopPrilozeny: true,
      includeLetterhead: true,
      cipPredan: true,
      kauceSlozena: true,
      polozky: [
        {
          kojeId: "koje_001",
          popis: "Skladový S 24084",
          pocet: 1,
          jednotka: "ks",
          jednotkovaCena: 2388.43,
          dph: 21,
          sleva: 15,
          komentar: "",
          stav: "Předán",
          datumPredani: "01.07.2026",
          datumVraceni: "",
          predkontace: "minisklady",
        },
      ],
      fakturaceZaznamy: [
        { datum: "30.06.2026, 09:54:42", obdobi: "01.07.2026 - 31.07.2026", castka: "2456.51 Kč", poznamka: "" },
      ],
      historieOdeslani: [
        { datumCas: "25.06.2026 15:10", kanal: "E-mail", prijemce: "pavel.stok@example.cz", prilozenyVop: true, poznamka: "" },
      ],
      datumVytvoreni: Date.now() - 2000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Confirm contract signature and promote Zakazka to Aktuální
  await assertSucceeds(
    aliceZakazky.doc("zak_453").update({
      stav: "Aktuální",
      smlouvaPodepsana: true,
      smlouvaPodepsanaKdy: "26.06.2026 10:00",
      updatedAt: nowPast(1000),
    })
  );

  // Reject invalid stav value
  await assertFails(
    aliceZakazky.doc("zak_453").update({
      stav: "NeznámýStav",
      updatedAt: nowPast(500),
    })
  );

  // Reject mutating createdAt or cross-user access
  await assertFails(
    aliceZakazky.doc("zak_453").update({
      createdAt: nowPast(500),
      updatedAt: nowPast(500),
    })
  );
  await assertFails(bobView.get());
  await assertFails(bobView.doc("zak_453").delete());
  await assertSucceeds(aliceZakazky.doc("zak_453").delete());
});

// --- 10. Zakazka VYKLIZENÍ & zakazky_prilohy chunked attachments ---
test("Owner can store vyklizeni on Zakazka and chunked attachments in zakazky_prilohy; bounds & cross-user enforced", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceZakazky = aliceDb.collection("users").doc(ALICE_UID).collection("zakazky");
  const alicePrilohy = aliceDb.collection("users").doc(ALICE_UID).collection("zakazky_prilohy");
  const bobPrilohy = bobDb.collection("users").doc(ALICE_UID).collection("zakazky_prilohy");
  const created = nowPast(10000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("zakazky_prilohy").get());
  await assertSucceeds(alicePrilohy.get());

  await assertSucceeds(
    aliceZakazky.doc("zak_vyk_1").set({
      cisloZakazky: "473",
      stav: "Aktuální",
      zakaznikJmeno: "Novák Petr",
      splatnostDni: 14,
      smlouvaOdeslana: false,
      smlouvaPodepsana: false,
      vopPrilozeny: false,
      includeLetterhead: true,
      cipPredan: false,
      kauceSlozena: false,
      vyklizeni: {
        datumVyklizeni: "21.12.2026",
        pritomni: ["Přemysl Slíva", "Jan Dvořák", "Petra Nová"],
        fotografie: [
          { id: "vyk_f1", nazev: "foto1.jpg", mimeType: "image/jpeg", velikost: 120000, chunkCount: 1, nahledBase64: "data:image/jpeg;base64,AAAA", pridanoKdy: "21.12.2026 12:20" },
          { id: "", nazev: "", mimeType: "", velikost: 0, chunkCount: 0, nahledBase64: "", pridanoKdy: "" },
          { id: "", nazev: "", mimeType: "", velikost: 0, chunkCount: 0, nahledBase64: "", pridanoKdy: "" },
          { id: "", nazev: "", mimeType: "", velikost: 0, chunkCount: 0, nahledBase64: "", pridanoKdy: "" },
          { id: "", nazev: "", mimeType: "", velikost: 0, chunkCount: 0, nahledBase64: "", pridanoKdy: "" },
          { id: "", nazev: "", mimeType: "", velikost: 0, chunkCount: 0, nahledBase64: "", pridanoKdy: "" }
        ],
        videa: [
          { id: "vyk_v1", nazev: "vyklizeni1.mp4", mimeType: "video/mp4", velikost: 2400000, chunkCount: 6, nahledBase64: "data:image/jpeg;base64,BBBB", pridanoKdy: "21.12.2026 12:22" },
          { id: "", nazev: "", mimeType: "", velikost: 0, chunkCount: 0, nahledBase64: "", pridanoKdy: "" }
        ],
        dokumentyPdf: [
          { id: "vyk_p1", nazev: "upominka_1.pdf", mimeType: "application/pdf", velikost: 185000, chunkCount: 1, nahledBase64: "", pridanoKdy: "21.12.2026 12:25" },
          { id: "", nazev: "", mimeType: "", velikost: 0, chunkCount: 0, nahledBase64: "", pridanoKdy: "" },
          { id: "", nazev: "", mimeType: "", velikost: 0, chunkCount: 0, nahledBase64: "", pridanoKdy: "" }
        ],
        poznamka: "Kóje vyklizena za přítomnosti svědků."
      },
      datumVytvoreni: Date.now() - 2000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject >3 witnesses, >6 photos, >2 videos, >3 PDFs
  await assertFails(
    aliceZakazky.doc("zak_vyk_1").update({
      vyklizeni: { pritomni: ["A", "B", "C", "D"] },
      updatedAt: nowPast(1000),
    })
  );
  await assertFails(
    aliceZakazky.doc("zak_vyk_1").update({
      vyklizeni: { fotografie: [{}, {}, {}, {}, {}, {}, {}] },
      updatedAt: nowPast(1000),
    })
  );
  await assertFails(
    aliceZakazky.doc("zak_vyk_1").update({
      vyklizeni: { videa: [{}, {}, {}] },
      updatedAt: nowPast(1000),
    })
  );
  await assertFails(
    aliceZakazky.doc("zak_vyk_1").update({
      vyklizeni: { dokumentyPdf: [{}, {}, {}, {}] },
      updatedAt: nowPast(1000),
    })
  );

  // Valid attachment chunk upload
  await assertSucceeds(
    alicePrilohy.doc("vyk_f1_c0").set({
      zakazkaId: "zak_vyk_1",
      prilohaId: "vyk_f1",
      typ: "foto",
      nazev: "foto1.jpg",
      mimeType: "image/jpeg",
      chunkIndex: 0,
      chunkCount: 1,
      dataBase64: "AAAA",
      createdAt: created,
    })
  );

  // Reject immutable update, invalid typ, out-of-range chunkIndex, and cross-user access
  await assertFails(
    alicePrilohy.doc("vyk_f1_c0").update({ dataBase64: "BBBB" })
  );
  await assertFails(
    alicePrilohy.doc("vyk_bad_c0").set({
      zakazkaId: "zak_vyk_1",
      prilohaId: "vyk_bad",
      typ: "exe",
      nazev: "bad.exe",
      mimeType: "application/octet-stream",
      chunkIndex: 0,
      chunkCount: 1,
      dataBase64: "AAAA",
      createdAt: created,
    })
  );
  await assertFails(bobPrilohy.doc("vyk_f1_c0").get());
  await assertFails(bobPrilohy.doc("vyk_f1_c0").delete());

  await assertSucceeds(alicePrilohy.doc("vyk_f1_c0").delete());
  await assertSucceeds(aliceZakazky.doc("zak_vyk_1").delete());
});

// --- 11. Dual-signed UlozenaSmlouva & token-gated PodpisovaZadost ---
test("Remote signing requests (/podpisove_zadosti) enforce token security, single-use signing, VOP consent, and owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = nowPast(10000);
  const validToken = "AbCdEf1234567890XyZwVu9876543210";
  const fakePng = "data:image/png;base64," + "A".repeat(120);

  // 1. Unauthenticated & cross-user list queries MUST fail
  await assertFails(unauthDb.collection("podpisove_zadosti").get());
  await assertFails(bobDb.collection("podpisove_zadosti").where("ownerId", "==", ALICE_UID).get());

  // 2. Owner can save UlozenaSmlouva with landlord signature + VOP consent + token metadata
  const aliceSmlouvy = aliceDb.collection("users").doc(ALICE_UID).collection("smlouvy");
  await assertSucceeds(
    aliceSmlouvy.doc("sml_dual_1").set({
      cisloSmlouvy: "SML-2026-001",
      kojeOznaceni: "A01",
      kojeTyp: "M",
      najemceJmeno: "Jan Novák",
      dobaNajmu: "01.01.2027 – 31.12.2027",
      cenaNajmu: "2.500,- Kč",
      kauce: "5.000,- Kč",
      datumPodpisu: "21.12.2026",
      includeLetterhead: true,
      attachVop: true,
      podepsano: false,
      podpisPronajimateleBase64: fakePng,
      podepsalZaPronajimatele: "Přemysl Slíva",
      souhlasVop: false,
      podpisToken: validToken,
      podpisStav: "ceka",
      stav: "Čeká na podpis",
      datumVytvoreni: Date.now() - 5000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // 3. Owner creates signing request with high-entropy 32-char token
  const zadostRef = aliceDb.collection("podpisove_zadosti").doc(validToken);
  await assertSucceeds(
    zadostRef.set({
      ownerId: ALICE_UID,
      smlouvaId: "sml_dual_1",
      cisloSmlouvy: "SML-2026-001",
      kojeOznaceni: "A01",
      kojeTyp: "M",
      najemceJmeno: "Jan Novák",
      najemceEmail: "jan@example.cz",
      najemceTelefon: "+420777111222",
      dobaNajmu: "01.01.2027 – 31.12.2027",
      cenaNajmu: "2.500,- Kč",
      kauce: "5.000,- Kč",
      datumPodpisu: "21.12.2026",
      attachVop: true,
      includeLetterhead: true,
      podpisPronajimateleBase64: fakePng,
      podepsalZaPronajimatele: "Přemysl Slíva",
      stav: "ceka",
      souhlasVop: false,
      platnostDoMs: Date.now() + 14 * 24 * 60 * 60 * 1000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject short/weak token IDs on create
  await assertFails(
    aliceDb.collection("podpisove_zadosti").doc("short123").set({
      ownerId: ALICE_UID,
      cisloSmlouvy: "SML-BAD",
      kojeOznaceni: "A01",
      kojeTyp: "M",
      najemceJmeno: "Jan Novák",
      dobaNajmu: "–",
      cenaNajmu: "2.500,- Kč",
      kauce: "5.000,- Kč",
      datumPodpisu: "21.12.2026",
      attachVop: true,
      includeLetterhead: true,
      stav: "ceka",
      souhlasVop: false,
      platnostDoMs: Date.now() + 86400000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Owner can list their own signing requests
  await assertSucceeds(aliceDb.collection("podpisove_zadosti").where("ownerId", "==", ALICE_UID).get());

  // 4. Customer (unauthenticated) with exact token can GET the single document
  const customerRef = unauthDb.collection("podpisove_zadosti").doc(validToken);
  await assertSucceeds(customerRef.get());

  // Customer CANNOT sign without VOP consent
  await assertFails(
    customerRef.update({
      stav: "podepsano",
      souhlasVop: false,
      podpisNajemceBase64: fakePng,
      podepsalJmeno: "Jan Novák",
      podepsanoKdy: "21.12.2026 14:30",
      updatedAt: nowPast(1000),
    })
  );

  // Customer CANNOT tamper with price or contract terms while signing
  await assertFails(
    customerRef.update({
      stav: "podepsano",
      souhlasVop: true,
      cenaNajmu: "1,- Kč",
      podpisNajemceBase64: fakePng,
      podepsalJmeno: "Jan Novák",
      podepsanoKdy: "21.12.2026 14:30",
      updatedAt: nowPast(1000),
    })
  );

  // Customer CANNOT submit non-PNG / invalid signature payload
  await assertFails(
    customerRef.update({
      stav: "podepsano",
      souhlasVop: true,
      podpisNajemceBase64: "<script>alert(1)</script>",
      podepsalJmeno: "Jan Novák",
      podepsanoKdy: "21.12.2026 14:30",
      updatedAt: nowPast(1000),
    })
  );

  // 5. Valid single-use customer signing SUCCEEDS
  await assertSucceeds(
    customerRef.update({
      stav: "podepsano",
      souhlasVop: true,
      podpisNajemceBase64: fakePng,
      podepsalJmeno: "Jan Novák",
      podepsanoKdy: "21.12.2026 14:30",
      updatedAt: nowPast(1000),
    })
  );

  // 6. Customer CANNOT re-sign or overwrite once already signed
  await assertFails(
    customerRef.update({
      stav: "podepsano",
      souhlasVop: true,
      podpisNajemceBase64: "data:image/png;base64," + "B".repeat(120),
      podepsalJmeno: "Útočník",
      podepsanoKdy: "21.12.2026 14:31",
      updatedAt: nowPast(500),
    })
  );

  // 7. Bob cannot modify or delete Alice's signing request
  await assertFails(bobDb.collection("podpisove_zadosti").doc(validToken).update({ stav: "zruseno", updatedAt: nowPast(500) }));
  await assertFails(bobDb.collection("podpisove_zadosti").doc(validToken).delete());

  // 8. Owner marks request as synced ('zpracovano'), then can revoke ('zruseno') which blocks public GET
  await assertSucceeds(zadostRef.update({ stav: "zpracovano", updatedAt: nowPast(500) }));
  await assertSucceeds(customerRef.get()); // customer can still re-download their signed copy
  await assertSucceeds(zadostRef.update({ stav: "zruseno", updatedAt: nowPast(400) }));
  await assertFails(customerRef.get()); // revoked request is no longer publicly readable
  await assertSucceeds(zadostRef.delete());
});

