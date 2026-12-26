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

class HealthPrivacy:Activity(){
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        val pad=(24*resources.displayMetrics.density).toInt()
        setContentView(ScrollView(this).apply {
            addView(TextView(context).apply {
                text=getString(R.string.health_policy,getString(R.string.health_privacy))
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
        it.walkId in since until time && it.walkId>0 && it.kind=="Walk" && it.steps>0 && !it.timerOnly
    }.distinctBy {it.walkId}.map {
        ActivitySample("walk-${it.walkId}",it.walkId,minOf(time,it.end.takeIf {t->t>it.walkId}?:it.walkId+it.millis()),steps=it.steps)
    } else (sessions+quickLogs.filter {it.i==FREE_WORKOUT}).filter {
        it.start in since until time && it.duration>0 && it.logged().isNotEmpty()
    }.map {
        val end=it.ended.takeIf {t->t>it.start}?:it.start+it.duration*1000L+it.breaks
        ActivitySample("session-${it.start}",it.start,minOf(time,end),plan.getOrNull(it.i)?.type?:3)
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
    var from by remember {mutableStateOf(today())}
    var until by remember {mutableStateOf(today())}
    DateBox(from,"Steps from",max=until){from=it}
    DateBox(until,"Through",min=from,max=today()){until=it}
    val valid=until<=from.add(29)
    if(!valid)Note("Read up to 30 days at once.")
    Wide(if(allowed(read))"Read steps" else "Allow reading steps","Footprints",enabled=!busy && valid){
        perform(read){c.readSteps(from,until,::finish)}
    }
    if(c.healthSteps.isNotEmpty() && allowed(read)){
        Note("These on-demand totals are held in memory. They can include Repform walks. The sources are never added together.")
        if(today() in c.healthSteps)Tick("Use Health Connect for today’s step goal",c.preferHealth){c.preferHealth=it}
        for((date,r) in c.healthSteps.toSortedMap().filterKeys {it in from..until})Detail(date,"${r.first} steps")
        Link("Clear readings"){c.healthSteps.clear();c.preferHealth=false}
    }
    Note("Share the last 30 days on demand. Grant access, then tap Sync. Each record has a stable ID for repeat syncs.")
    for(walk in listOf(false,true)){
        val permission=if(walk)HealthPermissions.WRITE_STEPS else HealthPermissions.WRITE_EXERCISE
        val title=if(walk)"sensor walk" else "workout"
        val samples=c.s.samples(walk)
        val label=if(allowed(permission))"Sync ${samples.size.quantity(title)}" else "Allow writing ${title}s"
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
    Note(c.getString(R.string.health_privacy))
}

@RequiresApi(34)
private fun MainActivity.readSteps(date:String,until:String,finish:(String)->Unit){
    val day=LocalDate.parse(date)
    val start=day.atStartOfDay(ZoneId.systemDefault()).toInstant()
    val end=minOf(Instant.now(),day.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant())
    val range=TimeInstantRangeFilter.Builder().setStartTime(start).setEndTime(end).build()
    val total=StepsRecord.STEPS_COUNT_TOTAL
    val query=AggregateRecordsRequest.Builder<Long>(range).addAggregationType(total).build()
    getSystemService(HealthConnectManager::class.java).aggregate(query,mainExecutor,
        object:OutcomeReceiver<AggregateRecordsResponse<Long>,HealthConnectException>{
            override fun onResult(result:AggregateRecordsResponse<Long>){
                if(isDestroyed)return
                val count=result.get(total)
                if(count==null)healthSteps.remove(date) else healthSteps[date]=count to end.toEpochMilli()
                if(date==until)finish("Read through $date. Days without records are omitted.")
                else runCatching {readSteps(date.add(1),until,finish)}.onFailure {finish("Read through $date. Check access and retry.")}
            }
            override fun onError(error:HealthConnectException){finish("Could not read steps. Check Health Connect access.")}
        })
}

@RequiresApi(34)
private fun MainActivity.sendSamples(samples:List<ActivitySample>,finish:(String)->Unit){
    val manager=getSystemService(HealthConnectManager::class.java)
    fun batch(start:Int){
        if(start==samples.size){finish("Synced ${start.quantity("record")} with Health Connect.");return}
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
