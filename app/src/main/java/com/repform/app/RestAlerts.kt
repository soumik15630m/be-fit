package com.repform.app

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.Composable

private const val END="rest.end"
private const val BACKUP="rest.fallback"
private const val ADD="rest.more"
private const val SKIP="rest.skip"
private const val TICKING=302
private const val FINISHED=303
private val Context.restState get()=getSharedPreferences("rest_alert",Context.MODE_PRIVATE)
private val Context.restAlarms get()=getSystemService(AlarmManager::class.java)
private val Context.restNotifications get()=getSystemService(NotificationManager::class.java)
private fun Context.command(action:String,at:Long)=PendingIntent.getBroadcast(this,0,
    Intent(this,RestAlerts::class.java).setAction(action)
        .setData(android.net.Uri.parse("repform:rest/$at"))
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
        deliverRest(at,time)
    }
}

internal fun shouldCatchUp(at:Long,delivered:Long,time:Long)=at>0 && delivered!=at && time-at in 0L until 60000L

private fun Context.deliverRest(at:Long,time:Long){
    if(RestAlerts.foreground || !shouldCatchUp(at,restState.getLong("delivered",0),time))return
    if(notifyRest(at,true))restState.edit().putLong("delivered",at).apply()
}

internal fun confirmSkip(protected:Boolean,first:Long,ticks:Long)=
    !protected || (first>0 && ticks-first in 1L..10000L)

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

private fun Context.notifyRest(at:Long,done:Boolean,confirm:Boolean=false):Boolean{
    if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return false
    val channel=if(done)"rest_complete" else "rest_countdown"
    val notifications=restNotifications
    notifications.createNotificationChannel(NotificationChannel(channel,noticeLabel(if(done)"Rest complete" else "Rest countdown"),
        if(done)NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_LOW))
    if(!notifications.areNotificationsEnabled() || notifications.getNotificationChannel(channel)?.importance==NotificationManager.IMPORTANCE_NONE)return false
    val open=PendingIntent.getActivity(this,7,Intent(this,MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE)
    val message=Notification.Builder(this,channel).setSmallIcon(R.drawable.steps)
        .setContentTitle(notice(if(confirm)"Tap Skip again within 10 seconds" else if(done)"Rest complete" else "Repform · Rest"))
        .setContentIntent(open).setCategory(Notification.CATEGORY_ALARM)
        .setVisibility(if(privateNotices())Notification.VISIBILITY_PRIVATE else Notification.VISIBILITY_PUBLIC).setOngoing(!done).setAutoCancel(done)
    if(done)message.setTimeoutAfter(60000)
    else message.setWhen(at).setUsesChronometer(true).setChronometerCountDown(true)
        .addAction(Notification.Action.Builder(null,noticeLabel("+15 s"),command(ADD,at)).build())
    if(!done)message.addAction(Notification.Action.Builder(null,noticeLabel("Skip"),command(SKIP,at)).build())
    return try {
        notifications.notify(if(done)FINISHED else TICKING,message.build())
        true
    }catch(_:SecurityException){false}
}

private fun Context.cancelDeadline(at:Long){
    if(at<=0)return
    for(action in listOf(END,BACKUP))restAlarms.cancel(command(action,at))
}

private fun Context.scheduleRest(at:Long,edit:SharedPreferences.Editor=restState.edit()){
    val previous=restState.getLong("at",0)
    edit.putLong("at",at).remove("skipTap").apply()
    cancelDeadline(previous)
    // Retire the unscoped alarm used by older releases.
    PendingIntent.getBroadcast(this,0,Intent(this,RestAlerts::class.java).setAction(END),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE)?.let {restAlarms.cancel(it)}
    restNotifications.cancel(TICKING)
    if(at<=now())return
    restNotifications.cancel(FINISHED)
    // Revoking exact access kills the process and removes exact alarms.
    // The second operation survives that event and shares the delivery guard.
    restAlarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,command(BACKUP,at))
    val precise=Build.VERSION.SDK_INT<31 || restAlarms.canScheduleExactAlarms()
    if(precise)try{
        // Allow consecutive short user-initiated rests even during device idle.
        val show=PendingIntent.getActivity(this,7,Intent(this,MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE)
        restAlarms.setAlarmClock(AlarmManager.AlarmClockInfo(at,show),command(END,at))
    }catch(_:SecurityException){ /* The inexact alarm is already armed. */ }
    notifyRest(at,false)
}

class RestAlerts:BroadcastReceiver(){
    companion object {var foreground=false}
    override fun onReceive(context:Context,intent:Intent){
        with(context){
            val at=intent.getLongExtra("at",0)
            if(at<=0 || restState.getLong("at",0)!=at)return
            when(intent.action){
                ADD,SKIP->{
                    val next=restActionDeadline(restState.getLong("at",0),at,intent.action==ADD,now())?:return
                    val ticks=android.os.SystemClock.elapsedRealtime()
                    if(intent.action==SKIP && !confirmSkip(restState.getBoolean("protected",false),restState.getLong("skipTap",0),ticks)){
                        restState.edit().putLong("skipTap",ticks).apply()
                        notifyRest(at,false,confirm=true)
                        return
                    }
                    scheduleRest(next,restState.edit().putLong("changed",restState.getLong("origin",at)))
                }
                END,BACKUP->{
                    val time=now()
                    if(time<at){scheduleRest(at);return}
                    cancelDeadline(at)
                    restNotifications.cancel(TICKING)
                    deliverRest(at,time)
                }
            }
        }
    }
}

fun MainActivity.syncRest(restart:Boolean=false){
    val at=if(s.prefs.restAlerts)s.timer?.deadline()?:0L else 0L
    if(!restart && at==restState.getLong("at",0))return
    scheduleRest(at,restState.edit().putBoolean("protected",s.prefs.workoutControls).putLong("origin",at).remove("changed"))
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
        Note("Precise rests can appear as the next alarm in Android. Use +15 s or Skip from the countdown. With workout controls enabled, tap Skip twice within 10 seconds. Android can delay alerts in power saving mode. Check alarm access for precise timing.")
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
