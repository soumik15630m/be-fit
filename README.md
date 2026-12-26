# Repform for Android

See the [272-item improvement tracker](docs/ROADMAP.md) for source coverage, released features and device tests.

Repform runs on Android 9 or newer. Kotlin and Jetpack Compose render the phone interface. Workouts, the movement viewer, daily tracking and nutrition work offline.

## Build and check

Open the project in Android Studio with SDK 35 and JDK 17 or 21. The wrapper uses the versions recorded in AGENTS.md.

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug
```

The installable development APK is in `app/build/outputs/apk/debug/app-debug.apk`. On macOS or Linux use `./gradlew`.

## Signed R8 build

Release builds run R8 optimization, obfuscation, code shrinking and resource shrinking. The rules in `app/proguard-rules.pro` preserve the Gson data format for backups, saved sessions and walk tracking.

On the signing PC, set `JAVA_HOME` and `ANDROID_HOME` for the JDK and Android SDK. From PowerShell 7 under the Windows account that created the key, run the following commands.

```powershell
.\gradlew.bat testReleaseUnitTest lintRelease
.\scripts\build-release.ps1 -BuildNumber 10 -ReleaseName 2.0.0
```

The signed APKs are `Repform-10.apk` and `Repform-Wear-10.apk` under `app/build/distributions/10/`. Save `mapping.txt` and `wear-mapping.txt` privately for retracing crash reports. Publish only the APKs.

The script reads the Git-ignored `.signing/repform.p12` and `.signing/password.dpapi` files. The password file is protected by Windows DPAPI for the current user. Keep a separate secure backup of the keystore and its password before moving computers or resetting Windows. Copying the encrypted password file alone does not provide portable recovery.

## Using Repform

- Setup and Profile → Language offer Hindi and Bengali for primary controls, all 93 guided exercise steps, 31 form warnings and spoken timer cues where an offline voice is installed. All 130 foods and 74 exercises have bundled Hindi and Bengali search names. English names remain searchable. Download the optional Wi-Fi pack (about 30 MB per language) for additional labels and detailed instructions. Google ML Kit Translate 17.0.3 runs on device. Tap the attribution bar to toggle original text or remove the pack from Language. Automatic translations can be inaccurate. See [Google’s translation disclaimer](https://cloud.google.com/translate/attribution#disclaimer).

- Profile → Measurement units independently selects kg/lb, cm/in, km/mi and ml/US fl oz. Common numeric fields convert on edit and displayed quantities use your selection. Switching units does not rewrite stored records. Explicitly metric formats such as equipment inventories, voice entry, share files and Health Connect keep their own units.

- Dates, time pickers, alarm summaries, decimal entry and displayed measurements follow regional settings. The calendar can follow the system first weekday or use an override. Older history shows years. Machine-readable exports and saved numbers keep canonical formats.

- Install the separately signed Repform-Wear APK on a paired Wear OS watch. Choose English, Hindi or Bengali independently from the watch home screen. All watch text and movement names are bundled. Log individual sets, choose rest seconds and use wrist walk controls with a watch step counter. Allow notifications and motion first. Background rest cues may be delayed. Google Play services Wearable 20.0.1 queues transfers offline. After reconnecting open Profile → Wear OS on the phone, check records and import or skip. Phone OTA only selects the phone APK.

- Nutrition → Scan barcode or nutrition label uses bundled Google ML Kit barcode 17.3.0 and Latin text recognition 16.0.1. Photograph the package or select an image. Link valid codes to your custom foods. Check all values and the gram serving before saving. No online product database is consulted.

- Today → Partner training alternates turns with separate weights, rest timers and password-protected A/B histories. Current entries are shared on screen. Finish and save before leaving. Partner books stay separate from solo history and require explicit inclusion in portable exports. Keep both passwords safe.

- Food search now has 130 entries. Added estimates are per 100 g, rounded to two decimals where needed, with record IDs from the [Indian Nutrient Databank, November 2024](https://www.anuvaad.org.in/indian-nutrient-databank/) and [USDA FoodData Central SR Legacy, April 2018](https://fdc.nal.usda.gov/download-datasets/). Use the current pack or restaurant label when available. Your existing foods take priority on name collisions.

- Walk history accepts timestamped GPX tracks. In route review, export a GPX copy after previewing privacy zones around both ends and an optional third point. Return visits inside these zones are removed too. Remaining timestamps and coordinates are precise.

- Start a standard walk without location, or open Walking & cardio → Walk with GPS or heart rate. Opt in separately each time. Walk history shows route shape, pace, kilometre splits, altitude estimates and device heart readings with gaps. Private copies include samples. Portable backups exclude samples by default.

- Exercise setup → Compare two local set videos opens a silent synchronized slow review. Scrub, advance by one reference frame, adjust alignment and mark frame pairs. Export annotations before closing. Uses average frame rates and requires locally decodable clips with frame metadata.

- Audio workout guides successive sets with spoken targets, timed prompts, on-device English, Hindi or Bengali recognition, readback and an explicit spoken confirm. Requires Android 12+, compatible on-device speech, microphone permission and an offline voice. Keep the player open. Separate-side and running hold entries use the manual controls.

- Bodyweight squats have an experimental accelerometer counter for a waist-mounted phone. Leave the workout open, review the estimate and correct it before logging. Interruptions and irregular motion are flagged. Raw motion is not stored.

- My routines → Desktop editor & print sheets exports an offline HTML training block. Open it in a desktop browser, change exercises, order, sets, targets, pairing or rest and print sheets. Download the changes and import on the phone. Review dates before applying. Stale or invalid edits are rejected.

- Backups → Choose a workout spreadsheet accepts UTF-8 CSV, semicolon and TSV tables, including common Strong and Hevy headers. Export Excel sheets as CSV first. Map exercises and review rejected rows, units and matching start times. Only accepted sets import, without inferred workout duration.

- Health Connect → Import a day reads other apps’ workouts, sleep, heart rate, distance or weight with separate permissions. Select summaries to keep in the local journal. Saved readings stay out of totals, re-uploads and portable exports. Private backup copies can contain them. Daily sharing previews a single selected weight, hydration total or nutrition summary and does not run automatically.

- Health Connect keeps a local activity write history from 1.8. Choose workouts or non-overlapping walks for quick sync, optionally on opening or saving. The 30-day review shows pending, failed and unchanged records. Confirm changes and removals individually. It does not infer ownership from other apps or earlier installations.

- Walking & cardio → Start all-day counting runs an independent foreground pedometer. Pick phone steps, logged walks or an available Health Connect reading for the Today goal. They are never summed. Restart after reboot. Stop and forget phone totals separately from walk history.

- Privacy can lock progress photos separately or blur previews until tapped. Photo details → Crop and export saves one selected image as a new PNG. Review the manual face crop first. The original stays unchanged.

- Under Privacy, require Android authentication at launch and optionally whenever leaving the app. Use the device credential or a strong biometric on Android 11 and newer, and the device credential on older versions. Screen protection also blocks screenshots. This UI lock does not encrypt files or revoke previous exports.

- Privacy → Erase records previews matching sessions, photos and daily entries. Type ERASE for a selected range or RESET for Android to remove the entire local app store. External exports and Health Connect records survive both operations. Private backup copies survive selective deletion.

- Choose Dark, AMOLED, Light, System or High contrast under Settings → Appearance. Light mode uses deeper shades of each accent for readability. Photos and movement demos keep dark backdrops.

- Training stays on the local date you started, including sessions spanning midnight. Live workouts, rests, holds, countdowns, intervals and stopwatches correct wall-clock jumps using Android elapsed time on the same boot. After a reboot or backup import the previous clock offset is unavailable.

- Turn on lock-screen workout controls alongside rest alerts. Pause, resume, next, skip rest and undo require a second tap within ten seconds. Commands only work while the workout is loaded and editors are closed. Android controls lock-screen visibility.

- Interrupted timer-only walks now pause at the last foreground checkpoint after a cold start. Resume, save or discard without including the offline gap. Sensor walks continue to use the last sensor event.

- With precise rest alerts enabled, Android may show the next rest as an alarm. The notification can extend or skip rest. Repform reconciles controls before saving and recovers recent missed completions after reboot or upgrade.

- From workout history, split at a set boundary, merge compatible sessions or move a quick log into a workout. Review both sides before confirming. Undo is available immediately. Review any related Health Connect updates or removals separately.

- Build a circuit from at least three routine slots. The rounds expand into editable stations within the 48-slot limit. Use Set method → Generate for rest-pause, cluster or pyramid targets. Count completed rounds during a countdown in Timers.

- For unilateral movements choose Log left and right separately. Enter zero for an unfinished second side. Corrections and CSV preserve both results. Total volume uses the actual work and separate sides do not drive automatic load increases.

- Weekly split → Training blocks lets you preview a sequence of weekly percentages across unstarted dates, designate an optional final test and review sets, volume and records by week. Each date stays editable.

- Choose Schedule another session on a calendar date to add a named workout with its own reminder. Add multiple times on one date or repeat on weekdays. Extra sessions log independently of the regular cycle.

- Exercise details and the player include interactive equipment diagrams, variations and personal references. Attach a photo, video or HTTPS link. References stay on this device and are excluded from routine exports and backups.

- Weekly review explains changes in working sets and links to individual load decisions. Confirm step and meal totals, including zero, under Log coverage. Daily CSV marks gaps. Private journal includes endurance, race and sport entries, omitted from portable backups by default.

- In Walking & cardio set a goal for future walks in minutes, steps or estimated metres. Sensor walks use the tracking service for halfway, lap and finish cues. Timer-only walks support minute goals with in-app cues.

- Choose Compact, Week or Live walk under Profile → Home screen widget. The widget can resume a workout, start walking and log a custom water serving with Undo. Quiet mode or widget privacy hides totals.

- Timers keep rest, holds, countdown, stopwatch laps and named interval rounds separate. Build a saved preset with a preparation period and one phase per line. Interval cues run while the app is open.

- Workout alarms can request repeating sound for up to two minutes, subject to Android notification controls. Personal settings control in-app cue volume, vibration pattern and offline spoken countdown independently.

- In Weights, filter lifts before Bulk edit. Preview fixed changes or use seven-day reductions, then undo before editing defaults again. Open a lift to review its source sets and choose progression, a success streak and the next load by location.

- In a routine slot, expand Individual sets to plan load, rep range, effort, tempo, rest and descending drops. Confirm drops in order in the player. Extra warm-ups use the available equipment and leave the planned set intact.

- Routines support 48 slots. Repeat a movement for different loads, search long lists, label sections and choose optional slots before starting. Warm-up sections stay out of working records.

- Form sheets use Next between editable fields and Done at the end. Primary save actions stay above the keyboard. The activity keeps in-memory drafts across rotation, app switching and permission dialogs. Process death still clears uncommitted edits.

- On the first save after 1.6, progress JPEGs move into separate app-private files. New files are synced and checked before committing their references. Regular saves write the small index. Portable backups, daily snapshots and rollback copies retain embedded photos.

- Rest countdowns reschedule after reboot, app replacement and precise alarm grants when the deadline is still ahead. An interrupted walk can honor a queued Stop at the last reading. A queued Pause cannot resume it.

- Choose Available equipment under Manage equipment profiles to filter the substitute picker and shortened workouts independently at each location. An empty selection applies no extra filter.

- Workout alarm → Named alarms & reminders lets you schedule different days and times for workouts, walks, meals, water, weigh-ins, photos and weekly reviews. Matching quiet-hour endpoints disable suppression. Named workout notifications offer Start, Reschedule and Rest day. Confirm rest before the scheduled day is skipped.

- Train → History → Log a past workout accepts date, actual start, duration and each set. Set timestamps are evenly estimated. After a three-hour gap in a running workout, choose an end time, resume without counting the gap, or keep the elapsed time.

- Body → Photos supports albums, dates, pose labels, an in-app camera preview, a delayed shutter and live alignment guides. Compare two photos with synchronized crop and zoom, measurements or the original swipe view. The local index stores references to app-private JPEGs.

- Nutrition keeps planned food separate until marked eaten. Select tomorrow’s recipes for a combined shopping list. Custom labels can include fiber, sugar, sodium and saturated fat. Missing values remain unknown. Weekly review compares complete days and weight averages. Any suggested target changes need explicit confirmation.

- Daily habits includes editable weekday goals and a weekly grid. Tap a day to log a quantity, skip it or clear it. Archived habits keep their data. Private journal fields start hidden. Portable backups require a separate opt-in for journal entries. Local recovery copies include them.

- Customize Today lets you pin, hide and reorder cards. Training keeps search filters, page positions and the selected tab during navigation. Back from a calendar preview returns to the selected date. In Set table, enable Keep keypad open for repeated one-handed entry.

- In exercise details, exclude a movement or pick a preferred replacement. The player ranks alternatives by family, movement and shared muscles, showing revised targets. Mark soreness by side in Readiness. Before starting, set a time budget and pin exercises to keep pairs together.

- First launch offers the original plan, a personalized first week, your own routines, activity-only logging, a disposable sample session or restore. Set days, time, goal, experience and equipment before accepting a preview. Revisit practice from Personal settings. Use Train to activate the plan later.

- Under Dumbbells & plates, duplicate a location, switch profiles or define a fixed rack (e.g. `4, 5x1, 7.5`). Review load changes before switching. Preview bodyweight swaps by date. Plate setup in the player shows changes per end and checks the paired exercise against inventory.

- Save a 1080 × 1350 PNG from workout review or Personal records. The preview and saved image share the same pixels. Weights, date and equipment profile start hidden. The workout image lists up to six exercises and the text export covers every set.

- Numeric and clock fields show range or format errors in place. Focus a number to replace it, use Next in grouped inputs and Done to dismiss the keyboard. Keep editing in the measurement warning preserves all fields.

- For upgrade testing, the debug unit tests generate a synthetic legacy backup in `app/build/tmp/Repform-migration.json`. Restore it in 1.5.0 with notifications and motion access off, update in place and check the green test image, paused workout, drop, rest, custom routine and seat note.

- Rest alert settings link directly to precise alarm access. Returning from Android settings refreshes a running countdown. Interrupted step tracking stays paused at its last reading until you resume, save or discard. Old notification actions cannot resume a recovered walk.

- Custom foods keep the original label values and gram amount alongside the normalized per-100-g values. Choose a preparation such as raw, dry, soaked, cooked or drained. Give separate entries distinct names for different preparations.

- A saving indicator distinguishes pending local writes. If storage fails, free space and tap Retry before closing the app. Save confirmations follow the completed atomic write.

- If a backup contains damaged log records, Repform lists the affected entries and offers a merge-only preview of the validated remainder. Recovery requires a readable file and a valid underlying plan and settings. Existing data takes priority.

- Long-press the launcher icon for Walk, Workout, Water and Weigh in. Add Repform walk in Android’s Quick Settings editor to open walk controls. The widget can also start a walk directly once motion permission is granted.

- Profile includes a privacy center, a training glossary and previews for single-category CSV exports. Device check can export a short report containing only the app version, Android API level, step sensor presence and notification status.

- Measurements support custom centimetre fields and multiple weigh-ins. Choose a reading and save to use it for the trend. Readiness can calculate sleep across midnight and include naps, with optional personal ratings. Cardio logs include rowing, distance, intervals, elevation, resistance and intensity.

- Workout review compares sessions with identical exercise order, shows timed rest for new workouts and previews a text summary with optional weights, date and profile. Body → Report → Weekly review shows volume, frequency, effort and rep ranges. Tap muscle regions for contributing sets. Exercise notes store separate Home and Gym setup fields.

- In the movement viewer, pinch to zoom, drag to rotate, mirror or reset the view. Compare correct and common-error poses on the same frame, then scrub or play them together. Playback speed is remembered. Reduced motion disables automatic demo playback and tempo cues.

- Touch controls and TalkBack labels cover exercise rows, workout actions and dates. Toggle-only and date edits now trigger the same dismissal warning as text inputs. Completed sets and skipped sets are counted separately.

- If Android returns from installation without confirming success, the updater shows cancellation or failure feedback. Check the installed version before retrying.

- Nutrition remembers servings and suggests foods by meal. Save a household measure per food, edit new recipes by ingredient and yield, or duplicate them. Estimated leftovers subtract logged grams by food name. Older recipes only contain nutrient totals, so edit those as custom foods.

- Health Connect can check each sensor walk’s exact interval before sync. Overlaps are excluded unless selected. A match can be Repform's own earlier write. The check uses the existing steps permission and holds totals in memory.

- Body charts support selectable periods, a trailing seven-day mean and a text table. Save a measurement goal from a real reading. Edits preserve its baseline unless you restart it. A change of 10% or more asks you to check the number and units.

- The original exercise suggestion stays visible as you change loads and reps. Workout review compares targets with confirmed results. Set result tags distinguish AMRAP, failure, partial and assisted reps and early stops. Records identify the exact set and track session volume changes.

- Routine editors keep up to 20 earlier versions per template. Load one into the draft and save to apply it. Export a previewed text sheet with equipment and targets, excluding logs and notes.

- Use the back arrow for one sheet or **X** to close the stack. Closing multiple sheets or leaving an edited text form prompts before dismissal.

- **Exercise weights** supports adjustable increments, a one-set override, and a barbell calculator with collars and matched plate pairs. The existing 100 kg input ceiling remains. Assisted exercises record support separately from added load and exclude it from tonnage. Enter distance per set in metres for loaded carries and timed efforts. Strength charts compare reps at the same load.

- **Train → Calendar** switches among month, week and agenda views. Set the week start, jump to a date or export unstarted sessions as an iCalendar file. Open a day to swap, move, skip or shift the remaining plan. **Pause program** shifts upcoming days and silences workout reminders during a break.
- **Body → Report** compares a chosen date range against an equal prior period. The calendar week compares the same weekdays last week. Planned sets and minutes are estimates from the current templates.

- **Today** has shortcuts for repeat workouts, weight, meals and drinks. Set a fluid goal and preferred bottle sizes. Each drink has an editable volume, time, type and optional caffeine amount. Previously recorded totals remain intact.
- **Nutrition** supports training-day targets, meal subtotals, quick entries, saved meals and copying servings across dates. Only days marked complete enter weekly target comparisons. Quiet mode in personal settings hides progress photos, streaks, record alerts and nutrition totals.

- **Backups** reports the latest export time, document provider, size and read-back status. Profile flags a portable backup after 30 days without a verified export. **Restore** can replace everything or merge selected categories after preview. Merging preserves the local plan and occupied dates. Imported planned workouts become extra sessions. The rollback slot holds the previous store.

- **Workout alarm** previews the next routine, time and precision. Choose the alarm or notification sound, silent mode, vibration and a snooze limit. Test sound and vibration, skip one date or pause a week, then save. Follow the plan to skip rest days and completed workouts.

- **Walk history & goals** includes indoor, outdoor and treadmill modes, daily pacing and weekly or 30-day charts. Sensor auto-pause is optional and subtracts time beyond a minute without a new step. Delayed sensor reports may undercount moving time. A recovered walk pauses at its last reading. Summary comparisons use similar duration and environment.
- **Health Connect** can read up to 30 days at a time on demand. Readings stay in memory. Choose which source drives today's goal. Imported and local counts remain separate. Chart points are spaced by calendar date.

- **Set table** keeps the current row at the bottom. Tap the previous result to copy it, or fill remaining sets with that target. Tap the effort scale to switch between RIR, estimated RPE or no effort input. Long-press the guided player's plus and minus controls to repeat.
- **Exercise note** stores dated notes, cue versions and a rest default. A routine-specific rest takes precedence. Practice sessions stay out of records and progression. Partial and intentionally shortened sessions retain their logged sets without determining the next weight. Filter history by location, date, type or records. Older sessions have unknown location.

- **Weekly split → Flexible rotation** repeats a sequence of workouts and rest days across cycles. Use two days for A/B or duplicate a week to alternate two weeks. **Copy seven days** previews matching planned dates before replacing unstarted lineups. Move just one workout from its calendar button. Archive remaining workouts from the cycle menu and reopen skipped days individually.
- **My routines** supports folders, pins and archiving. In the routine editor, select several movements, copy a block, drag its number or use arrows to move a superset, and undo the last change. Preview affected dates before saving.

- **Empty workout** starts an extra workout with any selected exercises. It leaves the scheduled day available. **My routines** creates, edits and duplicates named routines. Save a routine from a workout lineup or history. Repeat a workout using new suggestions or its first working weights.
- In the player, **Set table** switches to a compact log with direct numeric entry and optional effort. Tap a completed row to correct it. Use **Exercises** to add movements, reorder the lineup, remove unstarted movements or adjust remaining sets. Finishing early shows the remaining work before you confirm.

- **Train → Exercises** includes 31 animated movements and 43 more exercises. Filter by equipment, muscle, movement, difficulty and space. Difficulty and space are initial estimates. Override them on a personal variant. Search by aliases or rank by session frequency. Give variants the same family name for comparison. Merging personal exercises moves past logs and templates and archives the source. Back up first.

- **Train → History** searches workouts, dates, exercises and notes. Open a workout to correct an earlier set, add a note, restore a skip or remove the workout with immediate undo. Use the lineup menu to edit active sets. For a timed or bodyweight quick log, open the exercise and choose **Log sets now**.
- **Personal records** tracks heavier lifts, set and session volume, reps at a load, distances, assistance reductions and timed holds in chronological order. First attempts establish a baseline. Warm-ups and drops count toward volume but stay out of progression and records. Effort starts blank. A quick log supplies a starting point until a regular workout exists.

- After allowing notifications, use **Profile → Workout alarm → Test alarm notification** to check feedback without changing the saved schedule.

- **Profile → Health Connect** uses the Android 14+ system service. Grant each permission separately and tap Read or Sync. Today's aggregate step total is displayed separately and kept out of local records. Sync shares the last 30 days of finished, timed workouts or sensor-counted walks using stable IDs. Workout end times include pauses. Walk durations use logged minutes. Quick logs, notes, individual sets and photos stay private. Weight, hydration and nutrition require separate manual review. Remove shared records or revoke access in Health Connect.

- Add **Repform** from your launcher's Widgets menu for the next workout, today's Repform steps and water. Tap to resume a workout, start or view walking, or add the preferred serving of water. The widget refreshes after changes, on sensor updates, at walk completion and on the launcher's periodic refresh.

- **Train → Plan → Weekly split** assigns any named routine, Push, Pull, Legs, Light or Rest to each weekday, starting on or after the chosen date. Each cycle contains 30 workouts. Past dates, ongoing sessions and completed workouts stay in place. Streaks count consecutive scheduled workouts and ignore rest dates. Future previews use normal targets. At workout start you can accept or decline readiness adjustments.
- **Calendar** shows the month, logged days including quick logs and missed workouts. Tap a date for details, to revisit a missed workout or to review a session. With a weekly split, Today prioritizes upcoming workouts over missed dates.

- **Today → Recovery → Muscle workload** shows the last 72 hours of logged work on front and back views. Color shows time since the latest set. The list includes weighted set counts for primary and supporting muscles.

- **Profile → Dumbbells & plates** switches between Home and Gym. Each remembers its plates, handle, weight limit, sorting and bodyweight mode. Existing equipment starts in Home. Exercise defaults and history stay shared.

- In the routine editor, tap a move to pair it with the next exercise. Supersets alternate until one partner finishes, with rest between rounds. Moving partners apart unlinks them.
- After a weighted set, use **Log a drop set** to record lighter work, including after the final set. Drops count toward volume and appear in history and CSV, without changing the next regular target. Undo removes one set at a time.
- Open a lift in **Weights** to see the next target and its reasoning. The player and quick logs highlight new heaviest lifts and best set scores (load times count, or count alone for bodyweight). Save setup notes from the player or exercise details. They follow that exercise across routines.

- **Train → Plan → Edit routines** changes a recurring Push, Pull, Legs or Light lineup across cycles. Open a day and use **Edit day** for an independent lineup or to switch that day to a different routine. Select **Follow** to return a customized day to its recurring routine.
- Use the arrows to reorder moves. Tap a move to edit sets, rep or hold ranges and rest time, replace it or remove it. Apply edits to the draft, then save the routine or day. The editor supports 1–48 slots including repeats. Existing sessions retain their original targets.
- Custom lineups keep their order and set counts from the first week. Bodyweight mode and low-readiness adjustments still apply. **Restore original routine** brings back the built-in order, introductory set limits and optional plate sorting.

- **Train → Weights** lists loaded exercises. Tap a lift to see its last set, heaviest set and history. Choose **Automatic** for history-based progression or **Fixed** for one shared weight across routines. The current equipment limit and plate setup apply to planned loads.
- Use **Set weight** in the workout player to type the actual load, reuse the last weight or save a new default. **Log set** records the displayed weight and reps. Paired dumbbells use kg per hand. Volume counts both hands and both sides where applicable.
- The Weights tab includes sets from paused workouts. The next weight reflects the unfinished set or the next scheduled target. Progression uses completed workouts and quick logs.
- Tap **+** beside a lift for sets performed outside the plan. Quick logs count toward strength, volume and training CSV exports. They do not complete a scheduled workout or advance the program streak.

- Choose a start date or restore a Repform v1 JSON backup. Use **Train** to reschedule a day, browse exercises or review sessions.
- Open a movement with a demo to rotate, scrub through frames or tap **Common mistake**. The models are illustrative.
- **Today → Start walk** starts a foreground sensor session. Pause, resume or finish from the notification. Today defaults to Repform walks and manual entries. You can use a Health Connect reading for today's goal while keeping both totals visible. Tap the step total to enter a walk, use a timer without a sensor, or open **Walk history & goals**. Set a daily step goal, rolling seven-day cardio target and optional step length. Distances based on step length are estimates. Times preserve seconds and exclude pauses. New walks split at midnight in the starting time zone. Sensor batches use their event timestamp. Stop requests a sensor flush and waits up to two seconds. A stale or incomplete final reading shows a warning.
- You can lock the screen while walking. Repform prefers wake-up sensors. Other sensors use a partial CPU wake lock while tracking, renewed with activity and released when stopped. This may use more battery. After 30 minutes without events the lock expires. Device power restrictions can interrupt tracking.
- On devices with a step counter, the first hardware reading establishes the baseline. The step detector is the fallback. Sensor updates can arrive in batches. Phones with neither sensor support manual minutes. Force-stopping the app interrupts tracking.
- **Body** has measurements, charts, photos and reports. **Nutrition** has servings, recipes and water. **Profile** has equipment, appearance, local data exports and update settings.
- **Profile → Workout alarm** schedules a local alarm notification with sound, dismiss and 10-minute snooze. Select weekdays or copy the current training days. Grant notifications and allow exact alarms for precise timing. Without exact access Android may delay it. Check notification channel sound and system settings. If you revoke exact access, reopen Repform to resume scheduling. Older foreground reminders stay foreground-only until saved here.
- Enable **Profile → Timers & stopwatch → Rest countdown** for a rest notification with +15 seconds, skip and a separate completion alert. Grant notification and exact alarm access. Android power management can delay background alerts. Hold and countdown cues run while Repform is open.
- The workout alarm can follow unstarted dates, adjust snooze duration and preview its next trigger. A weekday schedule stays independent of your plan.

## Local data

**Profile → Backups** can save a verified copy on the first save of each day, rotating through seven weekday slots. Automatic copies are off by default. These copies and the single pre-restore rollback file include photos and live in private app storage. They are lost on uninstall, storage erasure or phone loss.

Before changing phones, export a password-protected file to a separate location. The password cannot be recovered. Test it through **Restore backup** and cancel at the preview. You can omit progress photos and training notes. Plain JSON is available for compatibility and contains readable personal data. Replacement requires confirmation and overwrites the prior rollback copy.

## GitHub APK updates

Open **Profile → Offline & updates**. Checks are manual unless enabled for app launch. The optional check runs at most once per day after successful contact. It reads the latest public stable release from [be-fit](https://github.com/soumik15630m/be-fit/releases). No token is embedded.

The release contract uses a tag like `v1.0.1` and one phone APK named `Repform-2.apk`. The updater ignores the separate `Repform-Wear-2.apk` companion. The number in the filename must equal the APK version code and exceed the installed version code. The tag without the leading v must match the APK version name.

For a future authorized release, supply `REPFORM_STORE` as an absolute keystore path and set `REPFORM_PASSWORD`, `REPFORM_ALIAS` and `REPFORM_KEY_PASSWORD` in the build environment. Keep all signing material outside Git. An example local build follows.

```powershell
.\gradlew.bat assembleRelease -PbuildNumber=2 -PreleaseName=1.0.1
```

Without signing variables the release build is unsigned. Use a stable private release key from the first production installation onward. Development builds use the local Android debug key and cannot be updated in place by a differently signed production build. Building does not publish anything.

The updater checks the GitHub asset SHA-256 digest, package ID, version code, version name and signing certificates before opening the Android installer. Android controls install permission and final confirmation.

**Offline & updates** shows release notes, download size, estimated space and the last successful check. Wi-Fi-only APK downloads are optional. Resume uses a matching asset digest and HTTP byte range. A server returning the full file restarts the transfer. Reopening Repform rechecks the complete cached APK including its digest and signer. Android may clear the cache. Automatic prompts skip active workouts, timers, walks and dismissed versions. Manual checks still show skipped versions.

## Reference assets

The supplied Repform design provided the four WebP photos, fonts, Lucide paths, exercise instructions and food catalog. Embedded font and icon licenses are in `app/src/main/assets/licenses.txt`. The 31 pose files are app assets sampled from the supplied movement geometry. Each contains 101 positions per direction and form variant. The Kotlin renderer in `Figure.kt` projects and shades the 3D ellipsoids for the chosen camera angle. Runtime requires no browser, script engine or external model download.
