package com.repform.app

import android.net.Uri
import androidx.compose.runtime.*
import com.google.android.gms.wearable.Wearable
import org.json.JSONObject

internal data class WristEntry(val key:String,val at:Long,val move:String?,val kg:Double,val value:Int,val duration:Long){
    val date get()=walkDate(at,java.time.ZoneId.systemDefault()).toString()
    fun summary()=if(move==null)"$value watch steps · "+clock((duration/1000).toInt())
        else exercises.getValue(move).let {e->e.name+" · "+e.loadLabel(kg)+" · $value "+if(e.sec)"sec" else "reps"}
}
internal fun wristEntry(key:String,text:String):WristEntry{
    require(Regex("[a-f0-9]{8}(-[a-f0-9]{4}){3}-[a-f0-9]{12}").matches(key))
    val obj=JSONObject(text)
    val at=obj.getLong("at")
    require(at in 946684800000L..now())
    if(obj.has("exercise")){
        val e=exercises.getValue(obj.getString("exercise"))
        val kg=obj.getDouble("kg")
        val value=obj.getInt("value")
        require(kg in 0.0..100.0 && (kg==0.0 || e.gear>0) && value in 1..e.maxValue)
        return WristEntry(key,at,e.id,kg,value,0)
    }
    val ms=obj.getLong("ms")
    val steps=obj.getInt("steps")
    require(steps>=0 && ms in 1L..(now()-at+1000))
    return WristEntry(key,at,null,0.0,steps,ms)
}

internal fun Store.acceptWrist(x:WristEntry){
    if(x.key in watchReceipts)return
    if(x.move==null){
        day(x.date).cardio.add(Cardio("Walk",(x.duration/60000).toInt(),x.value,activeMs=x.duration,note="Wear OS · "+stampTime(x.at)))
    }else{
        val e=exercises.getValue(x.move)
        val item=Item(e.id,0,1,e.lo,e.hi,x.kg,x.value,"Wear OS",at=x.at)
        quickLogs+=Session(-1,mutableListOf(item),log=mutableListOf(item.copy()),start=x.at,date=x.date)
    }
    watchReceipts+=x.key
}

internal fun MainActivity.watchInbox()=open("Wear OS"){
    Note("Install the companion APK on a paired Wear OS watch. Logged sets and wrist walks queue through Google Play services. Review after reconnecting. Quick sets and walks stay separate from the active workout. Avoid recording the same walk twice.")
    var rows by remember {mutableStateOf<List<Pair<Uri,WristEntry>>>(emptyList())}
    var busy by remember {mutableStateOf(false)}
    var status by remember {mutableStateOf("")}
    val client=remember {Wearable.getDataClient(this)}
    fun refresh(){
        busy=true
        client.dataItems.addOnSuccessListener {buffer->
            try{
                val data=mutableListOf<Pair<Uri,WristEntry>>()
                var invalid=0
                for(item in buffer){
                    val path=item.uri.path?:continue
                    if(!path.startsWith("/repform/v1/"))continue
                    val id=path.removePrefix("/repform/v1/")
                    if(id in s.watchReceipts){
                        if(!failedWrite && !saving)client.deleteDataItems(item.uri)
                        continue
                    }
                    val row=runCatching {wristEntry(id,requireNotNull(item.data).decodeToString())}.getOrNull()
                    if(row==null)invalid++ else data.add(item.uri to row)
                }
                rows=data.sortedBy {it.second.at}
                status="${rows.size} pending · $invalid unavailable"
            }finally{buffer.release();busy=false}
        }.addOnFailureListener {busy=false;status="Check watch pairing and Google Play services. Then retry."}
    }
    Wide("Check for watch logs",enabled=!busy && !app.saving){refresh()}
    if(status.isNotEmpty())Note(status)
    for((uri,x) in rows.filterNot {it.second.key in s.watchReceipts}){
        Note(x.date+" · "+stampTime(x.at)+" · "+x.summary())
        if(x.move==null && (s.days[x.date]?.steps()?:0)>0)Note("Existing steps on this day. Check for overlap before importing.")
        fun resolve(keep:Boolean){
            if(keep)s.acceptWrist(x) else s.watchReceipts.add(x.key)
            rows=rows.filterNot {it.first==uri}
            status="Pending · ${rows.size}"
            save {runOnUiThread {client.deleteDataItems(uri)}}
        }
        Flex{
            Link("Import"){resolve(true)}
            Link("Skip"){open("Skip this watch record?"){
                Note(x.summary())
                Wide("Remove from queue"){resolve(false);back()}
            }}
        }
    }
}
