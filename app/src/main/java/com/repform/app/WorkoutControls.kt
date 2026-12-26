package com.repform.app

import android.app.*
import android.content.*
import android.os.SystemClock
import java.lang.ref.WeakReference

internal fun Session.nextOther()=(1 until items.size).map {(pos+it)%items.size}
    .firstOrNull {sets(items[it]).size<items[it].sets}

internal fun confirmedControl(expected:String?,action:String,elapsed:Long)=
    expected==action && elapsed in 0L..10000L

class WorkoutControls:BroadcastReceiver(){
    companion object {
        private var owner=WeakReference<MainActivity>(null)
        private var generation=0L
        private var pending:String?=null
        private var since=0L
        private const val ID=304
        fun clear(c:MainActivity){
            if(owner.get()===c){owner.clear();c.getSystemService(NotificationManager::class.java).cancel(ID)}
        }
        fun show(c:MainActivity,confirm:String?=null){
            val manager=c.getSystemService(NotificationManager::class.java)
            owner=WeakReference(c)
            pending=confirm
            since=SystemClock.elapsedRealtime()
            val version=++generation
            val a=c.s.active
            if(a==null || c.shielded("lock") || !c.s.prefs.workoutControls || !manager.areNotificationsEnabled()){
                manager.cancel(ID);return
            }
            val channel="training_actions"
            manager.createNotificationChannel(NotificationChannel(channel,"Workout controls",NotificationManager.IMPORTANCE_LOW))
            val open=PendingIntent.getActivity(c,ID,Intent(c,MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE)
            val n=Notification.Builder(c,channel).setSmallIcon(R.drawable.steps).setContentIntent(open)
                .setContentTitle(c.notice(if(confirm!=null)"Confirm $confirm?" else if(a.paused>0)"Workout paused" else "Repform workout"))
                .setContentText(c.noticeLabel(if(confirm!=null)"Tap again within 10 seconds" else "Tap an action twice to confirm"))
                .setVisibility(if(c.privateNotices())Notification.VISIBILITY_PRIVATE else Notification.VISIBILITY_PUBLIC).setOngoing(true).setOnlyAlertOnce(true)
            fun button(action:String,label:String=action){
                val intent=Intent(c,WorkoutControls::class.java).setAction(action)
                    .setData(android.net.Uri.parse("repform:control/$version")).putExtra("version",version)
                n.addAction(Notification.Action.Builder(null,c.noticeLabel(label),PendingIntent.getBroadcast(c,ID,intent,PendingIntent.FLAG_IMMUTABLE)).build())
            }
            if(confirm!=null){
                button(confirm,"Confirm");button("Cancel")
                c.window.decorView.postDelayed({if(generation==version && owner.get()===c)show(c)},10001)
            }else{
                button(if(a.paused>0)"Resume" else "Pause")
                if(c.s.timer?.kind=="Rest")button("Skip rest")
                else if(a.nextOther()!=null)button("Next")
                if(a.log.isNotEmpty())button("Undo")
            }
            manager.notify(ID,n.build())
        }
    }
    override fun onReceive(context:Context,intent:Intent){
        val c=owner.get()
        if(c==null){context.getSystemService(NotificationManager::class.java).cancel(ID);return}
        if(intent.getLongExtra("version",-1)!=generation || !c.s.prefs.workoutControls)return
        if(c.alignWorkoutClock()){c.save();return}
        val a=c.s.active?:return
        val action=intent.action?:return
        if(action=="Cancel"){show(c);return}
        if(c.modals.isNotEmpty() || a.longGap(now())){c.msg("Open Repform to review your workout first");show(c);return}
        if(!confirmedControl(pending,action,SystemClock.elapsedRealtime()-since)){show(c,action);return}
        show(c)
        when(action){
            "Pause"->if(a.paused==0L)c.pause()
            "Resume"->if(a.paused>0)c.resumeWorkout()
            "Next"->a.nextOther()?.let {c.jump(a,it)}
            "Skip rest"->if(c.s.timer?.kind=="Rest"){c.s.timer=null;a.resumeClock=false;c.save()}
            "Undo"->if(a.log.isNotEmpty())c.undo()
        }
    }
}
