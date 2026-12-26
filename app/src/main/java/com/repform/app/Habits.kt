package com.repform.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.LocalDate

internal val journals=mapOf(
    "Personal" to listOf("Personal context","Mood","Reflection"),
    "Endurance" to listOf("Route and terrain","Splits and pace","Conditions and stops"),
    "Race" to listOf("Event and target","Preparation","Race rehearsal and results"),
    "Sport" to listOf("Sport and skill","Drills and rounds","What to practice next")
)
internal val journalKeys=journals.values.flatten()
data class Habit(val name:String,val days:Set<Int>,val target:Int,val archived:Boolean=false,
    val amounts:MutableMap<String,Int> = mutableMapOf(),val targets:MutableMap<String,Int> = mutableMapOf()){
    fun due(date:String)=LocalDate.parse(date).dayOfWeek.value-1 in days
    fun met(date:String)=(amounts[date]?:0)>=(targets[date]?:target)
    fun record(date:String,n:Int?){
        if(n==null){amounts.remove(date);targets.remove(date)}
        else {amounts[date]=n;targets.putIfAbsent(date,target)}
    }
    fun streak(end:String=today()):Int{
        val start=amounts.keys.minOrNull()?:return 0
        var date=end
        var count=0
        while(date>=start){
            if(due(date) && amounts[date]!=-1){
                if(met(date))count++ else if(date!=end)break
            }
            date=date.add(-1)
        }
        return count
    }
}
internal fun MainActivity.habitEditor(index:Int=-1)=open("Habit settings"){
    val old=s.personalHabits.getOrNull(index)
    var name by remember {mutableStateOf(old?.name.orEmpty())}
    var days by remember {mutableStateOf(old?.days?:weekLabels.indices.toSet())}
    var target by remember {mutableStateOf(old?.target?.toString()?:"1")}
    val unique=name.isNotBlank() && s.personalHabits.withIndex().none {(i,h)->i!=index && h.name.equals(name.trim(),true)}
    Input("Habit",name,issue=if(!unique)"Choose a unique name" else null){name=it}
    Input("Daily quantity",target,true,issue=target.whole(1,999999)){target=it}
    Note("Choose weekdays. Changing the schedule recalculates streaks. Logged dates keep their original quantity goal.")
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        weekLabels.forEachIndexed {i,label->Chip(label,i in days){days=if(i in days)days-i else days+i}}
    }
    Wide("Save habit",enabled=unique && target.toIntOrNull() in 1..999999 && days.isNotEmpty()){
        if(old==null)s.personalHabits.add(Habit(name.trim(),days,target.toInt()))
        else s.personalHabits[index]=old.copy(name=name.trim(),days=days,target=target.toInt())
        save();back()
    }
    if(old!=null)Link(if(old.archived)"Restore habit" else "Archive habit"){
        s.personalHabits[index]=old.copy(archived=!old.archived);save();back()
    }
}

internal fun MainActivity.habitDay(h:Habit,date:String)=open(h.name){
    var n by remember {mutableStateOf(h.amounts[date]?.takeIf {it>=0}?.toString()?:"0")}
    Detail(date.date("EEE d MMM yyyy"),"Goal ${h.targets[date]?:h.target}")
    Input("Completed",n,true,issue=n.whole(0,999999)){n=it}
    fun put(value:Int?){h.record(date,value);save();back()}
    Wide("Save quantity",enabled=n.toIntOrNull() in 0..999999){put(n.toInt())}
    Link("Mark done"){put(h.targets[date]?:h.target)}
    Link("Not applicable · skip in streak"){put(-1)}
    Link("Clear entry"){put(null)}
}

internal fun MainActivity.habitGrid(){
    var end by mutableStateOf(today())
    open("Weekly habits"){
        val store=app.s
        val start=end.weekOf(store.weekStart)
        DateBox(end,"Week containing",max=today()){end=it}
        Note("Tap a day to edit. ✓ met goal, — unscheduled, N/A skipped, · missing. Streaks count scheduled days through today.")
        store.personalHabits.forEachIndexed {index,h->
            Link(h.name+" · "+if(h.archived)"Archived" else h.streak().quantity("day")){habitEditor(index)}
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                for(i in 0..6){
                    val date=start.add(i)
                    val n=h.amounts[date]
                    val label=when {n==-1->"N/A";h.met(date)->"✓";n!=null->n.toString();!h.due(date)->"—";else->"·"}
                    Chip(date.date("EEE d")+" "+label,h.met(date)){if(date<=today())habitDay(h,date) else msg("Choose today or earlier")}
                }
            }
        }
        Link("Create habit","Plus"){habitEditor()}
    }
}
@Composable internal fun PersonalHabits(){
    val c=app
    val day=today()
    c.s.personalHabits.filter {!it.archived && it.due(day)}.forEach {h->
        val value=if(h.amounts[day]==-1)"N/A" else "${h.amounts[day]?:0} / ${h.targets[day]?:h.target}"
        Entry(if(h.met(day))"CircleCheck" else "Circle",h.name,value){c.habitDay(h,day)}
    }
    Link("Weekly habits & goals","CalendarDays"){c.habitGrid()}
    Link("Private journal","BookOpen"){c.journal()}
}
internal fun MainActivity.journal()=open("Private journal"){
    var date by remember {mutableStateOf(today())}
    var section by remember {mutableStateOf("Personal")}
    val drafts=remember {mutableStateMapOf<String,Map<String,String>>()}
    Note("Hidden until revealed. Local recovery copies include these fields. Portable backups omit them unless you explicitly include them. This is not an app lock.")
    DateBox(date,max=today()){date=it}
    key(date){

        Choice("Journal",section,journals.keys.toList()){section=it}
        val dates=s.journalEntries.filterValues {entry->entry.keys.any {it in journals.getValue(section)}}.keys.sortedDescending()
        dates.firstOrNull {it<date}?.let {prior->Link("Previous entry · $prior"){date=prior}}
        dates.lastOrNull {it>date}?.let {next->Link("Next entry · $next"){date=next}}
        for(label in journals.getValue(section))key(label){
            var visible by remember {mutableStateOf(false)}
            Tick("Show $label",visible){visible=it}
            val content=drafts[date]?:s.journalEntries[date].orEmpty()
            if(visible)Input(label,content[label].orEmpty(),multi=true){drafts[date]=content+(label to it.take(2000))}
        }
    }
    Wide("Save journal"){
        for((day,fields) in drafts){
            val values=fields.filterValues {it.isNotBlank()}
            if(values.isEmpty())s.journalEntries.remove(day) else s.journalEntries[day]=values
        }
        save();back()
    }
}
