package com.repform.app

import androidx.compose.runtime.*
import java.time.LocalTime

data class ScaleReading(val kg:Double,val time:String,val source:String,val context:String,val note:String)
data class SleepTimes(val bed:String,val wake:String,val napMinutes:Int){
    fun minutes():Int?{
        if(!validClock(bed) || !validClock(wake) || napMinutes !in 0..1440)return null
        val elapsed=(LocalTime.parse(wake).toSecondOfDay()-LocalTime.parse(bed).toSecondOfDay()+86400)%86400
        return (elapsed/60+napMinutes).takeIf {elapsed>0 && it in 1..1440}
    }
}
internal fun Day.withReading(kg:Double?,details:ScaleReading?):Day {
    val list=readings.toMutableList()
    if(weight!=null && list.none {it.kg==weight})list+=ScaleReading(weight!!,"","Earlier entry","","")
    if(details!=null)list.add(details)
    return copy(weight=kg,readings=list)
}
internal val tapeLabels=listOf("Left arm","Right arm","Left thigh","Right thigh","Neck","Shoulders","Left calf","Right calf")
internal fun Store.tapeKeys()=(tapeLabels+days.values.flatMap {it.tape.keys}).distinct()
internal fun Store.tapeHistory(label:String)=days.toSortedMap().mapNotNull {(date,d)->d.tape[label]?.let {date to it}}

@Composable internal fun ScaleLog(d:Day,select:(Double)->Unit){
    if(d.readings.isNotEmpty()){
        Note("Tap any reading to use it in the weight trend, then save. Earlier readings are retained.")
        d.readings.asReversed().forEach {r->
            Entry("Weight",r.kg.fmt()+" kg · "+app.clockText(r.time),listOf(r.source,r.context,r.note).filter {it.isNotEmpty()}.joinToString(" · ")){select(r.kg)}
        }
    }
}
@Composable internal fun TapeEditor(values:MutableMap<String,String>){
    var more by remember {mutableStateOf(false)}
    Link(if(more)"Hide extra measurements" else "Left, right and custom measurements"){more=!more}
    if(!more)return
    Note("Use the same posture, side, time and tape position each time. Keep the tape level without compressing skin. Measure relaxed arms and thighs at a consistent midpoint and calves at the widest point.")
    for(label in values.keys.sorted())Input("$label (cm)",values.getValue(label),true,issue=values.getValue(label).amount(1.0,700.0,true)){values[label]=it}
    var name by remember {mutableStateOf("")}
    Input("New measurement name",name){name=it}
    Link("Add measurement"){
        val label=name.trim()
        if(label.isNotEmpty() && values.keys.none {it.equals(label,true)}){values[label]="";name=""}
    }
}

internal val ratings=listOf("Stress","Mood","Fatigue")
@Composable internal fun Wellbeing(fields:MutableMap<String,Int>){
    var expanded by remember {mutableStateOf(fields.isNotEmpty())}
    Link(if(expanded)"Hide personal ratings" else "Add personal ratings and soreness"){expanded=!expanded}
    if(!expanded)return
    Note("1 = low, 5 = high. Muscle soreness of 3 lowers matching targets. Ratings of 4–5 suggest one set for matching exercises. Other ratings are for your reference.")
    val muscles=exercises.values.flatMap {it.muscles}.distinct().sorted()
    var muscle by remember {mutableStateOf(muscles.first())}
    var side by remember {mutableStateOf("Both")}
    Choice("Muscle",muscle,muscles){muscle=it}
    Choice("Side",side,listOf("Both","Left","Right")){side=it}
    val labels=(ratings+fields.keys+"$muscle · $side").distinct()
    for(label in labels){
        val current=fields[label]?:0
        Choice(label,if(current==0)"Unrated" else current.toString(),listOf("Unrated","1","2","3","4","5")){
            if(it=="Unrated")fields.remove(label) else fields[label]=it.toInt()
        }
    }
}

@Composable internal fun ExtraTrends(s:Store){
    val labels=s.tapeKeys().filter {k->s.days.values.any {k in it.tape}}
    if(labels.isNotEmpty()){
        var metric by remember(labels){mutableStateOf(labels.first())}
        Choice("More measurements",metric,labels){metric=it}
        key(metric){Chart(s.tapeHistory(metric),"cm")}
    }
    val names=s.days.values.flatMap {it.ratings.keys}.distinct().sorted()
    if(names.isNotEmpty()){
        var metric by remember(names){mutableStateOf(names.first())}
        Choice("Personal ratings",metric,names){metric=it}
        val series=s.days.toSortedMap().mapNotNull {(date,d)->d.ratings[metric]?.let {date to it.toDouble()}}
        val baseline=series.dropLast(1).takeLast(28).map {it.second}
        Detail("Baseline · prior ${baseline.size.quantity("reading")}",baseline.mean("/ 5"))
        key(metric){Chart(series,"/ 5",baseline.takeIf {it.isNotEmpty()}?.average())}
    }
}

internal val cardioLabels=listOf("Intensity","Intervals or rounds","Elevation gain (m)","Machine resistance")
@Composable internal fun CardioFields(fields:MutableMap<String,String>){
    for(label in cardioLabels)Input(label,fields[label].orEmpty(),label=="Elevation gain (m)"){fields[label]=it}
}
internal fun Map<String,String>.activityDetails()=filterValues {it.isNotBlank()}.entries.joinToString(" · "){it.key+" "+it.value}
