package com.repform.app

import android.os.SystemClock
import androidx.compose.runtime.*
import kotlinx.coroutines.*

internal data class PartnerSet(val day:String,val exercise:String,val kg:Double,val reps:Int,val seconds:Boolean){
    fun line()="$day · $exercise · ${kg.fmt()} kg × $reps "+if(seconds)"sec" else "reps"
}
internal class Turns {
    var turn by mutableIntStateOf(0)
    val sets=listOf(mutableStateListOf<PartnerSet>(),mutableStateListOf<PartnerSet>())
    val ends=mutableStateListOf(0L,0L)
    private val order=mutableListOf<Pair<Int,Long>>()
    fun add(x:PartnerSet,rest:Int,time:Long){
        order.add(turn to ends[turn])
        sets[turn].add(x)
        ends[turn]=time+rest*1000L
        turn=1-turn
    }
    fun undo(){
        val (side,deadline)=order.removeLastOrNull()?:return
        sets[side].removeAt(sets[side].lastIndex)
        turn=side;ends[side]=deadline
    }
}
private fun decryptSets(text:String?,key:String):List<PartnerSet>{
    if(text==null)return emptyList()
    val list=gson.fromJson(unlock(text,key),Array<PartnerSet>::class.java).toList()
    require(list.all {it.exercise.length<=100 && it.reps in 1..3600 && it.kg in 0.0..100.0 && java.time.LocalDate.parse(it.day).toString()==it.day})
    return list
}

internal fun MainActivity.partners()=open("Partner training"){
    Note("A and B take turns on a shared screen. Each gets a separate password-protected history outside solo logs. Current sets and weights are visible to both. Save both histories before leaving this screen. Forgotten passwords cannot be recovered.")
    var first by remember {mutableStateOf("")}
    var second by remember {mutableStateOf("")}
    var busy by remember {mutableStateOf(false)}
    val turns=remember {Turns()}
    val names=listOf("A","B")
    var active by remember {mutableStateOf(false)}
    if(!active)for(i in names.indices){
        val name=names[i]
        val existing=app.s.partnerBooks[name]
        val key=if(i==0)first else second
        if(existing!=null)Link("Unlock private history · $name"){partnerHistory(name,existing)}
        Input("Partner $name · "+if(existing==null)"new password (12+ characters)" else "password",key,password=true){
            if(i==0)first=it else second=it
        }
        if(existing==null){
            var confirm by remember {mutableStateOf("")}
            Input("Repeat $name password",confirm,password=true){confirm=it}
            if(key.isNotEmpty() && confirm!=key){Note("Passwords must match");return@open}
        }
    }
    if(first.length<12 || second.length<12 || first==second){
        Note("Each partner needs a different password of 12–100 characters.")
        return@open
    }
    val scope=rememberCoroutineScope()
    if(!active){
        Wide(if(busy)"Checking…" else "Start alternating sets",enabled=!busy){
            val keys=listOf(first,second)
            val data=s.partnerBooks.toMap()
            busy=true
            scope.launch {
                val valid=withContext(Dispatchers.Default){runCatching {
                    for(i in names.indices)decryptSets(data[names[i]],keys[i])
                }.isSuccess}
                busy=false
                if(valid && keys==listOf(first,second))active=true else msg("Check both passwords")
            }
        }
        return@open
    }
    var time by remember {mutableLongStateOf(SystemClock.elapsedRealtime())}
    LaunchedEffect(Unit){
        while(isActive){
            delay(300)
            val next=SystemClock.elapsedRealtime()
            for(i in names.indices)if(turns.ends[i] in time+1..next && RestAlerts.foreground)feedback("Partner ${names[i]} ready")
            time=next
        }
    }
    for(i in names.indices)Detail("Partner ${names[i]} · ${turns.sets[i].size} sets",if(turns.ends[i]<=time)"Ready" else clock(((turns.ends[i]-time+999)/1000).toInt()))
    val side=turns.turn
    val moves=remember {exercises.values.sortedBy {it.name}.associateBy {it.name+" · "+it.id}}
    var selected by remember {mutableStateOf(moves.keys.first())}
    Choice("Shared exercise",selected,moves.keys.toList()){selected=it}
    val e=moves.getValue(selected)
    val rest=remember {mutableStateListOf("90","90")}
    key(side,e.id,turns.sets[side].size){
        val last=turns.sets[side].lastOrNull {it.exercise==e.name}
        var kg by remember {mutableStateOf((last?.kg?:0.0).fmt())}
        var count by remember {mutableStateOf((last?.reps?:e.lo).toString())}
        H("Partner ${names[side]}’s turn")
        if(e.gear>0)Input(e.loadUnit,kg,true,issue=kg.amount(0.0,100.0)){kg=it}
        Input(if(e.sec)"Seconds" else "Reps",count,true,issue=count.whole(1,e.maxValue)){count=it}
        Input("Rest seconds",rest[side],true,issue=rest[side].whole(0,900)){rest[side]=it}
        Wide("Log and switch",enabled=!busy && rest[side].toIntOrNull() in 0..900 && count.toIntOrNull() in 1..e.maxValue && (kg.toDoubleOrNull()?:-1.0) in 0.0..100.0){
            turns.add(PartnerSet(today(),e.name,kg.toDouble(),count.toInt(),e.sec),rest[side].toInt(),SystemClock.elapsedRealtime())
        }
    }
    Flex {
        Link("Switch turn"){if(!busy)turns.turn=1-side}
        Link("Undo last set"){if(!busy)turns.undo()}
    }
    for(i in names.indices)turns.sets[i].lastOrNull()?.let {Note(names[i]+" · "+it.line())}
    Wide(if(busy)"Saving…" else "Finish and save both",enabled=!busy && turns.sets.any {it.isNotEmpty()}){
        val keys=listOf(first,second)
        val data=s.partnerBooks.toMap()
        val sets=turns.sets.map {it.toList()}
        busy=true
        scope.launch {
            val updated=withContext(Dispatchers.Default){runCatching {
                names.indices.associate {i->
                    val list=decryptSets(data[names[i]],keys[i])+sets[i]
                    names[i] to protect(gson.toJson(list),keys[i])
                }
            }.getOrNull()}
            busy=false
            if(updated==null || data!=s.partnerBooks || keys!=listOf(first,second))msg("Check passwords and retry")
            else {s.partnerBooks.putAll(updated);saveWithMessage("Partner histories saved");back()}
        }
    }
}

private fun MainActivity.partnerHistory(name:String,book:String)=open("Private history · $name"){
    DisposableEffect(Unit){
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {secureWindow()}
    }
    var key by remember {mutableStateOf("")}
    var busy by remember {mutableStateOf(false)}
    var entries by remember {mutableStateOf<List<PartnerSet>?>(null)}
    val scope=rememberCoroutineScope()
    if(entries==null){
        Input("Partner $name password",key,password=true){key=it}
        Wide("Unlock",enabled=!busy && key.length>=12){
            val secret=key;busy=true
            scope.launch {
                entries=withContext(Dispatchers.Default){runCatching {decryptSets(book,secret)}.getOrNull()}
                busy=false;key=""
                if(entries==null)msg("Cannot unlock this history")
            }
        }
    }else{
        Link("Lock history"){back()}
        var limit by remember {mutableIntStateOf(40)}
        val all=entries.orEmpty().asReversed()
        Detail("Sets",all.size)
        for(row in all.take(limit))Note(row.line())
        if(limit<all.size)Link("Show older"){limit+=40}
    }
}
