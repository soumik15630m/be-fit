package com.repform.app

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.File

class RepformTest {
    @Test fun eachGuidedMovementHasAllThreeStepsAndAFormWarningInEachScript(){
        for(e in exercises.values){
            assertEquals(e.steps,e.instructions(0))
            assertEquals(e.mistake,e.warning(0))
            for(lang in 1..2){
                val script=if(lang==1)'\u0900'..'\u097f' else '\u0980'..'\u09ff'
                assertEquals(e.steps.size,e.instructions(lang).size)
                for(line in e.instructions(lang)+e.warning(lang))assertTrue(e.id,line.any {it in script})
                val own=e.copy(id="own_example")
                assertEquals(own.steps,own.instructions(lang))
                assertEquals(own.mistake,own.warning(lang))
            }
        }
    }
    @Test fun regionalVoiceEntriesNeedAnExplicitConfirmationInTheSelectedLanguage(){
        assertEquals(12 to 8.5,spokenSet("बारह बार आठ दशमलव पाँच किलो",300,0.0,true,false))
        assertEquals(12 to 8.5,spokenSet("১২ বার, ৮.৫ কেজি",300,0.0,true,false))
        assertEquals(30 to 0.0,spokenSet("ত্রিশ সেকেন্ড",3600,0.0,false,true))
        assertNull(spokenSet("१२ बार ८ किलो",300,0.0,false,false))
        assertNull(spokenSet("১২ বার ১০১ কেজি",300,0.0,true,false))
        assertEquals("confirm",speechCommand("पक्का।",1))
        assertEquals("confirm",speechCommand("নিশ্চিত",2))
        assertEquals("retry",speechCommand("फिर से",1))
        assertEquals("stop",speechCommand("থামুন",2))
        assertNotEquals("confirm",speechCommand("পक्का",2))
        assertNotEquals("confirm",speechCommand("नहीं पक्का",1))
        assertTrue(SetVoice(1,false,true).start("Biceps curl",1,12,8.5).contains("8.5 किलो"))
        assertTrue(SetVoice(2,false,true).prompt("Biceps curl",12 to 8.5).contains("নিশ্চিত"))
    }
    @Test fun bothScriptsFindEveryBundledFoodAndExerciseWithoutLosingEnglish(){
        val all=exercises.values+gymCatalog()
        val menu=foods+catalog(File(assets,"food-sources.json").readText())
        assertEquals(all.map {it.name}.toSet(),movementNames.keys)
        assertEquals(menu.map {it.title}.toSet(),foodNames.keys)
        for(lang in 1..2){
            for(e in all){
                val label=e.name.localLabel(lang)
                assertNotEquals(e.name,label)
                assertTrue(e.matches(label) && e.matches(e.name))
                e.breath.split(" · ").filter {it.isNotBlank()}.forEach {assertNotEquals(it,it.localLabel(lang))}
            }
            for(food in menu){
                val label=food.title.localLabel(lang)
                assertNotEquals(food.title,label)
                assertTrue(food.matchesFood(label) && food.matchesFood(food.title))
            }
        }
        assertEquals("2/4 · বিশ্রাম","2/4 · Rest".localLabel(2))
        assertEquals("चक्कर 3","Lap 3".localLabel(1))
        assertEquals("15 পদক্ষেপ","15 steps".localLabel(2))
        for(lang in 1..2){
            for(label in focuses+listOf("30 workouts","DAY 06","6 exercises","12 sets","0 / 30 completed · 0 planned in a row"))
                assertFalse(label.localLabel(lang).any {it in 'a'..'z' || it in 'A'..'Z'})
        }
    }
    @Test fun translationPreservesMeasurementsAndConfirmationWords(){
        assertFalse(canTranslate("https://example.com"))
        assertFalse(canTranslate("বাংলা"))
        assertFalse(canTranslate("12:00"))
        assertTrue(canTranslate("Recover last session"))
        assertEquals("१२.५ किलो",safeTranslation("12.5 kg","१२.५ किलो"))
        assertEquals("10 kg",safeTranslation("10 kg","১০০ কেজি"))
        assertEquals("Type RESET",safeTranslation("Type RESET","মুছুন"))
        assertEquals("Steps",safeTranslation("Steps",""))
    }
    @Test fun recoveredCounterAndDetectorIgnoreOfflineEventsAndCommands(){
        val start=Walk(1000,0,gps=true,heart=true).sample(100,false,500).sample(112,false,11000)
        assertEquals(12,start.steps)
        val paused=gson.fromJson(gson.toJson(start),Walk::class.java).recover()
        val resumed=paused.toggle(500000)
        assertEquals(10000L,resumed.activeMs(500000))
        assertFalse(resumed.acceptsCommand(start.id,0,0))
        assertTrue(resumed.acceptsCommand(start.id,0,500000))
        assertSame(resumed,resumed.sample(400,false,450000))
        assertSame(resumed,resumed.sample(1,true,480000))
        val fresh=resumed.sample(500,false,501000).sample(503,false,503000)
        assertEquals(15,fresh.steps)
        assertSame(fresh,fresh.withFix(Fix(450000,12.0,77.0,null,true),4f))
        assertEquals(13000L,fresh.recover().activeMs(900000))
        val detector=resumed.sample(1,true,501000).sample(1,true,502000)
        assertEquals(14,detector.steps)
        assertEquals(12000L,detector.recover().activeMs(900000))
    }

    @Test fun recoveryUsesLastReliableSampleEvenAcrossMidnight(){
        val at=java.time.Instant.parse("2026-06-01T23:59:00Z").toEpochMilli()
        val w=Walk(at,8,date="2026-06-01",reading=at+40000,zoneId="UTC",
            pulses=listOf(Pulse(at+70000,83))).recover()
        assertEquals(at+70000,w.paused)
        val saved=w.parts(at+600000)
        assertEquals(listOf(60000L,10000L),saved.map {it.second.millis()})
        assertEquals(listOf(8,0),saved.map {it.second.steps})
        val resumed=w.toggle(at+86400000)
        assertEquals(70000L,resumed.recover().parts(at+90000000).sumOf {it.second.millis()})
    }
    @Test fun protectedRestSkipRequiresFreshSecondTap(){
        assertTrue(confirmSkip(false,0,750))
        assertFalse(confirmSkip(true,0,750))
        assertFalse(confirmSkip(true,1000,999))
        assertFalse(confirmSkip(true,1000,1000))
        assertTrue(confirmSkip(true,1000,11000))
        assertFalse(confirmSkip(true,1000,11001))
    }
    @Test fun healthJournalFiltersDuplicatesAndRespectsDeletionAndExport(){
        val s=Store()
        val row=HealthReading(1700000000000,"test.source","25 m")
        assertEquals(1,s.keepReadings("2023-11-14","Distance",listOf(row,row)))
        assertEquals(0,s.keepReadings("2023-11-14","Distance",listOf(row)))
        val saved=gson.toJson(s)
        val copy=backup(saved)
        assertEquals(row,copy.healthImports.values.single().single())
        assertTrue(backup(portable(saved,true,true,true,true,true)).healthImports.isEmpty())
        copy.eraseRange("2023-11-14","2023-11-14",setOf("Health imports"),true)
        assertTrue(copy.healthImports.isEmpty())
        assertTrue(copy.days.isEmpty())
    }
    @Test fun regionalCuesCoverStockExercisesAndFallbackToEnglish(){
        assertEquals(exercises.keys,directions.keys)
        assertTrue(directions.values.all {it.size==3 && it.all(String::isNotBlank)})
        assertEquals("आराम पूरा हुआ","Rest complete".localLabel(1))
        assertEquals("জল","Water".localLabel(2))
        assertEquals("New movement","New movement".localLabel(2))
    }
    @Test fun displayUnitsAreIndependentAndDoNotRewriteTheStoredValues(){
        val s=Store()
        val d=s.day()
        d.weight=73.123456
        d.waist=83.7
        d.water=1250
        val original=gson.toJson(d)
        s.prefs.alternateUnits=setOf("kg","cm","km","ml")
        val all=s.prefs.alternateUnits
        assertEquals("2.2 lb · 1 in · 1 mi · 1 US fl oz","1 kg · 2.54 cm · 1.609344 km · 29.5735 ml".inUnits(all))
        assertEquals("2.2 lb · 1 km","1 kg · 1 km".inUnits(setOf("kg")))
        assertEquals("16:05 / mi","10:00 / km".inUnits(all))
        assertEquals("254",Measure.Length.canonical("100",false))
        assertEquals("237",Measure.Volume.canonical("8",true))
        assertNull(unitForField("Percent of 8 kg",all))
        val restored=backup(gson.toJson(s))
        assertEquals(all,restored.prefs.alternateUnits)
        restored.prefs.alternateUnits=emptySet()
        assertEquals(original,gson.toJson(restored.day()))
    }
    @Test fun regionalWeekDatesAndDecimalsRespectTheDevice(){
        val us=java.util.Locale.US
        val fr=java.util.Locale.FRANCE
        assertEquals(7,firstDay(us))
        assertEquals(1,firstDay(fr))
        assertEquals("10,5 kg · 1.8.0","10.5 kg · 1.8.0".regionalNumbers(separator(fr)))
        assertTrue(localDateText(java.time.LocalDate.parse("2020-06-21"),"d MMM",fr).contains("2020"))
        val s=Store()
        s.weekStart=3
        assertEquals(3,backup(gson.toJson(s)).weekStart)
    }
    @Test fun repeatedWatchDeliveryIsIdempotentAcrossRestore(){
        val s=Store()
        val time=now()-120000
        val set=wristEntry("00000000-0000-0000-0000-000000000001","""{"at":$time,"exercise":"curl","kg":5,"value":10}""")
        val walk=wristEntry("00000000-0000-0000-0000-000000000002","""{"at":$time,"ms":60000,"steps":123}""")
        s.acceptWrist(set);s.acceptWrist(walk)
        val copy=backup(gson.toJson(s))
        copy.acceptWrist(set);copy.acceptWrist(walk)
        assertEquals(123,copy.day(walk.date).steps())
        assertEquals(time,copy.quickLogs.single().start)
        assertEquals(5.0,copy.quickLogs.single().item.kg,.001)
    }
    @Test fun labelPreviewChecksCodesAndKeepsUnknownFieldsBlank(){
        assertTrue(validProductCode("4006381333931"))
        assertFalse(validProductCode("4006381333930"))
        val scan=parseNutrition("Serving size 25 g\nEnergy 100 kcal\nProtein 2,5 g\nTotal carbohydrate 12 g\nTotal fat 4 g\nSaturated fat 1 g")
        assertEquals("25",scan.size)
        assertEquals(listOf("100","2.5","12","4"),scan.values)
        val unknown=parseNutrition("Saturated fat 5 g\nEnergy 520 kJ")
        assertEquals("",unknown.size)
        assertTrue(unknown.values.all {it.isBlank()})
    }
    @Test fun partnerTurnsKeepLoadsClocksAndUndoIndependent(){
        val turns=Turns()
        val a=PartnerSet(today(),"Curl",12.5,8,false)
        turns.add(a,90,1000)
        turns.add(a.copy(kg=5.0),40,5000)
        assertEquals(0,turns.turn)
        assertEquals(91000L,turns.ends[0])
        assertEquals(45000L,turns.ends[1])
        assertEquals(5.0,turns.sets[1].single().kg,.001)
        turns.undo()
        assertEquals(1,turns.turn)
        assertTrue(turns.sets[1].isEmpty())
        assertEquals(a,turns.sets[0].single())
        val s=Store()
        s.partnerBooks["A"]="Repform-locked-1.example"
        assertTrue(backup(portable(gson.toJson(s),false,false)).partnerBooks.isEmpty())
    }
    @Test fun sourcedCatalogExtendsOriginalWithoutChangingMealFormat(){
        val extra=catalog(File(assets,"food-sources.json").readText())
        val all=foods+extra.map {it.take(5)}
        assertEquals(130,all.size)
        assertEquals(all.size,all.distinctBy {it.title.lowercase()}.size)
        assertTrue(extra.all {it.size==6 && (1..4).all {n->it.n(n) in 0.0..900.0} && it.last().toString().contains(" ")})
        assertTrue(extra.any {it.matchesFood("पालक")})
    }
    @Test fun gpxRoundTripKeepsGapsAndHidesRepeatVisits(){
        val points=listOf(0,1,2,3,4,0,6,7,8,9).mapIndexed {i,n->Fix(10000L+i*5000,0.0,n*.001,20.0,i==0)}
        val safe=points.hidePlaces(100,points[2])
        assertTrue(safe.none {it.lon in listOf(0.0,.002,9*.001)})
        assertEquals(3,safe.count {it.gap})
        assertEquals(safe,readTrack(safe.gpx()))
        assertTrue(runCatching {readTrack("<!DOCTYPE gpx><gpx/>")}.isFailure)
        assertTrue(runCatching {readTrack(points.reversed().gpx())}.isFailure)
    }
    @Test fun routesRejectJumpsOmitPausesAndStayOutOfDefaultExports(){
        val a=Fix(1000,0.0,0.0)
        val w=Walk(1000,42,gps=true,heart=true,pulses=listOf(Pulse(1010,110))).withFix(a,4f)
        assertEquals(w,w.withFix(a.copy(at=5000,lon=1.0),3f))
        assertEquals(w,w.withFix(a.copy(at=6000,lon=.0001),72f))
        val path=(0..100).map {a.copy(at=1000L+it*5000,lon=.0001*it)}
        assertEquals(1.112,path.trackKm(),.001)
        assertEquals(449661.0,path.splits().single().toDouble(),10.0)
        val entry=w.copy(track=path+a.copy(at=600000,lon=10.0,gap=true)).entry(601000)
        assertEquals(path.trackKm(),entry.distanceKm,.001)
        val s=Store()
        s.day().cardio+=entry
        val json=gson.toJson(s)
        val redacted=backup(portable(json,true,true)).day().cardio.single()
        assertNull(redacted.track)
        assertNull(redacted.pulses)
        assertEquals(entry,backup(portable(json,true,true,true,true)).day().cardio.single())
    }
    @Test fun videoPairClampsOffsetsAndMapsDifferentFrameRates(){
        assertEquals(0,compareFrame(-250,60,2000))
        assertEquals(30,compareFrame(1000,60,2000))
        assertEquals(24,compareFrame(1000,48,2000))
        assertEquals(47,compareFrame(3000,48,2000))
    }
    @Test fun speechRequiresRecognizedUnitsAndInRangeNumbers(){
        assertEquals(12 to 8.5,spokenSet("12 reps at 8 point 5 kilos",300,3.0,true,false))
        assertEquals(30 to 0.0,spokenSet("30 seconds",3600,0.0,false,true))
        for(invalid in listOf("confirm","-1","30 seconds","500 reps","10 reps at 200 kg","12 kg","8 pounds")){
            assertNull(spokenSet(invalid,300,5.0,true,false))
        }
    }
    @Test fun counterNeedsOrderedMovementAndFlagsGaps(){
        val rep=SquatCounter()
        for(i in 1..20)rep.sample(i*50L,9.8)
        assertEquals(0,rep.count)
        rep.sample(1100,8.8);rep.sample(1400,10.9);rep.sample(1800,10.1);rep.sample(2100,8.9)
        assertEquals(1,rep.count)
        assertFalse(rep.uncertain)
        rep.sample(2300,8.4)
        assertFalse(rep.incomplete())
        rep.sample(4010,11.0)
        assertTrue(rep.uncertain)
        assertEquals(1,rep.count)
    }
    @Test fun plannerAcceptsEditsOnlyForUnchangedPendingDays(){
        val s=Store()
        val updated=listOf(Move("curl",2,8,10))
        val row=s.blockRows(0..0).single()+("moves" to updated)
        val file=PLAN_FILE+gson.toJson(listOf(row))
        assertEquals(updated,s.blockChanges(file)[0])
        s.dayRoutines[0]=updated
        assertTrue(runCatching {s.blockChanges(file)}.isFailure)
        s.dayRoutines.clear()
        s.retired.add(0)
        assertTrue(runCatching {s.blockChanges(file)}.isFailure)
    }
    @Test fun importMapsTrackerRowsAndConvertsUnitsOnce(){
        val rows=splitCells("title,start_time,exercise_title,weight_lbs,reps\n\"A, B\",\"21 Mar 2025, 15:00\",Dumbbell,20,8\nA,\"21 Mar 2025, 15:00\",Dumbbell,10,8\nA,bad,curl,10,10")
        val s=Store()
        val map=mapOf("Dumbbell" to "curl")
        val p=s.tracker(rows,map,false)
        assertEquals(1,p.rejected.size)
        val a=p.sessions.single()
        assertEquals("A, B",a.title)
        assertEquals(2,a.items.single().sets)
        assertEquals(9.0718474,a.log.first().kg,.00001)
        s.quickLogs+=a
        assertEquals(1,s.tracker(rows,map,false).duplicates)
        assertEquals(1,backup(gson.toJson(s)).quickLogs.size)
        val tsv=splitCells("Date\tExercise Name\tWeight\tReps\n2025-01-20\tcurl\t12.5\t10")
        assertEquals(12.5,s.tracker(tsv,emptyMap(),false).sessions.single().log.single().kg,.01)
    }
    @Test fun healthFieldsAreOptInAndMissingDataIsNotZero(){
        val day=Day(weight=73.25,water=550)
        assertEquals(listOf(73.25),day.shareTotals("Weight"))
        assertEquals(listOf(550.0),day.shareTotals("Hydration"))
        assertNull(day.shareTotals("Nutrition"))
        assertNull(day.shareTotals("Journal"))
        assertNull(Day().shareTotals("Weight"))
    }
    @Test fun healthChangesOnlyRemoveKnownIdsInsideWindow(){
        val t=1800000000000L
        val x=ActivitySample("walk-${t-1000}",t-1000,t,steps=10)
        val y=x.copy(id="walk-${t-500}",start=t-500)
        val old=mapOf(x.id to x.signature(),"session-${t-1500}" to "old","walk-100" to "outside")
        val diff=changes(listOf(x,y),old,t)
        assertEquals(listOf(y),diff.fresh)
        assertEquals(setOf("session-${t-1500}"),diff.removed)
        assertEquals(1,diff.same)
        assertEquals(1,changes(listOf(x.copy(steps=11)),old,t).edited.size)
    }
    @Test fun phoneStepsUseOnlyNewDeltasAndNeverStackSources(){
        assertEquals(0,phoneDelta(-1,4700,false))
        assertEquals(3,phoneDelta(4700,4703,false))
        assertEquals(0,phoneDelta(4703,3,false))
        assertEquals(1,phoneDelta(-1,1,true))
        assertEquals(100,dailyGoal(100,null,null,false,true))
        assertEquals(271,dailyGoal(100,271,455L,false,true))
        assertEquals(455,dailyGoal(100,271,455L,true,true))
    }
    @Test fun photoCropAlwaysLeavesPixels(){
        assertEquals(0,cropTop(1,1f))
        assertEquals(0,cropTop(100,-.5f))
        assertEquals(25,cropTop(100,.25f))
        assertEquals(95,cropTop(100,1f))
    }
    @Test fun eraseIsInclusiveSelectiveAndPreviewIsReadOnly(){
        val s=Store()
        val d="2026-09-02"
        s.days[d]=Day(weight=61.0,water=250)
        s.days[d.add(1)]=Day(weight=62.0)
        s.pics+=Pic(d,"dummy")
        s.sessions+=Session(0,mutableListOf(),date=d)
        val kinds=setOf("Workouts","Measurements")
        val before=gson.toJson(s)
        val preview=s.eraseRange(d,d,kinds)
        assertEquals(before,gson.toJson(s))
        assertEquals(kinds,preview.keys)
        assertEquals(preview,s.eraseRange(d,d,kinds,true))
        assertNull(s.day(d).weight)
        assertEquals(250,s.day(d).water)
        assertEquals(62.0,s.day(d.add(1)).weight!!,.001)
        assertTrue(s.sessions.isEmpty())
        assertEquals(1,s.pics.size)
    }
    @Test fun appearanceFollowsDeviceOnlyInSystemMode(){
        val p=Prefs(appearance="System")
        assertTrue(p.useLight(false))
        assertFalse(p.useLight(true))
        assertTrue(p.copy(appearance="Light").useLight(true))
        assertFalse(p.copy(black=true).useLight(false))
        assertFalse(p.copy(appearance="High contrast").useLight(false))
    }
    @Test fun jumpsMoveOnlyLiveTimelinesAndKeepWorkoutDay(){
        val s=Store()
        val a=Session(0,mutableListOf(),start=90000000,paused=90030000,date="2026-10-31")
        s.active=a;s.timer=Timer("Rest",90.0,start=a.start)
        assertFalse(s.alignWorkout(4,100000,90010000))
        assertTrue(s.alignWorkout(4,110000,93620000))
        assertEquals(70.0,s.timer!!.seconds(93620000),.001)
        assertEquals(30,a.elapsed())
        assertTrue(s.alignWorkout(4,120000,90030000))
        assertEquals(60.0,s.timer!!.seconds(90030000),.001)
        assertFalse(s.alignWorkout(5,1000,100000000))
        assertEquals(90000000L,a.start)
        a.finishAt(100000000,"Complete")
        assertEquals("2026-10-31",a.date)
    }
    @Test fun controlsWrapPastCompletedSlotsAndExpire(){
        val x=Item("a",0,1,1,2,0.0,1,"")
        val a=Session(0,mutableListOf(x,x.copy(slot=1),x.copy(slot=2)),pos=2)
        a.log+=x
        assertEquals(1,a.nextOther())
        a.log+=a.items[1]
        assertNull(a.nextOther())
        assertTrue(confirmedControl("Pause","Pause",5000))
        assertFalse(confirmedControl("Undo","Next",5))
        assertFalse(confirmedControl("Undo","Undo",10001))
    }
    @Test fun timerOnlyWalkStopsAtLastCheckpointOnColdLaunch(){
        val w=Walk(1000L,0,timerOnly=true)
        val recovered=w.recoverTimer(w.id,46000L)
        assertTrue(recovered.interrupted)
        assertEquals(45000L,recovered.activeMs(500000))
        assertEquals(46000L,recovered.parts(500000).single().second.end)
        val resumed=recovered.toggle(500000L)
        assertEquals(50000L,resumed.activeMs(505000L))
        assertEquals(45000L,resumed.recoverTimer(w.id,46000L).activeMs())
        assertEquals(w.id,w.recoverTimer(123,46000L).paused)
        assertSame(recovered,recovered.recoverTimer(w.id,56000L))
    }
    @Test fun consecutiveLockedRestCommandsAndRecentRecovery(){
        val s=Store()
        s.timer=Timer("Rest",90.0,start=10000)
        assertFalse(s.applyRestAction(90000,0))
        assertTrue(s.applyRestAction(100000,130000))
        assertEquals(130000L,s.timer!!.deadline())
        assertFalse(s.applyRestAction(100000,0))
        assertTrue(s.applyRestAction(130000,0))
        assertNull(s.timer)
        assertTrue(shouldCatchUp(100000,0,105000))
        assertFalse(shouldCatchUp(100000,100000,105000))
        assertFalse(shouldCatchUp(100000,0,160000))
    }
    @Test fun splittingMergingAndMovingQuickLogsPreserveVolume(){
        val s=Store()
        val stamp=now()-120000
        val x=s.guide("floor").copy(kg=6.0,value=8,sets=2)
        val a=Session(0,mutableListOf(x),start=stamp,duration=90,ended=stamp+90000,date=today())
        a.log+=x.copy(at=stamp+40000)
        a.addDrop(4.0,6,1)
        a.log.last().at=stamp+43000
        a.log+=x.copy(at=stamp+80000)
        assertFalse(a.canDivide(1))
        val parts=a.divide(2)
        assertEquals(90,parts.sumOf {it.duration})
        assertEquals(a.volume(),parts.sumOf {it.volume()},0.0)
        s.sessions+=parts.first();s.quickLogs+=parts.last()
        val restored=backup(gson.toJson(s))
        val combined=restored.sessions.first().joinExtra(restored.quickLogs.first())
        assertEquals(a.volume(),combined.volume(),0.0)
        assertEquals(2,combined.items.map {it.slot}.distinct().size)
        val moved=Store()
        moved.logLift(x.e,today(),5.0,7,2,1)
        val quick=moved.quickLogs.removeAt(0)
        moved.sessions+=combined.joinExtra(quick)
        val result=backup(gson.toJson(moved)).sessions.single()
        assertEquals(a.volume()+quick.volume(),result.volume(),0.0)
        assertEquals(90,result.duration)
    }
    @Test fun circuitOrderTransitionsAndSetGenerators(){
        val m=Move("floor",3,6,12,load=10.0)
        val stations=listOf(m,Move("row",2,6,10),Move("push",2,5,10))
        val sequence=stations.circuit(0,2,2,10,45)!!
        assertEquals(listOf(10,10,45,10,10,45),sequence.map {it.rest})
        assertNull(stations.circuit(0,2,17,10,45))
        val s=Store()
        s.beginFree("Circuit",sequence)
        val a=s.active!!
        repeat(6){n->assertEquals(n,a.item.slot);a.record(false)}
        assertEquals(-1,a.next())
        assertEquals(listOf(8.0,9.0,10.0),m.sequence("Pyramid").values.map {it.kg})
        assertEquals(listOf(12,3,3),m.sequence("Rest-pause").values.map {it.low})
        assertEquals(listOf(15,15,null),m.sequence("Cluster").values.map {it.rest})
        assertEquals(sequence,backup(gson.toJson(s)).active!!.moves())
    }
    @Test fun unequalSidesDoNotDoubleWork(){
        val s=Store()
        val e=exercises.values.first {it.side && it.gear>0 && !it.sec}
        val x=s.guide(e.id).copy(kg=5.0,value=10,sets=2,otherCount=6,otherKg=4.0)
        val a=Session(0,mutableListOf(x))
        s.active=a
        a.record(false)
        assertEquals(74.0*e.gear,a.volume(),0.0)
        assertNull(a.item.otherCount)
        a.item.rightFirst=true;a.item.otherCount=0;a.item.otherKg=0.0
        a.record(false)
        val copy=backup(gson.toJson(s)).active!!
        assertEquals(124.0*e.gear,copy.volume(),0.0)
        assertEquals(74.0*e.gear,copy.workingVolume(),0.0)
        assertTrue(copy.log.last().result().contains("L unfinished"))
        copy.undo()
        assertEquals(0,copy.item.otherCount)
    }
    @Test fun trainingBlockScalesUnstartedWeeks(){
        val s=Store()
        val m=Move("floor",3,6,8,load=8.0)
        s.dayRoutines[0]=listOf(m)
        s.dayRoutines[7]=listOf(m)
        s.retired.add(1)
        val weeks=s.blockSlots(today(),2)
        assertFalse(1 in weeks)
        val b=TrainingBlock("Spring",today(),listOf(100,75),weeks,13)
        val targets=s.blockTargets(b)
        assertEquals(6.0,targets.getValue(7).single().load!!,0.0)
        assertEquals(8.0,targets.getValue(0).single().load!!,0.0)
        s.applyBlock(b,targets)
        assertEquals(b,backup(gson.toJson(s)).blocks.single())
        assertThrows(IllegalArgumentException::class.java){s.applyBlock(b,targets)}
    }
    @Test fun twoExtraWorkoutsKeepSeparateTimesAndNames(){
        val s=Store()
        val d=today().add(1)
        val morning=Reminder("Before work","Workout","06:30","1234567",session=types[0],once=d)
        val evening=morning.copy(name="Evening",time="18:00",session=types[1],once=null)
        s.reminders.addAll(listOf(evening,morning))
        val copy=backup(gson.toJson(s))
        assertEquals(listOf(morning,evening),copy.extraSessions(d).map {it.value})
        assertEquals(listOf(evening),copy.extraSessions(d.add(1)).map {it.value})
        assertTrue("+" in copy.markers(d,emptyList(),emptyList()))
        assertFalse(morning.copy(enabled=false).scheduled(d))
    }
    @Test fun exerciseReferencesRequireWebDestinations(){
        assertTrue(validReference("https://example.org/form?q=bench"))
        assertFalse(validReference("file:///private"))
        assertFalse(validReference("https://user@example.org"))
        assertFalse(validReference("https:incomplete"))
    }
    @Test fun weeklyCoverageDistinguishesZerosFromGaps(){
        val s=Store()
        val d=s.day()
        assertNull(d.stepValue())
        d.stepsComplete=true
        d.foodComplete=true
        d.weight=62.0
        assertEquals(0,d.stepValue())
        assertEquals(listOf("Complete","Complete","Partial"),d.coverage())
        assertTrue(s.coverage(today().add(-6),today()).first().endsWith("6 unlogged"))
        s.journalEntries[today()]=mapOf("Drills and rounds" to "2")
        assertTrue(backup(portable(gson.toJson(s),true,true)).journalEntries.isEmpty())
        assertTrue(s.weekNote(today(),today()).contains("No working sets"))
        s.logLift(exercises.getValue("row"),today(),5.0,8,3,0)
        assertTrue(s.weekNote(today(),today()).contains("no reps left"))
    }
    @Test fun walkCuesCrossOnceAndExcludePauses(){
        val g=WalkGoal("Metres",1000,75,true,250,true,65)
        val w=Walk(1000,800,goal=g)
        assertEquals(600.0,g.progress(w,1000),0.0)
        assertEquals("Lap 1",g.next(0.0,250.0))
        assertEquals("Halfway",g.next(250.0,600.0))
        assertNull(g.next(600.0,620.0))
        assertEquals("Goal reached",g.next(600.0,1020.0))
        assertNull(g.next(1020.0,1500.0))
        assertEquals(1.0,g.copy(unit="Minutes").progress(w.copy(paused=61000),121000),0.0)
        val s=Store()
        s.walkGoal=g
        assertEquals(g,backup(gson.toJson(s)).walkGoal)
        assertFalse(g.copy(stride=0).valid())
    }
    @Test fun widgetPrivacyAndQuickActions(){
        val s=Store()
        s.startConfirmed=true
        s.widgetMl=375
        s.widgetMode="Week"
        assertTrue(s.widgetView(emptyList(),null).water.contains("375"))
        s.widgetMode="Live walk"
        val w=Walk(now()-60000,91)
        assertTrue(s.widgetView(listOf(w),w).title.contains("91 steps"))
        s.widgetPrivate=true
        val v=backup(gson.toJson(s)).widgetView(listOf(w),w)
        assertEquals("Water +",v.water)
        assertEquals("Workout",v.workout)
        assertEquals("Repform",v.title)
        assertTrue(v.active)
    }
    @Test fun independentClocksAndIntervalBoundaries(){
        val p=Intervals("Run",10,2,linkedMapOf("Sprint" to 20,"Walk" to 40))
        assertEquals(130L,p.total())
        assertEquals("Prepare" to 10,p.phase(130.0))
        assertEquals("1/2 · Sprint" to 20,p.phase(120.0))
        assertEquals("1/2 · Walk" to 40,p.phase(100.0))
        assertEquals("2/2 · Walk" to 1,p.phase(0.1))
        assertNull(p.phase(0.0))
        val s=Store()
        s.timer=Timer("Stopwatch",0.0)
        s.migrateClocks()
        s.laps.add(4.75)
        s.active=Session(0,s.lineup(0))
        s.hold=Timer("Hold",5.0)
        s.timer=Timer("Rest",30.0)
        s.countdown=Timer("Countdown",12.0)
        s.intervalPresets[p.name]=p
        s.runIntervals(p)
        val copy=backup(gson.toJson(s))
        assertEquals(5,copy.allClocks().size)
        copy.stopClock(copy.hold!!)
        assertEquals(4,copy.allClocks().size)
        assertEquals("Rest",copy.timer!!.kind)
        assertEquals(4.75,copy.laps.single(),0.0)
        assertEquals("1/2 · Sprint" to 20,copy.runningIntervals!!.phase(120.0))
    }
    @Test fun alertModesAndCuePreferences(){
        assertEquals(0L,alarmTimeout(false,false))
        assertEquals(15000L,alarmTimeout(true,true))
        assertEquals(120000L,alarmTimeout(false,true))
        val s=Store()
        s.prefs=s.prefs.copy(ringUntilDismissed=true,cueLevel=40,speakCountdown=true,buzzStyle="Double")
        val p=backup(gson.toJson(s)).prefs
        assertTrue(p.ringUntilDismissed && p.speakCountdown)
        assertEquals(40,p.cueLevel)
        assertEquals("Double",p.buzzStyle)
        s.prefs.cueLevel=101
        assertThrows(IllegalArgumentException::class.java){backup(gson.toJson(s))}
    }
    @Test fun progressionAndTemporaryLoadChoices(){
        val s=Store()
        val e=exercises.getValue("floor")
        val key=s.loadKey(e.id)
        val m=Move(e.id,3,6,10)
        fun next()=s.guide(e.id,move=m)
        s.logLift(e,today().add(-3),5.0,7,3,2)
        s.successes[key]=2
        s.weightFirst.add(key)
        assertEquals(5.0,next().kg,0.0)
        s.logLift(e,today().add(-1),5.0,7,3,2)
        assertEquals(5.25,next().kg,0.0)
        s.weightFirst.clear()
        assertEquals(5.0,next().kg,0.0)
        s.bulkChange(mapOf("floor" to 7.5),false)
        s.bulkChange(mapOf("floor" to 6.0),true)
        assertEquals(6.0,next().kg,0.0)
        assertEquals(7.5,s.custom.getValue("floor"),0.0)
        val copy=backup(gson.toJson(s))
        assertTrue(copy.undoBulk())
        assertEquals(7.5,copy.guide(e.id).kg,0.0)
        s.loadChoices[key]=LoadChoice(4.0,"Defer",today().add(-1),0)
        assertEquals(7.5,next().kg,0.0)
        assertFalse(s.undoBulk())
        s.setDefault(e,null)
        s.loadChoices[key]=LoadChoice(4.0,"Reduce",null,s.quickLogs.last().start)
        assertEquals(4.0,next().kg,0.0)
        s.logLift(e,today(),5.0,8,3,2)
        assertEquals(5.0,next().kg,0.0)
    }
    @Test fun programmedSetsDropsAndWarmups(){
        val s=Store()
        val top=SetGoal(8.0,6,8,2,listOf(2,0,1),120,listOf(DropGoal(6.0,10),DropGoal(4.0,12)))
        val move=Move("row",2,8,12,load=5.0,targets=mapOf(0 to top))
        assertTrue(move.valid())
        assertFalse(move.copy(targets=mapOf(2 to top)).valid())
        assertFalse(move.copy(targets=mapOf(1 to top.copy(drops=top.drops.reversed()))).valid())
        val a=Session(0,mutableListOf(s.guide("row",0,move)))
        s.active=a
        assertEquals(120,s.restFor(a.item))
        assertEquals(4.0,s.warmLoad(a.item,50)!!,0.0)
        a.log+=a.item.copy(warmup=true,extraWarmup=true,kg=4.0,at=now())
        assertTrue(a.sets(a.item).isEmpty())
        a.record(false)
        assertEquals(5.0,a.item.kg,0.0)
        assertEquals(8,a.item.lo)
        assertEquals(top.drops.first(),a.nextDrop())
        a.addDrop(6.0,10,2)
        assertEquals(top.drops.last(),a.nextDrop())
        a.addDrop(4.0,12,0)
        assertNull(a.nextDrop())
        val copy=backup(gson.toJson(s)).active!!
        assertEquals(1,copy.logged().count {it.working()})
        assertEquals(5,copy.total())
        repeat(3){copy.undo()}
        assertEquals(top,copy.item.goal())
        assertEquals(6,copy.item.lo)
        assertEquals(8.0,copy.item.kg,0.0)
    }
    @Test fun repeatSlotsRetainTargets(){
        val s=Store()
        val main=Move("row",1,8,10,load=5.0)
        val warm=main.copy(section="Warm-up",optional=true,load=2.0)
        s.saveRoutine(0,null,listOf(warm,main))
        val a=Session(0,s.lineup(0,false))
        s.active=a
        assertEquals(listOf(2.0,5.0),a.items.map {it.kg})
        assertEquals(listOf(1),s.shortened(a.items,1,setOf("slot/1")).map {it.slot}.filter {it==1})
        a.record(false)
        assertFalse(a.log.single().working())
        assertEquals(1,a.item.slot)
        s.setDefault(main.exercise,3.0)
        assertEquals(5.0,a.item.kg,0.0)
        assertEquals(listOf(warm,main),backup(gson.toJson(s)).active!!.moves())
    }
    @Test fun keyboardDockSelectsSubmissionInsteadOfSecondaryActions(){
        assertTrue(submitLabel("Save routine"))
        assertTrue(submitLabel("Log sets"))
        assertTrue(submitLabel("Apply setup"))
        assertFalse(submitLabel("Cancel"))
        assertFalse(submitLabel("Delete workout"))
    }
    @Test fun cameraPreviewAccountsForScreenAndFrontMirror(){
        assertEquals(90,cameraRotation(90,0,false))
        assertEquals(0,cameraRotation(90,90,false))
        assertEquals(270,cameraRotation(90,180,false))
        assertEquals(90,cameraRotation(270,0,true))
        assertEquals(0,cameraRotation(270,90,true))
    }
    @Test fun photoMigrationKeepsBackupsSelfContainedAndRetiresOnlyAfterCommit(){
        val dir=java.io.File("build/tmp/photos-"+java.util.UUID.randomUUID())
        val storage=PhotoFiles(dir)
        val p=Pic(today(),"data:image/jpeg;base64,/9j/")
        val old=Store().apply {pics.add(p)}
        val migrated=storage.read(gson.toJson(old))
        val snapshot=SaveSnapshot(migrated)
        val json=storage.index(snapshot)
        storage.committed()
        assertFalse(json.contains("base64"))
        val file=dir.listFiles()!!.single()
        assertEquals(p,PhotoFiles(dir).read(json).pics.single())
        migrated.day().water=250
        storage.index(SaveSnapshot(migrated))
        assertEquals(file,dir.listFiles()!!.single())
        assertEquals(p,backup(PhotoWriter().json(snapshot)).pics.single())
        migrated.pics.clear()
        storage.index(SaveSnapshot(migrated))
        assertTrue(file.exists())
        storage.committed()
        assertFalse(file.exists())
        assertTrue(storage.read(json).pics.single().data.startsWith("private-jpeg:"))
    }
    @Test fun restActionsRejectExpiredAndReplacedDeadlines(){
        val initial=Timer("Rest",90.0,start=5000).deadline()
        assertEquals(95000L,initial)
        val next=restActionDeadline(initial,initial,true,6000)!!
        assertEquals(110000L,next)
        assertNull(restActionDeadline(next,initial,false,7000))
        assertNull(restActionDeadline(next,next,true,next))
        assertEquals(0L,restActionDeadline(next,next,false,8000))
        val saved=Walk(5000,24,reading=18000)
        assertTrue(saved.acceptsCommand(5000,0))
        assertFalse(saved.recover().acceptsCommand(5000,0))
        assertEquals(18000L,saved.recover().parts(500000).single().second.end)
    }
    @Test fun equipmentFiltersFollowProfiles(){
        val s=Store()
        val floor=exercises.getValue("floor")
        s.prefs.availableGear=setOf("Cable")
        assertFalse(s.available(floor))
        assertTrue(s.available(exercises.getValue("wall")))
        s.switchKit()
        assertTrue(s.available(floor))
        val copy=backup(gson.toJson(s))
        copy.switchKit()
        assertFalse(copy.available(floor))
    }
    @Test fun separateReminderSchedulesAndOvernightQuietHours(){
        val s=Store()
        s.reminders+=Reminder("Weekday","Workout","07:00","12345")
        s.reminders+=Reminder("Weekend","Workout","10:00","67")
        s.quietFrom="22:00";s.quietTo="06:00"
        val saved=backup(gson.toJson(s))
        val friday=java.time.ZonedDateTime.parse("2026-01-02T08:00:00+05:30")
        assertEquals(listOf(3L,1L),saved.reminders.map {
            val millis=nextAlarm(it.time,it.days,friday)
            java.time.Instant.ofEpochMilli(millis).atZone(friday.zone).toLocalDate().toEpochDay()-friday.toLocalDate().toEpochDay()
        })
        assertTrue(quietAt("22:00",saved.quietFrom,saved.quietTo))
        assertTrue(quietAt("05:59",saved.quietFrom,saved.quietTo))
        assertFalse(quietAt("06:00",saved.quietFrom,saved.quietTo))
        assertFalse(quietAt("06:00","00:00","00:00"))
        assertFalse(saved.reminders.first().copy(days="").valid())
    }
    @Test fun backdatedSetsGetBoundedTimestampsAndLongGapsCanBeCorrected(){
        val s=Store()
        val date=today().add(-1)
        val start=timestamp(date,"17:00")!!
        val a=s.pastSession("Test",start,45,listOf(s.guide("floor"),s.guide("floor").copy(kg=3.0),s.guide("row",1)))
        assertEquals(2700,a.duration)
        assertEquals(date,a.date)
        assertEquals(2,a.items.first().sets)
        assertTrue(a.log.all {it.at in start..a.ended})
        s.quickLogs+=a
        assertEquals(3,backup(gson.toJson(s)).quickLogs.single().log.size)
        val resumed=a.copy(ended=0,breaks=60000)
        assertTrue(resumed.longGap(a.ended+4*3600000))
        assertThrows(IllegalArgumentException::class.java){resumed.finishAt(start+1000,"Partial")}
        resumed.finishAt(a.ended,"Partial")
        assertEquals(2640,resumed.duration)
    }
    @Test fun snapshotsFreezePhotosAndExcludeTheirPayloadFromForegroundEncoding(){
        val s=Store()
        val writer=PhotoWriter()
        val photo=Pic(today(),"data:image/jpeg;base64,/9j/","Front","Summer")
        s.pics+=photo
        val pending=SaveSnapshot(s)
        s.pics.clear()
        assertFalse(pending.state.contains("base64"))
        assertEquals(photo,backup(writer.json(pending)).pics.single())
        assertTrue(backup(writer.json(SaveSnapshot(s))).pics.isEmpty())
    }
    @Test fun plannedMealsDontAffectIntakeAndUnknownNutrientsStayUnknown(){
        val s=Store()
        val food=listOf("Bowl",200.0,10.0,20.0,5.0)
        val row=Meal(food,200.0,"Lunch",extra=mapOf("Fiber (g)" to 2.0,"Sugar (g)" to 0.0))
        s.plannedMeals[today()]=mutableListOf(row)
        s.recipes.add(food)
        s.batches["Bowl"]=Batch(listOf(Meal(foods.first(),100.0,"Ingredient")),400.0,2,0.0)
        val copy=backup(gson.toJson(s))
        assertEquals(50.0,copy.shopping(listOf(row)).values.single(),0.0)
        assertEquals(0.0,copy.day().total(1),0.0)
        copy.eat(today(),0)
        assertTrue(copy.plannedMeals.isEmpty())
        assertEquals(400.0,copy.day().total(1),0.0)
        assertEquals(4.0,copy.day().meals.nutrient("Fiber (g)")!!,0.0)
        assertEquals(0.0,copy.day().meals.nutrient("Sugar (g)")!!,0.0)
        assertNull(copy.day().meals.nutrient("Sodium (mg)"))
        assertNull((copy.day().meals+row.copy(extra=null)).nutrient("Fiber (g)"))
    }
    @Test fun habitsSkipRestDaysAndJournalRequiresExplicitExport(){
        val h=Habit("Pages",setOf(0,2,4),3)
        h.record("2026-01-05",3);h.record("2026-01-07",-1);h.record("2026-01-09",5)
        assertEquals(2,h.streak("2026-01-10"))
        assertEquals(0,h.streak("2026-01-13"))
        assertTrue(h.copy(target=10).met("2026-01-05"))
        val s=Store()
        s.personalHabits+=h
        s.journalEntries[today()]=mapOf("Mood" to "keep private")
        val data=gson.toJson(s)
        assertFalse(portable(data,true,true).contains("keep private"))
        assertEquals(s.journalEntries,backup(portable(data,false,false,true)).journalEntries)
        assertEquals(h,backup(data).personalHabits.single())
    }
    @Test fun dashboardOrderingDoesNotHideCalendarPreviews(){
        val s=Store()
        assertEquals("Steps",s.dashboard(true,false).first())
        s.cardOrder=listOf("Protein","Water","Workout")
        s.hiddenCards=setOf("Workout")
        val copy=backup(gson.toJson(s))
        assertEquals(listOf("Protein","Water"),copy.dashboard(false,false))
        assertTrue("Workout" in copy.dashboard(false,true))
    }
    @Test fun shortSessionsKeepPairsAndLocalSorenessStaysLocal(){
        val s=Store()
        s.dayRoutines[0]=listOf(Move("floor",3,8,10,pair=true),Move("row",2,8,10),Move("calf",3,8,10))
        val muscle=exercises.getValue("calf").muscles.first()
        s.day().ratings=mapOf("$muscle · Left" to 5)
        val items=s.lineup(0,true)
        assertEquals(listOf(3,2,1),items.map {it.sets})
        assertEquals(listOf("floor","row"),s.shortened(items,1,setOf("row")).map {it.id})
        s.avoidUntil["floor"]=today()
        s.preferredMoves["floor"]="push"
        s.excludedMoves+="calf"
        val restored=backup(gson.toJson(s))
        assertEquals(listOf("push","row"),restored.lineup(0).map {it.id})
        assertFalse(restored.avoiding("floor",today().add(1)))
        assertEquals(3,s.replacement(items[0],exercises.getValue("push")).sets)
    }
    @Test fun starterPlansRespectTimeEquipmentAndWeekdays(){
        val s=Store()
        s.prefs.body=true
        for(goal in aims)for(level in levels.indices)for(type in 0..3){
            val moves=s.starter(type,goal,level,10)
            assertTrue(validRoutine(moves))
            assertTrue(s.estimate(moves)<=600)
            assertTrue(moves.all {it.exercise.gear==0})
        }
        val week=starterWeek(setOf(2,4),"Strength")
        assertEquals(listOf(-1,-1,0,-1,1,-1,-1),week)
        s.trackOnly=true;s.startConfirmed=true
        assertTrue(s.alarmDates().isEmpty())
        assertTrue(backup(gson.toJson(s)).trackOnly)
        assertTrue(s.missedQueue(today().add(30)).isEmpty())
    }
    @Test fun profilesKeepRackGapsAndIndependentProgression(){
        val s=Store()
        val floor=exercises.getValue("floor")
        s.setDefault(floor,5.0)
        s.profiles["Studio"]=s.currentKit().copy(rack="2, 5, 7x1, 9".parseRack()!!,configured=true)
        s.selectProfile("Studio")
        assertEquals(listOf(2.0,5.0,9.0),s.prefs.loads(2).keys.toList())
        assertTrue(7.0 in s.prefs.loads(1))
        assertNull("2x0, 4".parseRack())
        assertNull("2, 2".parseRack())
        s.setDefault(floor,9.0)
        s.logLift(floor,today(),9.0,10,2,2)
        val copy=backup(gson.toJson(s))
        copy.selectProfile("Gym")
        assertNull(copy.custom["floor"])
        copy.selectProfile("Home")
        assertEquals(5.0,copy.guide("floor").kg,0.0)
        copy.selectProfile("Studio")
        assertEquals(9.0,copy.guide("floor").kg,0.0)
        assertEquals(2,Prefs().plateChanges(4.0,6.0,2).size)
    }
    @Test fun duplicateBodyweightSwapsIdentifyLostPairs(){
        val s=Store()
        s.dayRoutines[0]=listOf(Move("press",3,8,10,pair=true),Move("triceps",2,10,12))
        assertTrue(s.swapPreview(0).any {"2 sets removed" in it})
        assertTrue(s.swapPreview(0).any {"Unpaired" in it})
    }
    @Test fun recordAndWorkoutImagesOmitPrivateFieldsByDefault(){
        val a=Session(0,mutableListOf(Store().guide("floor").copy(kg=17.0)),notes="private",date=today(),location="Studio")
        a.record(false)
        val x=a.log.single()
        val lift=LiftRecord(a,x,"Heaviest lift",13.0,17.0,"kg")
        val reps=LiftRecord(a,x,"Most reps at 17 kg",7.0,9.0,"reps")
        for(record in listOf(lift,reps,null)){
            val hidden=a.highlight(record,false,false,false).toString()
            assertTrue(listOf("private","Studio","kg",today(),"17","13").none {it in hidden})
            val visible=a.highlight(record,true,true,true).toString()
            assertTrue(listOf("Studio","kg",today()).all {it in visible})
            assertFalse("private" in visible)
        }
    }
    @Test fun inputErrorsMatchSaveRanges(){
        assertNull("".amount(1.0,700.0,true))
        assertNotNull("".whole(0,10))
        assertNull("0".whole(0,10))
        assertNotNull("1.5".whole(0,10))
        assertNotNull("NaN".amount(0.0,100.0))
        assertNull("0.01".amount(.01,50.0))
        assertNotNull("24:30".timeError())
        assertNull("00:30".timeError())
    }
    @Test fun restoredWalkRejectsStaleCommandsAndSkipsTheOfflineGap(){
        val active=Walk(1000,8,baseline=170,reading=17000)
        val saved=gson.fromJson(gson.toJson(active),Walk::class.java).recover()
        assertTrue(saved.interrupted)
        assertFalse(saved.acceptsCommand(active.id,0))
        assertFalse(saved.acceptsCommand(999,saved.paused))
        assertTrue(saved.acceptsCommand(active.id,17000))
        assertEquals(17000L,saved.parts(980000).single().second.end)
        val resumed=saved.toggle(980000).sample(500,false,981000)
        assertFalse(resumed.interrupted)
        assertEquals(8,resumed.steps)
        assertEquals(17000L,resumed.activeMs(981000))
    }
    @Test fun foodLabelsKeepOriginalPortionAndPreparation(){
        val s=Store()
        val f=listOf("Rice bowl",120.0,1.0,29.0,0.0)
        s.recipes.add(f)
        val label=FoodLabel(200.0,listOf(240.0,2.0,58.0,0.0),"Drained")
        s.labels[f.title]=label
        val copy=backup(gson.toJson(s))
        assertEquals(label,copy.labels[f.title])
        assertEquals("Drained · Rice bowl",copy.foodTitle(f))
        assertFalse(label.copy(grams=10.0).valid())
    }
    @Test fun damagedRecordCanOnlyBeRecoveredIntoValidatedMerge(){
        val source=Store()
        source.day().water=700
        source.day(today().add(-1)).water=-1
        val f=listOf("Oats",300.0,10.0,50.0,5.0)
        source.recipes+=f
        source.batches["Oats"]=Batch(listOf(Meal(f,200.0,"Breakfast")),200.0,2,0.0)
        val preview=inspectBackup(gson.toJson(source))
        assertTrue(preview.skipped.single().contains(today().add(-1)))
        assertEquals(1,preview.valid.days.size)
        val local=Store()
        local.day().water=900
        val merged=mergeBackup(gson.toJson(local),preview.valid,parts.toSet()).state
        assertEquals(900,merged.day().water)
        assertEquals(2,merged.batches.getValue("Oats").portions)
    }
    @Test fun separateExportsFilterDatesAndOmitPrivateNotes(){
        val s=Store()
        s.prefs.name="Private name"
        s.day().cardio+=Cardio("Run",23,note="Private note")
        s.day(today().add(-1)).cardio+=Cardio("Bike",30)
        val csv=s.sectionCsv("Activities",today(),today())
        assertTrue("Run" in csv && "Bike" !in csv)
        for(k in sections)assertFalse(s.sectionCsv(k,today(),today()).contains("Private"))
        assertFalse(diagnosticText("1.5.0",35,true,true).contains("Private"))
    }
    @Test fun dailyContextRetainsOriginalWeightAndOvernightSleep(){
        val s=Store()
        val second=ScaleReading(65.0,"15:00","Gym","After workout","")
        s.days[today()]=Day(weight=64.0).withReading(65.0,second).copy(
            tape=mapOf("Left calf" to 40.0),sleepTimes=SleepTimes("23:00","06:30",20),ratings=mapOf("Stress" to 3))
        val copy=backup(gson.toJson(s))
        assertEquals(470,copy.day().sleepTimes!!.minutes())
        assertEquals(listOf(64.0,65.0),copy.day().readings.map {it.kg})
        assertEquals(65.0,copy.measurements("weight").single().second,0.0)
        assertEquals(40.0,copy.tapeHistory("Left calf").single().second,0.0)
        assertNull(SleepTimes("01:00","01:00",0).minutes())
    }
    @Test fun countOnlyRestWhileTimerRunsAndKeepSummariesPrivate(){
        val s=Store()
        val x=s.guide("floor").copy(value=6,kg=10.0)
        assertEquals(12.0,x.estimatedMax()!!,0.0)
        assertNull(x.copy(warmup=true).estimatedMax())
        val a=Session(0,mutableListOf(x),date=today(),notes="private",location="Gym")
        a.measureRest(Timer("Rest",90.0,start=1000L),1000L)
        a.measureRest(null,6000L);a.measureRest(null,10000L)
        assertEquals(5000L,a.restMs)
        a.record(false)
        val card=a.shareSummary(false,false,false)
        assertTrue(listOf("private","Gym",today(),"kg").none {it in card})
        s.sessions.add(a)
        val b=a.copy(i=1)
        s.sessions.add(b)
        assertSame(a,s.comparable(b))
        assertEquals(2,s.muscleLog(x.e.muscles.first(),today(),today()).size)
    }
    @Test fun viewerRestoresOnlySupportedSpeeds(){
        val s=Store()
        s.prefs.demoSpeed=.25f
        assertEquals(.25f,backup(gson.toJson(s)).prefs.demoSpeed)
        s.prefs.demoSpeed=-1f
        assertTrue(runCatching {backup(gson.toJson(s))}.isFailure)
    }
    @Test fun cancelledInstallerDoesNotClaimSuccess(){
        assertTrue(installOutcome(0).contains("cancelled"))
        assertFalse(installOutcome(1).contains("accepted"))
        assertTrue(installOutcome(-1).contains("accepted"))
    }
    @Test fun portionsAliasesAndRecipesSurviveFoodCorrections(){
        val s=Store()
        val f=listOf("Roti, plain",200.0,5.0,35.0,3.0)
        assertTrue(f.matchesFood("chapati") && f.matchesFood("রুটি"))
        assertFalse(validLabel(listOf(400.0,5.0,30.0,0.0),20.0))
        val meal=Meal(f,60.0,"Lunch")
        s.day().meals.add(meal)
        assertEquals(f,s.suggestions("Lunch").single())
        s.units[f.title]=Portion("Roti",30.0)
        val recipe=s.batchFood("Wrap",listOf(meal),120.0)
        assertEquals(100.0,recipe.n(1),0.0)
        s.batches["Wrap"]=Batch(listOf(meal),120.0,2,0.0)
        s.recipes.add(recipe)
        s.day().meals+=Meal(recipe,60.0,"Dinner")
        val restored=backup(gson.toJson(s))
        assertEquals(60.0,restored.remaining(recipe,restored.batches.getValue("Wrap")),0.0)
        assertEquals("Roti",restored.units.getValue(f.title).name)
        restored.updateFood(0,listOf("Wrap",120.0,4.0,20.0,2.0),true)
        assertEquals(120.0,restored.day().meals.last().food.n(1),0.0)
    }
    @Test fun walkSplitsBySensorTimeAcrossMidnightAndExcludesPausedTime(){
        val start=java.time.Instant.parse("2026-06-01T23:55:00Z").toEpochMilli()
        val w=Walk(start,0,date="2026-06-01",zoneId="UTC").sample(10,false,start)
            .sample(20,false,start+60000).sample(40,false,start+360000)
        val parts=w.parts(start+1200000)
        assertEquals(listOf(10,20),parts.map {it.second.steps})
        assertEquals(listOf(5,15),parts.map {it.second.min})
        val paused=Walk(start,0,date="2026-06-01",zoneId="UTC",timerOnly=true).toggle(start+60000).toggle(start+420000)
        assertEquals(listOf(1,2),paused.parts(start+540000).map {it.second.min})
        assertEquals(20,w.stepsOn("2026-06-02"))
    }
    @Test fun goalBaselineAndCalendarMeansSurviveGaps(){
        val day="2026-05-10"
        val s=Store()
        s.day(day).weight=80.0
        s.goals["weight"]=MetricGoal(70.0,80.0,day,null)
        assertEquals(40.0,backup(gson.toJson(s)).goals.getValue("weight").progress(76.0)!!,0.0)
        assertEquals(1,s.largeChanges(day.add(2),s.day(day).copy(weight=90.0).values()).size)
        assertEquals(listOf(0.0,5.0,20.0),rollingWeek(listOf(day to 0.0,day.add(6) to 10.0,day.add(13) to 20.0)))
    }
    @Test fun originalTargetsOutliveOverridesCorrectionsAndUndo(){
        val s=Store()
        val x=s.guide("floor")
        val target=x.planned()
        val a=Session(0,mutableListOf(x))
        s.active=a
        x.kg=9.0;x.finish="Partial reps";x.value=7
        a.record(false)
        assertNull(x.finish)
        assertFalse(a.log.single().working())
        a.correct(0,10.0,6,2,"",false)
        assertEquals(target,backup(gson.toJson(s)).active!!.log.single().planned())
        a.undo()
        assertEquals("Partial reps",x.finish)
    }
    @Test fun timelineUsesExactSetAndRecomputesSessionVolume(){
        val s=Store()
        val e=exercises.getValue("floor")
        s.logLift(e,today().add(-1),5.0,8,2,2)
        s.logLift(e,today(),6.0,8,2,2)
        assertEquals(1,s.records().first {it.kind=="Heaviest lift"}.ordinal())
        assertEquals(2,s.records().first {it.kind=="Session volume"}.ordinal())
        s.quickLogs.last().practice=true
        assertTrue(s.records().isEmpty())
    }
    @Test fun legacyBackupWithPausedDropAndPhotoKeepsItsData(){
        val s=Store()
        s.startConfirmed=true
        // Synthetic 160 x 200 JPEG with a green rectangle and no personal metadata.
        val photo="/9j/4AAQSkZJRgABAQEAYABgAAD/2wBDAAMCAgMCAgMDAwMEAwMEBQgFBQQEBQoHBwYIDAoMDAsKCwsNDhIQDQ4RDgsLEBYQERMUFRUVDA8XGBYUGBIUFRT/2wBDAQMEBAUEBQkFBQkUDQsNFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBT/wAARCADIAKADASIAAhEBAxEB/8QAHwAAAQUBAQEBAQEAAAAAAAAAAAECAwQFBgcICQoL/8QAtRAAAgEDAwIEAwUFBAQAAAF9AQIDAAQRBRIhMUEGE1FhByJxFDKBkaEII0KxwRVS0fAkM2JyggkKFhcYGRolJicoKSo0NTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqDhIWGh4iJipKTlJWWl5iZmqKjpKWmp6ipqrKztLW2t7i5usLDxMXGx8jJytLT1NXW19jZ2uHi4+Tl5ufo6erx8vP09fb3+Pn6/8QAHwEAAwEBAQEBAQEBAQAAAAAAAAECAwQFBgcICQoL/8QAtREAAgECBAQDBAcFBAQAAQJ3AAECAxEEBSExBhJBUQdhcRMiMoEIFEKRobHBCSMzUvAVYnLRChYkNOEl8RcYGRomJygpKjU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6goOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4uPk5ebn6Onq8vP09fb3+Pn6/9oADAMBAAIRAxEAPwD8/KKKK7TiCiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKAP3Wooor+Aj4wKKKKACiiigAooooAKKKKACiiigD8KaKKK/v0+zCiiigAooooAKKKKAP3Wooor+Aj4wKKKKACiiigAooooAKKKKACiiigD8KaKKK/v0+zCiiigAooooAKKKKAP3Wooor+Aj4wKKKKACiiigAooooAKKKKACiiigD8KaKKK/v0+zCiiigAooooAKKKKAP3Wooor+Aj4wKKKKACiiigAooooAKKKKACiiigD8KaKKK/v0+zCiiigAooooAKKKKAP3Wooor+Aj4wKKKKACiiigAooooAKKKKACiiigD8KaKKK/v0+zCiiigAooooAKKKKAP3Wooor+Aj4wKKKKACiiigAooooAKKKKACiiigD8KaKKK/v0+zCiiigAooooAKKKKAP3Wooor+Aj4wKKKKACiiigAooooAKKKKACiiigD8KaKKK/v0+zCiiigAooooAKKKKAP3Wooor+Aj4wKKKKACiiigAooooAKKKKACiiigD8KaKKK/v0+zCiiigAooooAKKKKAP3Wooor+Aj4wKKKKACiiigAooooAKKKKACiiigD8KaKKK/v0+zCiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKAP/2Q=="
        s.pics+=Pic(today(),"data:image/jpeg;base64,$photo")
        s.cues["floor"]="seat 4"
        s.dayRoutines[0]=listOf(exercises.getValue("floor").move())
        val a=Session(0,mutableListOf(s.guide("floor").copy(kg=6.0)),paused=now())
        s.active=a
        a.record(false);a.addDrop(4.0,6,1)
        s.timer=Timer("Rest",50.0,paused=true)
        val legacy=com.google.gson.JsonParser.parseString(gson.toJson(s)).asJsonObject
        legacy.remove("versions")
        for(k in listOf("items","log"))legacy["active"].asJsonObject[k].asJsonArray.forEach {
            it.asJsonObject.remove("plannedKg");it.asJsonObject.remove("plannedValue")
        }
        val fixture=legacy.toString()
        java.io.File("build/tmp/Repform-migration.json").apply {parentFile.mkdirs();writeText(fixture)}
        val plain=gson.toJson(backup(fixture))
        val copy=backup(unlock(protect(plain,"migration fixture"),"migration fixture"))
        assertEquals(plain,gson.toJson(copy))
        assertTrue(photo.startsWith("/9j/"))
        assertTrue(copy.active!!.paused>0 && copy.active!!.log.last().drop && copy.timer!!.paused)
        assertNull(copy.active!!.item.planned())
        assertEquals(s.pics,copy.pics);assertEquals(s.cues,copy.cues);assertEquals(s.dayRoutines,copy.dayRoutines)
    }
    @Test fun templateCheckpointsSurviveRenamesAndStockResets(){
        val s=Store()
        val first=listOf(exercises.getValue("floor").move())
        val second=listOf(first.single().copy(sets=8))
        s.saveRoutine(0,null,first)
        s.saveRoutine(0,null,null)
        s.saveNamed("A",first)
        s.saveNamed("B",second,"A")
        s.savedRoutines.remove("A")
        val copy=backup(gson.toJson(s))
        assertEquals(first,copy.versions.getValue("named/B").single().moves)
        assertEquals(listOf(first,null),copy.versions.getValue("type/0").map {it.moves})
        assertTrue(second.sheet().contains("8 ×"))
        assertFalse(second.sheet().contains("kg"))
    }
    @Test fun restPreviewListsTheEquipmentOnceAndShowsLoadedTargets(){
        val s=Store()
        val plain=s.guide(exercises.values.first {it.gear==0}.id)
        assertEquals("${plain.e.name} · Bodyweight",plain.restPreview())
        val lift=s.guide("floor")
        assertEquals("${lift.e.name} · Dumbbell · ${lift.weight()}",lift.restPreview())
        assertEquals("1 set",1.setCountLabel())
        assertEquals("2 sets",2.setCountLabel())
    }
    @Test fun screenReaderLabelsDescribeIconActions(){
        assertEquals("Substitute exercise",actionName("Repeat2"))
        assertEquals("Show choices",actionName("ChevronDown"))
        assertEquals("Remove",actionName("Trash2"))
    }
    @Test fun assistedRepsRewardLessSupportAndDoNotInflateVolume(){
        exercises=exercises+gymCatalog().associateBy {it.id}
        val s=Store()
        val e=exercises.getValue("gym_apull")
        s.logLift(e,today().add(-1),20.0,8,1,2)
        s.logLift(e,today(),15.0,8,1,2)
        assertEquals(0.0,s.quickLogs.last().volume(),0.0)
        assertTrue(s.records().any {it.kind.startsWith("Least assistance") && it.value==15.0})
        val carry=exercises.getValue("carry")
        s.logLift(carry,today().add(-2),8.0,30,1,-1,10.0)
        s.logLift(carry,today().add(-1),8.0,30,1,-1,15.0)
        assertTrue(backup(gson.toJson(s)).records().any {it.kind=="Longest distance"})
    }
    @Test fun barInventoryAndSingleSetOverrides(){
        val s=Store()
        s.collarMass=1.0
        val (total,plates)=s.platesPerSide(62.0)
        assertEquals(62.0,total,0.0)
        assertEquals(1,plates.sum())
        assertEquals(62.0,s.platesPerSide(62.6).first,0.0)
        val a=Session(0,mutableListOf(s.guide("floor").copy(kg=3.0,restoreKg=5.0)))
        a.record(false)
        assertEquals(5.0,a.item.kg,0.0)
        assertEquals(3.0,a.log.single().kg,0.0)
        a.undo()
        assertEquals(3.0,a.item.kg,0.0)
    }
    @Test fun pausedCalendarAndExportKeepPlanIndices(){
        val s=Store()
        val start="2026-02-01"
        s.plan=cycle(start)
        s.retired+=1
        assertTrue(s.pausePlan(start.add(7),start))
        assertEquals(start.add(7),s.plan.first().date)
        assertEquals(1,s.plan.first().num)
        assertEquals("2026-01-26",start.weekOf(1))
        assertEquals(start,start.weekOf(7))
        assertEquals(29,Regex("BEGIN:VEVENT").findAll(s.ical()).count())
        assertTrue(s.ical().contains("DATE:20260208"))
        assertTrue(s.missedQueue(start.add(7)).isEmpty())
        val totals=s.periodTotals(start..start.add(7))
        assertEquals(2,totals["Planned sessions"])
        assertEquals(1,totals["Skipped workouts"])
    }
    @Test fun drinkEditsPreserveLegacyTotalsAndCaffeine(){
        val d=Day(water=350)
        assertTrue(d.replaceDrink(-1,Drink(250,"08:00","Coffee",80)))
        assertEquals(600,d.water)
        assertTrue(d.replaceDrink(0,Drink(300,"08:30","Coffee",85)))
        assertFalse(d.replaceDrink(-1,Drink(300,"28:00","Coffee")))
        assertEquals(650,d.water)
        val s=Store()
        s.days[today()]=d
        val restored=backup(gson.toJson(s)).day()
        assertEquals(85,restored.drinks.single().caffeine)
        assertTrue(restored.replaceDrink(0,null))
        assertEquals(350,restored.water)
    }
    @Test fun nutritionTargetsSwitchByDateAndMealsKeepTheirPortions(){
        val s=Store()
        s.targets=listOf(1,2,3,4)
        s.trainingTargets=listOf(5,6,7,8)
        s.day().meals+=Meal(listOf("Lunch",300.0,17.0,20.0,0.0),125.0,"Lunch","12:00")
        s.savedMeals["Lunch"]=s.day().meals.toList()
        val copy=backup(gson.toJson(s))
        assertEquals(s.trainingTargets,copy.goalFor(today()))
        assertEquals(s.targets,copy.goalFor(today().add(-1)))
        assertEquals(375.0,copy.day().total(1),0.0)
        assertEquals(copy.day().meals,copy.savedMeals["Lunch"])
    }
    @Test fun selectiveRestorePreservesOccupiedDaysAndIsIdempotent(){
        val original=Store()
        original.day().water=500
        val input=Store()
        input.day().water=600
        input.day(today().add(-1)).water=400
        input.savedRoutines["A"]=listOf(Move("floor",2,8,12))
        val a=Session(0,input.lineup(0),date=today())
        a.record(false)
        input.sessions+=a
        val selected=setOf("Daily logs","Workouts")
        val first=mergeBackup(gson.toJson(original),input,selected)
        assertEquals(2,first.added)
        assertEquals(1,first.skipped)
        assertEquals(500,first.state.day().water)
        assertEquals(400,first.state.day(today().add(-1)).water)
        assertEquals(FREE_WORKOUT,first.state.quickLogs.single().i)
        assertTrue(first.state.savedRoutines.isEmpty())
        assertEquals(0,mergeBackup(gson.toJson(first.state),input,selected).added)
        assertTrue(original.quickLogs.isEmpty())
        assertTrue(backupOverdue(10,30L*86400000+10))
        assertFalse(backupOverdue(10,100))
    }
    @Test fun holidayAndSnoozePreferencesSurviveRestore(){
        val now=java.time.ZonedDateTime.parse("2026-01-05T06:00:00+05:30")
        val days=(0..13).map {"2026-01-05".add(it)}.toSet()
        assertEquals(now.plusWeeks(2).plusHours(1).toInstant().toEpochMilli(),nextAlarm("07:00","1",now,days))
        val s=Store()
        s.prefs=s.prefs.copy(excludedDates=days,snoozeLimit=0,alarmSound="Silent",alarmBuzz=false)
        assertEquals(s.prefs,backup(gson.toJson(s)).prefs)
        s.prefs.snoozeLimit=11
        assertThrows(IllegalArgumentException::class.java){backup(gson.toJson(s))}
    }
    @Test fun walkRecoveryAndAutomaticPauseRespectMotionBoundaries(){
        val w=Walk(1000,0,autoPause=true,movingAt=1000,environment="Indoor")
            .sample(100,false,2000).sample(110,false,11000)
        assertEquals(10000L,w.recover().activeMs(500000))
        val next=w.sample(120,false,111000)
        assertEquals(20,next.steps)
        assertEquals(70000L,next.activeMs(111000))
        assertEquals("Indoor",next.entry(111000).environment)
        assertEquals(70000L,next.toggle(111000).toggle(221000).recover().activeMs())
        assertEquals("100 steps/h to midnight",Store().apply {stepGoal=1400}.stepPace(200,java.time.LocalTime.NOON))
    }
    @Test fun chartSpacingReflectsCalendarGaps(){
        val dates=listOf("2026-01-01","2026-01-02","2026-01-11")
        assertEquals(listOf(0f,.1f,1f),pointsByDate(dates.map {it to 1.0}))
        assertEquals(listOf(.5f),pointsByDate(listOf(today() to 2.0)))
    }
    @Test fun practiceAndEarlyFinishesDoNotChangeProgression(){
        val s=Store()
        val x=exercises.getValue("floor")
        s.logLift(x,today().add(-2),8.0,5,3,-1)
        for(n in 0..1){
            val date=today().add(-1+n)
            val a=Session(n,mutableListOf(s.guide("floor")),date=date,practice=n==0,outcome=if(n==0)"Complete" else "Early")
            a.item.kg=1.0
            repeat(a.item.sets){a.record(false)}
            s.sessions.add(a)
        }
        assertEquals(8.0,s.guide("floor").kg,0.0)
        assertEquals("8",effortLabels("RPE")[3])
        val a=s.sessions.first()
        a.item.sets++
        assertEquals(0,a.next())
        a.record(false)
        assertEquals(-1,a.next())
        assertEquals(a.item.sets,a.log.size)
    }
    @Test fun exerciseRestAndNoteVersionsRoundTripPrivately(){
        val s=Store()
        s.saveCue("floor","narrow","note one")
        s.saveCue("floor","wide","note two")
        s.exerciseRest["floor"]=35
        val recovered=backup(portable(gson.toJson(s),true,true))
        assertEquals(4,recovered.noteHistory["floor"]!!.size)
        assertEquals(35,recovered.restFor(s.guide("floor")))
        assertEquals(0,recovered.restFor(s.guide("floor").copy(rest=0)))
        assertTrue(backup(portable(gson.toJson(s),true,false)).noteHistory.isEmpty())
    }
    @Test fun rotationsContinueAcrossCyclesAndSkipLockedWorkouts(){
        val s=Store()
        s.savedRoutines["A"]=listOf(Move("floor",3,8,10))
        s.savedRoutines["B"]=listOf(Move("row",2,8,10))
        s.retired.add(0)
        s.setRotation(listOf("My · A","Rest","My · B"),today())
        assertEquals(today().add(2),s.plan[1].date)
        assertEquals("B",s.plan[1].named)
        assertEquals("A",s.plan[2].named)
        assertFalse(today() in s.alarmDates())
        val copy=backup(gson.toJson(s))
        val next=copy.nextCycle(copy.plan.last().date.add(1))
        assertNotEquals(copy.plan.last().named,next.first().named)
        copy.repeatCycle(copy.plan.last().date.add(1))
        assertEquals(60,backup(gson.toJson(copy)).plan.size)
        assertFalse(copy.validRotation(listOf("Rest")))
        copy.applyWeek(classicWeek)
        assertTrue(copy.rotation.isEmpty())
    }
    @Test fun moveAndUndoWholeSuperset(){
        val draft=RoutineDraft(Store(),0,null)
        val before=listOf(Move("floor",3,8,10,pair=true),Move("row",2,8,10),Move("curl",1,8,10))
        draft.moves=before
        draft.moveGroup(1,1)
        assertEquals(listOf("curl","floor","row"),draft.moves.map {it.id})
        assertTrue(draft.moves[1].pair)
        draft.undo()
        assertEquals(before,draft.moves)
        assertEquals(7,Store().weekCopies(today(),today().add(7)).size)
    }
    @Test fun variantsStayDistinctUntilConfirmedMerge(){
        val catalog=gymCatalog()
        assertTrue(catalog.any {it.matches("BB RDL")})
        assertTrue(catalog.any {it.matches("trx row")})
        val a=catalog.first().copy(id="own_a",attributes=mapOf("Family" to "Bench","Grip" to "Narrow"))
        val b=a.copy(id="own_b",name="Flat",attributes=mapOf("Family" to "Bench"))
        assertEquals(a.family(),b.family())
        assertTrue(a.matches("Narrow"))
        assertEquals("Push",a.tags("Pattern").single())
        val s=Store()
        s.myExercises.putAll(listOf(a,b).associateBy {it.id})
        s.activateLibrary()
        s.savedRoutines["Test"]=listOf(a.move(),b.move())
        assertNotNull(s.mergeProblem(a,b))
        s.savedRoutines["Test"]=listOf(a.move())
        s.logLift(a,today(),20.0,8,2,-1)
        assertTrue(s.history(b.id).isEmpty())
        s.mergeExercises(a,b)
        val restored=backup(gson.toJson(s))
        assertEquals(2,restored.history(b.id).single().second.size)
        assertEquals(b.id,restored.savedRoutines.getValue("Test").single().id)
        assertTrue(a.id in restored.archived)
    }
    @Test fun protectedBackupRestoresAndRejectsWrongPasswordAndDamage(){
        val s=Store()
        s.pics+=Pic(today(),"data:image/jpeg;base64,/9j/")
        s.cues["floor"]="private cue"
        s.sessions+=Session(0,s.lineup(0),notes="training note",date=today())
        s.day().water=4
        val json=gson.toJson(s)
        val filtered=portable(json,false,false)
        val password="test fixture only"
        val file=protect(filtered,password)
        assertFalse(file.contains("water"))
        val recovered=backup(unlock(file,password))
        assertEquals(4,recovered.day().water)
        assertTrue(recovered.pics.isEmpty()&&recovered.cues.isEmpty()&&recovered.sessions.single().notes.isBlank())
        assertTrue(runCatching {unlock(file,"wrong password")}.isFailure)
        val damaged=file.replaceRange(90,91,if(file[90]=='B')"C" else "B")
        assertTrue(runCatching {unlock(damaged,password)}.isFailure)
        assertEquals("training note",backup(portable(json,true,true)).sessions.single().notes)
    }
    @Test fun namedPairsSurviveEditingUntilThePartnerChanges(){
        val draft=RoutineDraft(Store(),0,null)
        draft.moves=listOf(Move("cable",3,8,10,pair=true),Move("floor",3,8,10),Move("row",3,8,10))
        draft.change(draft.moves.map {it.copy(sets=4)})
        assertTrue(draft.moves.first().pair)
        draft.shift(2,-1)
        assertFalse(draft.moves.first().pair)
    }
    @Test fun planAlarmsIgnoreCompletedAndActiveSessions(){
        val s=Store()
        s.plan=cycle("2026-01-01")
        s.sessions+=Session(0,s.lineup(0),date="2026-01-01")
        s.active=Session(1,s.lineup(1))
        val after=java.time.ZonedDateTime.parse("2026-01-01T06:00:00+05:30")
        assertEquals(after.plusDays(2).plusHours(1).toInstant().toEpochMilli(),nextScheduledAlarm("07:00",s.alarmDates(),after))
        assertNull(nextScheduledAlarm("07:00",emptySet(),after))
        val rest=Timer("Rest",90.0,start=1000)
        assertEquals(91000L,rest.deadline())
        rest.paused=true
        assertEquals(0L,rest.deadline())
    }
    @Test fun walkPauseExcludesIdleStepsAndPreservesSubMinuteTiming(){
        val start=now()-90000
        val paused=Walk(start,20,300).toggle(start+10000)
        assertEquals(10000L,paused.activeMs(start+20000))
        val resumed=paused.toggle(start+80000).count(800).count(809)
        assertEquals(29,resumed.steps)
        val s=Store()
        s.day().cardio+=resumed.entry(start+90000)
        s.timedWalk=Walk(start,0,timerOnly=true)
        val restored=backup(gson.toJson(s))
        assertEquals(20000L,restored.day().cardio.first().millis())
        assertEquals(0,restored.day().minutes())
        assertEquals(start+90000,restored.samples(true).first().end)
        assertTrue(restored.timedWalk!!.timerOnly)
    }
    @Test fun restDaysNeverBreakAPlannedStreak(){
        val s=Store()
        s.plan=cycle("2026-01-05")
        s.savedRoutines["Upper A"]=listOf(Move("floor",4,8,12))
        s.applyWeek(listOf(0,-1,1,-1,2,-1,-1),"2026-01-05",mapOf(0 to "Upper A"))
        for(i in 0..11)s.sessions+=Session(i,s.lineup(i),date=s.plan[i].date)
        assertEquals(12,s.streak("2026-02-01"))
        assertEquals(0,s.streak("2026-02-03"))
        val restored=backup(gson.toJson(s))
        assertEquals("Upper A",restored.plan[12].label)
        assertEquals("Upper A",restored.nextCycle("2026-04-06").first().label)
        assertEquals(4,restored.lineup(12,false).single().sets)
        restored.day().energy="Low"
        assertEquals(1,restored.lineup(12,true).single().sets)
    }
    @Test fun freeSessionsKeepPlanIntactAndSurvivePause(){
        val s=Store()
        val moves=listOf(Move("floor",2,8,10,pair=true),Move("row",2,8,10),Move("plank",1,20,30))
        s.savedRoutines["Upper A"]=moves
        s.beginFree("Upper A",moves)
        val a=s.active!!
        assertEquals(0,s.current())
        s.startConfirmed=true
        assertEquals("Resume Upper A",s.snapshot(emptyList()).workout)
        a.record(false)
        a.moveItem(2,1)
        assertEquals("row",a.item.id)
        assertNull(a.partner())
        assertEquals(0,s.current())
        s.applyWeek(listOf(0,1,-1,2,-1,-1,-1))
        assertEquals("Upper A",backup(gson.toJson(s)).active!!.title)
        a.date=today();s.active=null;s.quickLogs+=a
        val restored=backup(gson.toJson(s))
        assertEquals(1,restored.report()["Sessions"])
        assertNull(restored.done(0))
        assertTrue(restored.trainingLog().first().matches(restored,"upper floor"))
        assertEquals(moves,restored.savedRoutines["Upper A"])
    }
    @Test fun customMovementsSurviveRestoreWithoutChangingLiveCatalog(){
        val gym=gymCatalog()
        assertEquals(gym.size,gym.distinctBy {it.id}.size)
        assertTrue(gym.none {it.hasDemo})
        assertTrue(exercises.getValue("rdl").matches("RDL"))
        exercises=exercises+gym.associateBy {it.id}
        val s=Store()
        val row=gym.first {it.name=="Seated cable row"}.copy(id="own_custom")
        s.myExercises[row.id]=row
        s.favorites+=row.id
        s.activateLibrary()
        s.saveRoutine(1,null,listOf(row.move()))
        s.prefs.configured=true
        s.setDefault(row,42.5)
        s.logLift(row,today(),42.5,10,2,1)
        Store().activateLibrary()
        val restored=backup(gson.toJson(s))
        assertFalse(row.id in exercises)
        restored.activateLibrary()
        assertEquals(row,restored.lineup(1).single().e)
        assertEquals(42.5,restored.nextLift(row.id).kg,0.0)
        assertEquals(850.0,restored.quickLogs.single().volume(),0.0)
        s.myExercises["push"]=row
        assertThrows(IllegalArgumentException::class.java){backup(gson.toJson(s))}
    }
    @Test fun editsRecalculateChronologicalRecordsAndRespectDrops(){
        val s=Store()
        val e=exercises.getValue("floor")
        s.logLift(e,today(),80.0,5,1,-1)
        s.logLift(e,today().add(-1),10.0,10,1,-1)
        val a=s.quickLogs.first()
        assertTrue(s.records().any {it.kind=="Heaviest lift"})
        assertTrue(s.recordAlert(a.log.first())!!.startsWith("Heaviest"))
        a.correct(0,8.0,5,-1,"setup",false)
        assertTrue(s.records().isEmpty())
        assertEquals(80.0,a.volume(),0.0)
        assertEquals(8.0,s.nextLift(e.id).kg,0.0)
        assertEquals("setup",backup(gson.toJson(s)).quickLogs.first().log.first().note)
        val live=Session(0,s.lineup(0),pos=1)
        live.record(false);live.addDrop(5.0,8,1)
        assertFalse(live.canCorrect(0,4.0,10,2))
        assertFalse(live.canCorrect(1,9.0,8,2))
    }
    @Test fun unknownEffortDoesNotAuthorizeProgression(){
        val s=Store()
        val a=Session(0,mutableListOf(s.guide("floor")),date=today())
        a.item.value=12
        repeat(a.total()){a.record(false)}
        s.sessions+=a
        assertTrue(a.log.all {it.rir==-1})
        s.logLift(a.item.e,today(),1.0,5,1,0)
        assertEquals(4.0,s.guide("floor").kg,0.0)
        s.logLift(exercises.getValue("plank"),today(),0.0,30,1,-1)
        assertEquals(30,backup(gson.toJson(s)).quickLogs.last().log.single().value)
    }
    @Test fun calendarCountsUseSingularOnlyForOne(){
        assertEquals("0 sets",0.quantity("set"))
        assertEquals("1 day",1.quantity("day"))
        assertEquals("2 workouts",2.quantity("workout"))
    }
    @Test fun manualWalkAddsStepsWithoutCreatingSensorData(){
        val s=Store()
        s.day().cardio+=Cardio("Walk",20,2400)
        val restored=backup(gson.toJson(s))
        assertEquals(2400,restored.snapshot(emptyList()).steps)
        assertEquals(20,restored.day().minutes(true))
        assertTrue(restored.samples(true).isEmpty())
    }
    @Test fun healthSamplesHaveStableIdsAndExcludeManualAndOldData(){
        val s=Store()
        val time=now()
        val start=time-60000
        s.day().cardio.addAll(listOf(Cardio("Walk",5,100),Cardio("Walk",1,50,start),
            Cardio("Walk",1,50,start),Cardio("Walk",4,80,time-31*86400000L)))
        assertEquals(listOf(ActivitySample("walk-$start",start,time,steps=50)),s.samples(true,time))
        val a=Session(0,s.lineup(0),start=start,duration=45,date=today())
        a.record(false);s.sessions+=a
        s.logLift(exercises.getValue("floor"),today(),5.0,8,1,2)
        assertEquals(listOf(ActivitySample("session-$start",start,start+45000,0)),s.samples(false,time))
        assertEquals(s.samples(false,time),backup(gson.toJson(s)).samples(false,time))
    }
    @Test fun widgetCountsEachWalkOnceAndOnlyOnItsDay(){
        val s=Store()
        s.startConfirmed=true
        s.day().water=250
        s.day().cardio+=Cardio("Walk",5,350,12)
        val walks=listOf(Walk(12,350),Walk(13,46),Walk(14,50,date=today().add(-1)))
        assertEquals(Snapshot("Push · Today",396,250),s.snapshot(walks))
        s.active=Session(0,s.lineup(0))
        assertEquals("Resume Push",s.snapshot(walks).workout)
        assertEquals(0,s.snapshot(walks,today().add(1)).steps)
    }
    @Test fun alarmsUseLocalWeekdaysAndSurviveDaylightSaving(){
        val friday=java.time.ZonedDateTime.parse("2026-03-06T07:00:00-05:00[America/New_York]")
        assertEquals(friday.plusDays(3).toInstant().toEpochMilli(),nextAlarm("07:00","15",friday))
        assertEquals(friday.plusWeeks(1).toInstant().toEpochMilli(),nextAlarm("07:00","5",friday))
        assertEquals(friday.plusMinutes(1).toInstant().toEpochMilli(),nextAlarm("07:01","5",friday))
        val s=Store()
        s.prefs.alarm="07:00";s.prefs.alarmDays="08"
        assertThrows(IllegalArgumentException::class.java){backup(gson.toJson(s))}
    }
    @Test fun weeklySplitKeepsHistoryAndSkipsRestDates(){
        val s=Store()
        s.plan=cycle("2026-01-05")
        val a=Session(1,s.lineup(1),date=s.plan[1].date)
        s.sessions+=a
        s.active=Session(3,s.lineup(3))
        s.saveRoutine(2,2,listOf(Move("plank",2,10,20)))
        val week=listOf(0,-1,1,-1,2,-1,-1)
        s.applyWeek(week,"2026-01-06")
        assertEquals("2026-01-05",s.plan[0].date)
        assertEquals("2026-01-06",s.plan[1].date)
        assertEquals(2,s.plan[2].type)
        assertEquals("2026-01-08",s.plan[3].date)
        assertEquals(2,s.plan[4].type)
        assertEquals("2026-01-12",s.plan[5].date)
        val restored=backup(gson.toJson(s))
        val next=restored.nextCycle("2026-04-04")
        assertEquals("2026-04-06",next.first().date)
        assertEquals(30,next.distinctBy {it.date}.size)
        assertTrue(next.all {it.type==week[java.time.LocalDate.parse(it.date).dayOfWeek.value-1]})
        assertThrows(IllegalArgumentException::class.java){s.applyWeek(List(7){-1})}
    }
    @Test fun recentWorkUsesLatestSetAndExcludesSkips(){
        val s=Store()
        val time=now()
        val x=s.guide("floor")
        val a=Session(0,mutableListOf(x))
        s.active=a
        for(hours in listOf(72,25,5,-1))a.log+=x.copy(at=time-hours*3600000L)
        a.log+=x.copy(skip=true,at=time)
        val map=s.workload(time)
        assertEquals(Workload(2.0,5),map["Chest"])
        assertEquals(Workload(1.0,5),map["Triceps"])
    }
    @Test fun switchingEquipmentOnlyChangesKitFields(){
        val s=Store()
        s.prefs=Prefs(body=true,order=true,rod=1.5,limit=8.0,configured=true)
        s.switchKit()
        assertFalse(s.prefs.body)
        s.prefs=s.prefs.copy(name="Test",limit=15.0)
        val restored=backup(gson.toJson(s))
        assertTrue(restored.atGym)
        restored.switchKit()
        assertEquals(s.otherKit.limit,restored.prefs.limit,0.0)
        assertTrue(restored.prefs.body && restored.prefs.order && restored.prefs.configured)
        assertEquals("Test",restored.prefs.name)
        restored.switchKit()
        assertEquals(15.0,restored.prefs.limit,0.0)
        restored.otherKit=Kit(limit=-1.0)
        assertThrows(IllegalArgumentException::class.java){backup(gson.toJson(restored))}
    }
    @Test fun supersetsAlternateAndDropsDoNotConsumeTargets(){
        val s=Store()
        val pair=listOf(Move("floor",2,8,12,pair=true),Move("press",3,8,10))
        assertFalse(validRoutine(pair.take(1)))
        assertFalse(validRoutine(pair+pair.first().copy(id="row")))
        s.saveRoutine(0,null,pair)
        s.cues["floor"]="Neutral grip"
        val a=Session(0,s.lineup(0))
        s.active=a
        a.item.kg=6.0
        assertTrue(a.record(false))
        assertEquals("press",a.item.id)
        a.addDrop(4.0,8,1)
        assertEquals(6,a.total())
        assertThrows(IllegalArgumentException::class.java){a.addDrop(4.0,8,1)}
        val restored=backup(gson.toJson(s))
        assertEquals("Neutral grip",restored.cues["floor"])
        assertTrue(restored.active!!.log.last().drop)
        a.undo()
        assertEquals("press",a.item.id)
        assertFalse(a.record(false))
        assertEquals("floor",a.item.id)
        assertTrue(a.record(false))
        a.addDrop(3.0,8,1)
        repeat(2){assertFalse(a.record(false))}
        assertEquals(-1,a.next())
        a.date=today();s.sessions+=a;s.active=null
        assertEquals(6.0,s.guide("floor").kg,0.0)
    }
    @Test fun recordAlertsIgnoreTiesSkipsAndDrops(){
        val s=Store()
        val x=s.guide("floor")
        assertNull(s.recordAlert(x))
        s.logLift(x.e,today(),4.0,10,1,2)
        assertNull(s.recordAlert(x.copy(kg=4.0,value=10)))
        assertNull(s.recordAlert(x.copy(kg=6.0,skip=true)))
        assertNull(s.recordAlert(x.copy(kg=3.0,value=20,drop=true)))
        assertTrue(s.recordAlert(x.copy(kg=5.0))!!.startsWith("Heaviest"))
        assertTrue(s.recordAlert(x.copy(kg=4.0,value=11))!!.startsWith("Personal"))
    }
    private val assets=File("src/main/assets")
    @Before fun init(){
        exercises=readExercises(File(assets,"exercises.json").readText())
        foods=catalog(File(assets,"foods.json").readText())
    }
    @Test fun catalogHasMotionDataForEveryExercise(){
        assertEquals(31,exercises.size)
        assertEquals(30,foods.size)
        for(id in exercises.keys){
            val bytes=File(assets,"poses/$id.bin").readBytes()
            val count=bytes[2].toInt() and 255
            val modes=if(id=="hip"||id=="carry")4 else 2
            assertEquals(id,4+(count*16+3)*2*101*modes,bytes.size)
        }
    }
    @Test fun defaultsAffectOnlyMatchingUnfinishedSets(){
        val s=Store()
        val floor=exercises.getValue("floor")
        val a=Session(0,s.lineup(0),pos=1)
        s.active=a
        a.record(false)
        val logged=a.log.single().kg
        val other=a.items[2].kg
        s.setDefault(floor,6.25)
        assertEquals(6.25,a.item.kg,0.0)
        assertEquals(6.25,s.lineup(3)[1].kg,0.0)
        assertEquals(logged,a.log.single().kg,0.0)
        assertEquals(other,a.items[2].kg,0.0)
        s.prefs.configured=true
        assertThrows(IllegalArgumentException::class.java){s.setDefault(floor,5.0)}
        s.setDefault(floor,null)
        assertEquals(4.0,a.item.kg,0.0)
    }
    @Test fun pausedSetsShowUpWithoutInfluencingProgression(){
        val s=Store()
        val a=Session(0,s.lineup(0),pos=1)
        s.active=a
        a.item.kg=6.5
        a.record(false)
        a.item.kg=7.5
        a.paused=now()
        val restored=backup(gson.toJson(s))
        assertEquals(6.5,restored.recentLifts().getValue("floor").single().kg,0.0)
        assertEquals(7.5,restored.nextLift("floor").kg,0.0)
        assertTrue(restored.history("floor").isEmpty())
        restored.active!!.undo()
        assertTrue(restored.recentLifts().isEmpty())
    }
    @Test fun nextWeightRespectsTheUpcomingRoutineRange(){
        val s=Store()
        s.logLift(exercises.getValue("floor"),today(),5.0,8,3,2)
        s.saveRoutine(0,0,listOf(Move("floor",3,6,8)))
        assertEquals(5.25,s.nextLift("floor").kg,0.0)
        s.saveRoutine(0,0,null)
        assertEquals(5.0,s.nextLift("floor").kg,0.0)
    }
    @Test fun standaloneLiftsPreservePlanAndFollowDateOrder(){
        val s=Store()
        val floor=exercises.getValue("floor")
        s.logLift(floor,today(),7.5,10,3,2)
        s.logLift(floor,today().add(-1),5.0,8,2,1)
        val restored=backup(gson.toJson(s))
        assertEquals(0,restored.current())
        assertNull(restored.done(0))
        assertEquals(0,restored.streak())
        assertEquals(7.5,restored.guide("floor").kg,0.0)
        assertEquals(450.0,restored.history("floor").last().first.volume(),0.0)
        assertEquals(5,restored.report()["Logged sets"])
        assertThrows(IllegalArgumentException::class.java){s.logLift(floor,today(),1.0,10,0,2)}
        assertThrows(IllegalArgumentException::class.java){s.logLift(floor,today().add(1),1.0,10,1,2)}
        s.quickLogs.first().log.clear()
        assertThrows(IllegalArgumentException::class.java){backup(gson.toJson(s))}
    }
    @Test fun recurringAndSingleDayRoutinesStayIndependent(){
        val s=Store()
        val shared=listOf(Move("floor",4,5,7,45),Move("push",2,6,10,0))
        s.saveRoutine(0,null,shared)
        s.prefs.order=true
        val day=s.lineup(0)
        assertEquals(listOf("floor","push"),day.map { it.id })
        assertEquals(4,day[0].sets)
        assertEquals(5,day[0].value)
        assertEquals(45,day[0].rest)
        assertEquals(0,day[1].rest)
        s.saveRoutine(0,3,shared.reversed())
        s.active=Session(0,day)
        s.sessions+=Session(7,s.lineup(7),date=today())
        s.saveRoutine(0,null,listOf(Move("plank",3,60,90)))
        val copy=backup(gson.toJson(s))
        assertEquals("floor",copy.lineup(0).first().id)
        assertEquals("floor",copy.lineup(7).first().id)
        assertEquals("push",copy.lineup(3).first().id)
        assertEquals(45,copy.lineup(3).last().rest)
        assertEquals(60,copy.lineup(10).single().value)
        assertThrows(IllegalArgumentException::class.java){copy.saveRoutine(1,0,null)}
        assertThrows(IllegalArgumentException::class.java){copy.saveRoutine(1,7,null)}
        copy.saveRoutine(0,3,null)
        assertEquals("plank",copy.lineup(3).single().id)
        copy.saveRoutine(2,3,null)
        assertEquals("squat",copy.lineup(3).first().id)
        copy.plan.addAll(cycle(copy.plan.last().date.add(1),1))
        assertEquals("plank",copy.lineup(31).single().id)
    }
    @Test fun routineValidationAndBodyweightSubstitutes(){
        val s=Store()
        val carry=Move("carry",2,30,45,90)
        assertFalse(validRoutine(emptyList()))
        assertTrue(validRoutine(listOf(carry,carry)))
        assertTrue(validRoutine(List(48){carry}))
        assertFalse(validRoutine(List(49){carry}))
        assertFalse(validRoutine(listOf(carry.copy(hi=20))))
        assertFalse(validRoutine(listOf(carry.copy(rest=901))))
        s.saveRoutine(1,null,listOf(carry,Move("hammer",3,8,10)))
        s.prefs.body=true
        assertEquals(listOf("plank","side"),s.lineup(1).map {it.id})
        assertEquals(90,s.lineup(1).first().rest)
        s.day().energy="Low"
        assertTrue(s.lineup(1,adjust=true).all {it.sets==1})
        s.dayRoutines[0]=listOf(carry.copy(id="bogus"))
        assertThrows(IllegalArgumentException::class.java){backup(gson.toJson(s))}
    }
    @Test fun oldBackupsGetEmptyOverrides(){
        val obj=gson.toJsonTree(Store()).asJsonObject
        listOf("routines","dayRoutines","quickLogs").forEach { obj.remove(it) }
        val restored=backup(obj.toString())
        assertEquals(templates[0],restored.lineup(0).map {it.id})
        assertTrue(restored.trainingLog().isEmpty())
    }
    @Test fun cycleDatesAndFirstWeek(){
        val s=Store()
        s.plan=cycle("2028-02-01")
        assertEquals("2028-03-01",s.plan.last().date)
        assertEquals(1,s.plan.last().type)
        assertEquals(2,cycle("2028-03-02",1).first().type)
        assertEquals(2,s.lineup(0)[1].sets)
        assertEquals(3,s.lineup(7)[1].sets)
        assertEquals(20,s.lineup(6).first {it.id=="plank"}.value)
        s.day().energy="Low"
        assertTrue(s.lineup(7,adjust=true).all {it.sets==1})
    }
    @Test fun shiftSkipsCompletedDates(){
        val s=Store()
        s.sessions+=Session(2,s.lineup(2),date=today())
        assertFalse(s.shift(1,today()))
        assertFalse(s.shift(1,today().add(2)))
        assertTrue(s.shift(0,today().add(1)))
        assertEquals(today().add(3),s.plan[1].date)
        assertEquals(today().add(2),s.plan[2].date)
    }
    @Test fun bodyweightAndPlates(){
        val s=Store()
        assertEquals(listOf(4.0,6.0,10.0),s.prefs.loads(2).keys.toList())
        assertEquals(listOf(2,0),s.prefs.loads(1)[8.0])
        s.prefs.configured=true
        s.prefs.order=true
        for(i in 0..6)assertTrue(s.lineup(i).all {it.kg==0.0||it.kg in s.prefs.loads(it.e.gear)})
        s.prefs.body=true
        for(i in 0..6){
            val items=s.lineup(i)
            assertTrue(items.all {it.e.gear==0})
            assertEquals(items.size,items.distinctBy {it.id}.size)
        }
    }
    @Test fun setSnapshotsSkipUndoAndProgression(){
        val s=Store()
        val a=Session(0,mutableListOf(s.guide("floor")),date=today())
        a.item.value=12
        a.rir=2
        a.record(false)
        a.item.kg=7.0
        a.record(true)
        assertEquals(96.0,a.volume(),0.0)
        a.undo()
        a.item.kg=4.0
        a.rir=2;a.record(false);a.rir=2;a.record(false)
        assertEquals(-1,a.next())
        s.sessions+=a
        assertEquals(4.2,s.guide("floor").kg,0.001)
        s.day().sleep=5.0
        assertEquals(4.0,s.guide("floor").kg,0.001)
    }
    @Test fun timerSupportsPause(){
        val t=Timer("Rest",60.0,start=1000L)
        assertEquals(40.0,t.seconds(21000L),0.0)
        assertEquals(0.0,t.seconds(81000L),0.0)
        t.paused=true
        assertEquals(60.0,t.seconds(81000L),0.0)
    }
    @Test fun stepCounterBaselineAndReboot(){
        val walk=Walk(1,0).count(14982).count(15001).count(15001)
        assertEquals(19,walk.steps)
        assertEquals(25,walk.count(0).count(6).steps)
        assertEquals(0,Walk(2,0).count(15001).steps)
    }
    @Test fun importSparseReferenceDay(){
        val json=gson.toJsonTree(Store()).asJsonObject
        json.add("days",com.google.gson.JsonParser.parseString("""{"2026-01-01":{"water":250,"h2":true}}"""))
        json.add("timer",com.google.gson.JsonNull.INSTANCE)
        json.add("active",com.google.gson.JsonNull.INSTANCE)
        val d=backup(json.toString()).day("2026-01-01")
        assertTrue(d.h2)
        assertEquals(250,d.water)
        assertEquals(0,d.steps())
        assertEquals(0.0,d.total(1),0.01)
        assertEquals(0,d.level())
    }
    @Test fun csvEscapesNotes(){
        assertEquals("\"'@formula\",\"He said \"\"hello\"\"\"\r\n",csvRow("@formula","He said \"hello\""))
    }
    @Test fun backupRetainsActiveSessionAndMacros(){
        val s=Store()
        s.startConfirmed=true
        s.active=Session(0,s.lineup(0)).apply {record(false)}
        s.day().meals+=Meal(foods[0],150.0,"Lunch")
        s.day().cardio+=Cardio("Walk",10,900)
        val restored=backup(gson.toJson(s))
        assertEquals(1,restored.active!!.log.size)
        assertEquals(900,restored.day().steps())
        assertEquals(195.0,restored.day().total(1),0.001)
        s.active!!.pos=99
        assertThrows(Exception::class.java){backup(gson.toJson(s))}
        assertThrows(Exception::class.java){backup("{}")}
    }
}
