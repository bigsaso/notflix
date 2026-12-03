package org.jellyfin.androidtv.ui.notflix

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.data.repository.ItemRepository
import org.jellyfin.androidtv.ui.navigation.Destinations
import org.jellyfin.androidtv.ui.navigation.NavigationRepository
import org.jellyfin.androidtv.util.PlaybackHelper
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.api.client.extensions.playStateApi
import org.jellyfin.sdk.api.client.extensions.tvShowsApi
import org.jellyfin.sdk.api.client.extensions.userLibraryApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.ItemFilter
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.MediaType
import org.jellyfin.sdk.model.api.SortOrder
import org.koin.java.KoinJavaComponent
import timber.log.Timber
import java.util.UUID

/** Thin data layer for the Notflix screens. Every call is safe: errors give empty results. */
object NxData {
	private val api: ApiClient get() = KoinJavaComponent.get(ApiClient::class.java)

	val browseFields = ItemRepository.browseFields
	val detailFields = ItemRepository.itemFields + setOf(ItemFields.PEOPLE, ItemFields.STUDIOS, ItemFields.GENRES)

	private suspend fun <T> safe(default: T, block: suspend () -> T): T = withContext(Dispatchers.IO) {
		try {
			block()
		} catch (error: Exception) {
			Timber.w(error, "Notflix request failed")
			default
		}
	}

	suspend fun resume(): List<BaseItemDto> = safe(emptyList()) {
		api.itemsApi.getResumeItems(
			fields = browseFields,
			imageTypeLimit = 1,
			limit = 20,
			mediaTypes = listOf(MediaType.VIDEO),
			includeItemTypes = listOf(BaseItemKind.EPISODE, BaseItemKind.MOVIE, BaseItemKind.VIDEO),
		).content.items
	}

	suspend fun nextUp(): List<BaseItemDto> = safe(emptyList()) {
		api.tvShowsApi.getNextUp(
			imageTypeLimit = 1,
			limit = 20,
			enableResumable = false,
			fields = browseFields,
		).content.items
	}

	suspend fun latest(kind: BaseItemKind): List<BaseItemDto> = safe(emptyList()) {
		api.userLibraryApi.getLatestMedia(
			fields = browseFields,
			limit = 20,
			includeItemTypes = listOf(kind),
		).content
	}

	suspend fun favorites(): List<BaseItemDto> = safe(emptyList()) {
		api.itemsApi.getItems(
			recursive = true,
			filters = listOf(ItemFilter.IS_FAVORITE),
			includeItemTypes = listOf(BaseItemKind.MOVIE, BaseItemKind.SERIES),
			sortBy = listOf(ItemSortBy.DATE_CREATED),
			sortOrder = listOf(SortOrder.DESCENDING),
			fields = browseFields,
			limit = 40,
		).content.items
	}

	suspend fun item(id: UUID): BaseItemDto? = safe(null) {
		api.userLibraryApi.getItem(itemId = id).content
	}

	suspend fun seasons(seriesId: UUID): List<BaseItemDto> = safe(emptyList()) {
		api.tvShowsApi.getSeasons(seriesId = seriesId, fields = browseFields).content.items
	}

	suspend fun episodes(seriesId: UUID, seasonId: UUID): List<BaseItemDto> = safe(emptyList()) {
		api.tvShowsApi.getEpisodes(
			seriesId = seriesId,
			seasonId = seasonId,
			fields = browseFields + setOf(ItemFields.MEDIA_STREAMS),
		).content.items
	}

	suspend fun nextUpFor(seriesId: UUID): BaseItemDto? = safe(null) {
		api.tvShowsApi.getNextUp(seriesId = seriesId, fields = ItemRepository.itemFields, limit = 1).content.items.firstOrNull()
	}

	suspend fun firstEpisode(seriesId: UUID): BaseItemDto? = safe(null) {
		api.tvShowsApi.getEpisodes(seriesId = seriesId, fields = ItemRepository.itemFields, limit = 1).content.items.firstOrNull()
	}

	suspend fun similar(id: UUID): List<BaseItemDto> = safe(emptyList()) {
		api.libraryApi.getSimilarItems(itemId = id, limit = 16, fields = browseFields).content.items
	}

	data class Page(val items: List<BaseItemDto>, val total: Int)

	suspend fun library(
		parentId: UUID?,
		kinds: List<BaseItemKind>,
		sort: ItemSortBy,
		descending: Boolean,
		unplayedOnly: Boolean,
		favoritesOnly: Boolean,
		start: Int,
		limit: Int = 64,
	): Page = safe(Page(emptyList(), 0)) {
		val filters = buildList {
			if (unplayedOnly) add(ItemFilter.IS_UNPLAYED)
			if (favoritesOnly) add(ItemFilter.IS_FAVORITE)
		}
		val result = api.itemsApi.getItems(
			parentId = parentId,
			recursive = true,
			includeItemTypes = kinds.ifEmpty { null },
			filters = filters.ifEmpty { null },
			sortBy = listOf(sort, ItemSortBy.SORT_NAME),
			sortOrder = listOf(if (descending) SortOrder.DESCENDING else SortOrder.ASCENDING),
			fields = browseFields,
			imageTypeLimit = 1,
			startIndex = start,
			limit = limit,
			enableTotalRecordCount = true,
		).content
		Page(result.items, result.totalRecordCount ?: result.items.size)
	}

	suspend fun search(query: String): List<BaseItemDto> = safe(emptyList()) {
		api.itemsApi.getItems(
			searchTerm = query,
			recursive = true,
			includeItemTypes = listOf(BaseItemKind.MOVIE, BaseItemKind.SERIES),
			fields = browseFields,
			imageTypeLimit = 1,
			limit = 30,
		).content.items
	}

	suspend fun setFavorite(id: UUID, favorite: Boolean): Boolean = safe(false) {
		if (favorite) api.userLibraryApi.markFavoriteItem(itemId = id) else api.userLibraryApi.unmarkFavoriteItem(itemId = id)
		true
	}

	suspend fun setPlayed(id: UUID, played: Boolean): Boolean = safe(false) {
		if (played) api.playStateApi.markPlayedItem(itemId = id) else api.playStateApi.markUnplayedItem(itemId = id)
		true
	}
}


/** Navigation and playback shortcuts. */
object NxNav {
	private val navigation: NavigationRepository get() = KoinJavaComponent.get(NavigationRepository::class.java)
	private val playbackHelper: PlaybackHelper get() = KoinJavaComponent.get(PlaybackHelper::class.java)

	fun details(item: BaseItemDto) = navigation.navigate(Destinations.itemDetails(item.id))

	/** Play [item], resuming where it was left off. */
	fun play(context: Context, item: BaseItemDto) = playbackHelper.retrieveAndPlay(item.id, false, context)

	/** Play [item] from the beginning. */
	fun playFromStart(context: Context, item: BaseItemDto) =
		playbackHelper.retrieveAndPlay(listOf(item.id), false, 0L, null, context)

	fun search() = navigation.navigate(Destinations.search())

	fun back() {
		if (navigation.canGoBack) navigation.goBack() else navigation.navigate(Destinations.home)
	}
}
