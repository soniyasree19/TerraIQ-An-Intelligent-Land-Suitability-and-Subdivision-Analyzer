package com.terraiq.engine;

import com.terraiq.model.Parcel;
import com.terraiq.usage.Score;

public record ScoredParcel(Parcel parcel, Score score) {
}
