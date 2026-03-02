package com.snowvictor.renthousebackend.modules.house.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.house.mapper.HouseMapper;
import com.snowvictor.renthousebackend.modules.map.service.MapService;
import com.snowvictor.renthousebackend.modules.map.vo.MapGeocodeVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 房源 adcode 迁移服务
 * 用于回填历史房源数据的城市代码和区县代码
 *
 * @author MoYuan
 * @date 2026/02/21
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class HouseAdcodeMigrationService {

    private final HouseMapper houseMapper;
    private final MapService mapService;

    /**
     * 迁移历史房源的 adcode
     * 每次处理指定数量，避免一次性处理过多数据
     *
     * @param batchSize 每批处理数量
     * @return 实际处理的数量
     */
    public int migrateAdcode(int batchSize) {
        // 查询 city_adcode 或 district_adcode 为空的房源
        LambdaQueryWrapper<House> wrapper = new LambdaQueryWrapper<>();
        wrapper.and(w -> w.isNull(House::getCityAdcode)
                .or()
                .isNull(House::getDistrictAdcode)
                .or()
                .eq(House::getCityAdcode, "")
                .or()
                .eq(House::getDistrictAdcode, ""));
        wrapper.last("LIMIT " + batchSize);

        List<House> houses = houseMapper.selectList(wrapper);
        if (houses.isEmpty()) {
            log.info("没有需要迁移 adcode 的房源");
            return 0;
        }

        int successCount = 0;
        int failCount = 0;

        for (House house : houses) {
            try {
                // 构建地址字符串用于地理编码
                String address = buildAddress(house);
                if (address == null || address.trim().isEmpty()) {
                    log.warn("房源 {} 地址为空，跳过", house.getId());
                    failCount++;
                    continue;
                }

                // 调用高德地理编码 API 获取 adcode
                MapGeocodeVO geocode = mapService.geocode(address);
                if (geocode == null) {
                    log.warn("房源 {} 地理编码失败，地址: {}", house.getId(), address);
                    failCount++;
                    continue;
                }

                // 更新房源的 adcode
                House updateHouse = new House();
                updateHouse.setId(house.getId());
                updateHouse.setCityAdcode(geocode.getCityAdcode());
                updateHouse.setDistrictAdcode(geocode.getDistrictAdcode());
                houseMapper.updateById(updateHouse);

                successCount++;
                log.info("房源 {} adcode 迁移成功, cityAdcode={}, districtAdcode={}",
                        house.getId(), geocode.getCityAdcode(), geocode.getDistrictAdcode());

                // 避免请求过快
                Thread.sleep(100);

            } catch (Exception e) {
                log.error("房源 {} adcode 迁移异常", house.getId(), e);
                failCount++;
            }
        }

        log.info("adcode 迁移完成, 成功: {}, 失败: {}", successCount, failCount);
        return successCount;
    }

    /**
     * 构建地理编码用的地址字符串
     */
    private String buildAddress(House house) {
        StringBuilder sb = new StringBuilder();
        if (house.getProvince() != null) {
            sb.append(house.getProvince());
        }
        if (house.getCity() != null) {
            sb.append(house.getCity());
        }
        if (house.getDistrict() != null) {
            sb.append(house.getDistrict());
        }
        if (house.getAddress() != null) {
            sb.append(house.getAddress());
        }
        return sb.toString();
    }

    /**
     * 获取待迁移的房源数量
     */
    public long countPendingMigration() {
        LambdaQueryWrapper<House> wrapper = new LambdaQueryWrapper<>();
        wrapper.and(w -> w.isNull(House::getCityAdcode)
                .or()
                .isNull(House::getDistrictAdcode)
                .or()
                .eq(House::getCityAdcode, "")
                .or()
                .eq(House::getDistrictAdcode, ""));
        return houseMapper.selectCount(wrapper);
    }
}
