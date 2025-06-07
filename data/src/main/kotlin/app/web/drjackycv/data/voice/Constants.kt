package app.web.drjackycv.data.voice

object Constants {
    const val WAKE_WORD = "小宝"
    val WAKE_WORD_VARIANTS = listOf("小宝", "你好小宝", "小宝小宝", "小宝啊", "嘿小宝",
        "小豆", "小斗", "小兜", "小抖", "小痘", "小都",  // 常见发音相似的错误
        "是小宝", "请小宝", "喂小宝", "嗨小宝",
        "笑宝", "小包", "小跑", "小鲍", "晓宝",   // 更多可能的错误识别
        "小豆","小桃","小偷","小的","想到","小洞","小岛"
    )
    val PARTIAL_WAKE_WORDS = listOf("小", "宝", "小宝", "小 宝", "小豆", "小兜")
    
    const val SILENCE_TIMEOUT = 5000L // 5秒无声音超时
}
