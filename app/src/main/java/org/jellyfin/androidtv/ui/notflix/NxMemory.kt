package org.jellyfin.androidtv.ui.notflix

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged

/**
 * Remembers each browsing screen (rows, billboard and the focused card) for the
 * lifetime of the app, so going back to a screen puts you exactly where you were.
 */
internal object NxMemory {
	class Screen {
		var rows: List<NxRowData>? = null
		var hero: NxHero? = null
		var columnIndex = 0
		var focusKey: String? = null
		val rowScroll = mutableMapOf<String, Int>()
	}

	private val screens = mutableMapOf<String, Screen>()
	var tab: NxTab = NxTab.HOME

	fun screen(key: String) = screens.getOrPut(key) { Screen() }

	/** Forget everything, e.g. when switching profiles. */
	fun clear() {
		screens.clear()
		tab = NxTab.HOME
	}
}

/** Screen memory plus the requester used to put focus back. */
internal class NxRestoreContext(val screen: NxMemory.Screen, val requester: FocusRequester)

internal val LocalNxRestore = compositionLocalOf<NxRestoreContext?> { null }
val LocalNxRowIndex = compositionLocalOf { 0 }

/**
 * Records focus on this element and, when it was the last focused element on the
 * screen, attaches the restore requester to it.
 */
@Composable
fun Modifier.nxRestore(rowTitle: String, itemKey: String, itemIndex: Int): Modifier {
	val ctx = LocalNxRestore.current ?: return this
	val rowIndex = LocalNxRowIndex.current
	val key = "$rowTitle|$itemKey"
	val base = if (ctx.screen.focusKey == key) this.focusRequester(ctx.requester) else this
	return base.onFocusChanged {
		if (it.isFocused) {
			ctx.screen.focusKey = key
			ctx.screen.columnIndex = rowIndex
			ctx.screen.rowScroll[rowTitle] = itemIndex
		}
	}
}
