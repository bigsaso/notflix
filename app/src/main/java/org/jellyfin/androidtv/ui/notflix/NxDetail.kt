package org.jellyfin.androidtv.ui.notflix

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.Fragment
import androidx.fragment.compose.content
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.data.service.BackgroundService
import org.jellyfin.androidtv.ui.base.JellyfinTheme
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.navigation.Destinations
import org.jellyfin.androidtv.ui.navigation.NavigationRepository
import org.jellyfin.androidtv.util.apiclient.getUrl
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.PersonKind
import org.jellyfin.sdk.model.serializer.toUUIDOrNull
import org.koin.compose.koinInject
import java.util.UUID

class NxDetailFragment : Fragment() {
	override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?) = content {
		val id = remember { arguments?.getString("ItemId")?.toUUIDOrNull() }
		JellyfinTheme {
			if (id != null) NxDetailScreen(id)
		}
	}
}

private val supportedKinds = setOf(BaseItemKind.MOVIE, BaseItemKind.SERIES, BaseItemKind.EPISODE, BaseItemKind.VIDEO, BaseItemKind.SEASON)

private sealed interface NxDetailTab {
	val label: String

	data class Season(val season: BaseItemDto) : NxDetailTab {
		override val label get() = season.name ?: "Season ${season.indexNumber ?: ""}"
	}

	data object MoreLikeThis : NxDetailTab {
		override val label = "More Like This"
	}

	data object Discover : NxDetailTab {
		override val label = "More to Discover"
	}

	data object Details : NxDetailTab {
		override val label = "Details"
	}
}

@Composable
fun NxDetailScreen(itemId: UUID) {
	val context = LocalContext.current
	val scope = rememberCoroutineScope()
	val navigation = koinInject<NavigationRepository>()
	val backgroundService = koinInject<BackgroundService>()

	var item by remember { mutableStateOf<BaseItemDto?>(null) }
	var series by remember { mutableStateOf<BaseItemDto?>(null) }
	var target by remember { mutableStateOf<BaseItemDto?>(null) }
	var seasons by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
	var tab by remember { mutableStateOf<NxDetailTab?>(null) }
	var episodes by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
	var similar by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
	var discover by remember { mutableStateOf<List<SeerrTitle>>(emptyList()) }
	var favorite by remember { mutableStateOf(false) }
	var played by remember { mutableStateOf(false) }
	var status by remember { mutableStateOf<String?>(null) }
	var showSubtitles by remember { mutableStateOf(false) }
	val playFocus = remember { FocusRequester() }

	LaunchedEffect(itemId) {
		backgroundService.clearBackgrounds()
		val loaded = NxData.item(itemId)
		if (loaded == null) {
			context.nxToast("Couldn't load this title")
			NxNav.back()
			return@LaunchedEffect
		}
		if (loaded.type !in supportedKinds) {
			navigation.navigate(Destinations.legacyItemDetails(itemId), true)
			return@LaunchedEffect
		}

		// Seasons open their series, with that season selected
		val main = if (loaded.type == BaseItemKind.SEASON) loaded.seriesId?.let { NxData.item(it) } ?: loaded else loaded
		item = main
		favorite = main.userData?.isFavorite == true
		played = main.userData?.played == true

		val seriesId = when (main.type) {
			BaseItemKind.SERIES -> main.id
			BaseItemKind.EPISODE -> main.seriesId
			else -> null
		}
		if (seriesId != null) {
			series = if (main.type == BaseItemKind.SERIES) main else NxData.item(seriesId)
			seasons = NxData.seasons(seriesId)
		}

		target = when (main.type) {
			BaseItemKind.SERIES -> seriesId?.let { NxData.nextUpFor(it) ?: NxData.firstEpisode(it) }
			else -> main
		}

		val preferredSeasonId = when (loaded.type) {
			BaseItemKind.SEASON -> loaded.id
			BaseItemKind.EPISODE -> loaded.seasonId
			else -> target?.seasonId
		}
		tab = seasons.firstOrNull { it.id == preferredSeasonId }?.let { NxDetailTab.Season(it) }
			?: seasons.firstOrNull()?.let { NxDetailTab.Season(it) }
			?: NxDetailTab.MoreLikeThis

		similar = NxData.similar(series?.id ?: main.id)
		runCatching { playFocus.requestFocus() }

		// Titles you don't own yet, from Seerr
		val tmdb = NxData.tmdbIdOf(series ?: main)
		if (tmdb != null && NxSeerr.isConfigured(context)) {
			val type = if (series != null) "tv" else "movie"
			discover = NxSeerr.recommendations(type, tmdb).filterNot { it.available }
		}
	}

	// Fetch subtitles automatically when the title has none
	LaunchedEffect(target?.id) {
		val video = target ?: return@LaunchedEffect
		val hasSubs = video.mediaStreams.orEmpty().any { it.type == MediaStreamType.SUBTITLE }
		if (!hasSubs && video.mediaStreams != null && NxPrefs.autoSubtitles(context)) {
			status = "Looking for ${NxPrefs.languageName(NxPrefs.language(context))} subtitles…"
			status = NxSubs.autoFetch(context, video.id) ?: "No subtitles found on OpenSubtitles"
		} else if (hasSubs) {
			val langs = video.mediaStreams.orEmpty()
				.filter { it.type == MediaStreamType.SUBTITLE }
				.mapNotNull { it.displayTitle?.substringBefore(" ") }
				.distinct()
				.take(3)
			status = "Subtitles: ${langs.joinToString(", ")}"
		}
	}

	LaunchedEffect(tab) {
		val season = (tab as? NxDetailTab.Season)?.season ?: return@LaunchedEffect
		val sid = series?.id ?: return@LaunchedEffect
		episodes = NxData.episodes(sid, season.id)
	}

	val scrollState = rememberScrollState()
	var headerFocused by remember { mutableStateOf(false) }
	val backFocus = remember { FocusRequester() }
	// Back: first to the header, then leave. The subtitle panel closes first.
	BackHandler(enabled = !headerFocused) {
		scope.launch { scrollState.animateScrollTo(0) }
		runCatching { backFocus.requestFocus() }
	}
	BackHandler(enabled = showSubtitles) { showSubtitles = false }

	val main = item
	Box(Modifier.fillMaxSize().background(Nx.Bg)) {
		NxBackdrop(series ?: main, 410.dp)
		if (main == null) return@Box

		Column(
			Modifier
				.fillMaxSize()
				.verticalScroll(scrollState)
		) {
			Row(
				verticalAlignment = Alignment.CenterVertically,
				modifier = Modifier
					.fillMaxWidth()
					.padding(start = Nx.Pad, end = Nx.Pad, top = 22.dp)
					.onFocusChanged { headerFocused = it.hasFocus },
			) {
				NxBackPill(onClick = { NxNav.back() }, modifier = Modifier.focusRequester(backFocus))
				Spacer(Modifier.weight(1f))
				NxBrand(22.sp)
			}

			Column(
				verticalArrangement = Arrangement.spacedBy(8.dp),
				modifier = Modifier
					.padding(start = Nx.Pad, top = 26.dp)
					.width(460.dp),
			) {
				val genre = (series ?: main).genres.orEmpty().firstOrNull()
				val label = when (main.type) {
					BaseItemKind.SERIES -> listOfNotNull("SERIES", genre?.uppercase()).joinToString(" · ")
					BaseItemKind.EPISODE -> listOfNotNull(main.episodeCode(), main.name?.uppercase()).joinToString(" · ")
					else -> listOfNotNull("MOVIE", genre?.uppercase()).joinToString(" · ")
				}
				Text(label, color = Nx.Accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp, maxLines = 1)
				NxTitleArt(series ?: main, maxHeight = 80.dp, fontSize = 68.sp)

				val video = target ?: main
				NxMetaRow(
					parts = listOfNotNull(
						(series ?: main).productionYear?.toString(),
						if (main.type == BaseItemKind.SERIES) seasons.size.takeIf { it > 0 }?.let { if (it == 1) "1 season" else "$it seasons" } else main.runtimeText(),
					) + video.qualityTags(),
					rating = (series ?: main).officialRating,
				)
				Text(
					main.overview.orEmpty(),
					color = Nx.Muted,
					fontSize = 13.sp,
					lineHeight = 19.sp,
					maxLines = 4,
					overflow = TextOverflow.Ellipsis,
					modifier = Modifier.widthIn(max = 390.dp),
				)
				val cast = (series ?: main).people.orEmpty().filter { it.type == PersonKind.ACTOR }.take(3).mapNotNull { it.name }
				if (cast.isNotEmpty()) Text("Starring ${cast.joinToString(", ")}", color = Nx.Dim, fontSize = 10.5.sp, maxLines = 1)

				Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.padding(top = 5.dp)) {
					val resumable = (video.userData?.playbackPositionTicks ?: 0) > 0
					val code = if (main.type == BaseItemKind.SERIES) video.episodeCode() else null
					NxButton(
						text = listOfNotNull(if (resumable) "Resume" else "Play", code).joinToString(" "),
						icon = R.drawable.nx_play,
						primary = true,
						onClick = { NxNav.play(context, video) },
						modifier = Modifier.focusRequester(playFocus),
					)
					if (resumable) {
						NxButton(text = "Restart", icon = R.drawable.nx_replay, onClick = { NxNav.playFromStart(context, video) })
					}
					NxButton(
						text = "My List",
						icon = if (favorite) R.drawable.nx_check else R.drawable.nx_plus,
						onClick = {
							scope.launch {
								val next = !favorite
								if (NxData.setFavorite(main.id, next)) favorite = next
							}
						},
					)
					NxButton(text = "Subtitles", icon = R.drawable.nx_cc, onClick = { showSubtitles = true })
					NxButton(
						text = null,
						icon = R.drawable.nx_check,
						accent = played,
						onClick = {
							scope.launch {
								val next = !played
								if (NxData.setPlayed(main.id, next)) played = next
							}
						},
					)
				}
				status?.let { Text(it, color = Nx.Faint, fontSize = 10.sp, modifier = Modifier.padding(top = 1.dp)) }
			}

			// Tabs
			val tabs = seasons.map { NxDetailTab.Season(it) } + NxDetailTab.MoreLikeThis +
				listOfNotNull(if (discover.isNotEmpty()) NxDetailTab.Discover else null) + NxDetailTab.Details
			Row(
				horizontalArrangement = Arrangement.spacedBy(10.dp),
				modifier = Modifier.padding(start = Nx.Pad - 8.dp, top = 22.dp, bottom = 8.dp),
			) {
				tabs.forEach { option ->
					NxFocusable(onClick = { tab = option }, onFocus = { tab = option }) { focused ->
						val selected = option == tab
						Column(
							horizontalAlignment = Alignment.CenterHorizontally,
							modifier = Modifier
								.clip(RoundedCornerShape(5.dp))
								.background(if (focused) Color.White else Color.Transparent)
								.padding(horizontal = 8.dp, vertical = 4.dp),
						) {
							Text(
								option.label,
								color = when {
									focused -> Nx.Bg
									selected -> Color.White
									else -> Nx.Dim
								},
								fontSize = 13.sp,
								fontWeight = FontWeight.SemiBold,
							)
							Box(
								Modifier
									.padding(top = 4.dp)
									.width(if (selected && !focused) 30.dp else 0.dp)
									.height(1.5.dp)
									.background(Nx.Accent)
							)
						}
					}
				}
			}

			when (val current = tab) {
				is NxDetailTab.Season -> LazyRow(
					horizontalArrangement = Arrangement.spacedBy(12.dp),
					contentPadding = PaddingValues(horizontal = Nx.Pad, vertical = 6.dp),
					modifier = Modifier.padding(bottom = 30.dp),
				) {
					items(episodes, key = { it.id }) { episode ->
						NxEpisodeCard(episode, onClick = { NxNav.play(context, episode) })
					}
				}

				NxDetailTab.MoreLikeThis -> LazyRow(
					horizontalArrangement = Arrangement.spacedBy(12.dp),
					contentPadding = PaddingValues(horizontal = Nx.Pad, vertical = 6.dp),
					modifier = Modifier.padding(bottom = 30.dp),
				) {
					if (similar.isEmpty()) item { Text("No similar titles found", color = Nx.Faint, fontSize = 12.sp) }
					items(similar, key = { it.id }) { other ->
						NxLandscapeCard(other, onClick = { NxNav.details(other) })
					}
				}

				NxDetailTab.Discover -> LazyRow(
					horizontalArrangement = Arrangement.spacedBy(12.dp),
					contentPadding = PaddingValues(horizontal = Nx.Pad, vertical = 6.dp),
					modifier = Modifier.padding(bottom = 30.dp),
				) {
					items(discover, key = { "${it.mediaType}-${it.tmdbId}" }) { title ->
						NxSeerrCard(title, onClick = { scope.launch { NxSeerrNav.open(title) } })
					}
				}

				NxDetailTab.Details -> NxDetailsText(series ?: main, target ?: main)
				null -> Unit
			}
		}

		if (showSubtitles) {
			val video = target ?: main
			Box(
				Modifier
					.fillMaxSize()
					.background(Color(0x99000000))
			) {
				NxPanel(
					title = "Subtitles",
					modifier = Modifier
						.align(Alignment.TopEnd)
						.padding(top = 75.dp, end = Nx.Pad),
				) {
					Text(
						video.episodeCode()?.let { "For $it · ${video.name.orEmpty()}" } ?: "Search OpenSubtitles for this title",
						color = Nx.Faint,
						fontSize = 10.sp,
						modifier = Modifier.padding(bottom = 6.dp),
					)
					NxOpenSubtitlesList(
						itemId = video.id,
						onDownloaded = {
							status = it
							showSubtitles = false
						},
					)
				}
			}
		}
	}
}

@Composable
private fun NxEpisodeCard(episode: BaseItemDto, onClick: () -> Unit) {
	val api = koinInject<ApiClient>()
	val url = remember(episode.id) { episode.episodeStill()?.getUrl(api, maxWidth = 480) }
	NxFocusable(onClick = onClick, modifier = Modifier.width(160.dp)) { focused ->
		Column {
			Box(
				Modifier
					.scale(if (focused) 1.05f else 1f)
					.nxRing(focused, Nx.Radius, 2.dp)
					.width(160.dp)
					.height(90.dp)
					.clip(Nx.Radius)
			) {
				NxImage(url, Modifier.fillMaxSize())
				Box(
					Modifier
						.padding(6.dp)
						.clip(RoundedCornerShape(3.dp))
						.background(Color(0x99000000))
						.padding(horizontal = 5.dp, vertical = 1.dp)
				) { Text("E${episode.indexNumber ?: "?"}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
				val pct = when {
					episode.userData?.played == true -> 100.0
					else -> episode.userData?.playedPercentage ?: 0.0
				}
				if (pct > 0) NxProgressBar((pct / 100).toFloat(), Modifier.align(Alignment.BottomStart))
			}
			Text(
				episode.name.orEmpty(),
				color = Nx.Text,
				fontSize = 11.sp,
				fontWeight = FontWeight.SemiBold,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis,
				modifier = Modifier.padding(top = 6.dp),
			)
			episode.runtimeText()?.let { Text(it, color = Nx.Faint, fontSize = 9.sp) }
		}
	}
}

@Composable
private fun NxDetailsText(main: BaseItemDto, video: BaseItemDto) {
	val streams = video.mediaStreams.orEmpty()
	val lines = listOfNotNull(
		main.genres?.takeIf { it.isNotEmpty() }?.let { "Genres" to it.joinToString(", ") },
		main.studios?.takeIf { it.isNotEmpty() }?.let { "Studio" to it.mapNotNull { s -> s.name }.joinToString(", ") },
		main.people?.filter { it.type == PersonKind.DIRECTOR }?.takeIf { it.isNotEmpty() }?.let { "Directed by" to it.mapNotNull { p -> p.name }.joinToString(", ") },
		main.people?.filter { it.type == PersonKind.ACTOR }?.takeIf { it.isNotEmpty() }?.let { "Cast" to it.take(8).mapNotNull { p -> p.name }.joinToString(", ") },
		streams.filter { it.type == MediaStreamType.AUDIO }.takeIf { it.isNotEmpty() }?.let { "Audio" to it.mapNotNull { s -> s.displayTitle }.take(4).joinToString(", ") },
		streams.filter { it.type == MediaStreamType.SUBTITLE }.takeIf { it.isNotEmpty() }?.let { "Subtitles" to it.mapNotNull { s -> s.displayTitle }.take(4).joinToString(", ") },
	)
	NxFocusable(onClick = {}, modifier = Modifier.padding(start = Nx.Pad, end = Nx.Pad, bottom = 30.dp)) {
		Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
			lines.forEach { (label, value) ->
				Row {
					Text(label, color = Nx.Faint, fontSize = 11.sp, modifier = Modifier.width(110.dp))
					Text(value, color = Nx.Muted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
				}
			}
			if (lines.isEmpty()) Text("No extra details", color = Nx.Faint, fontSize = 11.sp)
		}
	}
}

/** "4K", "HDR", "5.1" style tags from the media streams. */
fun BaseItemDto.qualityTags(): List<String> {
	val streams = mediaStreams.orEmpty()
	val video = streams.firstOrNull { it.type == MediaStreamType.VIDEO }
	val audio = streams.firstOrNull { it.type == MediaStreamType.AUDIO }
	return listOfNotNull(
		video?.width?.let {
			when {
				it >= 3800 -> "4K"
				it >= 1900 -> "HD"
				else -> null
			}
		},
		video?.videoRange?.toString()?.takeIf { it.contains("HDR", ignoreCase = true) }?.let { "HDR" },
		audio?.let {
			when {
				(it.title ?: it.displayTitle).orEmpty().contains("atmos", ignoreCase = true) -> "Atmos"
				(it.channels ?: 0) >= 8 -> "7.1"
				(it.channels ?: 0) >= 6 -> "5.1"
				else -> null
			}
		},
	)
}
