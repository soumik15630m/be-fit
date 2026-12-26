package com.repform.app

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import java.time.*

internal fun timestamp(date:String,time:String):Long?{
    if(!validClock(time))return null
    val local=LocalDate.parse(date).atTime(LocalTime.parse(time))
    val zoned=local.atZone(ZoneId.systemDefault())
    return zoned.takeIf {it.toLocalDateTime()==local}?.toInstant()?.toEpochMilli()
}
internal fun Session.lastActivity()=maxOf(confirmedAt,start+breaks,log.maxOfOrNull {it.at}?:start)
internal fun Session.longGap(time:Long)=paused==0L && time-lastActivity()>=3*3600000L
internal fun Session.finishAt(end:Long,result:String){
    require(end>=start+breaks && log.none {it.at>end})
    if(date.isBlank())date=Instant.ofEpochMilli(end).atZone(ZoneId.systemDefault()).toLocalDate().toString()
    ended=end;duration=((end-start-breaks)/1000).toInt();outcome=result
    paused=0;resumeClock=false
}
internal fun MainActivity.checkLongGap(){
    val a=s.active?:return
    if(!a.longGap(now()) || modals.any {it.title=="Still training?"})return
    val last=a.lastActivity()
    val initial=minOf(now(),(last+59999)/60000*60000)
    open("Still training?"){
        var day by remember {mutableStateOf(Instant.ofEpochMilli(initial).atZone(ZoneId.systemDefault()).toLocalDate().toString())}
        var time by remember {mutableStateOf(stampTime(initial))}
        Note("No sets logged for at least three hours. Check the end time before counting the gap.")
        DateBox(day,"Ended on",max=today()){day=it}
        Input("End time",time,issue=time.timeError()){time=it}
        val end=timestamp(day,time)
        if(end==null || end !in last..now())Note("Choose a time after the last set and no later than now.")
        else Detail("Training time",clock(((end-a.start-a.breaks)/1000).toInt()))
        if(a.logged().isNotEmpty())Wide("Finish at this time",enabled=end!=null && end in last..now()){
            if(s.active!==a){back();return@Wide}
            finishWorkout(if(a.next()<0)"Complete" else "Partial",requireNotNull(end))
        }
        Wide("Resume without inactive time",primary=false){
            a.confirmedAt=now();a.breaks+=a.confirmedAt-last;s.timer=null;s.hold=null;save();go(5)
        }
        Link("Keep elapsed time and continue"){a.confirmedAt=now();save();back()}
    }
}

internal fun Store.pastSession(name:String,start:Long,minutes:Int,rows:List<Item>):Session{
    val end=start+minutes*60000L
    require(start>0 && minutes>0 && end<=now() && rows.isNotEmpty() && name.length<=100)
    val sets=rows.groupBy {it.slot}
    require(sets.size<=MAX_MOVES && sets.all {(slot,group)->slot in 0 until MAX_MOVES && group.size<=20 && group.all {
        it.id==group.first().id && it.kg in 0.0..100.0 && it.value in 1..it.e.maxValue
    }})
    val items=sets.values.map {it.first().copy(sets=it.size)}.toMutableList()
    val a=Session(FREE_WORKOUT,items,title=name,start=start,location=locationName())
    rows.forEachIndexed {i,x->a.log+=x.copy(at=start+(i+1)*(end-start)/rows.size,sets=sets.getValue(x.slot).size)}
    a.finishAt(end,"Complete")
    return a
}

internal fun MainActivity.pastWorkout()=chooseExercises(emptyList()){moves->
    val rows=moves.mapIndexed {i,m->mutableStateListOf(guideRow(s,m,i))}
    open("Log a past workout"){
        var date by remember {mutableStateOf(today().add(-1))}
        var time by remember {mutableStateOf("18:00")}
        var minutes by remember {mutableStateOf("45")}
        var title by remember {mutableStateOf("")}
        Input("Workout name",title,hint="Free workout"){title=it}
        DateBox(date,max=today()){date=it}
        Input("Actual start (HH:mm)",time,next=true,issue=time.timeError()){time=it}
        Input("Duration in minutes",minutes,true,issue=minutes.whole(1,1440)){minutes=it}
        val start=timestamp(date,time)
        val duration=minutes.toIntOrNull()
        val valid=start!=null && duration!=null && duration in 1..1440 && start+duration*60000L<=now()
        if(!valid)Note("Check start and duration. The workout must already be over.")
        Note("Set times are estimated evenly across this duration. You can correct sets and add notes in review.")
        val entries=mutableListOf<Item>()
        for((i,group) in rows.withIndex()){
            val e=moves[i].exercise
            H(e.name,size=17)
            for((j,fields) in group.withIndex()){
                val (kg,count)=fields
                PairRow {
                    if(e.gear>0)Column(Modifier.weight(1f)){
                        Input(e.loadUnit,kg,true,next=true,issue=kg.amount(0.0,100.0)){group[j]=it to count}
                    }
                    Column(Modifier.weight(1f)){
                        Input("Set ${j+1} · "+if(e.sec)"Sec" else "Reps",count,true,issue=count.whole(1,e.maxValue)){group[j]=kg to it}
                    }
                }
                if(kg.amount(0.0,100.0)==null && count.whole(1,e.maxValue)==null)
                    entries+=s.guide(e.id,i,adjust=false).copy(kg=kg.toDouble(),value=count.toInt(),plannedKg=null,plannedValue=null)
            }
            Flex {
                if(group.size<20)Link("Add set"){group.add(group.last())}
                if(group.size>1)Link("Remove last"){group.removeAt(group.lastIndex)}
            }
        }
        Wide("Save past workout",enabled=valid && entries.size==rows.sumOf {it.size}){
            val a=s.pastSession(title.trim(),requireNotNull(start),requireNotNull(duration),entries)
            s.quickLogs+=a;save();close();review(a)
        }
    }
}
private fun guideRow(store:Store,m:Move,i:Int)=store.guide(m.id,i,adjust=false).let {it.kg.fmt() to it.value.toString()}
