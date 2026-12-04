package com.khaleejilens.domain.engine

/** How the chat behaves: the language assistant, free everyday talk, or a role-played scene. */
enum class ChatMode(val id: String) {
    ASSISTANT("assistant"),
    CHAT("chat"),
    ROLEPLAY("roleplay");

    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: ASSISTANT
    }
}

/** The character the assistant plays in roleplay mode. */
data class ChatPersona(
    val id: String,
    val labelEn: String,
    val labelAr: String,
    /** Who this person is and how they talk, written for the system prompt. */
    val roleEn: String,
)

object ChatPersonas {
    val all: List<ChatPersona> = listOf(
        ChatPersona(
            id = "friend",
            labelEn = "A friend",
            labelAr = "صديق",
            roleEn = "a close friend of the user's own age who texts them every day; relaxed, warm and a little teasing",
        ),
        ChatPersona(
            id = "stranger",
            labelEn = "A stranger",
            labelAr = "شخص غريب",
            roleEn = "a friendly stranger who meets the user in a café or a queue and starts a casual conversation",
        ),
        ChatPersona(
            id = "neighbour",
            labelEn = "A neighbour",
            labelAr = "جار",
            roleEn = "the neighbour from the same street; older, curious about everyone, kind but nosy",
        ),
        ChatPersona(
            id = "taxi",
            labelEn = "A taxi driver",
            labelAr = "سائق تاكسي",
            roleEn = "a chatty taxi driver who talks about traffic, prices, the weather and football while driving the user somewhere",
        ),
        ChatPersona(
            id = "shopkeeper",
            labelEn = "A shopkeeper",
            labelAr = "صاحب الدكان",
            roleEn = "the owner of a small corner shop who knows the user's family and chats while weighing the order",
        ),
        ChatPersona(
            id = "elder",
            labelEn = "An elder",
            labelAr = "كبير السن",
            roleEn = "a warm older local woman from the neighbourhood who asks about family, health and marriage",
        ),
        ChatPersona(
            id = "coworker",
            labelEn = "A coworker",
            labelAr = "زميل عمل",
            roleEn = "a colleague on a coffee break at work; friendly, tired and a little sarcastic",
        ),
        ChatPersona(
            id = "host",
            labelEn = "A host",
            labelAr = "مضيف",
            roleEn = "a generous host welcoming the user into a majlis with coffee and dates",
        ),
    )

    val default: ChatPersona = all.first()

    fun fromId(id: String?): ChatPersona = all.firstOrNull { it.id == id } ?: default
}
