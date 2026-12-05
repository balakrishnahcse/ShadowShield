import os, re

with open('app/src/main/java/com/example/network/OsmApi.kt', 'r') as f:
    content = f.read()

photon_models = """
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
"""

# add after import Header
content = content.replace('import retrofit2.http.Header', 'import retrofit2.http.Header\n' + photon_models)

# add photon search endpoint
photon_endpoint = """
    @GET
    suspend fun searchPhoton(
        @Url url: String
    ): PhotonResponse
"""

content = content.replace('    @GET("api/interpreter")', photon_endpoint + '\n    @GET("api/interpreter")')

with open('app/src/main/java/com/example/network/OsmApi.kt', 'w') as f:
    f.write(content)

