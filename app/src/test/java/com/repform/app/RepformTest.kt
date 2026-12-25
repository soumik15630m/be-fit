package com.repform.app

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.File

class RepformTest {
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
        assertTrue(s.lineup(7).all {it.sets==1})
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
        a.record(false)
        a.item.kg=7.0
        a.record(true)
        assertEquals(96.0,a.volume(),0.0)
        a.undo()
        a.item.kg=4.0
        a.record(false);a.record(false)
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
