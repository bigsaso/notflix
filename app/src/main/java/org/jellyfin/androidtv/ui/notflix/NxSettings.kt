package org.jellyfin.androidtv.ui.notflix

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.BuildConfig
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.dialog.DialogBase
import org.jellyfin.androidtv.ui.navigation.LocalRouter
import org.jellyfin.androidtv.ui.navigation.ProvideRouter
import org.jellyfin.androidtv.ui.navigation.RouteComposable
import org.jellyfin.androidtv.ui.navigation.RouteContext
import org.jellyfin.androidtv.ui.settings.Routes
import org.jellyfin.androidtv.ui.settings.composable.SettingsRouterContent
import org.jellyfin.androidtv.ui.settings.routes
import org.jellyfin.androidtv.ui.settings.compat.SettingsViewModel
import org.koin.compose.viewmodel.koinActivityViewModel

private const val NX_SUBTITLES = "/notflix/subtitles"
private const val NX_TRAKT = "/notflix/trakt"
private const val NX_SEERR = "/notflix/seerr"

private val nxRoutes: Map<String, RouteComposable> = routes + mapOf<String, RouteComposable>(
	NX_SUBTITLES to { _ -> NxSubtitleSettings() },
	NX_TRAKT to { _ ->
		NxInfoSettings(
			"Trakt",
			"Watched status syncs from your Jellyfin server, so it works on every device. " +
				"In Jellyfin go to Dashboard → Plugins → Catalog, install Trakt (or Simkl), " +
				"then link your account in the plugin settings.",
		)
	},
	NX_SEERR to { _ -> NxSeerrSettings() },
)

private val categories = listOf(
	"Playback" to Routes.PLAYBACK,
	"Subtitles" to NX_SUBTITLES,
	"Appearance" to Routes.CUSTOMIZATION,
	"Trakt" to NX_TRAKT,
	"Seerr" to NX_SEERR,
	"Account" to Routes.AUTHENTICATION,
	"About" to Routes.ABOUT,
)

/** Full-screen settings matching the Notflix design. Replaces the side drawer. */
@Composable
fun NxSettingsHost() {
	val viewModel = koinActivityViewModel<SettingsViewModel>()
	val visible by viewModel.visible.collectAsState()

	ProvideRouter(nxRoutes, Routes.PLAYBACK) {
		DialogBase(
			visible = visible,
			onDismissRequest = { viewModel.hide() },
			scrimColor = Nx.Bg,
			contentAlignment = Alignment.TopStart,
			enterTransition = fadeIn(tween(200)),
			exitTransition = fadeOut(tween(200)),
		) {
			val router = LocalRouter.current
			val activeRoute = router.backStack.firstOrNull()?.route

			Box(Modifier.fillMaxSize().background(Nx.Bg)) {
				Row(
					verticalAlignment = Alignment.CenterVertically,
					modifier = Modifier
						.fillMaxWidth()
						.padding(start = Nx.Pad, end = Nx.Pad, top = 22.dp),
				) {
					NxBackPill(onClick = { viewModel.hide() })
					Spacer(Modifier.weight(1f))
					NxBrand(22.sp)
				}

				Column(
					Modifier
						.padding(start = Nx.Pad, top = 70.dp)
						.width(230.dp)
				) {
					Text("Settings", color = Nx.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 14.dp))
					categories.forEach { (label, route) ->
						NxFocusable(
							onClick = {
								router.backStack.clear()
								router.backStack.add(RouteContext(route, emptyMap()))
							},
							modifier = Modifier.padding(bottom = 4.dp),
						) { focused ->
							val selected = activeRoute == route
							Box(
								contentAlignment = Alignment.CenterStart,
								modifier = Modifier
									.nxRing(focused, RoundedCornerShape(6.dp), 2.dp)
									.fillMaxWidth()
									.height(36.dp)
									.clip(RoundedCornerShape(6.dp))
									.background(
										when {
											focused -> Color.White
											selected -> Color.White.copy(alpha = 0.12f)
											else -> Color.Transparent
										}
									)
									.padding(horizontal = 12.dp),
							) {
								Text(
									label,
									color = when {
										focused -> Nx.Bg
										selected -> Color.White
										else -> Nx.Dim
									},
									fontSize = 13.sp,
									fontWeight = FontWeight.SemiBold,
								)
							}
						}
					}
				}

				Box(
					Modifier
						.padding(start = 310.dp, top = 70.dp, end = Nx.Pad, bottom = 24.dp)
						.fillMaxSize()
						.clip(RoundedCornerShape(10.dp))
						.background(Color(0xFF131317))
						.border(0.5.dp, Color(0xFF2A2A31), RoundedCornerShape(10.dp))
						.padding(horizontal = 12.dp, vertical = 8.dp)
				) {
					SettingsRouterContent()
				}
			}
		}
	}
}

@Composable
private fun NxSettingsTitle(title: String, description: String) {
	Text(title, color = Nx.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp, bottom = 5.dp))
	Text(description, color = Nx.Faint, fontSize = 10.5.sp, lineHeight = 15.sp, modifier = Modifier.padding(bottom = 11.dp))
}

@Composable
private fun NxSettingRow(label: String, description: String, value: String? = null, toggle: Boolean? = null, onClick: () -> Unit) {
	NxFocusable(onClick = onClick, modifier = Modifier.padding(bottom = 5.dp)) { focused ->
		Row(
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.spacedBy(12.dp),
			modifier = Modifier
				.fillMaxWidth()
				.height(52.dp)
				.clip(RoundedCornerShape(6.dp))
				.background(if (focused) Color.White else Color.White.copy(alpha = 0.05f))
				.padding(horizontal = 14.dp),
		) {
			Column(Modifier.weight(1f)) {
				Text(label, color = if (focused) Nx.Bg else Nx.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
				Text(description, color = if (focused) Color(0xFF33333B) else Nx.Faint, fontSize = 9.5.sp, modifier = Modifier.padding(top = 2.dp))
			}
			if (toggle != null) {
				Box(
					Modifier
						.width(42.dp)
						.height(22.dp)
						.clip(RoundedCornerShape(11.dp))
						.background(if (toggle) Nx.Accent else Color(0xFF4A4A54))
				) {
					Box(
						Modifier
							.offset(x = if (toggle) 22.5.dp else 2.5.dp, y = 2.5.dp)
							.size(17.dp)
							.clip(CircleShape)
							.background(Color.White)
					)
				}
			}
			if (value != null) Text(value, color = if (focused) Nx.Bg else Nx.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
		}
	}
}

@Composable
private fun NxSubtitleSettings() {
	val context = LocalContext.current
	val router = LocalRouter.current
	var auto by remember { mutableStateOf(NxPrefs.autoSubtitles(context)) }
	var language by remember { mutableStateOf(NxPrefs.language(context)) }
	var sdh by remember { mutableStateOf(NxPrefs.preferSdh(context)) }

	Column(
		Modifier
			.fillMaxSize()
			.verticalScroll(rememberScrollState())
			.padding(horizontal = 10.dp)
	) {
		NxSettingsTitle("Subtitles", "Missing subtitles are fetched automatically and saved to your library.")
		NxSettingRow("Search OpenSubtitles automatically", "When a title has no subtitle file", toggle = auto) {
			auto = !auto
			NxPrefs.setAutoSubtitles(context, auto)
		}
		NxSettingRow("Preferred language", "Used for search and default track", value = NxPrefs.languageName(language)) {
			val codes = NxPrefs.languages.map { it.first }
			language = codes[(codes.indexOf(language) + 1) % codes.size]
			NxPrefs.setLanguage(context, language)
		}
		NxSettingRow("Prefer hearing-impaired subtitles", "Include SDH results first", toggle = sdh) {
			sdh = !sdh
			NxPrefs.setPreferSdh(context, sdh)
		}
		NxSettingRow("Subtitle size and colors", "Applies to all subtitle tracks", value = "Customize") {
			router.push(Routes.CUSTOMIZATION_SUBTITLES)
		}
		NxSettingRow("OpenSubtitles account", "Connected through your Jellyfin server plugin", value = "Server") {}
	}
}

@Composable
private fun NxSeerrSettings() {
	val context = LocalContext.current
	val scope = androidx.compose.runtime.rememberCoroutineScope()
	var url by remember { mutableStateOf(NxSeerr.url(context)) }
	var key by remember { mutableStateOf(NxSeerr.apiKey(context)) }
	var status by remember { mutableStateOf<String?>(null) }
	var testing by remember { mutableStateOf(false) }

	Column(
		verticalArrangement = Arrangement.spacedBy(10.dp),
		modifier = Modifier
			.fillMaxSize()
			.verticalScroll(rememberScrollState())
			.padding(horizontal = 10.dp)
	) {
		NxSettingsTitle(
			"Seerr",
			"Discover trending titles, get \u201cBecause you watched\u201d picks and request anything that's not in your library.",
		)
		NxTextField(label = "Seerr address (e.g. http://192.168.1.10:5055)", value = url, onValueChange = { url = it })
		NxTextField(label = "API key (Seerr \u2192 Settings \u2192 General)", value = key, onValueChange = { key = it })
		Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
			NxButton(
				text = if (testing) "Testing\u2026" else "Save and test",
				icon = null,
				accent = true,
				onClick = {
					if (testing) return@NxButton
					NxSeerr.save(context, url, key)
					testing = true
					scope.launch {
						status = try {
							"Connected as ${NxSeerr.test()}"
						} catch (error: Exception) {
							"Couldn't connect: ${error.message ?: "unknown error"}"
						}
						testing = false
					}
				},
			)
			NxButton(
				text = "Disconnect",
				icon = null,
				onClick = {
					url = ""
					key = ""
					NxSeerr.save(context, "", "")
					status = "Seerr disconnected"
				},
			)
		}
		status?.let { Text(it, color = if (it.startsWith("Connected")) Color(0xFF6FD69C) else Nx.Faint, fontSize = 11.sp) }
	}
}

@Composable
private fun NxInfoSettings(title: String, body: String) {
	Column(Modifier.fillMaxHeight().padding(horizontal = 10.dp)) {
		NxSettingsTitle(title, body)
		NxSettingRow("Version", "Notflix ${BuildConfig.VERSION_NAME}", value = null) {}
	}
}
