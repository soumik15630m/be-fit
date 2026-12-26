package com.repform.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp

data class Workload(val sets:Double,val hours:Long)
fun Store.workload(time:Long=now()):Map<String,Workload>{
    val result=mutableMapOf<String,Workload>()
    for(session in trainingLog()+listOfNotNull(active))for(x in session.logged()){
        val age=time-x.at
        if(age !in 0L until 72*3600000L)continue
        x.e.muscles.forEachIndexed { i,k->
            val old=result[k]?:Workload(0.0,72)
            result[k]=Workload(old.sets+if(i==0)1.0 else .5,minOf(old.hours,age/3600000))
        }
    }
    return result
}

@Composable fun MuscleMap(work:Map<String,Workload>){
    val colors=listOf(theme.accent,Color(0xff7cacba),Color(0xff596f80),Color(0xff393e45))
    val c=app
    fun shade(name:String)=colors[(work[name]?.hours?.toInt()?:72)/24]
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){
        for(front in listOf(true,false))Column(horizontalAlignment=Alignment.CenterHorizontally){
            val regions=remember(front){mutableMapOf<String,android.graphics.Region>()}
            Canvas(Modifier.width(112.dp).height(221.dp).pointerInput(front){
                detectTapGestures {p->
                    val x=kotlin.math.abs(p.x*112/size.width-56).toInt()
                    val y=(p.y*221/size.height).toInt()
                    regions.entries.lastOrNull {it.value.contains(x,y)}?.let {c.inspectMuscle(it.key)}
                }
            }.semantics {
                contentDescription=(if(front)"Front" else "Back")+" muscle workload · "+work.entries.joinToString {it.key+" "+it.value.sets.fmt()}
            }){
                // Mirror the right half around the spine, in a 112 x 221 viewport.
                for(side in listOf(-1f,1f))withTransform({
                    translate(size.width/2,0f)
                    scale(side*size.width/112,size.height/221,Offset.Zero)
                }){
                    fun part(muscle:String,data:String){
                        val path=androidx.core.graphics.PathParser.createPathFromPathData(data)
                        if(muscle.isNotEmpty())regions.getOrPut(muscle){
                            android.graphics.Region().apply {setPath(path,android.graphics.Region(0,0,56,221))}
                        }
                        drawPath(path.asComposePath(),shade(muscle))
                    }
                    part("","M0 2 Q14 2 10 17 Q8 25 0 26Z M0 28 L6 27 L7 34 L0 39Z")
                    part("Shoulders","M20 37 Q37 35 35 55 L26 51Z")
                    part(if(front)"Biceps" else "Triceps","M26 53 Q40 53 39 79 Q28 84 26 53Z")
                    part("Forearms","M32 81 L40 80 Q46 88 49 108 L44 110Z")
                    part("","M44 112 L50 110 L55 122 L50 129 L44 123Z")
                    if(front){
                        part("Chest","M1 41 L18 37 L25 53 Q18 63 1 57Z")
                        part("Core","M1 60 L22 60 L16 82 L17 90 L1 102Z")
                        part("Hips","M18 92 L21 104 L4 112 L1 104Z")
                    }else{
                        part("Upper back","M1 41 L10 33 L18 37 L25 51 L1 66Z")
                        part("Back","M1 68 L24 54 L16 80 L18 93 L1 89Z")
                        part("Glutes","M1 91 Q25 92 21 112 Q9 122 1 113Z")
                    }
                    part(if(front)"Quads" else "Hamstrings",if(front)
                        "M2 114 L22 106 Q25 126 17 157 L8 157 Q2 141 2 114Z"
                        else "M2 116 Q12 121 22 114 Q24 125 17 157 L8 157Z")
                    part("Calves","M8 160 L17 160 Q23 170 14 205 L9 205 Q3 179 8 160Z")
                    part("","M9 207 L15 207 L21 216 Q11 220 7 216Z")
                }
            }
            Txt(if(front)"Front" else "Back",13,color=Sub)
        }
    }
    Gap(12)
    Flex {listOf("<24 h","24–48 h","48–72 h","No sets").forEachIndexed {i,label->
        Row(verticalAlignment=Alignment.CenterVertically){Dot(colors[i]);Space(4);Txt(label,12,color=Sub)}
    }}
    Gap(12)
    if(work.isEmpty())Empty("No recent sets")
    work.entries.sortedByDescending {it.value.sets}.forEach { (name,value)->
        Detail(name,value.sets.fmt()+(if(value.sets==1.0)" set · " else " sets · ")+if(value.hours==0L)"<1 h ago" else "${value.hours} h ago")
        Bar(value.sets,work.values.maxOf {it.sets})
        Link("Review $name sets"){c.inspectMuscle(name)}
    }
}
