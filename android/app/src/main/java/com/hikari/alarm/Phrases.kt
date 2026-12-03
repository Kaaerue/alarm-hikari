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

/** Motivasi pagi, ditampilkan di layar bunyi alarm. */
val MORNING = listOf(
    Phrase("一日の始まりは笑顔から", "Ichijitsu no hajimari wa egao kara", "Awali hari dengan senyuman"),
    Phrase("小さな一歩が大きな変化に", "Chiisana ippo ga ookina henka ni", "Langkah kecil menjadi perubahan besar"),
    Phrase("朝の光は希望の光", "Asa no hikari wa kibou no hikari", "Cahaya pagi adalah cahaya harapan"),
    Phrase("やればできる", "Yareba dekiru", "Kalau mau, pasti bisa"),
    Phrase("今日の自分を超えよう", "Kyou no jibun o koeyou", "Lampaui dirimu hari ini"),
    Phrase("早寝早起き", "Hayane hayaoki", "Tidur cepat, bangun cepat"),
    Phrase("夢は逃げない", "Yume wa nigenai", "Mimpi tidak akan lari"),
)

fun morningLine(): Phrase = MORNING[LocalDate.now().dayOfYear % MORNING.size]

data class Term(val jp: String, val romaji: String, val id: String)

val GLOSSARY = listOf(
    Term("目覚まし", "mezamashi", "alarm, pembangun tidur"),
    Term("朝", "asa", "pagi"),
    Term("時間", "jikan", "waktu"),
    Term("起きる", "okiru", "bangun"),
    Term("眠る", "nemuru", "tidur"),
    Term("光", "hikari", "cahaya"),
    Term("おやすみ", "oyasumi", "selamat tidur"),
    Term("スヌーズ", "sunuuzu", "tunda, alarm berbunyi lagi beberapa menit"),
    Term("止める", "tomeru", "hentikan"),
    Term("チャレンジ", "charenji", "tantangan sebelum alarm bisa berhenti"),
    Term("計算", "keisan", "hitung"),
    Term("平日", "heijitsu", "hari kerja, Senin sampai Jumat"),
    Term("毎日", "mainichi", "setiap hari"),
    Term("二度寝", "nidone", "tidur lagi setelah bangun"),
    Term("朝活", "asakatsu", "kegiatan produktif di pagi hari"),
    Term("午前・午後", "gozen, gogo", "pagi dan sore, untuk format 12 jam"),
    Term("音量", "onryou", "volume"),
)
