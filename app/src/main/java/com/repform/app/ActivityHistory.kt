package com.repform.app

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import java.time.Instant
import java.time.ZoneId

fun Walk.status()=when{
    paused>0 -> "Paused · $steps steps"
    timerOnly -> "Timer · "+clock((activeMs()/1000).toInt())
    reading==0L -> "Waiting for first step reading"
    else -> "$steps this walk · "+clock((activeMs()/1000).toInt())
}

fun MainActivity.activityHistory()=open("Walk history & goals"){
    val state=app.s
    var goal by remember {mutableStateOf(state.stepGoal.toString())}
    var minutes by remember {mutableStateOf(state.weeklyMinutes.toString())}
    var stride by remember {mutableStateOf(state.strideCm.toString())}
    val last=days(7).mapNotNull {state.days[it]}
    val steps=last.sumOf {it.steps()}
    val time=last.sumOf {it.minutes()}
    Detail("7 days · Repform","$steps steps")
    Detail("Daily average","${steps/7} steps")
    Detail("Cardio · 7 days","$time min")
    if(state.weeklyMinutes>0){Bar(time,state.weeklyMinutes);Note("${maxOf(0,state.weeklyMinutes-time)} minutes remaining")}
    Note("Includes logged walks and manual entries. Health Connect totals are separate. Enter zero to disable a goal or estimate.")
    PairRow {
        Column(Modifier.weight(1f)){Input("Steps per day",goal,true){goal=it}}
        Column(Modifier.weight(1f)){Input("Minutes per week",minutes,true){minutes=it}}
    }
    Gap(10);Input("Length of one step (cm)",stride,true){stride=it}
    Wide("Save preferences","Check",enabled=goal.toIntOrNull() in 0..999999 && minutes.toIntOrNull() in 0..10080 && stride.toIntOrNull() in 0..250){
        state.stepGoal=goal.toInt();state.weeklyMinutes=minutes.toInt();state.strideCm=stride.toInt();save();msg("Saved")
    }
    Gap(12);H("Activities")
    for((date,d) in state.days.toSortedMap().entries.reversed())for((i,x) in d.cardio.withIndex().reversed()){
        val source=when {x.timerOnly->"Timer";x.walkId>0->"Sensor";else->"Manual"}
        val km=if(x.distanceKm>0)x.distanceKm else x.steps*state.strideCm/100000.0
        val detail=buildList {
            add("$source · "+x.durationLabel()+" · ${x.steps} steps")
            if(x.walkId>0 && x.end>x.walkId){
                fun stamp(t:Long)=Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).toLocalTime().toString().take(5)
                add(stamp(x.walkId)+" – "+stamp(x.end)+" · "+clock(((x.end-x.walkId)/1000).toInt())+" elapsed")
            }
            if(km>0){
                add((if(x.distanceKm==0.0)"Estimated " else "")+km.fmt()+" km · "+clock((x.millis()/1000/km).toInt())+" / km")
            }
            if(x.steps>0 && x.millis()>0)add((x.steps*60000.0/x.millis()).fmt()+" steps/min")
            x.note?.let {add(it)}
        }
        Entry("Footprints",x.kind+" · "+date.date("d MMM yyyy"),detail.joinToString("\n"),"Pencil"){editActivity(d,i)}
    }
}

fun MainActivity.editActivity(day:Day,index:Int)=open("Edit activity"){
    val x=day.cardio[index]
    var minutes by remember {mutableStateOf(x.min.toString())}
    var count by remember {mutableStateOf(x.steps.toString())}
    var km by remember {mutableStateOf(x.distanceKm.fmt())}
    var note by remember {mutableStateOf(x.note.orEmpty())}
    if(x.walkId==0L){
        Input("Minutes",minutes,true){minutes=it};Gap(10)
    }else Detail("Recorded time",x.durationLabel())
    if(x.walkId==0L || x.timerOnly){Input("Steps",count,true){count=it};Gap(10)}
    else Detail("Sensor steps",x.steps)
    Input("Distance (km) · zero if unknown",km,true){km=it}
    Gap(10);Input("Notes",note,multi=true){note=it}
    Wide("Save changes","Check",enabled=(x.walkId>0L || minutes.toIntOrNull() in 1..600) &&
        count.toIntOrNull() in 0..999999 && (km.toDoubleOrNull()?:-1.0) in 0.0..10000.0){
        day.cardio[index]=x.copy(min=minutes.toInt(),steps=count.toInt(),distanceKm=km.toDouble(),note=note.trim().ifEmpty {null})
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
