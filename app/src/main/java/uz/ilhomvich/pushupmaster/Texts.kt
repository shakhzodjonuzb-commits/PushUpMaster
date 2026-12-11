package uz.ilhomvich.pushupmaster

val QUOTES = listOf(
    "Intizom — bu oʻzingizga bergan vaʼdani bajarish.",
    "Bugungi 20 ta — ertangi kuchingiz.",
    "Kayfiyat kelishini kutmang. Harakat kayfiyatni olib keladi.",
    "Kichik qadamlar har kuni — katta natija bir kun.",
    "Eng qiyini — boshlash. Qolgani faqat sanash.",
    "Telefon kutadi. Sogʻligʻingiz kutmaydi.",
    "Charchoq oʻtadi, gʻurur qoladi.",
    "Zanjirni uzmang — har kun bir halqa.",
    "Bahona emas, takror.",
    "Siz oʻylagandan kuchliroqsiz."
)

val DAYS = listOf("Du", "Se", "Ch", "Pa", "Ju", "Sh", "Ya")

const val HELP_TEXT = """PushUpMaster qanday ishlaydi?

• Har kuni 2 ta smena bor:
   1-smena — 14:00 gacha
   2-smena — 21:00 gacha
• Har smenada 20 ta push-up qiling. 13:00 va 20:00 da eslatma keladi.
• Smena bajarilmasa, telefon darhol bloklanadi: barcha ilovalar toʻxtatiladi, Home, Recents va status bar ishlamaydi. Faqat 20 ta push-up ochadi.
• Ikkala smena ham oʻtkazib yuborilsa — 40 ta push-up kerak boʻladi.
• Favqulodda qoʻngʻiroq har doim ishlaydi.

Push-up qanday sanaladi?
Telefonni yerga, koʻkragingiz ostiga, ekrani tepaga qaragan holda qoʻying. Har safar pastga tushganingizda koʻkragingiz yaqinlik (proximity) sensoriga yaqinlashadi — bu 1 ta takror. Sensor boʻlmasa, burningiz bilan ekranga teging.

Device Owner’ni yoqish (majburiy)
1. Sozlamalar → Hisoblar: barcha akkauntlarni (Google, Samsung) vaqtincha chiqaring. Akkaunt boʻlsa, buyruq ishlamaydi.
2. Developer options → Wireless debugging (yoki USB debugging)ni yoqing.
3. Termux yoki kompyuterda:
   pkg install android-tools
   adb pair IP:PORT
   adb connect IP:PORT
   adb shell dpm set-device-owner uz.ilhomvich.pushupmaster/.core.AdminReceiver

   Shizuku orqali:
   rish -c "dpm set-device-owner uz.ilhomvich.pushupmaster/.core.AdminReceiver"
4. "Success" chiqsa — tayyor. Akkauntlarni qayta qoʻshing va ilovani oching.

Device Owner nima beradi?
• Ilovani oʻchirib boʻlmaydi
• Safe Mode bloklanadi
• Sana va vaqtni qoʻlda oʻzgartirib aldab boʻlmaydi
• Blok paytida barcha ilovalar toʻxtatiladi, telefon kiosk rejimiga oʻtadi, qayta yoqilsa ham blok saqlanadi

Himoyani oʻchirish
Koʻproq → Himoyani oʻchirish. Buning uchun ham 20 ta push-up kerak 😉"""

const val PRIVACY_TEXT = """PushUpMaster shaxsiy maʼlumotlaringizni yigʻmaydi va hech kimga yubormaydi.

• Ilovada internet ruxsati yoʻq — hech qanday maʼlumot qurilmadan chiqmaydi.
• XP, daraja, tarix va yutuqlar faqat qurilma xotirasida saqlanadi.
• Yaqinlik sensori faqat mashq paytida, takrorlarni sanash uchun ishlatiladi. Kamera va mikrofon ishlatilmaydi.
• Oʻrnatilgan ilovalar roʻyxati faqat blok paytida ularni vaqtincha toʻxtatish uchun oʻqiladi.
• Device Owner huquqlari faqat smena tekshiruvi, bloklash va ilovani himoyalash uchun ishlatiladi.
• Ilovani oʻchirsangiz, barcha maʼlumotlar ham oʻchadi.

Dasturchi: Shakhzodjon Khudaybediyev"""
