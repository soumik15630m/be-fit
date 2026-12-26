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
internal fun Walk.recoverTimer(idSaved:Long,last:Long):Walk{
    if(!timerOnly || paused>0)return this
    val reliable=maxOf(id+breaks,movingAt,reading,if(id==idSaved)last else 0L)
    return checkpointDay(reliable).copy(reading=reliable).recover()
}
internal fun MainActivity.checkpointWalk(force:Boolean=false){
    val w=s.timedWalk?:return
    if(w.paused>0)return
    val p=getSharedPreferences("timed_walk",0)
    val at=now()
    if(force || p.getLong("id",0)!=w.id || at-p.getLong("seen",0)>=15000L)
        p.edit().putLong("id",w.id).putLong("seen",at).apply()
}
internal fun MainActivity.recoverTimerWalk(){
    val w=s.timedWalk?:return
    val p=getSharedPreferences("timed_walk",0)
    val paused=w.recoverTimer(p.getLong("id",0),p.getLong("seen",0))
    if(paused!==w){s.timedWalk=paused;save()}
}
internal fun MainActivity.recoverInterruptedWalk():Boolean{
    s.timedWalk?.let {w->
        if(!w.interrupted)return false
        if(modals.none {it.title=="Interrupted walk"})open("Interrupted walk"){
            Note("Timer paused at ${stampTime(w.paused)} · ${clock((w.activeMs()/1000).toInt())}. The gap after the last checkpoint is excluded.")
            fun finish(action:String){
                back()
                if(s.timedWalk===w)walkCommand(action)
            }
            Wide("Resume"){finish(WalkService.TOGGLE)}
            Wide("Save walk",primary=false){finish(WalkService.STOP)}
            Link("Discard",color=Red){finish(WalkService.DISCARD)}
        }
        return true
    }
    val storage=getSharedPreferences("walk",android.content.Context.MODE_PRIVATE)
    val live=WalkService.current
    if(live!=null && !live.interrupted)return false
    val raw=storage.getString("active",null)?:return false
    if(modals.any {it.title=="Interrupted walk"})return true
    val paused=live?:gson.fromJson(raw,Walk::class.java).recover()
    storage.edit().putString("active",gson.toJson(paused)).apply()
    open("Interrupted walk"){
        Note("Paused at ${stampTime(paused.paused)} · ${paused.steps} steps · ${clock((paused.activeMs()/1000).toInt())}. Time after the last reliable reading is excluded.")
        fun command(action:String){
            val saved=storage.getString("active",null)?.let {gson.fromJson(it,Walk::class.java)}
            if(saved?.acceptsCommand(paused.id,paused.paused,paused.resumedAt)!=true){
                back()
                msg("Walk changed. Review the latest state.")
                return
            }
            runCatching {startService(walkIntent(paused,action))}.onFailure {
                msg("Walk remains paused. Try again with Repform open.")
                return
            }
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
