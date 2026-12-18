package com.homie.app.feature.listings.domain

import com.homie.app.core.domain.CompatibilityCalculator
import com.homie.app.core.model.LifestyleProfile
import com.homie.app.core.model.Listing
import com.homie.app.core.model.User
import com.homie.app.feature.listings.model.ListingCatalog
import com.homie.app.feature.listings.model.ListingWithMeta
import com.homie.app.feature.listings.model.SavedListing

/**
 * Shared enrichment helper turning raw [Listing] items into [ListingWithMeta]
 * with owner info, lifestyle compatibility, commute distance, and saved state.
 */
object ListingMetaEnricher {

    fun enrichList(
        listings: List<Listing>,
        currentUserId: String?,
        usersById: Map<String, User>,
        profilesById: Map<String, LifestyleProfile>,
        savedListings: List<SavedListing>,
        anchorLat: Double? = null,
        anchorLng: Double? = null
    ): List<ListingWithMeta> {
        val myUser = currentUserId?.let { usersById[it] }
        val myProfile = currentUserId?.let { profilesById[it] }
        val resolvedAnchor = if (anchorLat != null && anchorLng != null) {
            anchorLat to anchorLng
        } else {
            val landmark = ListingCatalog.anchorForSchoolOrDefault(myUser?.schoolOrCompany.orEmpty())
            landmark.latitude to landmark.longitude
        }
        val savedByListingId = savedListings.associateBy { it.listingId }

        return listings.map { listing ->
            enrichSingle(
                listing = listing,
                myUser = myUser,
                myProfile = myProfile,
                owner = usersById[listing.ownerId],
                ownerProfile = profilesById[listing.ownerId],
                saved = savedByListingId[listing.id],
                anchorLat = resolvedAnchor.first,
                anchorLng = resolvedAnchor.second
            )
        }
    }

    fun enrichSingle(
        listing: Listing,
        myUser: User?,
        myProfile: LifestyleProfile?,
        owner: User?,
        ownerProfile: LifestyleProfile?,
        saved: SavedListing?,
        anchorLat: Double,
        anchorLng: Double
    ): ListingWithMeta {
        val compatibility = if (myProfile != null && ownerProfile != null) {
            CompatibilityCalculator.calculate(
                profileA = myProfile,
                profileB = ownerProfile,
                genderA = myUser?.gender?.ifBlank { "any" } ?: "any",
                genderB = owner?.gender?.ifBlank { "any" } ?: "any"
            )
        } else {
            null
        }
        val distanceKm = GeoUtils.distanceKm(
            anchorLat,
            anchorLng,
            listing.latitude,
            listing.longitude
        )
        val estimatedMinutes = GeoUtils.estimateTravelMinutes(distanceKm)
        return ListingWithMeta(
            listing = listing,
            owner = owner,
            compatibility = compatibility,
            distanceKm = distanceKm,
            estimatedMinutes = estimatedMinutes,
            isSaved = saved != null,
            savedNote = saved?.note.orEmpty()
        )
    }
}
