package com.repform.app

private fun Session.endStamp()=ended.takeIf {it>start}?:maxOf(start+duration*1000L+breaks,log.maxOfOrNull {it.at}?:start)
internal fun Session.canDivide(n:Int)=i!=-1 && n in 1 until log.size && !log[n].drop &&
    log.take(n).any {!it.skip && !it.extraWarmup} && log.drop(n).any {!it.skip && !it.extraWarmup}

internal fun Session.divide(n:Int):List<Session>{
    require(canDivide(n))
    val end=endStamp()
    val cut=log[n-1].at.coerceIn(start,end)
    val firstSeconds=(duration.toLong()*(cut-start)/(end-start).coerceAtLeast(1)).toInt()
    fun part(rows:List<Item>,second:Boolean):Session{
        val entries=items.filter {x->rows.any {it.slot==x.slot}}.map {x->
            val count=rows.count {it.slot==x.slot && !it.drop && !it.extraWarmup}.coerceAtLeast(1)
            x.copy(sets=count,pair=false,prescription=null)
        }
        val logRows=rows.map {x->x.copy(sets=entries.first {it.slot==x.slot}.sets,pair=false)}.toMutableList()
        val index=if(second)FREE_WORKOUT else i
        return Session(index,entries.toMutableList(),log=logRows,date=date,practice=practice,location=location,
            title=if(second)(title.orEmpty().take(85)+" · Part 2").trim().trimStart('·',' ') else title,
            notes=if(second)"" else notes,start=if(second)cut else start,ended=if(second)end else cut,
            duration=if(second)duration-firstSeconds else firstSeconds,outcome="Partial")
    }
    return listOf(part(log.take(n),false),part(log.drop(n),true))
}

internal fun Session.canJoin(extra:Session)=this!==extra && i!=-1 && practice==extra.practice &&
    items.size+extra.items.size<=MAX_MOVES && notes.length+extra.notes.length+(if(notes.isNotBlank() && extra.notes.isNotBlank())1 else 0)<=2000
internal fun Session.joinExtra(extra:Session):Session{
    require(canJoin(extra))
    val slots=(0 until MAX_MOVES).filter {n->items.none {it.slot==n}}
    val remap=extra.items.mapIndexed {n,x->x.slot to slots[n]}.toMap()
    fun mapItem(x:Item)=x.copy(slot=remap.getValue(x.slot))
    val quick=extra.i==-1
    val first=if(quick)start else minOf(start,extra.start)
    val end=if(quick)endStamp() else maxOf(endStamp(),extra.endStamp())
    val rows=if(quick || start<=extra.start)log+extra.log.map(::mapItem) else extra.log.map(::mapItem)+log
    val lineup=if(quick || start<=extra.start)items+extra.items.map(::mapItem) else extra.items.map(::mapItem)+items
    return Session(i,lineup.toMutableList(),log=rows.toMutableList(),date=date,start=first,ended=end,
        duration=duration+extra.duration,location=location,title=title,practice=practice,
        outcome=if(quick)outcome else "Partial",notes=listOf(notes,extra.notes).filter {it.isNotBlank()}.joinToString("\n"))
}

private fun MainActivity.reviewHistoryChange(old:List<Session>,new:List<Session>)=open("Review history change"){
    Note("The first workout keeps its date and plan entry. Splitting creates a second free workout. A merged planned workout releases its original plan day. Paired sets become separate slots when split. Timed rest is no longer estimated.")
    Note("Local changes recalculate records. Check any prior Health Connect exports separately.")
    for((label,rows) in listOf("Before" to old,"After" to new)){
        H(label,size=16)
        for(a in rows){
            Detail(a.label(s),a.date+" · "+clock(a.duration))
            Detail(a.logged().size.quantity("set"),a.volume().fmt()+" kg")
            Note(a.log.joinToString("\n"){it.e.name+" · "+it.result()})
        }
    }
    Wide("Confirm history change","Check"){
        val saved=s.sessions.toList()
        val quick=s.quickLogs.toList()
        fun remove(a:Session){
            val list=if(a.i<0)s.quickLogs else s.sessions
            val i=list.indexOfFirst {it===a}
            if(i>=0)list.removeAt(i)
        }
        old.forEach(::remove)
        for(a in new)if(a.i<0)s.quickLogs.add(a) else s.sessions.add(a)
        save();go(1,2)
        open("History updated"){
            Wide("Undo change","Undo2"){
                s.sessions.clear();s.sessions.addAll(saved)
                s.quickLogs.clear();s.quickLogs.addAll(quick)
                save();go(1,2)
            }
            Wide("Review result",primary=false){back();review(new.first())}
        }
    }
}
internal fun MainActivity.organizeLog(source:Session):Unit=open("Organize workout"){
    if(source.i!=-1){
        H("Split after a set",size=17)
        Note("Keep drops together. Split duration uses the last timestamp of the first part. Both parts are marked partial.")
        for(n in 1 until source.log.size)if(source.canDivide(n)){
            val x=source.log[n-1]
            Link("$n · "+x.e.name+" · "+x.result()){reviewHistoryChange(listOf(source),source.divide(n))}
        }
    }
    H(if(source.i==-1)"Move quick log into" else "Merge into",size=17)
    Note("Choose a completed workout with the same practice setting and enough slots. The destination keeps its location. Merged workout durations are added without the gap. Merged workouts stay partial unless only moving a quick log.")
    val choices=s.trainingLog().asReversed().filter {it.canJoin(source)}
    if(choices.isEmpty())Note("No compatible workout yet.")
    for(a in choices)Entry("CalendarDays",a.date+" · "+a.label(s),a.logged().size.quantity("set")){
        reviewHistoryChange(listOf(a,source),listOf(a.joinExtra(source)))
    }
}
