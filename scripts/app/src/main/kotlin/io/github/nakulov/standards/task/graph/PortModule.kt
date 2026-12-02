package io.github.nakulov.standards.task.graph

import dagger.Binds
import dagger.Module
import io.github.nakulov.standards.action.ActionExecutor
import io.github.nakulov.standards.fact.FactSource
import io.github.nakulov.standards.task.action.AdapterActionExecutor
import io.github.nakulov.standards.task.fact.AdapterFactSource

/** Порты ядра к реализациям `:adapters`: команды получают факты и исполнитель папки `-C`. */
@Module
interface PortModule {

    @Binds
    fun bindFactSource(source: AdapterFactSource): FactSource

    @Binds
    fun bindActionExecutor(executor: AdapterActionExecutor): ActionExecutor
}
