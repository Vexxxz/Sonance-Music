/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package vex.sonance.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.abs
import vex.sonance.app.R
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.StageMechanicalSwitch
import vex.sonance.app.ui.component.StageSettingsScaffold
import vex.sonance.app.ui.component.StageSurfaceRow
import vex.sonance.app.ui.components.ExpressiveBarChart
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.viewmodels.DayUsageData
import vex.sonance.app.viewmodels.ListeningSummaryViewModel
import vex.sonance.app.viewmodels.VibeSummary

private val WEEK_DAYS =
  listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

/** Displays weekly listening totals, dominant vibe insights, bar chart, and daily breakdowns. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListeningSummaryScreen(
  navController: NavController,
  viewModel: ListeningSummaryViewModel = hiltViewModel(),
) {
  val weekTotalMs by viewModel.weekTotalMs.collectAsState()
  val weekDailyData by viewModel.weekDailyData.collectAsState()
  val vibeSummary by viewModel.vibeSummary.collectAsState()
  val weekOffset by viewModel.weekOffset.collectAsState()

  var showDailyBreakdown by remember { mutableStateOf(true) }
  var showDatePicker by remember { mutableStateOf(false) }

  val placeholderDays = remember { WEEK_DAYS.map { DayUsageData(it, 0L, 0L, 0L, 0L, 0L) } }
  val days = weekDailyData.ifEmpty { placeholderDays }
  val weekLabel = if (weekOffset == 0) "This week" else "${weekOffset}w ago"

  if (showDatePicker) {
    SummaryDatePickerDialog(
      weekOffset = weekOffset,
      onConfirmEpoch = { epochMs ->
        viewModel.setWeekFromEpoch(epochMs)
        showDatePicker = false
      },
      onDismiss = { showDatePicker = false },
    )
  }

  StageSettingsScaffold(
    kicker = weekLabel,
    title = "Listening Summary",
    navController = navController,
  ) {
    if (vibeSummary.dominantVibePlayTime > 0 || vibeSummary.dominantVibe == "✨ Diverse") {
      WeeklyVibeCard(
        vibeSummary = vibeSummary,
        modifier = Modifier.fillMaxWidth(),
      )
    }

    WeeklyUsageCard(
      weekTotalMs = weekTotalMs,
      days = days,
      weekOffset = weekOffset,
      weekLabel = weekLabel,
      isCurrentWeek = viewModel.isCurrentWeek(),
      onOpenDatePicker = { showDatePicker = true },
      onPreviousWeek = viewModel::goToPreviousWeek,
      onNextWeek = viewModel::goToNextWeek,
      onDayClick = { timestamp ->
        if (timestamp > 0L) {
          navController.navigate("detailed_listening_history/$timestamp")
        }
      },
    )

    BreakdownToggleCard(
      checked = showDailyBreakdown,
      onToggle = { showDailyBreakdown = it },
    )

    AnimatedVisibility(visible = showDailyBreakdown) {
      DailyBreakdownList(days = days)
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SummaryDatePickerDialog(
  weekOffset: Int,
  onConfirmEpoch: (Long) -> Unit,
  onDismiss: () -> Unit,
) {
  val datePickerState = rememberDatePickerState()
  LaunchedEffect(Unit) {
    val initialMillis =
      LocalDate.now()
        .minusWeeks(weekOffset.toLong())
        .atStartOfDay()
        .toInstant(ZoneOffset.UTC)
        .toEpochMilli()
    datePickerState.selectedDateMillis = initialMillis
  }

  DatePickerDialog(
    onDismissRequest = onDismiss,
    confirmButton = {
      StageActionButton(
        label = "OK",
        onClick = { datePickerState.selectedDateMillis?.let(onConfirmEpoch) ?: onDismiss() },
        tone = StageButtonTone.Primary,
      )
    },
    dismissButton = {
      StageActionButton(
        label = "Cancel",
        onClick = onDismiss,
        tone = StageButtonTone.Ghost,
      )
    },
  ) {
    DatePicker(state = datePickerState, showModeToggle = false)
  }
}

@Composable
private fun WeeklyVibeCard(vibeSummary: VibeSummary, modifier: Modifier = Modifier) {
  val colors = SonanceStageTokens.colors
  Column(
    modifier =
      modifier
        .clip(SonanceStageTokens.shapes.sleeve)
        .background(colors.tray)
        .border(1.dp, colors.accent.copy(alpha = 0.55f), SonanceStageTokens.shapes.sleeve)
        .padding(18.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Text(
      text = "YOUR MUSIC VIBE THIS WEEK",
      style = SonanceStageTokens.type.microTag,
      color = colors.accent,
    )
    Text(
      text = "${vibeSummary.dominantVibe} is your most-played style this week!",
      style = SonanceStageTokens.type.title.copy(fontWeight = FontWeight.SemiBold),
      color = colors.inkPrimary,
    )
    val comparisonText =
      if (vibeSummary.previousVibePlayTime > 0) {
        val direction = if (vibeSummary.percentageChange >= 0) "increased" else "decreased"
        val vibeName =
          vibeSummary.dominantVibe.split(" ").getOrElse(1) { vibeSummary.dominantVibe }
        "Your $vibeName listening $direction by ${abs(vibeSummary.percentageChange)}% compared with last week."
      } else {
        "You discovered this vibe this week!"
      }
    Text(
      text = comparisonText,
      style = SonanceStageTokens.type.caption,
      color = colors.inkSecondary,
    )
  }
}

@Composable
private fun WeeklyUsageCard(
  weekTotalMs: Long,
  days: List<DayUsageData>,
  weekOffset: Int,
  weekLabel: String,
  isCurrentWeek: Boolean,
  onOpenDatePicker: () -> Unit,
  onPreviousWeek: () -> Unit,
  onNextWeek: () -> Unit,
  onDayClick: (Long) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(SonanceStageTokens.shapes.sleeve)
        .background(colors.tray)
        .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.sleeve)
        .padding(18.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.Top,
    ) {
      Column {
        Text(
          text = "TOTAL LISTENED",
          style = SonanceStageTokens.type.microTag,
          color = colors.inkMuted,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = formatSummaryMs(weekTotalMs),
          style =
            SonanceStageTokens.type.stageDisplay.copy(
              fontSize = 22.sp,
              fontFamily = FontFamily.Monospace,
            ),
          color = colors.inkPrimary,
        )
      }
      StageKeyButton(
        onClick = onOpenDatePicker,
        size = 38.dp,
      ) {
        Icon(
          painter = painterResource(id = R.drawable.ic_calendar_month),
          contentDescription = "Select Date",
          modifier = Modifier.size(18.dp),
        )
      }
    }

    Spacer(modifier = Modifier.height(16.dp))

    ExpressiveBarChart(
      days = days,
      todayIndex = if (weekOffset == 0) LocalDate.now().dayOfWeek.value - 1 else -1,
      onDayClick = onDayClick,
      modifier = Modifier.fillMaxWidth(),
    )

    Spacer(modifier = Modifier.height(16.dp))

    WeekNavigationPill(
      weekLabel = weekLabel,
      isCurrentWeek = isCurrentWeek,
      onPreviousWeek = onPreviousWeek,
      onNextWeek = onNextWeek,
    )
  }
}

@Composable
private fun WeekNavigationPill(
  weekLabel: String,
  isCurrentWeek: Boolean,
  onPreviousWeek: () -> Unit,
  onNextWeek: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(SonanceStageTokens.shapes.control)
        .background(colors.sleeve)
        .border(1.dp, colors.border, SonanceStageTokens.shapes.control)
        .padding(vertical = 8.dp, horizontal = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    StageKeyButton(onClick = onPreviousWeek, size = 34.dp) {
      Icon(
        painter = painterResource(id = R.drawable.ic_nav_chevron_left),
        contentDescription = "Previous week",
        modifier = Modifier.size(15.dp),
      )
    }
    Text(
      text = weekLabel,
      style = SonanceStageTokens.type.labelStrong,
      color = colors.inkPrimary,
    )
    StageKeyButton(
      onClick = onNextWeek,
      enabled = !isCurrentWeek,
      size = 34.dp,
    ) {
      Icon(
        painter = painterResource(id = R.drawable.ic_nav_chevron_right),
        contentDescription = "Next week",
        modifier = Modifier.size(15.dp),
      )
    }
  }
}

@Composable
private fun BreakdownToggleCard(checked: Boolean, onToggle: (Boolean) -> Unit) {
  val colors = SonanceStageTokens.colors
  StageSurfaceRow(
    onClick = { onToggle(!checked) },
  ) {
    Text(
      text = "Listening breakdown",
      style = SonanceStageTokens.type.labelStrong,
      color = colors.inkPrimary,
      modifier = Modifier.weight(1f),
    )
    StageMechanicalSwitch(
      checked = checked,
      onCheckedChange = onToggle,
    )
  }
}

@Composable
private fun DailyBreakdownList(days: List<DayUsageData>) {
  val expandedStates = remember(days.size) { days.map { mutableStateOf(false) } }

  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    days.forEachIndexed { index, dayData ->
      val isExpanded = expandedStates[index].value
      val prevExpanded = index > 0 && expandedStates[index - 1].value

      val topRadius by
        animateDpAsState(
          targetValue = if (index == 0 || prevExpanded) 16.dp else 6.dp,
          label = "topRadius_$index",
        )
      val bottomRadius by
        animateDpAsState(
          targetValue = if (isExpanded || index == days.lastIndex) 16.dp else 6.dp,
          label = "bottomRadius_$index",
        )
      val cardShape =
        RoundedCornerShape(
          topStart = topRadius,
          topEnd = topRadius,
          bottomStart = bottomRadius,
          bottomEnd = bottomRadius,
        )

      DayBreakdownCard(
        dayData = dayData,
        isExpanded = isExpanded,
        shape = cardShape,
        onToggle = { expandedStates[index].value = !expandedStates[index].value },
      )
    }
  }
}

@Composable
private fun DayBreakdownCard(
  dayData: DayUsageData,
  isExpanded: Boolean,
  shape: RoundedCornerShape,
  onToggle: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(shape)
        .background(colors.sleeve)
        .border(1.dp, if (isExpanded) colors.borderStrong else colors.border, shape),
  ) {
    StageSurfaceRow(
      onClick = onToggle,
      shape = shape,
    ) {
      Text(
        text = dayData.dayName,
        style = SonanceStageTokens.type.labelStrong,
        color = colors.inkPrimary,
        modifier = Modifier.weight(1f),
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = formatSummaryMs(dayData.totalMs),
          style = SonanceStageTokens.type.numericTabular,
          color = colors.accent,
        )
        Icon(
          painter =
            painterResource(
              id = if (isExpanded) R.drawable.expand_less else R.drawable.expand_more
            ),
          contentDescription = null,
          modifier = Modifier.size(18.dp),
          tint = colors.inkSecondary,
        )
      }
    }

    AnimatedVisibility(
      visible = isExpanded,
      enter = expandVertically() + fadeIn(),
      exit = shrinkVertically() + fadeOut(),
    ) {
      val breakdownItems =
        listOf(
          "Songs" to formatSummaryMs(dayData.songsMs),
          "Artists" to formatSummaryMs(dayData.artistsMs),
          "Albums" to formatSummaryMs(dayData.albumsMs),
        )
      Column(
        modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        breakdownItems.forEach { (label, value) ->
          BreakdownMetricRow(label = label, value = value)
        }
      }
    }
  }
}

@Composable
private fun BreakdownMetricRow(label: String, value: String) {
  val colors = SonanceStageTokens.colors
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(SonanceStageTokens.shapes.control)
        .background(colors.tray)
        .border(1.dp, colors.border, SonanceStageTokens.shapes.control)
        .padding(horizontal = 14.dp, vertical = 10.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = SonanceStageTokens.type.caption,
      color = colors.inkSecondary,
    )
    Text(
      text = value,
      style = SonanceStageTokens.type.numericTabular,
      color = colors.inkPrimary,
    )
  }
}

private fun formatSummaryMs(ms: Long): String {
  val totalMinutes = ms / 60_000
  val hours = totalMinutes / 60
  val minutes = totalMinutes % 60
  return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
}
