package com.repform.app

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier

// Account only for time when the in-workout rest timer was actually counting.
internal fun Session.measureRest(timer:Timer?,time:Long=now()){
    if(restFrom>0 && restUntil>restFrom){
        restMs=(restMs?:0L)+(minOf(time,restUntil)-restFrom).coerceAtLeast(0)
    }
    restFrom=if(paused==0L && timer?.kind=="Rest" && !timer.paused)time else 0
    restUntil=if(restFrom>0)timer?.deadline()?:0 else 0
    if(restMs==null && log.isEmpty())restMs=0L
}

internal fun Item.estimatedMax():Double?{
    if(!working() || e.sec || e.assisted || e.equipmentName=="Added weight" || kg<=0 || value !in 2..10)return null
    return kg*(1+value/30.0)
}

internal fun Store.comparable(a:Session)=trainingLog().takeWhile {it!==a}.lastOrNull {p->
    p.practice==a.practice && (a.i==-1)==(p.i==-1) && p.items.map {it.id}==a.items.map {it.id}
}
private fun Session.timedRest()=restMs?.let {clock(minOf(duration,(it/1000L).toInt()))}?:"Unknown"
private fun Session.missed()=items.sumOf {m->(m.sets-sets(m).count {!it.skip}).coerceAtLeast(0)}

@Composable internal fun ReviewTools(a:Session){
    val c=app
    val s=c.s
    val past=s.comparable(a)
    if(a.i!=-1){
        Detail("Timed rest",a.timedRest())
        a.restMs?.let {Detail("Time outside rest",clock((a.duration-(it/1000).toInt()).coerceAtLeast(0)))}
    }
    if(past!=null){
        val change=a.volume()-past.volume()
        Detail("Volume vs ${past.date}",(if(change>0)"+" else "")+change.fmt()+" kg")
        Link("Compare matching workouts"){c.open("Same exercise order"){
            @Composable fun compare(label:String,left:String,right:String){
                Txt(label,13,color=Sub)
                PairRow {
                    Txt(left,14,true,modifier=Modifier.weight(1f))
                    Txt(right,14,true,modifier=Modifier.weight(1f))
                }
                Gap(10)
            }
            compare("Previous / selected",past.date,a.date)
            compare("Volume",past.volume().fmt()+" kg",a.volume().fmt()+" kg")
            compare("Missed sets",past.missed().toString(),a.missed().toString())
            if(a.i!=-1){
                compare("Workout time",clock(past.duration),clock(a.duration))
                compare("Timed rest",past.timedRest(),a.timedRest())
            }
            fun sets(session:Session,i:Int)=session.log.filter {it.slot==session.items[i].slot}
                .joinToString("\n"){it.result()+it.effort()}.ifEmpty {"—"}
            a.items.forEachIndexed {i,x->compare(x.e.name,sets(past,i),sets(a,i))}
        }}
    }else Note("Repeat this lineup in the same order to compare sessions.")
    Link("Next exercise targets"){c.open("Next targets"){
        Note("Current suggestions using the selected equipment and regular working sets.")
        a.items.forEach {x->
            val next=s.guide(x.id,move=Move(x.id,x.sets,x.lo,x.hi,x.rest),adjust=false)
            Detail(x.e.name,next.result())
            Note(next.why)
        }
    }}
    Link("Share workout summary"){c.open("Preview workout card"){
        var loads by remember {mutableStateOf(false)}
        var date by remember {mutableStateOf(false)}
        var place by remember {mutableStateOf(false)}
        Tick("Show weights",loads){loads=it}
        Tick("Show date",date){date=it}
        Tick("Show equipment profile",place){place=it}
        val text=a.shareSummary(loads,date,place)
        Note(text)
        Note("Includes exercise names. Session notes and body measurements stay private.")
        Wide("Save text card","Download"){c.export("workout.txt",text)}
    }}
}

internal fun Session.shareSummary(loads:Boolean,dateVisible:Boolean,place:Boolean)=buildString {
    appendLine("REPFORM · "+logged().size.quantity("set"))
    if(dateVisible)appendLine(date)
    if(place && location!=null)appendLine(location)
    if(i!=-1)appendLine(clock(duration))
    for(m in items){
        val rows=logged().filter {it.slot==m.slot}
        if(rows.isNotEmpty())appendLine(m.e.name+" · "+rows.joinToString(" / "){x->
            if(loads)x.result() else x.value.toString()+if(x.e.sec)" s" else " reps"
        })
    }
}

internal fun Store.muscleLog(name:String,from:String,until:String)=
    (trainingLog()+listOfNotNull(active)).flatMap {a->
        a.logged().mapNotNull {x->
            val date=a.date.ifBlank {today()}
            if(date in from..until && name in x.e.muscles)date to x else null
        }
    }

internal fun MainActivity.inspectMuscle(name:String)=open(name){
    val last=now()
    Note("Estimated workload over 72 hours. Supporting muscles contribute half a set.")
    val rows=(s.trainingLog()+listOfNotNull(s.active)).flatMap {a->a.logged().map {a to it}}.filter {(_,x)->
        name in x.e.muscles && last-x.at in 0L until 72*3600000L
    }
    if(rows.isEmpty())Empty("No recent logged sets")
    for((a,x) in rows.asReversed()){
        val n=a.log.filter {it.slot==x.slot}.indexOfFirst {it===x}+1
        Detail(x.e.name+" · set $n",a.date.ifBlank {today()}+" · "+if(x.e.muscles.first()==name)"1 set" else "½ set")
        Txt(x.result(),13,color=Sub)
    }
    val week=s.muscleLog(name,today().add(-6),today())
    Detail("Last seven days",week.sumOf {if(it.second.e.muscles.first()==name)1.0 else .5}.fmt()+" weighted sets")
}

internal fun MainActivity.weeklyReview()=open("Weekly review"){
    var offset by remember {mutableIntStateOf(0)}
    val start=today().weekOf(s.weekStart).add(-7*offset)
    val end=if(offset==0)today() else start.add(6)
    Flex {
        Link("Previous week"){offset++}
        if(offset>0)Link("Newer week"){offset--}
    }
    Note("$start – $end · Compared with the same days one week earlier. Completed logs only.")
    val log=s.trainingLog().filterNot {it.practice}
    val current=log.filter {it.date in start..end}
    val past=log.filter {it.date in start.add(-7)..end.add(-7)}
    val sets=current.flatMap {it.log}.filter {it.working()}
    val prior=past.sumOf {it.log.count {x->x.working()}}
    val delta=sets.size-prior
    Note("You logged ${sets.size.quantity("working set")} vs $prior in the prior period ("+(if(delta>0)"+" else "")+"$delta). Missing sessions may affect the comparison.")
    Detail("Working volume",current.sumOf {it.workingVolume()}.fmt()+" kg")
    Detail("Unloaded reps",sets.filter {it.e.gear==0 && !it.e.sec}.sumOf {it.value})
    Detail("Timed work",clock(sets.filter {it.e.sec}.sumOf {it.value}))
    Detail("By reps · 1–5 / 6–12 / 13+",listOf(1..5,6..12,13..3600).joinToString(" / "){range->sets.count {!it.e.sec && it.value in range}.toString()})
    Detail("Mean RIR · 4+ counted as 4",sets.filter {it.rir>=0}.map {it.rir.toDouble()}.mean("RIR"))
    H("Sets and frequency",size=16)
    Note("Primary muscles count once, supporting muscles half. Frequency counts distinct training days.")
    for(name in sets.flatMap {it.e.muscles}.distinct().sorted()){
        val matched=sets.filter {name in it.e.muscles}
        val days=current.filter {a->a.log.any {it.working() && name in it.e.muscles}}.distinctBy {it.date}.size
        Detail(name,matched.sumOf {if(it.e.muscles.first()==name)1.0 else .5}.fmt()+" · "+days.quantity("day"))
    }
    Link("Adjust upcoming week"){weekEditor()}
    Link("Copy a week"){copyWeek()}
}
