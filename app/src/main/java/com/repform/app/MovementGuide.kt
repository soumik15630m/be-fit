package com.repform.app

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import java.net.URI
import kotlin.math.cos
import kotlin.math.sin

internal fun validReference(text:String)=runCatching {
    val url=URI(text)
    url.scheme=="https" && !url.host.isNullOrBlank() && url.userInfo==null
}.getOrDefault(false)

internal val MainActivity.references get()=getSharedPreferences("exercise-references",0)
internal fun MainActivity.replaceMedia(id:String,uri:Uri?){
    val old=references.getString("media/$id",null)
    val flags=Intent.FLAG_GRANT_READ_URI_PERMISSION
    if(uri!=null){
        val ok=runCatching {
            val type=contentResolver.getType(uri)?.substringBefore('/')
            require(uri.scheme=="content" && type in listOf("image","video"))
            contentResolver.takePersistableUriPermission(uri,flags)
        }.isSuccess
        if(!ok){msg("Choose an image or video that supports persistent access.");return}
    }
    references.edit().putString("media/$id",uri?.toString()).apply()
    if(old!=null && old !in references.all.values)runCatching {
        contentResolver.releasePersistableUriPermission(Uri.parse(old),flags)
    }
    revision++
}

internal fun MainActivity.movementGuide(e:Exercise)=open("Setup · "+e.name){
    app.revision
    val key=loadLocation(e)
    val v=s.machineSetup[key].orEmpty()
    SetupDiagram(v)
    val variations=exercises.values.filter {it.id!=e.id && it.id !in s.archived &&
        (it.family()==e.family() || it.tags("Pattern")==e.tags("Pattern") && it.muscles.first()==e.muscles.first())}
    val levels=specOptions.getValue("Difficulty")
    val rank=levels.indexOf(e.tags("Difficulty").first())
    val easy=variations.firstOrNull {levels.indexOf(it.tags("Difficulty").first())<rank}
    val hard=variations.firstOrNull {levels.indexOf(it.tags("Difficulty").first())>rank}
    Note("Easier · "+when{
        e.assisted->"Use more support and fewer reps."
        e.sec->"Shorten the interval."
        e.gear>0->"Use less load and stay near the low end of your range."
        else->"Use support or shorten the set."
    })
    easy?.let {Link("Explore "+it.name){info(it)}}
    Note("Harder · "+when{
        e.assisted->"Reduce assistance."
        e.sec->"Extend the interval gradually."
        else->"Use a controlled pause or add a rep within your target."
    })
    hard?.let {Link("Explore "+it.name){info(it)}}
    H("Personal reference",size=17)
    Note("Repform remembers access to the original file on this phone. Links and files stay out of routine exports and backups. Viewing opens another app.")
    Link("Compare two local set videos"){videoPair.launch(arrayOf("video/*"))}
    Note("Select an earlier and a later clip together for silent frame review.")
    val media=references.getString("media/"+e.id,null)
    fun view(uri:Uri,file:Boolean){
        runCatching {
            val intent=Intent(Intent.ACTION_VIEW,uri)
            if(file){
                intent.setDataAndType(uri,contentResolver.getType(uri))
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent,"Open reference"))
        }.onFailure {msg("Cannot open this reference. Choose a different file or link.")}
    }
    if(media!=null){
        Link("Open selected media"){view(Uri.parse(media),true)}
        Link("Detach media"){replaceMedia(e.id,null)}
    }
    Link("Choose a photo or video"){pickReference(e.id)}
    val stored=references.getString("web/"+e.id,null)
    var web by remember(stored){mutableStateOf(stored.orEmpty())}
    Input("Reference link",web,hint="https://…"){web=it.trim()}
    if(stored!=null)Link("Open "+stored){view(Uri.parse(stored),false)}
    Wide(if(web.isBlank())"Remove link" else "Save link",enabled=web.isBlank() || validReference(web)){
        references.edit().putString("web/"+e.id,web.ifBlank {null}).apply();revision++
    }
}

private fun MainActivity.loadLocation(e:Exercise)=s.locationName()+"/"+e.id

@Composable internal fun SetupDiagram(values:List<String>){
    val accent=theme.accent
    val rail=Sub
    var bench by remember {mutableStateOf(values.getOrNull(2)?.removeSuffix("°")?.toIntOrNull()?.coerceIn(0,90)?:30)}
    var seat by remember {mutableIntStateOf(1)}
    var cable by remember {mutableIntStateOf(2)}
    var grip by remember {mutableIntStateOf(1)}
    Note("Explore equipment positions. These examples are independent of your saved settings.")
    Canvas(Modifier.fillMaxWidth().height(156.dp)){
        fun point(x:Float,y:Float)=Offset(x*size.width,y*size.height)
        fun line(a:Offset,b:Offset,active:Boolean=false)=drawLine(if(active)accent else rail,a,b,
            (if(active)6 else 3).dp.toPx(),StrokeCap.Round)
        val base=point(.32f,.75f)
        val angle=Math.toRadians(bench.toDouble())
        val len=minOf(size.width*.28f,size.height*.62f)
        line(base,base+Offset(-len*cos(angle).toFloat(),-len*sin(angle).toFloat()),true)
        line(base,point(.44f,.75f),true)
        line(base,point(.32f,.94f))
        line(point(.18f,.94f),point(.45f,.94f))
        val h=.77f-seat*.14f
        line(point(.62f,h),point(.62f,.94f))
        line(point(.54f,h),point(.7f,h),true)
        line(point(.92f,.08f),point(.92f,.94f))
        val pulley=point(.92f,.8f-cable*.33f)
        line(point(.7f,h-.2f),pulley)
        drawCircle(accent,8.dp.toPx(),pulley)
        line(point(.48f,.12f),point(.81f,.12f))
        for(sign in listOf(-1,1))drawCircle(accent,6.dp.toPx(),point(.645f+sign*(.04f+.05f*grip),.12f))
    }
    FieldLabel("Bench angle")
    Tabs(listOf("0°","30°","45°","60°","90°"),listOf(0,30,45,60,90).indexOf(bench),true){bench=listOf(0,30,45,60,90)[it]}
    FieldLabel("Seat height")
    Tabs(listOf("Low","Middle","High"),seat,true){seat=it}
    FieldLabel("Cable position")
    Tabs(listOf("Low","Middle","High"),cable,true){cable=it}
    FieldLabel("Grip width")
    Tabs(listOf("Close","Medium","Wide"),grip,true){grip=it}
    if(values.any {it.isNotBlank()})Note("Saved · "+values.filter {it.isNotBlank()}.joinToString(" · "))
}
