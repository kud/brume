package app.beansontoast.brume.ui.kit

import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import app.beansontoast.brume.R
import app.beansontoast.design.LocalReducedMotion
import kotlin.math.max
import kotlinx.coroutines.delay

/** The one thing a page asks for at the bottom of the screen: « Start », « Save ». */
private data class BarClaim(val text: String, val glyph: Glyph?, val enabled: Boolean, val owner: Any)

/** Where a page puts its [PrimaryAction]: the bar belongs to the [Shell], so it stays still while pages change. */
class BarSlot internal constructor() {
    private var claim by mutableStateOf<BarClaim?>(null)
    private var act: () -> Unit = {}
    /** Whether « Too loud » holds the second place. */
    internal var sounding by mutableStateOf(false)
    private var second by mutableStateOf<BarClaim?>(null)
    private var actSecond: () -> Unit = {}
    internal val other: (@Composable (Modifier) -> Unit)?
        get() = second?.let { c -> { m -> SecondaryButton(c.text, { actSecond() }, m, c.glyph, c.enabled) } }
    internal val button: (@Composable (Modifier) -> Unit)?
        get() = claim?.let { c -> { m -> PrimaryButton(c.text, { act() }, m, c.glyph, c.enabled) } }

    /** How dark the page and the tabs are, 0 to 1 (`Dim`). */
    internal var dim by mutableFloatStateOf(0f)

    /** A line that offers one way back, above the bar: « “Cabin” deleted. Undo ». */
    internal var notice by mutableStateOf<NoticeClaim?>(null)

    internal fun put(text: String, glyph: Glyph?, enabled: Boolean, owner: Any, onClick: () -> Unit) { act = onClick; claim = BarClaim(text, glyph, enabled, owner) }
    internal fun putSecond(text: String, enabled: Boolean, owner: Any, onClick: () -> Unit) { actSecond = onClick; second = BarClaim(text, null, enabled, owner) }
    internal fun drop(owner: Any) { if (claim?.owner === owner) claim = null; if (second?.owner === owner) second = null }
}

internal data class NoticeClaim(val text: String, val act: String, val owner: Any, val onAct: () -> Unit)

val LocalBar = staticCompositionLocalOf<BarSlot?> { null }

/** The primary button of this page, in the bottom bar for as long as the page is there. */
@Composable
fun PrimaryAction(text: String, onClick: () -> Unit, glyph: Glyph? = null, enabled: Boolean = true) {
    val slot = LocalBar.current ?: return
    val owner = remember { Any() }
    val act by rememberUpdatedState(onClick)
    SideEffect { slot.put(text, glyph, enabled, owner) { act() } }
    DisposableEffect(slot) { onDispose { slot.drop(owner) } }
}

/**
 * The page's other button (« Back », « Later »), left of the primary one. « Too loud » comes first:
 * while anything sounds it takes that place, and this button stands here, in the page.
 */
@Composable
fun SecondaryAction(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    val slot = LocalBar.current ?: return
    if (slot.sounding) return SecondaryButton(text, onClick, Modifier.fillMaxWidth(), enabled = enabled)
    val owner = remember { Any() }
    val act by rememberUpdatedState(onClick)
    SideEffect { slot.putSecond(text, enabled, owner) { act() } }
    DisposableEffect(slot) { onDispose { slot.drop(owner) } }
}

/**
 * Darkens everything but the bottom bar to [amount], for eyes that are closing. Any touch brings
 * the light back for a while; that touch does nothing else.
 */
@Composable
fun Dim(amount: Float) {
    val slot = LocalBar.current ?: return
    SideEffect { slot.dim = amount }
    DisposableEffect(slot) { onDispose { slot.dim = 0f } }
}

/** From this much dimming the page counts as dark: it takes the night colours, and a first touch only lights it. */
private const val DUSK_FROM = 0.3f

/** How long a touch keeps a dimmed page lit. */
private const val LIT_MS = 8_000L

/** Something just done, and the word that undoes it. It stays as long as this is called: no countdown. */
@Composable
fun Notice(text: String, act: String, onAct: () -> Unit) {
    val slot = LocalBar.current ?: return
    val owner = remember { Any() }
    val now by rememberUpdatedState(onAct)
    DisposableEffect(slot, text, act) {
        slot.notice = NoticeClaim(text, act, owner) { now() }
        onDispose { if (slot.notice?.owner === owner) slot.notice = null }
    }
}

/**
 * The frame every screen stands in: the page, the bottom bar, the four tabs. While anything sounds
 * the bar holds « Too loud », whatever the page; with nothing of the page's own, « Pause » is beside it.
 * Neither ever scrolls away. With [keepsBar] the bar's room is there before anything sounds, so a page
 * of things to touch never moves under the finger.
 */
@Composable
fun Shell(
    tab: Tab?, onTab: (Tab) -> Unit,
    sounding: Boolean, onPause: () -> Unit, onTooLoud: () -> Unit, keepsBar: Boolean = false, marked: Tab? = null,
    content: @Composable () -> Unit,
) {
    val slot = remember { BarSlot() }
    val sheet = remember { SheetSlot() }
    SideEffect { slot.sounding = sounding }
    var touched by remember { mutableIntStateOf(0) }
    var lit by remember { mutableStateOf(false) }
    LaunchedEffect(touched) { if (touched > 0) { delay(LIT_MS); lit = false } }
    val dark by eased(if (lit) 0f else slot.dim, Pace.BAR)
    var bar by remember { mutableStateOf(0f..0f) }
    // Dimmed, the whole screen wears the night colours, by day too: no bright strip for half-closed eyes.
    // A touch lifts the dimming, not the colours.
    val own = LocalTokens.current
    val dusk by eased(if (slot.dim >= DUSK_FROM) 1f else 0f, Pace.DUSK)
    Painted(between(own, NightTokens, dusk)) {
        SystemBars()
    // Behind a sheet, the page is not there for TalkBack.
    Column(Modifier.fillMaxSize().background(LocalTokens.current.ground)
        .drawWithContent {
            drawContent()
            if (dark > 0f) {
                drawRect(Color.Black, size = Size(size.width, bar.start), alpha = dark)
                drawRect(Color.Black, Offset(0f, bar.endInclusive), Size(size.width, size.height - bar.endInclusive), alpha = dark)
            }
        }
        .pointerInput(slot) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (slot.dim < DUSK_FROM || down.position.y in bar) return@awaitEachGesture
                val wake = !lit
                lit = true; touched++
                if (wake) { down.consume(); do { val e = awaitPointerEvent(PointerEventPass.Initial); e.changes.forEach { it.consume() } } while (e.changes.any { it.pressed }) }
            }
        }.then(if (sheet.held != null) Modifier.clearAndSetSemantics { } else Modifier)
        .statusBarsPadding().navigationBarsPadding().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f).fillMaxWidth()) { CompositionLocalProvider(LocalBar provides slot, LocalSheet provides sheet) { content() } }
        slot.notice?.let { n ->
            val t = LocalTokens.current
            Row(Modifier.widthIn(max = Space.column + Space.margin * 2).padding(start = Space.margin, end = Space.margin, top = 6.dp, bottom = 14.dp).fillMaxWidth().heightIn(min = 64.dp)
                .border(2.dp, t.line, RoundedCornerShape(24.dp)).padding(start = 20.dp, top = 6.dp, end = 6.dp, bottom = 6.dp),
                Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Text(n.text, Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite })
                val source = remember { MutableInteractionSource() }
                Box(Modifier.heightIn(min = 52.dp).pressed(source).focusRing(source, 18.dp).clip(RoundedCornerShape(18.dp)).background(t.solid)
                    .clickable(source, indication = null, role = Role.Button, onClick = n.onAct).padding(horizontal = 18.dp, vertical = 6.dp), Alignment.Center) {
                    Text(n.act, style = Type.button, color = t.onSolid)
                }
            }
        }
        val main = slot.button ?: if (sounding) { m -> PrimaryButton(stringResource(R.string.action_pause), onPause, m, Glyph.PAUSE) } else null
        val other = if (sounding) null else slot.other
        Box(Modifier.onGloballyPositioned { it.boundsInRoot().let { b -> bar = b.top..b.bottom } }
            // The buttons keep their full strength; the ground behind them goes as dark as the page.
            .fillMaxWidth().drawBehind { if (dark > 0f) drawRect(Color.Black, alpha = dark) }, contentAlignment = Alignment.Center) { BottomBar(other ?: main, if (sounding) { m -> TooLoud(onTooLoud, m) } else if (other != null) main else null, keepsBar) }
        if (tab != null) TabBar(tab, onTab, marked = marked)
    }
    SheetLayer(sheet, stringResource(R.string.sheet_close), if (sounding) onTooLoud else null)
    }
}

/** The clock and the battery of the phone, light on the night ground and dark on the day's. */
@Composable
private fun SystemBars() {
    val view = LocalView.current
    val night = LocalTokens.current.night
    SideEffect {
        var context = view.context
        while (context is ContextWrapper && context !is Activity) context = context.baseContext
        val window = (context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).run { isAppearanceLightStatusBars = !night; isAppearanceLightNavigationBars = !night }
    }
}

/** Takes its room and nothing more: not drawn, not touched, not read out. */
fun Modifier.unseen() = clearAndSetSemantics { }.layout { m, c -> val p = m.measure(c); layout(p.width, p.height) {} }

/** The height a [ScreenBody]'s content can take before it scrolls. */
val LocalRoom = compositionLocalOf { 0.dp }

/** Comes up 24 dp as it appears and goes the same way. Its room is taken at once, so nothing else moves twice. */
@Composable
private fun BottomBar(first: (@Composable (Modifier) -> Unit)?, second: (@Composable (Modifier) -> Unit)?, keeps: Boolean) {
    val wanted = first != null || second != null
    // What it held stays drawn while it leaves.
    var last by remember { mutableStateOf(first to second) }
    if (wanted) SideEffect { last = first to second }
    val shown by eased(if (wanted) 1f else 0f, Pace.BAR)
    val room = Modifier.widthIn(max = Space.column + Space.margin * 2).padding(start = Space.margin, end = Space.margin, top = 6.dp, bottom = 14.dp)
    if (!wanted && shown == 0f) {
        if (keeps) Buttons(room.unseen(), { PrimaryButton(stringResource(R.string.action_pause), {}, it, Glyph.PAUSE) }, { TooLoud({}, it) })
        return
    }
    val (a, b) = if (wanted) first to second else last
    val reduced = LocalReducedMotion.current
    Buttons(room.graphicsLayer {
        alpha = shown
        if (!reduced) translationY = (1f - shown) * Pace.BAR_RISE.dp.toPx()
    }, a, b)
}

/**
 * A screen: its title (with ‹ on a page inside a tab, and what goes [end] of it), then its body.
 * [head] stands in the title's place, for the steps of a journey.
 */
@Composable
fun Page(title: String, onBack: (() -> Unit)? = null, end: (@Composable () -> Unit)? = null, scrolls: Boolean = true, onOverflow: (() -> Unit)? = null, head: (@Composable () -> Unit)? = null, body: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        val stack = bigText() && end != null
        Column(Modifier.widthIn(max = Space.column + Space.margin * 2).fillMaxWidth().padding(start = Space.margin, end = Space.margin, top = 8.dp, bottom = 6.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) BackButton(onBack)
                if (head != null) Box(Modifier.weight(1f)) { head() }
                if (title.isNotEmpty()) Fitted(title, capped(if (onBack != null) Type.titleSub else Type.title, TITLE_CAP), Modifier.weight(1f).semantics { heading() })
                if (end != null && !stack) end()
            }
            if (stack) end()
        }
        if (scrolls) ScreenBody(Modifier.weight(1f), onOverflow, body) else Column(Modifier.weight(1f), content = body)
    }
}

@Composable
private fun BackButton(onBack: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val back = stringResource(R.string.learn_back)
    // 48 dp to touch, but its arrow lines up with the margin and the title stays close.
    Box(Modifier.layout { m, _ ->
        val p = m.measure(Constraints.fixed(48.dp.roundToPx(), 48.dp.roundToPx()))
        layout(p.width - 14.dp.roundToPx(), p.height) { p.placeRelative(-14.dp.roundToPx(), 0) }
    }.pressed(source).focusRing(source, 16.dp)
        .clickable(source, indication = null, role = Role.Button, onClick = onBack).semantics { contentDescription = back },
        contentAlignment = Alignment.Center) { Icon(Glyph.BACK) }
}

/**
 * The body of a screen: taller than its room, it scrolls, so everything in it can be reached.
 * Shorter, it fills the room, so a weighted spacer pushes what follows to the bottom. [onOverflow]
 * is told when it is the taller.
 */
@Composable
fun ScreenBody(modifier: Modifier = Modifier, onOverflow: (() -> Unit)? = null, body: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val room = maxHeight
        Box(Modifier.fillMaxSize().scrolls(onOverflow), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = Space.column + Space.margin * 2).fillMaxWidth().heightIn(min = room)
                .padding(start = Space.margin, end = Space.margin, top = 8.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) { CompositionLocalProvider(LocalRoom provides room - 20.dp) { body() } }
        }
    }
}

/** The one scroll in Brume, for a screen's body and a sheet's, with a thin mark that says there is more, and where. */
@Composable
internal fun Modifier.scrolls(onOverflow: (() -> Unit)? = null): Modifier {
    val scroll = rememberScrollState()
    val line = LocalTokens.current.line
    if (onOverflow != null) LaunchedEffect(scroll) { snapshotFlow { scroll.maxValue }.collect { if (it in 1..<Int.MAX_VALUE) onOverflow() } }
    return drawWithContent {
        drawContent()
        if (scroll.maxValue in 1..<Int.MAX_VALUE) {
            val total = size.height + scroll.maxValue; val bar = size.height * size.height / total
            drawRoundRect(line, Offset(size.width - 10.dp.toPx(), scroll.value / total * size.height), Size(5.dp.toPx(), bar), CornerRadius(3.dp.toPx()))
        }
    }.verticalScroll(scroll)
}
