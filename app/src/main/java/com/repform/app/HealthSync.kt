package com.repform.app

import android.content.pm.PackageManager
import android.health.connect.*
import android.health.connect.datatypes.ExerciseSessionRecord
import android.health.connect.datatypes.StepsRecord
import android.os.*
import androidx.annotation.RequiresApi
import androidx.compose.runtime.*

internal fun ActivitySample.signature()="$end/$type/$steps"
internal fun ActivitySample.describe()=java.text.DateFormat.getDateTimeInstance().format(java.util.Date(start))+
    " – "+stampTime(end)+" · "+if(steps>0)"$steps steps" else types[type]
internal data class ActivityChanges(val fresh:List<ActivitySample>,val edited:List<ActivitySample>,val removed:Set<String>,val same:Int)
internal fun changes(current:List<ActivitySample>,written:Map<String,String>,time:Long):ActivityChanges{
    val fresh=current.filter {it.id !in written}
    val edited=current.filter {it.id in written && written[it.id]!=it.signature()}
    val gone=written.keys.filter {id->
        val start=id.substringAfter('-').toLongOrNull()
        start!=null && start in (time-30*86400000L) until time && current.none {it.id==id}
    }.toSet()
    return ActivityChanges(fresh,edited,gone,current.size-fresh.size-edited.size)
}

internal val MainActivity.syncBook get()=getSharedPreferences("health_sync",0)
internal fun MainActivity.activityChanges():ActivityChanges{
    val time=now()
    val old=syncBook.all.filterKeys {it.startsWith("walk-") || it.startsWith("session-")}.mapValues {it.value.toString()}
    return changes(s.samples(false,time)+s.samples(true,time),old,time)
}
internal fun MainActivity.recordSync(message:String="",failed:Set<String> = emptySet()){
    val editor=syncBook.edit()
    if(message.isBlank())editor.putLong("last",now())
    else editor.putString("error",message)
    if(failed.isNotEmpty())editor.putStringSet("failed",syncBook.getStringSet("failed",null).orEmpty()+failed)
    editor.apply()
    revision++
}

internal fun MainActivity.syncOn(event:String){
    if(Build.VERSION.SDK_INT<34 || !syncBook.getBoolean(event,false))return
    if(syncing || appLocked || saving || failedWrite){syncQueued=true;return}
    syncNew()
}

@RequiresApi(34)
internal fun MainActivity.syncNew(){
    if(syncing || isDestroyed || appLocked || failedWrite || saving)return
    val options=syncBook
    val changes=activityChanges()
    val walks=changes.fresh.filter {it.steps>0 && options.getBoolean("walks",false)}
    val workouts=changes.fresh.filter {it.steps==0 && options.getBoolean("workouts",false)}
    fun permitted(p:String)=checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED
    syncing=true
    syncQueued=false
    fun end(){
        syncing=false
        if(syncQueued && (options.getBoolean("open",false) || options.getBoolean("save",false)))syncNew()
    }
    fun sendWalks(){
        if(walks.isEmpty()){end();return}
        if(!permitted(HealthPermissions.READ_STEPS) || !permitted(HealthPermissions.WRITE_STEPS)){
            recordSync("Grant read and write steps access before syncing walks.");end();return
        }
        checkIntervals(walks,{counts->
            val conflicts=walks.filter {counts[it]!=0L}
            options.edit().putStringSet("conflicts",conflicts.map {it.id}.toSet()).apply()
            val clear=walks-conflicts.toSet()
            if(clear.isEmpty())end() else sendSamples(clear){end()}
        },{recordSync(it);end()})
    }
    if(workouts.isEmpty())sendWalks()
    else if(!permitted(HealthPermissions.WRITE_EXERCISE)){
        recordSync("Grant exercise write access before syncing workouts.");sendWalks()
    }else sendSamples(workouts){sendWalks()}
}

@RequiresApi(34)
private fun MainActivity.removeShared(id:String){
    val walk=id.startsWith("walk-")
    val filter=if(walk)RecordIdFilter.fromClientRecordId(StepsRecord::class.java,id)
        else RecordIdFilter.fromClientRecordId(ExerciseSessionRecord::class.java,id)
    syncing=true
    fun failed(){syncing=false;recordSync("Could not remove the selected record. Check write permission.",setOf(id))}
    runCatching {
        getSystemService(HealthConnectManager::class.java).deleteRecords(listOf(filter),mainExecutor,
            object:OutcomeReceiver<Void?,HealthConnectException>{
                override fun onResult(result:Void?){
                    syncBook.edit().remove(id).putStringSet("failed",syncBook.getStringSet("failed",null).orEmpty()-id).apply()
                    syncing=false;recordSync();msg("Shared record removed")
                }
                override fun onError(error:HealthConnectException)=failed()
            })
    }.onFailure {failed()}
}

@RequiresApi(34)
@Composable internal fun SyncStatus(manualBusy:Boolean){
    val c=app
    val book=c.syncBook
    val diff=c.activityChanges()
    val ids=diff.fresh.map {it.id}.toSet()
    val conflicts=book.getStringSet("conflicts",null).orEmpty().intersect(ids)
    val failed=book.getStringSet("failed",null).orEmpty().intersect(ids+diff.edited.map {it.id}+diff.removed)
    val last=book.getLong("last",0)
    Detail("Last successful write",if(last>0)java.text.DateFormat.getDateTimeInstance().format(java.util.Date(last)) else "None recorded")
    Note("Last 30 days · ${ids.size} new · ${diff.same} unchanged · ${diff.edited.size} edits · ${diff.removed.size} removed locally. Pending includes ${failed.size} failed and ${conflicts.size} overlapping walks.")
    book.getString("error",null)?.let {Note("Last error · $it")}
    Note("Manual by default. Choose records for quick sync, then optionally enable triggers. Only new records are sent. Walks require overlap checks. Review conflicts and edits separately. Status covers this installation’s writes since 1.8.")
    fun option(name:String)=book.getBoolean(name,false)
    for((key,title) in listOf("workouts" to "Include workouts","walks" to "Include non-overlapping sensor walks","open" to "Sync on opening Repform","save" to "Sync after local saves")){
        Tick(title,option(key)){book.edit().putBoolean(key,it).apply();c.revision++}
    }
    val ready=!c.syncing && !manualBusy && !c.saving && !c.failedWrite
    Wide(if(c.syncing)"Syncing…" else "Sync new records / retry","Upload",false,ready && (option("walks") || option("workouts"))){c.syncNew()}
    for(x in diff.edited){
        Detail("Changed locally",x.describe())
        Link("Review update"){c.open("Update shared record?"){
            Note("Previously shared · "+book.getString(x.id,null)?.split("/")?.let {parts->
                x.copy(end=parts[0].toLong(),type=parts[1].toInt(),steps=parts[2].toInt()).describe()
            })
            Note("Replace with · "+x.describe())
            Wide("Update this record",enabled=!c.syncing){
                if(x !in c.activityChanges().edited){c.msg("Review the current changes again");c.back()}
                else {c.syncing=true;c.sendSamples(listOf(x)){c.syncing=false;c.msg(it)};c.back()}
            }
        }}
    }
    for(id in diff.removed){
        val whenText=java.text.DateFormat.getDateTimeInstance().format(java.util.Date(id.substringAfter('-').toLong()))
        val label=id.substringBefore('-')+" · "+whenText
        Link("Review removal · $label"){c.open("Remove shared record?"){
            Note("This Repform $label is no longer in your eligible local records. Only its own Health Connect client ID will be removed. This cannot be undone.")
            Wide("Delete this shared record",enabled=!c.syncing){
                if(id in c.activityChanges().removed)c.removeShared(id) else c.msg("Review the current changes again")
                c.back()
            }
        }}
    }
}
