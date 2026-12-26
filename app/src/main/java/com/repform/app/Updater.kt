package com.repform.app

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.*
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.google.gson.JsonParser
import kotlinx.coroutines.*
import java.io.File
import java.io.FileOutputStream
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

const val REPO="soumik15630m/be-fit"
data class Release(val code:Int,val name:String,val url:String,val digest:String,val bytes:Long,val notes:String)
fun parseRelease(json:String):Release?{
    val root=JsonParser.parseString(json).asJsonObject
    if(root["draft"].asBoolean||root["prerelease"].asBoolean)return null
    val tag=root["tag_name"].asString
    require(Regex("v[0-9]+[.][0-9]+[.][0-9]+").matches(tag))
    val asset=root.getAsJsonArray("assets").map { it.asJsonObject }.firstOrNull {
        Regex("Repform-[1-9][0-9]*[.]apk").matches(it["name"].asString)
    }?:return null
    val name=asset["name"].asString
    val url=asset["browser_download_url"].asString
    require(url=="https://github.com/$REPO/releases/download/$tag/$name")
    val digest=asset["digest"].asString
    require(Regex("sha256:[0-9a-f]{64}").matches(digest))
    val size=asset["size"]?.asLong?:0L
    require(size in 0..150_000_000L)
    val notes=root["body"]?.takeUnless { it.isJsonNull }?.asString.orEmpty().trim().take(3000)
    return Release(name.substringAfter('-').substringBefore('.').toInt(),tag.drop(1),url,digest.drop(7),size,notes)
}

internal fun installOutcome(code:Int)=when(code){
    android.app.Activity.RESULT_OK->"Android accepted the update."
    android.app.Activity.RESULT_CANCELED->"Installation cancelled or closed without confirmation. Check the installed version before retrying."
    else->"Android could not install the update. Check free space and install permission, then retry."
}

internal fun resumeAllowed(offset:Long,size:Long,status:Int,range:String?):Boolean{
    if(status==200)return false
    require(offset in 1 until size && status==206 && range=="bytes $offset-${size-1}/$size")
    return true
}
internal fun Release.spaceEstimate(cached:Long)=(bytes-cached).coerceAtLeast(0)+2*bytes
class Updater(private val c:MainActivity){
    private val prefs by lazy {c.getSharedPreferences("updates",0)}
    var summary by mutableStateOf("Installed · ${BuildConfig.VERSION_NAME}")
    private var release by mutableStateOf<Release?>(null)
    private var ready by mutableStateOf(false)
    private var busy by mutableStateOf(false)
    private var transfer by mutableStateOf<Job?>(null)
    private var progress by mutableLongStateOf(0)
    private var checked by mutableLongStateOf(0)
    private var latest by mutableStateOf<Release?>(null)
    private var wifiOnly by mutableStateOf(false)
    private var installedNotes by mutableStateOf("")
    private fun wifi():Boolean{
        val manager=c.getSystemService(ConnectivityManager::class.java)
        return manager.getNetworkCapabilities(manager.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)==true
    }
    private fun cached(r:Release)=if(prefs.getString("hash",null)==r.digest)file.length() else 0L
    private val file get()=File(c.cacheDir,"updates/Repform.apk")
    fun automatic(){
        checked=prefs.getLong("checked",0)
        wifiOnly=prefs.getBoolean("wifiOnly",false)
        val known=runCatching {parseRelease(prefs.getString("metadata","")!!)}.getOrNull()
        if(known?.code==BuildConfig.VERSION_CODE)installedNotes=known.notes
        if(known!=null && known.code>BuildConfig.VERSION_CODE){
            release=known;latest=known
            progress=cached(known)
            if(progress>0 && progress==known.bytes){
                busy=true
                c.lifecycleScope.launch {
                    ready=withContext(Dispatchers.IO){runCatching {verify(known)}.isSuccess}
                    if(!ready)prefs.edit().remove("hash").apply()
                    summary=if(ready)"Verified ${known.name}. Ready to install." else "Saved APK failed verification. Download again."
                    busy=false
                }
                return
            }
        }
        if(prefs.getBoolean("auto",false) && now()-checked>86400000L && now()>=prefs.getLong("later",0))checkLatest()
    }
    fun show()=c.open("Offline & updates"){
        var enabled by remember { mutableStateOf(prefs.getBoolean("auto",false)) }
        Detail("Installed version","${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        if(installedNotes.isNotBlank())Note("What changed in this version\n"+installedNotes)
        else if(BuildConfig.VERSION_CODE==10)Note("New in 2.0 · Screen-off rest alerts, safer walk recovery, Hindi and Bengali on phone and Wear OS, spoken set entry and optional offline language packs.")
        else if(BuildConfig.VERSION_CODE==9)Note("New in 1.8 · Phone steps, optional GPS and heart rate, Wear OS, barcode and nutrition scans, private partner training, photo locks, voice sets, desktop planning, themes and units.")
        else if(BuildConfig.VERSION_CODE==8)Note("New in 1.7 · Training blocks, repeat slots, per-set targets, circuits, separate sides, walk goals, widget actions, interval timers and a private camera.")
        else if(BuildConfig.VERSION_CODE==7)Note("New in 1.6 · Equipment profiles, custom Today cards, planned meals, named reminders, weekly habits, photo comparisons and backdated sessions.")
        else if(BuildConfig.VERSION_CODE==6)Note("New in 1.5 · Routine revisions, set targets, walk day splits, recipe editing and measurement goals.")
        else if(BuildConfig.VERSION_CODE==5)Note("New in 1.4 · Flexible routines, exercise variants, compact logging, walk comparisons and more alarm controls.")
        Note("Workouts, exercise models and logs are available offline. Updates come from GitHub Releases for $REPO. No training data is sent.")
        Tick("Check on launch, at most once a day",enabled){ enabled=it;prefs.edit().putBoolean("auto",it).apply() }
        Tick("Download APKs over Wi-Fi only",wifiOnly){wifiOnly=it;prefs.edit().putBoolean("wifiOnly",it).apply()}
        Note(summary)
        if(checked>0)Detail("Last successful check",java.text.DateFormat.getDateTimeInstance().format(java.util.Date(checked)))
        Wide("Check for updates","RefreshCw",false,!busy){checkLatest()}
        latest?.let { r->
            Gap(10)
            Detail("Latest release",r.name)
            if(r.notes.isNotBlank())Note(r.notes)
        }
        release?.let { r->
            if(r.bytes>0){
                Detail("Download space","${(r.bytes+1023)/1024} KB")
                Detail("Available","${c.cacheDir.usableSpace/1048576} MB")
                Detail("Estimated free space needed","${(r.spaceEstimate(cached(r))+1048575)/1048576} MB")
                Note("Allows twice the APK size for installation. Android determines the final requirement.")
            }
            if(transfer!=null){
                Note(if(r.bytes>0)"${progress*100/r.bytes}% downloaded" else "${progress/1024} KB downloaded")
                Wide("Cancel download",primary=false){transfer?.cancel()}
            }
            Link("Back up before updating","Download"){c.backups()}
            Wide(if(ready)"Install ${r.name}" else if(cached(r)>0)"Resume ${r.name}" else "Download ${r.name}","Download",enabled=!busy){
                if(ready)install() else download(r)
            }
            if(!busy){
                Link("Remind me in three days","Clock3"){prefs.edit().putLong("later",now()+3*86400000L).apply();c.back()}
                Link("Skip automatic prompts for ${r.name}","X"){prefs.edit().putInt("skip",r.code).apply();c.back()}
            }
        }
        if(ready)Note("Android will ask for confirmation. If prompted to allow installs from Repform, return here and tap Install again.")
    }
    private fun connection(url:String)=(URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout=15000;readTimeout=30000
        setRequestProperty("User-Agent","Repform-Android")
    }
    private fun checkLatest(){
        if(busy)return
        busy=true;summary="Checking GitHub Releases…"
        c.lifecycleScope.launch {
            try{
                val found=withContext(Dispatchers.IO){
                    val http=connection("https://api.github.com/repos/$REPO/releases/latest")
                    try {
                        when(http.responseCode){
                            404->null
                            200->{
                                val body=http.inputStream.bufferedReader().use{it.readText()}
                                parseRelease(body)?.also {r->
                                    prefs.edit().putString("metadata",body).apply()
                                    if(r.code==BuildConfig.VERSION_CODE)installedNotes=r.notes
                                }
                            }
                            403,429->error("GitHub limited this check. Try later.")
                            else->error("GitHub unavailable. Try later.")
                        }
                    }finally {http.disconnect()}
                }
                checked=now()
                prefs.edit().putLong("checked",checked).apply()
                latest=found
                release=found?.takeIf {it.code>BuildConfig.VERSION_CODE}
                ready=found!=null && release!=null && cached(found)>0 && cached(found)==found.bytes &&
                    withContext(Dispatchers.IO){runCatching {verify(found)}.isSuccess}
                summary=when {found==null->"No compatible public release yet.";release==null->"Up to date · ${BuildConfig.VERSION_NAME}";else->"Update available · ${found.name}"}
                if(release!=null && release?.code!=prefs.getInt("skip",0) && c.modals.isEmpty() &&
                    c.s.active==null && !c.s.hasClocks() && WalkService.current==null && c.s.timedWalk==null)show()
            }catch(e:IllegalStateException){summary=e.message?:"Incompatible release"}
            catch(_:java.io.IOException){summary="Could not reach GitHub. Check your connection and retry."}
            catch(_:Exception){summary="Could not verify GitHub release details."}
            finally {busy=false}
        }
    }
    private fun verify(r:Release){
        require(file.length() in 1..150_000_000L && (r.bytes==0L || file.length()==r.bytes))
        val hash=MessageDigest.getInstance("SHA-256")
        file.inputStream().use {input->
            val buf=ByteArray(65536)
            while(true){
                val n=input.read(buf)
                if(n<0)break
                hash.update(buf,0,n)
            }
        }
        require(hash.digest().joinToString(""){"%02x".format(it)}==r.digest)
        val pm=c.packageManager
        val flags=PackageManager.GET_SIGNING_CERTIFICATES
        val apk=requireNotNull(pm.getPackageArchiveInfo(file.path,flags))
        val self=pm.getPackageInfo(c.packageName,flags)
        require(apk.packageName==self.packageName&&apk.longVersionCode==r.code.toLong()&&apk.longVersionCode>self.longVersionCode)
        require(apk.versionName==r.name)
        val signers=requireNotNull(apk.signingInfo).apkContentsSigners.toSet()
        require(signers.isNotEmpty()&&signers==requireNotNull(self.signingInfo).apkContentsSigners.toSet())
    }
    private fun download(r:Release){
        busy=true;summary="Downloading ${r.name}…"
        transfer=c.lifecycleScope.launch(start=CoroutineStart.LAZY) {
            try{
                withContext(Dispatchers.IO){
                    if(wifiOnly && !wifi())error("Connect to Wi-Fi or turn off Wi-Fi only.")
                    val offset=cached(r).takeIf {it in 1 until r.bytes}?:0L
                    if(r.bytes-offset>c.cacheDir.usableSpace)error("Free up space and retry this download.")
                    val http=connection(r.url)
                    if(offset>0)http.setRequestProperty("Range","bytes=$offset-")
                    http.setRequestProperty("Accept-Encoding","identity")
                    try {
                        val code=http.responseCode
                        if(code==403 || code==429)error("GitHub limited this download. Retry later.")
                        if(code==416){prefs.edit().remove("hash").apply();error("Partial file expired. Retry from the start.")}
                        if(code!=200 && code!=206)error("GitHub download failed (HTTP $code). Retry later.")
                        require(http.url.protocol=="https")
                        val append=resumeAllowed(offset,r.bytes,code,http.getHeaderField("Content-Range"))
                        file.parentFile!!.mkdirs()
                        progress=if(append)offset else 0L
                        http.inputStream.use {input->
                            val stream=try {FileOutputStream(file,append)}catch(_:java.io.IOException){error("Cannot save the update. Check storage.")}
                            stream.use {output->
                                prefs.edit().putString("hash",r.digest).apply()
                                val buf=ByteArray(65536)
                                while(true){
                                    ensureActive()
                                    if(wifiOnly && !wifi())error("Wi-Fi disconnected. Reconnect to resume.")
                                    val n=input.read(buf)
                                    if(n<0)break
                                    require(progress+n<=150_000_000)
                                    try {output.write(buf,0,n)}catch(_:java.io.IOException){error("Cannot write APK. Check storage and retry.")}
                                    progress+=n
                                }
                            }
                        }
                    }finally{http.disconnect()}
                    ensureActive()
                    if(progress<r.bytes)error("Transfer interrupted. Tap Resume to continue.")
                    verify(r)
                }
                ready=true;summary="Verified ${r.name}. Ready to install."
            }catch(_:CancellationException){summary="Download cancelled. Saved bytes can be resumed."}
            catch(e:IllegalStateException){summary=e.message?:"Download unavailable."}
            catch(_:java.io.IOException){summary="Connection interrupted. Reconnect and retry."}
            catch(_:Exception){prefs.edit().remove("hash").apply();summary="APK verification failed. Download again."}
            finally{busy=false;transfer=null}
        }
        transfer?.start()
    }
    private val installer=c.registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()){result->
        summary=installOutcome(result.resultCode)
        if(result.resultCode!=android.app.Activity.RESULT_OK)c.msg(summary)
    }
    private fun install(){
        runCatching {
            if(!c.packageManager.canRequestPackageInstalls()){
                summary="Allow installs from Repform, then return here and tap Install."
                c.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:${c.packageName}")))
            }else{
                val uri=FileProvider.getUriForFile(c,c.packageName+".updates",file)
                installer.launch(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
                    .putExtra(Intent.EXTRA_RETURN_RESULT,true).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
            }
        }.onFailure {summary="Unable to open the Android installer."}
    }
}
