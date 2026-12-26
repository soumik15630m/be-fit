package com.repform.app

import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.unit.dp

internal val Context.shield get()=getSharedPreferences("shield",Context.MODE_PRIVATE)
internal fun Context.shielded(key:String)=shield.getBoolean(key,false)
internal fun Context.privateNotices()=shielded("private") || shielded("lock")
internal fun Context.syncNoticeLanguage(language:Int){
    if(shield.getInt("language",0)!=language)shield.edit().putInt("language",language).apply()
}
internal fun Context.noticeLabel(text:String)=text.localLabel(shield.getInt("language",0))
internal fun Context.notice(normal:String,plain:String="Repform")=noticeLabel(if(privateNotices())plain else normal)
internal fun MainActivity.secureWindow(){
    val flag=WindowManager.LayoutParams.FLAG_SECURE
    if(shielded("secure") || shielded("lock") || shielded("photos"))window.addFlags(flag)
    else window.clearFlags(flag)
}

@Suppress("DEPRECATION")
internal fun MainActivity.authenticate(then:()->Unit){
    if(authCallback!=null)return
    val keyguard=getSystemService(KeyguardManager::class.java)
    if(!keyguard.isDeviceSecure){msg("Set up a secure screen lock in Android settings first.");return}
    authCallback=then
    runCatching {
        if(Build.VERSION.SDK_INT>=30){
            val prompt=BiometricPrompt.Builder(this).setTitle("Unlock Repform")
                .setAllowedAuthenticators(Authenticators.BIOMETRIC_STRONG or Authenticators.DEVICE_CREDENTIAL).build()
            prompt.authenticate(CancellationSignal(),mainExecutor,object:BiometricPrompt.AuthenticationCallback(){
                override fun onAuthenticationSucceeded(result:BiometricPrompt.AuthenticationResult){authenticated(true)}
                override fun onAuthenticationError(code:Int,error:CharSequence){authenticated(false)}
            })
        }else credential.launch(requireNotNull(keyguard.createConfirmDeviceCredentialIntent("Unlock Repform","Confirm your screen lock")))
    }.onFailure {authenticated(false);msg("Android authentication unavailable")}
}
internal fun MainActivity.authenticated(ok:Boolean){
    val callback=authCallback
    authCallback=null
    if(ok && !isDestroyed && !isFinishing){
        appLocked=false
        callback?.invoke()
        widgetAction(intent)
        if(syncQueued)syncOn(if(syncBook.getBoolean("open",false))"open" else "save")
        revision++
    }
}

@Composable internal fun LockScreen(){
    val c=app
    Column(Modifier.fillMaxSize().background(theme.bg).systemBarsPadding().padding(28.dp),verticalArrangement=Arrangement.Center){
        Logo(26);Gap(22)
        Wide("Unlock Repform"){c.authenticate{}}
        Note("Use Android screen lock or an available strong biometric.")
    }
}

@Composable internal fun ShieldOptions(){
    val c=app
    fun change(key:String,value:Boolean){
        c.shield.edit().putBoolean(key,value).apply()
        c.secureWindow()
        if(key=="lock" && value)c.s.widgetPrivate=true
        c.save();c.syncRest(restart=true)
    }
    Tick("Lock progress photos separately",c.shielded("photos")){value->
        c.authenticate{c.photosUnlocked=false;change("photos",value)}
    }
    Tick("Blur progress previews",c.shielded("blur")){change("blur",it)}
    Note("Photo access locks again when you leave Repform. Backup exports containing photos also require access. Backups saved earlier are unaffected.")
    val locked=c.shielded("lock")
    Tick("Lock Repform on startup",locked){value->c.authenticate{change("lock",value)}}
    if(locked){
        Tick("Lock again when leaving the app",c.shielded("auto")){value->c.authenticate{change("auto",value)}}
        Link("Lock now"){c.appLocked=true}
    }
    if(!locked && !c.shielded("photos"))Tick("Hide recent preview and block screenshots",c.shielded("secure")){change("secure",it)}
    if(!locked)Tick("Private notification text",c.shielded("private")){change("private",it)}
    Note("Screen lock uses Android authentication. Enabling it hides previews, makes new notifications private, switches widgets to private and disables workout notification controls. Auto-lock can reset unsaved fields when you switch apps. These settings stay on this device.")
}
