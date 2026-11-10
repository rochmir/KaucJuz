package pl.kaucjuz.app.domain.model

data class Network(
    val id: String,
    val name: String,
    val letter: String,
    val color: String,
    val onlyIssuingStore: Boolean = false,
    val active: Boolean = true,
    val order: Int = 0
)
