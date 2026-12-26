package com.repform.app

import androidx.compose.runtime.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

internal fun splitCells(text:String):List<List<String>>{
    val sample=text.lineSequence().first()
    val delimiter=listOf(',',';','\t').maxBy {sep->sample.count {it==sep}}
    val rows=mutableListOf<List<String>>()
    val row=mutableListOf<String>()
    val cell=StringBuilder()
    var quoted=false
    var i=0
    while(i<=text.length){
        val c=text.getOrNull(i++)?:'\n'
        when {
            c=='"' && quoted && text.getOrNull(i)=='"'->{cell.append('"');i++}
            c=='"'->quoted=!quoted
            quoted->cell.append(c)
            c==delimiter || c=='\n'->{
                row+=cell.toString().trim();cell.clear()
                if(c=='\n'){
                    if(row.any {it.isNotBlank()})rows+=row.toList()
                    row.clear()
                }
            }
            c!='\r'->cell.append(c)
        }
    }
    require(!quoted && rows.size>=2)
    return rows
}

private fun trackerStart(s:String):Long?{
    val stamp=s.replace(", "," ").replace("T"," ")
    for(pattern in listOf("uuuu-MM-dd HH:mm:ss","uuuu-MM-dd HH:mm","d MMM uuuu HH:mm","d MMM uuuu HH:mm:ss")){
        val local=runCatching {LocalDateTime.parse(stamp,DateTimeFormatter.ofPattern(pattern,Locale.ENGLISH)
            .withResolverStyle(java.time.format.ResolverStyle.STRICT))}.getOrNull()?:continue
        return local.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }
    return runCatching {LocalDate.parse(s).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()}.getOrNull()
}
internal data class TrackerPreview(val sessions:List<Session>,val rejected:List<String>,val names:Map<String,String?>,val duplicates:Int,val pounds:Boolean)
internal fun Store.tracker(rows:List<List<String>>,mapping:Map<String,String>,lb:Boolean):TrackerPreview{
    val header=rows.first().map {it.lowercase().filter(Char::isLetterOrDigit)}
    fun index(vararg aliases:String)=header.indexOfFirst {it in aliases}
    val start=index("starttime","date","datetime","start","workoutdate")
    val title=index("title","workoutname","workout")
    val move=index("exercise","exercisename","exercisetitle","movement")
    val load=index("weight","kg","lb","weightkg","weightlb","weightlbs")
    val pounds=when(header.getOrNull(load)){"kg","weightkg"->false;"lb","weightlb","weightlbs"->true;else->lb}
    val reps=index("reps","repetitions")
    val seconds=index("seconds","durationseconds","durationsec")
    val type=index("settype","setorder")
    require(start>=0 && move>=0 && (reps>=0 || seconds>=0))
    val errors=mutableListOf<String>()
    val names=linkedMapOf<String,String?>()
    val grouped=linkedMapOf<Long,Session>()
    val duplicates=mutableSetOf<Long>()
    val seen=(sessions+quickLogs+listOfNotNull(active)).mapTo(hashSetOf()){it.start}
    for((i,row) in rows.withIndex().drop(1)){
        fun field(n:Int)=row.getOrNull(n).orEmpty()
        val name=field(move)
        val stamp=trackerStart(field(start))
        val id=mapping[name]?:exercises.values.singleOrNull {it.name.equals(name,true) || it.id.equals(name,true)}?.id
        names[name]=id
        val e=exercises[id]
        val kg=(field(load).ifBlank {"0"}.replace(',','.').toDoubleOrNull()?:Double.NaN)*(if(pounds).45359237 else 1.0)
        val value=field(if(e?.sec==true)seconds else reps).toDoubleOrNull()
        fun reject(reason:String){errors+="Row ${i+1} · $reason"}
        when{
            stamp==null || stamp<=0 || stamp>now()->reject("Invalid or future date")
            stamp in seen->duplicates.add(stamp)
            e==null->reject("Map $name")
            kg !in 0.0..100.0 || (e.gear==0 && kg>0)->reject("Unsupported load for $name")
            value==null || value.toInt().toDouble()!=value || value.toInt() !in 1..e.maxValue->reject("Check reps or seconds for $name")
            else->{
                val session=grouped.getOrPut(stamp){Session(FREE_WORKOUT,mutableListOf(),start=stamp,
                    date=walkDate(stamp,ZoneId.systemDefault()).toString(),title=field(title).ifBlank {"Imported workout"}.take(100))}
                val last=session.items.lastOrNull()?.takeIf {it.id==id && it.sets<20}
                if(last==null && session.items.size>=MAX_MOVES){reject("Workout full");continue}
                val slot=last?.slot?:session.items.size
                val n=value.toInt()
                val item=Item(e.id,slot,1,n,n,kg,n,"Imported",at=stamp,warmup=field(type).lowercase() in listOf("warmup","w"))
                if(last==null)session.items+=item.copy() else last.sets++
                session.log+=item
            }
        }
    }
    return TrackerPreview(grouped.values.toList(),errors,names,duplicates.size,pounds)
}

internal fun MainActivity.previewTracker(text:String)=open("Review workout spreadsheet"){
    val rows=remember {runCatching {splitCells(text)}.getOrNull()}
    var units by remember {mutableStateOf("kg")}
    val mapping=remember {mutableStateMapOf<String,String>()}
    val revision=app.revision
    val preview=remember(rows,mapping.toMap(),units,revision){runCatching {s.tracker(requireNotNull(rows),mapping,units=="lb")}.getOrNull()}
    if(preview==null){Note("Choose CSV or TSV with Date, Exercise, Weight and Reps or Seconds. Use YYYY-MM-DD HH:mm for date and time.");return@open}
    Choice("Weight if header has no unit",units,listOf("kg","lb")){units=it}
    Note(if(preview.pounds)"Pounds × 0.45359237 → kg" else "Weights read as kg. Use the load per hand where applicable.")
    Note("Rows with the same local start time form one workout. Date-only rows use midnight. Matching starts in your history are skipped. No duration or rest is inferred. Only accepted sets import.")
    val labels=exercises.values.associate {"${it.name} · ${it.id}" to it.id}
    for((name,id) in preview.names){
        Choice(name.ifBlank {"Missing name"},labels.entries.firstOrNull {it.value==id}?.key?:"Unmapped",labels.keys.sorted()){mapping[name]=labels.getValue(it)}
    }
    val sessions=preview.sessions
    Detail("Workouts",sessions.size)
    Detail("Sets",sessions.sumOf {it.log.size})
    Detail("Duplicate sessions skipped",preview.duplicates)
    Detail("Rejected rows",preview.rejected.size)
    var more by remember {mutableIntStateOf(10)}
    preview.rejected.take(more).forEach {Note(it)}
    if(preview.rejected.size>more)Link("Show more errors"){more+=30}
    for(a in sessions.take(5))Note(a.date+" · "+a.title+" · "+a.log.take(3).joinToString {it.e.name+" "+it.kg.fmt()+" kg × "+it.value})
    Wide("Import accepted workouts",enabled=sessions.isNotEmpty()){
        val fresh=s.tracker(rows!!,mapping,units=="lb")
        if(fresh.sessions.size!=sessions.size){msg("History changed. Review again.");return@Wide}
        s.quickLogs.addAll(fresh.sessions);saveWithMessage("Workouts imported");go(0)
    }
}
