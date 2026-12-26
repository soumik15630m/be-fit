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
import kotlin.math.*

import android.graphics.Bitmap
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import kotlinx.coroutines.*
import java.nio.ByteBuffer
import java.nio.ByteOrder

// Each baked frame has a movement marker followed by ellipsoids. Coordinates,
// radii and basis vectors are signed little-endian shorts in 1/10000 units.
class Figure(bytes:ByteArray) {
    private val raw=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
    val angle=raw[0]/10000f
    private val count=raw[1].toInt()
    private val stride=count*16+3
    private val separateReturn=raw.limit()>2+stride*202
    fun render(w:Int,h:Int,yaw:Float=angle,pitch:Float=.11f,percent:Int,bad:Boolean=false,back:Boolean=false,thumb:Boolean=false):Bitmap {
        val ca=cos(yaw);val sa=sin(yaw);val cv=cos(pitch);val sv=sin(pitch)
        val pixels=IntArray(w*h)
        val depth=FloatArray(w*h){-1e8f}
        val palette=intArrayOf(0xbac3cb,if(bad)0xff5b4f else 0xb8f449,0x5b9992,0x3e4653,0x3e474f,0x9ea4a7,0x323840,0xd2f27f)
        val a=FloatArray(12)
        fun rotate(i:Int,k:Int,scale:Float=1f){
            val x=raw[i]/10000f;val y=raw[i+1]/10000f;val z=raw[i+2]/10000f
            val d=sa*x+ca*z
            a[k]=(ca*x-sa*z)*scale
            a[k+1]=(-y*cv+sv*d)*scale
            a[k+2]=(cv*d+y*sv)*scale
        }
        fun coeff(i:Int,j:Int)=a[i]*a[j]+a[i+3]*a[j+3]+a[i+6]*a[j+6]
        var l=100f;var r=-100f;var u=100f;var b=-100f
        val refs=intArrayOf(0,50,100,201)
        for(frame in refs) for(n in 0 until count){
            val i=5+frame*stride+n*16
            rotate(i+1,9)
            for(j in 0..2)rotate(i+7+3*j,j*3,raw[i+4+j]/10000f)
            val width=sqrt(coeff(0,0));val height=sqrt(coeff(1,1))
            l=min(l,a[9]-width);r=max(r,a[9]+width);u=min(u,a[10]-height);b=max(b,a[10]+height)
        }
        val scale=min(w/(r-l+.01f),h/(b-u+.01f))*(if(thumb).91f else .85f)
        val cx=w/2f-(l+r)*scale/2;val cy=h/2f-(u+b)*scale/2
        val frame=percent.coerceIn(0,100)+(if(bad)101 else 0)+(if(back&&separateReturn)202 else 0)
        for(n in 0 until count){
            val i=5+frame*stride+n*16
            val color=palette[raw[i].toInt()]
            rotate(i+1,9,scale)
            val ox=a[9]+cx;val oy=a[10]+cy;val oz=a[11]
            var radius=0f
            for(j in 0..2){
                val size=raw[i+4+j]*scale/10000
                radius=max(radius,size+1)
                rotate(i+7+3*j,j*3,1f/size)
            }
            val xx=coeff(0,0);val xy=coeff(0,1);val yy=coeff(1,1)
            val xz=coeff(0,2);val yz=coeff(1,2);val zz=coeff(2,2)
            val x0=max(0,(ox-radius).toInt());val x1=min(w,ceil(ox+radius).toInt())
            for(iy in max(0,(oy-radius).toInt()) until min(h,ceil(oy+radius).toInt())){
                val y=iy-oy
                for(ix in x0 until x1){
                    val x=ix-ox
                    val mid=x*xz+y*yz
                    val disc=mid*mid-zz*(xx*x*x+2*xy*x*y+yy*y*y-1)
                    if(disc<=0)continue
                    val nz=sqrt(disc);val z=(nz-mid)/zz;val index=iy*w+ix
                    if(z+oz<depth[index])continue
                    depth[index]=z+oz
                    val nx=xx*x+xy*y+xz*z;val ny=xy*x+yy*y+yz*z
                    val inv=1f/sqrt(nx*nx+ny*ny+nz*nz)
                    val k=.39f+.67f*max(0f,(-nx*.48f-ny*.69f+nz*.56f)*inv)+.28f*(1-nz*inv)
                    val rim=max(0f,(nx*.82f-ny*.4f-nz*.15f)*inv)*59
                    fun channel(shift:Int)=(((color shr shift and 255)*k+rim+.5f).toInt().coerceIn(0,255) shl shift)
                    pixels[index]=0xff000000.toInt() or channel(16) or channel(8) or channel(0)
                }
            }
        }
        val bitmap=Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888)
        if(thumb)return bitmap
        val points=refs.take(3).map { rotate(2+it*stride,0,scale);Offset(a[0]+cx,a[1]+cy) }
        val (start,mid,end)=if(back)points.reversed() else points
        val delta=end-start
        if(delta.getDistance()<3)return bitmap
        val output=bitmap.copy(Bitmap.Config.ARGB_8888,true)
        val canvas=android.graphics.Canvas(output)
        val paint=android.graphics.Paint(1).apply { this.color=if(bad)0xffff977b.toInt() else 0xffc3fa50.toInt();strokeWidth=3f;style=android.graphics.Paint.Style.STROKE }
        val shift=scale*.125f/delta.getDistance()
        canvas.translate(delta.y*shift,-delta.x*shift)
        val control=mid*2f-(start+end)*.5f
        val path=android.graphics.Path().apply { moveTo(start.x,start.y);quadTo(control.x,control.y,end.x,end.y) }
        canvas.drawPath(path,paint)
        canvas.translate(end.x,end.y)
        canvas.rotate(atan2(end.y-mid.y,end.x-mid.x)*180f/PI.toFloat())
        canvas.drawLines(floatArrayOf(-9f,-6f,0f,0f,0f,0f,-9f,6f),paint)
        return output
    }
}
private val thumbnails=android.util.LruCache<String,ImageBitmap>(40)
@Composable fun Thumb(id:String){
    if(!exercises.getValue(id).hasDemo){
        Box(Modifier.size(68.dp,58.dp).background(theme.chip,soft),contentAlignment=Alignment.Center){
            Icon("Dumbbell",24,theme.accent)
        }
        return
    }
    val ctx=LocalContext.current
    val img by produceState(thumbnails[id],id) {
        if(value==null)value=withContext(Dispatchers.Default){
            val fig=Figure(ctx.assets.open("poses/$id.bin").use { it.readBytes() })
            fig.render(119,102,percent=if(id=="push"||id=="incline")75 else 64,thumb=true)
                .asImageBitmap().also { thumbnails.put(id,it) }
        }
    }
    Box(Modifier.size(68.dp,58.dp).clip(RoundedCornerShape(11.dp)).background(Brush.verticalGradient(listOf(Color(0xff3b4148),Color(0xff23262a))))){
        img?.let { Image(it,null,Modifier.fillMaxSize()) }
    }
}
@Composable fun Scrubber(v:Float,modifier:Modifier=Modifier,onChange:(Float)->Unit){
    val track=Sub
    val color=theme.accent
    Canvas(modifier.height(36.dp).pointerInput(Unit){detectTapGestures { onChange((it.x/size.width).coerceIn(0f,1f)) }}
        .pointerInput(Unit){detectDragGestures { c,_->c.consume();onChange((c.position.x/size.width).coerceIn(0f,1f)) }}){
        val y=size.height/2;val end=size.width*v
        drawLine(track,Offset(0f,y),Offset(size.width,y),4.dp.toPx())
        drawLine(color,Offset(0f,y),Offset(end,y),4.dp.toPx())
        drawCircle(color,7.dp.toPx(),Offset(end,y))
    }
}

@Composable fun Scene(e:Exercise,compact:Boolean=false,full:Boolean=false){
    if(!e.hasDemo){
        Txt(e.equipmentName+" · "+e.muscles.joinToString(),14,color=Sub)
    }else key(e.id){AnimatedScene(e,compact,full)}
}
@Composable private fun AnimatedScene(e:Exercise,compact:Boolean,full:Boolean){
    val c=app
    val prefs=c.s.prefs
    val figure=remember { Figure(c.assets.open("poses/${e.id}.bin").use { it.readBytes() }) }
    var angle by remember { mutableFloatStateOf(figure.angle) }
    var pitch by remember { mutableFloatStateOf(.11f) }
    var playing by remember { mutableStateOf(!prefs.motion && !e.hold) }
    var frame by remember { mutableFloatStateOf(if(e.hold)30f else 0f) }
    var speed by remember { mutableFloatStateOf(prefs.demoSpeed) }
    var compare by remember {mutableStateOf(false)}
    var zoom by remember {mutableFloatStateOf(1f)}
    var mirror by remember {mutableStateOf(false)}
    var bad by remember { mutableStateOf(false) }
    val tempo=if(compact)c.s.active?.item?.goal()?.tempo?:prefs.tempo else prefs.tempo
    val total=tempo.sum()
    val visible=c.modals.isEmpty() || full || !compact && c.modals.lastOrNull()?.stage!=true
    LaunchedEffect(playing,visible,speed,total){
        if(!playing||!visible)return@LaunchedEffect
        var last=withFrameMillis { it }
        while(isActive){
            delay(33)
            val t=withFrameMillis { it }
            frame=(frame+min(120L,t-last)*.12f*speed/total)%120
            last=t
        }
    }
    val at=frame*total/120
    val phase=when { at<tempo[0]->0;at<tempo[0]+tempo[1]->1;else->2 }
    val fraction=when(phase){0->at/tempo[0];1->1f;else->(total-at)/tempo[2]}
    val percent=((1-cos(fraction*PI))*50).roundToInt()
    val hint=if(e.hold)"Hold · Breathe evenly" else if(phase==1)"Pause" else e.breath.split(" · ").getOrElse(phase/2){e.breath}
    LaunchedEffect(phase){
        if(!prefs.motion&&compact&&playing&&!e.hold&&c.s.active?.tempo==true&&c.modals.isEmpty()&&c.s.timer==null)c.feedback(hint,beat=true)
    }
    val screen=LocalConfiguration.current.screenHeightDp
    val h=when { full->max(155,screen-255);compact->(screen*.22).toInt().coerceIn(136,220);else->(screen*.30).toInt() }
    DarkSurface {
    Column(Modifier.fillMaxWidth().clip(shape).background(Brush.radialGradient(listOf(Color(0xff353d46),Color(0xff161a20)))).border(1.dp,theme.line,shape)){
        Box {
            Column {
                Gap(if(compact)21 else 46)
                BoxWithConstraints(Modifier.fillMaxWidth().height(h.dp).clipToBounds().pointerInput(Unit){detectTransformGestures { _,d,scale,_->
                    zoom=(zoom*scale).coerceIn(.65f,3f)
                    angle+=d.x/density/90;pitch=(pitch+d.y/density/160).coerceIn(-.4f,.85f)
                }}){
                    val w=min(720,(maxWidth.value*1.5f).toInt()).coerceAtLeast(1)
                    val height=max(1,(h*w/maxWidth.value).toInt())
                    var images by remember(compare) { mutableStateOf<List<ImageBitmap>>(emptyList()) }
                    val target by rememberUpdatedState(Camera(angle,pitch,percent,bad,phase==2))
                    LaunchedEffect(w,height,visible,compare){
                        if(visible)snapshotFlow { target }.collect { shot->
                            images=withContext(Dispatchers.Default){
                                val modes=if(compare)listOf(false,true) else listOf(shot.bad)
                                modes.map {mistake->figure.render(if(compare)max(1,w/2) else w,height,shot.yaw,shot.pitch,shot.percent,mistake,shot.reverse).asImageBitmap()}
                            }
                        }
                    }
                    Canvas(Modifier.fillMaxSize()){
                        val base=size.height*.65f
                        for(i in -12..12)drawLine(Color(0x0effffff),Offset(center.x+i*24.dp.toPx(),base),Offset(center.x+i*49.dp.toPx(),size.height))
                        for(i in 0..8){val y=base+size.height*.35f*(i/8f).pow(1.7f);drawLine(Color(0x0effffff),Offset(0f,y),Offset(size.width,y))}
                    }
                    Row(Modifier.fillMaxSize()){
                        images.forEachIndexed {i,img->
                            val label=if(i==1 || !compare && bad)"Common mistake" else "Correct"
                            Box(Modifier.weight(1f).fillMaxHeight().clipToBounds(),contentAlignment=Alignment.BottomCenter){
                                Image(img,"${e.name} · $label",Modifier.fillMaxSize().graphicsLayer {
                                    scaleX=if(mirror)-zoom else zoom;scaleY=zoom
                                })
                                if(compare)Txt(label,12,true,if(i==0)theme.accent else Red,Modifier.background(Color(0xba101114),soft).padding(5.dp))
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(6.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(3.dp)){
                listOf("Front","Side","Back").forEachIndexed { i,name->
                    Txt(name,12,modifier=Modifier.clip(CircleShape).background(Color(0xc0121519)).clickable { angle=(i*PI/2).toFloat();pitch=.09f }.padding(9.dp,6.dp))
                }
                Spacer(Modifier.weight(1f))
                if(full)Txt("3D",14,true,theme.accent) else Round("Expand",32){ c.open(e.name,stage=true){ Scene(e,full=true);Note(e.breath+" · Drag to rotate") } }
            }
        }
        Txt(hint,if(compact)13 else 14,modifier=Modifier.fillMaxWidth().padding(bottom=3.dp),align=TextAlign.Center)
        Row(Modifier.background(Color(0xbb111418)).padding(horizontal=9.dp),verticalAlignment=Alignment.CenterVertically){
            fun scrub(n:Float){ playing=false;frame=n.coerceIn(0f,120f) }
            Round("StepBack",32,flat=true){scrub(frame.roundToInt()-1f)}
            Round(if(playing)"Pause" else "Play",32,flat=true){playing=!playing}
            Scrubber(frame/120,Modifier.weight(1f)){scrub(it*120)}
            Round("StepForward",32,flat=true){scrub(frame.roundToInt()+1f)}
            Txt(speed.fmt()+"×",13,modifier=Modifier.clip(CircleShape).background(theme.chip).clickable {speed=if(speed==1f).5f else if(speed==.5f).25f else 1f;prefs.demoSpeed=speed;c.save()}.padding(10.dp,6.dp))
        }
    }
    }
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Dot(Color(0xffbef566));Txt(e.muscles.first(),12,color=Sub);Space(7);Dot(Color(0xff72afa9))
        Txt(e.muscles.drop(1).joinToString(),12,color=Sub,modifier=Modifier.weight(1f))
        Link(if(bad)"Show correct" else "Common mistake"){compare=false;bad=!bad;playing=false;frame=120f*(tempo[0]+tempo[1]/2f)/total}
    }
    Flex {
        Link(if(compare)"Single view" else "Compare"){compare=!compare;bad=false;playing=false}
        Link(if(mirror)"Unmirror" else "Mirror"){mirror=!mirror}
        Link("Reset view"){zoom=1f;angle=figure.angle;pitch=.11f;mirror=false}
    }
    if(bad || compare)Txt("Avoid".localLabel(app.s.prefs.language)+" • "+e.warning(app.s.prefs.language),14,color=Red)
}
private data class Camera(val yaw:Float,val pitch:Float,val percent:Int,val bad:Boolean,val reverse:Boolean)
@Composable fun Cues(e:Exercise){
    val language=app.s.prefs.language
    e.instructions(language).forEachIndexed { i,s->Row(Modifier.padding(vertical=4.dp)){Txt("${i+1}.  ",16,color=theme.accent);Txt(s)} }
    if(e.hasDemo)Note(when(language){
        1->"इससे बचें • "+e.warning(1)+"। 3D मॉडल घुमाने के लिए खींचें। मुद्राएँ उदाहरण हैं। दर्द हो तो रुकें।"
        2->"এড়িয়ে চলুন • "+e.warning(2)+"। 3D মডেল ঘোরাতে টানুন। ভঙ্গিগুলি উদাহরণ। ব্যথা লাগলে থামুন।"
        else->"Watch for "+e.mistake.replaceFirstChar { it.lowercase() }+". Drag the 3D model to rotate. Positions are illustrative. Stop if a movement hurts."
    })
}
