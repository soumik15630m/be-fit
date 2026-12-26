package com.repform.app

internal val parts=listOf("Workouts","Daily logs","Photos","My foods","Named routines")
internal data class ImportResult(val state:Store,val added:Int,val skipped:Int)
internal fun mergeBackup(current:String,incoming:Store,selected:Set<String>):ImportResult{
    val out=backup(current)
    var added=0
    var skipped=0
    if("Workouts" in selected || "Named routines" in selected){
        for((id,e) in incoming.myExercises)out.myExercises.putIfAbsent(id,e)
    }
    fun compatible(id:String):Boolean{
        val e=incoming.myExercises[id]?:return true
        val local=out.myExercises[id]?:return false
        return local.sec==e.sec && local.side==e.side && local.gear==e.gear && local.assisted==e.assisted
    }
    if("Workouts" in selected){
        val seen=(out.trainingLog()+listOfNotNull(out.active)).map {it.start}.toMutableSet()
        for(a in incoming.trainingLog()){
            if(a.start in seen || a.logged().isEmpty() || a.items.any {!compatible(it.id)}){
                skipped++;continue
            }
            val session=if(a.i<0)a else a.copy(i=FREE_WORKOUT,title=a.label(incoming).take(100))
            out.quickLogs.add(session);seen.add(a.start);added++
        }
    }
    if("Daily logs" in selected){
        for((date,d) in incoming.days){
            if(out.days[date]!=null && out.days[date]!=Day()){skipped++;continue}
            if(d!=Day()){out.days[date]=d;added++}
        }
    }
    if("Photos" in selected){
        val seen=out.pics.mapTo(hashSetOf()){it.data}
        incoming.pics.forEach {if(seen.add(it.data)){out.pics+=it;added++}else skipped++}
    }
    if("My foods" in selected){
        val seen=out.recipes.mapTo(hashSetOf()){it.title.lowercase()}
        incoming.recipes.forEach {food->
            if(seen.add(food.title.lowercase())){
                out.recipes+=food
                incoming.batches[food.title]?.let {out.batches[food.title]=it}
                incoming.labels[food.title]?.let {out.labels[food.title]=it}
                added++
            }else skipped++
        }
        incoming.units.forEach {(name,portion)->out.units.putIfAbsent(name,portion)}
    }
    if("Named routines" in selected)for((name,moves) in incoming.savedRoutines){
        if(moves.all {compatible(it.id)} && out.savedRoutines.putIfAbsent(name,moves)==null){
            val key="named/$name"
            val versions=incoming.versions[key].orEmpty().filter {v->v.moves?.all {compatible(it.id)}==true}
            if(versions.isNotEmpty())out.versions[key]=versions.toMutableList()
            incoming.folders[name]?.let {out.folders[name]=it}
            if(name in incoming.pinnedRoutines)out.pinnedRoutines.add(name)
            if(name in incoming.archivedRoutines)out.archivedRoutines.add(name)
            added++
        }else skipped++
    }
    return ImportResult(backup(gson.toJson(out)),added,skipped)
}
internal fun backupOverdue(timestamp:Long,time:Long=now())=timestamp==0L || time-timestamp>=30L*86400000L
