package com.repform.app

import java.time.Instant
import java.time.ZoneId

internal fun walkDate(time:Long,zone:ZoneId)=Instant.ofEpochMilli(time).atZone(zone).toLocalDate()

// Store cumulative totals at midnight. A hardware batch belongs to its sensor timestamp.
internal fun Walk.checkpointDay(time:Long):Walk {
    if(time<=id || paused!=0L)return this
    val zone=zoneId?.let {ZoneId.of(it)}?:ZoneId.systemDefault()
    val end=walkDate(time,zone)
    var day=walkDate(maxOf(id,reading,movingAt),zone)
    if(!day.isBefore(end) || day.plusYears(1).isBefore(end))return this
    val times=dayTimes.orEmpty().toMutableMap()
    val counts=daySteps.orEmpty().toMutableMap()
    while(day.isBefore(end)){
        val key=day.toString()
        day=day.plusDays(1)
        times.putIfAbsent(key,activeMs(day.atStartOfDay(zone).toInstant().toEpochMilli()))
        counts.putIfAbsent(key,steps)
    }
    return copy(dayTimes=times,daySteps=counts)
}

internal fun Walk.stepsOn(day:String):Int {
    val before=daySteps.orEmpty().filterKeys {it<day}.values.maxOrNull()?:0
    val last=daySteps?.get(day)?:if(day==date || day==walkDate(maxOf(id,reading,movingAt),zoneId?.let {ZoneId.of(it)}?:ZoneId.systemDefault()).toString())steps else before
    return (last-before).coerceAtLeast(0)
}

internal fun Walk.parts(stop:Long):List<Pair<String,Cardio>> {
    val end=if(paused>0)paused else stop
    val w=checkpointDay(end)
    val full=w.entry(end)
    if(w.dayTimes.isNullOrEmpty())return listOf(date to full)
    val zone=zoneId?.let {ZoneId.of(it)}?:ZoneId.systemDefault()
    var start=id
    var used=0L
    var counted=0
    val result=mutableListOf<Pair<String,Cardio>>()
    fun emit(key:String,until:Long,total:Long,count:Int){
        val ms=(total-used).coerceAtLeast(0)
        if(ms>0 || count>counted)result.add(key to full.copy(min=(ms/60000).toInt(),walkId=start,
            end=until.coerceAtLeast(start+1),activeMs=ms.coerceAtLeast(1),steps=(count-counted).coerceAtLeast(0)).segment(start,if(until==end)until+1 else until))
        used=total;counted=count;start=until
    }
    for((day,ms) in w.dayTimes.toSortedMap()){
        val at=java.time.LocalDate.parse(day).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        if(at in (start+1)..end)emit(day,at,ms,w.daySteps?.get(day)?:counted)
    }
    emit(walkDate(end,zone).toString(),end,full.millis(),steps)
    return result.ifEmpty {listOf(date to full)}
}
