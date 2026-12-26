package com.repform.app

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.*
import android.view.Gravity
import android.widget.*
import com.google.android.gms.wearable.*
import org.json.*
import java.util.UUID

internal val Context.store get()=getSharedPreferences("watch",Context.MODE_PRIVATE)
internal fun Context.queue(data:JSONObject){
    val id=UUID.randomUUID().toString()
    store.edit().putString("out/$id",data.toString()).apply()
    flushPending()
}
internal fun Context.flushPending(){
    val context=applicationContext
    for((k,value) in store.all.filterKeys {it.startsWith("out/")}){
        val request=PutDataRequest.create("/repform/v1/"+k.removePrefix("out/"))
            .setData(value.toString().toByteArray()).setUrgent()
        Wearable.getDataClient(context).putDataItem(request).addOnSuccessListener {
            context.store.edit().remove(k).apply()
        }
    }
}
internal fun Context.buzz(){
    getSystemService(Vibrator::class.java).vibrate(VibrationEffect.createOneShot(400,VibrationEffect.DEFAULT_AMPLITUDE))
}
class RestCue:BroadcastReceiver(){
    override fun onReceive(context:Context,intent:Intent){context.deliverRest()}
}
internal fun Context.deliverRest(){
    val at=store.getLong("rest",0)
    if(at<=0 || SystemClock.elapsedRealtime()<at)return
    store.edit().remove("rest").apply()
    buzz()
}
class WristActivity:Activity(){
    private lateinit var column:LinearLayout
    private var refresh:()->Unit={}
    private val handler=Handler(Looper.getMainLooper())
    private val tick=object:Runnable {
        override fun run(){deliverRest();refresh();handler.postDelayed(this,500)}
    }
    private val library by lazy {JSONArray(assets.open("exercises.json").bufferedReader().use {it.readText()})}
    private fun label(s:String)=TextView(this).apply {
        text=wristText(s);textSize=16f;gravity=Gravity.CENTER;setTextColor(Color.WHITE)
        column.addView(this,-1,-2)
    }
    private fun button(s:String,f:()->Unit)=Button(this).apply {
        text=wristText(s);isAllCaps=false;setTextColor(Color.rgb(192,250,85))
        setOnClickListener {f()};column.addView(this,-1,-2)
    }
    private fun screen(title:String){
        refresh={}
        val pad=(resources.displayMetrics.widthPixels*.135).toInt()
        column=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER
            setPadding(pad,pad,pad,pad)
        }
        val scroll=ScrollView(this)
        scroll.addView(column)
        setContentView(scroll)
        label(title).setTextColor(Color.rgb(192,250,85))
    }
    override fun onCreate(state:Bundle?){super.onCreate(state);home()}
    override fun onResume(){super.onResume();handler.post(tick);flushPending()}
    override fun onPause(){handler.removeCallbacks(tick);super.onPause()}
    private fun home(){
        screen("REPFORM")
        val rest=label("")
        button("Log set"){exercises()}
        button("Walk controls"){walk()}
        val status=label("")
        button("Retry transfer"){flushPending()}
        button("Language · भाषा · ভাষা"){
            screen("Language · भाषा · ভাষা")
            wristLanguages.forEachIndexed {index,name->
                button(name){store.edit().putInt("language",index).apply();home()}
            }
            button("Cancel"){home()}
        }
        label("Open Wear OS on the phone to review queued records.")
        refresh={
            val left=store.getLong("rest",0)-SystemClock.elapsedRealtime()
            rest.text=if(left>0)wristText("Rest")+" "+(left+999)/1000+" "+wristText("sec") else wristText("Ready")
            status.text=getString(R.string.transfer,wristText("Awaiting transfer"),store.all.keys.count {it.startsWith("out/")})
        }
    }
    private fun exercises(){
        screen("Choose a movement")
        button("Home"){home()}
        for(i in 0 until library.length()){
            val row=library.getJSONArray(i)
            button(row.getString(1)){edit(row)}
        }
    }
    private fun edit(row:JSONArray){
        val id=row.getString(0)
        val timed=row.getString(8).contains('s')
        val weighted=row.getInt(7)>0
        screen(row.getString(1))
        fun adjust(key:String,unit:String,initial:Int,min:Int,max:Int,scale:Int=1,step:Int=1):()->Int{
            var v=store.getInt(key,initial).coerceIn(min,max)
            val title=label("")
            fun update(){title.text=getString(R.string.value_unit,if(scale==1)v.toString() else (v.toDouble()/scale).toString(),wristText(unit))}
            update()
            val pair=LinearLayout(this)
            column.addView(pair,-1,-2)
            for(direction in listOf(-1,1)){
                val control=Button(this)
                control.text=if(direction<0)"−" else "+"
                control.setOnClickListener {v=(v+step*direction).coerceIn(min,max);update()}
                pair.addView(control,LinearLayout.LayoutParams(0,-2,1f))
            }
            return {store.edit().putInt(key,v).apply();v}
        }
        val count=adjust("count/$id",if(timed)"sec" else "reps",row.getInt(4),1,if(timed)3600 else 300)
        val weight=if(weighted)adjust("load/$id",if(row.getInt(7)==2)"kg each" else "kg",(row.getDouble(6)*4).toInt(),0,400,4) else null
        val seconds=adjust("seconds","s rest",90,0,900,step=15)
        button("Save set"){
            queue(JSONObject().put("at",System.currentTimeMillis()).put("exercise",id)
                .put("value",count()).put("kg",(weight?.invoke()?:0)/4.0))
            val delay=seconds()
            val alarm=getSystemService(AlarmManager::class.java)
            val target=PendingIntent.getBroadcast(this,1,Intent(this,RestCue::class.java),PendingIntent.FLAG_IMMUTABLE)
            alarm.cancel(target)
            val at=SystemClock.elapsedRealtime()+delay*1000L
            store.edit().putLong("rest",if(delay>0)at else 0L).apply()
            if(delay>0)alarm.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,at,target)
            home()
        }
        button("Cancel"){home()}
    }
    private fun walk(){
        screen("Wrist walk")
        val status=label("")
        val toggle=button("Start"){
            val required=mutableListOf(Manifest.permission.ACTIVITY_RECOGNITION)
            if(Build.VERSION.SDK_INT>=33)required.add(Manifest.permission.POST_NOTIFICATIONS)
            val missing=required.filter {checkSelfPermission(it)!=PackageManager.PERMISSION_GRANTED}
            if(missing.isNotEmpty())requestPermissions(missing.toTypedArray(),5)
            else startForegroundService(Intent(this,WristWalk::class.java).setAction("toggle"))
        }
        val finish=button("Stop and save"){startService(Intent(this,WristWalk::class.java).setAction("finish"));home()}
        button("Home"){home()}
        refresh={
            val running=store.contains("start")
            val pause=store.getLong("pause",0)
            toggle.text=wristText(if(!running)"Start" else if(pause>0)"Resume" else "Pause")
            finish.isEnabled=running
            status.text=if(running)store.getInt("steps",0).toString()+" "+wristText("steps")+" · "+walkMs()/1000+" "+wristText("sec")
                else wristText("Uses the watch step counter. Grant access then tap Start.")
        }
    }
}
