package com.repform.app

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.hardware.*
import android.widget.Toast
import org.json.JSONObject

internal fun Context.walkMs():Long{
    val end=store.getLong("pause",0).takeIf {it>0}?:System.currentTimeMillis()
    return (end-store.getLong("start",end)-store.getLong("break",0)).coerceAtLeast(1)
}

class WristWalk:Service(),SensorEventListener{
    private val sensors by lazy {getSystemService(SensorManager::class.java)}
    override fun onBind(intent:Intent?)=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        val time=System.currentTimeMillis()
        val start=store.getLong("start",0)
        val paused=store.getLong("pause",0)
        if(intent?.action=="finish"){
            if(start>0){
                queue(JSONObject().put("at",start).put("steps",store.getInt("steps",0)).put("ms",walkMs()))
                store.edit().remove("start").remove("baseline").remove("pause").remove("break").remove("steps").apply()
            }
            stopSelf();return START_NOT_STICKY
        }
        if(start==0L && intent==null){stopSelf();return START_NOT_STICKY}
        val counter=sensors.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        if(counter==null || checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION)!=PackageManager.PERMISSION_GRANTED){
            Toast.makeText(this,wristText("Watch step counter unavailable"),Toast.LENGTH_LONG).show()
            stopSelf();return START_NOT_STICKY
        }
        val manager=getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("walk",wristText("Walk"),NotificationManager.IMPORTANCE_LOW))
        val open=PendingIntent.getActivity(this,2,Intent(this,WristActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
        startForeground(50,Notification.Builder(this,"walk").setSmallIcon(android.R.drawable.ic_media_play)
            .setOngoing(true).setContentTitle(wristText("Repform · Walk")).setContentIntent(open).build())
        if(intent?.action=="toggle"){
            val editor=store.edit().remove("baseline")
            when{
                start==0L->editor.putLong("start",time)
                paused==0L->editor.putLong("pause",time)
                else->editor.remove("pause").putLong("break",store.getLong("break",0)+(time-paused).coerceAtLeast(0))
            }
            editor.apply()
        }
        sensors.unregisterListener(this)
        if(!store.contains("pause") && !sensors.registerListener(this,counter,SensorManager.SENSOR_DELAY_NORMAL)){
            store.edit().putLong("pause",time).apply()
            Toast.makeText(this,wristText("Sensor unavailable. Walk paused."),Toast.LENGTH_LONG).show()
        }
        return START_STICKY
    }
    override fun onSensorChanged(e:SensorEvent){
        if(store.contains("pause") || !store.contains("start"))return
        val value=e.values[0].toInt()
        val delta=(value-store.getInt("baseline",value)).coerceAtLeast(0)
        store.edit().putInt("baseline",value).putInt("steps",store.getInt("steps",0)+delta).apply()
    }
    override fun onAccuracyChanged(sensor:Sensor?,accuracy:Int){}
    override fun onDestroy(){sensors.unregisterListener(this);super.onDestroy()}
}
