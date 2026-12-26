package com.repform.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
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

import android.Manifest
import android.content.Intent
import android.os.*
import android.media.AudioManager
import android.media.ToneGenerator
import android.speech.tts.TextToSpeech
import android.util.AtomicFile
import android.widget.Toast
import androidx.activity.*
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.compose.ui.window.*
import kotlinx.coroutines.*
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors

class Modal(val title:String,val stage:Boolean,val body:@Composable ()->Unit){
    var edited=false
    val scroll=ScrollState(0)
    internal val fields=mutableStateListOf<androidx.compose.ui.focus.FocusRequester>()
    internal val submits=mutableStateListOf<State<FormSubmit>>()
}
val LocalSheet=compositionLocalOf<Modal?> {null}
internal val writer=Executors.newSingleThreadExecutor()
class MainActivity:ComponentActivity() {
    internal var photosUnlocked by mutableStateOf(false)
    internal var appLocked by mutableStateOf(true)
    internal var authCallback:(()->Unit)?=null
    internal val credential=registerForActivityResult(StartActivityForResult()){authenticated(it.resultCode==RESULT_OK)}
    lateinit var s:Store
    internal val bootNumber by lazy {readBootNumber()}
    var revision by mutableIntStateOf(0)
    var saving by mutableStateOf(false)
    var failedWrite by mutableStateOf(false)
    private var saveNumber=0L
    var page by mutableIntStateOf(0)
    var tab by mutableIntStateOf(0)
    var idx by mutableIntStateOf(0)
    var foodDate by mutableStateOf(today())
    var tick by mutableLongStateOf(now())
    val healthSteps=mutableStateMapOf<String,Pair<Long,Long>>()
    internal var syncing by mutableStateOf(false)
    internal var syncQueued=false
    var preferHealth by mutableStateOf(false)
    var fullscreen by mutableStateOf(false)
    val modals=mutableStateListOf<Modal>()
    val pageScroll=mutableMapOf<Pair<Int,Int>,ScrollState>()
    val lastTab=mutableMapOf<Int,Int>()
    val libraryFilters=mutableStateMapOf<String,String>()
    var historyQuery by mutableStateOf("")
    var weightQuery by mutableStateOf("")
    var weightFilter by mutableIntStateOf(0)
    val libraryQuery=mutableStateOf("")
    val libraryFilter=mutableIntStateOf(0)
    var calendarReturn by mutableStateOf<Modal?>(null)
    val updates=Updater(this)
    val healthPermission=registerForActivityResult(RequestPermission()){allowed->
        if(allowed)msg("Access granted. Tap Read or Sync to continue.")
        else if(::s.isInitialized)permissionHelp("Health Connect access was denied. Local logs still work. You can manage individual permissions from Profile → Health Connect.")
        revision++
    }
    val alarmPermission=registerForActivityResult(RequestPermission()){allowed->
        if(allowed && ::s.isInitialized){reconcileRest();syncRest(restart=true);WorkoutControls.show(this)}
        if(!allowed && ::s.isInitialized)permissionHelp("Notifications are off. Workout timers remain visible in Repform, but background alerts may be silent.")
        revision++
    }
    private val data by lazy { AtomicFile(File(filesDir,"repform.json")) }
    private var widget:WidgetView?=null
    private var tone:ToneGenerator?=null
    private var toneLevel=-1
    private val lastCount=mutableMapOf<String,String>()
    private var lastPhase=""
    var voice:TextToSpeech?=null
    private var pendingCard:android.graphics.Bitmap?=null
    private val cardFile=registerForActivityResult(CreateDocument("image/png")){uri->
        val image=pendingCard
        pendingCard=null
        if(uri!=null && image==null)msg("Reopen the card to save it again.")
        if(uri!=null && image!=null)lifecycleScope.launch {
            val ok=withContext(Dispatchers.IO){runCatching {
                requireNotNull(contentResolver.openOutputStream(uri,"wt")).use {
                    image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)
                }
            }.getOrDefault(false)}
            msg(if(ok)"Image saved" else "Could not save image")
        }
    }
    internal fun saveCard(image:android.graphics.Bitmap,name:String){
        pendingCard=image
        cardFile.launch("Repform-$name")
    }
    private var output:String?=null
    private val exportFile=registerForActivityResult(CreateDocument("*/*")){ uri->
        val text=output
        if(uri!=null && text!=null)lifecycleScope.launch {
            val copy=text.startsWith("Repform-locked-1.") || text.startsWith("{")
            val status=withContext(Dispatchers.IO){
                val ok=runCatching {requireNotNull(contentResolver.openOutputStream(uri,"wt")).bufferedWriter().use {it.write(text)}}.isSuccess
                if(!ok)"Write failed"
                else if(!copy)"Saved"
                else {
                    val verified=runCatching {requireNotNull(contentResolver.openInputStream(uri)).bufferedReader().use {it.readText()==text}}.getOrNull()
                    val message=when(verified){true->"Verified";false->"Verification failed";null->"Saved · unable to verify"}
                    getSharedPreferences("recovery",0).edit().putLong("exportTime",now()).putLong("bytes",text.toByteArray().size.toLong())
                        .putString("provider",uri.authority).putString("status",message)
                        .apply {if(verified==true)putLong("verifiedTime",now())}.apply()
                    message
                }
            }
            revision++
            msg(status)
        }
        output=null
    }
    private var referenceId:String?=null
    internal val videoPair=registerForActivityResult(OpenMultipleDocuments()){uris->
        if(uris.size==2)compareVideos(uris) else if(uris.isNotEmpty())msg("Select exactly two clips")
    }
    private val mediaPicker=registerForActivityResult(OpenDocument()){uri->
        val id=referenceId
        referenceId=null
        if(id!=null && uri!=null)replaceMedia(id,uri)
    }
    internal fun pickReference(id:String){
        referenceId=id
        mediaPicker.launch(arrayOf("image/*","video/*"))
    }
    private val importFile=registerForActivityResult(OpenDocument()){ uri-> if(uri!=null)lifecycleScope.launch {
        val text=withContext(Dispatchers.IO){runCatching {
            requireNotNull(contentResolver.openInputStream(uri)).bufferedReader().use { it.readText() }
        }.getOrNull()}
        if(text==null)msg("Cannot read this file. Choose another copy.") else previewFile(text)
    }}
    private val photoFiles by lazy {PhotoFiles(File(filesDir,"progress-photos"))}
    internal var scanCode=""
    internal val scanPermission=registerForActivityResult(RequestPermission()){allowed->
        if(allowed)privateCamera(true) else permissionHelp("Choose a label image or enter the values manually.")
    }
    internal val scanPicker=registerForActivityResult(GetContent()){uri->if(uri!=null)scanUri(uri)}
    private val camera=registerForActivityResult(RequestPermission()){allowed->
        if(allowed)privateCamera() else permissionHelp("Camera access is optional. Choose an existing photo instead.")
    }
    internal fun cameraPreview(){
        if(checkSelfPermission(Manifest.permission.CAMERA)==android.content.pm.PackageManager.PERMISSION_GRANTED)privateCamera()
        else camera.launch(Manifest.permission.CAMERA)
    }
    private val photo=registerForActivityResult(GetContent()){ uri->if(uri!=null)lifecycleScope.launch {
        val pic=withContext(Dispatchers.IO){ runCatching { readPhoto(uri) }.getOrNull() }
        if(pic!=null)photoDetails(pic) else msg("Choose a JPG, PNG or WebP image.")
    }}
    internal val microphone=registerForActivityResult(RequestPermission()){revision++;if(!it)permissionHelp("Voice entry requires microphone access.")}
    internal val dailyPermission=registerForActivityResult(RequestMultiplePermissions()){beginDayCount()}
    private val permissions=registerForActivityResult(RequestMultiplePermissions()){
        if(canTrack())startWalk() else if(::s.isInitialized)permissionHelp("Allow physical activity to count steps. Use a timer-only walk or log minutes manually without this permission.")
    }
    fun timerWalk(){
        if(s.timedWalk!=null || WalkService.current!=null || recoverInterruptedWalk())return
        s.timedWalk=Walk(now(),0,timerOnly=true,environment=s.walkMode,goal=s.walkGoal?.takeIf {it.unit=="Minutes"});save()
    }
    fun track(){
        if(s.timedWalk!=null || WalkService.current!=null || recoverInterruptedWalk())return
        if(stepSensor()==null){msg("No step sensor detected. Log minutes manually.");return}
        val needed=buildList {
            if(Build.VERSION.SDK_INT>=29 && !canTrack())add(Manifest.permission.ACTIVITY_RECOGNITION)
            if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if(needed.isEmpty())startWalk() else open("Count steps while walking"){
            Note("Motion access counts steps using the phone sensor. Notifications provide pause and stop controls while the screen is locked. No location access is needed.")
            Wide("Continue"){back();permissions.launch(needed.toTypedArray())}
            Link("Use a timer instead"){
                back()
                timerWalk()
            }
            Link("App settings"){systemSettings()}
        }
    }
    internal val sensorPermission=registerForActivityResult(RequestMultiplePermissions()){revision++}
    internal fun startWalk(gps:Boolean=false,heart:Boolean=false){
        runCatching { startForegroundService(Intent(this,WalkService::class.java).putExtra("goal",gson.toJson(s.walkGoal?.copy(stride=if(s.strideCm>0)s.strideCm else s.walkGoal?.stride?:0,
            level=if(s.prefs.sound)s.prefs.cueLevel else 0))).putExtra("gps",gps).putExtra("heart",heart).putExtra("mode",s.walkMode).putExtra("auto",s.autoPause)) }.onFailure {msg("Unable to start walk tracking")}
    }
    fun walkCommand(action:String){
        val w=s.timedWalk
        if(w==null){
            val active=WalkService.current?:return
            startService(walkIntent(active,action))
        }else{
            if(action==WalkService.STOP){
                val stop=if(w.paused>0)w.paused else now()
                val parts=w.parts(stop)
                for((date,x) in parts)s.day(date).cardio+=x
                walkSummary(w.date,if(parts.size==1)parts.first().second else w.entry(stop))
            }
            s.timedWalk=if(action==WalkService.TOGGLE)w.toggle() else null
            save()
        }
    }
    fun stopWalk()=walkCommand(WalkService.STOP)
    fun importWalks(){
        val storage=getSharedPreferences("walk",MODE_PRIVATE)
        for((key,json) in storage.all.filterKeys { it.startsWith("done.") }){
            val w=gson.fromJson(json as String,Walk::class.java)
            val stop=storage.getLong("end.${w.id}",now())
            val parts=w.parts(stop)
            val entry=if(parts.size==1)parts.first().second else w.entry(if(w.paused>0)w.paused else stop)
            var added=false
            for((date,x) in parts){
                val log=s.day(date).cardio
                if(log.none {it.walkId==x.walkId}){log+=x;added=true}
            }
            if(added && page!=5)walkSummary(w.date,entry)
            save {
                storage.edit().remove(key).remove("end.${w.id}").apply()
                runOnUiThread {if(!isDestroyed)msg("Walk saved · ${w.steps} steps · ${entry.durationLabel()}")}
            }
        }
    }
    fun export(name:String,text:String){output=text;exportFile.launch("Repform-$name")}
    fun restore()=importFile.launch(arrayOf("*/*"))
    fun addPhoto()=photo.launch("image/*")
    fun msg(text:String)=Toast.makeText(this,if(::s.isInitialized)text.localLabel(s.prefs.language) else text,Toast.LENGTH_SHORT).show()
    fun saveWithMessage(message:String)=save {runOnUiThread {if(!isDestroyed)msg(message)}}
    fun save(complete:()->Unit={}){
        val number=++saveNumber
        saving=true
        reconcileRest(persist=false)
        alignWorkoutClock()
        s.active?.measureRest(s.timer)
        revision++
        syncNoticeLanguage(s.prefs.language)
        syncAlarm()
        syncRest()
        WorkoutControls.show(this)
        val pending=SaveSnapshot(s)
        if(shielded("lock"))s.widgetPrivate=true
        val snapshot=s.widgetView(widgetWalks(),WalkService.current)
        writer.execute {
            runCatching {
                val json=photoFiles.index(pending)
                val stream=data.startWrite()
                val bytes=json.toByteArray()
                try {
                    stream.write(bytes)
                    stream.fd.sync()
                    data.finishWrite(stream)
                }catch(t:Throwable){data.failWrite(stream);throw t}
                check(data.baseFile.length()==bytes.size.toLong())
            }.onSuccess {
                runCatching {photoFiles.committed()}
                runOnUiThread {
                    if(!isDestroyed && saveNumber==number){
                        saving=false
                        failedWrite=false
                        syncOn("save")
                    }
                }
                complete()
                if(automaticCopies())runCatching { dailyCopy {PhotoWriter().json(pending)} }
                    .onFailure { runOnUiThread { msg("Automatic backup failed. Check storage and export manually.") } }
                if(widget!=snapshot){
                    widget=snapshot
                    applicationContext.refreshWidget(snapshot)
                }
            }.onFailure { runOnUiThread {
                if(!isDestroyed && saveNumber==number){
                    saving=false;failedWrite=true
                    msg("Changes not saved. Free storage and retry before closing Repform.")
                }
            } }
        }
    }
    fun open(title:String,stage:Boolean=false,content:@Composable ()->Unit){modals+=Modal(title,stage,content)}
    fun back(){if(modals.isNotEmpty())modals.removeAt(modals.lastIndex)}
    fun close(){modals.clear()}
    fun dismissSheet(all:Boolean=false){
        val top=modals.lastOrNull()?:return
        fun dismiss(){if(modals.lastOrNull()===top){if(all)close() else back()}}
        if(!top.edited && !(all && modals.size>1)){dismiss();return}
        android.app.AlertDialog.Builder(this)
            .setTitle(if(all && modals.size>1)"Close all screens?" else "Leave this screen?")
            .setMessage("Unsaved edits will be lost. Previously saved changes will stay.")
            .setNegativeButton("Keep editing",null)
            .setPositiveButton(if(all)"Close all" else "Go back"){_,_->dismiss()}.show()
    }
    fun go(p:Int,t:Int=0,i:Int=s.current()){
        lastTab[page]=tab
        calendarReturn=null
        close();page=p;tab=t;idx=i;foodDate=today();if(p!=5)fullscreen=false
    }
    @Suppress("DEPRECATION")
    fun vibrate(){
        val pattern=when(s.prefs.buzzStyle){
            "Double"->longArrayOf(0,55,100,55)
            "Long"->longArrayOf(0,240)
            else->longArrayOf(0,55)
        }
        getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createWaveform(pattern,-1))
    }
    internal fun speakCue(text:String){
        if(s.prefs.cueLevel==0)return
        val args=Bundle().apply {putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME,s.prefs.cueLevel/100f)}
        val engine=voice?:return
        val lang=s.prefs.language
        val code=languageCodes[lang]
        val local=engine.voices?.firstOrNull {!it.isNetworkConnectionRequired && it.locale.language==code}
        val english=engine.voices?.firstOrNull {!it.isNetworkConnectionRequired && it.locale.language=="en"}
        val chosen=local?:english?:return
        if(engine.voice!=chosen)engine.voice=chosen
        engine.takeIf {it.voice?.isNetworkConnectionRequired==false}
            ?.speak(if(local!=null)text.localLabel(lang) else text,TextToSpeech.QUEUE_FLUSH,args,"cue")
    }
    internal fun countdownCue(key:String,seconds:Double){
        if(!s.prefs.speakCountdown)return
        val left=kotlin.math.ceil(seconds).toInt()
        if(left !in 1..3 || lastCount[key.substringBefore("/")]=="$key/$left")return
        lastCount[key.substringBefore("/")]="$key/$left"
        speakCue(left.toString())
    }
    fun feedback(text:String,beat:Boolean=false,test:Boolean=false){
        val p=s.prefs
        if((test||p.sound) && toneLevel!=p.cueLevel){
            tone?.release()
            toneLevel=p.cueLevel
            tone=if(toneLevel==0)null else runCatching {ToneGenerator(AudioManager.STREAM_MUSIC,toneLevel)}.getOrNull()
        }
        if(test||p.sound)tone?.startTone(if(beat)ToneGenerator.TONE_PROP_BEEP else ToneGenerator.TONE_PROP_ACK,180)
        if(test||p.vibrate&&!beat)vibrate()
        if(test||p.voice)speakCue(text)

        if(!beat)msg(text)
    }
    fun updateClock(){
        if(!RestAlerts.foreground)return
        reconcileRest()
        if(alignWorkoutClock())save()
        checkpointWalk()
        s.timedWalk?.let {w->
            w.goal?.let {g->
                val at=g.progress(w,now())
                g.next(w.goalMark,at)?.let {label->
                    s.timedWalk=w.copy(goalMark=at);feedback(label);save()
                }
            }
        }
        for(t in s.allClocks()){
            if(t.paused || t.kind=="Stopwatch")continue
            val left=t.seconds()
            val phase=if(t===s.intervalClock)s.runningIntervals?.phase(left) else null
            val key=t.kind+"/"+t.start+"/"+phase?.first
            if(phase!=null && key!=lastPhase){
                lastPhase=key
                feedback(phase.first)
            }
            if(left>0){countdownCue(key,phase?.second?.toDouble()?:left);continue}
            s.stopClock(t)
            if(t.side!=0)s.active?.second=t.side==1
            if(t.kind!="Rest" || !wasDelivered(t))feedback(when {
                t.side==1->"Switch sides when ready"
                t.side==2->"Both sides timed. Log the set."
                else->t.kind+" complete"
            })
            save()
        }
        if(s.prefs.alarmDays.isEmpty() && s.prefs.alarm.isNotEmpty() && java.time.LocalTime.now().toString().take(5)==s.prefs.alarm && s.alerted!=today()){
            s.alerted=today();save();feedback("Time for your Repform check-in")
        }
    }
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        appLocked=shielded("lock");secureWindow()
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        fun asset(name:String)=assets.open("$name.json").bufferedReader().use { it.readText() }
        exercises=readExercises(asset("exercises"))+gymCatalog().associateBy {it.id}
        sourcedFoods=catalog(asset("food-sources"))
        foods=catalog(asset("foods"))+sourcedFoods.map {it.take(5)}
        @Suppress("UNCHECKED_CAST")
        icons=gson.fromJson(asset("icons"),Map::class.java) as Map<String,String>
        voice=TextToSpeech(this){ status->if(status==TextToSpeech.SUCCESS){
            voice?.voices?.firstOrNull { !it.isNetworkConnectionRequired&&it.locale.language==Locale.ENGLISH.language }?.let {voice?.voice=it}
        }}
        lifecycleScope.launch {
            s=withContext(Dispatchers.IO){
                writer.submit<Store>{ if(data.baseFile.exists())photoFiles.read(String(data.readFully())) else Store() }.get()
            }
            s.migrateClocks()
            s.activateLibrary()
            idx=s.current()
            syncNoticeLanguage(s.prefs.language)
            syncAlarm(restart=true)
            reconcileRest()
            if(alignWorkoutClock())save()
            syncRest(restart=true)
            WorkoutControls.show(this@MainActivity)
            recoverTimerWalk()
            page=if(s.active?.paused==0L)5 else 0
            checkLongGap()
            widgetAction(intent)
            recoverInterruptedWalk()
            setContent {
                revision
                val dark=androidx.compose.foundation.isSystemInDarkTheme()
                CompositionLocalProvider(LocalApp provides this@MainActivity,LocalPalette provides remember(revision,dark){Palette(s.prefs,dark)}){
                    WithLanguage(s.prefs.language){if(appLocked)LockScreen() else Repform()}
                }
            }
            if(s.startConfirmed){updates.automatic();syncOn("open")}
        }
    }
    override fun onNewIntent(intent:Intent){
        super.onNewIntent(intent)
        setIntent(intent)
        if(::s.isInitialized)widgetAction(intent)
    }
    override fun onResume(){
        super.onResume()
        RestAlerts.foreground=true
        if(::s.isInitialized){
            if(Build.VERSION.SDK_INT>=34 && checkSelfPermission(android.health.connect.HealthPermissions.READ_STEPS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
                healthSteps.clear();preferHealth=false
            }
            reconcileRest()
            if(alignWorkoutClock())save()
            if((s.timer?.deadline()?:0L)>now())syncRest(restart=true)
            checkLongGap()
            recoverInterruptedWalk()
            revision++
        }
    }
    override fun onStop(){
        if(modals.lastOrNull()?.title?.startsWith("Private history · ")==true)back()
        photosUnlocked=false
        if(shielded("lock") && shielded("auto"))appLocked=true
        super.onStop()
    }
    override fun onPause(){
        RestAlerts.foreground=false
        if(::s.isInitialized)checkpointWalk(true)
        super.onPause()
    }
    override fun onDestroy(){WorkoutControls.clear(this);voice?.shutdown();tone?.release();super.onDestroy()}
}

@Composable fun Repform(){
    val c=app
    val s=c.s
    val walk=WalkService.current?:s.timedWalk
    LaunchedEffect(WalkService.finished){c.importWalks()}
    LaunchedEffect(Unit){
        var date=today()
        while(isActive){
            if(safeToTick(c))c.tick=now()
            c.updateClock()
            if(date!=today()&&c.modals.isEmpty()&&c.page!=5){date=today();c.go(c.page,c.tab)}
            delay(350)
        }
    }
    val light=theme.light
    val view=LocalView.current
    SideEffect {
        view.keepScreenOn=c.page==5 && s.prefs.wake
        val insets=WindowInsetsControllerCompat(c.window,view)
        insets.isAppearanceLightStatusBars=light
        insets.isAppearanceLightNavigationBars=light
        if(c.fullscreen)insets.hide(WindowInsetsCompat.Type.systemBars()) else insets.show(WindowInsetsCompat.Type.systemBars())
    }
    BackHandler(c.calendarReturn!=null||c.page!=0||c.modals.isNotEmpty()||c.idx!=s.current()){
        when { c.modals.isNotEmpty()->c.dismissSheet();c.page==5->c.pause()
            c.calendarReturn!=null->{
                val prior=requireNotNull(c.calendarReturn)
                c.go(1);c.modals+=prior
            }
            else->c.go(0) }
    }
    Box(Modifier.fillMaxSize().background(theme.bg).systemBarsPadding().imePadding(),contentAlignment=Alignment.BottomCenter){
        if(!s.startConfirmed){
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xff212a1e),Color(0xff101315)))).padding(28.dp).blur(3.dp)){Logo(23)}
        }else {
            Column(Modifier.fillMaxSize(),horizontalAlignment=Alignment.CenterHorizontally){
                key(c.page,c.tab){
                    Column(Modifier.widthIn(max=652.dp).fillMaxWidth().weight(1f).verticalScroll(c.pageScroll.getOrPut(c.page to c.tab){ScrollState(0)})){
                        if(c.page!=5)Header()
                        Column(Modifier.fillMaxWidth().padding(horizontal=if(c.page==5)12.dp else 16.dp)){
                            when(c.page){0->Home();1->Training();2->Body();3->Nutrition();4->Profile();5->Player()}
                            Gap(if(c.page!=5&&(s.active!=null||s.hasClocks()||walk!=null))100 else 48)
                        }
                    }
                }
                if(c.page!=5)Navigation()
                    else if(s.compactLog)s.active?.takeIf {it.next()>=0}?.let {CompactDock(it)}
            }
            if(c.page!=5){
                Column(Modifier.padding(bottom=76.dp),horizontalAlignment=Alignment.CenterHorizontally){
                    if(walk!=null)Floating("Footprints",if(walk.paused!=0L)"Walk paused" else if(walk.timerOnly)"Walk timer" else "Walking · ${walk.steps} steps"){c.log("cardio")}
                    if(s.active!=null||s.hasClocks())MiniPlayer()
                }
            }
        }
        val modal=c.modals.lastOrNull()
        if(modal!=null || !s.startConfirmed)key(modal){Sheet(modal)}
        if(c.failedWrite){
            Flex(Modifier.align(Alignment.TopCenter).background(theme.panel).padding(horizontal=16.dp)){
                Txt("Unsaved changes · check storage",14,true,Red,Modifier.weight(1f))
                Link(if(c.saving)"Retrying…" else "Retry"){if(!c.saving)c.saveWithMessage("Saved")}
            }
        }else if(c.saving)Txt("Saving…",12,color=Sub,modifier=Modifier.align(Alignment.TopEnd).background(theme.panel,soft).padding(5.dp))
    }
}
fun safeToTick(c:MainActivity)=c.s.active!=null||c.s.hasClocks()||WalkService.current!=null||c.s.timedWalk!=null

@Composable fun Sheet(modal:Modal?){
    val c=app
    val stage=modal?.stage==true
    val initial=modal==null
    val radius=if(stage)RoundedCornerShape(0.dp) else RoundedCornerShape(topStart=22.dp,topEnd=22.dp)
    Box(Modifier.fillMaxSize().background(if(initial)Color(0x9c07090b) else Color(0xbb000000)).clickable(interactionSource=null,indication=null){ c.dismissSheet() },contentAlignment=Alignment.BottomCenter){
        Column(Modifier.widthIn(max=if(stage)1200.dp else 560.dp).fillMaxWidth()
            .then(if(stage)Modifier.fillMaxHeight() else Modifier.heightIn(max=(LocalConfiguration.current.screenHeightDp*(if(initial).96f else .91f)).dp))
            .clip(radius).background(theme.panel).border(1.dp,theme.line,radius)
            .clickable(interactionSource=null,indication=null){}.padding(horizontal=19.dp)){
            Row(Modifier.fillMaxWidth().padding(vertical=14.dp),verticalAlignment=Alignment.CenterVertically){
                if(c.modals.size>1){Round("ChevronLeft",label="Back one screen"){c.dismissSheet()};Space(12)}
                H(modal?.title?:"Choose your start date",Modifier.weight(1f),21)
                if(!initial)Round("X",label=if(c.modals.size>1)"Close all screens" else "Close"){c.dismissSheet(true)}
            }
            Column(Modifier.fillMaxWidth().weight(1f,fill=false).verticalScroll(modal?.scroll?:rememberScrollState()).padding(bottom=24.dp)){
                CompositionLocalProvider(LocalSheet provides modal){
                    if(modal==null)Setup() else modal.body()
                }
            }
            SubmitDock(modal)
        }
    }
}
