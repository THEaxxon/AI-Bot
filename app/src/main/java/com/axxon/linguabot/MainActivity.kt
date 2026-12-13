package com.axxon.linguabot

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.text.format.DateUtils
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.material3.darkColorScheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

/** Colors of the main screen, for light and dark mode. */
data class Palette(
    val dark: Boolean,
    val paper: Color,
    val ink: Color,
    val soft: Color,
    val error: Color,
    val warn: Color,
)

private val LightPalette = Palette(
    dark = false, paper = Color(0xFFFDF8F0), ink = Color(0xFF2B2B33), soft = Color(0xFF6B6B78),
    error = Color(0xFFC0392B), warn = Color(0xFFB9770E),
)
private val DarkPalette = Palette(
    dark = true, paper = Color(0xFF15151B), ink = Color(0xFFF2F0F7), soft = Color(0xFFA6A6B4),
    error = Color(0xFFFF8A80), warn = Color(0xFFFFCC80),
)

class MainActivity : ComponentActivity() {
    private lateinit var bot: Bot

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        bot = Bot(this, lifecycleScope)
        setContent {
            val dark = when (bot.theme) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }
            // Status bar icons: light icons on dark background and the other way round.
            LaunchedEffect(dark) {
                val t = android.graphics.Color.TRANSPARENT
                val style = if (dark) SystemBarStyle.dark(t) else SystemBarStyle.light(t, t)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            val palette = if (dark) DarkPalette else LightPalette
            val scheme = if (dark) {
                darkColorScheme(primary = Color(0xFF8AB4F8), background = palette.paper)
            } else {
                lightColorScheme(primary = Color(0xFF3A7BD5), background = palette.paper)
            }
            MaterialTheme(colorScheme = scheme) {
                App(bot, palette)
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
private fun App(bot: Bot, pal: Palette) {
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
        Box(Modifier.fillMaxSize().background(pal.paper).safeDrawingPadding()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(72.dp))
                RobotFace(
                    bot.mode, bot.level, dark = pal.dark,
                    onTap = { onRobotTap() }, modifier = Modifier.size(250.dp),
                )

                Text(
                    when {
                        bot.apiKey.isBlank() -> "☰  Paste your free Gemini key in the menu first"
                        bot.mode == Mode.Listening -> ui.listening
                        bot.mode == Mode.Thinking -> ui.thinking
                        bot.mode == Mode.Speaking -> ui.speaking
                        else -> ui.tapToTalk
                    },
                    color = pal.soft, fontSize = 15.sp, textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(ui.iSpeak, color = pal.soft, fontSize = 13.sp)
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
                LessonCard(bot, pal)

                if (bot.heard.isNotBlank()) {
                    Spacer(Modifier.height(20.dp))
                    Text("${ui.you}: “${bot.heard}”", color = pal.soft, fontSize = 13.sp, textAlign = TextAlign.Center)
                }
                bot.lastSeconds?.let {
                    Spacer(Modifier.height(4.dp))
                    Text("⏱ %.1f s".format(it), color = pal.soft, fontSize = 11.sp)
                }
                bot.error?.let {
                    Spacer(Modifier.height(16.dp))
                    Text(it, color = pal.error, fontSize = 14.sp, textAlign = TextAlign.Center)
                }
                bot.missingVoiceWarning()?.let {
                    Spacer(Modifier.height(16.dp))
                    Text(it, color = pal.warn, fontSize = 13.sp, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(40.dp))
            }

            IconButton(
                onClick = { scope.launch { drawer.open() } },
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
            ) {
                Icon(Icons.Filled.Menu, contentDescription = "Menu", tint = pal.ink)
            }
        }
    }
}

/** Phrase box, romanized line and translation, like in the sketch. */
@Composable
private fun LessonCard(bot: Bot, pal: Palette) {
    val l = bot.lesson ?: return
    if (l.target.isNotBlank()) {
        Column(
            Modifier
                .fillMaxWidth()
                .border(2.dp, pal.ink, RoundedCornerShape(8.dp))
                .clickable { bot.replayTarget() }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(l.target, fontSize = 30.sp, color = pal.ink, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
            Text("🔊 ${bot.pair.ui.tapToHearAgain}", fontSize = 11.sp, color = pal.soft)
        }
    }
    if (l.romanized.isNotBlank()) {
        Spacer(Modifier.height(8.dp))
        Text(l.romanized, fontSize = 18.sp, color = pal.ink, textAlign = TextAlign.Center)
    }
    if (l.meaning.isNotBlank()) {
        Spacer(Modifier.height(22.dp))
        Text(l.meaning, fontSize = 22.sp, color = pal.ink, textAlign = TextAlign.Center)
    }
    if (l.say.isNotBlank()) {
        Spacer(Modifier.height(14.dp))
        Text("🤖 ${l.say}", fontSize = 14.sp, color = pal.soft, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Section(title: String) {
    Text(title, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun RadioLine(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected = selected, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label)
    }
}

@Composable
private fun SettingsPanel(bot: Bot, onClose: () -> Unit) {
    val context = LocalContext.current
    var key by remember { mutableStateOf(bot.apiKey) }

    Column(
        Modifier
            .width(320.dp)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("LinguaBot", fontSize = 24.sp, fontWeight = FontWeight.Bold)

        OutlinedButton(onClick = { bot.newLesson(); onClose() }, modifier = Modifier.fillMaxWidth()) {
            Text("＋ Start a new lesson")
        }

        Section("Recent")
        if (bot.recent.isEmpty()) {
            Text(
                "Your last $MAX_RECENT talks will show up here.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        bot.recent.forEach { chat ->
            val isCurrent = chat.id == bot.currentId
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (isCurrent) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
                    )
                    .clickable { bot.openChat(chat.id); onClose() }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "“${chat.title}”", maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                    )
                    Text(
                        "${pairById(chat.pairId).label} · " +
                            DateUtils.getRelativeTimeSpanString(chat.updated, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS),
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (isCurrent) Text("now", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
            }
        }

        HorizontalDivider(Modifier.padding(vertical = 6.dp))
        Section("Course")
        LANG_PAIRS.forEach { p -> RadioLine(p.label, p.id == bot.pair.id) { bot.choosePair(p) } }

        HorizontalDivider(Modifier.padding(vertical = 6.dp))
        Section("Robot speed")
        RadioLine("⚡ Fast (recommended)", bot.model == Prefs.FAST_MODEL) { bot.chooseModel(Prefs.FAST_MODEL) }
        RadioLine("🧠 Smarter, a bit slower", bot.model == Prefs.SMART_MODEL) { bot.chooseModel(Prefs.SMART_MODEL) }

        HorizontalDivider(Modifier.padding(vertical = 6.dp))
        Section("Theme")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("system" to "Auto", "light" to "☀ Light", "dark" to "☾ Dark").forEach { (id, label) ->
                FilterChip(selected = bot.theme == id, onClick = { bot.chooseTheme(id) }, label = { Text(label) })
            }
        }

        HorizontalDivider(Modifier.padding(vertical = 6.dp))
        Section("Gemini API key (free)")
        OutlinedTextField(
            value = key, onValueChange = { key = it },
            singleLine = true, placeholder = { Text("AIza…") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey")))
            }) { Text("Get a free key →") }
            Spacer(Modifier.weight(1f))
            Button(onClick = { bot.saveKey(key); onClose() }) { Text("Save") }
        }
    }
}
