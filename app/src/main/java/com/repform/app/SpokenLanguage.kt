package com.repform.app

import android.speech.tts.TextToSpeech

internal val speechLocales=listOf("en-US","hi-IN","bn-IN")
internal fun TextToSpeech.offlineVoice(language:Int)=voices?.filter {
    !it.isNetworkConnectionRequired && it.locale.language==languageCodes[language]
}?.maxByOrNull {if(it.locale.toLanguageTag()==speechLocales[language])1 else 0}

private val numberWords=buildMap {
    val hindi="शून्य एक दो तीन चार पाँच छह सात आठ नौ दस ग्यारह बारह तेरह चौदह पंद्रह सोलह सत्रह अठारह उन्नीस बीस इक्कीस बाईस तेईस चौबीस पच्चीस छब्बीस सत्ताईस अट्ठाईस उनतीस तीस"
    val bengali="শূন্য এক দুই তিন চার পাঁচ ছয় সাত আট নয় দশ এগারো বারো তেরো চোদ্দ পনেরো ষোলো সতেরো আঠারো উনিশ কুড়ি একুশ বাইশ তেইশ চব্বিশ পঁচিশ ছাব্বিশ সাতাশ আটাশ ঊনত্রিশ ত্রিশ"
    for(words in listOf(hindi,bengali))words.split(' ').forEachIndexed {n,word->put(word,n.toString())}
    putAll(mapOf("पांच" to "5","छह" to "6","छः" to "6","पन्द्रह" to "15","ছয়" to "6","নয়" to "9",
        "চৌদ্দ" to "14","বিশ" to "20","চল্লিশ" to "40","चालीस" to "40","পঁয়তাল্লিশ" to "45",
        "पैंतालीस" to "45","পঞ্চাশ" to "50","पचास" to "50","ষাট" to "60","साठ" to "60",
        "নব্বই" to "90","नब्बे" to "90","একশো" to "100","सौ" to "100"))
}
private val spokenUnits=mapOf(
    "बार" to "reps","বার" to "reps","রেপ" to "reps","রেপস" to "reps","रेप्स" to "reps","रेप" to "reps",
    "सेकंड" to "seconds","सेकेंड" to "seconds","সেকেন্ড" to "seconds",
    "किलो" to "kg","किलोग्राम" to "kg","किग्रा" to "kg","কেজি" to "kg","কিলো" to "kg","কিলোগ্রাম" to "kg",
    "दशमलव" to "point","पॉइंट" to "point","দশমিক" to "point","পয়েন্ট" to "point"
)
internal fun normalizeSpeech(text:String):String{
    val digits=text.trim().lowercase().trimEnd('.','।').replace(Regex("""(बार|বার|सेकंड|সেকেন্ড),"""),"$1").map {it.digitToIntOrNull()?.digitToChar()?:it}.joinToString("")
    return digits.split(Regex("""\s+""")).joinToString(" "){numberWords[it]?:spokenUnits[it]?:it}.replace(" point ",".")
}

internal fun speechCommand(text:String,language:Int):String{
    val word=text.trim().lowercase().trimEnd('.','।')
    return when(language){
        1->when(word){
            "पक्का","पक्का करें","पुष्टि","पुष्टि करें"->"confirm"
            "फिर से","दोबारा"->"retry"
            "रुकें","रुको","बंद करो"->"stop"
            else->""
        }
        2->when(word){
            "নিশ্চিত","নিশ্চিত করুন"->"confirm"
            "আবার","আবার বলুন"->"retry"
            "থামুন","থামো","বন্ধ করুন"->"stop"
            else->""
        }
        else->word
    }
}

internal class SetVoice(val language:Int,val timed:Boolean,val weighted:Boolean){
    private fun choose(en:String,hi:String,bn:String)=when(language){1->hi;2->bn;else->en}
    private val unit=if(timed)choose("seconds","सेकंड","সেকেন্ড") else choose("reps","बार","বার")
    private fun value(n:Int,kg:Double):String{
        val load=kg.fmt()
        return "$n $unit"+if(weighted)choose(" at $load kilograms",", $load किलो",", $load কেজি") else ""
    }
    fun start(name:String,set:Int,n:Int,kg:Double):String{
        val amount=value(n,kg)
        return name.localLabel(language)+choose(". Set $set. Target $amount. Start now.",
            "। सेट $set। लक्ष्य $amount। शुरू करें।","। সেট $set। লক্ষ্য $amount। শুরু করুন।")
    }
    fun prompt(name:String,pair:Pair<Int,Double>?):String{
        if(pair==null)return choose("Say your completed $unit now.","अब पूरे किए गए $unit की संख्या बोलें।","এবার কত $unit করেছেন বলুন।")
        return name.localLabel(language)+". "+value(pair.first,pair.second)+choose(". Say confirm or retry.",
            "। पक्का या फिर से बोलें।","। নিশ্চিত বা আবার বলুন।")
    }
    fun help():String{
        val sample=value(10,8.0)
        return choose("Keep Repform open. After the prompt say $sample. Say confirm only after the readback, or retry. Say stop to leave. Silence never saves a set.",
            "ऐप खुला रखें। संकेत के बाद बोलें $sample। सुनकर पक्का या फिर से बोलें। बाहर जाने के लिए रुकें बोलें। चुप रहने पर सेट नहीं सहेजा जाएगा।",
            "অ্যাপ খোলা রাখুন। সংকেতের পরে বলুন $sample। শুনে নিশ্চিত বা আবার বলুন। বেরোতে থামুন বলুন। চুপ থাকলে সেট রাখা হবে না।")
    }
}
