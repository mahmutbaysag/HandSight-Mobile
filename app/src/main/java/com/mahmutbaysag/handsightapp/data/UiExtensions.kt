package com.mahmutbaysag.handsightapp.data

import android.content.Context
import android.widget.Toast

fun Context.mesaj(metin: String, uzun: Boolean = false) {
    val sure = if (uzun) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
    Toast.makeText(this, metin, sure).show()
}
