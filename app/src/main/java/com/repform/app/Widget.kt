package com.repform.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.AtomicFile
import android.widget.RemoteViews
import java.io.File

data class Snapshot(val workout:String,val steps:Int,val water:Int)
fun Store.snapshot(walks:List<Walk>,date:String=today()):Snapshot {
    val day=days[date]?:Day()
    val recorded=day.cardio.map {it.walkId}.toSet()
    val extra=walks.distinctBy {it.id}.filter {
        val segment=if(it.date==date)it.id else java.time.LocalDate.parse(date).atStartOfDay(
            it.zoneId?.let {id->java.time.ZoneId.of(id)}?:java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        segment !in recorded
    }.sumOf {it.stepsOn(date)}
    val i=current()
    val p=plan[i]
    val workout=when {
        !startConfirmed->"Set up Repform"
        active!=null->"Resume "+active!!.label(this).substringBefore(" · Day")
        trackOnly->"Start an empty workout"
        done(i)!=null || i in retired->"Cycle complete"
        else->p.label+" · "+if(p.date==date)"Today" else p.date.date("EEE d MMM")
    }
    return Snapshot(workout,day.steps()+extra,day.water)
}

private const val PREFIX="com.repform.app.widget."
fun MainActivity.widgetAction(intent:Intent){
    val target=intent.action?.takeIf {it.startsWith(PREFIX)}?.removePrefix(PREFIX)?:return
    intent.action=null
    if(!s.startConfirmed)return
    if(modals.isNotEmpty()){msg("Finish the open screen before using a shortcut.");return}
    if(page!=5)go(0)
    when(target){
        "water","cardio","weight"->log(target)
        "food"->go(3)
        "weekly"->weeklyReview()
        "photos"->go(2,2)
        "train","shift","restday","workoutOptions"->{
            val due=s.plan.indices.firstOrNull {s.pending(it) && s.plan[it].date==today()}
            fun begin(){
                if(s.active!=null)resumeWorkout() else if(s.trackOnly)freeWorkout() else start(due?:s.current())
            }
            if(target=="train")begin()
            else if(target=="shift" && !s.trackOnly)schedule(due?:s.current())
            else open("Today’s workout"){
                Wide("Start or resume"){back();begin()}
                if(!s.trackOnly)Link("Reschedule"){back();schedule(due?:s.current())}
                if(due!=null)Link("Mark today as rest · skip "+s.plan[due].label){
                    s.retired.add(due);save();go(0)
                }else Note("No unstarted workout scheduled today.")
            }
        }
        "workout"->if(s.active!=null)resumeWorkout() else if(s.trackOnly)freeWorkout() else start(s.current())
    }
}

class WorkoutWidget:AppWidgetProvider(){
    override fun onUpdate(context:Context,manager:AppWidgetManager,ids:IntArray){
        val pending=goAsync()
        writer.execute {
            try { context.refreshWidget() } finally { pending.finish() }
        }
    }
}

// Run on the same serial executor as AtomicFile writes. No second health
// database is needed and a newly placed widget works without an open activity.
fun Context.refreshWidget(saved:Snapshot?=null){
    val manager=AppWidgetManager.getInstance(this)?:return
    val ids=manager.getAppWidgetIds(ComponentName(this,WorkoutWidget::class.java))
    if(ids.isEmpty())return
    val state=saved?:runCatching {
        val data=AtomicFile(File(filesDir,"repform.json"))
        val store=if(data.baseFile.exists())gson.fromJson(String(data.readFully()),Store::class.java) else Store()
        store.snapshot(widgetWalks())
    }.getOrNull()?:return
    val views=RemoteViews(packageName,R.layout.workout_widget)
    fun row(id:Int,label:String,target:String){
        views.setTextViewText(id,label)
        val intent=Intent(this,MainActivity::class.java).setAction(PREFIX+target)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        views.setOnClickPendingIntent(id,PendingIntent.getActivity(this,id,intent,PendingIntent.FLAG_IMMUTABLE))
    }
    row(R.id.workout,state.workout,"workout")
    row(R.id.step_count,"${state.steps} steps","cardio")
    row(R.id.water,"${state.water} ml  +","water")
    manager.updateAppWidget(ids,views)
}

fun Context.widgetWalks()=getSharedPreferences("walk",Context.MODE_PRIVATE).all
    .filterKeys {it=="active" || it.startsWith("done.")}.values.map {gson.fromJson(it as String,Walk::class.java)}
