package com.repform.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp

@Composable internal fun photoAccessAllowed():Boolean{
    val c=app
    if(!c.shielded("photos") || c.photosUnlocked)return true
    Wide("Unlock progress photos"){c.authenticate {c.photosUnlocked=true}}
    return false
}

internal fun Pic.decodeImage():Bitmap?=runCatching {
    if(!data.startsWith("data:"))return null
    val bytes=Base64.decode(data.substringAfter(','),Base64.DEFAULT)
    BitmapFactory.decodeByteArray(bytes,0,bytes.size)
}.getOrNull()

internal fun cropTop(height:Int,fraction:Float)=
    (height*fraction.coerceIn(0f,.95f)).toInt().coerceIn(0,height-1)

internal fun MainActivity.shareProgress(pic:Pic)=open("Export one photo"){
    if(!photoAccessAllowed())return@open
    val image=remember(pic){pic.decodeImage()}
    if(image==null){Note("Image unavailable");return@open}
    var crop by remember {mutableFloatStateOf(.25f)}
    val y=cropTop(image.height,crop)
    val preview=remember(y,image){Bitmap.createBitmap(image,0,y,image.width,image.height-y)}
    Image(preview.asImageBitmap(),"Export preview",Modifier.fillMaxWidth().height(280.dp),contentScale=ContentScale.Fit)
    Detail("Crop from top",(crop*100).toInt().toString()+"%")
    Scrubber(crop/.95f,Modifier.fillMaxWidth()){crop=it*.95f}
    Note("Slide until your face and other identifying details are outside the preview. Only these pixels are saved as a new PNG without the original metadata, album, date or measurements. Check your chosen destination before sharing.")
    Wide("Save this crop","Download"){saveCard(preview,"photo.png")}
}
