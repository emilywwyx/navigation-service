# NavigationService

A Spring Boot service that processes [OpenStreetMap](https://www.openstreetmap.org/) (OSM) data and converts it into a simplified navigation graph defined as [Protocol Buffers](https://protobuf.dev/).

## Architecture

```
src/
├── main/
│   ├── proto/
│   │   └── map_data.proto          # NavigationGraph, NavigationNode, NavigationEdge
│   ├── java/com/navigation/service/
│   │   ├── NavigationServiceApplication.java
│   │   ├── config/
│   │   │   └── AppConfig.java      # application.yml bindings
│   │   ├── controller/
│   │   │   └── GraphController.java  # REST API
│   │   ├── service/
│   │   │   ├── OsmDataProcessor.java # orchestrates parse → build → persist
│   │   │   ├── GraphService.java     # in-memory graph cache
│   │   │   └── osm/
│   │   │       ├── OsmElement.java   # sealed Node / Way / Relation types
│   │   │       ├── OsmParser.java    # parser strategy interface
│   │   │       ├── OsmXmlParser.java # .osm XML implementation (TODO)
│   │   │       ├── OsmPbfParser.java # .osm.pbf binary implementation (TODO)
│   │   │       └── OsmGraphBuilder.java # OSM → NavigationGraph conversion
│   │   ├── model/
│   │   │   └── GraphSummary.java    # lightweight REST DTO
│   │   └── exception/
│   │       └── GlobalExceptionHandler.java
│   └── resources/
│       └── application.yml
└── test/
    └── java/com/navigation/service/
        ├── NavigationServiceApplicationTest.java
        └── service/osm/OsmGraphBuilderTest.java
```

## Protobuf Data Model

| Message            | Description                                              |
|--------------------|----------------------------------------------------------|
| `NavigationNode`   | Routing point (junction or endpoint) with lat/lon        |
| `NavigationEdge`   | Directed road segment with distance, road type, geometry |
| `NavigationGraph`  | Complete graph: nodes + edges + bounding box + metadata  |
| `BoundingBox`      | Geographic extent of the graph                           |
| `GeoPoint`         | Lat/lon coordinate (used in edge shape)                  |

## REST API

| Method | Path                                      | Description                        |
|--------|-------------------------------------------|------------------------------------|
| `POST` | `/api/v1/graphs/ingest?filePath=…&regionName=…` | Parse OSM file, build & persist graph |
| `GET`  | `/api/v1/graphs/{regionName}`             | Get graph summary metadata         |

## Getting Started

### Prerequisites

- Java 21+
- Maven 3.9+
- `protoc` is downloaded automatically by the Maven plugin

### Build

```bash
mvn clean package
```

### Run

```bash
mvn spring-boot:run
```

### Ingest an OSM file

```bash
# Download a small extract from Geofabrik (e.g. Monaco)
curl -O https://download.geofabrik.de/europe/monaco-latest.osm.pbf

# Move it to the configured data directory
mkdir -p data/osm
mv monaco-latest.osm.pbf data/osm/

# Trigger ingestion via the API
curl -X POST "http://localhost:8080/api/v1/graphs/ingest?filePath=$(pwd)/data/osm/monaco-latest.osm.pbf&regionName=monaco"
```

## Configuration

All settings live under the `navigation` prefix in `application.yml`:

| Key                                  | Default        | Description                              |
|--------------------------------------|----------------|------------------------------------------|
| `navigation.osm.data-path`           | `data/osm`     | Directory for raw OSM input files        |
| `navigation.graph.output-path`       | `data/graphs`  | Directory for persisted `.pb` graph files|
| `navigation.graph.build-on-startup`  | `false`        | Auto-build graphs on application startup |

## Roadmap

- [ ] Implement `OsmXmlParser` (SAX streaming)
- [ ] Implement `OsmPbfParser` (block decoding via osmosis-osm-binary)
- [ ] Complete `OsmGraphBuilder` (junction detection, way splitting, bidirectional edges)
- [ ] Add routing algorithm (Dijkstra / A*)
- [ ] Add route query API (`GET /api/v1/routes?from=…&to=…`)
- [ ] Docker / container support
