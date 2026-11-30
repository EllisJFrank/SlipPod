package com.EllisFrank.slippod.ui.commonui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp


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
fun Header(text: String, modifier: Modifier = Modifier) {
    ListRow(
        modifier = Modifier
            .background(color = MaterialTheme.colorScheme.primary)
            .systemBarsPadding()
    ) {
        Text(
            text = text,
            fontSize = 20.sp,
            color = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.padding(5.dp)
        )
    }
}

@Composable
@Preview
fun HeaderPreview() {
    Header("SlipPod")
}

@Composable
fun ListButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    ListRow(modifier = modifier.clickable(onClick = onClick)) {
        Text(
            modifier = modifier
                .fillMaxWidth(),
            text = text
        )
    }
}

@Composable
@Preview
fun ListButtonPreview() {
    ListButton("Subscriptions", onClick = {})
}

@Composable
fun ListText(text: String, fontSize: TextUnit = TextUnit.Unspecified, modifier: Modifier = Modifier) {
    ListRow() {
        Text(text, fontSize = fontSize, modifier = modifier)
    }
}

@Composable
fun ListTextEntry(label: String, initialText: String) {
    ListRow {
        Column {
            Row() {
                Text(text = label)
            }
            Row() {
                TextField(
                    state = rememberTextFieldState(initialText = initialText),
                    modifier = Modifier.fillMaxWidth(),
                    onKeyboardAction = {}
                )
            }
        }
    }
}

@Composable
@Preview
fun ListTextEntryPreview() {
    ListTextEntry("Enter RSS Feed", "https://example.com/rss/...")
}

@Composable
fun ListRow(modifier: Modifier = Modifier, horizontalArrangement: Arrangement.Horizontal = Arrangement.Start, content: @Composable () -> Unit) {
    Row(
        horizontalArrangement = horizontalArrangement,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 7.dp, vertical = 4.dp)
    ) {
        content()
    }
}