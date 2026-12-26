package com.repform.app

import androidx.compose.runtime.*

internal val walkUnits=listOf("Minutes","Steps","Metres")
data class WalkGoal(val unit:String,val amount:Int,val stride:Int,val half:Boolean,val lap:Int,val finish:Boolean,val level:Int){
    fun valid()=unit in walkUnits && amount in 1..999999 && lap in 0..amount && stride in 0..250 &&
        (unit!="Metres" || stride>0) && level in 0..100
    fun progress(w:Walk,time:Long)=when(unit){
        "Steps"->w.steps.toDouble()
        "Metres"->w.steps*stride.toDouble()/100
        else->w.activeMs(time)/60000.0
    }
    fun next(previous:Double,current:Double):String?=when{
        current<=previous || previous>=amount->null
        finish && current>=amount->"Goal reached"
        half && previous<amount*.5 && current>=amount*.5->"Halfway"
        lap>0 && (current/lap).toInt()>(previous/lap).toInt()->"Lap "+(current/lap).toInt()
        else->null
    }
}
internal fun Walk.goalText():String?=goal?.let {g->
    val prefix=if(g.unit=="Metres")"≈ " else ""
    prefix+g.progress(this,now()).fmt()+" / "+g.amount+" "+g.unit.lowercase()
}
internal fun MainActivity.walkGoalEditor()=open("Walk goal"){
    val g=s.walkGoal
    var unit by remember {mutableStateOf(g?.unit?:"Minutes")}
    var amount by remember {mutableStateOf((g?.amount?:30).toString())}
    var stride by remember {mutableStateOf(s.strideCm.toString())}
    var lap by remember {mutableStateOf((g?.lap?:0).toString())}
    var half by remember {mutableStateOf(g?.half?:true)}
    var finish by remember {mutableStateOf(g?.finish?:true)}
    Choice("Measure",unit,walkUnits){unit=it}
    Input("Target · "+unit.lowercase(),amount,true,issue=amount.whole(1,999999)){amount=it}
    if(unit=="Metres"){
        Note("Estimated from steps without GPS. Saving also updates your stride for walk estimates.")
        Input("Stride in cm",stride,true,issue=stride.whole(1,250)){stride=it}
    }
    Input("Lap every · "+unit.lowercase()+" (0 off)",lap,true,issue=lap.whole(0,amount.toIntOrNull()?:0)){lap=it}
    Tick("Halfway cue",half){half=it}
    Tick("Completion cue",finish){finish=it}
    Note("Sensor walks use media audio at your cue volume, including connected headphones. One beep marks a lap, two mark halfway and a longer tone marks completion. Timer-only walks use minutes and play cues while Repform is open. Goals apply to future walks until disabled.")
    val goal=WalkGoal(unit,amount.toIntOrNull()?:0,if(unit=="Metres")stride.toIntOrNull()?:0 else s.strideCm,
        half,lap.toIntOrNull()?:-1,finish,s.prefs.cueLevel)
    Wide("Save walk goal",enabled=goal.valid()){
        s.strideCm=goal.stride;s.walkGoal=goal;save();back()
    }
    if(g!=null)Link("Turn off walk goals"){s.walkGoal=null;save();back()}
}
