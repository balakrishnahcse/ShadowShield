package com.example.network

import com.squareup.moshi.FromJson
import com.squareup.moshi.Json
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.JsonClass
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import com.squareup.moshi.ToJson
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Url
import retrofit2.http.Header

class OsrmGeometryJsonAdapter {
    private fun readGeometryValue(reader: JsonReader): String {
        return when (reader.peek()) {
            JsonReader.Token.STRING -> reader.nextString()
            JsonReader.Token.BEGIN_OBJECT -> {
                val coordsBuilder = StringBuilder()
                coordsBuilder.append("{\"type\":\"LineString\",\"coordinates\":[")
                var firstPoint = true
                reader.beginObject()
                while (reader.hasNext()) {
                    when (reader.nextName()) {
                        "coordinates" -> {
                            reader.beginArray()
                            while (reader.hasNext()) {
                                reader.beginArray()
                                val lon = if (reader.hasNext()) reader.nextDouble() else Double.NaN
                                val lat = if (reader.hasNext()) reader.nextDouble() else Double.NaN
                                while (reader.hasNext()) {
                                    reader.skipValue()
                                }
                                reader.endArray()
                                if (lon.isFinite() && lat.isFinite()) {
                                    if (!firstPoint) coordsBuilder.append(",")
                                    coordsBuilder.append("[").append(lon).append(",").append(lat).append("]")
                                    firstPoint = false
                                }
                            }
                            reader.endArray()
                        }
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()
                coordsBuilder.append("]}")
                coordsBuilder.toString()
            }
            JsonReader.Token.NULL -> {
                reader.nextNull<Unit>()
                ""
            }
            else -> {
                reader.skipValue()
                ""
            }
        }
    }

    @FromJson
    fun routeFromJson(reader: JsonReader, legAdapter: JsonAdapter<OsrmLeg>): OsrmRoute {
        var geometry = ""
        var distance = 0.0
        var duration = 0.0
        val legs = mutableListOf<OsrmLeg>()

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "geometry" -> geometry = readGeometryValue(reader)
                "distance" -> {
                    if (reader.peek() == JsonReader.Token.NULL) reader.nextNull<Unit>()
                    else distance = reader.nextDouble()
                }
                "duration" -> {
                    if (reader.peek() == JsonReader.Token.NULL) reader.nextNull<Unit>()
                    else duration = reader.nextDouble()
                }
                "legs" -> {
                    if (reader.peek() == JsonReader.Token.NULL) {
                        reader.nextNull<Unit>()
                    } else {
                        reader.beginArray()
                        while (reader.hasNext()) {
                            legAdapter.fromJson(reader)?.let { legs.add(it) }
                        }
                        reader.endArray()
                    }
                }
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        return OsrmRoute(geometry = geometry, distance = distance, duration = duration, legs = legs)
    }

    @ToJson
    fun routeToJson(writer: JsonWriter, value: OsrmRoute, legAdapter: JsonAdapter<OsrmLeg>) {
        writer.beginObject()
        writer.name("geometry").value(value.geometry)
        writer.name("distance").value(value.distance)
        writer.name("duration").value(value.duration)
        writer.name("legs")
        writer.beginArray()
        for (leg in value.legs) {
            legAdapter.toJson(writer, leg)
        }
        writer.endArray()
        writer.endObject()
    }

    @FromJson
    fun stepFromJson(reader: JsonReader, maneuverAdapter: JsonAdapter<OsrmManeuver>): OsrmStep {
        var geometry = ""
        var name = ""
        var distance = 0.0
        var duration = 0.0
        var ref: String? = null
        var mode = ""
        var maneuver = OsrmManeuver(type = "continue")

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "geometry" -> geometry = readGeometryValue(reader)
                "name" -> {
                    if (reader.peek() == JsonReader.Token.NULL) reader.nextNull<Unit>()
                    else name = reader.nextString()
                }
                "distance" -> {
                    if (reader.peek() == JsonReader.Token.NULL) reader.nextNull<Unit>()
                    else distance = reader.nextDouble()
                }
                "duration" -> {
                    if (reader.peek() == JsonReader.Token.NULL) reader.nextNull<Unit>()
                    else duration = reader.nextDouble()
                }
                "ref" -> {
                    if (reader.peek() == JsonReader.Token.NULL) reader.nextNull<Unit>()
                    else ref = reader.nextString()
                }
                "mode" -> {
                    if (reader.peek() == JsonReader.Token.NULL) reader.nextNull<Unit>()
                    else mode = reader.nextString()
                }
                "maneuver" -> {
                    if (reader.peek() == JsonReader.Token.NULL) {
                        reader.nextNull<Unit>()
                    } else {
                        maneuverAdapter.fromJson(reader)?.let { maneuver = it }
                    }
                }
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        return OsrmStep(
            geometry = geometry,
            name = name,
            distance = distance,
            maneuver = maneuver,
            duration = duration,
            ref = ref,
            mode = mode
        )
    }

    @ToJson
    fun stepToJson(writer: JsonWriter, value: OsrmStep, maneuverAdapter: JsonAdapter<OsrmManeuver>) {
        writer.beginObject()
        writer.name("geometry").value(value.geometry)
        writer.name("name").value(value.name)
        writer.name("distance").value(value.distance)
        writer.name("duration").value(value.duration)
        writer.name("ref").value(value.ref)
        writer.name("mode").value(value.mode)
        writer.name("maneuver")
        maneuverAdapter.toJson(writer, value.maneuver)
        writer.endObject()
    }
}

@JsonClass(generateAdapter = true)
data class PhotonResponse(
    val features: List<PhotonFeature> = emptyList()
)

@JsonClass(generateAdapter = true)
data class PhotonFeature(
    val properties: PhotonProperties,
    val geometry: PhotonGeometry
)

@JsonClass(generateAdapter = true)
data class PhotonProperties(
    @Json(name = "osm_id") val osmId: Long? = 0,
    val name: String? = null,
    val city: String? = null,
    val state: String? = null,
    val country: String? = null,
    val postcode: String? = null,
    val street: String? = null,
    val extent: List<Double>? = null
)

@JsonClass(generateAdapter = true)
data class PhotonGeometry(
    val coordinates: List<Double>
)


@JsonClass(generateAdapter = true)
data class NominatimResult(
    @Json(name = "place_id") val placeId: Long = 0,
    val lat: String = "",
    val lon: String = "",
    @Json(name = "display_name") val displayName: String = "",
    val type: String = "",
    @Json(name = "class") val placeClass: String = ""
)

@JsonClass(generateAdapter = true)
data class OsrmWaypoint(
    val name: String = "",
    val location: List<Double> = emptyList(),
    val distance: Double? = null
)

@JsonClass(generateAdapter = true)
data class OsrmResult(
    val code: String,
    val routes: List<OsrmRoute> = emptyList(),
    val waypoints: List<OsrmWaypoint> = emptyList()
)

data class OsrmRoute(
    val geometry: String = "",
    val distance: Double,
    val duration: Double,
    val legs: List<OsrmLeg> = emptyList()
)

@JsonClass(generateAdapter = true)
data class OsrmLeg(
    val steps: List<OsrmStep> = emptyList(),
    val distance: Double? = null,
    val duration: Double? = null,
    val summary: String = ""
)

data class OsrmStep(
    val geometry: String = "",
    val name: String = "",
    val distance: Double,
    val maneuver: OsrmManeuver,
    val duration: Double = 0.0,
    val ref: String? = null,
    val mode: String = ""
)

@JsonClass(generateAdapter = true)
data class OsrmManeuver(
    val type: String,
    val modifier: String? = null,
    val location: List<Double>? = null,
    @Json(name = "bearing_before") val bearingBefore: Double? = null,
    @Json(name = "bearing_after") val bearingAfter: Double? = null,
    val exit: Int? = null
)

@JsonClass(generateAdapter = true)
data class OverpassResponse(val elements: List<OverpassElement> = emptyList())
@JsonClass(generateAdapter = true)
data class OverpassElement(val lat: Double, val lon: Double, val tags: Map<String, String>?)

@JsonClass(generateAdapter = true)
data class GoogleDirectionsResponse(
    val status: String = "",
    @Json(name = "error_message") val errorMessage: String? = null,
    val routes: List<GoogleRoute> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GoogleRoute(
    @Json(name = "overview_polyline") val overviewPolyline: GoogleOverviewPolyline? = null,
    val legs: List<GoogleLeg> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GoogleOverviewPolyline(
    val points: String = ""
)

@JsonClass(generateAdapter = true)
data class GoogleLeg(
    val distance: GoogleTextValue? = null,
    val duration: GoogleTextValue? = null,
    val steps: List<GoogleStep> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GoogleTextValue(
    val text: String = "",
    val value: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class GoogleStep(
    @Json(name = "html_instructions") val htmlInstructions: String = "",
    val distance: GoogleTextValue? = null,
    val duration: GoogleTextValue? = null,
    val maneuver: String? = null
)

interface OsmApi {
    @GET("search")
    suspend fun searchNominatim(
        @Query("q") query: String,
        @Query("format") format: String = "json",
        @Query("limit") limit: Int = 5,
        @Header("User-Agent") userAgent: String = "ShadowShield/1.0"
    ): List<NominatimResult>

    @GET("reverse")
    suspend fun reverseGeocodeNominatim(
        @Query("lat") lat: Double,
        @Query("lon") lon: Double,
        @Query("format") format: String = "json",
        @Header("User-Agent") userAgent: String = "ShadowShield/1.0"
    ): NominatimResult

    @GET
    suspend fun getRouteOsrm(
        @Url url: String
    ): OsrmResult

    @GET
    suspend fun getRouteOsrmResponse(
        @Url url: String
    ): retrofit2.Response<OsrmResult>

    @GET("maps/api/directions/json")
    suspend fun getGoogleDirections(
        @Query("origin") origin: String,
        @Query("destination") destination: String,
        @Query("mode") mode: String = "walking",
        @Query("key") apiKey: String
    ): GoogleDirectionsResponse

    @GET
    suspend fun searchPhoton(
        @Url url: String
    ): PhotonResponse

    @GET("api/interpreter")
    suspend fun overpassSearch(@Query("data") query: String): OverpassResponse
}
