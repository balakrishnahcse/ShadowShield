package com.example

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import android.location.Location
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.compose.rememberNavController
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.model.AlertHistory
import com.example.data.model.EmergencyBrakingIncident
import com.example.data.model.EmergencyContact
import com.example.data.model.JourneyRecord
import com.example.network.OsmRetrofitClient
import com.example.network.OsrmLeg
import com.example.network.OsrmManeuver
import com.example.network.OsrmResult
import com.example.network.OsrmRoute
import com.example.network.OsrmStep
import com.example.network.OsrmWaypoint
import com.example.ui.screens.OsmNavigationMarkerFactory
import com.example.ui.screens.SafeRouteScreen
import com.example.ui.screens.interpolateOsmGpsMarker
import com.example.ui.screens.populateOsmMapOverlays
import com.example.ui.screens.updateOsmGpsMarkerHeadingInPlace
import com.example.utils.EmergencyBrakingDetector
import com.example.utils.GeoUtils
import com.example.utils.ManeuverAnnouncementStage
import com.example.utils.PolylineDecoder
import com.example.utils.TurnByTurnVoiceNavigator
import com.example.viewmodel.MainViewModel
import com.example.viewmodel.StationarySafetyState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xhdpi")
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("ShadowShield", appName)
    }

    @Test
    fun `speed calculation converts mps to kmh filters low accuracy and rejects spikes`() {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        val viewModel = MainViewModel(app)

        // 1. Reliable GPS reading with 10 m/s (36 km/h) and 8m accuracy
        val loc1 = Location("gps").apply {
            latitude = 37.7749
            longitude = -122.4194
            speed = 10f
            accuracy = 8f
            time = 10000L
        }
        val (speed1, reliable1) = viewModel.computeFilteredSpeedKmh(loc1, null, 0f)
        assertTrue(reliable1)
        assertEquals(36.0f, speed1, 0.2f)

        // 2. Unreliable GPS reading with 65m accuracy (> 40m threshold)
        val poorLoc = Location("gps").apply {
            latitude = 37.7750
            longitude = -122.4195
            speed = 15f
            accuracy = 65f
            time = 12000L
        }
        val (speedPoor, reliablePoor) = viewModel.computeFilteredSpeedKmh(poorLoc, loc1, speed1)
        assertFalse(reliablePoor)
        assertEquals(0f, speedPoor, 0.01f)

        // 3. Sudden unrealistic single-sample spike (e.g., 55 m/s = 198 km/h jump in 1 second)
        val spikeLoc = Location("gps").apply {
            latitude = 37.7751
            longitude = -122.4196
            speed = 55f
            accuracy = 10f
            time = 11000L
        }
        val (speedSpike, reliableSpike) = viewModel.computeFilteredSpeedKmh(spikeLoc, loc1, speed1)
        assertTrue(reliableSpike)
        assertEquals(speed1, speedSpike, 0.2f)

        // 4. Stationary drift (< 1.2 km/h) clamped to 0.0 km/h
        val driftLoc = Location("gps").apply {
            latitude = 37.7749
            longitude = -122.4194
            speed = 0.2f // 0.72 km/h
            accuracy = 5f
            time = 20000L
        }
        val (speedDrift, reliableDrift) = viewModel.computeFilteredSpeedKmh(driftLoc, null, 0f)
        assertTrue(reliableDrift)
        assertEquals(0f, speedDrift, 0.01f)
    }

    @Test
    fun `overspeed threshold persists in shared preferences`() {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        val viewModel = MainViewModel(app)
        viewModel.setOverspeedThreshold(65f)
        assertEquals(65f, viewModel.overspeedThresholdKmh.value, 0.01f)

        val prefs = app.getSharedPreferences("shadowshield_prefs", Context.MODE_PRIVATE)
        assertEquals(65f, prefs.getFloat("pref_overspeed_threshold_kmh", 80f), 0.01f)
    }

    @Test
    fun `polyline decoder and off-route deviation geometry work accurately`() {
        val encoded = "_p~iF~ps|U_ulLnnqC_mqNvxq`@"
        val decoded = PolylineDecoder.decode(encoded)
        assertEquals(3, decoded.size)
        assertEquals(38.5, decoded[0].latitude, 0.01)
        assertEquals(-120.2, decoded[0].longitude, 0.01)

        // Point directly on first segment
        val onRoutePoint = GeoPoint(38.5, -120.2)
        assertTrue(GeoUtils.isLocationOnPath(onRoutePoint, decoded, 50.0))

        // Point several kilometers away from path
        val offRoutePoint = GeoPoint(39.0, -121.0)
        assertFalse(GeoUtils.isLocationOnPath(offRoutePoint, decoded, 50.0))
    }

    @Test
    fun `room database persists contacts alerts and journey records`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        try {
            val contactDao = db.emergencyContactDao()
            val historyDao = db.alertHistoryDao()
            val journeyDao = db.journeyRecordDao()

            // 1. Insert & retrieve EmergencyContact
            contactDao.insertContact(
                EmergencyContact(
                    name = "Sarah Connor",
                    phoneNumber = "+15550199",
                    relationship = "Sister",
                    email = "sarah@example.com"
                )
            )
            val savedContacts = contactDao.getAllContacts().first()
            assertEquals(1, savedContacts.size)
            assertEquals("Sarah Connor", savedContacts[0].name)

            // 2. Insert & retrieve JourneyRecord
            journeyDao.insertJourney(
                JourneyRecord(
                    startTime = 1000L,
                    endTime = 5000L,
                    originName = "Market St",
                    destinationName = "Civic Center",
                    distanceKm = 2.4,
                    averageSpeedKmh = 18.5f,
                    maxSpeedKmh = 32.0f,
                    routeProvider = "OSRM Road Route (Fallback)",
                    status = "COMPLETED"
                )
            )
            val savedJourneys = journeyDao.getAllJourneys().first()
            assertEquals(1, savedJourneys.size)
            assertEquals("Civic Center", savedJourneys[0].destinationName)
            assertEquals(2.4, savedJourneys[0].distanceKm, 0.01)

            // 3. Insert & retrieve AlertHistory
            historyDao.insertHistory(
                AlertHistory(
                    timestamp = 6000L,
                    type = "Safe Walk Completed",
                    description = "Arrived safely at Civic Center"
                )
            )
            val savedAlerts = historyDao.getAllHistory().first()
            assertEquals(1, savedAlerts.size)
            assertEquals("Safe Walk Completed", savedAlerts[0].type)
        } finally {
            db.close()
        }
    }

    @Test
    fun `journey start and manual end transition state cleanly`() {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        val viewModel = MainViewModel(app)

        assertFalse(viewModel.isJourneyActive.value)
        viewModel.startJourney("Union Square")
        assertTrue(viewModel.isJourneyActive.value)
        assertEquals("Union Square", viewModel.destination.value)
        assertEquals("High", viewModel.safetyLevel.value)

        viewModel.endJourneyManual()
        assertFalse(viewModel.isJourneyActive.value)
        assertEquals("Ended Manually", viewModel.safetyLevel.value)
    }

    private fun buildFix(
        lat: Double,
        lon: Double,
        timeMs: Long,
        accuracyMeters: Float = 8f,
        speedMps: Float = 0f,
        bearingDeg: Float? = null
    ): Location {
        return Location("gps").apply {
            latitude = lat
            longitude = lon
            time = timeMs
            accuracy = accuracyMeters
            speed = speedMps
            if (bearingDeg != null) {
                bearing = bearingDeg
            }
        }
    }

    @Test
    fun `scenario 1 - gps fixes remaining on the route do not trigger an alert`() {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        val viewModel = MainViewModel(app)

        val route = listOf(
            GeoPoint(37.7749, -122.4200),
            GeoPoint(37.7749, -122.4150),
            GeoPoint(37.7749, -122.4100)
        )
        viewModel.applyActiveRoutePoints(route)
        viewModel.startJourney("Civic Center")

        val fixes = listOf(
            buildFix(37.7749, -122.4195, 1000L),
            buildFix(37.77495, -122.4180, 2000L),
            buildFix(37.7749, -122.4165, 3000L),
            buildFix(37.77485, -122.4150, 4000L),
            buildFix(37.7749, -122.4130, 5000L)
        )
        for (fix in fixes) {
            viewModel.evaluateLocationForDeviation(fix, fix.time)
            assertFalse(viewModel.showDeviationWarning.value)
            assertFalse(viewModel.isRouteDeviationWarning.value)
        }
        assertEquals(0, viewModel.getDeviationAlertCount())
        viewModel.endJourneyManual()
    }

    @Test
    fun `scenario 2 - inaccurate gps fixes or single off-route jump do not trigger an alert`() {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        val viewModel = MainViewModel(app)

        val route = listOf(
            GeoPoint(37.7749, -122.4200),
            GeoPoint(37.7749, -122.4100)
        )
        viewModel.applyActiveRoutePoints(route)
        viewModel.startJourney("Civic Center")

        viewModel.evaluateLocationForDeviation(buildFix(37.7770, -122.4180, 1000L, accuracyMeters = 65f), 1000L)
        viewModel.evaluateLocationForDeviation(buildFix(37.7771, -122.4175, 2000L, accuracyMeters = 75f), 2000L)
        viewModel.evaluateLocationForDeviation(buildFix(37.7772, -122.4170, 3000L, accuracyMeters = 55f), 3000L)
        assertFalse(viewModel.showDeviationWarning.value)
        assertEquals(0, viewModel.getConsecutiveOffRouteSamples())

        viewModel.evaluateLocationForDeviation(buildFix(37.7770, -122.4165, 4000L, accuracyMeters = 10f), 4000L)
        assertEquals(1, viewModel.getConsecutiveOffRouteSamples())
        assertFalse(viewModel.showDeviationWarning.value)

        viewModel.evaluateLocationForDeviation(buildFix(37.7749, -122.4160, 5000L, accuracyMeters = 10f), 5000L)
        assertEquals(0, viewModel.getConsecutiveOffRouteSamples())
        assertFalse(viewModel.showDeviationWarning.value)
        assertEquals(0, viewModel.getDeviationAlertCount())
        viewModel.endJourneyManual()
    }

    @Test
    fun `scenario 3 4 5 - confirmed deviation triggers once ignores duplicates and stays dismissed on continuous deviation`() {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        val viewModel = MainViewModel(app)

        val route = listOf(
            GeoPoint(37.7749, -122.4200),
            GeoPoint(37.7749, -122.4100)
        )
        viewModel.applyActiveRoutePoints(route)
        viewModel.startJourney("Civic Center")

        val off1 = buildFix(37.7760, -122.4180, 1000L, accuracyMeters = 10f)
        viewModel.evaluateLocationForDeviation(off1, 1000L)
        assertFalse(viewModel.showDeviationWarning.value)
        assertEquals(1, viewModel.getConsecutiveOffRouteSamples())

        viewModel.evaluateLocationForDeviation(off1, 1000L)
        assertEquals(1, viewModel.getConsecutiveOffRouteSamples())
        assertFalse(viewModel.showDeviationWarning.value)

        viewModel.evaluateLocationForDeviation(buildFix(37.7761, -122.4175, 2000L, accuracyMeters = 10f), 2000L)
        assertFalse(viewModel.showDeviationWarning.value)
        assertEquals(2, viewModel.getConsecutiveOffRouteSamples())

        viewModel.evaluateLocationForDeviation(buildFix(37.7762, -122.4170, 3000L, accuracyMeters = 10f), 3000L)
        assertTrue(viewModel.showDeviationWarning.value)
        assertTrue(viewModel.isRouteDeviationWarning.value)
        assertEquals(1, viewModel.getDeviationAlertCount())
        assertFalse(viewModel.isDeviationMonitoringArmed())

        viewModel.evaluateLocationForDeviation(buildFix(37.7763, -122.4165, 4000L, accuracyMeters = 10f), 4000L)
        viewModel.evaluateLocationForDeviation(buildFix(37.7764, -122.4160, 5000L, accuracyMeters = 10f), 5000L)
        assertEquals(1, viewModel.getDeviationAlertCount())

        viewModel.respondToDeviationPrompt(isSafe = true)
        assertFalse(viewModel.showDeviationWarning.value)
        assertFalse(viewModel.isRouteDeviationWarning.value)

        for (i in 6..12) {
            val t = i * 1000L
            viewModel.evaluateLocationForDeviation(
                buildFix(37.7765 + (i * 0.0001), -122.4155, t, accuracyMeters = 9f),
                t
            )
            assertFalse("Dialog must not reopen on GPS tick $i while in same deviation incident", viewModel.showDeviationWarning.value)
        }
        assertEquals(1, viewModel.getDeviationAlertCount())
        viewModel.endJourneyManual()
    }

    @Test
    fun `scenario 6 and 7 - returning to route re-arms monitoring and later genuine deviation triggers second alert`() {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        val viewModel = MainViewModel(app)

        val route = listOf(
            GeoPoint(37.7749, -122.4200),
            GeoPoint(37.7749, -122.4100)
        )
        viewModel.applyActiveRoutePoints(route)
        viewModel.startJourney("Civic Center")

        viewModel.evaluateLocationForDeviation(buildFix(37.7760, -122.4180, 1000L), 1000L)
        viewModel.evaluateLocationForDeviation(buildFix(37.7761, -122.4178, 2000L), 2000L)
        viewModel.evaluateLocationForDeviation(buildFix(37.7762, -122.4176, 3000L), 3000L)
        assertTrue(viewModel.showDeviationWarning.value)
        assertEquals(1, viewModel.getDeviationAlertCount())

        viewModel.respondToDeviationPrompt(isSafe = true)
        assertFalse(viewModel.showDeviationWarning.value)
        assertFalse(viewModel.isDeviationMonitoringArmed())

        viewModel.evaluateLocationForDeviation(buildFix(37.7749, -122.4170, 5000L), 5000L)
        assertFalse("Single on-route sample should not re-arm yet", viewModel.isDeviationMonitoringArmed())

        viewModel.evaluateLocationForDeviation(buildFix(37.77495, -122.4165, 6000L), 6000L)
        assertTrue("Second consecutive on-route sample must re-arm monitoring", viewModel.isDeviationMonitoringArmed())
        assertFalse(viewModel.showDeviationWarning.value)

        viewModel.evaluateLocationForDeviation(buildFix(37.7760, -122.4155, 9000L), 9000L)
        viewModel.evaluateLocationForDeviation(buildFix(37.7762, -122.4150, 10000L), 10000L)
        assertFalse(viewModel.showDeviationWarning.value)
        viewModel.evaluateLocationForDeviation(buildFix(37.7764, -122.4145, 11000L), 11000L)
        assertTrue("Second genuine deviation must trigger a new alert", viewModel.showDeviationWarning.value)
        assertEquals(2, viewModel.getDeviationAlertCount())
        viewModel.endJourneyManual()
    }

    @Test
    fun `scenario 8 - route recalculation suspends detection and compares against new active route`() {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        val viewModel = MainViewModel(app)

        val oldRoute = listOf(
            GeoPoint(37.7749, -122.4200),
            GeoPoint(37.7749, -122.4100)
        )
        viewModel.applyActiveRoutePoints(oldRoute)
        viewModel.startJourney("Civic Center")

        viewModel.onRouteRecalculationStarted()
        assertTrue(viewModel.isRouteLoading.value)

        viewModel.evaluateLocationForDeviation(buildFix(37.7800, -122.4180, 1000L), 1000L)
        viewModel.evaluateLocationForDeviation(buildFix(37.7800, -122.4170, 2000L), 2000L)
        viewModel.evaluateLocationForDeviation(buildFix(37.7800, -122.4160, 3000L), 3000L)
        assertFalse(viewModel.showDeviationWarning.value)
        assertEquals(0, viewModel.getDeviationAlertCount())

        val newRoute = listOf(
            GeoPoint(37.7800, -122.4200),
            GeoPoint(37.7800, -122.4100)
        )
        viewModel.applyActiveRoutePoints(newRoute)
        assertFalse(viewModel.isRouteLoading.value)

        viewModel.evaluateLocationForDeviation(buildFix(37.7800, -122.4150, 4000L), 4000L)
        viewModel.evaluateLocationForDeviation(buildFix(37.7800, -122.4140, 5000L), 5000L)
        viewModel.evaluateLocationForDeviation(buildFix(37.7800, -122.4130, 6000L), 6000L)
        assertFalse(viewModel.showDeviationWarning.value)
        assertEquals(0, viewModel.getDeviationAlertCount())
        viewModel.endJourneyManual()
    }

    @Test
    fun `scenario 9 - ending and restarting a journey resets incident state correctly`() {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        val viewModel = MainViewModel(app)

        val route = listOf(
            GeoPoint(37.7749, -122.4200),
            GeoPoint(37.7749, -122.4100)
        )
        viewModel.applyActiveRoutePoints(route)
        viewModel.startJourney("First Journey")

        viewModel.evaluateLocationForDeviation(buildFix(37.7760, -122.4180, 1000L), 1000L)
        viewModel.evaluateLocationForDeviation(buildFix(37.7761, -122.4175, 2000L), 2000L)
        viewModel.evaluateLocationForDeviation(buildFix(37.7762, -122.4170, 3000L), 3000L)
        assertTrue(viewModel.showDeviationWarning.value)
        viewModel.respondToDeviationPrompt(isSafe = true)
        assertFalse(viewModel.isDeviationMonitoringArmed())

        viewModel.endJourneyManual()
        assertTrue("Ending journey must reset incident state", viewModel.isDeviationMonitoringArmed())
        assertEquals(0, viewModel.getDeviationAlertCount())

        viewModel.applyActiveRoutePoints(route)
        viewModel.startJourney("Second Journey")
        assertTrue(viewModel.isDeviationMonitoringArmed())
        assertFalse(viewModel.showDeviationWarning.value)

        viewModel.evaluateLocationForDeviation(buildFix(37.7760, -122.4180, 10000L), 10000L)
        viewModel.evaluateLocationForDeviation(buildFix(37.7761, -122.4175, 11000L), 11000L)
        viewModel.evaluateLocationForDeviation(buildFix(37.7762, -122.4170, 12000L), 12000L)
        assertTrue(viewModel.showDeviationWarning.value)
        assertEquals(1, viewModel.getDeviationAlertCount())
        viewModel.endJourneyManual()
    }

    @Test
    fun `from and to selection separates road distance from direct straight line distance and handles route unavailable`() {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        val viewModel = MainViewModel(app)

        // Polyline "_p~iF~ps|U_ulLnnqC_mqNvxq`@" decodes to (38.5, -120.2) -> (40.7, -120.95) -> (43.252, -126.453)
        viewModel.selectOriginPlace(
            primaryText = "Start Point A",
            lat = "38.5",
            lon = "-120.2"
        )
        viewModel.selectDestinationPlace(
            primaryText = "Destination Point B",
            lat = "43.252",
            lon = "-126.453"
        )
        viewModel.setTravelMode("driving")

        val startPoint = viewModel.originGeoPoint.value
        val endPoint = viewModel.destinationGeoPoint.value
        assertNotNull(startPoint)
        assertNotNull(endPoint)
        assertEquals(38.5, startPoint!!.latitude, 0.0001)
        assertEquals(-120.2, startPoint.longitude, 0.0001)
        assertEquals(43.252, endPoint!!.latitude, 0.0001)
        assertEquals(-126.453, endPoint.longitude, 0.0001)

        // Straight-line distance is computed separately from road distance
        val directKm = viewModel.directDistanceKm.value
        assertTrue("Direct distance should be > 700 km", directKm > 700.0)

        // Apply valid OSRM road route result (road distance 850000m = 850.00 km, duration 36000s = 600 mins = 85 km/h driving)
        val validOsrm = OsrmResult(
            code = "Ok",
            routes = listOf(
                OsrmRoute(
                    geometry = "_p~iF~ps|U_ulLnnqC_mqNvxq`@",
                    distance = 850_000.0,
                    duration = 36_000.0,
                    legs = emptyList()
                )
            )
        )
        val applied = viewModel.applyOsrmRouteResult(validOsrm, startPoint, endPoint, requestedTravelMode = "driving")
        assertTrue("Valid road route should be accepted", applied)
        assertEquals("850.00 km", viewModel.routeDistance.value)
        assertEquals(850.0, viewModel.totalJourneyDistance.value, 0.001)
        assertEquals("10 hr 0 min (600 mins)", viewModel.routeEta.value)
        // Direct distance remains distinct from road distance
        assertNotEquals(viewModel.totalJourneyDistance.value, viewModel.directDistanceKm.value, 0.2)

        // Handle invalid/empty route response honestly without substituting straight-line distance as road distance
        val invalidOsrm = OsrmResult(code = "NoRoute", routes = emptyList())
        val invalidApplied = viewModel.applyOsrmRouteResult(invalidOsrm, startPoint, endPoint, requestedTravelMode = "driving")
        assertFalse("Empty route geometry must be rejected", invalidApplied)
        assertEquals("Route unavailable", viewModel.routeDistance.value)
        assertEquals(0.0, viewModel.totalJourneyDistance.value, 0.001)
        assertTrue(viewModel.routePoints.value.isEmpty())
    }

    @Test
    fun `emergency braking 60 kmh threshold strictly rejects 59 kmh and accepts 60 kmh and above`() {
        val detector = EmergencyBrakingDetector()

        assertFalse("59.0 km/h must NOT qualify for emergency braking", detector.isSpeedEligibleForEmergencyBraking(59.0f))
        assertFalse("59.99 km/h must NOT qualify for emergency braking", detector.isSpeedEligibleForEmergencyBraking(59.99f))
        assertTrue("60.0 km/h MUST qualify for emergency braking", detector.isSpeedEligibleForEmergencyBraking(60.0f))
        assertTrue("75.0 km/h MUST qualify for emergency braking", detector.isSpeedEligibleForEmergencyBraking(75.0f))

        assertNull(
            detector.processGpsSample(
                speedKmh = 59.0f,
                isSpeedReliable = true,
                accuracyMeters = 6f,
                latitude = 37.7749,
                longitude = -122.4194,
                sampleTimestampMs = 1000L
            )
        )
        detector.recordAccelerometerMagnitudeG(2.1f, 2000L)
        val below60Result = detector.processGpsSample(
            speedKmh = 10.0f,
            isSpeedReliable = true,
            accuracyMeters = 6f,
            latitude = 37.7751,
            longitude = -122.4194,
            sampleTimestampMs = 2500L
        )
        assertNull("Braking from 59.0 km/h must never trigger emergency braking alert", below60Result)

        detector.reset()
        assertNull(
            detector.processGpsSample(
                speedKmh = 60.0f,
                isSpeedReliable = true,
                accuracyMeters = 6f,
                latitude = 37.7749,
                longitude = -122.4194,
                sampleTimestampMs = 10_000L
            )
        )
        detector.recordAccelerometerMagnitudeG(1.85f, 11_000L)
        val at60Result = detector.processGpsSample(
            speedKmh = 18.0f,
            isSpeedReliable = true,
            accuracyMeters = 6f,
            latitude = 37.7752,
            longitude = -122.4194,
            sampleTimestampMs = 11_500L
        )
        assertNotNull("Braking from 60.0 km/h to 18.0 km/h in 1.5s must trigger", at60Result)
        assertEquals(60.0f, at60Result!!.preBrakingSpeedKmh, 0.01f)
        assertEquals(18.0f, at60Result.postBrakingSpeedKmh, 0.01f)
        assertTrue(at60Result.decelerationMps2 >= 4.5f)

        detector.reset()
        detector.processGpsSample(
            speedKmh = 78.0f,
            isSpeedReliable = true,
            accuracyMeters = 5f,
            latitude = 37.7749,
            longitude = -122.4194,
            sampleTimestampMs = 20_000L
        )
        val firstDropSample = detector.processGpsSample(
            speedKmh = 30.0f,
            isSpeedReliable = true,
            accuracyMeters = 5f,
            latitude = 37.7752,
            longitude = -122.4194,
            sampleTimestampMs = 21_200L
        )
        assertNull("Single GPS drop without accelerometer peak should await second sample confirmation", firstDropSample)

        val secondConfirmedSample = detector.processGpsSample(
            speedKmh = 20.0f,
            isSpeedReliable = true,
            accuracyMeters = 5f,
            latitude = 37.7754,
            longitude = -122.4194,
            sampleTimestampMs = 22_200L
        )
        assertNotNull("Second consecutive low-speed sample confirms real braking from 78 km/h", secondConfirmedSample)
        assertEquals(78.0f, secondConfirmedSample!!.preBrakingSpeedKmh, 0.01f)
    }

    @Test
    fun `emergency braking detector rejects single sample gps spikes poor accuracy and duplicate triggers`() {
        val detector = EmergencyBrakingDetector()

        detector.processGpsSample(
            speedKmh = 72.0f,
            isSpeedReliable = true,
            accuracyMeters = 7f,
            latitude = 37.7749,
            longitude = -122.4194,
            sampleTimestampMs = 1000L
        )

        val glitchSample = detector.processGpsSample(
            speedKmh = 15.0f,
            isSpeedReliable = true,
            accuracyMeters = 7f,
            latitude = 37.7751,
            longitude = -122.4194,
            sampleTimestampMs = 2000L
        )
        assertNull("Single uncorroborated drop must not immediately trigger", glitchSample)

        val resumedCruisingSample = detector.processGpsSample(
            speedKmh = 71.0f,
            isSpeedReliable = true,
            accuracyMeters = 7f,
            latitude = 37.7753,
            longitude = -122.4194,
            sampleTimestampMs = 3000L
        )
        assertNull("Resumed cruising speed proves previous drop was a single-sample glitch", resumedCruisingSample)

        detector.recordAccelerometerMagnitudeG(2.0f, 3500L)
        val poorAccuracySample = detector.processGpsSample(
            speedKmh = 5.0f,
            isSpeedReliable = true,
            accuracyMeters = 55f,
            latitude = 37.7755,
            longitude = -122.4194,
            sampleTimestampMs = 4000L
        )
        assertNull("Poor accuracy (>40m) fix must be rejected", poorAccuracySample)

        detector.recordAccelerometerMagnitudeG(2.0f, 4800L)
        val firstTrigger = detector.processGpsSample(
            speedKmh = 12.0f,
            isSpeedReliable = true,
            accuracyMeters = 6f,
            latitude = 37.7756,
            longitude = -122.4194,
            sampleTimestampMs = 5000L
        )
        assertNotNull("Valid corroborated braking from 71 km/h to 12 km/h must trigger", firstTrigger)

        val duplicateLowSpeed = detector.processGpsSample(
            speedKmh = 0.0f,
            isSpeedReliable = true,
            accuracyMeters = 6f,
            latitude = 37.7756,
            longitude = -122.4194,
            sampleTimestampMs = 6000L
        )
        assertNull("Detector must not re-trigger for the same braking incident while stopped", duplicateLowSpeed)
    }

    @Test
    fun `im safe cancels pending automatic sos and prevents sos dispatch`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        val viewModel = MainViewModel(app)
        viewModel.setEmergencyBrakingEnabled(true)
        viewModel.setEmergencyBrakingCountdownSeconds(20)

        viewModel.processBrakingTelemetrySample(
            speedKmh = 68.0f,
            isSpeedReliable = true,
            accuracyMeters = 5f,
            latitude = 37.7749,
            longitude = -122.4194,
            sampleTimestampMs = 10_000L
        )
        viewModel.processBrakingTelemetrySample(
            speedKmh = 25.0f,
            isSpeedReliable = true,
            accuracyMeters = 5f,
            latitude = 37.7751,
            longitude = -122.4194,
            sampleTimestampMs = 11_000L
        )
        viewModel.processBrakingTelemetrySample(
            speedKmh = 10.0f,
            isSpeedReliable = true,
            accuracyMeters = 5f,
            latitude = 37.7752,
            longitude = -122.4194,
            sampleTimestampMs = 12_000L
        )

        val activeAlert = viewModel.activeBrakingIncident.value
        assertNotNull("Emergency braking alert modal must become active", activeAlert)
        assertEquals("COUNTDOWN_ACTIVE", activeAlert!!.status)
        assertTrue(viewModel.brakingAlertRemainingSeconds.value > 0)

        viewModel.acknowledgeEmergencyBrakingSafe()
        assertNull("Active braking dialog must close immediately when I'M SAFE is tapped", viewModel.activeBrakingIncident.value)
        assertEquals(0, viewModel.brakingAlertRemainingSeconds.value)
        assertTrue(viewModel.lastSosDispatchStatus.value?.contains("User confirmed I'M SAFE") == true)

        val postSafeDispatch = viewModel.dispatchEmergencyBrakingSosSuspend(activeAlert.incidentId, "COUNTDOWN_EXPIRED")
        assertEquals("ACKNOWLEDGED_SAFE", postSafeDispatch.status)
    }

    @Test
    fun `emergency braking sos prevents duplicate dispatch handles missing contacts and labels stale location honestly`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        val db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        val staleIncident = EmergencyBrakingIncident(
            incidentId = "inc_stale_test_1",
            timestamp = 1_700_000_180_000L,
            preBrakingSpeedKmh = 74.5f,
            postBrakingSpeedKmh = 12.0f,
            speedDropKmh = 62.5f,
            peakDecelerationMps2 = 6.8f,
            accelerometerPeakG = 1.9f,
            latitude = 37.77490,
            longitude = -122.41940,
            locationAccuracyMeters = 14f,
            locationTimestamp = 1_700_000_000_000L,
            isLocationStale = true,
            status = "COUNTDOWN_ACTIVE"
        )
        val viewModel = MainViewModel(app)
        val staleMsg = viewModel.formatEmergencyBrakingSosMessage(staleIncident, "COUNTDOWN_EXPIRED")
        assertTrue("Stale location message must explicitly warn that location is stale", staleMsg.contains("Last known stale GPS fix"))
        assertFalse("Stale location message must never claim Current GPS fix", staleMsg.contains("Current GPS fix ("))
        assertTrue("Message must include maps link", staleMsg.contains("https://maps.google.com/?q=37.77490,-122.41940"))

        val incidentDao = db.emergencyBrakingIncidentDao()
        incidentDao.insertIncident(staleIncident)
        val loadedBefore = incidentDao.getIncidentById("inc_stale_test_1")
        assertNotNull(loadedBefore)
        assertEquals("COUNTDOWN_ACTIVE", loadedBefore!!.status)

        app.database.emergencyBrakingIncidentDao().insertIncident(staleIncident)
        val firstDispatch = viewModel.dispatchEmergencyBrakingSosSuspend("inc_stale_test_1", "COUNTDOWN_EXPIRED")
        assertEquals("NO_CONTACTS_CONFIGURED", firstDispatch.status)

        app.database.emergencyContactDao().insertContact(
            EmergencyContact(name = "Emergency Dispatch", phoneNumber = "5550199", relationship = "Emergency")
        )
        val freshIncident = staleIncident.copy(
            incidentId = "inc_fresh_test_2",
            isLocationStale = false,
            status = "COUNTDOWN_ACTIVE"
        )
        app.database.emergencyBrakingIncidentDao().insertIncident(freshIncident)

        val dispatch1 = viewModel.dispatchEmergencyBrakingSosSuspend("inc_fresh_test_2", "SEND_SOS_NOW")
        assertTrue(
            "Dispatch must result in SMS_SUBMISSION_ATTEMPTED or SMS_COMPOSER_OPENED",
            dispatch1.status == "SMS_SUBMISSION_ATTEMPTED" || dispatch1.status == "SMS_COMPOSER_OPENED"
        )
        val firstDispatchedAt = dispatch1.sosDispatchedAt
        assertNotNull(firstDispatchedAt)

        val dispatch2 = viewModel.dispatchEmergencyBrakingSosSuspend("inc_fresh_test_2", "COUNTDOWN_EXPIRED")
        assertEquals(dispatch1.status, dispatch2.status)
        assertEquals("Duplicate dispatch must preserve original sosDispatchedAt timestamp", firstDispatchedAt, dispatch2.sosDispatchedAt)

        val allSavedIncidents = app.database.emergencyBrakingIncidentDao().getAllIncidents().first()
        assertTrue(allSavedIncidents.any { it.incidentId == "inc_fresh_test_2" })
        db.close()
    }

    @Test
    fun `off-route alert does not trigger before journey starts or when no valid route or in gps-only mode or on stationary duplicate ticks`() {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        val viewModel = MainViewModel(app)

        val route = listOf(
            GeoPoint(37.7749, -122.4200),
            GeoPoint(37.7749, -122.4100)
        )

        viewModel.applyActiveRoutePoints(route)
        for (i in 1..5) {
            viewModel.evaluateLocationForDeviation(
                buildFix(37.7800, -122.4150, i * 1000L, accuracyMeters = 8f),
                i * 1000L
            )
        }
        assertFalse("Must never trigger before journey starts", viewModel.showDeviationWarning.value)
        assertEquals(0, viewModel.getDeviationAlertCount())

        viewModel.applyActiveRoutePoints(emptyList())
        viewModel.setLocationOnlyMode(true)
        viewModel.startJourney("GPS-Only Journey")
        for (i in 10..15) {
            viewModel.evaluateLocationForDeviation(
                buildFix(37.7800, -122.4150, i * 1000L, accuracyMeters = 8f),
                i * 1000L
            )
        }
        assertFalse("Must never trigger when no valid route exists or in GPS-only mode", viewModel.showDeviationWarning.value)
        assertEquals(0, viewModel.getDeviationAlertCount())
        viewModel.endJourneyManual()
        viewModel.setLocationOnlyMode(false)

        viewModel.applyActiveRoutePoints(route)
        viewModel.startJourney("Civic Center")

        viewModel.evaluateLocationForDeviation(buildFix(37.7765, -122.4150, 20_000L, accuracyMeters = 8f), 20_000L)
        assertEquals(1, viewModel.getConsecutiveOffRouteSamples())

        for (i in 21..30) {
            viewModel.evaluateLocationForDeviation(
                buildFix(37.7765, -122.4150, i * 1000L, accuracyMeters = 8f),
                i * 1000L
            )
        }
        assertEquals(
            "Stationary duplicate GPS ticks (< 1m movement) must not increment consecutive off-route samples",
            1,
            viewModel.getConsecutiveOffRouteSamples()
        )
        assertFalse("Stationary duplicate GPS ticks must not trigger off-route alert", viewModel.showDeviationWarning.value)

        viewModel.evaluateLocationForDeviation(buildFix(37.7767, -122.4148, 31_000L, accuracyMeters = 8f), 31_000L)
        viewModel.evaluateLocationForDeviation(buildFix(37.7769, -122.4146, 32_000L, accuracyMeters = 8f), 32_000L)
        assertTrue(viewModel.showDeviationWarning.value)
        assertEquals(1, viewModel.getDeviationAlertCount())

        viewModel.respondToDeviationPrompt(isSafe = false)
        viewModel.respondToDeviationPrompt(isSafe = false)
        assertEquals(
            "Duplicate SOS dispatch for the same off-route incident must be prevented",
            1,
            viewModel.getDeviationSosDispatchCount()
        )
        viewModel.endJourneyManual()
    }

    @Test
    fun `osm map renders blue route polyline start destination markers and updates live gps navigation marker`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val mapView = MapView(context)

        val startPoint = GeoPoint(37.7749, -122.4194)
        val midPoint = GeoPoint(37.7775, -122.4140)
        val destPoint = GeoPoint(37.7810, -122.4090)
        val routePoints = listOf(startPoint, midPoint, destPoint)
        val gpsFix1 = buildFix(37.7752, -122.4188, 1000L, accuracyMeters = 6f)

        populateOsmMapOverlays(
            context = context,
            mapView = mapView,
            location = gpsFix1,
            originGeoPoint = startPoint,
            destinationGeoPoint = destPoint,
            routePoints = routePoints,
            destinationName = "Ferry Building",
            navigationBearingDegrees = 62.5f,
            isBearingAvailable = true
        )

        val polylines = mapView.overlays.filterIsInstance<Polyline>()
        val markers = mapView.overlays.filterIsInstance<Marker>()

        assertTrue("Map must contain blue route polyline overlays", polylines.size >= 2)
        val mainRouteLine = polylines.find { it.id == OsmNavigationMarkerFactory.ROUTE_MAIN_ID }
        assertNotNull("Main blue route polyline must exist", mainRouteLine)
        assertEquals(
            "Main route polyline must use Google Maps-style blue (#2563EB)",
            android.graphics.Color.parseColor(OsmNavigationMarkerFactory.ROUTE_BLUE_COLOR_HEX),
            mainRouteLine!!.outlinePaint.color
        )
        assertEquals(3, mainRouteLine.actualPoints.size)

        val startMarker = markers.find { it.id == OsmNavigationMarkerFactory.START_MARKER_ID }
        val destMarker = markers.find { it.id == OsmNavigationMarkerFactory.DESTINATION_MARKER_ID }
        val gpsMarker = markers.find { it.id == OsmNavigationMarkerFactory.GPS_MARKER_ID }

        assertNotNull("Start marker must be displayed on map", startMarker)
        assertNotNull("Destination marker must be displayed on map", destMarker)
        assertNotNull("Current GPS navigation marker must be displayed on map", gpsMarker)
        assertEquals(startPoint.latitude, startMarker!!.position.latitude, 0.0001)
        assertEquals(destPoint.latitude, destMarker!!.position.latitude, 0.0001)
        assertEquals(gpsFix1.latitude, gpsMarker!!.position.latitude, 0.0001)

        val gpsFix2 = buildFix(37.7775, -122.4140, 2000L, accuracyMeters = 6f)
        populateOsmMapOverlays(
            context = context,
            mapView = mapView,
            location = gpsFix2,
            originGeoPoint = startPoint,
            destinationGeoPoint = destPoint,
            routePoints = routePoints,
            destinationName = "Ferry Building",
            navigationBearingDegrees = null,
            isBearingAvailable = false
        )

        val updatedPolylines = mapView.overlays.filterIsInstance<Polyline>()
        val updatedGpsMarker = mapView.overlays.filterIsInstance<Marker>().find { it.id == OsmNavigationMarkerFactory.GPS_MARKER_ID }
        assertTrue("Blue route polyline must remain visible throughout active journey", updatedPolylines.any { it.id == OsmNavigationMarkerFactory.ROUTE_MAIN_ID })
        assertNotNull(updatedGpsMarker)
        assertEquals(gpsFix2.latitude, updatedGpsMarker!!.position.latitude, 0.0001)
        assertEquals(gpsFix2.longitude, updatedGpsMarker.position.longitude, 0.0001)
        assertEquals("When bearing is unavailable, marker rotation must stay 0f", 0f, updatedGpsMarker.rotation, 0.01f)
    }

    @Test
    fun `navigation bearing Remaining road distance and camera recenter work with real gps measurements`() {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        val viewModel = MainViewModel(app)

        val route = listOf(
            GeoPoint(37.7749, -122.4200),
            GeoPoint(37.7749, -122.4150),
            GeoPoint(37.7749, -122.4100)
        )
        viewModel.applyActiveRoutePoints(route)
        viewModel.startJourney("Civic Center")

        val inaccurateLoc = Location("gps").apply {
            latitude = 37.7749
            longitude = -122.4200
            accuracy = 65f
            speed = 4f
            bearing = 90f
            time = 1000L
        }
        viewModel.updateGpsNavigationFix(inaccurateLoc, 1000L)
        assertFalse("Inaccurate GPS fix (> 40m) must not report valid bearing", viewModel.isBearingAvailable.value)
        assertNull(viewModel.navigationBearingDegrees.value)
        assertTrue(viewModel.bearingStatusText.value.contains("Bearing unavailable"))

        val locStart = Location("gps").apply {
            latitude = 37.7749
            longitude = -122.4200
            accuracy = 6f
            speed = 3.5f
            bearing = 90f
            time = 2000L
        }
        viewModel.updateGpsNavigationFix(locStart, 2000L)
        assertTrue("Accurate moving GPS fix must report valid bearing", viewModel.isBearingAvailable.value)
        assertEquals(90f, viewModel.navigationBearingDegrees.value ?: 0f, 1.0f)

        val remainingAtStart = viewModel.remainingRoadDistanceKm.value
        assertNotNull("Remaining road distance must be calculated when on route", remainingAtStart)

        val locMid = Location("gps").apply {
            latitude = 37.7749
            longitude = -122.4150
            accuracy = 6f
            speed = 3.5f
            time = 5000L
        }
        viewModel.updateGpsNavigationFix(locMid, 5000L)
        val remainingAtMid = viewModel.remainingRoadDistanceKm.value
        assertNotNull(remainingAtMid)
        assertTrue(
            "Remaining road distance must decrease as user progresses toward destination ($remainingAtMid < $remainingAtStart)",
            remainingAtMid!! < remainingAtStart!!
        )

        assertTrue(viewModel.isMapFollowModeEnabled.value)
        viewModel.onUserManualMapInteraction()
        assertFalse("Manual map drag must pause camera follow mode", viewModel.isMapFollowModeEnabled.value)

        val didRecenter = viewModel.recenterCameraOnCurrentLocation()
        assertTrue(didRecenter)
        assertTrue("Recenter button must re-enable camera follow mode", viewModel.isMapFollowModeEnabled.value)
        val recenteredPoint = viewModel.cameraCenterTarget.value
        assertNotNull(recenteredPoint)
        assertEquals(37.7749, recenteredPoint!!.latitude, 0.0001)
        assertEquals(-122.4150, recenteredPoint.longitude, 0.0001)

        viewModel.endJourneyManual()
    }

    // =========================================================================
    // REQUIRED ROUTING TESTS (1 - 10)
    // =========================================================================

    @Test
    fun `routing test 1 2 8 - walking and driving endpoint candidates use dedicated profiles and walking fallback never switches to driving`() {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        val viewModel = MainViewModel(app)
        val arakkonam = GeoPoint(13.0839, 79.6702)
        val chennai = GeoPoint(13.0827, 80.2707)

        // 1. Walking mode calls the dedicated walking endpoint/profile
        val walkingCandidates = viewModel.buildOsrmEndpointCandidates("foot", arakkonam, chennai)
        assertTrue("Walking mode must produce at least one walking endpoint candidate", walkingCandidates.isNotEmpty())
        for (cand in walkingCandidates) {
            assertEquals("routed-foot / foot", cand.profileUsed)
            assertTrue(
                "Walking URL must use routing.openstreetmap.de/routed-foot/route/v1/foot/",
                cand.url.startsWith("https://routing.openstreetmap.de/routed-foot/route/v1/foot/")
            )
            assertFalse(
                "Walking mode must NEVER use car-only router.project-osrm.org",
                cand.url.contains("router.project-osrm.org")
            )
            assertFalse(
                "Walking fallback must NEVER switch to driving or routed-car",
                cand.url.contains("driving") || cand.url.contains("routed-car")
            )
        }

        // 2. Driving mode calls the dedicated driving endpoint/profile with driving-only fallback
        val drivingCandidates = viewModel.buildOsrmEndpointCandidates("driving", arakkonam, chennai)
        assertEquals(2, drivingCandidates.size)
        assertEquals("https://routing.openstreetmap.de/routed-car/route/v1/driving/79.6702,13.0839;80.2707,13.0827?overview=full&geometries=geojson&steps=true", drivingCandidates[0].url)
        assertEquals("routed-car / driving", drivingCandidates[0].profileUsed)
        assertEquals("https://router.project-osrm.org/route/v1/driving/79.6702,13.0839;80.2707,13.0827?overview=full&geometries=geojson&steps=true", drivingCandidates[1].url)
        assertEquals("osrm-car / driving", drivingCandidates[1].profileUsed)
    }

    @Test
    fun `routing test 3 4 5 - walking rejects car speed response 84_38km in 78min while accepting valid walking and driving responses`() {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        val viewModel = MainViewModel(app)

        // Polyline "_p~iF~ps|U_ulLnnqC_mqNvxq`@" decodes to (38.5, -120.2) .. (43.252, -126.453)
        val start = GeoPoint(38.5, -120.2)
        val end = GeoPoint(43.252, -126.453)

        // Test 3: Walking mode rejects a car-speed response: 84.38 km (84,380m) in 78 minutes (4,680s) -> 64.91 km/h!
        val carSpeedResponseForWalking = OsrmResult(
            code = "Ok",
            routes = listOf(
                OsrmRoute(
                    geometry = "_p~iF~ps|U_ulLnnqC_mqNvxq`@",
                    distance = 84_380.0,
                    duration = 4_680.0, // 78 minutes = 64.91 km/h (physically implausible for walking)
                    legs = emptyList()
                )
            )
        )
        val rejectedWalkValidation = viewModel.validateAndApplyOsrmRoute(
            response = carSpeedResponseForWalking,
            start = start,
            end = end,
            requestedTravelMode = "foot",
            providerName = "OSM Germany Foot Router (routed-foot)",
            profileUsed = "routed-foot / foot",
            httpStatusCode = 200
        )
        assertTrue("Route geometry and road distance are valid", rejectedWalkValidation.isGeometryAndDistanceValid)
        assertFalse("78-minute ETA for 84.38 km walk (~64.9 km/h) MUST fail walking ETA validation", rejectedWalkValidation.isEtaValid)
        assertEquals(64.91, rejectedWalkValidation.impliedSpeedKmh ?: 0.0, 0.1)
        assertEquals("Walking ETA unavailable — routing response failed validation.", viewModel.routeEta.value)
        assertEquals("84.38 km", viewModel.routeDistance.value)
        assertFalse(viewModel.isRouteEtaValid.value)
        assertEquals("OSM Germany Foot Router (routed-foot)", viewModel.routingProviderName.value)
        assertEquals("routed-foot / foot", viewModel.routingProfileUsed.value)

        // Test 4: Valid walking response (e.g., 4.50 km in 54 minutes = 3240s -> 5.0 km/h) is accepted and displayed
        val validWalkingOsrm = OsrmResult(
            code = "Ok",
            routes = listOf(
                OsrmRoute(
                    geometry = "_p~iF~ps|U_ulLnnqC_mqNvxq`@",
                    distance = 4_500.0,
                    duration = 3_240.0, // 54 mins = 5.0 km/h
                    legs = emptyList()
                )
            )
        )
        val validWalkResult = viewModel.validateAndApplyOsrmRoute(
            response = validWalkingOsrm,
            start = start,
            end = end,
            requestedTravelMode = "foot",
            providerName = "OSM Germany Foot Router (routed-foot)",
            profileUsed = "routed-foot / foot",
            httpStatusCode = 200
        )
        assertTrue(validWalkResult.isGeometryAndDistanceValid)
        assertTrue(validWalkResult.isEtaValid)
        assertEquals(5.0, validWalkResult.impliedSpeedKmh ?: 0.0, 0.1)
        assertEquals("4.50 km", viewModel.routeDistance.value)
        assertEquals("54 mins", viewModel.routeEta.value)
        assertTrue(viewModel.isRouteEtaValid.value)

        // Test 5: Valid driving response (84.38 km in 78 minutes -> 64.91 km/h) is accepted and displayed in driving mode
        val validDriveResult = viewModel.validateAndApplyOsrmRoute(
            response = carSpeedResponseForWalking,
            start = start,
            end = end,
            requestedTravelMode = "driving",
            providerName = "OSM Germany Car Router (routed-car)",
            profileUsed = "routed-car / driving",
            httpStatusCode = 200
        )
        assertTrue(validDriveResult.isGeometryAndDistanceValid)
        assertTrue(validDriveResult.isEtaValid)
        assertEquals("84.38 km", viewModel.routeDistance.value)
        assertEquals("78 mins", viewModel.routeEta.value)
        assertTrue(viewModel.isRouteEtaValid.value)
    }

    @Test
    fun `routing test 6 7 9 - invalid geometry non-positive distance or duration and mismatched origin destination are rejected`() {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        val viewModel = MainViewModel(app)
        val start = GeoPoint(38.5, -120.2)
        val end = GeoPoint(43.252, -126.453)

        // Test 6: Empty or single-point geometry is rejected
        val emptyGeomResult = viewModel.validateAndApplyOsrmRoute(
            response = OsrmResult(
                code = "Ok",
                routes = listOf(OsrmRoute(geometry = "", distance = 1500.0, duration = 1200.0))
            ),
            start = start,
            end = end,
            requestedTravelMode = "foot",
            providerName = "OSM Germany Foot Router (routed-foot)",
            profileUsed = "routed-foot / foot"
        )
        assertFalse(emptyGeomResult.isGeometryAndDistanceValid)
        assertEquals("Route unavailable", viewModel.routeDistance.value)

        // Test 7A: Non-positive / non-finite distance is rejected
        val zeroDistanceResult = viewModel.validateAndApplyOsrmRoute(
            response = OsrmResult(
                code = "Ok",
                routes = listOf(OsrmRoute(geometry = "_p~iF~ps|U_ulLnnqC_mqNvxq`@", distance = 0.0, duration = 1200.0))
            ),
            start = start,
            end = end,
            requestedTravelMode = "foot",
            providerName = "OSM Germany Foot Router (routed-foot)",
            profileUsed = "routed-foot / foot"
        )
        assertFalse(zeroDistanceResult.isGeometryAndDistanceValid)

        // Test 7B: Non-positive / NaN duration rejects ETA while keeping valid road distance
        val zeroDurationResult = viewModel.validateAndApplyOsrmRoute(
            response = OsrmResult(
                code = "Ok",
                routes = listOf(OsrmRoute(geometry = "_p~iF~ps|U_ulLnnqC_mqNvxq`@", distance = 4500.0, duration = -10.0))
            ),
            start = start,
            end = end,
            requestedTravelMode = "foot",
            providerName = "OSM Germany Foot Router (routed-foot)",
            profileUsed = "routed-foot / foot"
        )
        assertTrue(zeroDurationResult.isGeometryAndDistanceValid)
        assertFalse(zeroDurationResult.isEtaValid)
        assertEquals("Walking ETA unavailable — routing response failed validation.", viewModel.routeEta.value)

        // Test 9: Origin/destination snapping check rejects route whose geometry is hundreds of km away from requested coordinates
        val wrongCoordsResult = viewModel.validateAndApplyOsrmRoute(
            response = OsrmResult(
                code = "Ok",
                routes = listOf(OsrmRoute(geometry = "_p~iF~ps|U_ulLnnqC_mqNvxq`@", distance = 4500.0, duration = 3240.0))
            ),
            start = GeoPoint(13.0839, 79.6702), // Arakkonam
            end = GeoPoint(13.0827, 80.2707),   // Chennai
            requestedTravelMode = "foot",
            providerName = "OSM Germany Foot Router (routed-foot)",
            profileUsed = "routed-foot / foot",
            enforceEndpointSnapCheck = true
        )
        assertFalse("Route geometry from California must be rejected when Arakkonam-to-Chennai was requested", wrongCoordsResult.isGeometryAndDistanceValid)
    }

    @Test
    fun `routing test 10 - arakkonam to chennai walking and driving routing validation`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        val viewModel = MainViewModel(app)

        // Real geocoded coordinates for Arakkonam (13.0839, 79.6702) and Chennai (13.0827, 80.2707)
        val arakkonam = GeoPoint(13.0839, 79.6702)
        val chennai = GeoPoint(13.0827, 80.2707)
        viewModel.selectOriginPlace("Arakkonam, Ranipet, Tamil Nadu, India", "13.0839", "79.6702")
        viewModel.selectDestinationPlace("Chennai, Tamil Nadu, India", "13.0827", "80.2707")

        val directDistKm = viewModel.directDistanceKm.value
        assertTrue("Arakkonam to Chennai direct distance should be ~65.1 km (was $directDistKm)", directDistKm in 60.0..70.0)

        val walkCandidate = viewModel.buildOsrmEndpointCandidates("foot", arakkonam, chennai).first()
        val driveCandidate = viewModel.buildOsrmEndpointCandidates("driving", arakkonam, chennai).first()

        assertEquals(
            "https://routing.openstreetmap.de/routed-foot/route/v1/foot/79.6702,13.0839;80.2707,13.0827?overview=full&geometries=geojson&steps=true",
            walkCandidate.url
        )
        assertEquals(
            "https://routing.openstreetmap.de/routed-car/route/v1/driving/79.6702,13.0839;80.2707,13.0827?overview=full&geometries=geojson&steps=true",
            driveCandidate.url
        )

        // Attempt live network verification against routing.openstreetmap.de if network is reachable in test container
        try {
            val walkResp = OsmRetrofitClient.osrmService.getRouteOsrmResponse(walkCandidate.url)
            val walkBody = walkResp.body()
            if (walkResp.isSuccessful && walkBody != null && !walkBody.routes.isNullOrEmpty()) {
                val r = walkBody.routes.first()
                val impliedSpeed = (r.distance / r.duration) * 3.6
                println("LIVE ARAKKONAM->CHENNAI WALK RESPONSE: HTTP=${walkResp.code()} distance=${r.distance}m duration=${r.duration}s impliedSpeed=${"%.2f".format(impliedSpeed)} km/h")
                val validation = viewModel.validateAndApplyOsrmRoute(
                    response = walkBody,
                    start = arakkonam,
                    end = chennai,
                    requestedTravelMode = "foot",
                    providerName = walkCandidate.providerName,
                    profileUsed = walkCandidate.profileUsed,
                    httpStatusCode = walkResp.code()
                )
                println("LIVE ARAKKONAM->CHENNAI WALK VALIDATION: geomValid=${validation.isGeometryAndDistanceValid} etaValid=${validation.isEtaValid} displayedEta=${viewModel.routeEta.value} displayedDist=${viewModel.routeDistance.value} reason=${validation.errorMessage}")
                assertTrue(validation.isGeometryAndDistanceValid)
                if (impliedSpeed in 1.0..9.5) {
                    assertTrue(validation.isEtaValid)
                } else {
                    assertFalse(validation.isEtaValid)
                    assertEquals("Walking ETA unavailable — routing response failed validation.", viewModel.routeEta.value)
                }
            }

            val driveResp = OsmRetrofitClient.osrmService.getRouteOsrmResponse(driveCandidate.url)
            val driveBody = driveResp.body()
            if (driveResp.isSuccessful && driveBody != null && !driveBody.routes.isNullOrEmpty()) {
                val r = driveBody.routes.first()
                val impliedSpeed = (r.distance / r.duration) * 3.6
                println("LIVE ARAKKONAM->CHENNAI DRIVE RESPONSE: HTTP=${driveResp.code()} distance=${r.distance}m duration=${r.duration}s impliedSpeed=${"%.2f".format(impliedSpeed)} km/h")
                val validation = viewModel.validateAndApplyOsrmRoute(
                    response = driveBody,
                    start = arakkonam,
                    end = chennai,
                    requestedTravelMode = "driving",
                    providerName = driveCandidate.providerName,
                    profileUsed = driveCandidate.profileUsed,
                    httpStatusCode = driveResp.code()
                )
                println("LIVE ARAKKONAM->CHENNAI DRIVE VALIDATION: geomValid=${validation.isGeometryAndDistanceValid} etaValid=${validation.isEtaValid} displayedEta=${viewModel.routeEta.value} displayedDist=${viewModel.routeDistance.value}")
                assertTrue(validation.isGeometryAndDistanceValid)
                assertTrue(validation.isEtaValid)
            }
        } catch (e: Exception) {
            println("Live network routing call skipped/offline in unit test container: ${e.message}")
        }
    }

    // =========================================================================
    // REQUIRED STATIONARY SAFETY CHECK TESTS (11 - 19)
    // =========================================================================

    @Test
    fun `stationary test 11 12 13 - stationary safety check is disabled by default and never triggers during normal navigation`() {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        app.getSharedPreferences("shadowshield_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        val viewModel = MainViewModel(app)

        // Test 11: Disabled by default
        assertFalse("Stationary Safety Check must be disabled by default", viewModel.stationarySafetyCheckEnabled.value)
        assertEquals(StationarySafetyState.DISABLED, viewModel.stationarySafetyState.value)
        assertFalse(viewModel.showMovementPrompt.value)

        // Test 12: Even if user starts a journey and remains completely stationary for 10 minutes, no alert appears when disabled
        viewModel.startJourney("Chennai Central")
        for (sec in 1..600 step 5) {
            val tMs = sec * 1000L
            val fix = buildFix(13.0839, 79.6702, tMs, accuracyMeters = 6f, speedMps = 0f)
            viewModel.updateGpsNavigationFix(fix, tMs)
            assertFalse("No Movement Detected dialog must NEVER appear when Stationary Safety Check is disabled", viewModel.showMovementPrompt.value)
        }
        assertEquals(0, viewModel.getStationaryAlertCount())

        // Test 13: Normal navigation with moving GPS fixes never triggers "No Movement Detected" even when enabled
        viewModel.setStationarySafetyCheckEnabled(true)
        viewModel.setStationaryThresholdSeconds(120)
        for (step in 1..40) {
            val tMs = (700 + step * 5) * 1000L
            val fix = buildFix(13.0839 + step * 0.0002, 79.6702 + step * 0.0002, tMs, accuracyMeters = 6f, speedMps = 1.4f)
            viewModel.updateGpsNavigationFix(fix, tMs)
            assertFalse(viewModel.showMovementPrompt.value)
        }
        assertEquals(0, viewModel.getStationaryAlertCount())
        viewModel.endJourneyManual()
    }

    @Test
    fun `stationary test 14 15 - inaccurate or stale gps fixes and duplicate callbacks before threshold do not trigger stationary alert`() {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        val viewModel = MainViewModel(app)
        viewModel.setStationarySafetyCheckEnabled(true)
        viewModel.setStationaryThresholdSeconds(120)
        viewModel.startJourney("Chennai Central")

        // Test 14A: Inaccurate GPS fixes (> 40m accuracy) for 300 seconds must not trigger
        for (sec in 1..300 step 10) {
            val tMs = sec * 1000L
            val poorFix = buildFix(13.0839, 79.6702, tMs, accuracyMeters = 65f, speedMps = 0f)
            viewModel.evaluateLocationForStationarySafety(poorFix, 0f, tMs)
            assertFalse(viewModel.showMovementPrompt.value)
        }

        // Test 14B: Stale GPS fixes (location timestamp > 30s older than evaluation clock) must not trigger
        for (sec in 400..700 step 10) {
            val nowMs = sec * 1000L
            val staleFix = buildFix(13.0839, 79.6702, nowMs - 45_000L, accuracyMeters = 6f, speedMps = 0f)
            viewModel.evaluateLocationForStationarySafety(staleFix, 0f, nowMs)
            assertFalse(viewModel.showMovementPrompt.value)
        }

        // Test 15: Duplicate GPS callbacks before the 120-second threshold duration do not trigger
        val anchorTime = 1_000_000L
        for (offsetSec in 0..90 step 5) {
            val tMs = anchorTime + offsetSec * 1000L
            val fix = buildFix(13.0839, 79.6702, tMs, accuracyMeters = 6f, speedMps = 0f)
            viewModel.evaluateLocationForStationarySafety(fix, 0f, tMs)
            assertFalse("Must not trigger at ${offsetSec}s before 120s threshold", viewModel.showMovementPrompt.value)
        }
        assertEquals(0, viewModel.getStationaryAlertCount())
        viewModel.endJourneyManual()
    }

    @Test
    fun `stationary test 16 17 18 19 - enabled stationary safety check triggers once per incident supports im safe and resets on movement`() {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        val viewModel = MainViewModel(app)
        viewModel.setStationarySafetyCheckEnabled(true)
        viewModel.setStationaryThresholdSeconds(120)
        viewModel.setStationaryCountdownSeconds(20)
        viewModel.startJourney("Chennai Central")

        val baseMs = 2_000_000L
        // Sample 1 at t=0s -> enters CANDIDATE
        viewModel.evaluateLocationForStationarySafety(buildFix(13.0839, 79.6702, baseMs, 6f, 0f), 0f, baseMs)
        assertEquals(StationarySafetyState.CANDIDATE, viewModel.stationarySafetyState.value)
        assertFalse(viewModel.showMovementPrompt.value)

        // Samples 2, 3, 4 at t=40s, 80s, 125s -> reaches >= 4 consecutive samples & >= 120s duration -> triggers ONCE
        viewModel.evaluateLocationForStationarySafety(buildFix(13.0839, 79.6702, baseMs + 40_000L, 6f, 0f), 0f, baseMs + 40_000L)
        viewModel.evaluateLocationForStationarySafety(buildFix(13.0839, 79.6702, baseMs + 80_000L, 6f, 0f), 0f, baseMs + 80_000L)
        assertFalse(viewModel.showMovementPrompt.value)

        viewModel.evaluateLocationForStationarySafety(buildFix(13.0839, 79.6702, baseMs + 125_000L, 6f, 0f), 0f, baseMs + 125_000L)
        assertTrue("Valid stationary condition must trigger alert when enabled", viewModel.showMovementPrompt.value)
        assertEquals(StationarySafetyState.ALERT_ACTIVE, viewModel.stationarySafetyState.value)
        assertEquals(1, viewModel.getStationaryAlertCount())
        val firstIncidentId = viewModel.stationaryIncidentId.value
        assertNotNull(firstIncidentId)

        // Test 17: Continuous stationary updates every second do NOT reopen or increment the alert count
        for (extraSec in 126..140) {
            val tMs = baseMs + extraSec * 1000L
            viewModel.evaluateLocationForStationarySafety(buildFix(13.0839, 79.6702, tMs, 6f, 0f), 0f, tMs)
        }
        assertEquals("Alert must trigger at most once per stationary incident", 1, viewModel.getStationaryAlertCount())
        assertEquals(firstIncidentId, viewModel.stationaryIncidentId.value)

        // Test 18: "I'M SAFE" cancels pending SOS and prevents re-triggering for the same stationary incident
        viewModel.acknowledgeStationarySafe()
        assertFalse("Dialog must close immediately on I'M SAFE", viewModel.showMovementPrompt.value)
        assertEquals(StationarySafetyState.ACKNOWLEDGED, viewModel.stationarySafetyState.value)
        assertEquals(0, viewModel.getStationarySosDispatchCount())

        // Remaining stationary at the same spot after I'M SAFE must NOT re-trigger the alert
        for (extraSec in 150..350 step 10) {
            val tMs = baseMs + extraSec * 1000L
            viewModel.evaluateLocationForStationarySafety(buildFix(13.0839, 79.6702, tMs, 6f, 0f), 0f, tMs)
            assertFalse("Same stationary incident must never re-open after I'M SAFE", viewModel.showMovementPrompt.value)
        }
        assertEquals(1, viewModel.getStationaryAlertCount())

        // Test 19: Real movement (>= 2 consecutive samples > 15m away from anchor) resets the stationary incident cleanly back to MONITORING
        val movedMs1 = baseMs + 400_000L
        val movedFix1 = buildFix(13.0850, 79.6715, movedMs1, accuracyMeters = 6f, speedMps = 1.5f) // ~185m away
        viewModel.evaluateLocationForStationarySafety(movedFix1, 5.4f, movedMs1)
        val movedMs2 = baseMs + 405_000L
        val movedFix2 = buildFix(13.0855, 79.6720, movedMs2, accuracyMeters = 6f, speedMps = 1.5f) // ~250m away
        viewModel.evaluateLocationForStationarySafety(movedFix2, 5.4f, movedMs2)
        assertEquals(StationarySafetyState.MONITORING, viewModel.stationarySafetyState.value)
        assertNull(viewModel.stationaryIncidentId.value)

        viewModel.endJourneyManual()
    }

    // =========================================================================
    // REQUIRED UI / NAVIGATION-FIRST LAYOUT TESTS (20 - 25)
    // =========================================================================

    @Test
    fun `ui layout tests 20 to 25 - navigation-first safe walk screen collapses form on start keeps map dominant and restores on end`() {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        val viewModel = MainViewModel(app)

        // Prepare a valid route so "Start Journey" is enabled
        val route = listOf(
            GeoPoint(13.0839, 79.6702),
            GeoPoint(13.0835, 79.9500),
            GeoPoint(13.0827, 80.2707)
        )
        viewModel.selectOriginPlace("Arakkonam", "13.0839", "79.6702")
        viewModel.selectDestinationPlace("Chennai", "13.0827", "80.2707")
        viewModel.applyActiveRoutePoints(route)
        viewModel.updateGpsNavigationFix(buildFix(13.0839, 79.6702, 1000L, accuracyMeters = 6f, speedMps = 1.4f), 1000L)

        composeTestRule.setContent {
            val navController = rememberNavController()
            SafeRouteScreen(navController = navController, mainViewModel = viewModel)
        }
        composeTestRule.waitForIdle()

        // Test 20: Before journey start, From/To controls, mode chips, Get Route button, Stationary Safety Check toggle, and route diagnostics are visible
        composeTestRule.onNodeWithTag("route_selection_form_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("origin_search_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("destination_search_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("travel_mode_walk_chip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("travel_mode_drive_chip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("get_route_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("stationary_safety_check_toggle").assertIsDisplayed()
        composeTestRule.onNodeWithTag("route_diagnostics_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("osm_map_view").assertIsDisplayed()

        // Test 21: Starting a journey automatically collapses the From/To search panel and collapses the bottom sheet
        composeTestRule.onNodeWithTag("journey_toggle_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(viewModel.isJourneyActive.value)

        composeTestRule.onNodeWithTag("collapsed_navigation_header").assertIsDisplayed()
        composeTestRule.onNodeWithTag("edit_route_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("route_selection_form_panel").assertDoesNotExist()

        // Test 22 & 23: Map remains visible and dominant during active navigation, and collapsed bottom summary is shown
        composeTestRule.onNodeWithTag("osm_map_view").assertIsDisplayed()
        composeTestRule.onNodeWithTag("collapsed_bottom_summary").assertIsDisplayed()
        assertTrue("Active route points must remain populated during navigation", viewModel.routePoints.value.size >= 2)
        assertNotNull("Current GPS location must remain active during navigation", viewModel.currentLocation.value)

        // Test 24: Compact floating speed indicator and essential controls (SOS, End Journey, Recenter, Edit Route) remain accessible
        composeTestRule.onNodeWithTag("compact_speed_indicator").assertIsDisplayed()
        composeTestRule.onNodeWithTag("safe_walk_sos_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("journey_toggle_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("recenter_map_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("edit_route_button").assertIsDisplayed()

        // Tapping "Edit Route" expands the From/To panel on demand during navigation
        composeTestRule.onNodeWithTag("edit_route_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("route_selection_form_panel").assertIsDisplayed()

        // Tapping "Done" collapses it back
        composeTestRule.onNodeWithTag("collapse_route_form_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("route_selection_form_panel").assertDoesNotExist()

        // Test 25: Ending a journey restores normal non-navigation state (expanded From/To form and expanded bottom sheet)
        composeTestRule.onNodeWithTag("journey_toggle_button").performClick()
        composeTestRule.waitForIdle()
        assertFalse(viewModel.isJourneyActive.value)
        composeTestRule.onNodeWithTag("route_selection_form_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("speedometer_panel").assertIsDisplayed()
    }

    // =========================================================================
    // FEATURE 1 & FEATURE 2 VERIFICATION TESTS (ITEMS 1 TO 12)
    // =========================================================================

    @Test
    fun `feature 1 tests 1 to 5 and 12 - live blue gps navigation arrow position movement interpolation rotation stationary hold and recenter`() {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        val viewModel = MainViewModel(app)
        val mapView = MapView(app)

        val originPt = GeoPoint(13.0800, 80.2700)
        val destPt = GeoPoint(13.0900, 80.2800)
        val routePts = listOf(originPt, GeoPoint(13.0850, 80.2750), destPt)

        // Checklist 1: Blue arrow appears at real GPS location (distinct from starting location)
        val gpsFix1 = buildFix(13.0820, 80.2720, 10_000L, accuracyMeters = 6f, speedMps = 2.0f, bearingDeg = 45f)
        viewModel.updateGpsNavigationFix(gpsFix1, 10_000L)

        populateOsmMapOverlays(
            context = app,
            mapView = mapView,
            location = viewModel.currentLocation.value,
            originGeoPoint = originPt,
            destinationGeoPoint = destPt,
            routePoints = routePts,
            destinationName = "Marina Beach",
            navigationBearingDegrees = viewModel.navigationBearingDegrees.value,
            isBearingAvailable = viewModel.isBearingAvailable.value
        )

        val markers = mapView.overlays.filterIsInstance<Marker>()
        val polylines = mapView.overlays.filterIsInstance<Polyline>()
        val gpsArrowMarker = markers.first { it.id == OsmNavigationMarkerFactory.GPS_MARKER_ID }
        val startMarker = markers.first { it.id == OsmNavigationMarkerFactory.START_MARKER_ID }
        val destMarker = markers.first { it.id == OsmNavigationMarkerFactory.DESTINATION_MARKER_ID }

        assertEquals(13.0820, gpsArrowMarker.position.latitude, 0.0001)
        assertEquals(80.2720, gpsArrowMarker.position.longitude, 0.0001)
        assertNotEquals("GPS arrow must represent live GPS, not origin marker", startMarker.position, gpsArrowMarker.position)
        assertEquals("OSMDroid clockwise 45° bearing maps to -45° rotation", -45f, gpsArrowMarker.rotation, 0.1f)
        assertNotNull(gpsArrowMarker.icon)

        // Checklist 12: Existing route polyline, start marker, and destination marker remain intact
        assertEquals(2, polylines.size)
        assertEquals(originPt.latitude, startMarker.position.latitude, 0.0001)
        assertEquals(destPt.latitude, destMarker.position.latitude, 0.0001)

        // Checklist 2 & 3: Arrow moves when GPS location moves, rotates by calculated consecutive-fix bearing, and interpolates smoothly
        val gpsFix2 = buildFix(13.0820, 80.2735, 13_000L, accuracyMeters = 6f, speedMps = 2.5f, bearingDeg = null) // Eastward ~90°
        viewModel.updateGpsNavigationFix(gpsFix2, 13_000L)
        assertTrue(viewModel.isBearingAvailable.value)
        val calcBearing = viewModel.navigationBearingDegrees.value ?: 0f
        assertTrue("Eastward movement must compute ~90° bearing (was $calcBearing)", calcBearing in 85f..95f)

        // Smooth interpolation halfway (fraction = 0.5f) between fix 1 (45°) and fix 2 (~90°)
        val (midPoint, midBearing) = viewModel.getInterpolatedNavigationState(0.5f)
        assertNotNull(midPoint)
        assertNotNull(midBearing)
        assertEquals(13.0820, midPoint!!.latitude, 0.0001)
        assertEquals((80.2720 + 80.2735) / 2.0, midPoint.longitude, 0.0001)
        assertTrue("Interpolated bearing at 0.5 should be ~67.5° (was $midBearing)", midBearing!! in 65f..70f)

        val interpolatedMarker = interpolateOsmGpsMarker(
            mapView = mapView,
            fromPoint = GeoPoint(13.0820, 80.2720),
            toPoint = GeoPoint(13.0820, 80.2735),
            fromBearingDegrees = 45f,
            toBearingDegrees = calcBearing,
            isBearingAvailable = true,
            fraction = 0.5f
        )
        assertNotNull(interpolatedMarker)
        assertEquals((80.2720 + 80.2735) / 2.0, interpolatedMarker!!.position.longitude, 0.0001)
        assertTrue(interpolatedMarker.rotation in -70f..-65f)

        // Checklist 4: When user stops (stationary), arrow stays at latest valid location and holds last valid heading without random rotation
        val stationaryFix = buildFix(13.082005, 80.273505, 16_000L, accuracyMeters = 6f, speedMps = 0f, bearingDeg = null) // moved < 1m, speed 0
        viewModel.updateGpsNavigationFix(stationaryFix, 16_000L)
        assertTrue("Bearing must stay available using held heading when user stops", viewModel.isBearingAvailable.value)
        assertEquals("Heading must not rotate randomly when user stops", calcBearing, viewModel.navigationBearingDegrees.value ?: 0f, 0.1f)
        assertTrue(viewModel.bearingStatusText.value.contains("Held"))

        // Checklist 5: Map recenter restores follow mode on latest genuine GPS location
        viewModel.onUserManualMapInteraction()
        assertFalse(viewModel.isMapFollowModeEnabled.value)
        viewModel.recenterCameraOnCurrentLocation()
        assertTrue(viewModel.isMapFollowModeEnabled.value)
    }

    @Test
    fun `feature 2 tests 6 7 8 9 - voice navigation parses genuine osrm geojson steps converts maneuvers and announces once per stage through arrival`() {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        val viewModel = MainViewModel(app)
        val spokenLog = mutableListOf<String>()
        viewModel.voiceSpeechInterceptor = { text -> spokenLog.add(text) }

        // Checklist 6: Parse genuine OSRM response with geometries=geojson, overview=full, steps=true
        val osrmGeoJsonResponse = """
        {
          "code": "Ok",
          "routes": [
            {
              "geometry": {
                "type": "LineString",
                "coordinates": [
                  [80.2700, 13.0800],
                  [80.2700, 13.0820],
                  [80.2680, 13.0820],
                  [80.2680, 13.0840]
                ]
              },
              "distance": 660.0,
              "duration": 480.0,
              "legs": [
                {
                  "summary": "Anna Salai, Gandhi Road",
                  "distance": 660.0,
                  "duration": 480.0,
                  "steps": [
                    {
                      "distance": 222.0,
                      "duration": 160.0,
                      "name": "Anna Salai",
                      "geometry": {
                        "type": "LineString",
                        "coordinates": [[80.2700, 13.0800], [80.2700, 13.0820]]
                      },
                      "maneuver": {
                        "type": "depart",
                        "modifier": "straight",
                        "location": [80.2700, 13.0800]
                      }
                    },
                    {
                      "distance": 218.0,
                      "duration": 160.0,
                      "name": "Gandhi Road",
                      "geometry": {
                        "type": "LineString",
                        "coordinates": [[80.2700, 13.0820], [80.2680, 13.0820]]
                      },
                      "maneuver": {
                        "type": "turn",
                        "modifier": "left",
                        "location": [80.2700, 13.0820]
                      }
                    },
                    {
                      "distance": 220.0,
                      "duration": 160.0,
                      "name": "Beach Road",
                      "geometry": {
                        "type": "LineString",
                        "coordinates": [[80.2680, 13.0820], [80.2680, 13.0840]]
                      },
                      "maneuver": {
                        "type": "turn",
                        "modifier": "right",
                        "location": [80.2680, 13.0820]
                      }
                    },
                    {
                      "distance": 0.0,
                      "duration": 0.0,
                      "name": "Marina Destination",
                      "geometry": {
                        "type": "LineString",
                        "coordinates": [[80.2680, 13.0840], [80.2680, 13.0840]]
                      },
                      "maneuver": {
                        "type": "arrive",
                        "modifier": "straight",
                        "location": [80.2680, 13.0840]
                      }
                    }
                  ]
                }
              ]
            }
          ]
        }
        """.trimIndent()

        val parsedResult = OsmRetrofitClient.parseOsrmResultJson(osrmGeoJsonResponse)
        assertNotNull("GeoJSON OSRM response must deserialize cleanly", parsedResult)

        val start = GeoPoint(13.0800, 80.2700)
        val end = GeoPoint(13.0840, 80.2680)
        val validation = viewModel.validateAndApplyOsrmRoute(
            response = parsedResult!!,
            start = start,
            end = end,
            requestedTravelMode = "foot",
            providerName = "OSM Germany Foot Router (routed-foot)",
            profileUsed = "routed-foot / foot",
            httpStatusCode = 200
        )
        assertTrue(validation.isGeometryAndDistanceValid)
        assertTrue("Maneuver steps must be loaded from OSRM response", viewModel.hasManeuverSteps.value)
        assertEquals(4, viewModel.routePoints.value.size)

        // Checklist 7: Verify natural spoken conversion for Left, Right, Straight, Keep Left, Keep Right, Arrival
        val nav = TurnByTurnVoiceNavigator()
        assertEquals(
            "In 200 metres, turn left onto Gandhi Road.",
            nav.buildSpokenInstruction(
                nav.parseOsrmSteps(parsedResult.routes!!.first().legs)[1],
                ManeuverAnnouncementStage.ADVANCE,
                200.0
            )
        )
        assertEquals(
            "Turn right now onto Beach Road.",
            nav.buildSpokenInstruction(
                nav.parseOsrmSteps(parsedResult.routes!!.first().legs)[2],
                ManeuverAnnouncementStage.IMMEDIATE,
                15.0
            )
        )
        val keepLeftStep = TurnByTurnVoiceNavigator().parseOsrmSteps(
            listOf(
                OsrmLeg(
                    steps = listOf(
                        OsrmStep(
                            distance = 150.0,
                            name = "Park Avenue",
                            maneuver = OsrmManeuver(type = "fork", modifier = "slight left", location = listOf(80.27, 13.08))
                        ),
                        OsrmStep(
                            distance = 150.0,
                            name = "Ring Road",
                            maneuver = OsrmManeuver(type = "fork", modifier = "slight right", location = listOf(80.27, 13.081))
                        ),
                        OsrmStep(
                            distance = 150.0,
                            name = "Main Street",
                            maneuver = OsrmManeuver(type = "continue", modifier = "straight", location = listOf(80.27, 13.082))
                        )
                    )
                )
            )
        )
        assertEquals("Keep left onto Park Avenue.", nav.buildSpokenInstruction(keepLeftStep[0], ManeuverAnnouncementStage.IMMEDIATE, 10.0))
        assertEquals("Keep right onto Ring Road.", nav.buildSpokenInstruction(keepLeftStep[1], ManeuverAnnouncementStage.IMMEDIATE, 10.0))
        assertEquals("Continue straight onto Main Street.", nav.buildSpokenInstruction(keepLeftStep[2], ManeuverAnnouncementStage.IMMEDIATE, 10.0))

        // Checklist 8 & 9: Start journey -> announces start ONCE, then advance left turn ONCE, immediate left turn ONCE, advances to right turn, and announces arrival ONCE
        viewModel.startJourney("Marina Destination")
        assertEquals(1, spokenLog.size)
        assertTrue("Start announcement expected (was ${spokenLog.first()})", spokenLog.first().startsWith("Start your journey"))

        // User is 120m South of the left turn at (13.0820, 80.2700) -> ~13.08092, 80.2700 -> triggers ADVANCE for step 1 ("In 120 metres, turn left onto Gandhi Road.")
        val approachLeftFix1 = buildFix(13.08092, 80.2700, 20_000L, accuracyMeters = 6f, speedMps = 1.4f)
        viewModel.updateGpsNavigationFix(approachLeftFix1, 20_000L)
        assertEquals(2, spokenLog.size)
        assertTrue("Expected advance left turn instruction (was ${spokenLog.last()})", spokenLog.last().contains("turn left onto Gandhi Road"))

        // Duplicate GPS updates at ~115m and ~110m must NOT repeat the advance announcement
        viewModel.updateGpsNavigationFix(buildFix(13.08096, 80.2700, 22_000L, accuracyMeters = 6f, speedMps = 1.4f), 22_000L)
        viewModel.updateGpsNavigationFix(buildFix(13.08100, 80.2700, 24_000L, accuracyMeters = 6f, speedMps = 1.4f), 24_000L)
        assertEquals("Advance instruction must be spoken only once", 2, spokenLog.size)

        // User reaches 20m before the left turn at (13.0820, 80.2700) -> ~13.08182, 80.2700 -> triggers IMMEDIATE ("Turn left now onto Gandhi Road.")
        viewModel.updateGpsNavigationFix(buildFix(13.08182, 80.2700, 30_000L, accuracyMeters = 6f, speedMps = 1.4f), 30_000L)
        assertEquals(3, spokenLog.size)
        assertEquals("Turn left now onto Gandhi Road.", spokenLog.last())

        // Duplicate GPS update at 15m before the turn must NOT repeat the immediate announcement
        viewModel.updateGpsNavigationFix(buildFix(13.08186, 80.2700, 32_000L, accuracyMeters = 6f, speedMps = 1.4f), 32_000L)
        assertEquals("Immediate instruction must be spoken only once", 3, spokenLog.size)

        // User turns left and moves along Gandhi Road toward step 2 (right turn at 13.0820, 80.2680):
        // At (13.0820, 80.2690) user is ~108m before the right turn -> advances to step 2 and announces ADVANCE for right turn
        viewModel.updateGpsNavigationFix(buildFix(13.0820, 80.2690, 40_000L, accuracyMeters = 6f, speedMps = 1.4f), 40_000L)
        assertEquals(2, viewModel.activeManeuverStepIndex.value)
        assertEquals(4, spokenLog.size)
        assertTrue("Expected advance right turn instruction (was ${spokenLog.last()})", spokenLog.last().contains("turn right onto Beach Road"))

        // User approaches within 18m of the right turn at (13.0820, 80.26815) -> announces IMMEDIATE right turn
        viewModel.updateGpsNavigationFix(buildFix(13.0820, 80.26815, 48_000L, accuracyMeters = 6f, speedMps = 1.4f), 48_000L)
        assertEquals(5, spokenLog.size)
        assertEquals("Turn right now onto Beach Road.", spokenLog.last())

        // User reaches the destination within <= 30m tolerance at (13.0839, 80.2680) (~11m from 13.0840, 80.2680) -> announces arrival ONCE
        viewModel.updateGpsNavigationFix(buildFix(13.0839, 80.2680, 60_000L, accuracyMeters = 6f, speedMps = 1.0f), 60_000L)
        assertEquals(6, spokenLog.size)
        assertEquals("You have arrived at your destination.", spokenLog.last())

        // Subsequent GPS updates at destination must NOT repeat arrival announcement
        viewModel.updateGpsNavigationFix(buildFix(13.08395, 80.2680, 62_000L, accuracyMeters = 6f, speedMps = 0f), 62_000L)
        assertEquals("Arrival must be announced only once", 6, spokenLog.size)

        viewModel.endJourneyManual()
    }

    @Test
    fun `feature 2 tests 10 and 11 - voice on off mute unmute controls and graceful handling of inaccurate stale gps or missing maneuver steps`() {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        app.getSharedPreferences("shadowshield_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        val viewModel = MainViewModel(app)
        val spokenLog = mutableListOf<String>()
        viewModel.voiceSpeechInterceptor = { text -> spokenLog.add(text) }

        // Checklist 11A: When route has no maneuver steps from provider, report limitation honestly and never invent turns from polyline
        val routeWithoutSteps = OsrmResult(
            code = "Ok",
            routes = listOf(
                OsrmRoute(
                    geometry = "_p~iF~ps|U_ulLnnqC_mqNvxq`@",
                    distance = 4500.0,
                    duration = 3240.0,
                    legs = emptyList()
                )
            )
        )
        viewModel.validateAndApplyOsrmRoute(
            response = routeWithoutSteps,
            start = GeoPoint(38.5, -120.2),
            end = GeoPoint(43.252, -126.453),
            requestedTravelMode = "foot",
            providerName = "OSM Germany Foot Router (routed-foot)",
            profileUsed = "routed-foot / foot"
        )
        assertFalse(viewModel.hasManeuverSteps.value)
        assertTrue(viewModel.voiceGuidanceStatusText.value.contains("unavailable"))

        // Load a route WITH maneuver steps to test GPS quality gating & mute/unmute controls
        val routeWithSteps = OsrmResult(
            code = "Ok",
            routes = listOf(
                OsrmRoute(
                    geometry = """{"type":"LineString","coordinates":[[80.2700,13.0800],[80.2700,13.0820]]}""",
                    distance = 222.0,
                    duration = 160.0,
                    legs = listOf(
                        OsrmLeg(
                            steps = listOf(
                                OsrmStep(
                                    distance = 222.0,
                                    duration = 160.0,
                                    name = "Anna Salai",
                                    maneuver = OsrmManeuver(type = "depart", modifier = "straight", location = listOf(80.2700, 13.0800))
                                ),
                                OsrmStep(
                                    distance = 0.0,
                                    duration = 0.0,
                                    name = "Destination",
                                    maneuver = OsrmManeuver(type = "arrive", modifier = "straight", location = listOf(80.2700, 13.0820))
                                )
                            )
                        )
                    )
                )
            )
        )
        viewModel.validateAndApplyOsrmRoute(
            response = routeWithSteps,
            start = GeoPoint(13.0800, 80.2700),
            end = GeoPoint(13.0820, 80.2700),
            requestedTravelMode = "foot",
            providerName = "OSM Germany Foot Router (routed-foot)",
            profileUsed = "routed-foot / foot"
        )
        assertTrue(viewModel.hasManeuverSteps.value)

        // Checklist 10: Mute / Unmute and Enable / Disable controls
        viewModel.setVoiceMuted(true)
        assertTrue(viewModel.isVoiceMuted.value)
        viewModel.startJourney("Destination")
        assertTrue("No speech must be emitted while voice is muted", spokenLog.isEmpty())

        // Unmuting enables speech
        viewModel.toggleVoiceGuidanceMute()
        assertFalse(viewModel.isVoiceMuted.value)

        // Checklist 11B: Inaccurate GPS (> 40m) pauses voice guidance without inventing instructions
        val poorGpsFix = buildFix(13.08195, 80.2700, 10_000L, accuracyMeters = 75f, speedMps = 1.2f)
        viewModel.updateGpsNavigationFix(poorGpsFix, 10_000L)
        assertTrue("Poor GPS accuracy must pause voice announcements", spokenLog.isEmpty())
        assertTrue(viewModel.voiceGuidanceStatusText.value.contains("paused"))

        // Checklist 11C: Stale GPS (> 30s old) pauses voice guidance
        val staleGpsFix = buildFix(13.08195, 80.2700, 10_000L, accuracyMeters = 6f, speedMps = 1.2f)
        viewModel.updateGpsNavigationFix(staleGpsFix, 55_000L)
        assertTrue("Stale GPS fix must pause voice announcements", spokenLog.isEmpty())

        // Valid fresh GPS fix at destination now triggers speech cleanly
        val validArrivalFix = buildFix(13.08195, 80.2700, 60_000L, accuracyMeters = 6f, speedMps = 1.2f)
        viewModel.updateGpsNavigationFix(validArrivalFix, 60_000L)
        assertEquals(1, spokenLog.size)

        // UI Test for voice_guidance_toggle_button in SafeRouteScreen
        composeTestRule.setContent {
            val navController = rememberNavController()
            SafeRouteScreen(navController = navController, mainViewModel = viewModel)
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("voice_guidance_toggle_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("voice_guidance_toggle_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue("Tapping voice_guidance_toggle_button must mute voice guidance", viewModel.isVoiceMuted.value)

        viewModel.endJourneyManual()
    }

    @Test
    fun `live blue navigation arrow orientation sensor tests 1 to 8 - responsive left right 360 rotation walk and stop sync unreliable sensor hold map rotation and end journey unregister`() {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        val sensorManager = app.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val shadowSensorManager = org.robolectric.Shadows.shadowOf(sensorManager)
        val mockRotationVectorSensor = org.robolectric.shadows.ShadowSensor.newInstance(Sensor.TYPE_ROTATION_VECTOR)
        shadowSensorManager.addSensor(mockRotationVectorSensor)

        val viewModel = MainViewModel(app)
        val mapView = MapView(app)

        // Register orientation sensors via startJourney and verify TYPE_ROTATION_VECTOR is selected
        viewModel.startJourney("Central Station")
        assertTrue("Orientation sensor must be registered during active journey", viewModel.isOrientationSensorRegistered.value)
        assertEquals(Sensor.TYPE_ROTATION_VECTOR, viewModel.activeOrientationSensorType.value)

        // Initial GPS fix while stationary at (13.0820, 80.2720)
        val initialGpsFix = buildFix(13.0820, 80.2720, 10_000L, accuracyMeters = 6f, speedMps = 0f)
        viewModel.updateGpsNavigationFix(initialGpsFix, 10_000L)

        // Initial phone orientation pointing East (90°)
        viewModel.onDeviceOrientationSensorHeading(90f, SensorManager.SENSOR_STATUS_ACCURACY_HIGH, 10_100L)
        populateOsmMapOverlays(
            context = app,
            mapView = mapView,
            location = viewModel.currentLocation.value,
            originGeoPoint = GeoPoint(13.0800, 80.2700),
            destinationGeoPoint = GeoPoint(13.0900, 80.2800),
            routePoints = listOf(GeoPoint(13.0800, 80.2700), GeoPoint(13.0900, 80.2800)),
            destinationName = "Central Station",
            navigationBearingDegrees = viewModel.navigationBearingDegrees.value,
            isBearingAvailable = viewModel.isBearingAvailable.value
        )
        val gpsMarker = mapView.overlays.filterIsInstance<Marker>().first { it.id == OsmNavigationMarkerFactory.GPS_MARKER_ID }
        assertTrue("GPS arrow marker must be flat on the map surface", gpsMarker.isFlat)
        assertEquals(90f, viewModel.navigationBearingDegrees.value ?: 0f, 0.5f)
        assertEquals(-90f, gpsMarker.rotation, 0.5f)

        // 1. Rotate the phone LEFT while stationary (90° -> 45°): arrow responds promptly WITHOUT waiting for a GPS update
        viewModel.onDeviceOrientationSensorHeading(45f, SensorManager.SENSOR_STATUS_ACCURACY_HIGH, 10_140L)
        viewModel.onDeviceOrientationSensorHeading(45f, SensorManager.SENSOR_STATUS_ACCURACY_HIGH, 10_180L)
        updateOsmGpsMarkerHeadingInPlace(
            mapView = mapView,
            navigationBearingDegrees = viewModel.navigationBearingDegrees.value,
            isBearingAvailable = viewModel.isBearingAvailable.value
        )
        val afterLeftTurnHeading = viewModel.navigationBearingDegrees.value ?: 0f
        assertTrue("Turning phone left from 90° toward 45° must promptly rotate heading left (was $afterLeftTurnHeading)", afterLeftTurnHeading in 45f..50f)
        assertEquals("Geographic position must remain unchanged on sensor-only rotation", 13.0820, gpsMarker.position.latitude, 0.0001)
        assertEquals(-afterLeftTurnHeading, gpsMarker.rotation, 0.1f)

        // 2. Rotate the phone RIGHT while stationary (from ~45° -> 135°): arrow responds promptly right
        viewModel.onDeviceOrientationSensorHeading(135f, SensorManager.SENSOR_STATUS_ACCURACY_HIGH, 10_220L)
        viewModel.onDeviceOrientationSensorHeading(135f, SensorManager.SENSOR_STATUS_ACCURACY_HIGH, 10_260L)
        updateOsmGpsMarkerHeadingInPlace(
            mapView = mapView,
            navigationBearingDegrees = viewModel.navigationBearingDegrees.value,
            isBearingAvailable = viewModel.isBearingAvailable.value
        )
        val afterRightTurnHeading = viewModel.navigationBearingDegrees.value ?: 0f
        assertTrue("Turning phone right toward 135° must promptly rotate heading right (was $afterRightTurnHeading)", afterRightTurnHeading in 130f..136f)
        assertEquals(-afterRightTurnHeading, gpsMarker.rotation, 0.1f)

        // 3. Rotate the phone through 360° (350° -> 10° clockwise and 10° -> 350° counter-clockwise): no sudden jump through 180°
        viewModel.onDeviceOrientationSensorHeading(350f, SensorManager.SENSOR_STATUS_ACCURACY_HIGH, 10_300L)
        viewModel.onDeviceOrientationSensorHeading(350f, SensorManager.SENSOR_STATUS_ACCURACY_HIGH, 10_340L)
        viewModel.onDeviceOrientationSensorHeading(350f, SensorManager.SENSOR_STATUS_ACCURACY_HIGH, 10_380L)
        val nearNorthWest = viewModel.navigationBearingDegrees.value ?: 0f
        assertTrue("Heading should settle near 350° (was $nearNorthWest)", nearNorthWest in 345f..355f)

        // Step across 0°/360° boundary to 10°
        viewModel.onDeviceOrientationSensorHeading(10f, SensorManager.SENSOR_STATUS_ACCURACY_HIGH, 10_420L)
        val wrappedStepHeading = viewModel.navigationBearingDegrees.value ?: 0f
        assertTrue(
            "Crossing 350° -> 10° must use shortest arc near North (not jump to ~180°, was $wrappedStepHeading)",
            wrappedStepHeading >= 350f || wrappedStepHeading <= 15f
        )

        // 4. Walk while turning: GPS position and heading remain synchronized
        val walkFix1 = buildFix(13.0822, 80.2722, 12_000L, accuracyMeters = 5f, speedMps = 1.4f, bearingDeg = 45f)
        viewModel.onDeviceOrientationSensorHeading(60f, SensorManager.SENSOR_STATUS_ACCURACY_HIGH, 12_000L)
        viewModel.onDeviceOrientationSensorHeading(60f, SensorManager.SENSOR_STATUS_ACCURACY_HIGH, 12_020L)
        viewModel.updateGpsNavigationFix(walkFix1, 12_020L)
        assertEquals(13.0822, viewModel.currentLocation.value!!.latitude, 0.0001)
        assertEquals(80.2722, viewModel.currentLocation.value!!.longitude, 0.0001)
        assertTrue("While walking and turning phone to 60°, heading tracks phone orientation", (viewModel.navigationBearingDegrees.value ?: 0f) in 55f..65f)
        assertEquals("GPS travel course is tracked separately", 45f, viewModel.gpsTravelCourseDegrees.value ?: 0f, 0.5f)

        // 5. Stop moving: arrow stays at latest GPS location and STILL responds to phone orientation
        val stopFix = buildFix(13.082202, 80.272202, 15_000L, accuracyMeters = 5f, speedMps = 0f)
        viewModel.updateGpsNavigationFix(stopFix, 15_000L)
        // User turns phone to 270° (West) while stopped
        viewModel.onDeviceOrientationSensorHeading(270f, SensorManager.SENSOR_STATUS_ACCURACY_HIGH, 15_100L)
        viewModel.onDeviceOrientationSensorHeading(270f, SensorManager.SENSOR_STATUS_ACCURACY_HIGH, 15_140L)
        viewModel.onDeviceOrientationSensorHeading(270f, SensorManager.SENSOR_STATUS_ACCURACY_HIGH, 15_180L)
        val stoppedRotatedHeading = viewModel.navigationBearingDegrees.value ?: 0f
        assertTrue("When stopped, rotating phone to 270° must rotate arrow to ~270° (was $stoppedRotatedHeading)", stoppedRotatedHeading in 265f..275f)

        // 6. Poor/unreliable sensor readings: no random arrow rotation; last valid heading is preserved
        val validHeadingBeforeNoise = viewModel.navigationBearingDegrees.value!!
        viewModel.onDeviceOrientationSensorHeading(123f, SensorManager.SENSOR_STATUS_UNRELIABLE, 16_000L)
        assertEquals("Unreliable sensor must preserve last valid heading without random rotation", validHeadingBeforeNoise, viewModel.navigationBearingDegrees.value ?: 0f, 0.01f)
        assertTrue(viewModel.bearingStatusText.value.contains("Held"))

        // 7. Map camera rotation & display rotation remapping: arrow direction remains accurate without double rotation
        mapView.mapOrientation = -30f // Map rotated 30° clockwise
        updateOsmGpsMarkerHeadingInPlace(
            mapView = mapView,
            navigationBearingDegrees = 90f,
            isBearingAvailable = true
        )
        assertTrue("Flat marker rotates with OSMDroid map canvas without double rotation", gpsMarker.isFlat)
        assertEquals(-90f, gpsMarker.rotation, 0.1f)
        assertEquals(60f, GeoUtils.computeScreenRelativeArrowAngleDegrees(headingDegrees = 90f, mapCameraBearingClockwiseDegrees = 30f), 0.1f)

        // Verify display coordinate remapping across portrait and landscape screen rotations
        val identityMatrix = floatArrayOf(
            1f, 0f, 0f,
            0f, 1f, 0f,
            0f, 0f, 1f
        )
        val azimuthPortrait = GeoUtils.extractDisplayAdjustedAzimuthDegrees(identityMatrix, android.view.Surface.ROTATION_0)
        val azimuthLandscape90 = GeoUtils.extractDisplayAdjustedAzimuthDegrees(identityMatrix, android.view.Surface.ROTATION_90)
        assertNotNull(azimuthPortrait)
        assertNotNull(azimuthLandscape90)
        assertEquals(0f, azimuthPortrait!!, 0.5f)
        assertEquals(90f, azimuthLandscape90!!, 0.5f)

        // 8. End Journey: orientation sensors are properly unregistered
        viewModel.endJourneyManual()
        assertFalse("Orientation sensors must be unregistered when journey ends", viewModel.isOrientationSensorRegistered.value)
        assertNull(viewModel.activeOrientationSensorType.value)
    }

    @Test
    fun satelliteMapMode_andGoogleMapTypeResolution_verified() {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        val viewModel = MainViewModel(app)

        // Default Google Map type must be SATELLITE for Safe Walk navigation
        assertEquals("SATELLITE", viewModel.googleMapTypeMode.value)
        assertEquals(
            com.google.maps.android.compose.MapType.SATELLITE,
            com.example.ui.screens.resolveGoogleMapType(viewModel.googleMapTypeMode.value)
        )

        viewModel.setGoogleMapTypeMode("HYBRID")
        assertEquals("HYBRID", viewModel.googleMapTypeMode.value)
        assertEquals(
            com.google.maps.android.compose.MapType.HYBRID,
            com.example.ui.screens.resolveGoogleMapType(viewModel.googleMapTypeMode.value)
        )

        viewModel.setGoogleMapTypeMode("NORMAL")
        assertEquals(
            com.google.maps.android.compose.MapType.NORMAL,
            com.example.ui.screens.resolveGoogleMapType(viewModel.googleMapTypeMode.value)
        )

        viewModel.setGoogleMapTypeMode("SATELLITE")
        assertEquals(
            com.google.maps.android.compose.MapType.SATELLITE,
            com.example.ui.screens.resolveGoogleMapType(viewModel.googleMapTypeMode.value)
        )
    }

    @Test
    fun gpsAccuracyStatusLabels_configurableThresholds_andImpossibleJumpRejection_verified() {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        val viewModel = MainViewModel(app)

        // 1. Before any fix arrives: "Waiting for GPS"
        assertEquals("Waiting for GPS", viewModel.gpsAccuracyStatusLabel.value)
        assertFalse(viewModel.isGpsSignalWeakWarning.value)

        // 2. High accuracy fix (6m <= 15m): "Good GPS signal" and honest measured accuracy
        val goodFix = buildFix(13.0820, 80.2720, 10_000L, accuracyMeters = 6f, speedMps = 1.3f)
        viewModel.updateGpsNavigationFix(goodFix, 10_000L)
        assertEquals("Good GPS signal", viewModel.gpsAccuracyStatusLabel.value)
        assertEquals(6f, viewModel.locationAccuracy.value ?: 0f, 0.01f)
        assertFalse(viewModel.isGpsSignalWeakWarning.value)
        assertTrue(viewModel.gpsStatusText.value.contains("Good GPS signal (±6m)"))

        // 3. Moderate accuracy fix (24m in 15m..40m): "Moderate GPS signal"
        val moderateFix = buildFix(13.0821, 80.2721, 11_000L, accuracyMeters = 24f, speedMps = 1.3f)
        viewModel.updateGpsNavigationFix(moderateFix, 11_000L)
        assertEquals("Moderate GPS signal", viewModel.gpsAccuracyStatusLabel.value)
        assertEquals(24f, viewModel.locationAccuracy.value ?: 0f, 0.01f)
        assertFalse(viewModel.isGpsSignalWeakWarning.value)
        assertTrue(viewModel.gpsStatusText.value.contains("Moderate GPS signal (±24m)"))

        // 4. Poor accuracy fix (78m > 40m): "Weak GPS signal", warning active, retains last reliable coordinate (13.0821, 80.2721)
        //    while honestly reporting 78m accuracy!
        val weakFix = buildFix(13.0899, 80.2799, 12_000L, accuracyMeters = 78f, speedMps = 1.0f)
        viewModel.updateGpsNavigationFix(weakFix, 12_000L)
        assertEquals("Weak GPS signal", viewModel.gpsAccuracyStatusLabel.value)
        assertTrue(viewModel.isGpsSignalWeakWarning.value)
        assertEquals("Must report real measured accuracy without fabrication", 78f, viewModel.locationAccuracy.value ?: 0f, 0.01f)
        assertEquals("Must retain last reliable latitude during weak GPS spike", 13.0821, viewModel.currentLocation.value!!.latitude, 0.0001)
        assertEquals("Must retain last reliable longitude during weak GPS spike", 80.2721, viewModel.currentLocation.value!!.longitude, 0.0001)

        // 5. Impossible teleportation jump (e.g., jumping ~1.5 km in 1 second with 8m claimed accuracy): rejected!
        val impossibleJumpFix = buildFix(13.0960, 80.2860, 12_000L, accuracyMeters = 8f, speedMps = 1.5f)
        viewModel.updateGpsNavigationFix(impossibleJumpFix, 12_000L)
        assertEquals(1, viewModel.rejectedImpossibleJumpCount.value)
        assertEquals("Weak GPS signal", viewModel.gpsAccuracyStatusLabel.value)
        assertTrue(viewModel.isGpsSignalWeakWarning.value)
        assertEquals("Must retain last reliable position when impossible jump occurs", 13.0821, viewModel.currentLocation.value!!.latitude, 0.0001)

        // 6. Resume normal tracking when genuine accurate fix arrives
        val recoveryFix = buildFix(13.0822, 80.2722, 13_000L, accuracyMeters = 7f, speedMps = 1.4f)
        viewModel.updateGpsNavigationFix(recoveryFix, 13_000L)
        assertEquals("Good GPS signal", viewModel.gpsAccuracyStatusLabel.value)
        assertFalse(viewModel.isGpsSignalWeakWarning.value)
        assertEquals(13.0822, viewModel.currentLocation.value!!.latitude, 0.0001)

        // 7. Configurable accuracy thresholds
        viewModel.setGpsAccuracyThresholds(goodMeters = 5f, moderateMeters = 20f)
        assertEquals("7m accuracy becomes Moderate when good threshold is tightened to 5m", "Moderate GPS signal", viewModel.gpsAccuracyStatusLabel.value)
    }

    @Test
    fun activeNavigationFrequency_turnByTurnInstructionCard_andUiControls_verified() {
        val app = ApplicationProvider.getApplicationContext<ShadowShieldApplication>()
        val viewModel = MainViewModel(app)

        val p0 = GeoPoint(13.0800, 80.2700)
        val p2 = GeoPoint(13.0863, 80.2750)
        val osrmGeoJsonResponse = """
        {
          "code": "Ok",
          "routes": [
            {
              "geometry": {
                "type": "LineString",
                "coordinates": [
                  [80.2700, 13.0800],
                  [80.2700, 13.0863],
                  [80.2750, 13.0863]
                ]
              },
              "distance": 1250.0,
              "duration": 890.0,
              "legs": [
                {
                  "summary": "Anna Salai, Gandhi Road",
                  "distance": 1250.0,
                  "duration": 890.0,
                  "steps": [
                    {
                      "distance": 700.0,
                      "duration": 500.0,
                      "name": "Anna Salai",
                      "geometry": {
                        "type": "LineString",
                        "coordinates": [[80.2700, 13.0800], [80.2700, 13.0863]]
                      },
                      "maneuver": {
                        "type": "depart",
                        "modifier": "straight",
                        "location": [80.2700, 13.0800]
                      }
                    },
                    {
                      "distance": 550.0,
                      "duration": 390.0,
                      "name": "Gandhi Road",
                      "geometry": {
                        "type": "LineString",
                        "coordinates": [[80.2700, 13.0863], [80.2750, 13.0863]]
                      },
                      "maneuver": {
                        "type": "turn",
                        "modifier": "left",
                        "location": [80.2700, 13.0863]
                      }
                    },
                    {
                      "distance": 0.0,
                      "duration": 0.0,
                      "name": "Gandhi Road",
                      "geometry": {
                        "type": "LineString",
                        "coordinates": [[80.2750, 13.0863], [80.2750, 13.0863]]
                      },
                      "maneuver": {
                        "type": "arrive",
                        "modifier": "straight",
                        "location": [80.2750, 13.0863]
                      }
                    }
                  ]
                }
              ]
            }
          ]
        }
        """.trimIndent()

        val parsedResult = OsmRetrofitClient.parseOsrmResultJson(osrmGeoJsonResponse)
        assertNotNull(parsedResult)

        viewModel.selectOriginPlace("Anna Salai", p0.latitude.toString(), p0.longitude.toString())
        viewModel.selectDestinationPlace("Gandhi Road", p2.latitude.toString(), p2.longitude.toString())
        assertTrue(
            viewModel.applyOsrmRouteResult(
                response = parsedResult!!,
                start = p0,
                end = p2,
                requestedTravelMode = "foot",
                providerName = "OSM Germany OSRM",
                profileUsed = "routed-foot / foot",
                responseTravelMode = "foot",
                requestUrl = MainViewModel.OSM_DE_WALKING_BASE_URL
            )
        )

        // Start journey: verify 1-second active location interval and turn-by-turn card format ("In 700 m — Turn left onto Gandhi Road")
        viewModel.updateGpsNavigationFix(buildFix(p0.latitude, p0.longitude, 1000L, accuracyMeters = 6f, speedMps = 1.4f), 1000L)
        viewModel.startJourney("Gandhi Road")
        assertEquals(MainViewModel.ACTIVE_NAVIGATION_LOCATION_INTERVAL_MS, viewModel.activeLocationIntervalMs.value)

        // Feed location fix at start of step0 (~700m before the left turn at p1)
        viewModel.updateGpsNavigationFix(buildFix(p0.latitude, p0.longitude, 2000L, accuracyMeters = 6f, speedMps = 1.4f), 2000L)
        val stepHeadline = viewModel.routeStepText.value
        assertTrue(
            "Turn-by-turn instruction card headline must show 'In ~700 m — Turn left onto Gandhi Road' (was: $stepHeadline)",
            stepHeadline.contains("In ") && stepHeadline.contains("— Turn left onto Gandhi Road")
        )

        composeTestRule.setContent {
            val navController = rememberNavController()
            SafeRouteScreen(navController = navController, mainViewModel = viewModel)
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("turn_by_turn_instruction_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gps_accuracy_status_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("compass_reset_bearing_button").assertIsDisplayed()

        // End journey: restores idle interval
        viewModel.endJourneyManual()
        assertEquals(MainViewModel.IDLE_LOCATION_INTERVAL_MS, viewModel.activeLocationIntervalMs.value)
    }
}






