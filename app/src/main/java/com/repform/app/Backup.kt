package com.repform.app

import com.google.gson.JsonParser
import java.time.LocalDate

// Validate the reference's v1 wire format before replacing any local state.
fun backup(text:String):Store{
    val obj=JsonParser.parseString(text).asJsonObject
    require(obj["version"].asInt==1)
    for(k in listOf("sessions","plan","pics","recipes"))require(obj[k].isJsonArray)
    for(k in listOf("days","custom","prefs"))require(obj[k].isJsonObject)
    val s=gson.fromJson(obj,Store::class.java)
    s.clockOffset=0;s.clockBoot=-1 // Device clock anchors cannot travel with a backup.
    for((key,readings) in s.healthImports){
        require(key.substringAfter('/') in importTypes && LocalDate.parse(key.substringBefore('/')).toString()==key.substringBefore('/'))
        require(readings.all {it.stamp>0 && it.value.length in 1..500 && it.origin.length in 1..255})
    }
    require(s.watchReceipts.all {it.length==36})
    require(s.partnerBooks.all {(key,v)->key in listOf("A","B") && v.startsWith("Repform-locked-1.")})
    require(s.stepGoal in 0..999999 && s.weeklyMinutes in 0..10080 && s.strideCm in 0..250)
    require(s.walkMode in walkModes && s.walkGoal?.valid()!=false)
    require(s.reminders.all {r->r.session==null || r.session in types || r.session.startsWith("My · ") && r.session.removePrefix("My · ") in s.savedRoutines})
    require(s.reminders.all {it.valid()} && validClock(s.quietFrom) && validClock(s.quietTo))
    for(h in s.personalHabits){
        require(h.name.isNotBlank() && h.name.length<=100 && h.days.isNotEmpty() && h.days.all {it in 0..6})
        require(h.target in 1..999999 && h.amounts.keys==h.targets.keys)
        require(h.amounts.all {(day,n)->LocalDate.parse(day).toString()==day && n in -1..999999})
        require(h.targets.values.all {it in 1..999999})
    }
    require(s.journalEntries.all {(day,fields)->LocalDate.parse(day).toString()==day &&
        fields.all {(key,text)->key in journalKeys && text.length<=2000}})
    require(s.cardOrder.distinct()==s.cardOrder && (s.cardOrder+s.hiddenCards).all {it in todayCards})
    require(s.widgetMode in widgetModes && s.widgetMl in 1..5000)
    require(s.fluidGoal in 0..50000 && s.bottles.size in 1..6 && s.bottles.all {it in 1..5000})
    require(s.targets.size==4 && s.trainingTargets.size in listOf(0,4) && (s.targets+s.trainingTargets).all {it in 0..50000})
    s.lastDrink?.let {require(it.validDrink())}
    s.timedWalk?.let {w->
        require(w.goalMark.isFinite() && w.goalMark>=0 && w.goal?.valid()!=false)
        w.zoneId?.let {java.time.ZoneId.of(it)}
        require(w.dayTimes.orEmpty().keys==w.daySteps.orEmpty().keys)
        w.dayTimes.orEmpty().forEach {(d,ms)->require(LocalDate.parse(d).toString()==d && ms>=0)}
        require(w.daySteps.orEmpty().values.all {it in 0..w.steps})
    }
    s.timedWalk?.let {require(it.timerOnly && it.id>0 && it.breaks>=0 && it.paused>=0 && LocalDate.parse(it.date).toString()==it.date)}
    require(s.myExercises.all { (id,e)->id==e.id && s.validExercise(e) })
    val library=s.catalogWithCustom()
    require(s.preferredMoves.all {(id,v)->id in library && v in library && id!=v})
    require(s.excludedMoves.all {it in library} && s.avoidUntil.all {(k,v)->k in library && LocalDate.parse(v).toString()==v})
    require(s.archived.all {it in s.myExercises} && s.favorites.all {it in library})
    require(s.version==1)
    require(obj["prefs"].asJsonObject.keySet().containsAll(listOf("name","height","accent","plates","tempo","rest","limit","rod")))
    val p=s.prefs
    require(p.snooze in 1..60 && p.cueLevel in 0..100 && p.buzzStyle in listOf("Short","Double","Long"))
    require(p.language in languages.indices)
    require(p.alternateUnits.all {key->Measure.entries.any {it.base==key}})
    require(p.demoSpeed in listOf(1f,.5f,.25f))
    require(p.snoozeLimit in 0..10 && p.alarmSound in listOf("Alarm","Notification","Silent"))
    require(p.excludedDates.all {LocalDate.parse(it).toString()==it})
    require(p.effortMode in listOf("RIR","RPE","Off"))
    require(s.machineSetup.all {(key,v)->key.substringBefore("/") in s.locations() &&
        key.substringAfter("/") in library && v.size==4 && v.all {it.length<=100}})
    require(s.exerciseRest.all {(id,n)->id in library && n in 0..900})
    fun liftKey(k:String)=k.substringBefore("/") in s.locations() && k.substringAfter("/") in library
    fun decisions(changes:Map<String,LoadChoice>)=changes.all {(k,d)->liftKey(k) && d.kg in .1..100.0 && d.source>=0 &&
        d.action in listOf("Accept","Keep","Reduce","Defer","Easy week") && (d.through==null || LocalDate.parse(d.through).toString()==d.through)}
    require(s.successes.all {(k,n)->liftKey(k) && n in 1..20} && s.weightFirst.all(::liftKey) && decisions(s.loadChoices))
    s.undoLoads?.let {u->
        require(u.place in s.locations() && decisions(u.prior) && decisions(u.applied))
        require(listOf(u.before,u.after).all {loads->loads.all {(id,n)->id in library && n in .1..100.0}})
    }
    require(s.increments.all {(id,n)->id in library && n in .01..50.0})
    require(s.barMass in 0.0..100.0 && s.collarMass in 0.0..25.0 && s.barPlates.size in 1..10 &&
        s.barPlates.size==s.barPairs.size && s.barPlates.all {it in .1..50.0} && s.barPairs.all {it in 0..40})
    require(s.noteHistory.all {(id,notes)->id in library && notes.all {it.length<=2200}})
    require(p.name.length<=100 && Regex("#[0-9a-fA-F]{6}").matches(p.accent))
    require(p.tempo.size==3 && p.tempo.indices.all { p.tempo[it] in (if(it==1)0 else 1)..10 })
    fun equipment(plates:List<List<Double>>,limit:Double,rod:Double){
        require(plates.size<=10 && plates.all { it.size==2 && it[0] in .1..50.0 && it[1] in 0.0..80.0 && it[1]%1==0.0 })
        require(limit in .25..100.0 && rod in 0.0..minOf(limit,25.0))
    }
    equipment(p.plates,p.limit,p.rod)
    require(p.rack.validRack(p.limit) && p.availableGear.all {it.length<=100})
    require(s.locations().all {it.validLocation()})
    for(kit in s.profiles.values+s.otherKit)with(kit){
        equipment(plates,limit,rod)
        require(rack.validRack(limit) && gear.all {it.length<=100})
        require(defaults.all {(id,n)->id in library && n in .1..100.0})
        require(steps.all {(id,n)->id in library && n in .01..50.0})
        require(bar in 0.0..100.0 && collar in 0.0..25.0 && disks.size in 1..10 &&
            disks.size==pairs.size && disks.all {it in .1..50.0} && pairs.all {it in 0..40})
    }
    require(p.height in 100..250 && p.rest in 0..900)
    require(p.sex in listOf("","Male","Female") && (p.alarm.isBlank() || java.time.LocalTime.parse(p.alarm).toString()==p.alarm))
    require(p.alarmDays.isEmpty() || (p.alarm.isNotBlank() && p.alarm.length==5 && p.alarmDays.length<=7 && p.alarmDays.all {it in '1'..'7'}))
    require(s.blocks.all {it.valid(s)} && s.blocks.flatMap {it.slots.keys}.distinct().size==s.blocks.sumOf {it.slots.size})
    require(s.plan.size in 30..30000 && s.plan.size%30==0)
    require(s.split.isEmpty() || validWeek(s.split))
    require(s.weekStart in 1..7)
    fun checkDate(d:String){require(d.length==10 && LocalDate.parse(d).toString()==d)}
    s.goals.forEach {(k,g)->
        require(k in measures && g.baseline in 1.0..700.0 && g.target in 1.0..700.0)
        checkDate(g.started);g.due?.let {checkDate(it);require(it>=g.started)}
    }
    s.plan.forEachIndexed { i,d->checkDate(d.date);require(d.num==i%30+1&&d.type in 0..3) }
    require(s.routines.all { (type,moves)->type in types.indices && validRoutine(moves,library) })
    require(s.savedRoutines.all { (name,moves)->name.isNotBlank() && name.length<=100 && validRoutine(moves,library) })
    require(s.weekNames.all {(d,name)->d in s.split.indices && s.split[d]>=0 && name in s.savedRoutines})
    require(s.versions.all {(key,history)->
        val stock=key in types.indices.map {"type/$it"}
        (stock || key.startsWith("named/") && key.removePrefix("named/") in s.savedRoutines) &&
            history.size<=20 && history.all {it.saved>=0 && (if(it.moves==null)stock else validRoutine(it.moves,library))}
    })
    require(s.plan.all {it.named==null || it.named in s.savedRoutines})
    require(s.rotation.isEmpty() || (s.split.isEmpty() && s.validRotation(s.rotation)))
    if(s.rotation.isNotEmpty())checkDate(s.rotationStart)
    require((s.pinnedRoutines+s.archivedRoutines+s.folders.keys).all {it in s.savedRoutines})
    require(s.folders.values.all {it.length<=100})
    require(s.retired.all {it in s.plan.indices && it!=s.active?.i && s.done(it)==null})
    require(s.cues.all { (id,text)->id in library && text.length<=2000 })
    require(s.dayRoutines.all { (index,moves)->index in s.plan.indices && validRoutine(moves,library) })
    val seen=hashSetOf<Int>()
    for((index,a) in (s.sessions+listOfNotNull(s.active)+s.quickLogs).withIndex()){
        if(a.i==FREE_WORKOUT){
            require(index>=s.sessions.size && (a===s.active || a.logged().isNotEmpty()))
        }else if(index>=s.sessions.size+(if(s.active==null)0 else 1)){
            require(a.i == -1 && a.items.size==1)
            require(a.log.isNotEmpty() && a.log.size==a.items.single().sets && a.log.none {it.skip})
        }else require(a.i in s.plan.indices && seen.add(a.i))
        require((a.restMs?:0)>=0 && a.restFrom>=0 && a.restUntil>=0)
        require(a.items.size in 1..MAX_MOVES && a.rir in -1..4 && a.title.orEmpty().length<=100 && a.ended>=0)
        require(a.outcome in listOf(null,"Complete","Partial","Early") && (a.location==null || a.location in s.locations()))
        require(a.start>=0&&a.breaks>=0&&a.paused>=0&&a.notes.length<=2000)
        require(a.items.distinctBy {it.slot}.size==a.items.size)
        require(a.items.indices.all { !a.items[it].extraWarmup && !a.items[it].drop && (!a.items[it].pair || a.items.getOrNull(it+1)?.pair==false) })
        a.log.forEachIndexed { i,x->if(x.drop){
            val previous=requireNotNull(a.log.getOrNull(i-1))
            require(a.i!=-1 && !x.skip && !previous.skip && previous.slot==x.slot && x.kg>=.1 && x.kg<previous.kg)
        }}
        for(x in a.items+a.log){
            require((x.plannedKg?:0.0) in 0.0..100.0 && (x.plannedValue?:1) in 1..3600 && (x.finish==null || x.finish in setResults))
            require(x.metres in 0.0..999999.0 && (x.restoreKg?:0.0) in 0.0..100.0)
            require((!x.extraWarmup || x.warmup && !x.skip) && x.setIndex in 0..20 && (x.baseKg?:0.0) in 0.0..100.0)
            x.prescription?.let {require(it.id==x.id && it.valid(library))}
            require(x.rest==null || x.rest in 0..900)
            require(x.note.orEmpty().length<=2000 && !(x.warmup && x.drop))
            require(if(x.otherCount==null)x.otherKg==null else library[x.id]?.side==true && x.otherCount in 0..library.getValue(x.id).maxValue && (x.otherKg?:-1.0) in 0.0..100.0)
            require(x.id in library && x.sets in 1..20 && x.value in 1..3600 && x.kg in 0.0..100.0 && x.slot in 0 until MAX_MOVES)
            require(x.lo in 1..3600&&x.hi in x.lo..3600 && x.why.length<=600)
        }
        require(a.log.all {l->l.rir in -1..4&&l.at>0&&a.items.any { it.id==l.id&&it.slot==l.slot }})
        require(a.items.all {a.sets(it).size<=it.sets})
        if(a===s.active){
            if(a.date.isNotBlank())checkDate(a.date)
            require(a.pos in a.items.indices)
            if(a.next()>=0 && a.sets(a.item).size==a.item.sets)a.pos=a.next()
        }else{checkDate(a.date);require(a.duration>=0)}
    }
    fun food(f:Food){require(f.size==5&&f.title.length<=100&&(1..4).all {f.n(it) in 0.0..1e9})}
    s.recipes.forEach(::food)
    fun meal(it:Meal){
        food(it.food);require(it.extra.validExtras())
        require(it.g in 1.0..10000.0 && it.meal.length<=80 && (it.time==null || validClock(it.time)))
    }
    s.plannedMeals.forEach {(date,entries)->checkDate(date);entries.forEach(::meal)}
    require(s.barcodes.all {(code,name)->validProductCode(code) && s.recipes.any {it.title==name}})
    s.labels.forEach {(key,label)->require(key.length<=100 && label.valid())}
    s.units.forEach {(key,p)->require(key.length<=100 && p.name in household && p.grams in 1.0..10000.0)}
    s.batches.forEach {(key,b)->
        require(key.length<=100 && b.ingredients.isNotEmpty() && b.grams in 1.0..50000.0 && b.portions in 1..1000 && b.baseline>=0)
        b.ingredients.forEach(::meal)
    }
    for((name,entries) in s.savedMeals){require(name.isNotBlank() && name.length<=100 && entries.isNotEmpty());entries.forEach(::meal)}
    s.days.forEach { (date,d)->
        checkDate(date)
        require(d.values().filterNotNull().all { it in 0.0..700.0 }&&d.water>=0&&(d.sleep?:0.0) in 0.0..24.0)
        require(d.readings.all {it.kg in 1.0..700.0 && (it.time=="" || validClock(it.time)) &&
            it.source.length<=100 && it.context.length<=100 && it.note.length<=2000})
        require(d.tape.all {(k,v)->k.isNotBlank() && k.length<=100 && v in 1.0..700.0})
        require(d.ratings.all {(k,v)->k.length<=150 && v in 1..5})
        d.sleepTimes?.let {require(it.minutes()!=null)}
        require(d.quality in listOf("Unrated","Good","Fair","Poor")&&d.energy in listOf(null,"Normal","Low","High")&&d.sore in listOf("None","Mild","Moderate","High"))
        d.meals.forEach(::meal)
        require(d.drinks.all {it.validDrink()} && d.drinks.sumOf {it.ml.toLong()}<=d.water.toLong())
        d.cardio.forEach {
            require((it.min>0 || it.activeMs>0) && it.min>=0 && it.activeMs>=0 && it.steps>=0 && it.kind.length<=80)
            require(it.track.orEmpty().all {p->p.valid()} && it.track.orEmpty().zipWithNext().all {(a,b)->b.at>a.at})
            require(it.pulses.orEmpty().all {p->p.at>0 && p.bpm in 1..300})
            require(it.distanceKm in 0.0..10000.0 && it.note.orEmpty().length<=2000)
            require(it.details.orEmpty().all {(k,v)->k in cardioLabels && v.length<=100})
            require(it.environment==null || it.environment in walkModes)
        }
    }
    s.pics.forEach { checkDate(it.date);require(it.pose.orEmpty().length<=100 && it.album.orEmpty().length<=100);require(it.data.startsWith("data:image/jpeg;base64,/9j/")) }
    s.custom.forEach { (id,kg)->require(id in library&&kg in .1..100.0) }
    s.timer?.let { require(it.kind in listOf("Hold","Rest","Countdown","Stopwatch") && it.side in 0..2 && it.start>0 && it.left>=0 && (it.kind!="Hold"||s.active!=null)) }
    s.migrateClocks()
    require(s.rounds>=0)
    require(s.laps.all {it.isFinite() && it>=0})
    mapOf("Rest" to s.timer,"Hold" to s.hold,"Stopwatch" to s.stopwatch,"Countdown" to s.countdown,"Intervals" to s.intervalClock)
        .forEach {(kind,t)->if(t!=null)require(t.kind==kind && t.start>0 && t.side in 0..2 && t.left.isFinite() &&
            t.initial.isFinite() && t.initial>=0 && t.left>=0 && (kind!="Hold" || s.active!=null))}
    require(s.intervalPresets.all {(name,p)->p.name==name && p.valid()})
    require((s.runningIntervals==null)==(s.intervalClock==null) && s.runningIntervals?.valid()!=false)
    return s
}

fun csvRow(vararg values:Any?)=values.joinToString(","){ v->
    var value=when(v){null->"";is Double->v.fmt();else->v.toString()}
    if(v is String && value.trimStart().firstOrNull() in listOf('=','+','-','@'))value="'$value"
    "\""+value.replace("\"","\"\"")+"\""
}+"\r\n"
