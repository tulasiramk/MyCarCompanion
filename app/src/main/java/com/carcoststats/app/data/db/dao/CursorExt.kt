package com.carcoststats.app.data.db.dao

import android.database.Cursor

internal fun Cursor.str(col: String): String {
    val i = getColumnIndex(col)
    return if (i < 0 || isNull(i)) "" else getString(i) ?: ""
}

internal fun Cursor.int(col: String): Int {
    val i = getColumnIndex(col)
    return if (i < 0 || isNull(i)) 0 else runCatching { getInt(i) }.getOrDefault(0)
}

internal fun Cursor.lng(col: String): Long {
    val i = getColumnIndex(col)
    return if (i < 0 || isNull(i)) 0L else runCatching { getLong(i) }.getOrDefault(0L)
}

internal fun Cursor.dbl(col: String): Double {
    val i = getColumnIndex(col)
    return if (i < 0 || isNull(i)) 0.0 else runCatching { getDouble(i) }.getOrDefault(0.0)
}

internal fun Cursor.optBatteryPct(col: String): Int? {
    val i = getColumnIndex(col)
    if (i < 0 || isNull(i)) return null
    val v = runCatching { getInt(i) }.getOrDefault(-1)
    return v.takeIf { it in 0..100 }
}
