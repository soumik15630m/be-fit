package com.repform.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap

// Only the fields in this projection can reach the image renderer.
internal data class Highlight(val title:String,val headline:String,val context:String,val lines:List<Pair<String,String>>)

internal fun Session.highlight(record:LiftRecord?,loads:Boolean,dateVisible:Boolean,place:Boolean):Highlight {
    val footer=listOfNotNull(date.takeIf {dateVisible},location?.takeIf {place}).joinToString("   /   ")
    if(record!=null){
        val show=loads || record.unit!="kg"
        val kind=if(loads)record.kind else record.kind.substringBefore(" at ")
        val headline=if(show)"${record.value.fmt()} ${record.unit}" else "New best"
        val lines=buildList {
            add(kind to if(kind=="Session volume")"Whole workout" else record.item.e.name)
            if(show)add("Previous best" to "${record.previous.fmt()} ${record.unit}")
        }
        return Highlight("PERSONAL RECORD",headline,footer,lines)
    }
    val sets=logged()
    val rows=sets.groupBy {it.slot}.values.map {group->
        val x=group.first()
        val counts=group.sumOf {it.countBoth()}.toString()+if(x.e.sec)" sec" else " reps"
        val weight=if(loads && x.e.gear>0)"   /   "+group.maxBy {it.kg}.weight()+" peak" else ""
        x.e.name to "${group.size.quantity("set")}   /   $counts$weight"
    }
    return Highlight("WORKOUT",sets.size.quantity("set"),footer,rows)
}

internal fun Highlight.render():Bitmap {
    val paper=Bitmap.createBitmap(1080,1350,Bitmap.Config.ARGB_8888)
    val canvas=Canvas(paper)
    val lime=0xffc1fa63.toInt()
    val white=0xfff4f7ef.toInt()
    val muted=0xffaeb6af.toInt()
    val paint=TextPaint(Paint.ANTI_ALIAS_FLAG)
    fun label(text:String,y:Float,size:Float,color:Int,bold:Boolean=true){
        paint.textSize=size
        paint.color=color
        paint.typeface=if(bold)Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        canvas.drawText(TextUtils.ellipsize(text,paint,932f,TextUtils.TruncateAt.END).toString(),74f,y,paint)
    }
    canvas.drawColor(0xff101514.toInt())
    paint.color=lime
    for(i in 0..3)canvas.drawRoundRect(802f+54*i,115f-i*17,836f+54*i,159f,11f,11f,paint)
    label("REPFORM",126f,45f,lime)
    label(title,247f,34f,muted)
    label(headline,393f,126f,white)
    val visible=lines.take(6)
    val spacing=if(visible.size<=3)177f else 118f
    visible.forEachIndexed {i,(name,value)->
        val top=462f+spacing*i
        paint.color=0xff34423c.toInt()
        canvas.drawRect(74f,top,1006f,top+2f,paint)
        label(name,top+49f,39f,white)
        label(value,top+93f,34f,lime,false)
    }
    if(lines.size>6)label("+ ${(lines.size-6).quantity("exercise")}",1214f,32f,muted)
    label(context,1288f,33f,muted,false)
    return paper
}

internal fun MainActivity.previewHighlight(a:Session,record:LiftRecord?=null)=open(if(record==null)"Workout card" else "Record card"){
    var loads by remember {mutableStateOf(false)}
    var date by remember {mutableStateOf(false)}
    var place by remember {mutableStateOf(false)}
    val data=a.highlight(record,loads,date,place)
    val image=remember(data){data.render()}
    Image(image.asImageBitmap(),data.toString(),Modifier.fillMaxWidth().aspectRatio(.8f))
    Tick("Show weights",loads){loads=it}
    Tick("Show date",date){date=it}
    Tick("Show equipment profile",place){place=it}
    Note("Review exercise names before sharing. Measurements, notes and photos stay private.")
    Wide("Save image","Download"){saveCard(image,if(record==null)"workout.png" else "record.png")}
    if(record==null)Link("Save all sets as text"){export("workout.txt",a.shareSummary(loads,date,place))}
}
