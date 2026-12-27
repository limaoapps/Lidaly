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

  // Approved quote CANNOT have commercial values edited
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("quotes").doc("quote_1").update({
      laborValue: 900,
      totalValue: 985,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Approved quote CAN be released back to PENDING
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("quotes").doc("quote_1").update({
      status: "PENDING",
      linkedOsId: "",
      linkedOsNumber: "",
      scheduledDate: "",
      scheduledTime: "",
      updatedAt: new Date(Date.now() - 200),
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

  // Completed OS CANNOT be tampered with (e.g., changing closedValue or skipping to CANCELLED)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("workOrders").doc("os_1").update({
      closedValue: 999,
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

test("PublicQuotes advance payment REQUIRES receipt upload, supports re-upload after rejection, and allows WorkOrder advance confirmation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const anonDb = testEnv.unauthenticatedContext().firestore();
  const ts = nowPast();
  const pin = "51923";

  await assertSucceeds(
    aliceDb.collection("publicQuotes").doc("tok_adv1").set({
      ownerUid: ALICE_UID,
      quoteId: "quote_adv1",
      quoteNumber: 10,
      businessName: "Silva Elétrica",
      businessTrade: "Eletricista",
      businessPhone: "(11) 99999-0000",
      clientName: "Ana Paula",
      serviceType: "Instalação elétrica",
      description: "Quadro novo",
      materials: "",
      materialsTotal: 0,
      laborValue: 500,
      travelFee: 0,
      totalValue: 500,
      executionTerm: "1 dia",
      warranty: "90 dias",
      status: "PENDING",
      workDays: [2, 3, 4, 5, 6, 7, 1],
      startHour: 8,
      endHour: 18,
      slotIntervalMinutes: 60,
      bookedSlots: [],
      accessCodeHash: sha256Hex(`tok_adv1:${pin}`),
      updatedAt: ts,
    })
  );

  // Client CANNOT approve with 50% advance WITHOUT attaching receipt metadata
  await assertFails(
    anonDb.collection("publicQuotes").doc("tok_adv1").update({
      status: "APPROVED",
      scheduledDate: "20/12/2026",
      scheduledTime: "10:00",
      advancePaymentPercent: 50,
      advancePaymentAmount: 250,
      advancePaymentMethod: "PIX",
      accessCodeAttempt: pin,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Client CAN approve 50% advance in batch when attaching valid receipt in advanceReceipts/receipt
  const batch = anonDb.batch();
  const pubRef = anonDb.collection("publicQuotes").doc("tok_adv1");
  const recRef = pubRef.collection("advanceReceipts").doc("receipt");
  const writeTs = new Date(Date.now() - 400);
  batch.update(pubRef, {
    status: "APPROVED",
    scheduledDate: "20/12/2026",
    scheduledTime: "10:00",
    advancePaymentPercent: 50,
    advancePaymentAmount: 250,
    advancePaymentMethod: "PIX",
    advanceReceiptStatus: "PENDING_REVIEW",
    advanceReceiptName: "comprovante_pix.jpg",
    advanceReceiptMime: "image/jpeg",
    accessCodeAttempt: pin,
    updatedAt: writeTs,
  });
  batch.set(recRef, {
    fileName: "comprovante_pix.jpg",
    mimeType: "image/jpeg",
    dataUrl: "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQEASABIAAD/2w==",
    accessCodeAttempt: pin,
    createdAt: writeTs,
  });
  await assertSucceeds(batch.commit());

  // Unauthenticated client CANNOT read the receipt back
  await assertFails(recRef.get());

  // Owner CAN read the receipt
  await assertSucceeds(
    aliceDb.collection("publicQuotes").doc("tok_adv1").collection("advanceReceipts").doc("receipt").get()
  );

  // Owner creates WorkOrder with advancePaymentAmount = 250 and advanceReceiptStatus = PENDING_REVIEW
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workOrders").doc("os_adv1").set({
      userId: ALICE_UID,
      osNumber: "OS #0010",
      osSequence: 10,
      quoteId: "quote_adv1",
      clientId: "client_1",
      clientName: "Ana Paula",
      clientPhone: "(11) 99999-0000",
      clientAddress: "Rua A, 10",
      serviceType: "Instalação elétrica",
      description: "Quadro novo",
      closedValue: 500,
      scheduledDate: "20/12/2026",
      yearMonth: "2026-12",
      status: "SCHEDULED",
      paymentStatus: "PENDING",
      advancePaymentPercent: 50,
      advancePaymentAmount: 250,
      advancePaymentMethod: "PIX",
      advanceReceiptStatus: "PENDING_REVIEW",
      paymentReceiptPath: "/data/user/0/app/files/receipts/adv_1.jpg",
      paymentReceiptName: "comprovante_pix.jpg",
      paymentReceiptMime: "image/jpeg",
      beforePhotoPaths: [],
      afterPhotoPaths: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owner rejects fake receipt -> client can re-upload in batch -> owner confirms advance while SCHEDULED
  await assertSucceeds(
    aliceDb.collection("publicQuotes").doc("tok_adv1").update({
      advanceReceiptStatus: "REJECTED",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  const reBatch = anonDb.batch();
  const reTs = new Date(Date.now() - 200);
  reBatch.update(pubRef, {
    advanceReceiptStatus: "PENDING_REVIEW",
    advanceReceiptName: "comprovante_real.pdf",
    advanceReceiptMime: "application/pdf",
    accessCodeAttempt: pin,
    updatedAt: reTs,
  });
  reBatch.set(recRef, {
    fileName: "comprovante_real.pdf",
    mimeType: "application/pdf",
    dataUrl: "data:application/pdf;base64,JVBERi0xLjQK",
    accessCodeAttempt: pin,
    createdAt: reTs,
  });
  await assertSucceeds(reBatch.commit());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workOrders").doc("os_adv1").update({
      paymentStatus: "PARTIAL",
      paidAmount: 250,
      paymentDate: "20/12/2026",
      advanceReceiptStatus: "CONFIRMED",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // CASH and CARD advances succeed WITHOUT attaching a receipt; TRANSFER is rejected
  await assertSucceeds(
    aliceDb.collection("publicQuotes").doc("tok_cash").set({
      ownerUid: ALICE_UID,
      quoteId: "quote_cash",
      quoteNumber: 11,
      businessName: "Silva Elétrica",
      businessTrade: "Eletricista",
      businessPhone: "(11) 99999-0000",
      clientName: "Carlos Souza",
      serviceType: "Reparo",
      description: "Tomada",
      materials: "",
      materialsTotal: 0,
      laborValue: 200,
      travelFee: 0,
      totalValue: 200,
      executionTerm: "1 dia",
      warranty: "90 dias",
      status: "PENDING",
      workDays: [2, 3, 4, 5, 6, 7, 1],
      startHour: 8,
      endHour: 18,
      slotIntervalMinutes: 60,
      bookedSlots: [],
      accessCodeHash: sha256Hex(`tok_cash:${pin}`),
      updatedAt: ts,
    })
  );

  await assertFails(
    anonDb.collection("publicQuotes").doc("tok_cash").update({
      status: "APPROVED",
      scheduledDate: "21/12/2026",
      scheduledTime: "10:00",
      advancePaymentPercent: 50,
      advancePaymentAmount: 100,
      advancePaymentMethod: "TRANSFER",
      accessCodeAttempt: pin,
      updatedAt: new Date(Date.now() - 150),
    })
  );

  await assertSucceeds(
    anonDb.collection("publicQuotes").doc("tok_cash").update({
      status: "APPROVED",
      scheduledDate: "21/12/2026",
      scheduledTime: "10:00",
      advancePaymentPercent: 50,
      advancePaymentAmount: 100,
      advancePaymentMethod: "CASH",
      advanceReceiptStatus: "",
      advanceReceiptName: "",
      advanceReceiptMime: "",
      accessCodeAttempt: pin,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Warranty claim is blocked during the 24-hour cooldown after OS completion and allowed after 24h", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const anonDb = testEnv.unauthenticatedContext().firestore();
  const ts = nowPast();
  const pin = "64208";
  const nowMs = Date.now();

  await assertSucceeds(
    aliceDb.collection("publicQuotes").doc("tok_w24").set({
      ownerUid: ALICE_UID,
      quoteId: "quote_w24",
      quoteNumber: 12,
      businessName: "Silva Elétrica",
      businessTrade: "Eletricista",
      businessPhone: "(11) 99999-0000",
      clientName: "Pedro Henrique",
      serviceType: "Instalação elétrica",
      description: "Quadro",
      materials: "",
      materialsTotal: 0,
      laborValue: 300,
      travelFee: 0,
      totalValue: 300,
      executionTerm: "1 dia",
      warranty: "90 dias",
      status: "APPROVED",
      workOrderStatus: "COMPLETED",
      completedDate: "23/12/2026",
      completedAtMillis: nowMs - 60 * 60 * 1000, // Only 1h ago
      warrantyExpiresAt: "23/03/2027",
      workDays: [2, 3, 4, 5, 6, 7, 1],
      startHour: 8,
      endHour: 18,
      slotIntervalMinutes: 60,
      bookedSlots: [],
      accessCodeHash: sha256Hex(`tok_w24:${pin}`),
      updatedAt: ts,
    })
  );

  // Client CANNOT open warranty claim before 24h has elapsed
  await assertFails(
    anonDb.collection("publicQuotes").doc("tok_w24").update({
      warrantyClaimStatus: "OPEN",
      warrantyClaimId: "w_early",
      warrantyClaimDescription: "Disjuntor desarmando logo após sair",
      warrantyClaimDate: "23/12/2026 às 16:00",
      warrantyClaimPhotoCount: 0,
      accessCodeAttempt: pin,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Once 24h+ has elapsed since completion, client CAN open warranty claim
  await assertSucceeds(
    aliceDb.collection("publicQuotes").doc("tok_w24").update({
      completedAtMillis: nowMs - (25 * 60 * 60 * 1000),
      updatedAt: new Date(Date.now() - 90),
    })
  );

  await assertSucceeds(
    anonDb.collection("publicQuotes").doc("tok_w24").update({
      warrantyClaimStatus: "OPEN",
      warrantyClaimId: "w_ok",
      warrantyClaimDescription: "Disjuntor desarmou após 25 horas",
      warrantyClaimDate: "24/12/2026 às 17:00",
      warrantyClaimPhotoCount: 0,
      accessCodeAttempt: pin,
      updatedAt: new Date(Date.now() - 50),
    })
  );
});

test("Client can pay remaining balance after OS completion via Pix receipt batch or Cash, and owner confirms", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const anonDb = testEnv.unauthenticatedContext().firestore();
  const ts = nowPast();
  const pin = "82314";

  await assertSucceeds(
    aliceDb.collection("publicQuotes").doc("tok_rem1").set({
      ownerUid: ALICE_UID,
      quoteId: "quote_rem1",
      quoteNumber: 13,
      businessName: "Silva Elétrica",
      businessTrade: "Eletricista",
      businessPhone: "(11) 99999-0000",
      clientName: "Mariana Costa",
      serviceType: "Manutenção",
      description: "Troca de fiação",
      materials: "",
      materialsTotal: 0,
      laborValue: 500,
      travelFee: 0,
      totalValue: 500,
      executionTerm: "1 dia",
      warranty: "90 dias",
      status: "APPROVED",
      workOrderStatus: "COMPLETED",
      completedDate: "23/12/2026",
      completedAtMillis: Date.now() - 60000,
      warrantyExpiresAt: "23/03/2027",
      advancePaymentPercent: 20,
      advancePaymentAmount: 100,
      advancePaymentMethod: "PIX",
      advanceReceiptStatus: "CONFIRMED",
      paidAmount: 100,
      paymentStatus: "PARTIAL",
      workDays: [2, 3, 4, 5, 6, 7, 1],
      startHour: 8,
      endHour: 18,
      slotIntervalMinutes: 60,
      bookedSlots: [],
      accessCodeHash: sha256Hex(`tok_rem1:${pin}`),
      updatedAt: ts,
    })
  );

  // Create matching WorkOrder as SCHEDULED/PENDING, confirm 20% advance, then complete it
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workOrders").doc("os_rem1").set({
      userId: ALICE_UID,
      osNumber: "OS #0013",
      osSequence: 13,
      quoteId: "quote_rem1",
      clientId: "client_rem1",
      clientName: "Mariana Costa",
      clientPhone: "(11) 99999-0000",
      clientAddress: "Rua B, 20",
      serviceType: "Manutenção",
      description: "Troca de fiação",
      closedValue: 500,
      scheduledDate: "22/12/2026",
      yearMonth: "2026-12",
      status: "SCHEDULED",
      paymentStatus: "PENDING",
      advancePaymentPercent: 20,
      advancePaymentAmount: 100,
      advancePaymentMethod: "PIX",
      advanceReceiptStatus: "PENDING_REVIEW",
      beforePhotoPaths: [],
      afterPhotoPaths: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workOrders").doc("os_rem1").update({
      paymentStatus: "PARTIAL",
      paidAmount: 100,
      paymentDate: "22/12/2026",
      advanceReceiptStatus: "CONFIRMED",
      updatedAt: new Date(Date.now() - 650),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workOrders").doc("os_rem1").update({
      status: "COMPLETED",
      completedDate: "23/12/2026",
      completedAtMillis: Date.now() - 60000,
      warrantyExpiresAt: "23/03/2027",
      signaturePath: "/data/user/0/app/files/signatures/os_rem1.png",
      updatedAt: new Date(Date.now() - 600),
    })
  );

  // Client CANNOT submit PIX final payment without PENDING_REVIEW + receipt metadata
  await assertFails(
    anonDb.collection("publicQuotes").doc("tok_rem1").update({
      finalPaymentMethod: "PIX",
      finalPaymentAmount: 400,
      finalReceiptStatus: "",
      finalReceiptName: "",
      finalReceiptMime: "",
      accessCodeAttempt: pin,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Client CAN submit PIX remaining balance + final_receipt in batch
  const pubRef = anonDb.collection("publicQuotes").doc("tok_rem1");
  const finalRecRef = pubRef.collection("advanceReceipts").doc("final_receipt");
  const b1 = anonDb.batch();
  const t1 = new Date(Date.now() - 400);
  b1.update(pubRef, {
    finalPaymentMethod: "PIX",
    finalPaymentAmount: 400,
    finalReceiptStatus: "PENDING_REVIEW",
    finalReceiptName: "restante_pix.jpg",
    finalReceiptMime: "image/jpeg",
    accessCodeAttempt: pin,
    updatedAt: t1,
  });
  b1.set(finalRecRef, {
    fileName: "restante_pix.jpg",
    mimeType: "image/jpeg",
    dataUrl: "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQEASABIAAD/2w==",
    accessCodeAttempt: pin,
    createdAt: t1,
  });
  await assertSucceeds(b1.commit());

  // Owner reads final_receipt, syncs to WorkOrder, rejects fake receipt -> client re-uploads valid receipt
  await assertSucceeds(aliceDb.collection("publicQuotes").doc("tok_rem1").collection("advanceReceipts").doc("final_receipt").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workOrders").doc("os_rem1").update({
      finalPaymentMethod: "PIX",
      finalPaymentAmount: 400,
      finalReceiptStatus: "PENDING_REVIEW",
      finalReceiptPath: "/data/user/0/app/files/receipts/final_os_rem1.jpg",
      finalReceiptName: "restante_pix.jpg",
      finalReceiptMime: "image/jpeg",
      updatedAt: new Date(Date.now() - 350),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workOrders").doc("os_rem1").update({
      finalReceiptStatus: "REJECTED",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertSucceeds(
    aliceDb.collection("publicQuotes").doc("tok_rem1").update({
      finalReceiptStatus: "REJECTED",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Client re-uploads valid PDF receipt
  const b2 = anonDb.batch();
  const t2 = new Date(Date.now() - 200);
  b2.update(pubRef, {
    finalPaymentMethod: "PIX",
    finalPaymentAmount: 400,
    finalReceiptStatus: "PENDING_REVIEW",
    finalReceiptName: "restante_valido.pdf",
    finalReceiptMime: "application/pdf",
    accessCodeAttempt: pin,
    updatedAt: t2,
  });
  b2.set(finalRecRef, {
    fileName: "restante_valido.pdf",
    mimeType: "application/pdf",
    dataUrl: "data:application/pdf;base64,JVBERi0xLjQK",
    accessCodeAttempt: pin,
    createdAt: t2,
  });
  await assertSucceeds(b2.commit());

  // Owner confirms final payment -> WorkOrder + PublicQuote marked RECEIVED + CONFIRMED
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workOrders").doc("os_rem1").update({
      paymentStatus: "RECEIVED",
      paidAmount: 500,
      paymentDate: "23/12/2026",
      finalReceiptStatus: "CONFIRMED",
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertSucceeds(
    aliceDb.collection("publicQuotes").doc("tok_rem1").update({
      paidAmount: 500,
      paymentStatus: "RECEIVED",
      finalReceiptStatus: "CONFIRMED",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Once RECEIVED, client CANNOT submit another remaining payment
  await assertFails(
    anonDb.collection("publicQuotes").doc("tok_rem1").update({
      finalPaymentMethod: "CASH",
      finalPaymentAmount: 400,
      finalReceiptStatus: "",
      finalReceiptName: "",
      finalReceiptMime: "",
      accessCodeAttempt: pin,
      updatedAt: new Date(Date.now() - 50),
    })
  );
});

test("UserProfile allows 1 to 3 work sectors and onboardingCompleted, rejects 4 sectors", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = nowPast();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      businessName: "Elétrica Nova",
      ownerName: "Alice Silva",
      trade: "Elétrica",
      document: "",
      phone: "11999990000",
      address: "Rua A, 100",
      plan: "FREE",
      nextQuoteNumber: 1,
      nextOsNumber: 1,
      trialUsed: false,
      sectors: ["Elétrica", "Hidráulica", "Refrigeração"],
      onboardingCompleted: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 4 sectors must be rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      sectors: ["Elétrica", "Hidráulica", "Refrigeração", "Pintura"],
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Client quote request enforces PIN, businessSectors, max 4 photos, and owner can approve and sync Quote photos", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const anonDb = testEnv.unauthenticatedContext().firestore();
  const ts = nowPast();
  const pin = "65432";
  const sampleJpeg = "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/";

  await assertSucceeds(
    aliceDb.collection("publicQuotes").doc("tok_qr1").set({
      ownerUid: ALICE_UID,
      quoteId: "quote_qr1",
      quoteNumber: 21,
      businessName: "Elétrica Nova",
      businessTrade: "Elétrica",
      businessPhone: "(11) 99999-0000",
      businessSectors: ["Elétrica", "Refrigeração"],
      clientName: "Carlos Souza",
      serviceType: "Elétrica",
      description: "Instalação de tomada",
      materials: "",
      materialsTotal: 0,
      laborValue: 200,
      travelFee: 0,
      totalValue: 200,
      executionTerm: "1 dia",
      warranty: "90 dias",
      status: "APPROVED",
      workOrderStatus: "COMPLETED",
      workDays: [2, 3, 4, 5, 6, 7, 1],
      startHour: 8,
      endHour: 18,
      slotIntervalMinutes: 60,
      bookedSlots: [],
      accessCodeHash: sha256Hex(`tok_qr1:${pin}`),
      updatedAt: ts,
    })
  );

  // Sector outside businessSectors must FAIL
  await assertFails(
    anonDb.collection("publicQuotes").doc("tok_qr1").update({
      quoteRequestStatus: "OPEN",
      quoteRequestId: "qr_bad_sector",
      quoteRequestTitle: "Conserto de carro",
      quoteRequestSector: "Mecânica",
      quoteRequestDescription: "Motor falhando",
      quoteRequestDate: "26/12/2026 às 10:00",
      quoteRequestPhotoCount: 0,
      accessCodeAttempt: pin,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Wrong PIN must FAIL
  await assertFails(
    anonDb.collection("publicQuotes").doc("tok_qr1").update({
      quoteRequestStatus: "OPEN",
      quoteRequestId: "qr_bad_pin",
      quoteRequestTitle: "Curto na tomada",
      quoteRequestSector: "Elétrica",
      quoteRequestDescription: "Saiu faísca na cozinha",
      quoteRequestDate: "26/12/2026 às 10:00",
      quoteRequestPhotoCount: 0,
      accessCodeAttempt: "00000",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Valid request with 2 photos in atomic batch SUCCEEDS
  const tOk = new Date(Date.now() - 80);
  const bOk = anonDb.batch();
  const pubRef = anonDb.collection("publicQuotes").doc("tok_qr1");
  bOk.update(pubRef, {
    quoteRequestStatus: "OPEN",
    quoteRequestId: "qr_ok_1",
    quoteRequestTitle: "Curto na tomada",
    quoteRequestSector: "Elétrica",
    quoteRequestDescription: "Tomada da cozinha parou de funcionar após chuva",
    quoteRequestDate: "26/12/2026 às 10:05",
    quoteRequestPhotoCount: 2,
    accessCodeAttempt: pin,
    updatedAt: tOk,
  });
  bOk.set(pubRef.collection("quoteRequestPhotos").doc("0"), {
    requestId: "qr_ok_1",
    dataUrl: sampleJpeg,
    accessCodeAttempt: pin,
    createdAt: tOk,
  });
  bOk.set(pubRef.collection("quoteRequestPhotos").doc("1"), {
    requestId: "qr_ok_1",
    dataUrl: sampleJpeg,
    accessCodeAttempt: pin,
    createdAt: tOk,
  });
  await assertSucceeds(bOk.commit());

  // Photo index 4 (>4 photos) must FAIL
  await assertFails(
    anonDb.collection("publicQuotes").doc("tok_qr1").collection("quoteRequestPhotos").doc("4").set({
      requestId: "qr_ok_1",
      dataUrl: sampleJpeg,
      accessCodeAttempt: pin,
      createdAt: new Date(Date.now() - 60),
    })
  );

  // Duplicate OPEN submission must FAIL while status is OPEN
  await assertFails(
    anonDb.collection("publicQuotes").doc("tok_qr1").update({
      quoteRequestStatus: "OPEN",
      quoteRequestId: "qr_dup",
      quoteRequestTitle: "Outro problema",
      quoteRequestSector: "Elétrica",
      quoteRequestDescription: "Tentando enviar de novo",
      quoteRequestDate: "26/12/2026 às 10:10",
      quoteRequestPhotoCount: 0,
      accessCodeAttempt: pin,
      updatedAt: new Date(Date.now() - 50),
    })
  );

  // Anonymous users cannot read quoteRequestPhotos
  await assertFails(
    anonDb.collection("publicQuotes").doc("tok_qr1").collection("quoteRequestPhotos").doc("0").get()
  );

  // Owner CAN read photos and approve request
  await assertSucceeds(
    aliceDb.collection("publicQuotes").doc("tok_qr1").collection("quoteRequestPhotos").doc("0").get()
  );
  await assertSucceeds(
    aliceDb.collection("publicQuotes").doc("tok_qr1").update({
      quoteRequestStatus: "APPROVED",
      updatedAt: new Date(Date.now() - 40),
    })
  );

  // Owner saves new Quote with synchronized requestPhotoPaths
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("quotes").doc("quote_from_req").set({
      userId: ALICE_UID,
      quoteNumber: 22,
      clientId: "client_1",
      clientName: "Carlos Souza",
      clientCpf: "",
      clientPhone: "(11) 99999-0000",
      clientAddress: "Rua B, 20",
      serviceType: "Elétrica",
      description: "Curto na tomada\n\nTomada da cozinha parou de funcionar após chuva",
      materials: "",
      materialsTotal: 0,
      laborValue: 180,
      travelFee: 0,
      totalValue: 180,
      executionTerm: "1 dia útil",
      warranty: "90 dias",
      status: "PENDING",
      yearMonth: "2026-12",
      requestPhotoPaths: ["/data/user/0/app/files/quote_requests/p0.jpg", "/data/user/0/app/files/quote_requests/p1.jpg"],
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("PublicProfiles allows public get, owner-only write/list, and users profile allows publicSlug", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const anonDb = testEnv.unauthenticatedContext().firestore();
  const ts = nowPast();

  // User profile accepts publicSlug
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      businessName: "Elétrica Nova",
      ownerName: "Alice Silva",
      trade: "Elétrica",
      document: "",
      phone: "11999990000",
      address: "Rua A, 100",
      plan: "FREE",
      nextQuoteNumber: 1,
      nextOsNumber: 1,
      trialUsed: false,
      sectors: ["Elétrica", "Hidráulica"],
      onboardingCompleted: true,
      publicSlug: "emp_alice12345",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owner creates publicProfile
  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc("emp_alice12345").set({
      ownerUid: ALICE_UID,
      businessName: "Elétrica Nova",
      businessTrade: "Elétrica",
      businessPhone: "(11) 99999-0000",
      businessAddress: "Rua A, 100",
      businessSectors: ["Elétrica", "Hidráulica"],
      updatedAt: ts,
    })
  );

  // Anyone can read single publicProfile by slug, but cannot list all
  await assertSucceeds(anonDb.collection("publicProfiles").doc("emp_alice12345").get());
  await assertFails(anonDb.collection("publicProfiles").get());
  await assertFails(bobDb.collection("publicProfiles").where("ownerUid", "==", ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("publicProfiles").where("ownerUid", "==", ALICE_UID).get());

  // Non-owner cannot overwrite or delete
  await assertFails(
    bobDb.collection("publicProfiles").doc("emp_alice12345").update({
      businessName: "Hack",
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(bobDb.collection("publicProfiles").doc("emp_alice12345").delete());

  // Owner can update and delete
  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc("emp_alice12345").update({
      businessTrade: "Elétrica e Hidráulica",
      updatedAt: new Date(Date.now() - 90),
    })
  );
  await assertSucceeds(aliceDb.collection("publicProfiles").doc("emp_alice12345").delete());
});

test("PublicQuoteRequests allows open valid submit with photos, enforces sectors/ownerUid, and restricts reads to owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const anonDb = testEnv.unauthenticatedContext().firestore();
  const ts = nowPast();
  const sampleJpeg = "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/";

  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc("emp_open12345").set({
      ownerUid: ALICE_UID,
      businessName: "Elétrica Nova",
      businessTrade: "Elétrica",
      businessPhone: "(11) 99999-0000",
      businessAddress: "Rua A, 100",
      businessSectors: ["Elétrica", "Refrigeração"],
      updatedAt: ts,
    })
  );

  // Invalid sector must FAIL
  await assertFails(
    anonDb.collection("publicQuoteRequests").doc("pr_bad_sector").set({
      ownerUid: ALICE_UID,
      publicSlug: "emp_open12345",
      clientName: "João Pedro",
      clientPhone: "(11) 98888-7777",
      clientAddress: "Rua B, 50",
      title: "Revisão de freios",
      sector: "Mecânica",
      description: "Barulho ao frear",
      photoCount: 0,
      status: "OPEN",
      createdAtLabel: "26/12/2026 às 10:00",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Spoofed ownerUid must FAIL
  await assertFails(
    anonDb.collection("publicQuoteRequests").doc("pr_spoof_owner").set({
      ownerUid: BOB_UID,
      publicSlug: "emp_open12345",
      clientName: "João Pedro",
      clientPhone: "(11) 98888-7777",
      clientAddress: "",
      title: "Curto na tomada",
      sector: "Elétrica",
      description: "Tomada queimada",
      photoCount: 0,
      status: "OPEN",
      createdAtLabel: "26/12/2026 às 10:00",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid atomic submit with 2 photos SUCCEEDS without any auth or PIN
  const reqRef = anonDb.collection("publicQuoteRequests").doc("pr_ok_100");
  const batch = anonDb.batch();
  const tOk = new Date(Date.now() - 80);
  batch.set(reqRef, {
    ownerUid: ALICE_UID,
    publicSlug: "emp_open12345",
    clientName: "Maria Oliveira",
    clientPhone: "(11) 98765-4321",
    clientAddress: "Av. Central, 200",
    title: "Disjuntor desarmando",
    sector: "Elétrica",
    description: "Desarma toda vez que liga o chuveiro",
    photoCount: 2,
    status: "OPEN",
    createdAtLabel: "26/12/2026 às 10:05",
    createdAt: tOk,
    updatedAt: tOk,
  });
  batch.set(reqRef.collection("photos").doc("0"), {
    requestId: "pr_ok_100",
    dataUrl: sampleJpeg,
    createdAt: tOk,
  });
  batch.set(reqRef.collection("photos").doc("1"), {
    requestId: "pr_ok_100",
    dataUrl: sampleJpeg,
    createdAt: tOk,
  });
  await assertSucceeds(batch.commit());

  // Photo index 4 (>4) must FAIL
  await assertFails(
    anonDb.collection("publicQuoteRequests").doc("pr_ok_100").collection("photos").doc("4").set({
      requestId: "pr_ok_100",
      dataUrl: sampleJpeg,
      createdAt: new Date(Date.now() - 60),
    })
  );

  // Anon and Bob CANNOT read/list requests or photos
  await assertFails(anonDb.collection("publicQuoteRequests").doc("pr_ok_100").get());
  await assertFails(anonDb.collection("publicQuoteRequests").get());
  await assertFails(anonDb.collection("publicQuoteRequests").doc("pr_ok_100").collection("photos").doc("0").get());
  await assertFails(bobDb.collection("publicQuoteRequests").where("ownerUid", "==", ALICE_UID).get());

  // Owner CAN list, read request & photo, and update status to APPROVED
  await assertSucceeds(aliceDb.collection("publicQuoteRequests").where("ownerUid", "==", ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("publicQuoteRequests").doc("pr_ok_100").get());
  await assertSucceeds(aliceDb.collection("publicQuoteRequests").doc("pr_ok_100").collection("photos").doc("0").get());
  await assertSucceeds(
    aliceDb.collection("publicQuoteRequests").doc("pr_ok_100").update({
      status: "APPROVED",
      updatedAt: new Date(Date.now() - 40),
    })
  );
});

test("Client PJ supports full company fields, formatted 18-char CNPJ, and rejects invalid clientType", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowPast();

  // Valid PJ client creation with 18-char formatted CNPJ & corporate fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("clients").doc("client_pj_ok").set({
      userId: ALICE_UID,
      clientType: "PJ",
      fullName: "Construtora Horizonte Ltda",
      tradeName: "Horizonte Engenharia",
      cpf: "11.222.333/0001-81",
      stateRegistration: "110.042.490.114",
      contactPerson: "Carlos Mendes",
      phone: "(11) 3344-5566",
      secondaryPhone: "(11) 98877-6655",
      cep: "01310-100",
      street: "Av. Paulista",
      number: "1000",
      neighborhood: "Bela Vista",
      city: "São Paulo",
      state: "SP",
      email: "contato@horizonte.com.br",
      photoPath: "",
      notes: "Portaria de serviço até 17h",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owner can update PJ fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("clients").doc("client_pj_ok").update({
      contactPerson: "Ana Paula",
      secondaryPhone: "(11) 97777-1234",
      updatedAt: new Date(Date.now() - 30),
    })
  );

  // Bob CANNOT read or update Alice's PJ client
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("clients").doc("client_pj_ok").get());

  // Invalid clientType must FAIL
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("clients").doc("client_bad_type").set({
      userId: ALICE_UID,
      clientType: "MEI",
      fullName: "Empresa Teste",
      cpf: "11.222.333/0001-81",
      phone: "(11) 3344-5566",
      cep: "",
      street: "Rua Central",
      number: "10",
      neighborhood: "",
      city: "",
      state: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // CNPJ longer than 18 formatted chars must FAIL
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("clients").doc("client_bad_cnpj_len").set({
      userId: ALICE_UID,
      clientType: "PJ",
      fullName: "Empresa Teste",
      cpf: "11.222.333/0001-819",
      phone: "(11) 3344-5566",
      cep: "",
      street: "Rua Central",
      number: "10",
      neighborhood: "",
      city: "",
      state: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});


