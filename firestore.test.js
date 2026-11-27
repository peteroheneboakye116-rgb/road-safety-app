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

test("Unauthenticated user: cannot read pins", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("pins").get());
});

test("Unauthenticated user: cannot read itineraries", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("itineraries").get());
});

test("Authenticated user: can create their own pin", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("pins").doc("pin_1").set({
      userId: ALICE_UID,
      title: "Glacier Point Overlook",
      category: "Scenic View",
      latitude: 37.727,
      longitude: -119.574,
      shared: true,
      description: "Iconic Yosemite valley overlook at sunset",
      authorName: "Alice",
      rating: 4.9,
      tags: ["sunset", "yosemite"],
      createdAt: new Date(),
      updatedAt: new Date(),
    })
  );
});

test("Authenticated user: cannot create pin with spoofed userId", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("pins").doc("pin_fake").set({
      userId: BOB_UID,
      title: "Spoofed Pin",
      category: "Scenic View",
      latitude: 37.727,
      longitude: -119.574,
      shared: true,
      createdAt: new Date(),
      updatedAt: new Date(),
    })
  );
});

test("Authenticated user: cannot read unshared pin belonging to another user", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("pins").doc("bob_private_pin").set({
      userId: BOB_UID,
      title: "Bob Secret Campsite",
      category: "Campsite",
      latitude: 40.0,
      longitude: -105.0,
      shared: false,
      createdAt: new Date(),
      updatedAt: new Date(),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("pins").doc("bob_private_pin").get());
});

test("Authenticated user: can read shared pin belonging to another user", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("pins").doc("bob_shared_pin").set({
      userId: BOB_UID,
      title: "Bob Public Lookout",
      category: "Scenic View",
      latitude: 40.0,
      longitude: -105.0,
      shared: true,
      createdAt: new Date(),
      updatedAt: new Date(),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("pins").doc("bob_shared_pin").get());
});

test("Authenticated user: can create road trip itinerary", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("itineraries").doc("trip_1").set({
      userId: ALICE_UID,
      title: "Pacific Coast Highway",
      waypoints: [
        { id: "wp1", name: "SF", lat: 37.77, lng: -122.41, orderIndex: 0 }
      ],
      totalDistanceKm: 750.5,
      estimatedDurationHours: 12.0,
      sharedWithUserIds: [BOB_UID],
      shareCode: "PCH-2026",
      createdAt: new Date(),
      updatedAt: new Date(),
    })
  );
});

test("Friend in sharedWithUserIds: can read itinerary", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("itineraries").doc("shared_trip").set({
      userId: ALICE_UID,
      title: "Joint Mountain Expedition",
      waypoints: [],
      totalDistanceKm: 120.0,
      estimatedDurationHours: 3.5,
      sharedWithUserIds: [BOB_UID],
      shareCode: "EXP-999",
      createdAt: new Date(),
      updatedAt: new Date(),
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(bobDb.collection("itineraries").doc("shared_trip").get());
});

test("Owner can create and update their own emergency contact; others are denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("emergency_contacts").doc("contact_1").set({
      userId: ALICE_UID,
      name: "Ama Mensah",
      phoneNumber: "+233244123456",
      relationship: "Family",
      primaryContact: true,
      createdAt: new Date(),
      updatedAt: new Date(),
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("emergency_contacts").doc("contact_1").get()
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("emergency_contacts").doc("contact_2").set({
      userId: ALICE_UID,
      name: "Spoof",
      phoneNumber: "+233200000000",
      relationship: "Other",
      primaryContact: false,
      createdAt: new Date(),
      updatedAt: new Date(),
    })
  );
});

test("Owner can publish and resolve SOS alert; other signed-in drivers can read but not tamper", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("sos_alerts").doc("sos_001").set({
      userId: ALICE_UID,
      driverName: "Alice",
      latitude: 5.6037,
      longitude: -0.1870,
      speedKmh: 48,
      heading: 180.0,
      mapsUrl: "https://maps.google.com/?q=5.603700,-0.187000",
      status: "ACTIVE",
      audioRecorded: true,
      durationSeconds: 0,
      sharedContactNames: ["Ama Mensah"],
      createdAt: new Date(),
      updatedAt: new Date(),
    })
  );

  await assertSucceeds(bobDb.collection("sos_alerts").doc("sos_001").get());

  await assertFails(
    bobDb.collection("sos_alerts").doc("sos_001").update({
      status: "COMPLETED",
      updatedAt: new Date(),
    })
  );

  await assertSucceeds(
    aliceDb.collection("sos_alerts").doc("sos_001").update({
      status: "COMPLETED",
      durationSeconds: 42,
      audioRecorded: true,
      updatedAt: new Date(),
    })
  );
});

test("Signed-in drivers can publish and read radio transmissions; spoofing, ghost fields, and unauth writes fail", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertFails(unauthDb.collection("radio_transmissions").get());

  // Valid voice/text radio transmission on Channel 19
  await assertSucceeds(
    aliceDb.collection("radio_transmissions").doc("tx_001").set({
      userId: ALICE_UID,
      senderName: "Alice",
      vehicleName: "Blue F-150",
      channelId: "ch_19",
      channelName: "Channel 19 – Highway Convoy",
      text: "Police speed check ahead near tollbooth",
      transmissionType: "VOICE_PTT",
      latitude: 5.6037,
      longitude: -0.1870,
      hasAudio: true,
      audioBase64: "AAAAHGZ0eXBNNEEg",
      audioDurationMs: 2400,
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Nearby signed-in driver can listen to channel broadcasts
  await assertSucceeds(
    bobDb.collection("radio_transmissions").where("channelId", "==", "ch_19").get()
  );

  // Reject ghost field (Shadow Update test)
  await assertFails(
    aliceDb.collection("radio_transmissions").doc("tx_ghost").set({
      userId: ALICE_UID,
      senderName: "Alice",
      vehicleName: "Blue F-150",
      channelId: "ch_19",
      channelName: "Channel 19",
      text: "Hello",
      transmissionType: "GENERAL",
      latitude: 5.6,
      longitude: -0.1,
      hasAudio: false,
      audioDurationMs: 0,
      isAdmin: true,
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Reject identity spoofing or future timestamps
  await assertFails(
    bobDb.collection("radio_transmissions").doc("tx_spoof").set({
      userId: ALICE_UID,
      senderName: "Alice",
      vehicleName: "Blue F-150",
      channelId: "ch_19",
      channelName: "Channel 19",
      text: "Spoof",
      transmissionType: "GENERAL",
      latitude: 5.6,
      longitude: -0.1,
      hasAudio: false,
      audioDurationMs: 0,
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Reject Bob deleting Alice's transmission
  await assertFails(bobDb.collection("radio_transmissions").doc("tx_001").delete());
});

test("Colleague road calls isolate non-participants, enforce valid status transitions, and validate audio chunks", async () => {
  const CHARLIE_UID = "charlie_789";
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  const callPayload = {
    callerId: ALICE_UID,
    calleeId: BOB_UID,
    participantIds: [ALICE_UID, BOB_UID],
    callerName: "Alice",
    calleeName: "Bob",
    callerVehicle: "Silver Outback",
    calleeVehicle: "White Tacoma",
    channelLabel: "Direct Colleague Intercom",
    status: "RINGING",
    activeSpeakerId: "",
    callerMuted: false,
    calleeMuted: false,
    createdAt: new Date(Date.now() - 2000),
    updatedAt: new Date(Date.now() - 2000),
  };

  // Caller creates RINGING call
  await assertSucceeds(aliceDb.collection("road_calls").doc("call_001").set(callPayload));

  // Unfiltered query or third-party get must FAIL
  await assertFails(charlieDb.collection("road_calls").doc("call_001").get());
  await assertFails(aliceDb.collection("road_calls").get());

  // Participant-filtered query succeeds for Alice & Bob
  await assertSucceeds(
    bobDb.collection("road_calls").where("participantIds", "array-contains", BOB_UID).get()
  );

  // Audio chunk upload while still RINGING must fail (call not ACTIVE yet)
  await assertFails(
    aliceDb.collection("road_calls").doc("call_001").collection("audio_chunks").doc("chunk_early").set({
      callId: "call_001",
      senderId: ALICE_UID,
      senderName: "Alice",
      participantIds: [ALICE_UID, BOB_UID],
      audioBase64: "AAAAHGZ0eXBNNEEg",
      durationMs: 1200,
      sequenceNumber: 0,
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Callee accepts call -> ACTIVE
  await assertSucceeds(
    bobDb.collection("road_calls").doc("call_001").update({
      status: "ACTIVE",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Active participants exchange voice audio chunks; Charlie is blocked
  await assertSucceeds(
    aliceDb.collection("road_calls").doc("call_001").collection("audio_chunks").doc("chunk_1").set({
      callId: "call_001",
      senderId: ALICE_UID,
      senderName: "Alice",
      participantIds: [ALICE_UID, BOB_UID],
      audioBase64: "AAAAHGZ0eXBNNEEg",
      durationMs: 1500,
      sequenceNumber: 1,
      createdAt: new Date(Date.now() - 200),
    })
  );

  await assertSucceeds(
    bobDb.collection("road_calls").doc("call_001").collection("audio_chunks")
      .where("participantIds", "array-contains", BOB_UID).get()
  );

  await assertFails(
    charlieDb.collection("road_calls").doc("call_001").collection("audio_chunks").doc("chunk_charlie").set({
      callId: "call_001",
      senderId: CHARLIE_UID,
      senderName: "Charlie",
      participantIds: [ALICE_UID, BOB_UID],
      audioBase64: "AAAA",
      durationMs: 500,
      sequenceNumber: 2,
      createdAt: new Date(Date.now() - 100),
    })
  );

  // Either participant ends the active call -> ENDED; subsequent updates locked (Terminal State Lock)
  await assertSucceeds(
    aliceDb.collection("road_calls").doc("call_001").update({
      status: "ENDED",
      activeSpeakerId: "",
      updatedAt: new Date(),
    })
  );

  await assertFails(
    bobDb.collection("road_calls").doc("call_001").update({
      status: "ACTIVE",
      updatedAt: new Date(),
    })
  );
});
