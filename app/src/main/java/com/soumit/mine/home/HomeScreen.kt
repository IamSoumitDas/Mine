package com.soumit.mine.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.soumit.mine.sync.RecurringEventEntity
import com.soumit.mine.ui.theme.MineTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    events: List<RecurringEventEntity> = emptyList(),
    onSettingsClick: () -> Unit = {},
    onCreateClick: () -> Unit = {},
    onMarkDone: (RecurringEventEntity) -> Unit = {}
) {
    val todayCal = remember { Calendar.getInstance() }
    val todayKey = remember {
        todayCal.get(Calendar.YEAR) * 1000 + todayCal.get(Calendar.DAY_OF_YEAR)
    }
    var selectedDay by remember { mutableIntStateOf(todayKey) }
    val todayEvents = remember(events, todayKey) {
        events.filter { it.isDueOrOverdueToday(todayCal) }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Mine",
                        style = MaterialTheme.typography.headlineSmall
                    )
                },
                actions = {
                    IconButton(onClick = onSettingsClick) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Settings"
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateClick,
                icon = {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null
                    )
                },
                text = { Text("Create") },
                shape = MaterialTheme.shapes.large
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "calendar") {
                MonthCalendarCard(
                    todayCal = todayCal,
                    selectedDay = selectedDay,
                    events = events,
                    onDaySelected = { selectedDay = it }
                )
            }

            if (todayEvents.isEmpty()) {
                item(key = "empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp, horizontal = 16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier
                                    .padding(18.dp)
                                    .fillMaxSize()
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "All caught up for today",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tap Create to add a new recurring event",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                items(items = todayEvents, key = { it.id }) { event ->
                    RecurringEventCard(
                        event = event,
                        onMarkDone = { onMarkDone(event) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthCalendarCard(
    todayCal: Calendar,
    selectedDay: Int,
    events: List<RecurringEventEntity>,
    onDaySelected: (Int) -> Unit
) {
    val currentMonth = todayCal.get(Calendar.MONTH)
    val currentYear = todayCal.get(Calendar.YEAR)
    val todayDayOfYear = todayCal.get(Calendar.DAY_OF_YEAR)
    val monthTitle = remember(todayCal.timeInMillis) {
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(todayCal.time)
    }

    // Start on this week's Sunday and fill 5 weeks (35 days), rolling into next month
    val days = remember(currentYear, todayDayOfYear) {
        val startOfWeek = (todayCal.clone() as Calendar).apply {
            set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
        }
        List(35) { offset ->
            (startOfWeek.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, offset)
            }
        }
    }

    val eventDayKeys = remember(events, days) {
        computeEventDayKeys(events, days)
    }

    val dayHeaders = remember { listOf("S", "M", "T", "W", "T", "F", "S") }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = monthTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Today",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                dayHeaders.forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            days.chunked(7).forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    week.forEach { cellCal ->
                        val dayOfMonth = cellCal.get(Calendar.DAY_OF_MONTH)
                        val isCurrentMonth = cellCal.get(Calendar.MONTH) == currentMonth &&
                            cellCal.get(Calendar.YEAR) == currentYear
                        val isToday = cellCal.get(Calendar.YEAR) == currentYear &&
                            cellCal.get(Calendar.DAY_OF_YEAR) == todayDayOfYear
                        val cellKey = cellCal.get(Calendar.YEAR) * 1000 +
                            cellCal.get(Calendar.DAY_OF_YEAR)
                        val isSelected = cellKey == selectedDay

                        val bgColor = when {
                            isToday -> MaterialTheme.colorScheme.primary
                            isSelected -> MaterialTheme.colorScheme.secondaryContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                        }
                        val contentColor = when {
                            isToday -> MaterialTheme.colorScheme.onPrimary
                            isSelected -> MaterialTheme.colorScheme.onSecondaryContainer
                            isCurrentMonth -> MaterialTheme.colorScheme.onSurface
                            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        }

                        val hasEvent = cellKey in eventDayKeys

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = bgColor,
                                modifier = Modifier
                                    .fillMaxSize(0.86f)
                                    .clip(CircleShape)
                                    .clickable { onDaySelected(cellKey) }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = dayOfMonth.toString(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isToday || isSelected) {
                                            FontWeight.SemiBold
                                        } else {
                                            FontWeight.Normal
                                        },
                                        color = contentColor
                                    )
                                    if (hasEvent) {
                                        Surface(
                                            shape = CircleShape,
                                            color = if (isToday) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            },
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(bottom = 5.dp)
                                                .size(5.dp)
                                        ) {}
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun computeEventDayKeys(
    events: List<RecurringEventEntity>,
    days: List<Calendar>
): Set<Int> {
    if (events.isEmpty() || days.isEmpty()) return emptySet()

    val rangeStart = (days.first().clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val rangeEnd = (days.last().clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }.timeInMillis

    val result = mutableSetOf<Int>()
    for (event in events) {
        val cal = Calendar.getInstance().apply { timeInMillis = event.createdAtMillis }
        val step = event.intervalValue.coerceAtLeast(1)
        val unit = event.repeatUnit()
        val field = when (unit) {
            com.soumit.mine.sync.RepeatUnit.HOUR -> Calendar.HOUR_OF_DAY
            com.soumit.mine.sync.RepeatUnit.DAY -> Calendar.DAY_OF_YEAR
            com.soumit.mine.sync.RepeatUnit.WEEK -> Calendar.WEEK_OF_YEAR
            com.soumit.mine.sync.RepeatUnit.MONTH -> Calendar.MONTH
            com.soumit.mine.sync.RepeatUnit.YEAR -> Calendar.YEAR
        }
        var guard = 0
        while (cal.timeInMillis <= rangeEnd && guard < 2_000) {
            if (cal.timeInMillis >= rangeStart) {
                result.add(cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR))
            }
            cal.add(field, step)
            guard++
        }
    }
    return result
}

@Composable
private fun RecurringEventCard(
    event: RecurringEventEntity,
    onMarkDone: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Repeat,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(11.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = event.name,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = event.formatNextOccurrence(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = event.formatInterval(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onMarkDone) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = "Mark done",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

private fun RecurringEventEntity.isDueOrOverdueToday(todayCal: Calendar): Boolean {
    val endOfToday = (todayCal.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }.timeInMillis

    val lastDone = lastCompletedAtMillis
    val nextDue = Calendar.getInstance().apply { timeInMillis = createdAtMillis }
    val step = intervalValue.coerceAtLeast(1)
    val field = when (repeatUnit()) {
        com.soumit.mine.sync.RepeatUnit.HOUR -> Calendar.HOUR_OF_DAY
        com.soumit.mine.sync.RepeatUnit.DAY -> Calendar.DAY_OF_YEAR
        com.soumit.mine.sync.RepeatUnit.WEEK -> Calendar.WEEK_OF_YEAR
        com.soumit.mine.sync.RepeatUnit.MONTH -> Calendar.MONTH
        com.soumit.mine.sync.RepeatUnit.YEAR -> Calendar.YEAR
    }

    if (lastDone != null) {
        var guard = 0
        while (nextDue.timeInMillis <= lastDone && guard < 10_000) {
            nextDue.add(field, step)
            guard++
        }
    }

    return nextDue.timeInMillis <= endOfToday
}

@Preview(name = "Home Screen - Light", showBackground = true)
@Composable
fun HomeScreenLightPreview() {
    MineTheme(darkTheme = false) {
        HomeScreen(
            events = listOf(
                RecurringEventEntity(
                    id = "1",
                    uid = "demo",
                    name = "Morning workout",
                    intervalValue = 1,
                    intervalUnit = "DAY",
                    createdAtMillis = 0L,
                    updatedAtMillis = 0L
                ),
                RecurringEventEntity(
                    id = "2",
                    uid = "demo",
                    name = "Water plants",
                    intervalValue = 3,
                    intervalUnit = "DAY",
                    createdAtMillis = 0L,
                    updatedAtMillis = 0L
                )
            )
        )
    }
}

@Preview(name = "Home Screen - Dark", showBackground = true)
@Composable
fun HomeScreenDarkPreview() {
    MineTheme(darkTheme = true) {
        HomeScreen()
    }
}
