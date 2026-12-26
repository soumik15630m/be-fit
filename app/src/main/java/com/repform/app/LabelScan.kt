package com.repform.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.lifecycleScope
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.*

data class LabelScan(val code:String="",val size:String="",val values:List<String> = List(4){""},val raw:String="")

internal fun validProductCode(code:String):Boolean{
    if(code.length !in listOf(8,12,13,14) || !code.all {it in '0'..'9'})return false
    return code.reversed().mapIndexed {i,n->n.digitToInt()*(if(i%2==1)3 else 1)}.sum()%10==0
}

internal fun parseNutrition(text:String,code:String=""):LabelScan{
    val source=text.lowercase().replace(Regex("(?<=\\d),(?=\\d)"),".")
    fun number(pattern:String):String=Regex(pattern).find(source)?.groupValues?.get(1).orEmpty()
    val grams=number("""(?:per|serving size)\s*:?\s*(\d+(?:\.\d+)?)\s*g\b""")
    val kcal=number("""(?:energy\s*:?\s*)?(\d+(?:\.\d+)?)\s*kcal""").ifEmpty {
        number("""calories\s*:?\s*(\d+(?:\.\d+)?)""")
    }
    fun macro(name:String)=number("""(?:^|\n)\s*(?:total\s+)?(?:$name)\s*(?:\(g\))?\s*:?\s*(\d+(?:\.\d+)?)\s*g?\b""")
    return LabelScan(code,grams,listOf(kcal,macro("proteins?"),macro("carbohydrates?|carbs?"),macro("fat")),text.take(2500))
}

internal fun MainActivity.scanOptions(code:String="")=open("Scan food"){
    Note("Photograph one barcode or the nutrition panel in good light. On-device recognition reads printed Latin text. Codes look up your own saved foods. The photo is not saved.")
    Wide("Use camera"){
        scanCode=code
        if(checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)privateCamera(true)
        else scanPermission.launch(Manifest.permission.CAMERA)
    }
    Link("Select a label photo"){scanCode=code;scanPicker.launch("image/*")}
    Link("Enter label manually"){newFood(scan=LabelScan(code))}
}

internal fun MainActivity.scanUri(uri:Uri){
    lifecycleScope.launch {
        val image=withContext(Dispatchers.IO){runCatching {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver,uri)){decoder,info,_->
                decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSampleSize(((maxOf(info.size.width,info.size.height)+1999)/2000).coerceAtLeast(1))
            }
        }.getOrNull()}
        if(image!=null)scanImage(image) else msg("Choose a clear label image or enter values manually.")
    }
}

internal fun MainActivity.scanImage(bitmap:Bitmap){
    val owner=modals.lastOrNull()
    val prior=scanCode
    fun show(data:LabelScan){
        if(isDestroyed || appLocked || owner!==modals.lastOrNull())return
        val item=s.barcodes[data.code]?.let {name->s.recipes.firstOrNull {it.title==name}}
        if(item!=null){
            open("Check barcode match"){
                Note(data.code+" · "+item.title)
                Note("Check the current product and serving size before logging.")
                Wide("Review serving"){mealEditor(item)}
                Link("Not this product"){back()}
            }
        }else if(data.code.isNotBlank() && data.values.all {it.isEmpty()}){
            open("New barcode"){
                Note("No local match for ${data.code}. Scan the nutrition panel or type the values.")
                Wide("Scan label"){scanOptions(data.code)}
                Link("Enter manually"){newFood(scan=data)}
            }
        }else newFood(scan=data)
    }
    msg("Reading label…")
    runCatching {
        val input=InputImage.fromBitmap(bitmap,0)
        val scanner=BarcodeScanning.getClient()
        scanner.process(input).addOnCompleteListener {codes->
            scanner.close()
            val code=if(codes.isSuccessful)codes.result.mapNotNull {it.rawValue}.filter(::validProductCode).distinct().singleOrNull()?:prior else prior
            runCatching {
                val reader=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                reader.process(input).addOnCompleteListener {words->
                    reader.close()
                    show(parseNutrition(if(words.isSuccessful)words.result.text else "",code))
                }
            }.onFailure {show(LabelScan(code))}
        }
    }.onFailure {show(LabelScan(prior))}
}
