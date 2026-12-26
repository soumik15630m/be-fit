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
    private val file get()=File(c.cacheDir,"updates/Repform.apk")
    fun automatic(){
        checked=prefs.getLong("checked",0)
        if(prefs.getBoolean("auto",false)&&now()-checked>86400000L)checkLatest()
    }
    fun show()=c.open("Offline & updates"){
        var enabled by remember { mutableStateOf(prefs.getBoolean("auto",false)) }
        Detail("Installed version","${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        Note("Workouts, exercise models and logs are available offline. Updates come from GitHub Releases for $REPO. No training data is sent.")
        Tick("Check on launch, at most once a day",enabled){ enabled=it;prefs.edit().putBoolean("auto",it).apply() }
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
                Note("Android needs additional space to install the update.")
            }
            if(transfer!=null){
                Note(if(r.bytes>0)"${progress*100/r.bytes}% downloaded" else "${progress/1024} KB downloaded")
                Wide("Cancel download",primary=false){transfer?.cancel()}
            }
            Link("Back up before updating","Download"){c.backups()}
            Wide(if(ready)"Install ${r.name}" else "Download ${r.name}","Download",enabled=!busy){
                if(ready)install() else download(r)
            }
            if(!busy){
                Link("Remind me later","Clock3"){c.back()}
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
                            200->parseRelease(http.inputStream.bufferedReader().use{it.readText()})
                            403,429->error("GitHub limited this check. Try later.")
                            else->error("GitHub unavailable. Try later.")
                        }
                    }finally {http.disconnect()}
                }
                checked=now()
                prefs.edit().putLong("checked",checked).apply()
                latest=found
                release=found?.takeIf {it.code>BuildConfig.VERSION_CODE}
                ready=false
                summary=when {found==null->"No compatible public release yet.";release==null->"Up to date · ${BuildConfig.VERSION_NAME}";else->"Update available · ${found.name}"}
                if(release!=null && release?.code!=prefs.getInt("skip",0) && c.modals.isEmpty() &&
                    c.s.active==null && c.s.timer==null && WalkService.current==null && c.s.timedWalk==null)show()
            }catch(e:IllegalStateException){summary=e.message?:"Incompatible release"}
            catch(_:java.io.IOException){summary="Could not reach GitHub. Check your connection and retry."}
            catch(_:Exception){summary="Could not verify GitHub release details."}
            finally {busy=false}
        }
    }
    private fun download(r:Release){
        busy=true;summary="Downloading ${r.name}…"
        progress=0
        transfer=c.lifecycleScope.launch(start=CoroutineStart.LAZY) {
            try{
                withContext(Dispatchers.IO){
                    if(r.bytes>c.cacheDir.usableSpace)error("Free up space and retry this download.")
                    val http=connection(r.url)
                    file.parentFile!!.mkdirs()
                    try{
                        if(http.responseCode!=200)error("GitHub download failed (HTTP ${http.responseCode}). Retry later.")
                        require(http.url.protocol=="https")
                        val hash=MessageDigest.getInstance("SHA-256")
                        http.inputStream.use { input->file.outputStream().use { output->
                            val buf=ByteArray(65536)
                            var total=0
                            while(true){
                                ensureActive()
                                val n=input.read(buf)
                                if(n<0)break
                                total+=n;require(total<=150_000_000)
                                progress=total.toLong()
                                hash.update(buf,0,n);output.write(buf,0,n)
                            }
                        }}
                        ensureActive()
                        require(r.bytes==0L || r.bytes==progress)
                        require(hash.digest().joinToString(""){"%02x".format(it)}==r.digest)
                        val pm=c.packageManager
                        val flags=PackageManager.GET_SIGNING_CERTIFICATES
                        val apk=requireNotNull(pm.getPackageArchiveInfo(file.path,flags))
                        val self=pm.getPackageInfo(c.packageName,flags)
                        require(apk.packageName==self.packageName&&apk.longVersionCode==r.code.toLong()&&apk.longVersionCode>self.longVersionCode)
                        require(apk.versionName==r.name)
                        val signers=requireNotNull(apk.signingInfo).apkContentsSigners.toSet()
                        require(signers.isNotEmpty()&&signers==requireNotNull(self.signingInfo).apkContentsSigners.toSet())
                    }finally{http.disconnect()}
                }
                ready=true;summary="Verified ${r.name}. Ready to install."
            }catch(_:CancellationException){summary="Download cancelled. Tap Download to restart."}
            catch(e:IllegalStateException){summary=e.message?:"Download unavailable."}
            catch(_:java.io.IOException){summary="Transfer interrupted. Check your connection and free space, then retry."}
            catch(_:Exception){summary="APK verification failed. The installed version is unchanged."}
            finally{busy=false;transfer=null}
        }
        transfer?.start()
    }
    private fun install(){
        runCatching {
            if(!c.packageManager.canRequestPackageInstalls()){
                summary="Allow installs from Repform, then return here and tap Install."
                c.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:${c.packageName}")))
            }else{
                val uri=FileProvider.getUriForFile(c,c.packageName+".updates",file)
                c.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
            }
        }.onFailure {summary="Unable to open the Android installer."}
    }
}
