package com.avshishi.app.ai

/** An on-device model the user can download. Checksums come from the published HuggingFace files. */
data class ModelSpec(
    val id: String,
    val displayName: String,
    val description: String,
    val url: String,
    val fileName: String,
    val sizeBytes: Long,
    val sha256: String,
    val license: String,
)

object ModelCatalog {
    val models = listOf(
        ModelSpec(
            id = "gemma-4-e2b",
            displayName = "Gemma 4 E2B",
            description = "מומלץ. מהיר יחסית, רב-לשוני, מתאים לטלפון.",
            url = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm",
            fileName = "gemma-4-E2B-it.litertlm",
            sizeBytes = 2_588_147_712,
            sha256 = "181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c",
            license = "Apache-2.0",
        ),
        ModelSpec(
            id = "gemma-4-e4b",
            displayName = "Gemma 4 E4B",
            description = "חכם יותר ואיטי יותר. צורך יותר זיכרון וסוללה.",
            url = "https://huggingface.co/litert-community/gemma-4-E4B-it-litert-lm/resolve/main/gemma-4-E4B-it.litertlm",
            fileName = "gemma-4-E4B-it.litertlm",
            sizeBytes = 3_659_530_240,
            sha256 = "0b2a8980ce155fd97673d8e820b4d29d9c7d99b8fa6806f425d969b145bd52e0",
            license = "Apache-2.0",
        ),
    )

    fun byId(id: String?): ModelSpec? = models.firstOrNull { it.id == id }
    val default: ModelSpec get() = models.first()
}
