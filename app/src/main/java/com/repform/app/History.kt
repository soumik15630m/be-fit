package com.repform.app

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier

fun Item.effort()=if(rir<0)"" else " · "+(if(rir==4)"4+" else rir.toString())+" left"

@Composable fun Effort(value:Int,change:(Int)->Unit){
    val c=app
    val mode=c.s.prefs.effortMode
    Link("Effort · $mode · optional"){c.effortSettings()}
    if(mode!="Off")Tabs(effortLabels(mode),value+1,true){change(it-1)}
    else if(value>=0)Link("Clear previous effort"){change(-1)}
}

data class LiftRecord(val session:Session,val item:Item,val kind:String,val previous:Double,val value:Double,val unit:String){
    fun ordinal()=session.log.filter {it.slot==item.slot}.indexOfFirst {it===item}+1
    fun description()="$kind · ${previous.fmt()} → ${value.fmt()} $unit ("+(if(value>previous)"+" else "")+(value-previous).fmt()+")"
}

// Rebuild in training order so backdated corrections, deletes and restores all
// use the same baseline. An initial effort establishes the baseline silently.
private class RecordBook {
    private val highs=mutableMapOf<Pair<String,String>,Double>()
    fun accept(a:Session,x:Item):List<LiftRecord> = buildList {
        if(!x.working())return@buildList
        fun track(label:String,value:Double,unit:String){
            val key=x.id to label
            val old=highs[key]
            if(old==null || value>old){
                highs[key]=value
                if(old!=null)add(LiftRecord(a,x,label,old,value,unit))
            }
        }
        if(x.metres>0)track("Longest distance",x.metres,"m")
        if(x.e.assisted){
            val label="Least assistance · ${x.value} reps"
            val key=x.id to label
            val old=highs[key]
            if(old==null || old>x.kg){
                highs[key]=x.kg
                if(old!=null)add(LiftRecord(a,x,label,old,x.kg,"kg"))
            }
        }else if(x.e.gear>0){
            track("Heaviest lift",x.kg,"kg")
            if(!x.e.sec)track("Personal best · set volume",x.setVolume(),"kg")
        }
        val load=if(x.e.gear==0)"" else " at "+x.weight()
        track((if(x.e.sec)"Longest hold" else "Most reps")+load,x.value.toDouble(),if(x.e.sec)"s" else "reps")
    }
}
fun Store.records():List<LiftRecord>{
    val book=RecordBook()
    var best=0.0
    return buildList {
        for(a in trainingLog().filterNot {it.practice}){
            a.log.forEach {addAll(book.accept(a,it))}
            val total=a.workingVolume()
            if(total>best){
                val last=a.log.last {it.working() && !it.e.sec && !it.e.assisted && it.kg>0}
                if(best>0)add(LiftRecord(a,last,"Session volume",best,total,"kg"))
                best=total
            }
        }
    }
}
fun Store.recordAlert(x:Item):String? {
    if(muteRecords || prefs.quiet || !x.working() || active?.practice==true)return null
    val book=RecordBook()
    val all=trainingLog()+listOfNotNull(active)
    for(a in all.filterNot {it.practice})for(row in a.log){
        val hit=book.accept(a,row).firstOrNull()
        if(row===x)return hit?.let {"${it.description()} · ${x.e.name} · ${x.result()}"}
    }
    return book.accept(Session(-1,mutableListOf(x)),x).firstOrNull()?.let {"${it.description()} · ${x.e.name}"}
}

fun Session.matches(state:Store,q:String):Boolean{
    val fields=listOf(date,notes,label(state))+
        items.map {it.e.name}+log.map {it.note.orEmpty()}
    return q.trim().split(' ').all {word->fields.any {it.contains(word,true)}}
}

fun Session.canCorrect(index:Int,load:Double,count:Int,left:Int):Boolean{
    val x=log.getOrNull(index)?:return false
    if(count !in 1..x.e.maxValue || left !in -1..4 || load !in 0.0..100.0 || (x.e.gear==0 && load!=0.0))return false
    if(x.drop && (load<.1 || load>=log[index-1].kg))return false
    val following=log.getOrNull(index+1)
    return following?.drop!=true || load>following.kg
}

fun Session.correct(index:Int,load:Double,count:Int,left:Int,note:String,warmup:Boolean){
    val x=log[index]
    require(canCorrect(index,load,count,left) && note.length<=2000)
    require(!warmup || (!x.drop && log.getOrNull(index+1)?.drop!=true))
    log[index]=x.copy(kg=load,value=count,rir=left,skip=false,note=note.trim().ifEmpty {null},warmup=warmup)
}

fun MainActivity.recordBook()=open("Personal records"){
    val state=app.s
    Tick("Celebrate new records",!state.muteRecords){state.muteRecords=!it;save()}
    Note("First attempts set a baseline. Warm-ups, skipped sets and drops are excluded. Tap a record for its workout.")
    var q by remember {mutableStateOf("")}
    Input("",q,hint="Search exercise or record type"){q=it}
    if(q.isBlank()){
        state.trainingLog().filterNot {it.practice}.maxByOrNull {it.workingVolume()}?.takeIf {it.workingVolume()>0}?.let {a->
            Entry("Trophy","Best session volume","${a.workingVolume().fmt()} kg · ${a.date}",first=true){review(a)}
        }
        val best=state.days.flatMap {(date,d)->d.cardio.map {date to it}}.filter {it.second.distanceKm>0}.groupBy {it.second.kind}
        for((kind,entries) in best)entries.maxByOrNull {it.second.distanceKm}?.let { (date,x)->
            Detail("Longest $kind","${x.distanceKm.fmt()} km · $date")
        }
    }
    val hits=remember(app.revision){state.records().asReversed()}.filter {(it.item.e.name+" "+it.kind).contains(q,true)}
    if(hits.isEmpty())Empty("No matching improvements yet")
    hits.forEach {r->
        Entry("Trophy",r.item.e.name+" · set "+r.ordinal(),r.session.date.date("d MMM yyyy")+" · "+r.description()){review(r.session)}
        Link("Share record card"){previewHighlight(r.session,r)}
    }
}

fun MainActivity.editLoggedSets(a:Session)=open("Edit logged sets"){
    app.revision
    a.log.forEachIndexed {i,x->
        Entry("Pencil","${i+1} · ${x.e.name}",x.result()+x.effort()+x.note?.let {" · $it"}.orEmpty(),first=i==0){
            editSet(a,i)
        }
    }
}
fun MainActivity.editSet(a:Session,index:Int)=open(a.log[index].e.name){
    val x=a.log[index]
    var load by remember {mutableStateOf(x.kg.fmt())}
    var reps by remember {mutableStateOf(x.value.toString())}
    var left by remember {mutableIntStateOf(x.rir)}
    var note by remember {mutableStateOf(x.note.orEmpty())}
    var distance by remember {mutableStateOf(x.metres.fmt())}
    var warm by remember {mutableStateOf(x.warmup)}
    var result by remember {mutableStateOf(x.finish?:"Regular")}
    x.planned()?.let {Detail("Original suggestion",it)}
    Choice("Set result",result,setResults){result=it}
    PairRow {
        if(x.e.gear>0)Column(Modifier.weight(1f)){Input(x.e.loadUnit,load,true,next=true,issue=load.amount(0.0,100.0)){load=it}}
        Column(Modifier.weight(1f)){Input(if(x.e.sec)"Seconds" else "Reps",reps,true,next=true,issue=reps.whole(1,x.e.maxValue)){reps=it}}
    }
    Gap(12);Effort(left){left=it}
    val sides=remember {SideDraft(x)}
    if(!x.drop)OtherSide(x,sides)
    if(!x.drop && !x.extraWarmup && a.log.getOrNull(index+1)?.drop!=true)Tick("Warm-up set",warm){warm=it}
    Gap(10);Input("Set note",note,multi=true){note=it}
    Input("Distance in metres · 0 for none",distance,true,issue=distance.amount(0.0,999999.0)){distance=it}
    val ok=a.canCorrect(index,load.toDoubleOrNull()?:-1.0,reps.toIntOrNull()?:0,left)
    if(!ok)Note("Use 0–100 kg and 1–${x.e.maxValue} counts. Each drop must be lighter than the previous set.")
    Wide(if(x.skip)"Mark completed" else "Save correction","Check",enabled=ok && sides.valid(x.e) && (distance.toDoubleOrNull()?:-1.0) in 0.0..999999.0){
        a.correct(index,load.toDouble(),reps.toInt(),left,note,warm)
        sides.assign(a.log[index])
        a.log[index].metres=distance.toDouble()
        a.log[index].finish=result.takeUnless {it=="Regular"}
        save();back()
    }
}

fun MainActivity.deleteWorkout(a:Session)=open("Delete workout?"){
    val list=if(a.i<0)s.quickLogs else s.sessions
    val index=list.indexOfFirst {it===a}
    var reopen by remember {mutableStateOf(true)}
    Note("Remove ${a.logged().size.quantity("set")} from ${a.date.date("d MMM yyyy")} and recalculate records.")
    if(a.i>=0)Tick("Reopen the scheduled day instead of marking skipped",reopen){reopen=it}
    Wide("Delete workout",primary=false,enabled=index>=0){
        list.removeAt(index)
        if(a.i>=0 && !reopen)s.retired.add(a.i)
        save();go(1,2)
        open("Workout removed"){
            Wide("Undo deletion","Undo2"){
                s.retired.remove(a.i);list.add(index,a);save();go(1,2);review(a)
            }
            Wide("Done",primary=false){back()}
        }
    }
}
