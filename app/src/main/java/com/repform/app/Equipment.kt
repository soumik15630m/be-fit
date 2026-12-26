package com.repform.app

import androidx.compose.runtime.*

internal fun String.validLocation()=isNotBlank() && this==trim() && '/' !in this && length<=40
internal fun Store.locations()=setOf("Home","Gym",locationName())+profiles.keys
internal fun Store.currentKit()=with(prefs){
    Kit(body,order,rod,plates,limit,configured,rack,custom.toMap(),increments.toMap(),barMass,collarMass,barPlates,barPairs,availableGear)
}
internal fun Store.kitFor(name:String)=when(name){
    locationName()->currentKit()
    else->profiles[name]?:otherKit
}
internal fun Store.selectProfile(name:String){
    require(name in locations())
    val old=locationName()
    if(old==name)return
    // Materialize the second legacy slot before switching to a third location.
    if(old=="Home" || old=="Gym")profiles.putIfAbsent(if(old=="Home")"Gym" else "Home",otherKit)
    profiles[old]=currentKit()
    val k=profiles.remove(name)?:otherKit
    profileName=name
    atGym=name=="Gym"
    otherKit=profiles[if(atGym)"Home" else "Gym"]?:Kit()
    prefs=prefs.copy(body=k.body,order=k.order,rod=k.rod,plates=k.plates,limit=k.limit,configured=k.configured,rack=k.rack,availableGear=k.gear)
    custom.clear();custom.putAll(k.defaults)
    increments.clear();increments.putAll(k.steps)
    barMass=k.bar;collarMass=k.collar;barPlates=k.disks;barPairs=k.pairs
}

internal fun Map<Double,Int>.validRack(limit:Double)=all {(kg,n)->kg in .1..limit && n in 1..2}
internal fun String.parseRack():Map<Double,Int>?{
    val result=sortedMapOf<Double,Int>()
    for(part in split(",")){
        val bits=part.lowercase().split("x").map {it.trim()}
        val kg=bits.first().toDoubleOrNull()?:return null
        val n=if(bits.size==1)2 else bits.getOrNull(1)?.toIntOrNull()?:return null
        if(bits.size>2 || kg in result || kg !in .1..100.0 || n !in 1..2)return null
        result[kg]=n
    }
    return result
}

internal fun MainActivity.profiles()=open("Equipment profiles"){
    val current=s.locationName()
    Link("Available equipment · $current"){
        open("Equipment for $current"){
            val gear=remember {s.prefs.availableGear.toMutableStateList()}
            Note("Select equipment for substitutions and shortened workouts. Bodyweight is always available. Leave all unchecked for no extra filter.")
            for(type in exercises.values.map {it.equipmentName}.distinct().sorted().filterNot {it=="Bodyweight"})
                Tick(type,type in gear){if(it)gear.add(type) else gear.remove(type)}
            Wide("Save equipment list"){s.prefs=s.prefs.copy(availableGear=gear.toSet());save();back()}
        }
    }
    var name by remember {mutableStateOf("")}
    val key=name.trim()
    val valid=key.validLocation() && s.locations().none {it.equals(key,true)}
    Note("Each location stores its own equipment, increments and fixed lift weights. Save setup edits before switching.")
    for(place in s.locations()){
        if(place==current)Detail(place,"Active")
        else Link("Use $place"){
            val target=s.kitFor(place)
            val preview=Store().apply {
                prefs=s.prefs;profiles[place]=target
                profileName=current;selectProfile(place)
                sessions.addAll(s.sessions);quickLogs.addAll(s.quickLogs)
            }
            open("Switch to $place?"){
                Detail("Per hand",target.limit.fmt()+" kg")
                val active=s.active
                if(active!=null){
                    for(x in active.items.filter {it.e.gear>0 && active.sets(it).size<it.sets}){
                        val next=preview.guide(x.id,move=x.prescription?:Move(x.id,x.sets,x.lo,x.hi,x.rest)).apply {prepareSet(x.setIndex,preview.prefs)}
                        Detail(x.e.name,"${x.kg.fmt()} → ${next.kg.fmt()} kg")
                    }
                    Note("Saved sets stay unchanged. Bodyweight swaps start with the next workout.")
                    Wide("Keep current workout loads"){
                        s.selectProfile(place);save();back();back();back();equipment()
                    }
                }
                Wide(if(active==null)"Switch profile" else "Recalculate unfinished loads",primary=active==null){
                    s.selectProfile(place);active?.location=place
                    back();back();syncGear();equipment()
                }
            }
        }
    }
    Input("New profile",name,hint="Studio",issue=if(name.isNotEmpty() && !valid)"Unique name, 1–40 characters, no slash" else null){name=it}
    Wide("Duplicate $current",enabled=valid){
        s.profiles[key]=s.currentKit()
        s.machineSetup.filterKeys {it.startsWith("$current/")}.forEach {(k,v)->s.machineSetup[key+"/"+k.substringAfter("/")]=v.toList()}
        name="";save()
    }
}

internal fun Store.swapPreview(i:Int):List<String>{
    val moves=scheduledMoves(i)
    val original=moves.map {it.id}
    val seen=mutableSetOf<String>()
    val removed=mutableSetOf<Int>()
    return buildList {
        moves.forEachIndexed {index,m->
            val id=swaps[m.id]?:m.id
            if(id!=m.id && (id in original || !seen.add(id))){
                removed+=index
                add("${m.exercise.name} · ${m.sets.quantity("set")} removed (duplicate ${exercises.getValue(id).name})")
            }else if(id!=m.id){
                val e=exercises.getValue(id)
                add("${m.exercise.name} × ${m.sets} → ${e.name} × ${e.sets}")
            }
        }
        moves.zipWithNext().forEachIndexed {j,(a,b)->
            if(a.pair && (j in removed || j+1 in removed))add("Unpaired · ${a.exercise.name} + ${b.exercise.name}")
        }
    }
}

internal fun Prefs.plateChanges(from:Double,to:Double,handles:Int):List<String>{
    if(rack.isNotEmpty())return emptyList()
    val options=loads(handles)
    val before=options[from]?:return emptyList()
    val after=options[to]?:return emptyList()
    return plates.indices.mapNotNull {i->
        val change=after[i]-before[i]
        if(change==0)null else (if(change>0)"Add " else "Remove ")+kotlin.math.abs(change)+" × "+plates[i][0].fmt()+" kg"
    }
}
