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
        descriptionRu = "Солнечный плод пустынь и осенних лесов. Приносит увеличенную награду в очках.",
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
    FIRE(
        id = "fire",
        titleRu = "Огненное яблоко",
        effectLabelRu = "+40 и рывок",
        descriptionRu = "Пылающий плод вулканов. Даёт +40 очков и кратковременный прилив скорости.",
        points = 40,
        lengthGain = 1,
        durationSeconds = 5f,
        primaryColor = Color(0xFFFF6833),
        highlightColor = Color(0xFFFFC178),
        glowColor = Color(0x99FF6833),
        isRare = true
    ),
    MUSHROOM(
        id = "mushroom",
        titleRu = "Грибное яблоко",
        effectLabelRu = "+45 очков",
        descriptionRu = "Сказочный светящийся плод грибных пустошей с мягким сиреневым сиянием.",
        points = 45,
        lengthGain = 1,
        durationSeconds = 0f,
        primaryColor = Color(0xFFEC74B8),
        highlightColor = Color(0xFFFFCCF0),
        glowColor = Color(0x99EC74B8),
        isRare = true
    ),
    CRYSTAL(
        id = "crystal",
        titleRu = "Кристальное яблоко",
        effectLabelRu = "+55 очков",
        descriptionRu = "Гранёный самоцветный плод пещер. Увеличивает длину на 2 и приносит +55 очков.",
        points = 55,
        lengthGain = 2,
        durationSeconds = 0f,
        primaryColor = Color(0xFF39E6DC),
        highlightColor = Color(0xFFC2FFF9),
        glowColor = Color(0x9939E6DC),
        isRare = true
    ),
    SWAMP(
        id = "swamp",
        titleRu = "Болотное яблоко",
        effectLabelRu = "+30 и контроль",
        descriptionRu = "Редкий люминесцентный плод топей. Замедляет ход для аккуратного обхода луж.",
        points = 30,
        lengthGain = 1,
        durationSeconds = 6f,
        primaryColor = Color(0xFF9EE843),
        highlightColor = Color(0xFFE0FFB3),
        glowColor = Color(0x999EE843),
        isRare = true
    ),
    VOID(
        id = "void",
        titleRu = "Яблоко пустоты",
        effectLabelRu = "+75 очков",
        descriptionRu = "Таинственный плод тёмных пустошей, мерцающий холодным звёздным светом.",
        points = 75,
        lengthGain = 2,
        durationSeconds = 0f,
        primaryColor = Color(0xFF7D93BD),
        highlightColor = Color(0xFFDDE8FF),
        glowColor = Color(0x998EA6D4),
        isRare = true
    ),
    SAKURA(
        id = "sakura",
        titleRu = "Яблоко сакуры",
        effectLabelRu = "+50 очков",
        descriptionRu = "Нежный цветущий плод сакуровой рощи с мягким ароматом весеннего ветра.",
        points = 50,
        lengthGain = 1,
        durationSeconds = 0f,
        primaryColor = Color(0xFFFF7AA8),
        highlightColor = Color(0xFFFFDCE9),
        glowColor = Color(0x99FF94BD),
        isRare = true
    ),
    PEARL(
        id = "pearl",
        titleRu = "Жемчужное яблоко",
        effectLabelRu = "+60 и спокойствие",
        descriptionRu = "Сияющий перламутровый плод коралловой лагуны. Даёт +60 очков и плавно замедляет ход.",
        points = 60,
        lengthGain = 2,
        durationSeconds = 5f,
        primaryColor = Color(0xFF2ED9C8),
        highlightColor = Color(0xFFE3FFFC),
        glowColor = Color(0x994BF2E0),
        isRare = true
    ),
    HONEY(
        id = "honey",
        titleRu = "Медовое яблоко",
        effectLabelRu = "+45 и +2 длина",
        descriptionRu = "Янтарный нектарный плод золотых сот. Увеличивает длину на 2 и приносит +45 очков.",
        points = 45,
        lengthGain = 2,
        durationSeconds = 0f,
        primaryColor = Color(0xFFF7A928),
        highlightColor = Color(0xFFFFF0A6),
        glowColor = Color(0x99FFC44D),
        isRare = true
    ),
    RAINBOW(
        id = "rainbow",
        titleRu = "Радужное яблоко",
        effectLabelRu = "+100, рывок и сияние",
        descriptionRu = "Редчайший призматический плод. Даёт +100 очков, +2 к длине, ускорение и особое свечение.",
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
