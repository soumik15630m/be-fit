package com.repform.app

import androidx.compose.runtime.*

internal val importTypes=setOf("Workouts","Weight","Sleep","Heart rate","Distance")
data class HealthReading(val stamp:Long,val origin:String,val value:String)

internal fun Store.keepReadings(day:String,kind:String,selected:List<HealthReading>):Int{
    require(kind in importTypes && java.time.LocalDate.parse(day).toString()==day)
    require(selected.all {it.stamp>0 && it.value.length in 1..500 && it.origin.length in 1..255})
    val id="$day/$kind"
    val old=healthImports[id].orEmpty()
    val updated=(old+selected).distinct().sortedBy {it.stamp}
    if(updated.isNotEmpty())healthImports[id]=updated
    return updated.size-old.size
}

internal fun MainActivity.savedReadings()=open("Health Connect journal"){
    val state=app.s
    val groups=state.healthImports.keys.sortedDescending()
    if(groups.isEmpty()){Note("No saved imports. Read a day and select records to keep.");return@open}
    var group by remember {mutableStateOf(groups.first())}
    if(group !in groups)group=groups.first()
    Choice("Date / source type",group,groups){group=it}
    val records=state.healthImports[group].orEmpty()
    var limit by remember(group){mutableIntStateOf(30)}
    Detail("Saved locally",records.size)
    Note("These are local copies. They remain separate from native totals, uploads and portable backups. Removing one here leaves the source unchanged.")
    for(row in records.take(limit)){
        Note(java.text.DateFormat.getDateTimeInstance().format(java.util.Date(row.stamp))+" · "+row.origin)
        Txt(row.value)
        Link("Remove copy"){
            val key=group
            open("Remove local copy?"){
                Note(row.origin+" · "+row.value)
                Wide("Remove"){val rest=s.healthImports[key].orEmpty()-row
                    if(rest.isEmpty())s.healthImports.remove(key) else s.healthImports[key]=rest
                    save();back()
                }
            }
        }
    }
    if(records.size>limit)Link("More readings"){limit+=30}
}
