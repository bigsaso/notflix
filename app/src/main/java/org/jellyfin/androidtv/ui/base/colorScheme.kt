package org.jellyfin.androidtv.ui.base

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import org.jellyfin.design.Tokens

fun colorScheme(): ColorScheme = ColorScheme(
	background = Color(0xFF0B0B0D),
	onBackground = Tokens.Color.colorBluegrey25,
	button = Color(0x33FFFFFF),
	onButton = Color(0xFFFFFFFF),
	buttonFocused = Color(0xFFFFFFFF),
	onButtonFocused = Color(0xFF0B0B0D),
	buttonDisabled = Color(0x33747474),
	onButtonDisabled = Color(0xFF686868),
	buttonActive = Color(0x40FFFFFF),
	onButtonActive = Color(0xFFFFFFFF),
	input = Color(0xB3747474),
	onInput = Color(0xE6CCCCCC),
	inputFocused = Color(0xE6CCCCCC),
	onInputFocused = Color(0xFFDDDDDD),
	selectionControl = Color(0xB3747474),
	onSelectionControl = Tokens.Color.colorBluegrey25,
	selectionControlActive = Color(0xFFFFB020),
	rangeControlBackground = Color(0xFF3A3A40),
	rangeControlFill = Color(0xFFFFB020),
	rangeControlKnob = Color(0xFFFFFFFF),
	seekbarBuffer = Color(0xFF8A8A90),
	recording = Tokens.Color.colorRed300,
	onRecording = Tokens.Color.colorRed25,
	badge = Color(0xFFFFB020),
	onBadge = Color(0xFF0B0B0D),
	listHeader = Tokens.Color.colorGrey50,
	listOverline = Tokens.Color.colorGrey500,
	listHeadline = Tokens.Color.colorGrey25,
	listCaption = Tokens.Color.colorGrey200,
	listButton = Color.Transparent,
	listButtonFocused = Color(0xFF2A2A30),
	surface = Color(0xFF141416),
	scrim = Tokens.Color.colorBlack.copy(alpha = 0.67f),
)

@Immutable
data class ColorScheme(
	val background: Color,
	val onBackground: Color,

	val button: Color,
	val onButton: Color,
	val buttonFocused: Color,
	val onButtonFocused: Color,
	val buttonDisabled: Color,
	val onButtonDisabled: Color,
	val buttonActive: Color,
	val onButtonActive: Color,

	val input: Color,
	val onInput: Color,
	val inputFocused: Color,
	val onInputFocused: Color,

	val selectionControl: Color,
	val onSelectionControl: Color,
	val selectionControlActive: Color,

	val rangeControlBackground: Color,
	val rangeControlFill: Color,
	val rangeControlKnob: Color,
	val seekbarBuffer: Color,

	val recording: Color,
	val onRecording: Color,

	val badge: Color,
	val onBadge: Color,

	val listHeader: Color,
	val listOverline: Color,
	val listHeadline: Color,
	val listCaption: Color,
	val listButton: Color,
	val listButtonFocused: Color,

	val surface: Color,
	val scrim: Color,
)

val LocalColorScheme = staticCompositionLocalOf { colorScheme() }
