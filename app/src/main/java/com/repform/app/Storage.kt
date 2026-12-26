package com.repform.app

fun MainActivity.trainingCSV()=export("training.csv",buildString {
    append("date,cycle,day,workout,exercise,slot,kg,reps_or_seconds,unit,rir,skipped,time_ms,notes,drop_set,superset,warm_up,set_note,metres,load_type\r\n")
    for(a in s.trainingLog()){
        val p=s.plan.getOrNull(a.i)
        for(x in a.log){
            val i=a.items.indexOfFirst {it.slot==x.slot}
            val pair=when { x.pair->i+1; a.items.getOrNull(i-1)?.pair==true->i; else->null }
            append(csvRow(a.date,p?.let {a.i/30+1},p?.num,a.label(s),x.e.name,x.slot,x.kg,x.value,if(x.e.sec)"seconds" else "reps",x.rir.takeIf {it>=0},x.skip,x.at,a.notes,x.drop,pair,x.warmup,x.note,x.metres,if(x.e.gear>0)x.e.loadUnit else "None"))
        }
    }
})
fun MainActivity.dailyCSV()=export("daily.csv",buildString {
    append("date,weight_kg,waist_cm,chest_cm,arms_cm,thighs_cm,hips_cm,sleep_h,quality,energy,soreness,water_ml,walk_min,steps,cardio_min,kcal,protein_g,carbs_g,fat_g,habits\r\n")
    for((date,d) in s.days.toSortedMap())append(csvRow(date,*d.values().toTypedArray(),d.sleep,d.quality,d.energy,d.sore,d.water,d.minutes(true),d.steps(),d.minutes(),d.total(1),d.total(2),d.total(3),d.total(4),d.habits().count {it}))
})
