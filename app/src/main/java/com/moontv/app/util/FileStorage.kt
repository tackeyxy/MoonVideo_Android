package com.moontv.app.util

import java.io.File
import java.security.MessageDigest

/** 先写临时文件再替换目标文件，降低进程被回收时留下半截 JSON 的概率。 */
fun writeTextAtomically(target: File, content: String) {
    target.parentFile?.mkdirs()
    val temp = File(target.parentFile, "${target.name}.tmp")
    temp.writeText(content, Charsets.UTF_8)
    if (!temp.renameTo(target)) {
        if (target.exists()) target.delete()
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
    }
}

fun sha256Hex(value: String): String = sha256Hex(value.toByteArray(Charsets.UTF_8))

fun sha256Hex(bytes: ByteArray): String {
    return MessageDigest.getInstance("SHA-256")
        .digest(bytes)
        .joinToString("") { byte -> (byte.toInt() and 0xFF).toString(16).padStart(2, '0') }
}
