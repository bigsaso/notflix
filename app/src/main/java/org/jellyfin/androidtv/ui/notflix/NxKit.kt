package org.jellyfin.androidtv.ui.notflix

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.ImageLoader
import coil3.compose.AsyncImage
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.base.Icon
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.util.apiclient.JellyfinImage
import org.jellyfin.androidtv.util.apiclient.getUrl
import org.jellyfin.androidtv.util.apiclient.itemBackdropImages
import org.jellyfin.androidtv.util.apiclient.itemImages
import org.jellyfin.androidtv.util.apiclient.parentBackdropImages
import org.jellyfin.androidtv.util.apiclient.parentImages
import org.jellyfin.androidtv.util.apiclient.seriesPrimaryImage
import org.jellyfin.androidtv.util.apiclient.seriesThumbImage
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ImageType
import org.koin.compose.koinInject

// ---- Design tokens (design px / 2 = dp on a 1080p TV) ----

object Nx {
	val Bg = Color(0xFF0B0B0D)
	val Accent = Color(0xFFFFB020)
	val Text = Color(0xFFF5F5F5)
	val Muted = Color(0xFFD6D6DA)
	val Dim = Color(0xFFB8B8C0)
	val Faint = Color(0xFF9A9AA3)
	val Field = Color(0xFF17171B)
	val FieldBorder = Color(0xFF34343C)
	val Key = Color(0xFF1D1D22)
	val Panel = Color(0xF516161B)
	val Glass = Color.White.copy(alpha = 0.18f)
	val GlassSoft = Color.White.copy(alpha = 0.12f)

	val Bebas = FontFamily(Font(R.font.bebas_neue))

	val Pad = 40.dp
	val Radius = RoundedCornerShape(5.dp)
	val RadiusLg = RoundedCornerShape(9.dp)

	const val BRAND = "NOTFLIX"
}

// ---- Focus helpers ----

/** Clickable + focusable area that reports its focus state to [content]. */
@Composable
fun NxFocusable(
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	onFocus: () -> Unit = {},
	content: @Composable BoxScope.(focused: Boolean) -> Unit,
) {
	val interaction = remember { MutableInteractionSource() }
	val focused by interaction.collectIsFocusedAsState()
	Box(
		modifier = modifier
			.onFocusChanged { if (it.isFocused) onFocus() }
			.clickable(interactionSource = interaction, indication = null, onClick = onClick),
	) {
		content(focused)
	}
}

/** White double ring used across the design for the focused element. */
fun Modifier.nxRing(focused: Boolean, shape: Shape, width: Dp = 1.5.dp): Modifier =
	if (!focused) this
	else this.border(width, Color.White, shape)

// ---- Basic building blocks ----

/** The N▶TFLIX wordmark. [size] is the visual cap height in sp, matching the old text size. */
@Composable
fun NxBrand(size: TextUnit = 26.sp, modifier: Modifier = Modifier) {
	// The vector's letters fill 56 of its 72 units of height, starting 18.4 units in from the left
	val height = (size.value * 0.95f).dp
	androidx.compose.foundation.Image(
		painter = painterResource(R.drawable.app_logo),
		contentDescription = Nx.BRAND,
		modifier = modifier
			.height(height)
			.width(height * (252f / 72f))
			.offset(x = -(height * (18.4f / 72f))),
	)
}

@Composable
fun NxIcon(res: Int, size: Dp = 14.dp, tint: Color = Color.White, modifier: Modifier = Modifier) = Icon(
	painter = painterResource(res),
	contentDescription = null,
	tint = tint,
	modifier = modifier.size(size),
)

/** Big rectangular button: white when focused/primary, glass otherwise. */
@Composable
fun NxButton(
	text: String?,
	icon: Int?,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	primary: Boolean = false,
	accent: Boolean = false,
	height: Dp = 34.dp,
	onFocus: () -> Unit = {},
) {
	NxFocusable(onClick = onClick, onFocus = onFocus, modifier = modifier) { focused ->
		val bg = when {
			focused -> Color.White
			accent -> Nx.Accent
			primary -> Color.White.copy(alpha = 0.85f)
			else -> Nx.Glass
		}
		val fg = if (focused || primary || accent) Nx.Bg else Color.White
		Row(
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.spacedBy(7.dp),
			modifier = Modifier
				.scale(if (focused) 1.04f else 1f)
				.nxRing(focused, Nx.Radius)
				.height(height)
				.clip(Nx.Radius)
				.background(bg)
				.padding(horizontal = if (text == null) 0.dp else 18.dp)
				.let { if (text == null) it.width(height) else it },
		) {
			if (text == null) {
				Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
					if (icon != null) NxIcon(icon, 15.dp, fg)
				}
			} else {
				if (icon != null) NxIcon(icon, 14.dp, fg)
				Text(text, color = fg, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
			}
		}
	}
}

/** Round icon button used in the nav bar and the player. */
@Composable
fun NxCircleButton(
	icon: Int,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	size: Dp = 28.dp,
	iconSize: Dp = 14.dp,
	active: Boolean = false,
	solid: Boolean = false,
	label: String? = null,
) {
	NxFocusable(onClick = onClick, modifier = modifier) { focused ->
		val bg = when {
			focused || solid -> Color.White
			active -> Nx.Accent
			else -> Color.White.copy(alpha = 0.14f)
		}
		val fg = if (focused || solid || active) Nx.Bg else Color.White
		Box(
			contentAlignment = Alignment.Center,
			modifier = Modifier
				.scale(if (focused) 1.08f else 1f)
				.nxRing(focused, CircleShape)
				.size(size)
				.clip(CircleShape)
				.background(bg),
		) {
			NxIcon(icon, iconSize, fg)
			if (label != null) Text(label, color = fg, fontSize = 6.sp, fontWeight = FontWeight.Bold)
		}
	}
}

@Composable
fun NxBackPill(onClick: () -> Unit, modifier: Modifier = Modifier) {
	NxFocusable(onClick = onClick, modifier = modifier) { focused ->
		Row(
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.spacedBy(6.dp),
			modifier = Modifier
				.height(26.dp)
				.clip(RoundedCornerShape(13.dp))
				.background(if (focused) Color.White else Nx.GlassSoft)
				.padding(start = 8.dp, end = 12.dp),
		) {
			val fg = if (focused) Nx.Bg else Color.White
			NxIcon(R.drawable.nx_back, 13.dp, fg)
			Text("Back", color = fg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
		}
	}
}

@Composable
fun NxRatingBox(text: String) = Box(
	modifier = Modifier
		.border(1.dp, Color(0xFF8D8D96), RoundedCornerShape(2.dp))
		.padding(horizontal = 5.dp, vertical = 1.dp)
) {
	Text(text, color = Nx.Muted, fontSize = 10.sp, maxLines = 1)
}

@Composable
fun NxMetaRow(parts: List<String>, rating: String?) {
	Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
		parts.firstOrNull()?.let { Text(it, color = Nx.Muted, fontSize = 12.sp) }
		if (!rating.isNullOrBlank()) NxRatingBox(rating)
		parts.drop(1).forEach { Text(it, color = Nx.Muted, fontSize = 12.sp, maxLines = 1) }
	}
}

@Composable
fun NxImage(
	url: String?,
	modifier: Modifier = Modifier,
	contentScale: ContentScale = ContentScale.Crop,
	alignment: Alignment = Alignment.Center,
) {
	if (url == null) {
		Box(modifier.background(Brush.linearGradient(listOf(Color(0xFF2A2A31), Color(0xFF151519)))))
		return
	}
	AsyncImage(
		model = url,
		contentDescription = null,
		imageLoader = koinInject<ImageLoader>(),
		contentScale = contentScale,
		alignment = alignment,
		modifier = if (contentScale == ContentScale.Crop) modifier.background(Color(0xFF1A1A1F)) else modifier,
	)
}

@Composable
fun NxProgressBar(percent: Float, modifier: Modifier = Modifier, height: Dp = 3.dp) {
	Box(modifier.fillMaxWidth().height(height).background(Color.White.copy(alpha = 0.28f))) {
		Box(Modifier.fillMaxWidth(percent.coerceIn(0f, 1f)).height(height).background(Nx.Accent))
	}
}

// ---- Cards ----

/** 16:9 card with title over a gradient, optional meta line and progress. */
@Composable
fun NxLandscapeCard(
	item: BaseItemDto,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	width: Dp = 160.dp,
	meta: String? = null,
	showTitle: Boolean = true,
	badge: String? = null,
	onFocus: () -> Unit = {},
) {
	val api = koinInject<ApiClient>()
	val url = remember(item.id) { item.landscapeImage()?.getUrl(api, maxWidth = 480) }
	NxFocusable(onClick = onClick, onFocus = onFocus, modifier = modifier) { focused ->
		Box(
			modifier = Modifier
				.scale(if (focused) 1.05f else 1f)
				.nxRing(focused, Nx.Radius, width = 2.dp)
				.width(width)
				.height(width * 9 / 16)
				.clip(Nx.Radius),
		) {
			NxImage(url, Modifier.fillMaxSize())
			if (showTitle) {
				Column(
					modifier = Modifier
						.align(Alignment.BottomStart)
						.fillMaxWidth()
						.background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xC7000000))))
						.padding(start = 8.dp, end = 8.dp, top = 17.dp, bottom = 9.dp),
				) {
					Text(item.displayTitle(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
					if (!meta.isNullOrBlank()) Text(meta, color = Color(0xFFCFCFD6), fontSize = 8.5.sp, maxLines = 1)
				}
			}
			if (badge != null) {
				Box(
					Modifier
						.padding(6.dp)
						.clip(RoundedCornerShape(3.dp))
						.background(Color(0x99000000))
						.padding(horizontal = 5.dp, vertical = 1.dp)
				) { Text(badge, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
			}
			val pct = item.userData?.playedPercentage
			if (pct != null && pct > 0) NxProgressBar((pct / 100).toFloat(), Modifier.align(Alignment.BottomStart))
		}
	}
}

/** 2:3 poster with title and year below. */
@Composable
fun NxPosterCard(
	item: BaseItemDto,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	width: Dp = 95.dp,
	subtitle: String? = item.productionYear?.toString(),
	onFocus: () -> Unit = {},
) {
	val api = koinInject<ApiClient>()
	val url = remember(item.id) { item.posterImage()?.getUrl(api, maxWidth = 300) }
	NxFocusable(onClick = onClick, onFocus = onFocus, modifier = modifier.width(width)) { focused ->
		Column {
			Box(
				modifier = Modifier
					.scale(if (focused) 1.06f else 1f)
					.nxRing(focused, Nx.Radius, width = 2.dp)
					.width(width)
					.height(width * 3 / 2)
					.clip(Nx.Radius),
			) {
				NxImage(url, Modifier.fillMaxSize())
				if (item.isNew()) {
					Box(
						Modifier
							.padding(5.dp)
							.clip(RoundedCornerShape(3.dp))
							.background(Nx.Accent)
							.padding(horizontal = 6.dp, vertical = 2.dp)
					) { Text("NEW", color = Nx.Bg, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp) }
				}
				if (item.userData?.played == true) {
					Box(
						contentAlignment = Alignment.Center,
						modifier = Modifier
							.align(Alignment.TopEnd)
							.padding(5.dp)
							.size(17.dp)
							.clip(CircleShape)
							.background(Color(0xA6000000)),
					) { NxIcon(R.drawable.nx_check, 10.dp) }
				}
				val pct = item.userData?.playedPercentage
				if (pct != null && pct > 0) NxProgressBar((pct / 100).toFloat(), Modifier.align(Alignment.BottomStart))
			}
			Text(
				item.displayTitle(),
				color = if (focused) Color.White else Nx.Text,
				fontSize = 10.5.sp,
				fontWeight = FontWeight.SemiBold,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis,
				modifier = Modifier.padding(top = 5.dp),
			)
			if (!subtitle.isNullOrBlank()) Text(subtitle, color = Nx.Faint, fontSize = 8.5.sp, maxLines = 1)
		}
	}
}

@Composable
fun NxSectionTitle(text: String, modifier: Modifier = Modifier) = Text(
	text,
	color = Nx.Text,
	fontSize = 14.sp,
	fontWeight = FontWeight.SemiBold,
	modifier = modifier,
)

/** Backdrop placed top-right with the design's left and bottom fades. */
@Composable
fun NxBackdrop(item: BaseItemDto?, height: Dp, modifier: Modifier = Modifier) {
	val api = koinInject<ApiClient>()
	val url = remember(item?.id) { item?.backdropImage()?.getUrl(api, maxWidth = 1280) }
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

// ---- Item helpers ----

fun BaseItemDto.displayTitle(): String = when (type) {
	BaseItemKind.EPISODE -> seriesName ?: name.orEmpty()
	else -> name.orEmpty()
}

fun BaseItemDto.episodeCode(): String? {
	if (type != BaseItemKind.EPISODE) return null
	val s = parentIndexNumber?.let { "S$it" }.orEmpty()
	val e = indexNumber?.let { "E$it" }.orEmpty()
	return listOf(s, e).filter { it.isNotEmpty() }.joinToString(" ").ifEmpty { null }
}

fun BaseItemDto.isNew(): Boolean {
	val created = dateCreated ?: return false
	return created.isAfter(java.time.LocalDateTime.now().minusDays(14))
}

fun formatMinutes(minutes: Long): String = when {
	minutes <= 0 -> ""
	minutes >= 60 -> "${minutes / 60}h ${"%02d".format(minutes % 60)}m"
	else -> "${minutes}m"
}

fun BaseItemDto.runtimeText(): String? = runTimeTicks?.let { formatMinutes(it / 600_000_000L) }?.ifEmpty { null }

fun BaseItemDto.timeLeftText(): String? {
	val total = runTimeTicks ?: return null
	val pos = userData?.playbackPositionTicks ?: return null
	if (pos <= 0) return null
	val left = (total - pos) / 600_000_000L
	return when {
		left <= 0 -> null
		left >= 60 -> "${left / 60}h ${left % 60}m left"
		else -> "$left min left"
	}
}

fun BaseItemDto.continueMeta(): String = listOfNotNull(episodeCode(), timeLeftText()).joinToString(" · ")

fun BaseItemDto.landscapeImage(): JellyfinImage? = when (type) {
	BaseItemKind.EPISODE -> parentImages[ImageType.THUMB] ?: seriesThumbImage ?: parentBackdropImages.orEmptyFirst() ?: itemImages[ImageType.PRIMARY]
	else -> itemImages[ImageType.THUMB] ?: itemBackdropImages.orEmptyFirst() ?: parentBackdropImages.orEmptyFirst() ?: itemImages[ImageType.PRIMARY]
}

fun BaseItemDto.episodeStill(): JellyfinImage? = itemImages[ImageType.PRIMARY] ?: itemImages[ImageType.THUMB] ?: parentBackdropImages.orEmptyFirst()

fun BaseItemDto.posterImage(): JellyfinImage? = when (type) {
	BaseItemKind.EPISODE -> seriesPrimaryImage ?: itemImages[ImageType.PRIMARY]
	else -> itemImages[ImageType.PRIMARY]
}

fun BaseItemDto.backdropImage(): JellyfinImage? =
	itemBackdropImages.orEmptyFirst() ?: parentBackdropImages.orEmptyFirst() ?: itemImages[ImageType.THUMB] ?: itemImages[ImageType.PRIMARY]

fun BaseItemDto.logoImage(): JellyfinImage? = itemImages[ImageType.LOGO] ?: parentImages[ImageType.LOGO]

private fun List<JellyfinImage>?.orEmptyFirst(): JellyfinImage? = this?.firstOrNull()

fun Context.nxToast(text: String) = android.widget.Toast.makeText(this, text, android.widget.Toast.LENGTH_SHORT).show()
