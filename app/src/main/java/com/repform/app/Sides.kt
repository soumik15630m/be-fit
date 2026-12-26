package com.repform.app

import androidx.compose.runtime.*

internal fun Item.setVolume():Double{
    if(e.sec || e.assisted || skip)return 0.0
    val one=kg*value
    return e.gear*(one+when{
        !e.side->0.0
        otherCount==null->one
        else->(otherKg?:0.0)*(otherCount?:0)
    })
}
internal fun Item.countBoth()=if(e.side)value+(otherCount?:value) else value
internal fun Item.sideSummary():String{
    val first=if(rightFirst)"R" else "L"
    val second=if(rightFirst)"L" else "R"
    fun label(kg:Double,count:Int)=if(count==0)"unfinished" else count.toString()+
        (if(e.sec)"s" else "")+(if(e.gear>0)" × "+e.loadLabel(kg) else "")
    return first+" "+label(kg,value)+" · "+second+" "+label(otherKg?:0.0,otherCount?:0)
}

internal class SideDraft(x:Item){
    var separate by mutableStateOf(x.otherCount!=null)
    var right by mutableStateOf(x.rightFirst)
    var kg by mutableStateOf((x.otherKg?:x.kg).fmt())
    var count by mutableStateOf((x.otherCount?:x.value).toString())
    fun valid(e:Exercise)=!separate || count.toIntOrNull() in 0..e.maxValue &&
        (count.toIntOrNull()==0 || e.gear==0 || kg.amount(0.0,100.0)==null)
    fun assign(x:Item){
        require(valid(x.e))
        x.rightFirst=separate && right
        x.otherCount=if(separate)count.toInt() else null
        x.otherKg=if(!separate)null else if(x.otherCount==0 || x.e.gear==0)0.0 else kg.toDouble()
    }
}
@Composable internal fun OtherSide(x:Item,draft:SideDraft){
    if(!x.e.side)return
    Tick("Different sides",draft.separate){draft.separate=it}
    if(!draft.separate)return
    FieldLabel("First side · values above")
    Tabs(listOf("Left","Right"),if(draft.right)1 else 0,true){draft.right=it==1}
    val name=if(draft.right)"Left" else "Right"
    Input(name+if(x.e.sec)" seconds" else " reps",draft.count,true,issue=draft.count.whole(0,x.e.maxValue)){draft.count=it}
    if(x.e.gear>0 && draft.count.toIntOrNull()!=0)
        Input(name+" · "+x.e.loadUnit,draft.kg,true,issue=draft.kg.amount(0.0,100.0)){draft.kg=it}
    Note("Enter zero if unfinished. Split sets use actual side totals and stay out of automatic load increases.")
}

internal fun MainActivity.sideEditor(a:Session)=open("Left and right"){
    val x=a.item
    val draft=remember {SideDraft(x).apply {separate=true}}
    var kg by remember {mutableStateOf(x.kg.fmt())}
    var count by remember {mutableStateOf(x.value.toString())}
    val name=if(draft.right)"Right" else "Left"
    if(x.e.gear>0)Input(name+" · "+x.e.loadUnit,kg,true,issue=kg.amount(0.0,100.0)){kg=it}
    Input(name+if(x.e.sec)" seconds" else " reps",count,true,issue=count.whole(1,x.e.maxValue)){count=it}
    OtherSide(x,draft)
    Wide("Log set","Check",enabled=kg.amount(0.0,100.0)==null && count.toIntOrNull() in 1..x.e.maxValue && draft.valid(x.e)){
        x.kg=kg.toDouble();x.value=count.toInt();draft.assign(x)
        record()
    }
}
