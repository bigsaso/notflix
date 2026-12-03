package org.jellyfin.androidtv.ui.notflix

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.jellyfin.sdk.model.serializer.toUUIDOrNull
import org.koin.java.KoinJavaComponent
import timber.log.Timber
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

/** A movie or show as Seerr (TMDB) knows it, with its availability on the media server. */
data class SeerrTitle(
	val tmdbId: Int,
	val mediaType: String,
	val title: String,
	val year: String?,
	val overview: String?,
	val posterPath: String?,
	val backdropPath: String?,
	val rating: Double?,
	val status: Int,
	val jellyfinId: UUID?,
) {
	val isTv get() = mediaType == "tv"
	val available get() = status == STATUS_AVAILABLE || status == STATUS_PARTIAL
	val requested get() = status == STATUS_PENDING || status == STATUS_PROCESSING

	val statusLabel: String
		get() = when {
			status == STATUS_AVAILABLE -> "In library"
			status == STATUS_PARTIAL -> "Partly in library"
			requested -> "Requested"
			else -> "Request"
		}

	fun posterUrl() = posterPath?.let { "https://image.tmdb.org/t/p/w300$it" }
	fun backdropUrl(width: Int = 780) = backdropPath?.let { "https://image.tmdb.org/t/p/w$width$it" } ?: posterPath?.let { "https://image.tmdb.org/t/p/w500$it" }

	companion object {
		const val STATUS_PENDING = 2
		const val STATUS_PROCESSING = 3
		const val STATUS_PARTIAL = 4
		const val STATUS_AVAILABLE = 5
	}
}

data class SeerrDetails(
	val title: SeerrTitle,
	val runtime: Int?,
	val seasons: Int?,
	val genres: List<String>,
	val cast: List<String>,
)

/** Minimal Seerr client (works with Seerr, Jellyseerr and Overseerr). */
object NxSeerr {
	private val json = Json { ignoreUnknownKeys = true }
	private val context: Context get() = KoinJavaComponent.get(Context::class.java)
	private fun prefs(context: Context) = context.getSharedPreferences("notflix", Context.MODE_PRIVATE)

	fun url(context: Context) = prefs(context).getString("seerr_url", "").orEmpty()
	fun apiKey(context: Context) = prefs(context).getString("seerr_key", "").orEmpty()
	fun save(context: Context, url: String, apiKey: String) = prefs(context).edit()
		.putString("seerr_url", url.trim().trimEnd('/'))
		.putString("seerr_key", apiKey.trim())
		.apply()

	fun isConfigured(context: Context = this.context) = url(context).isNotBlank() && apiKey(context).isNotBlank()

	class SeerrException(message: String) : Exception(message)

	private suspend fun call(path: String, method: String = "GET", body: JsonObject? = null): JsonElement = withContext(Dispatchers.IO) {
		val base = url(context).let { if (it.startsWith("http")) it else "http://$it" }
		val connection = URL("$base/api/v1$path").openConnection() as HttpURLConnection
		try {
			connection.requestMethod = method
			connection.connectTimeout = 8_000
			connection.readTimeout = 12_000
			connection.setRequestProperty("X-Api-Key", apiKey(context))
			connection.setRequestProperty("Accept", "application/json")
			if (body != null) {
				connection.doOutput = true
				connection.setRequestProperty("Content-Type", "application/json")
				connection.outputStream.use { it.write(body.toString().toByteArray()) }
			}
			val code = connection.responseCode
			val stream = if (code in 200..299) connection.inputStream else connection.errorStream
			val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
			if (code !in 200..299) {
				val message = runCatching { json.parseToJsonElement(text).jsonObject["message"]?.jsonPrimitive?.contentOrNull }.getOrNull()
				throw SeerrException(message ?: "Seerr returned HTTP $code")
			}
			if (text.isBlank()) JsonNull else json.parseToJsonElement(text)
		} finally {
			connection.disconnect()
		}
	}

	private suspend fun <T> safe(default: T, block: suspend () -> T): T = try {
		block()
	} catch (error: Exception) {
		Timber.w(error, "Seerr request failed")
		default
	}

	private fun JsonObject.str(key: String) = (this[key] as? JsonPrimitive)?.contentOrNull?.ifBlank { null }
	private fun JsonObject.int(key: String) = (this[key] as? JsonPrimitive)?.intOrNull
	private fun JsonObject.dbl(key: String) = (this[key] as? JsonPrimitive)?.doubleOrNull

	private fun parseTitle(obj: JsonObject, fallbackType: String? = null): SeerrTitle? {
		val type = obj.str("mediaType") ?: fallbackType ?: return null
		if (type != "movie" && type != "tv") return null
		val id = obj.int("id") ?: return null
		val info = obj["mediaInfo"] as? JsonObject
		return SeerrTitle(
			tmdbId = id,
			mediaType = type,
			title = obj.str("title") ?: obj.str("name") ?: return null,
			year = (obj.str("releaseDate") ?: obj.str("firstAirDate"))?.take(4),
			overview = obj.str("overview"),
			posterPath = obj.str("posterPath"),
			backdropPath = obj.str("backdropPath"),
			rating = obj.dbl("voteAverage")?.takeIf { it > 0 },
			status = info?.int("status") ?: 0,
			jellyfinId = info?.str("jellyfinMediaId")?.toUUIDOrNull(),
		)
	}

	private fun parseResults(element: JsonElement, fallbackType: String? = null): List<SeerrTitle> =
		((element as? JsonObject)?.get("results") as? JsonArray).orEmpty()
			.mapNotNull { (it as? JsonObject)?.let { obj -> parseTitle(obj, fallbackType) } }

	/** Returns the Seerr user name, or throws with a readable message. */
	suspend fun test(): String {
		val me = call("/auth/me").jsonObject
		return me.str("displayName") ?: me.str("username") ?: me.str("email") ?: "Seerr"
	}

	suspend fun trending(page: Int = 1) = safe(emptyList()) { parseResults(call("/discover/trending?page=$page")) }
	suspend fun popularMovies(page: Int = 1) = safe(emptyList()) { parseResults(call("/discover/movies?page=$page"), "movie") }
	suspend fun popularTv(page: Int = 1) = safe(emptyList()) { parseResults(call("/discover/tv?page=$page"), "tv") }
	suspend fun upcomingMovies(page: Int = 1) = safe(emptyList()) { parseResults(call("/discover/movies/upcoming?page=$page"), "movie") }

	suspend fun recommendations(mediaType: String, tmdbId: Int) = safe(emptyList()) {
		parseResults(call("/$mediaType/$tmdbId/recommendations?page=1"), mediaType)
	}

	suspend fun search(query: String) = safe(emptyList()) {
		val encoded = URLEncoder.encode(query, "UTF-8").replace("+", "%20")
		parseResults(call("/search?query=$encoded&page=1"))
	}

	suspend fun details(mediaType: String, tmdbId: Int): SeerrDetails? = safe(null) {
		val obj = call("/$mediaType/$tmdbId").jsonObject
		val title = parseTitle(obj, mediaType) ?: return@safe null
		SeerrDetails(
			title = title,
			runtime = obj.int("runtime") ?: ((obj["episodeRunTime"] as? JsonArray)?.firstOrNull() as? JsonPrimitive)?.intOrNull,
			seasons = obj.int("numberOfSeasons"),
			genres = ((obj["genres"] as? JsonArray).orEmpty()).mapNotNull { (it as? JsonObject)?.str("name") },
			cast = (((obj["credits"] as? JsonObject)?.get("cast") as? JsonArray).orEmpty())
				.take(4).mapNotNull { (it as? JsonObject)?.str("name") },
		)
	}

	/** Request a title. TV shows request every season. */
	suspend fun request(title: SeerrTitle) {
		val body = buildJsonObject {
			put("mediaType", title.mediaType)
			put("mediaId", title.tmdbId)
			if (title.isTv) put("seasons", "all")
		}
		call("/request", "POST", body)
	}
}
