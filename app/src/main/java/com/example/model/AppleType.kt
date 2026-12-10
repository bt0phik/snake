package com.example.model

import androidx.compose.ui.graphics.Color

enum class AppleType(
    val id: String,
    val titleRu: String,
    val effectLabelRu: String,
    val descriptionRu: String,
    val points: Int,
    val lengthGain: Int,
    val durationSeconds: Float,
    val primaryColor: Color,
    val highlightColor: Color,
    val glowColor: Color,
    val isRare: Boolean
) {
    RED(
        id = "red",
        titleRu = "Красное яблоко",
        effectLabelRu = "+1 длина",
        descriptionRu = "Классический сочный плод равнин. Увеличивает длину змейки на 1 сегмент.",
        points = 10,
        lengthGain = 1,
        durationSeconds = 0f,
        primaryColor = Color(0xFFEB5E5E),
        highlightColor = Color(0xFFFF9E9E),
        glowColor = Color(0x66EB5E5E),
        isRare = false
    ),
    GOLDEN(
        id = "golden",
        titleRu = "Золотое яблоко",
        effectLabelRu = "+35 очков",
        descriptionRu = "Солнечный плод пустыни. Приносит увеличенную награду в очках.",
        points = 35,
        lengthGain = 1,
        durationSeconds = 0f,
        primaryColor = Color(0xFFF5BE3B),
        highlightColor = Color(0xFFFFEA94),
        glowColor = Color(0x88F5BE3B),
        isRare = true
    ),
    PURPLE(
        id = "purple",
        titleRu = "Фиолетовое яблоко",
        effectLabelRu = "Ускорение",
        descriptionRu = "Наполнено магией леса. Временно ускоряет движение змейки.",
        points = 20,
        lengthGain = 1,
        durationSeconds = 7f,
        primaryColor = Color(0xFFA26BFF),
        highlightColor = Color(0xFFD9C2FF),
        glowColor = Color(0x88A26BFF),
        isRare = true
    ),
    BLUE(
        id = "blue",
        titleRu = "Голубое яблоко",
        effectLabelRu = "Замедление",
        descriptionRu = "Замороженный плод ледников. Временно замедляет ход для точных манёвров.",
        points = 20,
        lengthGain = 1,
        durationSeconds = 7f,
        primaryColor = Color(0xFF53BCEB),
        highlightColor = Color(0xFFB5EBFF),
        glowColor = Color(0x8853BCEB),
        isRare = true
    ),
    RAINBOW(
        id = "rainbow",
        titleRu = "Радужное яблоко",
        effectLabelRu = "+100 и сияние",
        descriptionRu = "Редчайший призматический плод. Даёт +100 очков, +2 к длине и особое свечение.",
        points = 100,
        lengthGain = 2,
        durationSeconds = 8f,
        primaryColor = Color(0xFFFF74C6),
        highlightColor = Color(0xFFFFF3A1),
        glowColor = Color(0x99FF9CE3),
        isRare = true
    );

    companion object {
        fun fromId(id: String): AppleType = entries.firstOrNull { it.id == id } ?: RED
    }
}
