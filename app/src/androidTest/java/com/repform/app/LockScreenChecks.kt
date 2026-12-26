package com.repform.app

import android.app.*
import android.os.*

// Invoke only on a disposable emulator. Uses platform instrumentation directly.
class LockScreenChecks:Instrumentation(){
    private var scenario="rest"
    override fun onCreate(arguments:Bundle?){
        scenario=arguments?.getString("scenario")?:"rest"
        super.onCreate(arguments)
        if(arguments?.getString("disposable")=="yes")start()
        else finish(Activity.RESULT_CANCELED,Bundle().apply {putString("stream","Disposable emulator required")})
    }

    override fun onStart(){
        val result=runCatching {
            when(scenario){
                "rest"->checkRest()
                "walk"->seedWalk()
                else->error("Unknown scenario")
            }
        }
        finish(if(result.isSuccess)Activity.RESULT_OK else Activity.RESULT_CANCELED,Bundle().apply {
            putString("stream",result.exceptionOrNull()?.stackTraceToString()?:"$scenario passed")
        })
    }

    // Exit before launching the app to exercise a real cold restore without
    // needing a physical sensor. The fixture is one minute of a five-minute gap.
    private fun seedWalk(){
        val prefs=targetContext.getSharedPreferences("walk",0)
        check(!prefs.contains("active"))
        val at=System.currentTimeMillis()-300000
        val w=Walk(at,0).sample(700,false,at).sample(780,false,at+60000)
        check(prefs.edit().putString("active",gson.toJson(w)).commit())
    }

    private fun checkRest(){
        val c=targetContext
        val power=c.getSystemService(PowerManager::class.java)
        check(!power.isInteractive)
        check(Build.VERSION.SDK_INT<31 || c.getSystemService(AlarmManager::class.java).canScheduleExactAlarms())
        val prefs=c.getSharedPreferences("rest_alert",0)
        check(prefs.getLong("at",0)<=System.currentTimeMillis())
        val manager=c.getSystemService(NotificationManager::class.java)
        fun notice(id:Int)=manager.activeNotifications.firstOrNull {it.id==id}?.notification
        fun waitFor(ms:Long=5000,check:()->Boolean){
            val limit=SystemClock.elapsedRealtime()+ms
            while(!check()){
                check(SystemClock.elapsedRealtime()<limit){"Timed out waiting for rest action"}
                SystemClock.sleep(100)
            }
        }
        fun schedule():Long{
            val at=System.currentTimeMillis()+90000
            prefs.edit().putLong("at",at).putLong("origin",at).putBoolean("protected",true).apply()
            runOnMainSync {c.restoreRestAlarm()}
            waitFor {notice(302)?.`when`==at}
            return at
        }
        val original=schedule()
        val buttons=requireNotNull(notice(302)).actions
        check(buttons.size==2)
        buttons.first().actionIntent.send()
        waitFor {notice(302)?.`when`==original+15000}
        buttons.last().actionIntent.send()
        SystemClock.sleep(250)
        check(!prefs.contains("skipTap"))
        val skip=requireNotNull(notice(302)).actions.last().actionIntent
        skip.send()
        waitFor {prefs.contains("skipTap")}
        check(prefs.getLong("at",0)==original+15000)
        skip.send()
        waitFor {notice(302)==null && prefs.getLong("at",-1)==0L}
        val next=schedule()
        waitFor(105000){notice(303)!=null && notice(302)==null}
        check(prefs.getLong("delivered",-1)==next)
        check(System.currentTimeMillis()>=next && !power.isInteractive)
    }
}
