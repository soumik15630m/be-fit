package com.repform.app

import android.Manifest
import android.app.Notification
import android.content.*
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.*
import android.location.*
import android.os.*
import androidx.compose.runtime.*

internal fun Context.hasMotionOption(p:String)=checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED
internal fun Context.heartSensor()=getSystemService(SensorManager::class.java).getDefaultSensor(Sensor.TYPE_HEART_RATE)
internal fun Context.gpsAvailable()=hasMotionOption(Manifest.permission.ACCESS_FINE_LOCATION) &&
    runCatching {getSystemService(LocationManager::class.java).isProviderEnabled(LocationManager.GPS_PROVIDER)}.getOrDefault(false)

internal class WalkSensors(private val service:WalkService,private val save:(Walk)->Unit):LocationListener,SensorEventListener{
    private val location get()=service.getSystemService(LocationManager::class.java)
    private val sensors get()=service.getSystemService(SensorManager::class.java)
    private var newSegment=true
    fun stop(){
        runCatching {location.removeUpdates(this)}
        sensors.unregisterListener(this)
    }
    fun start(w:Walk,notice:Notification):String{
        stop()
        var gps=w.gps && service.gpsAvailable()
        if(Build.VERSION.SDK_INT>=29){
            val base=if(Build.VERSION.SDK_INT>=34)ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH else 0
            if(gps)gps=runCatching {service.startForeground(17,notice,base or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)}.isSuccess
            if(!gps)service.startForeground(17,notice,base)
        }else service.startForeground(17,notice)
        if(w.paused>0)return ""
        newSegment=true
        val warnings=mutableListOf<String>()
        if(w.gps && (!gps || runCatching {
            if(service.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED)error("No access")
            location.requestLocationUpdates(LocationManager.GPS_PROVIDER,5000L,3f,this,Looper.getMainLooper())
        }.isFailure))warnings+="GPS unavailable. Steps only."
        if(w.heart && !runCatching {
            service.hasMotionOption(Manifest.permission.BODY_SENSORS) && sensors.registerListener(this,requireNotNull(service.heartSensor()),SensorManager.SENSOR_DELAY_NORMAL)
        }.getOrDefault(false))warnings+="Heart sensor unavailable."
        return warnings.joinToString(" ")
    }
    override fun onLocationChanged(location:Location){
        val w=WalkService.current?:return
        if(!location.hasAccuracy())return
        val f=Fix(location.time,location.latitude,location.longitude,location.altitude.takeIf {location.hasAltitude()},newSegment)
        val updated=w.withFix(f,location.accuracy)
        if(updated!==w){newSegment=false;save(updated)}
    }
    @Deprecated("Older location services")
    override fun onStatusChanged(provider:String?,status:Int,extras:Bundle?){}
    override fun onProviderEnabled(provider:String){}
    override fun onProviderDisabled(provider:String){newSegment=true;WalkService.error="GPS signal disabled"}
    override fun onSensorChanged(event:SensorEvent){
        val w=WalkService.current?:return
        val at=now()-(SystemClock.elapsedRealtimeNanos()-event.timestamp)/1000000
        val value=event.values[0].toInt()
        if(!w.heart || w.paused!=0L || at<maxOf(w.id,w.resumedAt) || value !in 1..300 || event.accuracy<=0)return
        if(at-(w.pulses?.lastOrNull()?.at?:0)<5000)return
        save(w.copy(pulses=w.pulses.orEmpty()+Pulse(at,value)))
    }
    override fun onAccuracyChanged(sensor:Sensor?,accuracy:Int){}
}

internal fun MainActivity.sensorChoices()=open("Walk with optional sensors"){
    val c=app
    var gps by remember {mutableStateOf(false)}
    var pulse by remember {mutableStateOf(false)}
    Note("Options apply only to this walk. GPS saves precise coordinates for distance, pace, splits and elevation. Private local copies include these samples. They are excluded from portable backups unless selected.")
    Tick("Record GPS route",gps){gps=it}
    if(gps && !gpsAvailable()){
        Note("Enable location services and grant precise access while using the app.")
        Link("Allow precise location"){sensorPermission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.ACCESS_FINE_LOCATION))}
        Link("Location settings"){startActivity(Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS))}
    }
    val heart=c.hasMotionOption(Manifest.permission.BODY_SENSORS)
    if(pulse || !heart || c.heartSensor()!=null)Tick("Record heart rate · device sensor",pulse){pulse=it}
    if(pulse && !heart)Link("Allow body sensors"){sensorPermission.launch(arrayOf(Manifest.permission.BODY_SENSORS))}
    if(pulse && heart && c.heartSensor()==null)Note("No heart sensor on this device. Turn off heart rate to continue.")
    if(Build.VERSION.SDK_INT>=29 && !canTrack())Link("Allow motion"){sensorPermission.launch(arrayOf(Manifest.permission.ACTIVITY_RECOGNITION))}
    if(Build.VERSION.SDK_INT>=33 && !hasMotionOption(Manifest.permission.POST_NOTIFICATIONS))
        Link("Allow notifications"){sensorPermission.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))}
    Wide("Start this walk",enabled=canTrack() && (!gps || gpsAvailable()) && (!pulse || heart && c.heartSensor()!=null)){
        if(WalkService.current==null && s.timedWalk==null && !recoverInterruptedWalk()){
            back();startWalk(gps,pulse)
        }
    }
}
