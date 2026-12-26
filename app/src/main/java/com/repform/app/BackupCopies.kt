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
internal fun portable(json:String,photos:Boolean,notes:Boolean,journal:Boolean=false,sensors:Boolean=false,partners:Boolean=false):String {
    val copy=backup(json)
    if(!photos)copy.pics.clear()
    if(!journal)copy.journalEntries.clear()
    copy.healthImports.clear()
    if(!partners)copy.partnerBooks.clear()
    if(!sensors)for(day in copy.days.values)day.cardio.replaceAll {it.copy(track=null,pulses=null)}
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
internal fun MainActivity.backupDue()=backupOverdue(options.getLong("verifiedTime",0))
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
internal fun MainActivity.dailyCopy(json:()->String){
    val date=LocalDate.now()
    val f=File(folder,"day-"+date.dayOfWeek.value)
    if(!f.exists() || Instant.ofEpochMilli(f.lastModified()).atZone(ZoneId.systemDefault()).toLocalDate()!=date)
        f.verifiedCopy(json())
}
fun MainActivity.backups()=open("Backups"){
    app.revision
    val last=options.getLong("exportTime",0)
    if(last>0){
        H("Last portable export")
        Detail("Date",java.text.DateFormat.getDateTimeInstance().format(java.util.Date(last)))
        Detail("Document provider",options.getString("provider",null)?:"Unknown")
        Detail("Size","${options.getLong("bytes",0)} bytes")
        Detail("Read back",options.getString("status",null)?:"Unknown")
    }
    if(backupDue())Note("No verified portable backup in 30 days. Save one outside the app before updating or changing phones.")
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
    H("Workout spreadsheets")
    Note("Strong or Hevy style CSV, semicolon or tab-separated files. Use Date, Exercise, Weight, Reps or Seconds. Review mappings before import.")
    Link("Choose a workout spreadsheet","Upload"){restore()}
    H("Move to another phone")
    Note("Keep the file somewhere safe. Test it with Restore backup and cancel at the preview. Forgotten passwords cannot be recovered.")
    var partners by remember {mutableStateOf(false)}
    if(s.partnerBooks.isNotEmpty())Tick("Include encrypted partner histories",partners){partners=it}
    var sensors by remember {mutableStateOf(false)}
    Tick("Include precise routes and heart-rate samples",sensors){sensors=it}
    var photos by remember {mutableStateOf(false)}
    var notes by remember {mutableStateOf(true)}
    var journal by remember {mutableStateOf(false)}
    var locked by remember {mutableStateOf(true)}
    val allowed=if(app.shielded("photos"))photoAccessAllowed() else true
    Tick("Include progress photos",photos && allowed){if(allowed)photos=it else msg("Unlock photos first")}
    Tick("Include workout, set and activity notes and cues",notes){notes=it}
    Tick("Include private journal",journal){journal=it}
    Tick("Password protection",locked){locked=it}
    var password by remember {mutableStateOf("")}
    var repeat by remember {mutableStateOf("")}
    var busy by remember {mutableStateOf(false)}
    if(locked){
        Input("Password · 12–100 characters",password,password=true,issue=if(password.length<12)"Use at least 12 characters" else null){password=it}
        Input("Repeat password",repeat,password=true,issue=if(password!=repeat)"Passwords must match" else null){repeat=it}
    }else Note("Anyone with this JSON file can read the included personal data.")
    Gap(12)
    Wide(if(busy)"Preparing…" else if(locked)"Export protected copy" else "Export plain JSON","Download",
        enabled=!busy && (!locked || (password.length>=12 && password==repeat))){
        busy=true
        val key=if(locked)password else null
        val withPartners=partners
        val withSensors=sensors
        val withPhotos=photos && allowed
        val withNotes=notes
        val withJournal=journal
        val json=gson.toJson(s)
        val owner=modals.last()
        lifecycleScope.launch {
            val result=withContext(Dispatchers.Default){runCatching {
                val text=portable(json,withPhotos,withNotes,withJournal,withSensors,withPartners)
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
    if(text.startsWith(PLAN_FILE)){reviewBlock(text);return}
    val clean=text.trimStart('\uFEFF',' ','\n','\r')
    if(clean.startsWith("<")){importTrack(clean);return}
    if(!clean.startsWith("{") && !clean.startsWith(prefix) && clean.lineSequence().first().contains(Regex("[,;\\t]"))){
        previewTracker(clean);return
    }
    if(!text.startsWith(prefix)){
        lifecycleScope.launch {
            val candidate=withContext(Dispatchers.Default){runCatching {backup(text)}.getOrNull()}
            if(candidate==null)inspectInvalid(text) else compareBackup(candidate)
        }
        return
    }
    open("Unlock backup"){
        var password by remember {mutableStateOf("")}
        var busy by remember {mutableStateOf(false)}
        Input("Backup password",password,password=true,issue=if(password.isEmpty())"Password required" else null){password=it}
        Gap(12)
        Wide(if(busy)"Checking…" else "Verify and compare",enabled=password.isNotEmpty()&&!busy){
            busy=true
            val key=password
            val owner=modals.last()
            lifecycleScope.launch {
                val decoded=withContext(Dispatchers.Default){runCatching {unlock(text,key)}.getOrNull()}
                val candidate=withContext(Dispatchers.Default){decoded?.let {runCatching {backup(it)}.getOrNull()}}
                busy=false
                if(owner!==modals.lastOrNull())return@launch
                if(decoded==null)msg("Incorrect password or damaged backup. Try another copy.")
                else if(candidate==null){back();inspectInvalid(decoded)}
                else {back();compareBackup(candidate)}
            }
        }
    }
}
private suspend fun MainActivity.inspectInvalid(text:String){
    val result=withContext(Dispatchers.Default){runCatching {inspectBackup(text)}.getOrNull()}
    if(isDestroyed)return
    open("Backup needs attention"){
        Note("Local data is unchanged. Your original file has not been modified.")
        if(result==null)Note("The format, plan or settings could not be validated. Try another backup or an earlier local copy.")
        else{
            Note("Cannot restore these entries. Check their dates, values and exercise references. A damaged entry excludes its entire day or workout.")
            result.skipped.take(50).forEach {Note(it)}
            if(result.skipped.size>50)Note("More invalid entries · ${result.skipped.size-50}")
            Note("Only validated records can be merged. This keeps your current plan and settings.")
            Wide("Review recoverable entries"){compareBackup(result.valid,recovery=true)}
        }
        Link("Choose another file"){back();restore()}
    }
}
private fun MainActivity.compareBackup(candidate:Store,merge:ImportResult?=null,recovery:Boolean=false):Unit=open(if(recovery)"Recover records" else "Verified backup"){
    fun summary(data:Store)=with(data){
        "${sessions.size} planned workouts · ${quickLogs.size} extra logs · ${days.size} days · ${pics.size} photos\n"+
        "${plan.first().date} to ${plan.last().date} · ${savedRoutines.size} named routines · ${custom.size} weights\n"+
        "${prefs.name.ifBlank {"No name"}} · ${prefs.height} cm · ${prefs.rest}s rest · alarm ${prefs.alarm.ifBlank {"off"}}"
    }
    H("On this phone");Note(summary(s))
    H(if(merge==null)"Incoming" else "After merge");Note(summary(candidate))
    var selecting by remember {mutableStateOf(recovery)}
    var busy by remember {mutableStateOf(false)}
    if(merge==null){
        if(!recovery)Tick("Merge selected categories instead of replacing",selecting){if(!busy)selecting=it}
        if(selecting){
            val categories=remember {parts.toMutableStateList()}
            parts.forEach {name->Tick(name,name in categories){if(it)categories.add(name) else categories.remove(name)}}
            Note("Keeps this phone’s plan, preferences and active workout. Finished sessions become extra workouts. Matching start times, occupied days, identical photos and duplicate names are skipped. Workouts and routines also import missing personal exercises.")
            Wide("Preview merge",enabled=!busy && categories.isNotEmpty()){
                val json=gson.toJson(s)
                val selected=categories.toSet()
                val rev=revision
                val owner=modals.last()
                busy=true
                lifecycleScope.launch {
                    val result=withContext(Dispatchers.Default){runCatching {mergeBackup(json,candidate,selected)}.getOrNull()}
                    busy=false
                    if(owner===modals.lastOrNull()){
                        if(result==null || rev!=revision)msg("Could not merge. Check the file or retry.")
                        else if(result.added==0)msg("No new entries. ${result.skipped} skipped.")
                        else compareBackup(result.state,result)
                    }
                }
            }
            return@open
        }
    }else Note("${merge.added} additions · ${merge.skipped} duplicates or conflicts skipped")
    Note("This saves your current data, including photos, in the local rollback slot, replacing the previous rollback.")
    val previewRevision=remember {revision}
    if(WalkService.current!=null)Note("Finish your tracked walk first.")
    if(merge!=null && previewRevision!=revision)Note("Local data changed. Go back and preview the merge again.")
    Wide(if(busy)"Saving rollback…" else if(merge!=null)"Merge and keep rollback" else "Replace and keep rollback","Upload",
        enabled=!busy && WalkService.current==null && (merge==null || previewRevision==revision)){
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
