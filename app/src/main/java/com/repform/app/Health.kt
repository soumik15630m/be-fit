package com.repform.app

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.health.connect.*
import android.health.connect.datatypes.Device
import android.health.connect.datatypes.ExerciseSessionRecord
import android.health.connect.datatypes.ExerciseSessionType
import android.health.connect.datatypes.Metadata
import android.health.connect.datatypes.Record
import android.health.connect.datatypes.StepsRecord
import android.os.Build
import android.os.Bundle
import android.os.OutcomeReceiver
import android.widget.ScrollView
import android.widget.TextView
import androidx.annotation.RequiresApi
import androidx.compose.runtime.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private const val privacy="Repform uses Health Connect only when you ask. Read steps displays today’s total on this screen without storing it or adding it to local walks. Sync workouts shares workout type and timing. Sync walks shares sensor step counts and timing. Neither action shares your photos, body measurements, exercise notes or individual lifts. Repform does not send health records to a server. Other apps with access to Health Connect may read shared records. Manage permissions or delete shared data in Health Connect. Revoking access does not delete existing records."

class HealthPrivacy:Activity(){
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        val pad=(24*resources.displayMetrics.density).toInt()
        setContentView(ScrollView(this).apply {
            addView(TextView(context).apply {
                text="Repform · Health Connect\n\n"+privacy
                textSize=17f
                setPadding(pad,pad*3,pad,pad*2)
            })
        })
    }
}

data class ActivitySample(val id:String,val start:Long,val end:Long,val type:Int=-1,val steps:Int=0)
fun Store.samples(walk:Boolean,time:Long=now()):List<ActivitySample>{
    val since=time-30*86400000L
    return if(walk)days.values.flatMap {it.cardio}.filter {
        it.walkId in since until time && it.walkId>0 && it.kind=="Walk" && it.steps>0
    }.distinctBy {it.walkId}.map {
        ActivitySample("walk-${it.walkId}",it.walkId,minOf(time,it.walkId+it.min*60000L),steps=it.steps)
    } else sessions.filter {
        it.start in since until time && it.duration>0 && it.logged().isNotEmpty()
    }.map {
        ActivitySample("session-${it.start}",it.start,minOf(time,it.start+it.duration*1000L),plan[it.i].type)
    }
}

fun MainActivity.health()=open("Health Connect"){
    if(Build.VERSION.SDK_INT<34 || !healthAvailable()){
        Note("Health Connect integration needs Android 14 or later with Health Connect available. Repform’s local tracking works independently.")
    }else HealthPanel()
}

@RequiresApi(34)
private fun MainActivity.healthAvailable()=runCatching {getSystemService(HealthConnectManager::class.java)!=null}.getOrDefault(false)

@RequiresApi(34)
@Composable private fun HealthPanel(){
    val c=app
    var status by remember {mutableStateOf("")}
    var busy by remember {mutableStateOf(false)}
    fun allowed(permission:String)=c.checkSelfPermission(permission)==PackageManager.PERMISSION_GRANTED
    fun finish(message:String){busy=false;status=message}
    fun perform(permission:String,action:()->Unit){
        if(!allowed(permission)){
            c.healthPermission.launch(permission)
            return
        }
        busy=true;status="Working…"
        runCatching(action).onFailure {finish("Unavailable. Check Health Connect access and try again.")}
    }
    val read=HealthPermissions.READ_STEPS
    Detail("Repform steps today",c.s.day().steps())
    Wide(if(allowed(read))"Read today’s steps" else "Allow reading steps","Footprints",enabled=!busy){
        perform(read){c.readSteps(::finish)}
    }
    Note("Share the last 30 days on demand. Grant access, then tap Sync. Each record has a stable ID for repeat syncs.")
    for(walk in listOf(false,true)){
        val permission=if(walk)HealthPermissions.WRITE_STEPS else HealthPermissions.WRITE_EXERCISE
        val title=if(walk)"sensor walks" else "workouts"
        val samples=c.s.samples(walk)
        val label=if(allowed(permission))"Sync ${samples.size} $title" else "Allow writing $title"
        Wide(label,"Upload",false,enabled=!busy && (samples.isNotEmpty() || !allowed(permission))){
            perform(permission){c.sendSamples(samples,::finish)}
        }
    }
    if(status.isNotEmpty())Note(status)
    Link("Manage access","Settings"){
        runCatching {
            c.startActivity(Intent(HealthConnectManager.ACTION_MANAGE_HEALTH_PERMISSIONS)
                .putExtra(Intent.EXTRA_PACKAGE_NAME,c.packageName))
        }.onFailure {c.msg("Open Health Connect in Android Settings")}
    }
    Note(privacy)
}

@RequiresApi(34)
private fun MainActivity.readSteps(finish:(String)->Unit){
    val start=LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant()
    val range=TimeInstantRangeFilter.Builder().setStartTime(start).setEndTime(Instant.now()).build()
    val total=StepsRecord.STEPS_COUNT_TOTAL
    val query=AggregateRecordsRequest.Builder<Long>(range).addAggregationType(total).build()
    getSystemService(HealthConnectManager::class.java).aggregate(query,mainExecutor,
        object:OutcomeReceiver<AggregateRecordsResponse<Long>,HealthConnectException>{
            override fun onResult(result:AggregateRecordsResponse<Long>){
                finish("Health Connect today · ${result.get(total)?:0} steps")
            }
            override fun onError(error:HealthConnectException){finish("Could not read steps. Check Health Connect access.")}
        })
}

@RequiresApi(34)
private fun MainActivity.sendSamples(samples:List<ActivitySample>,finish:(String)->Unit){
    val manager=getSystemService(HealthConnectManager::class.java)
    fun batch(start:Int){
        if(start==samples.size){finish("Synced $start records with Health Connect.");return}
        val end=minOf(start+100,samples.size)
        runCatching {
            val records=samples.subList(start,end).map<ActivitySample,Record> {x->
                val metadata=Metadata.Builder().setClientRecordId(x.id).setClientRecordVersion(1)
                    .setDevice(Device.Builder().setType(Device.DEVICE_TYPE_PHONE).build())
                    .setRecordingMethod(Metadata.RECORDING_METHOD_ACTIVELY_RECORDED).build()
                val from=Instant.ofEpochMilli(x.start)
                val to=Instant.ofEpochMilli(x.end)
                if(x.steps>0)StepsRecord.Builder(metadata,from,to,x.steps.toLong()).build()
                else {
                    val type=if(x.type==3)ExerciseSessionType.EXERCISE_SESSION_TYPE_OTHER_WORKOUT
                        else ExerciseSessionType.EXERCISE_SESSION_TYPE_STRENGTH_TRAINING
                    ExerciseSessionRecord.Builder(metadata,from,to,type).setTitle("Repform · "+types[x.type]).build()
                }
            }
            manager.insertRecords(records,mainExecutor,object:OutcomeReceiver<InsertRecordsResponse,HealthConnectException>{
                override fun onResult(result:InsertRecordsResponse){batch(end)}
                override fun onError(error:HealthConnectException){finish("Synced $start records. Check access and retry.")}
            })
        }.onFailure {finish("Sync stopped after $start records. Check Health Connect and retry.")}
    }
    batch(0)
}
