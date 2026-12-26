package com.repform.app

import android.Manifest
import android.app.*
import android.content.*
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.unit.dp
import java.time.LocalTime
import java.time.ZonedDateTime

private const val CHANNEL="workout_alarm"
private const val NOTICE=201
private const val RING="com.repform.app.RING"
private const val LATER="com.repform.app.LATER"
private const val DISMISS="com.repform.app.DISMISS"
private const val EVERY="1234567"
private val Context.alarmStore get()=getSharedPreferences("workout_alarm",Context.MODE_PRIVATE)
private val Context.alarms get()=getSystemService(AlarmManager::class.java)
private val Context.notices get()=getSystemService(NotificationManager::class.java)
private fun Context.precise()=Build.VERSION.SDK_INT<31 || alarms.canScheduleExactAlarms()

fun nextAlarm(time:String,days:String,after:ZonedDateTime):Long{
    val at=LocalTime.parse(time)
    return (0L..7L).map {after.toLocalDate().plusDays(it).atTime(at).atZone(after.zone)}
        .first {it.isAfter(after) && it.dayOfWeek.value.toString() in days}.toInstant().toEpochMilli()
}

private fun Context.actionIntent(action:String)=PendingIntent.getBroadcast(this,0,
    Intent(this,WorkoutAlarm::class.java).setAction(action),PendingIntent.FLAG_IMMUTABLE)
private fun Context.openWorkout()=PendingIntent.getActivity(this,0,
    Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE)

fun nextScheduledAlarm(time:String,dates:Set<String>,after:ZonedDateTime):Long?=
    dates.asSequence().filter {it>=after.toLocalDate().toString()}.map {
        java.time.LocalDate.parse(it).atTime(LocalTime.parse(time)).atZone(after.zone)
    }.filter {it.isAfter(after)}.minOrNull()?.toInstant()?.toEpochMilli()

private fun Context.scheduleAlarm(){
    val time=alarmStore.getString("time","").orEmpty()
    if(time.isEmpty())return
    val days=alarmStore.getString("days",EVERY)!!
    val snooze=alarmStore.getLong("later",0)
    val dates=alarmStore.getStringSet("plan",null)
    val next=if(dates==null)nextAlarm(time,days,ZonedDateTime.now())
        else nextScheduledAlarm(time,dates,ZonedDateTime.now())?:Long.MAX_VALUE
    val at=if(snooze>now())minOf(snooze,next) else next
    val ring=actionIntent(RING)
    if(at==Long.MAX_VALUE){alarms.cancel(ring);return}
    if(precise())try {
        alarms.setAlarmClock(AlarmManager.AlarmClockInfo(at,openWorkout()),ring)
        return
    }catch(_:SecurityException){ /* Access changed while scheduling. */ }
    alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,ring)
}

fun MainActivity.syncAlarm(restart:Boolean=false){
    val p=s.prefs
    val time=if(p.alarmDays.isEmpty())"" else p.alarm
    val plan=if(time.isNotBlank() && p.followPlan)s.alarmDates() else null
    if(time==alarmStore.getString("time","") && p.alarmDays==alarmStore.getString("days","") &&
        plan==alarmStore.getStringSet("plan",null) && p.snooze==alarmStore.getInt("snooze",10)){
        if(restart)scheduleAlarm()
        return
    }
    alarmStore.edit().putString("time",time).putString("days",p.alarmDays).putStringSet("plan",plan)
        .putInt("snooze",p.snooze).remove("later").apply()
    alarms.cancel(actionIntent(RING))
    notices.cancel(NOTICE)
    scheduleAlarm()
}

class WorkoutAlarm:BroadcastReceiver(){
    override fun onReceive(context:Context,intent:Intent)=with(context){
        if(alarmStore.getString("time","").isNullOrEmpty())return
        when(intent.action){
            RING->{
                alarmStore.edit().remove("later").apply()
                scheduleAlarm()
                showAlert()
            }
            LATER->{
                notices.cancel(NOTICE)
                alarmStore.edit().putLong("later",now()+alarmStore.getInt("snooze",10)*60000L).apply()
                scheduleAlarm()
            }
            DISMISS->notices.cancel(NOTICE)
            else->scheduleAlarm()
        }
    }
}

private fun Context.showAlert(test:Boolean=false){
    if(!notices.areNotificationsEnabled())return
    val channel=NotificationChannel(CHANNEL,"Workout alarms",NotificationManager.IMPORTANCE_HIGH).apply {
        setSound(Settings.System.DEFAULT_ALARM_ALERT_URI,AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
        enableVibration(true)
    }
    notices.createNotificationChannel(channel)
    val message=Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.steps)
        .setCategory(Notification.CATEGORY_ALARM).setAutoCancel(true)
        .setContentTitle(if(test)"Repform · Test alarm" else "Time to train").setContentText("Open Repform for your workout")
        .setContentIntent(openWorkout())
        .apply {
            if(test)setTimeoutAfter(15000L) else {
                addAction(Notification.Action.Builder(null,"Snooze ${alarmStore.getInt("snooze",10)} min",actionIntent(LATER)).build())
                addAction(Notification.Action.Builder(null,"Dismiss",actionIntent(DISMISS)).build())
            }
        }
        .build()
    if(Build.VERSION.SDK_INT<33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED)
        notices.notify(if(test)NOTICE+1 else NOTICE,message)
}

fun Store.alarmDates():Set<String>{
    val locked=sessions.mapTo(hashSetOf()){it.i}
    return plan.indices.filter {it !in locked && it !in retired && it!=active?.i}.mapTo(hashSetOf()){plan[it].date}
}

fun MainActivity.alarmEditor()=open("Workout alarm"){
    app.revision
    val p=s.prefs
    var time by remember {mutableStateOf(p.alarm.ifBlank {"07:00"})}
    var days by remember {mutableStateOf(p.alarmDays.ifEmpty {EVERY})}
    var follow by remember {mutableStateOf(p.followPlan)}
    var snooze by remember {mutableStateOf(p.snooze.toString())}
    val accent=LocalPalette.current.accent
    Flex {
        Txt(time,34,true,accent)
        Chip("Change time"){
            val at=LocalTime.parse(time)
            TimePickerDialog(this@alarmEditor,{_,h,m->time=h.pad()+":"+m.pad()},at.hour,at.minute,true).show()
        }
    }
    Gap(14)
    Tick("Follow unstarted workout dates",follow){follow=it}
    if(!follow){
    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
        "MTWTFSS".forEachIndexed { i,d->
            val key=EVERY[i]
            val on=key in days
            Box(Modifier.weight(1f).height(42.dp).clip(soft).background(if(on)accent else LocalPalette.current.chip)
                .clickable {days=if(on)days.replace(key.toString(),"") else days+key},contentAlignment=Alignment.Center){
                Txt(d.toString(),14,true,if(on)Dark else Ink)
            }
        }
    }
    Flex {
        Link("Every day"){days=EVERY}
        if(s.split.isNotEmpty())Link("Copy training days"){days=EVERY.filterIndexed {i,_->s.split[i]>=0}}
    }
    }
    val next=if(follow)nextScheduledAlarm(time,s.alarmDates(),ZonedDateTime.now())
        else if(days.isEmpty())null else nextAlarm(time,days,ZonedDateTime.now())
    val local=next?.let {java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault())}
    Note(if(local==null)"No upcoming alarm" else "Next · "+local.format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMM, HH:mm"))+
        (if(follow)" · "+s.plan.firstOrNull {it.date==local.toLocalDate().toString()}?.label.orEmpty() else "")+
        if(precise())" · Exact" else " · Approximate")
    Input("Snooze (1–60 minutes)",snooze,true){snooze=it}
    if(Build.VERSION.SDK_INT>=31 && !precise()){
        Note("Android may delay this alarm. Allow exact alarms for precise timing.")
        Link("Alarms & reminders","Settings"){
            runCatching {startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:$packageName")))}
                .onFailure {msg("Open Alarms & reminders in Android Settings")}
        }
    }
    if(!notices.areNotificationsEnabled() || notices.getNotificationChannel(CHANNEL)?.importance==NotificationManager.IMPORTANCE_NONE){
        Link("Notifications are off · Settings","Settings"){
            runCatching {startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,packageName))}
                .onFailure {msg("Open notification settings for Repform")}
        }
    }else Link("Test alarm notification","Volume2"){showAlert(test=true)}
    Wide("Save alarm","Check",enabled=(days.isNotEmpty() || follow) && snooze.toIntOrNull() in 1..60){
        p.alarm=time;p.alarmDays=days.ifEmpty {EVERY};p.followPlan=follow;p.snooze=snooze.toInt()
        save();back()
        if(Build.VERSION.SDK_INT>=33 && !notices.areNotificationsEnabled())alarmPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    if(p.alarm.isNotBlank())Wide("Turn off alarm",primary=false){
        p.alarm="";p.alarmDays="";save();back()
    }
}
