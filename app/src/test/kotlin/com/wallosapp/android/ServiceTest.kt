package com.wallosapp.android

import com.wallosapp.android.ui.Service
import org.junit.Assert.assertEquals
import org.junit.Test

class ServiceTest {
    @Test fun localAliases() {
        mapOf(
            "Chat GPT Plus" to Service.GPT, "Gemini Pro" to Service.GEMINI, "Claude Max" to Service.CLAUDE,
            "VPN 年付" to Service.PROXY, "腾讯视频 VIP" to Service.VIDEO,
            "代理会员" to Service.PROXY, "自定义" to Service.OTHER,
        ).forEach { (name, expected) -> assertEquals(expected, Service.match(name)) }
    }
}
