package com.snowvictor.renthousebackend.modules.system.service;

import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.snowvictor.renthousebackend.common.utils.PasswordUtils;
import com.snowvictor.renthousebackend.modules.agreement.entity.Agreement;
import com.snowvictor.renthousebackend.modules.agreement.enums.AgreementStatusEnum;
import com.snowvictor.renthousebackend.modules.agreement.mapper.AgreementMapper;
import com.snowvictor.renthousebackend.modules.appointment.entity.Appointment;
import com.snowvictor.renthousebackend.modules.appointment.enums.AppointmentStatusEnum;
import com.snowvictor.renthousebackend.modules.appointment.mapper.AppointmentMapper;
import com.snowvictor.renthousebackend.modules.bill.entity.RentBill;
import com.snowvictor.renthousebackend.modules.bill.enums.BillStatusEnum;
import com.snowvictor.renthousebackend.modules.bill.mapper.RentBillMapper;
import com.snowvictor.renthousebackend.modules.chat.entity.ChatMessage;
import com.snowvictor.renthousebackend.modules.chat.entity.ChatSession;
import com.snowvictor.renthousebackend.modules.chat.mapper.ChatMessageMapper;
import com.snowvictor.renthousebackend.modules.chat.mapper.ChatSessionMapper;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.house.entity.HouseImage;
import com.snowvictor.renthousebackend.modules.house.enums.HouseStatusEnum;
import com.snowvictor.renthousebackend.modules.house.mapper.HouseImageMapper;
import com.snowvictor.renthousebackend.modules.house.mapper.HouseMapper;
import com.snowvictor.renthousebackend.modules.map.service.MapService;
import com.snowvictor.renthousebackend.modules.map.vo.MapGeocodeVO;
import com.snowvictor.renthousebackend.modules.system.dto.DemoSeedRequest;
import com.snowvictor.renthousebackend.modules.system.entity.SysUser;
import com.snowvictor.renthousebackend.modules.system.enums.UserRoleEnum;
import com.snowvictor.renthousebackend.modules.system.mapper.SysUserMapper;
import com.snowvictor.renthousebackend.modules.system.vo.DemoSeedResultVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * 演示数据 Seed 服务
 *
 * <p>策略：每次 seed() 先清空所有 demo_* 数据再重建，保证幂等。
 * 所有用户均带 demo_ 前缀，便于 clear 一键清除而不影响真实数据。
 *
 * @author MoYuan
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DemoSeedService {

    private static final String DEMO_PREFIX = "demo_";
    private static final String DEMO_PASSWORD = "demo123456";

    private final SysUserMapper sysUserMapper;
    private final HouseMapper houseMapper;
    private final HouseImageMapper houseImageMapper;
    private final AppointmentMapper appointmentMapper;
    private final AgreementMapper agreementMapper;
    private final RentBillMapper rentBillMapper;
    private final ChatSessionMapper chatSessionMapper;
    private final ChatMessageMapper chatMessageMapper;
    private final MapService mapService;

    @Transactional(rollbackFor = Exception.class)
    public DemoSeedResultVO seed(DemoSeedRequest req) {
        long start = System.currentTimeMillis();
        List<String> logs = new ArrayList<>();

        // 校验图片池
        List<DemoSeedRequest.UploadedImage> pool = req.getImageUrls() == null
                ? Collections.emptyList()
                : req.getImageUrls();
        if (pool.size() < 4) {
            throw new IllegalArgumentException("图片池至少需要 4 张图片");
        }
        // 房源数量 clamp 到 [1, 10]
        int houseCount = req.getHouseCount() == null ? 1 : Math.max(1, Math.min(10, req.getHouseCount()));
        boolean withRelations = Boolean.TRUE.equals(req.getWithRelations());
        logs.add(String.format("✓ 图片池就绪: %d 张 · 计划生成 %d 套房源 · 关联数据=%s",
                pool.size(), houseCount, withRelations));

        // 1. 清空旧 demo 数据
        Map<String, Integer> cleared = clearInternal();
        logs.add(String.format("✓ 清理旧 demo 数据: %s", cleared));

        // 2. 用户
        SysUser landlord1 = createUser("demo_landlord_01", "张志远", UserRoleEnum.LANDLORD,
                "13800001001", "13212345678", "320583199001011234");
        SysUser landlord2 = createUser("demo_landlord_02", "李美华", UserRoleEnum.LANDLORD,
                "13800001002", "13298765432", "320583199203150987");
        SysUser tenant1 = createUser("demo_tenant_01", "王浩", UserRoleEnum.TENANT,
                "13800002001", null, null);
        SysUser tenant2 = createUser("demo_tenant_02", "陈佳琪", UserRoleEnum.TENANT,
                "13800002002", null, null);
        SysUser tenant3 = createUser("demo_tenant_03", "刘宇航", UserRoleEnum.TENANT,
                "13800002003", null, null);
        logs.add("✓ 用户创建: 2 房东 + 3 租客（密码统一 demo123456）");

        // 3. 房源（含真实地址 → 调 geocode → 真实坐标）
        List<HouseTemplate> templates = HOUSE_TEMPLATES.subList(0, Math.min(houseCount, HOUSE_TEMPLATES.size()));
        List<House> created = new ArrayList<>();
        Random rng = new Random(42L);
        for (int i = 0; i < templates.size(); i++) {
            HouseTemplate t = templates.get(i);
            SysUser landlord = (t.landlordIdx == 0) ? landlord1 : landlord2;
            House house = buildHouse(t, landlord);

            // 先选图片：第一张作 cover，剩下作图集
            int n = 4 + rng.nextInt(2); // 4 或 5 张
            List<DemoSeedRequest.UploadedImage> picks = pickRandom(pool, n, rng);
            if (!picks.isEmpty()) {
                house.setCoverUrl(picks.get(0).getUrl());
            }

            // geocode 兜底坐标
            try {
                String full = t.province + t.city + t.district + t.address;
                MapGeocodeVO coord = mapService.geocode(full);
                if (coord != null && coord.getLng() != null && coord.getLat() != null) {
                    house.setLongitude(coord.getLng());
                    house.setLatitude(coord.getLat());
                }
            } catch (Exception e) {
                log.warn("[DEMO-SEED] geocode 失败: {}", t.address, e);
            }
            houseMapper.insert(house);
            created.add(house);

            // 房源图片明细表
            for (int j = 0; j < picks.size(); j++) {
                DemoSeedRequest.UploadedImage img = picks.get(j);
                HouseImage hi = new HouseImage();
                hi.setHouseId(house.getId());
                hi.setImgUrl(img.getUrl());
                hi.setFileId(img.getFileId());
                hi.setSort(j);
                hi.setImgType((byte) 1);
                houseImageMapper.insert(hi);
            }
            logs.add(String.format("  · [%2d/%2d] %s · %s · ¥%s · 图片 %d 张",
                    i + 1, templates.size(), t.title, t.province + t.city + t.district, house.getRent(), picks.size()));
        }
        logs.add(String.format("✓ 房源创建: %d 套（已自动 geocode + 直接发布）", created.size()));

        // 4-7. 关联数据（仅 withRelations=true 且 houseCount 足够时执行）
        int apptCount = 0, billCount = 0;
        List<Agreement> agreements = Collections.emptyList();
        int[] chat = {0, 0};
        if (withRelations && created.size() >= 9) {
            // 4. 预约（6 条，覆盖多状态）
            apptCount = seedAppointments(created, List.of(tenant1, tenant2, tenant3));
            logs.add(String.format("✓ 预约创建: %d 条", apptCount));

            // 5. 合同（3 份生效）
            agreements = seedAgreements(created, List.of(tenant1, tenant2, tenant3));
            logs.add(String.format("✓ 合同创建: %d 份（已生效）", agreements.size()));

            // 6. 账单（每合同 3 期）
            billCount = seedBills(agreements);
            logs.add(String.format("✓ 账单创建: %d 张", billCount));

            // 7. 聊天（2 个会话）
            chat = seedChats(created, List.of(tenant1, tenant2), List.of(landlord1, landlord2));
            logs.add(String.format("✓ 聊天创建: %d 个会话, %d 条消息", chat[0], chat[1]));
        } else if (withRelations) {
            logs.add("⚠ houseCount<9，跳过关联数据生成（避免房源索引超界）");
        } else {
            logs.add("⊙ 跳过关联数据（withRelations=false）");
        }

        long elapsed = System.currentTimeMillis() - start;
        logs.add(String.format("✓ 总耗时 %d ms", elapsed));

        return DemoSeedResultVO.builder()
                .users(5)
                .houses(created.size())
                .appointments(apptCount)
                .agreements(agreements.size())
                .bills(billCount)
                .chatSessions(chat[0])
                .chatMessages(chat[1])
                .logs(logs)
                .elapsedMs(elapsed)
                .build();
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Integer> clear() {
        return clearInternal();
    }

    private Map<String, Integer> clearInternal() {
        Map<String, Integer> r = new HashMap<>();

        List<Long> demoUserIds = sysUserMapper.selectList(
                new LambdaQueryWrapper<SysUser>().likeRight(SysUser::getUsername, DEMO_PREFIX)
        ).stream().map(SysUser::getId).collect(Collectors.toList());

        if (demoUserIds.isEmpty()) {
            r.put("users", 0);
            r.put("houses", 0);
            r.put("appointments", 0);
            r.put("agreements", 0);
            r.put("bills", 0);
            r.put("chatSessions", 0);
            r.put("chatMessages", 0);
            return r;
        }

        // 房源 IDs
        List<Long> houseIds = houseMapper.selectList(
                new LambdaQueryWrapper<House>().in(House::getLandlordId, demoUserIds)
        ).stream().map(House::getId).collect(Collectors.toList());

        // 聊天会话 IDs
        List<Long> sessionIds = chatSessionMapper.selectList(
                new LambdaQueryWrapper<ChatSession>()
                        .in(ChatSession::getTenantId, demoUserIds)
                        .or().in(ChatSession::getLandlordId, demoUserIds)
        ).stream().map(ChatSession::getId).collect(Collectors.toList());

        // 按依赖顺序物理删除
        int chatMsgs = sessionIds.isEmpty() ? 0
                : chatMessageMapper.delete(new LambdaQueryWrapper<ChatMessage>().in(ChatMessage::getSessionId, sessionIds));
        int chatSess = sessionIds.isEmpty() ? 0
                : chatSessionMapper.deleteBatchIds(sessionIds);
        int bills = rentBillMapper.delete(
                new LambdaQueryWrapper<RentBill>().in(RentBill::getTenantId, demoUserIds));
        int agrs = agreementMapper.delete(
                new LambdaQueryWrapper<Agreement>().in(Agreement::getTenantId, demoUserIds));
        int appts = appointmentMapper.delete(
                new LambdaQueryWrapper<Appointment>().in(Appointment::getUserId, demoUserIds));
        int imgs = houseIds.isEmpty() ? 0
                : houseImageMapper.delete(new LambdaQueryWrapper<HouseImage>().in(HouseImage::getHouseId, houseIds));
        int houses = houseIds.isEmpty() ? 0 : houseMapper.deleteBatchIds(houseIds);
        int users = sysUserMapper.deleteBatchIds(demoUserIds);

        r.put("users", users);
        r.put("houses", houses);
        r.put("appointments", appts);
        r.put("agreements", agrs);
        r.put("bills", bills);
        r.put("chatSessions", chatSess);
        r.put("chatMessages", chatMsgs);
        r.put("houseImages", imgs);
        return r;
    }

    public Map<String, Integer> status() {
        Map<String, Integer> r = new HashMap<>();
        List<Long> ids = sysUserMapper.selectList(
                new LambdaQueryWrapper<SysUser>().likeRight(SysUser::getUsername, DEMO_PREFIX)
        ).stream().map(SysUser::getId).toList();
        r.put("users", ids.size());
        if (ids.isEmpty()) {
            r.put("houses", 0);
            r.put("appointments", 0);
            r.put("agreements", 0);
            r.put("bills", 0);
            r.put("chatSessions", 0);
            return r;
        }
        r.put("houses", Math.toIntExact(houseMapper.selectCount(
                new LambdaQueryWrapper<House>().in(House::getLandlordId, ids))));
        r.put("appointments", Math.toIntExact(appointmentMapper.selectCount(
                new LambdaQueryWrapper<Appointment>().in(Appointment::getUserId, ids))));
        r.put("agreements", Math.toIntExact(agreementMapper.selectCount(
                new LambdaQueryWrapper<Agreement>().in(Agreement::getTenantId, ids))));
        r.put("bills", Math.toIntExact(rentBillMapper.selectCount(
                new LambdaQueryWrapper<RentBill>().in(RentBill::getTenantId, ids))));
        r.put("chatSessions", Math.toIntExact(chatSessionMapper.selectCount(
                new LambdaQueryWrapper<ChatSession>()
                        .in(ChatSession::getTenantId, ids)
                        .or().in(ChatSession::getLandlordId, ids))));
        return r;
    }

    // ============== 私有：用户/房源构建 ==============

    private SysUser createUser(String username, String realName, UserRoleEnum role,
                               String mobile, String idCard, String idCardFull) {
        SysUser u = new SysUser();
        u.setUsername(username);
        u.setPassword(PasswordUtils.encode(DEMO_PASSWORD));
        u.setNickname(realName);
        u.setRealName(realName);
        u.setMobile(mobile);
        u.setEmail(username + "@demo.local");
        u.setIdCard(idCardFull);
        u.setRole(role);
        u.setStatus((byte) 1);
        u.setGender((byte) (role == UserRoleEnum.LANDLORD ? 1 : ((Math.abs(realName.hashCode()) % 2) + 1)));
        sysUserMapper.insert(u);
        return u;
    }

    private House buildHouse(HouseTemplate t, SysUser landlord) {
        House h = new House();
        h.setLandlordId(landlord.getId());
        h.setTitle(t.title);
        h.setProvince(t.province);
        h.setCity(t.city);
        h.setCityAdcode(t.cityAdcode);
        h.setDistrict(t.district);
        h.setDistrictAdcode(t.districtAdcode);
        h.setAddress(t.address);
        h.setRent(BigDecimal.valueOf(t.rent));
        h.setDeposit(BigDecimal.valueOf(t.deposit));
        h.setPayMethod(t.payMethod);
        h.setRentType(t.rentType);
        h.setHouseType(t.houseType);
        h.setArea(BigDecimal.valueOf(t.area));
        h.setRoomNum(t.roomNum);
        h.setHallNum(t.hallNum);
        h.setToiletNum(t.toiletNum);
        h.setFloor(t.floor);
        h.setTotalFloor(t.totalFloor);
        h.setOrientation(t.orientation);
        h.setDecoration(t.decoration);
        h.setBuildYear(t.buildYear);
        h.setFacilities(Arrays.asList(t.facilities));
        h.setDescription(t.description);
        h.setCheckInTime(t.checkInTime);
        h.setMinLease(t.minLease);
        h.setStatus(HouseStatusEnum.PUBLISHED); // 直接发布，跳过审核
        h.setViewCount((int) (Math.random() * 500) + 50);
        h.setCollectCount((int) (Math.random() * 50));
        // coverUrl 从 pool 中选第一张（外部传图片绑定时设置）— 这里在 seed() 中后续设置
        return h;
    }

    private List<DemoSeedRequest.UploadedImage> pickRandom(
            List<DemoSeedRequest.UploadedImage> pool, int n, Random rng) {
        List<DemoSeedRequest.UploadedImage> copy = new ArrayList<>(pool);
        Collections.shuffle(copy, rng);
        List<DemoSeedRequest.UploadedImage> picks = copy.subList(0, Math.min(n, copy.size()));
        // 第一张作为 cover：在调用方处理
        return picks;
    }

    private String full(HouseTemplate t) {
        return t.province + t.city + t.district + " · " + t.area + "㎡";
    }

    // ============== 私有：预约 / 合同 / 账单 / 聊天 ==============

    private int seedAppointments(List<House> houses, List<SysUser> tenants) {
        int n = 0;
        // (tenantIdx, houseIdx, status, daysOffset)
        Object[][] cfg = {
                {0, 0, AppointmentStatusEnum.WAIT_CONFIRM, 1},
                {0, 1, AppointmentStatusEnum.CONFIRMED, 2},
                {1, 2, AppointmentStatusEnum.COMPLETED, -3},
                {1, 4, AppointmentStatusEnum.WAIT_CONFIRM, 3},
                {2, 6, AppointmentStatusEnum.NO_SHOW, -1},
                {2, 8, AppointmentStatusEnum.CANCELLED, -5},
        };
        for (Object[] c : cfg) {
            SysUser tenant = tenants.get((int) c[0]);
            House house = houses.get((int) c[1]);
            AppointmentStatusEnum status = (AppointmentStatusEnum) c[2];
            int dayOff = (int) c[3];

            Appointment a = new Appointment();
            a.setAppointNo("DEMO-APT-" + IdUtil.fastSimpleUUID().substring(0, 8));
            a.setHouseId(house.getId());
            a.setUserId(tenant.getId());
            a.setLandlordId(house.getLandlordId());
            LocalDate date = LocalDate.now().plusDays(dayOff);
            a.setAppointDate(date);
            a.setAppointTime("14:00-15:00");
            a.setAppointStart(date.atTime(14, 0));
            a.setAppointEnd(date.atTime(15, 0));
            a.setTimeSlotCode("PM_14_18");
            a.setTimeSlotText("下午");
            a.setContactName(tenant.getRealName());
            a.setContactPhone(tenant.getMobile());
            a.setMessage("希望了解一下房屋采光和周边交通情况");
            a.setStatus(status);
            if (status == AppointmentStatusEnum.COMPLETED) {
                a.setCompleteTime(date.atTime(15, 30));
            } else if (status == AppointmentStatusEnum.CANCELLED) {
                a.setCancelReason("行程冲突，改约下次");
                a.setCancelBy((byte) 1);
            }
            appointmentMapper.insert(a);
            n++;
        }
        return n;
    }

    private List<Agreement> seedAgreements(List<House> houses, List<SysUser> tenants) {
        List<Agreement> result = new ArrayList<>();
        // 3 份合同：3 个租客 × 3 套不同房源（来自不同房东以演示多样性）
        int[][] cfg = {
                {0, 0}, // 王浩 → 张志远房源 0
                {1, 6}, // 陈佳琪 → 李美华房源 6
                {2, 1}, // 刘宇航 → 张志远房源 1
        };
        for (int[] c : cfg) {
            SysUser tenant = tenants.get(c[0]);
            House house = houses.get(c[1]);

            Agreement a = new Agreement();
            a.setContractNo("DEMO-CT-" + IdUtil.fastSimpleUUID().substring(0, 10).toUpperCase());
            a.setHouseId(house.getId());
            a.setTenantId(tenant.getId());
            a.setLandlordId(house.getLandlordId());
            LocalDate startDate = LocalDate.now().minusMonths(2);
            a.setStartDate(startDate);
            a.setEndDate(startDate.plusYears(1));
            a.setRentMoney(house.getRent());
            a.setDepositMoney(house.getDeposit());
            a.setPayMethod(house.getPayMethod());
            a.setPayDay(5);
            a.setContent("<p>房屋租赁合同（演示）：" + house.getTitle() + "</p>"
                    + "<p>租金 " + house.getRent() + " 元/月，押金 " + house.getDeposit() + " 元。</p>");
            a.setStatus(AgreementStatusEnum.EFFECTIVE);
            LocalDateTime signTime = startDate.atTime(10, 0);
            a.setLandlordSign("已签");
            a.setLandlordSignTime(signTime);
            a.setTenantSign("已签");
            a.setTenantSignTime(signTime.plusHours(2));
            a.setEffectiveTime(signTime.plusHours(3));
            agreementMapper.insert(a);
            result.add(a);
        }
        return result;
    }

    private int seedBills(List<Agreement> agreements) {
        int n = 0;
        DateTimeFormatter monthFmt = DateTimeFormatter.ofPattern("yyyy-MM");
        // 每份合同 3 期：第一期已支付，第二期已支付/逾期，第三期待支付
        BillStatusEnum[][] statusMatrix = {
                {BillStatusEnum.PAID, BillStatusEnum.PAID, BillStatusEnum.WAIT_PAY},
                {BillStatusEnum.PAID, BillStatusEnum.OVERDUE, BillStatusEnum.WAIT_PAY},
                {BillStatusEnum.PAID, BillStatusEnum.WAIT_PAY, BillStatusEnum.WAIT_PAY},
        };
        for (int i = 0; i < agreements.size(); i++) {
            Agreement ag = agreements.get(i);
            BillStatusEnum[] statuses = statusMatrix[i];
            for (int m = 0; m < 3; m++) {
                YearMonth month = YearMonth.from(ag.getStartDate()).plusMonths(m);
                BillStatusEnum status = statuses[m];
                RentBill b = new RentBill();
                b.setBillNo("DEMO-BL-" + IdUtil.fastSimpleUUID().substring(0, 10).toUpperCase());
                b.setAgreementId(ag.getId());
                b.setHouseId(ag.getHouseId());
                b.setTenantId(ag.getTenantId());
                b.setLandlordId(ag.getLandlordId());
                b.setBillMonth(month.format(monthFmt));
                b.setBillType((byte) 1); // 月租
                b.setRentAmount(ag.getRentMoney());
                b.setTotalAmount(ag.getRentMoney());
                b.setDueDate(month.atDay(ag.getPayDay() == null ? 5 : ag.getPayDay()));
                b.setStatus(status);
                if (status == BillStatusEnum.PAID) {
                    b.setPaidAmount(ag.getRentMoney());
                    b.setPayTime(b.getDueDate().minusDays(1).atTime(20, 30));
                } else if (status == BillStatusEnum.OVERDUE) {
                    b.setPaidAmount(BigDecimal.ZERO);
                } else {
                    b.setPaidAmount(BigDecimal.ZERO);
                }
                rentBillMapper.insert(b);
                n++;
            }
        }
        return n;
    }

    private int[] seedChats(List<House> houses, List<SysUser> tenants, List<SysUser> landlords) {
        int sessions = 0, msgs = 0;
        // session 1: 王浩 ↔ 张志远 (about house 0)
        sessions += createChatSession(tenants.get(0), landlords.get(0), houses.get(0),
                List.of(
                        new MsgPair(0, "你好，请问这套房子还能看吗？"),
                        new MsgPair(1, "可以的，明天下午有空的话过来看看？"),
                        new MsgPair(0, "好的，地铁过去方便吗？"),
                        new MsgPair(1, "走过去 5 分钟，离地铁口非常近"),
                        new MsgPair(0, "押金可以协商吗？"),
                        new MsgPair(1, "看你诚意，可以少 500"),
                        new MsgPair(0, "明天 14:00 到，麻烦了 🙏")
                ));
        msgs += 7;
        // session 2: 陈佳琪 ↔ 李美华 (about house 6)
        sessions += createChatSession(tenants.get(1), landlords.get(1), houses.get(6),
                List.of(
                        new MsgPair(0, "李姐你好，看了你的房源，挺心动的"),
                        new MsgPair(1, "欢迎欢迎，有什么想了解的？"),
                        new MsgPair(0, "厨房是开放式的吗？我经常做饭"),
                        new MsgPair(1, "封闭式厨房，油烟没问题"),
                        new MsgPair(0, "好的，那我周末过去看下")
                ));
        msgs += 5;
        return new int[]{sessions, msgs};
    }

    private record MsgPair(int senderIdx /* 0=tenant, 1=landlord */, String content) {}

    private int createChatSession(SysUser tenant, SysUser landlord, House house, List<MsgPair> msgs) {
        ChatSession s = new ChatSession();
        s.setTenantId(tenant.getId());
        s.setLandlordId(landlord.getId());
        s.setLastHouseId(house.getId());
        s.setStatus(1);
        s.setTenantUnreadCount(0);
        s.setLandlordUnreadCount(0);
        s.setVersion(0);
        s.setCreateTime(LocalDateTime.now().minusDays(2));
        s.setIsDeleted((byte) 0);
        chatSessionMapper.insert(s);

        LocalDateTime base = LocalDateTime.now().minusDays(2);
        ChatMessage last = null;
        for (int i = 0; i < msgs.size(); i++) {
            MsgPair p = msgs.get(i);
            ChatMessage m = new ChatMessage();
            m.setSessionId(s.getId());
            m.setFromUserId(p.senderIdx == 0 ? tenant.getId() : landlord.getId());
            m.setToUserId(p.senderIdx == 0 ? landlord.getId() : tenant.getId());
            m.setClientMsgId("DEMO-MSG-" + IdUtil.fastSimpleUUID().substring(0, 12));
            m.setContentType(1);
            m.setContent(p.content);
            m.setIsRead(1);
            m.setServerStatus(2);
            m.setIsRecalled(0);
            m.setCreateTime(base.plusMinutes(i * 5L));
            m.setIsDeleted((byte) 0);
            chatMessageMapper.insert(m);
            last = m;
        }
        if (last != null) {
            ChatSession upd = new ChatSession();
            upd.setId(s.getId());
            upd.setLastMsgId(last.getId());
            upd.setLastMsgContent(last.getContent());
            upd.setLastMsgType(1);
            upd.setLastMsgSenderId(last.getFromUserId());
            upd.setLastMsgTime(last.getCreateTime());
            chatSessionMapper.updateById(upd);
        }
        return 1;
    }

    // ============== 房源数据模板（10 套，绑定 landlordIdx=0 张志远 / 1 李美华） ==============

    private record HouseTemplate(
            String title, int landlordIdx,
            String province, String city, String cityAdcode,
            String district, String districtAdcode,
            String address,
            int rent, int deposit, String payMethod,
            byte rentType, byte houseType,
            double area,
            int roomNum, int hallNum, int toiletNum,
            int floor, int totalFloor,
            String orientation, String decoration,
            int buildYear,
            String[] facilities,
            String description,
            String checkInTime, int minLease
    ) {}

    private static final List<HouseTemplate> HOUSE_TEMPLATES = List.of(
            new HouseTemplate("海陵中心精装两居 · 鼓楼路", 0,
                    "江苏省", "泰州市", "321200", "海陵区", "321202",
                    "鼓楼南路 88 号 海陵壹号 12 栋",
                    2200, 4400, "y1f1", (byte) 1, (byte) 1,
                    78.5, 2, 1, 1, 8, 18,
                    "south", "fine",
                    2018, new String[]{"空调", "冰箱", "洗衣机", "热水器", "宽带", "电视"},
                    "海陵核心地段，下楼即坡子街美食街，步行 5 分钟到泰州站。精装两居室，户型方正南北通透，业主诚租。",
                    "随时入住", 6),
            new HouseTemplate("青年路地铁口 · 一居公寓", 0,
                    "江苏省", "泰州市", "321200", "海陵区", "321202",
                    "青年南路 188 号 青年公寓 3 栋",
                    1500, 3000, "y1f3", (byte) 1, (byte) 2,
                    45.0, 1, 1, 1, 12, 22,
                    "east", "fine",
                    2020, new String[]{"空调", "冰箱", "洗衣机", "热水器", "宽带"},
                    "近地铁青年路口，单身/小情侣首选。家电全新，拎包入住。",
                    "2026-05-15", 6),
            new HouseTemplate("春晖花园 · 三室两厅 高层", 0,
                    "江苏省", "泰州市", "321200", "海陵区", "321202",
                    "春晖路 666 号 春晖花园 9 栋",
                    3200, 6400, "y3f1", (byte) 1, (byte) 1,
                    115.0, 3, 2, 2, 21, 33,
                    "west_south", "superluxury",
                    2019, new String[]{"空调", "冰箱", "洗衣机", "热水器", "宽带", "电视", "燃气", "暖气"},
                    "春晖花园南向高层，俯瞰整个海陵新城。豪华装修，全套品牌家电，适合家庭长租。",
                    "随时入住", 12),
            new HouseTemplate("高港港城路 · 两居 江景房", 0,
                    "江苏省", "泰州市", "321200", "高港区", "321203",
                    "港城路 22 号 滨江雅苑 6 栋",
                    1800, 3600, "y1f1", (byte) 1, (byte) 1,
                    88.0, 2, 1, 1, 16, 26,
                    "south", "fine",
                    2017, new String[]{"空调", "冰箱", "洗衣机", "热水器", "宽带", "电视"},
                    "可远眺长江，环境清幽。临近长江外滩公园，跑步散步首选区域。",
                    "随时入住", 6),
            new HouseTemplate("拱墅莫干山路 · 老破小一居 改造款", 0,
                    "浙江省", "杭州市", "330100", "拱墅区", "330105",
                    "莫干山路 1234 号 红石公寓 2 栋",
                    3500, 3500, "y1f1", (byte) 2, (byte) 2,
                    38.0, 1, 1, 1, 5, 6,
                    "north_south", "fine",
                    2008, new String[]{"空调", "洗衣机", "热水器", "宽带"},
                    "近地铁 5 号线大运河站，整套精装翻新。预算紧的小伙伴福音，杭州拱墅核心区。",
                    "随时入住", 6),
            new HouseTemplate("西湖文一西路 · 合租大开间 限女生", 0,
                    "浙江省", "杭州市", "330100", "西湖区", "330106",
                    "文一西路 868 号 西溪诚园 4 栋",
                    2800, 2800, "y1f1", (byte) 2, (byte) 1,
                    25.0, 1, 0, 1, 9, 18,
                    "south", "fine",
                    2015, new String[]{"空调", "洗衣机", "热水器", "宽带", "电视"},
                    "全女合租，三个室友都是互联网行业工作。文一西路地铁口，适合阿里/网易上班族。",
                    "2026-06-01", 3),

            new HouseTemplate("姜堰罗塘路 · 大三居 业主自住装修", 1,
                    "江苏省", "泰州市", "321200", "姜堰区", "321204",
                    "罗塘路 99 号 翰林雅居 5 栋",
                    2600, 5200, "y3f1", (byte) 1, (byte) 1,
                    128.0, 3, 2, 2, 6, 11,
                    "south", "superluxury",
                    2016, new String[]{"空调", "冰箱", "洗衣机", "热水器", "宽带", "电视", "燃气", "暖气", "桌子", "床"},
                    "业主因工作调动外迁，原自住房整租。家具家电全留，可短期续约。",
                    "随时入住", 12),
            new HouseTemplate("兴化城东 · 实惠两居 年付优惠", 1,
                    "江苏省", "泰州市", "321200", "兴化市", "321281",
                    "金水东路 178 号 阳光佳苑 8 栋",
                    1100, 2200, "y1f3", (byte) 1, (byte) 1,
                    72.0, 2, 1, 1, 4, 7,
                    "east_south", "ordinary",
                    2010, new String[]{"空调", "冰箱", "洗衣机", "热水器", "宽带"},
                    "性价比之选，年付可再减 200/月。临近兴化市政府，配套成熟。",
                    "随时入住", 6),
            new HouseTemplate("靖江江平路 · 单间公寓", 1,
                    "江苏省", "泰州市", "321200", "靖江市", "321282",
                    "江平路 56 号 江畔公寓 1 栋",
                    900, 1800, "y1f1", (byte) 2, (byte) 2,
                    32.0, 1, 0, 1, 3, 8,
                    "west", "fine",
                    2019, new String[]{"空调", "洗衣机", "热水器", "宽带"},
                    "单身公寓，独立卫浴，适合刚毕业的小伙伴。靖江市中心步行可达。",
                    "随时入住", 3),
            new HouseTemplate("滨江江南大道 · 高层江景两居", 1,
                    "浙江省", "杭州市", "330100", "滨江区", "330108",
                    "江南大道 3777 号 阳光海岸 18 栋",
                    5800, 11600, "y1f1", (byte) 1, (byte) 1,
                    95.0, 2, 1, 1, 28, 33,
                    "north", "superluxury",
                    2021, new String[]{"空调", "冰箱", "洗衣机", "热水器", "宽带", "电视", "燃气", "桌子", "床"},
                    "钱江南岸高品质小区，28 楼正面江景。临近网易/华为/海康威视。月付可议。",
                    "2026-05-20", 12)
    );
}
