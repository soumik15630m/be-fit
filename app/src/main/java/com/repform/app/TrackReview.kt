package com.repform.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import kotlin.math.*

@Composable internal fun TrackPreview(points:List<Fix>){
    if(points.size<2){Note("Not enough locations to display the route.");return}
    val color=theme.accent
    val north=points.maxOf {it.lat}
    val south=points.minOf {it.lat}
    val west=points.minOf {it.lon}
    val aspect=cos(north*PI/180)
    val width=(points.maxOf {it.lon}-west)*aspect
    Canvas(Modifier.fillMaxWidth().height(210.dp).padding(10.dp)){
        val scale=min(size.width/max(width,.000001),size.height/max(north-south,.000001))
        fun pos(p:Fix)=Offset(((p.lon-west-width/2/aspect)*aspect*scale+center.x).toFloat(),
            ((north-p.lat-(north-south)/2)*scale+center.y).toFloat())
        points.zipWithNext().forEach {(a,b)->if(!b.gap)drawLine(color,pos(a),pos(b),3.dp.toPx())}
        drawCircle(color,5.dp.toPx(),pos(points.first()))
        drawCircle(color,8.dp.toPx(),pos(points.last()),style=androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
    }
}

internal fun MainActivity.trackReview(x:Cardio)=open("Recorded sensors"){
    val points=x.track.orEmpty()
    if(points.isNotEmpty()){
        H("Route · north up")
        TrackPreview(points)
        if(points.size>1)Link("Review GPX export","Download"){shareTrack(points)}
        val distance=points.trackKm()
        Detail("Recorded distance",distance.fmt()+" km")
        if(distance>0)Detail("Active pace",clock((x.millis()/1000/distance).toInt())+" / km")
        val heights=points.mapNotNull {it.altitude}
        if(heights.isNotEmpty()){
            Detail("GPS elevation",heights.min().fmt()+" to "+heights.max().fmt()+" m")
            val gain=points.zipWithNext().sumOf {(a,b)->if(b.gap || a.altitude==null || b.altitude==null)0.0 else max(0.0,b.altitude-a.altitude)}
            Detail("Estimated ascent",gain.fmt()+" m")
        }else Note("No altitude readings.")
        Note("Splits use recorded segments. Gaps and pauses are excluded. GPS distance and elevation are estimates.")
        points.splits().forEachIndexed {i,ms->Detail("Kilometre ${i+1}",clock((ms/1000).toInt()))}
    }
    val pulse=x.pulses.orEmpty()
    if(pulse.isNotEmpty()){
        H("Heart rate · device sensor")
        val rates=pulse.map {it.bpm}
        Detail("Mean of samples",rates.average().fmt()+" bpm")
        Detail("Range","${rates.min()}–${rates.max()} bpm")
        Note("Signal gaps over 15 seconds and pauses are left blank.")
        val color=LocalPalette.current.accent
        val min=rates.min()
        val span=(rates.max()-min).coerceAtLeast(1)
        Canvas(Modifier.fillMaxWidth().height(120.dp).padding(6.dp)){
            fun pos(p:Pulse)=Offset(size.width*((p.at-x.walkId).toFloat()/(x.end-x.walkId).coerceAtLeast(1)).coerceIn(0f,1f),
                size.height*(1f-(p.bpm-min).toFloat()/span))
            pulse.forEach {drawCircle(color,2.dp.toPx(),pos(it))}
            pulse.zipWithNext().forEach {(a,b)->if(b.at-a.at<=15000)drawLine(color,pos(a),pos(b),2.dp.toPx())}
        }
        val gaps=(listOf(x.walkId)+pulse.map {it.at}+x.end).zipWithNext().filter {it.second-it.first>15000}
        Detail("Gaps",gaps.size)
        for((a,b) in gaps.take(15))Note(stampTime(a)+" – "+stampTime(b)+" · "+clock(((b-a)/1000).toInt()))
    }
}
