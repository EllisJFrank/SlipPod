package com.ellisjfrank.slippod.ui.commonui

import android.util.Log
import android.view.KeyEvent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

val defaultPaddingValues = PaddingValues(horizontal = 7.dp, vertical = 4.dp)

@Composable
fun ListScreen(header: String, modifier: Modifier = Modifier, content: @Composable () -> Unit,) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Header(header)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            content()
        }
    }
}

@Composable
fun Header(text: String) {
    ListRow(
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
            .background(color = MaterialTheme.colorScheme.primary)
            .systemBarsPadding()
    ) {
        Text(
            text = text,
            fontSize = 20.sp,
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

@Composable
@Preview
fun HeaderPreview() {
    Header("SlipPod")
}

// A ListRow that can be entered with dpad center button and exited with the back button
// Allows users to escape long lists/columns without having to scroll all the way to the top or bottom
// Upon clicking on the row, focus can be set in the content via { focusRequester ->
@Composable
fun EscapableListRow(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = defaultPaddingValues,
    content: @Composable (focusRequester: FocusRequester) -> Unit)
{
    val focusRequester = remember { FocusRequester() }
    val focusColor = MaterialTheme.colorScheme.secondaryFixedDim
    var color by remember { mutableStateOf(Color.Unspecified) }

    ListRow (
        contentPadding = contentPadding,
        modifier = modifier
            .onFocusChanged {
                if (it.isFocused) {
                    color = focusColor
                } else {
                    color = Color.Unspecified
                }
            }
            .clickable() {
                focusRequester.requestFocus()
            }
            .background(color)
            .onKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) {
                    return@onKeyEvent false
                }

                when (keyEvent.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_BACK -> {
                        // If focus was freed successfully, capture the input
                        // Otherwise, don't capture the input and allow it to execute it's normal behaviour
                        // Without this, the back key doesn't do anything if focus is hovering on the EscapableListRow
                        if (focusRequester.freeFocus()) {
                            return@onKeyEvent true
                        } else {
                            return@onKeyEvent false
                        }
                    }
                }

                return@onKeyEvent false
            }
    ) {
        content(focusRequester)
    }
}

@Composable
fun ListButton(
    text: String,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = defaultPaddingValues,
    onClick: () -> Unit
) {
    var backgroundColor by remember { mutableStateOf(Color.Unspecified) }
    val focusedColor = MaterialTheme.colorScheme.secondaryFixedDim
    val onBackground = MaterialTheme.colorScheme.onBackground
    val onSecondary = MaterialTheme.colorScheme.onSecondaryFixed
    var textColor by remember { mutableStateOf(onBackground ) }

    ListText(
        text,
        color = textColor,
        contentPadding = contentPadding,
        modifier = modifier
            .onFocusChanged { focusState ->
                if (focusState.isFocused) {
                    backgroundColor = focusedColor
                    textColor = onSecondary
                } else {
                    backgroundColor = Color.Unspecified
                    textColor = onBackground
                }
            }
            .clickable(onClick = onClick)
            .background(backgroundColor)
    )
}

@Composable
@Preview
fun ListButtonPreview() {
    ListButton("Subscriptions", onClick = {})
}

@Composable
fun ListText(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = TextUnit.Unspecified,
    contentPadding: PaddingValues = defaultPaddingValues,
    color: Color = MaterialTheme.colorScheme.onBackground
) {
    ListRow(
        contentPadding = contentPadding,
        modifier = modifier,
    ) {
        Text(
            text,
            color = color,
            fontSize = fontSize,
        )
    }
}

@Composable
fun ListTextScrollable(text: String, modifier: Modifier = Modifier, scrollAmount: Float = 22f, fontSize: TextUnit = TextUnit.Unspecified) {
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    Box(
        modifier = modifier
            .focusable()
            .onKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) {
                    return@onKeyEvent false
                }

                when (keyEvent.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        scope.launch {
                            scrollState.animateScrollBy(-scrollAmount)
                        }

                        return@onKeyEvent true
                    }

                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        scope.launch {
                            scrollState.animateScrollBy(scrollAmount)
                        }

                        return@onKeyEvent true
                    }
                }

                return@onKeyEvent false
            }
    ) {
        ListText(
            text,
            modifier.verticalScroll(scrollState),
            fontSize)
    }
}

@Composable
fun ListDivider() {
    HorizontalDivider(
        thickness = 2.dp,
        modifier = Modifier.padding(5.dp)
    )
}

@Composable
fun ListTextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.SingleLine,
    onKeyboardAction: KeyboardActionHandler? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions(),
) {
    val escapableListRowFocusRequester = remember { FocusRequester() }

    EscapableListRow(
        modifier = modifier.focusRequester(escapableListRowFocusRequester)
    ) {  focusRequester ->
        TextField(
            state = state,
            lineLimits = lineLimits,
            keyboardOptions = keyboardOptions,
            onKeyboardAction = { performDefaultAction ->
                escapableListRowFocusRequester.requestFocus()
                if (onKeyboardAction != null) {
                    onKeyboardAction.onKeyboardAction(performDefaultAction)
                } else {
                    performDefaultAction()
                }
            },
            modifier = modifier.focusRequester(focusRequester)
        )
    }
}


@Composable
fun ListRow(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = defaultPaddingValues,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    content: @Composable () -> Unit)
{
    Row(
        horizontalArrangement = horizontalArrangement,
        modifier = modifier
            .fillMaxWidth()
            .padding(contentPadding)
    ) {
        content()
    }
}

@Composable
fun AutoScrollingListText(text: String, modifier: Modifier = Modifier, fontSize: TextUnit = TextUnit.Unspecified) {
    val scrollState = rememberScrollState()

    LaunchedEffect(text) {
        while (true) {
            scrollState.scrollTo(0)
            delay(1500)
            scrollState.animateScrollTo(
                scrollState.maxValue,
                animationSpec = tween(
                    durationMillis = 5000,
                    easing = LinearEasing,
                )
            )
            delay(1500)
        }
    }

    Row(
        modifier = modifier
            .horizontalScroll(scrollState),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            text,
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = fontSize,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip
        )
    }
}