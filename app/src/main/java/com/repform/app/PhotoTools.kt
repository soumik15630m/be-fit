package com.repform.app

import android.graphics.Bitmap
import android.util.Base64
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import com.google.gson.*
import java.io.ByteArrayOutputStream

// Freeze mutable fields on the UI thread. Pics are immutable, so the writer
// can encode them independently and reuse their exact JSON between edits.
private val withoutPics=GsonBuilder().addSerializationExclusionStrategy(object:ExclusionStrategy{
    override fun shouldSkipField(f:FieldAttributes)=f.declaringClass==Store::class.java && f.name=="pics"
    override fun shouldSkipClass(c:Class<*>)=false
}).create()

internal class SaveSnapshot(s:Store){
    val state:String=withoutPics.toJson(s)
    val photos=s.pics.toList()
}
internal class PhotoWriter {
    private var last:List<Pic>?=null
    private var encoded="[]"
    fun json(snapshot:SaveSnapshot):String{
        if(snapshot.photos!=last){
            encoded=gson.toJson(snapshot.photos)
            last=snapshot.photos
        }
        return snapshot.state.dropLast(1)+",\"pics\":"+encoded+"}"
    }
}

internal fun Bitmap.photo():Pic{
    val stream=ByteArrayOutputStream()
    check(compress(Bitmap.CompressFormat.JPEG,82,stream))
    return Pic(today(),"data:image/jpeg;base64,"+Base64.encodeToString(stream.toByteArray(),Base64.NO_WRAP))
}
internal fun MainActivity.photoDetails(pic:Pic,edit:Boolean=false)=open("Photo details"){
    if(!photoAccessAllowed())return@open
    Link("Crop and export a clean copy","Download"){shareProgress(pic)}
    var date by remember {mutableStateOf(pic.date)}
    var pose by remember {mutableStateOf(pic.pose.orEmpty())}
    var album by remember {mutableStateOf(pic.album.orEmpty())}
    var guides by remember {mutableStateOf(true)}
    Box(Modifier.fillMaxWidth().height(285.dp)){
        Picture(pic,Modifier.fillMaxSize())
        if(guides)GridLines()
    }
    Tick("Alignment guides",guides){guides=it}
    DateBox(date,max=today()){date=it}
    Input("Pose",pose,hint="Front relaxed"){pose=it}
    Input("Album",album,hint="Training block"){album=it}
    Wide("Save photo"){
        val next=pic.copy(date=date,pose=pose.trim(),album=album.trim())
        val index=s.pics.indexOfFirst {it===pic}
        if(!edit)s.pics.add(next) else if(index>=0)s.pics[index]=next
        save();back()
    }
}
@Composable internal fun GridLines(){
    Canvas(Modifier.fillMaxSize()){
        for(part in listOf(.25f,.5f,.75f)){
            val x=part*size.width
            val y=part*size.height
            drawLine(Color.White.copy(.65f),Offset(x,0f),Offset(x,size.height),2f)
            drawLine(Color.White.copy(.65f),Offset(0f,y),Offset(size.width,y),2f)
        }
    }
}
@Composable internal fun ComparePhotos(a:Pic,b:Pic){
    var side by remember {mutableStateOf(true)}
    var guides by remember {mutableStateOf(false)}
    var overlay by remember {mutableStateOf(false)}
    var zoom by remember {mutableFloatStateOf(0f)}
    var vertical by remember {mutableFloatStateOf(.5f)}
    var fraction by remember {mutableFloatStateOf(.5f)}
    Tick("Side by side",side){side=it}
    Tick("Alignment guides",guides){guides=it}
    Tick("Show logged measurements",overlay){overlay=it}
    @Composable fun frame(p:Pic,m:Modifier){
        val day=app.s.days[p.date]
        Box(m.clipToBounds()){
            Picture(p,Modifier.fillMaxSize().graphicsLayer {
                scaleX=1+zoom*2;scaleY=scaleX
                translationY=size.height*zoom*(1-vertical*2)
            },crop=side || zoom>0f)
            if(guides)GridLines()
            if(overlay)Column(Modifier.align(Alignment.BottomStart).background(theme.panel.copy(.9f)).padding(5.dp)){
                Txt(p.date.date("d MMM yy"),12)
                day?.weight?.let {Txt(it.fmt()+" kg",12)}
                day?.waist?.let {Txt("Waist "+it.fmt()+" cm",12)}
            }
        }
    }
    if(side)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(3.dp)){
        frame(a,Modifier.weight(1f).aspectRatio(.6f))
        frame(b,Modifier.weight(1f).aspectRatio(.6f))
    }else{
        Box(Modifier.fillMaxWidth().aspectRatio(1.3f)){
            frame(a,Modifier.fillMaxSize())
            frame(b,Modifier.fillMaxSize().drawWithContent {
                clipRect(left=size.width*fraction){this@drawWithContent.drawContent()}
            })
        }
        Scrubber(fraction,Modifier.fillMaxWidth()){fraction=it}
    }
    Detail("Linked zoom",(1+zoom*2).fmt()+"×")
    Scrubber(zoom,Modifier.fillMaxWidth()){zoom=it}
    if(zoom>0f){
        FieldLabel("Vertical alignment")
        Scrubber(vertical,Modifier.fillMaxWidth()){vertical=it}
        Link("Reset crop"){zoom=0f;vertical=.5f}
    }
}
