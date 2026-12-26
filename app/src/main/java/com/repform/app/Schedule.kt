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
    Link("Training blocks","CalendarDays"){blockPlanner()}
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
        s.applyWeek(week,names=names.toMap(),start=start);saveWithMessage("Weekly split saved");go(1)
    }
    if(s.split.isNotEmpty() || s.rotation.isNotEmpty())Wide("Restore daily rotation","RotateCcw",false){
        s.applyWeek(emptyList());save();go(1)
    }
}

fun MainActivity.calendar(){
    var selection by mutableStateOf(LocalDate.now())
    var view by mutableIntStateOf(0)
    open("Workout calendar"){
    val state=app.s
    // Keep selection when a child screen is opened.
    val month=YearMonth.from(selection)
    val offset=(month.atDay(1).dayOfWeek.value-state.weekStart+7)%7

    Tabs(listOf("Month","Week","Agenda"),view,true){view=it}
    val labels=java.time.DayOfWeek.values().map {it.getDisplayName(java.time.format.TextStyle.FULL,java.util.Locale.getDefault())}
    val automatic="System · "+labels[firstDay()-1]
    Choice("Start of week",if(state.followsWeek?: (state.weekStart==firstDay()))automatic else labels[state.weekStart-1],listOf(automatic)+labels){
        if(it==automatic)state.followsWeek=true else state.weekStart=labels.indexOf(it)+1
        save()
    }
    DateBox(selection.toString(),"Jump to date"){selection=LocalDate.parse(it)}
    val scheduled=state.plan.indices.groupBy {state.plan[it].date}
    val completed=state.sessions.map {it.i}.toSet()
    val logged=state.trainingLog().groupBy {it.date}
    fun missed(i:Int)=state.plan[i].date<today() && i !in completed && i!=state.active?.i && i !in state.retired
    val accent=LocalPalette.current.accent
    if(view==0){
    Flex {
        Round("ChevronLeft"){selection=month.minusMonths(1).atDay(1)}
        H(selection.toString().date("MMMM yyyy"),size=18)
        Round("ChevronRight"){selection=month.plusMonths(1).atDay(1)}
    }
    Gap(12)
    Flex {for(i in 0..6)Box(Modifier.weight(1f),contentAlignment=Alignment.Center){Txt(labels[(state.weekStart-1+i)%7].take(2),13,true,Sub)}}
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
                    Column(Modifier.weight(1f).heightIn(min=52.dp).padding(2.dp).clip(soft)
                        .background(if(selection==d)accent.copy(.14f) else Color.Transparent)
                        .clickable {selection=d}.padding(top=4.dp),horizontalAlignment=Alignment.CenterHorizontally){
                        Txt(if(d==selection)"[$num]" else "$num",15,d==LocalDate.now(),color)
                        Txt(state.markers(key,plan,logged[key].orEmpty()),11,true,color)
                    }
                }
            }
        }
    }
    }else{
        val start=if(view==1)selection.toString().weekOf(state.weekStart) else selection.toString()
        val span=if(view==1)7 else 30
        Flex {
            Link("Previous"){selection=selection.minusDays(span.toLong())}
            Link("Next"){selection=selection.plusDays(span.toLong())}
        }
        for(n in 0 until span){
            val date=start.add(n)
            val items=scheduled[date].orEmpty()
            val codes=state.markers(date,items,logged[date].orEmpty())
            if(view==1 || codes.isNotEmpty())Entry("CalendarDays",date.date("EEE d MMM")+" · "+codes,
                items.joinToString {state.plan[it].label}.ifEmpty {"No scheduled workout"}){selection=LocalDate.parse(date);view=0}
        }
    }
    Note("P planned · ! missed · × skipped · ✓ logged · ½ shortened · Q quick · W walk · C cardio · [ ] selected")
    Flex {
        Chip("Today"){selection=LocalDate.now()}
        Link("Export pending dates","Download"){export("plan.ics",s.ical())}
    }
    val monthKey=month.toString()
    val trained=logged.keys.count {it.startsWith(monthKey)}
    val missedCount=state.plan.indices.count { state.plan[it].date.startsWith(monthKey) && missed(it) }
    Note("${trained.quantity("day")} logged · $missedCount missed this month")
    Divider();Gap(12)
    val day=selection.toString()
    H(day.date("EEEE, d MMM"),size=17)
    val planned=scheduled[day].orEmpty()
    val extra=state.extraSessions(day)
    extra.forEach {(i,r)->Entry("Timer",clockText(r.time)+" · "+r.name,r.session.orEmpty()){sessionPreview(i)}}
    Link("Schedule another session","Plus"){editReminder(-1,day)}
    if(planned.isEmpty() && extra.isEmpty() && day !in logged)Note("No workout scheduled")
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
        Entry("Dumbbell",p.label+" · Day "+p.num,status,first=true){if(done!=null)review(done) else {val prior=modals.last();go(0,i=i);calendarReturn=prior}}
    }
    state.days[day]?.let {d->d.cardio.forEachIndexed {i,x->
        Entry("Footprints",x.kind,x.durationLabel()){editActivity(d,i)}
    }}
    for(a in logged[day].orEmpty()){
        val title=a.label(state)
        Entry("CircleCheck",title,"${a.logged().size.quantity("set")} · ${a.volume().fmt()} kg",first=true){review(a)}
    }
    Link("Edit weekly split","CalendarDays"){weekEditor()}
    }
}
