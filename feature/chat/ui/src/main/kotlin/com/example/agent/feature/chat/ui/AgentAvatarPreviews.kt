@file:Suppress("FunctionName", "ktlint:standard:function-naming")

package com.example.agent.feature.chat.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Preview(name = "Avatar light 40", group = "Avatar", showBackground = true, widthDp = 200, heightDp = 160)
@Composable
private fun AgentAvatarLightPreview() {
    AgentAvatarPreview(darkTheme = false, size = 40.dp)
}

@Preview(name = "Avatar light 80", group = "Avatar", showBackground = true, widthDp = 200, heightDp = 240)
@Composable
private fun AgentAvatarLightLargePreview() {
    AgentAvatarPreview(darkTheme = false, size = 80.dp)
}

@Preview(name = "Avatar dark 40", group = "Avatar", showBackground = true, widthDp = 200, heightDp = 160)
@Composable
private fun AgentAvatarDarkPreview() {
    AgentAvatarPreview(darkTheme = true, size = 40.dp)
}

@Preview(name = "Avatar dark 80", group = "Avatar", showBackground = true, widthDp = 200, heightDp = 240)
@Composable
private fun AgentAvatarDarkLargePreview() {
    AgentAvatarPreview(darkTheme = true, size = 80.dp)
}

@Composable
private fun AgentAvatarPreview(
    darkTheme: Boolean,
    size: Dp,
) {
    AgentTheme(darkTheme = darkTheme) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Box(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                AgentAvatar(size = size)
            }
        }
    }
}
