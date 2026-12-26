package com.repform.app

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

internal fun compareFrame(ms:Long,count:Int,duration:Long)=
    (ms.toDouble()*count/duration).toInt().coerceIn(0,count-1)

private class VideoReader(c:MainActivity,uri:Uri):AutoCloseable {
    private val decoder=MediaMetadataRetriever()
    val duration:Long
    val frames:Int
    init {
        try{
            require(uri.scheme=="content")
            decoder.setDataSource(c,uri)
            duration=requireNotNull(decoder.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull())
            frames=requireNotNull(decoder.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toIntOrNull())
            require(duration>0 && frames>1)
        }catch(t:Throwable){decoder.release();throw t}
    }
    fun read(index:Int):Bitmap{
        val frame=requireNotNull(decoder.getFrameAtIndex(index))
        val ratio=minOf(1.0,620.0/maxOf(frame.width,frame.height))
        val scaled=Bitmap.createScaledBitmap(frame,(frame.width*ratio).toInt().coerceAtLeast(1),(frame.height*ratio).toInt().coerceAtLeast(1),true)
        if(scaled!==frame)frame.recycle()
        return scaled
    }
    override fun close()=decoder.release()
}

internal fun MainActivity.compareVideos(uris:List<Uri>)=open("Compare two sets"){
    var frames by remember {mutableStateOf<Pair<Bitmap,Bitmap>?>(null)}
    var failed by remember {mutableStateOf(false)}
    var count by remember {mutableIntStateOf(0)}
    var duration by remember {mutableLongStateOf(0L)}
    var cursor by remember {mutableIntStateOf(0)}
    var offset by remember {mutableIntStateOf(0)}
    var playing by remember {mutableStateOf(false)}
    var rendered by remember {mutableIntStateOf(-1)}
    var right by remember {mutableIntStateOf(0)}
    val notes=remember {mutableStateListOf<String>()}
    var text by remember {mutableStateOf("")}
    LaunchedEffect(Unit){
        try{
            withContext(Dispatchers.IO){
                VideoReader(this@compareVideos,uris[0]).use {a->
                    VideoReader(this@compareVideos,uris[1]).use {b->
                        withContext(Dispatchers.Main){count=a.frames;duration=a.duration}
                        snapshotFlow {cursor to offset}.collect {(i,shift)->
                            val ms=i*a.duration/a.frames
                            val j=compareFrame(ms+shift,b.frames,b.duration)
                            val pair=a.read(i) to b.read(j)
                            withContext(Dispatchers.Main){
                                frames=pair;rendered=i;right=j
                                if(playing && cursor==i){
                                    delay(90)
                                    if(playing && cursor==i){
                                        if(i==a.frames-1)playing=false else cursor++
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }catch(t:CancellationException){throw t}
        catch(_:Exception){failed=true;playing=false}
    }
    if(failed){Note("Cannot decode this pair frame by frame. Choose two local video files with frame metadata.");return@open}
    val pair=frames
    if(pair==null){Note("Opening both clips…");return@open}
    Note("Silent slow review · A is the time reference. B follows the same elapsed time, estimated from frame counts. At either boundary the nearest frame is held. Variable frame rates may drift.")
    Row(Modifier.fillMaxWidth()){
        Image(pair.first.asImageBitmap(),"Earlier set",Modifier.weight(1f).height(230.dp))
        Image(pair.second.asImageBitmap(),"Later set",Modifier.weight(1f).height(230.dp))
    }
    Detail("Frames","A ${rendered+1} / $count · B ${right+1}")
    Scrubber(cursor.toFloat()/(count-1),Modifier.fillMaxWidth()){playing=false;cursor=(it*(count-1)).toInt().coerceIn(0,count-1)}
    Flex {
        Link("Previous"){playing=false;cursor=(cursor-1).coerceAtLeast(0)}
        Link(if(playing)"Pause" else "Play slow"){
            playing=!playing
            if(playing)cursor=if(cursor>=count-1)0 else cursor+1
        }
        Link("Next"){playing=false;cursor=(cursor+1).coerceAtMost(count-1)}
    }
    Detail("B offset","$offset ms")
    Flex {
        Link("−100 ms"){playing=false;offset-=100}
        Link("Reset"){playing=false;offset=0}
        Link("+100 ms"){playing=false;offset+=100}
    }
    Input("Frame note",text){text=it}
    Wide("Mark this pair",enabled=!playing && rendered==cursor && text.isNotBlank()){
        notes+="A ${rendered+1} at ${rendered*duration/count} ms · B ${right+1} · $text"
        text=""
    }
    notes.forEach {Note(it)}
    if(notes.isNotEmpty()){
        Link("Undo last note"){notes.removeAt(notes.lastIndex)}
        Link("Export notes only"){export("comparison.txt",notes.joinToString("\n"))}
    }
    Note("Closing clears notes. Repform does not copy the selected videos.")
}
