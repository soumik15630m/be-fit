package com.repform.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.semantics.*
import kotlin.math.*

import androidx.compose.ui.graphics.drawscope.clipRect
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.util.Base64
import android.net.Uri
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.layout.ContentScale
import java.io.ByteArrayOutputStream

internal fun pointsByDate(series:List<Pair<String,Double>>):List<Float>{
    val dates=series.map {java.time.LocalDate.parse(it.first).toEpochDay()}
    val first=dates.minOrNull()?:return emptyList()
    val span=dates.max()-first
    return dates.map {if(span==0L).5f else (it-first).toFloat()/span}
}
@Composable fun Chart(data:List<Pair<String,Double>>,unit:String,target:Double?=null){
    if(data.isEmpty()){Empty("No entries yet");return}
    val c=app
    val sorted=remember(data){data.sortedBy {it.first}}
    var range by remember {mutableIntStateOf(0)}
    var smooth by remember {mutableStateOf(false)}
    val series=remember(sorted,range){
        if(range==0)sorted else sorted.filter {it.first>=sorted.last().first.add(1-range)}
    }
    val averages=remember(series){rollingWeek(series)}
    val goal=target?.takeIf {it>0}
    Row(Modifier.horizontalScroll(rememberScrollState())){
        for(n in listOf(0,7,30,90))Chip(if(n==0)"All" else "${n}d",range==n,true){range=n}
        Chip("7d mean",smooth,true){smooth=!smooth}
        Link("Table"){c.open("Chart data · $unit"){
            Note("Date · value · trailing 7-day average. Only recorded points in this range are included.")
            series.indices.reversed().forEach {i->Detail(series[i].first,"${series[i].second.fmt()} $unit · ${averages[i].fmt()} $unit")}
        }}
    }
    var index by remember(series){ mutableIntStateOf(series.lastIndex) }
    val accent=theme.accent
    val line=theme.line
    val low=minOf(goal?:Double.MAX_VALUE,series.minOf {it.second})
    val high=maxOf(goal?:-Double.MAX_VALUE,series.maxOf {it.second})
    val positions=remember(series){pointsByDate(series)}
    Detail("Y axis","${low.fmt()}–${high.fmt()} $unit")
    val period=series.first().first.date("d MMM yyyy")+" – "+series.last().first.date("d MMM yyyy")
    val summary="$period · ${series.size} readings · latest ${series.last().second.fmt()} $unit"
    val secondary=Sub
    if(goal!=null)Txt("Goal · ${goal.fmt()} $unit",13,color=accent)
    Canvas(Modifier.semantics {contentDescription=summary}.fillMaxWidth().height(164.dp).padding(12.dp,20.dp).pointerInput(series){
        detectTapGestures {tap->index=positions.indices.minBy {abs(positions[it]*size.width-tap.x)}}
    }){
        for(i in 0..4)drawLine(line,Offset(0f,size.height*i/4),Offset(size.width,size.height*i/4),1.dp.toPx())
        fun y(n:Double)=if(high==low)center.y else (size.height*(high-n)/(high-low)).toFloat()
        goal?.let {drawLine(accent,Offset(0f,y(it)),Offset(size.width,y(it)),2.dp.toPx(),pathEffect=PathEffect.dashPathEffect(floatArrayOf(10f,8f)))}
        if(smooth)for(i in 1..averages.lastIndex)drawLine(secondary,Offset(size.width*positions[i-1],y(averages[i-1])),Offset(size.width*positions[i],y(averages[i])),3.dp.toPx())
        var prev:Offset?=null
        series.forEachIndexed { i,(_,value)->
            val pt=Offset(size.width*positions[i],
                if(high==low)center.y else (size.height*(high-value)/(high-low)).toFloat())
            prev?.let { drawLine(accent,it,pt,2.dp.toPx()) }
            drawCircle(accent,if(index==i)6.dp.toPx() else 3.dp.toPx(),pt);prev=pt
        }
    }
    Txt(period,12,color=Sub)
    if(smooth)Txt("7-day mean · ${averages[index].fmt()} $unit",13,color=Sub)
    val v=series[index]
    Flex {
        Round("ChevronLeft"){index=(index-1).coerceAtLeast(0)}
        Txt(v.first.date("d MMM yyyy")+" · "+v.second.fmt()+" "+unit,14,color=accent,modifier=Modifier.weight(1f),align=TextAlign.Center)
        Round("ChevronRight"){index=(index+1).coerceAtMost(series.lastIndex)}
    }
}
@Composable fun Body(){
    val c=app
    val s=c.s
    Heading("Body & strength","Your progress"){Round("Plus",label="Log measurements"){c.log("weight")}}
    Tabs(listOf("Body","Strength","Photos","Report"),c.tab){c.tab=it}
    when(c.tab){
        0->{
            var metric by remember { mutableStateOf("weight") }
            Panel("Measurements"){
                Choice("Metric",measures.getValue(metric),measures.values.toList()){value->metric=measures.entries.first {it.value==value}.key}
                key(metric){
                    Chart(s.measurements(metric),unit(metric),s.goals[metric]?.target)
                    MetricTargets(metric)
                }
                Wide("Log measurements","Plus"){c.log("weight")}
            }
            Gap(15)
            Panel("Trends"){
                val waist=s.measurements("waist").lastOrNull()?.second
                val rfm=if(waist!=null&&s.prefs.sex.isNotEmpty())64-20*s.prefs.height/waist+(if(s.prefs.sex=="Female")12 else 0) else 0.0
                Detail("Last weight",s.measurements("weight").lastOrNull()?.let{it.second.fmt()+" kg"}?:"—")
                Detail("7-day average",s.week("weight").mean("kg"));Detail("Prior 7 days",s.week("weight",7).mean("kg"))
                Detail("Latest waist",waist?.let {it.fmt()+" cm"}?:"—")
                Detail("Estimated body fat",if(rfm>0&&rfm<75)"≈ ${rfm.fmt()}%" else "—")
                Note("Adult relative fat mass estimate from height, waist and sex. Individual error can be several percentage points or more. This is not a clinical measurement.")
                Link("Height & optional sex setting"){c.settings()}
            }
            Gap(15)
            Panel("Sleep & readiness"){
                Chart(s.measurements("sleep"),"h")
                Detail("7-day average",s.week("sleep").mean("h"))
                s.days.filterValues {it.energy!=null||it.sleep!=null}.toSortedMap().entries.reversed().take(7).forEachIndexed { i,(date,d)->
                    Entry("Moon",date.date(),listOfNotNull(d.sleep?.let { it.fmt()+" h" },d.energy?.plus(" energy"),d.sore+" soreness").joinToString(" · "),"Pencil",i==0){c.log("sleep",date)}
                }
                Wide("Log sleep","Moon",false){c.log("sleep")}
            }
            ExtraTrends(s)
            Gap(18);Panel("Measurement log"){
                val records=s.days.filterValues {it.values().any { v->v!=null } || it.tape.isNotEmpty() || it.readings.isNotEmpty()}.toSortedMap().entries.reversed()
                if(records.isEmpty())Empty("No measurements recorded")
                records.forEachIndexed { i,(date,d)->
                    Entry("Ruler",date.date(),measures.keys.mapNotNull {k->d.metric(k)?.let { "${measures[k]} ${it.fmt()} ${unit(k)}" }}.joinToString(" · "),"Pencil",i==0){c.log("weight",date)}
                }
            }
        }
        1->{
            var exercise by remember { mutableStateOf(exercises.getValue("push")) }
            Panel("Performance"){
                Choice("Exercise",exercise.name,exercises.values.map {it.name}){name->exercise=exercises.values.first {it.name==name}}
                Strength(exercise)
            }
            Gap(15);Panel("Weekly lifting volume"){
                val log=s.trainingLog()
                Chart((5 downTo 0).mapNotNull {n->
                    val dates=days(7,n*7)
                    log.filter {it.date in dates}.takeIf {it.isNotEmpty()}?.let {dates.last() to it.sumOf {a->a.volume()}}
                },"kg")
                Note("External load × total reps, counting both hands and sides as appropriate. Excludes holds, skipped sets and unweighted movements.")
                Entry("Activity","Muscle workload",first=true){c.recovery()}
                Entry("History","All sessions"){c.go(1,2)}
            }
        }
        2->if(s.prefs.quiet)Note("Progress photos are hidden by quiet mode.") else Photos()
        else->{
            val report=s.report()
            Panel("Plan vs actual"){Link("Weekly review","CalendarDays"){c.weeklyReview()};PeriodReport()}
            Gap(12)
            Panel("Last 30 days"){
                report.forEach { (k,v)->Detail(k,v) }
                Wide("Save report","Download",false){c.export("report.txt","Last 30 days\n"+report.entries.joinToString("\n"){it.key+"  "+it.value}+"\n"+s.insights())}
            }
            Gap(15);Panel("Consistency"){Heatmap();Insights();Wide("Plan another month","CalendarRange",false){c.generate()}}
        }
    }
}
@Composable fun Strength(e:Exercise){
    val s=app.s
    val history=s.history(e.id)
    val working=history.mapNotNull {(a,sets)->sets.filter {it.working()}.takeIf {it.isNotEmpty()}?.let {a to it}}
    if(e.gear>0){
        Detail("Load",e.loadUnit)
        val best=working.filterNot {it.first.practice}.flatMap {(a,rows)->rows.mapNotNull {x->x.estimatedMax()?.let {Triple(a,x,it)}}}.maxByOrNull {it.third}
        if(best!=null){
            Detail("Estimated one-rep max",e.loadLabel(best.third))
            Note("Estimate only · ${best.first.date} · ${best.second.result()}\nLoad × (1 + reps / 30). Uses regular sets of 2–10 reps. Not a recorded lift.")
        }
        Chart(working.map {(a,sets)->a.date to if(e.assisted)sets.minOf {it.kg} else sets.maxOf {it.kg}},"kg")
        if(e.assisted)Note("Lower assistance means less support. Compare equal rep counts.")
        val loads=working.flatMap {it.second}.map {it.kg}.distinct()
        if(loads.isNotEmpty()){
            var selected by remember(e.id,loads){mutableStateOf(loads.last())}
            Choice("Compare at the same load",e.loadLabel(selected),loads.map {e.loadLabel(it)}){name->selected=loads.first {e.loadLabel(it)==name}}
            Chart(working.mapNotNull {(a,sets)->sets.filter {it.kg==selected}.maxOfOrNull {it.value}?.let {a.date to it.toDouble()}},if(e.sec)"sec" else "reps")
        }
    }else Chart(working.map {(a,sets)->a.date to sets.maxOf {it.value.toDouble()}},if(e.sec)"sec" else "reps")
    val distances=working.mapNotNull {(a,sets)->sets.maxOf {it.metres}.takeIf {it>0}?.let {a.date to it}}
    if(distances.isNotEmpty()){H("Farthest set");Chart(distances,"m")}
    Note(s.guide(e.id).why)
    history.takeLast(6).reversed().forEach { (a,sets)->Detail(a.date.date(),sets.joinToString(" · "){it.result()}) }
}
fun Store.report():Map<String,Any>{
    val dates=days(30)
    val logs=dates.mapNotNull { days[it] }
    val work=trainingLog().filter {it.date in dates}
    val waist=logs.mapNotNull {it.waist}
    return linkedMapOf("Sessions" to work.count { it.i!=-1 },"Logged sets" to work.sumOf {it.logged().size},"Training time" to "${(work.sumOf {it.duration}/60.0).roundToInt()} min",
        "Lifting volume" to work.sumOf {it.volume()}.fmt()+" kg","Personal records" to records().count {it.session.date in dates},
        "Waist change" to if(waist.size>1)(waist.last()-waist.first()).fmt()+" cm" else "—",
        "Cardio" to "${logs.sumOf {it.minutes()}} min","Steps" to logs.sumOf {it.steps()},"Food logged" to "${logs.count {it.meals.isNotEmpty()}} days",
        "Sleep average" to logs.mapNotNull {it.sleep}.mean("h"))
}
fun Store.insights():String{
    val dates=days(7)
    val recent=dates.mapNotNull {days[it]}
    val diet=recent.filter {it.meals.isNotEmpty()}
    return "Last 7 days · ${sessions.count {it.date in dates}} workouts, ${diet.size} food log days and ${recent.sumOf {it.minutes()}} minutes of cardio."+
        if(diet.isEmpty() || prefs.quiet)"" else "\nRecorded protein averaged ${diet.map {it.total(2)}.mean("g")} on logged days. Partial food logs can understate intake."
}
@Composable fun Insights()=Note(app.s.insights())
@Composable fun Heatmap(){
    val c=app
    val s=c.s
    days(35).chunked(7).forEach { week->
        Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
            week.forEach { date->
                val sessions=(s.sessions+s.quickLogs).filter {it.date==date}
                val count=sessions.sumOf {it.logged().size}
                val bg=when {count>10->theme.accent;count>0->theme.accent.copy(.22f);else->theme.chip}
                Box(Modifier.weight(1f).height(37.dp).clip(RoundedCornerShape(6.dp)).background(bg).clickable {
                    c.open(date.date("EEEE, d MMMM")){
                        val day=app.s.day(date)
                        Detail("Logged sets",count);Detail("Cardio","${day.minutes()} min");Detail("Steps",day.stepValue()?:"—")
                        Detail("Water","${day.water} ml");if(!s.prefs.quiet)Detail("Food","${day.total(1).roundToInt()} kcal")
                        sessions.forEach {a->Entry("Dumbbell",a.label(s)){c.review(a)}}
                        Entry("Scale","Measurements"){c.log("weight",date)}
                        Entry("Moon","Sleep"){c.log("sleep",date)}
                        Entry("Footprints","Walking & cardio"){c.log("cardio",date)}
                        Entry("Apple","Food log"){c.go(3);c.foodDate=date}
                    }
                },contentAlignment=Alignment.Center){Txt(date.date("d"),13,color=if(count>10)Dark else Ink)}
            }
        };Gap(5)
    }
    Txt("Last 35 days · Brighter squares mean more sets.",14,color=Sub)
}
fun MainActivity.readPhoto(uri:Uri):Pic{
    val image=ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver,uri)){decoder,info,_->
        val ratio=min(1f,1200f/max(info.size.width,info.size.height))
        decoder.setTargetSize((info.size.width*ratio).roundToInt(),(info.size.height*ratio).roundToInt())
        decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
    }
    return image.photo()
}
@Composable fun Picture(pic:Pic,modifier:Modifier,crop:Boolean=false){
    val blur=app.shielded("blur")
    var visible by remember(pic,blur){mutableStateOf(!blur)}
    val img=remember(pic,visible){
        if(!pic.data.startsWith("data:"))return@remember null
        val bytes=Base64.decode(pic.data.substringAfter(','),Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes,0,bytes.size)?.let {
            if(visible)it else android.graphics.Bitmap.createScaledBitmap(it,6,8,true)
        }?.asImageBitmap()
    }
    img?.let { Image(it,if(visible)pic.date else "Tap to reveal photo",modifier.background(Color(0xff0d0e0f))
        .then(if(blur)Modifier.clickable {visible=!visible} else Modifier),contentScale=if(crop)ContentScale.Crop else ContentScale.Fit) }
}
@Composable fun Photos(){
    val c=app
    if(!photoAccessAllowed())return
    val all=c.s.pics
    if(all.any {!it.data.startsWith("data:")})Note("A local photo is missing. Restore a full backup or remove the unavailable entry before exporting photos.")
    var album by remember {mutableStateOf("")}
    val pics=all.filter {album.isEmpty() || it.album==album}.sortedBy {it.date}
    Panel("Progress photos"){
        Note("Stored on this device. Anyone with access to your full backup can see these photos.")
        Wide("Add a photo","ImagePlus",false){c.addPhoto()}
        Link("Use private camera"){c.cameraPreview()}
        Note("Capture the in-app preview with live guides. Save only after review. No gallery copy.")
        val albums=all.mapNotNull {it.album?.takeIf {a->a.isNotBlank()}}.distinct()
        if(albums.isNotEmpty() || album.isNotEmpty())Choice("Album",album.ifBlank {"All photos"},listOf("All photos")+albums){album=if(it=="All photos")"" else it}
        if(pics.size>=2)key(pics.size,album){
            var before by remember {mutableIntStateOf(0)}
            var after by remember {mutableIntStateOf(pics.lastIndex)}
            val names=pics.mapIndexed { i,p->p.date.date()+" · "+p.pose.orEmpty()+" · "+(i+1) }
            PairRow {
                Column(Modifier.weight(1f)){Choice("Before",names[before],names){before=names.indexOf(it)}}
                Column(Modifier.weight(1f)){Choice("After",names[after],names){after=names.indexOf(it)}}
            }
            Gap(14)
            ComparePhotos(pics[before],pics[after])
        }
        pics.chunked(2).forEach { row->PairRow {row.forEach { pic->
            Column(Modifier.weight(1f)){
                Picture(pic,Modifier.fillMaxWidth().height(180.dp).clip(soft))
                Link(pic.pose?.ifBlank {null}?:"Edit details"){c.photoDetails(pic,true)}
                Flex {Txt(pic.date.date(),13,color=Sub);Round("Trash2",32,label="Delete photo from ${pic.date}"){c.open("Delete photo?"){
                    Wide("Delete photo",primary=false){
                        val index=all.indexOfFirst {it===pic}
                        all.removeAt(index);c.save();c.back()
                        c.undoRemoval("Photo"){all.add(index,pic)}
                    }
                }}}
            }
        }} }
    }
}
