package app.flickflicks.model

data class CatalogOption(val id: Int, val name: String)

data class CatalogOptions(
    val region: String,
    val genres: List<CatalogOption>,
    val providers: List<CatalogOption>,
)
