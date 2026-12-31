package com.my.calculator.ui.tools

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val HELP = listOf(
    "বাটনের নিয়ম" to
        "হলুদ লেখার কাজ পেতে আগে SHIFT, লাল লেখার জন্য আগে ALPHA চাপুন।\n" +
        "◀ ▶ দিয়ে কার্সর সরান, স্ক্রিনে ট্যাপ করলেও কার্সর যায়।\n" +
        "▲ ▼ দিয়ে আগের হিসাব দেখুন। AC লাইন মুছে, DEL একটা ঘর মুছে (চেপে ধরা যায়)।",
    "ভগ্নাংশ ও ঘাত" to
        "ভগ্নাংশ: □/□ বাটন, তারপর ▼ দিয়ে নিচের ঘরে যান, ▶ দিয়ে বের হন।\n" +
        "বর্গ: x²   যেকোনো ঘাত: x□   রুট: √   S⇔D দিয়ে ভগ্নাংশ/দশমিক বদলান।",
    "ক্যালকুলাস" to
        "যোগজ: ∫ চেপে ফাংশন লিখুন (x = ALPHA + ) ), ▶ চেপে নিচের সীমা, আবার ▶ চেপে উপরের সীমা।\n" +
        "অন্তরজ: SHIFT + ∫, ফাংশন লিখে ▶ চেপে x-এর মান দিন।\n" +
        "ত্রিকোণমিতির ক্যালকুলাসে Rad মোড ব্যবহার করুন: SHIFT + MODE + 4।",
    "CALC, SOLVE ও মেমোরি" to
        "CALC: সূত্র লিখে CALC চাপুন, প্রতিটা অক্ষরের মান দিন।\n" +
        "SOLVE: সমীকরণ লিখুন (= চিহ্ন: ALPHA + CALC), তারপর SHIFT + CALC।\n" +
        "STO: মান রাখা (SHIFT + RCL, তারপর A–F)। RCL: দেখা। M+ : যোগ করে রাখা।",
    "মোড (MODE বাটন)" to
        "1 COMP সাধারণ হিসাব, 2 CMPLX জটিল সংখ্যা, 3 STAT পরিসংখ্যান, 4 BASE-N বাইনারি/হেক্স,\n" +
        "5 EQN সমীকরণ, 6 MATRIX ম্যাট্রিক্স, 7 TABLE টেবিল, 8 VECTOR ভেক্টর।\n" +
        "Deg/Rad বদলাতে: SHIFT + MODE, তারপর 3 বা 4।",
    "History ও সমস্যা জানানো" to
        "নিচে বাম কোণের 🕘 চাপলে আগের সব হিসাব পাবেন। চাপলেই আবার স্ক্রিনে আসবে।\n" +
        "স্ক্রিন চেপে ধরলে উত্তর কপি হয়।\n" +
        "কোনো ভুল পেলে ⚙️ থেকে \"Report a problem\" চাপুন।"
)

@Composable
fun HelpSheet(onDismiss: () -> Unit) {
    ToolDialog("সাহায্য (Help)", onDismiss) {
        HELP.forEach { (title, body) ->
            Text(title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Note(body)
        }
    }
}
