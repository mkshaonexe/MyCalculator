package com.my.calculator.ui.tools

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast

const val REPORT_EMAIL = "mkshaondev@gmail.com"

fun copyText(context: Context, text: String, message: String = "Copied") {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("My Calculator", text))
    // Android 13 and later show their own confirmation.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
}

/** Opens the phone's email app with the address, subject and prompt already filled in. */
fun reportIssue(context: Context) {
    val version = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull().orEmpty()
    val subject = "My Calculator $version: Issue report / Feature request"
    val body = "Please mention the issue you are facing or the features you need.\n\n\n\n" +
        "----\nApp version: $version\nAndroid: ${Build.VERSION.RELEASE}\n" +
        "Phone: ${Build.MANUFACTURER} ${Build.MODEL}"
    val intent = Intent(
        Intent.ACTION_SENDTO,
        Uri.parse("mailto:$REPORT_EMAIL?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}")
    ).apply {
        putExtra(Intent.EXTRA_EMAIL, arrayOf(REPORT_EMAIL))
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
    }
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        copyText(context, REPORT_EMAIL)
        Toast.makeText(context, "No email app. Address copied: $REPORT_EMAIL", Toast.LENGTH_LONG).show()
    }
}
