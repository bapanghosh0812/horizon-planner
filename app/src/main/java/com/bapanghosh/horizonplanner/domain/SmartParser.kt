package com.bapanghosh.horizonplanner.domain

import com.bapanghosh.horizonplanner.data.Repeat
import com.bapanghosh.horizonplanner.data.Scope
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.util.Locale

data class Parsed(
    val title: String,
    val date: LocalDate,
    val minute: Int?,
    val scope: Scope,
    val important: Boolean = false,
    val repeat: Repeat = Repeat.NONE,
    val hasDate: Boolean = false,
    val hasTime: Boolean = false,
)

/**
 * Reads dates, times, goals, repeats and urgency out of a note written in English, Hinglish or Hindi.
 * Works offline and costs nothing: "gym kal 6 baje", "is mahine passport renew", "bill pay urgent 28 dec".
 */
object SmartParser {
    private const val S = "(?<![\\p{L}\\p{N}\\p{M}])"
    private const val E = "(?![\\p{L}\\p{N}\\p{M}])"
    private const val TAIL = "(?:\\s+(?:mein|me|main|tak|ke\\s+andar|end))?"

    private val MONTHS: Map<String, Int> = linkedMapOf(
        "january" to 1, "february" to 2, "march" to 3, "april" to 4, "may" to 5, "june" to 6, "july" to 7,
        "august" to 8, "september" to 9, "october" to 10, "november" to 11, "december" to 12,
        "sept" to 9, "jan" to 1, "feb" to 2, "mar" to 3, "apr" to 4, "jun" to 6, "jul" to 7, "aug" to 8,
        "sep" to 9, "oct" to 10, "nov" to 11, "dec" to 12,
        "जनवरी" to 1, "फरवरी" to 2, "मार्च" to 3, "अप्रैल" to 4, "मई" to 5, "जून" to 6, "जुलाई" to 7,
        "अगस्त" to 8, "सितंबर" to 9, "अक्टूबर" to 10, "नवंबर" to 11, "दिसंबर" to 12,
    )
    /** Month names that can stand alone without being an ordinary word ("may", "mar" need a cue). */
    private val LONE_MONTHS = MONTHS.keys.filter { it.length > 4 }

    private val WEEKDAYS: Map<String, Int> = linkedMapOf(
        "monday" to 1, "somvar" to 1, "somwar" to 1, "सोमवार" to 1,
        "tuesday" to 2, "mangalvar" to 2, "mangalwar" to 2, "मंगलवार" to 2,
        "wednesday" to 3, "budhvar" to 3, "budhwar" to 3, "बुधवार" to 3,
        "thursday" to 4, "guruvar" to 4, "guruwar" to 4, "veervar" to 4, "गुरुवार" to 4,
        "friday" to 5, "shukravar" to 5, "shukrawar" to 5, "शुक्रवार" to 5,
        "saturday" to 6, "shanivar" to 6, "shaniwar" to 6, "शनिवार" to 6,
        "sunday" to 7, "ravivar" to 7, "raviwar" to 7, "itwar" to 7, "रविवार" to 7,
    )
    private val SHORT_WEEKDAYS: Map<String, Int> = linkedMapOf(
        "mon" to 1, "tue" to 2, "tues" to 2, "wed" to 3, "thu" to 4, "thur" to 4, "thurs" to 4,
        "fri" to 5, "sat" to 6, "sun" to 7,
    )

    /** The default hour of a part of the day. */
    private val DAYPART: Map<String, Int> = linkedMapOf(
        "subah" to 9, "savere" to 9, "morning" to 9, "सुबह" to 9,
        "dopahar" to 14, "dophar" to 14, "afternoon" to 14, "दोपहर" to 14, "noon" to 12,
        "shaam" to 18, "sham" to 18, "evening" to 18, "शाम" to 18,
        "raat" to 21, "rat" to 21, "night" to 21, "tonight" to 21, "रात" to 21,
    )

    private val FILLERS = setOf(
        "ko", "ka", "ki", "ke", "pe", "par", "per", "on", "at", "by", "in", "mein", "me", "main", "tak", "se",
        "for", "to", "the", "baje", "and", "aur", "of", "is", "this", "next", "every", "har", "@", "-",
        "को", "पर", "में", "तक", "से", "और",
    )

    private fun alt(keys: Collection<String>) = keys.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }

    fun parse(
        input: String,
        now: LocalDateTime = LocalDateTime.now(),
        baseDate: LocalDate? = null,
        baseScope: Scope = Scope.DAY,
    ): Parsed {
        val today = now.toLocalDate()
        val lower = input.lowercase(Locale.ROOT)
        val sameLength = lower.length == input.length
        val removed = BooleanArray(lower.length)
        var work = lower

        var date: LocalDate? = null
        var minute: Int? = null
        var scope: Scope? = null
        var scopeMonth: YearMonth? = null
        var scopeYear: Int? = null
        var repeat = Repeat.NONE
        var important = false
        var relativeTime = false
        var tonight = false

        fun take(pattern: String, accept: (MatchResult) -> Boolean = { true }): MatchResult? {
            val m = Regex(pattern).findAll(work).firstOrNull(accept) ?: return null
            val r = m.range
            work = work.substring(0, r.first) + " ".repeat(r.last - r.first + 1) + work.substring(r.last + 1)
            for (i in r) if (i < removed.size) removed[i] = true
            return m
        }

        // How urgent
        while (take("$S(?:urgent|important|imp|zaroori|zaruri|jaruri|jaroori|asap|priority|ज़रूरी|जरूरी)$E") != null) important = true
        if (take("!{1,3}\\s*$") != null) important = true

        // Repeats
        val allWeekdays = alt(WEEKDAYS.keys + SHORT_WEEKDAYS.keys)
        val weekly = take("$S(?:every|har|हर)\\s+($allWeekdays)$E")
        if (weekly != null) {
            repeat = Repeat.WEEKLY
            date = nextWeekday(today, weekdayOf(weekly.groupValues[1]), sameDayOk = true)
        } else {
            repeat = when {
                take("$S(?:every\\s*day|daily|rozana|roz|roj|har\\s+din|हर\\s+दिन|रोज़|रोज)$E") != null -> Repeat.DAILY
                take("$S(?:every\\s*week|weekly|har\\s+(?:hafte|hafta|week))$E") != null -> Repeat.WEEKLY
                take("$S(?:every\\s*month|monthly|har\\s+(?:mahine|mahina|month))$E") != null -> Repeat.MONTHLY
                take("$S(?:every\\s*year|yearly|annually|har\\s+(?:saal|sal|year))$E") != null -> Repeat.YEARLY
                else -> Repeat.NONE
            }
        }

        // Goals for a month or a year
        when {
            take("$S(?:this|is|iss|isi)\\s+(?:month|mahine|mahina|maheene|महीने)$TAIL$E") != null ||
                take("$S(?:by\\s+)?(?:the\\s+)?(?:end\\s+of\\s+(?:the\\s+)?month|month[\\s-]*end)$E") != null -> {
                scope = Scope.MONTH; scopeMonth = YearMonth.from(today)
            }
            take("$S(?:next|agle|agla|agli|अगले)\\s+(?:month|mahine|mahina|महीने)$TAIL$E") != null -> {
                scope = Scope.MONTH; scopeMonth = YearMonth.from(today).plusMonths(1)
            }
            take("$S(?:this|is|iss|isi)\\s+(?:year|saal|sal|varsh|साल)$TAIL$E") != null -> {
                scope = Scope.YEAR; scopeYear = today.year
            }
            take("$S(?:next|agle|agla|अगले)\\s+(?:year|saal|sal|साल)$TAIL$E") != null -> {
                scope = Scope.YEAR; scopeYear = today.year + 1
            }
        }

        // Dates written out: 25/12, 25-12-2026, 25 dec, dec 25, 25th
        val mon = alt(MONTHS.keys)
        if (date == null) {
            take("$S(\\d{1,2})[/-](\\d{1,2})(?:[/-](\\d{2,4}))?$E") { m ->
                safeDate(yearOf(m.groupValues[3]), m.groupValues[2].toInt(), m.groupValues[1].toInt(), today) != null
            }?.let { m -> date = safeDate(yearOf(m.groupValues[3]), m.groupValues[2].toInt(), m.groupValues[1].toInt(), today) }
        }
        if (date == null) {
            take("$S(\\d{1,2})(?:st|nd|rd|th)?\\s*(?:of\\s+)?($mon)(?:\\s*,?\\s*(\\d{4}))?$E") { m ->
                safeDate(m.groupValues[3].toIntOrNull(), MONTHS.getValue(m.groupValues[2]), m.groupValues[1].toInt(), today) != null
            }?.let { m -> date = safeDate(m.groupValues[3].toIntOrNull(), MONTHS.getValue(m.groupValues[2]), m.groupValues[1].toInt(), today) }
        }
        if (date == null) {
            take("$S($mon)\\s+(\\d{1,2})(?:st|nd|rd|th)?(?:\\s*,?\\s*(\\d{4}))?$E") { m ->
                safeDate(m.groupValues[3].toIntOrNull(), MONTHS.getValue(m.groupValues[1]), m.groupValues[2].toInt(), today) != null
            }?.let { m -> date = safeDate(m.groupValues[3].toIntOrNull(), MONTHS.getValue(m.groupValues[1]), m.groupValues[2].toInt(), today) }
        }
        if (date == null) {
            take("$S(\\d{1,2})(?:st|nd|rd|th|\\s*(?:tarikh|tareekh|tarik|तारीख))$E") { m -> dayAhead(m.groupValues[1].toInt(), today) != null }
                ?.let { m -> date = dayAhead(m.groupValues[1].toInt(), today) }
        }

        // A month or a year named alone: "in march", "april mein", "2027 tak"
        if (date == null && scope == null) {
            val byWord = take("$S(?:in|by|till|until|during)\\s+($mon)$TAIL$E")
                ?: take("$S(${alt(LONE_MONTHS)})$TAIL$E")
                ?: take("$S($mon)\\s+(?:mein|me|main|tak)$E")
            if (byWord != null) {
                scope = Scope.MONTH
                scopeMonth = monthAhead(MONTHS.getValue(byWord.groupValues[1]), today)
            }
        }
        if (date == null && scope == null) {
            take("$S(?:(?:in|by|till)\\s+)?(20\\d\\d)(?:\\s+(?:mein|me|main|tak))?$E") { m -> m.groupValues[1].toInt() >= today.year }
                ?.let { m -> scope = Scope.YEAR; scopeYear = m.groupValues[1].toInt() }
        }

        // Days said in words
        if (date == null) {
            when {
                take("$S(?:day\\s+after\\s+tomorrow|parso|parson|parsoon|परसों)$E") != null -> date = today.plusDays(2)
                take("$S(?:tomorrow|tmrw|tmr|tommorow|tomorow|kal|कल)$E") != null -> date = today.plusDays(1)
                take("$S(?:today|aaj|aj|आज)$E") != null -> date = today
                take("${S}tonight$E") != null -> { date = today; tonight = true }
            }
        }
        if (date == null) {
            val inDays = take("$S(?:in|after)\\s+(\\d{1,3})\\s+(?:days?|din)$E")?.groupValues?.get(1)
                ?: take("$S(\\d{1,3})\\s+(?:din|days?)\\s+(?:baad|bad|me|mein|later)$E")?.groupValues?.get(1)
            if (inDays != null) date = today.plusDays(inDays.toLong())
        }
        if (date == null && take("$S(?:next|agle|agla)\\s+(?:week|hafte|hafta)$E") != null) {
            date = nextWeekday(today, 1, sameDayOk = false)
        }
        if (date == null) {
            val m = take("$S(?:(next|agle|agla|coming|this|is|iss)\\s+)?(${alt(WEEKDAYS.keys)})(?:\\s+(?:ko|on))?$E")
                ?: take("$S(?:(on|next|this|coming|agle|is))\\s+(${alt(SHORT_WEEKDAYS.keys)})$E")
            if (m != null) {
                val sameDayOk = m.groupValues[1] in setOf("this", "is", "iss")
                date = nextWeekday(today, weekdayOf(m.groupValues[2]), sameDayOk)
            }
        }

        // Times: in 30 min, 2 ghante baad, 5pm, 5:30, shaam 7 baje, at 6
        val rel = take("$S(?:in|after)\\s+(\\d{1,3})\\s*(min|mins|minutes?|hours?|hrs?|ghante|ghanta)$E")
            ?: take("$S(\\d{1,3})\\s*(min|mins|minutes?|hours?|hrs?|ghante|ghanta)\\s+(?:me|mein|main|baad|bad|later)$E")
        if (rel != null) {
            val n = rel.groupValues[1].toLong()
            val at = now.plusMinutes(if (rel.groupValues[2].startsWith("m")) n else n * 60)
            date = at.toLocalDate()
            minute = at.hour * 60 + at.minute
            relativeTime = true
        }
        val dp = alt(DAYPART.keys)
        if (minute == null) {
            val m = take("$S(?:($dp)\\s+)?(?:at\\s+|@\\s*)?(\\d{1,2})(?:[:.](\\d{2}))?\\s*(am|pm|a\\.m\\.|p\\.m\\.|baje|bje|बजे|o'?clock)(?![\\p{L}\\p{N}])") { mm ->
                clockMinute(mm.groupValues[2].toInt(), mm.groupValues[3].toIntOrNull() ?: 0, mm.groupValues[4], mm.groupValues[1].ifEmpty { null }) != null
            }
            if (m != null) minute = clockMinute(m.groupValues[2].toInt(), m.groupValues[3].toIntOrNull() ?: 0, m.groupValues[4], m.groupValues[1].ifEmpty { null })
        }
        if (minute == null) {
            val m = take("$S(?:($dp)\\s+)?(?:at|@)\\s*(\\d{1,2})(?:[:.](\\d{2}))?$E") { mm ->
                clockMinute(mm.groupValues[2].toInt(), mm.groupValues[3].toIntOrNull() ?: 0, "", mm.groupValues[1].ifEmpty { null }) != null
            }
            if (m != null) minute = clockMinute(m.groupValues[2].toInt(), m.groupValues[3].toIntOrNull() ?: 0, "", m.groupValues[1].ifEmpty { null })
        }
        if (minute == null) {
            val m = take("$S(\\d{1,2})[:.](\\d{2})$E") { mm -> clockMinute(mm.groupValues[1].toInt(), mm.groupValues[2].toInt(), "", null) != null }
            if (m != null) minute = clockMinute(m.groupValues[1].toInt(), m.groupValues[2].toInt(), "", null)
        }
        // A part of the day said on its own, or after the time: "7 baje subah", "shaam ko"
        val part = take("$S($dp)(?:\\s+(?:ko|me|mein|main))?$E")
        if (part != null) {
            val word = part.groupValues[1]
            val m0 = minute
            minute = if (m0 != null && !relativeTime) adjustForDaypart(m0, word) else m0 ?: (DAYPART.getValue(word) * 60)
        } else if (tonight && minute == null) {
            minute = 21 * 60
        }

        // What is left is the task itself
        val raw = if (sameLength) buildString { input.forEachIndexed { i, c -> append(if (removed[i]) ' ' else c) } } else work
        val words = raw.split(Regex("\\s+")).filter { it.isNotBlank() }.toMutableList()
        fun clean(w: String) = w.lowercase(Locale.ROOT).trim(',', '.', ':', ';', '-', '–', '!', '?')
        while (words.isNotEmpty() && (clean(words.first()).isEmpty() || clean(words.first()) in FILLERS)) words.removeAt(0)
        while (words.isNotEmpty() && (clean(words.last()).isEmpty() || clean(words.last()) in FILLERS)) words.removeAt(words.lastIndex)
        var title = words.joinToString(" ").trim().trimEnd(',', '.', ':', ';', '-', '–').trim()
        if (title.isEmpty()) title = input.trim()
        title = title.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }

        val foundDate = date
        val foundMinute = minute
        val finalScope = scope ?: if (foundDate != null || foundMinute != null || repeat != Repeat.NONE) Scope.DAY else baseScope
        var d = foundDate ?: baseDate ?: today
        if (finalScope == Scope.DAY && foundDate == null && baseDate == null && foundMinute != null &&
            foundMinute <= now.hour * 60 + now.minute
        ) {
            d = today.plusDays(1) // that time has passed today: the next one
        }
        val resolved = when (finalScope) {
            Scope.DAY -> d
            Scope.MONTH -> (scopeMonth ?: YearMonth.from(d)).atEndOfMonth()
            Scope.YEAR -> LocalDate.of(scopeYear ?: d.year, 12, 31)
        }
        return Parsed(
            title = title,
            date = resolved,
            minute = if (finalScope == Scope.DAY) foundMinute else null,
            scope = finalScope,
            important = important,
            repeat = repeat,
            hasDate = foundDate != null || scope != null,
            hasTime = foundMinute != null,
        )
    }

    private fun weekdayOf(word: String): Int = WEEKDAYS[word] ?: SHORT_WEEKDAYS.getValue(word)

    private fun yearOf(text: String): Int? = text.toIntOrNull()?.let { if (it < 100) 2000 + it else it }

    private fun nextWeekday(today: LocalDate, weekday: Int, sameDayOk: Boolean): LocalDate {
        var diff = (weekday - today.dayOfWeek.value + 7) % 7
        if (diff == 0 && !sameDayOk) diff = 7
        return today.plusDays(diff.toLong())
    }

    /** A date with no year is the next one to come. */
    private fun safeDate(year: Int?, month: Int, day: Int, today: LocalDate): LocalDate? {
        if (month !in 1..12 || day !in 1..31) return null
        fun make(y: Int): LocalDate? = runCatching { LocalDate.of(y, month, day) }.getOrNull()
        if (year != null) return make(year)
        val d = make(today.year) ?: return make(today.year + 1)
        return if (d.isBefore(today)) make(today.year + 1) ?: d else d
    }

    private fun monthAhead(month: Int, today: LocalDate): YearMonth {
        val ym = YearMonth.of(today.year, month)
        return if (ym.isBefore(YearMonth.from(today))) ym.plusYears(1) else ym
    }

    private fun dayAhead(n: Int, today: LocalDate): LocalDate? {
        if (n !in 1..31) return null
        for (k in 0..2) {
            val ym = YearMonth.from(today).plusMonths(k.toLong())
            if (n <= ym.lengthOfMonth()) {
                val d = ym.atDay(n)
                if (!d.isBefore(today)) return d
            }
        }
        return null
    }

    private fun clockMinute(h0: Int, m: Int, suffix: String, daypart: String?): Int? {
        if (h0 > 23 || m > 59) return null
        var h = h0
        val s = suffix.replace(".", "")
        when {
            s == "am" -> { if (h > 12) return null; if (h == 12) h = 0 }
            s == "pm" -> { if (h > 12) return null; if (h < 12) h += 12 }
            daypart != null -> h = hourFor(daypart, h)
            h in 1..7 -> h += 12 // "6 baje" usually means the evening
        }
        return if (h in 0..23) h * 60 + m else null
    }

    private fun hourFor(daypart: String, h: Int): Int = when (DAYPART.getValue(daypart)) {
        9 -> h % 12
        12, 14 -> if (h in 1..6) h + 12 else h
        18 -> if (h in 1..11) h + 12 else h
        else -> when {
            h == 12 -> 0
            h in 6..11 -> h + 12
            else -> h
        }
    }

    private fun adjustForDaypart(minute: Int, daypart: String): Int {
        val h = minute / 60
        val base = if (h > 12) h - 12 else h
        return hourFor(daypart, base) * 60 + minute % 60
    }
}
