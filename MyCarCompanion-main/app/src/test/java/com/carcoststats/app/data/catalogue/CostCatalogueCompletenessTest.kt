package com.carcoststats.app.data.catalogue

import com.carcoststats.app.data.catalogue.CostCatalogue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Automated completeness verification: fails if any listed item from Categories 1-10
 * is missing, unsearchable, or lacks a valid classification.
 */
class CostCatalogueCompletenessTest {

    @Test
    fun everyManifestItemIsResolvableSearchableAndClassified() {
        assertTrue("Manifest must contain all 560+ listed entries", CostCatalogue.MASTER_MANIFEST.size >= 560)
        CostCatalogue.MASTER_MANIFEST.forEach { (listedName, canonicalId) ->
            val item = CostCatalogue.byId(canonicalId)
            assertNotNull("Missing canonical item '$canonicalId' for '$listedName'", item)
            item!!
            assertFalse("Blank subcategory for '$listedName'", item.subcategory.isBlank())
            assertNotNull("Missing accountingClass for '$listedName'", item.accountingClass)
            assertNotNull("Missing transactionType for '$listedName'", item.transactionType)
            val hits = CostCatalogue.search(listedName)
            assertTrue("Item '$listedName' is not independently searchable", hits.any { it.id == item.id })
        }
    }
}
