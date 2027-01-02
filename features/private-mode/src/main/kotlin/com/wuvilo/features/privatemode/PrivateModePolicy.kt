package com.wuvilo.features.privatemode

object PrivateModePolicy {
    const val BANNER_AR = "التصفح الخاص نشط: لا يُحفظ السجل أو الملفات المؤقتة على الجهاز."
    fun shouldPersistHistory(isPrivate: Boolean): Boolean = !isPrivate
    fun shouldPersistTabs(isPrivate: Boolean): Boolean = !isPrivate
}
