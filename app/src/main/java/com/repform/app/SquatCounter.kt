package com.repform.app

import android.hardware.*
import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlin.math.sqrt

// A phone fixed near the torso dips below gravity as descent begins,
// rises above gravity around the bottom and dips again on braking.
internal class SquatCounter {
    var count=0
    var uncertain=false
    private var phase=0
    private var since=0L
    private var finished=-1000L
    private var last=0L
    fun sample(ms:Long,acceleration:Double){
        if(ms<=last)return
        if((last>0 && ms-last>500) || (phase!=0 && ms-since>6500) || acceleration !in 2.0..21.0){
            phase=0;uncertain=true
        }
        last=ms
        when(phase){
            0->if(acceleration<9.05 && ms-finished>450){phase=1;since=ms}
            1->if(acceleration>10.65 && ms-since>220)phase=2
            2->if(acceleration<9.1 && ms-since>680){
                count++;phase=0;finished=ms
                if(ms-since<950)uncertain=true
            }
        }
    }
    fun incomplete()=phase!=0
}

internal fun MainActivity.squatCounter(a:Session,x:Item)=open("Count squats · experimental"){
    val sensors=getSystemService(SensorManager::class.java)
    val sensor=sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    if(sensor==null){Note("No accelerometer detected. Enter your reps manually.");return@open}
    var running by remember {mutableStateOf(false)}
    var result by remember {mutableStateOf("")}
    var uncertain by remember {mutableStateOf(false)}
    var count by remember {mutableIntStateOf(0)}
    val counter=remember(running){SquatCounter()}
    fun stop(){
        result=count.toString();uncertain=uncertain || count==0 || counter.incomplete();running=false
    }
    Note("Bodyweight squats only. Secure the phone at your waist, stay still for three seconds, then move at a steady pace. Keep this screen open. Other motion can look like reps.")
    if(running){
        DisposableEffect(Unit){
            val began=android.os.SystemClock.elapsedRealtime()
            var filtered=9.81
            val listener=object:SensorEventListener{
                override fun onSensorChanged(event:SensorEvent){
                    val ms=event.timestamp/1000000-began
                    if(ms<3000)return
                    val (i,j,k)=event.values
                    filtered=.7*filtered+.3*sqrt((i*i+j*j+k*k).toDouble())
                    counter.sample(ms,filtered)
                    count=counter.count;uncertain=uncertain || counter.uncertain
                }
                override fun onAccuracyChanged(s:Sensor?,accuracy:Int){if(accuracy==SensorManager.SENSOR_STATUS_UNRELIABLE)uncertain=true}
            }
            val observer=LifecycleEventObserver {_,event->if(event==Lifecycle.Event.ON_PAUSE){uncertain=true;stop()}}
            lifecycle.addObserver(observer)
            if(!sensors.registerListener(listener,sensor,SensorManager.SENSOR_DELAY_GAME)){uncertain=true;stop()}
            onDispose {sensors.unregisterListener(listener);lifecycle.removeObserver(observer)}
        }
        var ready by remember {mutableStateOf(false)}
        LaunchedEffect(Unit){kotlinx.coroutines.delay(3000);ready=true;vibrate()}
        H(if(ready)"$count estimated reps" else "Get ready…")
        Wide("Stop and review"){stop()}
    }else{
        Wide("Start after 3 seconds"){uncertain=false;result="";count=0;running=true}
        if(result.isNotEmpty() || uncertain){
            Note(if(uncertain)"Uncertain count · interrupted or irregular motion. Verify manually." else "Estimate only. Verify the count before using it.")
            Input("Actual reps",result,true,issue=result.whole(1,x.e.maxValue)){result=it}
            Wide("Use count in set",enabled=result.toIntOrNull() in 1..x.e.maxValue){
                if(s.active===a && a.item===x){x.value=result.toInt();save()}
                back()
            }
        }
    }
}
