package com.example.utils

import android.location.Location
import com.example.network.OsrmLeg
import com.example.network.OsrmStep
import org.osmdroid.util.GeoPoint
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

enum class ManeuverAnnouncementStage {
    NONE,
    START_JOURNEY,
    ADVANCE,
    IMMEDIATE,
    ARRIVED
}

data class NavigationManeuverStep(
    val stepIndex: Int,
    val maneuverType: String,
    val modifier: String?,
    val streetName: String,
    val maneuverPoint: GeoPoint,
    val stepDistanceMeters: Double,
    val stepDurationSeconds: Double,
    val stepGeometryPoints: List<GeoPoint>,
    val exitNumber: Int? = null
) {
    val cleanStreetLabel: String
        get() = streetName.trim()

    fun formatSpokenActionPhrase(isImmediate: Boolean): String {
        val type = maneuverType.trim().lowercase(Locale.US)
        val mod = modifier?.trim()?.lowercase(Locale.US)
        val ontoStreet = if (cleanStreetLabel.isNotBlank()) " onto $cleanStreetLabel" else ""
        val onStreet = if (cleanStreetLabel.isNotBlank()) " on $cleanStreetLabel" else ""

        return when (type) {
            "depart" -> {
                if (cleanStreetLabel.isNotBlank()) {
                    "Start your journey$onStreet."
                } else {
                    "Start your journey."
                }
            }
            "arrive" -> {
                if (isImmediate) {
                    "You have arrived at your destination."
                } else {
                    "you will arrive at your destination."
                }
            }
            "roundabout", "rotary", "roundabout turn" -> {
                val exitPhrase = if (exitNumber != null && exitNumber > 0) {
                    " and take exit $exitNumber"
                } else {
                    ""
                }
                if (isImmediate) {
                    "Enter the roundabout$exitPhrase$ontoStreet."
                } else {
                    "enter the roundabout$exitPhrase$ontoStreet."
                }
            }
            "exit roundabout", "exit rotary" -> {
                if (isImmediate) {
                    "Exit the roundabout$ontoStreet."
                } else {
                    "exit the roundabout$ontoStreet."
                }
            }
            "fork", "off ramp", "on ramp" -> {
                when (mod) {
                    "left", "slight left", "sharp left" -> {
                        if (isImmediate) "Keep left$ontoStreet." else "keep left$ontoStreet."
                    }
                    "right", "slight right", "sharp right" -> {
                        if (isImmediate) "Keep right$ontoStreet." else "keep right$ontoStreet."
                    }
                    else -> {
                        if (isImmediate) "Continue straight$ontoStreet." else "continue straight$ontoStreet."
                    }
                }
            }
            "continue", "new name", "notification" -> {
                when (mod) {
                    "left" -> if (isImmediate) "Turn left now$ontoStreet." else "turn left$ontoStreet."
                    "right" -> if (isImmediate) "Turn right now$ontoStreet." else "turn right$ontoStreet."
                    "sharp left" -> if (isImmediate) "Turn sharp left now$ontoStreet." else "turn sharp left$ontoStreet."
                    "sharp right" -> if (isImmediate) "Turn sharp right now$ontoStreet." else "turn sharp right$ontoStreet."
                    "slight left" -> if (isImmediate) "Keep left$ontoStreet." else "keep left$ontoStreet."
                    "slight right" -> if (isImmediate) "Keep right$ontoStreet." else "keep right$ontoStreet."
                    "uturn" -> if (isImmediate) "Make a U-turn now$ontoStreet." else "make a U-turn$ontoStreet."
                    else -> if (isImmediate) "Continue straight$ontoStreet." else "continue straight$ontoStreet."
                }
            }
            else -> {
                // Covers "turn", "end of road", "merge", etc.
                when (mod) {
                    "left" -> if (isImmediate) "Turn left now$ontoStreet." else "turn left$ontoStreet."
                    "right" -> if (isImmediate) "Turn right now$ontoStreet." else "turn right$ontoStreet."
                    "sharp left" -> if (isImmediate) "Turn sharp left now$ontoStreet." else "turn sharp left$ontoStreet."
                    "sharp right" -> if (isImmediate) "Turn sharp right now$ontoStreet." else "turn sharp right$ontoStreet."
                    "slight left" -> if (isImmediate) "Keep left$ontoStreet." else "keep left$ontoStreet."
                    "slight right" -> if (isImmediate) "Keep right$ontoStreet." else "keep right$ontoStreet."
                    "uturn" -> if (isImmediate) "Make a U-turn now$ontoStreet." else "make a U-turn$ontoStreet."
                    "straight" -> if (isImmediate) "Continue straight$ontoStreet." else "continue straight$ontoStreet."
                    else -> if (isImmediate) "Continue straight$ontoStreet." else "continue straight$ontoStreet."
                }
            }
        }
    }

    fun formatAdvanceInstruction(distanceMeters: Double): String {
        val type = maneuverType.trim().lowercase(Locale.US)
        if (type == "depart") {
            return formatSpokenActionPhrase(isImmediate = true)
        }
        val distLabel = TurnByTurnVoiceNavigator.formatSpokenDistance(distanceMeters)
        val action = formatSpokenActionPhrase(isImmediate = false)
        return "In $distLabel, $action"
    }

    fun formatImmediateInstruction(): String {
        return formatSpokenActionPhrase(isImmediate = true)
    }

    fun formatBannerHeadline(distanceMeters: Double?): String {
        val immediateAction = formatSpokenActionPhrase(isImmediate = true).removeSuffix(".")
        if (distanceMeters == null || !distanceMeters.isFinite()) {
            return immediateAction
        }
        return if (distanceMeters <= TurnByTurnVoiceNavigator.IMMEDIATE_MANEUVER_DISTANCE_METERS) {
            immediateAction
        } else {
            val advanceAction = formatSpokenActionPhrase(isImmediate = false)
                .removeSuffix(".")
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
            val distShort = if (distanceMeters >= 1000.0) {
                "%.1f km".format(Locale.US, distanceMeters / 1000.0)
            } else {
                "${distanceMeters.roundToInt()} m"
            }
            "In $distShort — $advanceAction"
        }
    }
}

data class VoiceGuidanceEvaluationResult(
    val spokenInstruction: String? = null,
    val stage: ManeuverAnnouncementStage = ManeuverAnnouncementStage.NONE,
    val activeStepIndex: Int = 0,
    val distanceToActiveManeuverMeters: Double? = null,
    val bannerPrimaryText: String = "",
    val bannerSubtext: String = "",
    val guidanceStatusText: String = ""
)

class TurnByTurnVoiceNavigator {
    companion object {
        const val ADVANCE_MANEUVER_MAX_DISTANCE_METERS = 220.0
        const val ADVANCE_MANEUVER_MIN_DISTANCE_METERS = 40.0
        const val IMMEDIATE_MANEUVER_DISTANCE_METERS = 35.0
        const val MANEUVER_PASSED_DISTANCE_METERS = 18.0
        const val DESTINATION_ARRIVAL_TOLERANCE_METERS = 30.0
        const val MAX_GUIDANCE_GPS_ACCURACY_METERS = 40.0f
        const val MAX_GUIDANCE_GPS_AGE_MS = 30_000L

        fun formatSpokenDistance(distanceMeters: Double): String {
            if (!distanceMeters.isFinite() || distanceMeters <= 0.0) return "20 metres"
            if (distanceMeters >= 1000.0) {
                return "%.1f kilometres".format(Locale.US, distanceMeters / 1000.0)
            }
            if (distanceMeters in 175.0..225.0) {
                return "200 metres"
            }
            if (distanceMeters >= 50.0) {
                val rounded10 = ((distanceMeters / 10.0).roundToInt() * 10).coerceAtLeast(50)
                return "$rounded10 metres"
            }
            val rounded5 = ((distanceMeters / 5.0).roundToInt() * 5).coerceAtLeast(10)
            return "$rounded5 metres"
        }

        /**
         * Converts genuine OSRM [OsrmStep] items into structured [NavigationManeuverStep] items.
         * Never invents or guesses turns from a raw polyline if [osrmSteps] is empty.
         */
        fun parseOsrmSteps(osrmSteps: List<OsrmStep>): List<NavigationManeuverStep> {
            if (osrmSteps.isEmpty()) return emptyList()
            val parsed = ArrayList<NavigationManeuverStep>(osrmSteps.size)
            for ((idx, rawStep) in osrmSteps.withIndex()) {
                val decodedGeom = PolylineDecoder.decode(rawStep.geometry)
                val locList = rawStep.maneuver.location
                val maneuverGeoPoint = if (locList != null && locList.size >= 2 &&
                    locList[0].isFinite() && locList[1].isFinite() &&
                    locList[1] in -90.0..90.0 && locList[0] in -180.0..180.0
                ) {
                    // OSRM maneuver.location is [longitude, latitude]
                    GeoPoint(locList[1], locList[0])
                } else if (decodedGeom.isNotEmpty()) {
                    decodedGeom.first()
                } else {
                    continue
                }

                val roadLabel = when {
                    rawStep.name.isNotBlank() && !rawStep.ref.isNullOrBlank() && !rawStep.name.contains(rawStep.ref) ->
                        "${rawStep.name.trim()} (${rawStep.ref.trim()})"
                    rawStep.name.isNotBlank() -> rawStep.name.trim()
                    !rawStep.ref.isNullOrBlank() -> rawStep.ref.trim()
                    else -> ""
                }

                parsed.add(
                    NavigationManeuverStep(
                        stepIndex = idx,
                        maneuverType = rawStep.maneuver.type.trim().lowercase(Locale.US),
                        modifier = rawStep.maneuver.modifier?.trim()?.lowercase(Locale.US),
                        streetName = roadLabel,
                        maneuverPoint = maneuverGeoPoint,
                        stepDistanceMeters = if (rawStep.distance.isFinite() && rawStep.distance >= 0.0) rawStep.distance else 0.0,
                        stepDurationSeconds = if (rawStep.duration.isFinite() && rawStep.duration >= 0.0) rawStep.duration else 0.0,
                        stepGeometryPoints = decodedGeom,
                        exitNumber = rawStep.maneuver.exit
                    )
                )
            }
            return parsed
        }

        @JvmName("parseOsrmStepsFromLegs")
        fun parseOsrmSteps(legs: List<OsrmLeg>): List<NavigationManeuverStep> {
            return parseOsrmSteps(legs.flatMap { it.steps })
        }

        fun buildSpokenInstruction(
            step: NavigationManeuverStep,
            stage: ManeuverAnnouncementStage,
            distanceMeters: Double = step.stepDistanceMeters
        ): String {
            return when (stage) {
                ManeuverAnnouncementStage.ADVANCE -> step.formatAdvanceInstruction(distanceMeters)
                ManeuverAnnouncementStage.IMMEDIATE,
                ManeuverAnnouncementStage.START_JOURNEY -> step.formatImmediateInstruction()
                ManeuverAnnouncementStage.ARRIVED -> "You have arrived at your destination."
                ManeuverAnnouncementStage.NONE -> ""
            }
        }
    }

    private var steps: List<NavigationManeuverStep> = emptyList()
    private var currentStepIndex: Int = 0
    private var hasAnnouncedJourneyStart: Boolean = false
    private var hasAnnouncedArrival: Boolean = false
    private val announcedAdvanceSteps = mutableSetOf<Int>()
    private val announcedImmediateSteps = mutableSetOf<Int>()
    private var minDistanceObservedForCurrentStep: Double = Double.POSITIVE_INFINITY

    fun parseOsrmSteps(osrmSteps: List<OsrmStep>): List<NavigationManeuverStep> =
        Companion.parseOsrmSteps(osrmSteps)

    @JvmName("parseOsrmStepsFromLegsInstance")
    fun parseOsrmSteps(legs: List<OsrmLeg>): List<NavigationManeuverStep> =
        Companion.parseOsrmSteps(legs)

    fun buildSpokenInstruction(
        step: NavigationManeuverStep,
        stage: ManeuverAnnouncementStage,
        distanceMeters: Double = step.stepDistanceMeters
    ): String = Companion.buildSpokenInstruction(step, stage, distanceMeters)

    fun loadManeuverSteps(newSteps: List<NavigationManeuverStep>) {
        steps = newSteps
        currentStepIndex = if (newSteps.size > 1 && newSteps.first().maneuverType == "depart") 1 else 0
        hasAnnouncedJourneyStart = false
        hasAnnouncedArrival = false
        announcedAdvanceSteps.clear()
        announcedImmediateSteps.clear()
        minDistanceObservedForCurrentStep = Double.POSITIVE_INFINITY
    }

    fun reset() {
        steps = emptyList()
        currentStepIndex = 0
        hasAnnouncedJourneyStart = false
        hasAnnouncedArrival = false
        announcedAdvanceSteps.clear()
        announcedImmediateSteps.clear()
        minDistanceObservedForCurrentStep = Double.POSITIVE_INFINITY
    }

    fun getManeuverSteps(): List<NavigationManeuverStep> = steps

    fun getCurrentStepIndex(): Int = currentStepIndex

    fun hasManeuverData(): Boolean = steps.isNotEmpty()

    fun hasAnnouncedArrival(): Boolean = hasAnnouncedArrival

    /**
     * Triggered once when active Safe Walk navigation starts.
     * Announces the start of the journey once and prepares the first upcoming maneuver.
     */
    fun onJourneyStarted(): VoiceGuidanceEvaluationResult {
        hasAnnouncedJourneyStart = false
        hasAnnouncedArrival = false
        announcedAdvanceSteps.clear()
        announcedImmediateSteps.clear()
        minDistanceObservedForCurrentStep = Double.POSITIVE_INFINITY

        if (steps.isEmpty()) {
            hasAnnouncedJourneyStart = true
            return VoiceGuidanceEvaluationResult(
                spokenInstruction = "Start your journey.",
                stage = ManeuverAnnouncementStage.START_JOURNEY,
                activeStepIndex = 0,
                distanceToActiveManeuverMeters = null,
                bannerPrimaryText = "Follow highlighted road route",
                bannerSubtext = "Turn-by-turn maneuver steps unavailable from routing provider",
                guidanceStatusText = "Voice active (maneuver steps unavailable from provider)"
            )
        }

        val firstStep = steps.first()
        val startSpeech = if (firstStep.maneuverType == "depart" && firstStep.cleanStreetLabel.isNotBlank()) {
            "Start your journey on ${firstStep.cleanStreetLabel}."
        } else {
            "Start your journey."
        }
        hasAnnouncedJourneyStart = true
        currentStepIndex = if (steps.size > 1 && firstStep.maneuverType == "depart") 1 else 0
        val upcoming = steps.getOrNull(currentStepIndex) ?: firstStep

        return VoiceGuidanceEvaluationResult(
            spokenInstruction = startSpeech,
            stage = ManeuverAnnouncementStage.START_JOURNEY,
            activeStepIndex = currentStepIndex,
            distanceToActiveManeuverMeters = null,
            bannerPrimaryText = upcoming.formatBannerHeadline(upcoming.stepDistanceMeters.takeIf { it > 0.0 }),
            bannerSubtext = if (steps.size > 1) "Step ${currentStepIndex + 1} of ${steps.size}" else "Active route navigation",
            guidanceStatusText = "Voice turn-by-turn guidance active"
        )
    }

    /**
     * Evaluates a genuine GPS [location] against the active maneuver sequence and [destinationPoint].
     * Enforces:
     * - Strict GPS accuracy (<= 40m) and freshness (<= 30s) before speaking turns.
     * - Advance instruction (~40m..220m) spoken at most once per step.
     * - Immediate instruction (<= 35m) spoken at most once per step.
     * - Automatic progression to the next step only after reaching/passing the current maneuver.
     * - Arrival announcement spoken once when within [DESTINATION_ARRIVAL_TOLERANCE_METERS] of [destinationPoint].
     */
    fun evaluateLocationUpdate(
        location: Location,
        destinationPoint: GeoPoint?,
        isLocationServicesEnabled: Boolean,
        nowMs: Long = if (location.time > 0L) location.time else System.currentTimeMillis()
    ): VoiceGuidanceEvaluationResult {
        if (!isLocationServicesEnabled) {
            return VoiceGuidanceEvaluationResult(
                spokenInstruction = null,
                stage = ManeuverAnnouncementStage.NONE,
                activeStepIndex = currentStepIndex,
                guidanceStatusText = "Voice guidance paused (GPS disabled)"
            )
        }

        if (!location.hasAccuracy() || location.accuracy <= 0f || location.accuracy > MAX_GUIDANCE_GPS_ACCURACY_METERS) {
            val accLabel = if (location.hasAccuracy()) "±${location.accuracy.toInt()}m" else "unknown"
            return VoiceGuidanceEvaluationResult(
                spokenInstruction = null,
                stage = ManeuverAnnouncementStage.NONE,
                activeStepIndex = currentStepIndex,
                guidanceStatusText = "Voice guidance paused (low GPS accuracy $accLabel)"
            )
        }

        if (location.time <= 0L || (nowMs > location.time && (nowMs - location.time) > MAX_GUIDANCE_GPS_AGE_MS)) {
            return VoiceGuidanceEvaluationResult(
                spokenInstruction = null,
                stage = ManeuverAnnouncementStage.NONE,
                activeStepIndex = currentStepIndex,
                guidanceStatusText = "Voice guidance paused (stale GPS location)"
            )
        }

        val userPoint = GeoPoint(location.latitude, location.longitude)

        // 1. Check destination arrival within GPS tolerance (<= 30m)
        val arriveTarget = destinationPoint ?: steps.lastOrNull { it.maneuverType == "arrive" }?.maneuverPoint
        if (arriveTarget != null) {
            val distToDest = GeoUtils.distanceBetweenMeters(userPoint, arriveTarget)
            if (distToDest <= DESTINATION_ARRIVAL_TOLERANCE_METERS) {
                val shouldSpeakArrival = !hasAnnouncedArrival
                hasAnnouncedArrival = true
                return VoiceGuidanceEvaluationResult(
                    spokenInstruction = if (shouldSpeakArrival) "You have arrived at your destination." else null,
                    stage = if (shouldSpeakArrival) ManeuverAnnouncementStage.ARRIVED else ManeuverAnnouncementStage.NONE,
                    activeStepIndex = steps.lastIndex.coerceAtLeast(0),
                    distanceToActiveManeuverMeters = distToDest,
                    bannerPrimaryText = "You have arrived at your destination.",
                    bannerSubtext = "Destination reached",
                    guidanceStatusText = "Arrived at destination"
                )
            }
        }

        // 2. If routing provider did not return maneuver steps, never guess turns from the polyline
        if (steps.isEmpty()) {
            return VoiceGuidanceEvaluationResult(
                spokenInstruction = null,
                stage = ManeuverAnnouncementStage.NONE,
                activeStepIndex = 0,
                bannerPrimaryText = "Follow highlighted road route",
                bannerSubtext = "Turn-by-turn maneuver steps unavailable from routing provider",
                guidanceStatusText = "Turn-by-turn maneuvers unavailable from provider"
            )
        }

        if (currentStepIndex >= steps.size) {
            currentStepIndex = steps.lastIndex
        }

        var currentStep = steps[currentStepIndex]
        var distToManeuver = GeoUtils.distanceBetweenMeters(userPoint, currentStep.maneuverPoint)
        minDistanceObservedForCurrentStep = min(minDistanceObservedForCurrentStep, distToManeuver)

        // 3. Check if the user has already passed the current maneuver and should advance to the next step
        if (currentStepIndex < steps.lastIndex && currentStep.maneuverType != "arrive") {
            val hasCompletedCurrentStep = (
                currentStepIndex in announcedImmediateSteps && (
                    distToManeuver <= 6.0 ||
                        (minDistanceObservedForCurrentStep <= IMMEDIATE_MANEUVER_DISTANCE_METERS &&
                            distToManeuver > minDistanceObservedForCurrentStep + 6.0)
                    )
                ) || hasProgressedOntoPostManeuverSegment(userPoint, currentStep, steps.getOrNull(currentStepIndex + 1))

            if (hasCompletedCurrentStep) {
                currentStepIndex += 1
                minDistanceObservedForCurrentStep = Double.POSITIVE_INFINITY
                currentStep = steps[currentStepIndex]
                distToManeuver = GeoUtils.distanceBetweenMeters(userPoint, currentStep.maneuverPoint)
                minDistanceObservedForCurrentStep = distToManeuver
            }
        }

        // 4. Evaluate stage-gated announcements for currentStep (at most once per stage per step)
        var spokenText: String? = null
        var triggeredStage = ManeuverAnnouncementStage.NONE

        if (currentStep.maneuverType == "arrive") {
            if (distToManeuver in ADVANCE_MANEUVER_MIN_DISTANCE_METERS..ADVANCE_MANEUVER_MAX_DISTANCE_METERS &&
                currentStepIndex !in announcedAdvanceSteps
            ) {
                announcedAdvanceSteps.add(currentStepIndex)
                spokenText = currentStep.formatAdvanceInstruction(distToManeuver)
                triggeredStage = ManeuverAnnouncementStage.ADVANCE
            }
        } else {
            if (distToManeuver <= IMMEDIATE_MANEUVER_DISTANCE_METERS) {
                if (currentStepIndex !in announcedImmediateSteps) {
                    announcedImmediateSteps.add(currentStepIndex)
                    spokenText = currentStep.formatImmediateInstruction()
                    triggeredStage = ManeuverAnnouncementStage.IMMEDIATE
                }
            } else if (distToManeuver in ADVANCE_MANEUVER_MIN_DISTANCE_METERS..ADVANCE_MANEUVER_MAX_DISTANCE_METERS) {
                if (currentStepIndex !in announcedAdvanceSteps && currentStepIndex !in announcedImmediateSteps) {
                    announcedAdvanceSteps.add(currentStepIndex)
                    spokenText = currentStep.formatAdvanceInstruction(distToManeuver)
                    triggeredStage = ManeuverAnnouncementStage.ADVANCE
                }
            }
        }

        val bannerHeadline = currentStep.formatBannerHeadline(distToManeuver)
        val bannerSub = "Step ${currentStepIndex + 1} of ${steps.size} • ${distToManeuver.roundToInt()} m to maneuver"

        return VoiceGuidanceEvaluationResult(
            spokenInstruction = spokenText,
            stage = triggeredStage,
            activeStepIndex = currentStepIndex,
            distanceToActiveManeuverMeters = distToManeuver,
            bannerPrimaryText = bannerHeadline,
            bannerSubtext = bannerSub,
            guidanceStatusText = "Voice guidance active (Step ${currentStepIndex + 1}/${steps.size})"
        )
    }

    private fun hasProgressedOntoPostManeuverSegment(
        userPoint: GeoPoint,
        activeStep: NavigationManeuverStep,
        nextStep: NavigationManeuverStep?
    ): Boolean {
        if (nextStep == null) return false
        val distToCurrentManeuver = GeoUtils.distanceBetweenMeters(userPoint, activeStep.maneuverPoint)
        val distToNextManeuver = GeoUtils.distanceBetweenMeters(userPoint, nextStep.maneuverPoint)
        val stepSpan = GeoUtils.distanceBetweenMeters(activeStep.maneuverPoint, nextStep.maneuverPoint)
        if (stepSpan < 30.0) return false

        val isOnActiveStepRoad = if (activeStep.stepGeometryPoints.size >= 2) {
            GeoUtils.minDistanceToPathMeters(userPoint, activeStep.stepGeometryPoints) <= 25.0
        } else {
            true
        }
        // User has passed the activeStep maneuver point and is travelling along activeStep toward nextStep
        return isOnActiveStepRoad &&
            minDistanceObservedForCurrentStep <= IMMEDIATE_MANEUVER_DISTANCE_METERS &&
            distToCurrentManeuver > 22.0 &&
            distToNextManeuver < stepSpan - 15.0
    }
}
