package com.repform.app

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

internal fun Store.locationName()=profileName.ifBlank {if(atGym)"Gym" else "Home"}
internal fun Store.restFor(x:Item)=x.goal()?.rest?:x.rest?:exerciseRest[x.id]?:prefs.rest
internal fun Store.saveCue(id:String,draft:String,journal:String){
    val text=draft.trim()
    val entries=noteHistory.getOrPut(id){mutableListOf()}
    if(cues[id].orEmpty()!=text){
        cues[id]?.let {if(entries.none {line->line.endsWith(" · Cue · $it")})entries.add("${today()} · Previous cue · $it")}
        if(text.isBlank())cues.remove(id) else {cues[id]=text;entries.add("${today()} · Cue · $text")}
    }
    if(journal.isNotBlank())entries.add("${today()} · "+journal.trim())
}
internal fun Session.workingVolume()=log.filter {it.working() && !it.e.sec && !it.e.assisted}.sumOf {it.kg*it.value*it.e.gear*(if(it.e.side)2 else 1)}
internal fun Session.classification()=when {
    practice->"Practice"
    i==-1->"Quick log"
    outcome=="Partial"->"Partial"
    outcome=="Early"->"Early finish"
    i==FREE_WORKOUT->"Free workout"
    log.any {it.skip}->"With skips"
    else->"Planned"
}
internal fun effortLabels(mode:String)=if(mode=="RPE")listOf("—","10","9","8","7","≤6") else listOf("—","0","1","2","3","4+")
internal fun MainActivity.effortSettings()=open("Effort scale"){
    Note("RIR counts reps left in reserve. RPE rates perceived effort out of 10. For example, 2 reps left is about RPE 8. RPE 10 means no reps left. History uses reps in reserve for both scales.")
    val modes=listOf("RIR","RPE","Off")
    Tabs(modes,modes.indexOf(s.prefs.effortMode)){
        s.prefs.effortMode=modes[it]
        if(it==2)s.active?.rir=-1
        save();back()
    }
}
@Composable internal fun historyResults(s:Store,query:String):List<Session>{
    var show by remember {mutableStateOf(false)}
    var type by remember {mutableStateOf("Any")}
    var location by remember {mutableStateOf("Any")}
    var dates by remember {mutableStateOf(false)}
    var start by remember {mutableStateOf(today().add(-29))}
    var end by remember {mutableStateOf(today())}
    var records by remember {mutableStateOf(false)}
    Link(if(show)"Hide filters" else "Dates, location and type","SlidersHorizontal"){show=!show}
    if(show){
        Choice("Location",location,listOf("Any","Home","Gym","Unknown")){location=it}
        Choice("Workout type",type,listOf("Any","Planned","Practice","Partial","Early finish","Quick log","Free workout","With skips")){type=it}
        Tick("Personal records only",records){records=it}
        Tick("Filter date range",dates){dates=it}
        if(dates){
            DateBox(start,"From",max=end){start=it}
            DateBox(end,"To",min=start){end=it}
        }
        Link("Clear filters"){type="Any";location="Any";records=false;dates=false}
    }
    val hits=if(records)s.records().map {it.session.start}.toSet() else emptySet()
    return s.trainingLog().filter {a->
        (location=="Any" || location==(a.location?:"Unknown")) &&
        (type=="Any" || a.classification()==type) && (!dates || a.date in start..end) &&
        (!records || a.start in hits) && a.matches(s,query)
    }
}

@Composable internal fun RepeatKey(direction:Int,onStep:(Int)->Unit){
    val step by rememberUpdatedState(onStep)
    val label=if(direction>0)"Increase" else "Decrease"
    Box(Modifier.size(44.dp).semantics {
        contentDescription=label
        role=Role.Button
        onClick {step(direction);true}
    }.pointerInput(direction){
        detectTapGestures(onPress={
            coroutineScope {
                val action=launch {
                    delay(400)
                    while(isActive){step(direction);delay(140)}
                }
                val released=tryAwaitRelease()
                action.cancel()
                if(released)step(direction)
            }
        })
    },contentAlignment=Alignment.Center){Icon(if(direction>0)"Plus" else "Minus",18)}
}

@Composable internal fun CompactDock(a:Session){
    val c=app
    val x=a.item
    val e=x.e
    val done=a.sets(x)
    val past=c.s.history(e.id).lastOrNull()?.second.orEmpty().filter {it.working()}
    val prior=past.getOrNull(done.size)?:past.lastOrNull()
    val last=done.lastOrNull {it.working()}
    val mode=c.s.prefs.effortMode
    key(x.id,x.slot,done.size,x.kg,x.value){
        var load by remember {mutableStateOf(x.kg.fmt())}
        var amount by remember {mutableStateOf(x.value.toString())}
        val kg=load.toDoubleOrNull()
        val reps=amount.toIntOrNull()
        val valid=kg!=null && kg in 0.0..100.0 && reps in 1..e.maxValue
        fun fill(item:Item){load=item.kg.fmt();amount=item.value.toString()}
        Column(Modifier.fillMaxWidth().background(theme.panel).padding(10.dp)){
            Flex {
                Txt("Set ${done.size+1}/${x.sets}",14,true)
                if(last!=null)Link("Copy last"){fill(last)}
                if(prior!=null)Link("Fill remaining"){
                    fill(prior);x.value=prior.value;x.kg=prior.kg;c.save()
                }
                Link(if(mode=="Off")"Effort off" else mode){c.effortSettings()}
            }
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
                Column(Modifier.weight(1.1f).clickable {prior?.let {fill(it)}}){
                    Txt("Prior",12,color=Sub)
                    Txt(prior?.let {if(e.gear>0)"${it.kg.fmt()} × ${it.value}" else it.result()}?:"—",13,true)
                }
                if(e.gear>0)Column(Modifier.weight(1.15f)){Input(if(e.gear==2)"kg/hand" else "kg",load,true,next=true,focusOnLoad=c.s.keepKeypad,issue=load.amount(0.0,100.0)){load=it}}
                Column(Modifier.weight(1f)){Input(if(e.sec)"Sec" else "Reps",amount,true,focusOnLoad=c.s.keepKeypad && e.gear==0,issue=amount.whole(1,e.maxValue)){amount=it}}
                if(mode!="Off" && !e.sec)Column(Modifier.weight(.9f)){
                    val labels=effortLabels(mode)
                    Choice(mode,labels[a.rir+1],labels){a.rir=labels.indexOf(it)-1;c.save()}
                }
                Box(Modifier.size(48.dp).background(if(valid)theme.accent else theme.chip,soft)
                    .semantics {contentDescription="Log completed set"}.clickable(enabled=valid){
                        fun log(){x.kg=requireNotNull(kg);x.value=requireNotNull(reps);c.record()}
                        if(c.s.timer!=null || c.s.hold!=null)c.open("Log while timer is running?"){
                            Wide("Log completed set","Check"){log()}
                            Wide("Cancel",primary=false){c.back()}
                        } else log()
                    },contentAlignment=Alignment.Center){Icon("Check",24,if(valid)Dark else Sub)}
            }
            if(!valid)Txt("Enter 0–100 kg and 1–${e.maxValue} counts.",13,color=Red)
        }
    }
}
