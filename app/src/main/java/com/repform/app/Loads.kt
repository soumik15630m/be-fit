package com.repform.app

import androidx.compose.runtime.*
import kotlin.math.roundToInt

internal fun Store.platesPerSide(target:Double):Pair<Double,List<Int>>{
    val base=barMass+2*collarMass
    val max=((target-base)*100).roundToInt()
    var options=mapOf(0 to emptyList<Int>())
    for((i,plate) in barPlates.withIndex()){
        val next=mutableMapOf<Int,List<Int>>()
        for((weight,counts) in options)for(n in 0..barPairs[i]){
            val load=weight+n*(plate*200).roundToInt()
            if(load>max)break
            if((next[load]?.sum()?:Int.MAX_VALUE)>counts.sum()+n)next[load]=counts+n
        }
        options=next
    }
    val best=options.keys.maxOrNull()?:return base to List(barPlates.size){0}
    return base+best/100.0 to options.getValue(best)
}
internal fun MainActivity.barEditor(target:Double)=open("Barbell setup"){
    var goal by remember {mutableStateOf(target.fmt())}
    var mass by remember {mutableStateOf(s.barMass.fmt())}
    var collars by remember {mutableStateOf(s.collarMass.fmt())}
    var inventory by remember {mutableStateOf(s.barPlates.mapIndexed {i,p->p.fmt()+"x"+s.barPairs[i]}.joinToString(", "))}
    Input("Target including bar (kg)",goal,true,next=true,issue=goal.amount(0.0,100.0)){goal=it}
    Input("Bar mass (kg)",mass,true,next=true,issue=mass.amount(0.0,100.0)){mass=it}
    Input("Each collar (kg)",collars,true,next=true,issue=collars.amount(0.0,25.0)){collars=it}
    Input("Plates per side · kg x count",inventory,multi=true){inventory=it}
    val fields=inventory.split(',').map {it.lowercase().split('x').map {v->v.trim()}}
    val plates=fields.map {it.first().toDoubleOrNull()?:0.0}
    val counts=fields.map {it.getOrNull(1)?.toIntOrNull()?:-1}
    val valid=(goal.toDoubleOrNull()?:-1.0) in 0.0..100.0 && (mass.toDoubleOrNull()?:-1.0) in 0.0..100.0 &&
        (collars.toDoubleOrNull()?:-1.0) in 0.0..25.0 && plates.size in 1..10 && plates.all {it in .1..50.0} &&
        fields.all {it.size==2} && counts.all {it in 0..40}
    if(valid){
        val kit=Store().apply {barMass=mass.toDouble();collarMass=collars.toDouble();barPlates=plates;barPairs=counts}
        val (total,used)=kit.platesPerSide(goal.toDouble())
        Detail("Achievable",total.fmt()+" kg")
        if(total>goal.toDouble())Note("The empty bar and collars exceed this target.")
        Detail("Load on each side",used.mapIndexedNotNull {i,n->if(n>0)"$n × ${plates[i].fmt()} kg" else null}.joinToString(" + ").ifEmpty {"No plates"})
    }else Note("Use up to ten plate sizes, for example 10x2, 5x1, 2.5x2. Supported targets are 0–100 kg.")
    Wide("Save bar and inventory",enabled=valid){
        s.barMass=mass.toDouble();s.collarMass=collars.toDouble();s.barPairs=counts;s.barPlates=plates;save();back()
    }
}
internal fun MainActivity.incrementEditor(e:Exercise)=open("Load increments"){
    var increment by remember {mutableStateOf((s.increments[e.id]?:.5).fmt())}
    Input("Kg per step",increment,true,issue=increment.amount(0.01,50.0)){increment=it}
    Note("Set the change per handle or total machine stack in kg. Balanced dumbbell inventory takes priority over manual adjustments.")
    Wide("Save increment",enabled=(increment.toDoubleOrNull()?:0.0) in .01..50.0){
        s.increments[e.id]=increment.toDouble();save();back()
    }
    Link("Restore automatic increments"){s.increments.remove(e.id);save();back()}
}
internal val setResults=listOf("Regular","Failure","Partial reps","Assisted reps","AMRAP","Stopped early")
@Composable internal fun SetExtras(x:Item){
    val owner=app
    if(x.e.side)owner.s.active?.let {a->
        Link(x.otherCount?.let {x.sideSummary()}?:"Log left and right separately"){owner.sideEditor(a)}
    }
    val c=app
    x.planned()?.let {Txt("Suggested · $it · unconfirmed",13,color=Sub)}
    Flex {
        Link(x.finish?:"Set result","ListChecks"){
            c.open("Set result"){
                Note("AMRAP means as many reps as possible. Partial, assisted and early stops stay out of regular records and progression.")
                setResults.forEach {label->Entry("Check",label,if((x.finish?:"Regular")==label)"Selected" else ""){
                    x.finish=label.takeUnless {it=="Regular"};c.save();c.back()
                }}
            }
        }
    }
    Flex {
        Link(if(x.metres>0)"${x.metres.fmt()} m" else "Add distance","Ruler"){
            c.open("Set distance"){
                var distance by remember {mutableStateOf(x.metres.fmt())}
                Input("Metres · 0 to clear",distance,true,issue=distance.amount(0.0,999999.0)){distance=it}
                Wide("Use for this set",enabled=(distance.toDoubleOrNull()?:-1.0) in 0.0..999999.0){
                    x.metres=distance.toDouble();c.save();c.back()
                }
            }
        }
        if(x.e.equipmentName=="Barbell")Link("Plates per side"){c.barEditor(x.kg)}
        else if(x.e.gear>0)Link("Increment"){c.incrementEditor(x.e)}
    }
    if(x.restoreKg!=null)Txt("This set only · next ${x.e.loadLabel(x.restoreKg!!)}",13,color=Sub)
}
