package org.jellyfin.androidtv.ui.notflix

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.Fragment
import androidx.fragment.compose.content
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import org.jellyfin.androidtv.constant.Extras
import org.jellyfin.androidtv.data.service.BackgroundService
import org.jellyfin.androidtv.ui.base.JellyfinTheme
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CollectionType
import org.jellyfin.sdk.model.api.ItemSortBy
import org.koin.compose.koinInject
import java.util.UUID

private enum class NxSort(val label: String, val sort: ItemSortBy, val descending: Boolean) {
	RECENT("Recently added", ItemSortBy.DATE_CREATED, true),
	NAME("A–Z", ItemSortBy.SORT_NAME, false),
	YEAR("Year", ItemSortBy.PRODUCTION_YEAR, true),
}

@Composable
fun NxChip(label: String, selected: Boolean, onClick: () -> Unit) {
	NxFocusable(onClick = onClick) { focused ->
		Box(
			contentAlignment = Alignment.Center,
			modifier = Modifier
				.nxRing(focused, RoundedCornerShape(13.dp), 2.dp)
				.height(26.dp)
				.clip(RoundedCornerShape(13.dp))
				.background(
					when {
						focused -> Color.White
						selected -> Color.White.copy(alpha = 0.9f)
						else -> Color.White.copy(alpha = 0.1f)
					}
				)
				.padding(horizontal = 12.dp),
		) {
			Text(
				label,
				color = if (focused || selected) Nx.Bg else Nx.Text,
				fontSize = 10.5.sp,
				fontWeight = FontWeight.SemiBold,
			)
		}
	}
}

/** Poster grid with sort chips, shared by the Movies / Shows / My List tabs and library screens. */
@Composable
fun NxLibraryContent(
	title: String,
	parentId: UUID?,
	kinds: List<BaseItemKind>,
	favoritesOnly: Boolean,
	topPadding: Dp,
	header: (@Composable () -> Unit)? = null,
	topSignal: Int = 0,
) {
	val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
	LaunchedEffect(topSignal) { if (topSignal > 0) gridState.scrollToItem(0) }
	var sort by remember(title) { mutableStateOf(NxSort.RECENT) }
	var unplayed by remember(title) { mutableStateOf(false) }
	var items by remember(title) { mutableStateOf<List<BaseItemDto>>(emptyList()) }
	var total by remember(title) { mutableIntStateOf(-1) }
	var loading by remember(title) { mutableStateOf(false) }
	val scope = rememberCoroutineScope()

	fun load(reset: Boolean) {
		if (loading) return
		if (!reset && total >= 0 && items.size >= total) return
		loading = true
		scope.launch {
			val start = if (reset) 0 else items.size
			val page = NxData.library(parentId, kinds, sort.sort, sort.descending, unplayed, favoritesOnly, start)
			items = if (reset) page.items else items + page.items
			total = page.total
			loading = false
		}
	}

	LaunchedEffect(title, sort, unplayed) {
		loading = false
		load(reset = true)
	}

	val context = androidx.compose.ui.platform.LocalContext.current

	Column(
		Modifier
			.fillMaxSize()
			.padding(top = topPadding)
	) {
		header?.invoke()
		Row(
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.spacedBy(10.dp),
			modifier = Modifier
				.fillMaxWidth()
				.padding(start = Nx.Pad, end = Nx.Pad, top = 12.dp, bottom = 14.dp),
		) {
			Text(title, color = Nx.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 8.dp))
			NxSort.entries.forEach { option ->
				NxChip(option.label, selected = sort == option) { sort = option }
			}
			NxChip("Unplayed", selected = unplayed) { unplayed = !unplayed }
			Spacer(Modifier.weight(1f))
			if (total >= 0) Text("Showing $total titles", color = Nx.Faint, fontSize = 10.sp)
		}

		if (total == 0) {
			Text(
				if (favoritesOnly) "Nothing in My List yet. Use “My List” on any title to add it." else "No titles found.",
				color = Nx.Faint,
				fontSize = 13.sp,
				modifier = Modifier.padding(start = Nx.Pad, top = 20.dp),
			)
		}

		LazyVerticalGrid(
			state = gridState,
			columns = GridCells.Fixed(8),
			horizontalArrangement = Arrangement.spacedBy(14.dp),
			verticalArrangement = Arrangement.spacedBy(15.dp),
			contentPadding = PaddingValues(start = Nx.Pad, end = Nx.Pad, top = 6.dp, bottom = 40.dp),
			modifier = Modifier.fillMaxSize(),
		) {
			itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
				NxPosterCard(
					item = item,
					width = 95.dp,
					onClick = { NxNav.details(item) },
					onFocus = { if (index >= items.size - 16) load(reset = false) },
				)
			}
		}
	}
}

/** Library opened from elsewhere in the app (collections, genres, library tiles). */
class NxLibraryFragment : Fragment() {
	override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?) = content {
		val folder = remember {
			arguments?.getString(Extras.Folder)?.let { runCatching { Json.decodeFromString<BaseItemDto>(it) }.getOrNull() }
		}
		val includeType = remember { arguments?.getString(Extras.IncludeType) }
		val backgroundService = koinInject<BackgroundService>()
		LaunchedEffect(Unit) { backgroundService.clearBackgrounds() }

		val kinds = when {
			includeType != null -> listOfNotNull(BaseItemKind.entries.firstOrNull { it.serialName.equals(includeType, ignoreCase = true) })
			folder?.collectionType == CollectionType.MOVIES -> listOf(BaseItemKind.MOVIE)
			folder?.collectionType == CollectionType.TVSHOWS -> listOf(BaseItemKind.SERIES)
			folder?.collectionType == CollectionType.BOXSETS -> listOf(BaseItemKind.BOX_SET)
			else -> emptyList()
		}

		var headerFocused by remember { mutableStateOf(false) }
		var topSignal by remember { mutableIntStateOf(0) }
		val backFocus = remember { androidx.compose.ui.focus.FocusRequester() }
		// Back: first to the header, then leave
		androidx.activity.compose.BackHandler(enabled = !headerFocused) {
			topSignal++
			runCatching { backFocus.requestFocus() }
		}

		JellyfinTheme {
			Box(Modifier.fillMaxSize().background(Nx.Bg)) {
				NxLibraryContent(
					topSignal = topSignal,
					title = folder?.name ?: arguments?.getString("Title") ?: "Library",
					parentId = folder?.id,
					kinds = kinds,
					favoritesOnly = false,
					topPadding = 0.dp,
					header = {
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
					},
				)
			}
		}
	}
}
