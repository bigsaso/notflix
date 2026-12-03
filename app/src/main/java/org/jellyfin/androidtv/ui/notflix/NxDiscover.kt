package org.jellyfin.androidtv.ui.notflix

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import org.koin.compose.koinInject
import org.koin.java.KoinJavaComponent

/** Open a Seerr title: the library copy when it's there, otherwise the Seerr page. */
object NxSeerrNav {
	private val navigation: NavigationRepository get() = KoinJavaComponent.get(NavigationRepository::class.java)

	suspend fun open(title: SeerrTitle) {
		val localId = title.jellyfinId ?: if (title.available) NxData.findByTmdb(title)?.id else null
		if (localId != null) navigation.navigate(Destinations.itemDetails(localId))
		else navigation.navigate(Destinations.seerrDetails(title.mediaType, title.tmdbId))
	}
}

@Composable
fun NxStatusChip(title: SeerrTitle, modifier: Modifier = Modifier) {
	val (bg, fg) = when {
		title.available -> Color(0xFF2F9E6A) to Color.White
		title.requested -> Color(0xFF5B5B66) to Color.White
		else -> Nx.Accent to Nx.Bg
	}
	Box(
		modifier
			.clip(RoundedCornerShape(3.dp))
			.background(bg)
			.padding(horizontal = 6.dp, vertical = 2.dp)
	) {
		Text(title.statusLabel.uppercase(), color = fg, fontSize = 7.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
	}
}

/** 16:9 card for a Seerr title, styled like the library cards. */
@Composable
fun NxSeerrCard(
	title: SeerrTitle,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	width: Dp = 160.dp,
	onFocus: () -> Unit = {},
) {
	NxFocusable(onClick = onClick, onFocus = onFocus, modifier = modifier) { focused ->
		Box(
			modifier = Modifier
				.scale(if (focused) 1.05f else 1f)
				.nxRing(focused, Nx.Radius, width = 2.dp)
				.width(width)
				.height(width * 9 / 16)
				.clip(Nx.Radius),
		) {
			NxImage(title.backdropUrl(300), Modifier.fillMaxSize())
			Column(
				modifier = Modifier
					.align(Alignment.BottomStart)
					.fillMaxWidth()
					.background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xC7000000))))
					.padding(start = 8.dp, end = 8.dp, top = 17.dp, bottom = 8.dp),
			) {
				Text(title.title, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
				Text(
					listOfNotNull(if (title.isTv) "Series" else "Movie", title.year).joinToString(" · "),
					color = Color(0xFFCFCFD6),
					fontSize = 8.5.sp,
					maxLines = 1,
				)
			}
			NxStatusChip(title, Modifier.align(Alignment.TopEnd).padding(6.dp))
		}
	}
}

/** 2:3 poster for a Seerr title (search results). */
@Composable
fun NxSeerrPoster(title: SeerrTitle, onClick: () -> Unit, width: Dp = 95.dp) {
	NxFocusable(onClick = onClick, modifier = Modifier.width(width)) { focused ->
		Column {
			Box(
				Modifier
					.scale(if (focused) 1.06f else 1f)
					.nxRing(focused, Nx.Radius, 2.dp)
					.width(width)
					.height(width * 3 / 2)
					.clip(Nx.Radius)
			) {
				NxImage(title.posterUrl(), Modifier.fillMaxSize())
				NxStatusChip(title, Modifier.padding(5.dp))
			}
			Text(
				title.title,
				color = if (focused) Color.White else Nx.Text,
				fontSize = 10.5.sp,
				fontWeight = FontWeight.SemiBold,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis,
				modifier = Modifier.padding(top = 5.dp),
			)
			Text(listOfNotNull(if (title.isTv) "Series" else "Movie", title.year).joinToString(" · "), color = Nx.Faint, fontSize = 8.5.sp, maxLines = 1)
		}
	}
}

/** Row of Seerr titles with a section title. */
@Composable
fun NxSeerrRow(label: String, titles: List<SeerrTitle>, onFocus: (SeerrTitle) -> Unit = {}) {
	val scope = rememberCoroutineScope()
	Column {
		NxSectionTitle(label, Modifier.padding(start = Nx.Pad, bottom = 7.dp))
		LazyRow(
			horizontalArrangement = Arrangement.spacedBy(12.dp),
			contentPadding = PaddingValues(horizontal = Nx.Pad, vertical = 6.dp),
		) {
			items(titles, key = { "${it.mediaType}-${it.tmdbId}" }) { title ->
				NxSeerrCard(title, onClick = { scope.launch { NxSeerrNav.open(title) } }, onFocus = { onFocus(title) })
			}
		}
	}
}

class NxSeerrDetailFragment : Fragment() {
	override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?) = content {
		val type = remember { arguments?.getString("MediaType") ?: "movie" }
		val id = remember { arguments?.getInt("TmdbId") ?: 0 }
		JellyfinTheme { NxSeerrDetailScreen(type, id) }
	}
}

@Composable
fun NxSeerrDetailScreen(mediaType: String, tmdbId: Int) {
	val context = LocalContext.current
	val scope = rememberCoroutineScope()
	val backgroundService = koinInject<BackgroundService>()
	var details by remember { mutableStateOf<SeerrDetails?>(null) }
	var similar by remember { mutableStateOf<List<SeerrTitle>>(emptyList()) }
	var requesting by remember { mutableStateOf(false) }
	var status by remember { mutableStateOf<String?>(null) }
	var failed by remember { mutableStateOf(false) }
	val primaryFocus = remember { FocusRequester() }

	LaunchedEffect(mediaType, tmdbId) {
		backgroundService.clearBackgrounds()
		details = NxSeerr.details(mediaType, tmdbId)
		failed = details == null
		similar = NxSeerr.recommendations(mediaType, tmdbId)
		runCatching { primaryFocus.requestFocus() }
	}

	Box(Modifier.fillMaxSize().background(Nx.Bg)) {
		val d = details
		NxBackdropUrl(d?.title?.backdropUrl(1280), 410.dp)
		Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
			Row(
				verticalAlignment = Alignment.CenterVertically,
				modifier = Modifier
					.fillMaxWidth()
					.padding(start = Nx.Pad, end = Nx.Pad, top = 22.dp),
			) {
				NxBackPill(onClick = { NxNav.back() })
				Spacer(Modifier.weight(1f))
				NxBrand(22.sp)
			}

			if (d == null) {
				Text(
					if (failed) "Couldn't load this title from Seerr" else "Loading…",
					color = Nx.Faint,
					fontSize = 13.sp,
					modifier = Modifier.padding(start = Nx.Pad, top = 40.dp),
				)
				return@Column
			}
			val title = d.title

			Column(
				verticalArrangement = Arrangement.spacedBy(8.dp),
				modifier = Modifier
					.padding(start = Nx.Pad, top = 30.dp)
					.width(460.dp),
			) {
				Text(
					listOfNotNull(if (title.isTv) "SERIES" else "MOVIE", d.genres.firstOrNull()?.uppercase()).joinToString(" · "),
					color = Nx.Accent,
					fontSize = 10.sp,
					fontWeight = FontWeight.SemiBold,
					letterSpacing = 1.4.sp,
				)
				Text(
					title.title,
					fontFamily = Nx.Bebas,
					fontSize = 64.sp,
					lineHeight = 60.sp,
					color = Nx.Text,
					maxLines = 2,
					overflow = TextOverflow.Ellipsis,
				)
				Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
					NxMetaRow(
						parts = listOfNotNull(
							title.year,
							if (title.isTv) d.seasons?.let { if (it == 1) "1 season" else "$it seasons" } else d.runtime?.let { formatMinutes(it.toLong()) },
							title.rating?.let { "★ %.1f".format(it) },
						),
						rating = null,
					)
					NxStatusChip(title)
				}
				Text(
					title.overview.orEmpty(),
					color = Nx.Muted,
					fontSize = 13.sp,
					lineHeight = 19.sp,
					maxLines = 4,
					overflow = TextOverflow.Ellipsis,
					modifier = Modifier.widthIn(max = 390.dp),
				)
				if (d.cast.isNotEmpty()) Text("Starring ${d.cast.joinToString(", ")}", color = Nx.Dim, fontSize = 10.5.sp, maxLines = 1)

				Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.padding(top = 5.dp)) {
					when {
						title.available -> NxButton(
							text = "Open in library",
							icon = R.drawable.nx_play,
							primary = true,
							onClick = { scope.launch { NxSeerrNav.open(title) } },
							modifier = Modifier.focusRequester(primaryFocus),
						)

						title.requested -> NxButton(
							text = "Requested",
							icon = R.drawable.nx_check,
							onClick = { context.nxToast("Already requested. It'll show up in your library when it's ready.") },
							modifier = Modifier.focusRequester(primaryFocus),
						)

						else -> NxButton(
							text = when {
								requesting -> "Requesting…"
								title.isTv -> "Request all seasons"
								else -> "Request"
							},
							icon = R.drawable.nx_plus,
							accent = true,
							onClick = {
								if (requesting) return@NxButton
								requesting = true
								scope.launch {
									status = try {
										NxSeerr.request(title)
										details = d.copy(title = title.copy(status = SeerrTitle.STATUS_PENDING))
										"Requested. It'll show up in your library when it's ready."
									} catch (error: Exception) {
										"Request failed: ${error.message ?: "unknown error"}"
									}
									requesting = false
								}
							},
							modifier = Modifier.focusRequester(primaryFocus),
						)
					}
				}
				status?.let { Text(it, color = Nx.Faint, fontSize = 10.sp) }
			}

			if (similar.isNotEmpty()) {
				Box(Modifier.padding(top = 22.dp, bottom = 30.dp)) {
					NxSeerrRow("More Like This", similar)
				}
			}
		}
	}
}

/** Backdrop from a URL with the same fades as [NxBackdrop]. */
@Composable
fun NxBackdropUrl(url: String?, height: Dp, modifier: Modifier = Modifier) {
	Box(modifier.fillMaxWidth().height(height)) {
		if (url != null) {
			NxImage(
				url,
				Modifier
					.align(Alignment.TopEnd)
					.fillMaxWidth(0.78f)
					.height(height),
			)
		}
		Box(
			Modifier
				.fillMaxSize()
				.background(Brush.horizontalGradient(0f to Nx.Bg, 0.24f to Nx.Bg, 0.42f to Nx.Bg.copy(alpha = 0.75f), 0.7f to Color.Transparent))
		)
		Box(
			Modifier
				.fillMaxSize()
				.background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Nx.Bg))
		)
	}
}

fun Context.seerrNotConfiguredMessage() = "Connect Seerr in Settings → Seerr to discover and request new titles."
