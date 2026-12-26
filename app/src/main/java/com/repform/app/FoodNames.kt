package com.repform.app

internal val foodNames="""
Rice, cooked|पके चावल|ভাত
Roti, plain|सादी रोटी|রুটি
Dal, cooked|पकी दाल|ডাল
Chicken breast, cooked|पका चिकन ब्रेस्ट|রান্না করা মুরগির বুকের মাংস
Egg, boiled|उबला अंडा|সেদ্ধ ডিম
Rohu, cooked|पकी रोहू मछली|রান্না করা রুই মাছ
Paneer|पनीर|পনির
Soya chunks, dry|सूखी सोया बड़ी|শুকনো সয়াবিন বড়ি
Curd, plain|सादा दही|টক দই
Milk, toned|टोन्ड दूध|টোনড দুধ
Banana|केला|কলা
Oats, dry|सूखे ओट्स|শুকনো ওটস
Roasted chana|भुना चना|ভাজা ছোলা
Rajma, cooked|पका राजमा|রান্না করা রাজমা
Chickpeas, cooked|पके छोले|সেদ্ধ ছোলা
Idli|इडली|ইডলি
Dosa, plain|सादा डोसा|সাদা ধোসা
Sambar|सांभर|সাম্বার
Poha, cooked|पोहा|চিঁড়ের পোলাও
Mixed vegetables|मिली-जुली सब्ज़ियाँ|মিশ্র সবজি
Peanuts|मूँगफली|চিনাবাদাম
Apple|सेब|আপেল
Potato, boiled|उबला आलू|সেদ্ধ আলু
Cooking oil|खाना पकाने का तेल|রান্নার তেল
Ghee|घी|ঘি
Tofu|टोफ़ू|টোফু
Brown bread|ब्राउन ब्रेड|বাদামি পাউরুটি
Peanut butter|पीनट बटर|চিনাবাদামের মাখন
Khichdi|खिचड़ी|খিচুড়ি
Upma|उपमा|উপমা
Aam panna|आम पन्ना|আমপোড়ার শরবত
Banana milkshake|बनाना मिल्कशेक|কলার মিল্কশেক
Mango shake|मैंगो शेक|আমের শেক
Sweet lassi|मीठी लस्सी|মিষ্টি লস্যি
Salted lassi|नमकीन लस्सी|নোনতা লস্যি
Chilli cheese sandwich|चिली चीज़ सैंडविच|চিলি চিজ স্যান্ডউইচ
Sandwich with egg|अंडे का सैंडविच|ডিমের স্যান্ডউইচ
Cucumber sandwich|खीरे का सैंडविच|শসার স্যান্ডউইচ
Plain paratha|सादा पराठा|সাদা পরোটা
Aloo paratha|आलू पराठा|আলুর পরোটা
Mooli paratha|मूली पराठा|মুলোর পরোটা
Gobi paratha|गोभी पराठा|ফুলকপির পরোটা
Dal paratha|दाल पराठा|ডালের পরোটা
Keema paratha|कीमा पराठा|কিমার পরোটা
Paneer paratha|पनीर पराठा|পনিরের পরোটা
Plain pulao|सादा पुलाव|সাদা পোলাও
Veg pulao|वेज पुलाव|সবজি পোলাও
Mushroom pulao|मशरूम पुलाव|মাশরুম পোলাও
Mutton biryani|मटन बिरयानी|মটন বিরিয়ানি
Veg biryani|वेज बिरयानी|সবজি বিরিয়ানি
Naan|नान|নান
Masala dosa|मसाला डोसा|মশলা ধোসা
Rava dosa|रवा डोसा|সুজির ধোসা
Kathi roll with paneer|पनीर काठी रोल|পনির কাঠি রোল
Matar paneer|मटर पनीर|মটর পনির
Palak paneer|पालक पनीर|পালং পনির
Shahi paneer|शाही पनीर|শাহি পনির
Butter paneer|बटर पनीर|বাটার পনির
Kadhai paneer|कड़ाही पनीर|কড়াই পনির
Chicken curry|चिकन करी|মুরগির ঝোল
Fish curry|मछली करी|মাছের ঝোল
Fish tikka|फ़िश टिक्का|মাছের টিক্কা
Chawal ki kheer|चावल की खीर|চালের পায়েস
Seviyan kheer|सेवई की खीर|সেমাই পায়েস
Gajar halwa|गाजर का हलवा|গাজরের হালুয়া
Cheese pizza, recipe|चीज़ पिज़्ज़ा|চিজ পিৎজা
Paneer tikka|पनीर टिक्का|পনির টিক্কা
Dhokla|ढोकला|ঢোকলা
Black rice pudding|काले चावल की खीर|কালো চালের পায়েস
Onion raita|प्याज़ का रायता|পেঁয়াজের রায়তা
Besan chilla|बेसन चीला|বেসনের চিলা
Moong dosa|मूंग डोसा|মুগ ডালের ধোসা
Methi thepla|मेथी थेपला|মেথি থেপলা
Pav bhaji|पाव भाजी|পাও ভাজি
Jowar dosa|ज्वार डोसा|জোয়ারের ধোসা
Dalia khichdi|दलिया खिचड़ी|ডালিয়ার খিচুড়ি
Plain corn chips|सादे कॉर्न चिप्स|সাধারণ ভুট্টার চিপস
Salted hard pretzels|नमकीन प्रेट्ज़ेल|নোনতা প্রেটজেল
White corn tortilla chips|सफ़ेद मक्के के टॉर्टिला चिप्स|সাদা ভুট্টার টর্টিলা চিপস
Restaurant egg roll|रेस्तराँ का एग रोल|রেস্তোরাঁর এগ রোল
Restaurant veg fried rice|रेस्तराँ का वेज फ़्राइड राइस|রেস্তোরাঁর সবজি ফ্রাইড রাইস
Restaurant lemon chicken|रेस्तराँ का लेमन चिकन|রেস্তোরাঁর লেমন চিকেন
Restaurant kung pao chicken|रेस्तराँ का कुंग पाओ चिकन|রেস্তোরাঁর কুং পাও চিকেন
Restaurant veg lo mein|रेस्तराँ का वेज लो मीन|রেস্তোরাঁর সবজি লো মেইন
Restaurant orange chicken|रेस्तराँ का ऑरेंज चिकन|রেস্তোরাঁর অরেঞ্জ চিকেন
Restaurant spaghetti bolognese|रेस्तराँ की स्पेगेटी बोलोनीज़|রেস্তোরাঁর স্প্যাগেটি বোলোনিজ
Restaurant shrimp with vegetables|रेस्तराँ के सब्ज़ी और झींगे|রেস্তোরাঁর সবজি দিয়ে চিংড়ি
Restaurant sweet & sour chicken|रेस्तराँ का खट्टा-मीठा चिकन|রেস্তোরাঁর টক মিষ্টি চিকেন
Restaurant chicken chow mein|रेस्तराँ की चिकन चाउमीन|রেস্তোরাঁর চিকেন চাউমিন
Cucumber with skin, raw|छिलके सहित कच्चा खीरा|খোসাসহ কাঁচা শসা
Sprouted lentils, raw|अंकुरित मसूर|অঙ্কুরিত মসুর ডাল
Raw spinach|कच्चा पालक|কাঁচা পালং শাক
Kellogg's Nutri-Grain fruit bar|केलॉग्स न्यूट्री ग्रेन फ़्रूट बार|কেলগস নিউট্রি গ্রেন ফ্রুট বার
Cooked millet|पका बाजरा|রান্না করা বাজরা
Dry quinoa|सूखा क्विनोआ|শুকনো কিনোয়া
Whole wheat atta|गेहूँ का आटा|গমের আটা
Cooked quinoa|पका क्विनोआ|রান্না করা কিনোয়া
Plain cooked pasta|सादा उबला पास्ता|সেদ্ধ পাস্তা
Restaurant tomato spaghetti|रेस्तराँ की टमाटर स्पेगेटी|রেস্তোরাঁর টমেটো স্প্যাগেটি
Fresh garlic|ताज़ा लहसुन|তাজা রসুন
Fresh ginger|ताज़ा अदरक|তাজা আদা
Yellow capsicum, raw|कच्ची पीली शिमला मिर्च|কাঁচা হলুদ ক্যাপসিকাম
Salted potato crisps|नमकीन आलू चिप्स|নোনতা আলুর চিপস
Kellogg's Rice Krispies Treats square|केलॉग्स राइस क्रिस्पीज़ ट्रीट्स|কেলগস রাইস ক্রিসপিজ ট্রিটস
Kellogg's low-fat almond granola bar|केलॉग्स कम वसा बादाम ग्रेनोला बार|কেলগস কম ফ্যাটের কাঠবাদাম গ্র্যানোলা বার
Dry millet|सूखा बाजरा|শুকনো বাজরা
Brown rice, dry|सूखे भूरे चावल|শুকনো বাদামি চাল
Brown rice, cooked|पके भूरे चावल|বাদামি ভাত
Restaurant fries|रेस्तराँ की फ़्रेंच फ़्राइज़|রেস্তোরাঁর ফ্রেঞ্চ ফ্রাই
Fresh mango|ताज़ा आम|তাজা আম
Raw cauliflower|कच्ची फूलगोभी|কাঁচা ফুলকপি
Raw onion|कच्चा प्याज़|কাঁচা পেঁয়াজ
Red capsicum, raw|कच्ची लाल शिमला मिर्च|কাঁচা লাল ক্যাপসিকাম
Cashews, raw|कच्चे काजू|কাঁচা কাজু
English walnuts|अखरोट|আখরোট
Pearl barley, dry|सूखा जौ|শুকনো যব
Raw broccoli|कच्ची ब्रोकली|কাঁচা ব্রকলি
Raw carrot|कच्ची गाजर|কাঁচা গাজর
Fresh green peas|ताज़ी हरी मटर|তাজা কড়াইশুঁটি
Green capsicum, raw|कच्ची हरी शिमला मिर्च|কাঁচা সবুজ ক্যাপসিকাম
Fresh red tomato|ताज़ा लाल टमाटर|তাজা লাল টমেটো
Whole almonds|साबुत बादाम|গোটা কাঠবাদাম
Unsalted potato crisps|बिना नमक आलू चिप्स|লবণহীন আলুর চিপস
Plain single hamburger|सादा हैमबर्गर|সাধারণ হ্যামবার্গার
Fat-free Greek yogurt|वसा रहित ग्रीक दही|ফ্যাটবিহীন গ্রিক দই
Low-fat Greek yogurt|कम वसा वाला ग्रीक दही|কম ফ্যাটের গ্রিক দই
Fortified whole milk|पोषक तत्वों वाला फुल क्रीम दूध|পুষ্টিসমৃদ্ধ পূর্ণ ফ্যাটের দুধ
Full-fat Greek yogurt|फुल क्रीम ग्रीक दही|পূর্ণ ফ্যাটের গ্রিক দই
Fresh egg white|अंडे की सफ़ेदी|ডিমের সাদা অংশ
Salted butter|नमकीन मक्खन|নোনতা মাখন
""".trim().lines().map {it.split('|')}.associateBy {it.first()}
