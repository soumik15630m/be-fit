package com.repform.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

const val FREE_WORKOUT=-2
fun Session.label(s:Store)=title?.takeIf {it.isNotBlank()}?:s.plan.getOrNull(i)?.let {
    it.label+" · Day "+it.num
}?:if(i==-1)item.e.name else "Free workout"

fun Session.moves()=items.map {Move(it.id,it.sets,it.lo,it.hi,it.rest,it.pair)}

fun Store.beginFree(name:String,moves:List<Move>,source:Session?=null){
    require(active==null && name.length<=100 && validRoutine(moves))
    val list=moves.mapIndexed {index,m->
        guide(m.id,index,m).apply {
            pair=m.pair
            source?.sets(source.items[index])?.firstOrNull {it.working()}?.let {kg=it.kg;value=it.value}
        }
    }
    active=Session(FREE_WORKOUT,list.toMutableList(),title=name)
    timer=null
}

fun MainActivity.freeWorkout(name:String="Free workout",moves:List<Move>?=null,source:Session?=null){
    if(s.active!=null){
        open("Workout in progress"){
            Note("Finish or discard the current workout before starting another.")
            Wide("Resume","Play"){resumeWorkout()}
        }
        return
    }
    fun begin(selected:List<Move>){
        fun startNow(){s.beginFree(name,selected,source);resumeWorkout()}
        if(s.timer!=null)open("Stop the current timer?"){
            Wide("Stop timer and begin"){startNow()}
            Wide("Cancel",primary=false){back()}
        }else startNow()
    }
    if(moves==null)chooseExercises(emptyList()){begin(it)} else begin(moves)
}

fun MainActivity.repeatWorkout(a:Session)=open("Repeat workout"){
    Note("Starts an extra session without completing a scheduled day.")
    if(validRoutine(a.moves())){
        Wide("Use latest suggestions"){freeWorkout(a.label(s),a.moves())}
        Wide("Use first working weights",primary=false){freeWorkout(a.label(s),a.moves(),a)}
    }else Note("Replace duplicate exercises before repeating.")
}

internal fun MainActivity.chooseExercises(existing:List<Item>,accept:(List<Move>)->Unit){
    val selected=mutableStateListOf<String>()
    open("Choose exercises"){
        var query by remember {mutableStateOf("")}
        Input("",query,hint="Search exercises or equipment"){query=it}
        Flex {
            Link("New exercise","Plus"){
                customExercise {if(existing.size+selected.size<12)selected+=it.id}
            }
            Chip("Add ${selected.size}",selected.isNotEmpty()){
                if(selected.isEmpty())msg("Choose at least one exercise") else {
                    back();accept(selected.map {exercises.getValue(it).move()})
                }
            }
        }
        val state=app.s
        val options=exercises.values.filter {e->e.matches(query) && e.id !in state.archived && existing.none {it.id==e.id}}
            .sortedBy {it.id !in state.favorites}
        for(e in options)Tick(e.name,e.id in selected){on->
            if(!on)selected.remove(e.id)
            else if(existing.size+selected.size<12)selected+=e.id else msg("Exercise limit reached")
        }
    }
}

fun MainActivity.saveAsRoutine(a:Session)=open("Save as routine"){
    var name by remember {mutableStateOf(a.label(s))}
    Input("Routine name",name){name=it}
    val key=name.trim()
    val moves=a.moves()
    if(a.i>=0 && validRoutine(moves)){
        val plan=s.plan[a.i]
        val template=plan.named
        Note("Your logged sets belong to this session. Close to keep changes here only, update the recurring template, or save a new one below.")
        Link("Update "+plan.label+" template"){open("Update recurring routine?"){
            Note("Unstarted days using this template will change. Custom day overrides and completed workouts stay intact.")
            Wide("Update template"){
                if(template!=null)s.savedRoutines[template]=moves else s.saveRoutine(plan.type,null,moves)
                save();back();back()
            }
            Link("Keep this workout only"){back();back()}
        }}
    }
    if(!validRoutine(moves))Note("Remove duplicate exercises before saving a routine.")
    if(key in s.savedRoutines)Note("Choose a different name to keep both routines.")
    Wide("Save routine","Check",enabled=key.isNotBlank() && key !in s.savedRoutines && validRoutine(moves)){
        s.savedRoutines[key]=moves;save();back();msg("Routine saved")
    }
}

fun MainActivity.savedList()=open("My routines"){
    val state=app.s
    Link("Create a routine","Plus"){editNamed(null)}
    Link("Flexible rotation","CalendarRange"){rotationEditor()}
    var archived by remember {mutableStateOf(false)}
    var folder by remember {mutableStateOf("")}
    Tick("Show archived routines",archived){archived=it}
    Choice("Folder",folder.ifEmpty {"All folders"},listOf("All folders")+state.folders.values.distinct().sorted()){folder=if(it=="All folders")"" else it}
    if(state.savedRoutines.isEmpty())Note("Start from scratch or save any workout from its lineup or history.")
    for(name in state.visibleNames(archived).filter {folder.isEmpty() || state.folders[it]==folder}){
        val moves=state.savedRoutines.getValue(name)
        val pinned=name in state.pinnedRoutines
        Entry("ListChecks",if(pinned)"★ $name" else name,listOfNotNull(state.folders[name],moves.size.quantity("exercise"),moves.sumOf {it.sets}.quantity("set")).joinToString(" · ")){
        open(name){
            moves.forEach { Detail(it.exercise.name,"${it.sets} × ${it.lo}–${it.hi}") }
            Wide("Start workout","Play"){freeWorkout(name,moves)}
            Wide("Edit routine","Pencil",false){editNamed(name)}
            Link("Duplicate","Plus"){editNamed(name,true)}
            Link("Organize","Settings"){organizeRoutine(name)}
        }
        }
    }
}

fun Session.moveItem(index:Int,to:Int){
    require(index in items.indices && to in items.indices)
    val current=item
    val pairs=items.zipWithNext().filter {it.first.pair}.associate {it.first.slot to it.second.slot}
    items.add(to,items.removeAt(index))
    items.forEachIndexed {i,x->x.pair=x.slot in pairs && pairs[x.slot]==items.getOrNull(i+1)?.slot}
    pos=items.indexOfFirst { it===current }
}

fun MainActivity.manageLineup(a:Session)=open("Manage exercises"){
    val state=app.s
    if(a.items.size<12)Link("Add exercises","Plus"){
        chooseExercises(a.items){moves->
            for(m in moves){
                val slot=(0..11).first {n->a.items.none {it.slot==n}}
                a.items+=state.guide(m.id,slot,m)
            }
            if(a.sets(a.item).size>=a.item.sets)a.pos=a.next()
            save();back()
        }
    }
    a.items.forEachIndexed { i,x->
        val done=a.sets(x).size
        Divider();Gap(10)
        Txt(x.e.name,16,true)
        Flex {
            Link(if(done<x.sets)"Go to set" else "Complete"){jump(a,i)}
            if(i>0)Link("Up"){a.moveItem(i,i-1);save()}
            if(i<a.items.lastIndex)Link("Down"){a.moveItem(i,i+1);save()}
            if(done==0 && a.items.size>1)Link("Remove",color=Red){
                val selected=a.item
                if(i>0)a.items[i-1].pair=false
                a.items.removeAt(i)
                a.pos=a.items.indexOfFirst {it===selected}.takeIf {it>=0}?:a.next().coerceAtLeast(0)
                if(selected===x){state.timer=null;a.second=false}
                save()
            }
        }
        Flex {
            Txt("$done / ${x.sets} sets",14,color=Sub)
            if(x.sets>maxOf(done,1))Link("− Set"){
                x.sets--
                if(a.sets(a.item).size>=a.item.sets && a.next()>=0)a.pos=a.next()
                save()
            }
            if(x.sets<20)Link("+ Set"){extraSet(a,x)}
        }
    }
    Wide("Back to workout","Check"){back()}
}

fun MainActivity.extraSet(a:Session,x:Item){
    if(x.sets>=20)return msg("Up to 20 sets")
    val complete=a.next()<0
    x.sets++
    if(complete)a.pos=a.items.indexOfFirst {it===x}
    save()
}

@Composable fun SetTable(a:Session){
    val c=app
    val x=a.item
    val e=x.e
    val history=c.s.history(x.id).lastOrNull()?.second.orEmpty().filter {it.working()}
    val logged=a.sets(x)
    val last=logged.lastOrNull {it.working()}
    val previous=history.getOrNull(logged.size)?:history.lastOrNull()
    ExerciseNote(e)
    Panel(pad=12){
        c.s.timer?.let {TimerView(it)}
        FieldLabel("Set · Previous · Today")
        logged.forEachIndexed {i,set->
            Row(Modifier.fillMaxWidth().clickable {c.editSet(a,a.log.indexOfFirst {it===set})}.padding(vertical=10.dp),
                verticalAlignment=Alignment.CenterVertically){
                Txt((i+1).pad(),13,true);Space(12)
                Txt(history.getOrNull(i)?.result()?:"—",13,color=Sub,modifier=Modifier.weight(1f))
                Txt(set.result()+set.effort(),13,true,theme.accent,Modifier.weight(1f))
                Icon("Pencil",16)
            }
            Divider()
        }
        Gap(12)
        Txt("Set ${logged.size+1} of ${x.sets} · ${x.range()}",15,true)
        key(x.slot,logged.size,x.kg,x.value){
            var kg by remember {mutableStateOf(x.kg.fmt())}
            var amount by remember {mutableStateOf(x.value.toString())}
            val load=kg.toDoubleOrNull()
            val count=amount.toIntOrNull()
            val valid=load!=null && load in 0.0..100.0 && count in 1..e.maxValue
            Gap(10)
            PairRow {
                if(e.gear>0)Column(Modifier.weight(1f)){Input(e.loadUnit,kg,true){kg=it}}
                Column(Modifier.weight(1f)){Input(if(e.sec)"Seconds" else "Reps",amount,true){amount=it}}
            }
            Flex {
                if(previous!=null)Link("Last time · ${previous.value}"+if(e.gear>0)" × ${previous.kg.fmt()}" else ""){
                    kg=previous.kg.fmt();amount=previous.value.toString()
                }
                if(last!=null)Link("Copy last set"){kg=last.kg.fmt();amount=last.value.toString()}
            }
            if(!e.sec){FieldLabel("Reps in reserve · optional");Effort(a.rir){a.rir=it;c.save()}}
            Tick("Warm-up set",x.warmup){x.warmup=it;c.save()}
            if(!valid)Note("Enter 0–100 kg and 1–${e.maxValue} counts.")
            Wide("Log set ${logged.size+1}","Check",enabled=valid){
                x.kg=requireNotNull(load);x.value=requireNotNull(count);c.record()
            }
        }
        Flex {
            Link("Undo","Undo2"){c.undo()}
            Link("Skip"){c.record(true)}
            Link("+ Set"){c.extraSet(a,x)}
            Link("Finish"){c.reviewRemaining(a)}
        }
    }
}

fun MainActivity.reviewRemaining(a:Session)=open("Finish early?"){
    a.items.filter {a.sets(it).size<it.sets}.forEach {Detail(it.e.name,"${it.sets-a.sets(it).size} left")}
    Note("Saved sets stay in history. This finishes the workout with the remaining sets unlogged.")
    Wide("Keep training","Play"){back()}
    Wide("Save partial workout",primary=false){finishWorkout()}
}
