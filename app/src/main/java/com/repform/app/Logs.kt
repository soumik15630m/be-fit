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
import kotlin.math.*

fun Store.measurements(k:String)=days.toSortedMap().mapNotNull { (date,d)->d.metric(k)?.takeIf { it>0 }?.let { date to it } }
fun Store.week(k:String,offset:Int=0)=days(7,offset).mapNotNull {days[it]?.metric(k)?.takeIf { n->n>0 }}
@Composable fun QuickWalk(){
    val c=app
    val w=WalkService.current?:c.s.timedWalk
    val phone=c.phoneTotal()
    val sensor=remember {c.stepSensor()!=null}
    val steps=c.s.day().steps()+(w?.stepsOn(today())?:0)
    Flex(Modifier.clip(shape).background(theme.panel).border(1.dp,theme.line,shape).padding(10.dp)){
        Row(Modifier.weight(1f).clickable {c.log("cardio")}.padding(4.dp),verticalAlignment=Alignment.CenterVertically){
            Icon("Footprints",21,theme.accent);Space(9)
            Column {
                val reading=c.healthSteps[today()]
                if(phone!=null && c.shielded("phoneGoal") && !c.preferHealth)Txt("$phone steps · Phone",15,true)
                if(c.preferHealth && reading!=null)Txt("${reading.first} steps · Health Connect",15,true)
                Txt("$steps steps · Repform",if(c.preferHealth)13 else 15,true)
                if(reading!=null)Txt("Health Connect · ${reading.first} since midnight through "+stampTime(reading.second),12,color=Sub)
                if(w!=null){
                    c.tick
                    Txt(w.status(),13,color=Sub)
                }else Txt("Walks logged today · Add manually",12,color=Sub)
            }
        }
        when {
            w!=null->Btn("Stop & save",icon="CircleStop",start=true){c.stopWalk()}
            sensor->Chip("Start walk",true){c.track()}
            else->Chip("Start timer",true){c.timerWalk()}
        }
    }
    if(c.s.stepGoal>0){
        val source=dailyGoal(steps,phone,c.healthSteps[today()]?.first,c.preferHealth,c.shielded("phoneGoal"))
        Gap(6);Bar(source,c.s.stepGoal)
        Txt("${(c.s.stepGoal-source).coerceAtLeast(0)} steps left · ${c.s.stepGoal} goal · ${c.s.stepPace(source)}",13,color=Sub)
    }
    if(WalkService.error.isNotEmpty())Txt(WalkService.error,13,color=Red)
}
@Composable fun WalkControls(){
    val c=app
    val w=WalkService.current?:c.s.timedWalk
    val steps=c.s.day().steps()
    if(w!=null){
        c.tick
        w.goalText()?.let {Note(it)}
        if(w.gps)Detail("GPS",if(w.track.isNullOrEmpty())"Waiting for signal" else w.track.trackKm().fmt()+" km")
        if(w.heart)Detail("Device heart rate",w.pulses?.lastOrNull()?.takeIf {now()-it.at<15000}?.let {"${it.bpm} bpm"}?:"No signal")
        Detail(w.status(),clock((w.activeMs()/1000).toInt()))
        if(w.reading>0)Txt("Last reading · "+java.time.Instant.ofEpochMilli(w.reading).atZone(java.time.ZoneId.systemDefault()).toLocalTime().toString().take(8),13,color=Sub)
        PairRow {
            Btn(if(w.paused!=0L)"Resume" else "Pause",Modifier.weight(1f),primary=false){c.walkCommand(WalkService.TOGGLE)}
            Btn("Stop & save",Modifier.weight(1f)){c.stopWalk()}
        }
        Link("Discard walk",color=Red){
            c.open("Discard this walk?"){Wide("Discard",primary=false){c.walkCommand(WalkService.DISCARD);c.back()}}
        }
    }else{
        Link(c.s.walkGoal?.let {"Walk goal · ${it.amount} ${it.unit.lowercase()}"}?:"Set a walk goal"){c.walkGoalEditor()}
        Detail("Repform steps today",steps)
        if(c.stepSensor()!=null){
            Wide("Start walk","Footprints",false){c.track()}
            Link("Walk with GPS or heart rate"){c.sensorChoices()}
            Note("Tracking continues with the screen locked. Allow notifications to stop and save without reopening Repform.")
        }else Note("No step sensor detected. Time your walk or add minutes and steps manually.")
        Link("Start a timer-only walk","Timer"){c.timerWalk()}
        if(WalkService.error!="")Note(WalkService.error)
    }
    Link("Walk history & goals","History"){c.activityHistory()}
    PhoneSteps()
}
fun MainActivity.log(kind:String,initial:String=today())=open(when(kind){"weight"->"Measurements";"cardio"->"Walking & cardio";"sleep"->"Readiness";else->"Water"}){
    var date by remember { mutableStateOf(initial) }
    val d=app.s.day(date)
    if(kind=="cardio")WalkControls()
    Link("Review log completeness"){checkCoverage(date)}
    Gap(10);DateBox(date,max=today()){date=it};Gap(13)
    fun submit(){save();back()}
    key(date){
        when(kind){
            "weight"->{
                val values=remember { d.values().map { it?.fmt().orEmpty() }.toMutableStateList() }
                var selected by remember {mutableStateOf(false)}
                var time by remember {mutableStateOf(clockNow())}
                var source by remember {mutableStateOf("")}
                var context by remember {mutableStateOf("")}
                var note by remember {mutableStateOf("")}
                val tape=remember {mutableStateMapOf<String,String>().apply {s.tapeKeys().forEach {put(it,d.tape[it]?.fmt().orEmpty())}}}
                measures.entries.chunked(2).forEachIndexed { r,row->
                    PairRow { row.forEachIndexed { j,(key,label)->
                        val i=r*2+j
                        Column(Modifier.weight(1f)){Input("$label (${unit(key)})",values[i],true,next=true,issue=values[i].amount(1.0,700.0,true)){values[i]=it;if(i==0)selected=false}}
                    }};Gap(13)
                }
                Note("Use consistent conditions. For a waist estimate, measure just above the hip bones after an easy exhale.")
                ScaleLog(d){values[0]=it.fmt();selected=true}
                var another by remember {mutableStateOf(false)}
                if(!selected && values[0].isNotBlank()){
                    Tick("Record another weigh-in even at the same weight",another){another=it}
                    Input("Reading time (HH:mm)",time,issue=time.timeError()){time=it}
                    Input("Source · optional",source){source=it}
                    Input("Context · travel, after training…",context){context=it}
                    Input("Weigh-in note",note,multi=true){note=it}
                }
                TapeEditor(tape)
                val ok=(values+tape.values).all {it.isEmpty() || (it.toDoubleOrNull()?:0.0) in 1.0..700.0} && (selected || values[0].isEmpty() || validClock(time))
                if(!ok)Note("Use 1–700 for each measurement or leave blank. Check the time in HH:mm format.")
                var confirming by remember {mutableStateOf(false)}
                fun saveReadings(){
                    val v=values.map { it.toDoubleOrNull() }
                    fun commit(){
                        val kg=v[0]
                        val record=if(kg!=null && !selected && (kg!=d.weight || another || source+context+note!=""))
                            ScaleReading(kg,time,source,context,note) else null
                        s.days[date]=d.withReading(kg,record).copy(waist=v[1],chest=v[2],arms=v[3],thighs=v[4],hips=v[5],
                            tape=tape.filterValues {it.isNotEmpty()}.mapValues {it.value.toDouble()})
                        submit()
                    }
                    val jumps=s.largeChanges(date,v)
                    if(jumps.isEmpty() || confirming)commit() else confirming=true
                }
                Wide("Save measurements",enabled=ok){saveReadings()}
                if(confirming)androidx.compose.ui.window.Dialog(onDismissRequest={confirming=false}){
                    Panel("Check changed measurements"){
                        Note("These values changed by at least 10%. Check the units and decimal point.")
                        s.largeChanges(date,values.map {it.toDoubleOrNull()}).forEach {Note(it)}
                        Wide("Keep editing"){confirming=false}
                        Link("Save as entered"){saveReadings()}
                    }
                }
            }
            "sleep"->{
                var hours by remember { mutableStateOf(d.sleep?.fmt().orEmpty()) }
                var quality by remember { mutableStateOf(d.quality) }
                var energy by remember { mutableStateOf(d.energy?:"Unrated") }
                var clock by remember {mutableStateOf(d.sleepTimes!=null)}
                var bed by remember {mutableStateOf(d.sleepTimes?.bed?:"23:00")}
                var wake by remember {mutableStateOf(d.sleepTimes?.wake?:"07:00")}
                var naps by remember {mutableStateOf(d.sleepTimes?.napMinutes?.toString()?:"0")}
                val fields=remember {mutableStateMapOf<String,Int>().apply {putAll(d.ratings)}}
                Tick("Calculate sleep from times",clock){clock=it}
                val times=SleepTimes(bed,wake,naps.toIntOrNull()?:-1)
                if(clock){
                    Note("Log on the wake date. A later bedtime means the previous evening.")
                    Input("Bedtime (HH:mm)",bed,issue=bed.timeError()){bed=it}
                    Input("Wake time (HH:mm)",wake,issue=wake.timeError()){wake=it}
                    Input("Additional nap minutes",naps,true,issue=naps.whole(0,1440)){naps=it}
                    Detail("Including naps",times.minutes()?.let {(it/60.0).fmt()+" h"}?:"Check times and nap length")
                }
                var sore by remember { mutableStateOf(d.sore) }
                PairRow {
                    if(!clock)Column(Modifier.weight(1f)){Input("Hours slept",hours,true,issue=hours.amount(0.1,24.0,true)){hours=it}}
                    Column(Modifier.weight(1f)){Choice("Sleep quality",quality,listOf("Unrated","Good","Fair","Poor")){quality=it}}
                };Gap(13)
                PairRow {
                    Column(Modifier.weight(1f)){Choice("Energy",energy,listOf("Unrated","Normal","High","Low")){energy=it}}
                    Column(Modifier.weight(1f)){Choice("Soreness",sore,listOf("None","Mild","Moderate","High")){sore=it}}
                }
                Note("A low-energy check-in shortens unstarted workouts. Take a full rest day when needed. Changes never rewrite your logged sets.")
                Wellbeing(fields)
                Wide("Save check-in",enabled=if(clock)times.minutes()!=null else hours.isEmpty()||(hours.toDoubleOrNull()?:0.0) in .1..24.0){
                    d.ratings=fields.toMap();d.sleepTimes=times.takeIf {clock}
                    d.sleep=if(clock)times.minutes()!!/60.0 else hours.toDoubleOrNull()
                    d.quality=quality;d.energy=energy.takeUnless {it=="Unrated"};d.sore=sore;submit()
                }
            }
            "cardio"->{
                var type by remember {mutableStateOf("Walk")}
                var min by remember {mutableStateOf("30")}
                var steps by remember {mutableStateOf("")}
                PairRow{
                    Column(Modifier.weight(1f)){Choice("Activity",type,listOf("Walk","Bike","Run","Row","Mobility","Other")){type=it}}
                    Column(Modifier.weight(1f)){Input("Minutes",min,true,next=true,issue=min.whole(1,600)){min=it}}
                }
                if(type=="Walk"){
                    Gap(10)
                    Input("Steps (optional)",steps,true,issue=steps.whole(0,999999,true)){steps=it}
                }
                var distance by remember {mutableStateOf("")}
                val details=remember(type){mutableStateMapOf<String,String>()}
                if(type!="Walk"){
                    Input("Distance (km) · optional",distance,true,issue=distance.amount(0.0,10000.0,true)){distance=it}
                    CardioFields(details)
                }
                val km=if(type=="Walk" || distance.isEmpty())0.0 else distance.toDoubleOrNull()?:-1.0
                val count=if(type!="Walk" || steps.isEmpty())0 else steps.toIntOrNull()
                Wide("Log activity",enabled=min.toIntOrNull() in 1..600 && count!=null && km in 0.0..10000.0){
                    fun add(){d.cardio+=Cardio(type,min.toInt(),requireNotNull(count),distanceKm=km,details=details.toMap(),environment=if(type=="Walk")s.walkMode else null);submit()}
                    if((count?:0)>0 && (d.steps()>0 || healthSteps[date]!=null || WalkService.current?.date==date))open("Check for duplicate steps"){
                        Note("You already have activity this day. Add only steps outside recorded walks. Health Connect stays separate.")
                        Wide("Add separate entry"){back();add()}
                        Link("Cancel"){back()}
                    } else add()
                }
                d.cardio.forEachIndexed { i,x->
                    Entry("Footprints",x.kind,x.durationLabel()+" · ${x.steps} steps","Pencil",i==0){editActivity(d,i)}
                }
            }
            else->{
                DrinkLog(date,d)
            }
        }
    }
}
fun MainActivity.recovery()=open("Muscle workload"){
    Link("Weekly sets & frequency"){weeklyReview()}
    Note("Estimated workload · tap a muscle for contributing sets. Soreness is recorded separately. Color shows time since the last set. Main muscles count as one set and supporting muscles as half. Actual recovery varies.")
    MuscleMap(s.workload())
    Entry("HeartPulse","Energy & soreness","Update today’s check-in",first=true){log("sleep")}
}

@Composable fun Nutrition(){
    val c=app
    val date=c.foodDate
    val d=c.s.day(date)
    Heading("Nutrition","Food & hydration"){Round("Plus",label="Create a food"){c.newFood()}}
    Link("Scan barcode or nutrition label"){c.scanOptions()}
    Flex(Modifier.padding(top=12.dp,bottom=24.dp)){
        Round("ChevronLeft"){ c.foodDate=date.add(-1) }
        Txt((if(date==today())"Today · " else "")+date.date(),15,true)
        Round("ChevronRight"){if(date<today())c.foodDate=date.add(1) else c.msg("Today is the latest day")}
    }
    Panel("Food log"){
        if(!c.s.prefs.quiet){
        Row(verticalAlignment=Alignment.CenterVertically){Txt(d.total(1).roundToInt().toString(),38,true,theme.accent,spacing=-1.9f);Space(8);Txt("kcal logged",14,color=Sub,modifier=Modifier.offset(y=9.dp))}
        Gap(12)
        Row(Modifier.fillMaxWidth().background(theme.chip,shape).padding(17.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)){
            listOf("Protein","Carbs","Fat").forEachIndexed { i,name->
                Column(Modifier.weight(1f)){Txt(d.total(i+2).fmt()+" g",19,true);Gap(3);Txt(name,13,color=Sub)}
            }
        }
            FoodProgress(date,d)
            if(d.meals.isNotEmpty())Link("Additional nutrients"){c.open("Additional nutrients"){
                Note("Unknown means at least one serving has no label value.")
                for(k in additionalNutrients)Detail(k,d.meals.nutrient(k)?.fmt()?:"Unknown")
            }}
            Link("Review weekly targets"){c.intakeReview(date)}
        }
        MealPlanner(date)
        Gap(12);Wide("Log food","Plus"){c.chooseFood()}
        Flex {
            Link("Quick totals"){c.quickTotals()}
            Link("Copy meals"){c.copyMeals()}
            Link("Save meal"){c.saveMeal()}
        }
        for((label,rows) in d.meals.withIndex().groupBy {it.value.meal}){
            Gap(12);H(label,size=17)
            if(!c.s.prefs.quiet)Txt((1..4).map {i->rows.sumOf {it.value.g*it.value.food.n(i)/100}.fmt()+nutrientUnits[i-1]}.joinToString(" · "),13,color=Sub)
            rows.forEach { (i,meal)->
                val amount=if(meal.quick)"Quick entry" else "${meal.g.fmt()} g"
                Entry("Utensils",c.s.foodTitle(meal.food),listOfNotNull(meal.time,amount).joinToString(" · "),"Pencil"){c.mealEditor(meal.food,i)}
            }
        }
        if(d.meals.isNotEmpty())Tick("Food log complete for the day",d.foodComplete){d.foodComplete=it;c.save()}
        Note("Estimates only. Brands, portions and cooking methods vary. Use the pack label or save a custom recipe.")
    }
    Gap(15);Panel("Water"){
        Detail("Recorded","${d.water} ml")
        Wide("Log water","Droplets",false){c.log("water",date)}
    }
    Gap(18);Panel("My foods"){
        Entry("Plus","Custom food","Enter nutrition per 100 g",first=true){c.newFood()}
        Entry("ChefHat","Build a recipe","Combine ingredients by weight"){c.recipe()}
        c.s.recipes.forEachIndexed { i,f-> Entry("BookOpen",c.s.foodTitle(f),f.n(1).fmt()+" kcal / 100 g"){
            c.open(f.title){
                Wide("Log food","Plus"){c.mealEditor(f)}
                val b=c.s.batches[f.title]
                val label=c.s.labels[f.title]
                if(label!=null)Note(label.text())
                if(b!=null){
                    Detail("Estimated leftovers",c.s.remaining(f,b).fmt()+" g")
                    Detail("Batch","${b.portions} servings · ${b.grams.fmt()} g")
                    b.ingredients.forEach {Detail(it.food.title,it.g.fmt()+" g")}
                    Link("Edit recipe"){c.recipe(i)}
                    Link("Duplicate recipe"){c.recipe(i,true)}
                }else{
                    Link("Edit food"){c.newFood(i)}
                    Link("Duplicate food"){c.newFood(i,true)}
                }
                Link("Remove from my foods",color=Red){
                    val codes=c.s.barcodes.filterValues {it==f.title}
                    c.s.barcodes.keys.removeAll(codes.keys)
                    c.s.recipes.removeAt(i);c.s.batches.remove(f.title);c.s.labels.remove(f.title);c.save();c.close()
                    c.undoRemoval("Food"){c.s.barcodes.putAll(codes);c.s.recipes.add(i,f);if(b!=null)c.s.batches[f.title]=b;if(label!=null)c.s.labels[f.title]=label}
                }
            }
        } }
    }
    Gap(18);Panel("This week"){Insights()}
}
class Recipe {
    val ingredients=mutableStateListOf<Meal>()
    var name by mutableStateOf("")
    var weight by mutableStateOf("")
    fun recalculate(){weight=ingredients.sumOf { it.g }.fmt()}
}
fun MainActivity.chooseFood(r:Recipe?=null,planning:Boolean=false)=open(if(r==null)"Choose food" else "Add ingredient"){
    var q by remember { mutableStateOf("") }
    Input("",q,hint="Search rice, bhat, dal, roti…"){q=it}
    var tab by remember {mutableIntStateOf(0)}
    var selected by remember {mutableStateOf("Breakfast")}
    Tabs(listOf("All","Recent","Saved","By meal"),tab,true){tab=it}
    val recent=remember(app.revision){s.servings()}
    if(tab==3)Choice("Suggested for",selected,(mealNames+recent.map {it.meal}).distinct()){selected=it}
    val catalog=when(tab){
        1->recent.distinctBy {it.food.title}.map {row->s.recipes.firstOrNull {it.title==row.food.title}?:row.food}
        3->s.suggestions(selected)
        else->foods.filterNot {base->s.recipes.any {it.title.equals(base.title,true)}}+s.recipes
    }
    var limit by remember(q,tab){mutableIntStateOf(25)}
    val items=catalog.filter {(it.matchesFood(q) || s.foodTitle(it).contains(q,true)) && (tab!=2 || it.title in s.favoriteFoods)}
    if(items.isEmpty())Empty(if(tab==3)"Log this meal first to get suggestions" else "Try another food")
    items.take(limit).forEachIndexed { i,f->Entry("Apple",s.foodTitle(f),"${f.n(1).fmt()} kcal · ${f.n(2).fmt()} g protein per 100 g","Plus",i==0){
        mealEditor(f,r=r,planning=planning,suggested=selected.takeIf {tab==3})
    } }
    if(items.size>limit)Link("Show more · ${items.size-limit} remaining"){limit+=25}
}
fun MainActivity.mealEditor(f:Food,index:Int=-1,r:Recipe?=null,suggested:String?=null,planning:Boolean=false)=open(f.title){
    if(f in foods && f !in s.recipes)Note(f.origin()+" · estimated per 100 g. Prefer your current package or restaurant label.")
    val meals=s.day(foodDate).meals
    val old=meals.getOrNull(index)
    if(old?.quick==true){
        Link("Edit quick totals"){back();quickTotals(index)}
        Link("Remove entry",color=Red){removeMeal(index)}
        return@open
    }
    var destination by remember {mutableStateOf(foodDate)}
    var time by remember {mutableStateOf(old?.time?:clockNow())}
    val last=remember {s.servings().firstOrNull {it.food.title==f.title && (suggested==null || suggested==it.meal)}}
    val batch=s.batches[f.title]
    if(f in s.recipes)s.labels[f.title]?.let {Note("Original · "+it.text())}
    val prior=old?.g?:last?.g?:s.units[f.title]?.grams?:batch?.let {it.grams/it.portions}?:100.0
    var grams by remember {mutableStateOf(prior.fmt())}
    if(last!=null && old==null)Note("Last portion · ${last.g.fmt()} g · ${last.meal}")
    ServingSize(f,grams){grams=it}
    var meal by remember {mutableStateOf(old?.meal?:suggested?:last?.meal?:"Breakfast")}
    Input("Weight (g)",grams,true,issue=grams.amount(1.0,10000.0)){grams=it}
    if(r==null){
        Gap(13);Choice("Meal",meal,mealNames){meal=it}
        Input("Custom meal name",meal,issue=if(meal.isBlank())"Enter a meal name" else null){meal=it.take(80)}
        Input("Time (HH:mm)",time,issue=time.timeError()){time=it}
        if(!planning)DateBox(destination,"Log on",max=today()){destination=it}
        Tick("Favorite food",f.title in app.s.favoriteFoods){
            if(it)s.favoriteFoods.add(f.title) else s.favoriteFoods.remove(f.title)
            save()
        }
    }
    val g=grams.toDoubleOrNull()?:0.0
    if(!s.prefs.quiet)Note(nutrientUnits.mapIndexed { i,suffix->(g*f.n(i+1)/100).fmt()+suffix }.joinToString(" · "))
    val extras=if(old!=null)old.extra else s.extraValues(f)
    if(!s.prefs.quiet)extras.orEmpty().forEach {(k,v)->Detail(k,(v*g/100).fmt())}
    if(r==null && old==null)Wide("Plan for tomorrow",primary=planning,enabled=g in 1.0..10000.0 && meal.isNotBlank() && validClock(time)){
        s.plannedMeals.getOrPut(today().add(1)){mutableListOf()}.add(Meal(f,g,meal.trim(),time,extra=extras))
        save();close();msg("Planned for tomorrow")
    }
    if(!planning)Wide(if(r==null)"Save serving" else "Add ingredient",enabled=g in 1.0..10000.0 && meal.isNotBlank() && validClock(time)){
        val value=Meal(f,g,meal.trim(),time,extra=extras)
        if(r!=null){val auto=r.weight.isBlank() || r.weight==r.ingredients.sumOf {it.g}.fmt()
            r.ingredients+=value;if(auto)r.recalculate();back();back()}
        else{
            if(index>=0)meals.removeAt(index)
            val dst=s.day(destination)
            if(destination==foodDate && index>=0)dst.meals.add(index,value) else dst.meals.add(value)
            s.day(foodDate).foodComplete=false;dst.foodComplete=false;foodDate=destination;save();close()
        }
    }
    if(old!=null)Link("Remove entry",color=Red){removeMeal(index)}
}
