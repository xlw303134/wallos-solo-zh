package com.wallosapp.android.ui

private val labels = mapOf(
    "No category" to "未分类", "默认" to "未分类", "Entertainment" to "娱乐", "Music" to "音乐",
    "Utilities" to "工具", "Food & Beverages" to "餐饮", "Health & Wellbeing" to "健康",
    "Productivity" to "效率", "Banking" to "金融", "Transport" to "出行", "Education" to "教育",
    "Insurance" to "保险", "Gaming" to "游戏", "News & Magazines" to "资讯",
    "Software" to "软件", "Technology" to "科技", "Cloud Services" to "云服务",
    "Charity & Donations" to "公益"
)
internal fun categoryLabel(name: String) = labels[name] ?: name
