package com.repform.app

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.fillMaxWidth
import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler
import java.io.StringReader
import java.time.Instant
import javax.xml.parsers.SAXParserFactory

internal fun readTrack(text:String):List<Fix>{
    require(!text.contains("<!",ignoreCase=true))
    val points=mutableListOf<Fix>()
    val parser=SAXParserFactory.newInstance().apply {isNamespaceAware=true;isValidating=false}.newSAXParser()
    parser.parse(org.xml.sax.InputSource(StringReader(text)),object:DefaultHandler(){
        var gap=true
        var point:Fix?=null
        val value=StringBuilder()
        override fun startElement(uri:String,name:String,q:String,attrs:Attributes){
            value.clear()
            when(name){
                "trkseg","rte"->gap=true
                "trkpt","rtept"->{
                    require(point==null)
                    point=Fix(0,attrs.getValue("lat").toDouble(),attrs.getValue("lon").toDouble(),gap=gap)
                    gap=false
                }
            }
        }
        override fun characters(chars:CharArray,start:Int,length:Int){value.append(chars,start,length)}
        override fun endElement(uri:String,name:String,q:String){
            val p=point?:return
            when(name){
                "time"->point=p.copy(at=Instant.parse(value.toString().trim()).toEpochMilli())
                "ele"->point=p.copy(altitude=value.toString().trim().toDouble())
                "trkpt","rtept"->{
                    require(p.valid() && p.at>(points.lastOrNull()?.at?:0L))
                    points+=p;point=null
                }
            }
        }
    })
    require(points.size>1 && points.last().at<=now() && points.trackKm() in 0.0..10000.0)
    return points
}

internal fun List<Fix>.hidePlaces(radius:Int,extra:Fix?=null):List<Fix>{
    if(isEmpty() || radius<=0)return this
    val places=listOfNotNull(first(),last(),extra)
    var gap=true
    return buildList {
        for(p in this@hidePlaces){
            if(places.any {p.metres(it)<radius})gap=true
            else {add(p.copy(gap=p.gap || gap));gap=false}
        }
    }
}

internal fun List<Fix>.gpx()=buildString {
    appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
    appendLine("""<gpx version="1.1" creator="Repform" xmlns="http://www.topografix.com/GPX/1/1"><trk><trkseg>""")
    for((i,p) in this@gpx.withIndex()){
        if(i>0 && p.gap)appendLine("</trkseg><trkseg>")
        append("""<trkpt lat="${p.lat}" lon="${p.lon}">""")
        p.altitude?.let {append("<ele>$it</ele>")}
        appendLine("<time>${Instant.ofEpochMilli(p.at)}</time></trkpt>")
    }
    appendLine("</trkseg></trk></gpx>")
}

internal fun MainActivity.shareTrack(points:List<Fix>)=open("Export GPX"){
    var radius by remember {mutableStateOf("300")}
    var extra by remember {mutableStateOf(false)}
    var fraction by remember {mutableFloatStateOf(.5f)}
    Choice("Hide around both ends · metres",radius,listOf("100","300","500","1000","0")){radius=it}
    Tick("Hide a third place along this route",extra){extra=it}
    if(extra){
        Scrubber(fraction,androidx.compose.ui.Modifier.fillMaxWidth()){fraction=it}
        Note("Extra place at "+stampTime(points[((points.size-1)*fraction).toInt()].at))
    }
    val selection=remember(radius,fraction,extra){
        points.hidePlaces(radius.toInt(),points[((points.size-1)*fraction).toInt()].takeIf {extra})
    }
    TrackPreview(selection)
    Note("Shares exact coordinates, times and available elevation of ${selection.size} remaining points. Hiding places removes all points inside the selected radius, including return visits. A zero radius shares everything. The remaining path may still identify you.")
    Wide("Export these points",enabled=selection.size>=2){export("walk.gpx",selection.gpx())}
}

internal fun MainActivity.importTrack(text:String)=open("Review GPX walk"){
    val path=remember {runCatching {readTrack(text)}.getOrNull()}
    if(path==null){Note("Choose a GPX track with valid coordinates and increasing timestamps for every point.");return@open}
    val stamp=path.first().at
    val date=walkDate(stamp,java.time.ZoneId.systemDefault()).toString()
    val ms=path.zipWithNext().sumOf {(a,b)->if(b.gap)0L else b.at-a.at}
    val distance=path.trackKm()
    TrackPreview(path)
    Detail(date,distance.fmt()+" km · "+clock((ms/1000).toInt()))
    Note("Imports as one walk on the start date with precise route and timing. No steps or heart samples. Matching timestamps are skipped.")
    val duplicate=app.s.days.values.any {d->d.cardio.any {it.track?.firstOrNull()?.at==stamp}}
    if(duplicate)Note("Already recorded.")
    Wide("Import walk",enabled=!duplicate && ms>0){
        s.day(date).cardio+=Cardio("Walk",(ms/60000).toInt(),activeMs=ms,distanceKm=distance,track=path)
        saveWithMessage("Route imported");go(0)
    }
}
