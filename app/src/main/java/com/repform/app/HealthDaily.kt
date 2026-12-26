package com.repform.app

import android.content.pm.PackageManager
import android.health.connect.*
import android.health.connect.datatypes.*
import android.health.connect.datatypes.Record
import android.health.connect.datatypes.units.*
import android.os.OutcomeReceiver
import androidx.annotation.RequiresApi
import androidx.compose.runtime.*
import java.time.*

internal fun Day.shareTotals(kind:String)=when(kind){
    "Weight"->weight?.takeIf {it>0}?.let {listOf(it)}
    "Hydration"->water.takeIf {it>0}?.let {listOf(it.toDouble())}
    "Nutrition"->if(meals.isEmpty())null else (1..4).map {total(it)}
    else->null
}

@RequiresApi(34)
internal fun MainActivity.shareDay()=open("Share daily totals"){
    val choices=mapOf("Weight" to HealthPermissions.WRITE_WEIGHT,"Hydration" to HealthPermissions.WRITE_HYDRATION,
        "Nutrition" to HealthPermissions.WRITE_NUTRITION)
    var date by remember {mutableStateOf(today())}
    var kind by remember {mutableStateOf("Weight")}
    var busy by remember {mutableStateOf(false)}
    DateBox(date,max=today()){date=it}
    Choice("Share only",kind,choices.keys.toList()){kind=it}
    val permission=choices.getValue(kind)
    val values=app.s.days[date]?.shareTotals(kind)
    if(values==null){Note("No logged $kind for this date.");return@open}
    val zone=ZoneId.systemDefault()
    val start=LocalDate.parse(date).atStartOfDay(zone).toInstant()
    val end=minOf(start.atZone(zone).plusDays(1).toInstant(),Instant.now())
    val units=when(kind){"Weight"->listOf(" kg");"Hydration"->listOf(" ml");else->nutrientUnits}
    val text=values.mapIndexed {i,n->n.toString()+units[i]}.joinToString()
    Note("Review · $date · $text")
    Note(if(kind=="Weight")"Daily selected weight at local midnight (date marker)." else "Daily total from local midnight through ${end.atZone(zone)}.")
    Note("Sends the displayed fields, time, zone offset, manual entry method and Repform ID to Health Connect. Replaces this app’s previously shared total for the same date and type. Other apps may count overlapping data. Removing a local entry will not remove these totals from Health Connect.")
    val allowed=checkSelfPermission(permission)==PackageManager.PERMISSION_GRANTED
    Wide(if(!allowed)"Allow sharing $kind" else "Share reviewed $kind",enabled=!busy && end>start){
        if(!allowed){healthPermission.launch(permission);return@Wide}
        if(s.days[date]?.shareTotals(kind)!=values){msg("Totals changed. Review again.");return@Wide}
        busy=true
        fun failed(){busy=false;msg("Could not share. Check values and Health Connect permission.")}
        runCatching {
            val id="daily-$kind-$date"
            val v=maxOf(now(),syncBook.getLong(id,0)+1)
            val meta=Metadata.Builder().setClientRecordId(id).setClientRecordVersion(v)
                .setRecordingMethod(Metadata.RECORDING_METHOD_MANUAL_ENTRY).build()
            val record:Record=when(kind){
                "Weight"->WeightRecord.Builder(meta,start,Mass.fromGrams(values[0]*1000)).build()
                "Hydration"->HydrationRecord.Builder(meta,start,end,Volume.fromLiters(values[0]/1000)).build()
                else->NutritionRecord.Builder(meta,start,end).setEnergy(Energy.fromCalories(values[0]*1000))
                    .setProtein(Mass.fromGrams(values[1])).setTotalCarbohydrate(Mass.fromGrams(values[2]))
                    .setTotalFat(Mass.fromGrams(values[3])).build()
            }
            getSystemService(HealthConnectManager::class.java).insertRecords(listOf(record),mainExecutor,
                object:OutcomeReceiver<InsertRecordsResponse,HealthConnectException>{
                    override fun onResult(result:InsertRecordsResponse){
                        syncBook.edit().putLong(id,v).apply();busy=false;msg("Daily total shared")
                    }
                    override fun onError(error:HealthConnectException)=failed()
                })
        }.onFailure {failed()}
    }
}



@RequiresApi(34)
private fun Record.reading():HealthReading{
    val stamp=if(this is InstantRecord)time else (this as IntervalRecord).startTime
    val span=if(this is IntervalRecord)clock(Duration.between(startTime,endTime).seconds.toInt()) else ""
    val value=when(this){
        is WeightRecord->(weight.inGrams/1000).fmt()+" kg"
        is SleepSessionRecord->"Sleep session · $span"
        is DistanceRecord->distance.inMeters.fmt()+" m · $span"
        is ExerciseSessionRecord->(title?.toString()?.take(80)?:"Workout type $exerciseType")+" · $span"
        is HeartRateRecord->{
            val rates=samples.map {it.beatsPerMinute}
            if(rates.isEmpty())"No readings" else "${rates.min()}–${rates.max()} bpm · mean ${rates.average().fmt()} · ${rates.size} readings"
        }
        else->error("Unexpected data type")
    }
    return HealthReading(stamp.toEpochMilli(),metadata.dataOrigin.packageName,value)
}

@RequiresApi(34)
private fun <T:Record> MainActivity.readDay(type:Class<T>,date:String,finish:(List<HealthReading>?)->Unit){
    val start=LocalDate.parse(date).atStartOfDay(ZoneId.systemDefault())
    val range=TimeInstantRangeFilter.Builder().setStartTime(start.toInstant()).setEndTime(start.plusDays(1).toInstant()).build()
    val all=mutableListOf<HealthReading>()
    fun page(token:Long){
        if(isDestroyed)return
        runCatching {
            val request=ReadRecordsRequestUsingFilters.Builder(type).setTimeRangeFilter(range)
            if(token!=-1L)request.setPageToken(token)
            getSystemService(HealthConnectManager::class.java).readRecords(request.build(),mainExecutor,
                object:OutcomeReceiver<ReadRecordsResponse<T>,HealthConnectException>{
                    override fun onResult(result:ReadRecordsResponse<T>){
                        for(r in result.records)if(r.metadata.dataOrigin.packageName!=packageName)all.add(r.reading())
                        if(result.nextPageToken==-1L)finish(all.sortedBy {it.stamp}) else page(result.nextPageToken)
                    }
                    override fun onError(error:HealthConnectException)=finish(null)
                })
        }.onFailure {finish(null)}
    }
    page(-1)
}

@RequiresApi(34)
internal fun MainActivity.importDay()=open("Import a Health Connect day"){
    val choices=mapOf("Workouts" to HealthPermissions.READ_EXERCISE,"Weight" to HealthPermissions.READ_WEIGHT,
        "Sleep" to HealthPermissions.READ_SLEEP,"Heart rate" to HealthPermissions.READ_HEART_RATE,"Distance" to HealthPermissions.READ_DISTANCE)
    var date by remember {mutableStateOf(today())}
    var kind by remember {mutableStateOf("Workouts")}
    DateBox(date,max=today()){date=it}
    Choice("Import only",kind,choices.keys.toList()){kind=it}
    val permission=choices.getValue(kind)
    app.revision
    val allowed=checkSelfPermission(permission)==PackageManager.PERMISSION_GRANTED
    Note("Review other apps’ records. Only selected summaries are saved to the separate local journal. Private daily copies include them. Portable backups and Health Connect sync exclude them. Sources can overlap.")
    key(date,kind,allowed){
        var rows by remember {mutableStateOf<List<HealthReading>?>(null)}
        var busy by remember {mutableStateOf(false)}
        var count by remember {mutableIntStateOf(20)}
        fun finish(data:List<HealthReading>?){rows=data;busy=false;if(data==null)msg("Read failed. Check the date and access.")}
        Wide(if(!allowed)"Allow reading $kind" else "Import $kind",enabled=!busy){
            if(!allowed){healthPermission.launch(permission);return@Wide}
            busy=true
            when(kind){
                "Workouts"->readDay(ExerciseSessionRecord::class.java,date,::finish)
                "Weight"->readDay(WeightRecord::class.java,date,::finish)
                "Sleep"->readDay(SleepSessionRecord::class.java,date,::finish)
                "Distance"->readDay(DistanceRecord::class.java,date,::finish)
                else->readDay(HeartRateRecord::class.java,date,::finish)
            }
        }
        rows?.let {list->
            val chosen=remember(list){mutableStateListOf<HealthReading>()}
            val saved=s.healthImports["$date/$kind"].orEmpty()
            Detail("Imported summaries",list.size)
            Wide("Save ${chosen.size} to local journal",enabled=chosen.isNotEmpty() && !busy){
                val n=s.keepReadings(date,kind,chosen.toList())
                chosen.clear();saveWithMessage("$n new summaries saved")
            }
            Link("Clear imported readings"){rows=null}
            for(row in list.take(count)){
                Note(java.text.DateFormat.getDateTimeInstance().format(java.util.Date(row.stamp))+" · "+row.origin)
                if(row in saved)Txt(row.value+" · Saved") else Tick(row.value,row in chosen){if(it)chosen.add(row) else chosen.remove(row)}
            }
            if(list.size>count)Link("More readings"){count+=20}
        }
    }
}
