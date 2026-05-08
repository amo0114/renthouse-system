package com.snowvictor.renthousebackend.modules.ai.tools;

import com.snowvictor.renthousebackend.modules.ai.tools.request.HouseSearchRequest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class HouseSearchInputNormalizerTest {

    @Test
    void shouldSplitCombinedCityAndDistrictFromCityField() {
        HouseSearchRequest normalized = HouseSearchInputNormalizer.normalize(
                new HouseSearchRequest("杭州西湖区", null, null, null,
                        null, new BigDecimal("5000"), "一室", null, null)
        );

        assertEquals("杭州", normalized.city());
        assertNull(normalized.cityAdcode());
        assertEquals("西湖区", normalized.district());
        assertEquals(new BigDecimal("5000"), normalized.maxRent());
        assertEquals("1室", normalized.roomType());
    }

    @Test
    void shouldSplitCombinedLocationFromDistrictField() {
        HouseSearchRequest normalized = HouseSearchInputNormalizer.normalize(
                new HouseSearchRequest(null, null, "杭州市西湖区", null,
                        null, null, "三室以上", null, null)
        );

        assertEquals("杭州市", normalized.city());
        assertEquals("西湖区", normalized.district());
        assertEquals("3室+", normalized.roomType());
    }

    @Test
    void shouldStripCityPrefixFromDistrictAndKeepCodes() {
        HouseSearchRequest normalized = HouseSearchInputNormalizer.normalize(
                new HouseSearchRequest("杭州", "330100", "杭州西湖区", "330106",
                        new BigDecimal("2000"), new BigDecimal("5000"), "单间", (byte) 1, "地铁")
        );

        assertEquals("杭州", normalized.city());
        assertEquals("330100", normalized.cityAdcode());
        assertEquals("西湖区", normalized.district());
        assertEquals("330106", normalized.districtAdcode());
        assertEquals("1室", normalized.roomType());
        assertEquals((byte) 1, normalized.rentType());
        assertEquals("地铁", normalized.keyword());
    }

    @Test
    void shouldNotRewritePureDistrictAsCity() {
        HouseSearchRequest normalized = HouseSearchInputNormalizer.normalize(
                new HouseSearchRequest(null, null, "西湖区", null,
                        null, null, null, null, null)
        );

        assertNull(normalized.city());
        assertEquals("西湖区", normalized.district());
    }

    @Test
    void shouldTreatZeroRentBoundsAsUnset() {
        HouseSearchRequest normalized = HouseSearchInputNormalizer.normalize(
                new HouseSearchRequest("泰州市", null, "海陵区", null,
                        BigDecimal.ZERO, BigDecimal.ZERO, null, null, null)
        );

        assertEquals("泰州市", normalized.city());
        assertEquals("海陵区", normalized.district());
        assertNull(normalized.minRent());
        assertNull(normalized.maxRent());
    }
}
