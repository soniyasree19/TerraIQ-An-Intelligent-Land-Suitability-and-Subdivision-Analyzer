package com.terraiq;

import com.terraiq.data.LandStore;
import com.terraiq.data.ListingData;
import com.terraiq.data.MapAssembler;
import com.terraiq.data.MapEntry;
import com.terraiq.data.PricePoint;
import com.terraiq.model.Cell;
import com.terraiq.model.Claim;
import com.terraiq.model.LandMap;
import com.terraiq.model.SoilType;
import com.terraiq.model.Zone;
import com.terraiq.usage.CropRequirement;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;

/** Test store: the same sample data as data.sql, held in memory (there is no SQL server in unit tests). */
final class MemoryLandStore implements LandStore {
    private final Map<String, List<Map<String, String>>> t;

    private MemoryLandStore(Map<String, List<Map<String, String>>> tables) {
        this.t = tables;
    }

    static MemoryLandStore withSamples() {
        return new MemoryLandStore(SqlSeed.load());
    }

    private List<Map<String, String>> rows(String table) {
        return t.getOrDefault(table, List.of());
    }

    private static double d(String s) {
        return Double.parseDouble(s);
    }

    @Override
    public List<MapEntry> maps() {
        return rows("land_map").stream()
                .map(r -> new MapEntry(Long.parseLong(r.get("id")), r.get("name"), r.get("district")))
                .sorted(Comparator.comparingLong(MapEntry::id)).toList();
    }

    @Override
    public Optional<MapEntry> map(long id) {
        return maps().stream().filter(m -> m.id() == id).findFirst();
    }

    @Override
    public LandMap loadMap(long id) {
        Map<String, String> head = rows("land_map").stream().filter(r -> Long.parseLong(r.get("id")) == id)
                .findFirst().orElseThrow(() -> new NoSuchElementException("No map with id " + id));
        String mid = String.valueOf(id);
        Map<Integer, String> owners = new LinkedHashMap<>();
        rows("land_owner").stream().filter(r -> r.get("map_id").equals(mid))
                .forEach(r -> owners.put(Integer.parseInt(r.get("owner_id")), r.get("name")));
        List<Claim> claims = new ArrayList<>();
        rows("land_claim").stream().filter(r -> r.get("map_id").equals(mid))
                .sorted(Comparator.comparing(r -> r.get("survey_no")))
                .forEach(r -> claims.add(new Claim(r.get("survey_no"), r.get("owner_name"),
                        Integer.parseInt(r.get("r1")), Integer.parseInt(r.get("c1")),
                        Integer.parseInt(r.get("r2")), Integer.parseInt(r.get("c2")))));
        List<Cell> cells = new ArrayList<>();
        rows("land_cell").stream().filter(r -> r.get("map_id").equals(mid))
                .forEach(r -> cells.add(new Cell(Integer.parseInt(r.get("row_no")), Integer.parseInt(r.get("col_no")),
                        d(r.get("elevation")), SoilType.parse(r.get("soil")), d(r.get("water_dist")),
                        d(r.get("road_dist")), Zone.parse(r.get("zone")), Integer.parseInt(r.get("owner_id")))));
        return MapAssembler.assemble(head.get("name"), head.get("district"), d(head.get("cell_size")), cells, owners,
                claims);
    }

    @Override
    public List<CropRequirement> crops() {
        return rows("crop").stream().map(r -> {
            Set<SoilType> soils = EnumSet.noneOf(SoilType.class);
            for (String s : r.get("soils").split("\\|")) {
                soils.add(SoilType.parse(s));
            }
            return new CropRequirement(r.get("name"), soils, d(r.get("ph_min")), d(r.get("ph_max")),
                    d(r.get("rain_min")), d(r.get("rain_max")), d(r.get("max_water_dist")), d(r.get("max_slope")),
                    d(r.get("yield_qtl_per_acre")), d(r.get("price_per_qtl")), d(r.get("cost_per_acre")));
        }).sorted(Comparator.comparing(CropRequirement::name)).toList();
    }

    @Override
    public List<ListingData> listings() {
        return rows("listing").stream().map(MemoryLandStore::toListing)
                .sorted(Comparator.comparing(ListingData::surveyNo)).toList();
    }

    private static ListingData toListing(Map<String, String> r) {
        String map = r.get("map_id");
        String ph = r.get("soil_ph");
        String rain = r.get("rainfall_mm");
        return new ListingData(Long.parseLong(r.get("id")), r.get("survey_no"), map == null ? null : Long.valueOf(map),
                r.get("parcel_label"), r.get("district"), SoilType.parse(r.get("soil")), d(r.get("area_acres")),
                d(r.get("asking_price")), ph == null ? null : d(ph), rain == null ? null : d(rain),
                Boolean.parseBoolean(r.get("title_deed")), Boolean.parseBoolean(r.get("survey_sketch")),
                Boolean.parseBoolean(r.get("encumbrance_cert")));
    }

    @Override
    public Optional<ListingData> listing(long id) {
        return listings().stream().filter(l -> l.id() == id).findFirst();
    }

    @Override
    public List<PricePoint> history(long listingId) {
        return rows("price_history").stream().filter(r -> Long.parseLong(r.get("listing_id")) == listingId)
                .map(r -> new PricePoint(LocalDate.parse(r.get("recorded_on")), d(r.get("total_price"))))
                .sorted(Comparator.comparing(PricePoint::date)).toList();
    }
}
