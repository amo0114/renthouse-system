package com.snowvictor.renthousebackend.modules.ai.tools;

import cn.hutool.core.util.StrUtil;
import com.snowvictor.renthousebackend.modules.ai.tools.request.HouseSearchRequest;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 将 LLM 生成的房源搜索入参归一化为后端查询更稳定的格式。
 */
public final class HouseSearchInputNormalizer {

    private static final Pattern CITY_SEGMENT_PATTERN =
            Pattern.compile("([\\u4e00-\\u9fa5A-Za-z0-9]{1,12}(?:市|地区|自治州|州|盟))$");
    private static final Pattern NUMBER_PATTERN = Pattern.compile("(\\d+)");
    private static final Pattern CHINESE_NUMBER_PATTERN = Pattern.compile("([零一二两三四五六七八九十]+)");
    private static final String[] CITY_MARKERS = {"自治州", "地区", "市", "盟", "州"};

    private static final Map<Character, Integer> CHINESE_NUMBERS = Map.ofEntries(
            Map.entry('零', 0),
            Map.entry('一', 1),
            Map.entry('二', 2),
            Map.entry('两', 2),
            Map.entry('三', 3),
            Map.entry('四', 4),
            Map.entry('五', 5),
            Map.entry('六', 6),
            Map.entry('七', 7),
            Map.entry('八', 8),
            Map.entry('九', 9)
    );

    private HouseSearchInputNormalizer() {
    }

    public static HouseSearchRequest normalize(HouseSearchRequest request) {
        if (request == null) {
            return new HouseSearchRequest(null, null, null, null, null, null, null, null, null);
        }

        String city = normalizeBlank(request.city());
        String district = normalizeBlank(request.district());

        LocationParts cityParts = splitCombinedLocation(city);
        if (StrUtil.isBlank(district) && StrUtil.isNotBlank(cityParts.district())) {
            city = cityParts.city();
            district = cityParts.district();
        } else {
            city = normalizeCityName(city);
        }

        if (StrUtil.isNotBlank(district)) {
            LocationParts districtParts = splitCombinedLocation(district);
            if (StrUtil.isBlank(city) && StrUtil.isNotBlank(districtParts.city())) {
                city = districtParts.city();
            }
            if (StrUtil.isNotBlank(districtParts.district())) {
                district = districtParts.district();
            }
        }

        district = stripCityPrefix(district, city);
        BigDecimal minRent = normalizeRentBound(request.minRent());
        BigDecimal maxRent = normalizeRentBound(request.maxRent());

        return new HouseSearchRequest(
                city,
                normalizeBlank(request.cityAdcode()),
                district,
                normalizeBlank(request.districtAdcode()),
                minRent,
                maxRent,
                normalizeRoomType(request.roomType()),
                request.rentType(),
                normalizeBlank(request.keyword())
        );
    }

    static BigDecimal normalizeRentBound(BigDecimal rent) {
        if (rent == null || rent.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        return rent;
    }

    static String normalizeRoomType(String roomType) {
        String text = compact(roomType);
        if (text == null) {
            return null;
        }
        if (text.contains("单间") || text.contains("开间") || StrUtil.containsIgnoreCase(text, "studio")) {
            return "1室";
        }

        Integer roomNum = extractRoomNumber(text);
        if (roomNum == null) {
            return text;
        }

        boolean plus = text.contains("+") || text.contains("以上") || text.contains("及以上");
        return roomNum + "室" + (plus ? "+" : "");
    }

    private static Integer extractRoomNumber(String text) {
        Matcher numberMatcher = NUMBER_PATTERN.matcher(text);
        if (numberMatcher.find()) {
            return Integer.parseInt(numberMatcher.group(1));
        }

        Matcher chineseNumberMatcher = CHINESE_NUMBER_PATTERN.matcher(text);
        if (chineseNumberMatcher.find()) {
            return parseChineseNumber(chineseNumberMatcher.group(1));
        }
        return null;
    }

    private static Integer parseChineseNumber(String value) {
        if (StrUtil.isBlank(value)) {
            return null;
        }
        if ("十".equals(value)) {
            return 10;
        }
        if (!value.contains("十")) {
            if (value.length() != 1) {
                return null;
            }
            return CHINESE_NUMBERS.get(value.charAt(0));
        }

        String[] parts = value.split("十", -1);
        int tens = parts[0].isEmpty() ? 1 : valueOfChineseDigit(parts[0].charAt(0));
        int ones = (parts.length < 2 || parts[1].isEmpty()) ? 0 : valueOfChineseDigit(parts[1].charAt(0));
        if (tens < 0 || ones < 0) {
            return null;
        }
        return tens * 10 + ones;
    }

    private static int valueOfChineseDigit(char c) {
        return CHINESE_NUMBERS.getOrDefault(c, -1);
    }

    private static LocationParts splitCombinedLocation(String value) {
        String text = compact(value);
        if (text == null) {
            return new LocationParts(null, null);
        }

        for (String marker : CITY_MARKERS) {
            int markerIndex = text.lastIndexOf(marker);
            if (markerIndex < 0) {
                continue;
            }
            int districtStart = markerIndex + marker.length();
            if (districtStart >= text.length()) {
                continue;
            }
            String district = text.substring(districtStart);
            if (looksLikeDistrict(district)) {
                return new LocationParts(normalizeCityName(text.substring(0, districtStart)), district);
            }
        }

        String district = guessDistrictWithoutCityMarker(text);
        if (district == null) {
            return new LocationParts(null, null);
        }

        String prefix = text.substring(0, text.length() - district.length());
        if (StrUtil.isBlank(prefix)) {
            return new LocationParts(null, null);
        }

        return new LocationParts(normalizeCityName(prefix), district);
    }

    private static boolean looksLikeDistrict(String district) {
        String text = compact(district);
        if (text == null) {
            return false;
        }
        return text.endsWith("新区")
                || text.endsWith("自治县")
                || text.endsWith("自治旗")
                || text.endsWith("区")
                || text.endsWith("县")
                || text.endsWith("旗")
                || text.endsWith("市");
    }

    private static String guessDistrictWithoutCityMarker(String text) {
        if (text.endsWith("新区")) {
            String district = candidateDistrict(text, 4, 3);
            if (district != null) {
                return district;
            }
        }

        if (text.endsWith("区") || text.endsWith("县") || text.endsWith("旗")) {
            return candidateDistrict(text, 3, 4);
        }

        return null;
    }

    private static String candidateDistrict(String text, int... lengths) {
        for (int length : lengths) {
            if (text.length() <= length) {
                continue;
            }
            String candidate = text.substring(text.length() - length);
            String prefix = text.substring(0, text.length() - length);
            if (prefix.length() >= 2 && looksLikeDistrict(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private static String stripCityPrefix(String district, String city) {
        String normalizedDistrict = compact(district);
        if (normalizedDistrict == null || StrUtil.isBlank(city)) {
            return normalizeBlank(normalizedDistrict);
        }

        List<String> aliases = new ArrayList<>();
        addAlias(aliases, city);
        if (city.endsWith("市")) {
            addAlias(aliases, city.substring(0, city.length() - 1));
        } else {
            addAlias(aliases, city + "市");
        }

        aliases.sort(Comparator.comparingInt(String::length).reversed());
        for (String alias : aliases) {
            if (normalizedDistrict.startsWith(alias)) {
                return normalizeBlank(StrUtil.removePrefix(normalizedDistrict, alias));
            }
        }
        return normalizeBlank(normalizedDistrict);
    }

    private static void addAlias(List<String> aliases, String value) {
        String alias = compact(value);
        if (alias != null && !aliases.contains(alias)) {
            aliases.add(alias);
        }
    }

    private static String normalizeCityName(String city) {
        String text = compact(city);
        if (text == null) {
            return null;
        }

        Matcher matcher = CITY_SEGMENT_PATTERN.matcher(text);
        if (matcher.find()) {
            return matcher.group(1);
        }

        String[] provinceMarkers = {"特别行政区", "自治区", "省"};
        for (String marker : provinceMarkers) {
            int index = text.lastIndexOf(marker);
            if (index >= 0 && index + marker.length() < text.length()) {
                return text.substring(index + marker.length());
            }
        }
        return text;
    }

    private static String normalizeBlank(String value) {
        String compact = compact(value);
        return StrUtil.isBlank(compact) ? null : compact;
    }

    private static String compact(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value
                .replace("　", "")
                .replace(" ", "")
                .replace("\t", "")
                .replace("\n", "")
                .replace("\r", "");
        normalized = StrUtil.trim(normalized);
        return StrUtil.isBlank(normalized) ? null : normalized;
    }

    private record LocationParts(String city, String district) {
    }
}
