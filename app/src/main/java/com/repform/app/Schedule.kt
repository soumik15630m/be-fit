package com.repform.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth

val classicWeek=listOf(0,1,2,0,1,2,3)
fun Int.quantity(unit:String)="$this $unit"+if(this==1)"" else "s"
fun validWeek(week:List<Int>)=week.size==7 && week.all {it in -1..3} && week.any {it>=0}

// Keep plan indices stable. Past dates, completed workouts and the active
// workout retain their date. A day with its own lineup retains its type.
fun Store.applyWeek(week:List<Int>,from:String=today(),names:Map<Int,String> = emptyMap(),start:String?=null){
    require(week.isEmpty() || validWeek(week))
    require(names.all {(d,name)->d in week.indices && week[d]>=0 && name in savedRoutines})
    val locked=(sessions+listOfNotNull(active)).map {it.i}.filter {it>=0}.toSet()+retired
    val blocked=locked.map {plan[it].date}.toSet()
    val first=plan.indices.firstOrNull {it !in locked && plan[it].date>=from}
    split=week.toList()
    rotation=emptyList()
    weekNames.clear();weekNames.putAll(names)
    if(first==null)return
    var date=LocalDate.parse(start?:plan[first].date)
    for(i in first..plan.lastIndex){
        val p=plan[i]
        if(i in locked || p.date<from)continue
        while(date.toString() in blocked || split.getOrNull(date.dayOfWeek.value-1)==-1)date=date.plusDays(1)
        val type=if(i in dayRoutines)p.type else split.getOrNull(date.dayOfWeek.value-1)
            ?:classicWeek[(i%30+i/30%3*2)%7]
        plan[i]=p.copy(date=date.toString(),type=type,named=if(i in dayRoutines)null else names[date.dayOfWeek.value-1])
        date=date.plusDays(1)
    }
}

fun Store.nextCycle(start:String):List<Plan>{
    val c=plan.size/30
    if(rotation.isNotEmpty())return rotationDates(start).take(30).mapIndexed {i,p->p.copy(num=i+1,cycle=c)}.toList()
    if(split.isEmpty())return cycle(start,c)
    var date=LocalDate.parse(start)
    return List(30){ i->
        while(split[date.dayOfWeek.value-1]<0)date=date.plusDays(1)
        val p=Plan(split[date.dayOfWeek.value-1],date.toString(),i+1,c,weekNames[date.dayOfWeek.value-1])
        date=date.plusDays(1)
        p
    }
}

fun MainActivity.weekEditor()=open("Weekly split"){
    val week=remember {s.split.ifEmpty {classicWeek}.toMutableStateList()}
    val names=remember {mutableStateMapOf<Int,String>().apply {putAll(s.weekNames)}}
    val labels=types+"Rest"+s.visibleNames().map {"My · $it"}
    Link("Flexible rotation or alternating weeks","Repeat2"){rotationEditor()}
    Link("Copy seven days","CalendarDays"){copyWeek()}
    var start by remember {mutableStateOf(maxOf(today(),s.plan.first().date))}
    DateBox(start,"Start on or after",min=today()){start=it}
    Note("Choose one routine per weekday. Rest days leave a gap between workouts.")
    Flex {
        Chip("3 days"){names.clear();week.clear();week.addAll(listOf(0,-1,1,-1,2,-1,-1))}
        Chip("4 days"){names.clear();week.clear();week.addAll(listOf(0,1,-1,2,-1,3,-1))}
        Chip("6 days"){names.clear();week.clear();week.addAll(classicWeek.dropLast(1)+(-1))}
    }
    Gap(12)
    listOf("Monday","Tuesday","Wednesday","Thursday","Friday","Saturday","Sunday").forEachIndexed {i,day->
        PairRow {
            Txt(day,15,modifier=Modifier.weight(1f))
            Column(Modifier.weight(1f)){
                Choice("",names[i]?.let {"My · $it"}?:types.getOrNull(week[i])?:"Rest",labels){
                    if(it.startsWith("My · ")){names[i]=it.removePrefix("My · ");week[i]=0}
                    else {names.remove(i);week[i]=types.indexOf(it)}
                }
            }
        }
        Gap(6)
    }
    val count=week.count { it>=0 }
    if(count==0)Note("Choose at least one training day.")
    else Note("${count.quantity("workout")} per week. Replans upcoming unstarted days and new cycles. Individual lineups stay attached to their workout number. Past dates and started workouts stay in place.")
    Wide("Apply weekly split","Check",enabled=count>0){
        s.applyWeek(week,names=names.toMap(),start=start);save();go(1);msg("Weekly split saved")
    }
    if(s.split.isNotEmpty() || s.rotation.isNotEmpty())Wide("Restore daily rotation","RotateCcw",false){
        s.applyWeek(emptyList());save();go(1)
    }
}

fun MainActivity.calendar()=open("Workout calendar"){
    val state=app.s
    var selection by remember {mutableStateOf(LocalDate.now())}
    val month=YearMonth.from(selection)
    val offset=month.atDay(1).dayOfWeek.value-1
    val scheduled=state.plan.indices.groupBy {state.plan[it].date}
    val completed=state.sessions.map {it.i}.toSet()
    val logged=state.trainingLog().groupBy {it.date}
    fun missed(i:Int)=state.plan[i].date<today() && i !in completed && i!=state.active?.i && i !in state.retired
    val accent=LocalPalette.current.accent
    Flex {
        Round("ChevronLeft"){selection=month.minusMonths(1).atDay(1)}
        H(selection.toString().date("MMMM yyyy"),size=18)
        Round("ChevronRight"){selection=month.plusMonths(1).atDay(1)}
    }
    Gap(12)
    Flex {for(d in "MTWTFSS")Box(Modifier.weight(1f),contentAlignment=Alignment.Center){Txt(d.toString(),13,true,Sub)}}
    repeat((offset+month.lengthOfMonth()+6)/7){r->
        Row {
            repeat(7){col->
                val num=r*7+col-offset+1
                if(num !in 1..month.lengthOfMonth())Spacer(Modifier.weight(1f))
                else {
                    val d=month.atDay(num)
                    val key=d.toString()
                    val plan=scheduled[key].orEmpty()
                    val color=when {
                        plan.any {missed(it)}->Red
                        key in logged->accent
                        plan.any { it !in completed }->Ink
                        else->Sub
                    }
                    Column(Modifier.weight(1f).height(46.dp).padding(2.dp).clip(soft)
                        .background(if(selection==d)accent.copy(.14f) else Color.Transparent)
                        .clickable {selection=d}.padding(top=4.dp),horizontalAlignment=Alignment.CenterHorizontally){
                        Txt("$num",15,d==LocalDate.now(),color)
                        if(color!=Sub)Dot(color)
                    }
                }
            }
        }
    }
    Gap(8)
    Flex {
        Txt("Logged",13,true,accent)
        Txt("Missed",13,true,Red)
        Txt("Planned",13,true)
        Chip("Today"){selection=LocalDate.now()}
    }
    val monthKey=month.toString()
    val trained=logged.keys.count {it.startsWith(monthKey)}
    val missedCount=state.plan.indices.count { state.plan[it].date.startsWith(monthKey) && missed(it) }
    Note("${trained.quantity("day")} logged · $missedCount missed this month")
    Divider();Gap(12)
    val day=selection.toString()
    H(day.date("EEEE, d MMM"),size=17)
    val planned=scheduled[day].orEmpty()
    if(planned.isEmpty() && day !in logged)Note("No workout scheduled")
    for(i in planned){
        val p=state.plan[i]
        val done=state.done(i)
        if(done?.date==day)continue
        val status=when {
            i in state.retired->"Skipped · Reopen"
            done!=null->"Completed "+done.date.date()
            state.active?.i==i->"In progress"
            missed(i)->"Missed · View workout"
            else->"Planned · View workout"
        }
        Entry("Dumbbell",p.label+" · Day "+p.num,status,first=true){if(done!=null)review(done) else go(0,i=i)}
    }
    for(a in logged[day].orEmpty()){
        val title=a.label(state)
        Entry("CircleCheck",title,"${a.logged().size.quantity("set")} · ${a.volume().fmt()} kg",first=true){review(a)}
    }
    Link("Edit weekly split","CalendarDays"){weekEditor()}
}
