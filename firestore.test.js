const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const crypto = require("node:crypto");

function sha256Hex(str) {
  return crypto.createHash("sha256").update(str, "utf8").digest("hex");
}

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowPast() {
  return new Date(Date.now() - 2000);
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

test("Unauthenticated user cannot read or write any collection including catalog and techVisits", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("clients").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("catalog").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("techVisits").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("quotes").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("workOrders").get());
});

test("CatalogMaterial CRUD isolated to owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowPast();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("catalog").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("catalog").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("catalog").doc("mat_1").set({
      userId: ALICE_UID,
      name: "Cabo Flexível 2,5mm",
      unit: "m",
      unitPrice: 3.5,
      category: "Elétrica",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("catalog").doc("mat_1").update({
      unitPrice: 3.9,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("catalog").doc("mat_bad").set({
      userId: ALICE_UID,
      name: "Item negativo",
      unit: "un",
      unitPrice: -5,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("TechVisit CRUD and status transition isolated to owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowPast();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("techVisits").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("techVisits").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("techVisits").doc("visit_1").set({
      userId: ALICE_UID,
      clientId: "client_1",
      clientName: "Maria Oliveira",
      clientPhone: "(11) 98765-4321",
      clientAddress: "Praça da Sé, 100 - São Paulo/SP",
      scheduledDate: "20/12/2026",
      scheduledTime: "14:00",
      visitFee: 60,
      notes: "Avaliar queda de disjuntor",
      status: "SCHEDULED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("techVisits").doc("visit_1").update({
      status: "DONE",
      notes: "Precisa trocar barramento",
      updatedAt: new Date(Date.now() - 400),
    })
  );
});

test("Quote create with structured materialItems, approve linking OS, and post-approval lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = nowPast();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("quotes").doc("quote_1").set({
      userId: ALICE_UID,
      quoteNumber: 1,
      clientId: "client_1",
      clientName: "Maria Oliveira",
      clientCpf: "529.982.247-25",
      clientPhone: "(11) 98765-4321",
      clientAddress: "Praça da Sé, 100 - Sé, São Paulo/SP",
      serviceType: "Instalação de Quadro Elétrico",
      description: "Substituição de disjuntores e barramento",
      materials: "10 m Cabo Flexível 2,5mm (R$ 35,00)",
      materialsTotal: 35,
      materialItems: [
        { name: "Cabo Flexível 2,5mm", unit: "m", quantity: 10, unitPrice: 3.5 },
      ],
      laborValue: 450,
      travelFee: 50,
      totalValue: 535,
      executionTerm: "2 dias úteis",
      warranty: "90 dias",
      status: "PENDING",
      yearMonth: "2026-12",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("quotes").doc("quote_1").update({
      status: "APPROVED",
      linkedOsId: "os_1",
      linkedOsNumber: "OS #0001",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("quotes").doc("quote_1").update({
      status: "PENDING",
      updatedAt: new Date(Date.now() - 300),
    })
  );
});

test("WorkOrder lifecycle remains intact", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = nowPast();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workOrders").doc("os_1").set({
      userId: ALICE_UID,
      osNumber: "OS #0001",
      osSequence: 1,
      quoteId: "quote_1",
      clientId: "client_1",
      clientName: "Maria Oliveira",
      clientPhone: "(11) 98765-4321",
      clientAddress: "Praça da Sé, 100 - Sé, São Paulo/SP",
      serviceType: "Instalação de Quadro Elétrico",
      description: "Substituição de disjuntores",
      closedValue: 535,
      scheduledDate: "19/12/2026",
      yearMonth: "2026-12",
      status: "SCHEDULED",
      paymentStatus: "PENDING",
      beforePhotoPaths: [],
      afterPhotoPaths: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cannot close OS without signature or reason
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("workOrders").doc("os_1").update({
      status: "COMPLETED",
      completedDate: "19/12/2026",
      updatedAt: new Date(Date.now() - 550),
    })
  );

  // Cannot close OS with short reason (< 5 chars)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("workOrders").doc("os_1").update({
      status: "COMPLETED",
      completedDate: "19/12/2026",
      signatureUnavailableReason: "abc",
      updatedAt: new Date(Date.now() - 520),
    })
  );

  // CAN close OS with a valid reason explaining why signature wasn't possible
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workOrders").doc("os_1").update({
      status: "COMPLETED",
      completedDate: "19/12/2026",
      signatureUnavailableReason: "Cliente não estava presente na finalização.",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Completed OS CANNOT be edited (no photos, signature, or notes changes)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("workOrders").doc("os_1").update({
      finalNotes: "Tentativa de alterar observação",
      updatedAt: new Date(Date.now() - 450),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("workOrders").doc("os_1").update({
      afterPhotoPaths: ["/data/user/0/app/files/os_photos/new.jpg"],
      updatedAt: new Date(Date.now() - 440),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("workOrders").doc("os_1").update({
      signaturePath: "/data/user/0/app/files/signatures/new.png",
      updatedAt: new Date(Date.now() - 430),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workOrders").doc("os_1").update({
      paymentStatus: "RECEIVED",
      paymentDate: "19/12/2026",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Payment RECEIVED CANNOT revert back to PENDING
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("workOrders").doc("os_1").update({
      paymentStatus: "PENDING",
      updatedAt: new Date(Date.now() - 350),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("workOrders").doc("os_1").update({
      status: "SCHEDULED",
      updatedAt: new Date(Date.now() - 300),
    })
  );
});

test("WorkOrder CAN be completed with signature and NO photos", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = nowPast();

  // Create as SCHEDULED first
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workOrders").doc("os_sig2").set({
      userId: ALICE_UID,
      osNumber: "OS #0002",
      osSequence: 2,
      clientId: "client_1",
      clientName: "Carlos Souza",
      clientPhone: "(11) 98765-4321",
      clientAddress: "Av. Brasil, 200",
      serviceType: "Manutenção",
      description: "Reparo hidráulico",
      closedValue: 250,
      scheduledDate: "19/12/2026",
      yearMonth: "2026-12",
      status: "SCHEDULED",
      paymentStatus: "PENDING",
      beforePhotoPaths: [],
      afterPhotoPaths: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workOrders").doc("os_sig2").update({
      status: "COMPLETED",
      completedDate: "19/12/2026",
      signaturePath: "/data/user/0/app/files/signatures/os_sig2.png",
      signatureUnavailableReason: "",
      updatedAt: new Date(Date.now() - 400),
    })
  );
});

test("Client creation allows empty CPF, CEP, number, neighborhood, city, and state", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = nowPast();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("clients").doc("client_min").set({
      userId: ALICE_UID,
      fullName: "João da Silva",
      cpf: "",
      phone: "(11) 99999-8888",
      cep: "",
      street: "Rua das Flores, 123",
      number: "",
      neighborhood: "",
      city: "",
      state: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("clients").doc("client_no_addr").set({
      userId: ALICE_UID,
      fullName: "João da Silva",
      cpf: "",
      phone: "(11) 99999-8888",
      cep: "",
      street: "",
      number: "",
      neighborhood: "",
      city: "",
      state: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("ScheduleConfig and Appointment CRUD isolated to owner with validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowPast();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("scheduleConfig").doc("default").set({
      userId: ALICE_UID,
      workDays: [2, 3, 4, 5, 6],
      startHour: 8,
      endHour: 18,
      slotIntervalMinutes: 60,
      updatedAt: ts,
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("scheduleConfig").doc("default").get()
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("scheduleConfig").doc("bad").set({
      userId: ALICE_UID,
      workDays: [2, 3],
      startHour: 18,
      endHour: 8,
      slotIntervalMinutes: 60,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("appointments").doc("2026-12-19_0900").set({
      userId: ALICE_UID,
      slotKey: "2026-12-19_0900",
      clientId: "client_1",
      clientName: "Maria",
      clientPhone: "(11) 98888-7777",
      clientAddress: "Av. Paulista, 100",
      serviceType: "Elétrica",
      scheduledDate: "19/12/2026",
      scheduledTime: "09:00",
      status: "SCHEDULED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("appointments").get()
  );
});

test("PublicQuotes token-gated get, owner-only list, per-quote 5-digit PIN binding, and blocked double-booking", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const anonDb = testEnv.unauthenticatedContext().firestore();
  const ts = nowPast();
  const pinA = "48291";
  const pinB = "73905";

  await assertSucceeds(
    aliceDb.collection("publicQuotes").doc("tok_abc123").set({
      ownerUid: ALICE_UID,
      quoteId: "quote_1",
      quoteNumber: 1,
      businessName: "Silva Elétrica",
      businessTrade: "Eletricista",
      businessPhone: "(11) 99999-0000",
      clientName: "Maria Oliveira",
      serviceType: "Instalação elétrica",
      description: "Troca de disjuntores",
      materials: "",
      materialsTotal: 0,
      laborValue: 300,
      travelFee: 50,
      totalValue: 350,
      executionTerm: "1 dia",
      warranty: "90 dias",
      status: "PENDING",
      workDays: [2, 3, 4, 5, 6, 7, 1],
      startHour: 8,
      endHour: 18,
      slotIntervalMinutes: 60,
      bookedSlots: ["19/12/2026_09:00"],
      accessCodeHash: sha256Hex(`tok_abc123:${pinA}`),
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("publicQuotes").doc("tok_clientB").set({
      ownerUid: ALICE_UID,
      quoteId: "quote_2",
      quoteNumber: 2,
      businessName: "Silva Elétrica",
      businessTrade: "Eletricista",
      businessPhone: "(11) 99999-0000",
      clientName: "João Silva",
      serviceType: "Pintura",
      description: "Pintura sala",
      materials: "",
      materialsTotal: 0,
      laborValue: 500,
      travelFee: 0,
      totalValue: 500,
      executionTerm: "2 dias",
      warranty: "90 dias",
      status: "PENDING",
      workDays: [2, 3, 4, 5, 6, 7, 1],
      startHour: 8,
      endHour: 18,
      slotIntervalMinutes: 60,
      bookedSlots: [],
      accessCodeHash: sha256Hex(`tok_clientB:${pinB}`),
      updatedAt: ts,
    })
  );

  // Anyone with the token can get the quote doc (to show PIN screen)
  await assertSucceeds(anonDb.collection("publicQuotes").doc("tok_abc123").get());

  // Unauthenticated or other users cannot list public quotes
  await assertFails(anonDb.collection("publicQuotes").get());
  await assertFails(bobDb.collection("publicQuotes").where("ownerUid", "==", ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("publicQuotes").where("ownerUid", "==", ALICE_UID).get());

  // Client CANNOT approve without PIN
  await assertFails(
    anonDb.collection("publicQuotes").doc("tok_abc123").update({
      status: "APPROVED",
      scheduledDate: "19/12/2026",
      scheduledTime: "10:00",
      updatedAt: new Date(Date.now() - 480),
    })
  );

  // Client CANNOT approve Client A's quote using Client B's PIN
  await assertFails(
    anonDb.collection("publicQuotes").doc("tok_abc123").update({
      status: "APPROVED",
      scheduledDate: "19/12/2026",
      scheduledTime: "10:00",
      accessCodeAttempt: pinB,
      updatedAt: new Date(Date.now() - 450),
    })
  );

  // Client CANNOT reject Client A's quote using wrong PIN
  await assertFails(
    anonDb.collection("publicQuotes").doc("tok_abc123").update({
      status: "REJECTED",
      accessCodeAttempt: "00000",
      updatedAt: new Date(Date.now() - 430),
    })
  );

  // Client CANNOT book an already-occupied slot even with correct PIN
  await assertFails(
    anonDb.collection("publicQuotes").doc("tok_abc123").update({
      status: "APPROVED",
      scheduledDate: "19/12/2026",
      scheduledTime: "09:00",
      accessCodeAttempt: pinA,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Client CAN approve and choose a free slot with the matching session PIN
  await assertSucceeds(
    anonDb.collection("publicQuotes").doc("tok_abc123").update({
      status: "APPROVED",
      scheduledDate: "19/12/2026",
      scheduledTime: "10:00",
      accessCodeAttempt: pinA,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Cannot re-approve / modify once approved
  await assertFails(
    anonDb.collection("publicQuotes").doc("tok_abc123").update({
      status: "REJECTED",
      accessCodeAttempt: pinA,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

