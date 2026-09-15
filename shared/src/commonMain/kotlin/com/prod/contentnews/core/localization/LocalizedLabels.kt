package com.prod.contentnews.core.localization

import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.FeedHub
import com.prod.contentnews.core.model.InterestCard
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.NewsRegion

fun NewsRegion.localizedName(language: AppLanguage): String = when (language) {
    AppLanguage.Hindi -> when (this) {
        NewsRegion.Global -> "अंतरराष्ट्रीय"
        NewsRegion.India -> "भारत"
        NewsRegion.UnitedStates -> "संयुक्त राज्य"
        NewsRegion.UnitedKingdom -> "ब्रिटेन"
        NewsRegion.Europe -> "यूरोप"
        NewsRegion.Germany -> "जर्मनी"
    }
    AppLanguage.Marathi -> when (this) {
        NewsRegion.Global -> "आंतरराष्ट्रीय"
        NewsRegion.India -> "भारत"
        NewsRegion.UnitedStates -> "अमेरिका"
        NewsRegion.UnitedKingdom -> "ब्रिटन"
        NewsRegion.Europe -> "युरोप"
        NewsRegion.Germany -> "जर्मनी"
    }
    AppLanguage.Telugu -> when (this) {
        NewsRegion.Global -> "అంతర్జాతీయం"
        NewsRegion.India -> "భారత్"
        NewsRegion.UnitedStates -> "అమెరికా"
        NewsRegion.UnitedKingdom -> "బ్రిటన్"
        NewsRegion.Europe -> "యూరప్"
        NewsRegion.Germany -> "జర్మనీ"
    }
    AppLanguage.Malayalam -> when (this) {
        NewsRegion.Global -> "അന്താരാഷ്ട്രം"
        NewsRegion.India -> "ഇന്ത്യ"
        NewsRegion.UnitedStates -> "അമേരിക്ക"
        NewsRegion.UnitedKingdom -> "ബ്രിട്ടൻ"
        NewsRegion.Europe -> "യൂറോപ്പ്"
        NewsRegion.Germany -> "ജർമനി"
    }
    AppLanguage.Tamil -> when (this) {
        NewsRegion.Global -> "சர்வதேசம்"
        NewsRegion.India -> "இந்தியா"
        NewsRegion.UnitedStates -> "அமெரிக்கா"
        NewsRegion.UnitedKingdom -> "பிரிட்டன்"
        NewsRegion.Europe -> "ஐரோப்பா"
        NewsRegion.Germany -> "ஜெர்மனி"
    }
    AppLanguage.Kannada -> when (this) {
        NewsRegion.Global -> "ಅಂತಾರಾಷ್ಟ್ರೀಯ"
        NewsRegion.India -> "ಭಾರತ"
        NewsRegion.UnitedStates -> "ಅಮೆರಿಕ"
        NewsRegion.UnitedKingdom -> "ಬ್ರಿಟನ್"
        NewsRegion.Europe -> "ಯುರೋಪ್"
        NewsRegion.Germany -> "ಜರ್ಮನಿ"
    }
    AppLanguage.Bengali -> when (this) {
        NewsRegion.Global -> "আন্তর্জাতিক"
        NewsRegion.India -> "ভারত"
        NewsRegion.UnitedStates -> "আমেরিকা"
        NewsRegion.UnitedKingdom -> "ব্রিটেন"
        NewsRegion.Europe -> "ইউরোপ"
        NewsRegion.Germany -> "জার্মানি"
    }
    AppLanguage.Gujarati -> when (this) {
        NewsRegion.Global -> "આંતરરાષ્ટ્રીય"
        NewsRegion.India -> "ભારત"
        NewsRegion.UnitedStates -> "અમેરિકા"
        NewsRegion.UnitedKingdom -> "બ્રિટન"
        NewsRegion.Europe -> "યુરોપ"
        NewsRegion.Germany -> "જર્મની"
    }
    AppLanguage.Punjabi -> when (this) {
        NewsRegion.Global -> "ਅੰਤਰਰਾਸ਼ਟਰੀ"
        NewsRegion.India -> "ਭਾਰਤ"
        NewsRegion.UnitedStates -> "ਅਮਰੀਕਾ"
        NewsRegion.UnitedKingdom -> "ਬਰਤਾਨੀਆ"
        NewsRegion.Europe -> "ਯੂਰਪ"
        NewsRegion.Germany -> "ਜਰਮਨੀ"
    }
    AppLanguage.Odia -> when (this) {
        NewsRegion.Global -> "ଆନ୍ତର୍ଜାତୀୟ"
        NewsRegion.India -> "ଭାରତ"
        NewsRegion.UnitedStates -> "ଆମେରିକା"
        NewsRegion.UnitedKingdom -> "ବ୍ରିଟେନ୍"
        NewsRegion.Europe -> "ୟୁରୋପ୍"
        NewsRegion.Germany -> "ଜର୍ମାନୀ"
    }
    AppLanguage.Assamese -> when (this) {
        NewsRegion.Global -> "আন্তঃৰাষ্ট্ৰীয়"
        NewsRegion.India -> "ভাৰত"
        NewsRegion.UnitedStates -> "আমেৰিকা"
        NewsRegion.UnitedKingdom -> "ব্ৰিটেইন"
        NewsRegion.Europe -> "ইউৰোপ"
        NewsRegion.Germany -> "জাৰ্মানী"
    }
    AppLanguage.Urdu -> when (this) {
        NewsRegion.Global -> "بین الاقوامی"
        NewsRegion.India -> "بھارت"
        NewsRegion.UnitedStates -> "امریکہ"
        NewsRegion.UnitedKingdom -> "برطانیہ"
        NewsRegion.Europe -> "یورپ"
        NewsRegion.Germany -> "جرمنی"
    }
    else -> displayName
}

fun InterestCard.localizedLabel(language: AppLanguage): String {
    if (language == AppLanguage.English) return label
    val strings = LocalizedStrings.forLanguage(language)
    return when (this) {
        InterestCard.Trending -> when (language) {
            AppLanguage.Hindi -> "ट्रेंडिंग"
            AppLanguage.Marathi -> "ट्रेंडिंग"
            AppLanguage.Telugu -> "ట్రెండింగ్"
            AppLanguage.Malayalam -> "ട്രെൻഡിങ്"
            AppLanguage.Tamil -> "டிரெண்டிங்"
            AppLanguage.Kannada -> "ಟ್ರೆಂಡಿಂಗ್"
            AppLanguage.Bengali -> "ট্রেন্ডিং"
            AppLanguage.Gujarati -> "ટ્રેન્ડિંગ"
            AppLanguage.Punjabi -> "ਟ੍ਰੈਂਡਿੰਗ"
            AppLanguage.Odia -> "ଟ୍ରେଣ୍ଡିଂ"
            AppLanguage.Assamese -> "ট্ৰেণ্ডিং"
            AppLanguage.Urdu -> "ٹرینڈنگ"
            else -> label
        }
        InterestCard.MoneyAndBusiness -> when (language) {
            AppLanguage.Hindi -> "पैसा और बिज़नेस"
            AppLanguage.Marathi -> "पैसा आणि बिझनेस"
            AppLanguage.Telugu -> "డబ్బు & బిజినెస్"
            AppLanguage.Malayalam -> "പണം & ബിസിനസ്"
            AppLanguage.Tamil -> "பணம் & பிசினஸ்"
            AppLanguage.Kannada -> "ಹಣ & ಬಿಜಿನೆಸ್"
            AppLanguage.Bengali -> "টাকা ও ব্যবসা"
            AppLanguage.Gujarati -> "પૈસા અને બિઝનેસ"
            AppLanguage.Punjabi -> "ਪੈਸਾ ਅਤੇ ਬਿਜ਼ਨਸ"
            AppLanguage.Odia -> "ଟଙ୍କା ଓ ବ୍ୟବସାୟ"
            AppLanguage.Assamese -> "ধন আৰু ব্যৱসায়"
            AppLanguage.Urdu -> "پیسہ اور بزنس"
            else -> label
        }
        InterestCard.AiAndTechnology -> when (language) {
            AppLanguage.Hindi -> "एआई और तकनीक"
            AppLanguage.Marathi -> "एआय आणि तंत्रज्ञान"
            AppLanguage.Telugu -> "AI & టెక్"
            AppLanguage.Malayalam -> "AI & ടെക്"
            AppLanguage.Tamil -> "AI & டெக்"
            AppLanguage.Kannada -> "AI & ಟೆಕ್"
            AppLanguage.Bengali -> "AI ও টেক"
            AppLanguage.Gujarati -> "AI અને ટેક"
            AppLanguage.Punjabi -> "AI ਅਤੇ ਟੈਕ"
            AppLanguage.Odia -> "AI ଓ ଟେକ୍"
            AppLanguage.Assamese -> "AI আৰু টেক"
            AppLanguage.Urdu -> "AI اور ٹیک"
            else -> label
        }
        InterestCard.CricketAndSports -> strings.sportsHub
        InterestCard.Entertainment -> strings.cinemaHub
        InterestCard.India -> strings.indiaHub
        InterestCard.World -> when (language) {
            AppLanguage.Hindi -> "विश्व"
            AppLanguage.Marathi -> "विश्व"
            AppLanguage.Telugu -> "ప్రపంచం"
            AppLanguage.Malayalam -> "ലോകം"
            AppLanguage.Tamil -> "உலகம்"
            AppLanguage.Kannada -> "ಪ್ರಪಂಚ"
            AppLanguage.Bengali -> "বিশ্ব"
            AppLanguage.Gujarati -> "વિશ્વ"
            AppLanguage.Punjabi -> "ਸੰਸਾਰ"
            AppLanguage.Odia -> "ବିଶ୍ୱ"
            AppLanguage.Assamese -> "বিশ্ব"
            AppLanguage.Urdu -> "دنیا"
            else -> label
        }
        InterestCard.LocalNews -> strings.localHub
        InterestCard.Startups -> when (language) {
            AppLanguage.Hindi -> "स्टार्टअप"
            AppLanguage.Marathi -> "स्टार्टअप"
            AppLanguage.Telugu -> "స్టార్టప్‌లు"
            AppLanguage.Malayalam -> "സ്റ്റാർട്ടപ്പുകൾ"
            AppLanguage.Tamil -> "ஸ்டார்ட்அப்கள்"
            AppLanguage.Kannada -> "ಸ್ಟಾರ್ಟಪ್‌ಗಳು"
            AppLanguage.Bengali -> "স্টার্টআপ"
            AppLanguage.Gujarati -> "સ્ટાર્ટઅપ"
            AppLanguage.Punjabi -> "ਸਟਾਰਟਅੱਪ"
            AppLanguage.Odia -> "ଷ୍ଟାର୍ଟଅପ୍"
            AppLanguage.Assamese -> "ষ্টাৰ্টআপ"
            AppLanguage.Urdu -> "اسٹارٹ اپ"
            else -> label
        }
        InterestCard.Health -> when (language) {
            AppLanguage.Hindi -> "स्वास्थ्य"
            AppLanguage.Marathi -> "आरोग्य"
            AppLanguage.Telugu -> "ఆరోగ్యం"
            AppLanguage.Malayalam -> "ആരോഗ്യം"
            AppLanguage.Tamil -> "ஆரோக்கியம்"
            AppLanguage.Kannada -> "ಆರೋಗ್ಯ"
            AppLanguage.Bengali -> "স্বাস্থ্য"
            AppLanguage.Gujarati -> "આરોગ્ય"
            AppLanguage.Punjabi -> "ਸਿਹਤ"
            AppLanguage.Odia -> "ସ୍ୱାସ୍ଥ୍ୟ"
            AppLanguage.Assamese -> "স্বাস্থ্য"
            AppLanguage.Urdu -> "صحت"
            else -> label
        }
        InterestCard.Learning -> when (language) {
            AppLanguage.Hindi -> "सीखना"
            AppLanguage.Marathi -> "शिकणे"
            AppLanguage.Telugu -> "నేర్చుకోవడం"
            AppLanguage.Malayalam -> "പഠനം"
            AppLanguage.Tamil -> "கற்றல்"
            AppLanguage.Kannada -> "ಕಲಿಕೆ"
            AppLanguage.Bengali -> "শেখা"
            AppLanguage.Gujarati -> "શીખવું"
            AppLanguage.Punjabi -> "ਸਿੱਖਣਾ"
            AppLanguage.Odia -> "ଶିକ୍ଷା"
            AppLanguage.Assamese -> "শিকা"
            AppLanguage.Urdu -> "سیکھنا"
            else -> label
        }
        InterestCard.Cybersecurity -> when (language) {
            AppLanguage.Hindi -> "साइबर सुरक्षा"
            else -> label
        }
        InterestCard.Space -> when (language) {
            AppLanguage.Hindi -> "अंतरिक्ष"
            else -> label
        }
        InterestCard.Gaming -> when (language) {
            AppLanguage.Hindi -> "गेमिंग"
            else -> label
        }
        InterestCard.Climate -> when (language) {
            AppLanguage.Hindi -> "जलवायु"
            else -> label
        }
        InterestCard.Gadgets -> when (language) {
            AppLanguage.Hindi -> "गैजेट्स"
            else -> label
        }
        InterestCard.FinTech -> when (language) {
            AppLanguage.Hindi -> "फिनटेक"
            else -> label
        }
        InterestCard.Automotive -> when (language) {
            AppLanguage.Hindi -> "ऑटो टेक"
            else -> label
        }
        InterestCard.Robotics -> when (language) {
            AppLanguage.Hindi -> "रोबोटिक्स"
            else -> label
        }
        InterestCard.Programming -> when (language) {
            AppLanguage.Hindi -> "प्रोग्रामिंग"
            else -> label
        }
        InterestCard.AiPolicy -> when (language) {
            AppLanguage.Hindi -> "एआई नीति"
            else -> label
        }
        InterestCard.IndiaTech -> when (language) {
            AppLanguage.Hindi -> "इंडिया टेक"
            else -> label
        }
    }
}

fun FeedHub.localizedName(language: AppLanguage): String {
    val strings = LocalizedStrings.forLanguage(language)
    return when (this) {
        FeedHub.Local -> strings.localHub
        FeedHub.India -> strings.indiaHub
        FeedHub.World -> when (language) {
            AppLanguage.Hindi -> "विश्व"
            AppLanguage.Marathi -> "विश्व"
            AppLanguage.Telugu -> "ప్రపంచం"
            AppLanguage.Tamil -> "உலகம்"
            AppLanguage.Bengali -> "বিশ্ব"
            else -> displayName
        }
        FeedHub.HowToUseAi -> when (language) {
            AppLanguage.Hindi -> "एआई लर्निंग"
            else -> displayName
        }
        FeedHub.JobsAndCareers -> strings.jobsHub
        FeedHub.Sports -> strings.sportsHub
        FeedHub.Cinema -> strings.cinemaHub
        FeedHub.Schemes -> strings.schemesHub
        FeedHub.DailyRitual -> displayName
        FeedHub.General -> when (language) {
            AppLanguage.Hindi -> "सामान्य"
            AppLanguage.Marathi -> "सामान्य"
            else -> displayName
        }
        FeedHub.BusinessNews -> when (language) {
            AppLanguage.Hindi -> "व्यापार"
            AppLanguage.Marathi -> "व्यवसाय"
            AppLanguage.Telugu -> "వ్యాపారం"
            AppLanguage.Tamil -> "வணிகம்"
            else -> displayName
        }
        FeedHub.EntertainmentNews -> when (language) {
            AppLanguage.Hindi -> "मनोरंजन"
            AppLanguage.Marathi -> "मनोरंजन"
            AppLanguage.Telugu -> "వినోదం"
            AppLanguage.Tamil -> "பொழுதுபோக்கு"
            AppLanguage.Bengali -> "বিনোদন"
            AppLanguage.Kannada -> "ಮನರಂಜನೆ"
            AppLanguage.Malayalam -> "വിനോദം"
            AppLanguage.Gujarati -> "મનોરંજન"
            AppLanguage.Punjabi -> "ਮਨੋਰੰਜਨ"
            else -> displayName
        }
        FeedHub.HealthNews -> when (language) {
            AppLanguage.Hindi -> "स्वास्थ्य"
            AppLanguage.Marathi -> "आरोग्य"
            else -> displayName
        }
        FeedHub.ScienceNews -> when (language) {
            AppLanguage.Hindi -> "विज्ञान"
            AppLanguage.Marathi -> "विज्ञान"
            else -> displayName
        }
        FeedHub.PoliticsNews -> when (language) {
            AppLanguage.Hindi -> "राजनीति"
            AppLanguage.Marathi -> "राजकारण"
            AppLanguage.Telugu -> "రాజకీయాలు"
            AppLanguage.Tamil -> "அரசியல்"
            AppLanguage.Bengali -> "রাজনীতি"
            AppLanguage.Kannada -> "ರಾಜಕೀಯ"
            AppLanguage.Malayalam -> "രാഷ്ട്രീയം"
            AppLanguage.Gujarati -> "રાજકારણ"
            AppLanguage.Punjabi -> "ਰਾਜਨੀਤੀ"
            else -> displayName
        }
        FeedHub.Technology -> when (language) {
            AppLanguage.Hindi -> "तकनीक"
            AppLanguage.Marathi -> "तंत्रज्ञान"
            AppLanguage.Telugu -> "టెక్నాలజీ"
            AppLanguage.Tamil -> "தொழில்நுட்பம்"
            AppLanguage.Bengali -> "প্রযুক্তি"
            AppLanguage.Kannada -> "ತಂತ್ರಜ್ಞಾನ"
            AppLanguage.Malayalam -> "സാങ്കേതികവിദ്യ"
            AppLanguage.Gujarati -> "ટેક્નોલોજી"
            AppLanguage.Punjabi -> "ਤਕਨਾਲੋਜੀ"
            else -> displayName
        }
        else -> displayName
    }
}

fun NewsCategory.localizedName(language: AppLanguage): String {
    if (language == AppLanguage.English) return displayName
    return when (this) {
        NewsCategory.DistrictNews -> LocalizedStrings.forLanguage(language).localHub
        NewsCategory.Jobs, NewsCategory.LocalJobs, NewsCategory.Hiring ->
            LocalizedStrings.forLanguage(language).jobsHub
        NewsCategory.Sports -> LocalizedStrings.forLanguage(language).sportsHub
        NewsCategory.Bollywood, NewsCategory.Entertainment ->
            LocalizedStrings.forLanguage(language).cinemaHub
        NewsCategory.GovernmentSchemes, NewsCategory.GovernmentPolicies ->
            LocalizedStrings.forLanguage(language).schemesHub
        else -> displayName
    }
}

fun stripLabelLocalized(label: String, language: AppLanguage): String {
    val strings = LocalizedStrings.forLanguage(language)
    return when (label) {
        FeedHub.TRENDING_LABEL, "Trending", "For You", "Mix", "Today", "My Feed" -> strings.forYou
        FeedHub.VIDEOS_LABEL, "Videos" -> when (language) {
            AppLanguage.Hindi -> "वीडियो"
            AppLanguage.Marathi -> "व्हिडिओ"
            AppLanguage.Telugu -> "వీడియోలు"
            AppLanguage.Tamil -> "வீடியோக்கள்"
            AppLanguage.Bengali -> "ভিডিও"
            else -> label
        }
        FeedHub.TRENDING_AI_LABEL, "Trending AI", "Trending Tech AI", "AI Pulse" -> when (language) {
            AppLanguage.Hindi -> "ट्रेंडिंग AI"
            AppLanguage.Marathi -> "ट्रेंडिंग AI"
            AppLanguage.Telugu -> "ట్రెండింగ్ AI"
            AppLanguage.Tamil -> "டிரெண்டிங் AI"
            AppLanguage.Bengali -> "ট্রেন্ডিং AI"
            else -> FeedHub.TRENDING_AI_LABEL
        }
        "More" -> strings.more
        else -> FeedHub.fromDisplayName(label)?.localizedName(language) ?: label
    }
}
