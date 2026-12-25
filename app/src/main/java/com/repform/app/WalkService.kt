package com.repform.app

import android.Manifest
import android.app.*
import android.content.*
import android.hardware.*
import android.os.*
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import androidx.compose.runtime.*


fun Context.stepSensor():Sensor? {
    val manager=getSystemService(SensorManager::class.java)?:return null
    return manager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)?:manager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
}
fun Context.canTrack()=Build.VERSION.SDK_INT<29 || ContextCompat.checkSelfPermission(this,Manifest.permission.ACTIVITY_RECOGNITION)==PackageManager.PERMISSION_GRANTED

class WalkService:Service(),SensorEventListener {
    companion object {
        var current by mutableStateOf<Walk?>(null)
        var error by mutableStateOf("")
        var finished by mutableIntStateOf(0)
        const val STOP="com.repform.app.STOP_WALK"
        const val CHANNEL="walking"
    }
    private val storage by lazy { getSharedPreferences("walk",MODE_PRIVATE) }
    private val notifications by lazy { getSystemService(NotificationManager::class.java) }
    private var lastNotice=0L
    private fun notification(w:Walk):Notification {
        val flags=PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val launch=PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),flags)
        val finish=PendingIntent.getService(this,1,Intent(this,WalkService::class.java).setAction(STOP),flags)
        return Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.steps).setContentTitle("Repform · Walking")
            .setContentText("${w.steps} steps").setWhen(w.id).setUsesChronometer(true)
            .setOnlyAlertOnce(true).setOngoing(true).setContentIntent(launch)
            .addAction(Notification.Action.Builder(null,"Stop & save",finish).build()).build()
    }
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        if(intent?.action==STOP){
            getSystemService(SensorManager::class.java).unregisterListener(this)
            current?.let { w->
                storage.edit().remove("active").putString("done.${w.id}",gson.toJson(w)).putLong("end.${w.id}",now()).apply()
            }
            current=null
            finished++
            writer.execute { applicationContext.refreshWidget() }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        if(current!=null)return START_STICKY
        val w=storage.getString("active",null)?.let { gson.fromJson(it,Walk::class.java) }?:Walk(now(),0)
        val sensor=stepSensor()
        val started=runCatching {
            require(canTrack()&&sensor!=null)
            notifications.createNotificationChannel(NotificationChannel(CHANNEL,"Walk tracking",NotificationManager.IMPORTANCE_LOW))
            startForeground(17,notification(w))
            getSystemService(SensorManager::class.java).registerListener(this,sensor,SensorManager.SENSOR_DELAY_NORMAL,0)
        }.getOrDefault(false)
        if(!started){
            error="Step counting is unavailable. Check physical activity permission or log your walk manually."
            stopSelf()
            return START_NOT_STICKY
        }
        error=""
        update(w)
        return START_STICKY
    }
    private fun update(w:Walk){
        current=w
        storage.edit().putString("active",gson.toJson(w)).apply()
        if(SystemClock.elapsedRealtime()-lastNotice>1500){
            notifications.notify(17,notification(w))
            lastNotice=SystemClock.elapsedRealtime()
        }
    }
    override fun onSensorChanged(event:SensorEvent){
        val w=current?:return
        val raw=event.values[0].toInt()
        update(if(event.sensor.type==Sensor.TYPE_STEP_DETECTOR)w.copy(steps=w.steps+1)
            else w.count(raw))
    }
    override fun onAccuracyChanged(sensor:Sensor?,accuracy:Int)=Unit
    override fun onBind(intent:Intent?)=null
    override fun onDestroy(){
        getSystemService(SensorManager::class.java).unregisterListener(this)
        current=null
        super.onDestroy()
    }
}
