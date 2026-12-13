package com.axxon.linguabot

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

private val Paper = Color(0xFFFDF8F0)
private val Ink = Color(0xFF2B2B33)
private val Soft = Color(0xFF6B6B78)

class MainActivity : ComponentActivity() {
    private lateinit var bot: Bot

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        bot = Bot(this, lifecycleScope)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF3A7BD5), background = Paper)) {
                App(bot)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        bot.stop() // never keep the mic on in the background
    }

    override fun onDestroy() {
        bot.destroy()
        super.onDestroy()
    }
}

@Composable
private fun App(bot: Bot) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val ui = bot.pair.ui

    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) bot.toggle() else bot.error = "The robot needs the microphone to hear you."
    }

    // First start: open the menu so the key can be pasted.
    LaunchedEffect(Unit) { if (bot.apiKey.isBlank()) drawer.open() }

    fun onRobotTap() {
        when {
            bot.apiKey.isBlank() -> scope.launch { drawer.open() }
            bot.active -> bot.toggle()
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
                PackageManager.PERMISSION_GRANTED -> askMic.launch(Manifest.permission.RECORD_AUDIO)
            else -> bot.toggle()
        }
    }

    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
            ModalDrawerSheet {
                SettingsPanel(bot, onClose = { scope.launch { drawer.close() } })
            }
        },
    ) {
        Box(Modifier.fillMaxSize().background(Paper).safeDrawingPadding()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(72.dp))
                RobotFace(bot.mode, bot.level, onTap = { onRobotTap() }, modifier = Modifier.size(250.dp))

                Text(
                    when {
                        bot.apiKey.isBlank() -> "☰  Paste your free Gemini key in the menu first"
                        bot.mode == Mode.Listening -> ui.listening
                        bot.mode == Mode.Thinking -> ui.thinking
                        bot.mode == Mode.Speaking -> ui.speaking
                        else -> ui.tapToTalk
                    },
                    color = Soft, fontSize = 15.sp, textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(ui.iSpeak, color = Soft, fontSize = 13.sp)
                    FilterChip(
                        selected = !bot.micTarget, onClick = { bot.chooseMicTarget(false) },
                        label = { Text(bot.pair.nativeShort) },
                    )
                    FilterChip(
                        selected = bot.micTarget, onClick = { bot.chooseMicTarget(true) },
                        label = { Text(bot.pair.targetShort) },
                    )
                }

                Spacer(Modifier.height(24.dp))
                LessonCard(bot)

                if (bot.heard.isNotBlank()) {
                    Spacer(Modifier.height(20.dp))
                    Text("${ui.you}: “${bot.heard}”", color = Soft, fontSize = 13.sp, textAlign = TextAlign.Center)
                }
                bot.error?.let {
                    Spacer(Modifier.height(16.dp))
                    Text(it, color = Color(0xFFC0392B), fontSize = 14.sp, textAlign = TextAlign.Center)
                }
                bot.missingVoiceWarning()?.let {
                    Spacer(Modifier.height(16.dp))
                    Text(it, color = Color(0xFFB9770E), fontSize = 13.sp, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(40.dp))
            }

            IconButton(
                onClick = { scope.launch { drawer.open() } },
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
            ) {
                Icon(Icons.Filled.Menu, contentDescription = "Menu", tint = Ink)
            }
        }
    }
}

/** Phrase box, romanized line and translation, like in the sketch. */
@Composable
private fun LessonCard(bot: Bot) {
    val l = bot.lesson ?: return
    if (l.target.isNotBlank()) {
        Column(
            Modifier
                .fillMaxWidth()
                .border(2.dp, Ink, RoundedCornerShape(8.dp))
                .clickable { bot.replayTarget() }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(l.target, fontSize = 30.sp, color = Ink, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
            Text("🔊 ${bot.pair.ui.tapToHearAgain}", fontSize = 11.sp, color = Soft)
        }
    }
    if (l.romanized.isNotBlank()) {
        Spacer(Modifier.height(8.dp))
        Text(l.romanized, fontSize = 18.sp, color = Ink, textAlign = TextAlign.Center)
    }
    if (l.meaning.isNotBlank()) {
        Spacer(Modifier.height(22.dp))
        Text(l.meaning, fontSize = 22.sp, color = Ink, textAlign = TextAlign.Center)
    }
    if (l.say.isNotBlank()) {
        Spacer(Modifier.height(14.dp))
        Text("🤖 ${l.say}", fontSize = 14.sp, color = Soft, textAlign = TextAlign.Center)
    }
}

@Composable
private fun SettingsPanel(bot: Bot, onClose: () -> Unit) {
    val context = LocalContext.current
    var key by remember { mutableStateOf(bot.apiKey) }
    var model by remember { mutableStateOf(bot.model) }

    Column(
        Modifier
            .width(320.dp)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("LinguaBot", fontSize = 24.sp, fontWeight = FontWeight.Bold)

        Text("Course", fontWeight = FontWeight.SemiBold)
        LANG_PAIRS.forEach { p ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .selectable(selected = p.id == bot.pair.id, onClick = { bot.choosePair(p) }),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = p.id == bot.pair.id, onClick = { bot.choosePair(p) })
                Text(p.label)
            }
        }

        HorizontalDivider()
        Text("Gemini API key (free)", fontWeight = FontWeight.SemiBold)
        OutlinedTextField(
            value = key, onValueChange = { key = it },
            singleLine = true, placeholder = { Text("AIza…") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
        )
        TextButton(onClick = {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey")))
        }) { Text("Get a free key →") }

        Text("AI model", fontWeight = FontWeight.SemiBold)
        OutlinedTextField(
            value = model, onValueChange = { model = it },
            singleLine = true, modifier = Modifier.fillMaxWidth(),
        )

        Button(
            onClick = { bot.saveKey(key); bot.saveModel(model); model = bot.model; onClose() },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Save") }

        HorizontalDivider()
        OutlinedButton(onClick = { bot.clearChat(); onClose() }, modifier = Modifier.fillMaxWidth()) {
            Text("Start a new lesson")
        }
    }
}
