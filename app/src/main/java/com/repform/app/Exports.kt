package com.repform.app

import androidx.compose.runtime.*

internal val sections=listOf("Activities","Servings","Records","Recipes","Routines")
internal fun Store.sectionCsv(section:String,start:String,end:String):String=buildString {
    val period=start..end
    when(section){
        "Activities"->{
            append(csvRow("date","activity","seconds","steps","distance_km","source","details"))
            for((date,d) in days.toSortedMap())if(date in period)for(x in d.cardio)
                append(csvRow(date,x.kind,x.millis()/1000.0,x.steps,x.distanceKm,when {x.timerOnly->"timer";x.walkId>0->"sensor";else->"manual"},x.details.orEmpty().activityDetails()))
        }
        "Servings"->{
            append(csvRow("date","time","meal","food","grams","kcal","protein_g","carbs_g","fat_g"))
            for((date,d) in days.toSortedMap())if(date in period)for(x in d.meals)
                append(csvRow(date,x.time,x.meal,x.food.title,x.g.takeUnless {x.quick},*(1..4).map {x.food.n(it)*x.g/100}.toTypedArray()))
        }
        "Records"->{
            append(csvRow("date","exercise","set","record","prior","value","units"))
            for(r in records())if(r.session.date in period)
                append(csvRow(r.session.date,r.item.e.name,r.ordinal(),r.kind,r.previous,r.value,r.unit))
        }
        "Recipes"->{
            append(csvRow("food","kcal_per_100g","protein_g","carbs_g","fat_g","yield_g","servings","ingredient","ingredient_g"))
            for(f in recipes){
                val b=batches[f.title]
                for(x in b?.ingredients?:listOf(null))
                    append(csvRow(f.title,f.n(1),f.n(2),f.n(3),f.n(4),b?.grams,b?.portions,x?.food?.title,x?.g))
            }
        }
        "Routines"->{
            append(csvRow("type","name","position","exercise","equipment","sets","minimum","maximum","unit","rest_seconds","paired"))
            fun write(type:String,name:String,moves:List<Move>){
                moves.forEachIndexed {i,m->append(csvRow(type,name,i+1,m.exercise.name,m.exercise.equipmentName,m.sets,m.lo,m.hi,
                    if(m.exercise.sec)"seconds" else "reps",m.rest,m.pair))}
            }
            types.forEachIndexed {i,name->write("Recurring",name,routine(i))}
            savedRoutines.forEach {(name,moves)->write("Named",name,moves)}
            dayRoutines.forEach {(i,moves)->if(plan[i].date in period)write("Day",plan[i].date,moves)}
        }
    }
}

internal fun MainActivity.exportCategory()=open("Choose export"){
    var section by remember {mutableStateOf(sections.first())}
    var from by remember {mutableStateOf(today().add(-29))}
    var until by remember {mutableStateOf(today())}
    Choice("Export only",section,sections){section=it}
    if(section!="Recipes"){
        DateBox(from,"First day",max=until){from=it}
        DateBox(until,"Last day",min=from){until=it}
    }
    Note("Dates apply to logs and day overrides. Undated recipes and recurring templates are included only in their own exports. CSV files are not encrypted.")
    Wide("Preview CSV","Download"){
        val text=s.sectionCsv(section,from,until)
        open("Preview $section"){
            Note(text.take(1500)+if(text.length>1500)"\n… more rows in file" else "")
            Wide("Save CSV"){export(section.lowercase()+".csv",text)}
        }
    }
}
