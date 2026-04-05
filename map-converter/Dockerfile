# ─────────────────────────────────────────────────────────────────────────────
# Stage 1 – Build
#
# Build context MUST be the repo root so Docker can see all Maven modules:
#   docker build -f map-converter/Dockerfile .
#
# The build is split into two layers:
#   Layer A: copy all POM files → download dependencies → cached until any POM changes
#   Layer B: copy source        → compile & package     → invalidated only when src changes
# ─────────────────────────────────────────────────────────────────────────────
FROM maven:3.9.6-eclipse-temurin-21 AS build

WORKDIR /workspace

# ── Layer A: POM files only (all three modules + parent) ─────────────────────
# The parent POM lists all three modules; Maven needs every module's pom.xml
# present when resolving the reactor, even if we only build a subset.
COPY pom.xml                        ./pom.xml
COPY navigation-core/pom.xml        navigation-core/pom.xml
COPY navigation-service/pom.xml     navigation-service/pom.xml
COPY map-converter/pom.xml          map-converter/pom.xml

# Download all compile/runtime deps for navigation-core and map-converter.
# navigation-service is excluded from the build but its pom.xml must exist.
RUN mvn dependency:go-offline \
      --projects navigation-core,map-converter \
      --also-make \
      --batch-mode \
      --no-transfer-progress \
      -q

# ── Layer B: source files ─────────────────────────────────────────────────────
# navigation-service/src is intentionally omitted – we do not build it here.
COPY navigation-core/src    navigation-core/src
COPY map-converter/src      map-converter/src

# Step 1: install navigation-core into the local repo so map-converter can see it.
# Step 2: package map-converter into a fat JAR (Spring Boot repackage).
RUN mvn install \
      --projects navigation-core \
      --also-make \
      --batch-mode \
      --no-transfer-progress \
      -DskipTests \
      -q \
 && mvn package \
      --projects map-converter \
      --batch-mode \
      --no-transfer-progress \
      -DskipTests \
      -q

# ─────────────────────────────────────────────────────────────────────────────
# Stage 2 – Runtime
# Minimal JRE image (~200 MB) – no build tools, no source code.
# ─────────────────────────────────────────────────────────────────────────────
FROM eclipse-temurin:21-jre-jammy

# Non-root user (security best practice)
RUN groupadd --gid 1001 converter \
 && useradd  --uid 1001 --gid converter --no-create-home converter

WORKDIR /app

# Copy only the fat JAR produced in the build stage
COPY --from=build /workspace/map-converter/target/map-converter-*.jar app.jar

# /data is the expected mount point for the input OSM file
RUN mkdir -p /data && chown converter:converter /data
VOLUME ["/data"]

USER converter

# JVM tuning for containers:
#   UseContainerSupport  – respect cgroup CPU/memory limits instead of host values
#   MaxRAMPercentage     – cap heap at 75 % of the container's memory limit
#   egd                  – faster SecureRandom init on Linux (avoids /dev/random block)
ENTRYPOINT ["java", \
            "-XX:+UseContainerSupport", \
            "-XX:MaxRAMPercentage=75.0", \
            "-Djava.security.egd=file:/dev/./urandom", \
            "-jar", "app.jar"]
