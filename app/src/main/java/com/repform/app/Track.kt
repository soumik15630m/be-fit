package com.repform.app

import kotlin.math.*

data class Fix(val at:Long,val lat:Double,val lon:Double,val altitude:Double?=null,val gap:Boolean=false){
    fun valid()=at>0 && lat in -90.0..90.0 && lon in -180.0..180.0 && (altitude==null || altitude in -1000.0..20000.0)
    fun metres(b:Fix):Double {
        val rad=PI/180
        val h=sin((lat-b.lat)*rad/2).pow(2)+cos(lat*rad)*cos(b.lat*rad)*sin((lon-b.lon)*rad/2).pow(2)
        return 12742000*asin(sqrt(h.coerceIn(0.0,1.0)))
    }
}
data class Pulse(val at:Long,val bpm:Int)

internal fun List<Fix>.trackKm()=zipWithNext().sumOf {(a,b)->if(b.gap)0.0 else a.metres(b)}/1000

internal fun List<Fix>.splits():List<Long>{
    val out=mutableListOf<Long>()
    var metres=0.0
    var time=0.0
    for((a,b) in zipWithNext()){
        if(b.gap)continue
        val distance=a.metres(b)
        if(distance<=0)continue
        var left=distance
        while(left>0){
            val part=min(1000-metres,left)
            time+=(b.at-a.at)*part/distance
            metres+=part;left-=part
            if(metres>=999.999999){out+=time.roundToLong();time=0.0;metres=0.0}
        }
    }
    return out
}

internal fun Walk.withFix(f:Fix,accuracy:Float):Walk{
    if(paused>0 || !gps || f.at<maxOf(id,resumedAt,movingAt.takeIf {reading==0L}?:0L) || !f.valid() || accuracy !in 0f..35f)return this
    val prev=track?.lastOrNull()
    if(prev!=null && !f.gap){
        val dt=f.at-prev.at
        val metres=f.metres(prev)
        if(dt<3000 || metres<max(3.0,accuracy*.5) || (dt<=60000 && metres*1000/dt>10))return this
    }
    if(prev!=null && f.at<=prev.at)return this
    val next=f.copy(gap=f.gap || prev==null || f.at-prev.at>60000)
    return copy(track=track.orEmpty()+next)
}

internal fun Cardio.segment(start:Long,until:Long):Cardio{
    val fixes=track?.filter {it.at in start until until}
    return copy(track=fixes,pulses=pulses?.filter {it.at in start until until},distanceKm=fixes.orEmpty().trackKm())
}
