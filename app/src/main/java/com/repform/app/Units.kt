package com.repform.app

import androidx.compose.runtime.*
import java.math.BigDecimal
import java.math.RoundingMode

internal enum class Measure(val title:String,val base:String,val other:String,val factor:Double){
    Mass("Weight","kg","lb",.45359237),
    Length("Body measurements","cm","in",2.54),
    Distance("Distance","km","mi",1.609344),
    Volume("Water","ml","US fl oz",29.5735295625);

    fun show(value:Double)=(value/factor).fmt()
    fun canonical(input:String,whole:Boolean):String{
        if(input.isBlank())return ""
        val v=input.toBigDecimalOrNull()?:return ""
        return v.multiply(BigDecimal.valueOf(factor)).setScale(if(whole)0 else 6,RoundingMode.HALF_UP)
            .stripTrailingZeros().toPlainString()
    }
}
private val quantityText=Regex("""(?<![\d.])(\d+(?:\.\d+)?)(?:([–])([0-9]+(?:\.[0-9]+)?))?\s?(kg|cm|km|ml)\b""")
private val paceText=Regex("""(\d+):(\d\d)(?::(\d\d))? / km""")
internal fun String.inUnits(selection:Set<String>):String{
    if(selection.isEmpty() || none {it.isDigit()} || "://" in this)return this
    val values=quantityText.replace(this){m->
        val parts=m.groupValues
        val u=Measure.entries.first {it.base==parts[4]}
        if(u.base !in selection)m.value else {
            val end=parts[3].toDoubleOrNull()?.let {"–"+u.show(it)}.orEmpty()
            u.show(parts[1].toDouble())+end+" "+u.other
        }
    }
    if("km" !in selection)return values
    return paceText.replace(values){m->
        val parts=m.groupValues
        val seconds=parts[1].toDouble()*60+parts[2].toInt()
        val total=if(parts[3].isEmpty())seconds else seconds*60+parts[3].toInt()
        clock((total*Measure.Distance.factor).toInt())+" / mi"
    }
}

internal fun unitForField(label:String,selection:Set<String>)=Measure.entries.firstOrNull {
    it.base in selection && ("("+it.base+")" in label || label==it.base || label.startsWith(it.base+"/") ||
        label.endsWith("· "+it.base) || (" in "+it.base+" " in "$label "))
}

@Composable fun Input(label:String,value:String,number:Boolean=false,hint:String="",multi:Boolean=false,password:Boolean=false,
    next:Boolean=false,focusOnLoad:Boolean=false,issue:String?=null,change:(String)->Unit){
    val unit=if(number)unitForField(label,app.s.prefs.alternateUnits) else null
    if(unit==null){
        RawInput(label,value,number,hint,multi,password,next,focusOnLoad,issue,change)
        return
    }
    val whole=unit==Measure.Volume || label.startsWith("Height") || label.contains("stride",true) || label.startsWith("Length of one step")
    var last by remember(label,unit){mutableStateOf<String?>(null)}
    var draft by remember(label,unit){mutableStateOf("")}
    val display=if(last==value)draft else value.toDoubleOrNull()?.let {unit.show(it)}.orEmpty()
    SideEffect {if(last!=value){last=value;draft=display}}
    RawInput(label.replace(unit.base,unit.other),display,true,hint,multi,password,next,focusOnLoad,
        issue?.let {it+" · limits in "+unit.base}){typed->
        val converted=unit.canonical(typed,whole)
        draft=typed;last=converted
        change(converted)
    }
    if(value.isNotBlank() && whole)Note("Stored as $value "+if(unit==Measure.Volume)"millilitres" else "centimetres")
}

@Composable internal fun UnitSettings(){
    val c=app
    val prefs=c.s.prefs
    for(u in Measure.entries){
        Choice(u.title,if(u.base in prefs.alternateUnits)u.other else u.base,listOf(u.base,u.other)){
            prefs.alternateUnits=if(it==u.base)prefs.alternateUnits-u.base else prefs.alternateUnits+u.base
            c.save()
        }
    }
    Note("Preferences save immediately. Switching never rewrites history. Water, height and stride retain whole metric storage. Equipment lists, voice commands, exports and explicitly metric tools keep the unit shown.")
}
