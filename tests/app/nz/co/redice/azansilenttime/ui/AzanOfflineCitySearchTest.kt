package nz.co.redice.azansilenttime.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import nz.co.redice.azansilenttime.configuration.LocationMode
import nz.co.redice.azansilenttime.prayer.Coordinates
import nz.co.redice.azansilenttime.ui.location.CityPlace
import nz.co.redice.azansilenttime.ui.location.OfflineCityIndex
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w320dp-h900dp", application = Application::class)
class AzanOfflineCitySearchTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `offline index parses rows and ranks prefix then population`() {
        val index = OfflineCityIndex.fromLines(
            sequenceOf(
                "Auckland\tAuckland\tAuckland\tNew Zealand\t-36.8485\t174.7633\tPacific/Auckland\t1467800",
                "Auckland Park\tAuckland Park\tGauteng\tSouth Africa\t-26.1818\t28.0034\tAfrica/Johannesburg\t8000",
                "West Auckland\tWest Auckland\tEngland\tUnited Kingdom\t54.63\t-1.72\tEurope/London\t26000",
                "broken\trow",
            ),
        )

        val results = index.search("auck", limit = 3)

        assertEquals("Auckland, New Zealand", results[0].displayLabel)
        assertEquals("Auckland Park, Gauteng, South Africa", results[1].displayLabel)
        assertEquals("West Auckland, England, United Kingdom", results[2].displayLabel)
    }

    @Test
    fun `selected city fills durable location inputs and explicit timezone`() {
        val city = CityPlace(
            name = "Auckland",
            adminArea = "Auckland",
            country = "New Zealand",
            coordinates = Coordinates(-36.8485, 174.7633),
            zoneId = ZoneId.of("Pacific/Auckland"),
            population = 1_467_800,
        )

        val state = AzanSetupUiState().withCity(city)

        assertEquals(LocationMode.MANUAL, state.locationMode)
        assertEquals("Auckland, New Zealand", state.locationLabel)
        assertEquals("-36.8485", state.latitude)
        assertEquals("174.7633", state.longitude)
        assertEquals("Pacific/Auckland", state.zoneId)
        assertIs<AzanSetupValidation.Valid>(state.validation)
    }

    @Test
    fun `city autocomplete is primary and coordinates stay under advanced disclosure`() {
        val city = CityPlace(
            name = "Auckland",
            adminArea = "Auckland",
            country = "New Zealand",
            coordinates = Coordinates(-36.8485, 174.7633),
            zoneId = ZoneId.of("Pacific/Auckland"),
            population = 1_467_800,
        )
        var selected: CityPlace? = null
        compose.setContent {
            MaterialTheme {
                AzanLocationScreen(
                    state = AzanSetupUiState(cityQuery = "Auck", citySuggestions = listOf(city)),
                    firstRun = false,
                    onLatitudeChange = {},
                    onLongitudeChange = {},
                    onZoneChange = {},
                    onUseCurrentLocation = {},
                    onSave = {},
                    onCityQueryChange = {},
                    onCitySelected = { selected = it },
                    advancedInitiallyExpanded = false,
                )
            }
        }

        compose.onNodeWithTag("location-city-query").assertIsDisplayed()
        compose.onNodeWithText("Auckland, New Zealand").performClick()
        assertEquals(city, selected)
        compose.onAllNodesWithTag("location-latitude").assertCountEquals(0)

        compose.onNodeWithText("Advanced").performClick()
        compose.onNodeWithTag("location-latitude").assertIsDisplayed()
    }

    @Test
    fun `application has no internet permission for city search`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val info = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()),
        )

        assertTrue(Manifest.permission.INTERNET !in info.requestedPermissions.orEmpty())
    }
}
