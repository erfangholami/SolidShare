package com.erfangholami.solidshare.presentation.sharing

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import javax.inject.Inject
import javax.inject.Singleton

interface SharedEntityUi {
    val typeIri: String
    val icon: ImageVector

    val moduleId: String?
        get() = null

    @get:StringRes
    val kindLabelRes: Int

    @get:StringRes
    val collectionLabelRes: Int
        get() = kindLabelRes

    val homeCard: HomeModuleCard?
        get() = null

    val homeQuickActions: List<HomeQuickAction>
        get() = emptyList()

    fun receivedShareRoute(resourceUri: String, ownerWebId: String?): Any
    fun manageShareRoute(resourceUri: String): Any

    suspend fun resolveName(webId: String, resourceUri: String): String? = null
}

/**
 * A module's card on the Home page: a header that opens [route], plus optional live [content]
 * rendered under it, which the module owns entirely (its own ViewModel, its own strings).
 */
data class HomeModuleCard(
    val order: Int,
    val icon: ImageVector,
    @param:StringRes val titleRes: Int,
    @param:StringRes val subtitleRes: Int,
    val route: Any,
    val content: (@Composable (onOpen: (Any) -> Unit) -> Unit)? = null,
)

data class HomeQuickAction(
    val order: Int,
    val icon: ImageVector,
    @param:StringRes val labelRes: Int,
    val route: Any,
)

@Singleton
class SharedEntityRegistry @Inject constructor(
    private val handlers: Set<@JvmSuppressWildcards SharedEntityUi>,
) {
    private val byType = handlers.associateBy { it.typeIri }

    private val byModule = handlers.mapNotNull { ui -> ui.moduleId?.let { it to ui } }.toMap()

    fun forType(typeIri: String?): SharedEntityUi? = typeIri?.let { byType[it] }

    fun forModule(moduleId: String?): SharedEntityUi? = moduleId?.let { byModule[it] }

    fun homeCards(): List<HomeModuleCard> =
        handlers.mapNotNull { it.homeCard }.sortedBy { it.order }

    fun homeQuickActions(): List<HomeQuickAction> =
        handlers.flatMap { it.homeQuickActions }.sortedBy { it.order }
}
