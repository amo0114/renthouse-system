package com.snowvictor.renthousebackend.common.task;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.snowvictor.renthousebackend.common.constant.RedisKeyConstants;
import com.snowvictor.renthousebackend.modules.house.mapper.HouseMapper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.Set;

/**
 * @Author: MoYuan
 * @Date: 2026/1/27
 * @Description: 定时同步:将redis中的浏览量定时同步到数据库
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class HouseViewSyncTask {

    private final StringRedisTemplate stringRedisTemplate;
    private final HouseMapper houseMapper;
    // 定义 Lua 脚本：获取值并立即删除，保证原子性
    private static final DefaultRedisScript<String> GET_AND_DEL_SCRIPT = new DefaultRedisScript<>(
            "local val = redis.call('get',KEYS[1]);" + "if val then redis.call('del',KEYS[1]); return val;"
            + "else return nil; end", String.class
    );
    @XxlJob("syncHouseViewCountHandler")
    public void syncViewCount(){
        // 1.获取待同步房源id集合
        Set<String> houseIds = stringRedisTemplate.opsForSet().members(RedisKeyConstants.HOUSE_SYNC_SET);
        if (CollUtil.isEmpty(houseIds)) {
            //没有待同步的数据
            return;
        }
        houseIds.forEach(houseIdStr -> {
            String deltaKey = RedisKeyConstants.HOUSE_VIEW_DELTA + houseIdStr;
            // 2.原子获取增量并删除
            String deltaStr = stringRedisTemplate.execute(GET_AND_DEL_SCRIPT, Collections.singletonList(deltaKey));
            if (StrUtil.isNotBlank(deltaStr)){
                Long delta = Long.valueOf(deltaStr);
                // 3. 回写数据库累加
                houseMapper.incrementViewCount(Long.valueOf(houseIdStr),delta);
                // 4. 同步成功后移除，避免集合膨胀与重复遍历
                stringRedisTemplate.opsForSet().remove(RedisKeyConstants.HOUSE_SYNC_SET, houseIdStr);
                log.info("同步浏览量成功 houseId={},delta={}",houseIdStr,delta);
            }
        });
    }
}
