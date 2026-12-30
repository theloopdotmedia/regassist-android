package com.theloop.regassist.feature.settings.ui

import com.theloop.regassist.core.config.ConfigRepository
import com.theloop.regassist.core.config.RefreshResult
import com.theloop.regassist.core.config.bundledConfig
import com.theloop.regassist.core.config.bundledConfigJson
import com.theloop.regassist.core.config.testConfigRepository
import com.theloop.regassist.core.config.withVersion
import com.theloop.regassist.feature.form.domain.FieldError
import com.theloop.regassist.feature.form.domain.validAddress
import com.theloop.regassist.feature.settings.FakeDealerProfileDao
import com.theloop.regassist.feature.settings.data.DealerProfileEntity
import com.theloop.regassist.feature.settings.data.DealerProfileRepository
import com.theloop.regassist.feature.settings.domain.DealerField
import com.theloop.regassist.feature.settings.domain.DealerProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val dao = FakeDealerProfileDao()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(configs: ConfigRepository = testConfigRepository()) =
        SettingsViewModel(DealerProfileRepository(dao), configs).also { advanceUntilIdle() }

    private val SettingsViewModel.state get() = uiState.value

    private fun SettingsViewModel.fill() {
        onChange(DealerField.Name, " Sai Motors ")
        onChange(DealerField.Line1, validAddress.line1)
        onChange(DealerField.City, validAddress.city)
        onChange(DealerField.District, validAddress.district)
        onChange(DealerField.State, validAddress.state)
        onChange(DealerField.PinCode, validAddress.pinCode)
    }

    @Test
    fun `opens with the saved profile`() = runTest(dispatcher) {
        dao.save(DealerProfileEntity(name = "Sai Motors", address = validAddress))
        val vm = viewModel()
        assertFalse(vm.state.isLoading)
        assertEquals(DealerProfile("Sai Motors", validAddress), vm.state.profile)
    }

    @Test
    fun `opens blank before the profile is set up`() = runTest(dispatcher) {
        assertEquals(DealerProfile(), viewModel().state.profile)
    }

    @Test
    fun `saving an incomplete profile shows what's missing and stays`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onChange(DealerField.Name, "Sai Motors")
        vm.onChange(DealerField.PinCode, "411")

        vm.onSave()
        advanceUntilIdle()

        assertEquals(FieldError.InvalidFormat, vm.state.errors[DealerField.PinCode])
        assertEquals(FieldError.Required, vm.state.errors[DealerField.Line1])
        assertNull(vm.state.errors[DealerField.Name])
        assertNull(dao.row.value)
        assertFalse(vm.state.isClosed)
    }

    @Test
    fun `editing a field clears its error`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onSave()

        vm.onChange(DealerField.City, "Pune")

        assertNull(vm.state.errors[DealerField.City])
        assertEquals(FieldError.Required, vm.state.errors[DealerField.Name])
    }

    @Test
    fun `saving a complete profile stores it trimmed and closes`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fill()

        vm.onSave()
        advanceUntilIdle()

        assertEquals(DealerProfileEntity(name = "Sai Motors", address = validAddress.copy(line2 = "")), dao.row.value)
        assertTrue(vm.state.isClosed)
    }

    @Test
    fun `shows the config in use and that it was never checked`() = runTest {
        val vm = viewModel()
        assertEquals(bundledConfig.version, vm.state.configVersion)
        assertEquals(bundledConfig.publishedAt, vm.state.configPublishedAt)
        assertNull(vm.state.configCheckedAt)
    }

    @Test
    fun `checking for updates shows the new version once it lands`() = runTest {
        MockWebServer().use { server ->
            server.enqueue(MockResponse.Builder().body(bundledConfigJson().withVersion("2099.1.1")).build())
            server.start()
            val vm = viewModel(testConfigRepository(url = server.url("/config.json").toString(), clock = { 42L }))

            vm.onCheckForUpdates()
            val state = vm.uiState.first { it.updateResult != null }
            advanceUntilIdle()

            assertEquals(RefreshResult.Updated, state.updateResult)
            assertFalse(vm.state.isCheckingForUpdates)
            assertEquals("2099.1.1", vm.state.configVersion)
            assertEquals(42L, vm.state.configCheckedAt)
        }
    }

    @Test
    fun `a failed check says so and keeps the config`() = runTest {
        val vm = viewModel()

        vm.onCheckForUpdates()
        val state = vm.uiState.first { it.updateResult != null }

        assertEquals(RefreshResult.Failed, state.updateResult)
        assertEquals(bundledConfig.version, state.configVersion)
        assertNull(state.configCheckedAt)
    }
}
