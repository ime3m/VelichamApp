package com.example.data.worship

enum class DuaCategory(val displayName: String) {
    MORNING_EVENING("Morning & Evening"),
    EATING("Eating"),
    SLEEP_WAKING("Sleep & Waking"),
    TRAVEL("Travel"),
    WUDU("Wudu"),
    MOSQUE("Mosque"),
    HOME("Home"),
    PROTECTION("Protection"),
    FORGIVENESS("Forgiveness"),
    HEALTH("Health & Well-Being"),
    HAJJ_UMRAH("Hajj & Umrah"),
    QURANIC("Duas from the Quran"),
    RAMADAN("Ramadan")
}

data class AuthenticDua(
    val id: String,
    val title: String,
    val category: DuaCategory,
    val arabic: String,
    val transliteration: String,
    val translation: String,
    val reference: String
)

data class TasbihPresetPhrase(
    val key: String,
    val arabic: String,
    val transliteration: String,
    val meaning: String,
    val reference: String,
    val suggestedTarget: Int
)

/**
 * Curated offline collection of authentic Duas across 13 categories
 * strictly grounded in the Noble Quran and primary Sunni Hadith collections.
 */
object DuaCatalog {

    val tasbihPresets: List<TasbihPresetPhrase> = listOf(
        TasbihPresetPhrase(
            key = "subhanallah",
            arabic = "سُبْحَانَ اللَّهِ",
            transliteration = "SubhanAllah",
            meaning = "Glory be to Allah",
            reference = "Sahih Muslim 597",
            suggestedTarget = 33
        ),
        TasbihPresetPhrase(
            key = "alhamdulillah",
            arabic = "الْحَمْدُ لِلَّهِ",
            transliteration = "Alhamdulillah",
            meaning = "All praise is for Allah",
            reference = "Sahih Muslim 597",
            suggestedTarget = 33
        ),
        TasbihPresetPhrase(
            key = "allahu_akbar",
            arabic = "اللَّهُ أَكْبَرُ",
            transliteration = "Allahu Akbar",
            meaning = "Allah is the Greatest",
            reference = "Sahih Muslim 597",
            suggestedTarget = 33
        ),
        TasbihPresetPhrase(
            key = "astaghfirullah",
            arabic = "أَسْتَغْفِرُ اللَّهَ",
            transliteration = "Astaghfirullah",
            meaning = "I seek forgiveness from Allah",
            reference = "Sahih Muslim 2702",
            suggestedTarget = 100
        ),
        TasbihPresetPhrase(
            key = "subhanallahi_wa_bihamdihi",
            arabic = "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ",
            transliteration = "SubhanAllahi wa bi-hamdihi",
            meaning = "Glory be to Allah and praise Him",
            reference = "Sahih al-Bukhari 6405 · Sahih Muslim 2692",
            suggestedTarget = 100
        ),
        TasbihPresetPhrase(
            key = "la_ilaha_illallah_wahdahu",
            arabic = "لَا إِلَٰهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَىٰ كُلِّ شَيْءٍ قَدِيرٌ",
            transliteration = "La ilaha illallahu wahdahu la sharika lah, lahul-mulku wa lahul-hamdu wa Huwa 'ala kulli shay'in qadir",
            meaning = "None has the right to be worshipped except Allah alone, without partner; to Him belongs all sovereignty and praise, and He is over all things omnipotent.",
            reference = "Sahih al-Bukhari 3293 · Sahih Muslim 2691",
            suggestedTarget = 100
        ),
        TasbihPresetPhrase(
            key = "la_hawla",
            arabic = "لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ",
            transliteration = "La hawla wa la quwwata illa billah",
            meaning = "There is no might nor power except through Allah",
            reference = "Sahih al-Bukhari 4205 · Sahih Muslim 2704",
            suggestedTarget = 33
        )
    )

    val allDuas: List<AuthenticDua> = listOf(
        // 1. Morning & Evening
        AuthenticDua(
            id = "me_yahayyu",
            title = "Seeking Mercy and Rectification of All Affairs",
            category = DuaCategory.MORNING_EVENING,
            arabic = "يَا حَيُّ يَا قَيُّومُ بِرَحْمَتِكَ أَسْتَغِيثُ أَصْلِحْ لِي شَأْنِي كُلَّهُ وَلَا تَكِلْنِي إِلَىٰ نَفْسِي طَرْفَةَ عَيْنٍ",
            transliteration = "Ya Hayyu ya Qayyumu bi-rahmatika astaghith, aslih li sha'ni kullahu wa la takilni ila nafsi tarfata 'ayn.",
            translation = "O Ever-Living, O Sustainer, in Your mercy I seek relief. Rectify for me all of my affairs and do not leave me to myself even for the blink of an eye.",
            reference = "Al-Mustadrak (al-Hakim) 1/545 · As-Sunan al-Kubra (an-Nasa'i) 10405"
        ),
        AuthenticDua(
            id = "me_bika_asbahna",
            title = "Entrusting the Morning to Allah",
            category = DuaCategory.MORNING_EVENING,
            arabic = "اللَّهُمَّ بِكَ أَصْبَحْنَا، وَبِكَ أَمْسَيْنَا، وَبِكَ نَحْيَا، وَبِكَ نَمُوتُ، وَإِلَيْكَ النُّشُورُ",
            transliteration = "Allahumma bika asbahna, wa bika amsayna, wa bika nahya, wa bika namutu, wa ilaykan-nushur.",
            translation = "O Allah, by Your leave we have reached the morning and by Your leave we have reached the evening, by Your leave we live and die and unto You is our resurrection.",
            reference = "Jami' at-Tirmidhi 3391 · Sunan Abi Dawud 5068"
        ),

        // 2. Before & After Eating
        AuthenticDua(
            id = "eat_before",
            title = "Before Eating",
            category = DuaCategory.EATING,
            arabic = "بِسْمِ اللَّهِ",
            transliteration = "Bismillah (and if forgotten at the start: Bismillahi fi awwalihi wa akhirihi).",
            translation = "In the name of Allah (and if one forgets at the beginning: In the name of Allah at its beginning and at its end).",
            reference = "Sahih al-Bukhari 5376 · Sunan Abi Dawud 3767"
        ),
        AuthenticDua(
            id = "eat_after",
            title = "After Finishing a Meal",
            category = DuaCategory.EATING,
            arabic = "الْحَمْدُ لِلَّهِ الَّذِي أَطْعَمَنِي هَٰذَا وَرَزَقَنِيهِ مِنْ غَيْرِ حَوْلٍ مِنِّي وَلَا قُوَّةٍ",
            transliteration = "Alhamdulillahil-ladhi at'amani hadha wa razaqanihi min ghayri hawlin minni wa la quwwah.",
            translation = "All praise is for Allah who fed me this and provided it for me without any might nor power from myself.",
            reference = "Sunan Abi Dawud 4023 · Jami' at-Tirmidhi 3458"
        ),

        // 3. Before Sleeping & After Waking Up
        AuthenticDua(
            id = "sleep_before",
            title = "Before Going to Sleep",
            category = DuaCategory.SLEEP_WAKING,
            arabic = "بِاسْمِكَ اللَّهُمَّ أَمُوتُ وَأَحْيَا",
            transliteration = "Bismika Allahumma amutu wa ahya.",
            translation = "In Your name, O Allah, I die and I live.",
            reference = "Sahih al-Bukhari 6324"
        ),
        AuthenticDua(
            id = "sleep_waking",
            title = "Upon Waking Up",
            category = DuaCategory.SLEEP_WAKING,
            arabic = "الْحَمْدُ لِلَّهِ الَّذِي أَحْيَانَا بَعْدَ مَا أَمَاتَنَا وَإِلَيْهِ النُّشُورُ",
            transliteration = "Alhamdulillahil-ladhi ahyana ba'da ma amatana wa ilayhin-nushur.",
            translation = "All praise is for Allah who gave us life after having taken it from us, and unto Him is the resurrection.",
            reference = "Sahih al-Bukhari 6312"
        ),

        // 4. Travel
        AuthenticDua(
            id = "travel_mount",
            title = "Supplication for Travel",
            category = DuaCategory.TRAVEL,
            arabic = "سُبْحَانَ الَّذِي سَخَّرَ لَنَا هَٰذَا وَمَا كُنَّا لَهُ مُقْرِنِينَ ۝ وَإِنَّا إِلَىٰ رَبِّنَا لَمُنقَلِبُونَ ۝ اللَّهُمَّ إِنَّا نَسْأَلُكَ فِي سَفَرِنَا هَٰذَا الْبِرَّ وَالتَّقْوَىٰ، وَمِنَ الْعَمَلِ مَا تَرْضَىٰ، اللَّهُمَّ هَوِّنْ عَلَيْنَا سَفَرَنَا هَٰذَا وَاطْوِ عَنَّا بُعْدَهُ",
            transliteration = "Subhanal-ladhi sakhkhara lana hadha wa ma kunna lahu muqrinin, wa inna ila Rabbina la-munqalibun. Allahumma inna nas'aluka fi safarina hadhal-birra wat-taqwa, wa minal-'amali ma tarda. Allahumma hawwin 'alayna safarana hadha watwi 'anna bu'dah.",
            translation = "Glory is to Him who has subjected this to us, and we could never have done it by our efforts. And surely, to our Lord we shall return. O Allah, we ask You on this journey of ours for righteousness, piety, and deeds that please You. O Allah, make this journey easy for us and shorten its distance for us.",
            reference = "Quran 43:13-14 · Sahih Muslim 1342"
        ),
        AuthenticDua(
            id = "travel_return",
            title = "Returning from Travel",
            category = DuaCategory.TRAVEL,
            arabic = "آيِبُونَ تَائِبُونَ عَابِدُونَ لِرَبِّنَا حَامِدُونَ",
            transliteration = "Ayibuna, ta'ibuna, 'abiduna, li-Rabbina hamidun.",
            translation = "We return, repenting, worshipping, and praising our Lord.",
            reference = "Sahih Muslim 1342"
        ),

        // 5. Wudu
        AuthenticDua(
            id = "wudu_before",
            title = "Before Performing Wudu",
            category = DuaCategory.WUDU,
            arabic = "بِسْمِ اللَّهِ",
            transliteration = "Bismillah.",
            translation = "In the name of Allah.",
            reference = "Sunan Abi Dawud 101 · Sunan Ibn Majah 399"
        ),
        AuthenticDua(
            id = "wudu_after",
            title = "After Completing Wudu",
            category = DuaCategory.WUDU,
            arabic = "أَشْهَدُ أَنْ لَا إِلَٰهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، وَأَشْهَدُ أَنَّ مُحَمَّدًا عَبْدُهُ وَرَسُولُهُ، اللَّهُمَّ اجْعَلْنِي مِنَ التَّوَّابِينَ وَاجْعَلْنِي مِنَ الْمُتَطَهِّرِينَ",
            transliteration = "Ashhadu an la ilaha illallahu wahdahu la sharika lah, wa ashhadu anna Muhammadan 'abduhu wa rasuluh. Allahummaj'alni minat-tawwabina waj'alni minal-mutatahhirin.",
            translation = "I bear witness that none has the right to be worshipped except Allah alone without partner, and I bear witness that Muhammad is His servant and Messenger. O Allah, make me among those who turn in repentance and make me among those who purify themselves.",
            reference = "Sahih Muslim 234 · Jami' at-Tirmidhi 55"
        ),

        // 6. Entering & Leaving the Mosque
        AuthenticDua(
            id = "mosque_enter",
            title = "Upon Entering the Mosque",
            category = DuaCategory.MOSQUE,
            arabic = "اللَّهُمَّ افْتَحْ لِي أَبْوَابَ رَحْمَتِكَ",
            transliteration = "Allahummaf-tah li abwaba rahmatik.",
            translation = "O Allah, open for me the gates of Your mercy.",
            reference = "Sahih Muslim 713"
        ),
        AuthenticDua(
            id = "mosque_leave",
            title = "Upon Leaving the Mosque",
            category = DuaCategory.MOSQUE,
            arabic = "اللَّهُمَّ إِنِّي أَسْأَلُكَ مِنْ فَضْلِكَ",
            transliteration = "Allahumma inni as'aluka min fadlik.",
            translation = "O Allah, indeed I ask You from Your bounty.",
            reference = "Sahih Muslim 713"
        ),

        // 7. Entering & Leaving the Home
        AuthenticDua(
            id = "home_leave",
            title = "When Leaving the Home",
            category = DuaCategory.HOME,
            arabic = "بِسْمِ اللَّهِ، تَوَكَّلْتُ عَلَى اللَّهِ، وَلَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ",
            transliteration = "Bismillah, tawakkaltu 'alallah, wa la hawla wa la quwwata illa billah.",
            translation = "In the name of Allah, I place my trust in Allah, and there is no might nor power except through Allah.",
            reference = "Sunan Abi Dawud 5095 · Jami' at-Tirmidhi 3426"
        ),
        AuthenticDua(
            id = "home_enter",
            title = "When Entering the Home",
            category = DuaCategory.HOME,
            arabic = "بِسْمِ اللَّهِ وَلَجْنَا، وَبِسْمِ اللَّهِ خَرَجْنَا، وَعَلَى اللَّهِ رَبِّنَا تَوَكَّلْنَا",
            transliteration = "Bismillahi walajna, wa bismillahi kharajna, wa 'alallahi Rabbina tawakkalna.",
            translation = "In the name of Allah we enter, in the name of Allah we leave, and upon Allah our Lord we place our trust.",
            reference = "Sunan Abi Dawud 5096"
        ),

        // 8. Protection
        AuthenticDua(
            id = "prot_anxiety_distress",
            title = "Protection from Anxiety, Sorrow & Hardship",
            category = DuaCategory.PROTECTION,
            arabic = "اللَّهُمَّ إِنِّي أَعُوذُ بِكَ مِنَ الْهَمِّ وَالْحَزَنِ، وَالْعَجْزِ وَالْكَسَلِ، وَالْبُخْلِ وَالْجُبْنِ، وَضَلَعِ الدَّيْنِ وَغَلَبَةِ الرِّجَالِ",
            transliteration = "Allahumma inni a'udhu bika minal-hammi wal-hazan, wal-'ajzi wal-kasal, wal-bukhli wal-jubn, wa dala'id-dayni wa ghalabatir-rijal.",
            translation = "O Allah, I seek refuge in You from anxiety and sorrow, weakness and laziness, miserliness and cowardice, the burden of debts and from being overpowered by men.",
            reference = "Sahih al-Bukhari 6369"
        ),
        AuthenticDua(
            id = "prot_evil_creation",
            title = "Refuge in the Perfect Words of Allah",
            category = DuaCategory.PROTECTION,
            arabic = "أَعُوذُ بِكَلِمَاتِ اللَّهِ التَّامَّاتِ مِنْ شَرِّ مَا خَلَقَ",
            transliteration = "A'udhu bi-kalimatillahit-tammati min sharri ma khalaq.",
            translation = "I seek refuge in the perfect words of Allah from the evil of what He has created.",
            reference = "Sahih Muslim 2708"
        ),

        // 9. Forgiveness
        AuthenticDua(
            id = "forg_wronged_soul",
            title = "Supplication of Abu Bakr (RA) for Forgiveness",
            category = DuaCategory.FORGIVENESS,
            arabic = "اللَّهُمَّ إِنِّي ظَلَمْتُ نَفْسِي ظُلْمًا كَثِيرًا، وَلَا يَغْفِرُ الذُّنُوبَ إِلَّا أَنْتَ، فَاغْفِرْ لِي مَغْفِرَةً مِنْ عِنْدِكَ وَارْحَمْنِي، إِنَّكَ أَنْتَ الْغَفُورُ الرَّحِيمُ",
            transliteration = "Allahumma inni zalamtu nafsi zulman kathiran, wa la yaghfirudh-dhunuba illa Anta, faghfir li maghfiratan min 'indika warhamni, innaka Antal-Ghafurur-Rahim.",
            translation = "O Allah, I have greatly wronged myself and none forgives sins except You. So grant me forgiveness from You and have mercy on me. Surely, You are the Oft-Forgiving, the Most Merciful.",
            reference = "Sahih al-Bukhari 834 · Sahih Muslim 2705"
        ),
        AuthenticDua(
            id = "forg_yunus",
            title = "Supplication of Prophet Yunus (AS)",
            category = DuaCategory.FORGIVENESS,
            arabic = "لَّا إِلَٰهَ إِلَّا أَنتَ سُبْحَانَكَ إِنِّي كُنتُ مِنَ الظَّالِمِينَ",
            transliteration = "La ilaha illa Anta subhanaka inni kuntu minaz-zalimin.",
            translation = "There is no deity except You; exalted are You. Indeed, I have been of the wrongdoers.",
            reference = "Quran 21:87 · Jami' at-Tirmidhi 3505"
        ),

        // 10. Health & Well-Being
        AuthenticDua(
            id = "health_afiyah",
            title = "Well-Being in Body, Hearing & Sight",
            category = DuaCategory.HEALTH,
            arabic = "اللَّهُمَّ عَافِنِي فِي بَدَنِي، اللَّهُمَّ عَافِنِي فِي سَمْعِي، اللَّهُمَّ عَافِنِي فِي بَصَرِي، لَا إِلَٰهَ إِلَّا أَنْتَ",
            transliteration = "Allahumma 'afini fi badani, Allahumma 'afini fi sam'i, Allahumma 'afini fi basari, la ilaha illa Anta.",
            translation = "O Allah, grant my body health, O Allah, grant my hearing health, O Allah, grant my sight health. None has the right to be worshipped except You.",
            reference = "Sunan Abi Dawud 5090"
        ),
        AuthenticDua(
            id = "health_shifa",
            title = "Supplication for Healing the Sick",
            category = DuaCategory.HEALTH,
            arabic = "اللَّهُمَّ رَبَّ النَّاسِ، أَذْهِبِ الْبَاسَ، اشْفِهِ وَأَنْتَ الشَّافِي، لَا شِفَاءَ إِلَّا شِفَاؤُكَ، شِفَاءً لَا يُغَادِرُ سَقَمًا",
            transliteration = "Allahumma Rabban-nas, adh-hibil-ba's, ishfihi wa Antash-Shafi, la shifa'a illa shifa'uka, shifa'an la yughadiru saqama.",
            translation = "O Allah, Lord of mankind, remove the harm and heal, for You are the Healer. There is no healing except Your healing — a healing that leaves behind no illness.",
            reference = "Sahih al-Bukhari 5743 · Sahih Muslim 2191"
        ),

        // 11. Hajj & Umrah
        AuthenticDua(
            id = "hajj_talbiyah",
            title = "Talbiyah of Hajj & Umrah",
            category = DuaCategory.HAJJ_UMRAH,
            arabic = "لَبَّيْكَ اللَّهُمَّ لَبَّيْكَ، لَبَّيْكَ لَا شَرِيكَ لَكَ لَبَّيْكَ، إِنَّ الْحَمْدَ وَالنِّعْمَةَ لَكَ وَالْمُلْكَ، لَا شَرِيكَ لَكَ",
            transliteration = "Labbayka Allahumma labbayk, labbayka la sharika laka labbayk. Innal-hamda wan-ni'mata laka wal-mulk, la sharika lak.",
            translation = "Here I am, O Allah, here I am. Here I am, You have no partner, here I am. Verily all praise, grace, and sovereignty belong to You. You have no partner.",
            reference = "Sahih al-Bukhari 1549 · Sahih Muslim 1184"
        ),
        AuthenticDua(
            id = "hajj_arafah",
            title = "Best Supplication on the Day of Arafah",
            category = DuaCategory.HAJJ_UMRAH,
            arabic = "لَا إِلَٰهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَىٰ كُلِّ شَيْءٍ قَدِيرٌ",
            transliteration = "La ilaha illallahu wahdahu la sharika lah, lahul-mulku wa lahul-hamdu wa Huwa 'ala kulli shay'in qadir.",
            translation = "None has the right to be worshipped except Allah alone, without partner; to Him belongs all sovereignty and praise, and He is over all things omnipotent.",
            reference = "Jami' at-Tirmidhi 3585"
        ),

        // 12. Duas from the Quran
        AuthenticDua(
            id = "quran_rabbana_atina",
            title = "Good in This World and the Hereafter",
            category = DuaCategory.QURANIC,
            arabic = "رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ",
            transliteration = "Rabbana atina fid-dunya hasanatan wa fil-akhirati hasanatan wa qina 'adhaban-nar.",
            translation = "Our Lord, give us in this world that which is good and in the Hereafter that which is good and protect us from the punishment of the Fire.",
            reference = "Quran 2:201"
        ),
        AuthenticDua(
            id = "quran_steadfast_hearts",
            title = "Steadfastness Upon Guidance",
            category = DuaCategory.QURANIC,
            arabic = "رَبَّنَا لَا تُزِغْ قُلُوبَنَا بَعْدَ إِذْ هَدَيْتَنَا وَهَبْ لَنَا مِن لَّدُنكَ رَحْمَةً ۚ إِنَّكَ أَنتَ الْوَهَّابُ",
            transliteration = "Rabbana la tuzigh qulubana ba'da idh hadaytana wa hab lana min ladunka rahmah, innaka Antal-Wahhab.",
            translation = "Our Lord, let not our hearts deviate after You have guided us and grant us from Yourself mercy. Indeed, You are the Bestower.",
            reference = "Quran 3:8"
        ),
        AuthenticDua(
            id = "quran_parents_mercy",
            title = "Mercy for Parents",
            category = DuaCategory.QURANIC,
            arabic = "رَّبِّ ارْحَمْهُمَا كَمَا رَبَّيَانِي صَغِيرًا",
            transliteration = "Rabbir-hamhuma kama rabbayani saghira.",
            translation = "My Lord, have mercy upon them as they brought me up when I was small.",
            reference = "Quran 17:24"
        ),
        AuthenticDua(
            id = "quran_increase_knowledge",
            title = "Increase in Knowledge",
            category = DuaCategory.QURANIC,
            arabic = "رَّبِّ زِدْنِي عِلْمًا",
            transliteration = "Rabbi zidni 'ilma.",
            translation = "My Lord, increase me in knowledge.",
            reference = "Quran 20:114"
        ),

        // 13. Ramadan
        AuthenticDua(
            id = "ramadan_iftar",
            title = "Upon Breaking the Fast (Iftar)",
            category = DuaCategory.RAMADAN,
            arabic = "ذَهَبَ الظَّمَأُ وَابْتَلَّتِ الْعُرُوقُ وَثَبَتَ الْأَجْرُ إِنْ شَاءَ اللَّهُ",
            transliteration = "Dhahaba az-zama'u wabtallatil-'uruqu wa thabatal-ajru in sha' Allah.",
            translation = "The thirst is gone, the veins are moistened, and the reward is confirmed, if Allah wills.",
            reference = "Sunan Abi Dawud 2357"
        ),
        AuthenticDua(
            id = "ramadan_laylat_qadr",
            title = "Supplication for Laylat al-Qadr",
            category = DuaCategory.RAMADAN,
            arabic = "اللَّهُمَّ إِنَّكَ عَفُوٌّ تُحِبُّ الْعَفْوَ فَاعْفُ عَنِّي",
            transliteration = "Allahumma innaka 'afuwwun tuhibbul-'afwa fa'fu 'anni.",
            translation = "O Allah, You are Most Forgiving and You love forgiveness, so forgive me.",
            reference = "Jami' at-Tirmidhi 3513 · Sunan Ibn Majah 3850"
        ),
        AuthenticDua(
            id = "ramadan_crescent",
            title = "Upon Sighting the New Crescent Moon",
            category = DuaCategory.RAMADAN,
            arabic = "اللَّهُمَّ أَهِلَّهُ عَلَيْنَا بِالْيُمْنِ وَالْإِيمَانِ، وَالسَّلَامَةِ وَالْإِسْلَامِ، رَبِّي وَرَبُّكَ اللَّهُ",
            transliteration = "Allahumma ahillahu 'alayna bil-yumni wal-iman, was-salamati wal-Islam, Rabbi wa Rabbukallah.",
            translation = "O Allah, bring it over us with blessing and faith, safety and Islam. My Lord and your Lord is Allah.",
            reference = "Jami' at-Tirmidhi 3451"
        )
    )

    val ramadanDuas: List<AuthenticDua> = allDuas.filter { it.category == DuaCategory.RAMADAN }
}
