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
import androidx.compose.ui.semantics.*
import kotlin.math.*

@Composable fun Training(){
    val c=app
    val s=c.s
    Heading("Training",if(s.trackOnly)"Activity log" else "30 workouts per cycle"){Round("SlidersHorizontal"){c.equipment()}}
    Tabs(listOf("Plan","Exercises","History","Weights"),c.tab){ c.tab=it }
    when(c.tab){
        0->{
            if(s.trackOnly){Unscheduled();return}
            val base=c.idx/30*30
            MissedQueue()
            Link("Pause program","Pause"){c.pauseCalendar()}
            Btn("Edit routines",icon="SlidersHorizontal",primary=false){c.routineList()}
            Flex {
                Link("Empty workout","Plus"){c.freeWorkout()}
                Link("My routines","ListChecks"){c.savedList()}
            }
            Flex {
                Link("Weekly split","CalendarRange"){c.weekEditor()}
                Link("Calendar","CalendarDays"){c.calendar()}
            }
            Flex(Modifier.padding(top=12.dp,bottom=24.dp)){
                Round("ChevronLeft"){if(base==0)c.msg("This is your first cycle") else c.idx=base-30}
                Txt("Cycle ${base/30+1} · ${s.plan[base].date.date()} – ${s.plan[base+29].date.date()}",14,true)
                Round("ChevronRight"){if(base+30>=s.plan.size)c.generate() else c.idx=base+30}
            }
            val small=LocalConfiguration.current.screenWidthDp<=365
            for(r in 0..9){
                Row(horizontalArrangement=Arrangement.spacedBy(7.dp)){
                    for(j in 0..2){
                        val i=base+r*3+j
                        val p=s.plan[i]
                        Box(Modifier.weight(1f).clip(shape).background(theme.panel).border(1.dp,if(s.current()==i)theme.accent else theme.line,shape).clickable { c.go(0,i=i) }){
                            Column(Modifier.fillMaxWidth().padding(if(small)9.dp else 13.dp)){
                                Flex {Txt("Day "+p.num.pad(),12,color=Sub);Icon(when {
                                    s.done(i)!=null -> "CircleCheck"
                                    i in s.retired -> "X"
                                    i in s.dayRoutines -> "Pencil"
                                    p.type==3 -> "Wind"
                                    else -> "Dumbbell"
                                },16,Ink)}
                                Gap(20);Txt(p.label,if(small)13 else 15,true);Gap(7);Txt(p.date.date("EEE d MMM"),12,color=Sub)
                            }
                            Box(Modifier.align(Alignment.TopEnd).offset(y=if(small)27.dp else 31.dp).size(48.dp).semantics {contentDescription="Schedule ${p.label} day ${p.num}"}.clickable { c.schedule(i) },contentAlignment=Alignment.Center){Icon("CalendarDays",15)}
                        }
                    }
                };Gap(7)
            }
            Wide("Plan next 30 workouts","CalendarRange",false){c.generate()}
        }
        1->Library()
        3->Weights()
        else->Panel("Workout history",right={Round("Download"){c.trainingCSV()}}){
            var query by c::historyQuery
            Input("",query,hint="Exercise, date, workout or notes"){query=it}
            Link("Log a past workout","Plus"){c.pastWorkout()}
            Link("Personal records","Trophy"){c.recordBook()}
            val log=historyResults(s,query)
            if(log.isEmpty()){
                if(query.isNotBlank())Link("No matches · clear search"){query=""}
                else {
                    Empty("Your finished workouts will appear here.")
                    Link("Log your first set","Plus"){c.go(1,3)}
                    Link("Start an empty workout"){c.freeWorkout()}
                }
            }
            log.reversed().forEachIndexed { i,a->
                val name=a.label(s)
                val time=listOfNotNull(a.classification(),a.location,if(a.i==-1)null else clock(a.duration)).joinToString(" · ")
                Entry(if(a.i==-1)"Weight" else "CircleCheck",name+" · "+a.date.date("d MMM yyyy"),"${a.logged().size.quantity("set")} · ${a.volume().fmt()} kg · $time",first=i==0){c.review(a)}
            }
        }
    }
}
@Composable fun Library(swap:Boolean=false){
    val c=app
    var q by if(swap)remember {mutableStateOf("")} else c.libraryQuery
    var f by if(swap)remember {mutableIntStateOf(0)} else c.libraryFilter
    Input("",q,hint="Find an exercise or muscle"){q=it}
    val filters=if(swap)remember {mutableStateMapOf<String,String>()} else c.libraryFilters
    var expanded by remember {mutableStateOf(false)}
    Link("Filters · ${filters.size}","SlidersHorizontal"){expanded=!expanded}
    if(expanded){
        for(key in filterKeys){
            val choices=exercises.values.flatMap {it.tags(key)}.distinct().sorted()
            Choice(key,filters[key]?:"Any",listOf("Any")+choices){
                if(it=="Any")filters.remove(key) else filters[key]=it
            }
        }
        Link("Clear filters"){filters.clear()}
    }
    if(!swap)Link("Create exercise","Plus"){c.customExercise {c.info(it)}}
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical=14.dp),horizontalArrangement=Arrangement.spacedBy(5.dp)){
        (listOf("All")+types+listOf("Bodyweight","Favorites","My exercises","Recent","Archived","Frequent")).forEachIndexed { i,label-> Chip(label,f==i){f=i} }
    }
    val recent=remember(c.revision){c.s.trainingLog().flatMap {it.logged()}.asReversed().map {it.id}.distinct()}
    val frequency=remember(c.revision){c.s.trainingLog().flatMap {a->a.logged().map {it.id}.distinct()}.groupingBy {it}.eachCount()}
    val source=if(swap)c.s.active?.item else null
    var local by remember {mutableStateOf(!c.s.atGym && c.s.prefs.availableGear.isEmpty())}
    if(swap && !c.s.prefs.body)Tick("Only bodyweight and my dumbbells",local){local=it}
    val items=exercises.values.filter { e->
        (source==null || (e.id!=source.id && c.s.available(e) && (!local || e.dumbbell || e.equipmentName=="Bodyweight"))) &&
        filters.all {(k,v)->v in e.tags(k)} &&
        (e.id in c.s.archived)==(f==9) && (!swap||!c.s.prefs.body||e.gear==0) && e.matches(q) && when(f){
            in 1..4->c.s.routine(f-1).any {it.id==e.id}
            5->e.gear==0
            6->e.id in c.s.favorites
            7->e.id in c.s.myExercises
            8->e.id in recent
            10->e.id in frequency
            else->true
        }
    }.sortedBy { if(source!=null){
        if(c.s.preferredMoves[source.id]==it.id)-100 else -source.e.similarity(it)
    }else if(f==10)-(frequency[it.id]?:0) else if(f==8)recent.indexOf(it.id) else if(it.id in c.s.favorites)0 else 1 }
    if(items.isEmpty())Link("No matches · clear filters"){filters.clear();q="";f=0;local=false}
    for(e in items)key(e.id){
        Row(Modifier.fillMaxWidth().clip(shape).background(theme.panel).border(1.dp,theme.line,shape).semantics {
            contentDescription=if(swap)"Replace current exercise with ${e.name}" else "Open ${e.name} instructions"
        }.clickable {
            if(!swap)c.info(e) else c.s.active?.let { a->
                a.items[a.pos]=c.s.replacement(a.item,e)
                c.s.timer=null;c.s.hold=null;a.second=false;c.save();c.close()
            }
        }.padding(15.dp),verticalAlignment=Alignment.CenterVertically){
            Thumb(e.id);Space(10)
            Column(Modifier.weight(1f)){
                Txt(e.name,15,true);Gap(3);Txt(e.muscles[0]+" · "+e.equipmentName,14,color=Sub)
                if(source!=null){
                    val shared=e.muscles.intersect(source.e.muscles.toSet())
                    val next=c.s.replacement(source,e)
                    Txt((if(c.s.preferredMoves[source.id]==e.id)"Preferred · " else "")+
                        e.tags("Pattern").first()+" · "+shared.joinToString().ifEmpty {"Different muscles"}+
                        "\n${next.sets} × ${next.range()} · ${next.weight()}",13,color=Sub)
                }
            }
            Space(10);Icon(if(swap)"Repeat2" else "CirclePlay")
        };Gap(10)
    }
}
fun MainActivity.info(e:Exercise,entry:Item?=null)=open(e.name){
    val c=app
    val x=entry?.let { c.s.lineup(idx).find { it.slot==entry.slot } }?:c.s.guide(e.id)
    Scene(e);Cues(e)
    LibraryActions(e)
    Link("Exclusions & preferred substitute"){avoidance(e)}
    Link("Log sets now","Plus"){quickLift(e)}
    ExerciseNote(e)
    Detail(if(entry==null)"Suggested" else "Day "+s.plan[idx].num,"${x.sets} × ${x.range()} · ${x.weight()}")
    if(e.gear>0)Entry("Weight","Exercise weight","View sets and change the default",first=true){weightDetails(e)}
    Entry("ChartColumn","Performance history","${s.history(e.id).size} sessions"){open(e.name){Strength(e)}}
}
fun MainActivity.generate(){
    val next=s.plan.maxOf {it.date}.add(1)
    open("Next 30 workouts"){
        var date by remember { mutableStateOf(next) }
        Note(if(s.rotation.isNotEmpty())"Continues your flexible rotation." else if(s.split.isEmpty())"The next plan rotates the starting muscle group. Earlier unfinished days remain available."
            else "Adds 30 workouts on your weekly split, skipping rest days.")
        DateBox(date,"Start date",min=next){date=it}
        Wide("Continue program"){val base=s.plan.size;s.plan.addAll(s.nextCycle(date));save();go(1,i=base)}
        Wide("Repeat last cycle",primary=false){val base=s.plan.size;s.repeatCycle(date);save();go(1,i=base)}
        Link("Change program","CalendarRange"){weekEditor()}
        Link("Archive remaining days"){archiveCycle()}
    }
}
fun MainActivity.schedule(i:Int){
    if(i<0)return generate()
    if(i in s.retired)return start(i)
    s.done(i)?.let { return review(it) }
    if(s.active?.i==i)return msg("This session has already started")
    open("Reschedule day "+s.plan[i].num){
        var date by remember {mutableStateOf(maxOf(today(),s.plan[i].date))}
        DateBox(date,"New training date"){date=it}
        val other=s.plan.indices.firstOrNull {it!=i && s.plan[it].date==date}
        if(other!=null && s.pending(other))Wide("Swap dates with "+s.plan[other].label,primary=false){
            s.plan[other].date=s.plan[i].date;s.plan[i].date=date;save();go(1)
        }
        Link("Skip this day","SkipForward"){s.retired.add(i);save();go(1)}
        Wide("Move only this workout","CalendarDays",false,enabled=s.plan.indices.none {it!=i && s.plan[it].date==date}){
            s.plan[i].date=date;save();close()
        }
        Note("Update schedule shifts this workout and later uncompleted days together. Completed sessions stay in history.")
        if(s.split.isNotEmpty())Note("This overrides the weekly pattern. Reapply Weekly split to realign future workouts.")
        Wide("Update schedule"){if(s.shift(i,date)){save();close()}else msg("Pick a free date after the previous unfinished workout.")}
    }
}
fun MainActivity.start(i:Int){
    if(i in s.retired)return open("Skipped day"){
        Wide("Reopen on the plan"){s.retired.remove(i);save();go(0,i=i)}
        Link("Keep skipped"){back()}
    }
    s.done(i)?.let {return review(it)}
    s.active?.let {
        if(it.i==i)return resumeWorkout()
        return open("Session in progress"){Note("Finish or discard the current session before starting another day.");Wide("Resume current workout","Play"){resumeWorkout()}}
    }
    val p=s.plan[i]
    open("${p.label} · Day ${p.num}"){
        val state=app.s
        state.blocks.lastOrNull {i in it.slots}?.let {b->
            val w=b.slots.getValue(i)
            Note(b.name+" · Week ${w+1} · ${b.percentages[w]}%")
            if(b.test==i){
                Note("Optional test day · compare the planned sets with earlier weeks in the block review.")
                Link("Skip optional test"){state.retired.add(i);save();go(1)}
            }
        }
        Txt("Before lifting",16,true);Txt("Warm up for 5–10 minutes, check collars and clear your space.",14,color=Sub)
        Note(if(state.day().level()==2)"Your check-in suggests one easy set per exercise or resting today. Skip any painful movement."
            else "Use a load you can control with 2–3 good reps left. Rest longer if needed. Daily push-ups and planks are optional easy practice outside hard sessions.")
        if(p.date!=today())Note("You are starting a day scheduled for ${p.date.date()}. This session will be logged today.")
        Entry("HeartPulse","Readiness",state.day().energy?.plus(" energy")?:"Optional check-in",first=true){log("sleep")}
        if(!state.prefs.body)Entry("Dumbbell",if(state.prefs.configured)"Plate setup" else "Set up your dumbbells",if(state.prefs.configured)"Using available balanced weights" else "Weights are estimates until you enter your plates."){equipment()}
        var adjust by remember {mutableStateOf(true)}
        if(state.day().level()>0 || state.day().ratings.isNotEmpty()){
            Tick("Use today’s readiness adjustments",adjust){adjust=it}
            val d=state.day()
            Note("Sleep ${d.sleep?.let {it.fmt()+"h"}?:"unlogged"} · ${d.quality} quality · ${d.sore} soreness · ${d.energy?:"unlogged"} energy. Adjusted targets use the low end of the range and avoid raising the load.")
            val base=state.lineup(i,false)
            state.lineup(i,true).forEach {x->
                fun target(z:Item)="${z.sets} × ${z.result()}"
                val before=base.first {it.slot==x.slot}
                if(target(x)!=target(before))Detail(x.e.name,target(before)+" → "+target(x))
            }
            Link("Edit original lineup","Pencil"){editRoutine(p.type,i)}
        }
        var practice by remember {mutableStateOf(false)}
        Tick("Technique practice · no records or progression",practice){practice=it}
        val all=state.lineup(i,adjust)
        val omitted=remember {mutableStateListOf<Int>()}
        for(x in all.filter {it.prescription?.optional==true}){
            Tick("Include optional · ${x.slot+1} ${x.e.name}",x.slot !in omitted){on->
                if(on)omitted.remove(x.slot) else omitted.add(x.slot)
            }
        }
        val full=all.filterNot {it.slot in omitted}
        full.forEachIndexed {j,x->if(x.pair && full.getOrNull(j+1)?.slot!=x.slot+1)x.pair=false}
        val skipped=state.scheduledMoves(i).filter {state.avoiding(it.id)}
        if(skipped.isNotEmpty())Note("Exclusions · "+skipped.joinToString {it.exercise.name})
        val chosen=budget(full)
        if(chosen.isEmpty())Note("No exercises selected. Check your time budget, exclusions or routine.")
        fun begin(){s.active=Session(i,chosen.toMutableList(),title=p.named,practice=practice,location=s.locationName());s.timer=null;resumeWorkout()}
        Wide("Begin "+chosen.size.quantity("exercise"),"Play",enabled=chosen.isNotEmpty()){
            if(s.timer!=null)open("Timer running"){Note("Starting this session will stop the current timer.");Wide("Stop timer and begin"){begin()}}
            else begin()
        }
    }
}
fun MainActivity.resumeWorkout(){
    val a=s.active?:return
    if(a.paused>0){a.confirmedAt=now();a.breaks+=a.confirmedAt-a.paused;a.paused=0;if(a.resumeClock&&s.timer?.paused==true)s.timer?.toggle();a.resumeClock=false
        if(a.resumeHold && s.hold?.paused==true)s.hold?.toggle();a.resumeHold=false}
    save();go(5)
}
fun MainActivity.pause(){
    val a=s.active?:return
    a.paused=now();a.resumeClock=s.timer?.paused==false
    if(a.resumeClock)s.timer?.toggle()
    a.resumeHold=s.hold?.paused==false
    if(a.resumeHold)s.hold?.toggle()
    save();go(0)
}
fun MainActivity.finishWorkout(outcome:String="Complete",end:Long?=null){
    val a=s.active?:return
    if(a.logged().isEmpty()){close();msg("Log a set or discard from the lineup menu");return}
    if(end==null && a.longGap(now())){checkLongGap();return}
    a.measureRest(null,end?:now())
    if(end!=null)a.finishAt(end,outcome) else {if(a.date.isBlank())a.date=today();a.duration=a.elapsed();a.ended=now()}
    a.outcome=outcome
    if(a.i==FREE_WORKOUT)s.quickLogs+=a else s.sessions+=a
    s.active=null;s.timer=null;s.hold=null;save();go(0);review(a)
}
fun MainActivity.review(a:Session){
    val p=s.plan.getOrNull(a.i)
    open(a.label(s)){
        app.revision
        val records=s.records().filter {it.session===a}
        Detail(a.date.date("d MMM yyyy"),records.size.quantity("record"))
        Detail(a.classification(),a.location?:"Location unrecorded")
        records.forEach {r->Detail(r.item.e.name+" · set "+(a.log.filter {it.slot==r.item.slot}.indexOfFirst {it===r.item}+1),r.description())}
        Tick("Technique practice · exclude from records and progression",a.practice){a.practice=it;save()}
        if(a.i!=-1)Detail("Workout time",clock(a.duration))
        if(p!=null && p.date!=a.date)Detail("Scheduled for",p.date.date("d MMM yyyy"))
        Summary(a)
        ReviewTools(a)
        Wide("Repeat as new workout","Repeat2",false){repeatWorkout(a)}
        Link("Save as routine","ListChecks"){saveAsRoutine(a)}
        Wide("Edit sets","Pencil",false){editLoggedSets(a)}
        Link("Session notes","NotebookPen"){notes(a)}
        Link(if(a.i==-1)"Move quick log" else "Split or merge workout"){organizeLog(a)}
        Link("Delete workout","Trash2",Red){deleteWorkout(a)}
        Wide("Log a walk","Footprints",false){log("cardio")};Wide("Back to today","House"){go(0)}
    }
}
@Composable fun Summary(a:Session){
    val c=app
    Detail("Logged sets","${a.logged().size} / ${a.total()}");Detail("Lifting volume",a.volume().fmt()+" kg")
    a.items.forEach { x->
        val rows=a.log.filter {it.slot==x.slot}
        Detail(x.e.name,rows.joinToString(" · "){it.result()}.ifEmpty { "—" })
        if(rows.any {it.planned()!=null})Link("Targets and results · ${x.e.name}"){
            c.open(x.e.name){
                rows.forEachIndexed {i,row->
                    Detail("Set ${i+1} · suggested",row.planned()?:"—")
                    Detail(if(row.skip)"Skipped" else "Confirmed",row.result()+row.effort())
                }
            }
        }
    }
    if(a.notes.isNotBlank())Note(a.notes)
}
fun MainActivity.record(skip:Boolean=false,keepOpen:Boolean=false){
    val a=s.active?:return
    if(a.next()<0 || now()-(a.log.lastOrNull()?.at?:0L) in 0L..350L)return
    val rest=s.restFor(a.item)
    val paired=a.record(skip,s.prefs);s.timer=null;s.hold=null
    if(!paired && !skip && a.next()>=0 && rest>0)s.timer=Timer("Rest",rest.toDouble())
    a.log.lastOrNull()?.let {s.recordAlert(it)}?.let {msg(it)}
    if(!skip&&s.prefs.vibrate)vibrate()
    save();if(!keepOpen)close()
}
fun MainActivity.undo(){
    val a=s.active?:return
    if(a.log.isEmpty())return msg("No sets to undo")
    a.undo();s.timer=null;s.hold=null;save()
}
fun MainActivity.notes(a:Session)=open("Session notes"){
    var text by remember { mutableStateOf(a.notes) }
    Input("How did it feel?",text,multi=true){text=it};Wide("Save changes"){a.notes=text;save();back()}
}
fun MainActivity.jump(a:Session,i:Int){
    val x=a.items[i]
    if(a.sets(x).size>=x.sets)return msg("This exercise is complete")
    a.pos=i;a.second=false;s.timer=null;s.hold=null;close();save()
}
fun MainActivity.queue(a:Session)=open("Workout lineup"){
    app.revision
    Link("Manage exercises","ListChecks"){manageLineup(a)}
    Tick("Technique practice",a.practice){a.practice=it;save()}
    Link("Save as routine","Plus"){saveAsRoutine(a)}
    if(a.log.isNotEmpty())Link("Edit logged sets","Pencil"){editLoggedSets(a)}
    a.items.forEachIndexed { i,x->Entry("Dumbbell",x.e.name,"${a.sets(x).count { !it.skip }}/"+x.sets.quantity("set"),first=i==0){jump(a,i)} }
    Link("Discard this session",color=Red){open("Discard session?"){
        Note("This removes this unfinished session and all its sets.")
        Wide("Discard session",primary=false){s.active=null;s.timer=null;s.hold=null;save();go(0)}
    }}
}
