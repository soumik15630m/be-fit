package com.repform.app

import com.google.gson.Gson
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.*

val gson = Gson()
val types = listOf("Push","Pull","Legs","Light")
val focuses = listOf("Chest, shoulders & triceps","Back, biceps & forearms","Legs, glutes & core","Walking, mobility & core")
val walks = listOf(30,30,25,40)
val templates = listOf("push floor press lateral triceps plank", "row single fly curl hammer carry incline side",
    "squat rdl lunge bridge calf crunch incline plank","wall plank bird cat hip stretch").map { it.split(' ') }
val swaps = "floor incline,press wall,lateral bird,triceps wall,row super,single bird,fly super,curl bird,hammer side,carry plank,squat air,rdl hinge,lunge split,bridge bwbridge,calf bwc"
    .split(',').associate { it.substringBefore(' ') to it.substringAfter(' ') }
val measures = linkedMapOf("weight" to "Weight","waist" to "Waist","chest" to "Chest","arms" to "Arm","thighs" to "Thigh","hips" to "Hips")
fun unit(k:String) = if(k=="weight") "kg" else "cm"
fun now() = System.currentTimeMillis()
fun today() = LocalDate.now().toString()
fun String.add(n:Int) = LocalDate.parse(this).plusDays(n.toLong()).toString()
fun String.date(pattern:String="d MMM") = localDateText(LocalDate.parse(this),pattern)
fun Int.pad() = toString().padStart(2,'0')
fun Number.fmt():String = (round(toDouble()*100)/100).toString().removeSuffix(".0")
fun clock(sec:Int) = (if(sec>=3600) "${sec/3600}:" else "")+(sec/60%60).pad()+":"+(sec%60).pad()
fun days(n:Int, offset:Int=0) = (1-n..0).map { today().add(it-offset) }
fun List<Double>.mean(suffix:String) = if(isEmpty()) "—" else average().fmt()+" "+suffix

typealias Food = List<Any>
fun Food.n(i:Int) = (this[i] as Number).toDouble()
val Food.title get()=first() as String
data class Meal(val food:Food,val g:Double,val meal:String,val time:String?=null,val quick:Boolean=false,val extra:Map<String,Double>?=null)
data class Drink(val ml:Int,val time:String?,val type:String,val caffeine:Int=0)
data class Cardio(val kind:String,val min:Int,val steps:Int=0,val walkId:Long=0,val activeMs:Long=0,
    val end:Long=0,val distanceKm:Double=0.0,val note:String?=null,val timerOnly:Boolean=false,val environment:String?=null,val uncertain:Boolean=false,
    val details:Map<String,String>?=null,val track:List<Fix>?=null,val pulses:List<Pulse>?=null){
    fun millis()=if(activeMs>0)activeMs else min*60000L
    fun durationLabel()=if(activeMs>0)clock((activeMs/1000).toInt()) else "$min min"
}
data class Pic(val date:String,val data:String,val pose:String?=null,val album:String?=null)
data class Day(var weight:Double?=null,var waist:Double?=null,var chest:Double?=null,var arms:Double?=null,
    var thighs:Double?=null,var hips:Double?=null,var water:Int=0,var sleep:Double?=null,
    var quality:String="Unrated",var energy:String?=null,var sore:String="None",
    var h0:Boolean=false,var h1:Boolean=false,var h2:Boolean=false,var h3:Boolean=false,
    val meals:MutableList<Meal> = mutableListOf(),val cardio:MutableList<Cardio> = mutableListOf(),
    val readings:List<ScaleReading> = emptyList(),val tape:Map<String,Double> = emptyMap(),
    var sleepTimes:SleepTimes?=null,var ratings:Map<String,Int> = emptyMap(),
    var stepsComplete:Boolean=false,var foodComplete:Boolean=false,val drinks:MutableList<Drink> = mutableListOf()) {
    fun values() = listOf(weight,waist,chest,arms,thighs,hips)
    fun metric(k:String) = if(k=="sleep") sleep else values()[measures.keys.indexOf(k)]
    fun habits()= listOf(h0,h1,h2,h3)
    fun toggle(i:Int){ when(i){0->h0=!h0;1->h1=!h1;2->h2=!h2;3->h3=!h3} }
    fun total(i:Int) = meals.sumOf { it.food.n(i)*it.g/100 }
    fun minutes(walkOnly:Boolean=false) = (cardio.filter { !walkOnly||it.kind=="Walk" }.sumOf { it.millis() }/60000).toInt()
    fun steps()=cardio.sumOf { it.steps }
    fun level() = when {
        (sleep?:24.0) in 0.01..<6.0 || quality=="Poor" || sore=="High" || energy=="Low" -> 2
        sore=="Moderate" || (sleep?:24.0) in 0.01..<7.0 -> 1
        else -> 0
    }
}
data class Prefs(var name:String="",var height:Int=180,var sex:String="",var rest:Int=90,var accent:String="#c0fa55",
    var language:Int=0,
    var alternateUnits:Set<String> = emptySet(),
    var appearance:String="Dark",var alarmDays:String="",
    var restAlerts:Boolean=false,var workoutControls:Boolean=false,var followPlan:Boolean=false,var snooze:Int=10,
    var effortMode:String="RIR",
    var availableGear:Set<String> = emptySet(),
    var quiet:Boolean=false,var demoSpeed:Float=1f,var rack:Map<Double,Int> = emptyMap(),
    var ringUntilDismissed:Boolean=false,var cueLevel:Int=65,var buzzStyle:String="Short",var speakCountdown:Boolean=false,
    var alarmSound:String="Alarm",var alarmBuzz:Boolean=true,var snoozeLimit:Int=3,
    var excludedDates:Set<String> = emptySet(),
    var tempo:List<Int> = listOf(2,1,2),var motion:Boolean=false,var alarm:String="",var sound:Boolean=true,var voice:Boolean=false,
    var vibrate:Boolean=true,var wake:Boolean=true,var black:Boolean=false,var body:Boolean=false,var order:Boolean=false,
    var rod:Double=0.0,var plates:List<List<Double>> = listOf(listOf(2.0,4.0),listOf(3.0,4.0)),var limit:Double=10.0,var configured:Boolean=false) {
    // Counts are per end of each handle. Keep the fewest plates for each reachable weight.
    fun loads(handles:Int):Map<Double,List<Int>> {
        if(rack.isNotEmpty())return rack.filter {it.value>=handles && it.key<=limit}.toSortedMap().mapValues {emptyList()}
        var options=mapOf(rod to emptyList<Int>())
        plates.forEach { (kg,count) ->
            val next=sortedMapOf<Double,List<Int>>()
            for((load,used) in options) for(n in 0..count.toInt()/(2*handles)){
                val weight=round((load+2*kg*n)*100)/100
                if(weight>limit) break
                if((next[weight]?.sum()?:Int.MAX_VALUE)>used.sum()+n) next[weight]=used+n
            }
            options=next
        }
        return options.filterKeys { it>0 }
    }
}
data class Kit(val body:Boolean=false,val order:Boolean=false,val rod:Double=0.0,
    val plates:List<List<Double>> = Prefs().plates,val limit:Double=10.0,val configured:Boolean=false,
    val rack:Map<Double,Int> = emptyMap(),val defaults:Map<String,Double> = emptyMap(),
    val steps:Map<String,Double> = emptyMap(),val bar:Double=20.0,val collar:Double=0.0,
    val disks:List<Double> = listOf(20.0,15.0,10.0,5.0,2.5,1.25),val pairs:List<Int> = listOf(2,1,1,1,1,1),
    val gear:Set<String> = emptySet())
data class Plan(val type:Int,var date:String,val num:Int,val cycle:Int,val named:String?=null){
    val label get()=named?:types[type]
}
const val MAX_MOVES=48
internal val routineSections=listOf("Warm-up","Main work","Accessories","Cooldown")
data class Move(val id:String,val sets:Int,val lo:Int,val hi:Int,val rest:Int?=null,val pair:Boolean=false,
    val section:String?=null,val optional:Boolean=false,val load:Double?=null,val targets:Map<Int,SetGoal>?=null,val method:String?=null){
    val exercise get()=exercises.getValue(id)
    fun valid(library:Map<String,Exercise> = exercises):Boolean{
        val max=library[id]?.maxValue?:return false
        return method.orEmpty().length<=100 && (section==null || section in routineSections) && (load==null || (library.getValue(id).gear>0 && load in 0.0..100.0)) &&
            targets.orEmpty().all {(n,g)->n in 0 until sets && g.valid(library.getValue(id),this)} &&
            sets in 1..20 && lo in 1..max && hi in lo..max && (rest==null || rest in 0..900)
    }
}
fun Exercise.move()=Move(id,sets,lo,hi)
fun stockRoutine(type:Int)=templates[type].map { id->
    when {
        id=="plank" && type==2 -> exercises.getValue(id).move().copy(sets=2,hi=45)
        id=="plank" && type==3 -> Move(id,2,20,20)
        else -> exercises.getValue(id).move()
    }
}
fun validRoutine(moves:List<Move>,library:Map<String,Exercise> = exercises)=moves.size in 1..MAX_MOVES && moves.all {it.valid(library)} &&
    // Repeated movement IDs have distinct position slots.
    moves.indices.all { !moves[it].pair || moves.getOrNull(it+1)?.pair==false }
fun cycle(start:String,c:Int=0)=MutableList(30){ Plan(listOf(0,1,2,0,1,2,3)[(it+c%3*2)%7],start.add(it),it+1,c) }
data class Exercise(val id:String,val name:String,val muscles:List<String>,val sets:Int,val lo:Int,val hi:Int,
    val kg:Double,val gear:Int,val extra:String,val steps:List<String>,val mistake:String,val breath:String,val equipment:String?=null,
    val attributes:Map<String,String>?=null) {
    val sec get()='s' in extra
    val side get()='u' in extra
    val hold get()='h' in extra
}
lateinit var exercises:Map<String,Exercise>
lateinit var foods:List<Food>
fun catalog(text:String):List<Food> = gson.fromJson(text,Array<Array<Any>>::class.java).map { it.toList() }
fun readExercises(text:String)=catalog(text).map { r->
    Exercise(r.title,r[1].toString(),r[2].toString().split('/'),r.n(3).toInt(),r.n(4).toInt(),r.n(5).toInt(),
        r.n(6),r.n(7).toInt(),r[8].toString(),r[9].toString().split('|'),r[10].toString(),r[11].toString())
}.associateBy { it.id }

data class Item(val id:String,val slot:Int,var sets:Int,var lo:Int,var hi:Int,var kg:Double,var value:Int,var why:String,
    var skip:Boolean=false,var rir:Int=-1,var at:Long=0,val rest:Int?=null,var pair:Boolean=false,val drop:Boolean=false,
    var warmup:Boolean=false,var note:String?=null,var metres:Double=0.0,var restoreKg:Double?=null,
    var plannedKg:Double?=null,var plannedValue:Int?=null,var finish:String?=null,val prescription:Move?=null,
    var baseKg:Double?=null,var setIndex:Int=0,val extraWarmup:Boolean=false,
    var rightFirst:Boolean=false,var otherCount:Int?=null,var otherKg:Double?=null) {
    val e get()=exercises.getValue(id)
    fun range() = lo.toString()+(if(hi>lo)"–$hi" else "")+(if(e.sec)" sec" else " reps")+(if(e.side)" / side" else "")
    fun weight()=e.loadLabel(kg)
    fun result()=if(skip)"Skipped" else (if(drop)"Drop · " else if(warmup)"Warm-up · " else "")+(if(otherCount!=null)sideSummary() else value.toString()+(if(e.sec)"s" else "")+(if(e.gear>0)" × ${weight()}" else ""))+(if(metres>0)" · ${metres.fmt()} m" else "")+finish?.let {" · $it"}.orEmpty()
    fun planned():String?=plannedValue?.let {v->
        v.toString()+(if(e.sec)" s" else " reps")+(if(e.gear>0 && plannedKg!=null)" × "+e.loadLabel(requireNotNull(plannedKg)) else "")
    }
    fun working()=otherCount!=0 && !skip && !drop && !warmup && finish !in listOf("Partial reps","Assisted reps","Stopped early")
    fun score()=value*(if(e.gear>0 && !e.assisted)kg else 1.0)
}
data class Session(val i:Int,val items:MutableList<Item>,var pos:Int=0,val log:MutableList<Item> = mutableListOf(),
    var notes:String="",var start:Long=now(),var breaks:Long=0,var paused:Long=0,var rir:Int=-1,
    var second:Boolean=false,var tempo:Boolean=false,var resumeClock:Boolean=false,var date:String="",var duration:Int=0,
    var title:String?=null,var ended:Long=0,var location:String?=null,var outcome:String?=null,
    var resumeHold:Boolean=false,var practice:Boolean=false,var restMs:Long?=null,var restFrom:Long=0,var restUntil:Long=0,var confirmedAt:Long=0) {
    val item get()=items[pos]
    fun elapsed()=((paused.takeIf { it>0 }?:now())-start-breaks).coerceAtLeast(0).div(1000).toInt()
    fun total()=items.sumOf { it.sets }+log.count {it.drop || it.extraWarmup}
    fun logged()=log.filterNot { it.skip }
    fun sets(x:Item)=log.filter { it.slot==x.slot && !it.drop && !it.extraWarmup }
    fun partner()=when {
        item.pair -> items.getOrNull(pos+1)
        items.getOrNull(pos-1)?.pair==true -> items[pos-1]
        else -> null
    }
    fun next()=items.indexOfFirst { sets(it).size<it.sets }
    fun volume()=logged().filterNot { it.e.sec || it.e.assisted }.sumOf {it.setVolume()}
    // Return true when moving straight to the second half of a superset.
    fun record(skip:Boolean,prefs:Prefs=Prefs()):Boolean {
        if(next()<0 || sets(item).size>=item.sets)return false
        log+=item.copy(skip=skip,rir=rir,at=now())
        item.restoreKg?.let {item.kg=it;item.restoreKg=null}
        item.metres=0.0
        item.otherCount=null;item.otherKg=null;item.rightFirst=false
        item.finish=null
        second=false
        rir=-1
        item.warmup=item.prescription?.section=="Warm-up"
        item.prepareSet(sets(item).size,prefs)
        val other=partner()
        if(other!=null && sets(other).size<other.sets){
            val first=item.pair
            pos+=if(first)1 else -1
            return first
        }
        if(sets(item).size==item.sets && next()>=0) pos=next()
        return false
    }
    fun addDrop(kg:Double,reps:Int,left:Int){
        val last=log.last()
        require(!last.skip && !last.warmup && last.e.gear>0 && kg>=.1 && kg<last.kg && reps in 1..last.e.maxValue && left in -1..4)
        log+=last.copy(drop=true,otherCount=null,otherKg=null,rightFirst=false,finish=null,plannedKg=null,plannedValue=null,kg=kg,value=reps,rir=left,at=now())
    }
    fun undo(){
        val last=log.removeLastOrNull()?:return
        if(last.drop || last.extraWarmup)return
        val selected=items.first {it.slot==last.slot}
        selected.setIndex=last.setIndex;selected.lo=last.lo;selected.hi=last.hi
        selected.plannedKg=last.plannedKg;selected.plannedValue=last.plannedValue;selected.why=last.why
        pos=items.indexOfFirst { it.slot==last.slot }
        second=false
        rir=last.rir
        item.warmup=last.warmup
        item.finish=last.finish
        item.kg=last.kg
        item.restoreKg=last.restoreKg
        item.metres=last.metres
        item.rightFirst=last.rightFirst;item.otherCount=last.otherCount;item.otherKg=last.otherKg
        item.value=last.value
    }
}
data class Timer(val kind:String,var left:Double,val side:Int=0,var start:Long=now(),var initial:Double=left,var paused:Boolean=false) {
    fun seconds(time:Long=now()):Double {
        val dt=if(paused)0.0 else (time-start).coerceAtLeast(0)/1000.0
        return if(kind=="Stopwatch")left+dt else max(0.0,left-dt)
    }
    fun display()=clock(if(kind=="Stopwatch")seconds().toInt() else ceil(seconds()).toInt())
    fun toggle(){left=seconds();start=now();paused=!paused}
}
class Store {
    var clockBoot=-1
    var clockOffset=0L
    var version=1
    var startConfirmed=false
    var trackOnly=false
    val reminders=mutableListOf<Reminder>()
    val blocks=mutableListOf<TrainingBlock>()
    var quietFrom="00:00"
    var quietTo="00:00"
    var cardOrder:List<String> = emptyList()
    var hiddenCards:Set<String> = emptySet()
    var keepKeypad=false
    val healthImports=mutableMapOf<String,List<HealthReading>>()
    val watchReceipts=mutableSetOf<String>()
    val partnerBooks=mutableMapOf<String,String>()
    val personalHabits=mutableListOf<Habit>()
    val journalEntries=mutableMapOf<String,Map<String,String>>()
    var plan=cycle(today())
    var split:List<Int> = emptyList()
    var followsWeek:Boolean?=null
    var weekStart=1
        get()=if(followsWeek?: (field==1))firstDay() else field
        set(value){field=value;followsWeek=false}
    val weekNames=mutableMapOf<Int,String>()
    var rotation:List<String> = emptyList()
    var rotationStart=""
    val pinnedRoutines=mutableSetOf<String>()
    val archivedRoutines=mutableSetOf<String>()
    val folders=mutableMapOf<String,String>()
    val retired=mutableSetOf<Int>()
    val sessions= mutableListOf<Session>()
    // Standalone sets contribute to strength and volume without consuming a plan day.
    val quickLogs=mutableListOf<Session>()
    var compactLog=false
    var stepGoal=0
    var weeklyMinutes=0
    var strideCm=0
    var fluidGoal=0
    var widgetMode="Compact"
    var widgetPrivate=false
    var widgetMl=250
    var bottles=listOf(150,250,350,500)
    var lastDrink:Drink?=null
    var targets=listOf(0,0,0,0)
    var trainingTargets:List<Int> = emptyList()
    val savedMeals=mutableMapOf<String,List<Meal>>()
    val plannedMeals=mutableMapOf<String,MutableList<Meal>>()
    val favoriteFoods=mutableSetOf<String>()
    var walkGoal:WalkGoal?=null
    var walkMode="Outdoor"
    var autoPause=false
    var timedWalk:Walk?=null
    val savedRoutines=mutableMapOf<String,List<Move>>()
    val goals=mutableMapOf<String,MetricGoal>()
    val days= mutableMapOf<String,Day>()
    val barcodes=mutableMapOf<String,String>()
    val labels=mutableMapOf<String,FoodLabel>()
    val batches=mutableMapOf<String,Batch>()
    val units=mutableMapOf<String,Portion>()
    val recipes=mutableListOf<Food>()
    val pics=mutableListOf<Pic>()
    val custom=mutableMapOf<String,Double>()
    val cues=mutableMapOf<String,String>()
    val machineSetup=mutableMapOf<String,List<String>>()
    val exerciseRest=mutableMapOf<String,Int>()
    val increments=mutableMapOf<String,Double>()
    val successes=mutableMapOf<String,Int>()
    val weightFirst=mutableSetOf<String>()
    val loadChoices=mutableMapOf<String,LoadChoice>()
    var undoLoads:BulkLoads?=null
    var barMass=20.0
    var collarMass=0.0
    var barPlates=listOf(20.0,15.0,10.0,5.0,2.5,1.25)
    var barPairs=listOf(2,1,1,1,1,1)
    val noteHistory=mutableMapOf<String,MutableList<String>>()
    val myExercises=mutableMapOf<String,Exercise>()
    val favorites=mutableSetOf<String>()
    val preferredMoves=mutableMapOf<String,String>()
    val excludedMoves=mutableSetOf<String>()
    val avoidUntil=mutableMapOf<String,String>()
    val archived=mutableSetOf<String>()
    val versions=mutableMapOf<String,MutableList<TemplateVersion>>()
    val routines=mutableMapOf<Int,List<Move>>()
    val dayRoutines=mutableMapOf<Int,List<Move>>()
    var active:Session?=null
    var timer:Timer?=null
    var hold:Timer?=null
    var countdown:Timer?=null
    var rounds=0
    var stopwatch:Timer?=null
    val laps=mutableListOf<Double>()
    var intervalClock:Timer?=null
    var runningIntervals:Intervals?=null
    val intervalPresets=mutableMapOf<String,Intervals>()
    var prefs=Prefs()
    var atGym=false
    var otherKit=Kit()
    var muteRecords=false
    var profileName=""
    val profiles=mutableMapOf<String,Kit>()
    fun switchKit()=selectProfile(if(atGym)"Home" else "Gym")
    var alerted=""
    fun day(date:String=today())=days.getOrPut(date){ Day() }
    fun done(i:Int)=sessions.find { it.i==i }
    fun current():Int {
        active?.takeIf {it.i>=0}?.let { return it.i }
        val finished=sessions.mapTo(hashSetOf()){ it.i }
        finished.addAll(retired)
        if(split.isNotEmpty() || rotation.isNotEmpty()){
            val date=today()
            plan.indices.filter {it !in finished && plan[it].date>=date}.minByOrNull {plan[it].date}?.let {return it}
        }
        return plan.indices.filter {it !in finished}.minByOrNull {plan[it].date}?:plan.lastIndex
    }
    fun streak(date:String=today()):Int {
        val completed=sessions.filter {it.date<=date}.map {it.i}.toSet()
        return plan.indices.filter {it !in retired && (plan[it].date<date || (plan[it].date==date && it in completed))}
            .sortedByDescending {plan[it].date}.takeWhile {it in completed}.size
    }
    fun scheduledMoves(i:Int)=dayRoutines[i]?:plan[i].named?.let {savedRoutines[it]}?:routine(plan[i].type)
    fun shift(i:Int,date:String):Boolean {
        val fixed=(sessions+listOfNotNull(active)).map { it.i }.filter {it>=0}.toSet()+retired
        val blocked=fixed.map { plan[it].date }.toSet()
        val prev=(i-1 downTo 0).firstOrNull { it !in fixed }
        if(i in fixed||date in blocked||prev!=null && date<=plan[prev].date)return false
        val offset=(LocalDate.parse(date).toEpochDay()-LocalDate.parse(plan[i].date).toEpochDay()).toInt()
        var last=""
        for(j in i..plan.lastIndex) if(j !in fixed) {
            var d=plan[j].date.add(offset)
            if(d<=last)d=last.add(1)
            while(d in blocked)d=d.add(1)
            plan[j].date=d
            last=d
        }
        return true
    }
    fun trainingLog()=(sessions+quickLogs).sortedWith(compareBy({it.date},{it.log.lastOrNull()?.at?:it.start}))
    // Include in-progress sets in the weight log without feeding them back into progression.
    fun recentLifts()=(sessions+quickLogs+listOfNotNull(active))
        .flatMap { it.logged() }.filter { it.e.gear>0 }.asReversed()
        .sortedByDescending { it.at }.groupBy { it.id }

    fun nextLift(id:String):Item {
        active?.let { a->
            a.items.firstOrNull { it.id==id && a.sets(it).size<it.sets }?.let { return it }
        }
        val completed=sessions.mapTo(hashSetOf()) { it.i }
        for(i in plan.indices){
            if(i==active?.i || i in completed || i in retired)continue
            val moves=scheduledMoves(i)
            moves.firstOrNull { it.id==id }?.let { return guide(id,move=it) }
        }
        return guide(id)
    }
    fun history(id:String)=trainingLog().mapNotNull { a->a.logged().filter { it.id==id }.takeIf { it.isNotEmpty() }?.let { a to it } }
    fun guide(id:String,slot:Int=0,move:Move?=null,adjust:Boolean=true,ignoreChoice:Boolean=false):Item {
        val e=exercises.getValue(id)
        val target=move?:e.move()
        val work=evidence(id)
        val source=work.basis()
        val last=source?.second.orEmpty()
        val prev=last.groupBy {it.kg}.maxWithOrNull(compareBy({it.value.size},{it.key}))?.value?.last()
        val low=adjust && day().readiness(e)>0
        val key=loadKey(id)
        val threshold=if(key in weightFirst)target.lo else target.hi
        val required=successes[key]?:1
        val throughSource=work.takeWhile {it!==source}+listOfNotNull(source)
        val streak=throughSource.asReversed().takeWhile {(_,rows)->
            rows.size>=max(2,rows.first().sets) && rows.all {it.value>=threshold && it.rir>=2 && it.kg==prev?.kg}
        }.size
        val returning=source!=null && source.first.date.isNotEmpty() && source.first.date<today().add(-28)
        val choice=loadChoices[key]?.takeIf { !ignoreChoice && target.load==null &&
            (it.through?.let {end->today()<=end}?:((work.lastOrNull()?.first?.start?:0L)==it.source)) }
        val up=target.load==null && choice==null && !returning && prev!=null && prev.kg>0 && streak>=required &&
            !low && id !in custom && !e.assisted
        val goal=target.load?:choice?.kg?:custom[id]?:prev?.kg?:e.kg
        val limit=e.limit(prefs)
        var kg=goal.coerceAtMost(limit)
        var value=prev?.let { (it.value+if(!low&&it.rir>=2){ if(e.sec)5 else 1 }else 0).coerceIn(target.lo,target.hi) }?:target.lo
        var why=if(prev==null)"Start with a comfortable load. Leave 2–3 reps in reserve." else "Based on your last session. Repeat with steady form."
        if(prev?.rir==0 && !e.sec){ value=max(1,prev.value-1);why="You had no reps left. Try fewer reps or a lighter weight." }
        if(id in custom)why="Using your fixed weight."
        if(e.dumbbell && prefs.configured){
            val options=prefs.loads(e.gear).keys
            kg=options.lastOrNull { it<=goal }?:0.0
            if(up){
                val next=options.firstOrNull { it>goal && it<=goal*1.15 && it>=goal+(increments[id]?:0.0) }
                if(next!=null){kg=next;value=target.lo;why="Try the next small increase if comfortable."}
                else why="No small increase available. Keep this load and slow the lowering phase."
            }
            if(kg==0.0)why="No balanced load at this weight. Rehearse unloaded or choose a replacement."
        } else if(up) {
            kg=min(limit,increments[id]?.let {round((goal+it)*1000)/1000}?: (round(goal*105)/100));value=target.lo
            why=if(kg>goal)"Optional 5% increase. Check your available plates before lifting." else "At your configured limit. Maintain control and repeat the load."
        }
        val scores=throughSource.map { it.second.maxOf(Item::score) }
        if(id !in custom && !up && streak in 1 until required)why="Successful sessions · $streak of $required. Repeat the load."
        if(source!=null && throughSource.size>1 && last.maxOf {it.value}>throughSource.dropLast(1).maxOf {it.second.maxOf {x->x.value}})
            why="New rep best. "+why
        if(!up && scores.size>=4 && scores.takeLast(3).max()<=scores.dropLast(3).max())why="Three sessions without a new best. Check technique, sleep and effort before adding load."
        if(prev!=null && last.any {it.value<target.lo} && id !in custom){
            value=target.lo;why="Below the target range. Review a lighter load before the next set."
        }
        if(returning){value=target.lo;why="More than four weeks away. Recheck the load and start at the low end."}
        if(low){value=target.lo;why="Your check-in suggests keeping this easy. Stay at a comfortable weight or take a rest."}
        if(up && kg>goal)why="All sets reached $threshold with 2+ left for $streak sessions. Try ${kg.fmt()} kg, up from ${goal.fmt()} kg."
        if(id in custom && kg!=goal)why="Requested ${goal.fmt()} kg · available ${kg.fmt()} kg with this equipment."
        if(e.assisted)why="Log assistance supplied by the machine. Less support for the same reps is progress."
        if(choice!=null){
            if(choice.action=="Easy week")value=target.lo
            why=choice.action+" · "+kg.fmt()+" kg"+(choice.through?.let {" through $it"}?:" until the next session")
        }
        if(target.load!=null)why=if(kg==target.load)"Programmed for this slot." else "Programmed ${target.load.fmt()} kg · adjusted to your equipment."
        return Item(id,slot,target.sets,target.lo,target.hi,kg,value,why,rest=target.rest,plannedKg=kg,plannedValue=value,
            prescription=target,warmup=target.section=="Warm-up",baseKg=kg).apply {prepareSet(0,prefs)}
    }
    fun setDefault(e:Exercise,kg:Double?) {
        require(e.gear>0)
        if(kg==null) custom.remove(e.id) else {
            require(kg in .1..e.limit(prefs) && (!e.dumbbell || !prefs.configured || kg in prefs.loads(e.gear)))
            custom[e.id]=kg
        }
        loadChoices.remove(loadKey(e.id))
        active?.let { a->
            for(x in a.items) if(x.id==e.id && a.sets(x).size<x.sets) {
                val target=guide(e.id,move=x.prescription?:Move(x.id,x.sets,x.lo,x.hi,x.rest))
                target.prepareSet(x.setIndex,prefs)
                x.baseKg=target.baseKg;x.kg=target.kg
                x.why=target.why
            }
        }
    }

    fun logLift(e:Exercise,date:String,kg:Double,value:Int,count:Int,rir:Int,metres:Double=0.0) {
        require(metres in 0.0..999999.0)
        require(kg in 0.0..100.0 && (e.gear>0 || kg==0.0) && count in 1..20 && rir in -1..4)
        require(value in 1..e.maxValue && LocalDate.parse(date).toString() in "2000-01-01"..today())
        val stamp=if(date==today())now() else LocalDate.parse(date).atTime(java.time.LocalTime.now())
            .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val x=Item(e.id,0,count,e.lo,e.hi,kg,value,"Quick log",rir=rir,at=stamp,metres=metres)
        quickLogs+=Session(-1,mutableListOf(x),log=MutableList(count){x.copy()},start=stamp,date=date,rir=rir,location=locationName())
    }
    fun routine(type:Int)=routines[type]?:stockRoutine(type)

    fun saveRoutine(type:Int,dayIndex:Int?,moves:List<Move>?) {
        require(type in types.indices && (moves==null || validRoutine(moves)))
        if(dayIndex==null){
            checkpoint("type/$type",routines[type],moves)
            if(moves==null)routines.remove(type) else routines[type]=moves.toList()
        }else{
            require(dayIndex in plan.indices && active?.i!=dayIndex && done(dayIndex)==null)
            plan[dayIndex]=plan[dayIndex].copy(type=type,named=null)
            if(moves==null)dayRoutines.remove(dayIndex) else dayRoutines[dayIndex]=moves.toList()
        }
    }

    fun lineup(i:Int,adjust:Boolean=plan[i].date==today()):MutableList<Item> {
        (active?.takeIf { it.i==i }?:done(i))?.let { return it.items }
        val p=plan[i]
        val customOrder=i in dayRoutines || p.type in routines || p.named!=null
        val moves=scheduledMoves(i)
        val ids=moves.map { it.id }
        val substitutes=mutableSetOf<String>()
        val list=moves.mapIndexedNotNull { slot,move->
            val blocked=avoiding(move.id)
            val sub=if(blocked)preferredMoves[move.id]?.takeIf {available(exercises.getValue(it))}
                ?:return@mapIndexedNotNull null else if(prefs.body)swaps[move.id] else null
            if(sub!=null && avoiding(sub))return@mapIndexedNotNull null
            if(sub!=null && (sub in ids || !substitutes.add(sub)))return@mapIndexedNotNull null
            // A substitute may use seconds instead of reps. Use its own range.
            val target=if(sub==null)move else {
                val e=exercises.getValue(sub)
                if(blocked && e.sec==move.exercise.sec && e.side==move.exercise.side)move.copy(id=sub,load=null,targets=null)
                else e.move().copy(rest=move.rest,section=move.section,optional=move.optional)
            }
            guide(target.id,slot,target,adjust).apply {
                if(!customOrder && p.num<=7 && e.gear>0)sets=min(2,sets)
                if(adjust && day().readiness(e)==2)sets=1
            }
        }
        list.zipWithNext { a,b->a.pair=moves[a.slot].pair && b.slot==a.slot+1 }
        return (if(prefs.order && !customOrder)order(list) else list).toMutableList()
    }
    private fun order(list:List<Item>):List<Item>{
        val weighted=list.filter { it.kg>0 }
        if(!prefs.configured || prefs.rack.isNotEmpty() || weighted.size<2)return list.sortedByDescending { it.kg }
        val blank=prefs.plates.map { 0 }
        val loads=weighted.associateWith { prefs.loads(it.e.gear)[it.kg]?:blank }
        var best=Int.MAX_VALUE
        var result=weighted
        fun search(left:List<Item>,used:List<Item>,a:List<Int>,b:List<Int>,cost:Int){
            if(cost>=best)return
            if(left.isEmpty()){best=cost;result=used;return}
            for(x in left){
                val plates=loads.getValue(x)
                val other=if(x.e.gear==2)plates else b
                search(left-x,used+x,plates,other,cost+a.indices.sumOf { abs(a[it]-plates[it])+abs(b[it]-other[it]) })
            }
        }
        search(weighted,emptyList(),blank,blank,0)
        val it=result.iterator()
        return list.map { x->if(x.kg>0)it.next() else x }
    }
}

data class Walk(val id:Long,val steps:Int,val baseline:Int=-1,val date:String=today(),val paused:Long=0,
    val breaks:Long=0,val reading:Long=0,val timerOnly:Boolean=false,val environment:String?=null,
    val autoPause:Boolean=false,val movingAt:Long=0,
    val zoneId:String?=java.time.ZoneId.systemDefault().id,val dayTimes:Map<String,Long>?=null,
    val daySteps:Map<String,Int>?=null,val uncertain:Boolean=false,val interrupted:Boolean=false,
    val goal:WalkGoal?=null,val goalMark:Double=0.0,val gps:Boolean=false,val heart:Boolean=false,
    val track:List<Fix>?=null,val pulses:List<Pulse>?=null,val resumedAt:Long=0){
    fun idleMs(time:Long)=if(autoPause && movingAt>0)(time-movingAt-60000).coerceAtLeast(0) else 0L
    fun activeMs(time:Long=now()):Long{
        val until=if(paused>0)paused else time
        return (until-id-breaks-idleMs(until)).coerceAtLeast(0)
    }
    fun recover():Walk{
        if(paused>0)return copy(interrupted=true)
        val last=maxOf(id,reading,movingAt,id+breaks,resumedAt,track?.lastOrNull()?.at?:0L,pulses?.lastOrNull()?.at?:0L)
        return checkpointDay(last).copy(interrupted=true,paused=last,baseline=-1)
    }
    fun acceptsCommand(walkId:Long,expectedPause:Long,expectedResume:Long=0)=
        walkId==id && paused==expectedPause && resumedAt==expectedResume
    fun sample(raw:Int,detector:Boolean,time:Long):Walk{
        if(paused>0 || time<resumedAt || time<reading)return this
        if(time<id || time<movingAt){
            // A cached boot total can seed a new walk, never a resumed one.
            return if(!detector && resumedAt==0L && baseline<0)count(raw) else this
        }
        val w=checkpointDay(time)
        val next=if(detector)w.copy(steps=steps+1) else w.count(raw)
        if(next.steps==steps)return next.copy(reading=time)
        return next.copy(reading=time,movingAt=time,breaks=breaks+idleMs(time))
    }
    fun toggle(time:Long=now())=if(paused==0L)checkpointDay(time).copy(paused=time)
        else copy(interrupted=false,paused=0,breaks=breaks+idleMs(paused)+(time-paused).coerceAtLeast(0),baseline=-1,reading=0,movingAt=time,resumedAt=time)
            .checkpointResume(paused,time)
    private fun checkpointResume(from:Long,to:Long):Walk{
        val extra=copy(movingAt=from).checkpointDay(to)
        val pausedTotal=(from-id-breaks+(to-from)).coerceAtLeast(0)
        return copy(dayTimes=extra.dayTimes?.mapValues {(d,ms)->dayTimes?.get(d)?:pausedTotal},daySteps=extra.daySteps)
    }
    fun entry(time:Long=now()):Cardio {
        val ms=activeMs(time).coerceAtLeast(1)
        return Cardio("Walk",(ms/60000).toInt(),steps,id,ms,time.coerceAtLeast(id+1),timerOnly=timerOnly,environment=environment,uncertain=uncertain,
            track=track,pulses=pulses).segment(id,time+1)
    }
    // Android reports a device-wide total since boot. The first sample sets zero.
    fun count(raw:Int)=copy(steps=steps+if(baseline<0)0 else (raw-baseline).coerceAtLeast(0),baseline=raw)
}

val Exercise.maxValue get()=if(sec)3600 else 300
val Exercise.dumbbell get()=gear>0 && equipmentName=="Dumbbell"
fun Exercise.limit(p:Prefs)=if(dumbbell)p.limit else 100.0
val Exercise.assisted get()=equipmentName=="Assisted"
val Exercise.loadUnit get()=when{
    assisted->"Assistance (kg)"
    equipmentName=="Added weight"->"Added (kg)"
    gear==2->"Per hand (kg)"
    dumbbell->"One dumbbell (kg)"
    else->"Combined load (kg)"
}
fun Exercise.loadLabel(kg:Double)=when {
    assisted->kg.fmt()+" kg assistance"
    equipmentName=="Added weight"->kg.fmt()+" kg added"
    equipmentName=="Cardio"->"Cardio"
    gear==0 -> "Bodyweight"
    kg==0.0 -> "Unloaded"
    else -> kg.fmt()+" kg "+if(gear==2)"each" else "total"
}
