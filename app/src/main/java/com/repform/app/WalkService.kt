package com.repform.app

import android.Manifest
import android.app.*
import android.content.*
import android.hardware.*
import android.os.*
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import androidx.compose.runtime.*


fun Context.stepSensor():Sensor? {
    val manager=getSystemService(SensorManager::class.java)?:return null
    return manager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER,true)
        ?:manager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR,true)
        ?:manager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        ?:manager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
}
fun Context.canTrack()=Build.VERSION.SDK_INT<29 || ContextCompat.checkSelfPermission(this,Manifest.permission.ACTIVITY_RECOGNITION)==PackageManager.PERMISSION_GRANTED

internal fun Context.walkIntent(w:Walk,action:String)=Intent(this,WalkService::class.java)
    .setAction(action).setData(android.net.Uri.parse("repform:walk/${w.id}/${w.paused}"))
    .putExtra("walkId",w.id).putExtra("paused",w.paused)

class WalkService:Service(),SensorEventListener2 {
    companion object {
        var current by mutableStateOf<Walk?>(null)
        var error by mutableStateOf("")
        var finished by mutableIntStateOf(0)
        const val STOP="com.repform.app.STOP_WALK"
        const val TOGGLE="com.repform.app.PAUSE_WALK"
        const val DISCARD="com.repform.app.DISCARD_WALK"
        const val CHANNEL="walking"
    }
    private val optional=WalkSensors(this){if(stoppingAt==0L)update(it)}
    private val storage by lazy { getSharedPreferences("walk",MODE_PRIVATE) }
    private val notifications by lazy { getSystemService(NotificationManager::class.java) }
    private var lastWidget=0L
    private var lastNotice=0L
    private var cpu:PowerManager.WakeLock?=null
    private var renewAfter=0L
    // Non-wake-up detectors can lose events during suspend. Bound the lock
    // and extend only during an active walk, without keeping the display on.
    private fun keepCounting(){
        val lock=cpu?:return
        val time=SystemClock.elapsedRealtime()
        if(!lock.isHeld || time>=renewAfter){
            lock.acquire(30*60000L)
            renewAfter=time+15*60000L
        }
    }
    private fun releaseCpu(){
        cpu?.let {if(it.isHeld)it.release()}
        cpu=null
    }
    private fun notification(w:Walk):Notification {
        val flags=PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val launch=PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java).setAction("com.repform.app.widget.cardio").addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),flags)
        val finish=PendingIntent.getService(this,1,walkIntent(w,STOP),flags)
        val toggle=PendingIntent.getService(this,2,walkIntent(w,TOGGLE),flags)
        val paused=w.paused!=0L
        return Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.steps).setContentTitle(notice(if(paused)"Repform · Walk paused" else "Repform · Walking"))
            .setContentText(notice(w.goalText()?:"${w.steps} steps","Tracking active")).setWhen(w.id+w.breaks).setUsesChronometer(!paused && !privateNotices()).setShowWhen(!privateNotices())
            .setOnlyAlertOnce(true).setOngoing(true).setContentIntent(launch)
            .addAction(Notification.Action.Builder(null,if(paused)"Resume" else "Pause",toggle).build())
            .addAction(Notification.Action.Builder(null,"Stop & save",finish).build()).build()
    }
    private val handler=Handler(Looper.getMainLooper())
    private var goalTone:ToneGenerator?=null
    private val goalTick=object:Runnable{
        override fun run(){
            val w=current?:return
            if(w.paused!=0L || stoppingAt!=0L || w.goal?.unit!="Minutes")return
            if(checkGoal(w)!=w)notifications.notify(17,notification(current?:return))
            if(w.goal.progress(w,now())<w.goal.amount)handler.postDelayed(this,1000)
        }
    }
    private fun checkGoal(w:Walk):Walk{
        val g=w.goal?:return w
        if(w.paused!=0L || stoppingAt!=0L)return w
        val at=g.progress(w,now())
        val cue=g.next(w.goalMark,at)?:return w
        if(g.level>0)runCatching {
            val tone=goalTone?:ToneGenerator(AudioManager.STREAM_MUSIC,g.level).also {goalTone=it}
            when(cue){
                "Goal reached"->tone.startTone(ToneGenerator.TONE_DTMF_9,650)
                "Halfway"->tone.startTone(ToneGenerator.TONE_PROP_BEEP2,300)
                else->tone.startTone(ToneGenerator.TONE_PROP_BEEP,120)
            }
        }
        val updated=w.copy(goalMark=at)
        current=updated
        storage.edit().putString("active",gson.toJson(updated)).apply()
        return updated
    }
    private var stoppingAt=0L
    private val timeout=Runnable {completeStop(true)}
    override fun onFlushCompleted(sensor:Sensor){completeStop(false)}
    private fun completeStop(timeoutExpired:Boolean){
        val stop=stoppingAt
        if(stop==0L)return
        handler.removeCallbacks(timeout)
        stoppingAt=0
        val w=current?:return
        finish(w.copy(uncertain=timeoutExpired || w.reading==0L || stop-w.reading>60000),stop)
    }
    private fun finish(w:Walk?,end:Long){
        optional.stop()
        getSystemService(SensorManager::class.java).unregisterListener(this)
        releaseCpu()
        val edit=storage.edit().remove("active")
        if(w!=null)edit.putString("done.${w.id}",gson.toJson(w)).putLong("end.${w.id}",end)
        edit.apply()
        current=null
        finished++
        writer.execute {applicationContext.refreshWidget()}
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        if(stoppingAt!=0L)return START_STICKY
        var action=intent?.action
        val live=current
        val source=live?:storage.getString("active",null)?.let {gson.fromJson(it,Walk::class.java)}
        val existing=if(live==null)source?.recover() else live
        if(existing==null && intent==null){stopSelf();return START_NOT_STICKY}
        // A Stop already requested before process loss is safe at the last reading.
        // Pause must match the recovered state so it cannot accidentally resume.
        val expected=if(action==STOP)source else existing
        if(action!=null && expected?.acceptsCommand(intent!!.getLongExtra("walkId",-1),
            intent.getLongExtra("paused",-1))!=true){
            if(current!=null)return START_STICKY
            if(existing==null){stopSelf();return START_NOT_STICKY}
            // Never interpret a queued pause from before process loss as resume.
            action=null
        }
        if(action==STOP || action==DISCARD){
            if(action==STOP && current?.paused==0L){
                stoppingAt=now()
                if(runCatching {getSystemService(SensorManager::class.java).flush(this)}.getOrDefault(false)){
                    handler.postDelayed(timeout,2000)
                    return START_STICKY
                }
                completeStop(true)
            }else finish(existing?.takeIf {action==STOP},existing?.paused?.takeIf {it>0}?:now())
            return START_NOT_STICKY
        }
        if(current!=null && action!=TOGGLE)return START_STICKY
        if(action==TOGGLE && existing==null){stopSelf();return START_NOT_STICKY}
        val w=when {
            existing==null->Walk(now(),0,environment=intent?.getStringExtra("mode"),
                goal=intent?.getStringExtra("goal")?.let {gson.fromJson(it,WalkGoal::class.java)}?.takeIf {it.valid()},
                autoPause=intent?.getBooleanExtra("auto",false)==true,movingAt=now(),
                gps=intent?.getBooleanExtra("gps",false)==true,heart=intent?.getBooleanExtra("heart",false)==true)
            action==TOGGLE->existing.toggle()
            existing.paused>0->existing
            else->existing.recover()
        }
        val sensor=stepSensor()
        val started=runCatching {
            require(canTrack()&&sensor!=null)
            notifications.createNotificationChannel(NotificationChannel(CHANNEL,"Walk tracking",NotificationManager.IMPORTANCE_LOW))
            error=optional.start(w,notification(w))
            if(w.paused>0){
                getSystemService(SensorManager::class.java).unregisterListener(this)
                releaseCpu()
                return@runCatching true
            }
            if(!sensor.isWakeUpSensor){
                cpu=getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Repform:walk")
                    .apply {setReferenceCounted(false)}
                keepCounting()
            }
            getSystemService(SensorManager::class.java).registerListener(this,sensor,SensorManager.SENSOR_DELAY_NORMAL,0)
        }.getOrDefault(false)
        if(!started){
            releaseCpu()
            error="Step counting is unavailable. Check physical activity permission or log your walk manually."
            stopSelf()
            return START_NOT_STICKY
        }

        update(w)
        handler.removeCallbacks(goalTick)
        if(w.goal?.unit=="Minutes" && w.paused==0L)handler.postDelayed(goalTick,1000)
        return START_STICKY
    }
    private fun update(raw:Walk){
        val w=checkGoal(raw)
        val refresh=current?.paused!=w.paused || SystemClock.elapsedRealtime()-lastWidget>=15000
        current=w
        storage.edit().putString("active",gson.toJson(w)).apply()
        if(refresh){
            lastWidget=SystemClock.elapsedRealtime()
            writer.execute {applicationContext.refreshWidget()}
        }
        if(SystemClock.elapsedRealtime()-lastNotice>1500){
            notifications.notify(17,notification(w))
            lastNotice=SystemClock.elapsedRealtime()
        }
    }
    override fun onSensorChanged(event:SensorEvent){
        val w=current?:return
        if(w.paused>0)return
        keepCounting()
        val raw=event.values[0].toInt()
        val time=now()-(SystemClock.elapsedRealtimeNanos()-event.timestamp).coerceAtLeast(0)/1000000L
        if(stoppingAt>0 && time>stoppingAt)return
        if(time<w.id || time<w.reading || time<w.movingAt){
            // The cumulative counter may immediately return its last pre-walk value.
            if(w.baseline<0 && event.sensor.type==Sensor.TYPE_STEP_COUNTER)update(w.count(raw))
            return
        }
        update(w.sample(raw,event.sensor.type==Sensor.TYPE_STEP_DETECTOR,time))
    }
    override fun onAccuracyChanged(sensor:Sensor?,accuracy:Int)=Unit
    override fun onBind(intent:Intent?)=null
    override fun onDestroy(){
        optional.stop()
        handler.removeCallbacks(timeout)
        releaseCpu()
        getSystemService(SensorManager::class.java).unregisterListener(this)
        current=null
        handler.removeCallbacks(goalTick)
        goalTone?.release()
        super.onDestroy()
    }
}
