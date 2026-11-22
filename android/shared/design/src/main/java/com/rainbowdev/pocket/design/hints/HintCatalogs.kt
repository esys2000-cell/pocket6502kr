package com.rainbowdev.pocket.design.hints

import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.MachineTerms
import com.rainbowdev.pocket.core.ModelCatalog
import com.rainbowdev.pocket.core.deviceInputs

/**
 * An app's hints for each of its machines ([HintCatalog.with]): the same
 * hints in the same order, each naming the machine in its model's terms,
 * with its family's own texts and hints. Built when the app starts, one per
 * family and distinct [MachineTerms], so hints that don't fit the shared
 * catalogue, or that two families would both claim, fail then, not when a
 * model is first chosen.
 */
class HintCatalogs(families: List<Family>, features: List<PlacedHint>) {

    /** One family's machines and its part of the hints. */
    class Family(val models: ModelCatalog, val hints: FamilyHints)

    init {
        require(families.count { it.hints.seenTag == null } <= 1) { "Only one family can keep the bare hint keys" }
        val tags = families.mapNotNull { it.hints.seenTag }
        require(tags.repeated().isEmpty()) { "Families share a hint seen tag: ${tags.repeated()}" }
        val placed = (families.flatMap { it.hints.placed } + features).map { it.spec.id }
        require(placed.repeated().isEmpty()) { "Hints placed twice: ${placed.repeated()}" }
    }

    private val byModel: Map<MachineModel, List<HintSpec>> = families.flatMap { family ->
        val byTerms = family.models.all.map { it.terms }.distinct()
            .associateWith { HintCatalog.with(it, family.hints, family.models.all.flatMapTo(HashSet()) { model -> model.deviceInputs }, features) }
        family.models.all.map { it to byTerms.getValue(it.terms) }
    }.toMap()

    /** Every catalogue, one per family and way its machines are named. */
    val all: Collection<List<HintSpec>> = byModel.values.distinct()

    init {
        all.forEach { catalog ->
            val keys = catalog.map { it.seenKey }
            require(keys.repeated().isEmpty()) { "Hints seen under one key: ${keys.repeated()}" }
        }
    }

    /** [model]'s hints, in priority order. */
    fun of(model: MachineModel): List<HintSpec> =
        byModel[model] ?: error("${model.fullName} isn't one of the app's models")
}

private fun <T> List<T>.repeated(): Set<T> = groupingBy { it }.eachCount().filterValues { it > 1 }.keys
