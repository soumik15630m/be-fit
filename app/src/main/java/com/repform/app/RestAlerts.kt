package com.repform.app

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.Composable

private const val END="rest.end"
private const val ADD="rest.more"
private const val SKIP="rest.skip"
private const val TICKING=302
private const val FINISHED=303
private val Context.restState get()=getSharedPreferences("rest_alert",Context.MODE_PRIVATE)
private val Context.restAlarms get()=getSystemService(AlarmManager::class.java)
private val Context.restNotifications get()=getSystemService(NotificationManager::class.java)
private fun Context.command(action:String,at:Long)=PendingIntent.getBroadcast(this,0,
    Intent(this,RestAlerts::class.java).setAction(action)
        .apply {if(action!=END)data=android.net.Uri.parse("repform:rest/$at")}
        .putExtra("at",at),
    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

internal fun restActionDeadline(deadline:Long,at:Long,extend:Boolean,time:Long):Long?=
    if(deadline!=at || at<=time)null else if(extend)at+15000L else 0L

// Android clears scheduled alarms on reboot or when exact access is revoked.
internal fun Context.restoreRestAlarm(){
    val at=restState.getLong("at",0)
    val time=now()
    if(at>time)scheduleRest(at) else {
        restNotifications.cancel(TICKING)
        if(shouldCatchUp(at,restState.getLong("delivered",0),time) && !RestAlerts.foreground){
            restState.edit().putLong("delivered",at).apply()
            notifyRest(at,true)
        }
    }
}

internal fun shouldCatchUp(at:Long,delivered:Long,time:Long)=at>0 && delivered!=at && time-at in 0L until 60000L

internal fun Store.applyRestAction(origin:Long,at:Long):Boolean{
    val t=timer?:return false
    if(origin<=0 || origin!=t.deadline() || at<0 || at in 1 until origin)return false
    if(at==0L)timer=null else {
        val more=(at-origin)/1000.0
        t.initial+=more
        t.left+=more
    }
    return true
}

fun Timer.deadline()=if(kind=="Rest" && !paused)start+(left*1000).toLong() else 0L

private fun Context.notifyRest(at:Long,done:Boolean){
    if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return
    val channel=if(done)"rest_complete" else "rest_countdown"
    val notifications=restNotifications
    notifications.createNotificationChannel(NotificationChannel(channel,if(done)"Rest complete" else "Rest countdown",
        if(done)NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_LOW))
    val open=PendingIntent.getActivity(this,7,Intent(this,MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE)
    val message=Notification.Builder(this,channel).setSmallIcon(R.drawable.steps)
        .setContentTitle(notice(if(done)"Rest complete" else "Repform · Rest"))
        .setContentIntent(open).setCategory(Notification.CATEGORY_ALARM)
        .setVisibility(if(privateNotices())Notification.VISIBILITY_PRIVATE else Notification.VISIBILITY_PUBLIC).setOngoing(!done).setAutoCancel(done)
    if(done)message.setTimeoutAfter(60000)
    else message.setWhen(at).setUsesChronometer(true).setChronometerCountDown(true)
        .addAction(Notification.Action.Builder(null,"+15 s",command(ADD,at)).build())
    if(!done && !restState.getBoolean("protected",false))message.addAction(Notification.Action.Builder(null,"Skip",command(SKIP,at)).build())
    notifications.notify(if(done)FINISHED else TICKING,message.build())
}

private fun Context.scheduleRest(at:Long){
    val operation=command(END,at)
    restAlarms.cancel(operation)
    restState.edit().putLong("at",at).apply()
    restNotifications.cancel(TICKING)
    if(at<=now())return
    restNotifications.cancel(FINISHED)
    val precise=Build.VERSION.SDK_INT<31 || restAlarms.canScheduleExactAlarms()
    if(precise)try{
        // Allow consecutive short user-initiated rests even during device idle.
        val show=PendingIntent.getActivity(this,7,Intent(this,MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE)
        restAlarms.setAlarmClock(AlarmManager.AlarmClockInfo(at,show),operation)
    }catch(_:SecurityException){
        restAlarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,operation)
    }else restAlarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,operation)
    notifyRest(at,false)
}

class RestAlerts:BroadcastReceiver(){
    companion object {var foreground=false}
    override fun onReceive(context:Context,intent:Intent){
        with(context){
            val at=intent.getLongExtra("at",0)
            if(at<=0 || (intent.action!=END && now()>=at) || restState.getLong("at",0)!=at)return
            when(intent.action){
                ADD,SKIP->{
                    val next=restActionDeadline(restState.getLong("at",0),at,intent.action==ADD,now())?:return
                    restState.edit().putLong("changed",restState.getLong("origin",at)).apply()
                    scheduleRest(next)
                }
                END->{
                    if(now()<at || restState.getLong("delivered",0)==at)return
                    restNotifications.cancel(TICKING)
                    if(!foreground){
                        restState.edit().putLong("delivered",at).apply()
                        notifyRest(at,true)
                    }
                }
            }
        }
    }
}

fun MainActivity.syncRest(restart:Boolean=false){
    val at=if(s.prefs.restAlerts)s.timer?.deadline()?:0L else 0L
    if(!restart && at==restState.getLong("at",0))return
    restState.edit().putBoolean("protected",s.prefs.workoutControls).putLong("origin",at).remove("changed").apply()
    scheduleRest(at)
}

// The receiver can outlive the activity. Only apply a notification command
// to the timer whose deadline produced that notification.
fun MainActivity.reconcileRest(persist:Boolean=true){
    val timer=s.timer?:return
    if(timer.kind!="Rest" || timer.paused)return
    val previous=restState.getLong("changed",0)
    if(previous==0L || previous!=timer.deadline())return
    val at=restState.getLong("at",0)
    restState.edit().remove("changed").putLong("origin",at).apply()
    if(s.applyRestAction(previous,at) && persist)save()
}
fun MainActivity.wasDelivered(t:Timer)=t.kind=="Rest" && t.deadline()==restState.getLong("delivered",-1)
@Composable fun RestOptions(){
    val c=app
    Tick("Lock-screen workout controls",c.s.prefs.workoutControls){on->
        c.s.prefs.workoutControls=on;c.save();c.syncRest(restart=true)
        if(on && Build.VERSION.SDK_INT>=33 && !c.restNotifications.areNotificationsEnabled())
            c.alarmPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    if(c.s.prefs.workoutControls)Note("While Repform is running, anyone with access to notifications can confirm pause, resume, next exercise, skip rest or undo. Close open editors first. Tap the notification to reopen after process loss.")
    Tick("Rest countdown & locked-screen alerts",c.s.prefs.restAlerts){on->
        c.s.prefs.restAlerts=on;c.save()
        if(on && Build.VERSION.SDK_INT>=33 && !c.restNotifications.areNotificationsEnabled())
            c.alarmPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    if(c.s.prefs.restAlerts){
        Note("Precise rests can appear as the next alarm in Android. Notification controls add 15 seconds or skip rest. Android can delay alerts in power saving mode. Check alarm access for precise timing.")
        val manager=c.restNotifications
        val blocked=listOf("rest_countdown","rest_complete").filter {manager.getNotificationChannel(it)?.importance==NotificationManager.IMPORTANCE_NONE}
        val precise=Build.VERSION.SDK_INT<31 || c.restAlarms.canScheduleExactAlarms()
        val battery=c.getSystemService(android.os.PowerManager::class.java)
        if(battery.isPowerSaveMode)Note("Battery saver is on. Android may delay background countdowns.")
        Detail("Rest alert timing",if(precise)"Exact alarm access" else "May be delayed")
        if(!manager.areNotificationsEnabled() || blocked.isNotEmpty()){
            Note("Notifications are blocked for "+if(!manager.areNotificationsEnabled())"Repform." else blocked.joinToString {if(it=="rest_countdown")"rest countdown" else "rest complete"})
            Link("Notification settings"){runCatching {
                c.startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,c.packageName))
            }.onFailure {c.msg("Open Repform notifications in system settings.")}}
        }
        if(Build.VERSION.SDK_INT>=31 && !precise)Link("Allow precise rest alarms","Timer"){
            runCatching {c.startActivity(Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                android.net.Uri.parse("package:${c.packageName}")))}
                .onFailure {c.msg("Open Alarms & reminders in Android settings.")}
        }
        Link("Alarm settings","Settings"){c.alarmEditor()}
    }
}
