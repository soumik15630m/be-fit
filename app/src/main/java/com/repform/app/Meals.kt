package com.repform.app

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier

internal val mealNames=listOf("Breakfast","Lunch","Snack","Dinner")
internal val nutrientUnits=listOf(" kcal"," g protein"," g carbs"," g fat")
internal fun Store.goalFor(date:String)=if(trainingTargets.isNotEmpty() &&
    (trainingLog().any {it.i!=-1 && it.date==date} || !trackOnly && plan.indices.any {it !in retired && plan[it].date==date}))trainingTargets else targets

internal fun MainActivity.removeMeal(index:Int){
    val day=s.day(foodDate)
    val previous=day.foodComplete
    val entry=day.meals.removeAt(index)
    day.foodComplete=false
    save();back()
    undoRemoval("Serving"){day.meals.add(index,entry);day.foodComplete=previous}
}
internal fun MainActivity.quickTotals(index:Int=-1)=open("Quick totals"){
    val day=s.day(foodDate)
    val old=day.meals.getOrNull(index)
    var title by remember {mutableStateOf(old?.food?.title.orEmpty())}
    var label by remember {mutableStateOf(old?.meal?:"Snack")}
    var time by remember {mutableStateOf(old?.time?:clockNow())}
    val values=remember {nutrientUnits.indices.map {old?.food?.n(it+1)?.fmt().orEmpty()}.toMutableStateList()}
    Input("Name",title,hint="Quick entry"){title=it}
    Choice("Meal",label,mealNames){label=it}
    Input("Time",time,issue=time.timeError()){time=it}
    Note("Enter the serving total. Missing macros will count as zero.")
    nutrientUnits.forEachIndexed {i,u->Input(u.trim(),values[i],true,next=i<3,issue=values[i].amount(0.0,50000.0,true)){values[i]=it}}
    val numbers=values.map {it.ifBlank {"0"}.toDoubleOrNull()?:-1.0}
    if(numbers.none {it>0})Note("Enter at least one total above zero.")
    Wide("Save totals",enabled=validClock(time) && numbers.any {it>0} && numbers.all {it in 0.0..50000.0}){
        val entry=Meal(listOf(title.ifBlank {"Quick entry"})+numbers,100.0,label,time,true)
        if(index<0)day.meals.add(entry) else day.meals[index]=entry
        day.foodComplete=false;save();back()
    }
}
@Composable internal fun FoodProgress(date:String,day:Day){
    val c=app
    val s=c.s
    val goals=s.goalFor(date)
    for((i,target) in goals.withIndex())if(target>0){
        val current=day.total(i+1)
        Detail("$target"+nutrientUnits[i],kotlin.math.abs(target-current).fmt()+if(current>target)" over" else " left")
        Bar(current,target)
    }
    Link("Edit targets","Target"){c.foodGoals()}
    val complete=(0..6).mapNotNull {s.days[date.add(-it)]}.filter {it.foodComplete && it.meals.isNotEmpty()}
    val prior=(7..13).mapNotNull {s.days[date.add(-it)]}.filter {it.foodComplete && it.meals.isNotEmpty()}
    if(complete.isNotEmpty()){
        Note("Daily averages · ${complete.size} complete days in the last week vs ${prior.size} in the prior week")
        nutrientUnits.forEachIndexed {i,u->
            Detail(u.trim(),complete.map {it.total(i+1)}.average().fmt()+" vs "+if(prior.isEmpty())"—" else prior.map {it.total(i+1)}.average().fmt())
        }
    }else Note("Mark days complete for weekly averages.")
}
private fun MainActivity.foodGoals()=open("Daily targets"){
    var separate by remember {mutableStateOf(s.trainingTargets.isNotEmpty())}
    val normal=remember {s.targets.map {it.toString()}.toMutableStateList()}
    val training=remember {s.trainingTargets.ifEmpty {s.targets}.map {it.toString()}.toMutableStateList()}
    Note("Set personal targets. Zero hides a target. Training days include both scheduled and logged workouts.")
    Tick("Different training day targets",separate){separate=it}
    nutrientUnits.forEachIndexed {i,u->
        H(u.trim(),size=16)
        PairRow {
            Column(Modifier.weight(1f)){Input(if(separate)"Rest" else "Every day",normal[i],true,issue=normal[i].whole(0,50000)){normal[i]=it}}
            if(separate)Column(Modifier.weight(1f)){Input("Training",training[i],true,issue=training[i].whole(0,50000)){training[i]=it}}
        }
    }
    Wide("Save targets",enabled=(normal+if(separate)training else emptyList()).all {it.toIntOrNull() in 0..50000}){
        s.targets=normal.map {it.toInt()};s.trainingTargets=if(separate)training.map {it.toInt()} else emptyList()
        save();back()
    }
}
internal fun MainActivity.saveMeal()=open("Save meal"){
    val meals=s.day(foodDate).meals
    var name by remember {mutableStateOf("")}
    var label by remember {mutableStateOf("All meals")}
    Input("Saved name",name,issue=if(name.isBlank())"Enter a name" else null){name=it}
    Choice("Include",label,listOf("All meals")+meals.map {it.meal}.distinct()){label=it}
    val entries=meals.filter {label=="All meals" || label==it.meal}
    if(entries.isEmpty())Note("Log a serving first.")
    if(name.trim() in s.savedMeals)Note("Choose a new name.")
    Wide("Save ${entries.size.quantity("serving")}",enabled=entries.isNotEmpty() && name.isNotBlank() && name.trim() !in s.savedMeals){
        s.savedMeals[name.trim()]=entries;save();back()
    }
}
internal fun MainActivity.copyMeals()=open("Copy meals"){
    var source by remember {mutableStateOf(foodDate.add(-1))}
    var selected by remember {mutableStateOf("From a date")}
    val names=listOf("From a date")+s.savedMeals.keys.map {"Saved · $it"}
    Choice("Source",selected,names){selected=it}
    if(selected==names.first())DateBox(source,"Copy from",max=today()){source=it}
    val meals=if(selected==names.first())s.days[source]?.meals.orEmpty() else s.savedMeals[selected.removePrefix("Saved · ")].orEmpty()
    key(source,selected){
        var label by remember {mutableStateOf("All meals")}
        Choice("Include",label,listOf("All meals")+meals.map {it.meal}.distinct()){label=it}
        val entries=meals.filter {label=="All meals" || it.meal==label}
        if(entries.isEmpty())Note("No servings on this date. Choose another source.")
        key(label){
            val grams=remember {entries.map {it.g.fmt()}.toMutableStateList()}
            entries.forEachIndexed {i,x->
                if(x.quick)Detail(x.food.title,"Quick entry")
                else Input(x.food.title+" (g)",grams[i],true,issue=grams[i].amount(1.0,10000.0)){grams[i]=it}
            }
            Wide("Add to "+foodDate.date("d MMM yyyy"),enabled=entries.isNotEmpty() && grams.all {(it.toDoubleOrNull()?:0.0) in 1.0..10000.0}){
                val day=s.day(foodDate)
                day.meals.addAll(entries.mapIndexed {i,x->x.copy(g=grams[i].toDouble())})
                day.foodComplete=false;save();back()
            }
        }
    }
}
