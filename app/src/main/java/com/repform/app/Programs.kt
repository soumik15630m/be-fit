package com.repform.app

import androidx.compose.runtime.*
import java.time.LocalDate

internal fun Store.visibleNames(archived:Boolean=false)=savedRoutines.keys.filter {(it in archivedRoutines)==archived}
    .sortedWith(compareBy({it !in pinnedRoutines},{it.lowercase()}))

internal fun MainActivity.copyInto(draft:RoutineDraft)=open("Copy exercises"){
    fun select(moves:List<Move>)=open("Select a block"){
        val chosen=remember {mutableStateListOf<Int>()}
        Link("Select entire workout"){chosen.clear();chosen.addAll(moves.indices)}
        moves.forEachIndexed {i,m->
            Tick(m.exercise.name,i in chosen){if(it)chosen.add(i) else chosen.remove(i)}
        }
        val added=chosen.sorted().map {i->moves[i].copy(pair=moves[i].pair && i+1 in chosen)}
        val valid=added.isNotEmpty() && validRoutine(draft.moves+added)
        if(!valid && added.isNotEmpty())Note("Keep up to $MAX_MOVES slots per routine.")
        Wide("Add to draft",enabled=valid){draft.change(draft.moves+added);back();back()}
    }
    var date by remember {mutableStateOf(today())}
    DateBox(date,"Planned workout"){date=it}
    s.plan.indices.filter {s.plan[it].date==date}.forEach {i->
        Link(s.plan[i].label){select(s.done(i)?.moves()?:s.scheduledMoves(i))}
    }
    s.visibleNames().forEach {name->Entry("ListChecks",name){select(s.savedRoutines.getValue(name))}}
    types.forEachIndexed {i,name->Entry("Dumbbell",name){select(s.routine(i))}}
}

internal fun Store.weekCopies(from:String,to:String):Map<Int,List<Move>> {
    val result=mutableMapOf<Int,List<Move>>()
    for(n in 0..6){
        val source=plan.indexOfFirst {it.date==from.add(n)}
        val dest=plan.indexOfFirst {it.date==to.add(n)}
        if(source<0 || dest<0 || dest in retired || dest==active?.i || done(dest)!=null)continue
        val moves=done(source)?.moves()?:scheduledMoves(source)
        if(validRoutine(moves))result[dest]=moves
    }
    return result
}
internal fun MainActivity.copyWeek()=open("Copy seven days"){
    var start by remember {mutableStateOf(today().add(-7))}
    var target by remember {mutableStateOf(today())}
    DateBox(start,"Copy from"){start=it}
    DateBox(target,"Copy to"){target=it}
    val copies=s.weekCopies(start,target)
    Note("Replace these unstarted workouts with day-specific copies. Dates without matching workouts stay unchanged.")
    for((i,moves) in copies)Detail(s.plan[i].date,moves.joinToString {it.exercise.name})
    Wide("Apply copies",enabled=copies.isNotEmpty()){s.dayRoutines.putAll(copies);save();back()}
}
internal fun Store.renameProgram(old:String,name:String){
    reminders.replaceAll {if(it.session=="My · $old")it.copy(session="My · $name") else it}
    if(pinnedRoutines.remove(old))pinnedRoutines.add(name)
    if(archivedRoutines.remove(old))archivedRoutines.add(name)
    folders.remove(old)?.let {folders[name]=it}
    rotation=rotation.map {if(it=="My · $old")"My · $name" else it}
}
internal fun MainActivity.organizeRoutine(name:String):Unit=open("Organize routine"){
    var folder by remember {mutableStateOf(s.folders[name].orEmpty())}
    var pin by remember {mutableStateOf(name in s.pinnedRoutines)}
    var archive by remember {mutableStateOf(name in s.archivedRoutines)}
    Input("Folder",folder,hint="Leave blank for no folder"){folder=it}
    Tick("Pin to top",pin){pin=it}
    Tick("Archive",archive){archive=it}
    Note("Archived routines stay in history and on existing schedules. Restore from My routines.")
    Wide("Save changes"){
        if(folder.isBlank())s.folders.remove(name) else s.folders[name]=folder.trim()
        if(pin)s.pinnedRoutines.add(name) else s.pinnedRoutines.remove(name)
        if(archive)s.archivedRoutines.add(name) else s.archivedRoutines.remove(name)
        save();close();savedList()
    }
}
internal fun Store.validRotation(order:List<String>)=order.size in 1..28 && order.any {it!="Rest"} &&
    order.all {it=="Rest" || it in types || (it.startsWith("My · ") && it.removePrefix("My · ") in savedRoutines)}
internal fun Store.rotationDates(date:String):Sequence<Plan> {
    require(validRotation(rotation))
    val origin=LocalDate.parse(rotationStart).toEpochDay()
    return generateSequence(LocalDate.parse(date)){it.plusDays(1)}.mapNotNull {day->
        val key=rotation[Math.floorMod(day.toEpochDay()-origin,rotation.size.toLong()).toInt()]
        if(key=="Rest")null else Plan(types.indexOf(key).coerceAtLeast(0),day.toString(),0,0,
            if(key.startsWith("My · "))key.removePrefix("My · ") else null)
    }
}
internal fun Store.setRotation(order:List<String>,start:String,from:String=today()){
    require(validRotation(order) && LocalDate.parse(start).toString()>=from)
    val locked=(sessions+listOfNotNull(active)).map {it.i}.toSet()+retired
    val blocked=plan.indices.filter {it in locked || plan[it].date<from}.map {plan[it].date}.toSet()
    rotation=order.toList();rotationStart=start;split=emptyList();weekNames.clear()
    val dates=rotationDates(start).filter {it.date !in blocked}.iterator()
    plan.indices.filter {it !in locked && plan[it].date>=from}.forEach {i->
        val p=plan[i]
        val next=dates.next()
        plan[i]=if(i in dayRoutines)p.copy(date=next.date) else next.copy(cycle=p.cycle,num=p.num)
    }
}
internal fun Store.repeatCycle(start:String){
    val base=plan.size
    val previous=(base-30 until base).sortedBy {plan[it].date}
    val offset=LocalDate.parse(start).toEpochDay()-LocalDate.parse(plan[previous.first()].date).toEpochDay()
    previous.forEachIndexed {n,i->
        val p=plan[i]
        plan.add(p.copy(date=p.date.add(offset.toInt()),cycle=base/30,num=n+1))
        dayRoutines[i]?.let {dayRoutines[base+n]=it.toList()}
    }
}
internal fun MainActivity.archiveCycle()=open("Archive last cycle"){
    val pending=(s.plan.size-30 until s.plan.size).filter {s.done(it)==null && it !in s.retired && it!=s.active?.i}
    Note("Mark ${pending.size} unstarted workouts as skipped. History stays available. Open a skipped day to bring it back.")
    Wide("Archive and view plan"){s.retired.addAll(pending);save();go(1)}
}

internal fun MainActivity.rotationEditor()=open("Flexible rotation"){
    val order=remember {s.rotation.ifEmpty {listOf(types[0],types[1],"Rest")}.toMutableStateList()}
    var start by remember {mutableStateOf(maxOf(today(),s.plan.first().date))}
    val choices=(types+"Rest"+s.visibleNames().map {"My · $it"}+order).distinct()
    DateBox(start,"First date",min=today()){start=it}
    Note("Repeat up to 28 days in any order. Choose two routines for A/B or duplicate seven days and customize the second week. Custom day lineups, past dates and started sessions stay intact.")
    Link("Use last calendar week"){
        val monday=LocalDate.now().with(java.time.DayOfWeek.MONDAY).minusWeeks(1)
        val week=(0..6).map {n->
            val day=monday.plusDays(n.toLong()).toString()
            s.plan.firstOrNull {it.date==day}?.let {it.named?.let {name->"My · $name"}?:types[it.type]}?:"Rest"
        }
        if(week.all {it=="Rest"})msg("No workouts were planned that week")
        else {order.clear();order.addAll(week);start=monday.plusWeeks(2).toString()}
    }
    order.forEachIndexed {i,key->
        Choice("Day ${i+1} · "+start.add(i).date("EEE d MMM"),key,choices){order[i]=it}
        if(order.size>1)Link("Remove day"){order.removeAt(i)}
    }
    if(order.size<28)Link("Add day","Plus"){order.add("Rest")}
    if(order.size in 7..21)Link("Duplicate last seven days"){order.addAll(order.takeLast(7))}
    Wide("Apply rotation","Check",enabled=s.validRotation(order)){s.setRotation(order,start);save();go(1)}
}
