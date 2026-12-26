package com.repform.app

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser

internal data class RecoveryPreview(val valid:Store,val skipped:List<String>)

// Never repair in place. The remaining records still have to pass the complete
// validator, then go through the normal merge preview and rollback procedure.
internal fun inspectBackup(text:String):RecoveryPreview{
    val root=JsonParser.parseString(text).asJsonObject
    require(root["version"].asInt==1)
    val skipped=mutableListOf<String>()
    val groups=listOf("sessions","quickLogs","pics","recipes","days")
    val saved=groups.associateWith {root.remove(it)}
    groups.forEach {root.add(it,if(it=="days")JsonObject() else JsonArray())}
    fun valid()=runCatching {backup(root.toString())}.isSuccess
    if(!valid()){
        if(root.has("active") || root.has("timer")){
            root.remove("active");root.remove("timer")
            skipped.add("Active session and timer")
        }
        require(valid()){"Invalid plan or settings"}
    }
    // Isolate a malformed record by halving only groups that fail.
    for((name,group) in saved){
        if(group==null)continue
        val map=name=="days"
        if((map && !group.isJsonObject) || (!map && !group.isJsonArray)){
            skipped.add("$name · invalid section")
            continue
        }
        val rows=if(map)group.asJsonObject.entrySet().map {it.key to it.value}
            else group.asJsonArray.mapIndexed {i,value->"#${i+1}" to value}
        fun check(start:Int,end:Int){
            if(start==end)return
            for(i in start until end){
                val (key,x)=rows[i]
                if(map)root[name].asJsonObject.add(key,x) else root[name].asJsonArray.add(x)
            }
            if(valid())return
            for(i in end-1 downTo start){
                if(map)root[name].asJsonObject.remove(rows[i].first)
                else root[name].asJsonArray.run {remove(size()-1)}
            }
            if(end-start==1)skipped.add("$name · "+rows[start].first.take(30))
            else {
                val mid=(start+end)/2
                check(start,mid);check(mid,end)
            }
        }
        check(0,rows.size)
    }
    require(skipped.isNotEmpty())
    return RecoveryPreview(backup(root.toString()),skipped)
}
