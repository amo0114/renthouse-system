package com.snowvictor.renthousebackend.modules.map.controller;

import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.map.service.MapService;
import com.snowvictor.renthousebackend.modules.map.vo.MapDistrictNodeVO;
import com.snowvictor.renthousebackend.modules.map.vo.MapRegeoVO;
import com.snowvictor.renthousebackend.modules.map.vo.MapTipVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@Tag(name = "地图服务")
@RestController
@RequestMapping("/map")
@RequiredArgsConstructor
public class MapController {

    private final MapService mapService;

    @Operation(summary = "查询行政区树")
    @GetMapping("/district/tree")
    public Result<MapDistrictNodeVO> districtTree(
            @RequestParam("keywords") String keywords,
            @RequestParam(value = "subdistrict", required = false) Integer subdistrict) {
        return Result.success(mapService.getDistrictTree(keywords, subdistrict));
    }

    @Operation(summary = "输入提示")
    @GetMapping("/tips")
    public Result<List<MapTipVO>> tips(
            @RequestParam("keywords") String keywords,
            @RequestParam(value = "city", required = false) String city,
            @RequestParam(value = "cityLimit", required = false, defaultValue = "true") Boolean cityLimit) {
        return Result.success(mapService.getInputTips(keywords, city, cityLimit));
    }

    @Operation(summary = "逆地理编码")
    @GetMapping("/regeo")
    public Result<MapRegeoVO> regeo(
            @RequestParam("lng") BigDecimal lng,
            @RequestParam("lat") BigDecimal lat) {
        return Result.success(mapService.reverseGeocode(lng, lat));
    }
}
