package vn.hcmut.culesverse.ui.admin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** FR-26: the map position comes from the address; typed coordinates are the fallback. */
class VenueFormTest {

    @Test
    fun `the address, area and city are searched together`() {
        assertEquals("12 Lê Lợi, District 1, Ho Chi Minh City, Vietnam", locationQuery(" 12 Lê Lợi ", "District 1", "Ho Chi Minh City"))
        assertEquals("12 Hàng Bài, Hanoi, Vietnam", locationQuery("12 Hàng Bài", "  ", "Hanoi"))
    }

    @Test
    fun `nothing is searched without an address`() = assertNull(locationQuery("  ", "District 1", "Hanoi"))

    @Test
    fun `coordinates copied from Google Maps are accepted`() {
        assertEquals(10.776889 to 106.700806, parseCoordinates(" 10.776889, 106.700806 "))
        assertEquals(-33.0 to 151.2, parseCoordinates("-33,151.2"))
    }

    @Test
    fun `anything that is not a point on the map is refused`() {
        for (text in listOf("", "10.77", "10.77 106.70", "106.70, 210.1", "95.1, 10.2", "12 Lê Lợi, 5")) assertNull(text, parseCoordinates(text))
    }
}
