package com.probablyworks.Akvo.ui.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.probablyworks.Akvo.R
import java.text.NumberFormat
import java.time.Duration
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun formattedAmountMl(amountMl: Number): String {
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    val amount = formatter.format(amountMl)
    return stringResource(R.string.formatted_amount_ml, amount)
}

@Composable
fun formattedPercent(fraction: Float): String {
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale) {
        NumberFormat.getPercentInstance(locale).apply { maximumFractionDigits = 0 }
    }
    return formatter.format(fraction.toDouble())
}

@Composable
fun formattedTime(time: LocalTime): String {
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale) {
        DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)
    }
    return time.format(formatter)
}

@Composable
fun formattedInterval(interval: Duration): String {
    val totalMinutes = interval.toMinutes()
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours > 0 && minutes > 0 -> stringResource(R.string.interval_hours_minutes, hours, minutes)
        hours > 0 -> stringResource(R.string.interval_hours, hours)
        totalMinutes == 0L -> stringResource(R.string.interval_less_than_minute)
        else -> stringResource(R.string.interval_minutes, totalMinutes)
    }
}
