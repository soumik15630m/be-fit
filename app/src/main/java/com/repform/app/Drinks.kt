package com.repform.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.LocalTime

internal val beverages=listOf("Water","Coffee","Tea","Milk","Juice","Sports drink","Other")
internal fun validClock(time:String)=time.length==5 && runCatching {LocalTime.parse(time).toString()==time}.getOrDefault(false)
internal fun clockNow()=LocalTime.now().toString().take(5)
internal fun Drink.validDrink()=ml in 1..50000 && (time==null || validClock(time)) && type in beverages && caffeine in 0..5000
internal fun Day.replaceDrink(index:Int,drink:Drink?):Boolean{
    if(index !in -1 until drinks.size || drink?.validDrink()==false)return false
    val updated=water-(drinks.getOrNull(index)?.ml?:0)+(drink?.ml?:0)
    if(updated !in 0..50000)return false
    if(index>=0)drinks.removeAt(index)
    if(drink!=null)drinks.add(if(index<0)drinks.size else index,drink)
    water=updated
    return true
}
internal fun MainActivity.undoRemoval(label:String,undo:()->Unit)=open("$label removed"){
    Wide("Undo","Undo2"){undo();save();back()}
    Wide("Done",primary=false){back()}
}
internal fun MainActivity.addDrink(d:Day,drink:Drink){
    if(d.replaceDrink(-1,drink)){s.lastDrink=drink;save();msg("Added ${drink.ml} ml")}
    else msg("Check the serving or daily total.")
}
internal fun MainActivity.removeDrink(d:Day,i:Int){
    val x=d.drinks[i]
    if(!d.replaceDrink(i,null))return
    save()
    undoRemoval("Drink"){d.drinks.add(i,x);d.water+=x.ml}
}
@Composable internal fun QuickEntries(){
    val c=app
    val s=c.s
    val d=s.day()
    val previous=remember(c.revision){s.trainingLog().lastOrNull {it.i!=-1}}
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top=7.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        Chip("Weigh in",small=true){c.log("weight")}
        Chip("Water",small=true){c.log("water")}
        Chip("Meal",small=true){c.foodDate=today();c.chooseFood()}
        if(previous!=null)Chip("Repeat workout",small=true){c.repeatWorkout(previous)}
    }
    if(s.fluidGoal>0 || s.lastDrink!=null){
        Flex {
            Txt("${d.water} ml"+if(s.fluidGoal>0)" / ${s.fluidGoal} ml" else "",14)
            s.lastDrink?.let {x->Link("+ ${x.ml} ml ${x.type}"){c.addDrink(d,x.copy(time=clockNow()))}}
        }
        if(s.fluidGoal>0)Bar(d.water,s.fluidGoal)
    }
}
@Composable internal fun DrinkLog(date:String,d:Day){
    val c=app
    val s=c.s
    Detail(date.date("EEE d MMM"),"${d.water} ml")
    if(s.fluidGoal>0){
        Bar(d.water,s.fluidGoal)
        Note("${(s.fluidGoal-d.water).coerceAtLeast(0)} ml remaining")
    }
    if(d.drinks.any {it.caffeine>0})Detail("Caffeine",d.drinks.sumOf {it.caffeine}.toString()+" mg")
    s.bottles.chunked(2).forEach {row->
        PairRow {row.forEach {ml->Btn("+ $ml ml",primary=false,modifier=Modifier.weight(1f)){c.addDrink(d,Drink(ml,clockNow(),"Water"))}}}
        Gap(8)
    }
    Flex {
        Link("Other drink","Plus"){c.editDrink(d,-1)}
        Link("Goal & bottles","Settings"){c.drinkSettings()}
    }
    Note("Each drink adds its volume once. All beverages count toward your fluid goal.")
    if(d.drinks.isNotEmpty())Link("Undo last drink","Undo2"){c.removeDrink(d,d.drinks.lastIndex)}
    d.drinks.withIndex().toList().asReversed().forEach {(i,x)->
        Entry("Droplets",x.type+" · ${x.ml} ml",listOfNotNull(x.time,if(x.caffeine>0)"${x.caffeine} mg caffeine" else null).joinToString(" · "),"Pencil"){c.editDrink(d,i)}
    }
    val tracked=d.drinks.sumOf {it.ml}
    var total by remember(d.water){mutableStateOf(d.water.toString())}
    Input("Total including earlier unitemized water (ml)",total,true,issue=total.whole(tracked,50000)){total=it}
    if(tracked>0)Note("Edit individual drinks to reduce the total below $tracked ml.")
    Wide("Set total",enabled=total.toIntOrNull() in tracked..50000){d.water=total.toInt();c.save();c.back()}
    H("Seven days",size=16)
    Chart((6 downTo 0).mapNotNull {n->val day=date.add(-n);s.days[day]?.water?.takeIf {it>0}?.let {day to it.toDouble()}},"ml",s.fluidGoal.toDouble())
}
private fun MainActivity.editDrink(d:Day,i:Int)=open(if(i<0)"Add drink" else "Edit drink"){
    val x=d.drinks.getOrNull(i)
    var type by remember {mutableStateOf(x?.type?:"Water")}
    var ml by remember {mutableStateOf((x?.ml?:250).toString())}
    var time by remember {mutableStateOf(x?.time?:clockNow())}
    var caffeine by remember {mutableStateOf(x?.caffeine?.toString().orEmpty())}
    Choice("Beverage",type,beverages){type=it}
    Input("Volume (ml)",ml,true,next=true,issue=ml.whole(1,50000)){ml=it}
    Input("Time (HH:mm)",time,issue=time.timeError()){time=it}
    Input("Caffeine (mg) · optional",caffeine,true,issue=caffeine.whole(0,5000,true)){caffeine=it}
    val next=Drink(ml.toIntOrNull()?:0,time,type,caffeine.ifBlank {"0"}.toIntOrNull()?:-1)
    Wide("Save drink",enabled=next.validDrink()){
        if(d.replaceDrink(i,next)){s.lastDrink=next;save();back()}else msg("Check your daily total")
    }
    if(i>=0)Link("Remove",color=Red){back();removeDrink(d,i)}
}
private fun MainActivity.drinkSettings()=open("Goal & bottles"){
    var goal by remember {mutableStateOf(s.fluidGoal.toString())}
    var sizes by remember {mutableStateOf(s.bottles.joinToString(", "))}
    Input("Daily fluid goal in ml · 0 turns it off",goal,true,next=true,issue=goal.whole(0,50000)){goal=it}
    Input("Water sizes in ml, comma separated",sizes){sizes=it}
    val bottles=sizes.split(',').map {it.trim().toIntOrNull()?:0}.distinct()
    Note("Use up to six bottle sizes between 1 and 5,000 ml.")
    if(bottles.size !in 1..6 || bottles.any {it !in 1..5000})Note("Enter 1–6 sizes from 1 to 5000 ml each.")
    Wide("Save",enabled=goal.toIntOrNull() in 0..50000 && bottles.size in 1..6 && bottles.all {it in 1..5000}){
        s.fluidGoal=goal.toInt();s.bottles=bottles;save();back()
    }
}
