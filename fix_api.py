with open('app/src/main/java/com/example/network/GeminiApiService.kt', 'r') as f:
    content = f.read()

import re

# Remove the invalid mapsApiService inside the interface
content = re.sub(r'    val mapsApiService: MapsApi by lazy \{.*?    \}\n', '', content, flags=re.DOTALL)

# Add mapsApiService inside RetrofitClient or as its own object
# Let's add it to OsmRetrofitClient (or maybe just a MapsRetrofitClient)
# I will create an object MapsRetrofitClient if it doesn't exist.

maps_client = """
object MapsRetrofitClient {
    private val okHttpClient = okhttp3.OkHttpClient.Builder()
        .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .build()
        
    val mapsApiService: MapsApi by lazy {
        retrofit2.Retrofit.Builder()
            .baseUrl("https://maps.googleapis.com/")
            .client(okHttpClient)
            .addConverterFactory(retrofit2.converter.moshi.MoshiConverterFactory.create())
            .build()
            .create(MapsApi::class.java)
    }
}
"""

if 'MapsRetrofitClient' not in content:
    content += "\n" + maps_client

with open('app/src/main/java/com/example/network/GeminiApiService.kt', 'w') as f:
    f.write(content)
