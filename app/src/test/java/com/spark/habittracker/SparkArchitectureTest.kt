package com.spark.habittracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class SparkArchitectureTest {
    @Test
    fun everyBottomNavigationIndexMapsToItsTypedDestination() {
        SparkDestination.values().forEach { destination ->
            assertSame(destination, SparkDestination.fromTab(destination.tabIndex))
            assertSame(destination, SparkDestination.fromRoute(destination.route))
        }
    }

    @Test
    fun unknownNavigationInputsAreHandledSafely() {
        assertSame(SparkDestination.Backup, SparkDestination.fromTab(-1))
        assertNull(SparkDestination.fromRoute("missing"))
    }

    @Test
    fun errorsExposeStablePersianMessages() {
        assertEquals(R.string.spark_error_validation, SparkError.Validation.messageResourceId())
        assertEquals(R.string.spark_error_not_found, SparkError.NotFound.messageResourceId())
        assertEquals(R.string.spark_error_storage, SparkError.Storage.messageResourceId())
        assertEquals(R.string.spark_error_permission, SparkError.Permission.messageResourceId())
        assertEquals(R.string.spark_error_unexpected, SparkError.Unexpected.messageResourceId())
    }
}
