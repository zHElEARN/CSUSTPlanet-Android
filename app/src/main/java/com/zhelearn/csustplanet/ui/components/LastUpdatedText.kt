package com.zhelearn.csustplanet.ui.components

import android.icu.text.RelativeDateTimeFormatter
import android.icu.text.RelativeDateTimeFormatter.Direction
import android.icu.text.RelativeDateTimeFormatter.RelativeUnit
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.zhelearn.csustplanet.R
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

/** Displays elapsed time and keeps it current while the caller is visible. */
@Composable
internal fun LastUpdatedText(
    updatedAtMillis: Long,
    modifier: Modifier = Modifier,
    prefix: String = stringResource(R.string.last_updated_prefix),
    style: TextStyle = MaterialTheme.typography.labelSmall,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val owner = LocalLifecycleOwner.current
    val now by produceState(initialValue = System.currentTimeMillis(), updatedAtMillis, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = System.currentTimeMillis()
                val elapsed = (value - updatedAtMillis).coerceAtLeast(0)
                val interval = if (elapsed < 60_000) 1_000L else 60_000L
                delay((interval - elapsed % interval).milliseconds)
            }
        }
    }
    val seconds = ((now - updatedAtMillis).coerceAtLeast(0) / 1_000)
    val (count, unit) = when {
        seconds < 60 -> seconds to RelativeUnit.SECONDS
        seconds < 3_600 -> seconds / 60 to RelativeUnit.MINUTES
        seconds < 86_400 -> seconds / 3_600 to RelativeUnit.HOURS
        seconds < 604_800 -> seconds / 86_400 to RelativeUnit.DAYS
        seconds < 2_592_000 -> seconds / 604_800 to RelativeUnit.WEEKS
        seconds < 31_536_000 -> seconds / 2_592_000 to RelativeUnit.MONTHS
        else -> seconds / 31_536_000 to RelativeUnit.YEARS
    }
    val locale = LocalConfiguration.current.locales[0] ?: Locale.ROOT
    val relative = RelativeDateTimeFormatter.getInstance(locale).format(count.toDouble(), Direction.LAST, unit)
    Text(text = prefix + relative, modifier = modifier, style = style, color = color)
}
