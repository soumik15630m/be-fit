package com.repform.app

import androidx.compose.runtime.*

internal fun Day.readiness(e:Exercise):Int{
    val local=ratings.filterKeys {key->key.substringBefore(" · ") in e.muscles && key.substringAfter(" · ") in listOf("Both","Left","Right")}.values.maxOrNull()?:0
    return maxOf(level(),if(local>=4)2 else if(local==3)1 else 0)
}

internal fun Store.avoiding(id:String,date:String=today())=id in excludedMoves || (avoidUntil[id]?:"")>=date
internal fun Store.available(e:Exercise):Boolean{
    if(avoiding(e.id) || e.id in archived)return false
    if(prefs.availableGear.isNotEmpty() && e.equipmentName !in prefs.availableGear && e.equipmentName!="Bodyweight")return false
    if(prefs.body)return e.gear==0 && e.equipmentName=="Bodyweight"
    if(e.dumbbell && prefs.configured)return prefs.loads(e.gear).isNotEmpty()
    return true
}
internal fun Exercise.similarity(other:Exercise):Int =
    (if(family()==other.family())12 else 0)+(if(tags("Pattern")==other.tags("Pattern"))6 else 0)+
        (if(muscles.first()==other.muscles.first())5 else 0)+muscles.intersect(other.muscles.toSet()).size
internal fun Store.replacement(x:Item,e:Exercise):Item{
    val m=if(x.e.sec==e.sec && x.e.side==e.side)Move(e.id,x.sets,x.lo,x.hi,x.rest,x.pair)
        else e.move().copy(sets=x.sets,rest=x.rest,pair=x.pair)
    return guide(e.id,x.slot,m).apply {pair=m.pair}
}
internal fun MainActivity.avoidance(e:Exercise)=open("Movement preferences"){
    val current=app.s
    var until by remember {mutableStateOf(maxOf(today(),current.avoidUntil[e.id]?:today().add(6)))}
    Note("Applies to new planned workouts and substitute suggestions. Saved routines and started sessions keep their original moves.")
    Tick("Exclude ${e.name}",e.id in current.excludedMoves){
        if(it)current.excludedMoves.add(e.id) else current.excludedMoves.remove(e.id)
        save()
    }
    DateBox(until,"Temporarily avoid through",min=today()){until=it}
    Link("Avoid through ${until.date()}"){current.avoidUntil[e.id]=until;save();back()}
    if(e.id in current.avoidUntil)Link("Clear temporary exclusion"){current.avoidUntil.remove(e.id);save()}
    val options=exercises.values.filter {it.id!=e.id && current.available(it)}.sortedByDescending {it.similarity(e)}
        .associateBy {it.name+" · "+it.equipmentName}
    Choice("Preferred replacement",current.preferredMoves[e.id]?.let {exercises[it]?.name}?:"None",listOf("None")+options.keys){
        val id=options[it]?.id
        if(id==null)current.preferredMoves.remove(e.id) else current.preferredMoves[e.id]=id
        save()
    }
    Note("A preferred movement is offered first. For an excluded exercise, an available preferred replacement is used automatically.")
}

internal fun Store.secondsFor(items:List<Item>)=estimate(items.map {it.prescription?.copy(sets=it.sets)?:Move(it.id,it.sets,it.lo,it.hi,it.rest)})
private fun Item.pinned(pins:Set<String>)=id in pins || "slot/$slot" in pins
internal fun Store.shortened(items:List<Item>,minutes:Int,pins:Set<String>):List<Item>{
    if(minutes<=0)return items
    val groups=mutableListOf<List<Item>>()
    var i=0
    while(i<items.size){
        val end=minOf(items.size,i+if(items[i].pair)2 else 1)
        groups+=items.subList(i,end);i=end
    }
    val keep=mutableSetOf<Int>()
    var left=minutes*60
    for(group in groups.sortedByDescending {g->g.any {it.pinned(pins)}}){
        val duration=secondsFor(group)
        if(group.any {it.pinned(pins)} || duration<=left){
            left-=duration;keep.addAll(group.map {it.slot})
        }
    }
    return items.filter {it.slot in keep}
}
@Composable internal fun budget(items:List<Item>):List<Item>{
    val s=app.s
    var limit by remember {mutableStateOf("")}
    var enabled by remember {mutableStateOf(false)}
    var pins by remember {mutableStateOf(emptySet<String>())}
    Tick("Shorten for today",enabled){enabled=it}
    if(!enabled)return items
    Input("Minutes available",limit,true,issue=limit.whole(1,1440)){limit=it}
    Note("Pin must-do exercises. Pairs stay together. Setup time is extra.")
    for(x in items)Tick("${x.slot+1}. ${x.e.name}",x.pinned(pins)){pins=if(it)pins+"slot/${x.slot}" else pins-"slot/${x.slot}"}
    val minutes=limit.toIntOrNull()?.takeIf {it in 1..1440}?:return emptyList()
    val unavailable=items.filterNot {s.available(it.e)}.map {it.slot}.toMutableSet()
    items.zipWithNext().filter {it.first.pair}.forEach {(a,b)->
        if(a.slot in unavailable || b.slot in unavailable)unavailable.addAll(listOf(a.slot,b.slot))
    }
    if(items.any {it.slot in unavailable && it.pinned(pins)}){
        Note("A pinned move or its partner is unavailable. Check equipment or unpin it.")
        return emptyList()
    }
    val result=s.shortened(items.filterNot {it.slot in unavailable},minutes,pins)
    val duration=s.secondsFor(result)
    Detail("Estimate","${(duration+59)/60} min")
    val removed=items-result.toSet()
    if(removed.isNotEmpty())Note("Omit today · "+removed.joinToString {it.e.name})
    if(duration>minutes*60){Note("Pinned exercises exceed this budget. Unpin or add time.");return emptyList()}
    return result
}
