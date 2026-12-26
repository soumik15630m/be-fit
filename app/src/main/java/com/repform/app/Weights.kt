package com.repform.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable fun Weights() {
    val c=app
    val s=c.s
    var query by c::weightQuery
    var filter by c::weightFilter
    val recent=remember(c.revision){s.recentLifts()}
    val lifts=exercises.values.filter { e->
        e.gear>0 && e.id !in s.archived && e.matches(query) &&
            when(filter){1->e.id in recent;2->e.id in s.custom;else->true}
    }.sortedBy { recent.keys.indexOf(it.id).takeIf { index->index>=0 }?:Int.MAX_VALUE }
    Input("",query,hint="Find an exercise or muscle"){query=it}
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical=12.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        listOf("All lifts","Logged","Fixed").forEachIndexed { i,label->Chip(label,filter==i){filter=i} }
    }
    if(lifts.isNotEmpty())Link("Bulk edit · ${lifts.size} lifts"){c.bulkEditor(lifts)}
    if(s.undoLoads?.place==s.locationName())Link("Undo bulk weights","Undo2"){
        if(s.undoBulk())c.save() else c.msg("Defaults changed since the bulk edit")
    }
    if(lifts.isEmpty())Link("No matching lifts · show all"){filter=0;query=""}
    else Panel(pad=12) {
        lifts.forEachIndexed { index,e->
            if(index>0)Divider()
            val last=recent[e.id]?.firstOrNull()
            val target=remember(c.revision,e.id){s.nextLift(e.id)}
            val fixed=s.custom[e.id]==target.kg
            Row(Modifier.fillMaxWidth().clickable { c.weightDetails(e) }.padding(vertical=13.dp),verticalAlignment=Alignment.CenterVertically){
                Thumb(e.id);Space(11)
                Column(Modifier.weight(1f)){
                    Txt(e.name,15,true)
                    Txt(last?.let { "Last · "+it.result() }?:"No sets yet",13,color=Sub)
                    Txt((if(fixed)"Fixed" else "Next")+" · "+target.weight(),13,true,theme.accent)
                }
                Round("Plus",36,label="Log ${e.name}"){c.quickLift(e)}
            }
        }
    }
    Note("Tap a lift for its history and default weight. Use + to log sets outside a workout.")
}

@Composable private fun LoadOptions(e:Exercise,selected:Double?,select:(Double)->Unit) {
    val state=app.s
    val last=remember(app.revision,e.id){state.recentLifts()[e.id]?.firstOrNull()?.kg}
    val loads=remember(state.prefs,e.id){ if(e.dumbbell && state.prefs.configured)state.prefs.loads(e.gear).keys else emptySet() }
    if(last==null && loads.isEmpty())return
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(top=8.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        if(last!=null)Chip("Last · ${last.fmt()} kg",selected==last,true){select(last)}
        loads.take(40).forEach {kg->Chip("${kg.fmt()} kg",selected==kg,true){select(kg)}}
    }
}

private fun Prefs.canUse(e:Exercise,kg:Double?) =
    kg!=null && kg in .1..e.limit(this) && (!e.dumbbell || !configured || kg in loads(e.gear))

fun MainActivity.weightDetails(e:Exercise)=open(e.name){
    val state=app.s
    val history=state.history(e.id)
    val recorded=remember(app.revision){state.recentLifts()[e.id].orEmpty()}
    val work=recorded.filter {it.working()}
    val best=if(e.assisted)work.minByOrNull {it.kg} else work.maxByOrNull {it.kg}
    val next=state.nextLift(e.id)
    val fixed=state.custom[e.id]
    var manual by remember { mutableStateOf(fixed!=null) }
    var text by remember { mutableStateOf((fixed?:next.kg).fmt()) }
    Detail("Last working set",work.firstOrNull()?.result()?:"—")
    Detail(if(e.assisted)"Least support" else "Heaviest set",best?.result()?:"—")
    Detail("Progression",if(fixed!=null)"Fixed" else if(e.assisted)"Assistance" else "Automatic")
    val nextDate=state.plan.indices.filter {state.pending(it) && state.scheduledMoves(it).any {m->m.id==e.id}}.minOfOrNull {state.plan[it].date}
    Detail("Target date",if(state.active?.items?.any {it.id==e.id}==true)"In progress" else nextDate?:"Unscheduled")
    if(fixed!=null && fixed!=next.kg)Note("Requested ${fixed.fmt()} kg · current target ${next.kg.fmt()} kg. Check your active equipment.")
    Link("Increment · ${(state.increments[e.id]?:.5).fmt()} kg"){incrementEditor(e)}
    if(e.equipmentName=="Barbell")Link("Bar and plate calculator"){barEditor(next.kg)}
    Detail("Next weight",next.weight())
    Detail("Next target",next.result())
    Note(next.why)
    Link("Review recommendation & progression"){recommendation(e)}
    ExerciseNote(e)
    Gap(12);H("Default weight",size=17);Gap(8)
    Tabs(listOf("Automatic","Fixed"),if(manual)1 else 0,true){manual=it==1}
    val kg=text.toDoubleOrNull()
    val valid=!manual || state.prefs.canUse(e,kg)
    if(manual){
        Gap(12);Input(e.loadUnit,text,true,issue=if(valid)null else "Choose an available weight"){text=it}
        LoadOptions(e,kg){text=it.fmt()}
        if(!valid){
            Txt("Choose an available weight up to ${e.limit(state.prefs).fmt()} kg.",14,color=Red)
            Link("Edit equipment","Dumbbell"){equipment()}
        }
    }else Note("Use the last logged weight and adjust it as you progress.")
    Note("Applies to unfinished sets and all routines that use this exercise. Logged sets stay unchanged.")
    Wide("Save default",icon="Check",enabled=valid){
        state.setDefault(e,if(manual)kg else null)
        save();back()
    }
    Wide("Log sets outside a workout","Plus",false){quickLift(e)}
    Gap(12);H("Set history",size=17)
    val live=state.active?.logged()?.filter {it.id==e.id}.orEmpty()
    if(live.isNotEmpty())Detail("In progress",live.joinToString(" · "){it.result()})
    if(history.isEmpty() && live.isEmpty())Link("Log first set","Plus"){quickLift(e)}
    history.asReversed().forEach { (a,sets)->
        Gap(12);Divider();Gap(10)
        Flex {
            Txt(a.date.date("d MMM yyyy"),14,true)
            Txt(a.label(state),13,color=Sub)
        }
        sets.forEachIndexed { i,x->Detail("Set ${i+1}",x.result(),true) }
    }
}

fun MainActivity.setWeight(x:Item)=open(x.e.name){
    val e=x.e
    var text by remember { mutableStateOf(x.kg.fmt()) }
    var pin by remember { mutableStateOf(false) }
    var once by remember {mutableStateOf(false)}
    val kg=text.toDoubleOrNull()
    Input(e.loadUnit,text,true,issue=if(!pin && kg==0.0 || s.prefs.canUse(e,kg))null else "Choose an available weight"){text=it}
    LoadOptions(e,kg){text=it.fmt()}
    Gap(10);Tick("Make this the default for every routine",pin){pin=it}
    if(!pin)Tick("Use for this set only",once){once=it}
    val valid=(!pin && kg==0.0) || s.prefs.canUse(e,kg)
    if(!valid)Note("Choose an available weight within your ${e.limit(s.prefs).fmt()} kg limit. Zero is available for unloaded practice.")
    else if(!pin && once)Note("The next set returns to the original target.")
    else Note("This changes the current and remaining sets. Tap Log set after each set you complete.")
    Wide("Apply weight","Check",enabled=valid){
        x.restoreKg=if(once && !pin)x.restoreKg?:x.kg else null
        if(pin)s.setDefault(e,kg) else x.kg=requireNotNull(kg)
        save();back()
    }
    Link("Weight history & defaults","History"){weightDetails(e)}
}

fun MainActivity.quickLift(e:Exercise)=open(e.name){
    val target=remember { s.guide(e.id) }
    var date by remember {mutableStateOf(today())}
    var text by remember {mutableStateOf(target.kg.fmt())}
    var sets by remember {mutableStateOf("1")}
    var reps by remember {mutableStateOf(target.value.toString())}
    var rir by remember {mutableIntStateOf(-1)}
    var distance by remember {mutableStateOf("")}
    val kg=text.toDoubleOrNull()
    DateBox(date,max=today()){date=it};Gap(12)
    if(e.gear>0){
        Input(e.loadUnit,text,true,next=true,issue=text.amount(0.0,100.0)){text=it}
        LoadOptions(e,kg){text=it.fmt()}
        Gap(12)
    }
    PairRow {
        Column(Modifier.weight(1f)){Input("Sets",sets,true,next=true,issue=sets.whole(1,20)){sets=it}}
        Column(Modifier.weight(1f)){Input((if(e.sec)"Seconds" else "Reps")+if(e.side)" per side" else "",reps,true,issue=reps.whole(1,e.maxValue)){reps=it}}
    }
    if(!e.sec){
        Gap(12)
        Effort(rir){rir=it}
    }
    Input("Metres per set · optional",distance,true,issue=distance.amount(0.0,999999.0,true)){distance=it}
    val valid=kg!=null && kg in 0.0..100.0 && sets.toIntOrNull() in 1..20 && reps.toIntOrNull() in 1..e.maxValue &&
        (distance.ifEmpty {"0"}.toDoubleOrNull()?:-1.0) in 0.0..999999.0
    if(!valid)Note("Use 0–100 kg, 1–20 sets and a count from 1 to ${e.maxValue}.")
    else Note("Logs $sets × $reps ${if(e.sec)"sec" else "reps"} at ${e.loadLabel(kg!!)}. Your workout plan stays on the same day.")
    Wide("Log sets","Check",enabled=valid){
        s.logLift(e,date,requireNotNull(kg),reps.toInt(),sets.toInt(),rir,distance.ifEmpty {"0"}.toDouble())
        val alert=s.recordAlert(s.quickLogs.last().log.first())
        save();back();msg(alert?:"Sets logged · ${e.name}")
    }
}
