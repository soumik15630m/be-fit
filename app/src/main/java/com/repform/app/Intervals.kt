package com.repform.app

import androidx.compose.runtime.*
import kotlin.math.ceil

data class Intervals(val name:String,val prepare:Int,val rounds:Int,val phases:Map<String,Int>){
    fun valid()=name.isNotBlank() && name.length<=100 && prepare in 0..7200 && rounds in 1..100 &&
        phases.isNotEmpty() && phases.all {(label,n)->label.isNotBlank() && label.length<=100 && n in 1..7200} &&
        total()<=Int.MAX_VALUE
    fun total()=prepare+rounds*phases.values.sumOf {it.toLong()}
    // Derive the phase from elapsed time, even after a delayed tick or process restart.
    fun phase(remaining:Double):Pair<String,Int>?{
        if(remaining<=0)return null
        val elapsed=(total()-ceil(remaining).toLong()).coerceAtLeast(0)
        if(elapsed<prepare)return "Prepare" to (prepare-elapsed).toInt()
        val length=phases.values.sum()
        val round=1+(elapsed-prepare)/length
        var offset=(elapsed-prepare)%length
        for((label,n) in phases){
            if(offset<n)return "$round/$rounds · $label" to (n-offset).toInt()
            offset-=n
        }
        return null
    }
}
internal fun Store.allClocks()=listOfNotNull(timer,hold,stopwatch,countdown,intervalClock)
internal fun Store.hasClocks()=timer!=null || hold!=null || stopwatch!=null || countdown!=null || intervalClock!=null
internal fun Store.migrateClocks(){
    val t=timer?:return
    when(t.kind){
        "Hold"->{require(hold==null);hold=t}
        "Stopwatch"->{require(stopwatch==null);stopwatch=t}
        "Countdown"->{require(countdown==null);countdown=t}
        else->return
    }
    timer=null
}
internal fun Store.stopClock(t:Timer){
    when{
        t===timer->timer=null
        t===hold->{hold=null;active?.second=false}
        t===stopwatch->stopwatch=null
        t===countdown->countdown=null
        t===intervalClock->{intervalClock=null;runningIntervals=null}
    }
}
internal fun Store.runIntervals(program:Intervals){
    require(program.valid() && intervalClock==null)
    runningIntervals=program
    intervalClock=Timer("Intervals",program.total().toDouble())
}

@Composable internal fun TimerConsole(){
    val c=app
    val s=c.s
    c.revision
    c.tick
    if(s.stopwatch==null)Link("Start stopwatch","Timer"){
        s.laps.clear();s.stopwatch=Timer("Stopwatch",0.0);c.save()
    }else{
        val watch=requireNotNull(s.stopwatch)
        TimerView(watch)
        Link("Mark lap"){s.laps+=watch.seconds();c.save()}
    }
    if(s.laps.isNotEmpty())Link("View ${s.laps.size} laps"){c.open("Stopwatch laps"){
        s.laps.forEachIndexed {i,at->Detail("Lap ${i+1}",""+(at-(s.laps.getOrNull(i-1)?:0.0)).fmt()+" s · "+at.fmt()+" s total")}
        Note("Starting a new stopwatch clears these laps.")
    }}
    s.hold?.let {TimerView(it)}
    s.timer?.let {TimerView(it)}?:Link("Start rest timer","TimerReset"){
        s.timer=Timer("Rest",s.prefs.rest.takeIf {it>0}?.toDouble()?:60.0);c.save()
    }
    s.countdown?.let {TimerView(it)}?:run{
        var sec by remember {mutableStateOf("60")}
        Input("Countdown in seconds",sec,true,issue=sec.whole(1,7200)){sec=it}
        Wide("Start countdown",enabled=sec.toIntOrNull() in 1..7200){s.rounds=0;s.countdown=Timer("Countdown",sec.toDouble());c.save()}
    }
    RoundCounter()
    s.intervalClock?.let {t->
        val phase=s.runningIntervals?.phase(t.seconds())
        if(phase!=null)H(phase.first+" · "+clock(phase.second),size=18)
        TimerView(t)
    }
    Link("Create interval preset","Plus"){c.intervalEditor(null)}
    Note("Countdown and interval cues play with Repform open. Timers keep their place in the background.")
    for(program in s.intervalPresets.values){
        Entry("Timer",program.name,program.rounds.toString()+" rounds · "+clock(program.total().toInt())){
            c.intervalEditor(program)
        }
    }
}
private fun MainActivity.intervalEditor(original:Intervals?)=open("Interval timer"){
    var name by remember {mutableStateOf(original?.name?:"Intervals")}
    var rounds by remember {mutableStateOf((original?.rounds?:4).toString())}
    var prepare by remember {mutableStateOf((original?.prepare?:10).toString())}
    var text by remember {mutableStateOf(original?.phases?.entries?.joinToString("\n"){it.key+"="+it.value}?:"Work=40\nRecover=20")}
    Input("Preset name",name){name=it.take(100)}
    Input("Preparation in seconds",prepare,true,issue=prepare.whole(0,7200)){prepare=it}
    Input("Rounds",rounds,true,issue=rounds.whole(1,100)){rounds=it}
    Input("One interval per line · name=seconds",text,multi=true){text=it}
    val lines=text.lines().filter {it.isNotBlank()}
    val phases=lines.associate {it.substringBefore('=').trim() to (it.substringAfter('=',"").trim().toIntOrNull()?:0)}
    val p=Intervals(name.trim(),prepare.toIntOrNull()?:-1,rounds.toIntOrNull()?:-1,phases)
    val ok=p.valid() && phases.size==lines.size && (p.name==original?.name || p.name !in s.intervalPresets)
    if(ok)Detail("Total",clock(p.total().toInt())) else Note("Use unique names, 1–100 rounds and 1–7200 seconds per interval.")
    if(s.intervalClock==null)Wide("Start intervals",enabled=ok){s.runIntervals(p);save();back()}
    else Note("Stop the running intervals to start a new timer.")
    Wide("Save preset",enabled=ok){
        original?.let {s.intervalPresets.remove(it.name)}
        s.intervalPresets[p.name]=p;save();back()
    }
    if(original!=null)Link("Remove preset"){s.intervalPresets.remove(original.name);save();back()}
}
