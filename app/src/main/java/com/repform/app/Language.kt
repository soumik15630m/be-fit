package com.repform.app

import androidx.compose.runtime.*

internal val languages=listOf("English","हिन्दी","বাংলা")
private val phrases="""
Language|भाषा|ভাষা
Translate|अनुवाद करें|অনুবাদ করুন
Show original|मूल पाठ|মূল লেখা
Language pack|भाषा पैक|ভাষার প্যাক
Download on Wi-Fi|वाई-फ़ाई पर डाउनलोड करें|ওয়াই-ফাইতে ডাউনলোড করুন
Remove language pack|भाषा पैक हटाएँ|ভাষার প্যাক সরান
Bundled text only|सिर्फ़ ऐप का पाठ|শুধু অ্যাপের লেখা
Offline pack ready|ऑफ़लाइन पैक तैयार है|অফলাইন প্যাক প্রস্তুত
Checking pack|पैक जाँच रहे हैं|প্যাক পরীক্ষা চলছে
Downloading pack|डाउनलोड जारी है|ডাউনলোড চলছে
Removing pack|पैक हटा रहे हैं|প্যাক সরানো হচ্ছে
Could not update pack. Retry on Wi-Fi.|पैक अपडेट नहीं हुआ। वाई-फ़ाई पर फिर कोशिश करें।|প্যাক আপডেট হয়নি। ওয়াই-ফাইতে আবার চেষ্টা করুন।
Core text works offline. Download about 30 MB on Wi-Fi for additional on-device translations. Tap the top bar to see the original. Translations can be inaccurate.|मुख्य पाठ ऑफ़लाइन है। और अनुवाद के लिए वाई-फ़ाई पर लगभग 30 एमबी डाउनलोड करें। मूल पाठ के लिए ऊपर की पट्टी छुएँ। अनुवाद में गलतियाँ हो सकती हैं।|মূল লেখা অফলাইনে আছে। ফোনে আরও অনুবাদের জন্য ওয়াই-ফাইতে প্রায় ৩০ এমবি ডাউনলোড করুন। আসল লেখা দেখতে উপরের বারে চাপুন। অনুবাদে ভুল থাকতে পারে।
Google Translate disclaimer|Google Translate की शर्तें|Google Translate-এর দায়বর্জন
Install an offline voice for spoken cues.|बोले गए संकेतों के लिए ऑफ़लाइन आवाज़ इंस्टॉल करें।|কথ্য সংকেতের জন্য অফলাইন ভয়েস ইনস্টল করুন।
Program dates|कार्यक्रम की तारीखें|প্রোগ্রামের তারিখ
Appearance, training & cues|दिखावट, अभ्यास और संकेत|চেহারা, ব্যায়াম ও সংকেত
Weight, lengths, distance and water|वज़न, लंबाई, दूरी और पानी|ওজন, দৈর্ঘ্য, দূরত্ব ও জল
Off · Set time and weekdays|बंद · समय और दिन चुनें|বন্ধ · সময় ও দিন বাছুন
Dumbbells & plates|डम्बल और प्लेटें|ডাম্বেল ও প্লেট
Set up your kit|उपकरण चुनें|সরঞ্জাম বাছুন
Home|घर|বাড়ি
Device check|डिवाइस जाँच|ডিভাইস পরীক্ষা
Log sets, set defaults and see past lifts|सेट दर्ज करें, वज़न चुनें और पिछले रिकॉर्ड देखें|সেট লিখুন, ওজন বাছুন ও আগের রেকর্ড দেখুন
Home screen widget|होम स्क्रीन विजेट|হোম স্ক্রিন উইজেট
Training & chart guide|अभ्यास और चार्ट गाइड|ব্যায়াম ও চার্ট নির্দেশিকা
In progress|जारी है|চলছে
Push day|पुश दिवस|পুশ ডে
Pull day|पुल दिवस|পুল ডে
Leg day|पैरों का दिन|লেগ ডে
PUSH DAY|पुश दिवस|পুশ ডে
PULL DAY|पुल दिवस|পুল ডে
LEG DAY|पैरों का दिन|লেগ ডে
Chest|छाती|বুক
Shoulders|कंधे|কাঁধ
Triceps|ट्राइसेप्स|ট্রাইসেপস
Biceps|बाइसेप्स|বাইসেপস
Core|धड़|কোর
Back|पीठ|পিঠ
Choose your start date|शुरू करने की तारीख चुनें|শুরুর তারিখ বাছুন
Start date|शुरुआत की तारीख|শুরুর তারিখ
Confirm start date|तारीख पक्की करें|তারিখ নিশ্চিত করুন
Choose date|तारीख चुनें|তারিখ বাছুন
Tomorrow|कल|আগামীকাল
Next Monday|अगला सोमवार|আগামী সোমবার
Just track activity|सिर्फ़ गतिविधि दर्ज करें|শুধু কার্যকলাপ লিখুন
Restore an existing backup|बैकअप वापस लाएँ|ব্যাকআপ ফিরিয়ে আনুন
Try a sample workout|नमूना अभ्यास आज़माएँ|নমুনা ব্যায়াম দেখুন
Personalize plan & equipment|योजना और उपकरण चुनें|পরিকল্পনা ও সরঞ্জাম বাছুন
Bring my own routine|अपनी दिनचर्या जोड़ें|নিজের রুটিন যোগ করুন
Weigh in|वज़न दर्ज करें|ওজন লিখুন
Meal|भोजन|খাবার
Repeat workout|कसरत दोहराएँ|ব্যায়াম আবার করুন
View plan|योजना देखें|পরিকল্পনা দেখুন
Walks logged today|आज की सैर|আজকের হাঁটা
Add manually|खुद दर्ज करें|নিজে লিখুন
Steps|कदम|পদক্ষেপ
Minutes|मिनट|মিনিট
Walk|सैर|হাঁটা
Walk paused|सैर रुकी है|হাঁটা থেমেছে
Walk timer|सैर का टाइमर|হাঁটার টাইমার
Walk summary|सैर का सार|হাঁটার সারাংশ
Interrupted walk|बीच में रुकी सैर|বাধাপ্রাপ্ত হাঁটা
Save walk|सैर सहेजें|হাঁটা রাখুন
Discard|हटाएँ|বাদ দিন
Discard walk|सैर हटाएँ|হাঁটা বাদ দিন
App settings|ऐप सेटिंग|অ্যাপ সেটিংস
Start a timer-only walk|सिर्फ़ टाइमर से सैर शुरू करें|শুধু টাইমার দিয়ে হাঁটা শুরু
Walk with GPS or heart rate|जीपीएस या हृदय गति के साथ सैर|জিপিএস বা হৃদস্পন্দনসহ হাঁটা
Walk goal|सैर का लक्ष्य|হাঁটার লক্ষ্য
Moving time|चलने का समय|হাঁটার সময়
Elapsed|बीता समय|কেটেছে
Cadence|कदमों की दर|পদক্ষেপের হার
Skip|छोड़ें|এড়িয়ে যান
Skip rest|आराम छोड़ें|বিশ্রাম বাদ দিন
Confirm|पक्का करें|নিশ্চিত করুন
Rest countdown|आराम की उलटी गिनती|বিশ্রামের কাউন্টডাউন
Rest alert timing|आराम की सूचना का समय|বিশ্রামের সংকেতের সময়
Rest countdown & locked-screen alerts|आराम की उलटी गिनती और लॉक स्क्रीन सूचना|বিশ্রামের কাউন্টডাউন ও লক স্ক্রিনের সংকেত
Lock-screen workout controls|लॉक स्क्रीन पर कसरत नियंत्रण|লক স্ক্রিনে ব্যায়াম নিয়ন্ত্রণ
Tap Skip again within 10 seconds|10 सेकंड में फिर छोड़ें दबाएँ|10 সেকেন্ডে আবার এড়িয়ে যান চাপুন
+15 s|+15 सेकंड|+15 সেকেন্ড
Repform · Rest|Repform · आराम|Repform · বিশ্রाम
Repform · Walk paused|Repform · सैर रुकी है|Repform · হাঁটা থেমেছে
Repform · Walking|Repform · चल रहे हैं|Repform · হাঁটছেন
Workout paused|कसरत रुकी है|ব্যায়াম থেমেছে
Repform workout|Repform कसरत|Repform ব্যায়াম
Tap again within 10 seconds|10 सेकंड में फिर दबाएँ|10 সেকেন্ডে আবার চাপুন
Tap an action twice to confirm|पक्का करने के लिए दो बार दबाएँ|নিশ্চিত করতে দুবার চাপুন
Start|शुरू करें|শুরু করুন
Stop|रोकें|থামান
Edit|बदलें|সম্পাদনা
Close|बंद करें|বন্ধ করুন
Open|खोलें|খুলুন
Add|जोड़ें|যোগ করুন
Previous|पिछला|আগের
Search|खोजें|খুঁজুন
Find an exercise or muscle|व्यायाम या मांसपेशी खोजें|ব্যায়াম বা পেশি খুঁজুন
Search rice, bhat, dal, roti…|चावल, दाल, रोटी खोजें…|ভাত, ডাল, রুটি খুঁজুন…
Food|खाना|খাবার
Calories|कैलोरी|ক্যালরি
Protein|प्रोटीन|প্রোটিন
Carbs|कार्बोहाइड्रेट|শর্করা
Fat|वसा|চর্বি
Body & strength|शरीर और ताकत|শরীর ও শক্তি
Strength|ताकत|শক্তি
Photos|तस्वीरें|ছবি
Report|रिपोर्ट|রিপোর্ট
Workout history|कसरत का इतिहास|ব্যায়ামের ইতিহাস
Exercise library|व्यायाम सूची|ব্যায়াম তালিকা
Add exercise|व्यायाम जोड़ें|ব্যায়াম যোগ করুন
Finish workout|कसरत पूरी करें|ব্যায়াম শেষ করুন
Common mistake|आम गलती|সাধারণ ভুল
Show correct|सही तरीका देखें|সঠিক ভঙ্গি দেখুন
Compare|तुलना करें|তুলনা করুন
Mirror|दर्पण जैसा दृश्य|আয়নার মতো
Reset view|दृश्य रीसेट करें|আগের দৃশ্য
Prepare|तैयार हों|প্রস্তুত হন
Work|अभ्यास|ব্যায়াম
Recover|आराम करें|বিশ্রাম নিন
Warm up|वार्म अप|ওয়ার্ম আপ
Cool down|धीरे शांत हों|ধীরে শান্ত হন
Goal reached|लक्ष्य पूरा हुआ|লক্ষ্য পূর্ণ হয়েছে
Halfway|आधा पूरा हुआ|অর্ধেক হয়েছে
Lap|चक्कर|ল্যাপ
Time for your Repform check-in|रेपफ़ॉर्म चेक-इन का समय|রেপফর্মে চেক ইন করার সময়
Repform is ready|रेपफ़ॉर्म तैयार है|রেপফর্ম প্রস্তুত
Hold|रुकें|ধরে রাখুন
Breathe evenly|समान गति से साँस लें|সমান তালে শ্বাস নিন
Breathe evenly throughout|पूरे समय समान गति से साँस लें|সমান তালে শ্বাস নিন
Breathe slowly|धीरे साँस लें|ধীরে শ্বাস নিন
Exhale on pull|खींचते समय साँस छोड़ें|টানার সময় শ্বাস ছাড়ুন
Inhale down|नीचे जाते समय साँस लें|নামার সময় শ্বাস নিন
Exhale out|बाहर ले जाते समय साँस छोड़ें|বাইরে ছড়াতে শ্বাস ছাড়ুন
Exhale to curl|मोड़ते समय साँस छोड़ें|ভাঁজ করতে শ্বাস ছাড়ুন
Exhale to reach|बढ़ाते समय साँस छोड़ें|বাড়ানোর সময় শ্বাস ছাড়ুন
Inhale back|वापस आते समय साँस लें|ফেরার সময় শ্বাস নিন
Exhale up|ऊपर जाते समय साँस छोड़ें|ওঠার সময় শ্বাস ছাড়ুন
Inhale on hinge|झुकते समय साँस लें|ঝোঁকার সময় শ্বাস নিন
Inhale to open|खोलते समय साँस लें|খোলার সময় শ্বাস নিন
Exhale to round|पीठ गोल करते समय साँस छोड़ें|পিঠ গোল করতে শ্বাস ছাড়ুন
Inhale toward wall|दीवार की ओर जाते समय साँस लें|দেয়ালের দিকে গিয়ে শ্বাস নিন
Exhale away|दूर जाते समय साँस छोड़ें|সরে আসতে শ্বাস ছাড়ুন
Keep breathing freely|सहज साँस लेते रहें|স্বাভাবিক শ্বাস নিন
Short, relaxed breaths|हल्की और सहज साँसें लें|হালকা স্বাভাবিক শ্বাস নিন
Audio workout|आवाज़ से अभ्यास|কথায় ব্যায়াম
Use the microphone for short on-device set entries. Audio is not saved. No cloud recognition fallback.|सेट बोलकर दर्ज करने के लिए माइक्रोफ़ोन का उपयोग करें। आवाज़ न सहेजी जाती है न क्लाउड पर भेजी जाती है।|সেট বলতে মাইক্রোফোন ব্যবহার করুন। অডিও রাখা হয় না বা ক্লাউডে পাঠানো হয় না।
This feature needs Android 12 or newer with on-device speech recognition. Use the manual set controls on this phone.|इसके लिए एंड्रॉयड 12 या नया संस्करण और फ़ोन पर आवाज़ पहचान चाहिए। अभी सेट खुद दर्ज करें।|অ্যান্ড্রয়েড ১২ বা পরের সংস্করণ ও ফোনে কথার স্বীকৃতি প্রয়োজন। আপাতত নিজে সেট লিখুন।
Allow voice input|आवाज़ की अनुमति दें|কথা বলার অনুমতি দিন
Install the selected offline voice and set cue volume above zero.|चुनी हुई भाषा की ऑफ़लाइन आवाज़ इंस्टॉल करें और संकेत की आवाज़ बढ़ाएँ।|বাছা ভাষার অফলাইন ভয়েস ইনস্টল করে সংকেতের আওয়াজ বাড়ান।
Start guided sets|निर्देशित सेट शुरू करें|নির্দেশসহ সেট শুরু করুন
Seconds before each entry|हर प्रविष्टि से पहले सेकंड|প্রতি সেট লেখার আগে সেকেন্ড
All sets logged. Review the workout.|सभी सेट दर्ज हुए। कसरत की समीक्षा करें।|সব সেট লেখা হয়েছে। ব্যায়াম দেখে নিন।
Recognition failed. Check offline language support.|बोली समझ नहीं आई। ऑफ़लाइन भाषा जाँचें।|কথা বোঝা যায়নি। অফলাইন ভাষা পরীক্ষা করুন।
Stop audio|आवाज़ रोकें|অডিও থামান
Waiting for rest|आराम पूरा होने की प्रतीक्षा|বিশ্রাম শেষ হওয়ার অপেক্ষা
Set in progress|सेट चल रहा है|সেট চলছে
Listening|सुन रहे हैं|শুনছি
Speaking|बोल रहे हैं|বলছি
Idle|तैयार|প্রস্তুত
Stopped|रुका हुआ|থেমেছে
Checking|जाँच जारी है|পরীক্ষা চলছে
Audio|आवाज़|অডিও
Confirmation unclear. Set not saved.|पुष्टि स्पष्ट नहीं। सेट नहीं सहेजा।|নিশ্চিত করা হয়নি। সেট রাখা হয়নি।
Could not parse that set. Try again.|सेट समझ नहीं आया। फिर कोशिश करें।|সেট বোঝা যায়নি। আবার বলুন।
Readback failed|दोहरा नहीं सके|পড়ে শোনানো যায়নি
Avoid|इससे बचें|এড়িয়ে চলুন
Drag to rotate|घुमाने के लिए खींचें|ঘোরাতে টানুন
YOUR PROGRAM|आपका कार्यक्रम|আপনার প্রোগ্রাম
30 WORKOUTS|30 कसरतें|30টি ব্যায়াম
Push, pull, legs & mobility|पुश, पुल, पैर और गतिशीलता|পুশ, পুল, পা ও নমনীয়তা
Choose the date of your first push workout. You can move it later from Profile.|पहली पुश कसरत की तारीख चुनें। इसे बाद में प्रोफ़ाइल से बदल सकते हैं।|প্রথম পুশ ব্যায়ামের তারিখ বাছুন। পরে প্রোফাইল থেকে বদলাতে পারবেন।
Time to train|अभ्यास का समय|ব্যায়ামের সময়
Test alarm|अलार्म जाँच|অ্যালার্ম পরীক্ষা
Open Repform for your workout|कसरत के लिए Repform खोलें|ব্যায়াম করতে Repform খুলুন
Open app|ऐप खोलें|অ্যাপ খুলুন
Dismiss|बंद करें|বন্ধ করুন
Reschedule|समय बदलें|সময় বদলান
Rest day|आराम का दिन|বিশ্রামের দিন
Walking|चलना|হাঁটা
Weekly review|साप्ताहिक समीक्षा|সাপ্তাহিক পর্যালোচনা
Weigh-in|वज़न दर्ज करें|ওজন লিখুন
All-day pedometer|पूरे दिन के कदम|সারাদিনের পদক্ষেপ
Tracking active|ट्रैकिंग चालू है|ট্র্যাকিং চলছে
Water +|पानी +|জল +
View walk|सैर देखें|হাঁটা দেখুন
No active walk|सैर चालू नहीं है|হাঁটা চলছে না
Start an empty workout|खाली कसरत शुरू करें|খালি ব্যায়াম শুরু করুন
Cycle complete|चक्र पूरा|চক্র শেষ
Push|पुश|পুশ
Pull|पुल|পুল
Legs|पैर|পা
Mobility|गतिशीलता|নমনীয়তা
Paused|रुका हुआ|থেমেছে
Today’s training|आज का अभ्यास|আজকের ব্যায়াম
30 workouts|30 कसरतें|30টি ব্যায়াম
Workout preview|कसरत की झलक|ব্যায়ামের ঝলক
Program complete|कार्यक्रम पूरा|প্রোগ্রাম শেষ
Up next|अगला अभ्यास|পরের ব্যায়াম
Continue training|अभ्यास जारी रखें|ব্যায়াম চালিয়ে যান
Chest, shoulders & triceps|छाती, कंधे और ट्राइसेप्स|বুক, কাঁধ ও ট্রাইসেপস
Back, biceps & forearms|पीठ, बाइसेप्स और अग्रबाहु|পিঠ, বাইসেপস ও হাতের নিচের অংশ
Legs, glutes & core|पैर, नितंब और धड़|পা, নিতম্ব ও কোর
Walking, mobility & core|सैर, गतिशीलता और धड़|হাঁটা, নমনীয়তা ও কোর
LEGS DAY|पैरों का दिन|লেগ ডে
MOBILITY|गतिशीलता|নমনীয়তা
Mon|सोम|সোম
Tue|मंगल|মঙ্গল
Wed|बुध|বুধ
Thu|गुरु|বৃহ
Fri|शुक्र|শুক্র
Sat|शनि|শনি
Sun|रवि|রবি
Completed|पूरा हुआ|শেষ
Skipped|छोड़ा गया|বাদ
Missed|छूट गया|ছুটেছে
Planned|नियोजित|পরিকল্পিত
Today|आज|আজ
Train|अभ्यास|ব্যায়াম
Body|शरीर|শরীর
Nutrition|पोषण|পুষ্টি
Profile|प्रोफ़ाइल|প্রোফাইল
Preferences|पसंद|পছন্দ
Personal settings|व्यक्तिगत सेटिंग|ব্যক্তিগত সেটিংস
Settings|सेटिंग|সেটিংস
Workout|कसरत|ব্যায়াম
Appearance|दिखावट|চেহারা
Workout alarm|कसरत का अलार्म|ব্যায়ামের অ্যালার্ম
Exercise weights|व्यायाम का वज़न|ব্যায়ামের ওজন
Measurement units|माप की इकाइयाँ|পরিমাপের একক
Timers & stopwatch|टाइमर और स्टॉपवॉच|টাইমার ও স্টপওয়াচ
Privacy & permissions|गोपनीयता और अनुमति|গোপনীয়তা ও অনুমতি
Offline & updates|ऑफ़लाइन और अपडेट|অফলাইন ও আপডেট
Save|सहेजें|সংরক্ষণ
Save changes|बदलाव सहेजें|পরিবর্তন রাখুন
Backups|बैकअप|ব্যাকআপ
Your data|आपका डेटा|আপনার তথ্য
Start workout|कसरत शुरू करें|শুরু করুন
Resume workout|कसरत जारी रखें|চালিয়ে যান
Review workout|कसरत देखें|ব্যায়াম দেখুন
Empty workout|खाली कसरत|খালি ব্যায়াম
My routines|मेरी दिनचर्या|আমার রুটিন
Create a routine|दिनचर्या बनाएँ|রুটিন তৈরি করুন
Partner training|साथ अभ्यास|জোড়ায় ব্যায়াম
Start walk|चलें|হাঁটা শুরু
Start timer|टाइमर शुरू करें|টাইমার শুরু
Stop & save|रोकें और सहेजें|থামিয়ে রাখুন
Walk history & goals|चलने का इतिहास और लक्ष्य|হাঁটার ইতিহাস ও লক্ষ্য
Log set|सेट दर्ज करें|সেট লিখুন
Set weight|वज़न चुनें|ওজন বাছুন
Undo|पूर्ववत करें|ফেরান
Skip set|सेट छोड़ें|সেট বাদ
Finish|समाप्त|শেষ
Continue|जारी रखें|চালিয়ে যান
Next|आगे|পরবর্তী
Save food|खाना सहेजें|খাবার রাখুন
Custom food|अपना खाना|নিজের খাবার
Food name|खाने का नाम|খাবারের নাম
Choose food|खाना चुनें|খাবার বাছুন
Food & hydration|खाना और पानी|খাবার ও জল
Water|पानी|জল
Weight|वज़न|ওজন
Measurements|माप|পরিমাপ
Progress photos|प्रगति की तस्वीरें|অগ্রগতির ছবি
Add a photo|तस्वीर जोड़ें|ছবি যোগ করুন
Sleep|नींद|ঘুম
Walking & cardio|चलना और कार्डियो|হাঁটা ও কার্ডিও
Exercises|व्यायाम|ব্যায়াম
History|इतिहास|ইতিহাস
Rest|आराम|বিশ্রাম
Reps|दोहराव|বার
Seconds|सेकंड|সেকেন্ড
Sets|सेट|সেট
Notes|नोट्स|নোট
Cancel|रद्द करें|বাতিল
Done|हो गया|হয়েছে
Remove|हटाएँ|সরান
All|सभी|সব
Recent|हाल के|সাম্প্রতিক
Saved|सहेजे गए|সংরক্ষিত
By meal|भोजन अनुसार|বেলা অনুযায়ী
Breakfast|नाश्ता|সকালের খাবার
Lunch|दोपहर का भोजन|দুপুরের খাবার
Dinner|रात का भोजन|রাতের খাবার
Date|तारीख|তারিখ
Time|समय|সময়
Pause|रोकें|বিরতি
Resume|जारी रखें|আবার শুরু
Rest complete|आराम पूरा हुआ|বিশ্রাম শেষ
Countdown complete|उलटी गिनती पूरी हुई|সময় শেষ
Hold complete|समय पूरा हुआ|ধরে রাখার সময় শেষ
Intervals complete|अंतराल पूरे हुए|ইন্টারভ্যাল শেষ
Switch sides when ready|तैयार हों तो तरफ बदलें|প্রস্তুত হলে পাশ বদলান
Both sides timed. Log the set.|दोनों तरफ हो गया। सेट दर्ज करें।|দুই পাশ শেষ। সেট লিখুন।
""".trim().lines().map {it.split('|')}.associateBy {it.first()}

private val quantityLabel=Regex("""(\d+) (exercises?|sets?|steps|reps)""")
private val lapNumber=Regex("""Lap (\d+)""")
internal fun String.localLabel(language:Int):String{
    if(language !in 1..2 || isBlank())return this
    (phrases[this]?:movementNames[this]?:foodNames[this])?.getOrNull(language)?.let {return it}
    if(" · " in this)return split(" · ").joinToString(" · "){it.localLabel(language)}
    quantityLabel.matchEntire(this)?.let {
        val word=when(it.groupValues[2]){"set","sets"->"Sets";"steps"->"Steps";"reps"->"Reps";else->"Exercises"}
        return it.groupValues[1]+" "+word.localLabel(language)
    }
    if(startsWith("DAY ") && drop(4).all {it.isDigit()})return (if(language==1)"दिन " else "দিন ")+drop(4)
    if(endsWith(" / 30 completed"))return removeSuffix(" completed")+" "+"Completed".localLabel(language)
    if(endsWith(" planned in a row")){
        val n=substringBefore(' ')
        return if(language==1)"लगातार $n दिन" else "টানা $n দিন"
    }
    lapNumber.matchEntire(this)?.let {return "Lap".localLabel(language)+" "+it.groupValues[1]}
    if(startsWith("Snooze ") && endsWith(" min")){
        val n=substringAfter(' ').substringBefore(' ')
        return if(language==1)"$n मिनट बाद" else "$n মিনিট পরে"
    }
    if(endsWith(" steps today"))return "Today".localLabel(language)+" · "+removeSuffix(" today").localLabel(language)
    for(prefix in listOf("Walk","Paused","Resume")){
        if(startsWith("$prefix "))return prefix.localLabel(language)+" "+substringAfter(' ').localLabel(language)
    }
    if(startsWith("Partner ") && endsWith(" ready")){
        val name=removePrefix("Partner ").removeSuffix(" ready")
        return if(language==1)"$name तैयार हैं" else "$name প্রস্তুত"
    }
    if(startsWith("Confirm ") && endsWith("?")){
        val action=removePrefix("Confirm ").dropLast(1).localLabel(language)
        return action+" · "+"Confirm".localLabel(language)+"?"
    }
    return this
}

@Composable internal fun LanguageSettings(){
    val c=app
    val p=c.s.prefs
    Choice("Language · भाषा · ভাষা",languages[p.language],languages){p.language=languages.indexOf(it);c.save()}
    Note("Install an offline voice for spoken cues.")
    PackSettings()
}
