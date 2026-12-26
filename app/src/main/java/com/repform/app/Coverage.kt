package com.repform.app

import androidx.compose.runtime.*
import java.time.LocalDate

internal fun Day.stepValue()=steps().takeIf {it>0 || stepsComplete}
internal fun Day.coverage()=listOf(
    if(stepsComplete)"Complete" else if(steps()>0)"Partial" else "Unlogged",
    if(foodComplete)"Complete" else if(meals.isNotEmpty())"Partial" else "Unlogged",
    if(values().all {it!=null})"Complete" else if(values().any {it!=null})"Partial" else "Unlogged"
)
internal fun Store.coverage(start:String,end:String):List<String>{
    val count=1+LocalDate.parse(end).toEpochDay()-LocalDate.parse(start).toEpochDay()
    val recorded=days.filterKeys {it in start..end}.values.map {it.coverage()}
    return listOf("Steps","Food","Measurements").mapIndexed {i,name->
        val complete=recorded.count {it[i]=="Complete"}
        val partial=recorded.count {it[i]=="Partial"}
        "$name · $complete complete, $partial partial, ${count-complete-partial} unlogged"
    }
}
internal fun MainActivity.checkCoverage(initial:String):Unit=open("Log coverage"){
    var date by remember {mutableStateOf(initial)}
    DateBox(date,max=today()){date=it}
    app.revision
    val d=s.days[date]?:Day()
    Note("Confirm totals only when you have finished logging. Empty confirmed logs count as zero. Measurements show coverage of the six standard fields. A missing measurement is never zero.")
    Detail("Steps · "+d.coverage()[0],d.stepValue()?:"—")
    Tick("Confirm step total · "+d.steps(),d.stepsComplete){s.day(date).stepsComplete=it;save()}
    Link("Review activities"){log("cardio",date)}
    Detail("Food · "+d.coverage()[1],if(d.meals.isEmpty() && !d.foodComplete)"—" else d.total(1).fmt()+" kcal")
    Tick("Confirm food total",d.foodComplete){s.day(date).foodComplete=it;save()}
    Link("Review food"){go(3);foodDate=date}
    Detail("Measurements · "+d.coverage()[2],"${d.values().count {it!=null}} / 6")
    Link("Review measurements"){log("weight",date)}
}

internal fun Store.weekNote(start:String,end:String):String{
    val log=trainingLog().filterNot {it.practice}
    val current=log.filter {it.date in start..end}
    val past=log.filter {it.date in start.add(-7)..end.add(-7)}
    val missing=plan.indices.count {pending(it) && plan[it].date in start..end}
    fun strongest(rows:List<Session>)=rows.flatMap {it.log}.filter {it.working()}.groupingBy {it.id}.eachCount()
    val counts=strongest(current)
    val previous=strongest(past)
    val change=(counts.keys+previous.keys).maxByOrNull {k->kotlin.math.abs((counts[k]?:0)-(previous[k]?:0))}
    return buildList {
        if(missing>0)add("${missing.quantity("planned session")} still open. Review those dates before changing your plan.")
        if(counts.isEmpty())add("No working sets recorded in this period.")
        else if(previous.isEmpty())add("No prior working sets for comparison. Use this week as a baseline.")
        else if(change!=null){
            val delta=(counts[change]?:0)-(previous[change]?:0)
            add(if(delta==0)"Working set counts stayed level for every logged exercise." else
                "The largest change was ${exercises.getValue(change).name}, from ${previous[change]?:0} to ${counts[change]?:0} working sets.")
        }
        val best=records().filter {it.session.date in start..end}
        if(best.isNotEmpty())add("Latest record · "+best.last().item.e.name+" · "+best.last().description())
        val effort=current.flatMap {it.log}.filter {it.working() && it.rir==0}
        if(effort.isNotEmpty())add("${effort.size.quantity("set")} with no reps left. Review effort before accepting a load increase.")
    }.joinToString("\n")
}
