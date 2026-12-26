package com.repform.app

import androidx.compose.runtime.*

// Materialize each station as a normal slot so every round remains editable.
// Targets follow the corresponding set of the source movement.
internal fun List<Move>.circuit(first:Int,last:Int,rounds:Int,transition:Int,recovery:Int):List<Move>?{
    if(first !in indices || last !in indices || last-first<2 || rounds !in 1..MAX_MOVES ||
        transition !in 0..900 || recovery !in 0..900 || size+(last-first+1)*(rounds-1)>MAX_MOVES)return null
    if(getOrNull(first-1)?.pair==true || this[last].pair)return null
    val stations=subList(first,last+1)
    val expanded=(0 until rounds).flatMap {round->
        stations.mapIndexed {n,m->
            val rest=if(n==stations.lastIndex)recovery else transition
            val g=m.targets?.get(round)
            m.copy(sets=1,rest=rest,pair=false,method="Round ${round+1}/$rounds · ${n+1}/${stations.size}",
                targets=g?.let {mapOf(0 to it.copy(rest=rest))})
        }
    }
    return (take(first)+expanded+drop(last+1)).takeIf {validRoutine(it)}
}
internal fun MainActivity.circuitEditor(draft:RoutineDraft)=open("Build a circuit"){
    val moves=draft.moves
    var first by remember {mutableStateOf("1")}
    var last by remember {mutableStateOf(moves.size.toString())}
    var rounds by remember {mutableStateOf("3")}
    var transition by remember {mutableStateOf("15")}
    var rest by remember {mutableStateOf("60")}
    Note("Select at least three consecutive stations. Each round becomes editable one-set slots, up to $MAX_MOVES in total. This replaces selected set counts and pairs. Each round uses the matching set targets or the default range.")
    Input("First slot",first,true){first=it}
    Input("Last slot",last,true){last=it}
    Input("Rounds",rounds,true){rounds=it}
    Input("Transition seconds",transition,true,issue=transition.whole(0,900)){transition=it}
    Input("Rest after round · seconds",rest,true,issue=rest.whole(0,900)){rest=it}
    val result=moves.circuit((first.toIntOrNull()?:0)-1,(last.toIntOrNull()?:0)-1,rounds.toIntOrNull()?:0,
        transition.toIntOrNull()?:-1,rest.toIntOrNull()?:-1)
    if(result==null)Note("Check slot limits, seconds and rounds. Select both halves of any pair.")
    else Note(result.filter {it.method?.startsWith("Round ")==true}.joinToString("\n"){it.method+" · "+it.exercise.name+" · "+it.rest+" s"})
    Wide("Apply to draft",enabled=result!=null){draft.change(requireNotNull(result));back()}
}

internal val setStyles=listOf("Regular","Rest-pause","Cluster","Pyramid")
internal fun Move.sequence(style:String):Map<Int,SetGoal>{
    require(style in setStyles && sets in 1..20)
    if(style=="Regular")return emptyMap()
    return (0 until sets).associateWith {n->
        val target=when(style){
            "Rest-pause"->if(n==0)hi else maxOf(1,lo/2)
            "Cluster"->lo
            else->if(sets==1)hi else hi-(hi-lo)*n/(sets-1)
        }
        val pause=if(n==sets-1)rest else when(style){"Cluster"->15;"Rest-pause"->20;else->rest}
        val kg=if(style=="Pyramid" && load!=null && sets>1)
            kotlin.math.round(load*(.8+.2*n/(sets-1))*100)/100 else load
        SetGoal(kg,target,target,-1,null,pause,emptyList())
    }
}

@Composable internal fun RoundCounter(){
    val c=app
    val s=c.s
    val clock=s.countdown
    if(clock!=null){
        c.tick
        Detail("Rounds completed",s.rounds)
        Flex {
            if(!clock.paused && clock.seconds()>0)Link("Finish a round","Check"){
                if(clock.seconds()>0){s.rounds++;c.save()}
            }
            if(s.rounds>0)Link("Undo round"){s.rounds--;c.save()}
        }
    }else if(s.rounds>0)Note("Last countdown · ${s.rounds} rounds. A new countdown resets the tally.")
}
