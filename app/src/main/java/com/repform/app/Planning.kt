package com.repform.app

import androidx.compose.runtime.*
import kotlin.math.roundToInt

internal val additionalNutrients=listOf("Fiber (g)","Sugar (g)","Sodium (mg)","Saturated fat (g)")
internal fun Map<String,Double>?.validExtras()=orEmpty().all {(k,v)->k in additionalNutrients && v.isFinite() && v>=0}
internal fun FoodLabel.extrasPer100()=extra.orEmpty().mapValues {100*it.value/grams}

internal fun List<Meal>.nutrient(key:String):Double?{
    if(isEmpty())return null
    var total=0.0
    for(x in this)total+=(x.extra?.get(key)?:return null)*x.g/100
    return total
}
internal fun Store.extraValues(f:Food):Map<String,Double>?{
    if(f !in recipes)return null
    labels[f.title]?.let {return it.extrasPer100()}
    val recipe=batches[f.title]?:return null
    return additionalNutrients.mapNotNull {k->recipe.ingredients.nutrient(k)?.let {k to 100*it/recipe.grams}}.toMap()
}
internal fun Store.shopping(entries:List<Meal>):Map<String,Double>{
    val amounts=sortedMapOf<String,Double>()
    for(x in entries){
        val recipe=batches[x.food.title]
        if(recipe==null)amounts[x.food.title]=(amounts[x.food.title]?:0.0)+x.g
        else for(row in recipe.ingredients)amounts[row.food.title]=(amounts[row.food.title]?:0.0)+row.g*x.g/recipe.grams
    }
    return amounts
}
internal fun Store.eat(date:String,index:Int){
    require(date<=today())
    val planned=plannedMeals.getValue(date)
    val meal=planned.removeAt(index)
    if(planned.isEmpty())plannedMeals.remove(date)
    day(date).meals+=meal
    day(date).foodComplete=false
}
@Composable internal fun MealPlanner(date:String){
    val c=app
    val s=c.s
    val future=today().add(1)
    Link("Plan tomorrow · shopping list","CalendarDays"){c.shoppingList(future)}
    for(key in listOf(date,future).distinct()){
        val entries=s.plannedMeals[key].orEmpty()
        if(entries.isEmpty())continue
        H("Planned · "+key.date(),size=16)
        for((i,x) in entries.withIndex()){
            Detail(x.food.title,"${x.g.fmt()} g · ${x.meal}")
            Flex {
                if(key<=today())Link("Mark eaten"){s.eat(key,i);c.save()}
                Link("Remove"){
                    val list=s.plannedMeals.getValue(key)
                    list.removeAt(i);if(list.isEmpty())s.plannedMeals.remove(key)
                    c.save();c.undoRemoval("Planned meal"){s.plannedMeals.getOrPut(key){mutableListOf()}.add(i.coerceAtMost(s.plannedMeals[key]?.size?:0),x)}
                }
            }
        }
    }
    for(key in s.plannedMeals.keys.sorted().filter {it<today() && it!=date})
        Link("Review uneaten meals · ${key.date()}"){c.foodDate=key}
}
internal fun MainActivity.shoppingList(date:String)=open("Tomorrow’s meals"){
    val store=app.s
    val entries=store.plannedMeals[date].orEmpty()
    val selected=remember(entries.toList()){entries.indices.toList().toMutableStateList()}
    Note("Open a food and choose Plan for tomorrow. Only eaten servings count toward intake. Select planned recipes to combine their ingredients by serving weight.")
    Wide("Choose food","Plus"){chooseFood(planning=true)}
    for((i,x) in entries.withIndex())Tick("${x.food.title} · ${x.g.fmt()} g",i in selected){if(it)selected.add(i) else selected.remove(i)}
    val list=store.shopping(entries.filterIndexed {i,_->i in selected})
    if(list.isNotEmpty()){
        H("Shopping list",size=18)
        list.forEach {(name,g)->Detail(name,g.fmt()+" g")}
        Link("Save shopping list","Download"){export("shopping-$date.txt",list.entries.joinToString("\n"){it.key+" · "+it.value.fmt()+" g"})}
    }
}

internal fun MainActivity.intakeReview(date:String)=open("Weekly target review"){
    val store=app.s
    val week=(0..6).map {date.add(-it)}
    fun weights(offset:Int)=week.mapNotNull {store.days[it.add(offset)]?.weight}
    val current=weights(0)
    val prior=weights(-7)
    val days=week.filter {store.days[it]?.let {d->d.foodComplete && d.meals.isNotEmpty()}==true}
    Detail("Through",date.date("d MMM yyyy"))
    Detail("Food coverage","${days.size}/7 complete")
    Detail("Weigh-ins","Previous ${prior.size}/7 · this week ${current.size}/7")
    if(current.isNotEmpty() && prior.isNotEmpty())
        Detail("Average weight",prior.average().fmt()+" → "+current.average().fmt()+" kg")
    else Note("Log weight in both weeks to compare averages.")
    for((i,unit) in nutrientUnits.withIndex()){
        if(days.isEmpty())break
        val avg=days.map {store.day(it).total(i+1)}.average()
        val goal=days.map {store.goalFor(it)[i]}.average()
        Detail(unit.trim(),avg.fmt()+" · target "+if(goal>0)goal.fmt() else "off")
    }
    if(days.size<7 || current.isEmpty() || prior.isEmpty()){
        Note("Keep your targets while records are incomplete. Only marked days with servings count.")
    }else{
        Note("Weight change alone cannot determine nutrition needs. To use this week as your baseline, preview the arithmetic mean of each enabled target’s logged values. Separate targets use only matching days.")
        fun baseline(source:List<Int>):List<Int>{
            val matching=days.filter {store.goalFor(it)===source}
            return source.mapIndexed {i,n->
                if(n==0 || matching.isEmpty())n else matching.map {store.day(it).total(i+1)}.average().roundToInt().takeIf {it in 1..50000}?:n
            }
        }
        val normal=baseline(store.targets)
        val training=baseline(store.trainingTargets)
        for((title,values) in listOf("Regular" to normal,"Training" to training))if(values.isNotEmpty()){
            H(title,size=16)
            val old=if(title=="Regular")store.targets else store.trainingTargets
            values.forEachIndexed {i,n->Detail(nutrientUnits[i].trim(),"${old[i]} → $n")}
        }
        if(normal!=store.targets || training!=store.trainingTargets)Wide("Apply these targets"){
            store.targets=normal;store.trainingTargets=training;save();back()
        }
    }
    Link("Keep targets"){back()}
}
