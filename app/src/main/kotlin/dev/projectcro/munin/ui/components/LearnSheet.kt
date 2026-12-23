package dev.projectcro.munin.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.projectcro.munin.Sheet
import dev.projectcro.munin.data.Term
import dev.projectcro.munin.ui.theme.MurderOnBackground
import dev.projectcro.munin.ui.theme.MurderOnSurface
import dev.projectcro.munin.ui.theme.MurderOutline
import dev.projectcro.munin.ui.theme.MurderPrimary
import dev.projectcro.munin.ui.theme.MurderPrimaryDark
import dev.projectcro.munin.ui.theme.MurderSurface2
import dev.projectcro.munin.ui.theme.Muted
import dev.projectcro.munin.ui.theme.SheetBg

private val Body = androidx.compose.ui.graphics.Color(0xFFB9B3C2)
private val Quote = androidx.compose.ui.graphics.Color(0xFFD9CFE6)
private val Inset = androidx.compose.ui.graphics.Color(0xFF141318)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MuninSheet(
    sheet: Sheet,
    glossary: Map<String, Term>,
    onLearn: (String) -> Unit,
    onIndex: () -> Unit,
    onWelcome: () -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onWelcomeDone: () -> Unit,
) {
    if (sheet == Sheet.None) return
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = { if (sheet == Sheet.Welcome) onWelcomeDone() else onClose() },
        sheetState = state,
        containerColor = SheetBg,
        scrimColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = .55f),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
        ) {
            when (sheet) {
                Sheet.Welcome -> Welcome(onWelcomeDone)
                is Sheet.Learn -> {
                    val (key, value) = sheet.stack.last()
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        if (sheet.stack.size > 1) TextButton(onClick = onBack) { Text("‹ Back", color = Muted) }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = onClose) { Text("Close", color = Muted) }
                    }
                    if (key == null) Index(glossary, onLearn, onWelcome)
                    else glossary[key]?.let { Definition(it, value, glossary, onLearn) }
                }
                Sheet.None -> {}
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TermChips(keys: List<String>, glossary: Map<String, Term>, onLearn: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        keys.mapNotNull { glossary[it] }.forEach { t ->
            OutlinedButton(
                onClick = { onLearn(t.key) },
                border = BorderStroke(1.dp, MurderOutline),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = MurderSurface2, contentColor = MurderOnSurface),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier.height(32.dp),
            ) { Text(t.title, fontSize = 12.sp) }
        }
    }
}

@Composable
private fun Definition(t: Term, value: String, glossary: Map<String, Term>, onLearn: (String) -> Unit) {
    Text(t.title, color = MurderOnBackground, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
    if (value.isNotBlank()) {
        Text(value, color = MurderOnBackground, fontSize = 13.sp,
            modifier = Modifier.padding(top = 8.dp).clip(RoundedCornerShape(8.dp)).background(MurderPrimaryDark).padding(horizontal = 10.dp, vertical = 4.dp))
    }
    Text(t.short, color = MurderOnSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
    t.body.forEach { Text(it, color = Body, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(vertical = 5.dp)) }
    t.formula?.let {
        Row(Modifier.padding(vertical = 10.dp).fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Inset)) {
            Box(Modifier.width(3.dp).height(36.dp).background(MurderPrimary))
            Text(it, color = Quote, fontSize = 13.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(10.dp))
        }
    }
    if (t.related.isNotEmpty()) {
        Text("Related", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 14.dp, bottom = 8.dp))
        TermChips(t.related, glossary, onLearn)
    }
}

@Composable
private fun Index(glossary: Map<String, Term>, onLearn: (String) -> Unit, onWelcome: () -> Unit) {
    Text("Learn", color = MurderOnBackground, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
    Text("Every term used in the app. Tap one to read more.", color = MurderOnSurface, fontSize = 14.sp, modifier = Modifier.padding(top = 10.dp, bottom = 10.dp))
    OutlinedButton(
        onClick = onWelcome, border = BorderStroke(1.dp, MurderPrimary),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = MurderSurface2, contentColor = MurderOnSurface),
        modifier = Modifier.padding(bottom = 6.dp).height(32.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp),
    ) { Text("About the name Munin", fontSize = 12.sp) }
    TermChips(glossary.values.sortedBy { it.title }.map { it.key }, glossary, onLearn)
}

@Composable
private fun Welcome(onDone: () -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("MUNIN", color = MurderOnBackground, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 4.sp, modifier = Modifier.padding(top = 4.dp))
        Text(buildAnnotatedString {
            withStyle(SpanStyle(color = MurderPrimary)) { append("“MOO-nin”") }
            withStyle(SpanStyle(color = Muted, fontSize = 12.sp)) {
                append(" · Old Norse ")
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append("Muninn") }
                append(", “memory”")
            }
        }, fontSize = 15.sp, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
    }
    Text(buildAnnotatedString {
        append("Every dawn, the god Odin sends two ravens out over the world: ")
        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MurderOnSurface)) { append("Huginn") }
        append(" (“HOO-gin”), Thought, and ")
        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MurderOnSurface)) { append("Muninn") }
        append(", Memory. They fly all day and return at evening to perch on his shoulders and whisper everything they have seen.")
    }, color = Body, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(vertical = 6.dp))

    Row(Modifier.padding(vertical = 10.dp).fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Inset)) {
        Box(Modifier.width(3.dp).height(124.dp).background(MurderPrimary))
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text("O’er Mithgarth Hugin and Munin both\nEach day set forth to fly;\nFor Hugin I fear lest he come not home,\nBut for Munin my care is more.",
                color = Quote, fontSize = 13.sp, lineHeight = 20.sp, fontStyle = FontStyle.Italic)
            Text(buildAnnotatedString {
                append("Odin, in ")
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append("Grímnismál") }
                append(" 20, Poetic Edda (tr. Bellows, 1923)")
            }, color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }

    Text("Odin feared most of all for Memory. This Munin keeps yours by the oldest clock there is: every moon since the moment you were born, measured from the sky itself and computed on your device, offline.",
        color = Body, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(vertical = 6.dp))

    Text(buildAnnotatedString {
        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MurderOnBackground)) { append("Learn as you go: ") }
        append("tap any dotted-underlined word or number to see what it means. The ")
        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MurderOnBackground)) { append("?") }
        append(" button lists every term, and tapping MUNIN at the top brings this story back.")
    }, color = MurderOnSurface, fontSize = 13.sp, lineHeight = 19.sp,
        modifier = Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MurderSurface2).padding(12.dp))

    Button(
        onClick = onDone,
        colors = ButtonDefaults.buttonColors(containerColor = MurderPrimary, contentColor = MurderOnBackground),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.padding(top = 16.dp).fillMaxWidth().height(48.dp),
    ) { Text("Got it", fontSize = 15.sp, textAlign = TextAlign.Center) }
}
