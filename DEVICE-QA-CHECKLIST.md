# DayGrid — Physical Device QA Checklist

For the authorized tester with a real Android phone. Emulator verification
(API 34) already passed for the items marked ✅ in QA-REPORT.md; this sheet
covers what an emulator cannot prove. Tick off, date, and note the device
model + Android version at the top. **No test below has been claimed as
physically done until someone runs it on a phone.**

Device: ______________________  Android: __________  Date: __________

## Install & first launch
- [ ] Install the signed release APK (or Play internal-test build) fresh
- [ ] Cold launch: splash shows DayGrid mark, no crash, no long hang
- [ ] Onboarding pages swipe; language chips selectable
- [ ] Skip → Home; force-stop → relaunch → onboarding does NOT reappear

## Core flows (smoke)
- [ ] Create a daily habit; complete it; counts/streak update on Home
- [ ] Edit habit (rename + change schedule to Weekdays); save; reopen edit — values retained
- [ ] Archive habit; restore path if used; delete a throwaway habit
- [ ] Create task with due date + high priority; appears under Today; complete it; reopen (un-complete)
- [ ] Overdue grouping: task due yesterday shows in Overdue (Tasks segment)

## Persistence (critical)
- [ ] Create 2 habits + 2 tasks + custom category; complete one of each
- [ ] Change theme to Dark; change language to Filipino
- [ ] Force-stop app (Settings → Apps → Force stop); relaunch
- [ ] Verify: habits, tasks, completions, custom category, theme, language all intact

## Reminders (the physical-device-only part)
- [ ] Grant notification permission when prompted in Settings toggle
- [ ] Habit reminder +2 min → notification arrives on time (note actual delay)
- [ ] Task reminder on due date → notification arrives
- [ ] Deny notification permission → app explains, no crash, no repeated nags
- [ ] Deny exact-alarm access → reminder still arrives (inexact), Settings explains delay risk
- [ ] **Reboot phone** → reminder still fires next occurrence (BootReceiver)
- [ ] Change a reminder time → old time does NOT fire, new time does
- [ ] Delete habit with pending reminder → no notification at old time
- [ ] Battery saver ON → note whether reminder is delayed (expected: possible delay)

## Backup & restore (SAF)
- [ ] Settings → Export backup → save to Downloads; file opens as JSON text
- [ ] Delete all data (Settings) → confirm onboarding returns
- [ ] Settings → Import backup → pick the file → habits/tasks/completions back
- [ ] Import a renamed/corrupt text file → clear error, existing data intact
- [ ] Import the same backup twice → no duplicates/crash

## Localization & themes
- [ ] English / Filipino / Cebuano: Home, Habits, Tasks, Calendar, Statistics, Settings — no clipped text blocking use
- [ ] Cebuano visual pass (emulator-verified: Filipino only)
- [ ] Light / Dark / System themes; system dark toggle follows OS

## Upgrade behavior
- [ ] Install over the previous version (data present) → upgrades in place, data intact
- [ ] (Later versions) confirm Room migration preserves history

## Accessibility spot-checks
- [ ] TalkBack: bottom navigation labels, habit checkbox state, FAB, calendar day cells readable
- [ ] Font size Large in system settings → no clipped primary actions

## Sign-off
Tester name: ______________  Result: PASS / PASS WITH NOTES / FAIL (circle)
Notes / defects found: _______________________________________________
