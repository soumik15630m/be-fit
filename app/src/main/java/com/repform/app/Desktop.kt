package com.repform.app

import androidx.compose.runtime.*
import com.google.gson.JsonParser

internal const val PLAN_FILE="Repform-block-1\n"
internal fun Store.blockRows(range:IntRange)=range.filter {pending(it)}.map {i->
    mapOf("index" to i,"date" to plan[i].date,"title" to plan[i].label,"original" to scheduledMoves(i))
}

internal fun Store.blockChanges(text:String):Map<Int,List<Move>>{
    require(text.startsWith(PLAN_FILE))
    val changes=linkedMapOf<Int,List<Move>>()
    for(element in JsonParser.parseString(text.removePrefix(PLAN_FILE)).asJsonArray){
        val row=element.asJsonObject
        val i=row["index"].asInt
        require(pending(i) && i !in changes && plan[i].date==row["date"].asString)
        fun moves(key:String)=gson.fromJson(row[key],Array<Move>::class.java).toList()
        val before=moves("original")
        val next=moves("moves")
        require(scheduledMoves(i)==before && validRoutine(next))
        if(next!=before)changes[i]=next
    }
    return changes
}

internal fun MainActivity.desktop()=open("Desktop block planner"){
    val blocks=s.plan.indices.filter {s.pending(it)}.groupBy {s.plan[it].cycle}.values.toList()
    if(blocks.isEmpty())Note("No unfinished plan days. Set up a training plan to export days.")
    else{
        val names=blocks.map {s.plan[it.first()].date+" – "+s.plan[it.last()].date}
        var selected by remember {mutableIntStateOf(0)}
        Choice("Training cycle",names[selected],names){selected=names.indexOf(it)}
        val rows=blocks[selected]
        Note("Export ${rows.size} pending days to a private HTML document. Includes dates, names, exercises, prescribed loads and targets. Open in your desktop browser to edit, print or download changes. It works offline and does not update your phone automatically.")
        Wide("Save planner HTML"){
            val data=mapOf("days" to s.blockRows(rows.first()..rows.last()),"library" to exercises.mapValues {(_,e)->
                listOf(e.name,e.sec,e.gear,e.sets,e.lo,e.hi)})
            val page=assets.open("planner.html").bufferedReader().use {it.readText()}
            export("planner.html",page.replace("__PLAN_DATA__",gson.toJson(data)))
        }
    }
    Link("Import edited block"){restore()}
}
internal fun MainActivity.reviewBlock(text:String)=open("Review desktop edits"){
    val changes=runCatching {app.s.blockChanges(text)}.getOrNull()
    if(changes==null){Note("The plan, date, original routine or available exercises changed, or the file is invalid. Export a fresh copy.");return@open}
    if(changes.isEmpty()){Note("No changes.");return@open}
    Note("Only selected dates receive day overrides. Named templates and other days stay unchanged.")
    val skipped=remember {mutableStateListOf<Int>()}
    for((i,moves) in changes){
        Tick(s.plan[i].date+" · "+s.plan[i].label,i !in skipped){if(it)skipped.remove(i) else skipped.add(i)}
        Note(moves.sheet())
    }
    Wide("Apply selected days",enabled=skipped.size<changes.size){
        if(runCatching {s.blockChanges(text)}.getOrNull()!=changes){msg("Plan changed. Import again.");return@Wide}
        changes.forEach {(i,moves)->if(i !in skipped)s.dayRoutines[i]=moves}
        saveWithMessage("Block changes saved");go(1)
    }
}
