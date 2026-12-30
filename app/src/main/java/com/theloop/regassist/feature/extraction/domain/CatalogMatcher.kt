package com.theloop.regassist.feature.extraction.domain

import com.theloop.regassist.feature.form.data.VehicleCatalog
import com.theloop.regassist.feature.form.data.VehicleMaker
import com.theloop.regassist.feature.form.data.VehicleModel
import com.theloop.regassist.feature.form.data.VehicleVariant
import com.theloop.regassist.feature.form.data.specValues
import com.theloop.regassist.feature.form.domain.Form20Field

/** A catalog maker named on a document, and its model and variant when those are named too. */
internal data class CatalogMatch(val maker: VehicleMaker, val model: VehicleModel?, val variant: VehicleVariant?) {

    /**
     * The variant's specs; with no variant named, those every variant of the model shares, such
     * as the cubic capacity of a scooter sold with drum or disc brakes.
     */
    fun specs(): Map<Form20Field, String> {
        variant?.let { return it.specValues() }
        val all = model?.variants.orEmpty().map { it.specValues() }
        return all.firstOrNull()?.filter { (field, value) -> all.all { it[field] == value } }.orEmpty()
    }
}

/** Finds the catalog's makers, models and variants in a document's text. */
internal class CatalogMatcher(private val catalog: VehicleCatalog) {

    /**
     * The model whose whole name is in [text], allowing for OCR slips in long words. When several
     * are, the one with the longest name wins ("Pulsar 150" over "Pulsar"), then the one whose
     * maker is named too. With no model, the one maker named, if only one is; else null.
     */
    fun match(text: String): CatalogMatch? {
        val words = words(text)
        if (words.isEmpty()) return null
        val isNamed = { maker: VehicleMaker -> findPhrase(words, fuzzyKey(maker.name)) != null }
        val named = catalog.makers.flatMap { maker -> maker.models.map { maker to it } }
            .filter { (_, model) -> findPhrase(words, fuzzyKey(model.name)) != null }
        val longest = named.maxOfOrNull { (_, model) -> wordCount(model.name) }
            ?: return catalog.makers.filter(isNamed).singleOrNull()?.let { CatalogMatch(it, null, null) }
        val candidates = named.filter { (_, model) -> wordCount(model.name) == longest }
        val (maker, model) = candidates.singleOrNull()
            ?: candidates.filter { (maker, _) -> isNamed(maker) }.singleOrNull()
            ?: return null
        val variants = model.variants.filter { findPhrase(words, fuzzyKey(it.name)) != null }
        val longestVariant = variants.maxOfOrNull { wordCount(it.name) }
        return CatalogMatch(maker, model, variants.filter { wordCount(it.name) == longestVariant }.singleOrNull())
    }

    private fun wordCount(name: String) = words(name).size
}
