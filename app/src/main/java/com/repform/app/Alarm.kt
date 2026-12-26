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

fun nextAlarm(time:String,days:String,after:ZonedDateTime,exclude:Set<String> = emptySet()):Long{
    require(days.any {it in '1'..'7'})
    val at=LocalTime.parse(time)
    return generateSequence(after.toLocalDate()){it.plusDays(1)}.filter {it.dayOfWeek.value.toString() in days && it.toString() !in exclude}
        .map {it.atTime(at).atZone(after.zone)}.first {it.isAfter(after)}.toInstant().toEpochMilli()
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
    val exclude=alarmStore.getStringSet("exclude",null).orEmpty()
    val next=if(dates==null)nextAlarm(time,days,ZonedDateTime.now(),exclude)
        else nextScheduledAlarm(time,dates-exclude,ZonedDateTime.now())?:Long.MAX_VALUE
    val laterDate=java.time.Instant.ofEpochMilli(snooze).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()
    val at=if(snooze>now() && laterDate !in exclude)minOf(snooze,next) else next
    alarmStore.edit().putBoolean("isLater",at==snooze).apply()
    val ring=actionIntent(RING)
    if(at==Long.MAX_VALUE){alarms.cancel(ring);return}
    if(precise())try {
        alarms.setAlarmClock(AlarmManager.AlarmClockInfo(at,openWorkout()),ring)
        return
    }catch(_:SecurityException){ /* Access changed while scheduling. */ }
    alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,ring)
}

fun MainActivity.syncAlarm(restart:Boolean=false){
    syncReminders(restart)
    val p=s.prefs
    val time=if(p.alarmDays.isEmpty())"" else p.alarm
    val plan=if(time.isNotBlank() && p.followPlan)s.alarmDates() else null
    if(time==alarmStore.getString("time","") && p.alarmDays==alarmStore.getString("days","") &&
        plan==alarmStore.getStringSet("plan",null) && p.snooze==alarmStore.getInt("snooze",10) &&
        p.excludedDates==alarmStore.getStringSet("exclude",null).orEmpty() &&
        p.alarmSound==alarmStore.getString("sound","Alarm") && p.alarmBuzz==alarmStore.getBoolean("buzz",true) &&
        p.ringUntilDismissed==alarmStore.getBoolean("ring",false) && p.snoozeLimit==alarmStore.getInt("limit",3)){
        if(restart)scheduleAlarm()
        return
    }
    alarmStore.edit().putString("time",time).putString("days",p.alarmDays).putStringSet("plan",plan)
        .putStringSet("exclude",p.excludedDates).putString("sound",p.alarmSound).putBoolean("buzz",p.alarmBuzz)
        .putBoolean("ring",p.ringUntilDismissed).putInt("limit",p.snoozeLimit).putInt("count",0)
        .putInt("snooze",p.snooze).remove("later").apply()
    alarms.cancel(actionIntent(RING))
    notices.cancel(NOTICE)
    scheduleAlarm()
}

class WorkoutAlarm:BroadcastReceiver(){
    override fun onReceive(context:Context,intent:Intent)=with(context){
        if(intent.action !in listOf(RING,LATER,DISMISS,REMIND))restoreRestAlarm()
        if(intent.action !in listOf(RING,LATER,DISMISS))receiveReminder(intent)
        if(intent.action==REMIND || alarmStore.getString("time","").isNullOrEmpty())return
        when(intent.action){
            RING->{
                if(!alarmStore.getBoolean("isLater",false))alarmStore.edit().putInt("count",0).apply()
                alarmStore.edit().remove("later").apply()
                scheduleAlarm()
                if(today() !in alarmStore.getStringSet("exclude",null).orEmpty())showAlert()
            }
            LATER->{
                notices.cancel(NOTICE)
                val count=alarmStore.getInt("count",0)
                if(count>=alarmStore.getInt("limit",3))return
                alarmStore.edit().putInt("count",count+1).putLong("later",now()+alarmStore.getInt("snooze",10)*60000L).apply()
                scheduleAlarm()
            }
            DISMISS->notices.cancel(NOTICE)
            else->scheduleAlarm()
        }
    }
}

private fun channelId(sound:String,buzz:Boolean)=if(sound=="Alarm" && buzz)CHANNEL else "${CHANNEL}_${sound}_$buzz"
private fun Context.showAlert(test:Boolean=false,sound:String=alarmStore.getString("sound","Alarm")!!,buzz:Boolean=alarmStore.getBoolean("buzz",true),
    ringing:Boolean=alarmStore.getBoolean("ring",false)){
    if(!notices.areNotificationsEnabled())return
    val id=channelId(sound,buzz)
    val channel=NotificationChannel(id,"Workouts · $sound"+if(buzz)" + vibration" else "",NotificationManager.IMPORTANCE_HIGH).apply {
        val uri=when(sound){"Silent"->null;"Notification"->Settings.System.DEFAULT_NOTIFICATION_URI;else->Settings.System.DEFAULT_ALARM_ALERT_URI}
        setSound(uri,AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
        enableVibration(buzz)
    }
    notices.createNotificationChannel(channel)
    val message=Notification.Builder(this,id).setSmallIcon(R.drawable.steps)
        .setCategory(Notification.CATEGORY_ALARM).setAutoCancel(true)
        .setContentTitle(notice(if(test)"Repform · Test alarm" else "Time to train")).setContentText(notice("Open Repform for your workout","Open app"))
        .setContentIntent(if(test)openWorkout() else reminderTarget("workoutOptions"))
        .apply {
            val timeout=alarmTimeout(test,ringing)
            if(timeout>0)setTimeoutAfter(timeout)
            if(!test){
                if(alarmStore.getInt("count",0)<alarmStore.getInt("limit",3))
                    addAction(Notification.Action.Builder(null,noticeLabel("Snooze ${alarmStore.getInt("snooze",10)} min"),actionIntent(LATER)).build())
                addAction(Notification.Action.Builder(null,noticeLabel("Dismiss"),actionIntent(DISMISS)).build())
            }
        }
        .build()
    if(Build.VERSION.SDK_INT<33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED)
        notices.notify(if(test)NOTICE+1 else NOTICE,message.apply {
            if(ringing)flags=flags or Notification.FLAG_INSISTENT
        })
}

internal fun alarmTimeout(test:Boolean,ringing:Boolean)=when{
    test->15000L
    ringing->120000L
    else->0L
}

fun Store.alarmDates():Set<String>{
    if(trackOnly)return emptySet()
    val locked=sessions.mapTo(hashSetOf()){it.i}
    return plan.indices.filter {it !in locked && it !in retired && it!=active?.i}.mapTo(hashSetOf()){plan[it].date}
}

fun MainActivity.alarmEditor()=open("Workout alarm"){
    Link("Named alarms & reminders","Timer"){reminderList()}
    app.revision
    val p=s.prefs
    var time by remember {mutableStateOf(p.alarm.ifBlank {"07:00"})}
    var days by remember {mutableStateOf(p.alarmDays.ifEmpty {EVERY})}
    var follow by remember {mutableStateOf(p.followPlan)}
    var snooze by remember {mutableStateOf(p.snooze.toString())}
    var limit by remember {mutableStateOf(p.snoozeLimit.toString())}
    var sound by remember {mutableStateOf(p.alarmSound)}
    var ringing by remember {mutableStateOf(p.ringUntilDismissed)}
    var buzz by remember {mutableStateOf(p.alarmBuzz)}
    var excluded by remember {mutableStateOf(p.excludedDates.filter {it>=today()}.toSet())}
    var holiday by remember {mutableStateOf(today())}
    val accent=LocalPalette.current.accent
    Flex {
        Txt(clockText(time),34,true,accent)
        Chip("Change time"){
            val at=LocalTime.parse(time)
            TimePickerDialog(this@alarmEditor,{_,h,m->time=h.pad()+":"+m.pad()},at.hour,at.minute,android.text.format.DateFormat.is24HourFormat(this@alarmEditor)).show()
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
    val next=if(follow)nextScheduledAlarm(time,s.alarmDates()-excluded,ZonedDateTime.now())
        else if(days.isEmpty())null else nextAlarm(time,days,ZonedDateTime.now(),excluded)
    val local=next?.let {java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault())}
    Note(if(local==null)"No upcoming alarm" else "Next · "+local.toLocalDate().toString().date()+" · "+clockText(local.toLocalTime().toString().take(5))+
        " · "+(s.plan.firstOrNull {it.date==local.toLocalDate().toString()}?.label?:"No routine")+
        if(precise())" · Exact" else " · Approximate")
    if(local!=null)Link("Skip next reminder"){excluded=excluded+local.toLocalDate().toString()}
    DateBox(holiday,"Holiday or break",min=today()){holiday=it}
    Flex {
        Link("Skip date"){excluded=excluded+holiday}
        Link("Pause seven days"){excluded=excluded+(0..6).map {holiday.add(it)}}
    }
    if(excluded.isNotEmpty()){
        Note("Skipped · "+excluded.sorted().joinToString {it.date("d MMM yyyy")})
        Flex {
            Link("Restore selected date"){excluded=excluded-holiday}
            Link("Clear exceptions"){excluded=emptySet()}
        }
    }
    Choice("Sound",sound,listOf("Alarm","Notification","Silent")){sound=it}
    Tick("Repeat until dismissed · up to 2 minutes",ringing){ringing=it}
    if(ringing)Note("Android can silence repeats when you open notifications. The test stops after 15 seconds.")
    Tick("Vibrate",buzz){buzz=it}
    Input("Snooze (1–60 minutes)",snooze,true,next=true,issue=snooze.whole(1,60)){snooze=it}
    Input("Snooze limit (0–10)",limit,true,issue=limit.whole(0,10)){limit=it}
    if(Build.VERSION.SDK_INT>=31 && !precise()){
        Note("Android may delay this alarm. Allow exact alarms for precise timing.")
        Link("Alarms & reminders","Settings"){
            runCatching {startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:$packageName")))}
                .onFailure {msg("Open Alarms & reminders in Android Settings")}
        }
    }
    if(!notices.areNotificationsEnabled() || notices.getNotificationChannel(channelId(sound,buzz))?.importance==NotificationManager.IMPORTANCE_NONE){
        Link("Notifications are off · Settings","Settings"){
            runCatching {startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,packageName))}
                .onFailure {msg("Open notification settings for Repform")}
        }
    }else Link("Test sound and vibration","Volume2"){showAlert(true,sound,buzz,ringing)}
    Note("Save to apply changes. Android notification settings control the final sound and vibration.")
    if(!follow && days.isEmpty())Note("Choose a weekday or follow your workout schedule.")
    Wide("Save alarm","Check",enabled=(days.isNotEmpty() || follow) && snooze.toIntOrNull() in 1..60 && limit.toIntOrNull() in 0..10){
        p.ringUntilDismissed=ringing;p.alarmSound=sound;p.alarmBuzz=buzz;p.snoozeLimit=limit.toInt();p.excludedDates=excluded
        p.alarm=time;p.alarmDays=days.ifEmpty {EVERY};p.followPlan=follow;p.snooze=snooze.toInt()
        save();back()
        if(Build.VERSION.SDK_INT>=33 && !notices.areNotificationsEnabled())alarmPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    if(p.alarm.isNotBlank())Wide("Turn off alarm",primary=false){
        p.alarm="";p.alarmDays="";save();back()
    }
}
