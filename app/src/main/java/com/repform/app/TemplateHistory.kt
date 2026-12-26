package com.repform.app

// A null lineup restores built-in ordering and introductory set limits.
data class TemplateVersion(val saved:Long,val moves:List<Move>?)
internal fun Store.checkpoint(key:String,old:List<Move>?,next:List<Move>?){
    if(old==next)return
    val list=versions.getOrPut(key){mutableListOf()}
    list.add(0,TemplateVersion(now(),old?.toList()))
    if(list.size>20)list.removeAt(list.lastIndex)
}

internal fun Store.saveNamed(name:String,moves:List<Move>,oldName:String=name){
    require(validRoutine(moves) && name.isNotBlank() && name.length<=100)
    if(name!=oldName){
        require(name !in savedRoutines)
        versions.remove("named/$oldName")?.let {versions["named/$name"]=it}
    }
    savedRoutines[oldName]?.let {checkpoint("named/$name",it,moves)}
    savedRoutines[name]=moves.toList()
}

internal fun List<Move>.sheet()=mapIndexed {i,m->
    val e=m.exercise
    val target=if(m.lo==m.hi)m.lo.toString() else "${m.lo}–${m.hi}"
    val rest=m.rest?.let {"$it s rest"}?:"default rest"
    "${i+1}. "+m.section?.let {"$it · "}.orEmpty()+m.method?.let {"$it · "}.orEmpty()+(if(m.optional)"Optional · " else "")+"${e.name} · ${e.equipmentName}\n${m.sets} × $target "+(if(e.sec)"seconds" else "reps")+
        (if(e.side)" per side" else "")+" · $rest"+(if(m.pair)" · paired with next" else "")
}.joinToString("\n\n")

internal fun MainActivity.shareLineup(moves:List<Move>)=open("Preview routine file"){
    val text=moves.sheet()
    Note("Includes movement names, equipment and targets. No logged weights, history or notes.")
    Note(text)
    Wide("Export text file","Download"){export("routine.txt",text)}
}
