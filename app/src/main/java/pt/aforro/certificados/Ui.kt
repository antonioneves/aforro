package pt.aforro.certificados

import android.os.Build
import androidx.compose.foundation.ScrollState
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.MutableState
import androidx.compose.ui.graphics.SolidColor

import androidx.compose.ui.graphics.vector.addPathNodes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val LocalGradient = staticCompositionLocalOf { Brush.linearGradient(listOf(Color(0xFF6B3FA0), Color(0xFF3B4FC4))) }
private val Muted @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
private val CardBg @Composable get() = MaterialTheme.colorScheme.surfaceContainerLowest

private val titles = mapOf(
    "home" to "Aforro", "data" to "Certificados", "moves" to "Movimentos", "agenda" to "Agenda", "sim" to "Simulador", "newsim" to "Nova subscrição", "rates" to "Histórico de taxas", "bonus" to "Prémios de permanência",
    "settings" to "Configurações", "edit" to "Dados de acesso", "messages" to "Mensagens", "help" to "Ajuda", "balances" to "Saldos",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(act: MainActivity) {
    val s = act.state
    val dark = isSystemInDarkTheme()
    val ctx = LocalContext.current
    // Android 12+: Material You colours from the wallpaper; before that, the original purple
    val primary = if (dark) Color(0xFFA68BC6) else Color(0xFF6B3FA0)
    val scheme = if (Build.VERSION.SDK_INT >= 31) (if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)) else if (dark) darkColorScheme(
        primary = primary, onPrimary = Color(0xFF101413), background = Color(0xFF101413), surface = Color(0xFF101413),
        surfaceContainerLowest = Color(0xFF1C2220), onSurface = Color(0xFFE8ECEA), onSurfaceVariant = Color(0xFFB4BDB9),
        outlineVariant = Color(0xFF3A423F),
    ) else lightColorScheme(
        primary = primary, onPrimary = Color.White, background = Color(0xFFF3F5F4), surface = Color(0xFFF3F5F4),
        surfaceContainerLowest = Color.White, onSurfaceVariant = Color(0xFF5B6370), outlineVariant = Color(0xFFE5E7EB),
    )
    CompositionLocalProvider(LocalGradient provides if (Build.VERSION.SDK_INT >= 31) dynamicLightColorScheme(ctx).let { Brush.linearGradient(listOf(it.primary, it.tertiary)) } else LocalGradient.current) {
    MaterialTheme(colorScheme = scheme) {
        if (s.locked) { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)); return@MaterialTheme }
        val drawer = rememberDrawerState(DrawerValue.Closed)
        val scope = rememberCoroutineScope()
        val snack = remember { SnackbarHostState() }
        LaunchedEffect(s.snack) { s.snack?.let { snack.showSnackbar(it); s.snack = null } }
        BackHandler(s.screen != "home") { s.goBack() }

        ModalNavigationDrawer(drawerState = drawer, drawerContent = {
            Drawer(act) { scope.launch { drawer.close() } }
        }) {
            Scaffold(
                snackbarHost = { SnackbarHost(snack) },
                topBar = {
                    TopAppBar(
                        title = { Text(titles[s.screen].orEmpty(), maxLines = 1) },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                        navigationIcon = {
                            if (s.screen == "home") IconButton({ scope.launch { drawer.open() } }) { Icon(Icons.Default.Menu, "Menu") }
                            else IconButton({ if (s.msgOpen != null) s.msgOpen = null else if (s.pdfTitle != null) s.pdfTitle = null else s.goBack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") }
                        },
                        actions = {
                            if (s.screen == "home") {
                                if (s.unread > 0) IconButton({ s.screen = "moves" }) {
                                    BadgedBox(badge = { Badge { Text("${s.unread}") } }) { Icon(Icons.AutoMirrored.Filled.List, "Novos movimentos") }
                                }
                                IconButton({ act.import() }, enabled = !s.importing) { Icon(Icons.Default.Refresh, "Atualizar do site IGCP") }
                            }
                            if ((s.screen == "moves" || s.screen == "balances") && s.pdfTitle == null) IconButton({ act.loadExtracts(force = true) }, enabled = !s.extLoading) {
                                Icon(Icons.Default.Refresh, "Atualizar extratos")
                            }
                            if (s.screen == "messages" && s.msgOpen != null && s.msgBody != DELETED) IconButton({ s.msgAskDelete = true }, enabled = s.msgDeleting == null) {
                                Icon(Icons.Default.Delete, "Eliminar")
                            }
                            if (s.screen == "messages" && s.msgOpen == null && s.msgSelected.isNotEmpty()) IconButton({ s.msgAskDelete = true }, enabled = s.msgDeleting == null) {
                                Icon(Icons.Default.Delete, "Eliminar selecionadas")
                            }
                            if (s.screen == "messages") IconButton({
                                s.msgOpen?.let { act.web(Scraper.MESSAGES, false, it.page, it.index) } ?: act.web(Scraper.MESSAGES, false)
                            }) { Icon(Icons.AutoMirrored.Filled.ExitToApp, "Abrir no site AforroNet") }
                        },
                    )
                },
            ) { pad ->
                Box(Modifier.padding(pad).fillMaxSize()) {
                    if (s.importing) LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
                    if (s.msgDeleting != null) LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter).zIndex(1f).semantics { contentDescription = "A eliminar…" })
                    // the empty home fills the screen (weights), so it must not scroll
                    val scroll = if (s.screen == "home" && s.rows.isEmpty()) Modifier else Modifier.verticalScroll(remember(s.screen) { ScrollState(0) }) // each screen opens at the top, not where the last one was
                    val pin = remember { mutableStateOf<(@Composable () -> Unit)?>(null) }
                    Column(Modifier.fillMaxSize()) {
                    pin.value?.let { Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)) { it() } }
                    CompositionLocalProvider(LocalPin provides pin) {
                    Column(Modifier.weight(1f).fillMaxWidth().then(scroll).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        when (s.screen) {
                            "data" -> DataScreen(act)
                            "moves" -> ExtractsScreen(act) // movements and the monthly extracts together
                            "agenda" -> AgendaScreen(act)
                            "sim" -> SimScreen(act)
                            "newsim" -> NewSubScreen(act)
                            "rates" -> RatesScreen(act)
                            "bonus" -> BonusScreen(act)
                            "settings" -> SettingsScreen(act)
                            "edit" -> EditScreen(act)
                            "help" -> HelpScreen()
                            "messages" -> MessagesScreen(act)
                            "balances" -> BalancesScreen(act)
                            else -> HomeScreen(act)
                        }
                    }
                    }
                    }
                }
            }
        }
        Dialogs(act)
    }
    }
}

// --- drawer --------------------------------------------------------------------------------------

@Composable
private fun Drawer(act: MainActivity, close: () -> Unit) {
    val s = act.state
    ModalDrawerSheet {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            AppIcon(48.dp)
            Spacer(Modifier.width(12.dp))
            Column { Text("Aforro", fontWeight = FontWeight.Bold); Text("Certificados de Aforro", color = Muted, fontSize = 13.sp) }
        }
        HorizontalDivider()
        @Composable fun item(label: String, icon: ImageVector, badge: Int = 0, onClick: () -> Unit) = NavigationDrawerItem(
            label = { Text(label) }, icon = { Icon(icon, null) }, selected = false,
            badge = { if (badge > 0) Badge { Text("$badge") } },
            onClick = { close(); onClick() }, modifier = Modifier.padding(horizontal = 12.dp))
        Column(Modifier.verticalScroll(rememberScrollState())) { // more items than fit a phone screen
        item("Base", Icons.Default.Home) { s.openFromDrawer("home") }
        item("Certificados", Icons.Default.Person) { s.openFromDrawer("data") }
        item("Movimentos", Icons.AutoMirrored.Filled.List, s.unread) { s.openFromDrawer("moves") }
        item("Saldos", Wallet) { s.openFromDrawer("balances") }
        item("Agenda", Icons.Default.DateRange) { s.openFromDrawer("agenda") }
        item("Simulador", TrendingUp) { s.openFromDrawer("sim") }
        item("Nova subscrição", Icons.Default.Add) { s.openFromDrawer("newsim") }
        item("Histórico de taxas", ShowChart) { s.openFromDrawer("rates") }
        item("Prémios de permanência", Icons.Default.Star) { s.openFromDrawer("bonus") }
        item("Mensagens AforroNet", Icons.Default.Email) { s.openFromDrawer("messages") }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        item("Navegador Aforro", Icons.AutoMirrored.Filled.ExitToApp) { act.web(Scraper.PORTAL, false) }
        item("Configurações", Icons.Default.Settings) { s.openFromDrawer("settings") }
        }
    }
}

// --- home ----------------------------------------------------------------------------------------

@Composable
private fun ColumnScope.HomeScreen(act: MainActivity) {
    val s = act.state
    if (s.rows.isEmpty()) return EmptyState(act)
    val total = Certs.total(s.rows)
    val cap = Certs.totalCapital(s.rows)
    val primary = MaterialTheme.colorScheme.primary

    // Summary card
    Surface(shape = RoundedCornerShape(28.dp), color = Color.Transparent, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.background(LocalGradient.current).padding(22.dp)) {
            Text("Valor total atual", color = Color.White.copy(alpha = 0.85f))
            Text(Certs.euro(total), color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Juros acumulados", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                    Text(Certs.euro(total - cap), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    // the balance grows by interest already net of the 28% withheld at source
                    if (total > cap) Text("IRS retido (28%): ${Certs.euro(Certs.tax(total - cap))}", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(if (s.importing) "A atualizar do site IGCP…" else updatedText(s.updated), color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (cap > 0) Chip(Certs.pct((total - cap) / cap), "total")
                    // money-weighted over each subscription's own date: the yearly net rate that grows every subscription to today's total
                    cached("avg", s.subs, LocalDate.now()) { Certs.averageRate(s.subs, LocalDate.now()) }?.let { Chip(Certs.pct(it), "média / ano") }
                }
            }
        }
    }

    val today = LocalDate.now()
    val rate = s.euribor?.rate ?: Euribor.forecast(s.forecast, today)
    val years = cached("years", s.subs, rate, today) { listOfNotNull(Certs.yearInterest(s.subs, rate, today), Certs.yearInterest(s.subs, rate, today, today.year + 1)) }
    // today's gross rate of every subscription, weighted by its value: shown in this year's card
    val current = cached("current", s.subs, rate, today) { Certs.currentRate(s.subs, rate, today) }
    years.forEachIndexed { i, y -> YearCard(y, if (i == 0) "Juros previstos este ano" else "Juros previstos próximo ano", if (i == 0) current else null) }

    val dated = cached("lines", s.subs, today) { Certs.interestLines(s.subs, today) }
    val lines = dated ?: Certs.historyLines(s.history)
    if (lines != null) Panel(if (dated != null) "Remuneração acumulada" else "Evolução do valor") { Chart(lines) }

    s.euribor?.let { e ->
        val pays = cached("pays", s.subs, e, today) { Certs.payments(s.subs, { e.rate }, today) }
        var shown by remember { mutableIntStateOf(3) }
        if (pays.isNotEmpty()) Panel("Próximos juros") {
            val today = LocalDate.now()
            val month = DateTimeFormatter.ofPattern("MMM", java.util.Locale.forLanguageTag("pt-PT"))
            pays.take(shown).forEachIndexed { i, (d, v, from) ->
                if (i > 0) HorizontalDivider()
                Row(Modifier.padding(vertical = 8.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.size(52.dp).background(primary.copy(alpha = if (i == 0) 0.22f else 0.10f), RoundedCornerShape(14.dp)),
                        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${d.dayOfMonth}", color = primary, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 18.sp)
                        Text(d.format(month).trimEnd('.').uppercase() + if (d.year != today.year) " ${d.year % 100}" else "",
                            color = primary, fontSize = 11.sp, lineHeight = 12.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        val days = java.time.temporal.ChronoUnit.DAYS.between(today, d)
                        Text(when (days) { 1L -> "Amanhã"; in 2..59 -> "Daqui a $days dias"; else -> "Daqui a ${days / 30} meses" }, fontWeight = FontWeight.SemiBold)
                        Text(from.filterNotNull().let { if (it.size == 1) "Subscrição de ${it[0].format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))}" else "${from.size} subscrições" },
                            color = Muted, fontSize = 12.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("+${Certs.euro(v)}", fontWeight = FontWeight.Bold, color = primary)
                        Text("IRS ${Certs.euro(Certs.tax(v))}", color = Muted, fontSize = 12.sp)
                    }
                }
            }
            if (pays.size > 3) Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (shown > 3) OutlinedButton({ shown = 3 }, Modifier.weight(1f)) { Text("Ver menos") }
                if (shown < pays.size) FilledTonalButton({ shown += 3 }, Modifier.weight(1f)) { Text("Ver mais") }
            }
            Text("Juros líquidos estimados com a Euribor atual (${Certs.rate3(e.rate)}).", color = Muted, fontSize = 12.sp)
        }
    }

    cached("agenda", s.subs, today) { Certs.agenda(s.subs, today) }.firstOrNull()?.let { e ->
        Panel("Próximo evento", action = "Agenda" to { s.screen = "agenda" }) { EventRow(e) }
    }

    Text("As minhas séries", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    LaunchedEffect(Unit) { act.fetchEuribor() } // for the current rate
    val bySeries = s.rows.groupBy(Certs::seriesName)
    Certs.series(s.rows).forEach { x ->
        val rs = Certs.seriesLetter(x.name)?.let { l -> s.subs.filter { Certs.seriesLetter(Certs.seriesName(it)) == l } }?.takeIf { it.isNotEmpty() } ?: bySeries[x.name].orEmpty()
        SeriesCard(x, s.showImages, cached("avg", rs, today) { Certs.averageRate(rs, today) }, s.euribor?.let { e -> cached("current", rs, e.rate, today) { Certs.currentRate(rs, e.rate, today) } })
    }
}

// Home's projections, kept across screens: remember{} is dropped when Home leaves the composition, and recomputing them made going back lag.
private val homeCache = HashMap<List<Any?>, Any?>()
@Suppress("UNCHECKED_CAST")
private fun <T> cached(vararg key: Any?, compute: () -> T): T {
    val k = key.toList()
    if (k in homeCache) return homeCache[k] as T
    if (homeCache.size > 64) homeCache.clear() // old subscription lists and days pile up otherwise
    return compute().also { homeCache[k] = it }
}

private fun updatedText(t: Long) =
    if (t == 0L) "Nunca atualizado" else "Atualizado " + ((System.currentTimeMillis() - t) / 60_000).let { m -> when {
        m < 1 -> "agora mesmo"; m < 60 -> "há $m min"; m < 1440 -> "há ${m / 60} h"
        m < 2880 -> "ontem"; else -> "há ${m / 1440} dias" } }

/** The launcher icon's artwork, without its background (scaled up: it fills about half its canvas). */
@Composable
private fun AppIcon(size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size),
        contentAlignment = Alignment.Center) {
        Image(painterResource(R.drawable.ic_launcher_fg), null, Modifier.requiredSize(size * 1.9f))
    }
}

@Composable
private fun ColumnScope.EmptyState(act: MainActivity) {
    Spacer(Modifier.weight(1f))
    AppIcon(96.dp, Modifier.align(Alignment.CenterHorizontally))
    Text("Ainda não tem certificados", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Text("Importe-os do site AforroNet do IGCP ou insira-os manualmente.", color = Muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.weight(1f))
    Tile("Importar do Site IGCP", Modifier, { Image(painterResource(R.drawable.logo_igcp), null, Modifier.size(64.dp)) }) { act.import() }
    Tile("Inserir Manualmente", Modifier, { Icon(Icons.Default.Add, null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary) }) { act.state.editing = -1 }
    Spacer(Modifier.weight(1f))
}

@Composable
private fun Tile(label: String, modifier: Modifier, icon: @Composable () -> Unit, onClick: () -> Unit) =
    Surface(onClick = onClick, shape = RoundedCornerShape(24.dp), color = CardBg, shadowElevation = 1.dp, modifier = modifier.fillMaxWidth().height(160.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            icon(); Spacer(Modifier.height(14.dp)); Text(label, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        }
    }

@Composable
private fun SeriesCard(x: Certs.Series, showImages: Boolean, average: Double?, current: Double?) {
    val primary = MaterialTheme.colorScheme.primary
    Surface(shape = RoundedCornerShape(20.dp), color = CardBg, shadowElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showImages) Image(painterResource(R.drawable.logo_igcp), null, Modifier.size(40.dp))
                else Box(Modifier.size(40.dp).background(primary.copy(alpha = 0.15f), CircleShape), contentAlignment = Alignment.Center) {
                    Text(x.name.take(1), color = primary, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(Certs.label(x.name), fontWeight = FontWeight.Bold)
                    Text("${Certs.number(x.units)} unidades", color = Muted, fontSize = 13.sp)
                }
                Text(Certs.euro(x.value), fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
            HorizontalDivider()
            // spread edge to edge: first left, middle centred, last right
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                var n = 0
                val count = listOf(x.capital > 0, average != null, current != null).count { it }
                @Composable fun Stat(label: String, value: String, note: String, color: Color = MaterialTheme.colorScheme.onSurface) =
                    Column(horizontalAlignment = when { n++ == 0 -> Alignment.Start; n == count -> Alignment.End; else -> Alignment.CenterHorizontally }) {
                        Text(label, color = Muted, fontSize = 12.sp)
                        Text(value, color = color, fontWeight = FontWeight.SemiBold)
                        Text(note, color = Muted, fontSize = 12.sp)
                    }
                if (x.capital > 0) Stat("Juros", Certs.euro(x.interest), Certs.pct(x.interest / x.capital), primary)
                average?.let { Stat("Média / ano", Certs.pct(it).removePrefix("+"), "líquida") }
                current?.let { Stat("Taxa atual", Certs.rate3(it), "bruta") }
            }
        }
    }
}

@Composable
private fun Panel(title: String, action: Pair<String, () -> Unit>? = null, content: @Composable ColumnScope.() -> Unit) =
    Surface(shape = RoundedCornerShape(24.dp), color = CardBg, shadowElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.weight(1f))
                action?.let { (l, f) -> TextButton(f) { Text(l) } }
            }
            content()
        }
    }

// --- chart ---------------------------------------------------------------------------------------

private val SeriesColors = listOf(Color(0xFF2F6FD6), Color(0xFFD64545), Color(0xFF8B5CF6), Color(0xFFF59E0B), Color(0xFF14B8A6))

@Composable
private fun Chart(lines: List<Certs.Line>, label: (Double) -> String = Certs::compactEuro, detail: (Double) -> String = Certs::euro) {
    val primary = MaterialTheme.colorScheme.primary
    val tm = rememberTextMeasurer()
    val style = TextStyle(fontSize = 10.sp, color = Muted)
    val grid = MaterialTheme.colorScheme.outlineVariant
    val color = { i: Int, l: Certs.Line -> if (l.total) primary else SeriesColors[i % SeriesColors.size] }
    val all = lines.flatMap { it.points }
    var touch by remember(lines) { mutableStateOf<Float?>(null) } // x of the finger; the tooltip stays after release
    val surface = MaterialTheme.colorScheme.surfaceContainerHighest
    val onSurface = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.fillMaxWidth().height(190.dp)
        .pointerInput(lines) { detectTapGestures { p -> touch = if (touch?.let { kotlin.math.abs(it - p.x) < 24.dp.toPx() } == true) null else p.x } }
        .pointerInput(lines) { detectHorizontalDragGestures(onDragStart = { touch = it.x }) { c, _ -> touch = c.position.x } }
        .semantics { contentDescription = "Gráfico: " + lines.joinToString { "${it.name} ${label(it.points.last().second)}" } }) {
        val minX = all.minOf { it.first.toEpochDay() }
        val maxX = all.maxOf { it.first.toEpochDay() }.let { if (it == minX) minX + 1 else it }
        val maxY = all.maxOf { it.second }.coerceAtLeast(1.0) * 1.1
        val minY = all.minOf { it.second }.coerceAtMost(0.0) * 1.1 // negative Euribor (2015–2022)
        val left = 44.dp.toPx(); val top = 6.dp.toPx(); val bottom = size.height - 18.dp.toPx(); val right = size.width - 4.dp.toPx()
        fun x(d: LocalDate) = left + (d.toEpochDay() - minX).toFloat() / (maxX - minX) * (right - left)
        fun y(v: Double) = bottom - ((v - minY) / (maxY - minY)).toFloat() * (bottom - top)
        for (i in 0..3) {
            val v = minY + (maxY - minY) * i / 3; val yy = y(v)
            drawLine(grid, Offset(left, yy), Offset(right, yy))
            drawText(tm, label(v), Offset(0f, yy - 7.dp.toPx()), style)
        }
        val fmt = DateTimeFormatter.ofPattern("MM/yy")
        for (i in 0..3) {
            val d = LocalDate.ofEpochDay(minX + (maxX - minX) * i / 3)
            val r = tm.measure(d.format(fmt), style)
            drawText(r, topLeft = Offset((x(d) - r.size.width / 2).coerceIn(left, right - r.size.width), bottom + 4.dp.toPx()))
        }
        lines.forEachIndexed { i, l ->
            val p = Path().apply { l.points.forEachIndexed { j, (d, v) -> if (j == 0) moveTo(x(d), y(v)) else lineTo(x(d), y(v)) } }
            if (l.total) drawPath(Path().apply { addPath(p); lineTo(x(l.points.last().first), bottom); lineTo(x(l.points.first().first), bottom); close() },
                Brush.verticalGradient(listOf(primary.copy(alpha = 0.25f), Color.Transparent), top, bottom))
            drawPath(p, color(i, l), style = Stroke(width = if (l.total) 3.dp.toPx() else 2.dp.toPx()))
        }
        touch?.let { tx ->
            val day = (minX + ((tx.coerceIn(left, right) - left) / (right - left) * (maxX - minX)).toLong())
            val near = lines.mapIndexedNotNull { i, l -> l.points.minByOrNull { kotlin.math.abs(it.first.toEpochDay() - day) }?.let { Triple(i, l, it) } }
            if (near.isEmpty()) return@let
            val d = near.first().third.first; val lx = x(d)
            drawLine(onSurface.copy(alpha = 0.5f), Offset(lx, top), Offset(lx, bottom), strokeWidth = 1.dp.toPx())
            near.forEach { (i, l, pt) -> drawCircle(color(i, l), 4.dp.toPx(), Offset(x(pt.first), y(pt.second))) }
            val big = TextStyle(fontSize = 12.sp, color = onSurface)
            val texts = listOf(tm.measure(d.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")), big.copy(fontWeight = FontWeight.Bold))) +
                near.map { (_, l, pt) -> tm.measure("${l.name}: ${detail(pt.second)}", big) }
            val pad = 6.dp.toPx(); val dot = 10.dp.toPx()
            val w = texts.maxOf { it.size.width } + 2 * pad + dot; val h = texts.sumOf { it.size.height } + 2 * pad
            val bx = (if (lx + 8.dp.toPx() + w <= size.width) lx + 8.dp.toPx() else lx - 8.dp.toPx() - w).coerceAtLeast(0f)
            drawRoundRect(surface, Offset(bx, top), androidx.compose.ui.geometry.Size(w, h), androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()))
            var ty = top + pad
            texts.forEachIndexed { k, t ->
                if (k > 0) near[k - 1].let { (i, l, _) -> drawCircle(color(i, l), 3.dp.toPx(), Offset(bx + pad + 3.dp.toPx(), ty + t.size.height / 2f)) }
                drawText(t, topLeft = Offset(bx + pad + if (k > 0) dot else 0f, ty)); ty += t.size.height
            }
        }
    }
    if (touch == null) Text("Toque ou arraste no gráfico para ver os valores", color = Muted, fontSize = 11.sp)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        lines.forEachIndexed { i, l ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(color(i, l), CircleShape)); Spacer(Modifier.width(4.dp)); Text(l.name, fontSize = 12.sp)
            }
        }
    }
}

// --- other screens -------------------------------------------------------------------------------

@Composable
private fun DataScreen(act: MainActivity) {
    val s = act.state
    Panel("Conta e dados pessoais") {
        if (s.info.isEmpty()) Text("Sem informação. Importe do site IGCP para obter os dados da conta e do titular.", color = Muted)
        // label above value: long values (names, address, IBAN) get the full width; selectable for copying
        androidx.compose.foundation.text.selection.SelectionContainer { Column {
            s.info.entries.forEachIndexed { i, (k, v) ->
                if (i > 0) HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Text(k, color = Muted, fontSize = 12.sp)
                Text(v, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            }
        } }
    }
    val manualStart = s.rows.size - s.manual.size
    Panel("Certificados", action = "Inserir" to { s.editing = -1 }) {
        if (s.rows.isEmpty()) Text("Sem certificados.", color = Muted)
        s.rows.forEachIndexed { i, r ->
            if (i > 0) HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    r.filterKeys { it != Certs.MANUAL }.forEach { (k, v) -> Text("$k: $v", fontSize = 14.sp) }
                    Text(if (Certs.MANUAL in r) "Inserido manualmente" else "Da conta AforroNet", color = Muted, fontSize = 12.sp)
                }
                if (Certs.MANUAL in r) IconButton({ s.editing = i - manualStart }) { Icon(Icons.Default.Edit, "Editar certificado") }
                // imported rows belong to the linked account: they go away with it (Dados de acesso → Remover conta)
                if (Certs.MANUAL in r) IconButton({ act.deleteRow(i) }) { Icon(Icons.Default.Delete, "Apagar certificado") }
            }
        }
    }
}

/** The daily extract's "Movimentos realizados no período de…" section. */
private fun isMoves(sec: ExtractSection) = "movimentos" in sec.title.lowercase()

@Composable
private fun MovesContent(act: MainActivity) {
    LaunchedEffect(Unit) { act.clearUnread() }
    val fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
    // the site's own list of the period's movements; its "no movements" line is left out
    val period = act.state.daily?.firstOrNull(::isMoves)?.let { it.copy(rows = it.rows.filterNot { r -> r.size == 1 && "não exist" in r[0].lowercase() }) }
    // "…período de: 02-12-2026 a 13-12-2026": subscriptions are listed only when they fall in it
    val range = period?.let { Regex("""\d{2}-\d{2}-\d{4}""").findAll(it.title).mapNotNull { m -> Certs.parseDate(m.value) }.toList() }?.takeIf { it.size == 2 }
    val buys = act.state.subs.mapNotNull { r -> Certs.date(r)?.let { Triple(it, Certs.label(Certs.seriesName(r)), Certs.capital(r)) } }
        .filter { range == null || it.first in range[0]..range[1] }.sortedByDescending { it.first }
    if (period != null) Panel(period.title.lowercase().replaceFirstChar { it.uppercase() }) {
        // a lone header row means the site listed no movements
        if (period.rows.size > 1) ExtractRows(period) else if (buys.isEmpty()) Text("Sem movimentos neste período.", color = Muted)
    }
    act.state.moves.forEach { m ->
        Panel(java.time.Instant.ofEpochMilli(m.t).atZone(java.time.ZoneId.systemDefault()).format(fmt)) { Text(m.text) }
    }
    // purchases come from the subscription dates in the daily extract, not from comparing imports
    if (buys.isNotEmpty()) Panel("Subscrições (${buys.size})") {
        val dmy = DateTimeFormatter.ofPattern("dd/MM/yyyy")
        buys.forEachIndexed { i, (d, series, cap) ->
            if (i > 0) HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(d.format(dmy), fontWeight = FontWeight.SemiBold)
                    Text("Subscrição · $series", color = Muted, fontSize = 12.sp)
                }
                Text("+${Certs.euro(cap)}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            }
        }
        Text("Total investido ${Certs.euro(buys.sumOf { it.third })}", color = Muted, fontSize = 12.sp)
    }
    if (act.state.moves.isEmpty() && buys.isEmpty() && period == null) Text("Sem movimentos registados. As subscrições aparecem depois de obter o extrato diário; os outros movimentos são detetados ao comparar cada importação com a anterior.", color = Muted)
}

@Composable
private fun BonusScreen(act: MainActivity) {
    val s = act.state
    val today = LocalDate.now()
    val subs = Certs.subscriptions(s.subs, { s.euribor?.rate ?: 0.0 }, today, today)
    if (subs.isEmpty()) return Text("Para ver os prémios, abra Saldos uma vez: as datas de subscrição vêm do extrato diário.", color = Muted)
    val dmy = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    val primary = MaterialTheme.colorScheme.primary
    // every premium step of every subscription: (date, new premium, subscription)
    val steps = subs.flatMap { x ->
        val r = Certs.rules(x.series) ?: return@flatMap emptyList()
        (2..r.years).filter { r.premium(it) != r.premium(it - 1) }.map { y -> Triple(x.date.plusYears(y - 1L), r.premium(y), x) }
    }
    val upcoming = steps.filter { it.first.isAfter(today) }.groupBy { it.first }.toSortedMap()
    var next by remember { mutableStateOf(false) }
    Pinned { SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        listOf("Atuais", "Próximas subidas").forEachIndexed { i, l ->
            SegmentedButton(next == (i == 1), { next = i == 1 }, SegmentedButtonDefaults.itemShape(i, 2)) { Text(l) }
        }
    } }
    if (next && upcoming.isEmpty()) Text("Sem subidas previstas: todas as subscrições já têm o prémio máximo.", color = Muted)
    if (next && upcoming.isNotEmpty()) Panel("Próximas subidas") {
        var shown by remember { mutableIntStateOf(5) }
        upcoming.entries.take(shown).forEachIndexed { i, (d, xs) ->
            if (i > 0) HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(d.format(dmy), fontWeight = FontWeight.Bold)
                    Text(timeTo(today, d).replaceFirstChar { it.uppercase() }, fontSize = 13.sp)
                    Text(if (xs.size == 1) "Subscrição de ${xs[0].third.date.format(dmy)}" else "${xs.size} subscrições", color = Muted, fontSize = 13.sp)
                }
                // the premium before this step: the subscription's previous step, or none in its first year
                val prev = steps.lastOrNull { it.third === xs[0].third && it.first.isBefore(d) }?.second ?: 0.0
                Text("+${rate1(prev)}", color = Muted, fontSize = 13.sp)
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.padding(horizontal = 4.dp).size(16.dp), tint = primary)
                Text("+${rate1(xs[0].second)}", color = primary, fontWeight = FontWeight.Bold)
            }
        }
        if (upcoming.size > 5) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (shown > 5) OutlinedButton({ shown = 5 }, Modifier.weight(1f)) { Text("Ver menos") }
            if (shown < upcoming.size) FilledTonalButton({ shown += 5 }, Modifier.weight(1f)) { Text("Ver mais") }
        }
    }
    if (!next) Panel("Por subscrição (${subs.size})") {
        subs.forEachIndexed { i, x ->
            if (i > 0) HorizontalDivider()
            Column(Modifier.padding(vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(x.date.format(dmy), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Surface(shape = RoundedCornerShape(16.dp), color = primary.copy(alpha = 0.15f)) {
                        Text("atual +${rate1(x.premium)}", color = primary, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                }
                steps.filter { it.third === x }.forEach { (d, pr, _) ->
                    val past = !d.isAfter(today)
                    Text("${if (past) "✓ " else ""}+${rate1(pr)} desde ${d.format(dmy)}${if (past) "" else " (${timeTo(today, d)})"}",
                        color = if (past) Muted else MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
                }
            }
        }
    }
    Text("O prémio de permanência soma-se à taxa base (Euribor + spread, com teto) a partir do início de cada ano de vida da subscrição. " +
        subs.map { it.series }.distinctBy { Certs.seriesLetter(it) }.joinToString(" ") { n -> "${Certs.label(n)}: ${Certs.premiumText(Certs.rules(n)!!)}." },
        color = Muted, fontSize = 12.sp)
}

private fun timeTo(today: LocalDate, d: LocalDate): String {
    val m = java.time.temporal.ChronoUnit.MONTHS.between(today, d)
    val days = java.time.temporal.ChronoUnit.DAYS.between(today, d)
    return when { days <= 1 -> "amanhã"; m < 1 -> "daqui a $days dias"; m == 1L -> "daqui a 1 mês"; else -> "daqui a $m meses" }
}

@Composable
private fun RatesScreen(act: MainActivity) {
    val s = act.state
    var future by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { act.fetchRateHistory(); act.fetchEuribor() } // fetchEuribor also refreshes the forecast
    Pinned { SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        listOf("Histórico", "Previsão").forEachIndexed { i, t ->
            SegmentedButton(future == (i == 1), { future = i == 1 }, SegmentedButtonDefaults.itemShape(i, 2)) { Text(t) }
        }
    } }
    val h = if (future) s.forecast.points else s.rateHistory ?: return Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(12.dp)); Text("A obter as médias mensais da Euribor (BCE)…", color = Muted)
    }
    if (h.isEmpty()) return Text("Não foi possível obter o histórico da Euribor.", color = Muted)
    val e = Certs.rules("E")!!; val f = Certs.rules("F")!!
    val rows = h.map { (d, x) -> Triple(d, x, Certs.rate(e, x, 1) to Certs.rate(f, x, 1)) }
    Panel(if (future) "Taxa base prevista" else "Taxa base") {
        Chart(listOf(
            Certs.Line(if (future) "Euribor 3M prevista" else "Euribor 3M", h),
            Certs.Line("Série E", rows.map { it.first to it.third.first }),
            Certs.Line("Série F", rows.map { it.first to it.third.second }),
        ), label = { Certs.rate3(it) }, detail = { Certs.rate3(it) })
    }
    var shown by remember(future) { mutableIntStateOf(12) }
    Panel("Por mês") {
        Row { listOf("Mês", "Euribor", "Série E", "Série F").forEachIndexed { i, t ->
            Text(t, Modifier.weight(1f), color = Muted, fontSize = 12.sp, textAlign = if (i == 0) TextAlign.Start else TextAlign.End) } }
        (if (future) rows else rows.asReversed()).take(shown).forEach { (d, x, r) -> // the nearest months first
            HorizontalDivider()
            Row(Modifier.padding(vertical = 4.dp)) {
                Text(d.format(DateTimeFormatter.ofPattern("MM/yyyy")), Modifier.weight(1f))
                listOf(x, r.first, r.second).forEach { Text(Certs.rate3(it), Modifier.weight(1f), textAlign = TextAlign.End) }
            }
        }
        if (shown > 12 || shown < rows.size) Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (shown > 12) OutlinedButton({ shown = 12 }, Modifier.weight(1f)) { Text("Ver menos") }
            if (shown < rows.size) FilledTonalButton({ shown += 12 }, Modifier.weight(1f)) { Text("Ver mais") }
        }
    }
    Text(if (future) "Previsão da Euribor a 3 meses (${s.forecast.source}) e a taxa base que daria a cada série, sem prémio de permanência. " +
            "É uma estimativa: a taxa real depende da Euribor de cada mês."
        else "Taxa base de cada série (sem prémio de permanência) calculada com a média mensal da Euribor a 3 meses do BCE. " +
            "O IGCP usa a média dos 10 dias úteis anteriores ao início de cada mês, por isso os valores podem diferir ligeiramente. " +
            "A Série F só existe desde junho de 2023.", color = Muted, fontSize = 12.sp)
}

@Composable
private fun AgendaScreen(act: MainActivity) {
    val today = LocalDate.now()
    val events = Certs.agenda(act.state.subs, today)
    val now = events.filter { it.date == today }
    val later = events.filter { it.date.isAfter(today) }
    if (now.isNotEmpty()) Panel("Agora") { now.forEach { EventRow(it) } }
    later.firstOrNull()?.let { Panel("Próximo") { EventRow(it) } }
    if (later.size > 1) Panel("Depois") { later.drop(1).forEach { EventRow(it) } }
}

@Composable
private fun MessagesScreen(act: MainActivity) {
    val s = act.state
    DisposableEffect(Unit) { act.loadMessages(); onDispose { act.closeMessages() } } // logs out on leaving
    s.msgOpen?.let { return MessagePage(act, it) } // full page; the list comes back on back
    var unreadOnly by remember { mutableStateOf(false) }
    var months by remember { mutableStateOf(0) } // 0 = any date
    val since = LocalDate.now().minusMonths(months.toLong())
    val all = s.messages.orEmpty()
    val list = all.filter { m ->
        (!unreadOnly || m.unread) && (months == 0 || Certs.parseDate(m.date)?.isBefore(since) != true)
    }
    if (all.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(unreadOnly, { unreadOnly = !unreadOnly }, { Text("Não lidas") })
        listOf(0 to "Todas as datas", 1 to "Último mês", 3 to "3 meses", 12 to "12 meses").forEach { (n, l) ->
            FilterChip(months == n, { months = n }, { Text(l) })
        }
    }
    if (all.isNotEmpty() && list.isEmpty()) Text("Nenhuma mensagem com estes filtros nas páginas carregadas.", color = Muted)
    val sel = s.msgSelected
    BackHandler(sel.isNotEmpty()) { s.msgSelected = emptySet() }
    val toggle = { m: Msg -> s.msgSelected = if (m in sel) sel - m else sel + m }
    // the messages showing: the filtered ones, on the pages loaded so far
    if (sel.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
        val every = sel.containsAll(list)
        TextButton({ s.msgSelected = if (every) emptySet() else sel + list }) { Text(if (every) "Desmarcar todas" else "Selecionar todas (${list.size})") }
    }
    if (list.isNotEmpty()) Panel(if (sel.isEmpty()) "Recebidas" else "${sel.size} ${if (sel.size == 1) "selecionada" else "selecionadas"}") {
        list.forEach { m ->
            // long press starts choosing several to delete; while choosing, a tap adds or removes
            Row(Modifier.fillMaxWidth().combinedClickable(onLongClick = { toggle(m) }, onLongClickLabel = "Selecionar") {
                if (sel.isEmpty()) act.openMessage(m) else toggle(m)
            }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (sel.isNotEmpty()) Checkbox(m in sel, null, Modifier.padding(end = 16.dp)) // the row handles the tap
                Column {
                    Text(m.date, color = Muted, fontSize = 12.sp)
                    Text(m.subject, fontWeight = if (m.unread) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
    if (s.msgAskDelete && sel.isNotEmpty()) AlertDialog(
        onDismissRequest = { s.msgAskDelete = false },
        title = { Text("Eliminar ${sel.size} ${if (sel.size == 1) "mensagem" else "mensagens"}?") },
        text = { Text("Serão eliminadas no site AforroNet.") },
        confirmButton = { TextButton({ s.msgAskDelete = false; act.deleteMessages(sel) }) { Text("Eliminar") } },
        dismissButton = { TextButton({ s.msgAskDelete = false }) { Text("Cancelar") } },
    )
    if (s.msgLoading) Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(12.dp)); Text("A obter mensagens do site IGCP…", color = Muted)
    } else if (all.isEmpty()) Text("Sem mensagens.", color = Muted)
    if (s.msgMore && !s.msgLoading) OutlinedButton(act::loadMoreMessages, Modifier.fillMaxWidth()) { Text("Carregar mais") }
}

@Composable
private fun ExtractsScreen(act: MainActivity) {
    val s = act.state
    DisposableEffect(Unit) { act.loadExtracts(); onDispose { act.closeExtracts() } } // logs out on leaving
    s.pdfTitle?.let { return PdfPage(s, it) }
    var monthly by remember { mutableStateOf(false) }
    Pinned { SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        listOf("Recentes", "Extratos mensais").forEachIndexed { i, l ->
            SegmentedButton(monthly == (i == 1), { monthly = i == 1 }, SegmentedButtonDefaults.itemShape(i, 2)) { Text(l) }
        }
    } }
    if (!monthly) MovesContent(act)
    if (monthly) s.months?.withIndex()?.groupBy { Regex("\\d{4}").find(it.value)?.value.orEmpty() }?.forEach { (year, ms) ->
        Panel(year.ifEmpty { "Extrato mensal" }) {
            ms.forEachIndexed { k, (i, m) ->
                if (k > 0) HorizontalDivider()
                val month = Regex("de (\\S+) de").find(m)?.groupValues?.get(1)?.replaceFirstChar { it.uppercase() } ?: m
                Row(Modifier.fillMaxWidth().clickable { act.openMonth(i) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    val primary = MaterialTheme.colorScheme.primary
                    Box(Modifier.size(44.dp).background(primary.copy(alpha = 0.12f), CircleShape), contentAlignment = Alignment.Center) {
                        Text(month.take(3), color = primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(month, fontWeight = FontWeight.SemiBold)
                        Text("Saldo a $m · PDF", color = Muted, fontSize = 12.sp)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Muted)
                }
            }
        }
    }
    if (s.extLoading) Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(12.dp)); Text(if (s.daily != null) "A atualizar extratos do site IGCP…" else "A obter extratos do site IGCP…", color = Muted)
    } else if (monthly && s.months.isNullOrEmpty()) Text("Sem extratos.", color = Muted)
}

/** The daily extract without its movements section (that one is in Movimentos). */
@Composable
private fun BalancesScreen(act: MainActivity) {
    val s = act.state
    DisposableEffect(Unit) { act.loadExtracts(); onDispose { act.closeExtracts() } } // logs out on leaving
    s.daily?.filterNot(::isMoves)?.forEach { sec ->
        if (sec.title.isEmpty()) sec.rows.map { it.joinToString(" ") }.forEach { line ->
            val date = Regex("""\d{2}-\d{2}-\d{4}""").find(line)?.value
            when {
                "valores em euros" in line.lowercase() -> {} // the values now carry €
                date != null && "extrato" in line.lowercase() -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.DateRange, null, Modifier.size(16.dp), tint = Muted)
                    Spacer(Modifier.width(6.dp)); Text("Extrato de $date", color = Muted, fontSize = 13.sp)
                }
                else -> Text(line, color = Muted, fontSize = 13.sp)
            }
        }
        else Panel(sec.title.lowercase().replaceFirstChar { it.uppercase() }) {
            // the detail ends with the same TOTAL as the summary above it
            ExtractRows(if ("DETALHE" in sec.title.uppercase()) sec.copy(rows = sec.rows.filterNot { r -> r.firstOrNull(String::isNotBlank)?.trim()?.let { Regex("^(sub\\s*)?total\\b", RegexOption.IGNORE_CASE).containsMatchIn(it) } == true }) else sec)
        }
    }
    if (s.extLoading) Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(12.dp)); Text(if (s.daily != null) "A atualizar saldos do site IGCP…" else "A obter saldos do site IGCP…", color = Muted)
    } else if (s.daily.isNullOrEmpty()) Text("Sem saldos.", color = Muted)
}

/** A table of the daily extract as rows: first cell and last cell (the value) prominent, the rest as "header: value" details. */
@Composable
private fun ExtractRows(sec: ExtractSection) {
    val head = sec.rows.firstOrNull()?.takeIf { it.size > 1 }
    (if (head != null) sec.rows.drop(1) else sec.rows).forEachIndexed { i, r ->
        if (r.size == 1) {
            if (Regex("s[ée]rie", RegexOption.IGNORE_CASE).containsMatchIn(r[0])) Text(r[0], color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
            else Text(r[0], color = Muted, fontSize = 13.sp)
            return@forEachIndexed
        }
        if (i > 0) HorizontalDivider()
        val total = r[0].equals("total", true)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                // subscriptions: how long ago, e.g. "4 anos e 4 meses"
                val age = if (head?.firstOrNull()?.startsWith("Data Subscr", true) == true)
                    Certs.parseDate(r[0])?.let { java.time.Period.between(it, LocalDate.now()) }?.let { a ->
                        listOfNotNull(a.years.takeIf { it > 0 }?.let { "$it ${if (it == 1) "ano" else "anos"}" },
                            a.months.takeIf { it > 0 }?.let { "$it ${if (it == 1) "mês" else "meses"}" }).joinToString(" e ").ifEmpty { "menos de 1 mês" }
                    } else null
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(r[0], fontWeight = if (total) FontWeight.Bold else FontWeight.SemiBold)
                    if (age != null) Text("  ·  há $age", color = Muted, fontSize = 13.sp)
                }
                val details = (1 until r.size - 1).filter { r[it].isNotBlank() }.map { k -> head?.getOrNull(k)?.let { "$it ${r[k]}" } ?: r[k] }
                if (details.isNotEmpty()) Text(details.joinToString(" · "), color = Muted, fontSize = 12.sp)
            }
            // the site's amounts have exactly two decimals; units and unit prices don't, so they get no €
            Text(if (Regex("""-?[\d\s.\u00a0]+,\d{2}""").matches(r.last().trim())) "${r.last().trim()} €" else r.last(), fontWeight = FontWeight.Bold)
        }
    }
}

/** Material "account balance wallet"; the core icon set has none, and the extended set is too big for one icon. */
private val Wallet = ImageVector.Builder("Wallet", 24.dp, 24.dp, 24f, 24f).addPath(
    addPathNodes("M21,18v1c0,1.1 -0.9,2 -2,2H5c-1.11,0 -2,-0.9 -2,-2V5c0,-1.1 0.89,-2 2,-2h14c1.1,0 2,0.9 2,2v1h-9c-1.11,0 -2,0.9 -2,2v8c0,1.1 0.89,2 2,2h9zM12,16h10V8H12v8zM16,13.5c-0.83,0 -1.5,-0.67 -1.5,-1.5s0.67,-1.5 1.5,-1.5 1.5,0.67 1.5,1.5 -0.67,1.5 -1.5,1.5z"),
    fill = SolidColor(Color.Black)).build()

@Composable
private fun PdfPage(s: AppState, title: String) {
    BackHandler { s.pdfTitle = null }
    Text("Extrato mensal", color = Muted, fontSize = 13.sp)
    Text(title.replaceFirstChar { it.uppercase() }, fontWeight = FontWeight.Bold, fontSize = 20.sp)
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(12.dp)); Text("A obter o extrato…", color = Muted)
    }
}

@Composable
private fun MessagePage(act: MainActivity, m: Msg) {
    val s = act.state
    BackHandler { s.msgOpen = null }
    Panel(m.subject) {
        Text(m.date, color = Muted, fontSize = 12.sp)
        when (val b = s.msgBody) {
            null -> CircularProgressIndicator()
            "" -> Text("Não foi possível ler a mensagem. Abra-a no site (canto superior direito).")
            DELETED -> Text(b, color = Muted)
            else -> Text(b.removePrefix(m.subject).trim())
        }
    }
    if (s.msgAskDelete) AlertDialog(
        onDismissRequest = { s.msgAskDelete = false },
        title = { Text("Eliminar mensagem?") },
        text = { Text("\"${m.subject}\" será eliminada no site AforroNet.") },
        confirmButton = { TextButton({ s.msgAskDelete = false; act.deleteMessages(listOf(m)) }) { Text("Eliminar") } },
        dismissButton = { TextButton({ s.msgAskDelete = false }) { Text("Cancelar") } },
    )
}

/** What a new subscription of the series on sale (F) would earn. */
@Composable
private fun NewSubScreen(act: MainActivity) {
    val s = act.state
    LaunchedEffect(Unit) { act.fetchEuribor() }
    val today = LocalDate.now()
    val rules = Certs.rules("F")!!
    var amount by remember { mutableStateOf("10000") }
    var years by remember { mutableFloatStateOf(rules.years.toFloat()) }
    var useForecast by remember { mutableStateOf(false) }
    val value = Certs.parseEuro(amount)
    val ok = value != null && value >= 10 && value <= 250_000 // Série F: 10 to 250 000 units of 1 €
    val dmy = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    Panel("Certificados de Aforro Série F") {
        OutlinedTextField(amount, { amount = it }, label = { Text("Montante a subscrever (€)") }, singleLine = true, isError = !ok,
            supportingText = { Text(if (ok) "Subscrição hoje, ${today.format(dmy)}" else "Entre 10 € e 250 000 €") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf("Euribor atual" + (s.euribor?.let { " ${Certs.rate3(it.rate)}" } ?: ""), "Euribor prevista").forEachIndexed { i, l ->
                SegmentedButton(useForecast == (i == 1), { useForecast = i == 1 }, SegmentedButtonDefaults.itemShape(i, 2)) { Text(l, fontSize = 13.sp) }
            }
        }
        Slider(years, { years = it }, valueRange = 1f..rules.years.toFloat(), steps = rules.years - 2)
        Text("Prazo: ${years.toInt()} ${if (years.toInt() == 1) "ano" else "anos"}")
    }
    if (!ok) return
    val cap = value!!
    val euribor = s.euribor?.rate
    if (!useForecast && euribor == null) return Text("A obter a Euribor atual…", color = Muted)
    val path: (LocalDate) -> Double = if (useForecast) { d -> Euribor.forecast(s.forecast, d) } else { _ -> euribor!! }
    val until = today.plusYears(years.toLong())
    val row = mapOf("Série" to "F", "Data Subscrição" to today.format(dmy), "Valor" to cap.toString())
    val pts = Certs.project(row, path, today, until)!!
    val end = pts.last().second
    Surface(shape = RoundedCornerShape(28.dp), color = Color.Transparent, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.background(LocalGradient.current).padding(22.dp)) {
            Text("Valor em ${until.format(dmy)}", color = Color.White.copy(alpha = 0.85f))
            Text(Certs.euro(end), color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
            Text("Juros líquidos: +${Certs.euro(end - cap)}", color = Color.White, fontWeight = FontWeight.SemiBold)
            Text("IRS retido (28%): ${Certs.euro(Certs.tax(end - cap))}", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
        }
    }
    // compound annual rate over the term: (end / cap)^(1/years) - 1
    val avg = (Math.pow(end / cap, 1.0 / years) - 1) * 100
    Panel("Juro médio por ano") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(Triple("Taxa líquida", Certs.rate3(avg), Alignment.Start), Triple("Taxa bruta", Certs.rate3(avg / (1 - Certs.TAX)), Alignment.CenterHorizontally),
                Triple("Juros líquidos", Certs.euro((end - cap) / years), Alignment.End)).forEach { (l, v, a) ->
                Column(horizontalAlignment = a) {
                    Text(l, color = Muted, fontSize = 12.sp)
                    Text(v, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                }
            }
        }
    }
    Panel("Evolução") { Chart(listOf(Certs.Line("Valor", pts, total = true))) }
    Panel("Ano a ano") {
        (1..years.toInt()).forEach { y ->
            val start = today.plusYears(y - 1L)
            val v = pts.last { !it.first.isAfter(start.plusYears(1)) }.second
            if (y > 1) HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("${y}.º ano", fontWeight = FontWeight.Bold)
                    Text("taxa ${Certs.rate3(Certs.rate(rules, path(start), y))} (prémio ${Certs.rate3(rules.premium(y))})", color = Muted, fontSize = 13.sp)
                }
                Text(Certs.euro(v), fontWeight = FontWeight.SemiBold)
            }
        }
    }
    Text("Série F: taxa base = Euribor a 3 meses, entre 0% e ${Certs.rate3(rules.cap)}; prémios ${Certs.premiumText(rules)}. " +
        "Juros trimestrais, líquidos de IRS (28%), capitalizados. Taxa base trimestral estimada a partir da Euribor; não é um valor garantido.", color = Muted, fontSize = 12.sp)
}

@Composable
private fun SimScreen(act: MainActivity) {
    val s = act.state
    LaunchedEffect(Unit) { act.fetchEuribor() }
    val quote = s.euribor
    var input by remember { mutableStateOf("") }
    var edited by remember { mutableStateOf(false) }
    LaunchedEffect(quote) { if (!edited && quote != null) input = Certs.rate3(quote.rate).removeSuffix("%") }
    var years by remember { mutableFloatStateOf(5f) }
    var useForecast by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    val euribor = Certs.parseEuro(input)
    // no point simulating past the last maturity: every subscription is repaid by then
    val maxYears = s.subs.mapNotNull { r -> Certs.date(r)?.plusYears((Certs.rules(Certs.seriesName(r))?.years ?: 0).toLong()) }
        .maxOrNull()?.let { (java.time.temporal.ChronoUnit.MONTHS.between(today, it) / 12 + 1).toInt() }?.coerceIn(2, 15) ?: 15
    val shown = years.coerceAtMost(maxYears.toFloat())
    val until = today.plusYears(shown.toLong())
    if (s.rows.isEmpty()) return Text("Sem certificados para simular. Importe-os ou insira-os manualmente.", color = Muted)

    Panel("Parâmetros") {
        // readOnly, not disabled: the trailing chip must stay tappable
        OutlinedTextField(if (useForecast) "Prevista" else input, { input = it; edited = true }, label = { Text("Euribor a 3 meses (%)") }, singleLine = true,
            readOnly = useForecast, isError = !useForecast && input.isNotEmpty() && euribor == null, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            supportingText = { Text(if (useForecast) "Usa a previsão mensal (Histórico de taxas)"
                else quote?.let { "Atual: ${Certs.rate3(it.rate)} (${it.date}, ${it.source})" } ?: "A obter a Euribor atual…") },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 8.dp)) {
                    if (!useForecast && edited && quote != null) TextButton({ input = Certs.rate3(quote.rate).removeSuffix("%"); edited = false }) { Text("Atual") }
                    FilterChip(useForecast, { useForecast = !useForecast }, { Text("Previsão") },
                        leadingIcon = if (useForecast) { { Icon(Icons.Default.Check, null, Modifier.size(18.dp)) } } else null)
                }
            })
        Slider(shown, { years = it }, valueRange = 1f..maxYears.toFloat(), steps = maxYears - 2)
        Text("Horizonte: ${shown.toInt()} ${if (shown.toInt() == 1) "ano" else "anos"} (até ${until.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))})")
    }
    val path: (LocalDate) -> Double = if (useForecast) { d -> Euribor.forecast(s.forecast, d) } else { _ -> euribor ?: 0.0 }
    if (!useForecast && euribor == null) return
    val now = path(today) // for the per-series notes

    val p = Certs.simulate(s.subs, path, today, until)
    val gain = p.total - Certs.total(s.rows)
    var onlyInterest by remember { mutableStateOf(false) }
    // "Só juros" takes the invested capital off every value on this screen
    val caps = s.subs.groupBy { Certs.label(Certs.seriesName(it)) }.mapValues { (_, rs) -> Certs.totalCapital(rs) } + ("Total" to Certs.totalCapital(s.subs))
    Pinned { SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        listOf("Valor", "Só juros").forEachIndexed { i, l ->
            SegmentedButton(onlyInterest == (i == 1), { onlyInterest = i == 1 }, SegmentedButtonDefaults.itemShape(i, 2)) { Text(l) }
        }
    } }
    Surface(shape = RoundedCornerShape(28.dp), color = Color.Transparent, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.background(LocalGradient.current).padding(22.dp)) {
            // the horizon date is already in Parâmetros
            Text(if (onlyInterest) "Juros líquidos futuros" else "Valor estimado", color = Color.White.copy(alpha = 0.85f))
            Text(if (onlyInterest) "+${Certs.euro(gain)}" else Certs.euro(p.total), color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
            if (!onlyInterest) Text("Juros líquidos futuros: +${Certs.euro(gain)}", color = Color.White, fontWeight = FontWeight.SemiBold)
            Text("IRS retido (28%): ${Certs.euro(Certs.tax(gain))}", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
            if (onlyInterest) Text("Capital investido: ${Certs.euro(caps.getValue("Total"))}", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
        }
    }
    Panel(if (onlyInterest) "Juros acumulados estimados" else "Evolução estimada") {
        Chart(if (!onlyInterest) p.lines else p.lines.map { l -> l.copy(points = l.points.map { (d, v) -> d to v - (caps[l.name] ?: 0.0) }) })
    }
    Panel("Por série") {
        p.series.forEachIndexed { i, (n, v) ->
            if (i > 0) HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(Certs.label(n), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(if (onlyInterest) "+${Certs.euro(v - (caps[Certs.label(n)] ?: 0.0))}" else Certs.euro(v), fontWeight = FontWeight.Bold)
            }
            val r = Certs.rules(n)
            Text(if (r == null) "Sem regras conhecidas: mantém o valor atual"
                else if (now + r.spread >= r.cap) "Taxa base no máximo da série (${Certs.rate3(r.cap)}): Euribor acima de ${Certs.rate3(r.cap - r.spread)} não altera o valor"
                else "Taxa base ${Certs.rate3(Certs.baseRate(r, now))} + prémio de permanência",
                color = Muted, fontSize = 13.sp)
        }
    }
    val subs = Certs.subscriptions(s.subs, path, today, until)
    val dmy = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    if (subs.isEmpty()) Text("Para ver o detalhe por subscrição, abra Saldos uma vez: as datas de subscrição vêm do extrato diário.", color = Muted, fontSize = 13.sp)
    else Panel("Por subscrição (${subs.size})") {
        val mixed = subs.map { it.series }.distinct().size > 1
        var open by remember { mutableStateOf<Int?>(null) }
        subs.forEachIndexed { i, x ->
            if (i > 0) HorizontalDivider()
            Column(Modifier.fillMaxWidth().clickable { open = if (open == i) null else i }.padding(vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(x.date.format(dmy), fontWeight = FontWeight.Bold)
                        Text((if (mixed) "${Certs.label(x.series)} · " else "") + "Ano ${x.year} de ${x.years} · ${Certs.rate3(x.rate)}", color = Muted, fontSize = 13.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(if (onlyInterest) "+${Certs.euro(x.end - x.capital)}" else Certs.euro(x.end), fontWeight = FontWeight.Bold)
                        Text("+${Certs.euro(x.end - x.value)}", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
                    }
                }
                val done = java.time.temporal.ChronoUnit.DAYS.between(x.date, today).toFloat() / java.time.temporal.ChronoUnit.DAYS.between(x.date, x.maturity)
                LinearProgressIndicator({ done.coerceIn(0f, 1f) }, Modifier.fillMaxWidth().padding(top = 6.dp))
                if (open == i) Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    @Composable fun line(k: String, v: String) = Row {
                        Text(k, color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text(v, fontSize = 13.sp)
                    }
                    if (onlyInterest) line("Juros até hoje", "+${Certs.euro(x.value - x.capital)}") else line("Valor hoje", Certs.euro(x.value))
                    line("Capital investido", Certs.euro(x.capital))
                    line("Taxa bruta", "${Certs.rate3(x.rate)} (prémio ${Certs.rate3(x.premium)})")
                    x.nextPayment?.let { (d, v) -> line("Próximo juro", "${d.format(dmy)} · +${Certs.euro(v)}") }
                    x.nextPremium?.let { (d, pr) -> line("Prémio ${Certs.rate3(pr)}", "a partir de ${d.format(dmy)}") }
                    line(if (x.maturity.isAfter(until)) "Fim do prazo" else "Reembolso", x.maturity.format(dmy))
                }
            }
        }
        Text("Toque numa subscrição para ver o detalhe.", color = Muted, fontSize = 12.sp)
    }
    Text("Estimativa com a Euribor ${if (useForecast) "prevista" else "constante"}, juros trimestrais líquidos de IRS (28%) capitalizados e prémios de permanência de cada série. " +
        "Os certificados que atingem o fim do prazo mantêm o valor reembolsado. Não é um valor garantido.", color = Muted, fontSize = 12.sp)
}

@Composable
private fun YearCard(y: Certs.YearInterest, title: String, current: Double?) =
    Surface(shape = RoundedCornerShape(24.dp), color = CardBg, shadowElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("$title · ${y.year}", color = Muted, fontSize = 12.sp)
                Text("+${Certs.euro(y.net)}", color = MaterialTheme.colorScheme.primary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("IRS ${Certs.euro(y.tax)}", color = Muted, fontSize = 13.sp)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(Certs.rate3(y.rate), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text("média do ano", color = Muted, fontSize = 12.sp)
                current?.let { Text("taxa atual ${Certs.rate3(it)}", color = Muted, fontSize = 12.sp) }
            }
        }
    }

@Composable
private fun Chip(value: String, label: String) = Surface(shape = RoundedCornerShape(20.dp), color = Color.White.copy(alpha = 0.2f)) {
    // one line, so two chips fit beside the interest text without growing the card
    Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(value, color = Color.White, fontWeight = FontWeight.Bold)
        Text(" $label", color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
    }
}

@Composable
private fun EventRow(e: Certs.Event) {
    val primary = MaterialTheme.colorScheme.primary
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
        Box(Modifier.size(52.dp).background(primary.copy(alpha = 0.12f), CircleShape).border(1.dp, primary, CircleShape), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(e.date.format(DateTimeFormatter.ofPattern("dd/MM")), color = primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                if (e.date.year != LocalDate.now().year) Text("${e.date.year}", color = primary, fontSize = 10.sp, lineHeight = 10.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column { Text(e.title, fontWeight = FontWeight.Bold); Text(e.text, color = Muted, fontSize = 13.sp) }
    }
}

@Composable
private fun SettingsScreen(act: MainActivity) {
    val s = act.state
    Section("Conta")
    NavCard("Dados de acesso", Icons.Default.Edit) { s.open("edit") }
    Section("Notificações", "Funcionalidade experimental")
    Toggle("Alertar movimentos", s.alerts) { act.setAlerts(it) }
    Toggle("Avisar pagamentos de juros e fim do prazo", s.payAlerts) { act.setPayAlerts(it) }
    Section("Geral")
    Toggle("Mostrar imagens", s.showImages) { act.setFlag("images", it) }
    Toggle("Bloqueio biométrico", s.biometric) { act.setFlag("biometric", it) }
    Section("Ajuda")
    NavCard("Como funciona a aplicação", Icons.Default.Warning) { s.open("help") }
    Section("Versão")
    Surface(onClick = { s.about = true }, shape = RoundedCornerShape(16.dp), color = CardBg, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            AppIcon(40.dp); Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) { Text("Aforro", fontWeight = FontWeight.SemiBold); Text(BuildConfig.VERSION_NAME, color = Muted, fontSize = 13.sp) }
            Icon(Icons.Default.Info, "Acerca")
        }
    }
}

private val LocalPin = staticCompositionLocalOf<MutableState<(@Composable () -> Unit)?>> { mutableStateOf(null) }

/** Shows [content] above the scrolling screen, so tabs stay on top while the rest scrolls. */
@Composable
private fun Pinned(content: @Composable () -> Unit) {
    val pin = LocalPin.current
    val latest by rememberUpdatedState(content)
    DisposableEffect(pin) { pin.value = { latest() }; onDispose { pin.value = null } }
}

@Composable
private fun NavCard(label: String, icon: ImageVector, onClick: () -> Unit) =
    Surface(onClick = onClick, shape = RoundedCornerShape(16.dp), color = CardBg, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) { Text(label, Modifier.weight(1f)); Icon(icon, null) }
    }

@Composable
private fun Section(title: String, sub: String? = null) = Column(Modifier.padding(top = 6.dp)) {
    Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp)
    sub?.let { Text(it, color = Muted, fontSize = 12.sp) }
}

@Composable
private fun Toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) =
    Surface(shape = RoundedCornerShape(16.dp), color = CardBg, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.clickable { onChange(!checked) }.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f)); Switch(checked, onChange)
        }
    }

@Composable
private fun EditScreen(act: MainActivity) {
    val s = act.state
    var user by remember { mutableStateOf(s.creds?.user.orEmpty()) }
    var pass by remember { mutableStateOf(s.creds?.pass.orEmpty()) }
    var nif by remember { mutableStateOf(s.creds?.nif.orEmpty()) }
    var remember by remember { mutableStateOf(s.remember || s.creds == null) }
    val nifOk = nif.matches(Regex("\\d{9}"))
    Panel("Acesso AforroNet") {
        OutlinedTextField(user, { user = it.trim() }, label = { Text("Utilizador") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(pass, { pass = it }, label = { Text("Password") }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(nif, { v -> nif = v.filter(Char::isDigit).take(9) }, label = { Text("NIF") }, singleLine = true,
            isError = nif.isNotEmpty() && !nifOk, supportingText = { if (nif.isNotEmpty() && !nifOk) Text("Introduza o NIF (9 dígitos)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
        Row(verticalAlignment = Alignment.CenterVertically) { Text("Lembrar entre utilizações", Modifier.weight(1f)); Switch(remember, { remember = it }) }
        Text("Credenciais ou NIF inválidos podem bloquear o acesso ao site oficial após o número máximo de tentativas.", color = Muted, fontSize = 12.sp)
        val valid = user.isNotEmpty() && pass.isNotEmpty() && nifOk
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ act.saveCreds(Store.Creds(user, pass, nif), remember) }, enabled = valid) { Text("Guardar") }
            Button({ act.saveCreds(Store.Creds(user, pass, nif), remember); act.import() }, enabled = valid) { Text("Importar do Site IGCP") }
        }
    }
    OutlinedButton({ s.open("data") }, Modifier.fillMaxWidth()) { Text("Gerir certificados") }
    var askRemove by remember { mutableStateOf(false) }
    if (s.creds != null || s.updated > 0) OutlinedButton({ askRemove = true }, Modifier.fillMaxWidth(),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Remover conta") }
    if (askRemove) AlertDialog(
        onDismissRequest = { askRemove = false },
        title = { Text("Remover conta?") },
        text = { Text("Apaga os dados de acesso e todos os certificados, extratos e histórico importados desta conta. Os certificados inseridos manualmente mantêm-se.") },
        confirmButton = { TextButton({ askRemove = false; act.removeAccount(); s.screen = "home" }) { Text("Remover", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton({ askRemove = false }) { Text("Cancelar") } },
    )
}

@Composable
private fun HelpScreen() {
    listOf(
        "Importar" to "A importação abre o site AforroNet do IGCP, autentica-se com o seu utilizador, password e os dígitos do NIF pedidos pelo site, e copia a tabela de saldo para o dispositivo. Deixe o processo navegar até ao fim; em caso de erro, repita.",
        "Credenciais" to "São guardadas encriptadas no dispositivo apenas se ativar \"Lembrar entre utilizações\". Credenciais erradas nunca são repetidas automaticamente, para não bloquear o seu acesso ao site.",
        "Alertas" to "Com \"Alertar movimentos\" ativo, a aplicação consulta o site uma vez por dia e notifica quando há alterações de unidades ou juros. Com \"Avisar pagamentos de juros e fim do prazo\" ativo, avisa na véspera de cada pagamento de juros (estimado com a última Euribor) e um mês antes do fim do prazo; não precisa de credenciais.",
        "Inserir manualmente" to "Pode registar certificados à mão (Série, data de subscrição, unidades e valor). Ficam guardados à parte e não são apagados pelas importações.",
        "Agenda" to "Mostra a atualização mensal da taxa, a próxima capitalização trimestral de cada subscrição e o fim do prazo (Série E: 10 anos, Série F: 15 anos).",
        "Simulador" to "Estima o valor futuro com uma Euribor a 3 meses constante (por omissão, a mais recente publicada): a cada trimestre soma os juros líquidos de IRS (28%) com a taxa base e o prémio de permanência de cada série, até à data escolhida ou ao fim do prazo.",
        "Mensagens" to "\"Mensagens AforroNet\" lista as mensagens do site na aplicação, guardadas e atualizadas uma vez por dia. Pode abri-las e apagá-las.",
        "Navegador" to "\"Navegador Aforro\" abre o site oficial já autenticado.",
    ).forEach { (t, d) -> Panel(t) { Text(d) } }
}

// --- dialogs -------------------------------------------------------------------------------------

@Composable
private fun Dialogs(act: MainActivity) {
    val s = act.state
    if (s.confirmImport) AlertDialog(
        onDismissRequest = { s.confirmImport = false },
        title = { Text("Importação de certificados") },
        text = { Text(act.getString(R.string.import_info)) },
        confirmButton = { TextButton({ s.confirmImport = false; act.setFlag("importInfoSeen", true); act.importNow() }) { Text("Sim") } },
        dismissButton = { TextButton({ s.confirmImport = false }) { Text("Não") } },
    )
    if (s.about) AlertDialog(
        onDismissRequest = { s.about = false },
        title = { Text("Acerca da aplicação") },
        text = { Text("Aforro ${BuildConfig.VERSION_NAME}\n\nNavegador alternativo para consultar os seus Certificados de Aforro. Não é uma aplicação oficial do IGCP e não presta qualquer serviço financeiro.\n\nToda a informação fica apenas neste dispositivo; só comunica com o site AforroNet.\n\nSoftware livre, licenciado sob a GNU GPL v3 ou posterior.") },
        confirmButton = { TextButton({ s.about = false }) { Text("OK") } },
    )
    s.editing?.let { idx -> CertDialog(act, idx) }
}

@Composable
private fun CertDialog(act: MainActivity, index: Int) {
    val old = act.state.manual.getOrNull(index)
    var serie by remember { mutableStateOf(old?.get("Série").orEmpty()) }
    var date by remember { mutableStateOf(old?.get("Data Subscrição").orEmpty()) }
    var units by remember { mutableStateOf(old?.get("Unidades").orEmpty()) }
    var value by remember { mutableStateOf(old?.get("Valor Atual").orEmpty()) }
    val dateOk = date.isBlank() || Certs.parseDate(date) != null
    val ok = serie.isNotBlank() && Certs.parseEuro(units) != null && Certs.parseEuro(value) != null && dateOk
    AlertDialog(
        onDismissRequest = { act.state.editing = null },
        title = { Text(if (old == null) "Inserir Certificado" else "Editar Certificado") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(serie, { serie = it }, label = { Text("Série (ex.: E, F)") }, singleLine = true)
                OutlinedTextField(date, { date = it }, label = { Text("Data subscrição (dd/mm/aaaa)") }, singleLine = true, isError = !dateOk)
                OutlinedTextField(units, { units = it }, label = { Text("Unidades") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(value, { value = it }, label = { Text("Valor atual (€)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            }
        },
        confirmButton = {
            TextButton({
                act.saveManualRow(index, mapOf("Série" to serie.trim(), "Data Subscrição" to date.trim(), "Unidades" to units.trim(), "Valor Atual" to value.trim(), Certs.MANUAL to "1"))
                act.state.editing = null
            }, enabled = ok) { Text("Guardar") }
        },
        dismissButton = { TextButton({ act.state.editing = null }) { Text("Cancelar") } },
    )
}

/** Material "trending_up" (not in material-icons-core; the extended set is a large dependency for one icon). */
private val TrendingUp = androidx.compose.ui.graphics.vector.ImageVector.Builder("TrendingUp", 24.dp, 24.dp, 24f, 24f).addPath(
    androidx.compose.ui.graphics.vector.addPathNodes("M16,6l2.29,2.29 -4.88,4.88 -4,-4L2,16.59 3.41,18l6,-6 4,4 6.3,-6.29L22,12V6z"),
    fill = androidx.compose.ui.graphics.SolidColor(Color.Black),
).build()

private val ShowChart = androidx.compose.ui.graphics.vector.ImageVector.Builder("ShowChart", 24.dp, 24.dp, 24f, 24f).addPath(
    androidx.compose.ui.graphics.vector.addPathNodes("M3.5,18.49l6,-6.01 4,4L22,6.92l-1.41,-1.41 -7.09,7.97 -4,-4L2,16.99z"),
    fill = androidx.compose.ui.graphics.SolidColor(Color.Black),
).build()


/** Premiums are whole halves of a point: one decimal is enough (+0,5%). */
private fun rate1(d: Double) = String.format(java.util.Locale.forLanguageTag("pt-PT"), "%.1f%%", d)
