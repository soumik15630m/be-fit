package com.repform.app

import android.Manifest
import android.app.*
import android.content.*
import android.hardware.*
import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.*

internal fun phoneDelta(old:Int,raw:Int,detector:Boolean)=when{
    detector->1
    old<0 || raw<old->0
    else->raw-old
}
internal fun dailyGoal(log:Int,phone:Int?,health:Long?,useHealth:Boolean,usePhone:Boolean)=when{
    useHealth && health!=null->health.coerceIn(0L,Int.MAX_VALUE.toLong()).toInt()
    usePhone && phone!=null->phone
    else->log
}

internal val Context.counterPrefs get()=getSharedPreferences("daily_counter",Context.MODE_PRIVATE)
internal fun Context.phoneTotal():Int?{
    DailyCounter.revision
    return if(counterPrefs.getString("date",null)==today())counterPrefs.getInt("steps",0) else null
}

class DailyCounter:Service(),SensorEventListener{
    companion object {
        var running by mutableStateOf(false)
        var revision by mutableIntStateOf(0)
        var error by mutableStateOf("")
    }
    private val sensors by lazy {getSystemService(SensorManager::class.java)}
    private val manager by lazy {getSystemService(NotificationManager::class.java)}
    private var raw=-1
    private var last=0L
    private var shown=0L
    private fun notification():Notification{
        val open=PendingIntent.getActivity(this,410,Intent(this,MainActivity::class.java)
            .setAction("com.repform.app.widget.cardio").addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE)
        val stop=PendingIntent.getService(this,410,Intent(this,DailyCounter::class.java).setAction("stop"),PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this,"daily_steps").setSmallIcon(R.drawable.steps).setOnlyAlertOnce(true)
            .setOngoing(true).setContentIntent(open).setContentTitle(notice("All-day pedometer"))
            .setContentText(notice("${phoneTotal()?:0} steps today","Tracking active"))
            .addAction(Notification.Action.Builder(null,noticeLabel("Stop"),stop).build()).build()
    }
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        if(intent?.action=="stop"){stopSelf();return START_NOT_STICKY}
        if(running)return START_STICKY
        return runCatching {
            check(canTrack())
            val sensor=requireNotNull(stepSensor())
            manager.createNotificationChannel(NotificationChannel("daily_steps","All-day steps",NotificationManager.IMPORTANCE_LOW))
            startForeground(410,notification())
            val prefs=counterPrefs
            val boot=android.provider.Settings.Global.getInt(contentResolver,android.provider.Settings.Global.BOOT_COUNT,-1)
            if(intent==null && boot>=0 && prefs.getInt("boot",-1)==boot && prefs.getInt("type",-1)==sensor.type){
                raw=prefs.getInt("raw",-1);last=prefs.getLong("stamp",0L)
            }else{
                prefs.edit().remove("raw").remove("stamp").putInt("boot",boot).putInt("type",sensor.type).apply()
                last=SystemClock.elapsedRealtimeNanos()
            }
            check(sensors.registerListener(this,sensor,SensorManager.SENSOR_DELAY_NORMAL))
            running=true;error=""
            START_STICKY
        }.getOrElse {
            error="Could not start daily counting. Check motion permission and sensor access."
            stopSelf();START_NOT_STICKY
        }
    }
    override fun onSensorChanged(event:SensorEvent){
        if(!running || event.timestamp<=last)return
        val next=event.values[0].toInt()
        val delta=phoneDelta(raw,next,event.sensor.type==Sensor.TYPE_STEP_DETECTOR)
        raw=next;last=event.timestamp
        val time=now()-(SystemClock.elapsedRealtimeNanos()-last).coerceAtLeast(0)/1000000
        val date=walkDate(time,java.time.ZoneId.systemDefault()).toString()
        val prefs=counterPrefs
        val total=if(date==prefs.getString("date",null))prefs.getInt("steps",0) else 0
        prefs.edit().putString("date",date).putInt("steps",total+delta).putInt("raw",raw).putLong("stamp",last).apply()
        revision++
        if(last-shown>5000000000L){
            shown=last
            if(manager.areNotificationsEnabled())runCatching {manager.notify(410,notification())}
        }
    }
    override fun onAccuracyChanged(sensor:Sensor?,accuracy:Int)=Unit
    override fun onBind(intent:Intent?)=null
    override fun onDestroy(){
        running=false;sensors.unregisterListener(this);super.onDestroy()
    }
}

internal fun MainActivity.beginDayCount(){
    if(!canTrack()){permissionHelp("Motion access is required for phone steps.");return}
    runCatching {startForegroundService(Intent(this,DailyCounter::class.java))}.onFailure {msg("Cannot start daily counting")}
}

@Composable internal fun PhoneSteps(){
    val c=app
    if(c.stepSensor()==null)return
    val phone=c.phoneTotal()
    val source=if(c.preferHealth)"Health Connect" else if(c.shielded("phoneGoal"))"Phone" else "Repform walks"
    Detail("Phone steps today",phone?.toString()?:"No readings")
    Note("Phone counting runs independently of walks until stopped or your device restarts. Your phone may batch readings. Only the latest day is retained on this device. Use one source at a time to avoid double counting.")
    if(DailyCounter.running)Link("Stop all-day counting"){c.stopService(Intent(c,DailyCounter::class.java))}
    else Link("Start all-day counting"){
        val permissions=buildList {
            if(Build.VERSION.SDK_INT>=29 && !c.canTrack())add(Manifest.permission.ACTIVITY_RECOGNITION)
            if(Build.VERSION.SDK_INT>=33 && !c.getSystemService(NotificationManager::class.java).areNotificationsEnabled())add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if(permissions.isEmpty())c.beginDayCount() else c.dailyPermission.launch(permissions.toTypedArray())
    }
    if(DailyCounter.error.isNotEmpty())Note(DailyCounter.error)
    if(!DailyCounter.running && phone!=null)Link("Forget phone total"){
        c.open("Forget today's phone steps?"){
            Wide("Clear only the phone counter"){c.counterPrefs.edit().clear().apply();DailyCounter.revision++;c.back()}
        }
    }
    Choice("Today’s step goal source",source,listOfNotNull("Repform walks","Phone","Health Connect".takeIf {today() in c.healthSteps})){
        c.preferHealth=it=="Health Connect"
        c.shield.edit().putBoolean("phoneGoal",it=="Phone").apply();c.revision++
    }
    if(source=="Phone" && phone==null)Note("Using logged walks until the first phone reading.")
    if(today() !in c.healthSteps)Link("Read Health Connect steps"){c.health()}
}
