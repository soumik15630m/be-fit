package com.repform.app

import androidx.compose.runtime.*
import java.time.*
import java.time.temporal.TemporalAdjusters

internal fun String.weekOf(day:Int)=LocalDate.parse(this).with(TemporalAdjusters.previousOrSame(DayOfWeek.of(day))).toString()
internal fun Store.pending(i:Int)=!trackOnly && i in plan.indices && done(i)==null && i !in retired && active?.i!=i
internal fun Store.missedQueue(date:String=today())=plan.indices.filter {plan[it].date<date && pending(it)}.sortedBy {plan[it].date}

internal fun Store.pausePlan(returnOn:String,from:String=today()):Boolean{
    val pending=plan.indices.filter {plan[it].date>=from && pending(it)}.sortedBy {plan[it].date}
    if(pending.isEmpty() || returnOn<=from)return false
    val blocked=plan.indices.filter {it !in pending}.map {plan[it].date}.toSet()
    val offset=LocalDate.parse(returnOn).toEpochDay()-LocalDate.parse(from).toEpochDay()
    var previous=from
    for(i in pending){
        var d=maxOf(previous.add(1),plan[i].date.add(offset.toInt()))
        while(d in blocked)d=d.add(1)
        plan[i].date=d
        previous=d
    }
    if(rotation.isNotEmpty())rotationStart=rotationStart.add(offset.toInt())
    return true
}
internal fun MainActivity.pauseCalendar()=open("Pause program"){
    var date by remember {mutableStateOf(today().add(7))}
    DateBox(date,"Return date",min=today().add(1)){date=it}
    Note("Shift future unstarted dates by the length of the break. Weekdays may change. Past dates, skipped days and your current session stay in place. Workout alarms also pause during this break.")
    Wide("Pause through "+date.add(-1).date("d MMM yyyy")){
        if(s.pausePlan(date)){
            val count=(LocalDate.parse(date).toEpochDay()-LocalDate.now().toEpochDay()).toInt()
            s.prefs.excludedDates=s.prefs.excludedDates+(0 until count).map {today().add(it)}
            save();go(1)
        }else msg("No future workouts to move")
    }
}
internal fun Store.markers(date:String,planned:List<Int>,log:List<Session>):String{
    val codes=mutableListOf<String>()
    if(extraSessions(date).isNotEmpty())codes+="+"
    if(planned.any {it in retired})codes+="×"
    if(planned.any {pending(it) && date<today()})codes+="!"
    if(planned.any {pending(it) && date>=today() || active?.i==it})codes+="P"
    if(log.any {it.i!=-1 && it.outcome !in listOf("Early","Partial")})codes+="✓"
    if(log.any {it.i==-1})codes+="Q"
    if(log.any {it.outcome in listOf("Early","Partial")})codes+="½"
    val cardio=days[date]?.cardio.orEmpty()
    if(cardio.any {it.kind=="Walk"})codes+="W"
    if(cardio.any {it.kind!="Walk"})codes+="C"
    return codes.joinToString("")
}
internal fun Store.ical():String{
    val lines=mutableListOf("BEGIN:VCALENDAR","VERSION:2.0","PRODID:-//Repform//Workout plan//EN")
    val stamp=java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC).format(Instant.now())
    for(i in plan.indices.filter {pending(it)}){
        val p=plan[i]
        val name=p.label.replace("\\","\\\\").replace(",","\\,").replace(";","\\;").replace("\r","").replace("\n","\\n")
        lines+=listOf("BEGIN:VEVENT","UID:repform-$i@repform.app","DTSTAMP:$stamp",
            "DTSTART;VALUE=DATE:"+p.date.replace("-",""),"DTEND;VALUE=DATE:"+p.date.add(1).replace("-",""),
            "SUMMARY:$name","END:VEVENT")
    }
    lines+="END:VCALENDAR"
    return lines.joinToString("\r\n",postfix="\r\n"){line->
        val folded=StringBuilder()
        var count=0
        line.codePoints().forEachOrdered {cp->
            val text=String(Character.toChars(cp))
            val bytes=text.toByteArray().size
            if(count+bytes>75){folded.append("\r\n ");count=1}
            folded.append(text);count+=bytes
        }
        folded.toString()
    }
}
@Composable internal fun MissedQueue(){
    val c=app
    val missed=remember(c.revision){c.s.missedQueue()}
    if(missed.isNotEmpty())Link("Missed workouts · ${missed.size}","History"){
        c.open("Missed workouts"){
            missed.forEach {i->
                val p=c.s.plan[i]
                Entry("CalendarDays",p.label,p.date.date("d MMM yyyy")){c.schedule(i)}
                Link("Train now"){c.start(i)}
            }
        }
    }
}
internal fun Store.estimate(moves:List<Move>):Int=moves.sumOf {m->
    (0 until m.sets).sumOf {n->
        val goal=m.targets?.get(n)
        val count=(goal?.high?:m.hi)+goal?.drops.orEmpty().sumOf {it.count}
        count*(if(m.exercise.sec)1 else (goal?.tempo?:prefs.tempo).sum())*(if(m.exercise.side)2 else 1)+
            (if(n==m.sets-1)0 else goal?.rest?:m.rest?:exerciseRest[m.id]?:prefs.rest)
    }
}
internal fun Store.periodTotals(range:ClosedRange<String>):Map<String,Int>{
    val planned=plan.indices.filter {plan[it].date in range}
    val actual=trainingLog().filter {it.date in range && it.i!=-1}
    val scheduled=planned.map {scheduledMoves(it)}
    return linkedMapOf(
        "Planned sessions" to planned.size,
        "Planned sets" to scheduled.sumOf {ms->ms.sumOf {it.sets}},
        "Estimated minutes" to scheduled.sumOf {estimate(it)}/60,
        "Completed in full" to actual.count {it.i>=0 && it.outcome !in listOf("Early","Partial") && it.log.none {x->x.skip} && it.next()<0},
        "Skipped workouts" to planned.count {it in retired},
        "Partial" to actual.count {it.outcome=="Partial"},
        "Early finish" to actual.count {it.outcome=="Early"},
        "Extra workouts" to actual.count {it.i==FREE_WORKOUT},
        "Logged sets" to actual.sumOf {it.logged().size},
        "Skipped sets" to actual.sumOf {a->a.log.count {it.skip}},
        "Active minutes" to actual.sumOf {it.duration}/60
    )
}
@Composable internal fun PeriodReport(){
    val c=app
    val s=c.s
    var start by remember {mutableStateOf(today().add(-29))}
    var end by remember {mutableStateOf(today())}
    val first=today().weekOf(s.weekStart)
    Flex {
        Link("Calendar week"){start=first;end=today()}
        Link("Rolling week"){start=today().add(-6);end=today()}
        Link("30 days"){start=today().add(-29);end=today()}
    }
    DateBox(start,"From",max=end){start=it}
    DateBox(end,"Through",min=start,max=today()){end=it}
    val length=(LocalDate.parse(end).toEpochDay()-LocalDate.parse(start).toEpochDay()+1).toInt()
    val offset=if(start==first && end==today())7 else length
    val prior=start.add(-offset)..end.add(-offset)
    val current=s.periodTotals(start..end)
    val past=s.periodTotals(prior)
    val title="$start – $end vs ${prior.start} – ${prior.endInclusive}"
    Note(title+" · Plan estimates use current templates. Actuals use completion dates.")
    Note(s.coverage(start,end).joinToString("\n"))
    Link("Review log coverage"){c.checkCoverage(end)}
    val rows=current.mapValues {(name,n)->
        val before=past.getValue(name)
        "$n vs $before ("+(if(n>before)"+" else "")+(n-before)+")"
    }
    rows.forEach { (name,n)->Detail(name,n) }
    Wide("Save comparison","Download",false){
        c.export("comparison-$end.txt",title+"\n"+rows.entries.joinToString("\n"){it.key+"  "+it.value})
    }
}
