package io.github.nakulov.standards.setup

/** Маркетплейс стандарта в `extraKnownMarketplaces`: ключа нет, источник стандарта или чужой. */
sealed interface MarketplaceState {

    data object Missing : MarketplaceState

    data object Standard : MarketplaceState

    /** Чужой источник; [was] — он же одной строкой для отчёта. */
    data class Other(
        val was: String,
    ) : MarketplaceState
}
