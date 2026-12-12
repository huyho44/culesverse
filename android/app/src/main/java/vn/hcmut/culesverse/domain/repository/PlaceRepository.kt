package vn.hcmut.culesverse.domain.repository

import vn.hcmut.culesverse.domain.model.MapPlace

/** Finds the map position of an address, so nobody has to type coordinates. */
interface PlaceRepository {
    /** Success(null) when the address is not known. */
    suspend fun find(address: String): Result<MapPlace?>
}
