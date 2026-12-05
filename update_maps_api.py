import re

with open('app/src/main/java/com/example/network/MapsApi.kt', 'r') as f:
    content = f.read()

places_classes = """
@JsonClass(generateAdapter = true)
data class PlaceAutocompleteResponse(
    val predictions: List<Prediction>
)

@JsonClass(generateAdapter = true)
data class Prediction(
    val description: String,
    @Json(name = "place_id") val placeId: String,
    @Json(name = "structured_formatting") val structuredFormatting: StructuredFormatting?
)

@JsonClass(generateAdapter = true)
data class StructuredFormatting(
    @Json(name = "main_text") val mainText: String,
    @Json(name = "secondary_text") val secondaryText: String?
)

@JsonClass(generateAdapter = true)
data class PlaceDetailsResponse(
    val result: PlaceDetailsResult?
)

@JsonClass(generateAdapter = true)
data class PlaceDetailsResult(
    val geometry: Geometry
)
"""

content = content.replace("interface MapsApi {", places_classes + "\ninterface MapsApi {")

autocomplete_methods = """
    @GET("maps/api/place/autocomplete/json")
    suspend fun getPlaceAutocomplete(
        @Query("input") input: String,
        @Query("key") apiKey: String,
        @Query("location") location: String? = null,
        @Query("radius") radius: Int? = 50000
    ): PlaceAutocompleteResponse

    @GET("maps/api/place/details/json")
    suspend fun getPlaceDetails(
        @Query("place_id") placeId: String,
        @Query("key") apiKey: String,
        @Query("fields") fields: String = "geometry"
    ): PlaceDetailsResponse
"""

content = content.replace("interface MapsApi {", "interface MapsApi {" + autocomplete_methods)

with open('app/src/main/java/com/example/network/MapsApi.kt', 'w') as f:
    f.write(content)
