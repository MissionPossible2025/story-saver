package com.example.videoeditorsaver.data
import com.example.videoeditorsaver.model.VideoMetadata


import com.example.videoeditorsaver.auth.AuthManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.URL

class VideoMetadataRepository(
    private val client: OkHttpClient = OkHttpClient(),
    private val authManager: AuthManager
) {

    /**
     * Validates that the URL is well-formed and likely refers to a public video.
     * This is a simple heuristic; you can extend it to support more platforms.
     */
    fun validatePublicVideoUrl(rawUrl: String): Result<URL> {
        if (rawUrl.isBlank()) {
            return Result.failure(IllegalArgumentException("URL cannot be empty"))
        }

        return try {
            val url = URL(rawUrl.trim())
            val host = url.host.lowercase()

            // Basic platform checks – extend as needed
            val supportedHosts = listOf("instagram.com", "www.instagram.com", "reels.instagram.com")
            val isSupported = supportedHosts.any { host.contains(it) }

            if (!isSupported) {
                Result.failure(IllegalArgumentException("Only public Instagram video links are supported right now."))
            } else {
                Result.success(url)
            }
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Please enter a valid URL."))
        }
    }

    /**
     * Placeholder implementation to fetch metadata for the given URL.
     * In a real app, this would call your backend or platform APIs to resolve
     * the actual video file, thumbnail, and duration.
     */
    companion object {
        /**
         * Point this to your backend, e.g.
         * https://your-domain.com or http://10.0.2.2:4000 for local emulator.
         *
         * It must expose GET /resolve?url=...
         */
        // TODO: set this to your backend base URL (LAN IP for real phone, 10.0.2.2 for emulator)
        private const val BACKEND_BASE_URL = "http://192.168.0.152:4000"

        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
    }

    class AuthExpiredException(message: String) : RuntimeException(message)

    /**
     * Calls the backend /resolve endpoint and maps the JSON response into VideoMetadata.
     */
    suspend fun fetchMetadata(url: URL): Result<VideoMetadata> = withContext(Dispatchers.IO) {
        try {
            val backendUrl = BACKEND_BASE_URL.toHttpUrlOrNull()
                ?.newBuilder()
                ?.addPathSegment("resolve")
                ?.addQueryParameter("url", url.toString())
                ?.build()
                ?: return@withContext Result.failure(
                    IllegalStateException("Backend URL is invalid.")
                )

            val cookieHeader = authManager.getInstagramCookieHeader()

            val requestBuilder = Request.Builder()
                .url(backendUrl)
                .get()
            if (!cookieHeader.isNullOrBlank() && cookieHeader.contains("sessionid=")) {
                // Forward WebView cookie to backend (do not store). Backend uses it to access user-visible private posts.
                requestBuilder.header("X-IG-Cookie", cookieHeader)
            }
            val request = requestBuilder.build()

            client.newCall(request).execute().use { response ->
                val bodyString = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    if (response.code == 401) {
                        return@withContext Result.failure(AuthExpiredException("Instagram login expired."))
                    }
                    // Try to extract { "error": "..." } if present
                    val message = extractErrorMessage(bodyString)
                        ?: "Failed to resolve video. (HTTP ${response.code})"
                    return@withContext Result.failure(IllegalStateException(message))
                }

                val meta = parseMetadataJson(bodyString)
                    ?: return@withContext Result.failure(
                        IllegalStateException("Backend returned an unexpected response.")
                    )

                Result.success(meta)
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Failed to fetch video metadata. Please try again."))
        }
    }

    private fun extractErrorMessage(body: String): String? {
        // very small JSON parser for {"error":"..."} without extra dependencies
        val regex = Regex("\"error\"\\s*:\\s*\"([^\"\\\\]*(?:\\\\.[^\"\\\\]*)*)\"")
        val match = regex.find(body)?.groupValues?.getOrNull(1) ?: return null
        return match.replace("\\\"", "\"")
    }

    private fun parseMetadataJson(body: String): VideoMetadata? {
        // Expecting:
        // { success: true, videoUrl: "...", thumbnailUrl: "...", durationSeconds: 12, width: 720, height: 1280 }
        fun extractString(key: String): String? {
            val regex = Regex("\"$key\"\\s*:\\s*\"([^\"\\\\]*(?:\\\\.[^\"\\\\]*)*)\"")
            val match = regex.find(body)?.groupValues?.getOrNull(1) ?: return null
            return match.replace("\\\"", "\"").replace("\\/", "/")
        }

        fun extractNumber(key: String): Long? {
            val regex = Regex("\"$key\"\\s*:\\s*(\\d+)")
            val match = regex.find(body)?.groupValues?.getOrNull(1) ?: return null
            return match.toLongOrNull()
        }

        val videoUrl = extractString("videoUrl")
        if (videoUrl.isNullOrBlank()) return null

        val thumb = extractString("thumbnailUrl")
        val durationSeconds = extractNumber("durationSeconds")
        val width = extractNumber("width")?.toInt()
        val height = extractNumber("height")?.toInt()

        return VideoMetadata(
            videoUrl = videoUrl,
            thumbnailUrl = thumb,
            durationSeconds = durationSeconds,
            width = width,
            height = height
        )
    }
}








