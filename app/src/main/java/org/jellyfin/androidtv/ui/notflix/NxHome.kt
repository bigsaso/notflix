package org.jellyfin.androidtv.ui.notflix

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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

enum class NxTab(val label: String) { HOME("Home"), MOVIES("Movies"), SHOWS("Shows"), MY_LIST("My List") }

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

	Box(Modifier.fillMaxSize().background(Nx.Bg)) {
		when (tab) {
			NxTab.HOME -> NxHomeContent()
			NxTab.MOVIES -> NxLibraryContent(title = "Movies", parentId = null, kinds = listOf(BaseItemKind.MOVIE), favoritesOnly = false, topPadding = 50.dp)
			NxTab.SHOWS -> NxLibraryContent(title = "Shows", parentId = null, kinds = listOf(BaseItemKind.SERIES), favoritesOnly = false, topPadding = 50.dp)
			NxTab.MY_LIST -> NxLibraryContent(title = "My List", parentId = null, kinds = listOf(BaseItemKind.MOVIE, BaseItemKind.SERIES), favoritesOnly = true, topPadding = 50.dp)
		}
		NxTopNav(active = tab, onTab = { tab = it })
	}
}

private data class NxRow(val title: String, val items: List<BaseItemDto>, val playOnClick: Boolean, val metaFor: (BaseItemDto) -> String?)

@Composable
private fun NxHomeContent() {
	val context = LocalContext.current
	var rows by remember { mutableStateOf<List<NxRow>?>(null) }
	var hero by remember { mutableStateOf<BaseItemDto?>(null) }
	var heroRow by remember { mutableStateOf("") }
	val playFocus = remember { FocusRequester() }

	LaunchedEffect(Unit) {
		val resume = NxData.resume()
		val nextUp = NxData.nextUp()
		val movies = NxData.latest(BaseItemKind.MOVIE)
		val shows = NxData.latest(BaseItemKind.EPISODE)
		val favorites = NxData.favorites()
		rows = listOf(
			NxRow("Continue Watching", resume, true) { it.continueMeta() },
			NxRow("Next Up", nextUp, true) { it.episodeCode()?.let { code -> "$code · ${it.name.orEmpty()}" } },
			NxRow("Recently Added Movies", movies, false) { null },
			NxRow("Recently Added Shows", shows, false) { null },
			NxRow("My List", favorites, false) { null },
		).filter { it.items.isNotEmpty() }
		val first = rows?.firstOrNull()
		if (hero == null && first != null) {
			hero = first.items.first()
			heroRow = first.title
		}
	}

	LaunchedEffect(hero != null) {
		if (hero != null) runCatching { playFocus.requestFocus() }
	}

	Box(Modifier.fillMaxSize()) {
		NxBackdrop(hero, 383.dp)

		// Billboard
		val item = hero
		if (item != null) {
			Column(
				verticalArrangement = Arrangement.spacedBy(9.dp),
				modifier = Modifier
					.padding(start = Nx.Pad, top = 92.dp)
					.width(400.dp),
			) {
				Text(
					(if (heroRow.isBlank()) "Recommended for you" else heroRow).uppercase(),
					color = Nx.Accent,
					fontSize = 10.sp,
					fontWeight = FontWeight.SemiBold,
					letterSpacing = 1.4.sp,
				)
				NxTitleArt(item, maxHeight = 72.dp, fontSize = 60.sp)
				NxMetaRow(
					parts = listOfNotNull(item.productionYear?.toString(), item.episodeCode(), item.runtimeText()),
					rating = item.officialRating,
				)
				Text(
					item.overview.orEmpty(),
					color = Nx.Muted,
					fontSize = 12.5.sp,
					lineHeight = 18.sp,
					maxLines = 3,
					overflow = TextOverflow.Ellipsis,
					modifier = Modifier.widthIn(max = 350.dp),
				)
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
		}

		// Rows
		val currentRows = rows
		if (currentRows != null && currentRows.isEmpty()) {
			Text(
				"Nothing here yet. Add media to your Jellyfin libraries.",
				color = Nx.Faint,
				fontSize = 14.sp,
				modifier = Modifier.padding(start = Nx.Pad, top = 120.dp),
			)
		}
		LazyColumn(
			verticalArrangement = Arrangement.spacedBy(16.dp),
			contentPadding = PaddingValues(bottom = 40.dp),
			modifier = Modifier
				.fillMaxSize()
				.padding(top = 345.dp),
		) {
			items(currentRows.orEmpty(), key = { it.title }) { row ->
				Column {
					NxSectionTitle(row.title, Modifier.padding(start = Nx.Pad, bottom = 7.dp))
					LazyRow(
						horizontalArrangement = Arrangement.spacedBy(12.dp),
						contentPadding = PaddingValues(horizontal = Nx.Pad, vertical = 6.dp),
					) {
						items(row.items, key = { it.id }) { rowItem ->
							NxLandscapeCard(
								item = rowItem,
								meta = row.metaFor(rowItem),
								onFocus = {
									hero = rowItem
									heroRow = row.title
								},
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
