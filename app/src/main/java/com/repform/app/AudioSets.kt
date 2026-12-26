package com.repform.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.*
import android.speech.*
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.annotation.RequiresApi
import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay

internal fun spokenSet(text:String,limit:Int,load:Double,weighted:Boolean,seconds:Boolean):Pair<Int,Double>?{
    val normalized=text.trim().lowercase().trimEnd('.').replace(" point ",".")
    val unit=if(seconds)"seconds?" else "reps?"
    val pattern=Regex("""(\d+)\s*(?:$unit)?(?:\s+(?:at\s+)?(\d+(?:\.\d+)?)\s*(?:kg|kilos?|kilograms?)?)?""")
    val match=pattern.matchEntire(normalized)?:return null
    val count=match.groupValues[1].toIntOrNull()?.takeIf {it in 1..limit}?:return null
    val kg=match.groups[2]?.value?.toDoubleOrNull()
    if(kg!=null && (!weighted || kg !in 0.0..100.0))return null
    return count to (kg?:load)
}

internal fun MainActivity.audioSets(a:Session)=open("Audio workout"){
    app.revision
    if(s.prefs.language!=0)Note("For English voice entry choose English under Profile → Language.")
    else if(Build.VERSION.SDK_INT<31 || !SpeechRecognizer.isOnDeviceRecognitionAvailable(this)){
        Note("This feature needs Android 12 or newer with on-device speech recognition. Use the manual set controls on this phone.")
    }else if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
        Note("Use the microphone for short on-device English set entries. Audio is not saved. No cloud recognition fallback.")
        Wide("Allow voice input"){microphone.launch(Manifest.permission.RECORD_AUDIO)}
    }else if(voice?.voice?.isNetworkConnectionRequired!=false || voice?.voice?.locale?.language!="en" || s.prefs.cueLevel==0){
        Note("Install an offline English voice and set cue volume above zero.")
    }else if(s.active===a && a.next()>=0)SpokenRounds(a) else Note("Review your finished sets.")
}

@RequiresApi(31)
@Composable private fun SpokenRounds(a:Session){
    val c=app
    val x=a.item
    val e=x.e
    val unit=if(e.sec)"seconds" else "reps"
    fun label(n:Int,kg:Double)="$n $unit"+if(e.gear>0)" at ${kg.fmt()} kilograms" else ""
    val tts=c.voice?:return
    val main=remember {Handler(Looper.getMainLooper())}
    var state by remember {mutableStateOf("Idle")}
    var running by remember {mutableStateOf(false)}
    var pending by remember(x,a.log.size){mutableStateOf<Pair<Int,Double>?>(null)}
    var prompt by remember {mutableStateOf("")}
    var round by remember {mutableIntStateOf(0)}
    var wait by remember {mutableIntStateOf(30)}
    Note("Keep Repform open. After the spoken prompt say a number, for example 10 reps at 8 kilos. Say confirm only after the readback, or retry. Say stop to leave audio mode. No set is saved on silence.")
    Choice("Seconds before each entry",wait.toString(),listOf("0","15","30","45","60","90","120")){wait=it.toInt()}
    Detail("Audio",state)
    if(prompt.isNotBlank())Note(prompt)
    if(a.second || x.otherCount!=null || c.s.hold!=null){Note("Finish holds and separate sides with manual controls.");return}
    if(!running){
        Wide("Start guided sets"){running=true;pending=null;round++}
        return
    }
    fun stop(reason:String){running=false;state=reason}
    fun result(words:String){
        if(!running || c.s.active!==a || a.item!==x)return
        val answer=words.lowercase().trim().trimEnd('.')
        val pair=pending
        when{
            answer=="stop"->stop("Stopped")
            pair!=null && answer=="confirm"->{
                if(c.s.timer!=null || !RestAlerts.foreground || c.appLocked){stop("Return to the set and retry");return}
                x.value=pair.first;x.kg=pair.second
                c.record(keepOpen=true);pending=null;round++
                if(a.next()<0)c.speakCue("All sets logged. Review the workout.")
            }
            pair!=null && answer=="retry"->{pending=null;round++}
            pair!=null->stop("Confirmation unclear. Set not saved.")
            else->{
                pending=spokenSet(answer,e.maxValue,x.kg,e.gear>0,e.sec)
                if(pending==null)stop("Could not parse that set. Try again.") else round++
            }
        }
    }
    val answer by rememberUpdatedState(::result)
    val recognizer=remember {runCatching {SpeechRecognizer.createOnDeviceSpeechRecognizer(c)}.getOrNull()}
    if(recognizer==null){Note("On-device recognition unavailable.");return}
    DisposableEffect(recognizer){
        val observer=LifecycleEventObserver {_,event->if(event==Lifecycle.Event.ON_PAUSE){recognizer.cancel();stop("Interrupted")}}
        c.lifecycle.addObserver(observer)
        recognizer.setRecognitionListener(object:RecognitionListener{
            override fun onReadyForSpeech(params:Bundle?){state="Listening"}
            override fun onBeginningOfSpeech(){}
            override fun onRmsChanged(rmsdB:Float){}
            override fun onBufferReceived(buffer:ByteArray?){}
            override fun onEndOfSpeech(){state="Checking"}
            override fun onError(error:Int){stop("Recognition failed ($error). Check offline English support.")}
            override fun onResults(results:Bundle?){answer(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty())}
            override fun onPartialResults(partialResults:Bundle?){}
            override fun onEvent(eventType:Int,params:Bundle?){}
        })
        onDispose {
            running=false;c.lifecycle.removeObserver(observer);recognizer.destroy()
            tts.setOnUtteranceProgressListener(null)
            if(a.next()>=0)tts.stop()
        }
    }
    LaunchedEffect(round){
        if(pending==null){
            state="Waiting for rest"
            while(c.s.timer!=null){if(c.s.timer?.paused==true){stop("Resume rest first");return@LaunchedEffect};delay(300)}
            state="Set in progress"
            c.speakCue(e.name+". Set ${a.sets(x).size+1}. Target "+label(x.value,x.kg)+". Start now.")
            delay(900)
            while(tts.isSpeaking)delay(150)
            delay(wait*1000L)
        }
        if(!running)return@LaunchedEffect
        val token="readback-$round"
        prompt=pending?.let {"${e.name}. "+label(it.first,it.second)+". Say confirm or retry."}?:"Say your completed $unit now."
        state="Speaking"
        tts.setOnUtteranceProgressListener(object:UtteranceProgressListener(){
            override fun onStart(id:String?){}
            override fun onError(id:String?){if(id==token)main.post {stop("Readback failed")}}
            override fun onDone(id:String?){
                if(id!=token)return
                main.post {
                    if(!running || !RestAlerts.foreground || c.appLocked || "readback-$round"!=id)return@post
                    runCatching {recognizer.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE,"en-US")
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM))}
                        .onFailure {stop("Cannot listen")}
                }
            }
        })
        val settings=Bundle().apply {putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME,c.s.prefs.cueLevel/100f)}
        if(tts.speak(prompt,TextToSpeech.QUEUE_FLUSH,settings,token)==TextToSpeech.ERROR)stop("Could not read back")
        delay(20000)
        if(state=="Speaking")stop("Audio interrupted")
    }
    Wide("Stop audio",primary=false){stop("Stopped")}
}
