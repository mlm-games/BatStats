package app.batstats.ui.screens

import android.os.BatteryManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Battery0Bar
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.OfflineBolt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Battery0Bar
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.ElectricBolt
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SettingsPower
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FlexibleBottomAppBar
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.batstats.R
import app.batstats.battery.data.BatteryRepository
import app.batstats.battery.data.db.ChargeSession
import app.batstats.battery.data.db.SessionType
import app.batstats.battery.util.TimeEstimator
import app.batstats.viewmodel.DashboardViewModel
import app.batstats.viewmodel.SettingsViewModel
import org.koin.androidx.compose.koinViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class HomeAction(
    val icon: ImageVector,
    val labelRes: Int,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeActionButton(action: HomeAction) {
    val label = stringResource(action.labelRes)
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState()
    ) {
        IconButton(onClick = action.onClick) {
            Icon(action.icon, label)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onOpenHistory: () -> Unit,
    onOpenAlarms: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenData: () -> Unit,
    onOpenDetailedStats: () -> Unit,
    onOpenDrainStats: () -> Unit,
    vm: DashboardViewModel = koinViewModel(),
    settingsVm: SettingsViewModel = koinViewModel()
) {
    val rt by vm.realtime.collectAsStateWithLifecycle()
    val session by vm.activeSession.collectAsStateWithLifecycle()
    val isMonitoring by vm.isMonitoring.collectAsStateWithLifecycle()
    val settings by settingsVm.settings.collectAsStateWithLifecycle()

    val homeActions = remember(onOpenHistory, onOpenData, onOpenDrainStats, onOpenDetailedStats, onOpenSettings) {
        listOf(
            HomeAction(Icons.Outlined.History, R.string.history, onOpenHistory),
            HomeAction(Icons.Outlined.CloudDownload, R.string.data, onOpenData),
            HomeAction(Icons.AutoMirrored.Outlined.ShowChart, R.string.drain_statistics, onOpenDrainStats),
            HomeAction(Icons.Outlined.Analytics, R.string.detailed_stats, onOpenDetailedStats),
            HomeAction(Icons.Outlined.Settings, R.string.settings, onOpenSettings)
        )
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    val currentLocale = LocalConfiguration.current.locales[0]
    val timeFormatter = remember(currentLocale) {
        DateTimeFormatter.ofPattern("HH:mm:ss", currentLocale)
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = {
                    Column {
                        Text(
                            stringResource(R.string.batstats),
                            style = MaterialTheme.typography.headlineMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            autoSize = TextAutoSize.StepBased(
                                minFontSize = 12.sp,
                                maxFontSize = MaterialTheme.typography.headlineMedium.fontSize
                            )
                        )
                        AnimatedVisibility(visible = rt.sample != null) {
                            val ts = rt.sample?.timestamp ?: System.currentTimeMillis()
                            val formatted = remember(ts) {
                                Instant.ofEpochMilli(ts)
                                    .atZone(ZoneId.systemDefault())
                                    .format(timeFormatter)
                            }
                            Text(
                                stringResource(R.string.updated, formatted),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    if (!settings.bottomActionButtons) {
                        homeActions.forEach { HomeActionButton(it) }
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        bottomBar = {
            if (settings.bottomActionButtons) {
                FlexibleBottomAppBar(
                    contentPadding = PaddingValues(horizontal = 0.dp),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    homeActions.forEach { HomeActionButton(it) }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.surface
    ) { pv ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = pv,
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            item { HeroBatteryCard(rt, session) }
            item {
                ControlCenter(
                    session = session,
                    isMonitoring = isMonitoring,
                    onToggleMonitor = { vm.toggleMonitoring() },
                    onStartSession = { vm.startManualSession(it) },
                    onEndSession = { vm.endSession() }
                )
            }
            item { StatsGrid(rt) }
            item { LiveChartCard(vm) }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun HeroBatteryCard(
    rt: BatteryRepository.Realtime,
    session: ChargeSession?
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                .compositeOver(MaterialTheme.colorScheme.surface)
        ),
        shape = RoundedCornerShape(24.dp)
    ) {
        val infinite = rememberInfiniteTransition(label = "hero_gradient")
        val animatedOffset by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(animation = tween(10_000, easing = LinearEasing)),
            label = "gradient_offset"
        )

        val primary = MaterialTheme.colorScheme.primary

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .drawWithCache {
                    onDrawBehind {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(primary.copy(alpha = 0.1f), Color.Transparent),
                                center = Offset(
                                    size.width * (0.3f + animatedOffset * 0.4f),
                                    size.height * 0.5f
                                ),
                                radius = size.width * 0.8f
                            )
                        )
                    }
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                CircularBatteryIndicator(
                    level = rt.level,
                    isCharging = rt.plugged != 0,
                    current = rt.currentMa,
                    // The sign of the current differs between vendors, so prefer the status
                    isCurrentIncoming = when (rt.sample?.status) {
                        BatteryManager.BATTERY_STATUS_CHARGING -> true
                        BatteryManager.BATTERY_STATUS_DISCHARGING -> false
                        else -> rt.currentMa > 0
                    },
                    modifier = Modifier.size(180.dp)
                )

                Spacer(Modifier.height(14.dp))

                val eta = TimeEstimator.etaString(LocalContext.current, rt.sample)
                AnimatedContent(
                    targetState = eta,
                    transitionSpec = {
                        fadeIn() + slideInVertically() togetherWith fadeOut() + slideOutVertically()
                    },
                    label = "eta"
                ) { value ->
                    if (value != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                        ) {
                            Text(
                                text = value,
                                modifier = Modifier
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                    .widthIn(max = 260.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CircularBatteryIndicator(
    level: Int?,
    isCharging: Boolean,
    current: Int,
    isCurrentIncoming: Boolean,
    modifier: Modifier = Modifier
) {
    val progress by animateFloatAsState(
        targetValue = (level ?: 0) / 100f,
        animationSpec = tween(1000, easing = FastOutSlowInEasing),
        label = "battery_progress"
    )
    val colors = MaterialTheme.colorScheme
    val stateDesc = when {
        level == null && isCharging -> stringResource(R.string.battery_state_level_unknown_charging)
        level == null -> stringResource(R.string.battery_state_level_unknown_discharging)
        isCharging -> stringResource(R.string.battery_state_charging, level)
        else -> stringResource(R.string.battery_state_discharging, level)
    }

    Box(
        modifier = modifier.semantics {
            progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f, 0)
            stateDescription = stateDesc
        },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 16.dp.toPx()
            val radius = (size.minDimension - strokeWidth) / 2
            val center = size.center

            drawCircle(
                color = colors.surfaceVariant,
                radius = radius,
                center = center,
                style = Stroke(strokeWidth, cap = StrokeCap.Round)
            )

            val sweepAngle = progress * 360f
            val arcColors = when {
                isCharging -> listOf(colors.primary, colors.tertiary)
                level == null -> listOf(colors.outline, colors.outlineVariant)
                level < 20 -> listOf(colors.error, colors.errorContainer)
                else -> listOf(colors.primary, colors.primaryContainer)
            }
            drawArc(
                brush = Brush.sweepGradient(arcColors, center = center),
                startAngle = -90f,
                sweepAngle = sweepAngle,
                useCenter = false,
                style = Stroke(strokeWidth, cap = StrokeCap.Round),
                size = Size(radius * 2, radius * 2),
                topLeft = Offset(center.x - radius, center.y - radius)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = level?.toString() ?: "--",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold
            )
            val statusText = stringResource(
                when {
                    isCharging && level != null && level >= 100 -> R.string.full
                    isCharging -> R.string.charging
                    else -> R.string.discharging
                }
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            AnimatedVisibility(visible = current != 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Icon(
                        imageVector = if (isCurrentIncoming) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (isCurrentIncoming) colors.primary else colors.error
                    )
                    Text(
                        text = stringResource(R.string.current_ma, kotlin.math.abs(current).toString()),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        if (isCharging) {
            val infinite = rememberInfiniteTransition(label = "charging_pulse")
            val animatedAlpha by infinite.animateFloat(
                initialValue = 0.3f,
                targetValue = 0.7f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1000),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "charging_alpha"
            )

            Icon(
                imageVector = Icons.Default.OfflineBolt,
                contentDescription = stringResource(R.string.charging),
                modifier = Modifier
                    .size(32.dp)
                    .align(Alignment.TopEnd)
                    .alpha(animatedAlpha),
                tint = colors.primary
            )
        }
    }
}

@Composable
private fun ControlCenter(
    session: ChargeSession?,
    isMonitoring: Boolean,
    onToggleMonitor: () -> Unit,
    onStartSession: (SessionType) -> Unit,
    onEndSession: () -> Unit,
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(stringResource(R.string.monitoring), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(if (isMonitoring) R.string.running_foreground else R.string.stopped),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isMonitoring) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val busy = remember { mutableStateOf(false) }
                FilledTonalButton(
                    enabled = !busy.value,
                    onClick = { onToggleMonitor() },
                    colors = if (isMonitoring)
                        ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                    else
                        ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Icon(
                        if (isMonitoring) Icons.Default.Stop else Icons.Default.PlayArrow,
                        null,
                        Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(if (isMonitoring) R.string.stop else R.string.start))
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 12.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(R.string.session_tracking),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (session == null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssistChip(
                                onClick = { onStartSession(SessionType.CHARGE) },
                                label = { Text(stringResource(R.string.charge)) },
                                leadingIcon = {
                                    Icon(Icons.Default.BatteryChargingFull, null, Modifier.size(16.dp))
                                }
                            )
                            AssistChip(
                                onClick = { onStartSession(SessionType.DISCHARGE) },
                                label = { Text(stringResource(R.string.discharge)) },
                                leadingIcon = {
                                    Icon(Icons.Default.Battery0Bar, null, Modifier.size(16.dp))
                                }
                            )
                        }
                    } else {
                        TextButton(onClick = onEndSession) {
                            Icon(Icons.Default.CheckCircle, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.end))
                        }
                    }
                }

                if (session != null) {
                    val shortLocale = LocalConfiguration.current.locales[0]
                    val shortTime = remember(shortLocale) {
                        DateTimeFormatter.ofPattern("HH:mm", shortLocale)
                    }
                    val startedAt = remember(session.startTime) {
                        Instant.ofEpochMilli(session.startTime)
                            .atZone(ZoneId.systemDefault())
                            .format(shortTime)
                    }

                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(
                            R.string.session_active,
                            stringResource(
                                when (session.type) {
                                    SessionType.CHARGE -> R.string.charge
                                    SessionType.DISCHARGE -> R.string.discharge
                                }
                            ),
                            startedAt
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun StatsGrid(rt: BatteryRepository.Realtime) {
    val locale = remember { Locale.getDefault() }
    val stats = listOf(
        Triple(Icons.Outlined.ElectricBolt, stringResource(R.string.voltage), "${rt.voltageMv} mV"),
        Triple(Icons.Outlined.SettingsPower, stringResource(R.string.power), String.format(locale, "%.1f mW", rt.powerMw)),
        Triple(Icons.Outlined.Thermostat, stringResource(R.string.temperature), String.format(locale, "%.1f°C", rt.temperatureC)),
        Triple(Icons.Outlined.Battery0Bar, stringResource(R.string.health), getHealthString(rt.sample?.health))
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        stats.chunked(2).forEach { chunk ->
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                chunk.forEach { (icon, label, value) ->
                    StatCard(
                        icon = icon,
                        label = label,
                        value = value,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun StatCard(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                .compositeOver(MaterialTheme.colorScheme.surface)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    modifier = Modifier
                        .padding(8.dp)
                        .fillMaxSize(),
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(Modifier.width(12.dp))

            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun LiveChartCard(vm: DashboardViewModel) {
    val samples by vm.recentSamples.collectAsState(initial = emptyList())
    val live by vm.liveCurrent.collectAsState(initial = emptyList())

    val chartValues: List<Float> =
        if (samples.isNotEmpty()) samples.map { (it.currentNowUa ?: 0L).toFloat() / 1000f }
        else live

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.current_recent),
                    style = MaterialTheme.typography.titleMedium
                )

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            stringResource(R.string.live),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            AnimatedLineChart(
                values = chartValues,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
            )
        }
    }
}

@Composable
private fun AnimatedLineChart(
    values: List<Float>,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer

    Canvas(
        modifier = modifier.drawWithCache {
            if (values.isEmpty()) {
                onDrawBehind { }
            } else {
                val count = values.size
                val min = values.minOrNull() ?: 0f
                val max = values.maxOrNull() ?: 1f
                val hasRange = kotlin.math.abs(max - min) > 1e-6f
                val range = if (hasRange) (max - min) else 1f
                val stepX = if (count > 1) size.width / (count - 1) else 0f

                fun mapY(v: Float): Float =
                    if (hasRange) size.height - ((v - min) / range) * size.height
                    else size.height * 0.5f

                val fillPath = Path().apply {
                    values.forEachIndexed { i, v ->
                        val x = if (count > 1) i * stepX else size.width * 0.5f
                        val y = mapY(v)
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }

                val strokeGradient = Brush.horizontalGradient(listOf(primary, primaryContainer))
                val fillGradient = Brush.verticalGradient(
                    colors = listOf(primaryContainer.copy(alpha = 0.35f), Color.Transparent)
                )

                onDrawBehind {
                    if (count >= 2) drawPath(fillPath, brush = fillGradient)

                    var prev: Offset? = null
                    values.forEachIndexed { i, v ->
                        val x = if (count > 1) i * stepX else size.width * 0.5f
                        val p = Offset(x, mapY(v))

                        prev?.let { pr ->
                            drawLine(
                                brush = strokeGradient,
                                start = pr,
                                end = p,
                                strokeWidth = 3.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        } ?: if (count == 1) {
                            drawCircle(color = primary, radius = 4.dp.toPx(), center = p)
                            drawCircle(color = primary.copy(alpha = 0.3f), radius = 8.dp.toPx(), center = p)
                        } else {

                        }

                        if (i == values.lastIndex && count > 1) {
                            drawCircle(color = primary, radius = 4.dp.toPx(), center = p)
                            drawCircle(color = primary.copy(alpha = 0.3f), radius = 8.dp.toPx(), center = p)
                        }
                        prev = p
                    }
                }
            }
        }
    ) { }
}

@Composable
private fun getHealthString(health: Int?): String = stringResource(
    when (health) {
        2 -> R.string.health_good
        3 -> R.string.health_overheat
        4 -> R.string.health_dead
        5 -> R.string.health_over_voltage
        6 -> R.string.health_failed
        7 -> R.string.health_cold
        else -> R.string.unknown
    }
)
