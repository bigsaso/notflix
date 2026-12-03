package org.jellyfin.androidtv.ui.notflix

import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.util.TypedValue
import android.view.inputmethod.EditorInfo
import android.widget.EditText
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.model.ApiClientErrorLoginState
import org.jellyfin.androidtv.auth.model.AuthenticatingState
import org.jellyfin.androidtv.auth.model.ConnectedQuickConnectState
import org.jellyfin.androidtv.auth.model.PendingQuickConnectState
import org.jellyfin.androidtv.auth.model.RequireSignInState
import org.jellyfin.androidtv.auth.model.ServerUnavailableState
import org.jellyfin.androidtv.auth.model.ServerVersionNotSupported
import org.jellyfin.androidtv.auth.model.UnavailableQuickConnectState
import org.jellyfin.androidtv.auth.model.User
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.startup.UserLoginViewModel

private val profileHues = listOf(
	Color(0xFFB8334A) to Color(0xFF6B1A2A),
	Color(0xFF2F7DB8) to Color(0xFF173F66),
	Color(0xFF2F9E6A) to Color(0xFF145238),
	Color(0xFFC98A1E) to Color(0xFF6B4508),
	Color(0xFF7A4FC4) to Color(0xFF3B2270),
)

@Composable
fun NxProfilesScreen(
	users: List<User>,
	imageFor: (User) -> String?,
	onUser: (User) -> Unit,
	onAddProfile: () -> Unit,
	onChangeServer: () -> Unit,
	serverName: String?,
) {
	val firstFocus = remember { FocusRequester() }
	LaunchedEffect(users.isNotEmpty()) { runCatching { firstFocus.requestFocus() } }

	Box(Modifier.fillMaxSize().background(Nx.Bg)) {
		NxBrand(26.sp, Modifier.padding(start = Nx.Pad, top = 24.dp))

		Column(
			horizontalAlignment = Alignment.CenterHorizontally,
			verticalArrangement = Arrangement.spacedBy(35.dp),
			modifier = Modifier
				.fillMaxWidth()
				.padding(top = 120.dp),
		) {
			Text("Who’s watching?", color = Nx.Text, fontSize = 32.sp, fontWeight = FontWeight.Bold)
			Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.Top) {
				users.take(5).forEachIndexed { index, user ->
					NxFocusable(
						onClick = { onUser(user) },
						modifier = if (index == 0) Modifier.focusRequester(firstFocus) else Modifier,
					) { focused ->
						Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(120.dp)) {
							val (top, bottom) = profileHues[index % profileHues.size]
							Box(
								contentAlignment = Alignment.Center,
								modifier = Modifier
									.scale(if (focused) 1.08f else 1f)
									.nxRing(focused, RoundedCornerShape(9.dp), 2.5.dp)
									.size(120.dp)
									.clip(RoundedCornerShape(9.dp))
									.background(Brush.linearGradient(listOf(top, bottom))),
							) {
								Text(user.name.take(1).uppercase(), color = Color.White, fontSize = 55.sp, fontWeight = FontWeight.Bold)
								val image = imageFor(user)
								if (image != null) NxImage(image, Modifier.fillMaxSize())
							}
							Text(
								user.name,
								color = if (focused) Color.White else Nx.Dim,
								fontSize = 14.sp,
								fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
								maxLines = 1,
								modifier = Modifier.padding(top = 11.dp),
							)
						}
					}
				}
				NxFocusable(
					onClick = onAddProfile,
					modifier = if (users.isEmpty()) Modifier.focusRequester(firstFocus) else Modifier,
				) { focused ->
					Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(120.dp)) {
						Box(
							contentAlignment = Alignment.Center,
							modifier = Modifier
								.scale(if (focused) 1.08f else 1f)
								.size(120.dp)
								.clip(RoundedCornerShape(9.dp))
								.background(if (focused) Color.White else Color.Transparent)
								.border(1.5.dp, if (focused) Color.White else Color(0xFF4A4A54), RoundedCornerShape(9.dp)),
						) {
							NxIcon(R.drawable.nx_plus, 40.dp, if (focused) Nx.Bg else Nx.Dim)
						}
						Text("Add profile", color = if (focused) Color.White else Nx.Dim, fontSize = 14.sp, modifier = Modifier.padding(top = 11.dp))
					}
				}
			}
		}

		Column(
			horizontalAlignment = Alignment.CenterHorizontally,
			verticalArrangement = Arrangement.spacedBy(8.dp),
			modifier = Modifier
				.align(Alignment.BottomCenter)
				.padding(bottom = 36.dp),
		) {
			Text("Manage profiles in Jellyfin → Dashboard → Users", color = Nx.Faint, fontSize = 11.sp)
			NxFocusable(onClick = onChangeServer) { focused ->
				Text(
					"Server: ${serverName ?: "Jellyfin"} · Change",
					color = if (focused) Nx.Bg else Nx.Dim,
					fontSize = 11.sp,
					fontWeight = FontWeight.SemiBold,
					modifier = Modifier
						.clip(RoundedCornerShape(12.dp))
						.background(if (focused) Color.White else Color.White.copy(alpha = 0.08f))
						.padding(horizontal = 12.dp, vertical = 5.dp),
				)
			}
		}
	}
}

@Composable
private fun NxTextField(
	label: String,
	value: String,
	onValueChange: (String) -> Unit,
	password: Boolean = false,
	enabled: Boolean = true,
	onDone: () -> Unit = {},
	modifier: Modifier = Modifier,
) {
	Column(modifier) {
		Text(label, color = Nx.Dim, fontSize = 10.5.sp, modifier = Modifier.padding(bottom = 5.dp))
		AndroidView(
			factory = { context ->
				EditText(context).apply {
					val density = context.resources.displayMetrics.density
					val normal = GradientDrawable().apply {
						cornerRadius = 6 * density
						setColor(0xFF17171B.toInt())
						setStroke((1 * density).toInt(), 0xFF34343C.toInt())
					}
					val focusedBg = GradientDrawable().apply {
						cornerRadius = 6 * density
						setColor(0xFF17171B.toInt())
						setStroke((1.5f * density).toInt(), 0xFFFFFFFF.toInt())
					}
					background = normal
					setOnFocusChangeListener { _, hasFocus -> background = if (hasFocus) focusedBg else normal }
					setTextColor(0xFFF5F5F5.toInt())
					setHintTextColor(0xFF9A9AA3.toInt())
					hint = label
					setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
					setPadding((13 * density).toInt(), 0, (13 * density).toInt(), 0)
					isSingleLine = true
					inputType = if (password) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
					else InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
					imeOptions = if (password) EditorInfo.IME_ACTION_DONE else EditorInfo.IME_ACTION_NEXT
					setOnEditorActionListener { _, actionId, _ ->
						if (actionId == EditorInfo.IME_ACTION_DONE) {
							onDone()
							true
						} else false
					}
					addTextChangedListener(object : android.text.TextWatcher {
						override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
						override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
						override fun afterTextChanged(s: android.text.Editable?) = onValueChange(s?.toString().orEmpty())
					})
					setText(value)
				}
			},
			update = { view ->
				view.isEnabled = enabled
				view.isFocusable = enabled
				if (!enabled && view.text.toString() != value) view.setText(value)
			},
			modifier = Modifier
				.fillMaxWidth()
				.height(38.dp),
		)
	}
}

@Composable
fun NxLoginScreen(viewModel: UserLoginViewModel, onCancel: () -> Unit) {
	val server by viewModel.server.collectAsState()
	val loginState by viewModel.loginState.collectAsState()
	val quickConnect by viewModel.quickConnectState.collectAsState()
	var username by remember { mutableStateOf(viewModel.forcedUsername.orEmpty()) }
	var password by remember { mutableStateOf("") }
	var quickConnectMode by remember { mutableStateOf(false) }
	var error by remember { mutableStateOf<String?>(null) }

	fun signIn() {
		if (username.isBlank()) error = "Enter your username"
		else {
			error = null
			viewModel.login(username, password)
		}
	}

	LaunchedEffect(quickConnectMode) {
		if (quickConnectMode) viewModel.initiateQuickconnect()
	}

	val stateMessage = when (val state = loginState) {
		AuthenticatingState -> "Signing in…"
		RequireSignInState -> "Wrong username or password"
		ServerUnavailableState, is ApiClientErrorLoginState -> "Can't reach the server"
		is ServerVersionNotSupported -> "Server version ${state.server.version} is not supported"
		else -> null
	}

	Row(Modifier.fillMaxSize().background(Nx.Bg)) {
		// Brand panel
		Column(
			verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
			modifier = Modifier
				.width(450.dp)
				.fillMaxHeight()
				.background(
					Brush.radialGradient(
						listOf(Color(0xFF4A3A1A), Color(0x000B0B0D)),
						center = androidx.compose.ui.geometry.Offset(300f, 420f),
						radius = 900f,
					)
				)
				.background(Brush.linearGradient(listOf(Color(0x5517101C), Color(0x000B0B0D))))
				.padding(horizontal = 50.dp),
		) {
			Text(Nx.BRAND, fontFamily = Nx.Bebas, fontSize = 110.sp, lineHeight = 100.sp, color = Nx.Accent, letterSpacing = 3.sp)
			Text(
				"Your library. Your server. Straight to the big screen.",
				color = Nx.Muted,
				fontSize = 16.sp,
				lineHeight = 22.sp,
				modifier = Modifier.widthIn(max = 310.dp),
			)
		}

		// Form
		Column(
			verticalArrangement = Arrangement.spacedBy(13.dp, Alignment.CenterVertically),
			modifier = Modifier
				.weight(1f)
				.fillMaxHeight()
				.padding(start = 60.dp, end = 70.dp),
		) {
			Text("Sign in", color = Nx.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold)

			Column {
				Text("Server address", color = Nx.Dim, fontSize = 10.5.sp, modifier = Modifier.padding(bottom = 5.dp))
				Box(
					contentAlignment = Alignment.CenterStart,
					modifier = Modifier
						.fillMaxWidth()
						.height(38.dp)
						.clip(RoundedCornerShape(6.dp))
						.background(Nx.Field)
						.border(1.dp, Nx.FieldBorder, RoundedCornerShape(6.dp))
						.padding(horizontal = 13.dp),
				) {
					Text(server?.address ?: "No server selected", color = Nx.Faint, fontSize = 14.sp, maxLines = 1)
				}
			}

			if (quickConnectMode) {
				val code = (quickConnect as? PendingQuickConnectState)?.code
				Column(
					verticalArrangement = Arrangement.spacedBy(8.dp),
					modifier = Modifier
						.fillMaxWidth()
						.clip(RoundedCornerShape(8.dp))
						.background(Nx.Field)
						.border(1.dp, Nx.FieldBorder, RoundedCornerShape(8.dp))
						.padding(18.dp),
				) {
					Text("Quick Connect code", color = Nx.Dim, fontSize = 11.sp)
					Text(
						when {
							code != null -> code.chunked(3).joinToString(" ")
							quickConnect == UnavailableQuickConnectState -> "Unavailable"
							quickConnect == ConnectedQuickConnectState -> "Approved"
							else -> "…"
						},
						color = Nx.Accent,
						fontSize = 40.sp,
						fontWeight = FontWeight.Bold,
						letterSpacing = 4.sp,
					)
					Text(
						if (quickConnect == UnavailableQuickConnectState) "Quick Connect is turned off on this server. Use your password instead."
						else "Approve this code in Jellyfin → your profile → Quick Connect, on your phone or computer.",
						color = Nx.Faint,
						fontSize = 10.sp,
						lineHeight = 15.sp,
					)
				}
			} else {
				NxTextField(
					label = "Username",
					value = username,
					onValueChange = { username = it },
					enabled = viewModel.forcedUsername == null,
				)
				NxTextField(
					label = "Password",
					value = password,
					onValueChange = { password = it },
					password = true,
					onDone = { signIn() },
				)
			}

			Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 5.dp)) {
				if (!quickConnectMode) NxButton(text = "Sign in", icon = null, accent = true, height = 36.dp, onClick = { signIn() })
				NxButton(
					text = if (quickConnectMode) "Use password" else "Use Quick Connect",
					icon = null,
					height = 36.dp,
					onClick = { quickConnectMode = !quickConnectMode },
				)
				NxButton(text = "Cancel", icon = null, height = 36.dp, onClick = onCancel)
			}
			val message = error ?: stateMessage
			Text(
				message ?: "Quick Connect shows a code to approve from the Jellyfin dashboard on your phone or computer.",
				color = if (message != null && message != "Signing in…") Color(0xFFFF8A80) else Nx.Faint,
				fontSize = 10.sp,
				lineHeight = 15.sp,
				textAlign = TextAlign.Start,
			)
			Spacer(Modifier.height(1.dp))
		}
	}
}
