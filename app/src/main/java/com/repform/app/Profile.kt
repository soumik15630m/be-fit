package com.repform.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import kotlin.math.*

import android.app.TimePickerDialog
import android.os.Vibrator
import java.time.LocalTime

@Composable fun Profile(){
    val c=app
    val s=c.s
    val p=s.prefs
    Heading(p.name.ifBlank { "Profile" },"Repform")
    Panel("Preferences"){
        Entry("CalendarDays","Program dates",s.plan.first().date.date("d MMMM yyyy")+" · Day 1",first=true){c.schedule(s.plan.indices.firstOrNull { s.done(it)==null&&s.active?.i!=it }?:-1)}
        Entry("Settings","Personal settings","Appearance, training, cues & reminders"){c.settings()}
        Entry("Dumbbell","Dumbbells & plates",if(p.body)"Bodyweight only" else if(p.configured)"Balanced loads enabled" else "Set up your kit"){c.equipment()}
        Entry("Timer","Timers & stopwatch"){c.tools()}
        Entry("ShieldCheck","Device check","Offline files, storage, voices and screen lock"){c.diagnostics()}
        Entry("SlidersHorizontal","Starting weights","Calibrate individual exercises"){
            c.open("Starting weights"){
                val state=app.s
                exercises.values.filter {it.gear>0}.forEachIndexed { i,e->Entry("Dumbbell",e.name,state.guide(e.id).weight(),first=i==0){c.calibrate(e)} }
            }
        }
        Entry("Smartphone","Offline & updates",c.updates.summary){c.updates.show()}
    }
    Gap(15);Panel("Your data"){
        Note("Stored on this device. Export before clearing app data, uninstalling or changing devices.")
        Entry("Download","Full backup","JSON with photos, settings and logs",first=true){c.export("backup.json",gson.toJson(s))}
        Entry("Upload","Restore backup","Replaces local data after confirmation"){c.restore()}
        Entry("ChartColumn","Export training CSV","One row per set, with skipped sets marked"){c.trainingCSV()}
        Entry("CalendarDays","Export daily CSV","Measurements, activity, sleep and nutrition"){c.dailyCSV()}
        Entry("BookOpen","Asset licenses"){c.open("Asset licenses"){Note(c.assets.open("licenses.txt").bufferedReader().use{it.readText()})}}
    }
    Gap(15);Panel("Milestones"){
        val dates=s.sessions.map {it.date}.toSet()
        val achieved=listOf(s.sessions.isNotEmpty(),dates.any { it.add(-1) in dates&&it.add(-2) in dates },s.sessions.sumOf {it.logged().size}>=100,
            s.sessions.size>=30,s.days.values.any {it.minutes(true)>0},s.sessions.sumOf{it.volume()}>=1000)
        listOf("First session","3-day streak","100 sets","30 days logged","First walk","1,000 kg lifted").chunked(3).forEachIndexed { j,row->
            PairRow {row.forEachIndexed { i,name->
                val got=achieved[j*3+i]
                Column(Modifier.weight(1f).heightIn(min=96.dp).background(theme.chip,soft).padding(5.dp,12.dp),horizontalAlignment=Alignment.CenterHorizontally){
                    Icon(if(got)"Trophy" else "Lock",25,if(got)theme.accent else Sub)
                    Gap(4);Txt(name,14,color=Sub,align=TextAlign.Center)
                }
            }};Gap(10)
        }
    }
    Gap(15);Panel("Activity"){Heatmap();Insights()}
}
fun MainActivity.diagnostics()=open("Device check"){
    Detail("App files","Embedded")
    Detail("Data store","App-private storage")
    Detail("Screen wake lock","Supported")
    Detail("Fullscreen","Supported")
    Detail("Vibration",if(getSystemService(Vibrator::class.java).hasVibrator())"Supported" else "Unavailable")
    Detail("Step sensor",stepSensor()?.name?:"Unavailable")
    Detail("Physical activity",if(canTrack())"Allowed" else "Permission needed")
    Detail("Offline English voices",voice?.voices?.count {it.locale.language=="en"&&!it.isNetworkConnectionRequired}?:0)
    Wide("Test device feedback","Volume2",false){feedback("Repform is ready",test=true)}
    Entry("WifiOff","Offline & updates",first=true){updates.show()}
}
fun MainActivity.settings()=open("Personal settings"){
    val p=s.prefs
    var name by remember {mutableStateOf(p.name)}
    var height by remember {mutableStateOf(p.height.toString())}
    var sex by remember {mutableStateOf(p.sex.ifBlank { "Off" })}
    var rest by remember {mutableStateOf(p.rest.toString())}
    val tempo=remember {p.tempo.map {it.toString()}.toMutableStateList()}
    var alarm by remember {mutableStateOf(p.alarm)}
    val flags=remember {mutableStateListOf(p.sound,p.vibrate,p.voice,p.wake,p.black,p.motion)}
    val accents=mapOf("Volt" to "#c0fa55","Ice" to "#72d9ff","Sunset" to "#fdb375","Lilac" to "#c3adff")
    var accent by remember {mutableStateOf(accents.entries.find {it.value==p.accent}?.key?:"Volt")}
    Input("First name",name){name=it.take(24)};Gap(13)
    PairRow {
        Column(Modifier.weight(1f)){Input("Height (cm)",height,true){height=it}}
        Column(Modifier.weight(1f)){Choice("Optional RFM input",sex,listOf("Off","Male","Female")){sex=it}}
    }
    Gap(24);H("Workout",size=19);Gap(13)
    Input("Rest time (seconds, 0 turns it off)",rest,true){rest=it}
    Note("Tempo in seconds for each movement phase")
    PairRow {listOf("First phase","Pause","Return").forEachIndexed { i,n->Column(Modifier.weight(1f)){Input(n,tempo[i],true){tempo[i]=it}}}}
    Gap(12)
    listOf("Timer sounds","Haptics if supported","On-device English voice cues","Keep screen on during workouts").forEachIndexed { i,l->Tick(l,flags[i]){flags[i]=it} }
    Gap(12);FieldLabel("Daily reminder while open")
    Flex {
        Chip(alarm.ifBlank {"Choose time"}){
            val t=if(alarm.isBlank())LocalTime.now() else LocalTime.parse(alarm)
            TimePickerDialog(this@settings,{_,h,minute->alarm=h.pad()+":"+minute.pad()},t.hour,t.minute,true).show()
        }
        if(alarm.isNotBlank())Link("Clear"){alarm=""}
    }
    Note("Reminders run while Repform is open. Use a phone alarm for a guaranteed reminder.")
    H("Appearance",size=19);Gap(13)
    Choice("Accent",accent,accents.keys.toList()){accent=it}
    Tick("AMOLED black",flags[4]){flags[4]=it};Tick("Reduce motion and pause demos",flags[5]){flags[5]=it}
    val valid=height.toIntOrNull() in 100..250 && rest.toIntOrNull() in 0..900 && tempo.indices.all { tempo[it].toIntOrNull() in (if(it==1)0 else 1)..10 }
    if(!valid)Note("Use a height of 100–250 cm, a rest of 0–900 seconds and phases of 1–10 seconds. Pause may be 0.")
    Wide("Save changes",enabled=valid){
        s.prefs=p.copy(name=name.trim(),height=height.toInt(),sex=if(sex=="Off")"" else sex,rest=rest.toInt(),tempo=tempo.map{it.toInt()},
            alarm=alarm,accent=accents.getValue(accent),sound=flags[0],vibrate=flags[1],voice=flags[2],wake=flags[3],black=flags[4],motion=flags[5])
        save();back()
    }
}
fun MainActivity.syncGear(id:String?=null){
    val a=s.active
    if(a!=null)for(x in a.items)if((id==null||x.id==id)&&x.e.gear>0&&a.sets(x).size<x.sets){
        val g=s.guide(x.id);x.kg=g.kg;x.why=g.why
    }
    save();back()
}
fun MainActivity.calibrate(e:Exercise)=open(e.name){
    var kg by remember { mutableStateOf(s.custom[e.id]?.fmt().orEmpty()) }
    Input(if(e.gear==2)"Per hand (kg)" else "One dumbbell (kg)",kg,true){kg=it}
    Note("Leave blank to use your training history. Current limit ${s.prefs.limit.fmt()} kg.")
    Wide("Save changes",enabled=kg.isBlank()||(kg.toDoubleOrNull()?:0.0) in .1..s.prefs.limit){
        if(kg.isBlank())s.custom.remove(e.id) else s.custom[e.id]=kg.toDouble()
        syncGear(e.id)
    }
}
fun MainActivity.equipment():Unit=open("Dumbbells & plates"){
    val p=s.prefs
    var body by remember {mutableStateOf(p.body)}
    var order by remember {mutableStateOf(p.order)}
    var rod by remember {mutableStateOf(p.rod.fmt())}
    var limit by remember {mutableStateOf(p.limit.fmt())}
    val weights=remember {p.plates.map {it[0].fmt()}.toMutableStateList()}
    val counts=remember {p.plates.map {it[1].fmt()}.toMutableStateList()}
    Tick("Use bodyweight alternatives",body){body=it}
    Tick("Minimize plate changes",order){order=it}
    Note("The example kit has four 2 kg and four 3 kg plates. Enter the handle weight including collars. Zero counts only the plates. Enter total plate counts across both dumbbells. Changing to bodyweight mode takes effect on the next new workout.")
    PairRow {
        Column(Modifier.weight(1f)){Input("Handle (kg)",rod,true){rod=it}}
        Column(Modifier.weight(1f)){Input("Max per hand (kg)",limit,true){limit=it}}
    }
    weights.indices.forEach { i->
        Gap(13)
        PairRow{
            Column(Modifier.weight(1f)){Input("Plate (kg)",weights[i],true){weights[i]=it}}
            Column(Modifier.weight(1f)){Input("Total quantity",counts[i],true){counts[i]=it}}
        }
    }
    if(weights.size<10)Link("Add plate size","Plus"){weights+="";counts+="0"}
    Note("Set a count to zero to remove it. Check handle length and rated capacity. Saving recalculates unfinished loads without changing logged sets.")
    val valid=(limit.toDoubleOrNull()?:0.0) in .25..100.0 && (rod.toDoubleOrNull()?:-1.0) in 0.0..min(25.0,limit.toDouble()) &&
        weights.indices.all { (counts[it].toIntOrNull() in 0..80) && (counts[it]=="0" || (weights[it].toDoubleOrNull()?:0.0) in .1..50.0) }
    Wide("Apply setup",enabled=valid){
        val grouped=weights.indices.filter {counts[it].toInt()>0}.groupBy {weights[it].toDouble()}.map { (k,v)->listOf(k,v.sumOf {counts[it].toDouble()}) }
        if(grouped.any {it[1]>80})msg("Check plate quantities.")
        else { s.prefs=p.copy(configured=true,plates=grouped,rod=rod.toDouble(),limit=limit.toDouble(),body=body,order=order);syncGear() }
    }
    Entry("Calculator","View saved load options",first=true){plates(2,0.0)}
}
fun MainActivity.plates(handles:Int,w:Double):Unit=open("Plate calculator"){
    val p=app.s.prefs
    var n by remember { mutableIntStateOf(handles) }
    var kg by remember { mutableDoubleStateOf(w) }
    val options=p.loads(n)
    val labels=listOf("One dumbbell","Matching pair")
    Choice("Dumbbells",labels[n-1],labels){n=labels.indexOf(it)+1;kg=0.0}
    Gap(13)
    if(options.isNotEmpty()){
        val choices=options.keys.associateBy { it.fmt()+" kg per hand" }
        Choice("Balanced loads",if(kg in options)kg.fmt()+" kg per hand" else "Choose load",choices.keys.toList()){kg=choices.getValue(it)}
    }
    val counts=options[kg]
    if(counts==null)Note("Choose an available weight or update your equipment.")
    else{
        val side=counts.flatMapIndexed { i,count->List(count){p.plates[i][0]} }.sortedDescending()
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical=18.dp),horizontalArrangement=Arrangement.spacedBy(3.dp),verticalAlignment=Alignment.CenterVertically){
            @Composable fun Plate(k:Double){Box(Modifier.height((40+min(55.0,k*10)).dp).widthIn(min=25.dp).background(Color(0xff494f57),soft),contentAlignment=Alignment.Center){Txt(k.fmt(),13)}}
            side.reversed().forEach { Plate(it) }
            Txt(p.rod.fmt()+" kg",13,true,Dark,modifier=Modifier.background(LocalPalette.current.accent).padding(horizontal=13.dp))
            side.forEach { Plate(it) }
        }
        Detail("Each side",if(side.isEmpty())"Handle only" else side.joinToString(" + "){it.fmt()}+" kg")
        Note("Repeat on both ends of ${if(n==1)"one handle" else "each handle"}. Secure both collars.")
    }
    Link("Edit equipment"){equipment()}
}
