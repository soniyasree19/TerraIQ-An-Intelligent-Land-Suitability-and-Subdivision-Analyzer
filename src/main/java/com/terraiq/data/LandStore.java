package com.terraiq.data;

import com.terraiq.model.LandMap;
import com.terraiq.usage.CropRequirement;

import java.util.List;
import java.util.Optional;

/** Where maps, crops and listings are read from: the SQL database in the application, memory in the tests. */
public interface LandStore {

    List<MapEntry> maps();

    Optional<MapEntry> map(long id);

    /** Reads the whole grid, owners and claims of a map. */
    LandMap loadMap(long id);

    List<CropRequirement> crops();

    List<ListingData> listings();

    Optional<ListingData> listing(long id);

    /** Oldest price first. */
    List<PricePoint> history(long listingId);

    /** Titles of the SQL analysis queries (empty when there is no SQL database). */
    default List<String> analyticsTitles() {
        return List.of();
    }

    /** Runs analysis query number index (0-based). */
    default QueryResult runAnalytics(int index) {
        throw new UnsupportedOperationException("SQL analysis needs the SQL database");
    }
}
