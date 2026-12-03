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
import androidx.compose.runtime.mutableIntStateOf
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
fun NxTopNav(
	active: NxTab?,
	onTab: (NxTab) -> Unit,
	modifier: Modifier = Modifier,
	tabFocus: FocusRequester? = null,
	onNavFocus: (Boolean) -> Unit = {},
) {
	val api = koinInject<ApiClient>()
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
			.padding(horizontal = Nx.Pad)
			.onFocusChanged { onNavFocus(it.hasFocus) },
	) {
		NxBrand(26.sp)
		Spacer(Modifier.width(28.dp))
		Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
			NxTab.entries.forEachIndexed { i, tab ->
				NxFocusable(
					onClick = { onTab(tab) },
					modifier = Modifier
						.nxRestore("nav", tab.name, i)
						.let { if (tab == active && tabFocus != null) it.focusRequester(tabFocus) else it },
				) { focused ->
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
			NxCircleButton(R.drawable.nx_search, onClick = { NxNav.search() }, modifier = Modifier.nxRestore("nav", "search", 10))
			NxCircleButton(R.drawable.nx_gear, onClick = { settingsViewModel.show() }, modifier = Modifier.nxRestore("nav", "settings", 11))
			val avatar = remember(user?.id, user?.primaryImageTag) {
				user?.let { u ->
					u.primaryImageTag?.let { tag ->
						org.jellyfin.androidtv.util.apiclient.JellyfinImage(
							item = u.id,
							source = org.jellyfin.androidtv.util.apiclient.JellyfinImageSource.USER,
							type = org.jellyfin.sdk.model.api.ImageType.PRIMARY,
							tag = tag,
							blurHash = null,
							aspectRatio = null,
							index = null,
						).getUrl(api, maxWidth = 120)
					}
				}
			}
			NxFocusable(onClick = {
				NxMemory.clear()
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
					if (avatar != null) NxImage(avatar, Modifier.fillMaxSize())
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

	var tab by remember { mutableStateOf(NxMemory.tab) }
	val activity = LocalActivity.current
	val context = LocalContext.current
	var lastBack by remember { mutableStateOf(0L) }
	var navFocused by remember { mutableStateOf(false) }
	var topSignal by remember { mutableIntStateOf(0) }
	val tabFocus = remember { FocusRequester() }
	val scope = rememberCoroutineScope()

	fun selectTab(next: NxTab) {
		tab = next
		NxMemory.tab = next
	}

	// Back: content -> header, header on another tab -> Home, then press twice to exit
	BackHandler {
		when {
			!navFocused -> {
				topSignal++
				runCatching { tabFocus.requestFocus() }
			}
			tab != NxTab.HOME -> {
				selectTab(NxTab.HOME)
				scope.launch {
					kotlinx.coroutines.delay(50)
					runCatching { tabFocus.requestFocus() }
				}
			}
			System.currentTimeMillis() - lastBack < 2_000 -> activity?.finish()
			else -> {
				lastBack = System.currentTimeMillis()
				context.nxToast("Press back again to exit")
			}
		}
	}

	val screen = NxMemory.screen("tab/${tab.name}")
	val restore = remember(tab) { FocusRequester() }
	androidx.compose.runtime.CompositionLocalProvider(LocalNxRestore provides NxRestoreContext(screen, restore)) {
		Box(Modifier.fillMaxSize().background(Nx.Bg)) {
			key(tab) {
				when (tab) {
					NxTab.HOME -> NxHomeContent(topSignal)
					NxTab.MOVIES -> NxCategoryContent(BaseItemKind.MOVIE, topSignal)
					NxTab.SHOWS -> NxCategoryContent(BaseItemKind.SERIES, topSignal)
					NxTab.NEW -> NxDiscoverContent(topSignal)
					NxTab.MY_LIST -> NxLibraryContent(title = "My List", parentId = null, kinds = listOf(BaseItemKind.MOVIE, BaseItemKind.SERIES), favoritesOnly = true, topPadding = 50.dp, topSignal = topSignal)
				}
			}
			NxTopNav(active = tab, onTab = { selectTab(it) }, tabFocus = tabFocus, onNavFocus = { navFocused = it })
		}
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
	) : NxRowData {
		// Loaded pages live here so they survive leaving and coming back to the screen
		var cards by mutableStateOf<List<NxCard>?>(null)
		var page by mutableIntStateOf(0)
		var exhausted by mutableStateOf(false)
		var loading by mutableStateOf(false)
	}

	data class Networks(override val title: String) : NxRowData

	/** Netflix-style ranked row. */
	data class Top10(override val title: String, val items: List<SeerrTitle>) : NxRowData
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
	val topMovies = async { if (seerr) NxSeerr.trendingOf("movie").take(10) else emptyList() }
	val topShows = async { if (seerr) NxSeerr.trendingOf("tv").take(10) else emptyList() }
	val requests = async { if (seerr) NxSeerr.myRequests() else emptyList() }

	listOfNotNull(
		NxRowData.Local("Continue Watching", resume.await(), true) { it.continueMeta() },
		NxRowData.Local("Next Up", nextUp.await(), true) { it.episodeCode()?.let { code -> "$code · ${it.name.orEmpty()}" } },
		NxRowData.Top10("Top 10 Movies This Week", topMovies.await()),
		NxRowData.Local("Recently Added Movies", movies.await(), false),
		NxRowData.Top10("Top 10 Shows This Week", topShows.await()),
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
		is NxRowData.Top10 -> it.items.isNotEmpty()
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
private fun NxHomeContent(topSignal: Int) {
	val context = LocalContext.current
	NxRowsContent(
		emptyText = "Nothing here yet. Add media to your Jellyfin libraries.",
		screenKey = "tab/HOME",
		topSignal = topSignal,
		load = { loadHomeRows(context) },
	)
}

@Composable
private fun NxDiscoverContent(topSignal: Int) {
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
		screenKey = "tab/NEW",
		topSignal = topSignal,
		load = { loadDiscoverRows() },
	)
}

/** Billboard plus rows. The billboard follows the focused card. */
@Composable
internal fun NxRowsContent(
	emptyText: String,
	screenKey: String,
	billboardTop: androidx.compose.ui.unit.Dp = 80.dp,
	topSignal: Int = 0,
	load: suspend () -> List<NxRowData>,
) {
	val screen = remember(screenKey) { NxMemory.screen(screenKey) }
	val parent = LocalNxRestore.current
	val restore = if (parent != null && parent.screen === screen) parent.requester else remember(screenKey) { FocusRequester() }
	androidx.compose.runtime.CompositionLocalProvider(LocalNxRestore provides NxRestoreContext(screen, restore)) {
		NxRowsBody(emptyText, screen, restore, billboardTop, topSignal, load)
	}
}

@Composable
private fun NxRowsBody(
	emptyText: String,
	screen: NxMemory.Screen,
	restore: FocusRequester,
	billboardTop: androidx.compose.ui.unit.Dp,
	topSignal: Int,
	load: suspend () -> List<NxRowData>,
) {
	val context = LocalContext.current
	val scope = rememberCoroutineScope()
	var rows by remember { mutableStateOf(screen.rows) }
	var hero by remember { mutableStateOf(screen.hero) }
	val playFocus = remember { FocusRequester() }
	val listState = rememberLazyListState(initialFirstVisibleItemIndex = screen.columnIndex)

	fun setHero(next: NxHero) {
		hero = next
		screen.hero = next
	}

	LaunchedEffect(topSignal) {
		if (topSignal > 0) listState.scrollToItem(0)
	}

	LaunchedEffect(Unit) {
		val cached = screen.rows
		if (cached != null) {
			// Coming back: show the remembered screen and put focus back where it was
			kotlinx.coroutines.delay(120)
			val restored = screen.focusKey != null && runCatching { restore.requestFocus() }.isSuccess
			if (!restored) runCatching { playFocus.requestFocus() }

			// Then refresh quietly, keeping rows that load themselves
			val fresh = load()
			val merged = fresh.map { row -> cached.firstOrNull { it.title == row.title && it is NxRowData.Paged } ?: row }
			rows = merged
			screen.rows = merged
			return@LaunchedEffect
		}

		val loaded = load()
		rows = loaded
		screen.rows = loaded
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
					is NxRowData.Top10 -> NxHero.Seerr(first.title, first.items.first())
				}
			}
			screen.hero = hero
		}
		kotlinx.coroutines.delay(60)
		runCatching { playFocus.requestFocus() }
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
								modifier = Modifier.focusRequester(playFocus).nxRestore("hero", "play", 0),
							)
							NxButton(text = "More Info", icon = R.drawable.nx_info, onClick = { NxNav.details(item) }, modifier = Modifier.nxRestore("hero", "info", 1))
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
												setHero(NxHero.Seerr(current.label, updated))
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
									modifier = Modifier.focusRequester(playFocus).nxRestore("hero", "request", 0),
								)
							}
							NxButton(
								text = if (title.available) "Open" else "More Info",
								icon = if (title.available) R.drawable.nx_play else R.drawable.nx_info,
								primary = title.available || title.requested,
								onClick = { scope.launch { NxSeerrNav.open(title) } },
								modifier = (if (title.available || title.requested) Modifier.focusRequester(playFocus) else Modifier).nxRestore("hero", "info", 1),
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
				.padding(top = 345.dp),
		) {
			itemsIndexed(currentRows.orEmpty(), key = { _, row -> row.title }) { index, row ->
				// Keep the focused row at the top so the row above never peeks out under the billboard
				androidx.compose.runtime.CompositionLocalProvider(LocalNxRowIndex provides index) {
				Box(Modifier.onFocusChanged { if (it.hasFocus) scope.launch { listState.animateScrollToItem(index) } }) {
				when (row) {
					is NxRowData.Seerr -> NxSeerrRow(row.title, row.items, onFocus = { setHero(NxHero.Seerr(row.title, it)) })
					is NxRowData.Top10 -> NxTop10RowView(row.title, row.items, onFocus = { setHero(NxHero.Seerr(row.title, it)) })
					is NxRowData.Paged -> NxPagedRowView(row, onHero = { setHero(it) })
					is NxRowData.Networks -> NxNetworksRowView(row.title)
					is NxRowData.Local -> Column {
						NxSectionTitle(row.title, Modifier.padding(start = Nx.Pad, bottom = 7.dp))
						LazyRow(
							state = nxRowState(row.title),
							horizontalArrangement = Arrangement.spacedBy(12.dp),
							contentPadding = PaddingValues(horizontal = Nx.Pad, vertical = 6.dp),
						) {
							itemsIndexed(row.items, key = { _, it -> it.id }) { cardIndex, rowItem ->
								NxLandscapeCard(
									item = rowItem,
									meta = row.metaFor(rowItem),
									modifier = Modifier.nxRestore(row.title, "l-${rowItem.id}", cardIndex),
									onFocus = { setHero(NxHero.Local(row.title, rowItem)) },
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
}

/** Horizontal row state that starts where the user last was in this row. */
@Composable
fun nxRowState(rowTitle: String): androidx.compose.foundation.lazy.LazyListState {
	val ctx = LocalNxRestore.current
	val start = ((ctx?.screen?.rowScroll?.get(rowTitle) ?: 0) - 1).coerceAtLeast(0)
	return rememberLazyListState(initialFirstVisibleItemIndex = start)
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
