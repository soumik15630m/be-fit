package com.repform.app

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import java.time.Instant
import java.time.ZoneId

fun Walk.status()=when{
    paused>0 -> "Paused · $steps steps"
    timerOnly -> "Timer · "+clock((activeMs()/1000).toInt())
    idleMs(now())>0 -> "Auto-paused · $steps steps"
    reading==0L -> "Waiting for first step reading"
    else -> "$steps this walk · "+clock((activeMs()/1000).toInt())
}

fun MainActivity.activityHistory()=open("Walk history & goals"){
    Link("Import a GPX walk","Upload"){restore()}
    val state=app.s
    var goal by remember {mutableStateOf(state.stepGoal.toString())}
    var minutes by remember {mutableStateOf(state.weeklyMinutes.toString())}
    var stride by remember {mutableStateOf(state.strideCm.toString())}
    val last=days(7).mapNotNull {state.days[it]}
    val steps=last.sumOf {it.steps()}
    val time=last.sumOf {it.minutes()}
    Detail("7 days · Repform","$steps steps")
    val confirmed=last.filter {it.stepsComplete}
    Detail("Mean · ${confirmed.size} confirmed days",if(confirmed.isEmpty())"—" else "${confirmed.sumOf {it.steps()}/confirmed.size} steps")
    Link("Confirm totals or mark zero"){checkCoverage(today())}
    if(state.stepGoal>0)Detail("7-day goal pace","${(steps*100L/(state.stepGoal*7))}% · ${state.stepGoal*7} target")
    var month by remember {mutableStateOf(false)}
    Tabs(listOf("7 days","30 days"),if(month)1 else 0,true){month=it==1}
    val range=days(if(month)30 else 7)
    H("Steps · Repform",size=16)
    Chart(range.mapNotNull {date->state.days[date]?.stepValue()?.let {date to it.toDouble()}},"steps",state.stepGoal.toDouble())
    H("Walking time",size=16)
    Chart(range.mapNotNull {date->state.days[date]?.cardio?.filter {it.kind=="Walk"}?.takeIf {it.isNotEmpty()}?.let {xs->date to xs.sumOf {it.millis()}/60000.0}},"min")
    val hc=healthSteps.toSortedMap().filterKeys {it in range}
    if(hc.isNotEmpty()){
        H("Steps · Health Connect",size=16)
        Chart(hc.map {(date,data)->date to data.first.toDouble()},"steps",state.stepGoal.toDouble())
    }
    Detail("Cardio · 7 days","$time min")
    if(state.weeklyMinutes>0){Bar(time,state.weeklyMinutes);Note("${maxOf(0,state.weeklyMinutes-time)} minutes remaining")}
    Note("Includes logged walks and manual entries. Health Connect totals are separate. Enter zero to disable a goal or estimate.")
    PairRow {
        Column(Modifier.weight(1f)){Input("Steps per day",goal,true,next=true,issue=goal.whole(0,999999)){goal=it}}
        Column(Modifier.weight(1f)){Input("Minutes per week",minutes,true,next=true,issue=minutes.whole(0,10080)){minutes=it}}
    }
    Gap(10);Input("Length of one step (cm)",stride,true,issue=stride.whole(0,250)){stride=it}
    var mode by remember {mutableStateOf(state.walkMode)}
    var auto by remember {mutableStateOf(state.autoPause)}
    Choice("Next walk",mode,walkModes){mode=it}
    Tick("Auto-pause sensor walks after 60 seconds",auto){auto=it}
    if(auto)Note("Time beyond one minute without a new step is excluded. Delayed readings can reduce measured time. Timer-only walks pause manually.")
    Wide("Save preferences","Check",enabled=goal.toIntOrNull() in 0..999999 && minutes.toIntOrNull() in 0..10080 && stride.toIntOrNull() in 0..250){
        state.walkMode=mode;state.autoPause=auto
        state.stepGoal=goal.toInt();state.weeklyMinutes=minutes.toInt();state.strideCm=stride.toInt();saveWithMessage("Saved")
    }
    Gap(12);H("Activities")
    for((date,d) in state.days.toSortedMap().entries.reversed())for((i,x) in d.cardio.withIndex().reversed()){
        val source=when {x.track!=null && x.walkId==0L->"GPX";x.timerOnly->"Timer";x.walkId>0->"Sensor";else->"Manual"}
        val km=if(x.distanceKm>0)x.distanceKm else x.steps*state.strideCm/100000.0
        val detail=buildList {
            add(listOfNotNull(source,x.environment,x.durationLabel(),"${x.steps} steps").joinToString(" · "))
            if(x.walkId>0 && x.end>x.walkId){
                fun stamp(t:Long)=Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).toLocalTime().toString().take(5)
                add(stamp(x.walkId)+" – "+stamp(x.end)+" · "+clock(((x.end-x.walkId)/1000).toInt())+" elapsed")
            }
            if(km>0){
                add((if(x.distanceKm==0.0)"Estimated " else "")+km.fmt()+" km · "+clock((x.millis()/1000/km).toInt())+" / km")
            }
            if(x.steps>0 && x.millis()>0)add((x.steps*60000.0/x.millis()).fmt()+" steps/min")
            if(x.uncertain)add("Final sensor count uncertain")
            x.details?.activityDetails()?.takeIf {it.isNotEmpty()}?.let {add(it)}
            x.note?.let {add(it)}
        }
        Entry("Footprints",x.kind+" · "+date.date("d MMM yyyy"),detail.joinToString("\n"),"Pencil"){editActivity(d,i)}
        if(!x.track.isNullOrEmpty() || !x.pulses.isNullOrEmpty())Link("Route, splits & sensor readings"){trackReview(x)}
    }
}

fun MainActivity.editActivity(day:Day,index:Int)=open("Edit activity"){
    val x=day.cardio[index]
    var minutes by remember {mutableStateOf(x.min.toString())}
    var count by remember {mutableStateOf(x.steps.toString())}
    var km by remember {mutableStateOf(x.distanceKm.fmt())}
    var note by remember {mutableStateOf(x.note.orEmpty())}
    var mode by remember {mutableStateOf(x.environment?:"Unspecified")}
    if(x.kind=="Walk"){
        Choice("Environment",mode,walkModes+"Unspecified"){mode=it}
        Link("View walk summary"){walkSummary(day=day,x=x)}
    }
    if(x.walkId==0L){
        Input("Minutes",minutes,true,next=true,issue=minutes.whole(1,600)){minutes=it};Gap(10)
    }else Detail("Recorded time",x.durationLabel())
    if(x.walkId==0L || x.timerOnly){Input("Steps",count,true,next=true,issue=count.whole(0,999999)){count=it};Gap(10)}
    else Detail("Sensor steps",x.steps)
    Input("Distance (km) · zero if unknown",km,true,next=true,issue=km.amount(0.0,10000.0)){km=it}
    val fields=remember {mutableStateMapOf<String,String>().apply {putAll(x.details.orEmpty())}}
    if(x.kind!="Walk")CardioFields(fields)
    Gap(10);Input("Notes",note,multi=true){note=it}
    Wide("Save changes","Check",enabled=(x.walkId>0L || minutes.toIntOrNull() in 1..600) &&
        count.toIntOrNull() in 0..999999 && (km.toDoubleOrNull()?:-1.0) in 0.0..10000.0){
        day.cardio[index]=x.copy(details=fields.toMap(),min=minutes.toInt(),steps=count.toInt(),distanceKm=km.toDouble(),note=note.trim().ifEmpty {null},environment=mode.takeIf {it in walkModes})
        save();back()
    }
    Link("Remove activity","Trash2",Red){
        day.cardio.removeAt(index);save();back()
        open("Activity removed"){
            Wide("Undo","Undo2"){day.cardio.add(index,x);save();back()}
            Wide("Done",primary=false){back()}
        }
    }
}
