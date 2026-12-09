package com.mirrorstore.ui

import com.mirrorstore.domain.CatalogStore
import com.mirrorstore.domain.model.CatalogEntry
import com.mirrorstore.ui.home.StoreViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StoreViewModelTest {
    private val main = StandardTestDispatcher()
    @Before fun setUp() { Dispatchers.setMain(main) }
    @After fun tearDown() { Dispatchers.resetMain() }

    @Test fun partitionsGamesAndRetainsFavoritesAcrossFilters() = runTest(main) {
        val fake = FakeCatalog()
        val vm = StoreViewModel(fake)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect() }
        runCurrent()
        assertFalse(vm.state.value.loading)
        assertEquals(listOf("tools", "photos"), vm.state.value.section(false).map { it.id })
        assertEquals(listOf("game"), vm.state.value.section(true).map { it.id })
        vm.select("Media")
        vm.favorite("dev.tools")
        runCurrent()
        assertEquals(listOf("photos"), vm.state.value.filtered(false).map { it.id })
        assertEquals(setOf("dev.tools"), vm.state.value.favorites)
    }

    @Test fun retryResubscribesAfterCatalogFailure() = runTest(main) {
        val fake = FakeCatalog().apply { fail = true }
        val vm = StoreViewModel(fake)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect() }
        runCurrent()
        assertTrue(vm.state.value.error)
        fake.fail = false
        vm.retry()
        runCurrent()
        assertFalse(vm.state.value.error)
        assertEquals(3, vm.state.value.catalog.size)
    }

    private class FakeCatalog : CatalogStore {
        var fail = false
        private val source = MutableStateFlow(listOf(entry("tools", "Tools"), entry("photos", "Media"), entry("game", "Games")))
        override val entries = flow { if (fail) error("Fake read error"); emitAll(source) }
        override val favorites = MutableStateFlow(emptySet<String>())
        override suspend fun toggleFavorite(packageName: String) {
            favorites.value = if (packageName in favorites.value) favorites.value - packageName else favorites.value + packageName
        }
    }
    companion object {
        private fun entry(name: String, category: String) = CatalogEntry(name, name, "dev.$name", "https://www.apkmirror.com/", category)
    }
}
