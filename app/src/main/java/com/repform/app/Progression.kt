package com.repform.app

import androidx.compose.runtime.*
import kotlin.math.round

data class LoadChoice(val kg:Double,val action:String,val through:String?,val source:Long)
data class BulkLoads(val place:String,val before:Map<String,Double>,val after:Map<String,Double>,
    val prior:Map<String,LoadChoice>,val applied:Map<String,LoadChoice>)

internal fun Store.loadKey(id:String)=locationName()+"/"+id
internal fun Store.evidence(id:String)=history(id).filter { (a,_)->
    (a.location==null || a.location==locationName()) && !a.practice && a.outcome !in listOf("Partial","Early")
}.map { (a,rows)->a to rows.filter {it.working() && it.otherCount==null} }.filter {it.second.isNotEmpty()}

internal fun List<Pair<Session,List<Item>>>.basis()=lastOrNull { (a,rows)->a.i!=-1 && rows.size>=rows.first().sets }
    ?:lastOrNull {it.first.i!=-1}?:lastOrNull()
internal fun Store.adjusted(e:Exercise,kg:Double):Double?{
    val capped=minOf(kg,e.limit(prefs))
    return (if(e.dumbbell && prefs.configured)prefs.loads(e.gear).keys.lastOrNull {it<=capped}
        else round(capped*100)/100)?.takeIf {it>=.1}
}
internal fun Store.bulkChange(selected:Map<String,Double>,temporary:Boolean){
    require(selected.isNotEmpty() && selected.all {(id,n)->adjusted(exercises.getValue(id),n)==n})
    val before=custom.toMap()
    val prior=loadChoices.toMap()
    selected.forEach {(id,kg)->
        if(temporary)loadChoices[loadKey(id)]=LoadChoice(kg,"Easy week",today().add(6),0)
        else {custom[id]=kg;loadChoices.remove(loadKey(id))}
    }
    undoLoads=BulkLoads(locationName(),before,custom.toMap(),prior,loadChoices.toMap())
}
internal fun Store.undoBulk():Boolean{
    val change=undoLoads?:return false
    if(change.place!=locationName() || change.after!=custom || change.applied!=loadChoices)return false
    custom.clear();custom.putAll(change.before)
    loadChoices.clear();loadChoices.putAll(change.prior)
    undoLoads=null
    return true
}

internal fun MainActivity.bulkEditor(lifts:List<Exercise>)=open("Bulk weights · "+s.locationName()){
    var pct by remember {mutableStateOf("90")}
    var temporary by remember {mutableStateOf(true)}
    val selected=remember {mutableStateListOf<String>()}
    Tick("Easy week · expires after seven days",temporary){temporary=it}
    Input("Percent of current default target",pct,true,issue=pct.whole(1,if(temporary)100 else 200)){pct=it}
    Note("Changes new workouts at this location. Explicit slot and set loads win. Permanent edits set fixed defaults. Undo is available until defaults or choices change.")
    val percent=pct.toIntOrNull()?.takeIf {it in 1..(if(temporary)100 else 200)}?:return@open
    val preview=remember(percent,app.revision){lifts.associateWith {e->
        val base=s.guide(e.id,adjust=false).kg
        base to s.adjusted(e,base*percent/100)
    }}
    Link("Select available"){selected.clear();selected.addAll(preview.filterValues {it.second!=null}.keys.map {it.id})}
    Link("Clear selection"){selected.clear()}
    val changes=mutableMapOf<String,Double>()
    for((e,loads) in preview){
        val next=loads.second
        if(next==null){Note(e.name+" · No available load");continue}
        Tick(e.name+" · "+loads.first.fmt()+" → "+next.fmt()+" kg",e.id in selected){if(it)selected.add(e.id) else selected.remove(e.id)}
        if(e.id in selected)changes[e.id]=next
    }
    Wide("Apply to ${changes.size} lifts",enabled=changes.isNotEmpty()){s.bulkChange(changes,temporary);save();back()}
}

internal fun MainActivity.recommendation(e:Exercise)=open("Review · "+e.name){
    val id=e.id
    val key=s.loadKey(id)
    val evidence=s.evidence(id)
    val source=evidence.basis()
    val current=s.nextLift(id)
    val next=s.guide(id,move=current.prescription,ignoreChoice=true)
    val prior=source?.second.orEmpty().groupBy {it.kg}.maxWithOrNull(compareBy({it.value.size},{it.key}))?.key
    Detail("Location",s.locationName())
    Detail("Limit",e.limit(s.prefs).fmt()+" kg")
    if(e.dumbbell && s.prefs.configured)Note("Available · "+s.prefs.loads(e.gear).keys.joinToString {it.fmt()}+" kg")
    Detail("Suggested",next.result())
    Note(next.why)
    val streak=s.successes[key]?:1
    val used=evidence.takeWhile {it!=source}+listOfNotNull(source)
    used.takeLast(streak).asReversed().forEach {(a,rows)->
        Detail(a.date,rows.joinToString(" · "){it.result()+it.effort()})
    }
    if(source==null)Note("No matching working sets yet.")
    var priority by remember {mutableStateOf(if(key in s.weightFirst)"Weight first" else "Reps first")}
    var count by remember {mutableStateOf(streak.toString())}
    Choice("Automatic progression",priority,listOf("Reps first","Weight first")){priority=it}
    Note("Use the high end for reps first or the low end for weight first. All working sets must reach it with 2+ reps left at the same load. Fixed defaults override automatic progression.")
    Input("Successful sessions in a row",count,true,issue=count.whole(1,20)){count=it}
    Link("Edit load increment"){incrementEditor(e)}
    Wide("Save progression",enabled=count.toIntOrNull() in 1..20){
        if(priority=="Weight first")s.weightFirst.add(key) else s.weightFirst.remove(key)
        s.successes[key]=count.toInt();s.loadChoices.remove(key);save();back()
    }
    Note("Decisions affect new workouts until the next working session. Defer holds the prior load for seven days. Explicit set and slot loads take priority.")
    fun choose(action:String,kg:Double){
        s.loadChoices[key]=LoadChoice(kg,action,if(action=="Defer")today().add(6) else null,evidence.lastOrNull()?.first?.start?:0L)
        save();back()
    }
    if(next.prescription?.load==null && next.goal()?.kg==null){
        if(next.kg>0)Link("Accept · "+next.weight()){choose("Accept",next.kg)}
        prior?.let {s.adjusted(e,it)}?.let {kg->
            Link("Keep · "+kg.fmt()+" kg"){choose("Keep",kg)}
            Link("Defer one week"){choose("Defer",kg)}
        }
        if(!e.assisted)s.adjusted(e,next.kg-(s.increments[id]?:.5))?.let {kg->
            Link("Reduce to "+kg.fmt()+" kg"){choose("Reduce",kg)}
        }
    }else Note("Edit this routine to change the programmed load.")
    if(key in s.loadChoices)Link("Clear decision"){s.loadChoices.remove(key);save();back()}
}
