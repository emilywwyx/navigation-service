package com.navigation.service.service.osm;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.offset;

class OsmGraphBuilderTest {

    @Test
    void haversineMeters_samePoint_isZero() {
        double dist = OsmGraphBuilder.haversineMeters(51.5, -0.1, 51.5, -0.1);
        assertThat(dist).isEqualTo(0.0, offset(0.001));
    }

    @Test
    void haversineMeters_londonToManchesterApprox() {
        // London ~(51.51, -0.13), Manchester ~(53.48, -2.24) ≈ 263 km
        double dist = OsmGraphBuilder.haversineMeters(51.51, -0.13, 53.48, -2.24);
        assertThat(dist).isBetween(260_000.0, 270_000.0);
    }

    @Test
    void toRoadType_motorway() {
        assertThat(OsmGraphBuilder.toRoadType("motorway"))
                .isEqualTo(com.navigation.service.proto.RoadType.ROAD_TYPE_MOTORWAY);
    }

    @Test
    void toRoadType_unknown_returnsUnknown() {
        assertThat(OsmGraphBuilder.toRoadType("elevator"))
                .isEqualTo(com.navigation.service.proto.RoadType.ROAD_TYPE_UNKNOWN);
    }
}
