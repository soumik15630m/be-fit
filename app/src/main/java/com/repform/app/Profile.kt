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

import android.os.Vibrator

@Composable fun Profile(){
    val c=app
    val s=c.s
    val p=s.prefs
    Heading(p.name.ifBlank { "Profile" },"Repform")
    Panel("Preferences"){
        if(!s.trackOnly)Entry("CalendarDays","Program dates",s.plan.first().date.date("d MMMM yyyy")+" · Day 1",first=true){c.schedule(s.plan.indices.firstOrNull { s.done(it)==null&&s.active?.i!=it }?:-1)}
        Entry("Settings","Personal settings","Appearance, training & cues"){c.settings()}
        Entry("BookOpen","Language · भाषा · ভাষা",languages[p.language]){c.open("Language"){LanguageSettings()}}
        Entry("Ruler","Measurement units","Weight, lengths, distance and water"){c.open("Measurement units"){UnitSettings()}}
        Entry("Clock3","Workout alarm",when {
            p.alarm.isEmpty()->"Off · Set time and weekdays"
            p.alarmDays.isEmpty()->c.clockText(p.alarm)+" · While open only"
            p.followPlan->c.clockText(p.alarm)+" · Follows workout dates"
            else->c.clockText(p.alarm)+" · "+p.alarmDays.length.quantity("day")+" a week"
        }){c.alarmEditor()}
        Entry("Dumbbell","Dumbbells & plates",s.locationName()+" · "+if(p.body)"Bodyweight only" else if(p.configured)"Balanced loads enabled" else "Set up your kit"){c.equipment()}
        Entry("Timer","Timers & stopwatch"){c.tools()}
        Entry("HeartPulse","Health Connect","Steps & workout sync · Android 14+"){c.health()}
        Entry("ShieldCheck","Device check","Offline files, storage, voices and screen lock"){c.diagnostics()}
        Entry("Weight","Exercise weights","Log sets, set defaults and see past lifts"){c.go(1,3)}
        Entry("Smartphone","Offline & updates",c.updates.summary){c.updates.show()}
        Entry("ShieldCheck","Privacy & permissions","Storage, sharing and Android access"){c.privacy()}
        Entry("Timer","Wear OS","Import queued wrist sets and walks"){c.watchInbox()}
        Entry("Smartphone","Home screen widget",s.widgetMode){c.widgetSettings()}
        Entry("BookOpen","Training & chart guide","Effort, sets and reading trends"){c.glossary()}
    }
    Gap(15);Panel("Your data"){
        Note("Stored on this device. Export before clearing app data, uninstalling or changing devices.")
        Entry("Download","Backups",if(c.backupDue())"Portable backup due · Tap to export" else "Automatic copies and protected exports",first=true){c.backups()}
        if(s.healthImports.isNotEmpty())Entry("HeartPulse","Health Connect journal","Saved summaries"){c.savedReadings()}
        Entry("Upload","Restore backup","Preview, merge or replace with rollback"){c.restore()}
        Entry("Download","Export one category","Activities, meals, recipes, routines or records"){c.exportCategory()}
        Entry("ChartColumn","Export training CSV","One row per set, with skipped sets marked"){c.trainingCSV()}
        Entry("CalendarDays","Export daily CSV","Measurements, activity, sleep and nutrition"){c.dailyCSV()}
        Entry("BookOpen","Asset licenses"){c.open("Asset licenses"){Note(c.assets.open("licenses.txt").bufferedReader().use{it.readText()})}}
    }
    Gap(15);if(!p.quiet)Panel("Milestones"){
        val dates=s.trainingLog().filter {it.i!=-1}.map {it.date}.toSet()
        val log=s.trainingLog()
        val achieved=listOf(dates.isNotEmpty(),dates.any { it.add(-1) in dates&&it.add(-2) in dates },log.sumOf {it.logged().size}>=100,
            dates.size>=30,s.days.values.any {it.minutes(true)>0},log.sumOf{it.volume()}>=1000)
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
    Link("Preview diagnostic report"){diagnosticReport()}
    Wide("Test device feedback","Volume2",false){feedback("Repform is ready",test=true)}
    Entry("WifiOff","Offline & updates",first=true){updates.show()}
}
fun MainActivity.settings()=open("Personal settings"){
    Link("Try a sample workout","Play"){sampleSet()}
    val p=s.prefs
    var name by remember {mutableStateOf(p.name)}
    var quiet by remember {mutableStateOf(p.quiet)}
    var height by remember {mutableStateOf(p.height.toString())}
    var sex by remember {mutableStateOf(p.sex.ifBlank { "Off" })}
    var rest by remember {mutableStateOf(p.rest.toString())}
    val tempo=remember {p.tempo.map {it.toString()}.toMutableStateList()}
    var volume by remember {mutableStateOf(p.cueLevel.toString())}
    var pattern by remember {mutableStateOf(p.buzzStyle)}
    var spoken by remember {mutableStateOf(p.speakCountdown)}
    val flags=remember {mutableStateListOf(p.sound,p.vibrate,p.voice,p.wake)}
    var motion by remember {mutableStateOf(p.motion)}
    var appearance by remember {mutableStateOf(if(p.black)"AMOLED" else p.appearance)}
    val accents=mapOf("Volt" to "#c0fa55","Ice" to "#72d9ff","Sunset" to "#fdb375","Lilac" to "#c3adff")
    var accent by remember {mutableStateOf(accents.entries.find {it.value==p.accent}?.key?:"Volt")}
    Input("First name",name){name=it.take(24)};Gap(13)
    PairRow {
        Column(Modifier.weight(1f)){Input("Height (cm)",height,true,next=true,issue=height.whole(100,250)){height=it}}
        Column(Modifier.weight(1f)){Choice("Optional RFM input",sex,listOf("Off","Male","Female")){sex=it}}
    }
    Gap(24);H("Workout",size=19);Gap(13)
    Input("Rest time (seconds, 0 turns it off)",rest,true,next=true,issue=rest.whole(0,900)){rest=it}
    Note("Tempo in seconds for each movement phase")
    PairRow {listOf("First phase","Pause","Return").forEachIndexed { i,n->Column(Modifier.weight(1f)){Input(n,tempo[i],true,issue=tempo[i].whole(if(i==1)0 else 1,10)){tempo[i]=it}}}}
    Gap(12)
    listOf("Timer sounds","Haptics if supported","On-device English voice cues","Keep screen on during workouts").forEachIndexed { i,l->Tick(l,flags[i]){flags[i]=it} }
    Gap(12)
    Input("Cue volume · % of media volume",volume,true,issue=volume.whole(0,100)){volume=it}
    Choice("Vibration pattern",pattern,listOf("Short","Double","Long")){pattern=it}
    Tick("Speak final three seconds in app",spoken){spoken=it}
    H("Appearance",size=19);Gap(13)
    Choice("Accent",accent,accents.keys.toList()){accent=it}
    Choice("Theme",appearance,listOf("Dark","AMOLED","Light","System","High contrast")){appearance=it}
    Tick("Reduce motion and pause demos",motion){motion=it}
    Tick("Quiet mode",quiet){quiet=it}
    Note("Hide record alerts, milestones, streaks, food totals and progress photos. Existing data stays saved.")
    val valid=volume.toIntOrNull() in 0..100 && height.toIntOrNull() in 100..250 && rest.toIntOrNull() in 0..900 && tempo.indices.all { tempo[it].toIntOrNull() in (if(it==1)0 else 1)..10 }
    if(!valid)Note("Use a height of 100–250 cm, a rest of 0–900 seconds and phases of 1–10 seconds. Pause may be 0.")
    Wide("Save changes",enabled=valid){
        s.prefs=p.copy(name=name.trim(),quiet=quiet,height=height.toInt(),sex=if(sex=="Off")"" else sex,rest=rest.toInt(),tempo=tempo.map{it.toInt()},
            cueLevel=volume.toInt(),buzzStyle=pattern,speakCountdown=spoken,
            accent=accents.getValue(accent),sound=flags[0],vibrate=flags[1],voice=flags[2],wake=flags[3],black=appearance=="AMOLED",appearance=appearance,motion=motion)
        save();back()
    }
}
fun MainActivity.syncGear(){
    val a=s.active
    if(a!=null)for(x in a.items)if(x.e.gear>0&&a.sets(x).size<x.sets){
        val g=s.guide(x.id,move=x.prescription?:Move(x.id,x.sets,x.lo,x.hi,x.rest));g.prepareSet(x.setIndex,s.prefs)
        x.baseKg=g.baseKg;x.kg=g.kg;x.why=g.why
    }
    save();back()
}
fun MainActivity.equipment():Unit=open("Dumbbells & plates"){
    val p=s.prefs
    Link(s.locationName()+" · Manage equipment profiles","Dumbbell"){profiles()}
    Gap(12)
    var fixed by remember {mutableStateOf(p.rack.isNotEmpty())}
    var rack by remember {mutableStateOf(p.rack.entries.joinToString(", "){it.key.fmt()+"x"+it.value})}
    Gap(12)
    var body by remember {mutableStateOf(p.body)}
    var order by remember {mutableStateOf(p.order)}
    var rod by remember {mutableStateOf(p.rod.fmt())}
    var limit by remember {mutableStateOf(p.limit.fmt())}
    val weights=remember {p.plates.map {it[0].fmt()}.toMutableStateList()}
    val counts=remember {p.plates.map {it[1].fmt()}.toMutableStateList()}
    Tick("Use bodyweight alternatives",body){body=it}
    if(body){
        val upcoming=s.plan.indices.firstOrNull {s.pending(it) && s.active?.i!=it}
        if(upcoming!=null){
            var slot by remember {mutableIntStateOf(upcoming)}
            var show by remember {mutableStateOf(false)}
            Link("Preview swaps · day ${s.plan[slot].num}"){show=!show}
            if(show){
                val available=s.plan.indices.filter {s.pending(it) && s.active?.i!=it}
                val options=available.associateBy {s.plan[it].date+" · "+s.plan[it].label}
                Choice("Workout",s.plan[slot].date,options.keys.toList()){slot=options.getValue(it)}
                Note("Exercises without a matching swap stay in the routine.")
            }
            s.swapPreview(slot).forEach {Note(it)}
        }
    }
    Tick("Use a fixed dumbbell rack",fixed){fixed=it}
    if(fixed){
        val parsed=rack.parseRack()
        Note("List kg per dumbbell. For example 2, 4, 6x1, 8 means 6 kg has no matching pair.")
        Input("Available kg",rack,issue=if(parsed==null)"List distinct weights from 0.1 to 100 kg" else null){rack=it}
        Wide("Apply rack",enabled=parsed!=null){
            val available=requireNotNull(parsed)
            s.prefs=p.copy(configured=true,rack=available,limit=maxOf(.25,p.rod,available.keys.max()),body=body,order=false)
            syncGear()
        }
        return@open
    }
    Tick("Minimize plate changes",order){order=it}
    Note("The example kit has four 2 kg and four 3 kg plates. Enter the handle weight including collars. Zero counts only the plates. Enter total plate counts across both dumbbells. Changing to bodyweight mode takes effect on the next new workout.")
    PairRow {
        Column(Modifier.weight(1f)){Input("Handle (kg)",rod,true,issue=rod.amount(0.0,min(25.0,limit.toDoubleOrNull()?:25.0))){rod=it}}
        Column(Modifier.weight(1f)){Input("Max per hand (kg)",limit,true,issue=limit.amount(0.25,100.0)){limit=it}}
    }
    weights.indices.forEach { i->
        Gap(13)
        PairRow{
            Column(Modifier.weight(1f)){Input("Plate (kg)",weights[i],true,issue=if(counts[i]=="0")null else weights[i].amount(.1,50.0)){weights[i]=it}}
            Column(Modifier.weight(1f)){Input("Total quantity",counts[i],true,issue=counts[i].whole(0,80)){counts[i]=it}}
        }
    }
    if(weights.size<10)Link("Add plate size","Plus"){weights+="";counts+="0"}
    Note("Set a count to zero to remove it. Check handle length and rated capacity. Saving recalculates unfinished loads without changing logged sets.")
    val valid=(limit.toDoubleOrNull()?:0.0) in .25..100.0 && (rod.toDoubleOrNull()?:-1.0) in 0.0..min(25.0,limit.toDouble()) &&
        weights.indices.all { (counts[it].toIntOrNull() in 0..80) && (counts[it]=="0" || (weights[it].toDoubleOrNull()?:0.0) in .1..50.0) }
    Wide("Apply setup",enabled=valid){
        val grouped=weights.indices.filter {counts[it].toInt()>0}.groupBy {weights[it].toDouble()}.map { (k,v)->listOf(k,v.sumOf {counts[it].toDouble()}) }
        if(grouped.any {it[1]>80})msg("Check plate quantities.")
        else { s.prefs=p.copy(configured=true,rack=emptyMap(),plates=grouped,rod=rod.toDouble(),limit=limit.toDouble(),body=body,order=order);syncGear() }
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
        if(p.rack.isNotEmpty()){
            Detail("Available",p.rack.getValue(kg).quantity("dumbbell"))
            Link("Edit equipment"){equipment()}
            return@open
        }
        val a=s.active
        a?.log?.lastOrNull {!it.skip && it.e.dumbbell}?.let {previous->
            val changes=p.plateChanges(previous.kg,kg,n)
            Detail("From ${previous.kg.fmt()} kg",if(previous.kg==kg)"Same load" else changes.joinToString(" · ").ifEmpty {"Check previous setup"})
            if(changes.isNotEmpty())Note("Changes per end of each handle in use.")
        }
        a?.partner()?.takeIf {it.e.dumbbell}?.let {partner->
            val used=p.loads(partner.e.gear)[partner.kg]
            Note("Reserved for ${partner.e.name} · "+(used?.mapIndexedNotNull {i,num->
                if(num==0)null else "${num*2*partner.e.gear} × ${p.plates[i][0].fmt()} kg"
            }?.joinToString()?.ifEmpty {"Handles only"}?:"Check load"))
            if(used!=null && counts.indices.any {2*(used[it]*partner.e.gear+counts[it]*n)>p.plates[it][1]})
                Note("Not enough plates to keep both loaded.")
        }
        val side=counts.flatMapIndexed { i,count->List(count){p.plates[i][0]} }.sortedDescending()
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical=18.dp),horizontalArrangement=Arrangement.spacedBy(3.dp),verticalAlignment=Alignment.CenterVertically){
            @Composable fun Plate(k:Double){Box(Modifier.height((40+min(55.0,k*10)).dp).widthIn(min=25.dp).background(LocalPalette.current.chip,soft),contentAlignment=Alignment.Center){Txt(k.fmt(),13)}}
            side.reversed().forEach { Plate(it) }
            Txt(p.rod.fmt()+" kg",13,true,Dark,modifier=Modifier.background(LocalPalette.current.accent).padding(horizontal=13.dp))
            side.forEach { Plate(it) }
        }
        Detail("Each side",if(side.isEmpty())"Handle only" else side.joinToString(" + "){it.fmt()}+" kg")
        Note("Repeat on both ends of ${if(n==1)"one handle" else "each handle"}. Secure both collars.")
    }
    Link("Edit equipment"){equipment()}
}
