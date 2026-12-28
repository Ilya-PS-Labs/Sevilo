// (c) 2026 Ilya-PS Labs. See LICENSE.
package com.ilyapslabs.nexoweb.engine.api

/** يعيد نتيجة اختيار الملف من الواجهة إلى المحرك. */
object FileRequest {
    const val CODE = 7001
    var onResult: ((Int, android.content.Intent?) -> Unit)? = null
}
