package com.hikari.alarm

import java.time.LocalDate

data class Phrase(val jp: String, val romaji: String, val id: String)

val PHRASES = listOf(
    Phrase("早起きは三文の徳", "Hayaoki wa sanmon no toku", "Bangun pagi membawa keberuntungan"),
    Phrase("七転び八起き", "Nanakorobi yaoki", "Jatuh tujuh kali, bangkit delapan kali"),
    Phrase("継続は力なり", "Keizoku wa chikara nari", "Konsistensi adalah kekuatan"),
    Phrase("千里の道も一歩から", "Senri no michi mo ippo kara", "Perjalanan seribu ri dimulai dari satu langkah"),
    Phrase("一期一会", "Ichigo ichie", "Satu pertemuan, satu kesempatan: hargai setiap momen"),
    Phrase("塵も積もれば山となる", "Chiri mo tsumoreba yama to naru", "Debu pun jika menumpuk menjadi gunung"),
    Phrase("善は急げ", "Zen wa isoge", "Hal baik, segerakan"),
    Phrase("光陰矢の如し", "Koin ya no gotoshi", "Waktu berlalu secepat anak panah"),
    Phrase("初心忘るべからず", "Shoshin wasuru bekarazu", "Jangan lupakan niat awal"),
    Phrase("石の上にも三年", "Ishi no ue ni mo sannen", "Bersabarlah, ketekunan akan berbuah"),
    Phrase("今日も一日がんばろう", "Kyo mo ichinichi ganbarou", "Ayo semangat lagi hari ini"),
    Phrase("思い立ったが吉日", "Omoitatta ga kichijitsu", "Hari terbaik untuk mulai adalah hari kamu terpikir"),
)

fun phraseOfToday(): Phrase = PHRASES[LocalDate.now().dayOfYear % PHRASES.size]

/** Sapaan Jepang menurut jam, beserta artinya. */
fun greetingJp(hour: Int): Pair<String, String> = when (hour) {
    in 4..10 -> "おはよう" to "Selamat pagi"
    in 11..17 -> "こんにちは" to "Selamat siang"
    else -> "こんばんは" to "Selamat malam"
}

data class Term(val jp: String, val romaji: String, val id: String)

val GLOSSARY = listOf(
    Term("目覚まし", "mezamashi", "alarm, pembangun tidur"),
    Term("朝", "asa", "pagi"),
    Term("時間", "jikan", "waktu"),
    Term("起きる", "okiru", "bangun"),
    Term("眠る", "nemuru", "tidur"),
    Term("光", "hikari", "cahaya"),
    Term("おやすみ", "oyasumi", "selamat tidur"),
)
