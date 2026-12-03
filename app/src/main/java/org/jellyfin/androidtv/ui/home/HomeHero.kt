package org.jellyfin.androidtv.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind

private val HeroMuted = Color(0xFFD6D6DA)
private val HeroAccent = Color(0xFFFFB020)

/**
 * Netflix-style billboard shown above the home rows. It follows the focused card.
 */
@Composable
fun HomeHero(item: BaseItemDto?, modifier: Modifier = Modifier) {
	Box(
		modifier = modifier
			.fillMaxWidth()
			.height(170.dp)
			.background(Brush.horizontalGradient(0f to Color(0x990B0B0D), 0.6f to Color(0x000B0B0D)))
			.padding(horizontal = 48.dp, vertical = 8.dp)
	) {
		val isLibraryTile = item?.type == BaseItemKind.COLLECTION_FOLDER || item?.type == BaseItemKind.USER_VIEW
		if (item != null && !isLibraryTile) {
			val isEpisode = item.type == BaseItemKind.EPISODE
			val title = if (isEpisode) item.seriesName ?: item.name.orEmpty() else item.name.orEmpty()
			val episodeLine = if (isEpisode) buildString {
				item.parentIndexNumber?.let { append("S$it") }
				item.indexNumber?.let { append(if (isNotEmpty()) " E$it" else "E$it") }
				item.name?.let { append(if (isNotEmpty()) " · $it" else it) }
			} else null
			val runtime = item.runTimeTicks?.let { ticks ->
				val minutes = (ticks / 600_000_000L).toInt()
				if (minutes <= 0) null else if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "${minutes}m"
			}
			val meta = listOfNotNull(
				item.productionYear?.toString(),
				item.officialRating,
				runtime,
			).joinToString("  ·  ")

			Column(
				modifier = Modifier.fillMaxWidth(0.58f),
				verticalArrangement = Arrangement.spacedBy(4.dp),
			) {
				Text(
					text = title,
					color = Color.White,
					fontSize = 28.sp,
					lineHeight = 32.sp,
					fontWeight = FontWeight.Bold,
					maxLines = 2,
					overflow = TextOverflow.Ellipsis,
				)
				if (!episodeLine.isNullOrEmpty()) {
					Text(
						text = episodeLine,
						color = HeroAccent,
						fontSize = 14.sp,
						fontWeight = FontWeight.SemiBold,
						maxLines = 1,
						overflow = TextOverflow.Ellipsis,
					)
				}
				if (meta.isNotEmpty()) {
					Text(
						text = meta,
						color = HeroMuted,
						fontSize = 13.sp,
						maxLines = 1,
					)
				}
				if (!item.overview.isNullOrBlank()) {
					Text(
						text = item.overview.orEmpty(),
						color = HeroMuted,
						fontSize = 13.sp,
						lineHeight = 18.sp,
						maxLines = 2,
						overflow = TextOverflow.Ellipsis,
					)
				}
			}
		}
	}
}
