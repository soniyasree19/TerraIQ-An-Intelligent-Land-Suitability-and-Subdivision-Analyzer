package com.terraiq.data;

import com.terraiq.model.SoilType;

/** A land listing: price, soil and documents. mapId and parcelLabel are optional links to a map parcel. */
public record ListingData(long id, String surveyNo, Long mapId, String parcelLabel, String district,
                          SoilType soil, double areaAcres, double askingPrice, Double soilPh, Double rainfallMm,
                          boolean titleDeed, boolean surveySketch, boolean encumbranceCert) {

    public double pricePerAcre() {
        return areaAcres <= 0 ? 0 : askingPrice / areaAcres;
    }

    public int missingDocuments() {
        return (titleDeed ? 0 : 1) + (surveySketch ? 0 : 1) + (encumbranceCert ? 0 : 1);
    }

    public boolean linked() {
        return mapId != null && parcelLabel != null && !parcelLabel.isBlank();
    }
}
