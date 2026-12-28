package com.wallosapp.android

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * 单人中文版：界面与提醒固定使用简体中文，不含语言切换。
 */
object AppLanguage {
    private val chinese = Locale.forLanguageTag("zh-CN")

    /** 始终为简体中文。 */
    fun current(context: Context): String = "zh_cn"

    /** 无语言可切换。 */
    fun set(context: Context, key: String?): Boolean = false

    /** 返回固定使用简体中文的上下文。 */
    fun wrap(context: Context): Context {
        Locale.setDefault(chinese)
        val configuration = Configuration(context.resources.configuration).apply { setLocale(chinese) }
        return context.createConfigurationContext(configuration)
    }
}
