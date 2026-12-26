package com.repform.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

internal val weekLabels=listOf("Mon","Tue","Wed","Thu","Fri","Sat","Sun")
internal val aims=listOf("Consistency","Strength","Muscle gain","Mobility","Walking")
internal val levels=listOf("New to training","Returning","Experienced")

internal fun Store.starter(type:Int,goal:String,level:Int,minutes:Int):List<Move>{
    val result=mutableListOf<Move>()
    val choices=when {
        goal=="Walking"->listOf("air","bwc","hip","stretch","bird")
        goal=="Mobility"->templates[3]
        goal=="Consistency"->listOf("squat","floor","row","plank","bridge","press")
        else->templates[type]
    }
    for(id in choices.map {if(prefs.body)swaps[it]?:it else it}.distinct()){
        val e=exercises.getValue(id)
        val base=e.move()
        val target=when {
            e.sec->base
            goal=="Strength" && e.gear>0->base.copy(lo=5,hi=8)
            goal=="Muscle gain" && e.gear>0->base.copy(lo=8,hi=12)
            else->base
        }
        val move=target.copy(sets=if(level==0)1 else if(level==1)2 else base.sets)
        if(estimate(result+move)<=minutes*60)result+=move
    }
    return result.ifEmpty {listOf(exercises.getValue("plank").move().copy(sets=1))}
}

internal fun starterWeek(days:Set<Int>,goal:String):List<Int>{
    var n=0
    return List(7){if(it !in days)-1 else if(goal=="Walking" || goal=="Mobility")3 else n++%3}
}

internal fun MainActivity.personalize(start:String)=open("Personalize your week"){
    var goal by remember {mutableStateOf(aims.first())}
    var level by remember {mutableIntStateOf(0)}
    var quiet by remember {mutableStateOf(false)}
    var minutes by remember {mutableStateOf("30")}
    var days by remember {mutableStateOf(setOf(0,2,4))}
    val options=listOf("Bodyweight","Fixed dumbbells","Adjustable dumbbells")
    var gear by remember {mutableIntStateOf(0)}
    var rack by remember {mutableStateOf("")}
    var bar by remember {mutableStateOf(s.prefs.rod.fmt())}
    var limit by remember {mutableStateOf(s.prefs.limit.fmt())}
    var plates by remember {mutableStateOf("2x4, 3x4")}
    Choice("Main goal",goal,aims){goal=it}
    Choice("Experience",levels[level],levels){level=levels.indexOf(it)}
    Tick("Quiet logbook · hide coaching and celebrations",quiet){quiet=it}
    FieldLabel("Training days")
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){
        weekLabels.forEachIndexed {i,label->Chip(label,i in days){days=if(i in days)days-i else days+i}}
    }
    Choice("Minutes per session",minutes,listOf("10","15","20","30","45","60","90")){minutes=it}
    Choice("Equipment",options[gear],options){gear=options.indexOf(it)}
    val setup=when(gear){
        0->s.prefs.copy(body=true)
        1->{
            val weights=rack.parseRack()
            Input("Rack (kg), e.g. 3, 5, 7x1",rack,issue=if(weights==null)"List weights, x1 for a single" else null){rack=it}
            weights?.let {s.prefs.copy(body=false,rack=it,configured=true,limit=maxOf(.25,it.keys.max()),rod=0.0)}
        }
        else->{
            Input("Handle (kg)",bar,true,next=true,issue=bar.amount(0.0,25.0)){bar=it}
            Input("Limit per hand (kg)",limit,true,next=true,issue=limit.amount(.25,100.0)){limit=it}
            Input("Plate kg x total count",plates){plates=it}
            val disks=plates.split(',').map {entry->entry.split('x').map {it.trim().toDoubleOrNull()?:-1.0}}
            val max=limit.toDoubleOrNull()?:0.0
            val kg=bar.toDoubleOrNull()?:-1.0
            if(max in .25..100.0 && kg in 0.0..minOf(25.0,max) && disks.size in 1..10 &&
                disks.all {it.size==2 && it[0] in .1..50.0 && it[1] in 0.0..80.0 && it[1]%1==0.0})
                s.prefs.copy(body=false,rack=emptyMap(),configured=true,limit=max,rod=kg,plates=disks)
            else {Note("Check the handle limit and enter up to ten sizes, e.g. 2x4, 3x4.");null}
        }
    }
    if(days.isEmpty())Note("Choose at least one day.")
    if(setup!=null && days.isNotEmpty()){
        val draft=remember(setup,days,minutes,level,goal,start){Store().apply {
            prefs=setup
            plan=cycle(start)
            applyWeek(starterWeek(days,goal),start)
            for(type in split.filter {it>=0}.distinct())routines[type]=starter(type,goal,level,minutes.toInt())
        }}
        Gap(16);H("Your first week",size=19)
        Note("From ${start.date()}. Other days are free. Estimates exclude setup and walking.")
        val shown=mutableSetOf<Int>()
        draft.plan.takeWhile {it.date<start.add(7)}.forEach {p->
            val moves=draft.routine(p.type)
            Detail(p.date.date("EEE d MMM"),"~${(draft.estimate(moves)+59)/60} min")
            if(shown.add(p.type)){
                for(m in moves){
                    val sub=swaps[m.id]?.let {exercises[it]?.name}
                    Note("${m.exercise.name} · ${m.sets} × ${m.lo}–${m.hi}"+(if(m.exercise.sec)" s" else " reps")+
                        (sub?.let {" · bodyweight option $it"}?:""))
                }
            }
        }
        Wide("Use this plan"){
            s.prefs=setup.copy(quiet=quiet);s.muteRecords=quiet
            s.plan=draft.plan;s.split=draft.split;s.routines.putAll(draft.routines)
            s.startConfirmed=true;save();go(0);updates.automatic()
        }
    }
}

internal fun MainActivity.sampleSet()=open("Try two practice sets"){
    val demo=remember {Session(0,mutableListOf(Store().guide("wall").copy(sets=2)))}
    var count by remember {mutableIntStateOf(0)}
    var rest by remember {mutableStateOf<Timer?>(null)}
    var tips by remember {mutableStateOf(true)}
    val timer=rest
    var seconds by remember {mutableIntStateOf(0)}
    LaunchedEffect(timer){
        if(timer!=null)while(true){
            seconds=kotlin.math.ceil(timer.seconds()).toInt()
            if(seconds==0){rest=null;break}
            kotlinx.coroutines.delay(200)
        }
    }
    Detail(demo.item.e.name,"$count / 2")
    Note("Practice only. Nothing here is saved.")
    if(tips){
        Note(when {
            timer!=null->"Rest counts down automatically. Skip it or undo the last set to correct it."
            count==2->"You finished. Undo takes the most recent set back out of the log."
            else->"In a real workout, tap Log set only after you finish the reps. Try it here."
        })
        Link("Dismiss tips"){tips=false}
    }
    if(timer!=null)Wide("Skip rest · ${clock(seconds)}"){rest=null}
    else if(count<2)Wide("Log set · ${demo.item.value} reps"){
        demo.record(false);count=demo.log.size
        if(count==1){seconds=15;rest=Timer("Rest",15.0)}
    }
    if(count>0)Link("Undo last set"){demo.undo();count=demo.log.size;rest=null}
    Link("Exit practice"){back()}
}

internal fun MainActivity.activityOnly(create:Boolean){
    s.trackOnly=true;s.startConfirmed=true
    save();go(0);updates.automatic()
    if(create)editNamed(null)
}

@Composable internal fun Unscheduled(){
    val c=app
    Gap(16);H("My activity",size=22)
    QuickWalk();QuickEntries()
    Wide("Empty workout","Plus"){c.freeWorkout()}
    Link("My routines","ListChecks"){c.savedList()}
    Link("Create routine","Plus"){c.editNamed(null)}
    Link("Start the 30-workout plan"){
        c.open("Start the plan today?"){
            Note("Your own routines and activity logs will stay available.")
            Wide("Start plan"){c.s.plan=cycle(today());c.s.trackOnly=false;c.save();c.go(0)}
        }
    }
    CheckIn();Gap(12);Panel("Daily habits"){Habits()}
}
