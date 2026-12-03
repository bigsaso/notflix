package org.jellyfin.androidtv.ui.notflix

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.subtitleApi
import org.jellyfin.sdk.model.api.RemoteSubtitleInfo
import org.koin.java.KoinJavaComponent
import timber.log.Timber
import java.util.UUID

/** Notflix-only preferences. */
object NxPrefs {
	private fun prefs(context: Context) = context.getSharedPreferences("notflix", Context.MODE_PRIVATE)

	val languages = listOf(
		"eng" to "English",
		"ita" to "Italian",
		"spa" to "Spanish",
		"fre" to "French",
		"ger" to "German",
		"por" to "Portuguese",
	)

	fun autoSubtitles(context: Context) = prefs(context).getBoolean("auto_subtitles", true)
	fun setAutoSubtitles(context: Context, value: Boolean) = prefs(context).edit().putBoolean("auto_subtitles", value).apply()

	fun language(context: Context) = prefs(context).getString("subtitle_language", "eng") ?: "eng"
	fun setLanguage(context: Context, value: String) = prefs(context).edit().putString("subtitle_language", value).apply()
	fun languageName(code: String) = languages.firstOrNull { it.first == code }?.second ?: code

	fun preferSdh(context: Context) = prefs(context).getBoolean("prefer_sdh", false)
	fun setPreferSdh(context: Context, value: Boolean) = prefs(context).edit().putBoolean("prefer_sdh", value).apply()
}

/** OpenSubtitles through the Jellyfin server's subtitle plugin. */
object NxSubs {
	private val api: ApiClient get() = KoinJavaComponent.get(ApiClient::class.java)

	private fun RemoteSubtitleInfo.looksSdh(): Boolean {
		val text = name.orEmpty().lowercase()
		return "sdh" in text || ".hi." in text || "hearing" in text
	}

	suspend fun search(itemId: UUID, language: String, preferSdh: Boolean): List<RemoteSubtitleInfo> = withContext(Dispatchers.IO) {
		api.subtitleApi.searchRemoteSubtitles(itemId, language).content
			.filter { it.id != null }
			.sortedWith(
				compareByDescending<RemoteSubtitleInfo> { it.isHashMatch == true }
					.thenByDescending { it.looksSdh() == preferSdh }
					.thenByDescending { it.downloadCount ?: 0 }
			)
	}

	suspend fun download(itemId: UUID, subtitleId: String) = withContext(Dispatchers.IO) {
		api.subtitleApi.downloadRemoteSubtitles(itemId, subtitleId)
	}

	/** Find and download the best match. Returns a status line or null when nothing was found. */
	suspend fun autoFetch(context: Context, itemId: UUID): String? = try {
		val language = NxPrefs.language(context)
		val best = search(itemId, language, NxPrefs.preferSdh(context)).firstOrNull()
		if (best == null) null
		else {
			download(itemId, best.id!!)
			"Subtitles: ${NxPrefs.languageName(language)} found via OpenSubtitles"
		}
	} catch (error: Exception) {
		Timber.w(error, "Automatic subtitle search failed")
		null
	}
}

// ---- Panel UI (player side panel and detail popup) ----

@Composable
fun NxPanel(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
	Column(
		modifier = modifier
			.width(260.dp)
			.clip(RoundedCornerShape(9.dp))
			.background(Nx.Panel)
			.border(0.5.dp, Nx.FieldBorder, RoundedCornerShape(9.dp))
			.padding(14.dp),
	) {
		Text(title, color = Nx.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
		content()
	}
}

@Composable
fun NxPanelRow(
	label: String,
	tag: String?,
	selected: Boolean,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	dashed: Boolean = false,
	icon: Int? = null,
) {
	NxFocusable(onClick = onClick, modifier = modifier.padding(bottom = 4.dp)) { focused ->
		val bg = when {
			focused -> Color.White
			selected -> Color.White.copy(alpha = 0.16f)
			dashed -> Color.Transparent
			else -> Color.White.copy(alpha = 0.06f)
		}
		val fg = when {
			focused -> Nx.Bg
			dashed -> Nx.Accent
			else -> Nx.Text
		}
		Row(
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.spacedBy(7.dp),
			modifier = Modifier
				.fillMaxWidth()
				.height(34.dp)
				.clip(RoundedCornerShape(5.dp))
				.background(bg)
				.let { if (dashed && !focused) it.border(1.dp, Color(0xFF4A4A54), RoundedCornerShape(5.dp)) else it }
				.padding(horizontal = 9.dp),
		) {
			if (icon != null) NxIcon(icon, 13.dp, fg)
			Text(
				label,
				color = fg,
				fontSize = 12.sp,
				fontWeight = FontWeight.SemiBold,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis,
				modifier = Modifier.weight(1f),
			)
			if (!tag.isNullOrBlank()) Text(tag, color = if (focused) Color(0xFF33333B) else Nx.Dim, fontSize = 9.sp, maxLines = 1)
			if (selected) NxIcon(R.drawable.nx_check, 12.dp, fg)
		}
	}
}

/**
 * Search OpenSubtitles for [itemId] and let the user pick a result.
 * [onDownloaded] receives a short status line once a subtitle is saved on the server.
 */
@Composable
fun NxOpenSubtitlesList(
	itemId: UUID,
	onDownloaded: (String) -> Unit,
	modifier: Modifier = Modifier,
) {
	val context = androidx.compose.ui.platform.LocalContext.current
	val scope = rememberCoroutineScope()
	var language by remember { mutableStateOf(NxPrefs.language(context)) }
	var results by remember { mutableStateOf<List<RemoteSubtitleInfo>?>(null) }
	var status by remember { mutableStateOf("Searching…") }
	val firstFocus = remember { FocusRequester() }

	LaunchedEffect(itemId, language) {
		results = null
		status = "Searching OpenSubtitles…"
		results = try {
			NxSubs.search(itemId, language, NxPrefs.preferSdh(context))
		} catch (error: Exception) {
			Timber.w(error, "Subtitle search failed")
			status = "Search failed. Is the OpenSubtitles plugin set up on your server?"
			emptyList()
		}
		if (results?.isEmpty() == true && status.startsWith("Searching")) status = "No ${NxPrefs.languageName(language)} subtitles found"
		runCatching { firstFocus.requestFocus() }
	}

	Column(modifier) {
		NxPanelRow(
			label = "Language: ${NxPrefs.languageName(language)}",
			tag = "change",
			selected = false,
			onClick = {
				val codes = NxPrefs.languages.map { it.first }
				language = codes[(codes.indexOf(language) + 1) % codes.size]
			},
			modifier = Modifier.focusRequester(firstFocus),
		)
		val list = results
		if (list.isNullOrEmpty()) {
			Text(status, color = Nx.Faint, fontSize = 10.sp, modifier = Modifier.padding(vertical = 6.dp))
		} else {
			LazyColumn(Modifier.heightIn(max = 260.dp)) {
				items(list.take(25), key = { it.id!! }) { sub ->
					NxPanelRow(
						label = sub.name ?: NxPrefs.languageName(language),
						tag = listOfNotNull(
							if (sub.isHashMatch == true) "exact" else null,
							sub.downloadCount?.let { "↓$it" },
						).joinToString(" · "),
						selected = false,
						onClick = {
							scope.launch {
								status = "Downloading…"
								try {
									NxSubs.download(itemId, sub.id!!)
									onDownloaded("Subtitles: ${NxPrefs.languageName(language)} found via OpenSubtitles")
								} catch (error: Exception) {
									Timber.w(error, "Subtitle download failed")
									context.nxToast("Download failed")
								}
							}
						},
					)
				}
			}
		}
	}
}

@Composable
fun NxPanelSpacer() = Box(Modifier.height(4.dp))
