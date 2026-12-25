package app.beansontoast.brume.ui.kit

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.beansontoast.design.LocalReducedMotion
import kotlinx.coroutines.launch

/** What a page has put over itself. The [Shell] draws it, above the bar and the tabs. */
class SheetSlot internal constructor() {
    internal class Held(val owner: Any, val title: String, val close: () -> Unit, val lead: (@Composable () -> Unit)?, val action: (@Composable (Modifier) -> Unit)?, val body: @Composable ColumnScope.() -> Unit)

    internal var held by mutableStateOf<Held?>(null)
}

val LocalSheet = staticCompositionLocalOf<SheetSlot?> { null }

/**
 * A sheet over this page for as long as this is called. It rises over a veil; a drag down, the veil,
 * its « Close » and Back all close it. [action] stays at its foot, beside « Too loud » while anything sounds.
 */
@Composable
fun Sheet(title: String, onClose: () -> Unit, lead: (@Composable () -> Unit)? = null, action: (@Composable (Modifier) -> Unit)? = null, body: @Composable ColumnScope.() -> Unit) {
    val slot = LocalSheet.current ?: return
    val owner = remember { Any() }
    val close by rememberUpdatedState(onClose)
    val now by rememberUpdatedState(body)
    val head by rememberUpdatedState(lead)
    val foot by rememberUpdatedState(action)
    DisposableEffect(slot, title) {
        slot.held = SheetSlot.Held(owner, title, { close() }, if (lead == null) null else { { head?.invoke() } }, if (action == null) null else { m -> foot?.invoke(m) }, { now() })
        onDispose { if (slot.held?.owner === owner) slot.held = null }
    }
}

@Composable
internal fun SheetLayer(slot: SheetSlot, closeLabel: String, onTooLoud: (() -> Unit)?) {
    val open = slot.held
    // What it held stays drawn while it goes down.
    var last by remember { mutableStateOf(open) }
    if (open != null) SideEffect { last = open }
    val rise = remember { Animatable(0f) }
    val reduced = LocalReducedMotion.current
    var pulled by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(open != null) {
        if (open != null) pulled = 0f
        rise.ease(if (open != null) 1f else 0f, Pace.SHEET, reduced)
        if (open == null) last = null
    }
    val sheet = open ?: last ?: return
    val t = LocalTokens.current
    val scope = rememberCoroutineScope()
    BackHandler(open != null) { sheet.close() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        var tall by remember { mutableFloatStateOf(1f) }
        Box(Modifier.fillMaxSize().drawBehind { drawRect(Color.Black, alpha = VEIL * rise.value * (1f - (pulled / tall).coerceIn(0f, 1f))) }
            .clickable(remember { MutableInteractionSource() }, indication = null, enabled = open != null, onClick = sheet.close).clearAndSetSemantics { })
        val drag = rememberDraggableState { pulled = (pulled + it).coerceAtLeast(0f) }
        val shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
        Column(Modifier.align(Alignment.BottomCenter).statusBarsPadding().imePadding().widthIn(max = Space.column + Space.margin * 2).fillMaxWidth().heightIn(max = maxHeight * 0.92f)
            .onSizeChanged { tall = it.height.toFloat().coerceAtLeast(1f) }
            .graphicsLayer { if (reduced) alpha = rise.value else translationY = (1f - rise.value) * size.height + pulled }
            .clip(shape).background(t.ground)
            .drawWithContent {
                drawContent()
                val w = 2.dp.toPx() // the line along its top edge and round its two corners
                clipRect(bottom = 30.dp.toPx()) { drawRoundRect(t.line, Offset(w / 2, w / 2), Size(size.width - w, size.height + 60.dp.toPx()), CornerRadius(30.dp.toPx()), Stroke(w)) }
            }
            // A touch between two controls is the sheet's own, never the veil's.
            .clickable(remember { MutableInteractionSource() }, indication = null, enabled = false) { }
            .draggable(drag, Orientation.Vertical, onDragStopped = { speed ->
                if (pulled > tall / 3 || speed > 1200f) sheet.close()
                else scope.launch { Animatable(pulled).run { animateTo(0f, androidx.compose.animation.core.tween(Pace.SHEET_SETTLE, easing = Pace.Curve)) { pulled = value } } }
            })
            .semantics { paneTitle = sheet.title; dismiss { sheet.close(); true } }
            .navigationBarsPadding().padding(top = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = Space.margin), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                sheet.lead?.invoke()
                Text(sheet.title, Modifier.weight(1f).semantics { heading() }, style = capped(Type.sheet, TITLE_CAP))
                Link(closeLabel, sheet.close)
            }
            Column(Modifier.weight(1f, fill = false).scrolls().padding(start = Space.margin, end = Space.margin, top = 14.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp), content = sheet.body)
            if (sheet.action != null || onTooLoud != null) Buttons(Modifier.padding(start = Space.margin, end = Space.margin, top = 6.dp, bottom = 20.dp),
                sheet.action, if (onTooLoud == null) null else { m -> TooLoud(onTooLoud, m) })
        }
    }
}
