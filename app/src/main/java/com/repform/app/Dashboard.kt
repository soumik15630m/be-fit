package com.repform.app

import androidx.compose.runtime.*

internal val standardCards=listOf("Workout","Steps","Quick actions","Schedule","Lineup","Check-in","Recovery","Habits")
internal val todayCards=standardCards+listOf("Water","Protein","Current lift")

internal fun Store.dashboard(restDay:Boolean,preview:Boolean):List<String>{
    if(preview)return listOf("Workout","Schedule","Lineup")
    val cards=cardOrder.ifEmpty {if(restDay)listOf("Steps","Workout")+standardCards.drop(2) else standardCards}
    return cards.filterNot {it in hiddenCards}
}

internal fun MainActivity.customToday()=open("Customize Today"){
    val order=remember {(s.cardOrder+todayCards).distinct().toMutableStateList()}
    val hidden=remember {(if(s.cardOrder.isEmpty())todayCards-standardCards.toSet() else s.hiddenCards.toList()).toMutableStateList()}
    Note("Pin moves a card to the top. Hide any card or move it up or down.")
    order.forEachIndexed {i,name->
        Tick(name,name !in hidden){if(it)hidden.remove(name) else hidden.add(name)}
        if(name !in hidden)Flex {
            if(i>0)Link("Pin"){order.add(0,order.removeAt(i))}
            if(i>0)Link("Up"){order.add(i-1,order.removeAt(i))}
            if(i<order.lastIndex)Link("Down"){order.add(i+1,order.removeAt(i))}
        }
    }
    Wide("Save layout"){s.cardOrder=order.toList();s.hiddenCards=hidden.toSet();save();back()}
    Link("Restore default layout"){s.cardOrder=emptyList();s.hiddenCards=emptySet();save();back()}
}

@Composable internal fun ExtraToday(name:String){
    val c=app
    val s=c.s
    val d=s.day()
    when(name){
        "Water"->Entry("Droplets",name,"${d.water} ml","Plus",first=true){c.log("water")}
        "Protein"->Entry("Apple",name,if(d.meals.isEmpty())"No food logged" else d.total(2).fmt()+" g","Plus",first=true){c.foodDate=today();c.chooseFood()}
        "Current lift"->{
            val a=s.active
            if(a==null)Link("Start workout","Play"){c.start(s.current())}
            else Entry("Dumbbell",a.item.e.name,a.item.result(),first=true){c.resumeWorkout()}
        }
    }
}
