package com.repform.app

import android.app.ActivityManager
import androidx.compose.runtime.*

internal val erasable=listOf("Workouts","Activity","Nutrition","Hydration","Measurements","Readiness","Habits","Journal","Photos","Health imports")
internal fun Store.eraseRange(from:String,to:String,selected:Set<String>,applyChanges:Boolean=false):Map<String,Int>{
    require(from<=to && selected.all {it in erasable})
    val counts=linkedMapOf<String,Int>()
    fun match(category:String,n:Int,change:()->Unit){
        if(category !in selected || n==0)return
        counts[category]=counts.getOrDefault(category,0)+n
        if(applyChanges)change()
    }
    val dates=from..to
    for(list in listOf(sessions,quickLogs))match("Workouts",list.count {it.date in dates}){list.removeAll {it.date in dates}}
    match("Photos",pics.count {it.date in dates}){pics.removeAll {it.date in dates}}
    match("Health imports",healthImports.keys.count {it.substringBefore('/') in dates}){
        healthImports.keys.removeAll {it.substringBefore('/') in dates}
    }
    match("Journal",journalEntries.keys.count {it in dates}){journalEntries.keys.removeAll {it in dates}}
    match("Nutrition",plannedMeals.keys.count {it in dates}){plannedMeals.keys.removeAll {it in dates}}
    for(h in personalHabits)match("Habits",h.amounts.keys.count {it in dates}){
        h.amounts.keys.filter {it in dates}.forEach {h.record(it,null)}
    }
    for(date in days.keys.filter {it in dates}){
        var d=days.getValue(date)
        fun reset(name:String,next:Day){
            if(d!=next)match(name,1){d=next}
        }
        reset("Activity",d.copy(cardio=mutableListOf(),stepsComplete=false))
        reset("Nutrition",d.copy(meals=mutableListOf(),foodComplete=false))
        reset("Hydration",d.copy(water=0,drinks=mutableListOf()))
        reset("Measurements",d.copy(weight=null,waist=null,chest=null,arms=null,hips=null,thighs=null,readings=emptyList(),tape=emptyMap()))
        reset("Readiness",d.copy(sleep=null,quality="Unrated",energy=null,sore="None",sleepTimes=null,ratings=emptyMap()))
        reset("Habits",d.copy(h0=false,h1=false,h2=false,h3=false))
        if(applyChanges && d!==days[date]){
            if(d==Day())days.remove(date) else days[date]=d
        }
    }
    if(applyChanges && "Hydration" in counts)lastDrink=null
    return counts
}

internal fun MainActivity.eraseRecords()=open("Erase local data"){
    Note("Export a verified backup first. Selective erasure changes current records only. The all-day counter is cleared separately from Walking. Partner histories, saved templates, goals, daily backups, rollback copies, exported files and Health Connect records remain.")
    Link("Back up first","Download"){backups()}
    if(s.active!=null || WalkService.current!=null || s.timedWalk!=null){
        Note("Finish your workout and walk before erasing data.")
        return@open
    }
    var all by remember {mutableStateOf(true)}
    var from by remember {mutableStateOf(today())}
    var to by remember {mutableStateOf(today())}
    val chosen=remember {mutableStateListOf<String>()}
    Tick("All dates",all){all=it}
    if(!all){
        DateBox(from,"From"){from=it}
        DateBox(to,"Through"){to=it}
    }
    erasable.forEach {name->Tick(name,name in chosen){if(it)chosen.add(name) else chosen.remove(name)}}
    val first=if(all)"" else from
    val last=if(all)"9999-12-31" else to
    val categories=chosen.toSet()
    if(first>last)Note("Start must be on or before the end.")
    else if(categories.isNotEmpty()){
        val counts=s.eraseRange(first,last,categories)
        if(counts.isEmpty())Note("No matching records.")
        else{
            val scope=if(all)"All dates" else "$first through $last"
            val detail=counts.entries.joinToString {it.key+" · "+it.value}
            Note("$scope · $detail")
            Note("Counts are sessions, photos or daily entries per category, including planned meals and individual habit logs. Erasing workouts reopens plan days.")
            Wide("Review erasure",primary=false){
                confirmErasure("ERASE","$scope · $detail. You cannot undo this in the current log."){
                    if(counts!=s.eraseRange(first,last,categories)){close();msg("Data changed. Review again.")}
                    else{s.eraseRange(first,last,categories,true);saveWithMessage("Matching records erased");go(0)}
                }
            }
        }
    }
    Gap(20)
    Link("Reset all app data",color=Red){
        confirmErasure("RESET","Android will close Repform and erase ALL local history, photos, settings, permissions and private backups. Exports and Health Connect entries will remain."){
            if(!getSystemService(ActivityManager::class.java).clearApplicationUserData())msg("Open Android app settings to clear storage.")
        }
    }
}
private fun MainActivity.confirmErasure(word:String,details:String,onConfirm:()->Unit)=open("Confirm erasure"){
    Note(details)
    var typed by remember {mutableStateOf("")}
    Input("Type $word to confirm",typed){typed=it}
    Wide("Confirm $word",enabled=typed==word && !saving){
        if(s.active==null && s.timedWalk==null && WalkService.current==null)onConfirm()
        else msg("Finish tracking first.")
    }
    Link("Cancel"){back()}
}
