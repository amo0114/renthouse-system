package com.snowvictor.renthousebackend.modules.map.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.DigestUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.snowvictor.renthousebackend.common.config.AmapProperties;
import com.snowvictor.renthousebackend.common.constant.RedisKeyConstants;
import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.common.exception.BusinessException;
import com.snowvictor.renthousebackend.modules.map.service.MapService;
import com.snowvictor.renthousebackend.modules.map.vo.MapDistrictNodeVO;
import com.snowvictor.renthousebackend.modules.map.vo.MapGeocodeVO;
import com.snowvictor.renthousebackend.modules.map.vo.MapRegeoVO;
import com.snowvictor.renthousebackend.modules.map.vo.MapTipVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class MapServiceImpl implements MapService {

    private static final String AMAP_DISTRICT_URL = "https://restapi.amap.com/v3/config/district";
    private static final String AMAP_INPUT_TIPS_URL = "https://restapi.amap.com/v3/assistant/inputtips";
    private static final String AMAP_REGEO_URL = "https://restapi.amap.com/v3/geocode/regeo";
    private static final String AMAP_GEO_URL = "https://restapi.amap.com/v3/geocode/geo";

    private final AmapProperties amapProperties;
    private final StringRedisTemplate stringRedisTemplate;

    @Override
    public MapDistrictNodeVO getDistrictTree(String keywords, Integer subdistrict) {
        if (StrUtil.isBlank(keywords)) {
            throw new BusinessException(ResultCode.PARAM_MISSING, "keywords 不能为空");
        }
        int sub = (subdistrict == null || subdistrict < 0) ? 2 : Math.min(subdistrict, 3);
        String cacheRaw = getCache(RedisKeyConstants.MAP_DISTRICT_TREE, "k=" + keywords + "&s=" + sub);
        if (cacheRaw != null) {
            return JSONUtil.toBean(cacheRaw, MapDistrictNodeVO.class);
        }

        JSONObject json = callAmap(AMAP_DISTRICT_URL, Map.of(
                "keywords", keywords.trim(),
                "subdistrict", sub,
                "extensions", "base"
        ));
        JSONArray districts = json.getJSONArray("districts");
        if (districts == null || districts.isEmpty()) {
            throw new BusinessException(ResultCode.NOT_FOUND, "未查到对应行政区");
        }
        MapDistrictNodeVO root = buildDistrictNode(districts.getJSONObject(0));
        putCache(RedisKeyConstants.MAP_DISTRICT_TREE, "k=" + keywords + "&s=" + sub, JSONUtil.toJsonStr(root), 24, TimeUnit.HOURS);
        return root;
    }

    @Override
    public List<MapTipVO> getInputTips(String keywords, String city, Boolean cityLimit) {
        if (StrUtil.isBlank(keywords)) {
            throw new BusinessException(ResultCode.PARAM_MISSING, "keywords 不能为空");
        }

        String normalizedCity = StrUtil.blankToDefault(city, "");
        boolean limit = Boolean.TRUE.equals(cityLimit);
        String cacheRaw = getCache(RedisKeyConstants.MAP_TIPS, "k=" + keywords + "&c=" + normalizedCity + "&l=" + limit);
        if (cacheRaw != null) {
            return JSONUtil.toList(cacheRaw, MapTipVO.class);
        }

        Map<String, Object> params = new LinkedHashMap<>();
        params.put("keywords", keywords.trim());
        if (StrUtil.isNotBlank(city)) {
            params.put("city", city.trim());
        }
        params.put("citylimit", limit);
        params.put("datatype", "all");
        JSONObject json = callAmap(AMAP_INPUT_TIPS_URL, params);

        JSONArray tips = json.getJSONArray("tips");
        List<MapTipVO> result = new ArrayList<>();
        if (tips != null) {
            for (Object item : tips) {
                if (!(item instanceof JSONObject tipObj)) {
                    continue;
                }
                String name = tipObj.getStr("name");
                if (StrUtil.isBlank(name)) {
                    continue;
                }
                MapTipVO vo = new MapTipVO();
                vo.setName(name);
                vo.setAddress(tipObj.getStr("address"));
                vo.setDistrict(tipObj.getStr("district"));
                vo.setCity(tipObj.getStr("city"));
                vo.setAdcode(tipObj.getStr("adcode"));
                vo.setTypecode(tipObj.getStr("typecode"));
                fillLngLat(tipObj.getStr("location"), vo::setLng, vo::setLat);
                result.add(vo);
            }
        }
        putCache(RedisKeyConstants.MAP_TIPS, "k=" + keywords + "&c=" + normalizedCity + "&l=" + limit, JSONUtil.toJsonStr(result), 10, TimeUnit.MINUTES);
        return result;
    }

    @Override
    public MapRegeoVO reverseGeocode(BigDecimal lng, BigDecimal lat) {
        if (lng == null || lat == null) {
            throw new BusinessException(ResultCode.PARAM_MISSING, "lng/lat 不能为空");
        }
        JSONObject json = callAmap(AMAP_REGEO_URL, Map.of(
                "location", lng.stripTrailingZeros().toPlainString() + "," + lat.stripTrailingZeros().toPlainString(),
                "extensions", "all"
        ));
        JSONObject regeocode = json.getJSONObject("regeocode");
        if (regeocode == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "未获取到定位结果");
        }
        JSONObject addressComponent = regeocode.getJSONObject("addressComponent");
        if (addressComponent == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "定位结果缺少地址组件");
        }

        MapRegeoVO vo = new MapRegeoVO();
        vo.setLng(lng);
        vo.setLat(lat);
        vo.setFormattedAddress(regeocode.getStr("formatted_address"));
        vo.setDistrict(addressComponent.getStr("district"));
        vo.setAdcode(addressComponent.getStr("adcode"));
        vo.setCity(extractCityName(addressComponent));

        JSONArray pois = regeocode.getJSONArray("pois");
        if (pois != null && !pois.isEmpty()) {
            JSONObject first = pois.getJSONObject(0);
            if (first != null) {
                vo.setPoiName(first.getStr("name"));
            }
        }
        return vo;
    }

    @Override
    public MapGeocodeVO geocode(String address) {
        if (StrUtil.isBlank(address)) {
            return null;
        }

        JSONObject json = callAmap(AMAP_GEO_URL, Map.of(
                "address", address.trim(),
                "extensions", "all"
        ));

        JSONArray geocodes = json.getJSONArray("geocodes");
        if (geocodes == null || geocodes.isEmpty()) {
            log.warn("地理编码未找到结果, address={}", address);
            return null;
        }

        JSONObject first = geocodes.getJSONObject(0);
        if (first == null) {
            return null;
        }

        MapGeocodeVO vo = new MapGeocodeVO();
        vo.setFormattedAddress(first.getStr("formatted_address"));

        // 解析经纬度
        String location = first.getStr("location");
        fillLngLat(location, vo::setLng, vo::setLat);

        // 解析 adcode
        String adcode = first.getStr("adcode");
        vo.setDistrictAdcode(adcode);

        // 从 adcode 推断城市 adcode
        if (StrUtil.isNotBlank(adcode) && adcode.length() >= 4) {
            String prefix = adcode.substring(0, 2);
            // 直辖市特殊处理：北京11、天津12、上海31、重庆50
            if ("11".equals(prefix) || "12".equals(prefix) || "31".equals(prefix) || "50".equals(prefix)) {
                vo.setCityAdcode(prefix + "0000");  // 直辖市 cityAdcode = 省级代码
            } else {
                vo.setCityAdcode(adcode.substring(0, 4) + "00");  // 普通城市取前4位+00
            }
        }

        return vo;
    }

    private JSONObject callAmap(String url, Map<String, Object> params) {
        String key = amapProperties.getKey();
        if (StrUtil.isBlank(key) || "your-amap-api-key-here".equals(key)) {
            throw new BusinessException(ResultCode.SERVICE_UNAVAILABLE, "高德 API Key 未配置");
        }

        Map<String, Object> form = new LinkedHashMap<>(params);
        form.put("key", key);
        appendSigIfNeeded(form);

        int timeout = amapProperties.getTimeout() == null ? 5000 : Math.max(1000, amapProperties.getTimeout());
        int retries = amapProperties.getRetryTimes() == null ? 0 : Math.max(0, amapProperties.getRetryTimes());

        Exception lastEx = null;
        for (int i = 0; i <= retries; i++) {
            try {
                String body = HttpRequest.get(url)
                        .form(form)
                        .timeout(timeout)
                        .execute()
                        .body();
                JSONObject json = JSONUtil.parseObj(body);
                String status = json.getStr("status");
                if (!"1".equals(status)) {
                    String info = StrUtil.blankToDefault(json.getStr("info"), "高德接口返回失败");
                    throw new BusinessException(ResultCode.REMOTE_SERVICE_ERROR, info);
                }
                return json;
            } catch (BusinessException ex) {
                throw ex;
            } catch (Exception ex) {
                lastEx = ex;
                log.warn("调用高德接口失败，第{}次重试: url={}, params={}", i + 1, url, params, ex);
            }
        }
        throw new BusinessException("高德接口调用失败", lastEx);
    }

    private MapDistrictNodeVO buildDistrictNode(JSONObject node) {
        MapDistrictNodeVO vo = new MapDistrictNodeVO();
        vo.setName(node.getStr("name"));
        vo.setAdcode(node.getStr("adcode"));
        vo.setCitycode(node.getStr("citycode"));
        fillLngLat(node.getStr("center"), vo::setLng, vo::setLat);

        JSONArray children = node.getJSONArray("districts");
        if (children != null && !children.isEmpty()) {
            List<MapDistrictNodeVO> childList = new ArrayList<>();
            for (Object child : children) {
                if (child instanceof JSONObject childObj) {
                    childList.add(buildDistrictNode(childObj));
                }
            }
            vo.setChildren(childList);
        }
        return vo;
    }

    private void fillLngLat(String location, java.util.function.Consumer<BigDecimal> setLng,
                            java.util.function.Consumer<BigDecimal> setLat) {
        if (StrUtil.isBlank(location) || !location.contains(",")) {
            return;
        }
        String[] arr = location.split(",");
        if (arr.length != 2) {
            return;
        }
        try {
            setLng.accept(new BigDecimal(arr[0].trim()));
            setLat.accept(new BigDecimal(arr[1].trim()));
        } catch (Exception ignore) {
            // 无效坐标直接忽略
        }
    }

    private String getCache(String prefix, String query) {
        String key = prefix + DigestUtil.md5Hex(query);
        return stringRedisTemplate.opsForValue().get(key);
    }

    private void putCache(String prefix, String query, String value, long ttl, TimeUnit unit) {
        String key = prefix + DigestUtil.md5Hex(query);
        stringRedisTemplate.opsForValue().set(key, value, ttl, unit);
    }

    /**
     * 如果配置了 privateKey，则自动追加高德 sig 数字签名。
     */
    private void appendSigIfNeeded(Map<String, Object> form) {
        String privateKey = amapProperties.getPrivateKey();
        if (StrUtil.isBlank(privateKey)) {
            return;
        }

        TreeMap<String, String> sorted = new TreeMap<>();
        for (Map.Entry<String, Object> entry : form.entrySet()) {
            String k = entry.getKey();
            Object v = entry.getValue();
            if (v == null || "sig".equals(k)) {
                continue;
            }
            sorted.put(k, String.valueOf(v));
        }

        String signText = sorted.entrySet().stream()
                .map(e -> e.getKey() + "=" + e.getValue())
                .collect(Collectors.joining("&")) + privateKey.trim();
        form.put("sig", DigestUtil.md5Hex(signText));
    }

    private String extractCityName(JSONObject addressComponent) {
        Object cityObj = addressComponent.get("city");
        if (cityObj instanceof JSONArray cityArr) {
            if (!cityArr.isEmpty()) {
                return cityArr.getStr(0);
            }
            // 直辖市场景 city 可能为空数组，回退到省
            return addressComponent.getStr("province");
        }
        if (cityObj != null) {
            String city = String.valueOf(cityObj).trim();
            if (!city.isEmpty() && !"[]".equals(city) && !"{}".equals(city)) {
                return city;
            }
        }
        String district = addressComponent.getStr("district");
        if (StrUtil.isNotBlank(district)) {
            return district;
        }
        return addressComponent.getStr("province");
    }
}
