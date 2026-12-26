package com.repform.app

import android.util.AtomicFile
import androidx.compose.runtime.*
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*
import java.io.File
import java.security.SecureRandom
import java.time.*
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.*

private const val prefix="Repform-locked-1."
private fun cipher(password:String,salt:ByteArray,iv:ByteArray,mode:Int):Cipher {
    val spec=PBEKeySpec(password.toCharArray(),salt,600000,256)
    val key=try {SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded}
        finally {spec.clearPassword()}
    return Cipher.getInstance("AES/GCM/NoPadding").apply {
        init(mode,SecretKeySpec(key,"AES"),GCMParameterSpec(128,iv))
        updateAAD(prefix.toByteArray())
    }
}
internal fun protect(json:String,password:String):String {
    val rng=SecureRandom()
    val salt=ByteArray(16).also(rng::nextBytes)
    val iv=ByteArray(12).also(rng::nextBytes)
    val bytes=cipher(password,salt,iv,Cipher.ENCRYPT_MODE).doFinal(json.toByteArray())
    return prefix+Base64.getEncoder().encodeToString(salt+iv+bytes)
}
internal fun unlock(text:String,password:String):String {
    require(text.startsWith(prefix))
    val b=Base64.getDecoder().decode(text.substring(prefix.length))
    require(b.size>=44)
    return cipher(password,b.copyOfRange(0,16),b.copyOfRange(16,28),Cipher.DECRYPT_MODE)
        .doFinal(b,28,b.size-28).decodeToString()
}
internal fun portable(json:String,photos:Boolean,notes:Boolean):String {
    val copy=backup(json)
    if(!photos)copy.pics.clear()
    if(!notes){
        copy.cues.clear()
        copy.noteHistory.clear()
        for(session in copy.sessions+copy.quickLogs+listOfNotNull(copy.active)){
            session.notes=""
            for(item in session.items+session.log)item.note=null
        }
        for(day in copy.days.values)day.cardio.replaceAll {it.copy(note=null)}
    }
    return gson.toJson(copy)
}

private val MainActivity.options get()=getSharedPreferences("recovery",0)
internal fun MainActivity.automaticCopies()=options.getBoolean("daily",false)
private val MainActivity.folder get()=File(noBackupFilesDir,"recovery")
private fun File.verifiedCopy(text:String){
    backup(text)
    val file=AtomicFile(this)
    val stream=file.startWrite()
    try {stream.write(text.toByteArray());file.finishWrite(stream)}
    catch(e:Exception){file.failWrite(stream);throw e}
    check(file.readFully().decodeToString()==text)
}
// Called only from the serial disk writer.
internal fun MainActivity.dailyCopy(json:String){
    val date=LocalDate.now()
    val f=File(folder,"day-"+date.dayOfWeek.value)
    if(!f.exists() || Instant.ofEpochMilli(f.lastModified()).atZone(ZoneId.systemDefault()).toLocalDate()!=date)
        f.verifiedCopy(json)
}
fun MainActivity.backups()=open("Backups"){
    var daily by remember {mutableStateOf(automaticCopies())}
    Tick("Automatic daily copies",daily){
        daily=it
        options.edit().putBoolean("daily",it).apply()
        if(it)save()
    }
    Note("First save each day · seven weekday slots. Local copies include photos and notes. Turning this off keeps existing copies. Uninstalling removes them.")
    Wide("Browse local copies",primary=false){
        open("Local copies"){
            val files=folder.listFiles().orEmpty().filter {it.name.matches(Regex("day-[1-7]|rollback"))}.sortedByDescending {it.lastModified()}
            if(files.isEmpty())Note("No local copies yet.")
            files.forEachIndexed {i,f->
                val date=Instant.ofEpochMilli(f.lastModified()).atZone(ZoneId.systemDefault()).toLocalDateTime().withNano(0).toString().replace('T',' ')
                Entry("Upload",if(f.name=="rollback")"Before last restore" else "Daily backup","$date · ${f.length()/1024} KB · Tap to verify",first=i==0){
                    lifecycleScope.launch {
                        val text=withContext(Dispatchers.IO){runCatching {writer.submit<String>{AtomicFile(f).readFully().decodeToString()}.get()}.getOrNull()}
                        if(text==null)msg("Cannot read copy") else previewFile(text)
                    }
                }
            }
        }
    }
    Gap(16)
    H("Move to another phone")
    Note("Keep the file somewhere safe. Test it with Restore backup and cancel at the preview. Forgotten passwords cannot be recovered.")
    var photos by remember {mutableStateOf(false)}
    var notes by remember {mutableStateOf(true)}
    var locked by remember {mutableStateOf(true)}
    Tick("Include progress photos",photos){photos=it}
    Tick("Include workout, set and activity notes and cues",notes){notes=it}
    Tick("Password protection",locked){locked=it}
    var password by remember {mutableStateOf("")}
    var repeat by remember {mutableStateOf("")}
    var busy by remember {mutableStateOf(false)}
    if(locked){
        Input("Password · 12–100 characters",password,password=true){password=it}
        Input("Repeat password",repeat,password=true){repeat=it}
    }else Note("Anyone with this JSON file can read the included personal data.")
    Gap(12)
    Wide(if(busy)"Preparing…" else if(locked)"Export protected copy" else "Export plain JSON","Download",
        enabled=!busy && (!locked || (password.length>=12 && password==repeat))){
        busy=true
        val key=if(locked)password else null
        val withPhotos=photos
        val withNotes=notes
        val json=gson.toJson(s)
        val owner=modals.last()
        lifecycleScope.launch {
            val result=withContext(Dispatchers.Default){runCatching {
                val text=portable(json,withPhotos,withNotes)
                if(key==null)text else protect(text,key)
            }.getOrNull()}
            busy=false
            if(owner!==modals.lastOrNull())return@launch
            if(result==null)msg("Export failed validation. Your data is unchanged.")
            else {password="";repeat="";export("backup-"+today()+if(key==null)".json" else ".repform",result)}
        }
    }
}

internal fun MainActivity.previewFile(text:String){
    if(!text.startsWith(prefix)){
        lifecycleScope.launch {
            val candidate=withContext(Dispatchers.Default){runCatching {backup(text)}.getOrNull()}
            if(candidate==null)msg("Invalid Repform backup. Your current data was kept.") else compareBackup(candidate)
        }
        return
    }
    open("Unlock backup"){
        var password by remember {mutableStateOf("")}
        var busy by remember {mutableStateOf(false)}
        Input("Backup password",password,password=true){password=it}
        Gap(12)
        Wide(if(busy)"Checking…" else "Verify and compare",enabled=password.isNotEmpty()&&!busy){
            busy=true
            val key=password
            val owner=modals.last()
            lifecycleScope.launch {
                val candidate=withContext(Dispatchers.Default){runCatching {backup(unlock(text,key))}.getOrNull()}
                busy=false
                if(owner!==modals.lastOrNull())return@launch
                if(candidate==null)msg("Incorrect password or damaged backup. Try another copy.")
                else {back();compareBackup(candidate)}
            }
        }
    }
}
private fun MainActivity.compareBackup(candidate:Store)=open("Verified backup"){
    fun summary(data:Store)=with(data){
        "${sessions.size} planned workouts · ${quickLogs.size} extra logs · ${days.size} days · ${pics.size} photos\n"+
        "${plan.first().date} to ${plan.last().date} · ${savedRoutines.size} named routines · ${custom.size} weights\n"+
        "${prefs.name.ifBlank {"No name"}} · ${prefs.height} cm · ${prefs.rest}s rest · alarm ${prefs.alarm.ifBlank {"off"}}"
    }
    H("On this phone");Note(summary(s))
    H("Incoming");Note(summary(candidate))
    Note("Replace all records and settings? This saves your current data, including photos, in the local rollback slot, replacing the previous rollback.")
    var busy by remember {mutableStateOf(false)}
    if(WalkService.current!=null)Note("Finish your tracked walk first.")
    Wide(if(busy)"Saving rollback…" else "Replace and keep rollback","Upload",enabled=!busy && WalkService.current==null){
        busy=true
        val owner=modals.last()
        val rev=revision
        val json=gson.toJson(s)
        lifecycleScope.launch {
            val ok=withContext(Dispatchers.IO){runCatching {writer.submit {File(folder,"rollback").verifiedCopy(json)}.get()}.isSuccess}
            busy=false
            if(owner!==modals.lastOrNull())return@launch
            if(!ok || revision!=rev)msg("Could not preserve current data. Restore cancelled.")
            else {s=candidate;s.activateLibrary();s.startConfirmed=true;save();go(0)}
        }
    }
    Wide("Cancel",primary=false,enabled=!busy){back()}
}
