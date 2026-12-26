package com.repform.app

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.*

internal val languageCodes=listOf("en","hi","bn")
private val latin=Regex("[a-zA-Z]{2}")
private val numbers=Regex("[0-9]+(?:[.,:][0-9]+)*")
private val localScript=Regex("[\\u0900-\\u09ff]")
internal fun canTranslate(text:String)=text.length in 2..4096 && latin.containsMatchIn(text) &&
    !localScript.containsMatchIn(text) && !text.contains("://") && '@' !in text &&
    text !in languages && text !in setOf("Repform","REPFORM","Google Translate","ERASE","RESET")

// Keep numeric readouts and typed confirmation words intact.
internal fun safeTranslation(source:String,result:String):String{
    fun values(s:String)=numbers.findAll(s.map {c->c.digitToIntOrNull()?.digitToChar()?:c}.joinToString("")).map {it.value}.toList()
    if(result.isBlank() || values(source)!=values(result))return source
    if(listOf("ERASE","RESET").any {it in source && it !in result})return source
    return result
}

internal class LanguagePack(val language:Int):AutoCloseable{
    private val manager=RemoteModelManager.getInstance()
    private val code=languageCodes[language]
    private val model=TranslateRemoteModel.Builder(code).build()
    private var client by mutableStateOf<Translator?>(null)
    private var closed=false
    private val cache=android.util.LruCache<String,String>(384)
    var status by mutableStateOf("Checking pack")
        private set
    var originals by mutableStateOf(false)
    val installed get()=client!=null
    val busy get()=status in listOf("Checking pack","Downloading pack","Removing pack")

    private fun fail(){if(!closed)status="Could not update pack. Retry on Wi-Fi."}
    private fun ready(){
        if(closed)return
        client=Translation.getClient(TranslatorOptions.Builder().setSourceLanguage("en").setTargetLanguage(code).build())
        status="Offline pack ready"
    }
    fun check(){
        manager.isModelDownloaded(model).addOnSuccessListener {
            if(!closed){if(it)ready() else status="Bundled text only"}
        }.addOnFailureListener {fail()}
    }
    fun download(){
        status="Downloading pack"
        manager.download(model,DownloadConditions.Builder().requireWifi().build())
            .addOnSuccessListener {ready()}.addOnFailureListener {fail()}
    }
    fun remove(){
        status="Removing pack"
        release()
        manager.deleteDownloadedModel(model).addOnSuccessListener {if(!closed)status="Bundled text only"}
            .addOnFailureListener {if(!closed)check()}
    }
    private fun release(){
        client?.close()
        client=null
        cache.evictAll()
    }
    override fun close(){closed=true;release()}

    @Composable fun render(source:String):String{
        val translator=client?:return source
        if(originals || !canTranslate(source))return source
        var text by remember(translator,source){mutableStateOf(cache.get(source)?:source)}
        LaunchedEffect(translator,source){
            if(cache.get(source)==null && client===translator){
                translator.translate(source).addOnSuccessListener {value->
                    if(client===translator){
                        text=safeTranslation(source,value)
                        cache.put(source,text)
                    }
                }
            }
        }
        return text
    }
}

internal val LocalPack=staticCompositionLocalOf<LanguagePack?> {null}

@Composable internal fun WithLanguage(language:Int,content:@Composable ()->Unit){
    val pack=remember(language){if(language in 1..2)LanguagePack(language) else null}
    DisposableEffect(pack){pack?.check();onDispose {pack?.close()}}
    CompositionLocalProvider(LocalPack provides pack){
        Column(Modifier.fillMaxSize().background(theme.bg).statusBarsPadding()){
            if(pack?.installed==true){
                Row(Modifier.fillMaxWidth().background(Color.White)
                    .clickable {pack.originals=!pack.originals}.padding(8.dp),
                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceEvenly){
                    Image(painterResource(R.drawable.translation_badge),"Powered by Google Translate",
                        Modifier.widthIn(max=176.dp).height(13.dp))
                    BasicText((if(pack.originals)"Translate" else "Show original").localLabel(language),style=TextStyle(fontSize=13.sp,color=Color.Black))
                }
            }
            Box(Modifier.weight(1f)){content()}
        }
    }
}

@Composable internal fun localized(text:String):String{
    val language=app.s.prefs.language
    val bundled=remember(text,language){text.localLabel(language)}
    if(bundled!=text)return bundled
    return LocalPack.current?.render(text)?:text
}

@Composable internal fun PackSettings(){
    val c=app
    val pack=LocalPack.current?:return
    Note("Core text works offline. Download about 30 MB on Wi-Fi for additional on-device translations. Tap the top bar to see the original. Translations can be inaccurate.")
    Detail("Language pack",pack.status)
    if(!pack.busy){
        if(pack.installed)Link("Remove language pack"){pack.remove()}
        else Wide("Download on Wi-Fi"){pack.download()}
    }
    Link("Google Translate disclaimer"){
        runCatching {c.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://cloud.google.com/translate/attribution#disclaimer")))}
            .onFailure {c.msg("Open cloud.google.com/translate/attribution")}
    }
}
