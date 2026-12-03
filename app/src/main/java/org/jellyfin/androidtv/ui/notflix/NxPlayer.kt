package org.jellyfin.androidtv.ui.notflix

import android.content.Context
import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.preference.constant.ZoomMode
import org.jellyfin.androidtv.ui.base.JellyfinTheme
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.playback.CustomPlaybackOverlayFragment
import org.jellyfin.androidtv.ui.playback.PlaybackController
import org.jellyfin.androidtv.ui.playback.PlaybackControllerContainer
import org.jellyfin.androidtv.ui.playback.setSubtitleIndex
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamType
import org.koin.java.KoinJavaComponent

/** Shared visibility state between the legacy player fragment and the Compose overlay. */
object NxPlayerUi {
	val visible = MutableStateFlow(false)

	@JvmStatic
	fun show() {
		visible.value = true
	}

	@JvmStatic
	fun hide() {
		visible.value = false
	}

	@JvmStatic
	fun isVisible() = visible.value

	@JvmStatic
	fun createOverlay(context: Context, fragment: CustomPlaybackOverlayFragment): ComposeView = ComposeView(context).apply {
		setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
		setContent {
			JellyfinTheme {
				NxPlayerOverlay(fragment)
			}
		}
	}
}

private enum class NxPanelKind { SUBTITLES, OPENSUBTITLES, AUDIO, SETTINGS }

private data class NxPlayerState(
	val item: BaseItemDto? = null,
	val position: Long = 0,
	val duration: Long = 0,
	val playing: Boolean = false,
	val subtitleIndex: Int = -1,
	val audioIndex: Int = -1,
	val streams: List<MediaStream> = emptyList(),
	val next: BaseItemDto? = null,
	val speed: Float = 1f,
	val zoom: ZoomMode = ZoomMode.FIT,
)

private fun controller(): PlaybackController? =
	KoinJavaComponent.get<PlaybackControllerContainer>(PlaybackControllerContainer::class.java).playbackController

private fun readState(): NxPlayerState {
	val c = controller() ?: return NxPlayerState()
	return NxPlayerState(
		item = c.currentlyPlayingItem,
		position = c.currentPosition,
		duration = c.duration,
		playing = c.isPlaying,
		subtitleIndex = c.subtitleStreamIndex,
		audioIndex = c.audioStreamIndex,
		streams = runCatching { c.currentMediaSource?.mediaStreams.orEmpty() }.getOrDefault(emptyList()),
		next = if (c.hasNextItem()) c.nextItem else null,
		speed = c.playbackSpeed,
		zoom = c.zoomMode,
	)
}

private fun formatTime(ms: Long): String {
	val total = (ms / 1000).coerceAtLeast(0)
	val h = total / 3600
	val m = (total % 3600) / 60
	val s = total % 60
	return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

@Composable
private fun NxPlayerOverlay(fragment: CustomPlaybackOverlayFragment) {
	val visible by NxPlayerUi.visible.collectAsState()
	if (!visible) return

	val context = LocalContext.current
	var state by remember { mutableStateOf(readState()) }
	var panel by remember { mutableStateOf<NxPanelKind?>(null) }
	var lastInteraction by remember { mutableLongStateOf(System.currentTimeMillis()) }
	var pendingSeek by remember { mutableStateOf<Long?>(null) }
	val playFocus = remember { FocusRequester() }

	fun hide() = fragment.nxHideOverlay()

	LaunchedEffect(Unit) {
		while (true) {
			state = readState()
			delay(500)
		}
	}
	LaunchedEffect(Unit) { runCatching { playFocus.requestFocus() } }

	// Auto-hide while playing and no panel is open
	LaunchedEffect(lastInteraction, panel, state.playing) {
		if (panel == null && state.playing) {
			delay(5000)
			hide()
		}
	}

	Box(
		Modifier
			.fillMaxSize()
			.onPreviewKeyEvent { event ->
				lastInteraction = System.currentTimeMillis()
				val code = event.nativeKeyEvent.keyCode
				val isBack = code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_ESCAPE || code == KeyEvent.KEYCODE_BUTTON_B
				if (isBack) {
					if (event.nativeKeyEvent.action == KeyEvent.ACTION_UP) {
						when (panel) {
							null -> hide()
							NxPanelKind.OPENSUBTITLES -> panel = NxPanelKind.SUBTITLES
							else -> panel = null
						}
					}
					true
				} else false
			}
	) {
		// Scrims
		Box(
			Modifier
				.fillMaxWidth()
				.height(120.dp)
				.background(Brush.verticalGradient(listOf(Color(0xD1000000), Color.Transparent)))
		)
		Box(
			Modifier
				.align(Alignment.BottomStart)
				.fillMaxWidth()
				.height(220.dp)
				.background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000))))
		)

		// Header
		val item = state.item
		Row(
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.spacedBy(14.dp),
			modifier = Modifier
				.fillMaxWidth()
				.padding(start = Nx.Pad, end = Nx.Pad, top = 24.dp),
		) {
			NxCircleButton(R.drawable.nx_back, onClick = { fragment.closePlayer() }, size = 30.dp)
			Column(Modifier.weight(1f)) {
				Text(
					item?.displayTitle().orEmpty(),
					color = Color.White,
					fontSize = 16.sp,
					fontWeight = FontWeight.Bold,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
				)
				val sub = when (item?.type) {
					BaseItemKind.EPISODE -> listOfNotNull(item?.episodeCode(), item?.name).joinToString(" · ")
					else -> listOfNotNull(item?.productionYear?.toString(), item?.runtimeText()).joinToString(" · ")
				}
				if (sub.isNotBlank()) Text(sub, color = Color(0xFFCFCFD6), fontSize = 11.sp, maxLines = 1)
			}
			Column(horizontalAlignment = Alignment.End) {
				NxBrand(22.sp)
				if (state.duration > 0) {
					val remaining = ((state.duration - state.position) / state.speed.coerceAtLeast(0.1f)).toLong().coerceAtLeast(0)
					val endsAt = java.util.Date(System.currentTimeMillis() + remaining)
					Text(
						"Ends at ${android.text.format.DateFormat.getTimeFormat(context).format(endsAt)}",
						color = Color(0xFFCFCFD6),
						fontSize = 11.sp,
						modifier = Modifier.padding(top = 4.dp),
					)
				}
			}
		}

		// Seekbar + times
		Column(
			Modifier
				.align(Alignment.BottomStart)
				.fillMaxWidth()
				.padding(start = Nx.Pad, end = Nx.Pad, bottom = 72.dp)
		) {
			val shown = pendingSeek ?: state.position
			NxSeekbar(
				position = shown,
				duration = state.duration,
				onSeek = { delta ->
					val c = controller()
					if (c != null && state.duration > 0) {
						val target = (shown + delta).coerceIn(0, state.duration - 1000)
						pendingSeek = target
						c.seek(target)
					}
				},
				onCenter = { controller()?.playPause() },
			)
			Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
				Text(formatTime(shown), color = Nx.Muted, fontSize = 11.sp)
				Spacer(Modifier.weight(1f))
				Text(formatTime(state.duration), color = Nx.Muted, fontSize = 11.sp)
			}
			LaunchedEffect(state.position) { pendingSeek = null }
		}

		// Controls
		Row(
			verticalAlignment = Alignment.CenterVertically,
			modifier = Modifier
				.align(Alignment.BottomStart)
				.fillMaxWidth()
				.height(44.dp)
				.padding(start = Nx.Pad, end = Nx.Pad)
				.offset(y = (-20).dp),
		) {
			Box(Modifier.weight(1f)) {
				state.next?.let { next ->
					Text(
						"Next up: " + listOfNotNull(next.episodeCode(), next.name).joinToString(" · "),
						color = Nx.Dim,
						fontSize = 10.5.sp,
						maxLines = 1,
						overflow = TextOverflow.Ellipsis,
					)
				}
			}
			Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
				NxCircleButton(R.drawable.nx_replay, onClick = { controller()?.let { it.seek((it.currentPosition - 10_000).coerceAtLeast(0)) } }, size = 36.dp, iconSize = 17.dp, label = "10")
				NxCircleButton(
					if (state.playing) R.drawable.nx_pause else R.drawable.nx_play,
					onClick = { controller()?.playPause() },
					size = 44.dp,
					iconSize = 20.dp,
					solid = true,
					modifier = Modifier.focusRequester(playFocus),
				)
				NxCircleButton(R.drawable.nx_forward, onClick = { controller()?.let { it.seek(it.currentPosition + 10_000) } }, size = 36.dp, iconSize = 17.dp, label = "10")
			}
			Row(
				horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
				modifier = Modifier.weight(1f),
			) {
				if (state.next != null) NxCircleButton(R.drawable.nx_next, onClick = { controller()?.next() }, size = 32.dp, iconSize = 15.dp)
				NxCircleButton(R.drawable.nx_cc, onClick = { panel = NxPanelKind.SUBTITLES }, size = 32.dp, iconSize = 15.dp, active = true)
				NxCircleButton(R.drawable.nx_audio, onClick = { panel = NxPanelKind.AUDIO }, size = 32.dp, iconSize = 15.dp)
				NxCircleButton(R.drawable.nx_tune, onClick = { panel = NxPanelKind.SETTINGS }, size = 32.dp, iconSize = 15.dp)
			}
		}

		// Side panels
		val current = panel
		if (current != null) {
			Box(
				Modifier
					.align(Alignment.TopEnd)
					.padding(top = 75.dp, end = Nx.Pad)
			) {
				NxPlayerPanel(current, state, onPanel = { panel = it }, context = context)
			}
		}
	}
}

@Composable
private fun NxPlayerPanel(kind: NxPanelKind, state: NxPlayerState, onPanel: (NxPanelKind?) -> Unit, context: Context) {
	val firstFocus = remember(kind) { FocusRequester() }
	LaunchedEffect(kind) { runCatching { firstFocus.requestFocus() } }
	val c = controller()

	when (kind) {
		NxPanelKind.SUBTITLES -> NxPanel("Subtitles") {
			NxPanelRow("Off", null, selected = state.subtitleIndex == -1, onClick = { c?.setSubtitleIndex(-1); onPanel(null) }, modifier = Modifier.focusRequester(firstFocus))
			state.streams.filter { it.type == MediaStreamType.SUBTITLE }.forEach { stream ->
				NxPanelRow(
					label = stream.language?.let { lang -> java.util.Locale.forLanguageTag(lang).displayLanguage.ifBlank { lang } } ?: stream.displayTitle ?: "Track ${stream.index}",
					tag = listOfNotNull(
						if (stream.isExternal == true) "External" else "Embedded",
						if (stream.isForced == true) "Forced" else null,
					).joinToString(" · "),
					selected = stream.index == state.subtitleIndex,
					onClick = { c?.setSubtitleIndex(stream.index); onPanel(null) },
				)
			}
			NxPanelRow(
				"Search OpenSubtitles",
				null,
				selected = false,
				dashed = true,
				icon = R.drawable.nx_search,
				onClick = { onPanel(NxPanelKind.OPENSUBTITLES) },
			)
		}

		NxPanelKind.OPENSUBTITLES -> NxPanel("OpenSubtitles") {
			val itemId = state.item?.id
			if (itemId == null) Text("Nothing is playing", color = Nx.Faint, fontSize = 11.sp)
			else NxOpenSubtitlesList(
				itemId = itemId,
				modifier = Modifier.focusRequester(firstFocus),
				onDownloaded = {
					context.nxToast("Subtitles downloaded. Reloading…")
					onPanel(null)
					// Restart the stream so the new subtitle track is picked up
					c?.refreshStream()
				},
			)
		}

		NxPanelKind.AUDIO -> NxPanel("Audio") {
			val tracks = state.streams.filter { it.type == MediaStreamType.AUDIO }
			if (tracks.isEmpty()) Text("No audio tracks", color = Nx.Faint, fontSize = 11.sp)
			tracks.forEachIndexed { i, stream ->
				NxPanelRow(
					label = stream.displayTitle ?: "Track ${stream.index}",
					tag = null,
					selected = stream.index == state.audioIndex,
					onClick = { c?.switchAudioStream(stream.index); onPanel(null) },
					modifier = if (i == 0) Modifier.focusRequester(firstFocus) else Modifier,
				)
			}
		}

		NxPanelKind.SETTINGS -> NxPanel("Playback") {
			val speeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
			NxPanelRow(
				"Speed",
				"${state.speed}x",
				selected = false,
				onClick = {
					val next = speeds[(speeds.indexOfFirst { it >= state.speed - 0.01f }.coerceAtLeast(0) + 1) % speeds.size]
					c?.setPlaybackSpeed(next)
				},
				modifier = Modifier.focusRequester(firstFocus),
			)
			NxPanelRow(
				"Zoom",
				context.getString(state.zoom.nameRes),
				selected = false,
				onClick = {
					val modes = ZoomMode.entries
					c?.setZoom(modes[(modes.indexOf(state.zoom) + 1) % modes.size])
				},
			)
		}
	}
}

@Composable
private fun NxSeekbar(position: Long, duration: Long, onSeek: (Long) -> Unit, onCenter: () -> Unit) {
	val interaction = remember { MutableInteractionSource() }
	val focused by interaction.collectIsFocusedAsState()
	val fraction = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
	BoxWithConstraints(
		contentAlignment = Alignment.CenterStart,
		modifier = Modifier
			.fillMaxWidth()
			.height(20.dp)
			.onKeyEvent { event ->
				if (event.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) return@onKeyEvent false
				when (event.nativeKeyEvent.keyCode) {
					KeyEvent.KEYCODE_DPAD_LEFT -> { onSeek(-10_000); true }
					KeyEvent.KEYCODE_DPAD_RIGHT -> { onSeek(10_000); true }
					KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> { onCenter(); true }
					else -> false
				}
			}
			.focusable(interactionSource = interaction),
	) {
		val width = maxWidth
		Box(
			Modifier
				.fillMaxWidth()
				.height(if (focused) 5.dp else 4.dp)
				.clip(RoundedCornerShape(2.dp))
				.background(Color.White.copy(alpha = 0.28f))
		) {
			Box(Modifier.fillMaxWidth(fraction).height(5.dp).background(Nx.Accent))
		}
		val knob = if (focused) 16.dp else 12.dp
		Box(
			Modifier
				.offset(x = width * fraction - knob / 2)
				.size(knob)
				.clip(CircleShape)
				.background(Color.White)
		)
	}
}
