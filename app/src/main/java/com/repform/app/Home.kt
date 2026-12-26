package com.repform.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import kotlin.math.*

import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import java.time.LocalDate

@Composable fun Logo(size:Int=18){
    val accent=theme.accent
    Row(verticalAlignment=Alignment.CenterVertically){
        Canvas(Modifier.size(30.dp,21.dp)){
            for(i in 0..2){
                val x=i*8.dp.toPx()
                val y=if(i==2)7.dp.toPx() else 0f
                drawPath(Path().apply {
                    val lean=(this@Canvas.size.height-y)*.466f
                    moveTo(x+lean,y);relativeLineTo(6.dp.toPx(),0f);lineTo(x+6.dp.toPx(),this@Canvas.size.height);lineTo(x,this@Canvas.size.height);close()
                },accent)
            }
        }
        Space(10);Txt("REPFORM",size,true,spacing=-1.3f,font=mark)
    }
}
@Composable fun Header(){
    val c=app
    Flex(Modifier.height(62.dp).padding(horizontal=16.dp)){
        Box(Modifier.clickable { c.go(0) }){ Logo() }
        Row { Round("Timer",36,true){c.tools()};Space(10);Round("Settings",36,true){c.settings()} }
    }
    Divider()
}
@Composable fun Navigation(){
    val c=app
    Column(Modifier.fillMaxWidth().background(if(theme.light || theme.contrast)theme.bg else Color(0xfa121416))){
        Divider()
        Row(Modifier.fillMaxWidth().padding(horizontal=8.dp,vertical=7.dp)){
            listOf("Today","Train","Body","Nutrition","Profile").forEachIndexed { i,label->
                val color=if(c.page==i)theme.accent else Sub
                Column(Modifier.weight(1f).height(51.dp).clickable { c.go(i,if(c.page==i)c.tab else c.lastTab[i]?:0) },horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                    Icon(listOf("House","Dumbbell","Activity","Apple","User")[i],22,color)
                    Gap(4);Txt(label,12,color=color)
                }
            }
        }
    }
}
@Composable fun Photo(n:Int,intro:Boolean=false,modifier:Modifier){
    val img=painterResource(listOf(R.drawable.bg0,R.drawable.bg1,R.drawable.bg2,R.drawable.bg3)[n])
    val offset=with(LocalDensity.current){48.dp.roundToPx()}
    val align=remember(n,intro,offset){Alignment { size,space,_->
        val dx=space.width-size.width
        IntOffset(when{intro->dx/2;n==0->(dx*.42f).roundToInt()+offset;else->(dx*.8f).roundToInt()},(space.height-size.height)/2)
    }}
    Box(modifier.background(Color(0xff080909))){
        Image(img,null,Modifier.fillMaxSize(),contentScale=if(n==0&&!intro)ContentScale.FillHeight else ContentScale.Crop,alignment=align)
        val shade=if(intro)Brush.horizontalGradient(0f to Color(0xec090a0a),.52f to Color(0x8c090a0a),1f to Color.Transparent)
            else Brush.horizontalGradient(0f to Color(0xe808090a),.34f to Color(0x9c08090a),.82f to Color(0x0008090a))
        Box(Modifier.fillMaxSize().background(shade))
        if(!intro)Box(Modifier.fillMaxSize().background(Brush.verticalGradient(.4f to Color.Transparent,1f to Color(0x9908090a))))
    }
}
@Composable fun Setup(edit:Boolean=false){
    val c=app
    var date by remember { mutableStateOf(if(edit)c.s.plan.first().date else "") }
    val size=(LocalConfiguration.current.screenWidthDp*.085).roundToInt().coerceIn(32,43)
    Gap(10)
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))){
        DarkSurface {
        Photo(0,true,Modifier.matchParentSize())
        Column(Modifier.padding(21.dp)){
            Eyebrow("REPFORM · 30 WORKOUTS");Gap(7)
            Txt("YOUR PROGRAM",size,true,font=display,line=size*1.05f,spacing=-size*.025f)
            Gap(7);Txt("Push, pull, legs & mobility",14,line=22f)
        }
        }
    }
    if(!edit)Link("Language · भाषा · ভাষা"){c.open("Language"){LanguageSettings()}}
    Gap(18);DateBox(date,"Start date"){date=it};Gap(13)
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        listOf("Today","Tomorrow","Next Monday").forEachIndexed { i,name->
            Chip(name){date=today().add(if(i==2)8-LocalDate.now().dayOfWeek.value else i)}
        }
    }
    Gap(13)
    if(date.isBlank())Txt("Choose the date of your first push workout. You can move it later from Profile.",14,color=Sub,line=22f,modifier=Modifier.padding(vertical=5.dp))
    else {
        Detail("Day 1 · Push",date.date("EEE, d MMM yyyy"),true)
        Detail("Day 30 · Pull",date.add(29).date("EEE, d MMM yyyy"),true)
    }
    Wide(if(edit)"Update dates" else "Confirm start date",enabled=date.isNotEmpty()){
        if(edit)c.s.plan.forEachIndexed { index,p->p.date=date.add(index) } else c.s.plan=cycle(date)
        c.s.startConfirmed=true;c.save();c.go(0);c.updates.automatic()
    }
    if(!edit){
        Link("Personalize plan & equipment","SlidersHorizontal"){c.personalize(date.ifBlank {today()})}
        Link("Bring my own routine","ListChecks"){c.activityOnly(true)}
        Link("Just track activity","Footprints"){c.activityOnly(false)}
        Link("Try a sample workout","Play"){c.sampleSet()}
    }
    if(!edit){Gap(12);Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center){Link("Restore an existing backup","Upload"){c.restore()}}}
}
@Composable fun Home(){
    val c=app
    val s=c.s
    if(s.trackOnly){Unscheduled();return}
    val i=c.idx
    val plan=s.plan[i]
    val n=plan.type
    val done=s.done(i)
    val active=s.active?.takeIf { it.i==i }
    val preview=i!=s.current() || c.calendarReturn!=null
    val list=remember(i,c.revision){s.lineup(i)}
    val customized=i in s.dayRoutines || n in s.routines || plan.named!=null
    val base=i-i%30
    val count=s.sessions.count { it.i in base until base+30 }
    val width=LocalConfiguration.current.screenWidthDp
    val title=when{
        s.prefs.name!=""->"Hi, "+s.prefs.name
        preview->"Workout preview"
        plan.date>today() && s.split.getOrNull(LocalDate.now().dayOfWeek.value-1)==-1->"Rest day · Up next"
        done!=null->"Program complete"
        active!=null->"In progress"
        plan.date>today()->"Up next"
        plan.date<today()->"Continue training"
        else->"Today’s training"
    }
    Row(Modifier.fillMaxWidth().padding(top=20.dp,bottom=14.dp),verticalAlignment=Alignment.CenterVertically){
        Txt(title,23,true,modifier=Modifier.weight(1f),spacing=-1.28f,line=29.2f)
        if(c.calendarReturn!=null)Link("Back to calendar"){c.onBackPressedDispatcher.onBackPressed()}
        else if(preview)Link("Back to today"){c.idx=s.current()}
        else if(width>365)Txt(plan.date.date("EEEE, d MMMM"),12,color=Sub,spacing=-.24f,modifier=Modifier.offset(y=4.dp))
    }
    val swipe=Modifier.daySwipe { c.idx=(c.idx+it).coerceIn(s.plan.indices) }
    val restDay=!preview && active==null && done==null && plan.date>today() && i !in s.retired
    if(!preview){
        val completed=s.trainingLog().filter {it.date==today() && it.i!=-1}
        completed.lastOrNull()?.let {last->
            Entry("CircleCheck","Today · "+completed.sumOf {it.logged().size}.quantity("set"),
                completed.sumOf {it.volume()}.fmt()+" kg · Review "+last.label(s),first=true){c.review(last)}
        }
        MissedQueue()
    }
    for(card in s.dashboard(restDay,preview))key(card){
        when(card){
            "Workout"->{
                val size=(width*.14f).roundToInt().coerceIn(52,68)
                Box(Modifier.fillMaxWidth().heightIn(min=254.dp).clip(shape).border(1.dp,theme.line,shape).then(swipe),contentAlignment=Alignment.CenterStart){
                    DarkSurface {
                    Photo(n,modifier=Modifier.matchParentSize())
                    Column(Modifier.padding(horizontal=19.dp,vertical=22.dp)){
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Box(Modifier.size(23.dp,2.dp).background(theme.accent));Space(10)
                            Eyebrow("DAY "+plan.num.pad());Space(5);Txt("/ 30",12,true,Color(0xffe4e5e6),spacing=1.4f)
                        }
                        Gap(7)
                        if(plan.named!=null)Txt(plan.label,32,true,line=37f)
                        else Txt(if(n==3)"MOBILITY" else types[n].uppercase()+" DAY",size,true,modifier=Modifier.offset(x=(-3).dp),font=display,line=size*1.05f,spacing=-size*.025f)
                        val muscles=list.map { it.e.muscles.first() }.distinct().take(3).joinToString(" · ")
                        Gap(6);Txt(if(customized)muscles else focuses[n],14,color=Color(0xffe5e5e6))
                        Gap(13)
                        val gray=Color(0xffd3d5d8)
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Icon("Clock3",15,gray);Space(5)
                            val estimate=s.estimate(list.map {Move(it.id,it.sets,it.lo,it.hi,it.rest)})
                            Txt("~${(estimate+59)/60} min",13,color=gray);Space(10)
                            Box(Modifier.size(4.dp).background(Sub,CircleShape));Space(10)
                            Icon("Dumbbell",15,gray);Space(5);Txt(list.size.quantity("exercise"),13,color=gray)
                        }
                        Gap(6)
                        Txt(listOfNotNull(s.locationName(),if(s.prefs.body)"Bodyweight swaps" else null,if(s.prefs.order && !customized)"Plate order" else null,
                            if(plan.date==today() && s.day().level()>0)"Readiness adjustment" else null).joinToString(" · "),13,color=gray)
                        Gap(10)
                        Btn(if(i in s.retired)"Reopen skipped day" else if(done!=null)"Review workout" else if(active!=null)"Resume workout" else if(restDay)"Start early" else "Start workout",icon=if(done!=null)"ChartColumn" else "Play",start=true){c.start(i)}
                    }
                    }
                }
                Gap(12)
            }
            "Steps"->{
                QuickWalk()
                if(restDay){
                    Entry("HeartPulse","Recovery check-in","Up next · "+plan.date.date("EEE d MMM yyyy"),first=true){c.log("sleep")}
                    Gap(10)
                }
            }
            "Quick actions"->{
                QuickEntries()
                Link("Partner training","Dumbbell"){c.partners()}
                Flex {
                    Link("Empty workout","Plus"){c.freeWorkout()}
                    Link("My routines","ListChecks"){c.savedList()}
                }
                Gap(14)
            }
            "Schedule"->{
                Box(Modifier.fillMaxWidth().clip(shape).background(theme.panel).border(1.dp,theme.line,shape).padding(horizontal=16.dp,vertical=15.dp)){
                    Column {
                        Row(verticalAlignment=Alignment.CenterVertically){
                            H("30 workouts",size=if(width<=365)15 else 16);Space(10);Link("View plan"){c.go(1)}
                        }
                        Gap(5);Txt("$count / 30 completed"+if(s.prefs.quiet)"" else " · ${s.streak()} planned in a row",13,color=Sub);Gap(10);Divider();Gap(8)
                        val start=i-(i-base)%7
                        Row(Modifier.fillMaxWidth().then(swipe),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                            for(j in start until min(base+30,start+7)){
                                val selected=i==j
                                val logged=s.done(j)!=null
                                val color=if(selected)Dark else if(logged)theme.accent else Ink
                                Column(Modifier.weight(1f).heightIn(min=48.dp).clip(soft)
                                    .background(if(selected)theme.accent else if(logged)theme.accent.copy(.12f) else Color.Transparent)
                                    .semantics {
                                        val status=when {logged->"Completed";j in s.retired->"Skipped";s.plan[j].date<today()->"Missed";else->"Planned"}
                                        contentDescription="${s.plan[j].date} · ${s.plan[j].label} · $status".localLabel(s.prefs.language)
                                        this.selected=selected
                                    }.clickable { c.idx=j }.padding(vertical=6.dp),horizontalAlignment=Alignment.CenterHorizontally){
                                    Txt(s.plan[j].date.date("EEE"),12,color=if(selected)Dark else Sub,line=18f)
                                    Gap(1);if(logged)Icon("Check",19,color) else Txt(s.plan[j].date.date("d"),15,true,color)
                                }
                            }
                        }
                    }
                    Box(Modifier.align(Alignment.TopEnd).padding(top=3.dp)){Ring(count/30f,label="${(count*100/30f).roundToInt()}%")}
                }
                Gap(14)
                if(count==30)Entry("CalendarRange","Build your next 30 workouts","Use your performance history",first=true){c.generate()}
                else if(count+(base until base+30).count {it in s.retired}==30)Link("Plan next cycle"){c.generate()}
                if(!preview&&plan.date!=today()&&done==null&&active==null){
                    val future=plan.date>today()
                    Entry("CalendarDays",if(future)"Next up · "+plan.date.date() else "Pick up where you left off",
                        if(future)"Follow your schedule or change the date" else "Scheduled for ${plan.date.date()} · Shift remaining days",first=true){c.schedule(i)}
                }
            }
            "Lineup"->{
                if(done==null&&active==null&&s.day().level()==2)Entry("HeartPulse","Take it easy today","One set per move suggested. Rest if needed.",first=true){c.log("sleep")}
                Flex {
                    H("Workout lineup",size=18)
                    if(done==null && active==null)Link("Edit day","Pencil"){c.editRoutine(n,i)}
                    else Link("Exercise library",if(width>365)"BookOpen" else ""){c.go(1,1)}
                }
                Gap(10)
                Column(Modifier.fillMaxWidth().clip(shape).background(theme.panel).border(1.dp,theme.line,shape).padding(horizontal=14.dp)){
                    list.forEachIndexed { j,x->
                        if(j>0)Divider()
                        val logged=(done?:active)?.sets(x)?.count { !it.skip }?:0
                        Row(Modifier.fillMaxWidth().heightIn(min=82.dp).clickable(onClickLabel="View ${x.e.name}") {c.info(x.e,x)}.padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically){
                            Thumb(x.id);Space(11)
                            Column(Modifier.weight(1f)){
                                Txt(x.e.name,15,true);Gap(1)
                                x.prescription?.let {m->if(m.section!=null || m.optional)Txt((m.section?:"Main work")+if(m.optional)" · Optional" else "",12,color=Sub)}
                            Txt("${x.sets} ${if(x.sets==1)"set" else "sets"} × ${x.range()}",13,color=Sub,line=19f)
                                Txt(if(logged>0)"$logged/${x.sets} logged" else x.weight(),13,color=Sub,line=18.6f)
                            }
                            Space(11);Icon("ChevronRight",18)
                        }
                    }
                    Entry("Footprints",if(n==3)"Comfortable walk" else "Brisk walk","${walks[n]} min · Separate from lifting time","Plus"){c.log("cardio")}
                    if(done==null && active==null)Entry("BookOpen","Exercise library"){c.go(1,1)}
                }
            }
            "Check-in"->{Gap(14);CheckIn();Gap(18)}
            "Recovery"->{
                Panel("Recovery"){
                    val d=s.day()
                    Entry("HeartPulse",if(d.energy==null)"How do you feel?" else listOf("Feeling ready","Maintain your load","Keep it light")[d.level()],
                        d.energy?.let { "$it energy · ${d.sore} soreness" }?:"Check in before training",first=true){c.log("sleep")}
                    Entry("Activity","Muscle workload","Last 72 hours"){c.recovery()}
                }
            }
            "Habits"->{Gap(18);Panel("Daily habits"){Habits()}}
            else->ExtraToday(card)
        }
    }
    if(!preview)Link("Customize Today","SlidersHorizontal"){c.customToday()}
}
@Composable fun Habits(){
    val c=app
    val d=c.s.day()
    PersonalHabits()
    listOf("Warm up before lifting","Eat regular, balanced meals","Take a movement break","Wind down before bed").forEachIndexed { i,name->
        val on=d.habits()[i]
        Row(Modifier.fillMaxWidth().clickable {d.toggle(i);c.save()}.padding(vertical=10.dp),verticalAlignment=Alignment.CenterVertically){
            Icon(if(on)"CircleCheck" else "Circle",19,if(on)theme.accent else Ink);Space(11)
            BasicText(name,style=TextStyle(fontFamily=regular,fontSize=15.sp,color=if(on)Sub else Ink,textDecoration=if(on)TextDecoration.LineThrough else null))
        }
    }
}
@Composable fun CheckIn(){
    val c=app
    val s=c.s
    val d=s.day()
    val type=s.plan[(s.active?.takeIf {it.i>=0}?:s.sessions.lastOrNull { it.date==today() })?.i?:s.plan.indexOfFirst {it.date==today()}.takeIf{it>=0}?:s.current()].type
    Panel("Daily check-in",right={Link("","ListChecks"){c.open("Daily habits"){Habits()}}}){
        val values=listOf(d.weight?.let { it.fmt()+" kg" }?:"Log weight","${d.water} ml","${d.minutes(true)} / ${walks[type]} min",d.sleep?.let{it.fmt()+" h"}?:"Log sleep")
        listOf("Weight","Water","Walking","Sleep").forEachIndexed { i,name->
            val color=Color(listOf(0xffb1a2ff,0xff67befb,0xfffdb375,0xffeb9dcc)[i])
            if(i>0)Divider()
            Row(Modifier.height(64.dp).fillMaxWidth().clickable { c.log(listOf("weight","water","cardio","sleep")[i]) },verticalAlignment=Alignment.CenterVertically){
                Box(Modifier.size(34.dp).background(color.copy(.11f),soft),contentAlignment=Alignment.Center){Icon(listOf("Scale","Droplets","Footprints","Moon")[i],19,color)}
                Space(10);Txt(name,15,true,modifier=Modifier.weight(1f));Txt(values[i],14,color=Sub);Space(10)
                Box(Modifier.size(30.dp).background(theme.chip,CircleShape),contentAlignment=Alignment.Center){Icon("Plus",16)}
            }
        }
        WalkControls()
        val last=s.measurements("weight").lastOrNull()
        if(last!=null&&d.weight==null)Detail("Latest · "+last.first.date(),last.second.fmt()+" kg")
        if(s.week("weight").isNotEmpty())Detail("7-day average",s.week("weight").mean("kg"))
    }
}
