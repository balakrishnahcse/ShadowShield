const functions = require("firebase-functions");
const admin = require("firebase-admin");
admin.initializeApp();

exports.checkHeartbeat = functions.pubsub.schedule("every 1 minutes").onRun(async (context) => {
    const db = admin.firestore();
    const now = Date.now();
    const threshold = 30 * 1000; // 30 seconds

    const usersSnapshot = await db.collection("users").get();
    
    for (const userDoc of usersSnapshot.docs) {
        const userId = userDoc.id;
        const heartbeatDoc = await db.collection("users").doc(userId).collection("status").doc("heartbeat").get();
        
        if (heartbeatDoc.exists) {
            const data = heartbeatDoc.data();
            const lastHeartbeat = data.heartbeatTimestamp || 0;
            const isEmergency = data.isEmergency || false;

            if (isEmergency && (now - lastHeartbeat) > threshold) {
                // Phone is offline or destroyed during an emergency!
                // Trigger Recovery Phase
                await triggerCloudRecovery(userId, data);
            }
        }
    }
});

async function triggerCloudRecovery(userId, lastKnownData) {
    console.log(`Triggering recovery for user ${userId}`);
    const db = admin.firestore();
    
    // Mark recovery as triggered so we don't spam
    await db.collection("users").doc(userId).collection("status").doc("recovery").set({
        triggeredAt: Date.now(),
        reason: "HEARTBEAT_TIMEOUT",
        lastKnownData: lastKnownData
    });

    // 5. Cloud Emergency Recovery (SMS notification via cloud communication service)
    const userDoc = await db.collection("users").doc(userId).get();
    const emergencyContacts = userDoc.data().emergencyContacts || [];

    for (const contact of emergencyContacts) {
        if (contact.phoneNumber) {
            // Here you would integrate with Twilio or another SMS provider.
            // For example:
            // await twilioClient.messages.create({ ... })
            console.log(`Sending Cloud SMS to ${contact.name} at ${contact.phoneNumber}: "URGENT: ${userDoc.data().name || 'User'} is unresponsive during an emergency. Last known location: https://maps.google.com/?q=${lastKnownData.latitude},${lastKnownData.longitude}"`);
        }
    }
}