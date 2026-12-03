package org.jellyfin.androidtv.ui.notflix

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.data.service.BackgroundService
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.koin.compose.koinInject

private val letterKeys = ('a'..'z').map { it.toString() } + listOf("spc", "del", "clr", "123")
private val digitKeys = ('1'..'9').map { it.toString() } + listOf("0", "'", "-", ":", "&", ".", "!", "?", ",") + listOf("spc", "del", "clr", "abc")

@Composable
fun NxSearchScreen(initialQuery: String?) {
	val backgroundService = koinInject<BackgroundService>()
	var query by rememberSaveable { mutableStateOf(initialQuery.orEmpty()) }
	var digits by remember { mutableStateOf(false) }
	var results by remember { mutableStateOf<List<BaseItemDto>?>(null) }
	var fallback by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
	var seerrResults by remember { mutableStateOf<List<SeerrTitle>>(emptyList()) }
	val context = androidx.compose.ui.platform.LocalContext.current
	val scope = androidx.compose.runtime.rememberCoroutineScope()
	val firstKey = remember { FocusRequester() }
	val backFocus = remember { FocusRequester() }
	var headerFocused by remember { mutableStateOf(false) }
	val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
	// Back: first to the header, then leave
	androidx.activity.compose.BackHandler(enabled = !headerFocused) {
		scope.launch { gridState.scrollToItem(0) }
		runCatching { backFocus.requestFocus() }
	}

	LaunchedEffect(Unit) {
		backgroundService.clearBackgrounds()
		runCatching { firstKey.requestFocus() }
		fallback = (NxData.latest(BaseItemKind.MOVIE).take(10) + NxData.latest(BaseItemKind.EPISODE).take(10))
	}

	LaunchedEffect(query) {
		if (query.isBlank()) {
			results = null
			seerrResults = emptyList()
			return@LaunchedEffect
		}
		delay(350)
		results = NxData.search(query.trim())
		seerrResults = if (NxSeerr.isConfigured(context)) NxSeerr.search(query.trim()).filterNot { it.available } else emptyList()
	}

	Box(Modifier.fillMaxSize().background(Nx.Bg)) {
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

		// Keyboard
		Column(
			Modifier
				.padding(start = Nx.Pad, top = 75.dp)
				.width(277.dp)
		) {
			Row(
				verticalAlignment = Alignment.CenterVertically,
				modifier = Modifier
					.fillMaxWidth()
					.height(38.dp)
					.clip(RoundedCornerShape(6.dp))
					.background(Nx.Field)
					.border(1.dp, Nx.FieldBorder, RoundedCornerShape(6.dp))
					.padding(horizontal = 12.dp),
			) {
				Text(
					query.ifEmpty { "Search titles" },
					color = if (query.isEmpty()) Nx.Faint else Nx.Text,
					fontSize = 16.sp,
					fontWeight = FontWeight.Medium,
					maxLines = 1,
				)
				Box(Modifier.padding(start = 1.dp).width(1.5.dp).height(18.dp).background(Nx.Accent))
			}
			Spacer(Modifier.height(11.dp))

			val keys = if (digits) digitKeys else letterKeys
			keys.chunked(6).forEachIndexed { rowIndex, rowKeys ->
				Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.padding(bottom = 5.dp)) {
					rowKeys.forEachIndexed { i, key ->
						NxKey(
							label = key,
							modifier = Modifier
								.weight(1f)
								.let { if (rowIndex == 0 && i == 0) it.focusRequester(firstKey) else it },
							onClick = {
								when (key) {
									"spc" -> query += " "
									"del" -> query = query.dropLast(1)
									"clr" -> query = ""
									"123" -> digits = true
									"abc" -> digits = false
									else -> query += key
								}
							},
						)
					}
					repeat(6 - rowKeys.size) { Spacer(Modifier.weight(1f)) }
				}
			}
			Text(
				if (NxSeerr.isConfigured(context)) "Searches your server and Seerr" else "Searches movies and shows on your server",
				color = Nx.Faint,
				fontSize = 10.5.sp,
				modifier = Modifier.padding(top = 10.dp),
			)
		}

		// Results
		Column(
			Modifier
				.padding(start = 360.dp, top = 75.dp, end = Nx.Pad)
				.fillMaxSize()
		) {
			val list = results
			val title = when {
				query.isBlank() -> "Recently added"
				list == null -> "Searching…"
				list.isEmpty() -> "No results for “$query”"
				else -> "Top results for “$query”"
			}
			Text(title, color = Nx.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 11.dp))
			LazyVerticalGrid(
				state = gridState,
				columns = GridCells.Fixed(5),
				horizontalArrangement = Arrangement.spacedBy(14.dp),
				verticalArrangement = Arrangement.spacedBy(15.dp),
				contentPadding = PaddingValues(top = 4.dp, bottom = 40.dp, start = 4.dp, end = 4.dp),
				modifier = Modifier.fillMaxSize(),
			) {
				items(if (query.isBlank()) fallback else list.orEmpty(), key = { it.id.toString() }) { item ->
					NxPosterCard(
						item = item,
						width = 95.dp,
						subtitle = listOfNotNull(
							if (item.type == BaseItemKind.SERIES) "Series" else "Movie",
							item.productionYear?.toString(),
						).joinToString(" · "),
						onClick = { NxNav.details(item) },
					)
				}
				if (query.isNotBlank() && seerrResults.isNotEmpty()) {
					item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }, key = "seerr-header") {
						Text(
							"Not in your library",
							color = Nx.Text,
							fontSize = 15.sp,
							fontWeight = FontWeight.SemiBold,
							modifier = Modifier.padding(top = 10.dp),
						)
					}
					items(seerrResults, key = { "seerr-${it.mediaType}-${it.tmdbId}" }) { title ->
						NxSeerrPoster(title, onClick = { scope.launch { NxSeerrNav.open(title) } })
					}
				}
			}
		}
	}
}

@Composable
private fun NxKey(label: String, modifier: Modifier, onClick: () -> Unit) {
	NxFocusable(onClick = onClick, modifier = modifier) { focused ->
		Box(
			contentAlignment = Alignment.Center,
			modifier = Modifier
				.scale(if (focused) 1.06f else 1f)
				.fillMaxWidth()
				.height(42.dp)
				.clip(RoundedCornerShape(5.dp))
				.background(if (focused) Color.White else Nx.Key),
		) {
			Text(
				label.uppercase(),
				color = if (focused) Nx.Bg else Nx.Text,
				fontSize = if (label.length > 1) 10.sp else 15.sp,
				fontWeight = FontWeight.SemiBold,
			)
		}
	}
}
