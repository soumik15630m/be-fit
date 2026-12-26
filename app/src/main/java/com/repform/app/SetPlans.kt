package com.repform.app

import androidx.compose.runtime.*
import kotlin.math.floor

data class DropGoal(val kg:Double,val count:Int)
data class SetGoal(val kg:Double?,val low:Int,val high:Int,val rir:Int,val tempo:List<Int>?,val rest:Int?,val drops:List<DropGoal>){
    fun valid(e:Exercise,move:Move):Boolean{
        if(low !in 1..e.maxValue || high !in low..e.maxValue || rir !in -1..4 || (rest?:0) !in 0..900)return false
        if(kg!=null && (e.gear==0 || kg !in 0.0..100.0))return false
        if(tempo!=null && (tempo.size!=3 || tempo.indices.any {tempo[it] !in (if(it==1)0 else 1)..10}))return false
        if(drops.isEmpty())return true
        if(e.assisted || e.gear==0 || move.section=="Warm-up")return false
        var prev=kg?:move.load?:return false
        for(d in drops){
            if(d.kg !in .1..100.0 || d.kg>=prev || d.count !in 1..e.maxValue)return false
            prev=d.kg
        }
        return true
    }
    fun label()=listOfNotNull(kg?.let {it.fmt()+" kg"},"$low–$high",if(rir>=0)"$rir left" else null,
        tempo?.joinToString("-"),rest?.let {"$it s rest"},drops.takeIf {it.isNotEmpty()}?.joinToString(" → ","Drop ") {it.label()}).joinToString(" · ")
}
internal fun DropGoal.label()="${kg.fmt()} kg × $count"
internal fun Item.goal()=prescription?.targets?.get(setIndex)
internal fun Item.prepareSet(index:Int,prefs:Prefs){
    val m=prescription?:return
    if(m.targets.isNullOrEmpty())return
    setIndex=index
    val g=goal()
    lo=g?.low?:m.lo
    hi=g?.high?:m.hi
    value=lo
    plannedValue=value
    val requested=g?.kg?:baseKg?:kg
    kg=if(e.dumbbell && prefs.configured)prefs.loads(e.gear).keys.lastOrNull {it<=requested}?:0.0
        else requested.coerceAtMost(e.limit(prefs))
    plannedKg=kg
    why=if(kg!=requested)"Requested ${requested.fmt()} kg · adjusted for equipment." else "Routine · set ${index+1}"
}
internal fun Session.nextDrop():DropGoal?{
    val last=log.lastOrNull()?:return null
    if(last.skip || last.warmup)return null
    return last.goal()?.drops?.getOrNull(log.asReversed().takeWhile {it.drop}.size)
}

@Composable internal fun SetPlanner(m:Move,save:(Map<Int,SetGoal>)->Unit){
    val c=app
    var show by remember {mutableStateOf(!m.targets.isNullOrEmpty())}
    val targets=m.targets.orEmpty()
    Link("Individual sets · ${targets.size} customized"){show=!show}
    if(!show)return
    Note("Customize a top set, back-offs or a pyramid. Unchanged sets follow the main prescription.")
    repeat(m.sets){n->
        Entry("Pencil","Set ${n+1}",targets[n]?.label()?:"Default"){
            c.editGoal(m,n){g->save(if(g==null)targets-n else targets+(n to g))}
        }
    }
}
private fun MainActivity.editGoal(m:Move,n:Int,accept:(SetGoal?)->Unit)=open("Set ${n+1} · ${m.exercise.name}"){
    val e=m.exercise
    val g=m.targets?.get(n)
    var kg by remember {mutableStateOf(g?.kg?.fmt().orEmpty())}
    var low by remember {mutableStateOf((g?.low?:m.lo).toString())}
    var high by remember {mutableStateOf((g?.high?:m.hi).toString())}
    var rir by remember {mutableIntStateOf(g?.rir?:-1)}
    var rest by remember {mutableStateOf(g?.rest?.toString().orEmpty())}
    var tempo by remember {mutableStateOf(g?.tempo?.joinToString("-").orEmpty())}
    var drops by remember {mutableStateOf(g?.drops.orEmpty().joinToString(", "){"${it.kg.fmt()}x${it.count}"})}
    if(e.gear>0)Input(e.loadUnit+" · blank inherits",kg,true,issue=kg.amount(0.0,100.0,true)){kg=it}
    val unit=if(e.sec)"Seconds" else "Reps"
    Input("$unit · low",low,true,issue=low.whole(1,e.maxValue)){low=it}
    Input("$unit · high",high,true,issue=high.whole(low.toIntOrNull()?:1,e.maxValue)){high=it}
    FieldLabel("Target reps left")
    Tabs(listOf("—","0","1","2","3","4+"),rir+1,true){rir=it-1}
    Input("Rest in seconds",rest,true,issue=rest.whole(0,900,true)){rest=it}
    Input("Tempo · lower, pause, lift",tempo,hint="3-1-2"){tempo=it}
    if(e.gear>0 && !e.assisted && m.section!="Warm-up")
        Input("Drops · descending kg × count",drops,hint="8x10, 6x12"){drops=it}
    val sequence=if(drops.isBlank())emptyList() else drops.split(',').map {
        val parts=it.lowercase().replace('×','x').split('x')
        DropGoal(parts.first().trim().toDoubleOrNull()?:-1.0,if(parts.size==2)parts.last().trim().toIntOrNull()?:0 else 0)
    }
    val result=SetGoal(kg.toDoubleOrNull(),low.toIntOrNull()?:0,high.toIntOrNull()?:0,rir,
        tempo.takeIf {it.isNotBlank()}?.split('-')?.map {it.trim().toIntOrNull()?:-1},rest.toIntOrNull(),sequence)
    val valid=kg.amount(0.0,100.0,true)==null && rest.whole(0,900,true)==null && result.valid(e,m)
    if(!valid)Note("Check the range, tempo (1–10 seconds, pause may be zero) and drops below an explicit load.")
    Wide("Save set","Check",enabled=valid){accept(result);back()}
    Link("Use routine defaults"){accept(null);back()}
}

internal fun Store.warmLoad(x:Item,percent:Int):Double?{
    val goal=x.kg*percent/100
    val step=increments[x.id]?:.5
    val kg=when{
        x.e.gear==0->0.0
        x.e.dumbbell && prefs.configured->prefs.loads(x.e.gear).keys.lastOrNull {it<=goal}?:return null
        x.e.equipmentName=="Barbell"->platesPerSide(goal).first
        else->floor(goal/step+1e-8)*step
    }
    return kg.takeIf {it<=goal+1e-8 && (it>=.1 || x.e.gear==0)}
}
internal fun MainActivity.warmSet(a:Session)=open("Extra warm-up"){
    val x=a.item
    var pct by remember {mutableStateOf("50")}
    var count by remember {mutableStateOf(x.lo.toString())}
    val p=pct.toIntOrNull()
    val kg=if(p in 1..100)s.warmLoad(x,p!!) else null
    if(x.e.gear>0){
        Input("Percent of ${x.weight()}",pct,true,issue=pct.whole(1,100)){pct=it}
        Detail("Available load",kg?.let {x.e.loadLabel(it)}?:"No match")
        if(x.e.equipmentName=="Barbell")Link("Bar and plates"){barEditor(x.kg)}
        else if(x.e.dumbbell)Link("Equipment"){equipment()}
        else Link("Adjust increment"){incrementEditor(x.e)}
    }
    Input(if(x.e.sec)"Seconds" else "Reps",count,true,issue=count.whole(1,x.e.maxValue)){count=it}
    Note("Adds a separate warm-up. The current set and progression stay unchanged.")
    Wide("Log warm-up","Check",enabled=kg!=null && count.toIntOrNull() in 1..x.e.maxValue){
        a.log+=x.copy(warmup=true,rightFirst=false,otherCount=null,otherKg=null,extraWarmup=true,kg=requireNotNull(kg),value=count.toInt(),at=now(),
            finish=null,metres=0.0,plannedKg=null,plannedValue=null,prescription=null)
        save();back()
    }
}
