package com.repform.app

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import java.util.UUID

private val equipmentNames=listOf("Bodyweight","Dumbbell","Barbell","Machine","Cable","Kettlebell","Band","Suspension","Added weight","Assisted","Cardio","Other")
val Exercise.equipmentName get()=equipment?:if(gear==0)"Bodyweight" else "Dumbbell"
val Exercise.hasDemo get()=!id.startsWith("own_") && !id.startsWith("gym_")
fun Exercise.matches(q:String):Boolean {
    fun clean(v:String)=v.lowercase().filter {it.isLetterOrDigit() || it.category==CharCategory.NON_SPACING_MARK || it.category==CharCategory.COMBINING_SPACING_MARK}
        .replace("dumbell","dumbbell").replace("kettleball","kettlebell")
        .replace("pressup","pushup")
    val search=clean(q)
    val initials=name.split(' ','-').mapNotNull {it.firstOrNull()}.joinToString("")
    val terms=listOf(name,equipmentName,initials,id)+movementNames[name].orEmpty()+muscles+attributes.orEmpty().values+aliases[id].orEmpty()
    return terms.any {search in clean(it)} || q.trim().split(' ').all {word->
        val key=when(clean(word)){"db"->"dumbbell";"bb"->"barbell";"kb"->"kettlebell";else->clean(word)}
        terms.any {key in clean(it)}
    }
}

fun Store.catalogWithCustom():Map<String,Exercise> = exercises.filterKeys {!it.startsWith("own_")}+myExercises
fun Store.activateLibrary(){exercises=catalogWithCustom()}

fun Store.validExercise(e:Exercise):Boolean=e.id.startsWith("own_") && e.name.isNotBlank() &&
    e.name.length<=100 && e.muscles.size in 1..12 && e.muscles.all {it.isNotBlank() && it.length<=100} &&
    e.gear in 0..2 && e.equipment in equipmentNames && e.extra in listOf("","s","u","su") &&
    e.kg in 0.0..100.0 && (e.gear>0 || e.kg==0.0) && e.sets in 1..20 &&
    e.lo in 1..e.maxValue && e.hi in e.lo..e.maxValue && e.steps.size<=5 && e.steps.all {it.length<=2000} &&
    e.breath.length<=2000 && e.mistake.length<=2000 && e.attributes.orEmpty().all {(k,v)->k in attributeKeys && v.length<=100}

fun MainActivity.customExercise(existing:Exercise?=null,duplicate:Boolean=false,onSaved:(Exercise)->Unit={}){
    val edit=existing!=null && !duplicate
    val id=if(edit)existing!!.id else "own_"+UUID.randomUUID()
    open(if(edit)"Edit exercise" else "Create exercise"){
        var name by remember {mutableStateOf((existing?.name.orEmpty()+if(duplicate)" copy" else "").take(100))}
        var muscles by remember {mutableStateOf(existing?.muscles?.joinToString().orEmpty())}
        var gear by remember {mutableStateOf(existing?.equipmentName?:"Dumbbell")}
        var perHand by remember {mutableStateOf(existing?.gear==2)}
        var timed by remember {mutableStateOf(existing?.sec==true)}
        var side by remember {mutableStateOf(existing?.side==true)}
        var steps by remember {mutableStateOf(existing?.steps?.joinToString(" ").orEmpty())}
        var sets by remember {mutableStateOf((existing?.sets?:3).toString())}
        var value by remember {mutableStateOf((existing?.lo?:10).toString())}
        val specs=remember {mutableStateMapOf<String,String>().apply {
            putAll(existing?.attributes.orEmpty())
            if(duplicate && existing!=null)put("Family",existing.family())
        }}
        Input("Exercise name",name,hint="Seated cable row",issue=if(name.isBlank())"Enter a name" else null){name=it}
        Gap(10);Input("Muscles · primary first, comma separated",muscles,hint="Back, biceps",issue=if(muscles.isBlank())"Enter a primary muscle" else null){muscles=it}
        Gap(10);Choice("Equipment",gear,equipmentNames){gear=it}
        if(edit)Note("Logging units stay fixed to preserve past sets. Duplicate to use different units.")
        if(!edit){
            Tick("Timed in seconds",timed){timed=it}
            Tick("Log each side",side){side=it}
            if(gear!="Bodyweight")Tick("Matching pair · weight per hand",perHand){perHand=it}
        }
        Gap(10);PairRow {
            Column(Modifier.weight(1f)){Input("Default sets",sets,true,next=true,issue=sets.whole(1,20)){sets=it}}
            Column(Modifier.weight(1f)){Input(if(timed)"Seconds" else "Reps",value,true,issue=value.whole(1,(if(timed)3600 else 300))){value=it}}
        }
        Gap(10);Input("Setup and instructions",steps,multi=true){steps=it}
        var more by remember {mutableStateOf(false)}
        Link(if(more)"Hide variant details" else "Variant and search details"){more=!more}
        if(more){
            Note("Use the same family name to compare variants. Each keeps separate records.")
            attributeKeys.forEach {key->
                val options=specOptions[key]
                if(options==null)Input(key,specs[key].orEmpty()){specs[key]=it}
                else Choice(key,specs[key]?:"Automatic",listOf("Automatic")+options){
                    if(it=="Automatic")specs.remove(key) else specs[key]=it
                }
                Gap(6)
            }
        }
        val count=value.toIntOrNull()?:0
        val handles=when(gear){"Bodyweight","Cardio","Suspension","Band"->0;"Assisted","Added weight"->1;else->if(perHand)2 else 1}
        val proposed=Exercise(id,name.trim(),muscles.split(',').map {it.trim()}.filter {it.isNotEmpty()}.distinct(),
            sets.toIntOrNull()?:0,count,count,0.0,handles,(if(timed)"s" else "")+(if(side)"u" else ""),
            listOf(steps.trim()).filter {it.isNotBlank()},"","",gear,specs.toMap().mapValues {it.value.trim()}.filterValues {it.isNotEmpty()})
        val valid=s.validExercise(proposed) && (!edit || handles==existing!!.gear && proposed.assisted==existing.assisted)
        if(!valid)Note("Name, primary muscle and a valid set target are required. Keep existing logging units when editing.")
        Wide("Save exercise","Check",enabled=valid){
            s.myExercises[id]=proposed;s.activateLibrary();save();back();onSaved(proposed)
        }
    }
}
fun gymCatalog():List<Exercise>{
    val entries=listOf(
        "bench|Barbell bench press|Barbell|Chest/Triceps/Shoulders",
        "inclinebench|Incline dumbbell press|Dumbbell|Chest/Triceps/Shoulders|2",
        "cablefly|Cable chest fly|Cable|Chest/Shoulders|2",
        "chestpress|Machine chest press|Machine|Chest/Triceps",
        "military|Standing overhead press|Barbell|Shoulders/Triceps",
        "barrows|Barbell row|Barbell|Back/Biceps",
        "cable|Seated cable row|Cable|Back/Biceps/Upper back",
        "pulldown|Lat pulldown|Cable|Back/Biceps",
        "chins|Chin-up|Bodyweight|Back/Biceps|0",
        "pullups|Pull-up|Bodyweight|Back/Biceps|0",
        "dips|Parallel bar dip|Bodyweight|Triceps/Chest|0",
        "faces|Face pull|Cable|Upper back/Shoulders",
        "pushdown|Triceps pushdown|Cable|Triceps",
        "ez|EZ bar curl|Barbell|Biceps/Forearms",
        "back|Barbell back squat|Barbell|Quads/Glutes/Core",
        "front|Barbell front squat|Barbell|Quads/Glutes/Core",
        "dead|Conventional deadlift|Barbell|Glutes/Hamstrings/Back",
        "barrdl|Barbell Romanian deadlift|Barbell|Hamstrings/Glutes/Back",
        "legs|Leg press|Machine|Quads/Glutes",
        "legs2|Leg extension|Machine|Quads",
        "legcurl|Seated leg curl|Machine|Hamstrings",
        "thrust|Barbell hip thrust|Barbell|Glutes/Hamstrings",
        "swing|Kettlebell swing|Kettlebell|Glutes/Hamstrings/Core",
        "goblet|Kettlebell goblet squat|Kettlebell|Quads/Glutes/Core",
        "band|Band pull-apart|Band|Upper back/Shoulders|0",
        "mountain|Mountain climber|Bodyweight|Core/Shoulders|0",
        "deadbug|Dead bug|Bodyweight|Core|0",
        "hanging|Hanging knee raise|Bodyweight|Core/Hips|0",
        "bandrow|Resistance band row|Band|Back/Biceps|0",
        "bandwalk|Lateral band walk|Band|Glutes/Hips|0",
        "kbpress|Kettlebell press|Kettlebell|Shoulders/Triceps|1|u",
        "kbdead|Kettlebell deadlift|Kettlebell|Glutes/Hamstrings",
        "srow|Suspension row|Suspension|Back/Biceps/Core|0",
        "schest|Suspension chest press|Suspension|Chest/Triceps/Core|0",
        "wpull|Weighted pull-up|Added weight|Back/Biceps",
        "apull|Assisted pull-up|Assisted|Back/Biceps",
        "adip|Assisted dip|Assisted|Triceps/Chest",
        "wdip|Weighted dip|Added weight|Triceps/Chest",
        "hamstretch|Hamstring stretch|Bodyweight|Hamstrings|0|su",
        "pecstretch|Doorway chest stretch|Bodyweight|Chest/Shoulders|0|su",
        "cycle|Stationary bike|Cardio|Quads/Glutes|0|s",
        "erg|Rowing machine|Cardio|Back/Quads|0|s",
        "mill|Treadmill|Cardio|Quads/Calves|0|s"
    )
    return entries.map {entry->
        val parts=entry.split('|')
        val mode=parts.getOrNull(5).orEmpty()
        val target=if(parts[2]=="Cardio")300 else if('s' in mode)30 else 8
        Exercise("gym_"+parts[0],parts[1],parts[3].split('/'),if(target==300)1 else 3,target,maxOf(target,12),0.0,parts.getOrNull(4)?.toInt()?:1,
            mode,emptyList(),"","",parts[2])
    }
}

@Composable fun LibraryActions(e:Exercise){
    val c=app
    val state=c.s
    val live=exercises.getValue(e.id)
    val variants=exercises.values.filter {it.family().equals(live.family(),true)}
    live.attributes.orEmpty().forEach {(key,value)->Detail(key,value)}
    if(variants.size>1)Link("Compare variants","ChartColumn"){c.open(live.family()){
        variants.forEach {v->
            val rows=state.history(v.id).flatMap {it.second}.filter {it.working()}
            H(v.name)
            Note((listOf(v.equipmentName)+v.attributes.orEmpty().filterKeys {it!="Family"}.values).joinToString(" · "))
            Detail("Working sets",rows.size)
            Detail("Best by load × count",rows.maxByOrNull {it.score()}?.result()?:"—")
            Detail("Latest",rows.lastOrNull()?.result()?:"—")
        }
    }}
    Tick("Favorite",e.id in state.favorites){
        if(it)state.favorites.add(e.id) else state.favorites.remove(e.id)
        c.save()
    }
    Flex {
        Link("Duplicate","Plus"){c.customExercise(live,true){c.back();c.info(it)}}
        if(e.id in state.myExercises)Link("Edit","Pencil"){c.customExercise(live){c.back();c.info(it)}}
    }
    if(e.id in state.myExercises){
        val hidden=e.id in state.archived
        if(!hidden)Link("Merge into another custom exercise"){c.mergePreview(live)}
        Link(if(hidden)"Restore to library" else "Archive · keep history","BookOpen"){
            if(hidden)state.archived.remove(e.id) else state.archived.add(e.id)
            c.save();c.back()
        }
    }
}
