package org.jellyfin.androidtv.ui.notflix

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.repository.SessionRepository
import org.jellyfin.androidtv.auth.repository.UserRepository
import org.jellyfin.androidtv.data.service.BackgroundService
import org.jellyfin.androidtv.ui.playback.MediaManager
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.navigation.ActivityDestinations
import org.jellyfin.androidtv.ui.settings.compat.SettingsViewModel
import org.jellyfin.androidtv.util.apiclient.getUrl
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinActivityViewModel

enum class NxTab(val label: String) { HOME("Home"), MOVIES("Movies"), SHOWS("Shows"), NEW("New & Popular"), MY_LIST("My List") }

@Composable
fun NxTopNav(active: NxTab?, onTab: (NxTab) -> Unit, modifier: Modifier = Modifier) {
	val activity = LocalActivity.current
	val userRepository = koinInject<UserRepository>()
	val user by userRepository.currentUser.collectAsState()
	val settingsViewModel = koinActivityViewModel<SettingsViewModel>()
	val sessionRepository = koinInject<SessionRepository>()
	val mediaManager = koinInject<MediaManager>()

	Row(
		verticalAlignment = Alignment.CenterVertically,
		modifier = modifier
			.fillMaxWidth()
			.height(50.dp)
			.padding(horizontal = Nx.Pad),
	) {
		NxBrand(26.sp)
		Spacer(Modifier.width(28.dp))
		Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
			NxTab.entries.forEach { tab ->
				NxFocusable(onClick = { onTab(tab) }) { focused ->
					val selected = tab == active
					Column(
						horizontalAlignment = Alignment.CenterHorizontally,
						modifier = Modifier
							.clip(RoundedCornerShape(5.dp))
							.background(if (focused) Color.White else Color.Transparent)
							.padding(horizontal = 8.dp, vertical = 4.dp),
					) {
						Text(
							tab.label,
							color = when {
								focused -> Nx.Bg
								selected -> Color.White
								else -> Nx.Dim
							},
							fontSize = 12.sp,
							fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
						)
						Box(
							Modifier
								.padding(top = 3.dp)
								.width(if (selected && !focused) 24.dp else 0.dp)
								.height(1.5.dp)
								.background(Nx.Accent)
						)
					}
				}
			}
		}
		Spacer(Modifier.weight(1f))
		Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
			NxCircleButton(R.drawable.nx_search, onClick = { NxNav.search() })
			NxCircleButton(R.drawable.nx_gear, onClick = { settingsViewModel.show() })
			NxFocusable(onClick = {
				mediaManager.clearAudioQueue()
				sessionRepository.destroyCurrentSession()
				activity?.let {
					it.startActivity(ActivityDestinations.startup(it))
					it.finishAfterTransition()
				}
			}) { focused ->
				Box(
					contentAlignment = Alignment.Center,
					modifier = Modifier
						.nxRing(focused, RoundedCornerShape(5.dp), 2.dp)
						.size(28.dp)
						.clip(RoundedCornerShape(5.dp))
						.background(Nx.Accent),
				) {
					Text(
						user?.name?.take(1)?.uppercase() ?: "?",
						color = Nx.Bg,
						fontSize = 13.sp,
						fontWeight = FontWeight.Bold,
					)
				}
			}
		}
	}
}

/** Root of the main area: top nav plus the active tab. */
@Composable
fun NxMainScreen() {
	val backgroundService = koinInject<BackgroundService>()
	LaunchedEffect(Unit) { backgroundService.clearBackgrounds() }

	var tab by rememberSaveable { mutableStateOf(NxTab.HOME) }
	val activity = LocalActivity.current
	val context = LocalContext.current
	var lastBack by remember { mutableStateOf(0L) }

	// Back: other tab -> Home, then press twice to exit. Rows hand focus back to the billboard first.
	BackHandler {
		when {
			tab != NxTab.HOME -> tab = NxTab.HOME
			System.currentTimeMillis() - lastBack < 2_000 -> activity?.finish()
			else -> {
				lastBack = System.currentTimeMillis()
				context.nxToast("Press back again to exit")
			}
		}
	}

	Box(Modifier.fillMaxSize().background(Nx.Bg)) {
		when (tab) {
			NxTab.HOME -> NxHomeContent()
			NxTab.MOVIES -> key(NxTab.MOVIES) { NxCategoryContent(BaseItemKind.MOVIE) }
			NxTab.SHOWS -> key(NxTab.SHOWS) { NxCategoryContent(BaseItemKind.SERIES) }
			NxTab.NEW -> NxDiscoverContent()
			NxTab.MY_LIST -> NxLibraryContent(title = "My List", parentId = null, kinds = listOf(BaseItemKind.MOVIE, BaseItemKind.SERIES), favoritesOnly = true, topPadding = 50.dp)
		}
		NxTopNav(active = tab, onTab = { tab = it })
	}
}

sealed interface NxRowData {
	val title: String

	data class Local(
		override val title: String,
		val items: List<BaseItemDto>,
		val playOnClick: Boolean,
		val metaFor: (BaseItemDto) -> String? = { null },
	) : NxRowData

	data class Seerr(override val title: String, val items: List<SeerrTitle>) : NxRowData

	/** Row that loads itself page by page, mixing library and Seerr titles. */
	class Paged(
		override val title: String,
		val endCard: NxEndCard = NxEndCard.LoadMore,
		val playOnClick: Boolean = false,
		val load: suspend (page: Int) -> List<NxCard>,
	) : NxRowData

	data class Networks(override val title: String) : NxRowData
}

internal sealed interface NxHero {
	val label: String

	data class Local(override val label: String, val item: BaseItemDto) : NxHero
	data class Seerr(override val label: String, val title: SeerrTitle) : NxHero
}

private suspend fun loadHomeRows(context: android.content.Context): List<NxRowData> = coroutineScope {
	val resume = async { NxData.resume() }
	val nextUp = async { NxData.nextUp() }
	val movies = async { NxData.latest(BaseItemKind.MOVIE) }
	val shows = async { NxData.latest(BaseItemKind.EPISODE) }
	val favorites = async { NxData.favorites() }

	val seerr = NxSeerr.isConfigured(context)
	val because = async {
		if (!seerr) emptyList()
		else NxData.recentlyWatchedTmdb(2).map { (item, tmdb) ->
			val type = if (item.type == BaseItemKind.SERIES) "tv" else "movie"
			NxRowData.Seerr("Because you watched ${item.name.orEmpty()}", NxSeerr.recommendations(type, tmdb))
		}
	}
	val trending = async { if (seerr) NxSeerr.trending() else emptyList() }
	val requests = async { if (seerr) NxSeerr.myRequests() else emptyList() }

	val becauseRows = because.await()
	listOfNotNull(
		NxRowData.Local("Continue Watching", resume.await(), true) { it.continueMeta() },
		NxRowData.Local("Next Up", nextUp.await(), true) { it.episodeCode()?.let { code -> "$code · ${it.name.orEmpty()}" } },
		becauseRows.getOrNull(0),
		NxRowData.Seerr("Trending Now", trending.await()),
		NxRowData.Local("Recently Added Movies", movies.await(), false),
		becauseRows.getOrNull(1),
		NxRowData.Local("Recently Added Shows", shows.await(), false),
		NxRowData.Local("My List", favorites.await(), false),
	) + seasonalRows(context) + customSeerrRows(context) + listOfNotNull(
		requests.await().takeIf { it.isNotEmpty() }?.let { NxRowData.Seerr("My Requests", it) },
		if (seerr) NxRowData.Networks("Networks") else null,
	)
}.filter {
	when (it) {
		is NxRowData.Local -> it.items.isNotEmpty()
		is NxRowData.Seerr -> it.items.isNotEmpty()
		is NxRowData.Paged, is NxRowData.Networks -> true
	}
}

private suspend fun loadDiscoverRows(): List<NxRowData> = coroutineScope {
	val trending = async { NxSeerr.trending() }
	val movies = async { NxSeerr.popularMovies() }
	val tv = async { NxSeerr.popularTv() }
	val upcoming = async { NxSeerr.upcomingMovies() }
	listOf(
		NxRowData.Seerr("Trending Now", trending.await()),
		NxRowData.Seerr("Popular Movies", movies.await()),
		NxRowData.Seerr("Popular Shows", tv.await()),
		NxRowData.Seerr("Coming Soon", upcoming.await()),
	).filter { it.items.isNotEmpty() }
}

@Composable
private fun NxHomeContent() {
	val context = LocalContext.current
	NxRowsContent(
		emptyText = "Nothing here yet. Add media to your Jellyfin libraries.",
		load = { loadHomeRows(context) },
	)
}

@Composable
private fun NxDiscoverContent() {
	val context = LocalContext.current
	if (!NxSeerr.isConfigured(context)) {
		Text(
			context.seerrNotConfiguredMessage(),
			color = Nx.Faint,
			fontSize = 14.sp,
			modifier = Modifier.padding(start = Nx.Pad, top = 120.dp),
		)
		return
	}
	NxRowsContent(
		emptyText = "Couldn't reach Seerr. Check the address and API key in Settings \u2192 Seerr.",
		load = { loadDiscoverRows() },
	)
}

/** Billboard plus rows. The billboard follows the focused card. */
@Composable
internal fun NxRowsContent(emptyText: String, billboardTop: androidx.compose.ui.unit.Dp = 80.dp, load: suspend () -> List<NxRowData>) {
	val context = LocalContext.current
	val scope = rememberCoroutineScope()
	var rows by remember { mutableStateOf<List<NxRowData>?>(null) }
	var hero by remember { mutableStateOf<NxHero?>(null) }
	val playFocus = remember { FocusRequester() }
	var rowsFocused by remember { mutableStateOf(false) }
	val listState = rememberLazyListState()

	// First Back from the rows returns to the billboard
	BackHandler(enabled = rowsFocused) {
		scope.launch { listState.scrollToItem(0) }
		runCatching { playFocus.requestFocus() }
	}

	LaunchedEffect(Unit) {
		val loaded = load()
		rows = loaded
		if (hero == null) {
			hero = loaded.firstNotNullOfOrNull { first ->
				when (first) {
					is NxRowData.Local -> NxHero.Local(first.title, first.items.first())
					is NxRowData.Seerr -> NxHero.Seerr(first.title, first.items.first())
					is NxRowData.Paged -> first.load(0).firstOrNull()?.let { card ->
						when (card) {
							is NxCard.Local -> NxHero.Local(first.title, card.item)
							is NxCard.Seerr -> NxHero.Seerr(first.title, card.title)
						}
					}
					is NxRowData.Networks -> null
				}
			}
		}
	}

	LaunchedEffect(hero != null) {
		if (hero != null) runCatching { playFocus.requestFocus() }
	}

	Box(Modifier.fillMaxSize()) {
		when (val current = hero) {
			is NxHero.Local -> NxBackdrop(current.item, 383.dp)
			is NxHero.Seerr -> NxBackdropUrl(current.title.backdropUrl(1280), 383.dp)
			null -> Unit
		}

		// Billboard
		val current = hero
		if (current != null) {
			Column(
				verticalArrangement = Arrangement.spacedBy(9.dp),
				modifier = Modifier
					.padding(start = Nx.Pad, top = billboardTop)
					.width(420.dp)
					.height(255.dp)
					.clipToBounds(),
			) {
				Text(
					current.label.uppercase(),
					color = Nx.Accent,
					fontSize = 10.sp,
					fontWeight = FontWeight.SemiBold,
					letterSpacing = 1.4.sp,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
				)
				when (current) {
					is NxHero.Local -> {
						val item = current.item
						NxTitleArt(item, maxHeight = 72.dp, fontSize = nxTitleSize(item.displayTitle()))
						NxMetaRow(
							parts = listOfNotNull(item.productionYear?.toString(), item.episodeCode(), item.runtimeText()),
							rating = item.officialRating,
						)
						NxOverview(item.overview)
						Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 5.dp)) {
							NxButton(
								text = if ((item.userData?.playbackPositionTicks ?: 0) > 0) "Resume" else "Play",
								icon = R.drawable.nx_play,
								primary = true,
								onClick = { NxNav.play(context, item) },
								modifier = Modifier.focusRequester(playFocus),
							)
							NxButton(text = "More Info", icon = R.drawable.nx_info, onClick = { NxNav.details(item) })
						}
					}

					is NxHero.Seerr -> {
						val title = current.title
						Text(
							title.title,
							fontFamily = Nx.Bebas,
							fontSize = nxTitleSize(title.title),
							lineHeight = nxTitleSize(title.title) * 0.95f,
							color = Nx.Text,
							maxLines = 2,
							overflow = TextOverflow.Ellipsis,
						)
						Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
							NxMetaRow(
								parts = listOfNotNull(title.year, if (title.isTv) "Series" else "Movie", title.rating?.let { "\u2605 %.1f".format(it) }),
								rating = null,
							)
							NxStatusChip(title)
						}
						NxOverview(title.overview)
						Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 5.dp)) {
							if (!title.available && !title.requested) {
								NxButton(
									text = "Request",
									icon = R.drawable.nx_plus,
									accent = true,
									onClick = {
										scope.launch {
											try {
												NxSeerr.request(title)
												val updated = title.copy(status = SeerrTitle.STATUS_PENDING)
												hero = NxHero.Seerr(current.label, updated)
												rows = rows?.map { r ->
													if (r is NxRowData.Seerr) r.copy(items = r.items.map { if (it.tmdbId == title.tmdbId && it.mediaType == title.mediaType) updated else it })
													else r
												}
												context.nxToast("Requested ${title.title}")
											} catch (error: Exception) {
												context.nxToast("Request failed: ${error.message ?: "unknown error"}")
											}
										}
									},
									modifier = Modifier.focusRequester(playFocus),
								)
							}
							NxButton(
								text = if (title.available) "Open" else "More Info",
								icon = if (title.available) R.drawable.nx_play else R.drawable.nx_info,
								primary = title.available || title.requested,
								onClick = { scope.launch { NxSeerrNav.open(title) } },
								modifier = if (title.available || title.requested) Modifier.focusRequester(playFocus) else Modifier,
							)
						}
					}
				}
			}
		}

		// Rows
		val currentRows = rows
		if (currentRows != null && currentRows.isEmpty()) {
			Text(emptyText, color = Nx.Faint, fontSize = 14.sp, modifier = Modifier.padding(start = Nx.Pad, top = 120.dp))
		}
		LazyColumn(
			state = listState,
			verticalArrangement = Arrangement.spacedBy(16.dp),
			contentPadding = PaddingValues(bottom = 300.dp),
			modifier = Modifier
				.fillMaxSize()
				.padding(top = 345.dp)
				.onFocusChanged { rowsFocused = it.hasFocus },
		) {
			itemsIndexed(currentRows.orEmpty(), key = { _, row -> row.title }) { index, row ->
				// Keep the focused row at the top so the row above never peeks out under the billboard
				Box(Modifier.onFocusChanged { if (it.hasFocus) scope.launch { listState.animateScrollToItem(index) } }) {
				when (row) {
					is NxRowData.Seerr -> NxSeerrRow(row.title, row.items, onFocus = { hero = NxHero.Seerr(row.title, it) })
					is NxRowData.Paged -> NxPagedRowView(row, onHero = { hero = it })
					is NxRowData.Networks -> NxNetworksRowView(row.title)
					is NxRowData.Local -> Column {
						NxSectionTitle(row.title, Modifier.padding(start = Nx.Pad, bottom = 7.dp))
						LazyRow(
							horizontalArrangement = Arrangement.spacedBy(12.dp),
							contentPadding = PaddingValues(horizontal = Nx.Pad, vertical = 6.dp),
						) {
							items(row.items, key = { it.id }) { rowItem ->
								NxLandscapeCard(
									item = rowItem,
									meta = row.metaFor(rowItem),
									onFocus = { hero = NxHero.Local(row.title, rowItem) },
									onClick = {
										if (row.playOnClick) NxNav.play(context, rowItem) else NxNav.details(rowItem)
									},
								)
							}
						}
					}
				}
				}
			}
		}
	}
}

/** Billboard title size: big for short titles, smaller so long ones fit in two lines. */
fun nxTitleSize(title: String) = when {
	title.length <= 16 -> 60.sp
	title.length <= 28 -> 50.sp
	else -> 42.sp
}

@Composable
private fun NxOverview(text: String?) = Text(
	text.orEmpty(),
	color = Nx.Muted,
	fontSize = 12.5.sp,
	lineHeight = 18.sp,
	maxLines = 2,
	overflow = TextOverflow.Ellipsis,
	modifier = Modifier.widthIn(max = 380.dp),
)

/** Title as the item's logo art when available, otherwise in the brand display font. */
@Composable
fun NxTitleArt(item: BaseItemDto, maxHeight: androidx.compose.ui.unit.Dp, fontSize: androidx.compose.ui.unit.TextUnit) {
	val api = koinInject<ApiClient>()
	val logo = remember(item.id) { item.logoImage()?.getUrl(api, maxHeight = 240) }
	if (logo != null) {
		NxImage(
			logo,
			Modifier
				.height(maxHeight)
				.width(380.dp),
			contentScale = ContentScale.Fit,
			alignment = Alignment.CenterStart,
		)
	} else {
		Text(
			item.displayTitle(),
			fontFamily = Nx.Bebas,
			fontSize = fontSize,
			lineHeight = fontSize * 0.95f,
			color = Nx.Text,
			maxLines = 2,
			overflow = TextOverflow.Ellipsis,
		)
	}
}
