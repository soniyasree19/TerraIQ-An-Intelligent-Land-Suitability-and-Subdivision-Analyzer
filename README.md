# TerraIQ: Land Suitability, Flood Risk and Subdivision Analyzer

A console application built with **Java 17, Spring Boot and SQL (MySQL)**. It reads land maps from the database and
answers: what is each parcel best used for, will it flood, how much can be built on it, how should it be split
fairly, and is the asking price sensible.

## What you need

| Needed | Why |
|---|---|
| JDK 17 or newer | runs Java |
| Maven 3.8 or newer | downloads Spring Boot and builds |
| MySQL 8 (running) | stores the data |
| Internet on the first run | Maven downloads the libraries once |

## Run

1. Set your MySQL password (the default user is `root` with an empty password).
   - Windows: `set DB_USER=root` and `set DB_PASSWORD=yourpassword`
   - Linux or Mac: `export DB_USER=root` and `export DB_PASSWORD=yourpassword`
2. In the project folder run:
   ```
   mvn spring-boot:run
   ```
   The database `terraiq` is created, the tables are built from `schema.sql`, and the sample data is loaded from
   `data.sql`. Then the menu appears.

No MySQL? Try it with a temporary in-memory database: `mvn spring-boot:run "-Dspring-boot.run.profiles=h2"`

## SQL files (all in `src/main/resources/`)

| File | What it does |
|---|---|
| `schema.sql` | Creates 7 tables: land_map, land_owner, land_claim, land_cell, crop, listing, price_history |
| `data.sql` | Sample data: 3 maps (1,925 cells), 19 claims, 10 crops, 33 listings, 165 price records. Safe to run again (INSERT IGNORE) |
| `queries.sql` | 11 analysis queries, run from menu option 14 |

The Java code reads the data with plain SQL (`database/JdbcLandStore.java`). To add your own map, insert rows into
`land_map`, `land_owner`, `land_claim` and `land_cell` (see `data.sql` for the pattern), then restart.

## Menu

1 Select a map | 2 ASCII map | 3 Suitability (Farming, Housing, Solar, Warehouse) | 4 Crop match |
5 Flood simulation | 6 Largest buildable area | 7 Subdivide (Area-Equal, Value-Equal, Access-First) |
8 Internal roads | 9 Price check (z-score, fair value, risk) | 10 Boundary overlaps | 11 Survey search |
12 Reports | 13 Undo | 14 SQL analysis | 0 Exit

## Where the data structures and algorithms are

| Feature | Technique |
|---|---|
| Parcel detection | Union-Find |
| Flood pools | Priority-flood (min-heap), steepest-descent catchment, runoff by soil |
| Region sums | 2D prefix sums |
| Largest buildable rectangle | Histogram + stack |
| Fair subdivision | Dynamic programming (Value-Equal) |
| Access paths | Grid Dijkstra |
| Internal roads | Kruskal minimum spanning tree |
| Boundary disputes | Sweep line (and a SQL self join in query 10) |
| Survey search | Trie |
| Top parcels | Min-heap of size K |
| Undo | Stack of actions |
| Price check | Z-score (flag above 1.5), also in SQL (query 2) |
| Scoring all parcels | ExecutorService (parallel) |

