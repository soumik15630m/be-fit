package com.repform.app

import android.content.Context

internal val wristLanguages=listOf("English","हिन्दी","বাংলা")
internal val Context.wristLanguage get()=store.getInt("language",0).coerceIn(0,2)
private val words="""
Log set|सेट दर्ज करें|সেট লিখুন
Walk controls|सैर नियंत्रण|হাঁটার নিয়ন্ত্রণ
Retry transfer|फिर भेजें|আবার পাঠান
Open Wear OS on the phone to review queued records.|रिकॉर्ड देखने के लिए फ़ोन पर Wear OS खोलें।|রেকর্ড দেখতে ফোনে Wear OS খুলুন।
Awaiting transfer|भेजना बाकी|পাঠানো বাকি
Rest|आराम|বিশ্রাম
Ready|तैयार|প্রস্তুত
Choose a movement|व्यायाम चुनें|ব্যায়াম বাছুন
Home|मुख्य स्क्रीन|প্রথম পাতা
sec|सेकंड|সেকেন্ড
reps|दोहराव|বার
kg each|किलो प्रति हाथ|কেজি প্রতি হাত
kg|किलो|কেজি
s rest|सेकंड आराम|সেকেন্ড বিশ্রাম
Save set|सेट सहेजें|সেট রাখুন
Cancel|रद्द करें|বাতিল
Wrist walk|घड़ी से सैर|ঘড়িতে হাঁটা
Start|शुरू करें|শুরু করুন
Stop and save|रोकें और सहेजें|থামিয়ে রাখুন
Resume|जारी रखें|আবার শুরু
Pause|रोकें|বিরতি
steps|कदम|পদক্ষেপ
Uses the watch step counter. Grant access then tap Start.|घड़ी से कदम गिनें। अनुमति देकर शुरू करें दबाएँ।|ঘড়িতে পা গুনুন। অনুমতি দিয়ে শুরু করুন চাপুন।
Watch step counter unavailable|घड़ी का कदम सेंसर उपलब्ध नहीं है|ঘড়ির পদক্ষেপ সেন্সর নেই
Walk|सैर|হাঁটা
Repform · Walk|Repform · सैर|Repform · হাঁটা
Sensor unavailable. Walk paused.|सेंसर उपलब्ध नहीं। सैर रुकी है।|সেন্সর নেই। হাঁটা থেমেছে।
""".trim().lines().map {it.split('|')}.associateBy {it.first()}

internal fun Context.wristText(key:String):String=
    (words[key]?:movementNames[key])?.getOrNull(wristLanguage)?:key
