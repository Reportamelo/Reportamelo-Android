package app.reportamelo.communityIssues.datamodel

import app.reportamelo.commons.ADDRESS_MAX_CHARACTERS
import app.reportamelo.commons.ReverseGeocodingResult
import app.reportamelo.models.Coordinate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickReportPlaceTest {

    private val santaTecla = Coordinate(13.6769, -89.2797)

    private fun geocoded(
        cityName: String,
        address: String = "Calle Daniel Hernandez, Santa Tecla, El Salvador",
        countryCode: String? = "SV",
        shortAddress: String? = null,
        stateName: String? = null
    ) = ReverseGeocodingResult("El Salvador", cityName, address, countryCode, shortAddress, stateName)

    private fun find(result: ReverseGeocodingResult, coordinate: Coordinate = santaTecla) =
        LocatorDAO.placeFrom(result, coordinate) as QuickReportPlace.Found

    @Test
    fun `the city is the one of the place, not always San Salvador`() {
        val place = find(geocoded("Santa Tecla", shortAddress = "Calle Daniel Hernandez 12"))

        assertEquals("Santa Tecla", place.locator.thirdLevel)
        assertEquals("La Libertad", place.locator.secondLevel)
        assertEquals("LLS", place.locator.groupingNameCode)
        assertEquals("Calle Daniel Hernandez, Santa Tecla, El Salvador", place.locator.address)
        assertEquals(santaTecla.lat, place.locator.lat, 0.0)
        assertEquals("Calle Daniel Hernandez 12, Santa Tecla", place.name)
    }

    @Test
    fun `accents don't matter to find a city`() {
        assertEquals("AC", find(geocoded("Ahuachapan")).locator.groupingNameCode)
        assertEquals("La Unión", find(geocoded("La Union")).locator.thirdLevel)
    }

    @Test
    fun `cities with the same name are told apart by their department`() {
        val cabanas = find(geocoded("San Isidro", stateName = "Departamento de Cabañas"))
        val morazan = find(geocoded("San Isidro", stateName = "Departamento de Morazán"))
        assertEquals("CE", cabanas.locator.groupingNameCode)
        assertEquals("MN", morazan.locator.groupingNameCode)
    }

    @Test
    fun `an unknown city is the nearest one`() {
        val city = find(geocoded("Unknown")).locator
        assertEquals("La Libertad", city.secondLevel)
    }

    @Test
    fun `another country is not supported`() {
        assertEquals(
            QuickReportPlace.NotSupported,
            LocatorDAO.placeFrom(geocoded("Jutiapa", countryCode = "GT"), Coordinate(14.29, -89.89))
        )
    }

    @Test
    fun `without an answer the place can be looked up again`() {
        assertEquals(QuickReportPlace.Failed, LocatorDAO.placeFrom(null, santaTecla))
    }

    @Test
    fun `the address fits in what the backend accepts`() {
        assertEquals(ADDRESS_MAX_CHARACTERS, find(geocoded("Santa Tecla", "Calle ".repeat(80))).locator.address.length)
        assertEquals("Santa Tecla, El Salvador", find(geocoded("Santa Tecla", "Unknown")).locator.address)
    }

    @Test
    fun `a known place skips the location step`() {
        val picked = find(geocoded("Santa Tecla")).locator
        val model = ReportDataModel()
        model.setPlace(santaTecla, picked)

        assertEquals(santaTecla, model.report.value.coordinate)
        assertEquals(picked.address, model.report.value.address)
        assertEquals(picked.cityId, model.report.value.cityId)
        assertEquals(picked, model.locator.value)
        assertTrue(model.isDifferentLocation.value)
        assertTrue(model.isAddressValid.value)
    }

    @Test
    fun `an unknown place is left to the location step`() {
        val model = ReportDataModel()
        model.setPlace(santaTecla, null)

        assertEquals(santaTecla, model.report.value.coordinate)
        assertFalse(model.isDifferentLocation.value)
    }

    @Test
    fun `a report being modified keeps its city`() {
        val cityId = find(geocoded("Santa Tecla")).locator.cityId
        assertEquals("Santa Tecla", LocatorDAO.findBy("SV", cityId).thirdLevel)
        assertEquals("another", LocatorDAO.findBy("SV", "another").cityId)
    }
}
