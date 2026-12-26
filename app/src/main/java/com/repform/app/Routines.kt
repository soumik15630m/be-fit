package com.repform.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput

import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

fun MainActivity.routineList()=open("Edit routines"){
    val state=app.s
    Link("My named routines","ListChecks"){savedList()}
    Note("Edit a recurring routine here. For a single workout, open its day on the plan and tap Edit day.")
    types.forEachIndexed { type,label->
        val moves=state.routine(type)
        val status=if(type in state.routines)"Custom" else "Original"
        Entry(if(type==3)"Wind" else "Dumbbell",label,"$status · "+moves.size.quantity("exercise")+" · "+moves.sumOf {it.sets}.quantity("set"),"Pencil",type==0){
            editRoutine(type)
        }
    }
    Gap(12);Link("Manage exercise weights","Weight"){go(1,3)}
}

// The draft lives in the editor's modal closure, so opening a picker never
// loses unsaved changes and leaving the editor never modifies a routine.
internal class RoutineDraft(val state:Store,initialType:Int,val day:Int?) {
    var type by mutableIntStateOf(initialType)
    private fun inherited()=if(day==null)stockRoutine(type) else state.routine(type)
    private fun initialMoves()=if(day==null)state.routine(type) else state.scheduledMoves(day)
    var moves by mutableStateOf(initialMoves())
    var previous by mutableStateOf<List<Move>?>(null)
    private var previousFollow=false
    fun undo(){
        moves=previous?:return
        previous=null
        follow=previousFollow
    }
    fun moveGroup(index:Int,delta:Int){
        val groups=mutableListOf<MutableList<Move>>()
        moves.forEachIndexed {i,m->
            if(moves.getOrNull(i-1)?.pair==true)groups.last().add(m) else groups.add(mutableListOf(m))
        }
        val start=index-moves.take(index).count {it.pair}
        val to=(start+delta).coerceIn(groups.indices)
        if(start!=to){groups.add(to,groups.removeAt(start));change(groups.flatten())}
    }
    var follow by mutableStateOf(if(day==null)type !in state.routines else day !in state.dayRoutines && state.plan[day].named==null)

    fun reset(newType:Int=type){
        previous=null
        type=newType
        moves=inherited()
        follow=true
    }
    fun change(updated:List<Move>){
        previous=moves
        previousFollow=follow
        // Reordering or removing a partner must never pair two unrelated moves.
        moves=updated.mapIndexed { i,m->
            val old=moves.indexOfFirst {it===m}
            if(m.pair && moves.getOrNull(old)?.pair==true && moves[old+1].id!=updated.getOrNull(i+1)?.id)m.copy(pair=false) else m
        }
        follow=false
    }
    fun shift(index:Int,offset:Int){
        val list=moves.toMutableList()
        list.add(index+offset,list.removeAt(index))
        change(list)
    }
    fun apply()=state.saveRoutine(type,day,if(follow)null else moves)
}

fun MainActivity.editRoutine(type:Int,day:Int?=null){
    val draft=RoutineDraft(s,type,day)
    val title=if(day==null)"${types[type]} routine" else "Day ${s.plan[day].num} · ${s.plan[day].date.date()}"
    open(title){RoutineEditor(draft)}
}

fun MainActivity.editNamed(original:String?,duplicate:Boolean=false){
    val draft=RoutineDraft(s,0,null)
    draft.moves=original?.let {s.savedRoutines[it]}.orEmpty()
    draft.follow=false
    var name by mutableStateOf(original.orEmpty()+if(duplicate)" copy" else "")
    open("My routine"){
        Input("Name",name){name=it};Gap(12)
        val key=name.trim()
        val available=key.isNotBlank() && key.length<=100 && (key !in s.savedRoutines || (key==original && !duplicate))
        if(!available)Note("Choose a unique routine name.")
        RoutineEditor(draft,true,available,if(duplicate)null else original){
            s.saveNamed(key,draft.moves,if(duplicate)key else original?:key)
            if(original!=null && !duplicate && original!=key){
                s.savedRoutines.remove(original)
                s.renameProgram(original,key)
                s.weekNames.replaceAll {_,name->if(name==original)key else name}
                s.plan.replaceAll {if(it.named==original)it.copy(named=key) else it}
            }
            save();close();savedList()
        }
    }
}

@Composable private fun RoutineEditor(draft:RoutineDraft,named:Boolean=false,available:Boolean=true,original:String?=null,onSave:(()->Unit)?=null){
    val c=app
    val day=draft.day
    val moves=draft.moves
    val sheet=LocalSheet.current
    if(draft.previous!=null)SideEffect {sheet?.edited=true}
    if(day!=null){
        Tabs(types,draft.type,true){ selected->
            if(selected!=draft.type){
                if(draft.follow)draft.reset(selected)
                else c.open("Switch routine?"){
                    Note("Replace this day’s draft with your ${types[selected]} routine. The plan changes only when you save.")
                    Wide("Use ${types[selected]}"){draft.reset(selected);c.back()}
                    Wide("Keep editing",primary=false){c.back()}
                }
            }
        }
        Note(if(draft.follow)"Follows the recurring ${types[draft.type]} routine. Edit an exercise to customize this day only."
            else "Changes apply to this day only. It will keep its own lineup when the recurring routine changes.")
    }else if(!named)Note("Applies to unstarted ${types[draft.type]} days across cycles. Days with their own lineup stay unchanged.")
    Flex {
        Eyebrow(moves.size.quantity("move")+" · "+moves.sumOf {it.sets}.quantity("set"))
        Link("Add exercise","Plus"){
            if(moves.size==MAX_MOVES)c.msg("Up to $MAX_MOVES exercises per routine")
            else c.chooseExercises(moves.mapIndexed {i,m->c.s.guide(m.id,i,m)}){draft.change(moves+it)}
        }
    }
    if(moves.size>=3)Link("Build a circuit"){c.circuitEditor(draft)}
    if(moves.isNotEmpty())Link("Export lineup","Download"){c.shareLineup(moves)}
    if(draft.previous!=null)Link("Undo last change","Undo2"){draft.undo()}
    if(moves.size<MAX_MOVES)Link("Copy from a routine or day"){c.copyInto(draft)}
    if(day==null && (!named || original!=null)){
        val key=if(named)"named/$original" else "type/${draft.type}"
        val revisions=c.s.versions[key].orEmpty()
        if(revisions.isNotEmpty())Link("Revision history · ${revisions.size}","RotateCcw"){c.open("Revision history"){
            Note("Load a version into the editor to preview it. Save the routine to apply it.")
            revisions.forEachIndexed {n,v->
                val prior=v.moves?:stockRoutine(draft.type)
                Entry("Clock3","#${revisions.size-n} · "+java.text.DateFormat.getDateTimeInstance().format(java.util.Date(v.saved)),
                    if(v.moves==null)"Original routine" else prior.joinToString {it.exercise.name}){
                    c.open("Review earlier routine"){
                        Note(prior.sheet())
                        Wide("Load into editor"){
                            draft.change(prior)
                            draft.follow=v.moves==null
                            c.back();c.back()
                        }
                    }
                }
            }
        }}
        val impacted=c.s.plan.indices.filter {i->
            val p=c.s.plan[i]
            i !in c.s.retired && i !in c.s.dayRoutines && c.s.done(i)==null && c.s.active?.i!=i &&
                (if(named)p.named==original else p.named==null && p.type==draft.type)
        }
        Link("Preview affected dates · ${impacted.size}"){c.open("Affected dates"){
            Note("Started workouts and custom days keep their lineups.")
            impacted.forEach {i->Detail(c.s.plan[i].date.date("EEE d MMM yyyy"),"Day ${c.s.plan[i].num}")}
        }}
    }
    if(moves.isNotEmpty()){
        val seconds=c.s.estimate(moves)
        val anchor=day?.let {c.s.plan[it].date}?:today()
        val start=anchor.weekOf(c.s.weekStart)
        val weekly=c.s.plan.indices.filter {c.s.plan[it].date in start..start.add(6) && it !in c.s.retired}.flatMap {i->
            val p=c.s.plan[i]
            val applies=if(day!=null)i==day else i !in c.s.dayRoutines && (if(named)original!=null && original==p.named else p.type==draft.type && p.named==null)
            if(applies && c.s.pending(i))moves else c.s.scheduledMoves(i)
        }
        Note("Week of "+start.date()+" · Primary sets\n"+weekly.groupBy {it.exercise.muscles.first()}.map {(muscle,ms)->muscle+" "+ms.sumOf {it.sets}}.joinToString(" · "))
        Note("About ${(seconds+59)/60} min at your tempo, excluding setup. Long-press a number and drag to move a block.")
    }
    var filter by remember {mutableStateOf("")}
    if(moves.size>8)Input("",filter,hint="Find a section, slot number or movement"){filter=it}
    moves.forEachIndexed { index,move->
        if(moves.size>8 && filter.isNotBlank() && !(move.section?:"Main work").contains(filter,true) &&
            !move.exercise.matches(filter) && filter!=(index+1).toString())return@forEachIndexed
        val e=move.exercise
        Divider()
        Row(Modifier.fillMaxWidth().clickable {c.editMove(draft,index)}.padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically){
            Txt((index+1).pad(),14,true,Sub,Modifier.pointerInput(moves){
                var y=0f
                detectDragGesturesAfterLongPress(onDragStart={y=0f},onDragEnd={
                    draft.moveGroup(index,kotlin.math.round(y/72.dp.toPx()).toInt())
                }){change,offset->change.consume();y+=offset.y}
            }.padding(vertical=12.dp,horizontal=5.dp))
            Space(10)
            Column(Modifier.weight(1f)){
                Txt(e.name,15,true)
                val range=if(move.lo==move.hi)"${move.lo}" else "${move.lo}–${move.hi}"
                val unit=if(e.sec)"sec" else "reps"
                val side=if(e.side)" / side" else ""
                Txt("${move.sets} × $range $unit$side",13,color=Sub)
                val detail=buildList {
                    move.section?.let {add(it)}
                    move.method?.let {add(it)}
                    if(move.optional)add("Optional")
                    if(move.pair)add("Superset ↓")
                    if(e.gear>0)add(c.s.guide(e.id,move=move).weight())
                    move.rest?.let {add(if(it==0)"No rest" else "$it s rest")}
                }
                if(detail.isNotEmpty())Txt(detail.joinToString(" · "),12,color=LocalPalette.current.accent)
            }
            if(index>0 && moves[index-1].pair.not())MoveArrow("Move ${e.name} up",true){draft.moveGroup(index,-1)}
            if(index<moves.lastIndex && !move.pair)MoveArrow("Move ${e.name} down",false){draft.moveGroup(index,1)}
            Round("Pencil",36,flat=true,label="Edit ${e.name}"){c.editMove(draft,index)}
        }
    }
    Divider()
    if(!draft.follow && !named)Link(if(day==null)"Restore original routine" else "Follow ${types[draft.type]} routine","RotateCcw"){draft.reset()}
    if(c.s.prefs.body)Note("Bodyweight alternatives are on. Weighted moves will use their substitutes.")
    if(c.s.day().level()==2)Note("Today’s check-in reduces the workout to one set per exercise.")
    if(!draft.follow)Txt("Custom routines use your set counts and exercise order from day one.",13,color=Sub)
    if(named)Wide("Save routine","Check",enabled=available && validRoutine(moves)){onSave?.invoke()}
    else Wide(if(day==null)"Save routine" else "Save day","Check",enabled=validRoutine(moves)){
        draft.apply()
        c.save();c.back()
        c.msg(if(day==null)"Routine saved" else "Day saved")
    }
}

@Composable private fun MoveArrow(label:String,up:Boolean,action:()->Unit){
    Box(Modifier.size(48.dp).clip(soft).semantics {contentDescription=label}.clickable(onClick=action),contentAlignment=Alignment.Center){
        Box(Modifier.rotate(if(up)180f else 0f)){Icon("ChevronDown",19,Ink)}
    }
}

private fun MainActivity.pickMove(select:(Move)->Unit)=open("Choose exercise"){
    var query by remember {mutableStateOf("")}
    Input("",query,hint="Find an exercise or muscle"){query=it}
    val items=exercises.values.filter { e->
        e.id !in s.archived && e.matches(query)
    }
    if(items.isEmpty())Empty("No matches")
    items.forEachIndexed { i,e->
        if(i>0)Divider()
        Row(Modifier.fillMaxWidth().clickable {back();select(e.move())}.padding(vertical=10.dp),verticalAlignment=Alignment.CenterVertically){
            Thumb(e.id);Space(10)
            Column(Modifier.weight(1f)){
                Txt(e.name,15,true)
                Txt(e.muscles.first()+" · "+e.equipmentName,13,color=Sub)
            }
            Icon("Plus")
        }
    }
}

private fun MainActivity.editMove(draft:RoutineDraft,index:Int){
    val moves=draft.moves
    val original=moves[index]
    val e=original.exercise
    var section by mutableStateOf(original.section?:"Main work")
    var optional by mutableStateOf(original.optional)
    var load by mutableStateOf(original.load?.fmt().orEmpty())
    var sets by mutableStateOf(original.sets.toString())
    var lo by mutableStateOf(original.lo.toString())
    var hi by mutableStateOf(original.hi.toString())
    var rest by mutableStateOf(original.rest?.toString().orEmpty())
    var pair by mutableStateOf(original.pair)
    var targets by mutableStateOf(original.targets.orEmpty())
    var method by mutableStateOf(original.method)
    open(e.name){
        Choice("Section",section,routineSections){section=it}
        Tick("Optional · choose before starting",optional){optional=it}
        if(e.gear>0)Input(e.loadUnit+" · blank follows default",load,true,issue=load.amount(0.0,100.0,true)){load=it}
        val unit=if(e.sec)"Seconds" else "Reps"
        val perSide=if(e.side)" per side" else ""
        Input("Sets",sets,true,next=true,issue=sets.whole(1,20)){sets=it}
        Gap(12)
        PairRow {
            Column(Modifier.weight(1f)){Input("$unit$perSide · min",lo,true,next=true,issue=lo.whole(1,e.maxValue)){lo=it}}
            Column(Modifier.weight(1f)){Input("$unit$perSide · max",hi,true,hint="Same as min",issue=hi.whole(lo.toIntOrNull()?:1,e.maxValue,true)){hi=it}}
        }
        Gap(12)
        Input("Rest after each set (seconds)",rest,true,hint="Default · ${s.prefs.rest} s",issue=rest.whole(0,900,true)){rest=it}
        Note("Leave rest blank for the global timer, or use 0 for no timer.")

        if(moves.getOrNull(index+1)?.pair==false && moves.getOrNull(index-1)?.pair!=true){
            Tick("Superset with "+moves[index+1].exercise.name,pair){pair=it}
            if(pair)Note("Alternate sets. Rest after the second exercise in each round.")
        }
        val updated=Move(e.id,sets.toIntOrNull()?:0,lo.toIntOrNull()?:0,hi.ifBlank {lo}.toIntOrNull()?:0,rest.toIntOrNull(),pair,section,optional,load.toDoubleOrNull(),
            targets.filterKeys {it<(sets.toIntOrNull()?:0)}.ifEmpty {null},method)
        if(updated.sets in 1..20){
            Choice("Set method",method?:"Regular",setStyles){
                method=it.takeUnless {label->label=="Regular"}
            }
            if(method in setStyles){
                Note("Generate replaces individual targets. Rest-pause uses shorter follow-ups with 20 s breaks. Clusters repeat the minimum with 15 s breaks. Pyramids descend from max to min and ramp an explicit load from 80% to 100%. Edit the generated sets below.")
                Link("Generate "+method+" sets"){targets=updated.sequence(requireNotNull(method))}
            }else if(method==null && targets.isNotEmpty())Link("Clear set overrides"){targets=emptyMap()}
            SetPlanner(updated){targets=it}
        }
        val valid=updated.valid() && load.amount(0.0,100.0,true)==null && (rest.isBlank()||updated.rest!=null)
        if(!valid)Txt("Enter 1–20 sets, a range from 1 to ${e.maxValue} and rest from 0 to 900 seconds.",13,color=Red)
        Wide("Apply to draft","Check",enabled=valid){
            if(updated!=original)draft.change(moves.toMutableList().apply {this[index]=updated})
            back()
        }
        Wide("Replace exercise","Repeat2",false){
            pickMove{move->draft.change(moves.toMutableList().apply {this[index]=move});back()}
        }
        if(moves.size<MAX_MOVES)Link("Duplicate at end","Plus"){draft.change(moves+original.copy(pair=false));back()}
        if(moves.size>1)Link("Remove exercise","Trash2",Red){draft.change(moves.toMutableList().apply {removeAt(index)});back()}
    }
}
