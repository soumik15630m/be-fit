package com.repform.app

import android.Manifest
import android.app.*
import android.content.*
import android.os.Build
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.*

internal const val REMIND="com.repform.app.REMIND"
internal val reminderTypes=linkedMapOf("Workout" to "train","Walking" to "cardio","Water" to "water",
    "Meal" to "food","Weigh-in" to "weight","Progress photos" to "photos","Weekly review" to "weekly")

data class Reminder(val name:String,val type:String,val time:String,val days:String,val enabled:Boolean=true,
    val session:String?=null,val once:String?=null){
    fun scheduled(day:String)=enabled && session!=null && (once?.let {it==day}?:(('0'+LocalDate.parse(day).dayOfWeek.value) in days))
    fun valid()=name.isNotBlank() && name.length<=100 && type in reminderTypes && validClock(time) &&
        days.isNotEmpty() && days.length<=7 && days.all {it in '1'..'7'} && (session==null || type=="Workout") &&
        (once==null || session!=null && runCatching {LocalDate.parse(once).toString()==once}.getOrDefault(false))
}
internal fun quietAt(time:String,from:String,to:String)=when {
    from==to->false
    from<to->time>=from && time<to
    else->time>=from || time<to
}
internal fun Context.reminderTarget(action:String)=PendingIntent.getActivity(this,0,
    Intent(this,MainActivity::class.java).setAction("com.repform.app.widget.$action")
        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_IMMUTABLE)
internal fun Notification.Builder.workoutActions(context:Context)=apply {
    addAction(Notification.Action.Builder(null,context.noticeLabel("Start"),context.reminderTarget("train")).build())
    addAction(Notification.Action.Builder(null,context.noticeLabel("Reschedule"),context.reminderTarget("shift")).build())
    addAction(Notification.Action.Builder(null,context.noticeLabel("Rest day"),context.reminderTarget("restday")).build())
}

private val Context.reminderData get()=getSharedPreferences("reminders",Context.MODE_PRIVATE)
private fun Context.operation(index:Int)=PendingIntent.getBroadcast(this,index,
    Intent(this,WorkoutAlarm::class.java).setAction(REMIND).putExtra("index",index),
    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
private fun Context.scheduleOne(i:Int,r:Reminder){
    val manager=getSystemService(AlarmManager::class.java)
    val op=operation(i)
    if(!r.enabled || quietAt(r.time,reminderData.getString("from","")!!,reminderData.getString("to","")!!)){
        manager.cancel(op);return
    }
    val excluded=if(r.type=="Workout")reminderData.getStringSet("exclude",null).orEmpty() else emptySet()
    val stamp=if(r.once==null)nextAlarm(r.time,r.days,ZonedDateTime.now(),excluded)
        else nextScheduledAlarm(r.time,setOf(r.once)-excluded,ZonedDateTime.now())?:run {
            manager.cancel(op);reminderData.edit().remove("at$i").apply();return
        }
    reminderData.edit().putLong("at$i",stamp).apply()
    if(r.type=="Workout" && (Build.VERSION.SDK_INT<31 || manager.canScheduleExactAlarms())){
        try {
            manager.setAlarmClock(AlarmManager.AlarmClockInfo(stamp,reminderTarget(if(r.session==null)"train" else "scheduled/$i")),op)
            return
        }catch(_:SecurityException){ /* Permission revoked. */ }
    }
    manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,stamp,op)
}
internal fun MainActivity.syncReminders(restart:Boolean){
    val json=gson.toJson(s.reminders)
    val prefs=reminderData
    val changed=prefs.getString("items","")!=json || prefs.getString("from","")!=s.quietFrom ||
        prefs.getString("to","")!=s.quietTo || prefs.getStringSet("exclude",null).orEmpty()!=s.prefs.excludedDates
    if(!changed && !restart)return
    if(changed)repeat(prefs.getInt("count",0)){i->
        getSystemService(AlarmManager::class.java).cancel(operation(i))
        getSystemService(NotificationManager::class.java).cancel("reminder",i)
    }
    prefs.edit().putString("items",json).putString("from",s.quietFrom).putString("to",s.quietTo)
        .putStringSet("exclude",s.prefs.excludedDates).putInt("count",s.reminders.size).apply()
    s.reminders.forEachIndexed {i,r->scheduleOne(i,r)}
}
internal fun Context.receiveReminder(intent:Intent){
    val entries=gson.fromJson(reminderData.getString("items","[]"),Array<Reminder>::class.java)
    if(intent.action!=REMIND){entries.forEachIndexed {i,r->scheduleOne(i,r)};return}
    val i=intent.getIntExtra("index",-1)
    val r=entries.getOrNull(i)?:return
    if(r.once!=null && r.once!=today())return
    if(!r.enabled || reminderData.getLong("at$i",Long.MAX_VALUE)>now())return
    scheduleOne(i,r)
    val time=clockNow()
    if(quietAt(time,reminderData.getString("from","")!!,reminderData.getString("to","")!!))return
    if(r.type=="Workout" && today() in reminderData.getStringSet("exclude",null).orEmpty())return
    val manager=getSystemService(NotificationManager::class.java)
    if(!manager.areNotificationsEnabled())return
    val workout=r.type=="Workout"
    val channel=if(workout)"named_workouts" else "daily_reminders"
    manager.createNotificationChannel(NotificationChannel(channel,if(workout)"Named workouts" else "Daily reminders",
        if(workout)NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_DEFAULT))
    val message=Notification.Builder(this,channel).setSmallIcon(R.drawable.steps).setAutoCancel(true)
        .setVisibility(Notification.VISIBILITY_PRIVATE).setContentTitle(notice(r.name)).setContentText(notice(r.type,"Open app"))
        .setContentIntent(reminderTarget(if(r.session==null)reminderTypes.getValue(r.type) else "scheduled/$i"))
    if(workout && r.session==null)message.workoutActions(this)
    if(Build.VERSION.SDK_INT<33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED)
        manager.notify("reminder",i,message.build())
}

internal fun MainActivity.reminderList()=open("Named alarms & reminders"){
    val state=app.s
    state.reminders.forEachIndexed {i,r->
        Entry("Timer",r.name,r.type+" · "+clockText(r.time)+" · "+if(r.enabled)r.once?:r.days.map {weekLabels[it-'1']}.joinToString() else "Off","Pencil"){editReminder(i)}
    }
    Link("Add reminder","Plus"){editReminder(-1)}
    var from by remember {mutableStateOf(state.quietFrom)}
    var to by remember {mutableStateOf(state.quietTo)}
    Note("Quiet hours apply to these reminders only. Matching times turn quiet hours off. Reminders inside quiet hours are skipped. Android may delay non-workout reminders.")
    TimeEntry("Quiet from",from){from=it}
    TimeEntry("Until",to){to=it}
    Wide("Save quiet hours",enabled=validClock(from) && validClock(to)){
        state.quietFrom=from;state.quietTo=to;save();back()
    }
    if(!getSystemService(NotificationManager::class.java).areNotificationsEnabled())
        Link("Notifications blocked · settings"){systemSettings()}
}
internal fun Store.extraSessions(date:String)=reminders.withIndex().filter {it.value.scheduled(date)}.sortedBy {it.value.time}
internal fun MainActivity.sessionPreview(i:Int){
    val r=s.reminders.getOrNull(i)?:return
    val program=r.session?:return
    val moves=if(program in types)s.routine(types.indexOf(program)) else s.savedRoutines[program.removePrefix("My · ")]?:return
    open(r.name+" · "+clockText(r.time)){
        Note("Extra session · $program. Your regular program stays in place.")
        val skip=remember {mutableStateListOf<Int>()}
        moves.forEachIndexed {n,m->
            if(m.optional)Tick(m.exercise.name,n !in skip){if(it)skip.remove(n) else skip.add(n)}
            else Detail(m.exercise.name,"${m.sets} × ${m.lo}–${m.hi}")
        }
        val chosen=moves.mapIndexedNotNull {n,m->if(n in skip)null else m.copy(pair=m.pair && n+1 !in skip)}
        Wide("Start session","Play",enabled=validRoutine(chosen)){freeWorkout(r.name,chosen)}
        Link("Edit schedule"){editReminder(i)}
    }
}
internal fun MainActivity.editReminder(i:Int,date:String?=null):Unit=open("Reminder"){
    val old=s.reminders.getOrNull(i)
    var name by remember {mutableStateOf(old?.name.orEmpty())}
    var type by remember {mutableStateOf(old?.type?:"Workout")}
    var enabled by remember {mutableStateOf(old?.enabled?:true)}
    var time by remember {mutableStateOf(old?.time?:"07:00")}
    var days by remember {mutableStateOf(old?.days?:"12345")}
    val plain="Regular workout"
    var program by remember {mutableStateOf(old?.session?:if(date!=null)types.first() else plain)}
    var single by remember {mutableStateOf(old?.once!=null || date!=null)}
    var exact by remember {mutableStateOf(old?.once?:date?:today())}
    Tick("Enabled",enabled){enabled=it}
    Choice("For",type,reminderTypes.keys.toList()){type=it}
    if(type=="Workout")Choice("Start from reminder",program,(listOf(plain)+types+s.visibleNames().map {"My · $it"}+program).distinct()){program=it}
    val session=program.takeIf {type=="Workout" && it!=plain}
    if(session!=null){
        Note("Starts an extra session independent of the regular plan. Add another reminder for a second session.")
        Tick("One date only",single){single=it}
    }
    Input("Name",name,hint=session?:type,next=true){name=it}
    TimeEntry("Time",time){time=it}
    if(session!=null && single)DateBox(exact,"Workout date"){exact=it}
    else Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){
        weekLabels.forEachIndexed {j,label->
            val day='1'+j
            Chip(label,day in days){days=if(day in days)days.replace(day.toString(),"") else (days+day).toList().sorted().joinToString("")}
        }
    }
    if(days.isEmpty() && !(single && session!=null))Note("Select a weekday.")
    if(quietAt(time,s.quietFrom,s.quietTo))Note("This time is inside quiet hours.")
    val once=exact.takeIf {session!=null && single}
    val entry=Reminder(name.trim().ifEmpty {session?.removePrefix("My · ")?:type},type,time,if(once!=null)"1234567" else days,enabled,session,once)
    if(once!=null && (once<today() || once==today() && time<=clockNow()))Note("Past times do not send reminders.")
    Wide("Save reminder",enabled=entry.valid()){
        if(i<0)s.reminders.add(entry) else s.reminders[i]=entry
        save();back()
        if(enabled && Build.VERSION.SDK_INT>=33 && !getSystemService(NotificationManager::class.java).areNotificationsEnabled())
            alarmPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    if(i>=0)Link("Remove reminder"){s.reminders.removeAt(i);save();back();undoRemoval("Reminder"){s.reminders.add(i,requireNotNull(old))}}
}
