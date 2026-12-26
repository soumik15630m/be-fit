package com.repform.app

import androidx.compose.runtime.*
import kotlin.math.abs

data class MetricGoal(val target:Double,val baseline:Double,val started:String,val due:String?){
    fun progress(value:Double):Double?=if(target==baseline)null else 100*(value-baseline)/(target-baseline)
}

// The window covers calendar dates, not a fixed count of logged observations.
internal fun rollingWeek(data:List<Pair<String,Double>>):List<Double>{
    var sum=0.0
    var first=0
    return data.mapIndexed {i,(date,n)->
        val limit=date.add(-6)
        sum+=n
        while(first<i && data[first].first<limit)sum-=data[first++].second
        sum/(i-first+1)
    }
}

internal fun Store.largeChanges(date:String,values:List<Double?>):List<String> =
    measures.keys.mapIndexedNotNull {i,k->
        val x=values[i]?:return@mapIndexedNotNull null
        val prev=days[date]?.metric(k)?:measurements(k).lastOrNull {it.first<date}?.second?:return@mapIndexedNotNull null
        if(prev>0 && abs(x-prev)>=prev*.1)"${measures[k]} · ${prev.fmt()} → ${x.fmt()} ${unit(k)}" else null
    }

@Composable internal fun MetricTargets(metric:String){
    val c=app
    val s=c.s
    val latest=s.measurements(metric).lastOrNull()?:return
    val u=unit(metric)
    val goal=s.goals[metric]
    if(goal!=null){
        Detail("Starting point · ${goal.started}","${goal.baseline.fmt()} $u")
        Detail("Target"+goal.due?.let {" · $it"}.orEmpty(),"${goal.target.fmt()} $u")
        if(latest.first>=goal.started)goal.progress(latest.second)?.let {Detail("Progress from start","${it.fmt()}%")}
    }
    Link(if(goal==null)"Set a goal" else "Edit goal"){c.open("${measures[metric]} goal"){
        var value by remember {mutableStateOf(goal?.target?.fmt().orEmpty())}
        var dated by remember {mutableStateOf(goal?.due!=null)}
        var date by remember {mutableStateOf(goal?.due?:today().add(30))}
        var reset by remember {mutableStateOf(false)}
        Input("Target ($u)",value,true,issue=value.amount(1.0,700.0)){value=it}
        Tick("Choose target date",dated){dated=it}
        if(dated)DateBox(date,"Target date"){date=it}
        if(goal!=null)Tick("Restart from latest reading",reset){reset=it}
        val base=if(goal==null || reset)latest else goal.started to goal.baseline
        Note("Starting from ${base.second.fmt()} $u on ${base.first}. Choose a different target between 1 and 700.")
        val n=value.toDoubleOrNull()
        Wide("Save goal",enabled=n!=null && n in 1.0..700.0 && n!=base.second && (!dated || date>=base.first)){
            s.goals[metric]=MetricGoal(requireNotNull(n),base.second,base.first,date.takeIf {dated})
            c.save();c.back()
        }
        if(goal!=null)Link("Remove goal"){s.goals.remove(metric);c.save();c.back()}
    }}
    val week=s.week(metric)
    val prior=s.week(metric,7)
    Detail("Readings · this week / prior 7 days","${week.size}/7 · ${prior.size}/7")
    if(week.isNotEmpty() && prior.isNotEmpty())Detail("7-day average change",(week.average()-prior.average()).fmt()+" "+u)
}
