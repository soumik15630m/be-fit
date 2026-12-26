# Repform 1.3.0 improvement tracker

The 272 requests below preserve the order and wording of the 1.2.0 review. References to current behavior describe that baseline. The first ten overlap the detailed requests. Counts describe requests, not distinct features.

Implemented 33 · Verified 1 · Partial 56 · Open 170 · Verify 9 · Deferred 3

**Implemented** means the feature ships in this increment. Physical device coverage is tracked separately. **Partial** includes a note about remaining work. **Open** needs implementation or further review. **Verify** requires additional testing. **Deferred** covers shared services excluded from the local app.

### Validation boundaries

- After publication, the signed 1.2.0 updater on an Android 14 emulator found 1.3.0, downloaded and verified the public APK and launched the Android installer. Android reported version code 4 after installation. A paused workout reopened with its 10-rep set and remaining rest time. The public download matched the signed build and GitHub digest `22b3533b419eca00c795cfb004bd22e18f420a16bef81adc31657f663ec5357c`. This test used sample records and did not cover a large training history.

- The signed R8 build passed 37 release unit tests. Lint reported zero errors, five version warnings and two storage estimation warnings.
- On a temporary Android 14 emulator, a direct upgrade from signed 1.2.0 retained a 2,345-step sample log and a paused workout. The compact view opened, the timer-only walk continued across an app restart, and the daily backup verified and restored.

- Automated checks cover model behavior, training corrections and records, planning, walk calculations, alarms, protected backup round trips and release metadata. They do not simulate a physical step sensor.
- Test background delivery, accuracy, battery use and launcher behavior on real phones. Health Connect permissions and writes need independent device testing.
- No backend, account or additional dependency was introduced. Wear OS, scanning and automatic rep counting still need design and dependency review.

## My first ten priorities

- **001 · Implemented** — Correct a finished workout. If I type 80 kg instead of 8 kg, I need to fix that set in History and see the false record, volume and next suggested load corrected everywhere.
- **002 · Implemented** — Start an empty workout. Let me walk into a busy gym, add whatever is available, log multiple movements and save the result as a routine. Quick logs currently handle one weighted exercise at a time.
- **003 · Implemented** — Create my own exercise. I need to log a cable row or a specific machine today, even without a 3D demo. Give it a name, equipment, muscles, units and its own history.
- **004 · Partial** — Give me a fast set table. Show previous weight × reps, today’s editable weight × reps, optional effort and a completion check on the same row. Keep the guided player as a choice. *Compact inputs and copy actions are available. Keep the prior result visible on the same row.*
- **005 · Partial** — Let me build my actual program. Save named routines such as Upper A, Upper B and Full Body. Schedule any of them, repeat last week or run an ongoing rotation beyond the four fixed labels. *Named weekly scheduling works in 30-workout cycles. Add flexible rotation and week duplication.*
- **006 · Implemented** — Respect my rest days. Training Monday, Wednesday and Friday for four weeks should show 12 of 12 planned workouts. The current consecutive-day streak can reset every rest day.
- **007 · Partial** — Tell me what “steps today” counts. Repform walks and manual entries are local. A separate Health Connect reading is available in Profile. Show the source, time and coverage beside the number. *Local totals and sensor timestamps are labeled. Add Health Connect coverage and reading time on Today.*
- **008 · Partial** — Make rest alerts dependable with the screen locked. A scheduled workout alarm exists. A 90-second rest between sets needs its own background alert and lock-screen controls. *Opt-in alerts with extend and skip actions are implemented. Verify delivery under lock and power restrictions.*
- **009 · Implemented** — Protect my training history. Offer automatic, versioned backup and a tested recovery path before I change phones. The current full export is manual, unencrypted and includes progress photos.
- **010 · Implemented** — Give records one consistent meaning. A heavier single can trigger an alert but miss the summary. Drop sets can count in the summary while being excluded from alerts. Use the same definitions everywhere.

## First launch, goals and Today

- **011 · Open** — Offer three starting paths alongside restore. Let me follow the starter plan, bring my own routine or just track activity.
- **012 · Open** — Ask what matters to me, such as strength, muscle gain, consistency, mobility or walking. Let me skip personalization.
- **013 · Open** — Ask experience level and whether I want coaching or a quiet logbook.
- **014 · Open** — Use my available weekdays and time per session to propose a first week I can preview before committing.
- **015 · Open** — Set up equipment before the first weight suggestion. Offer bodyweight, fixed dumbbells and adjustable dumbbells directly.
- **016 · Open** — Choose kg or lb, cm or inches, km or miles, and ml or fl oz independently. Preserve original precision when switching.
- **017 · Open** — Let me set a measurable goal with an optional date, edit it later and see progress from my actual starting point.
- **018 · Implemented** — Use “30 workouts” for custom splits. A three-day week stretches 30 sessions across roughly ten weeks.
- **019 · Open** — On rest days, lead with recovery or a walk. Put the next workout below with its actual date and a clear option to start early.
- **020 · Open** — After I finish, show what I achieved today before moving on to the next scheduled session.
- **021 · Open** — Pin, reorder or hide Today cards. Put steps, water, protein or my current lift first.
- **022 · Partial** — Add quick actions for repeat workout, empty workout, weigh-in, add water and log a meal. *Free workouts and repeat actions are available. Complete the Today shortcuts.*
- **023 · Open** — Show the active equipment profile, expected duration and any automatic workout changes beside Start.
- **024 · Open** — Offer an optional sample workout that I can try without entering it into my history.
- **025 · Open** — Teach the first set, timer and undo controls in context. Let experienced users dismiss all tips.

## Exercise library and movement demonstrations

- **026 · Implemented** — Expand the 31 built-in exercises. Prioritize bench presses, barbell squats and deadlifts, pull-ups, dips, pulldowns, leg presses and cable movements.
- **027 · Partial** — Add bands, kettlebells, machines, suspension trainers, weighted calisthenics, stretches and cardio equipment. *More equipment choices are available. Expand exercise coverage for each type.*
- **028 · Partial** — Support weight × reps, assisted reps, added bodyweight load, time × load, distance × load, distance × time and plain counts. *Rep, timed, per-side and external load options are available. Extend the remaining modes.*
- **029 · Partial** — Keep variants distinct by grip, incline, stance, equipment and range of motion. Let me compare related variants without mixing records. *Users can create separate custom variants. Add structured variant attributes.*
- **030 · Partial** — Find common abbreviations and alternate spellings. “RDL” should find Romanian deadlift. *Initials work. Add aliases and alternate spellings.*
- **031 · Partial** — Filter by equipment, primary and secondary muscle, movement pattern, difficulty and available space. *Equipment and muscle search are available. Extend the filters.*
- **032 · Partial** — Add favorites, recent exercises, frequently used moves and a separate personal library. *Favorites, recent and personal exercises are available. Add frequency ranking.*
- **033 · Partial** — Let me rename, archive, duplicate and merge custom exercises while previewing the effect on past logs. *Rename, duplicate and archive are available. Add a history-preserving merge.*
- **034 · Open** — Rank substitutions by similar motion and muscles using available equipment. Explain what changes and preserve compatible targets.
- **035 · Open** — Let me permanently exclude a disliked exercise, temporarily avoid a movement or prefer a particular substitute.
- **036 · Implemented** — Rename “Form check” to “Common mistake” or “Compare form.” It shows an example and does not evaluate my movement.
- **037 · Open** — Show correct and common-error poses side by side at the same point in a repetition.
- **038 · Open** — Add pinch zoom, reset camera, left/right mirroring and remembered demo speed or angle.
- **039 · Open** — Add setup photos or diagrams for bench angle, seat height, cable position and grip, plus easier and harder variations.
- **040 · Open** — Attach my own local reference video, photo or link to a movement. Keep personal media out of routine sharing by default.

## Routine builder, programs and calendar

- **041 · Partial** — Duplicate a routine, organize routines into folders, pin favorites and archive programs while keeping their history. *Named routines can be duplicated. Add folders and pins.*
- **042 · Partial** — Support rotating A/B days, alternating weeks, upper/lower, full body and flexible schedules without weekday assignments. *Named weekly templates are available. Add alternating weeks and independent rotations.*
- **043 · Open** — Build multiweek blocks with distinct targets, easier weeks, optional test days and a clear end-of-block review.
- **044 · Open** — Allow the same movement twice, such as an opening strength block and a lighter finisher. Lift the 12-distinct-exercise restriction with a usable large-routine layout.
- **045 · Open** — Program different loads, rep ranges, effort, tempo and rest for each set. Support a heavy top set followed by lighter sets.
- **046 · Open** — Add warm-up, main work, accessories and cooldown sections with optional or required moves.
- **047 · Partial** — Select multiple exercises in one picker, drag to reorder, move a superset as a unit and undo a reorder. *Multi-select and reorder controls are available. Add drag gestures.*
- **048 · Partial** — Copy one exercise, a block, a complete day or a week to another routine or date. *Whole workouts can become named templates. Add block and week copy.*
- **049 · Open** — Show estimated duration and weekly muscle coverage while I edit. Update them immediately when rest or set counts change.
- **050 · Open** — Preview which dates and custom days a template edit will affect. Save a revision I can revert.
- **051 · Partial** — Offer a choice to keep a change for today, update the template or save a new routine after training. *Day edits and recurring edits are separate. Add an explicit choice in the live editor.*
- **052 · Open** — Move a single day without shifting everything after it. Offer swap, skip, move only and shift remaining as distinct choices.
- **053 · Open** — Schedule two sessions in one day, with separate start times, names and reminders.
- **054 · Open** — Pause the plan for travel, illness or exams. Choose a return date without building up missed days.
- **055 · Open** — Keep a missed-workout queue visible. With a weekly split, the next upcoming date takes priority and older unfinished workouts can be easy to lose.
- **056 · Implemented** — Allow a new split to start on a chosen date. Switching from Friday-only to daily should let me start before the next Friday.
- **057 · Open** — Display scheduled and actual completion dates together when I train a day early or late.
- **058 · Open** — Show walks, other cardio, quick logs, partial workouts and scheduled sessions with distinct calendar symbols. Allow more than one marker per date.
- **059 · Open** — Add week and agenda views, month/year jump, configurable first day of week and an optional calendar export.
- **060 · Partial** — Offer a choice at cycle end to repeat, continue, change programs or archive. Keep previous cycles browsable. *New 30-workout cycles are available. Extend the end-of-cycle choices.*

## Live session, weights and set types

- **061 · Implemented** — Add, remove, reorder or postpone exercises during a session. Let me return to a busy station later.
- **062 · Partial** — Add or remove ordinary sets mid-workout. Allow an extra set even after the planned final set. *Change the remaining set count in the lineup. Check every final-set path.*
- **063 · Implemented** — Edit a specific earlier set while training, without undoing every subsequent set.
- **064 · Partial** — Type reps directly, hold +/− to repeat, and move the keyboard to the next editable field. *Direct numeric entry is available. Add repeat and keyboard navigation.*
- **065 · Partial** — Copy the previous set, matching set from last time, or all remaining targets with one tap. *Previous and historic set copy are available. Add bulk fill.*
- **066 · Open** — Keep a one-set load override separate from “use for the remaining sets” and “change my exercise default.”
- **067 · Open** — Show the planned value and actual performance together. Distinguish untouched suggestions from confirmed results.
- **068 · Open** — Log different weights and reps for left and right sides. Permit an unfinished second side without doubling the logged volume.
- **069 · Implemented** — Let quick logs handle push-ups, holds and mixed set values. Add several exercises to the same unscheduled session.
- **070 · Open** — Support independent warm-up sets and a warm-up calculator using available plate increments. Exclude warm-ups from working-set progression.
- **071 · Open** — Mark failure, partial reps, assisted reps, sets with as many reps as possible, and sets stopped early.
- **072 · Open** — Plan descending drop-set loads and reps in advance. Group the drops under their parent set and expose the full sequence in history.
- **073 · Open** — Extend two-exercise supersets to circuits with three or more movements, timed transitions, rounds and rest between rounds.
- **074 · Open** — Offer rest-pause sets, cluster sets, pyramids, timed intervals and rounds completed in a time limit.
- **075 · Partial** — Add set-specific notes, dated exercise notes and pinned setup cues. Keep old notes available when I change a cue. *Set notes are available. Add dated notes and pinned settings.*
- **076 · Partial** — Show the next exercise, target weight and required equipment during rest so I can prepare. *Next name and weight are shown. Add explicit equipment details.*
- **077 · Partial** — Offer a compact logbook mode that collapses the 3D demo. Keep the main log button within thumb reach while scrolling. *Compact mode is available. Keep the log action fixed while scrolling.*
- **078 · Implemented** — Prevent accidental double logging and distinguish a skipped set from a successful set in the progress count.
- **079 · Implemented** — Make a timed hold offer the actual elapsed time as the logged result when stopped early.
- **080 · Open** — Let me log a workout I forgot yesterday with actual start time, duration and set details.
- **081 · Implemented** — Repeat a historic workout, including substitutions. Choose whether to use historic loads or today’s suggestions.
- **082 · Partial** — At finish, list unlogged moves and offer to continue, save a partial session or intentionally finish early. *Early finish now lists outstanding work. Add separate completion reasons.*
- **083 · Open** — Offer a workout summary with changes from the previous comparable session, personal records, active time, rest time and next targets.

## Central weight control and equipment profiles

- **084 · Open** — Show each exercise’s last regular set, top set, next target, target date, progression mode and available increment on one compact screen.
- **085 · Open** — Store separate defaults by location or machine. My home dumbbell limit should never replace my gym target.
- **086 · Open** — Allow more than two equipment profiles with names such as Studio, Travel and Office. Duplicate and edit them independently.
- **087 · Open** — Define fixed dumbbell racks by actual available weights, including missing pairs, instead of simulating them with adjustable plates.
- **088 · Partial** — Add barbell and machine support with bar mass, collars, stack increments and per-side plate loading. *Barbell and machine movements are available. Add equipment-specific loading.*
- **089 · Open** — Warn when a fixed exercise load exceeds the active equipment limit or gets rounded down. Display requested and achievable weight together.
- **090 · Open** — Preview a profile change during a paused session and let me preserve the current workout’s manually entered loads.
- **091 · Open** — Keep independent load settings for heavy and light days using the same exercise.
- **092 · Open** — Make increment steps configurable per exercise, including fractional plates. Add quick actions for one increment up or down.
- **093 · Open** — Show plates to add or remove from the previous set and which plates are already in use by a superset partner.
- **094 · Open** — Save machine seat, pin, bench angle and handle settings with an exercise at each location.
- **095 · Open** — Make “per hand,” “combined,” “added weight,” “assistance” and “unloaded” unambiguous on the input, summary and chart.
- **096 · Open** — When bodyweight alternatives collapse two movements into one, preview which moves, sets and paired exercises will disappear.
- **097 · Open** — Offer bulk weight edits with a preview and undo, including a temporary lighter week that leaves normal defaults intact.

## Progression, effort and muscle recovery

- **098 · Implemented** — Leave effort unset until I report it. The player starts at two reps in reserve, which can be interpreted as performance evidence even if I never touch it.
- **099 · Partial** — Offer optional perceived exertion (RPE), reps in reserve (RIR) or neither. Explain both scales with short examples. *Effort can be left blank. Extend rating scales.*
- **100 · Partial** — Keep an easy quick log, technique practice or partial workout from silently replacing the representative working weight for the next session. *Quick logs and lighter closing sets have safeguards. Add an explicit practice classification.*
- **101 · Implemented** — Choose a representative regular set when I vary loads. A lighter final set should not automatically become the starting weight for my next heavy day.
- **102 · Open** — Let me choose fixed, rep-first or weight-first progression, configurable increments and how many successful sessions trigger a change.
- **103 · Open** — Offer accept, keep, reduce or defer for each recommendation. Show the exact prior sets and equipment limits behind it.
- **104 · Partial** — Track progress on timed holds, bodyweight exercises, assistance reductions and distance, alongside weighted lifts. *Records include holds and bodyweight work. Extend progression beyond conventional loading.*
- **105 · Open** — Respond differently to a missed target, a new rep record, repeated stalls, a long break and a deliberate easy week.
- **106 · Open** — Distinguish improving at a stable weight from a plateau. A heaviest-load chart can stay flat while reps climb from 6 to 12.
- **107 · Open** — Let me check soreness by muscle and side. A sore calf should not automatically reduce every upper-body movement to one set.
- **108 · Partial** — Preview low-readiness adjustments and allow me to keep or edit the original session. Explain what changed and why. *Readiness adjustments can be declined. Expand the comparison.*
- **109 · Implemented** — Keep today’s readiness adjustment out of distant workout previews unless I explicitly simulate it.
- **110 · Open** — Make map regions tappable. Show the exercises, dates and contribution of each set behind the color.
- **111 · Open** — Add weekly workload alongside time since last use. Keep perceived soreness separate and label the map as an estimate.
- **112 · Open** — Allow a time budget for today. Offer a shorter lineup that preserves pinned exercises and matches available equipment.

## Step counting, walking and cardio

- **113 · Open** — Add an opt-in all-day pedometer independent of starting a walk. Allow a preferred daily source such as phone or Health Connect.
- **114 · Partial** — Set daily step and weekly active-minute goals. Track remaining steps, average pace toward the goal and a rolling seven-day total. *Daily step and weekly minute goals are editable. Add pacing.*
- **115 · Implemented** — When a walk is active, show session steps and today’s total together. The Today card currently switches between the two.
- **116 · Implemented** — Indicate “waiting for first reading,” “counting,” “paused” and “last update.” Distinguish a silent sensor from genuine zero steps.
- **117 · Implemented** — Add pause, resume, finish and discard to the live walk. Keep pause and resume available from the notification.
- **118 · Implemented** — Open the active walk directly when tapping the notification, even after the app has been closed or another tab is open.
- **119 · Implemented** — Offer a timer-only walk on phones without a step sensor. Today currently falls back to entering minutes by hand.
- **120 · Open** — Record a walk without location by default. Add optional GPS for a route, actual distance, pace, splits and elevation.
- **121 · Implemented** — Estimate distance offline using an editable stride length. Clearly distinguish estimated distance from GPS distance.
- **122 · Partial** — Offer indoor, outdoor and treadmill modes, manual distance correction and a user-controlled auto-pause option. *Manual distance and notes are available. Add environment-specific modes.*
- **123 · Open** — Set a walk goal by time, distance or steps. Add optional halfway, lap and completion cues, including through headphones.
- **124 · Partial** — Show a walk summary with steps, moving time, elapsed time, distance, cadence, pace and comparison to similar walks. *Duration, steps and estimated distance are available. Extend the summary.*
- **125 · Partial** — Add a dedicated walk history with start and stop times, edits, deletion with undo, notes and weekly or monthly charts. *Activity history includes timestamps, editable details, notes and delete with undo. Add charts.*
- **126 · Implemented** — Retain exact durations for short walks. A few seconds currently become at least one minute, which can distort totals and exports.
- **127 · Open** — Handle midnight explicitly. A walk from 23:55 to 00:15 currently credits every step and minute to the start date.
- **128 · Partial** — Recover interrupted walks with their last reliable timestamp. Offer resume, save or discard before counting a potentially long inactive gap. *Recovered sessions pause on restart. Verify unexpected kills and the last reading boundary.*
- **129 · Open** — Catch up on delayed sensor events before finalizing a walk. Surface uncertainty if the last reading is stale.
- **130 · Verify** — Compare a counted route with the display on, locked, in a pocket, under battery saver and after more than 30 idle minutes. Test both sensor types.
- **131 · Verify** — Test notification Stop after process recreation, permission loss, reboot and app update. Verify exactly one saved walk and no orphaned notification.
- **132 · Verify** — Measure battery drain on real phones with and without wake-up sensors. The fallback keeps the CPU awake for renewable intervals.
- **133 · Open** — Give cycling, running, rowing and other cardio their own fields for distance, intensity, intervals, elevation or machine resistance.
- **134 · Open** — Add optional heart-rate recording from supported devices, with a source label and gaps shown when the signal drops.

## Alarms, timers, notifications and widgets

- **135 · Open** — Support multiple named alarms. Let weekday sessions start at 7 a.m. and weekend sessions at 10 a.m.
- **136 · Implemented** — Offer an alarm that follows the actual plan. “Copy training days” currently takes a snapshot that can go stale after a split change.
- **137 · Partial** — Skip reminders for completed sessions, planned rest, holidays and paused weeks. Offer “skip once” without disabling the schedule. *Training-date alarms exclude completed and active days. Add exceptions.*
- **138 · Partial** — Show the next alarm’s date, time, routine and timing precision. Warn if notifications, the alarm channel or precise timing are unavailable. *Date, time, precision and notification checks are available. Add the next routine name.*
- **139 · Open** — Let me choose a brief reminder or a ringing alarm that continues until acknowledged, with a sensible timeout.
- **140 · Partial** — Customize sound, vibration, snooze length and repeat limit. Let me test the selected settings before saving. *Snooze duration is editable. Add remaining alert options.*
- **141 · Open** — Start today’s session, reschedule or mark a rest day directly from the reminder.
- **142 · Open** — Offer separate opt-in reminders for walking, water, meals, weigh-ins, progress photos and weekly reviews, with quiet hours.
- **143 · Open** — Give rest, hold, stopwatch and interval timers independent state. Starting one should not silently replace another.
- **144 · Open** — Add saved timer presets, multiple rounds, prepare countdown, interval names, laps and a final countdown cue.
- **145 · Partial** — Add −15 seconds alongside +15, restart the timer, and remember per-exercise rest preferences across routines. *Timer adjustment and restart are available. Add exercise-level defaults.*
- **146 · Open** — Offer lock-screen workout controls for next exercise, pause, resume, skip rest and undo, with protection against accidental taps.
- **147 · Open** — Let a widget start a walk, log a preferred serving of water with undo or resume the current workout in one tap.
- **148 · Open** — Make a compact widget, a weekly plan layout and a live walk layout. Show last refresh and hide sensitive values on request.
- **149 · Verify** — Verify actual launcher placement, resizing, step freshness, midnight rollover and taps while editing an unsaved draft.
- **150 · Verify** — Verify real alarms after reboot, daylight-saving changes, travel, snooze, permission revocation and an app update. A test notification covers only delivery.

## History, personal records and progress charts

- **151 · Partial** — Search history by exercise, routine, location, date range, note, workout type and personal record. *Exercise, workout, date and note search are available. Add advanced filters.*
- **152 · Partial** — Allow deletion of an accidental finished workout or quick log with undo. Ask whether to reopen the scheduled day. *Delete and undo are available. Make reopening a planned day optional.*
- **153 · Open** — Split or merge sessions when interrupted, and move a quick log into the correct workout.
- **154 · Partial** — Add a personal records page with heaviest load, most reps at a load, best set volume, best session volume, longest hold and best distance. *Record book includes load, reps at load, set volume and holds. Add session volume and distance.*
- **155 · Open** — Show estimated one-rep max for suitable exercises, with the formula and contributing set visible. Keep estimates separate from actual lifts.
- **156 · Partial** — Mark the previous record and the improvement amount on the exact set. Make alerts optional and keep a record timeline. *Record book shows the gain. Add prior values and changes to live alerts.*
- **157 · Implemented** — Recalculate records in date order after a backdated entry. Separate initial baselines from genuine improvements.
- **158 · Open** — Compare this workout with the last comparable one side by side, including rest, effort, load and missed sets.
- **159 · Open** — Show weekly sets per muscle, frequency, rep distribution and effort alongside tonnage. Give bodyweight and timed work meaningful measures.
- **160 · Open** — Space chart points by elapsed time. The existing chart gives a one-day gap and a three-month gap equal horizontal space.
- **161 · Open** — Add labeled axes, units, dates with years, selectable ranges, target lines, rolling averages and an accessible data table.
- **162 · Open** — Distinguish an unlogged day from an explicit zero. Mark periods with incomplete measurement, food or step data.
- **163 · Open** — Show calendar-week and rolling-week totals separately. Allow the user to choose a week start and compare equivalent periods.
- **164 · Partial** — Show planned versus completed sessions, sets and minutes. Keep skipped, partial, early and extra sessions distinguishable. *Planned adherence handles rest days. Add set and minute breakdowns.*
- **165 · Open** — Replace a fixed 30-day text summary with selectable dates, changes from the prior period and an optional printable or shareable report.
- **166 · Implemented** — Make milestones match their labels. “30 days logged” currently checks for 30 sessions, which can occur on fewer distinct days.
- **167 · Open** — Add a weekly review with one concrete observation, the data supporting it and a choice to adjust next week.

## Health Connect, watches and other apps

- **168 · Open** — Show authorized Health Connect steps on Today and in trends, with an explicit choice of source and clear handling of overlaps.
- **169 · Partial** — Keep manual and sensor activity traceable. Warn about overlapping imported records before counting equivalent activity twice. *Manual and sensor activity are distinguished. Add overlap checks.*
- **170 · Open** — Read historical days on demand and allow an explicit date range. The current read displays only today’s aggregate.
- **171 · Open** — Offer optional sync after saving and when opening Repform. Keep manual sync available for users who prefer local control.
- **172 · Open** — Show last successful sync, pending items, conflicts, last error and retry. Separate new, unchanged and failed records.
- **173 · Implemented** — Export accurate session start and end times including pauses. The current export adds active seconds to start time, shifting the end earlier after a break.
- **174 · Open** — Propagate approved edits and deletions to records Repform wrote. Give a preview and avoid changing records owned by other apps.
- **175 · Open** — Add optional import of workouts, body weight, sleep, heart rate and distance with separate permission controls for each data type.
- **176 · Open** — Offer optional export of weight, hydration and nutrition with a precise list of fields and a review before sharing.
- **177 · Verify** — Verify repeat writes, denied access, partial failures and recovery after reinstall using test records. Reading a total does not validate writes.
- **178 · Open** — Add Wear OS logging, wrist rest cues and walk controls with offline reconciliation when phone and watch reconnect.
- **179 · Open** — Support importing and exporting recorded routes and activity files. Let users omit exact home and work locations.

## Food library, meals and nutrition goals

- **180 · Open** — Expand beyond 30 bundled foods. Cover regional Indian meals, common packaged foods, restaurant estimates and staple ingredients with source information.
- **181 · Open** — Use household portions such as roti, katori, glass, scoop and egg, with editable gram equivalents saved per food.
- **182 · Open** — Distinguish raw, dry, soaked, cooked and drained entries prominently. Let me save my own cooked yield for a batch.
- **183 · Open** — Set editable calorie, protein, carbohydrate and fat targets. Show remaining amounts, weekly averages and optional training-day targets.
- **184 · Open** — Add a quick entry for calories and protein when I know the totals but do not have a full recipe.
- **185 · Open** — Scan barcodes and nutrition labels with confirmation, serving-size checks and a manual fallback for unrecognized products.
- **186 · Open** — Offer recent foods, favorites, meal-specific suggestions and remembered portions, including local names and spellings.
- **187 · Open** — Copy yesterday’s breakfast, an entire day or a saved meal. Adjust quantities before committing the copy.
- **188 · Open** — Group food entries under meals with subtotals. Allow custom meal names, timestamps and moving a serving to another day.
- **189 · Open** — Keep recipe ingredients, yield and servings editable. The current save keeps calculated nutrients per 100 g, losing the ingredient list.
- **190 · Open** — Let me edit or duplicate a custom food and choose whether the correction affects historical servings.
- **191 · Open** — Support batch cooking, portion by number of servings, leftovers and common additions such as cooking oil, milk and sauces.
- **192 · Open** — Track fiber, sugar, sodium and other nutrients where data exists. Use an unknown marker for missing values.
- **193 · Open** — Validate impossible serving and nutrient values, warn about apparent per-serving versus per-100-g mistakes and keep the original label visible.
- **194 · Open** — Pre-log tomorrow’s meals, mark planned food as eaten and create a shopping list from selected recipes.
- **195 · Open** — Mark a food day as complete or partial. Base weekly comparisons on days with comparable coverage.
- **196 · Open** — Offer optional weekly goal reviews using logged intake and weight trends, with transparent suggestions and explicit approval for changes.

## Hydration, body measurements, sleep and habits

- **197 · Open** — Set a daily water goal, favorite bottle sizes and one-tap repeat. Show progress on Today without opening Nutrition.
- **198 · Open** — Save individual drink entries with timestamps, undo last drink, corrections and a seven-day trend instead of only a running total.
- **199 · Open** — Support different beverage types and optional caffeine tracking without counting the same drink twice.
- **200 · Open** — Add user-defined measurements, left/right arm and thigh entries, neck, shoulders and calves. Include instructions for consistent measuring.
- **201 · Open** — Keep multiple weigh-ins per day with a choice of which reading contributes to the trend.
- **202 · Open** — Show goal progress, moving averages and changes over comparable periods. Warn before accepting an unusually large jump.
- **203 · Open** — Add optional measurement notes, source, time of day and context such as post-workout or travel.
- **204 · Open** — Allow past dates for photos, pose labels, albums, a private camera shortcut and alignment guides for repeat shots.
- **205 · Open** — Add side-by-side comparisons, zoom, matching crop and optional measurement overlays alongside the existing swipe comparison.
- **206 · Open** — Offer photo-only lock, blur previews, face cropping and selective sharing with metadata removed.
- **207 · Open** — Log bedtime, wake time, naps and nights spanning dates. Distinguish no entry from an explicit rating.
- **208 · Open** — Add optional stress, mood, fatigue and muscle-specific feedback with a personal baseline and trend view.
- **209 · Open** — Let me create, rename and archive habits, choose weekdays, set quantity targets and mark a habit inapplicable for a day.
- **210 · Open** — Allow past habit edits, individual streaks and a weekly completion grid. The current four fixed checkboxes cover only a narrow set of routines.
- **211 · Open** — Offer an optional private journal, with hideable fields for personal context and full control over inclusion in exports.

## Backups, migration and privacy

- **212 · Implemented** — Offer encrypted exports, a clear recovery explanation and an option to leave photos or private notes out of a backup.
- **213 · Partial** — Show last backup date, size, location and verification status. Remind me after a long period without a backup. *Local versions show date, size and verification on open. Add export status and reminders.*
- **214 · Implemented** — Before restoring, show a comparison of what I have and what the backup contains, including schedules, custom weights, photos and settings.
- **215 · Partial** — Offer merge, selective restore and replacement. Detect duplicates and keep a rollback copy before replacement. *Replacement and rollback are available. Add merge, selection and conflict handling.*
- **216 · Open** — Make invalid backups actionable. Explain which record is invalid, preserve existing data and offer a safe way to recover valid entries.
- **217 · Open** — Import workout spreadsheets and common tracker exports. Preview exercise mapping, unit conversions, duplicate handling and rejected rows.
- **218 · Open** — Export routines, individual activities, food servings, recipe details and record timelines separately, with date-range selection.
- **219 · Deferred** — Offer optional multi-device sync with conflict review and offline changes queued. Keep the full local experience available without an account.
- **220 · Open** — Add biometric or app PIN lock, optional auto-lock, hidden recent-app previews and private notification text.
- **221 · Open** — Add a privacy center listing stored data, permissions, public update requests, Health Connect access and exactly what leaves the device.
- **222 · Open** — Allow selective erasure by date or category and full local reset, with explicit confirmation and a backup offer.
- **223 · Partial** — Test round trips from older versions with photos, a paused session, timers, disabled permissions, custom days, drops and exercise notes. *Unit tests cover backup round trips. Expand the cross-version dataset and device matrix.*

## Reliability, battery and updates

- **224 · Open** — Keep progress photos out of the frequent save path. The current save serializes the whole store, including photo data, before the background write.
- **225 · Open** — Ensure a saved checkmark means data reached durable storage. Surface unsaved changes and offer retry if storage is full.
- **226 · Open** — Recover unsaved routine, food, settings and note drafts after screen rotation, app switching or an interrupted permission dialog.
- **227 · Open** — Detect a stale active workout after a long interruption. Ask when it really ended before showing a ten-hour workout.
- **228 · Open** — Protect elapsed time against manual clock changes. Keep local workout dates predictable across time zones and midnight.
- **229 · Verify** — Profile startup, set logging, scrolling and report generation with several years of data and many photos. Check slower Android phones too.
- **230 · Verify** — Verify simultaneous walking, rest timers, music, phone calls and notifications. Make sure ending one task leaves the others intact.
- **231 · Partial** — Show the installed and available version, release notes, download size, last successful check and required free space together. *Version, notes, download space, free space and last check are shown. Estimate extra installer space.*
- **232 · Partial** — Show download progress, cancel, retry, resume and optional Wi-Fi-only downloads. Keep a verified package ready after the app reopens. *Progress, cancel and restart are available. Add resume, Wi-Fi policy and cached package recovery.*
- **233 · Partial** — Tell me whether an update failed because of connectivity, rate limits, storage, verification, install permission or cancellation. *More failures are distinguished. Separate all storage, transport and installer errors.*
- **234 · Implemented** — Avoid opening a surprise update dialog during a workout. Pause interruptions until the session ends.
- **235 · Partial** — Offer “remind me later,” skip this version, a pre-update backup and brief release notes after installation. *Skip, later, notes and backup access are available. Add a post-install summary.*
- **236 · Verified** — Test the full in-app download and Android installer journey from the previous signed release with saved history and a paused workout. Public asset verification covers only part of that path. *Passed on the Android 14 emulator.*
- **237 · Open** — Include an optional diagnostics report that strips names, photos, health values and notes. Preview the report before sharing.

## Small usability and accessibility fixes

- **238 · Open** — Make the main workout action reachable one-handed on a large phone. Allow the user to choose whether the keypad stays open.
- **239 · Open** — Increase the touch area of small timer, reorder, pencil, calendar and delete icons. Add screen-reader labels that describe actions.
- **240 · Open** — Avoid icon names such as “Repeat2” or “ChevronDown” as spoken labels. Announce the exercise and the effect of a tap.
- **241 · Open** — Give charts, the weekly plan, the recovery map and progress rings spoken summaries and text equivalents.
- **242 · Open** — Add distinct shapes or labels for logged, planned, missed and selected dates. Keep calendar meaning readable without color.
- **243 · Verify** — Test large fonts, TalkBack, switch controls, narrow screens, landscape, tablets, foldables and split-screen keyboard overlap.
- **244 · Open** — Offer a light theme, system theme and high contrast alongside the existing dark, AMOLED and accent options.
- **245 · Open** — Let reduced motion also minimize transitions, auto-playing cues and background rendering. Keep manual demo playback available.
- **246 · Open** — Remember the selected tab, scroll position, search text, last exercise and active filters after opening details and returning.
- **247 · Open** — Make Back return to the previous screen when I open a workout from the calendar. Preserve the selected month and date.
- **248 · Partial** — Add a consistent close-one-level action and warn before closing a stack of dialogs containing unsaved edits. *Nested sheets have Back. Warn on unsaved changes.*
- **249 · Partial** — Offer undo after deleting a meal, water entry, activity, photo or routine item. Keep confirmations for irreversible changes. *Workouts and activities support undo. Extend it to other entries.*
- **250 · Open** — Highlight invalid fields, explain why Save is disabled and keep entered values after an error.
- **251 · Open** — Follow system date format, first weekday, decimal separator and 12/24-hour clock. Show the year on older history entries.
- **252 · Open** — Localize labels, food aliases, timer speech and exercise instructions. Let users choose regional languages and retain English exercise names for search.
- **253 · Partial** — Use consistent labels across screens, including “muscle workload” versus “recovery map,” singular set counts and “completed” versus “skipped.” *Several training labels and skipped counts changed. Audit remaining screens.*
- **254 · Open** — Add clearer empty states with a direct action such as log first set, create exercise, pick a split or connect steps.
- **255 · Open** — Add a help glossary for reps in reserve, effort ratings, estimated max, volume, supersets, drop sets and the meaning of each chart.
- **256 · Open** — Give first-time permission prompts a short purpose, a fallback and a direct route to system settings after denial.
- **257 · Open** — Customize cue volume, vibration pattern and spoken countdown separately. Keep music playback smooth during alerts.
- **258 · Open** — Offer app-icon long-press shortcuts for walk, log workout, water and weigh-in, plus an optional Quick Settings tile.
- **259 · Open** — Support keyboard Next and Done consistently, select existing numbers on focus and keep the save button above the keyboard.
- **260 · Partial** — Let me choose a quiet mode with no congratulatory pop-ups, streak pressure, food totals or progress photos. *Record celebrations can be disabled. Extend quiet mode to other prompts.*

## Sharing, coaching and advanced tools

- **261 · Open** — Share a routine by file, link or QR code with a preview of exercises, equipment and targets. Exclude actual lift history and notes by default.
- **262 · Open** — Create a shareable workout or record card with optional hidden weights, dates, locations and body measurements.
- **263 · Deferred** — Allow private challenges with friends, shared weekly goals and optional reactions. Keep social participation opt-in.
- **264 · Deferred** — Provide a coach view with explicitly selected data, time-limited access, revocation and individual feedback.
- **265 · Open** — Offer curated starter templates by experience, equipment, schedule and time, each with a preview and substitutions.
- **266 · Open** — Add a separate partner mode with independent weights, turns, rest timers and private histories.
- **267 · Open** — Offer desktop routine editing and printable training sheets for planning a full block at once.
- **268 · Open** — Add optional audio-only workouts and voice entry with a spoken readback before saving.
- **269 · Open** — Support optional video comparison against my earlier sets, with synchronized playback, frame stepping and manual annotations.
- **270 · Open** — Explore automatic rep counting only for supported movements, with an editable count and a clear indication of uncertain results.
- **271 · Open** — Add optional training journals for endurance routes, race preparation or sports-specific drills if those audiences become a priority.
- **272 · Open** — Consider a coach-style weekly explanation only after corrections, data completeness and record definitions are dependable. Let me review every proposed change.
