package org.jellyfin.androidtv.ui.notflix

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.activity.compose.BackHandler
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemSortBy
import org.koin.compose.koinInject
import org.koin.java.KoinJavaComponent
import java.time.LocalDate
import java.time.Month

// ---- Mixed rows ----

sealed interface NxCard {
	data class Local(val item: BaseItemDto) : NxCard
	data class Seerr(val title: SeerrTitle) : NxCard

	val key: String
		get() = when (this) {
			is Local -> "l-${item.id}"
			is Seerr -> "s-${title.mediaType}-${title.tmdbId}"
		}
}

sealed interface NxEndCard {
	data object LoadMore : NxEndCard
	data object None : NxEndCard
	class SeeAll(val onClick: () -> Unit) : NxEndCard
}

private fun List<BaseItemDto>.asCards() = map { NxCard.Local(it) }
private fun List<SeerrTitle>.asSeerrCards(hideAvailable: Boolean = true) =
	filterNot { hideAvailable && it.available }.map { NxCard.Seerr(it) }

@Composable
internal fun NxPagedRowView(row: NxRowData.Paged, onHero: (NxHero) -> Unit) {
	val context = LocalContext.current
	val scope = rememberCoroutineScope()
	val rowState = nxRowState(row.title)
	var pendingFocus by remember { mutableStateOf<String?>(null) }
	val loadFocus = remember { FocusRequester() }

	fun loadNext(focusNew: Boolean) {
		if (row.loading || row.exhausted) return
		row.loading = true
		scope.launch {
			val next = row.load(row.page)
			val existing = row.cards.orEmpty()
			val seen = existing.map { it.key }.toSet()
			val fresh = next.filter { it.key !in seen }
			row.cards = existing + fresh
			if (fresh.isEmpty()) row.exhausted = true
			row.page += 1
			row.loading = false
			// Keep the cursor in this row: move it to the first newly loaded title
			if (focusNew) pendingFocus = fresh.firstOrNull()?.key
		}
	}

	LaunchedEffect(row) { if (row.cards == null) loadNext(focusNew = false) }

	val list = row.cards ?: return
	if (list.isEmpty()) return

	LaunchedEffect(pendingFocus) {
		val target = pendingFocus ?: return@LaunchedEffect
		val index = list.indexOfFirst { it.key == target }
		if (index >= 0) {
			rowState.scrollToItem((index - 1).coerceAtLeast(0))
			kotlinx.coroutines.delay(40)
			runCatching { loadFocus.requestFocus() }
		}
		pendingFocus = null
	}

	Column {
		NxSectionTitle(row.title, Modifier.padding(start = Nx.Pad, bottom = 7.dp))
		LazyRow(
			state = rowState,
			horizontalArrangement = Arrangement.spacedBy(12.dp),
			contentPadding = PaddingValues(horizontal = Nx.Pad, vertical = 6.dp),
		) {
			itemsIndexed(list, key = { _, it -> it.key }) { index, card ->
				val mod = Modifier
					.nxRestore(row.title, card.key, index)
					.let { if (card.key == pendingFocus) it.focusRequester(loadFocus) else it }
				when (card) {
					is NxCard.Local -> NxLandscapeCard(
						item = card.item,
						modifier = mod,
						meta = if (row.playOnClick) card.item.continueMeta() else null,
						onFocus = { onHero(NxHero.Local(row.title, card.item)) },
						onClick = { if (row.playOnClick) NxNav.play(context, card.item) else NxNav.details(card.item) },
					)

					is NxCard.Seerr -> NxSeerrCard(
						card.title,
						modifier = mod,
						onFocus = { onHero(NxHero.Seerr(row.title, card.title)) },
						onClick = { scope.launch { NxSeerrNav.open(card.title) } },
					)
				}
			}
			when (val end = row.endCard) {
				is NxEndCard.SeeAll -> item(key = "end") {
					NxEndTile("See all", Modifier.nxRestore(row.title, "end", list.size), end.onClick)
				}
				NxEndCard.LoadMore -> item(key = "end") {
					NxEndTile(
						when {
							row.loading -> "Loading\u2026"
							row.exhausted -> "That's everything"
							else -> "Load more"
						},
						Modifier.nxRestore(row.title, "end", list.size),
					) { loadNext(focusNew = true) }
				}
				NxEndCard.None -> Unit
			}
		}
	}
}

@Composable
private fun NxEndTile(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
	NxFocusable(onClick = onClick, modifier = modifier) { focused ->
		Box(
			contentAlignment = Alignment.Center,
			modifier = Modifier
				.scale(if (focused) 1.05f else 1f)
				.width(160.dp)
				.height(90.dp)
				.clip(Nx.Radius)
				.background(if (focused) Color.White else Color.White.copy(alpha = 0.08f))
				.border(1.dp, if (focused) Color.White else Color(0xFF3A3A42), Nx.Radius),
		) {
			Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
				NxIcon(R.drawable.nx_plus, 20.dp, if (focused) Nx.Bg else Nx.Text)
				Text(label, color = if (focused) Nx.Bg else Nx.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
			}
		}
	}
}

// ---- Networks ----

data class NxNetwork(val id: Int, val name: String, val logoPath: String, val movieProvider: Int? = null) {
	val logoUrl get() = "https://image.tmdb.org/t/p/w500_filter(duotone,ffffff,bababa)$logoPath"
}

/** Same networks and order as Seerr's Discover page. */
val nxNetworks = listOf(
	NxNetwork(213, "Netflix", "/wwemzKWzjKYJFfCeiB57q3r4Bcm.png", 8),
	NxNetwork(2739, "Disney+", "/gJ8VX6JSu3ciXHuC2dDGAo2lvwM.png", 337),
	NxNetwork(1024, "Prime Video", "/ifhbNuuVnlwYy5oXA5VIb2YR8AZ.png", 9),
	NxNetwork(2552, "Apple TV+", "/4KAy34EHvRM25Ih8wb82AuGU7zJ.png", 350),
	NxNetwork(453, "Hulu", "/pqUTCleNUiTLAVlelGxUgWn1ELh.png", 15),
	NxNetwork(49, "HBO", "/tuomPhY2UtuPTqqFnKMVHvSb724.png", 1899),
	NxNetwork(4353, "Discovery+", "/1D1bS3Dyw4ScYnFWTlBOvJXC3nb.png", 510),
	NxNetwork(2, "ABC", "/ndAvF4JLsliGreX87jAc9GdjmJY.png"),
	NxNetwork(19, "FOX", "/1DSpHrWyOORkL9N2QHX7Adt31mQ.png"),
	NxNetwork(359, "Cinemax", "/6mSHSquNpfLgDdv6VnOOvC5Uz2h.png"),
	NxNetwork(174, "AMC", "/pmvRmATOCaDykE6JrVoeYxlFHw3.png", 526),
	NxNetwork(67, "Showtime", "/Allse9kbjiP6ExaQrnSpIhkurEi.png"),
	NxNetwork(318, "Starz", "/8GJjw3HHsAJYwIWKIPBPfqMxlEa.png", 43),
	NxNetwork(71, "The CW", "/ge9hzeaU7nMtQ4PjkFlc68dGAJ9.png"),
	NxNetwork(6, "NBC", "/o3OedEP0f9mfZr33jz2BfXOUK5.png"),
	NxNetwork(16, "CBS", "/nm8d7P7MJNiBLdgIzUK0gkuEA4r.png"),
	NxNetwork(4330, "Paramount+", "/fi83B1oztoS47xxcemFdPMhIzK.png", 531),
	NxNetwork(4, "BBC One", "/mVn7xESaTNmjBUyUtGNvDQd3CT1.png"),
	NxNetwork(56, "Cartoon Network", "/c5OC6oVCg6QP4eqzW6XIq17CQjI.png"),
	NxNetwork(80, "Adult Swim", "/9AKyspxVzywuaMuZ1Bvilu8sXly.png"),
	NxNetwork(13, "Nickelodeon", "/ikZXxg6GnwpzqiZbRPhJGaZapqB.png"),
	NxNetwork(3353, "Peacock", "/gIAcGTjKKr0KOHL5s4O36roJ8p7.png", 386),
)

@Composable
internal fun NxNetworksRowView(title: String) {
	val navigation = koinInject<NavigationRepository>()
	Column {
		NxSectionTitle(title, Modifier.padding(start = Nx.Pad, bottom = 7.dp))
		LazyRow(
			state = nxRowState(title),
			horizontalArrangement = Arrangement.spacedBy(12.dp),
			contentPadding = PaddingValues(horizontal = Nx.Pad, vertical = 6.dp),
		) {
			itemsIndexed(nxNetworks, key = { _, it -> it.id }) { index, network ->
				NxFocusable(
					onClick = { navigation.navigate(Destinations.nxNetwork(network.id, network.name)) },
					modifier = Modifier.nxRestore(title, "n-${network.id}", index),
				) { focused ->
					Box(
						contentAlignment = Alignment.Center,
						modifier = Modifier
							.scale(if (focused) 1.05f else 1f)
							.nxRing(focused, Nx.Radius, 2.dp)
							.width(160.dp)
							.height(90.dp)
							.clip(Nx.Radius)
							.background(Brush.verticalGradient(listOf(Color(0xFF242A3A), Color(0xFF161A26))))
							.border(0.5.dp, Color(0xFF2E3446), Nx.Radius)
							.padding(horizontal = 18.dp, vertical = 20.dp),
					) {
						NxImage(network.logoUrl, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
					}
				}
			}
		}
	}
}

class NxNetworkFragment : Fragment() {
	override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?) = content {
		val id = remember { arguments?.getInt("NetworkId") ?: 0 }
		val movieProvider = remember { nxNetworks.firstOrNull { it.id == id }?.movieProvider }
		val name = remember { arguments?.getString("NetworkName").orEmpty() }
		val backgroundService = koinInject<BackgroundService>()
		LaunchedEffect(Unit) { backgroundService.clearBackgrounds() }
		var headerFocused by remember { mutableStateOf(false) }
		var topSignal by remember { mutableIntStateOf(0) }
		val backFocus = remember { FocusRequester() }
		// Back: first to the header, then leave the page
		BackHandler(enabled = !headerFocused) {
			topSignal++
			runCatching { backFocus.requestFocus() }
		}
		JellyfinTheme {
			Box(Modifier.fillMaxSize().background(Nx.Bg)) {
				NxRowsContent(emptyText = "Nothing found for $name", screenKey = "network/$id", billboardTop = 70.dp, topSignal = topSignal) {
					listOfNotNull(
						NxRowData.Paged("$name shows on your server", NxEndCard.LoadMore) { page ->
							NxData.page(listOf(BaseItemKind.SERIES), page * 20, studio = name).asCards()
						},
						NxRowData.Paged("$name movies on your server", NxEndCard.LoadMore) { page ->
							NxData.page(listOf(BaseItemKind.MOVIE), page * 20, studio = name).asCards()
						},
						NxRowData.Paged("Popular $name shows", NxEndCard.LoadMore) { page ->
							NxSeerr.byNetwork(id, page + 1).asSeerrCards(hideAvailable = false)
						},
						movieProvider?.let { provider ->
							NxRowData.Paged("Movies on $name", NxEndCard.LoadMore) { page ->
								NxSeerr.byWatchProvider(provider, page + 1).asSeerrCards(hideAvailable = false)
							}
						},
					)
				}
				Row(
					verticalAlignment = Alignment.CenterVertically,
					modifier = Modifier
						.fillMaxWidth()
						.padding(start = Nx.Pad, end = Nx.Pad, top = 22.dp)
						.onFocusChanged { headerFocused = it.hasFocus },
				) {
					NxBackPill(onClick = { NxNav.back() }, modifier = Modifier.focusRequester(backFocus))
					Spacer(Modifier.width(16.dp))
					Text(name, color = Nx.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
					Spacer(Modifier.weight(1f))
					NxBrand(22.sp)
				}
			}
		}
	}
}

// ---- Movies / Shows tabs ----

@Composable
fun NxCategoryContent(kind: BaseItemKind, topSignal: Int = 0) {
	val context = LocalContext.current
	val navigation = koinInject<NavigationRepository>()
	val label = if (kind == BaseItemKind.SERIES) "Shows" else "Movies"
	val seerrType = if (kind == BaseItemKind.SERIES) "tv" else "movie"

	NxRowsContent(emptyText = "No ${label.lowercase()} in your library yet.", screenKey = "tab/${if (kind == BaseItemKind.SERIES) "SHOWS" else "MOVIES"}", topSignal = topSignal) {
		val genres = NxData.topGenres(kind)
		val seerr = NxSeerr.isConfigured(context)
		listOf<NxRowData>(
			NxRowData.Paged(
				"Your $label",
				NxEndCard.SeeAll { navigation.navigate(Destinations.nxGrid(label, kind.serialName)) },
			) { page ->
				if (page > 0) emptyList() else NxData.page(listOf(kind), 0, limit = 30).asCards()
			},
		) + genres.map { genre ->
			NxRowData.Paged(genre, NxEndCard.LoadMore) { page ->
				val local = NxData.page(listOf(kind), page * 15, limit = 15, genre = genre, sort = ItemSortBy.COMMUNITY_RATING).asCards()
				val remote = if (!seerr) emptyList()
				else NxSeerr.genreIdFor(seerrType, genre)?.let { NxSeerr.byGenre(seerrType, it, page + 1).asSeerrCards() }.orEmpty()
				local + remote
			}
		}
	}
}

// ---- Home extras ----

private data class NxSeason(val title: String, val keyword: String, val tags: List<String>)

private fun currentSeason(today: LocalDate = LocalDate.now()): NxSeason? = when {
	today.month == Month.DECEMBER && today.dayOfMonth <= 26 -> NxSeason("Christmas Movies", "christmas", listOf("christmas", "Christmas"))
	today.month == Month.OCTOBER -> NxSeason("Halloween Picks", "halloween", listOf("halloween", "Halloween"))
	today.month == Month.JULY || today.month == Month.AUGUST -> NxSeason("Summer Blockbusters", "summer", listOf("summer", "Summer"))
	else -> null
}

internal fun seasonalRows(context: Context): List<NxRowData> {
	val season = currentSeason() ?: return emptyList()
	val seerr = NxSeerr.isConfigured(context)
	return listOf(
		NxRowData.Paged(season.title, NxEndCard.LoadMore) { page ->
			val local = NxData.page(listOf(BaseItemKind.MOVIE, BaseItemKind.SERIES), page * 15, limit = 15, tags = season.tags, sort = ItemSortBy.COMMUNITY_RATING).asCards()
			val remote = if (!seerr) emptyList()
			else NxSeerr.keywordId(season.keyword)?.let { NxSeerr.byKeyword("movie", it, page + 1).asSeerrCards() }.orEmpty()
			local + remote
		},
	)
}

internal suspend fun customSeerrRows(context: Context): List<NxRowData> {
	if (!NxSeerr.isConfigured(context)) return emptyList()
	return NxSeerr.customSliders().map { slider ->
		NxRowData.Paged(slider.title, NxEndCard.LoadMore) { page ->
			NxSeerr.slider(slider, page + 1).asSeerrCards(hideAvailable = false)
		}
	}
}
