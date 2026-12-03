package org.jellyfin.androidtv.ui.playback.overlay.action

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.PopupMenu
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.playback.PlaybackController
import org.jellyfin.androidtv.ui.playback.overlay.CustomPlaybackTransportControlGlue
import org.jellyfin.androidtv.ui.playback.overlay.VideoPlayerAdapter
import org.jellyfin.androidtv.ui.playback.setSubtitleIndex
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.subtitleApi
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.RemoteSubtitleInfo
import org.koin.java.KoinJavaComponent
import timber.log.Timber
import java.util.Locale

class ClosedCaptionsAction(
	context: Context,
	customPlaybackTransportControlGlue: CustomPlaybackTransportControlGlue,
) : CustomAction(context, customPlaybackTransportControlGlue) {
	private var popup: PopupMenu? = null

	init {
		initializeWithIcon(R.drawable.ic_select_subtitle)
	}

	override fun handleClickAction(
		playbackController: PlaybackController,
		videoPlayerAdapter: VideoPlayerAdapter,
		context: Context,
		view: View,
	) {
		if (playbackController.currentStreamInfo == null) {
			Timber.w("StreamInfo null trying to obtain subtitles")
			Toast.makeText(context, "Unable to obtain subtitle info", Toast.LENGTH_LONG).show()
			return
		}

		videoPlayerAdapter.leanbackOverlayFragment.setFading(false)
		removePopup()
		popup = PopupMenu(context, view, Gravity.END).apply {
			with(menu) {
				var order = 0
				add(0, -1, order++, context.getString(R.string.lbl_none)).apply {
					isChecked = playbackController.subtitleStreamIndex == -1
				}

				for (sub in playbackController.currentMediaSource.mediaStreams.orEmpty()) {
					if (sub.type != MediaStreamType.SUBTITLE) continue

					add(0, sub.index, order++, sub.displayTitle).apply {
						isChecked = sub.index == playbackController.subtitleStreamIndex
					}
				}

				setGroupCheckable(0, true, false)

				// Outside the checkable group: fetch a subtitle from OpenSubtitles through the server
				add(1, SEARCH_ITEM_ID, order++, "Search OpenSubtitles\u2026")
			}
			setOnDismissListener {
				videoPlayerAdapter.leanbackOverlayFragment.setFading(true)
				popup = null
			}
			setOnMenuItemClickListener { item ->
				if (item.itemId == SEARCH_ITEM_ID) searchAndDownload(playbackController, context)
				else playbackController.setSubtitleIndex(item.itemId)
				true
			}
		}
		popup?.show()
	}

	private fun searchAndDownload(playbackController: PlaybackController, context: Context) {
		val itemId = playbackController.currentlyPlayingItem?.id ?: return
		val api = KoinJavaComponent.get<ApiClient>(ApiClient::class.java)
		val language = Locale.getDefault().isO3Language.ifBlank { "eng" }

		Toast.makeText(context, "Searching OpenSubtitles\u2026", Toast.LENGTH_SHORT).show()
		MainScope().launch {
			try {
				val results = withContext(Dispatchers.IO) {
					api.subtitleApi.searchRemoteSubtitles(itemId, language).content
				}
				val best = results.sortedWith(
					compareByDescending<RemoteSubtitleInfo> { it.isHashMatch == true }
						.thenByDescending { it.downloadCount ?: 0 }
				).firstOrNull { it.id != null }

				if (best == null) {
					Toast.makeText(context, "No subtitles found", Toast.LENGTH_LONG).show()
					return@launch
				}

				withContext(Dispatchers.IO) {
					api.subtitleApi.downloadRemoteSubtitles(itemId, best.id!!)
				}
				Toast.makeText(context, "Subtitles downloaded", Toast.LENGTH_SHORT).show()
				// Reload the stream so the new subtitle shows up in the list
				playbackController.refreshStream()
			} catch (error: Exception) {
				Timber.e(error, "Subtitle search failed")
				Toast.makeText(context, "Subtitle search failed. Is the OpenSubtitles plugin set up?", Toast.LENGTH_LONG).show()
			}
		}
	}

	fun removePopup() {
		popup?.dismiss()
	}

	private companion object {
		const val SEARCH_ITEM_ID = -2
	}
}
