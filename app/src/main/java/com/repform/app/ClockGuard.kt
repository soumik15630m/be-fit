package com.repform.app

import android.os.SystemClock
import android.provider.Settings
import kotlin.math.abs

// Compare wall time to elapsedRealtime (includes deep sleep) on this boot only.
// Move the running timeline together, leaving finished records unchanged.
internal fun Store.alignWorkout(boot:Int,ticks:Long,wall:Long):Boolean{
    val offset=wall-ticks
    val delta=offset-clockOffset
    val adjust=boot>=0 && boot==clockBoot && clockOffset>0 && abs(delta)>1000L
    if(adjust || clockOffset==0L || boot!=clockBoot){
        clockOffset=offset;clockBoot=boot
    }
    active?.let {a->
        if(a.date.isBlank())a.date=walkDate(a.start,java.time.ZoneId.systemDefault()).toString()
    }
    if(!adjust)return false
    fun shift(t:Long)=if(t>0)(t+delta).coerceAtLeast(1L) else t
    active?.let {a->
        a.start=shift(a.start);a.paused=shift(a.paused);a.confirmedAt=shift(a.confirmedAt)
        a.restFrom=shift(a.restFrom);a.restUntil=shift(a.restUntil)
        a.log.forEach {it.at=shift(it.at)}
    }
    allClocks().forEach {it.start=shift(it.start)}
    return active!=null || hasClocks()
}

internal fun MainActivity.alignWorkoutClock()=s.alignWorkout(bootNumber,SystemClock.elapsedRealtime(),now())
internal fun MainActivity.readBootNumber()=Settings.Global.getInt(contentResolver,Settings.Global.BOOT_COUNT,-1)
