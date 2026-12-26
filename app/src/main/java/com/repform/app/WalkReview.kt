package com.repform.app

import java.time.*

internal val walkModes=listOf("Outdoor","Indoor","Treadmill")
internal fun stampTime(ms:Long)=Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalTime().toString().take(5)
internal fun Store.stepPace(steps:Int,time:LocalTime=LocalTime.now()):String{
    if(steps>=stepGoal)return "goal reached"
    val hours=(86400-time.toSecondOfDay())/3600.0
    return "${kotlin.math.ceil((stepGoal-steps)/hours).toLong()} steps/h to midnight"
}

internal fun MainActivity.walkSummary(date:String="",x:Cardio,day:Day?=null):Unit=open("Walk summary"){
    val key=date.ifBlank {s.days.entries.firstOrNull {it.value===day}?.key.orEmpty()}
    Detail(key,x.environment?:"Walk")
    Detail("Steps",x.steps)
    if(x.uncertain)Note("The sensor was quiet or did not finish sending updates. The last steps may be missing.")
    if(x.walkId>0 && walkDate(x.walkId,ZoneId.systemDefault())!=walkDate(x.end-1,ZoneId.systemDefault()))
        Note("This walk crossed midnight. Daily entries use the sensor event date. Delayed batches can shift steps between dates.")
    Detail("Moving time",x.durationLabel())
    if(x.end>x.walkId && x.walkId>0)Detail("Elapsed",clock(((x.end-x.walkId)/1000).toInt()))
    val distance=x.distanceKm.takeIf {it>0}?:x.steps*s.strideCm/100000.0
    if(distance>0){
        Detail(if(x.distanceKm>0)"Distance" else "Estimated distance",distance.fmt()+" km")
        Detail("Pace",clock((x.millis()/1000/distance).toInt())+" / km")
    }else Note("Add distance in Edit activity or set your step length in Walk history & goals.")
    if(x.steps>0)Detail("Cadence",(x.steps*60000.0/x.millis()).fmt()+" steps/min")
    val comparable=s.days.toSortedMap().filterKeys {it<=key}.values.flatMap {it.cardio}.takeWhile {it!==x}
        .filter {it.kind=="Walk" && it.environment==x.environment && it.millis().toDouble() in x.millis()*.75..x.millis()*1.25}.takeLast(5)
    if(comparable.isNotEmpty()){
        val avg=comparable.map {it.steps}.average()
        Detail("Similar walks",comparable.size)
        Detail("Previous average",avg.fmt()+" steps")
        Detail("Change",(x.steps-avg).fmt()+" steps")
    }else Note("Comparisons use up to five earlier walks in the same environment within 25% of this duration.")
    val d=s.days[key]
    val index=d?.cardio?.indexOfFirst {it===x}?:-1
    if(index>=0 && day==null)Link("Edit activity","Pencil"){back();editActivity(requireNotNull(d),index)}
    Wide("Done"){back()}
}
internal fun MainActivity.recoverInterruptedWalk():Boolean{
    val storage=getSharedPreferences("walk",android.content.Context.MODE_PRIVATE)
    val live=WalkService.current
    if((live!=null && !live.interrupted) || s.timedWalk!=null)return false
    val raw=storage.getString("active",null)?:return false
    if(modals.any {it.title=="Interrupted walk"})return true
    val paused=live?:gson.fromJson(raw,Walk::class.java).recover()
    storage.edit().putString("active",gson.toJson(paused)).apply()
    open("Interrupted walk"){
        Note("Paused at ${stampTime(paused.paused)} · ${paused.steps} steps · ${clock((paused.activeMs()/1000).toInt())}. Time after the last reliable reading is excluded.")
        fun command(action:String){
            if(WalkService.current?.id?.let {it!=paused.id}==true || !storage.contains("active")){back();return}
            if(action==WalkService.TOGGLE && WalkService.current?.paused==0L){back();return}
            startService(walkIntent(paused,action))
            back()
        }
        val ready=app.canTrack() && stepSensor()!=null
        if(!ready){
            Note("Resuming needs a step sensor and physical activity access. You can still save or discard.")
            Link("App settings"){systemSettings()}
        }
        Wide("Resume",enabled=ready){command(WalkService.TOGGLE)}
        Wide("Save walk",primary=false){command(WalkService.STOP)}
        Link("Discard",color=Red){command(WalkService.DISCARD)}
    }
    return true
}
