package com.repform.app

internal val aliases=mapOf(
    "rdl" to listOf("rdl","stiff leg deadlift"),"gym_barrdl" to listOf("rdl","romanian dead lift"),
    "gym_dead" to listOf("dl","barbell deadlift"),"gym_military" to listOf("ohp","military press"),
    "gym_bench" to listOf("bp","flat bench"),"gym_pulldown" to listOf("lat pull down"),
    "gym_pullups" to listOf("pull ups"),"gym_chins" to listOf("chin ups"),
    "gym_srow" to listOf("trx row"),"gym_cycle" to listOf("exercise bike","cycling"),
    "gym_erg" to listOf("rower","ergometer"),"gym_mill" to listOf("running","walking"),
    "press" to listOf("ohp","overhead press"),"push" to listOf("press up"),
    "carry" to listOf("farmer walk","farmers walk"),"lateral" to listOf("side raise")
)
internal val specOptions=mapOf(
    "Pattern" to listOf("Push","Pull","Squat","Hinge","Lunge","Carry","Core","Mobility","Cardio","Isolation"),
    "Difficulty" to listOf("Beginner","Intermediate","Advanced"),
    "Space" to listOf("Standing","Mat","Station","Open lane")
)
internal val attributeKeys=listOf("Family","Grip","Incline","Stance","Range of motion","Aliases")+specOptions.keys
internal val filterKeys=listOf("Equipment","Primary muscle","Secondary muscle")+specOptions.keys
internal fun Exercise.family()=attributes?.get("Family")?:when(id){
    "gym_barrdl","rdl"->"Romanian deadlift"
    "gym_pullups","gym_wpull","gym_chins"->"Pull-up"
    "gym_dips","gym_wdip"->"Dip"
    "gym_bench","gym_inclinebench","floor","gym_chestpress"->"Chest press"
    "gym_back","gym_front","squat","air","gym_goblet"->"Squat"
    "gym_barrows","gym_cable","row","single","gym_srow","gym_bandrow"->"Row"
    else->name
}
private fun Exercise.pattern():String {
    val n=name.lowercase()
    return when {
        equipmentName=="Cardio"->"Cardio"
        listOf("stretch","mobility","cat–cow").any {it in n}->"Mobility"
        listOf("lunge","split squat").any {it in n}->"Lunge"
        "squat" in n || "leg press" in n->"Squat"
        listOf("deadlift","hinge","bridge","thrust","swing").any {it in n}->"Hinge"
        listOf("row","pull","chin").any {it in n}->"Pull"
        listOf("push","press","dip").any {it in n}->"Push"
        "carry" in n->"Carry"
        "core" in muscles.first().lowercase() || id=="bird"->"Core"
        else->"Isolation"
    }
}
internal fun Exercise.tags(key:String):List<String> = when(key){
    "Equipment"->listOf(equipmentName)
    "Primary muscle"->muscles.take(1)
    "Secondary muscle"->muscles.drop(1)
    else->listOf(attributes?.get(key)?:when(key){
        "Pattern"->pattern()
        "Difficulty"->when {
            equipmentName=="Added weight"->"Advanced"
            id in setOf("gym_chins","gym_dips","gym_pullups") || equipmentName in listOf("Barbell","Suspension","Kettlebell")->"Intermediate"
            else->"Beginner"
        }
        else->when {
            id in listOf("carry","gym_bandwalk")->"Open lane"
            equipmentName in listOf("Machine","Cardio","Barbell","Added weight","Suspension","Cable") ||
                id in listOf("gym_chins","gym_pullups","gym_hanging","gym_dips","gym_inclinebench")->"Station"
            id in listOf("floor","push","plank","side","bird","bridge","bwbridge","triceps","cat","stretch","crunch","super","gym_deadbug","gym_mountain")->"Mat"
            else->"Standing"
        }
    })
}
internal fun Store.mergeProblem(source:Exercise,target:Exercise):String? {
    val both=setOf(source.id,target.id)
    return when {
        both.size!=2 || !myExercises.keys.containsAll(both) || target.id in archived->"Choose two distinct personal exercises with an active destination."
        source.gear!=target.gear || source.sec!=target.sec || source.side!=target.side || source.assisted!=target.assisted->"These exercises use different logging units."
        active?.items?.any {it.id in both}==true->"Finish the current workout first."
        (routines.values+savedRoutines.values+dayRoutines.values).any {ms->ms.map {it.id}.containsAll(both)}->"Remove one of these movements from the shared routine first."
        else->null
    }
}
internal fun Store.mergeExercises(from:Exercise,to:Exercise){
    require(mergeProblem(from,to)==null)
    fun remap(ms:List<Move>)=ms.map {if(it.id==from.id)it.copy(id=to.id) else it}
    routines.replaceAll {_,ms->remap(ms)}
    dayRoutines.replaceAll {_,ms->remap(ms)}
    savedRoutines.replaceAll {_,ms->remap(ms)}
    for(a in sessions+quickLogs)for(rows in listOf(a.items,a.log))
        rows.replaceAll {if(it.id==from.id)it.copy(id=to.id,prescription=it.prescription?.copy(id=to.id)) else it}
    if(favorites.remove(from.id))favorites.add(to.id)
    custom[from.id]?.let {custom.putIfAbsent(to.id,it)}
    cues[from.id]?.let {cues.putIfAbsent(to.id,it)}
    exerciseRest[from.id]?.let {exerciseRest.putIfAbsent(to.id,it)}
    noteHistory[from.id]?.let {noteHistory.getOrPut(to.id){mutableListOf()}.addAll(it)}
    archived.add(from.id)
}
internal fun MainActivity.mergePreview(source:Exercise)=open("Merge ${source.name}"){
    val targets=s.myExercises.values.filter {it.id!=source.id && it.id !in s.archived}
    if(targets.isEmpty())Note("Create or restore another personal exercise first.")
    for(target in targets){
        val problem=s.mergeProblem(source,target)
        Entry("Repeat2",target.name,problem?:"Compare histories"){
            if(problem!=null)msg(problem) else open("Merge into ${target.name}?"){
                val history=s.history(source.id)
                Detail("Sessions to move",history.size)
                Detail("Logged sets to move",history.sumOf {it.second.size})
                Detail("Existing sessions",s.history(target.id).size)
                Note("This reassigns past sets and routines, combines records and archives ${source.name}. Destination defaults and cues win. Back up first to reverse the merge.")
                Link("Backups","Download"){backups()}
                Wide("Merge and archive"){s.mergeExercises(source,target);save();close()}
                Wide("Cancel",primary=false){back()}
            }
        }
    }
}
