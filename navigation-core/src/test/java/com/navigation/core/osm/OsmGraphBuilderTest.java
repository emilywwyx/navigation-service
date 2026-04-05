package com.navigation.core.osm;

import com.navigation.proto.NavigationGraph;
import com.navigation.proto.RoadType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.offset;

class OsmGraphBuilderTest {

    private final OsmGraphBuilder builder = new OsmGraphBuilder();

    // ── Haversine ─────────────────────────────────────────────────────────────

    @Test
    void haversineMeters_samePoint_isZero() {
        assertThat(OsmGraphBuilder.haversineMeters(51.5, -0.1, 51.5, -0.1))
                .isEqualTo(0.0, offset(0.001));
    }

    @Test
    void haversineMeters_londonToManchesterApprox() {
        double dist = OsmGraphBuilder.haversineMeters(51.51, -0.13, 53.48, -2.24);
        assertThat(dist).isBetween(260_000.0, 270_000.0);
    }

    // ── Road type ─────────────────────────────────────────────────────────────

    @Test
    void toRoadType_motorway() {
        assertThat(OsmGraphBuilder.toRoadType("motorway")).isEqualTo(RoadType.ROAD_TYPE_MOTORWAY);
    }

    @Test
    void toRoadType_unknown_returnsUnknown() {
        assertThat(OsmGraphBuilder.toRoadType("elevator")).isEqualTo(RoadType.ROAD_TYPE_UNKNOWN);
    }

    @Test
    void toRoadType_null_returnsUnknown() {
        assertThat(OsmGraphBuilder.toRoadType(null)).isEqualTo(RoadType.ROAD_TYPE_UNKNOWN);
    }

    // ── Max-speed parsing ─────────────────────────────────────────────────────

    @Test
    void parseMaxSpeed_integerOnly() {
        assertThat(OsmGraphBuilder.parseMaxSpeedKmh("50")).isEqualTo(50);
    }

    @Test
    void parseMaxSpeed_mph_convertedToKmh() {
        assertThat(OsmGraphBuilder.parseMaxSpeedKmh("30 mph")).isBetween(48, 49);
    }

    @Test
    void parseMaxSpeed_kmhSuffix() {
        assertThat(OsmGraphBuilder.parseMaxSpeedKmh("80 km/h")).isEqualTo(80);
    }

    @Test
    void parseMaxSpeed_countryCode_returnsZero() {
        assertThat(OsmGraphBuilder.parseMaxSpeedKmh("FR:urban")).isEqualTo(0);
    }

    @Test
    void parseMaxSpeed_null_returnsZero() {
        assertThat(OsmGraphBuilder.parseMaxSpeedKmh(null)).isEqualTo(0);
    }

    // ── One-way detection ─────────────────────────────────────────────────────

    @Test
    void isOneWay_yes() {
        assertThat(OsmGraphBuilder.isOneWay(Map.of("oneway", "yes", "highway", "residential")))
                .isTrue();
    }

    @Test
    void isOneWay_motorway_implicitlyTrue() {
        assertThat(OsmGraphBuilder.isOneWay(Map.of("highway", "motorway"))).isTrue();
    }

    @Test
    void isOneWay_roundabout_implicitlyTrue() {
        assertThat(OsmGraphBuilder.isOneWay(Map.of("junction", "roundabout", "highway", "secondary")))
                .isTrue();
    }

    @Test
    void isOneWay_regular_false() {
        assertThat(OsmGraphBuilder.isOneWay(Map.of("highway", "residential"))).isFalse();
    }

    @Test
    void isOneWayReversed() {
        assertThat(OsmGraphBuilder.isOneWayReversed(Map.of("oneway", "-1"))).isTrue();
        assertThat(OsmGraphBuilder.isOneWayReversed(Map.of("oneway", "yes"))).isFalse();
    }

    // ── Graph building ────────────────────────────────────────────────────────

    /**
     * Simple linear way: A──B──C  (all bidirectional, B is intermediate)
     *
     * Expected graph:
     *   Nodes: A, C  (B is intermediate – stored in edge shape)
     *   Edges: A→C and C→A, each with shape=[B]
     */
    @Test
    void build_linearWay_twoEndpointNodes_twoBidirectionalEdges() {
        List<OsmElement> elements = List.of(
                node(1L, 0.0, 0.0),
                node(2L, 0.0, 0.001), // B – intermediate
                node(3L, 0.0, 0.002), // C – endpoint
                way(10L, List.of(1L, 2L, 3L), Map.of("highway", "residential"))
        );

        NavigationGraph g = builder.build(elements, "test");

        assertThat(g.getNodesCount()).isEqualTo(2); // A and C only
        assertThat(g.getEdgesCount()).isEqualTo(2); // A→C and C→A

        // Each edge must carry exactly one intermediate shape point (B)
        g.getEdgesList().forEach(e ->
                assertThat(e.getShapeCount()).isEqualTo(1));
    }

    /**
     * Two ways sharing node B:  A──B──C  and  D──B
     *
     * B is a true junction (referenced by 2 ways).  Expected:
     *   Nodes: A, B, C, D  (B is now a graph node, not intermediate)
     *   Edges: A↔B, B↔C, D↔B  → 6 directed edges
     */
    @Test
    void build_twoWaysShareJunction_junctionNodeCreated() {
        List<OsmElement> elements = List.of(
                node(1L, 0.0, 0.0),   // A
                node(2L, 0.0, 0.001), // B – shared junction
                node(3L, 0.0, 0.002), // C
                node(4L, 0.001, 0.001), // D
                way(10L, List.of(1L, 2L, 3L), Map.of("highway", "residential")),
                way(11L, List.of(4L, 2L),      Map.of("highway", "residential"))
        );

        NavigationGraph g = builder.build(elements, "test");

        assertThat(g.getNodesCount()).isEqualTo(4); // A, B, C, D
        assertThat(g.getEdgesCount()).isEqualTo(6); // 3 segments × 2 directions
    }

    /**
     * One-way street: A──→──B──→──C  (oneway=yes)
     *
     * Expected: 1 edge A→C (B is intermediate in shape, no reverse edge).
     */
    @Test
    void build_onewayStreet_singleDirectionEdge() {
        List<OsmElement> elements = List.of(
                node(1L, 0.0, 0.0),
                node(2L, 0.0, 0.001),
                node(3L, 0.0, 0.002),
                way(10L, List.of(1L, 2L, 3L),
                        Map.of("highway", "residential", "oneway", "yes"))
        );

        NavigationGraph g = builder.build(elements, "test");

        assertThat(g.getEdgesCount()).isEqualTo(1);
        assertThat(g.getEdges(0).getFromNodeId()).isEqualTo(1L);
        assertThat(g.getEdges(0).getToNodeId()).isEqualTo(3L);
    }

    /**
     * Reversed one-way (oneway=-1): legal direction is C→A.
     */
    @Test
    void build_reversedOneway_edgeRunsBackward() {
        List<OsmElement> elements = List.of(
                node(1L, 0.0, 0.0),
                node(2L, 0.0, 0.001),
                node(3L, 0.0, 0.002),
                way(10L, List.of(1L, 2L, 3L),
                        Map.of("highway", "residential", "oneway", "-1"))
        );

        NavigationGraph g = builder.build(elements, "test");

        assertThat(g.getEdgesCount()).isEqualTo(1);
        assertThat(g.getEdges(0).getFromNodeId()).isEqualTo(3L); // reversed
        assertThat(g.getEdges(0).getToNodeId()).isEqualTo(1L);
    }

    /**
     * Non-routable way (building outline) must be ignored.
     */
    @Test
    void build_nonRoutableWay_ignored() {
        List<OsmElement> elements = List.of(
                node(1L, 0.0, 0.0),
                node(2L, 0.0, 0.001),
                way(10L, List.of(1L, 2L), Map.of("building", "yes"))
        );

        NavigationGraph g = builder.build(elements, "test");

        assertThat(g.getNodesCount()).isZero();
        assertThat(g.getEdgesCount()).isZero();
    }

    /**
     * Distance sanity check: two nodes ~111 m apart east-west at the equator.
     */
    @Test
    void build_edgeDistanceApproximatelyCorrect() {
        // 0.001° of longitude at equator ≈ 111 m
        List<OsmElement> elements = List.of(
                node(1L, 0.0, 0.0),
                node(2L, 0.0, 0.001),
                way(10L, List.of(1L, 2L), Map.of("highway", "primary"))
        );

        NavigationGraph g = builder.build(elements, "test");
        double dist = g.getEdges(0).getDistanceMeters();
        assertThat(dist).isBetween(100.0, 120.0);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private static OsmElement.Node node(long id, double lat, double lon) {
        return new OsmElement.Node(id, lat, lon, Map.of());
    }

    private static OsmElement.Way way(long id, List<Long> refs, Map<String, String> tags) {
        return new OsmElement.Way(id, refs, tags);
    }
}
