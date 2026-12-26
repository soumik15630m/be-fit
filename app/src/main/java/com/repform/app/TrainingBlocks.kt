package com.repform.app

import androidx.compose.runtime.*
import java.time.LocalDate
import kotlin.math.roundToInt

data class TrainingBlock(val name:String,val start:String,val percentages:List<Int>,val slots:Map<Int,Int>,val test:Int?){
    fun valid(s:Store)=name.isNotBlank() && name.length<=100 && LocalDate.parse(start).toString()==start &&
        percentages.size>=2 && percentages.all {it in 1..150} && slots.isNotEmpty() &&
        slots.all {(i,w)->i in s.plan.indices && w in percentages.indices} && (test==null || test in slots)
}
internal fun Store.blockSlots(start:String,weeks:Int):Map<Int,Int>{
    val base=LocalDate.parse(start).toEpochDay()
    return plan.indices.filter {pending(it) && plan[it].date in start..start.add(7*weeks-1)}
        .sortedBy {plan[it].date}.associateWith {((LocalDate.parse(plan[it].date).toEpochDay()-base)/7).toInt()}
}
internal fun Store.blockTargets(b:TrainingBlock):Map<Int,List<Move>>{
    require(b.valid(this))
    return b.slots.mapValues {(index,week)->
        val factor=b.percentages[week]/100.0
        scheduledMoves(index).map {m->
            val e=m.exercise
            if(e.assisted || m.section=="Warm-up")return@map m
            fun count(value:Int)=(value*factor).roundToInt().coerceIn(1,e.maxValue)
            fun scaled(load:Double):Double{
                if(load==0.0)return load
                return adjusted(e,load*factor)?:0.0
            }
            if(e.gear==0)m.copy(lo=count(m.lo),hi=count(m.hi),targets=m.targets?.mapValues {(_,g)->g.copy(low=count(g.low),high=count(g.high))})
            else{
                val load=scaled(m.load?:guide(e.id,adjust=false).kg)
                val goals=m.targets?.mapValues {(_,g)->
                    val kg=g.kg?.let {scaled(it)}
                    var last=kg?:load
                    val drops=g.drops.mapNotNull {d->
                        val n=scaled(d.kg)
                        if(n<.1 || n>=last)null else d.copy(kg=n).also {last=n}
                    }
                    g.copy(kg=kg,drops=drops)
                }
                m.copy(load=load,targets=goals)
            }
        }
    }
}
internal fun Store.applyBlock(b:TrainingBlock,targets:Map<Int,List<Move>>){
    require(b.valid(this) && targets.keys==b.slots.keys && targets.all {(i,m)->pending(i) && validRoutine(m)})
    require(blocks.none {old->old.slots.keys.any {it in targets}})
    dayRoutines.putAll(targets)
    blocks+=b
}
internal fun MainActivity.blockPlanner():Unit=open("Training blocks"){
    val state=app.s
    for(b in state.blocks.asReversed()){
        val done=b.slots.keys.count {state.done(it)!=null}
        Entry("CalendarDays",b.name,"$done / ${b.slots.size} · Review block"){blockReview(b)}
    }
    var name by remember {mutableStateOf("")}
    var start by remember {mutableStateOf(today())}
    var loads by remember {mutableStateOf("90, 95, 100, 75")}
    var test by remember {mutableStateOf(false)}
    Input("New block",name,hint="Spring strength"){name=it.take(100)}
    DateBox(start,"First week starts",min=today()){start=it}
    Input("One percentage per week",loads,hint="90, 95, 100, 75"){loads=it}
    Note("Scale current loads or bodyweight counts on unstarted plan dates. Keep warm-ups and assisted exercises unchanged. Use a lower percentage for an easy week. This replaces day-specific routines. You can still edit each day.")
    val percentages=loads.split(',').map {it.trim().toIntOrNull()?:0}
    if(percentages.size<2 || percentages.any {it !in 1..150}){
        Note("Enter at least two percentages from 1 to 150.");return@open
    }
    val slots=remember(start,percentages.size,app.revision){s.blockSlots(start,percentages.size)}
    if(slots.isEmpty() || slots.values.max()!=percentages.lastIndex){
        Note("Extend your plan through the last week before continuing.");return@open
    }
    if(state.blocks.any {old->old.slots.keys.any {it in slots}}){
        Note("These dates include an existing block. Pick a later start.");return@open
    }
    Tick("Offer the final session as an optional test",test){test=it}
    val b=TrainingBlock(name.trim(),start,percentages,slots,slots.keys.last().takeIf {test})
    Wide("Preview ${slots.size} workouts",enabled=b.valid(state)){
        val preview=state.blockTargets(b)
        open("Review · "+b.name){
            Note("Equipment can round targets down. Zero means no matching load. Duplicate or unavailable drop weights are omitted.")
            for((i,moves) in preview){
                H(s.plan[i].date+" · "+if(i==b.test)"Test" else s.plan[i].label,size=16)
                Note(moves.joinToString("\n"){it.exercise.name+" · ${it.sets} × ${it.lo}–${it.hi}"+(it.load?.let {n->" · "+n.fmt()+" kg"}?:"")+
                    it.targets.orEmpty().map {(n,g)->"\n    Set ${n+1} · "+g.label()}.joinToString("")})
            }
            Wide("Apply block"){s.applyBlock(b,preview);save();go(1)}
        }
    }
}

private fun MainActivity.blockReview(b:TrainingBlock):Unit=open(b.name){
    val records=s.records()
    for((week,pct) in b.percentages.withIndex()){
        val indices=b.slots.filterValues {it==week}.keys
        val logs=indices.mapNotNull {s.done(it)}
        H("Week ${week+1} · $pct%",size=17)
        Detail("Sessions","${logs.size} / ${indices.size}")
        Detail("Working sets",logs.sumOf {it.log.count {x->x.working()}})
        Detail("Working volume",logs.sumOf {it.workingVolume()}.fmt()+" kg")
        Detail("New records",records.count {it.session.i in indices})
        for(i in indices){
            val p=s.plan[i]
            val a=s.done(i)
            val status=when{a!=null->a.outcome?:"Logged";i in s.retired->"Skipped";else->"View day"}
            Entry("CalendarDays",p.date+" · "+p.label+(if(i==b.test)" · Test" else ""),status){
                if(a!=null)review(a) else go(0,i=i)
            }
        }
    }
    Link("Return to weekly review"){weeklyReview()}
}
