package com.bapanghosh.horizonplanner

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bapanghosh.horizonplanner.ui.PopupRoot
import com.bapanghosh.horizonplanner.ui.PopupStart
import java.time.LocalDate

/** A see-through window that shows only the half-screen sheet, over the home screen or any app. */
class PopupActivity : ComponentActivity() {
    private var start by mutableStateOf(PopupStart("day", LocalDate.now(), null))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        start = read(intent)
        setContent {
            PopupRoot(
                start = start,
                onClose = { finish() },
                onOpenApp = {
                    startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
                    finish()
                },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        start = read(intent)
    }

    private fun read(i: Intent?): PopupStart {
        if (i?.action == Intent.ACTION_SEND) {
            val text = i.getStringExtra(Intent.EXTRA_TEXT)?.trim()?.take(500)
            return PopupStart("add", LocalDate.now(), text)
        }
        val uri = i?.data
        val mode = uri?.host ?: "day"
        val day = uri?.lastPathSegment?.toLongOrNull()?.let { LocalDate.ofEpochDay(it) } ?: LocalDate.now()
        return PopupStart(mode, day, null)
    }

    companion object {
        fun intent(context: Context, mode: String, day: Long): Intent =
            Intent(context, PopupActivity::class.java)
                .setData(Uri.parse("horizon://$mode/$day"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
