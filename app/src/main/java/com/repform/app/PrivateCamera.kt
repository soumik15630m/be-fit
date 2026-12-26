@file:Suppress("DEPRECATION")
package com.repform.app

import android.graphics.SurfaceTexture
import android.hardware.Camera
import android.view.TextureView
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlin.math.abs
import kotlinx.coroutines.delay

internal fun cameraRotation(sensor:Int,turn:Int,front:Boolean)=
    if(front)(360-(sensor+turn)%360)%360 else (sensor-turn+360)%360

// A texture stays in process and supplies exactly the framing shown to the user.
// Capture never invokes another app or writes to shared media storage.
private class Lens(private val owner:MainActivity,private val id:Int,
    private val status:(Float?,String)->Unit):TextureView.SurfaceTextureListener {
    private var opened:Camera?=null
    private var texture:SurfaceTexture?=null
    fun close(){opened?.let {runCatching {it.stopPreview()};it.release()};opened=null}
    fun start(){
        val surface=texture?:return
        if(opened!=null || !owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))return
        runCatching {
            val info=Camera.CameraInfo()
            Camera.getCameraInfo(id,info)
            val rotation=cameraRotation(info.orientation,owner.windowManager.defaultDisplay.rotation*90,
                info.facing==Camera.CameraInfo.CAMERA_FACING_FRONT)
            val cam=Camera.open(id)
            opened=cam
            val params=cam.parameters
            val chosen=params.supportedPreviewSizes.minBy {abs(it.width-1280)+abs(it.height-960)}
            params.setPreviewSize(chosen.width,chosen.height)
            if(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE in params.supportedFocusModes.orEmpty())
                params.focusMode=Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE
            cam.parameters=params
            cam.setDisplayOrientation(rotation)
            cam.setPreviewTexture(surface)
            cam.startPreview()
            val ratio=chosen.width.toFloat()/chosen.height
            status(if(rotation%180==0)ratio else 1f/ratio,"")
        }.onFailure {close();status(null,"Camera unavailable. Close other camera apps or choose a saved image.")}
    }
    override fun onSurfaceTextureAvailable(surface:SurfaceTexture,w:Int,h:Int){texture=surface;start()}
    override fun onSurfaceTextureDestroyed(surface:SurfaceTexture):Boolean{close();texture=null;return true}
    override fun onSurfaceTextureSizeChanged(surface:SurfaceTexture,w:Int,h:Int)=Unit
    override fun onSurfaceTextureUpdated(surface:SurfaceTexture)=Unit
}

internal fun MainActivity.privateCamera(scan:Boolean=false)=open(if(scan)"Scan label" else "Private camera"){
    val count=remember {runCatching {Camera.getNumberOfCameras()}.getOrDefault(0)}
    if(count==0){Note("No available camera.");Link("Choose photo"){back();if(scan)scanPicker.launch("image/*") else addPhoto()};return@open}
    var index by remember {mutableIntStateOf(0)}
    var guides by remember {mutableStateOf(true)}
    var delayed by remember {mutableStateOf(false)}
    key(index,androidx.compose.ui.platform.LocalConfiguration.current.orientation){
        var ratio by remember {mutableStateOf<Float?>(null)}
        var reason by remember {mutableStateOf("")}
        var remaining by remember {mutableIntStateOf(0)}
        val lens=remember {Lens(this,index){aspect,error->ratio=aspect;reason=error}}
        val view=remember {TextureView(this).apply {surfaceTextureListener=lens}}
        DisposableEffect(lens){
            val observer=LifecycleEventObserver {_,event->
                if(event==Lifecycle.Event.ON_RESUME)lens.start()
                if(event==Lifecycle.Event.ON_PAUSE){remaining=0;ratio=null;lens.close()}
            }
            lifecycle.addObserver(observer)
            onDispose {lifecycle.removeObserver(observer);lens.close()}
        }
        Box(Modifier.fillMaxWidth().aspectRatio(ratio?:.75f)){
            AndroidView(factory={view},modifier=Modifier.fillMaxSize())
            if(guides)GridLines()
            if(remaining>0)Txt(remaining.toString(),36,true,modifier=Modifier.align(Alignment.Center))
        }
        if(reason.isNotEmpty())Note(reason)
        Tick("Alignment guides",guides){guides=it}
        Tick("Five-second delay",delayed){delayed=it}
        fun capture(){
            val bitmap=view.bitmap
            if(bitmap==null || ratio==null){msg("Wait for the preview.");return}
            if(scan){lens.close();back();scanImage(bitmap);return}
            val pic=bitmap.photo()
            lens.close();back();photoDetails(pic)
        }
        LaunchedEffect(remaining){
            if(remaining>0){
                delay(1000)
                if(remaining==1 && ratio!=null)capture() else remaining=(remaining-1).coerceAtLeast(0)
            }
        }
        Wide(if(remaining>0)"Cancel countdown" else "Capture preview",enabled=ratio!=null){
            if(remaining>0)remaining=0 else if(delayed)remaining=5 else capture()
        }
        if(count>1)Link("Switch camera"){index=(index+1)%count}
    }
}
