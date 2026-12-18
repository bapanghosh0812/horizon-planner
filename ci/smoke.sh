#!/usr/bin/env bash
# Runs the release APK on an Android emulator, walks through the main flows the way a person would,
# and keeps a screenshot of each step. Results go to ./smoke (screens, report.txt, logs).
# A crash, or a flow that does not show what it should, fails the job.
set -u
cd "$(dirname "$0")/.."
PKG=com.bapanghosh.horizonplanner
OUT="$PWD/smoke"
rm -rf "$OUT"
mkdir -p "$OUT"
FAILS=0
STEP=0

log() { echo "$*" >> "$OUT/report.txt"; echo "$*"; }
note() { log "OK    $*"; }
warn() { echo "::warning title=Emulator::$*"; log "WARN  $*"; }
DIAG=0
diagnose() {
  # Once per run: what the screen and the dump tool say, so a failure can be read from the job's notes.
  [ "$DIAG" -eq 1 ] && return
  DIAG=1
  local focus out texts
  focus=$(adb shell dumpsys window 2> /dev/null | grep -m 1 mCurrentFocus | tr -d '\r')
  out=$(adb shell uiautomator dump /sdcard/ui.xml 2>&1 | tr -d '\r' | tr '\n' ' ')
  texts=$(adb shell cat /sdcard/ui.xml 2> /dev/null | grep -o 'text="[^"]*"' | grep -v 'text=""' | head -n 25 | tr '\n' ' ')
  echo "::error title=Emulator screen::focus: $focus | dump: $out | texts: $texts" | cut -c 1-3000
}
fail() { echo "::error title=Emulator::$*"; log "FAIL  $*"; FAILS=$((FAILS + 1)); diagnose; }

shot() { STEP=$((STEP + 1)); adb exec-out screencap -p > "$OUT/$(printf '%02d' "$STEP")-$1.png"; }
dump() {
  local i
  for i in 1 2 3; do
    if adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1 && adb pull /sdcard/ui.xml "$OUT/ui.xml" > /dev/null 2>&1; then
      return 0
    fi
    sleep 1
  done
  return 1
}
xy() {
  dump || return 1
  # A slow emulator sometimes shows "System UI isn't responding": wait it out and look again.
  if python3 ci/find.py "$OUT/ui.xml" "isn.t responding" > /dev/null; then
    local w
    w=$(python3 ci/find.py "$OUT/ui.xml" "^Wait$") && adb shell input tap $w
    sleep 3
    dump || return 1
  fi
  python3 ci/find.py "$OUT/ui.xml" "$1"
}
keep_ui() { cp "$OUT/ui.xml" "$OUT/$(printf '%02d' "$STEP")-ui-$1.xml" 2> /dev/null || true; }
tap() {
  local p i
  for i in 1 2 3; do
    if p=$(xy "$1"); then
      adb shell input tap $p
      sleep "${2:-2}"
      return 0
    fi
    sleep 1.5
  done
  warn "Could not find to tap: $1"
  keep_ui missing
  return 1
}
seen() {
  local i
  for i in 1 2 3; do
    xy "$1" > /dev/null && return 0
    sleep 1.5
  done
  return 1
}
expect() {
  if seen "$1"; then
    note "$2"
  else
    fail "$2 (not on screen: $1)"
    keep_ui missing
  fi
}
keyboard_down() {
  if adb shell dumpsys input_method | grep -q "mInputShown=true"; then
    adb shell input keyevent 4
    sleep 1
  fi
}
save_task() {
  keyboard_down
  tap "^Save$" 2.5 && return 0
  adb shell input swipe 540 1700 540 700 300
  sleep 1
  tap "^Save$" 2.5
}
share() {
  adb shell am start -W -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "\"$1\"" -n $PKG/.PopupActivity > /dev/null
  sleep 3
}
open_app() {
  adb shell am start -W -n $PKG/.MainActivity > /dev/null
  sleep 3
}
popup() {
  adb shell am start -W -n $PKG/.PopupActivity -d "horizon://$1" > /dev/null
  sleep 3
}
back() {
  adb shell input keyevent 4
  sleep "${1:-1.5}"
}

adb shell svc power stayon true > /dev/null 2>&1 || true
until [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ]; do sleep 2; done
adb shell settings put global hide_error_dialogs 1 > /dev/null 2>&1 || true
sleep 20
adb shell input keyevent 82 > /dev/null 2>&1 || true
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS > /dev/null 2>&1 || true
adb shell input keyevent 3 > /dev/null 2>&1 || true

APK=$(find dist -name '*.apk' | head -n 1)
if [ -z "$APK" ]; then
  fail "No APK to test"
  exit 1
fi
if ! adb install -r -g "$APK" > "$OUT/install.txt" 2>&1; then
  fail "Install failed: $(tail -n 2 "$OUT/install.txt" | tr '\n' ' ')"
  exit 1
fi
adb shell appops set $PKG SCHEDULE_EXACT_ALARM allow > /dev/null 2>&1 || true
adb logcat -c

DEV_S=$(adb shell date +%s | tr -d '\r')
DEV_Z=$(adb shell date +%z | tr -d '\r')
eval "$(python3 - "$DEV_S" "$DEV_Z" << 'EOF'
import sys, datetime as dt
s, z = int(sys.argv[1]), sys.argv[2]
off = dt.timedelta(hours=int(z[1:3]), minutes=int(z[3:5])) * (1 if z[0] == "+" else -1)
now = dt.datetime(1970, 1, 1) + dt.timedelta(seconds=s) + off
today = now.date()
tomorrow = today + dt.timedelta(days=1)
target, word = (tomorrow, "kal") if tomorrow.month == today.month else (today, "aaj")
strip = target  # the widget shows today and the next 6 days
e = lambda d: (d - dt.date(1970, 1, 1)).days
print(f"TODAY_E={e(today)}")
print(f"TARGET_E={e(target)}")
print(f"WORD={word}")
print(f"TARGET_DESC=', {target.day} {target.strftime('%B')},'")
print(f"STRIP_DAY={strip.day}")
print("STRIP_IS_TARGET=1")
print(f"LAST_DAY={(today + dt.timedelta(days=6)).day}")
print(f"NOW_TEXT='{now.strftime('%a %d %b %Y %H:%M')}'")
EOF
)"
note "Installed $(basename "$APK") on Android $(adb shell getprop ro.build.version.release | tr -d '\r'), device time $NOW_TEXT ($DEV_Z)"

# 1. First start
open_app
shot first-start
expect "^Nothing planned yet$" "App opens on its Today screen"

# 2. Tasks shared from another app, written in Hinglish
share "Gym $WORD shaam 6 baje"
shot share-sheet
expect "^New task$" "Shared text opens the half-screen add sheet"
save_task
for t in "Pay electricity bill urgent 28 dec" "Call mummy aaj raat 9 baje" "Passport renew is mahine" "Learn guitar is saal" "Water plants har din subah 8 baje"; do
  share "$t"
  save_task
done

# 3. Today
open_app
shot today
expect "^Call mummy" "Today lists the task added for today"

# 4. Month: tapping a date opens that day
tap "^Month$"
shot month
tap "$TARGET_DESC" 3
shot month-date-opened
expect "^Gym" "Tapping a date in the calendar opens that day with its task"
if tap "^Add task$" 2.5; then
  adb shell input text "Buy%sflowers"
  sleep 1
  save_task
  shot day-sheet-added
  expect "^Buy flowers" "A task added inside the day sheet shows on that day"
fi
tap "^Close$" 2
shot month-after-close

# 5. Year
tap "^Year$"
shot year
expect "^Learn guitar" "Year shows this year's goal"

# 6. The links that the widget and the launcher shortcuts open
popup "day/$TARGET_E"
shot popup-day
expect "^Gym" "Widget link opens the half-screen day popup"
back
popup "month/$TODAY_E"
shot popup-month
expect "^(Passport renew|Pay electricity bill)" "Month popup lists this month's tasks"
back
popup "add/$TODAY_E"
shot popup-add
expect "^New task$" "Add shortcut opens the add sheet"
keyboard_down
back

# 7. The widget on the Home screen
open_app
tap "^Settings$"
shot settings
if tap "^Add widget$" 3; then
  shot pin-request
  if seen "(?i)couldn.t add widget|problem loading"; then fail "The widget preview does not load in the add dialog"; fi
  expect "^3 left$" "Widget preview shows in the add dialog"
  tap "(?i)^(add to home screen|add automatically|add)$" 3
fi
adb shell input keyevent 3
for i in 1 2 3 4 5 6; do seen "^Today · " && break; sleep 2; done
shot home-screen-widget
adb shell dumpsys appwidget > "$OUT/appwidget.txt" 2>&1
if grep -q "$PKG" "$OUT/appwidget.txt" && seen "^Today · "; then
  note "Widget is on the Home screen"
  expect "^$LAST_DAY\$" "Widget shows all 7 days, today and the next 6"
  tap "^$STRIP_DAY\$" 3
  shot widget-date-opened
  if [ "$STRIP_IS_TARGET" = 1 ]; then
    expect "^Gym" "Tapping a date on the widget opens that day"
  fi

  back 2.5
  if tap "@class=CheckBox" 3; then
    sleep 2
    shot widget-ticked
    expect "@class=CheckBox&&checked=true" "Ticking a task on the widget marks it done"
  fi
  tap "^Month · " 3
  shot widget-month-pill
  expect "^Passport renew" "Month pill on the widget opens the month popup"
  back 2
else
  warn "The widget could not be placed by the launcher here; widget taps not checked"
fi

# 8. A real reminder: due in 11 minutes, it rings 10 minutes before
share "Test reminder in 11 min"
save_task
for i in $(seq 1 35); do
  adb shell dumpsys notification --noredact | grep -q "Test reminder" && break
  sleep 4
done
adb shell dumpsys alarm > "$OUT/alarms.txt" 2>&1
if adb shell dumpsys notification --noredact | grep -q "Test reminder"; then
  note "Reminder notification arrived"
  adb shell cmd statusbar expand-notifications
  sleep 2
  shot reminder
  if tap "(?i)^done$" 3; then
    adb shell cmd statusbar collapse
    sleep 2
    if adb shell dumpsys notification --noredact | grep -q "Test reminder"; then
      fail "Done on the reminder did not close it"
    else
      note "Done on the reminder marks the task done"
    fi
  fi
  adb shell cmd statusbar collapse
else
  fail "No reminder notification within 2 minutes"
fi

# 9. Dark mode
adb shell cmd uimode night yes > /dev/null 2>&1
sleep 2
open_app
if seen "^Back$"; then tap "^Back$"; fi
shot dark-today
adb shell input keyevent 3
sleep 3
for i in 1 2 3; do
  seen "^Today · " && break
  adb shell input swipe 900 1200 150 1200 250
  sleep 2
done
shot dark-home
adb shell cmd uimode night no > /dev/null 2>&1

# 10. Crashes
adb logcat -d -b crash > "$OUT/crash.txt" 2>&1
adb logcat -d > "$OUT/logcat.txt" 2>&1
if grep -q "$PKG" "$OUT/crash.txt"; then
  fail "The app crashed: $(grep -A 14 'FATAL EXCEPTION' "$OUT/crash.txt" | head -n 16 | tr '\n' ' ' | cut -c 1-1800)"
else
  note "No crash"
fi
if grep -q "ANR in $PKG" "$OUT/logcat.txt"; then
  fail "The app stopped responding (ANR)"
fi
rm -f "$OUT/ui.xml"
log "Finished with $FAILS problem(s)"
[ "$FAILS" -eq 0 ]
