package com.repform.app

fun MainActivity.trainingCSV()=export("training.csv",buildString {
    append("date,cycle,day,workout,exercise,slot,kg,reps_or_seconds,unit,rir,skipped,time_ms,notes,drop_set,superset,warm_up,set_note,metres,load_type,first_side,second_kg,second_count\r\n")
    for(a in s.trainingLog()){
        val p=s.plan.getOrNull(a.i)
        for(x in a.log){
            val i=a.items.indexOfFirst {it.slot==x.slot}
            val pair=when { x.pair->i+1; a.items.getOrNull(i-1)?.pair==true->i; else->null }
            append(csvRow(a.date,p?.let {a.i/30+1},p?.num,a.label(s),x.e.name,x.slot,x.kg,x.value,if(x.e.sec)"seconds" else "reps",x.rir.takeIf {it>=0},x.skip,x.at,a.notes,x.drop,pair,x.warmup,x.note,x.metres,if(x.e.gear>0)x.e.loadUnit else "None",
                if(x.otherCount==null)null else if(x.rightFirst)"Right" else "Left",x.otherKg,x.otherCount))
        }
    }
})
fun MainActivity.dailyCSV()=export("daily.csv",buildString {
    append("date,weight_kg,waist_cm,chest_cm,arms_cm,thighs_cm,hips_cm,sleep_h,quality,energy,soreness,water_ml,walk_min,steps,cardio_min,kcal,protein_g,carbs_g,fat_g,habits,steps_status,food_status,measurements_status\r\n")
    for((date,d) in s.days.toSortedMap())append(csvRow(date,*d.values().toTypedArray(),d.sleep,d.quality,d.energy,d.sore,d.water,d.minutes(true),d.stepValue(),d.minutes(),
        *(1..4).map {n->d.total(n).takeIf {d.meals.isNotEmpty() || d.foodComplete}}.toTypedArray(),d.habits().count {it},*d.coverage().toTypedArray()))
})
