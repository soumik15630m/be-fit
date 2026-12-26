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

@Composable fun Floating(icon:String,text:String,onClick:()->Unit){
    Row(Modifier.padding(top=5.dp).clip(CircleShape).background(theme.accent).clickable(onClick=onClick).padding(20.dp,12.dp),verticalAlignment=Alignment.CenterVertically){
        Icon(icon,19,Dark);Space(8);Txt(text,14,true,Dark)
    }
}
internal fun Item.restPreview()=listOfNotNull(e.name,e.equipmentName,weight().takeIf {e.gear>0}).joinToString(" · ")
internal fun Int.setCountLabel()=if(this==1)"1 set" else "$this sets"

@Composable fun MiniPlayer(){
    val c=app
    c.tick
    val s=c.s
    val a=s.active
    val time=s.timer?.let{"${it.kind} ${it.display()}"}.orEmpty()
    if(a!=null)Floating("Play","Resume ${a.label(s)} · ${a.logged().size}/${a.total().setCountLabel()} $time"){c.resumeWorkout()}
    else Floating("Timer",time){c.tools()}
}
@Composable fun TimerView(t:Timer){
    val c=app
    c.tick
    val rest=t.kind=="Rest"
    Column(Modifier.fillMaxWidth().background(theme.accent.copy(.09f),shape).padding(7.dp)){
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
            Ring((if(t.kind=="Stopwatch")t.seconds()%60/60 else t.seconds()/max(1.0,t.initial)).toFloat(),23)
            Txt(t.kind+if(t.side==0)"" else " · Side ${t.side}",13,modifier=Modifier.widthIn(max=67.dp))
            Txt(t.display(),17,true,theme.accent,Modifier.weight(1f))
            Round(if(t.paused)"Play" else "Pause",32,label=if(t.paused)"Resume ${t.kind}" else "Pause ${t.kind}"){t.toggle();c.save()}
            if(rest)Chip("+15s",small=true){ t.left+=15;t.initial+=15;c.save() }
            Chip(if(rest)"Skip" else "Stop",small=true){ c.s.timer=null;c.s.active?.second=false;c.save() }
        }
        if(rest){
            Flex {
                Link("−15s"){t.left=max(0.0,t.left-15);c.save()}
                Link("Restart"){c.s.timer=Timer("Rest",t.initial);c.save()}
            }
            c.s.active?.takeIf {it.next()>=0}?.item?.let {next->
                Txt("Next · ${next.restPreview()}",13,true)
            }
        }
        if(t.kind=="Hold"){
            val elapsed=(t.initial-t.seconds()).toInt()
            if(elapsed>0)Link("Use $elapsed seconds"){
                c.s.active?.item?.value=elapsed.coerceIn(1,3600)
                c.s.timer=null;c.save()
            }
        }
    };Gap(10)
}
fun MainActivity.tools()=open("Timers"){
    val t=app.s.timer
    if(t==null){
        PairRow {
            Btn("Stopwatch",Modifier.weight(1f),"Timer",false){s.timer=Timer("Stopwatch",0.0);save()}
            Btn("Rest timer",Modifier.weight(1f),"TimerReset",false){s.timer=Timer("Rest",s.prefs.rest.takeIf{it>0}?.toDouble()?:60.0);save()}
        }
        Gap(10)
        var sec by remember { mutableStateOf("60") }
        Input("Countdown in seconds",sec,true,issue=sec.whole(1,7200)){sec=it}
        Wide("Start countdown",enabled=sec.toIntOrNull() in 1..7200){ s.timer=Timer("Countdown",sec.toDouble());save() }
    }else TimerView(t)
    RestOptions()
    Entry("Settings","Rest, tempo & cues",first=true){settings()}
}
@Composable fun Stepper(label:String,value:String,modifier:Modifier,onStep:(Int)->Unit){
    Column(modifier.background(theme.chip,shape).padding(6.dp),horizontalAlignment=Alignment.CenterHorizontally){
        Txt(label,14,color=Sub);Gap(6)
        Flex {RepeatKey(-1,onStep);Txt(value,16,true);RepeatKey(1,onStep)}
    }
}
@Composable fun Player(){
    val c=app
    val s=c.s
    val a=s.active?:return
    val x=a.item
    val e=x.e
    Row(Modifier.fillMaxWidth().padding(vertical=10.dp),horizontalArrangement=Arrangement.spacedBy(7.dp),verticalAlignment=Alignment.CenterVertically){
        Round("Pause",32,label="Pause workout"){c.pause()}
        Column(Modifier.weight(1f)){Txt(a.label(s),15,true);Txt("${a.logged().size} / ${a.total().setCountLabel()}",13,color=Sub)}
        Elapsed(a)
        if(LocalConfiguration.current.screenWidthDp>355)Round(if(c.fullscreen)"Minimize" else "Maximize",32){c.fullscreen=!c.fullscreen}
        Round("Timer",32,label="Open timers"){c.tools()};Round("ListChecks",32,label="Choose exercise"){c.queue(a)}
    }
    Bar(a.logged().size,a.total())
    Flex {
        Link(if(s.compactLog)"Guided player" else "Set table","ListChecks"){s.compactLog=!s.compactLog;c.save()}
        Link("Exercises","Plus"){c.manageLineup(a)}
    }
    if(a.log.any {it.skip})Txt("${a.log.count {it.skip}} skipped",13,color=Sub)
    a.log.lastOrNull()?.takeIf { !it.skip && !it.warmup && it.kg>.1 && it.e.gear>0 && !it.e.assisted }?.let {last->
        Txt("Last · ${last.e.name} · ${last.result()}",13,color=Sub)
        Link(a.nextDrop()?.let {"Next drop · "+it.label()}?:"Log a drop set","Plus"){c.dropSet(a,last)}
    }
    if(a.next()<0){
        Link("Another set · ${e.name}","Plus"){c.extraSet(a,x)}
        Panel("Lineup complete"){
            Note("Review your sets and log your walk separately. Skipped sets are excluded from your totals.")
            Summary(a);Wide("Finish workout","Check"){c.finishWorkout()}
            PairRow {Btn("Undo last set",primary=false,modifier=Modifier.weight(1f)){c.undo()};Btn("Notes",primary=false,modifier=Modifier.weight(1f)){c.notes(a)}}
        }
        return
    }
    Flex(Modifier.daySwipe { dir->
        if(s.timer==null){
            var i=a.pos+dir
            while(i in a.items.indices && a.sets(a.items[i]).size>=a.items[i].sets)i+=dir
            if(i in a.items.indices)c.jump(a,i)
        }
    }){
        Column(Modifier.weight(1f)){Txt("Exercise ${a.pos+1} of ${a.items.size}",14,color=Sub);Gap(4);H(e.name)}
        Round("Repeat2",label="Substitute ${e.name}"){
            if(a.log.any {it.slot==x.slot})c.msg("Undo sets for this move before substituting.")
            else c.open("Substitute exercise"){Note("Choose a comfortable exercise training similar muscles. This changes the current session only.");Library(true)}
        }
    }
    a.partner()?.let {Txt("Superset · "+it.e.name,14,true,theme.accent)}
    x.goal()?.let {Note("Set target · "+it.label())}
    Link("Extra warm-up","Plus"){c.warmSet(a)}
    if(s.compactLog){
        Tick("Keep keypad open between sets",s.keepKeypad){s.keepKeypad=it;c.save()}
        SetTable(a)
        return
    }
    Gap(8);Scene(e,compact=true)
    ExerciseNote(e)
    var show by remember(e.id){mutableStateOf(false)}
    Txt((if(show)"▾ " else "▸ ")+"Form & breathing",14,modifier=Modifier.fillMaxWidth().clickable {show=!show})
    if(show)Cues(e)
    Gap(10)
    Panel(pad=14){
        s.timer?.let { TimerView(it) }
        Flex {H("Set ${a.sets(x).size+1} of ${x.sets}");Round("NotebookPen",label="Notes for ${e.name}"){c.notes(a)}}
        Txt("${x.sets} × ${x.range()} · ${x.weight()}",14,color=Sub)
        val previous=s.history(x.id).lastOrNull()?.second.orEmpty().filter {it.working()}
        val recorded=a.sets(x)
        val last=previous.getOrNull(recorded.size)?:previous.lastOrNull()
        if(last!=null)Txt("Last time · ${last.result()}"+last.effort(),13,color=Sub)
        if(e.gear>0 && recorded.isNotEmpty())Txt("Today · "+recorded.joinToString("  ·  "){it.result()},13,color=theme.accent)
        Gap(8)
        PairRow {
            Stepper((if(e.sec)"Seconds" else "Reps")+if(e.side)" per side" else "",x.value.toString(),Modifier.weight(1f)){
                x.value=(x.value+it*if(e.sec)5 else 1).coerceIn(1,if(e.sec)3600 else 300);c.save()
            }
            if(e.gear>0)Stepper(if(e.gear==2)"Per hand" else "Load",x.kg.fmt()+" kg",Modifier.weight(1f)){ dir->
                if(e.dumbbell && s.prefs.configured){
                    val loads=listOf(0.0)+s.prefs.loads(e.gear).keys
                    val next=if(dir>0)loads.firstOrNull {it>x.kg} else loads.lastOrNull {it<x.kg}
                    if(next==null)c.msg("No other balanced load available") else x.kg=next
                }else x.kg=(round((x.kg+dir*(s.increments[e.id]?:.5))*1000)/1000).coerceIn(0.0,e.limit(s.prefs))
                c.save()
            }
        }
        Gap(8)
        if(e.gear>0)Flex {
            Link("Set weight","Pencil"){c.setWeight(x)}
            if(e.dumbbell)Link("Plate setup","Dumbbell"){c.plates(e.gear,x.kg)}
        }
        if(e.sec&&s.timer==null)Btn(if(a.second)"Time second side" else if(e.side)"Start first side" else "Start timer",icon="Timer",primary=false){
            s.timer=Timer("Hold",x.value.toDouble(),if(!e.side)0 else if(a.second)2 else 1);c.save()
        }
        if(e.side)Note("Complete both sides before logging one set.")
        SetExtras(x)
        if(!e.sec){
            Effort(a.rir){a.rir=it;c.save()}
        }
        Tick("Warm-up set",x.warmup){x.warmup=it;c.save()}
        Gap(7)
        val rest=s.timer?.kind=="Rest"
        Btn(if(rest)"Log next set early" else "Log set",icon="Check"){
            if(rest||s.timer?.kind=="Hold"||a.second)c.open(if(rest)"Already finished the next set?" else "Log this set?"){
                Note(if(rest)"Your rest clock is still running. Only log a set you have completed." else "Confirm you have finished the hold on all required sides. Stop the timer to edit the actual duration first.")
                Wide("Log completed set","Check"){c.record()};Wide(if(rest)"Keep resting" else "Cancel",primary=false){c.back()}
            }else c.record()
        }
        Flex {
            Link("Undo","Undo2",Sub){c.undo()}
            Link("Skip set",color=Sub){c.record(true)}
            Link("Finish",color=Sub){c.reviewRemaining(a)}
        }
        if(!s.prefs.quiet)Txt(x.why,14,color=Sub)
        Link(if(a.tempo)"Tempo cues on" else "Tempo cues off",if(a.tempo)"Volume2" else "VolumeX"){a.tempo=!a.tempo;c.save()}
    }
}
@Composable fun Elapsed(a:Session){
    app.tick
    Txt(clock(a.elapsed()),15,true)
}

@Composable fun ExerciseNote(e:Exercise){
    val c=app
    val note=c.s.cues[e.id].orEmpty()
    val location=c.s.locationName()
    val setupKey="$location/${e.id}"
    val fields=listOf("Seat","Pin","Bench angle","Handle")
    val previous=c.s.machineSetup[setupKey]?:List(4){""}
    Link(if(note.isEmpty())"Add exercise note" else "Edit exercise note","NotebookPen"){
        c.open(e.name){
            var draft by remember { mutableStateOf(note) }
            val settings=remember {previous.toMutableStateList()}
            H("$location setup",size=16)
            fields.forEachIndexed {i,label->Input(label,settings[i]){settings[i]=it}}
            var rest by remember {mutableStateOf(c.s.exerciseRest[e.id]?.toString().orEmpty())}
            Input("Default rest in seconds",rest,true,hint="Global · ${c.s.prefs.rest}",issue=rest.whole(0,900,true)){rest=it}
            Note("Applies across routines. A routine-specific rest overrides this value.")
            Input("Setup & technique · shown every workout",draft,hint="Bench angle, grip, stance…",multi=true){draft=it}
            var journal by remember {mutableStateOf("")}
            Input("Dated exercise note",journal,multi=true){journal=it}
            Wide("Save exercise settings","Check",enabled=rest.isBlank() || rest.toIntOrNull() in 0..900){
                if(rest.isBlank())c.s.exerciseRest.remove(e.id) else c.s.exerciseRest[e.id]=rest.toInt()
                if(settings.all {it.isBlank()})c.s.machineSetup.remove(setupKey) else c.s.machineSetup[setupKey]=settings.toList()
                c.s.saveCue(e.id,draft,journal)
                c.save();c.back()
            }
            c.s.noteHistory[e.id].orEmpty().asReversed().forEach {Note(it)}
        }
    }
    if(note.isNotEmpty())Txt(note,14,color=theme.accent)
    if(previous.any {it.isNotBlank()})Txt(location+" · "+fields.indices.filter {previous[it].isNotBlank()}.joinToString {fields[it]+" "+previous[it]},13,color=Sub)
}

private fun MainActivity.dropSet(a:Session,last:Item)=open("Drop set · "+last.e.name){
    val e=last.e
    val drop=a.nextDrop()
    val lighter=drop?.kg?.takeIf {it<last.kg}?:if(e.dumbbell && s.prefs.configured)s.prefs.loads(e.gear).keys.lastOrNull {it<last.kg}
        else min(e.limit(s.prefs),round(last.kg*80)/100)
    var load by remember {mutableStateOf(lighter?.fmt().orEmpty())}
    var amount by remember {mutableStateOf((drop?.count?:last.value).toString())}
    var left by remember {mutableIntStateOf(last.rir)}
    Note("After ${last.result()}. Log the lighter set you completed. Your next working weight stays the same.")
    Input(e.loadUnit,load,true,issue=if((load.toDoubleOrNull()?:0.0)>=last.kg)"Below ${last.kg.fmt()} kg" else load.amount(.1,100.0)){load=it};Gap(10)
    Input((if(e.sec)"Seconds" else "Reps")+if(e.side)" per side" else "",amount,true,issue=amount.whole(1,e.maxValue)){amount=it}
    Gap(10)
    Effort(left){left=it}
    val kg=load.toDoubleOrNull()
    val valid=kg!=null && kg>=.1 && kg<last.kg && amount.toIntOrNull() in 1..e.maxValue
    if(!valid)Note("Enter a lower positive load and a count from 1 to ${e.maxValue}.")
    Wide("Log drop set","Check",enabled=valid){
        a.addDrop(requireNotNull(kg),amount.toInt(),left)
        val rest=s.restFor(last)
        if(a.next()>=0 && rest>0 && !last.pair)s.timer=Timer("Rest",rest.toDouble())
        save();back()
    }
}
