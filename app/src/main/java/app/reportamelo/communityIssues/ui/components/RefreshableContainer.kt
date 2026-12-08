package app.reportamelo.communityIssues.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicatorDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import app.reportamelo.communityIssues.R

/**
 * Contenedor con pull-to-refresh cuyo indicador es un [ContainedLoadingIndicator].
 *
 * El contenido debe ser desplazable (un `LazyColumn` o un `verticalScroll`): el gesto llega por
 * nested scroll, así que un contenido estático nunca dispara [onRefresh].
 *
 * TalkBack no puede hacer el gesto: acompáñalo de [refreshAccessibilityAction] en un elemento
 * siempre visible de la pantalla (p. ej. el título).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RefreshableContainer(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val state = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier,
        state = state,
        enabled = enabled,
        indicator = {
            ContainedRefreshIndicator(
                state = state,
                isRefreshing = isRefreshing,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        },
        content = content
    )
}

/**
 * Expone "Recargar" como acción de accesibilidad personalizada, la alternativa al gesto de
 * pull-to-refresh para quien usa TalkBack o Switch Access.
 *
 * Va en un nodo que el lector de pantalla enfoque (con texto propio o `mergeDescendants`): en un
 * contenedor sin foco la acción no aparece en el menú de acciones.
 */
@Composable
fun Modifier.refreshAccessibilityAction(onRefresh: () -> Unit): Modifier {
    val label = stringResource(R.string.refresh)
    return semantics {
        customActions = listOf(
            CustomAccessibilityAction(label) {
                onRefresh()
                true
            }
        )
    }
}

/**
 * Indicador de pull-to-refresh basado en [ContainedLoadingIndicator].
 *
 * Mientras se arrastra, la forma se transforma según la distancia recorrida (versión
 * determinada); al soltar y refrescar pasa a la animación indeterminada.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ContainedRefreshIndicator(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier
) {
    val width = LoadingIndicatorDefaults.ContainerWidth
    val height = LoadingIndicatorDefaults.ContainerHeight
    val containerColor = LoadingIndicatorDefaults.containedContainerColor
    val indicatorColor = LoadingIndicatorDefaults.containedIndicatorColor
    val loadingLabel = stringResource(R.string.loading)

    PullToRefreshDefaults.IndicatorBox(
        state = state,
        isRefreshing = isRefreshing,
        modifier = modifier
            .size(width = width, height = height)
            .then(
                // Confirma de viva voz que el refresco arrancó (sobre todo si se pidió con la
                // acción de accesibilidad, sin ver el indicador).
                if (isRefreshing) {
                    Modifier.semantics {
                        liveRegion = LiveRegionMode.Polite
                        contentDescription = loadingLabel
                    }
                } else {
                    Modifier
                }
            ),
        containerColor = containerColor,
        elevation = PullToRefreshDefaults.LoadingIndicatorElevation
    ) {
        Crossfade(targetState = isRefreshing, label = "ContainedRefreshIndicator") { refreshing ->
            if (refreshing) {
                ContainedLoadingIndicator(
                    modifier = Modifier.requiredSize(width = width, height = height),
                    containerColor = containerColor,
                    indicatorColor = indicatorColor
                )
            } else {
                ContainedLoadingIndicator(
                    progress = { state.distanceFraction },
                    modifier = Modifier
                        .requiredSize(width = width, height = height)
                        .drawWithContent {
                            // Pasado el umbral la forma ya está completa: se sigue girando para
                            // que el gesto no se sienta "trabado" hasta que empiece el refresco.
                            val progress = state.distanceFraction
                            if (progress > 1f) {
                                rotate(-(progress - 1f) * 180f) {
                                    this@drawWithContent.drawContent()
                                }
                            } else {
                                drawContent()
                            }
                        },
                    containerColor = containerColor,
                    indicatorColor = indicatorColor
                )
            }
        }
    }
}
