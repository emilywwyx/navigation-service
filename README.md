# NavigationService

A monorepo for building and serving navigation graphs derived from
[OpenStreetMap](https://www.openstreetmap.org/) data.

| Module | Description |
|---|---|
| [`navigation-core/`](#navigation-core) | Shared library – protobuf schema, OSM parser, graph builder |
| [`map-converter/`](#map-converter) | Batch task – OSM → NavigationGraph → S3 (Docker / Kubernetes) |
| [`navigation-service/`](#navigation-service) | Spring Boot REST API – routing queries on pre-built graphs |

---

## Repository layout

```
NavigationService/
├── navigation-core/          # shared library (no Spring dependency)
│   ├── src/main/proto/
│   │   └── map_data.proto    # NavigationGraph, NavigationNode, NavigationEdge (protobuf)
│   └── src/main/java/com/navigation/core/
│       ├── osm/
│       │   ├── OsmElement.java        # Node / Way / Relation value types
│       │   ├── OsmParser.java         # parser interface
│       │   ├── OsmXmlParser.java      # SAX streaming parser for .osm XML
│       │   ├── OsmGraphBuilder.java   # junction detection + way splitting → graph
│       │   └── OsmParseException.java
│       └── export/
│           └── GraphToGeoJson.java    # NavigationGraph → GeoJSON for visualisation
│
├── map-converter/            # Docker / Kubernetes batch job
│   ├── Dockerfile
│   ├── docker-compose.yml        # local dev
│   ├── docker-compose.prod.yml   # production (real AWS S3)
│   ├── .env.example              # environment variable template
│   └── src/main/java/com/navigation/converter/
│       ├── MapConverterApplication.java
│       ├── config/
│       │   ├── ConverterConfig.java   # all config via env vars
│       │   └── S3ClientConfig.java    # AWS SDK v2 S3Client
│       ├── task/
│       │   └── MapConversionTask.java # validate → convert → upload
│       ├── osm/
│       │   └── OsmToGraphConverter.java
│       └── s3/
│           └── S3Uploader.java        # PutObject + HeadBucket preflight
│
├── navigation-service/       # Spring Boot REST API
│   └── src/main/java/com/navigation/service/
│       ├── controller/        # GraphController, RouteController
│       ├── service/           # OsmDataProcessor, GraphService, RouteService
│       ├── routing/           # InMemoryGraph, DijkstraRouter, AStarRouter
│       └── storage/           # GraphStore, InMemoryGraphStore, LmdbGraphStore
│
├── scripts/
│   ├── run-tests.sh           # run navigation-core unit + integration tests
│   ├── export-geojson.sh      # OSM → GeoJSON for visualisation
│   └── deploy-ec2.sh          # build + run on EC2
│
├── mvnw                       # Maven wrapper (downloads Maven 3.9.6 automatically)
└── pom.xml                    # parent POM
```

---

## navigation-core

Pure Java library shared by `map-converter` and `navigation-service`.
No Spring Boot dependency – usable in any JVM project.

### Conversion pipeline

```
.osm
      │
      ▼  OsmXmlParser (SAX)
  List<OsmElement>  (Node, Way, Relation)
      │
      ▼  OsmGraphBuilder
         1. Index all nodes → Map<id, (lat, lon)>
         2. Filter routable ways (highway=* tags)
         3. Count cross-way node references → detect junctions
         4. Walk each way, split at junctions → NavigationEdge
            (intermediate nodes → edge.shape geometry)
         5. Emit reverse edges for bidirectional roads;
            honour oneway=yes / oneway=-1 / motorway / roundabout
  NavigationGraph protobuf
      │
      ▼  graph.toByteArray()    →  S3  (map-converter)
      ▼  GraphToGeoJson          →  .geojson  (visualisation)
```

### Running tests

```bash
# Unit tests (fast, ~15 s)
./scripts/run-tests.sh

# Unit + integration test (processes the real OSM file, prints full stats)
./scripts/run-tests.sh --all
```

### Exporting GeoJSON for visualisation

```bash
./scripts/export-geojson.sh [INPUT_OSM] [OUTPUT_GEOJSON]

# Defaults:
#   input:  <path to OSM map>
#   output: ./output/navigation-graph.geojson
```

Drop the output file into [geojson.io](https://geojson.io) to see the graph:
- **Lines** – road edges (name, road type, speed limit, full geometry)
- **Points** – junction nodes (≥ 3 edges)

---

## map-converter

Standalone batch task: one container, one OSM region, one S3 upload.
Designed to run as a **Docker container** today and as a **Kubernetes Job** in future.

### Pipeline

```
Container start
  │
  ├─ Phase 0: preflight – HeadBucket (fail-fast on bad credentials / missing bucket)
  │
  ├─ Phase 1: convert   – OsmXmlParser → OsmGraphBuilder → NavigationGraph
  │
  ├─ Phase 2: serialise – NavigationGraph.toByteArray()  →  binary protobuf
  │
  └─ Phase 3: upload    – S3Uploader.upload() → s3://{bucket}/{prefix}{region}/{yyyyMMddTHHmmssZ}.pb
                          (one new object per run – older versions are kept)

Exit 0 (success) / Exit 1 (failure – Kubernetes Job will retry)
```

### Environment variables

| Variable | Required | Default | Description |
|---|---|---|---|
| `CONVERTER_REGION_NAME` | ✓ | – | Region label; S3 key = `{prefix}{region}/{version}.pb` |
| `CONVERTER_OSM_INPUT_PATH` | ✓ | – | Absolute path to `.osm` file **inside the container** |
| `CONVERTER_S3_BUCKET` | ✓ | – | Target S3 bucket name |
| `CONVERTER_S3_OUTPUT_PREFIX` | | `maps/` | S3 key prefix; final key = `{prefix}{region}/{yyyyMMddTHHmmssZ}.pb` |
| `CONVERTER_AWS_REGION` | | `us-east-1` | AWS region |
| `AWS_ACCESS_KEY_ID` | | – | Static key — **omit on EC2** (use IAM Instance Profile instead) |
| `AWS_SECRET_ACCESS_KEY` | | – | Static secret — **omit on EC2** |

### Local development (Docker)

```bash
# 1. Build the image (from repo root – needed for multi-module Maven build)
docker compose -f map-converter/docker-compose.yml build map-converter

# 2. Run the converter
OSM_FILE_HOST_PATH=$PWD/data/osm/my-region.osm \
  docker compose -f map-converter/docker-compose.yml run --rm map-converter
```

> Note: the converter runs an S3 `HeadBucket` preflight first, so without AWS
> credentials it fails fast before converting.

### Production deployment (real AWS S3)

```bash
# 1. Copy and fill in the environment template
cp map-converter/.env.example map-converter/.env
# Edit .env:
#   CONVERTER_REGION_NAME=lower-manhattan
#   OSM_FILE_HOST_PATH=/path/to/lower-manhattan.osm
#   CONVERTER_S3_BUCKET=my-navigation-maps
#   CONVERTER_AWS_REGION=us-east-1
#   AWS_ACCESS_KEY_ID=…         ← delete if using IAM Instance Profile
#   AWS_SECRET_ACCESS_KEY=…     ← delete if using IAM Instance Profile

# 2. Build
docker compose -f map-converter/docker-compose.prod.yml build map-converter

# 3. Run
docker compose -f map-converter/docker-compose.prod.yml run --rm map-converter
```

### Running on EC2

The recommended setup uses an **IAM Instance Profile** so that no static AWS
keys are stored on the instance — the AWS SDK picks up temporary credentials
automatically from the EC2 metadata service.

#### Step 1 — Create the IAM Instance Profile

Attach a role with this inline policy to your EC2 instance:

```json
{
  "Version": "2012-10-17",
  "Statement": [{
    "Effect": "Allow",
    "Action": ["s3:PutObject", "s3:ListBucket"],
    "Resource": [
      "arn:aws:s3:::YOUR_BUCKET_NAME",
      "arn:aws:s3:::YOUR_BUCKET_NAME/*"
    ]
  }]
}
```

`s3:ListBucket` is what the startup `HeadBucket` preflight needs (there is no
`s3:HeadBucket` IAM action). Add `s3:GetObject` too if you keep the raw `.osm`
files in the same bucket and download them with `aws s3 cp` (Step 2, option B).

#### Step 2 — Get the OSM file onto the instance

```bash
# Option A: download from Geofabrik
wget https://download.geofabrik.de/north-america/us/new-york-latest.osm.bz2
bunzip2 new-york-latest.osm.bz2

# Option B: copy from S3 (if you store raw OSM files there)
aws s3 cp s3://my-osm-sources/lower-manhattan.osm /data/osm/

# Option C: attach an EBS volume pre-loaded with OSM data
sudo mount /dev/xvdf /data/osm
```

#### Step 3 — Clone the repo and run

On a small instance (t3.micro, 1 GB RAM) add swap first, otherwise the Maven
build inside `docker build` can run out of memory:

```bash
sudo dd if=/dev/zero of=/swapfile bs=1M count=2048 && sudo chmod 600 /swapfile \
  && sudo mkswap /swapfile && sudo swapon /swapfile
```

```bash
sudo dnf install -y git        # Amazon Linux 2023
git clone https://github.com/emilywwyx/navigation-service.git
cd navigation-service

./scripts/deploy-ec2.sh \
  --region     lower-manhattan \
  --osm-file   /data/osm/lower-manhattan.osm \
  --bucket     my-navigation-maps \
  --aws-region us-east-1
```

The script:

1. installs Docker if missing (`dnf` on Amazon Linux 2023, `get.docker.com`
   elsewhere) and starts the daemon;
2. falls back to `sudo docker` when the current shell is not yet in the
   `docker` group;
3. builds the image with plain `docker build` (AL2023 ships no
   `docker compose` plugin);
4. runs the container with `--network host` so the AWS SDK can reach the
   instance metadata service (IMDSv2) for the Instance Profile credentials.

Each run uploads a new version. When it finishes:

```bash
aws s3 ls s3://my-navigation-maps/maps/lower-manhattan/ --region us-east-1
# 20261205T214100Z.pb   2537206
# 20261206T090000Z.pb   2537310   ← latest version = last key
```

### Kubernetes Job

```bash
# 1. Build and push to your container registry
docker build -f map-converter/Dockerfile -t <registry>/map-converter:latest .
docker push <registry>/map-converter:latest

# 2. Edit k8s/job.yaml – update image, env vars, PVC
vim map-converter/k8s/job.yaml

# 3. Submit
kubectl apply -f map-converter/k8s/job.yaml

# 4. Monitor
kubectl logs -f job/map-converter-lower-manhattan
```

**Parallel multi-region processing:** submit one Job per region. Kubernetes
schedules them independently across nodes. For large-scale fan-out, use
[Argo Workflows](https://argoproj.github.io/argo-workflows/) or
[Kueue](https://kueue.sigs.k8s.io/) to manage the job queue.

---

## navigation-service

Spring Boot REST API that loads pre-built `NavigationGraph` protobufs and
serves shortest-path routing queries.

Graphs are persisted in **LMDB** (`LmdbGraphStore`, the `@Primary` `GraphStore`),
keyed by region name, so they survive restarts. Reads parse the protobuf
straight from the memory-mapped value (zero copy). Settings live under
`navigation.lmdb.*` (`path`, `map-size-bytes`).

> lmdbjava reads `java.nio.Buffer.address` reflectively, which Java 17+ blocks.
> The pom therefore passes
> `--add-opens java.base/java.nio=ALL-UNNAMED --add-opens java.base/sun.nio.ch=ALL-UNNAMED`
> to Surefire and `spring-boot:run`, and writes the same `Add-Opens` into the
> jar manifest, so `java -jar` works without extra flags.

### REST API

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/v1/graphs/ingest?filePath=…&regionName=…` | Parse OSM file, build and persist graph |
| `GET` | `/api/v1/graphs` | List all stored regions |
| `GET` | `/api/v1/graphs/{regionName}` | Get graph summary |
| `DELETE` | `/api/v1/graphs/{regionName}` | Delete stored graph |
| `POST` | `/api/v1/routes` | Compute shortest-path route |

### Quick start

```bash
# Start the service (downloads Maven on first run via mvnw)
./mvnw spring-boot:run -pl navigation-service

# Ingest an OSM file
curl -X POST "http://localhost:8080/api/v1/graphs/ingest?filePath=/path/to/map.osm&regionName=manhattan"

# Query a route
curl -X POST http://localhost:8080/api/v1/routes \
  -H "Content-Type: application/json" \
  -d '{
    "regionName": "manhattan",
    "fromLat": 40.712, "fromLon": -74.006,
    "toLat":   40.730, "toLon":  -73.994,
    "algorithm": "A_STAR"
  }'
```

---

## Progress

| Milestone | File | Status |
|---|---|---|
| 1 | `navigation-core/.../OsmGraphBuilder.java` – `build()` | ✅ junction detection, way splitting, one-way handling, edge generation |
| 1 | `map-converter/.../S3Uploader.java` – `upload()` / `verifyBucketAccess()` | ✅ `PutObject` to a versioned key; `HeadBucket` preflight |
| 1 | `map-converter/.../ConverterConfig.java` – `s3OutputKey()` | ✅ `maps/{region}/{yyyyMMdd'T'HHmmss'Z'}.pb`, every run kept as a version |
| 1 | `scripts/deploy-ec2.sh` | ✅ works on Amazon Linux 2023 (Instance Profile, no static keys) |
| 2 | `navigation-service/.../LmdbGraphStore.java` | ✅ LMDB persistence, with `LmdbGraphStoreTest` |
| – | `navigation-service/.../DijkstraRouter.java`, `AStarRouter.java` | ⏳ edge relaxation + path reconstruction (`/api/v1/routes` returns no steps yet) |
| – | `map-converter/k8s/job.yaml` | ⏳ image, ServiceAccount (IRSA), PVC placeholders |

### Verifying your implementation

```bash
# Run the unit tests (OsmGraphBuilderTest validates graph building logic)
./scripts/run-tests.sh

# Run the integration test with a real OSM file
./scripts/run-tests.sh --all

# Build and run in Docker to test the full pipeline
docker compose -f map-converter/docker-compose.yml build map-converter
docker compose -f map-converter/docker-compose.yml run --rm map-converter
```
