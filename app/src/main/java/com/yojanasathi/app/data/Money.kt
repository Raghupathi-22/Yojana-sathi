package com.yojanasathi.app.data

/** Indian digit grouping: 250000 -> "Rs 2,50,000". */
fun rupees(amount: Long): String {
    val digits = kotlin.math.abs(amount).toString()
    val sign = if (amount < 0) "-" else ""
    if (digits.length <= 3) return "Rs $sign$digits"
    val last3 = digits.takeLast(3)
    val rest = digits.dropLast(3)
    val grouped = rest.reversed().chunked(2).joinToString(",").reversed()
    return "Rs $sign$grouped,$last3"
}
