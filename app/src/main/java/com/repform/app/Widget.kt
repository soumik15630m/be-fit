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
import androidx.compose.runtime.*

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

internal val widgetModes=listOf("Compact","Week","Live walk")
data class WidgetView(val title:String,val workout:String,val walk:String,val water:String,val active:Boolean)
internal fun Store.widgetView(walks:List<Walk>,current:Walk?,date:String=today()):WidgetView{
    val walk=current?:timedWalk
    if(widgetPrivate || prefs.quiet || !startConfirmed)return WidgetView("Repform","Workout","Walking","Water +",walk!=null)
    val totals=snapshot(walks,date)
    val title=when(widgetMode){
        "Week"->{
            val start=date.weekOf(weekStart)
            (0..6).joinToString(" "){n->
                val d=start.add(n)
                val mark=when{
                    sessions.any {it.date==d}->"✓"
                    plan.indices.any {plan[it].date==d && pending(it) && !trackOnly}->plan.first {it.date==d}.label.take(1)
                    else->"–"
                }
                d.date("EEE").take(1)+mark
            }
        }
        "Live walk"->walk?.let { (if(it.paused>0)"Paused " else "Walk ")+clock((it.activeMs()/1000).toInt())+
            if(it.timerOnly)"" else " · ${it.steps} steps" }?:"No active walk"
        else->"Repform"
    }
    return WidgetView(title,totals.workout,if(walk!=null)"View walk" else "Walk · ${totals.steps} steps",
        "${totals.water} + $widgetMl ml",walk!=null)
}
internal fun MainActivity.widgetSettings()=open("Home screen widget"){
    var mode by remember {mutableStateOf(s.widgetMode)}
    var hidden by remember {mutableStateOf(s.widgetPrivate)}
    var ml by remember {mutableStateOf(s.widgetMl.toString())}
    Choice("Layout",mode,widgetModes){mode=it}
    Note("Add Repform from the launcher widgets menu. Week shows each weekday with the planned workout initial or a check for completion. Live walk refreshes on step updates.")
    Input("Water serving · ml",ml,true,issue=ml.whole(1,5000)){ml=it}
    Tick("Hide widget details",hidden){hidden=it}
    Note("Quiet mode also hides totals and workout names. Tap water to log once and see Undo.")
    Wide("Save widget",enabled=ml.toIntOrNull() in 1..5000){
        s.widgetMode=mode;s.widgetMl=ml.toInt();s.widgetPrivate=hidden;save();back()
    }
}

private const val PREFIX="com.repform.app.widget."
fun MainActivity.widgetAction(intent:Intent){
    if(appLocked)return
    val target=intent.action?.takeIf {it.startsWith(PREFIX)}?.removePrefix(PREFIX)?:return
    intent.action=null
    if(!s.startConfirmed)return
    if(modals.isNotEmpty()){msg("Finish the open screen before using a shortcut.");return}
    if(page!=5)go(0)
    if(target.startsWith("scheduled/")){target.substringAfter("/").toIntOrNull()?.let {sessionPreview(it)};return}
    when(target){
        "serve","walkNow"->{
            if(intent.component?.className!=packageName+".WidgetAction")return
            if(target=="walkNow"){
                if(s.timedWalk!=null || WalkService.current!=null)log("cardio")
                else if(stepSensor()==null)timerWalk() else track()
            }else{
                val d=s.day()
                val drink=Drink(s.widgetMl,clockNow(),"Water")
                if(!d.replaceDrink(-1,drink)){msg("Check daily total");return}
                save()
                open("Added ${drink.ml} ml"){
                    Wide("Undo water","Undo2"){
                        val i=d.drinks.indexOfFirst {it===drink}
                        if(i>=0 && d.replaceDrink(i,null))save()
                        back()
                    }
                    Wide("Done",primary=false){back()}
                }
            }
        }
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
fun Context.refreshWidget(saved:WidgetView?=null){
    val manager=AppWidgetManager.getInstance(this)?:return
    val ids=manager.getAppWidgetIds(ComponentName(this,WorkoutWidget::class.java))
    if(ids.isEmpty())return
    val state=saved?:runCatching {
        val data=AtomicFile(File(filesDir,"repform.json"))
        val store=if(data.baseFile.exists())gson.fromJson(String(data.readFully()),Store::class.java) else Store()
        store.widgetView(widgetWalks(),WalkService.current)
    }.getOrNull()?:return
    val views=RemoteViews(packageName,R.layout.workout_widget)
    fun row(id:Int,label:String,target:String){
        views.setTextViewText(id,noticeLabel(label))
        val intent=Intent().setClassName(this,packageName+".WidgetAction").setAction(PREFIX+target)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        views.setOnClickPendingIntent(id,PendingIntent.getActivity(this,id,intent,PendingIntent.FLAG_IMMUTABLE))
    }
    views.setTextViewText(R.id.widget_title,noticeLabel(state.title)+" · "+clockNow())
    row(R.id.workout,state.workout,"workout")
    row(R.id.step_count,state.walk,if(state.active)"cardio" else "walkNow")
    row(R.id.water,state.water,"serve")
    manager.updateAppWidget(ids,views)
}

fun Context.widgetWalks()=getSharedPreferences("walk",Context.MODE_PRIVATE).all
    .filterKeys {it=="active" || it.startsWith("done.")}.values.map {gson.fromJson(it as String,Walk::class.java)}
