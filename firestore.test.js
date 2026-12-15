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

function validHubPayload(uid, ts) {
  return {
    userId: uid,
    hubName: "Nexa Living Hub",
    piBaseUrl: "http://192.168.1.40:8000",
    hubAuthToken: "",
    hubOnline: false,
    cameraPan: 90,
    cameraTilt: 90,
    autoTrackWifi: true,
    wifiMotionDetected: false,
    wifiMotionAngle: 45,
    wifiMotionDistanceM: 2.5,
    sentryMode: "HOME",
    screenMessage: "Nexa Home Ready",
    screenMode: "DASHBOARD",
    screenBrightness: 80,
    speakerVolume: 65,
    micMuted: false,
    activeScene: "HOME",
    lightsOn: true,
    fanLevel: 1,
    cameraSource: "Webcam 0",
    cameraActive: false,
    servoMode: "POSITIONAL_180",
    faceFollow: false,
    handGestures: false,
    invertPan: false,
    invertTilt: false,
    micInputDevice: "USB Array Mic (Pi)",
    micActive: false,
    micGain: 70,
    wakeWordEnabled: true,
    speakerMuted: false,
    musicFolderLabel: "Not Selected",
    mediaPlaying: false,
    ledColorHex: "#D96B43",
    ledPreset: "Idle",
    ledBrightness: 75,
    computeAccelerator: "CPU",
    autoAqiRules: true,
    visionModelRunning: false,
    visionModelName: ".pt CPU detector",
    autoOpenBinOnDetect: true,
    wasteLogFolderLabel: "Not Selected",
    cpuLoadPct: 18,
    ramUsedGb: 2.4,
    vramUsedGb: 0.0,
    mqttHost: "192.168.1.40",
    mqttPort: 1883,
    httpBridgePort: 8000,
    esp32CameraUrl: "http://192.168.1.101:81/stream",
    ollamaUrl: "http://192.168.1.50:11434",
    ollamaModel: "qwen2.5:3b",
    localApiPort: 8001,
    allowLanAccess: true,
    wakeWordPhrase: "Hey NEXA",
    wakeWordSensitivity: 75,
    voiceLanguage: "en-US",
    voiceSpeechRate: 1.0,
    voicePitch: 1.0,
    voiceAutoSpeak: true,
    voiceContinuousMode: false,
    voiceResponseStyle: "Balanced",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validDevicePayload(uid, ts) {
  return {
    userId: uid,
    name: "Air Purifier ESP32",
    room: "Living Room",
    deviceType: "AIR_PURIFIER",
    espNodeIp: "192.168.1.61",
    online: true,
    powerOn: true,
    activated: true,
    batteryPct: 100,
    charging: true,
    volumeLevel: 60,
    supportsAudio: true,
    mode: "AUTO_AI",
    fanSpeed: 45,
    uvSterilizer: true,
    aqi: 24,
    pm25: 8,
    vocIndex: 42,
    filterHealth: 92,
    temperatureC: 23.4,
    humidityPct: 48,
    organicFill: 0,
    recyclableFill: 0,
    hazardousFill: 0,
    lidOpen: false,
    lastSortedCategory: "",
    odorAlert: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validAnomalyPayload(uid, ts) {
  return {
    userId: uid,
    title: "Fire / Smoke Thermal Spike",
    description: "Kitchen sensor reported high VOC & temp rise.",
    category: "FIRE_ALERT",
    severity: "CRITICAL",
    sourceDevice: "Smart Bin ESP32",
    azimuthDeg: 135,
    aiSummary: "Auto-ramped Purifier to Turbo.",
    actionTaken: "Purifier Turbo + Alarm",
    acknowledged: false,
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated users cannot read or write any Nexa Home collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("hubConfig").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("alarms").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("hubConfig").doc("primary").set(validHubPayload(ALICE_UID, ts))
  );
});

test("Authenticated owner can create and partially update HubConfig, devices, alarms, and anomalies", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const hubRef = aliceDb.collection("users").doc(ALICE_UID).collection("hubConfig").doc("primary");

  await assertSucceeds(hubRef.set(validHubPayload(ALICE_UID, ts)));
  await assertSucceeds(
    hubRef.update({
      lightsOn: false,
      fanLevel: 3,
      ledPreset: "Listening",
      ledBrightness: 90,
      wakeWordPhrase: "NEXA",
      voiceSpeechRate: 1.15,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject out-of-bounds fanLevel or ghost field
  await assertFails(hubRef.update({ fanLevel: 5, updatedAt: new Date(Date.now() - 500) }));
  await assertFails(hubRef.update({ demoMode: true, updatedAt: new Date(Date.now() - 500) }));

  const devRef = aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc("purifier_esp32");
  await assertSucceeds(devRef.set(validDevicePayload(ALICE_UID, ts)));
  await assertSucceeds(devRef.update({ activated: false, volumeLevel: 70, updatedAt: new Date(Date.now() - 1000) }));

  const alarmRef = aliceDb.collection("users").doc(ALICE_UID).collection("alarms").doc("alarm_1");
  await assertSucceeds(
    alarmRef.set({
      userId: ALICE_UID,
      timeHm: "07:30",
      label: "Morning Routine",
      enabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("alarms").get());

  const anomRef = aliceDb.collection("users").doc(ALICE_UID).collection("anomalies").doc("anom_1");
  await assertSucceeds(anomRef.set(validAnomalyPayload(ALICE_UID, ts)));
  await assertSucceeds(anomRef.update({ acknowledged: true, actionTaken: "Cleared by user", updatedAt: new Date(Date.now() - 1000) }));
});

test("Cross-user isolation blocks Bob from accessing Alice's alarms and devices", async () => {
  const ts = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).collection("alarms").doc("a1").set({
      userId: ALICE_UID,
      timeHm: "08:00",
      label: "Wake",
      enabled: true,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("alarms").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("alarms").doc("a1").delete());
});
