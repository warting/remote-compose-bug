@file:OptIn(androidx.compose.remote.creation.compose.ExperimentalRemoteCreationComposeApi::class)
@file:Suppress("RestrictedApi", "OptInUsage")

package com.example.repro

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.remote.core.CoreDocument
import androidx.compose.remote.core.RemoteComposeBuffer
import androidx.compose.remote.creation.compose.capture.captureSingleRemoteDocument
import androidx.compose.remote.creation.compose.capture.createCreationDisplayInfo
import androidx.compose.remote.creation.compose.layout.RemoteBox
import androidx.compose.remote.creation.compose.layout.RemoteColumn
import androidx.compose.remote.creation.compose.layout.RemoteComposable
import androidx.compose.remote.creation.compose.layout.RemoteText
import androidx.compose.remote.creation.compose.modifier.RemoteModifier
import androidx.compose.remote.creation.compose.modifier.background
import androidx.compose.remote.creation.compose.modifier.fillMaxSize
import androidx.compose.remote.creation.compose.modifier.fillMaxWidth
import androidx.compose.remote.creation.compose.modifier.padding
import androidx.compose.remote.creation.compose.state.RemoteColor
import androidx.compose.remote.creation.compose.state.rdp
import androidx.compose.remote.creation.compose.state.rememberNamedRemoteString
import androidx.compose.remote.creation.compose.state.rs
import androidx.compose.remote.creation.compose.state.rsp
import androidx.compose.remote.player.compose.RemoteDocumentPlayer
import kotlinx.coroutines.runBlocking

/**
 * Minimal repro for `androidx.compose.remote:1.0.0-alpha09`.
 *
 * Bug: `setUserLocalString` does not propagate the new value to text rendered
 * via `RemoteText("literal".rs + slot)` (TextMerge concat) — the rendered
 * text stays as the slot's empty default. Direct slot read
 * `RemoteText(slot)` also renders empty.
 *
 * What this app does:
 *   1. Defines a `@RemoteComposable` screen with one named slot "userName"
 *      (default "") rendered three ways:
 *        a. concat:        RemoteText("Hi, ".rs + userName)
 *        b. direct read:   RemoteText(userName)
 *        c. plain literal: RemoteText("Always visible")  ← control
 *   2. Captures the bytes once on launch via `captureSingleRemoteDocument`.
 *   3. Renders them via `RemoteDocumentPlayer` whose `update` lambda calls
 *      `player.setUserLocalString("userName", currentValue)`.
 *   4. A button toggles `currentValue` between `""` and `"Stefan"`.
 *
 * Expected: clicking "Push value" makes the text show "Hi, Stefan" / "Stefan".
 * Actual:   the slot-bound texts (a) and (b) stay empty regardless. Only
 *           the plain literal (c) ever appears.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ReproUi()
                }
            }
        }
    }
}

@Composable
private fun ReproUi() {
    val ctx = LocalContext.current
    val document = remember {
        val bytes = runBlocking {
            captureSingleRemoteDocument(
                context = ctx,
                creationDisplayInfo = createCreationDisplayInfo(ctx),
                content = { ReproScreen() },
            ).bytes
        }
        check(bytes.isNotEmpty()) { "captured 0 bytes" }
        CoreDocument().apply {
            initFromBuffer(RemoteComposeBuffer.fromInputStream(bytes.inputStream()))
        }
    }
    var pushedValue by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Bug: setUserLocalString → TextMerge re-eval (alpha09)")
        Text("Pushed value: \"$pushedValue\"")
        Button(onClick = {
            pushedValue = if (pushedValue.isEmpty()) "Stefan" else ""
        }) {
            Text(if (pushedValue.isEmpty()) "Push \"Stefan\"" else "Clear")
        }
        Spacer(Modifier.height(4.dp))
        Text("Expected: pushing \"Stefan\" shows \"Hi, Stefan\" and \"Stefan\".")
        Text("Actual:   only the plain literal renders. Slot-bound text stays empty.")
        Spacer(Modifier.height(4.dp))
        RemoteDocumentPlayer(
            document = document,
            documentWidth = 360,
            documentHeight = 240,
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .background(Color(0xFFEEF2FF))
                .border(1.dp, Color(0xFF4F46E5)),
            debugMode = 0,
            init = { /* no-op */ },
            update = { player ->
                // Pushing the slot value on every recomposition. According to
                // the alpha09 push path this should override the slot text and
                // invalidate the document, causing TextMerge nodes that consume
                // the slot to re-render with the new value.
                player.setUserLocalString("userName", pushedValue)
            },
            onAction = { _, _ -> },
            onNamedAction = { _, _, _ -> },
        )
    }
}

@RemoteComposable
@Composable
private fun ReproScreen() {
    val userName = rememberNamedRemoteString("userName", defaultValue = "")
    val ink = RemoteColor(Color(0xFF111111))
    val muted = RemoteColor(Color(0xFF6B7280))
    RemoteBox(modifier = RemoteModifier.fillMaxSize().padding(12.rdp)) {
        RemoteColumn {
            RemoteText("(a) concat:".rs,                  color = muted, fontSize = 14.rsp)
            RemoteText("Hi, ".rs + userName,              color = ink,   fontSize = 18.rsp)
            RemoteText("(b) direct read:".rs,             color = muted, fontSize = 14.rsp)
            RemoteText(userName,                          color = ink,   fontSize = 18.rsp)
            RemoteText("(c) plain literal (control):".rs, color = muted, fontSize = 14.rsp)
            RemoteText("Always visible".rs,               color = ink,   fontSize = 18.rsp)
        }
    }
}
