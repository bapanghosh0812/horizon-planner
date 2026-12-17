@file:OptIn(ExperimentalMaterial3Api::class)

package com.bapanghosh.horizonplanner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bapanghosh.horizonplanner.R
import com.bapanghosh.horizonplanner.ai.AiClient
import com.bapanghosh.horizonplanner.data.Task
import com.bapanghosh.horizonplanner.domain.Horizon
import com.bapanghosh.horizonplanner.domain.Planner
import java.time.LocalDateTime

/** "Plan my day": Claude's advice when the AI server is set up, and always an order that works offline. */
@Composable
fun PlanSheet(tasks: List<Task>, horizon: Horizon, now: LocalDateTime, aiOn: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val steps = remember(tasks, now) { Planner.steps(tasks, now) { Fmt.time(context, it) } }
    val useAi = AiClient.enabled && aiOn && steps.isNotEmpty()
    var advice by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(useAi) {
        if (useAi) {
            busy = true
            runCatching { AiClient.plan(context, tasks, now, horizon) }
                .onSuccess { advice = it }
                .onFailure { failed = it.message ?: "AI is not reachable right now." }
            busy = false
        }
    }
    val title = when (horizon) {
        Horizon.TODAY -> "Plan for today"
        Horizon.MONTH -> "Plan for this month"
        Horizon.YEAR -> "Plan for this year"
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_sparkle), null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(12.dp))
            val text = advice
            when {
                steps.isEmpty() -> Text("Nothing is open here. Add a few tasks and a plan shows up.", style = MaterialTheme.typography.bodyLarge)
                busy -> {
                    Text("Claude is planning…", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                text != null -> Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Text(text, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge)
                }
                failed != null -> Text("$failed Here is a quick plan instead.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (steps.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text("Suggested order", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                steps.forEachIndexed { i, step ->
                    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) { Text("${i + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer) }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(step.task.title, style = MaterialTheme.typography.bodyLarge)
                            Text(step.why, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
