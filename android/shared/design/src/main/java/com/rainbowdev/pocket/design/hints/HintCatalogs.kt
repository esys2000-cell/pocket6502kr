package com.rainbowdev.pocket.design.hints

import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.MachineTerms
import com.rainbowdev.pocket.core.ModelCatalog

/**
 * An app's hints for each of its machines ([HintCatalog.with]): the same
 * hints in the same order, each naming the machine in its model's terms.
 * Built when the app starts, one per distinct [MachineTerms], so a family
 * whose hints don't fit the shared catalogue fails then, not when a model
 * is first chosen.
 */
class HintCatalogs(models: ModelCatalog, family: FamilyHints, features: List<PlacedHint>) {

    private val byTerms: Map<MachineTerms, List<HintSpec>> =
        models.all.map { it.terms }.distinct().associateWith { HintCatalog.with(it, family, features) }

    /** Every catalogue, one per way the machines are named. */
    val all: Collection<List<HintSpec>> get() = byTerms.values

    /** [model]'s hints, in priority order. */
    fun of(model: MachineModel): List<HintSpec> =
        byTerms[model.terms] ?: error("${model.fullName} isn't one of the app's models")
}
