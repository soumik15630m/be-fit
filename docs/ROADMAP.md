# Repform improvement tracker

The 272 requests below preserve the order and wording of the 1.2.0 review. References to current behavior describe that baseline. The first ten overlap the detailed requests. Counts describe requests, not distinct features.

Implemented 258 · Verified 2 · Partial 0 · Open 0 · Verify 9 · Deferred 3

**Implemented** means the feature is available in 2.0.0. Physical device coverage is tracked separately. **Verified** records a completed test for the versions specified. **Partial** includes a note about remaining work. **Open** needs implementation or further review. **Verify** requires additional testing. **Deferred** covers shared services excluded from the local app.

### Changes in 2.0.0

- Rest countdowns support a protected Skip action with the screen off. Interrupted walks resume from the last reliable reading and ignore old sensor batches and commands.
- Choose Hindi or Bengali in setup or Profile. Exercise instructions, food search, timer cues and watch controls work without a pack. Optional packs translate additional phone text on device.
- Phone updates use `Repform-10.apk`. Install `Repform-Wear-10.apk` separately on a compatible watch.

### Checks for 2.0.0

- Both R8 APKs use version code 10 and retain the 1.8.0 signing certificate. Phone debug and release each passed 132 tests. Release lint reported no errors, six phone warnings and no watch findings.
- Phone APK SHA-256 is `6d536e219bb92a30786807ee2944d237fc190f2c7a7e37cfc3e3c8fe407ab67f`. Watch APK SHA-256 is `90dd8a5345f3ff2167f7f370269a3d7d2b337655c29f34622cc992414a116299`.

- The screen-off rest test exercises both notification actions without an open activity. Run the `LockScreenChecks` instrumentation with `-e disposable yes` on a disposable Android 14 emulator with the screen off, notifications enabled and precise alarm access. It checks the 15-second extension, stale taps, protected Skip and a full 90-second alert.
- To repeat the walk check, use the same instrumentation with `-e scenario walk` and launch Repform after the test exits. Save should record 80 steps and one minute. Repeat with Discard and reopen. The fixture cannot verify live motion events.
- Hindi and Bengali pack downloads and the original-text toggle were exercised on Android 14. Hardware speech recognition, watch interaction and vendor lock-screen restrictions still need device testing.

### Changes in 1.8.0

The two earlier partial requests (008 and 128) have additional recovery fixes. Real-device verification remains. Of 27 previously open items, 26 are implemented and one has partial support (252). See the individual notes for scope and limitations.

- Start an independent daily pedometer or choose optional GPS and device heart rate for one walk. Review routes and redact locations on GPX export.
- Use two-tap workout controls, new themes, independent units, private photo export, partner training, offline voice entry and local video comparison.
- Import CSV training logs, print an offline desktop training block and review watch logs after reconnection.
- Scan packaged foods, review new Health Connect permissions and choose exactly what to share. Health Connect writes, new sensors and paired device behavior still need hardware testing.
- Install the phone APK using the usual updater. The Wear OS APK is a separate installation for a compatible watch.

### Changes in 1.7.0

Three of five partial requests are implemented (204, 224 and 259). Two (008 and 128) have recovery improvements and still need real hardware. Of the 56 previously open requests, 29 are implemented. Each remaining request keeps its status below.

- Build multiweek plans, schedule multiple workouts on a date, repeat movements and program heavy sets, back-offs, drops, independent sides, warm-ups and circuits.
- Review prospective weight changes and the preceding sets. Plan a temporary lighter week and undo bulk edits.
- Use separate timers, save intervals and count laps. Choose cue volume and vibration, repeating alarms, walking targets and widget actions.
- Split and merge workouts or move a quick log after reviewing the result. Check weekly log coverage, use sport journals and attach personal exercise references. Capture progress photos in the app with live guides. Routine saves now reuse private JPEG files.

### Changes in 1.6.0

Of the five partial requests, 250 and 262 are implemented, 223 passed the migration test described below, and 008 and 128 still need physical hardware. Of 94 open requests, 35 are implemented and three are partial (204, 224 and 259).

- Choose a starter week, activity-only logging or personal routines. Customize Today, test a sample set and return to calendar selections.
- Keep location-specific weights and inventory. Preview changes to paused sessions, bodyweight swaps and plate counts. Pin exercises when shortening a session. Adjust individual muscles using left and right soreness ratings.
- Log past workouts, review long interruptions, save image cards and set named reminders. Android may limit notification buttons or delay delivery.
- Plan tomorrow’s meals, create a shopping list, enter optional label nutrients and review weekly targets. Journal export requires separate opt-in. Revisit habit history or compare progress photos side by side.

### Changes in 1.5.0

11 of the 14 earlier partial requests are now implemented, along with 38 of the 134 open requests. Two additional requests have partial implementations. The list includes overlapping requests and does not count each as a distinct feature.

- The three remaining earlier partial requests are 008 (locked rest delivery), 128 (sensor recovery after process death) and 223 (legacy migration with real photos and permissions). The new partial requests are 250 (form errors) and 262 (shareable workout cards).
- Training now keeps previous template versions, original set suggestions, result tags and per-location setup. Compare like-for-like sessions, examine muscle contributions and play both exercise poses at the same time.
- Charts add time ranges, data tables, goals and trailing averages. Daily tracking adds multiple weigh-ins, custom measurements, sleep times and personal ratings.
- Walking splits new sessions across dates, requests final sensor readings and checks for overlapping Health Connect intervals before writing when requested. A delayed counter batch is assigned to its event time. Physical accuracy and battery use remain unverified.
- Nutrition adds local spelling matches, meal suggestions, household portions, label details and editable recipe batches. Older recipes only include nutrient totals. Leftovers are estimates based on logged quantities.
- Other changes include launcher shortcuts, a walk tile, privacy and diagnostics screens, selective exports, storage retry and recovery previews for damaged backups.

### Changes in 1.4.0

48 previously partial requests and 30 open requests were implemented in 1.4.0. Six more open requests had partial implementations in 1.4.0.

- Training adds rotating routines, day and week copying, exercise variants and a fixed set entry row. Load controls support assistance, plate pairs, exercise increments and one-set overrides.
- Planning adds pauses, calendar views and export, date swaps, missed days and period comparisons.
- Walking adds optional auto-pause, step source selection and per-mode comparisons. Delayed sensor batches can reduce the estimated moving time.
- Food and water logs add targets, meal copying, editable drinks and timestamps. Backup merge preserves occupied dates. Updates support cached files, download resumption and Wi-Fi preferences.

### Validation boundaries

- The signed 1.8.0 phone and Wear OS APKs use R8, version code 9 and the same certificate as the 1.7.0 phone APK. Phone debug and release each passed 125 tests. Release lint reported zero errors, six phone warnings and no watch warnings.
- Phone APK SHA-256 is `f5983185d2bde67d6bdae08c43b022bc56e2653ad51412f9a712ae7fb4f099ea`. Watch APK SHA-256 is `3ac717864b19a2dfcee59f80b81064521e5c5f4c3ede31b9e37bd4522c13d98f`.

- The signed 1.7.0 R8 APK uses version code 8 and the same signing certificate as 1.6.0. Debug and release each passed 100 tests. Release lint reported zero errors and 7 warnings. APK SHA-256 is `86a483106b0837bd236462ab5cc0e30da936bb0879cc294ca8eb52f9db68a69b`.
- Android 14 emulator checks during this release included the virtual camera grid, five-second shutter, unsaved form fields after rotation, Next and Done, Save above the keyboard and concurrent clocks. Real sensor timing, launcher behavior, vendor power controls, audio mixing and third-party keyboards still need device testing.

- After publication, signed 1.5.0 found, downloaded and verified the public 1.6.0 APK via Profile → Offline & updates on a fresh Android 14 emulator. Android’s package installer upgraded to code 7. On reopening, a completed two-set workout (168 kg), the paused 2/4-set session, its 50-second rest and the synthetic JPEG remained visible. An independent anonymous download matched GitHub’s digest and the signed local file. The tag targets `c139d68`.

- The signed 1.6.0 R8 APK uses version code 7 and the same certificate as 1.5.0. Debug and release each passed 82 tests. Release lint reported zero errors and seven warnings. APK SHA-256 is `fec371fb0faca0949adf5c9a6cc6739590ad873e5397c7f051e0e19da4252af5`.

- Public 1.4.0 → 1.5.0 OTA passed on Android 14. The in-app updater found, downloaded and verified the GitHub release. Android installed version code 6. The running walk timer, one 10-rep set and 88 seconds of paused rest survived. An anonymous download matched the local APK and GitHub SHA-256.

- With notification permission enabled and exact-alarm access off, the emulator reported an active countdown with two actions and a wake-up alarm. The rest-complete notification appeared while the display was still asleep, after the 90-second target. This verifies delivery in that test, with no guarantee of precise timing. A separate test checked the unsaved-toggle warning.

- The signed 1.5.0 R8 build uses version code 6 and the same signing certificate as 1.4.0. All 68 unit tests passed in both debug and release. Release lint reported zero errors, five target or dependency version warnings and two storage estimate warnings. APK SHA-256 is `e92db283c91217d7c4145983c48feca194ded6332ea8d35e95bf1f5ab1ecd245`.

- On a temporary Android 14 emulator a direct upgrade from signed 1.4.0 retained a 250 ml drink and an active timer-only walk. The synchronized comparison rendered both poses. Logging a 10-rep set in compact mode started a 90-second rest. These checks do not cover a physical step sensor, Health Connect writes, full accessibility testing or manufacturer power restrictions.

- After publication, the signed 1.3.0 app on an Android 14 emulator found, downloaded and verified the public 1.4.0 APK. Android installed version code 5. The timer-only walk continued and a paused workout retained one 10-rep set and 88 seconds of rest. Resuming showed the corrected equipment label. An anonymous download matched the signed file and the GitHub digest. This test used sample data and did not exercise a physical sensor.

- The final 1.4.0 R8 build passed 54 release unit tests. Release lint reported zero errors, five version warnings and two storage estimation warnings. The APK uses version code 5 and the same signing certificate as 1.3.0. SHA-256 is `7817bf7a54a47eb7fc0133d7ccf0be07d43dc56492e4fb6094052a491ea76e25`.

- On an Android 14 emulator, upgrading the signed 1.3.0 app to the first 1.4.0 candidate retained the plan and running timer-only walk. The walk saved with 46 seconds. The water shortcut opened and the compact player logged a 10-rep set, started rest and paused the workout. This exposed a repeated equipment name in the rest preview, corrected before publication.

- In the previous release test, the signed 1.2.0 updater on an Android 14 emulator found 1.3.0, downloaded and verified the public APK and launched the Android installer. Android reported version code 4 after installation. A paused workout reopened with its 10-rep set and remaining rest time. The public download matched the signed build and GitHub digest `22b3533b419eca00c795cfb004bd22e18f420a16bef81adc31657f663ec5357c`. This test used sample records and did not cover a large training history.

- The 1.3.0 signed R8 build passed 37 release unit tests. Lint reported zero errors, five version warnings and two storage estimation warnings.
- On a temporary Android 14 emulator, a direct upgrade from signed 1.2.0 to 1.3.0 retained a 2,345-step sample log and a paused workout. The compact view opened, the timer-only walk continued across an app restart, and the daily backup verified and restored.

- Automated checks cover model behavior, training corrections and records, planning, walk calculations, alarms, protected backup round trips and release metadata. They do not simulate a physical step sensor.
- Test background delivery, accuracy, battery use and launcher behavior on real phones. Health Connect permissions and writes need independent device testing.
- No backend, account or additional dependency was introduced. Wear OS, scanning and automatic rep counting still need design and dependency review.

## My first ten priorities

- **001 · Implemented** — Correct a finished workout. If I type 80 kg instead of 8 kg, I need to fix that set in History and see the false record, volume and next suggested load corrected everywhere.
- **002 · Implemented** — Start an empty workout. Let me walk into a busy gym, add whatever is available, log multiple movements and save the result as a routine. Quick logs currently handle one weighted exercise at a time.
- **003 · Implemented** — Create my own exercise. I need to log a cable row or a specific machine today, even without a 3D demo. Give it a name, equipment, muscles, units and its own history.
- **004 · Implemented** — Give me a fast set table. Show previous weight × reps, today’s editable weight × reps, optional effort and a completion check on the same row. Keep the guided player as a choice.
- **005 · Implemented** — Let me build my actual program. Save named routines such as Upper A, Upper B and Full Body. Schedule any of them, repeat last week or run an ongoing rotation beyond the four fixed labels.
- **006 · Implemented** — Respect my rest days. Training Monday, Wednesday and Friday for four weeks should show 12 of 12 planned workouts. The current consecutive-day streak can reset every rest day.
- **007 · Implemented** — Tell me what “steps today” counts. Repform walks and manual entries are local. A separate Health Connect reading is available in Profile. Show the source, time and coverage beside the number.
- **008 · Implemented** — Make rest alerts dependable with the screen locked. A scheduled workout alarm exists. A 90-second rest between sets needs its own background alert and lock-screen controls. *After 1.8.0 the countdown has its own guarded Skip action even without a running activity. Exact and fallback alarms share a delivery guard. Android 14 screen-off instrumentation passed a 90-second alert, +15 s, stale action rejection and two-tap Skip. OEM lock screens, notification policy and battery restrictions still require hardware checks.*
- **009 · Implemented** — Protect my training history. Offer automatic, versioned backup and a tested recovery path before I change phones. The current full export is manual, unencrypted and includes progress photos.
- **010 · Implemented** — Give records one consistent meaning. A heavier single can trigger an alert but miss the summary. Drop sets can count in the summary while being excluded from alerts. Use the same definitions everywhere.

## First launch, goals and Today

- **011 · Implemented** — Offer three starting paths alongside restore. Let me follow the starter plan, bring my own routine or just track activity.
- **012 · Implemented** — Ask what matters to me, such as strength, muscle gain, consistency, mobility or walking. Let me skip personalization.
- **013 · Implemented** — Ask experience level and whether I want coaching or a quiet logbook.
- **014 · Implemented** — Use my available weekdays and time per session to propose a first week I can preview before committing.
- **015 · Implemented** — Set up equipment before the first weight suggestion. Offer bodyweight, fixed dumbbells and adjustable dumbbells directly.
- **016 · Implemented** — Choose kg or lb, cm or inches, km or miles, and ml or fl oz independently. Preserve original precision when switching. *Profile has independent selectors. Standard entry fields convert edits and numeric readouts convert for display. Stored records stay metric. Inventory lists, explicit metric tools, voice commands and exports keep their stated units.*
- **017 · Implemented** — Let me set a measurable goal with an optional date, edit it later and see progress from my actual starting point.
- **018 · Implemented** — Use “30 workouts” for custom splits. A three-day week stretches 30 sessions across roughly ten weeks.
- **019 · Implemented** — On rest days, lead with recovery or a walk. Put the next workout below with its actual date and a clear option to start early.
- **020 · Implemented** — After I finish, show what I achieved today before moving on to the next scheduled session.
- **021 · Implemented** — Pin, reorder or hide Today cards. Put steps, water, protein or my current lift first.
- **022 · Implemented** — Add quick actions for repeat workout, empty workout, weigh-in, add water and log a meal.
- **023 · Implemented** — Show the active equipment profile, expected duration and any automatic workout changes beside Start.
- **024 · Implemented** — Offer an optional sample workout that I can try without entering it into my history.
- **025 · Implemented** — Teach the first set, timer and undo controls in context. Let experienced users dismiss all tips.

## Exercise library and movement demonstrations

- **026 · Implemented** — Expand the 31 built-in exercises. Prioritize bench presses, barbell squats and deadlifts, pull-ups, dips, pulldowns, leg presses and cable movements.
- **027 · Implemented** — Add bands, kettlebells, machines, suspension trainers, weighted calisthenics, stretches and cardio equipment.
- **028 · Implemented** — Support weight × reps, assisted reps, added bodyweight load, time × load, distance × load, distance × time and plain counts.
- **029 · Implemented** — Keep variants distinct by grip, incline, stance, equipment and range of motion. Let me compare related variants without mixing records.
- **030 · Implemented** — Find common abbreviations and alternate spellings. “RDL” should find Romanian deadlift.
- **031 · Implemented** — Filter by equipment, primary and secondary muscle, movement pattern, difficulty and available space.
- **032 · Implemented** — Add favorites, recent exercises, frequently used moves and a separate personal library.
- **033 · Implemented** — Let me rename, archive, duplicate and merge custom exercises while previewing the effect on past logs.
- **034 · Implemented** — Rank substitutions by similar motion and muscles using available equipment. Explain what changes and preserve compatible targets.
- **035 · Implemented** — Let me permanently exclude a disliked exercise, temporarily avoid a movement or prefer a particular substitute.
- **036 · Implemented** — Rename “Form check” to “Common mistake” or “Compare form.” It shows an example and does not evaluate my movement.
- **037 · Implemented** — Show correct and common-error poses side by side at the same point in a repetition.
- **038 · Implemented** — Add pinch zoom, reset camera, left/right mirroring and remembered demo speed or angle.
- **039 · Implemented** — Add setup photos or diagrams for bench angle, seat height, cable position and grip, plus easier and harder variations. *Adjustable diagrams illustrate bench, seat, pulley and grip positions. Variations and available movement alternatives appear with each exercise.*
- **040 · Implemented** — Attach my own local reference video, photo or link to a movement. Keep personal media out of routine sharing by default. *Attach an image, video or HTTPS address in the exercise guide. Original media stays with the selected provider. Device references are excluded from backups and routine sharing.*

## Routine builder, programs and calendar

- **041 · Implemented** — Duplicate a routine, organize routines into folders, pin favorites and archive programs while keeping their history.
- **042 · Implemented** — Support rotating A/B days, alternating weeks, upper/lower, full body and flexible schedules without weekday assignments.
- **043 · Implemented** — Build multiweek blocks with distinct targets, easier weeks, optional test days and a clear end-of-block review. *Apply weekly percentages to upcoming dates, preview changes and review logged weeks and the optional final test. Extend the schedule first for longer blocks.*
- **044 · Implemented** — Allow the same movement twice, such as an opening strength block and a lighter finisher. Lift the 12-distinct-exercise restriction with a usable large-routine layout. *Use up to 48 slots including repeated movements, searchable by name, section and slot.*
- **045 · Implemented** — Program different loads, rep ranges, effort, tempo and rest for each set. Support a heavy top set followed by lighter sets.
- **046 · Implemented** — Add warm-up, main work, accessories and cooldown sections with optional or required moves.
- **047 · Implemented** — Select multiple exercises in one picker, drag to reorder, move a superset as a unit and undo a reorder.
- **048 · Implemented** — Copy one exercise, a block, a complete day or a week to another routine or date.
- **049 · Implemented** — Show estimated duration and weekly muscle coverage while I edit. Update them immediately when rest or set counts change.
- **050 · Implemented** — Preview which dates and custom days a template edit will affect. Save a revision I can revert.
- **051 · Implemented** — Offer a choice to keep a change for today, update the template or save a new routine after training.
- **052 · Implemented** — Move a single day without shifting everything after it. Offer swap, skip, move only and shift remaining as distinct choices.
- **053 · Implemented** — Schedule two sessions in one day, with separate start times, names and reminders. *Schedule independent extra workouts with one-off or weekday reminders. Open the named session from the calendar or its reminder.*
- **054 · Implemented** — Pause the plan for travel, illness or exams. Choose a return date without building up missed days.
- **055 · Implemented** — Keep a missed-workout queue visible. With a weekly split, the next upcoming date takes priority and older unfinished workouts can be easy to lose.
- **056 · Implemented** — Allow a new split to start on a chosen date. Switching from Friday-only to daily should let me start before the next Friday.
- **057 · Implemented** — Display scheduled and actual completion dates together when I train a day early or late.
- **058 · Implemented** — Show walks, other cardio, quick logs, partial workouts and scheduled sessions with distinct calendar symbols. Allow more than one marker per date.
- **059 · Implemented** — Add week and agenda views, month/year jump, configurable first day of week and an optional calendar export.
- **060 · Implemented** — Offer a choice at cycle end to repeat, continue, change programs or archive. Keep previous cycles browsable.

## Live session, weights and set types

- **061 · Implemented** — Add, remove, reorder or postpone exercises during a session. Let me return to a busy station later.
- **062 · Implemented** — Add or remove ordinary sets mid-workout. Allow an extra set even after the planned final set.
- **063 · Implemented** — Edit a specific earlier set while training, without undoing every subsequent set.
- **064 · Implemented** — Type reps directly, hold +/− to repeat, and move the keyboard to the next editable field.
- **065 · Implemented** — Copy the previous set, matching set from last time, or all remaining targets with one tap.
- **066 · Implemented** — Keep a one-set load override separate from “use for the remaining sets” and “change my exercise default.”
- **067 · Implemented** — Show the planned value and actual performance together. Distinguish untouched suggestions from confirmed results.
- **068 · Implemented** — Log different weights and reps for left and right sides. Permit an unfinished second side without doubling the logged volume. *Log separate loads and reps or seconds, including zero for the unfinished side. Corrections and training CSV preserve both values. Separate sides stay out of automatic increases.*
- **069 · Implemented** — Let quick logs handle push-ups, holds and mixed set values. Add several exercises to the same unscheduled session.
- **070 · Implemented** — Support independent warm-up sets and a warm-up calculator using available plate increments. Exclude warm-ups from working-set progression.
- **071 · Implemented** — Mark failure, partial reps, assisted reps, sets with as many reps as possible, and sets stopped early.
- **072 · Implemented** — Plan descending drop-set loads and reps in advance. Group the drops under their parent set and expose the full sequence in history.
- **073 · Implemented** — Extend two-exercise supersets to circuits with three or more movements, timed transitions, rounds and rest between rounds. *Expand stations into ordered slots with transition and round rest targets. Each station counts toward the 48-slot limit.*
- **074 · Implemented** — Offer rest-pause sets, cluster sets, pyramids, timed intervals and rounds completed in a time limit. *Generate editable set sequences. Timers include interval rounds and a manual round tally while a countdown runs.*
- **075 · Implemented** — Add set-specific notes, dated exercise notes and pinned setup cues. Keep old notes available when I change a cue.
- **076 · Implemented** — Show the next exercise, target weight and required equipment during rest so I can prepare.
- **077 · Implemented** — Offer a compact logbook mode that collapses the 3D demo. Keep the main log button within thumb reach while scrolling.
- **078 · Implemented** — Prevent accidental double logging and distinguish a skipped set from a successful set in the progress count.
- **079 · Implemented** — Make a timed hold offer the actual elapsed time as the logged result when stopped early.
- **080 · Implemented** — Let me log a workout I forgot yesterday with actual start time, duration and set details.
- **081 · Implemented** — Repeat a historic workout, including substitutions. Choose whether to use historic loads or today’s suggestions.
- **082 · Implemented** — At finish, list unlogged moves and offer to continue, save a partial session or intentionally finish early.
- **083 · Implemented** — Offer a workout summary with changes from the previous comparable session, personal records, active time, rest time and next targets.

## Central weight control and equipment profiles

- **084 · Implemented** — Show each exercise’s last regular set, top set, next target, target date, progression mode and available increment on one compact screen.
- **085 · Implemented** — Store separate defaults by location or machine. My home dumbbell limit should never replace my gym target.
- **086 · Implemented** — Allow more than two equipment profiles with names such as Studio, Travel and Office. Duplicate and edit them independently.
- **087 · Implemented** — Define fixed dumbbell racks by actual available weights, including missing pairs, instead of simulating them with adjustable plates.
- **088 · Implemented** — Add barbell and machine support with bar mass, collars, stack increments and per-side plate loading.
- **089 · Implemented** — Warn when a fixed exercise load exceeds the active equipment limit or gets rounded down. Display requested and achievable weight together.
- **090 · Implemented** — Preview a profile change during a paused session and let me preserve the current workout’s manually entered loads.
- **091 · Implemented** — Keep independent load settings for heavy and light days using the same exercise.
- **092 · Implemented** — Make increment steps configurable per exercise, including fractional plates. Add quick actions for one increment up or down.
- **093 · Implemented** — Show plates to add or remove from the previous set and which plates are already in use by a superset partner.
- **094 · Implemented** — Save machine seat, pin, bench angle and handle settings with an exercise at each location.
- **095 · Implemented** — Make “per hand,” “combined,” “added weight,” “assistance” and “unloaded” unambiguous on the input, summary and chart.
- **096 · Implemented** — When bodyweight alternatives collapse two movements into one, preview which moves, sets and paired exercises will disappear.
- **097 · Implemented** — Offer bulk weight edits with a preview and undo, including a temporary lighter week that leaves normal defaults intact. *Filter weights, preview bulk changes and undo before changing defaults again. Seven-day overrides leave fixed defaults intact.*

## Progression, effort and muscle recovery

- **098 · Implemented** — Leave effort unset until I report it. The player starts at two reps in reserve, which can be interpreted as performance evidence even if I never touch it.
- **099 · Implemented** — Offer optional perceived exertion (RPE), reps in reserve (RIR) or neither. Explain both scales with short examples.
- **100 · Implemented** — Keep an easy quick log, technique practice or partial workout from silently replacing the representative working weight for the next session.
- **101 · Implemented** — Choose a representative regular set when I vary loads. A lighter final set should not automatically become the starting weight for my next heavy day.
- **102 · Implemented** — Let me choose fixed, rep-first or weight-first progression, configurable increments and how many successful sessions trigger a change.
- **103 · Implemented** — Offer accept, keep, reduce or defer for each recommendation. Show the exact prior sets and equipment limits behind it.
- **104 · Implemented** — Track progress on timed holds, bodyweight exercises, assistance reductions and distance, alongside weighted lifts.
- **105 · Implemented** — Respond differently to a missed target, a new rep record, repeated stalls, a long break and a deliberate easy week. *A break over four weeks suppresses increases. The guide distinguishes missed ranges, rep bests, stalls and easy weeks.*
- **106 · Implemented** — Distinguish improving at a stable weight from a plateau. A heaviest-load chart can stay flat while reps climb from 6 to 12.
- **107 · Implemented** — Let me check soreness by muscle and side. A sore calf should not automatically reduce every upper-body movement to one set.
- **108 · Implemented** — Preview low-readiness adjustments and allow me to keep or edit the original session. Explain what changed and why.
- **109 · Implemented** — Keep today’s readiness adjustment out of distant workout previews unless I explicitly simulate it.
- **110 · Implemented** — Make map regions tappable. Show the exercises, dates and contribution of each set behind the color.
- **111 · Implemented** — Add weekly workload alongside time since last use. Keep perceived soreness separate and label the map as an estimate.
- **112 · Implemented** — Allow a time budget for today. Offer a shorter lineup that preserves pinned exercises and matches available equipment.

## Step counting, walking and cardio

- **113 · Implemented** — Add an opt-in all-day pedometer independent of starting a walk. Allow a preferred daily source such as phone or Health Connect. *Separate phone foreground counter, independent goal sources and stop and forget controls. Only the latest phone day is retained. Restart after reboot. Verify battery use and background delivery on hardware.*
- **114 · Implemented** — Set daily step and weekly active-minute goals. Track remaining steps, average pace toward the goal and a rolling seven-day total.
- **115 · Implemented** — When a walk is active, show session steps and today’s total together. The Today card currently switches between the two.
- **116 · Implemented** — Indicate “waiting for first reading,” “counting,” “paused” and “last update.” Distinguish a silent sensor from genuine zero steps.
- **117 · Implemented** — Add pause, resume, finish and discard to the live walk. Keep pause and resume available from the notification.
- **118 · Implemented** — Open the active walk directly when tapping the notification, even after the app has been closed or another tab is open.
- **119 · Implemented** — Offer a timer-only walk on phones without a step sensor. Today currently falls back to entering minutes by hand.
- **120 · Implemented** — Record a walk without location by default. Add optional GPS for a route, actual distance, pace, splits and elevation. *Optional precise GPS per sensor walk. Route review includes filtered samples, elevation, pace and kilometre splits. Standard walks request no location. Hardware accuracy and background behavior require field tests.*
- **121 · Implemented** — Estimate distance offline using an editable stride length. Clearly distinguish estimated distance from GPS distance.
- **122 · Implemented** — Offer indoor, outdoor and treadmill modes, manual distance correction and a user-controlled auto-pause option.
- **123 · Implemented** — Set a walk goal by time, distance or steps. Add optional halfway, lap and completion cues, including through headphones. *Goals support active minutes, steps and estimated metres. Sensor mode uses media cues. Timer-only mode supports minute goals with foreground cues. Hardware routing still needs testing.*
- **124 · Implemented** — Show a walk summary with steps, moving time, elapsed time, distance, cadence, pace and comparison to similar walks.
- **125 · Implemented** — Add a dedicated walk history with start and stop times, edits, deletion with undo, notes and weekly or monthly charts.
- **126 · Implemented** — Retain exact durations for short walks. A few seconds currently become at least one minute, which can distort totals and exports.
- **127 · Implemented** — Handle midnight explicitly. A walk from 23:55 to 00:15 currently credits every step and minute to the start date.
- **128 · Implemented** — Recover interrupted walks with their last reliable timestamp. Offer resume, save or discard before counting a potentially long inactive gap. *After 1.8.0, recovery checkpoints the last valid sensor time across midnight, excludes offline time and rejects pre-resume readings and commands. A cold Android 14 restore saved 80 synthetic steps and 01:00 from a five-minute interruption. Counter and detector resume tests used synthetic events. Hardware checks remain under 130–132.*
- **129 · Implemented** — Catch up on delayed sensor events before finalizing a walk. Surface uncertainty if the last reading is stale.
- **130 · Verify** — Compare a counted route with the display on, locked, in a pocket, under battery saver and after more than 30 idle minutes. Test both sensor types.
- **131 · Verify** — Test notification Stop after process recreation, permission loss, reboot and app update. Verify exactly one saved walk and no orphaned notification.
- **132 · Verify** — Measure battery drain on real phones with and without wake-up sensors. The fallback keeps the CPU awake for renewable intervals.
- **133 · Implemented** — Give cycling, running, rowing and other cardio their own fields for distance, intensity, intervals, elevation or machine resistance.
- **134 · Implemented** — Add optional heart-rate recording from supported devices, with a source label and gaps shown when the signal drops. *Device heart-rate sensor only, opt-in for a walk. Sample chart, range, source and gaps over 15 seconds. No Bluetooth chest strap integration. Real sensor testing remains.*

## Alarms, timers, notifications and widgets

- **135 · Implemented** — Support multiple named alarms. Let weekday sessions start at 7 a.m. and weekend sessions at 10 a.m.
- **136 · Implemented** — Offer an alarm that follows the actual plan. “Copy training days” currently takes a snapshot that can go stale after a split change.
- **137 · Implemented** — Skip reminders for completed sessions, planned rest, holidays and paused weeks. Offer “skip once” without disabling the schedule.
- **138 · Implemented** — Show the next alarm’s date, time, routine and timing precision. Warn if notifications, the alarm channel or precise timing are unavailable.
- **139 · Implemented** — Let me choose a brief reminder or a ringing alarm that continues until acknowledged, with a sensible timeout. *Request repeating workout alarms with a two-minute timeout. Android may silence repeats when notifications open.*
- **140 · Implemented** — Customize sound, vibration, snooze length and repeat limit. Let me test the selected settings before saving.
- **141 · Implemented** — Start today’s session, reschedule or mark a rest day directly from the reminder.
- **142 · Implemented** — Offer separate opt-in reminders for walking, water, meals, weigh-ins, progress photos and weekly reviews, with quiet hours.
- **143 · Implemented** — Give rest, hold, stopwatch and interval timers independent state. Starting one should not silently replace another.
- **144 · Implemented** — Add saved timer presets, multiple rounds, prepare countdown, interval names, laps and a final countdown cue. *Save named phases and rounds with preparation time. Stopwatch laps and final spoken cues are available. Interval cues run while the app is open.*
- **145 · Implemented** — Add −15 seconds alongside +15, restart the timer, and remember per-exercise rest preferences across routines.
- **146 · Implemented** — Offer lock-screen workout controls for next exercise, pause, resume, skip rest and undo, with protection against accidental taps. *Optional notification requires confirmation within ten seconds. Pending commands are invalidated on edits. Available while the workout is loaded with editors closed and full app lock off.*
- **147 · Implemented** — Let a widget start a walk, log a preferred serving of water with undo or resume the current workout in one tap.
- **148 · Implemented** — Make a compact widget, a weekly plan layout and a live walk layout. Show last refresh and hide sensitive values on request. *Select compact, week or live walk globally. Show refresh time, hide totals and refresh on sensor updates. Launcher verification is tracked in 149.*
- **149 · Verify** — Verify actual launcher placement, resizing, step freshness, midnight rollover and taps while editing an unsaved draft.
- **150 · Verify** — Verify real alarms after reboot, daylight-saving changes, travel, snooze, permission revocation and an app update. A test notification covers only delivery.

## History, personal records and progress charts

- **151 · Implemented** — Search history by exercise, routine, location, date range, note, workout type and personal record.
- **152 · Implemented** — Allow deletion of an accidental finished workout or quick log with undo. Ask whether to reopen the scheduled day.
- **153 · Implemented** — Split or merge sessions when interrupted, and move a quick log into the correct workout. *Preview changes to local history and undo immediately. Parent sets stay with their drops. Previous Health Connect exports are separate.*
- **154 · Implemented** — Add a personal records page with heaviest load, most reps at a load, best set volume, best session volume, longest hold and best distance.
- **155 · Implemented** — Show estimated one-rep max for suitable exercises, with the formula and contributing set visible. Keep estimates separate from actual lifts.
- **156 · Implemented** — Mark the previous record and the improvement amount on the exact set. Make alerts optional and keep a record timeline.
- **157 · Implemented** — Recalculate records in date order after a backdated entry. Separate initial baselines from genuine improvements.
- **158 · Implemented** — Compare this workout with the last comparable one side by side, including rest, effort, load and missed sets.
- **159 · Implemented** — Show weekly sets per muscle, frequency, rep distribution and effort alongside tonnage. Give bodyweight and timed work meaningful measures.
- **160 · Implemented** — Space chart points by elapsed time. The existing chart gives a one-day gap and a three-month gap equal horizontal space.
- **161 · Implemented** — Add labeled axes, units, dates with years, selectable ranges, target lines, rolling averages and an accessible data table.
- **162 · Implemented** — Distinguish an unlogged day from an explicit zero. Mark periods with incomplete measurement, food or step data. *Confirm empty food or step logs as zero. Coverage summaries and daily CSV distinguish incomplete data from missing entries.*
- **163 · Implemented** — Show calendar-week and rolling-week totals separately. Allow the user to choose a week start and compare equivalent periods.
- **164 · Implemented** — Show planned versus completed sessions, sets and minutes. Keep skipped, partial, early and extra sessions distinguishable.
- **165 · Implemented** — Replace a fixed 30-day text summary with selectable dates, changes from the prior period and an optional printable or shareable report.
- **166 · Implemented** — Make milestones match their labels. “30 days logged” currently checks for 30 sessions, which can occur on fewer distinct days.
- **167 · Implemented** — Add a weekly review with one concrete observation, the data supporting it and a choice to adjust next week.

## Health Connect, watches and other apps

- **168 · Implemented** — Show authorized Health Connect steps on Today and in trends, with an explicit choice of source and clear handling of overlaps.
- **169 · Implemented** — Keep manual and sensor activity traceable. Warn about overlapping imported records before counting equivalent activity twice.
- **170 · Implemented** — Read historical days on demand and allow an explicit date range. The current read displays only today’s aggregate.
- **171 · Implemented** — Offer optional sync after saving and when opening Repform. Keep manual sync available for users who prefer local control. *Optional open and successful-save triggers for new workouts and checked walks. Quick sync and manual controls remain available.*
- **172 · Implemented** — Show last successful sync, pending items, conflicts, last error and retry. Separate new, unchanged and failed records. *Local write history from 1.8 tracks new and unchanged activities, overlaps, failures and the last successful write. Repeat writes still need Android integration tests under 177.*
- **173 · Implemented** — Export accurate session start and end times including pauses. The current export adds active seconds to start time, shifting the end earlier after a break.
- **174 · Implemented** — Propagate approved edits and deletions to records Repform wrote. Give a preview and avoid changing records owned by other apps. *Review activity changes and approve individual updates or removals within the 30-day activity window. Only client IDs recorded as shared by this installation are eligible. Daily summaries require separate manual sharing.*
- **175 · Implemented** — Add optional import of workouts, body weight, sleep, heart rate and distance with separate permission controls for each data type. *Review sourced summaries by date and type with separate permissions. Save selected summaries in an independent journal. Duplicate imports are skipped. The journal stays separate from local exercise totals, automatic sync and portable backups.*
- **176 · Implemented** — Offer optional export of weight, hydration and nutrition with a precise list of fields and a review before sharing. *Separate permission and preview for each daily total. Weight uses a midnight date marker. Nutrition shares calories, protein, carbohydrates and fat.*
- **177 · Verify** — Verify repeat writes, denied access, partial failures and recovery after reinstall using test records. Reading a total does not validate writes.
- **178 · Implemented** — Add Wear OS logging, wrist rest cues and walk controls with offline reconciliation when phone and watch reconnect. *Separate signed watch companion for set logging, wrist rest vibration and sensor walk controls. Review queued logs on the phone. Duplicate receipt tests passed. No paired watch was available to test transfers or haptics.*
- **179 · Implemented** — Support importing and exporting recorded routes and activity files. Let users omit exact home and work locations. *Timestamped GPX walks can be imported and exported. Hide all points near both ends and optionally a third location, then preview the remaining path. GPX retains timestamps.*

## Food library, meals and nutrition goals

- **180 · Implemented** — Expand beyond 30 bundled foods. Cover regional Indian meals, common packaged foods, restaurant estimates and staple ingredients with source information. *130 offline foods, including 100 estimates with Indian Nutrient Databank and USDA IDs. Existing custom foods take precedence.*
- **181 · Implemented** — Use household portions such as roti, katori, glass, scoop and egg, with editable gram equivalents saved per food.
- **182 · Implemented** — Distinguish raw, dry, soaked, cooked and drained entries prominently. Let me save my own cooked yield for a batch.
- **183 · Implemented** — Set editable calorie, protein, carbohydrate and fat targets. Show remaining amounts, weekly averages and optional training-day targets.
- **184 · Implemented** — Add a quick entry for calories and protein when I know the totals but do not have a full recipe.
- **185 · Implemented** — Scan barcodes and nutrition labels with confirmation, serving-size checks and a manual fallback for unrecognized products. *Camera or photo input with bundled barcode and Latin recognition. Local product matching, editable grams and macros, explicit confirmation and manual fallback. Physical camera quality is untested.*
- **186 · Implemented** — Offer recent foods, favorites, meal-specific suggestions and remembered portions, including local names and spellings.
- **187 · Implemented** — Copy yesterday’s breakfast, an entire day or a saved meal. Adjust quantities before committing the copy.
- **188 · Implemented** — Group food entries under meals with subtotals. Allow custom meal names, timestamps and moving a serving to another day.
- **189 · Implemented** — Keep recipe ingredients, yield and servings editable. The current save keeps calculated nutrients per 100 g, losing the ingredient list.
- **190 · Implemented** — Let me edit or duplicate a custom food and choose whether the correction affects historical servings.
- **191 · Implemented** — Support batch cooking, portion by number of servings, leftovers and common additions such as cooking oil, milk and sauces.
- **192 · Implemented** — Track fiber, sugar, sodium and other nutrients where data exists. Use an unknown marker for missing values.
- **193 · Implemented** — Validate impossible serving and nutrient values, warn about apparent per-serving versus per-100-g mistakes and keep the original label visible.
- **194 · Implemented** — Pre-log tomorrow’s meals, mark planned food as eaten and create a shopping list from selected recipes.
- **195 · Implemented** — Mark a food day as complete or partial. Base weekly comparisons on days with comparable coverage.
- **196 · Implemented** — Offer optional weekly goal reviews using logged intake and weight trends, with transparent suggestions and explicit approval for changes.

## Hydration, body measurements, sleep and habits

- **197 · Implemented** — Set a daily water goal, favorite bottle sizes and one-tap repeat. Show progress on Today without opening Nutrition.
- **198 · Implemented** — Save individual drink entries with timestamps, undo last drink, corrections and a seven-day trend instead of only a running total.
- **199 · Implemented** — Support different beverage types and optional caffeine tracking without counting the same drink twice.
- **200 · Implemented** — Add user-defined measurements, left/right arm and thigh entries, neck, shoulders and calves. Include instructions for consistent measuring.
- **201 · Implemented** — Keep multiple weigh-ins per day with a choice of which reading contributes to the trend.
- **202 · Implemented** — Show goal progress, moving averages and changes over comparable periods. Warn before accepting an unusually large jump.
- **203 · Implemented** — Add optional measurement notes, source, time of day and context such as post-workout or travel.
- **204 · Implemented** — Allow past dates for photos, pose labels, albums, a private camera shortcut and alignment guides for repeat shots. *An in-app camera provides a live grid, lens switch on supported phones and optional five-second shutter. Capture uses preview resolution. Confirm quality on physical cameras.*
- **205 · Implemented** — Add side-by-side comparisons, zoom, matching crop and optional measurement overlays alongside the existing swipe comparison.
- **206 · Implemented** — Offer photo-only lock, blur previews, face cropping and selective sharing with metadata removed. *Separate device authentication for photos, tap-to-reveal blur, manual face crop and single-image PNG export without original metadata.*
- **207 · Implemented** — Log bedtime, wake time, naps and nights spanning dates. Distinguish no entry from an explicit rating.
- **208 · Implemented** — Add optional stress, mood, fatigue and muscle-specific feedback with a personal baseline and trend view.
- **209 · Implemented** — Let me create, rename and archive habits, choose weekdays, set quantity targets and mark a habit inapplicable for a day.
- **210 · Implemented** — Allow past habit edits, individual streaks and a weekly completion grid. The current four fixed checkboxes cover only a narrow set of routines.
- **211 · Implemented** — Offer an optional private journal, with hideable fields for personal context and full control over inclusion in exports.

## Backups, migration and privacy

- **212 · Implemented** — Offer encrypted exports, a clear recovery explanation and an option to leave photos or private notes out of a backup.
- **213 · Implemented** — Show last backup date, size, location and verification status. Remind me after a long period without a backup.
- **214 · Implemented** — Before restoring, show a comparison of what I have and what the backup contains, including schedules, custom weights, photos and settings.
- **215 · Implemented** — Offer merge, selective restore and replacement. Detect duplicates and keep a rollback copy before replacement.
- **216 · Implemented** — Make invalid backups actionable. Explain which record is invalid, preserve existing data and offer a safe way to recover valid entries.
- **217 · Implemented** — Import workout spreadsheets and common tracker exports. Preview exercise mapping, unit conversions, duplicate handling and rejected rows. *CSV, semicolon and TSV, including common Strong and Hevy headers. Map names and review rejected rows, pounds and duplicates. Export binary spreadsheets to CSV first.*
- **218 · Implemented** — Export routines, individual activities, food servings, recipe details and record timelines separately, with date-range selection.
- **219 · Deferred** — Offer optional multi-device sync with conflict review and offline changes queued. Keep the full local experience available without an account.
- **220 · Implemented** — Add biometric or app PIN lock, optional auto-lock, hidden recent-app previews and private notification text. *Android strong biometrics or device credentials, optional relock, secure previews and private notification wording. Lock settings stay on the device.*
- **221 · Implemented** — Add a privacy center listing stored data, permissions, public update requests, Health Connect access and exactly what leaves the device.
- **222 · Implemented** — Allow selective erasure by date or category and full local reset, with explicit confirmation and a backup offer. *Preview chosen categories and dates, offer backup, type ERASE or RESET explicitly. Private backup copies and partner histories survive selective erasure. External exports and shared records survive reset.*
- **223 · Verified** — Test round trips from older versions with photos, a paused session, timers, disabled permissions, custom days, drops and exercise notes. *Signed Android 14 upgrades used synthetic legacy data. The 1.7.0 to 1.8.0 candidate upgrade retained the 168 kg workout, paused Push session at 00:50 and JPEG. The photo and light theme remained after a cold start. Earlier 1.5.0 through 1.7.0 upgrades covered custom days, drops and notes.*

## Reliability, battery and updates

- **224 · Implemented** — Keep progress photos out of the frequent save path. The current save serializes the whole store, including photo data, before the background write. *The first successful save writes verified private JPEG files before committing the atomic index. Unchanged saves reuse references. Portable and recovery copies retain embedded photos.*
- **225 · Implemented** — Ensure a saved checkmark means data reached durable storage. Surface unsaved changes and offer retry if storage is full.
- **226 · Implemented** — Recover unsaved routine, food, settings and note drafts after screen rotation, app switching or an interrupted permission dialog. *In-memory forms survive rotation, app switching and permission prompts. Android process termination still loses uncommitted edits.*
- **227 · Implemented** — Detect a stale active workout after a long interruption. Ask when it really ended before showing a ten-hour workout.
- **228 · Implemented** — Protect elapsed time against manual clock changes. Keep local workout dates predictable across time zones and midnight. *Same-boot wall-clock correction for live sessions and workout timers. The start day follows the session through midnight and travel. Reboot and backup import reset the anchor.*
- **229 · Verify** — Profile startup, set logging, scrolling and report generation with several years of data and many photos. Check slower Android phones too.
- **230 · Verify** — Verify simultaneous walking, rest timers, music, phone calls and notifications. Make sure ending one task leaves the others intact.
- **231 · Implemented** — Show the installed and available version, release notes, download size, last successful check and required free space together.
- **232 · Implemented** — Show download progress, cancel, retry, resume and optional Wi-Fi-only downloads. Keep a verified package ready after the app reopens.
- **233 · Implemented** — Tell me whether an update failed because of connectivity, rate limits, storage, verification, install permission or cancellation.
- **234 · Implemented** — Avoid opening a surprise update dialog during a workout. Pause interruptions until the session ends.
- **235 · Implemented** — Offer “remind me later,” skip this version, a pre-update backup and brief release notes after installation.
- **236 · Verified** — Test the full in-app download and Android installer journey from the previous signed release with saved history and a paused workout. Public asset verification covers only part of that path. *Each published upgrade from 1.2.0 through 2.0.0 passed on the Android 14 emulator. From 1.8.0 the updater selected and verified the public phone APK alongside the separate Wear OS asset. Android’s package installer installed 2.0.0 (code 10). The 168 kg workout, paused session at 2 of 4 sets, 00:50 rest and synthetic JPEG survived a cold restart. Anonymous downloads of both APKs matched local SHA-256 values and GitHub digests. The release tag targets `8e0dd1a`.*
- **237 · Implemented** — Include an optional diagnostics report that strips names, photos, health values and notes. Preview the report before sharing.

## Small usability and accessibility fixes

- **238 · Implemented** — Make the main workout action reachable one-handed on a large phone. Allow the user to choose whether the keypad stays open.
- **239 · Implemented** — Increase the touch area of small timer, reorder, pencil, calendar and delete icons. Add screen-reader labels that describe actions.
- **240 · Implemented** — Avoid icon names such as “Repeat2” or “ChevronDown” as spoken labels. Announce the exercise and the effect of a tap.
- **241 · Implemented** — Give charts, the weekly plan, the recovery map and progress rings spoken summaries and text equivalents.
- **242 · Implemented** — Add distinct shapes or labels for logged, planned, missed and selected dates. Keep calendar meaning readable without color.
- **243 · Verify** — Test large fonts, TalkBack, switch controls, narrow screens, landscape, tablets, foldables and split-screen keyboard overlap.
- **244 · Implemented** — Offer a light theme, system theme and high contrast alongside the existing dark, AMOLED and accent options. *Light, dark, system, high contrast and AMOLED with accent options. Demos and cover photos keep dark backdrops.*
- **245 · Implemented** — Let reduced motion also minimize transitions, auto-playing cues and background rendering. Keep manual demo playback available.
- **246 · Implemented** — Remember the selected tab, scroll position, search text, last exercise and active filters after opening details and returning. *Training tabs, scroll position, searches and exercise filters stay in memory during navigation. Calendar and detail sheets retain their position. This does not cover process death.*
- **247 · Implemented** — Make Back return to the previous screen when I open a workout from the calendar. Preserve the selected month and date.
- **248 · Implemented** — Add a consistent close-one-level action and warn before closing a stack of dialogs containing unsaved edits.
- **249 · Implemented** — Offer undo after deleting a meal, water entry, activity, photo or routine item. Keep confirmations for irreversible changes.
- **250 · Implemented** — Highlight invalid fields, explain why Save is disabled and keep entered values after an error. *Shared inline errors and screen-reader feedback cover numeric and time inputs. Combined rules have instructions, and the measurement warning keeps edits in place.*
- **251 · Implemented** — Follow system date format, first weekday, decimal separator and 12/24-hour clock. Show the year on older history entries. *Regional dates, system time pickers, regional decimal display and configurable system first weekday. Stored and exported machine-readable values use canonical formats.*
- **252 · Implemented** — Localize labels, food aliases, timer speech and exercise instructions. Let users choose regional languages and retain English exercise names for search. *Setup and Profile offer English, Hindi and Bengali. Bundled names cover 130 foods and 74 exercises, with English search retained. All 93 guided steps, 31 form warnings, breath cues, timer prompts and watch controls are bundled. Optional Wi-Fi packs translate additional phone text locally with an original-text toggle. Some results can fall back to English. On-device dictation and speech require compatible language support.*
- **253 · Implemented** — Use consistent labels across screens, including “muscle workload” versus “recovery map,” singular set counts and “completed” versus “skipped.”
- **254 · Implemented** — Add clearer empty states with a direct action such as log first set, create exercise, pick a split or connect steps.
- **255 · Implemented** — Add a help glossary for reps in reserve, effort ratings, estimated max, volume, supersets, drop sets and the meaning of each chart.
- **256 · Implemented** — Give first-time permission prompts a short purpose, a fallback and a direct route to system settings after denial.
- **257 · Implemented** — Customize cue volume, vibration pattern and spoken countdown separately. Keep music playback smooth during alerts. *Change in-app media cue volume, vibration pattern and spoken countdown separately. Playback mixing and headset behavior still need hardware checks.*
- **258 · Implemented** — Offer app-icon long-press shortcuts for walk, log workout, water and weigh-in, plus an optional Quick Settings tile.
- **259 · Implemented** — Support keyboard Next and Done consistently, select existing numbers on focus and keep the save button above the keyboard. *Sheet fields register Next and Done, select focused numbers and dock the primary form action above the IME. Third-party keyboards remain a device test.*
- **260 · Implemented** — Let me choose a quiet mode with no congratulatory pop-ups, streak pressure, food totals or progress photos.

## Sharing, coaching and advanced tools

- **261 · Implemented** — Share a routine by file, link or QR code with a preview of exercises, equipment and targets. Exclude actual lift history and notes by default.
- **262 · Implemented** — Create a shareable workout or record card with optional hidden weights, dates, locations and body measurements. *Save the preview as PNG. Profiles, weights and dates are off by default. Notes and measurements are always omitted.*
- **263 · Deferred** — Allow private challenges with friends, shared weekly goals and optional reactions. Keep social participation opt-in.
- **264 · Deferred** — Provide a coach view with explicitly selected data, time-limited access, revocation and individual feedback.
- **265 · Implemented** — Offer curated starter templates by experience, equipment, schedule and time, each with a preview and substitutions. *Setup previews the first week, shows bodyweight options and adapts the starter template to the selected equipment, goal, experience and time.*
- **266 · Implemented** — Add a separate partner mode with independent weights, turns, rest timers and private histories. *Alternating sets, per-partner loads and rest clocks with separate password-protected histories. Current entries are shared on screen. Finish before leaving the sheet.*
- **267 · Implemented** — Offer desktop routine editing and printable training sheets for planning a full block at once. *Export an offline editable HTML cycle and printable training sheets. Import selected date overrides with stale-plan and validation checks.*
- **268 · Implemented** — Add optional audio-only workouts and voice entry with a spoken readback before saving. *Guided English, Hindi and Bengali prompts and confirmed set readback using on-device recognition on supported Android 12+ phones. Requires foreground use. Holds and independent side entries use manual controls.*
- **269 · Implemented** — Support optional video comparison against my earlier sets, with synchronized playback, frame stepping and manual annotations. *Silent synchronized slow review from two local clips. Step by reference frame, shift alignment and export timestamped notes. Variable frame rates can drift.*
- **270 · Implemented** — Explore automatic rep counting only for supported movements, with an editable count and a clear indication of uncertain results. *Experimental bodyweight squat counter using a waist-mounted phone. Explicit review before using the estimate. Synthetic motion tests only.*
- **271 · Implemented** — Add optional training journals for endurance routes, race preparation or sports-specific drills if those audiences become a priority. *The private journal has dated route, race and drill entries with previous and next entry navigation.*
- **272 · Implemented** — Consider a coach-style weekly explanation only after corrections, data completeness and record definitions are dependable. Let me review every proposed change. *A local weekly explanation shows working-set changes, outstanding sessions, records and effort. Load decisions require review.*
