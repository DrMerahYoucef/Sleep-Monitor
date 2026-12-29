package com.example.data.network

import com.squareup.moshi.JsonClass
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Url
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class GeminiModelsResponse(
    val models: List<GeminiModelDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class GeminiModelDto(
    val name: String,
    val displayName: String? = null,
    val description: String? = null,
    val supportedGenerationMethods: List<String> = emptyList(),
)

data class GeminiModelOption(
    val name: String,
    val displayName: String,
    val description: String,
)

@JsonClass(generateAdapter = true)
data class GeminiGenerateRequest(
    val contents: List<GeminiContent>,
    val generationConfig: GeminiGenerationConfig? = GeminiGenerationConfig(),
)

@JsonClass(generateAdapter = true)
data class GeminiContent(
    val parts: List<GeminiPart>,
)

@JsonClass(generateAdapter = true)
data class GeminiPart(
    val text: String,
)

@JsonClass(generateAdapter = true)
data class GeminiGenerationConfig(
    val temperature: Float = 0.65f,
    val maxOutputTokens: Int = 700,
)

@JsonClass(generateAdapter = true)
data class GeminiGenerateResponse(
    val candidates: List<GeminiCandidate> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class GeminiCandidate(
    val content: GeminiContent? = null,
)

interface GeminiApiService {
    @GET("v1beta/models")
    suspend fun listModels(
        @Header("x-goog-api-key") apiKey: String,
    ): GeminiModelsResponse

    @POST
    suspend fun generateContent(
        @Url fullUrl: String,
        @Header("x-goog-api-key") apiKey: String,
        @Body request: GeminiGenerateRequest,
    ): GeminiGenerateResponse
}

class GeminiRepository {

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val api: GeminiApiService = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create())
        .build()
        .create(GeminiApiService::class.java)

    suspend fun fetchAvailableModels(apiKey: String): Result<List<GeminiModelOption>> {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please enter your Gemini API key first."))
        }
        return runCatching {
            val response = api.listModels(cleanKey)
            response.models
                .filter { it.supportedGenerationMethods.contains("generateContent") }
                .map { dto ->
                    GeminiModelOption(
                        name = dto.name,
                        displayName = dto.displayName?.takeIf { it.isNotBlank() }
                            ?: dto.name.removePrefix("models/"),
                        description = dto.description.orEmpty(),
                    )
                }
                .sortedWith(
                    compareByDescending<GeminiModelOption> {
                        it.name.contains("flash", ignoreCase = true)
                    }.thenBy { it.displayName }
                )
        }
    }

    suspend fun generateInsight(
        apiKey: String,
        modelName: String,
        prompt: String,
    ): Result<String> {
        val cleanKey = apiKey.trim()
        val normalizedModel = modelName.trim().let {
            if (it.startsWith("models/")) it else "models/$it"
        }
        if (cleanKey.isEmpty()) {
            return Result.failure(IllegalArgumentException("Add your Gemini API key in Settings first."))
        }
        if (modelName.isBlank() || !MODEL_ID_REGEX.matches(normalizedModel)) {
            return Result.failure(IllegalArgumentException("Fetch and select a valid Gemini model in Settings first."))
        }
        val endpointUrl = "${BASE_URL}v1beta/${normalizedModel}:generateContent"
        return runCatching {
            val response = api.generateContent(
                fullUrl = endpointUrl,
                apiKey = cleanKey,
                request = GeminiGenerateRequest(
                    contents = listOf(
                        GeminiContent(parts = listOf(GeminiPart(text = prompt)))
                    )
                ),
            )
            val text = response.candidates
                .firstOrNull()
                ?.content
                ?.parts
                ?.mapNotNull { it.text }
                ?.joinToString("\n")
                ?.trim()
                .orEmpty()
            if (text.isBlank()) {
                error("Gemini returned an empty response. Try another model or retry.")
            }
            text
        }
    }

    companion object {
        private const val BASE_URL = "https://generativelanguage.googleapis.com/"
        private val MODEL_ID_REGEX = Regex("^models/[A-Za-z0-9._-]+$")
    }
}
