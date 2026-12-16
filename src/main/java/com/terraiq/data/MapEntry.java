package com.terraiq.data;

/** A stored map: its id, name and district. The grid itself is loaded with LandStore.loadMap. */
public record MapEntry(long id, String name, String district) {
}
