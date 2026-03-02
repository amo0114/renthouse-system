-- =====================================================
-- 租房系统业务逻辑修复 - 数据库升级脚本
-- 修复日期: 2026-02-24
-- 修复内容:
--   1. 为 rent_bill 表添加 biz_id 字段，支持维修账单唯一性
--   2. 调整唯一索引以支持同合同同月多笔维修费
-- =====================================================

-- 1. 添加 biz_id 字段到 rent_bill 表
ALTER TABLE rent_bill
ADD COLUMN biz_id BIGINT NULL COMMENT '业务关联ID（如报修工单ID）' AFTER remark;

-- 2. 删除旧的唯一索引（如果存在）
-- 注意：请根据实际索引名称调整
ALTER TABLE rent_bill DROP INDEX IF EXISTS uk_agreement_month_type;

-- 3. 创建新的唯一索引，包含 biz_id
-- 对于月租(bill_type=1)和押金(bill_type=2)，biz_id 为 NULL，按原逻辑唯一
-- 对于维修费(bill_type=4)，biz_id 为报修工单ID，保证每笔维修费唯一
CREATE UNIQUE INDEX uk_agreement_month_type_biz ON rent_bill (agreement_id, bill_month, bill_type, IFNULL(biz_id, 0));

-- 4. 数据一致性检查视图（可选）
-- 用于检查房源已租出但预约仍待处理的异常数据
CREATE OR REPLACE VIEW v_house_appointment_conflict AS
SELECT
    h.id AS house_id,
    h.title AS house_title,
    h.status AS house_status,
    a.id AS appointment_id,
    a.appoint_no,
    a.status AS appointment_status,
    a.user_id AS tenant_id,
    a.appoint_date
FROM house h
INNER JOIN appointment a ON h.id = a.house_id
WHERE h.status = 2  -- RENTED
  AND a.status IN (0, 1)  -- WAIT_CONFIRM, CONFIRMED
  AND h.is_deleted = 0
  AND a.is_deleted = 0;

-- 5. 数据一致性检查视图（可选）
-- 用于检查报修已完成但维修费账单缺失的情况
CREATE OR REPLACE VIEW v_repair_bill_missing AS
SELECT
    ro.id AS repair_order_id,
    ro.order_no,
                    ro.agreement_id,
    ro.cost,
    ro.cost_bearer,
    ro.complete_time,
    ro.landlord_id
FROM repair_order ro
LEFT JOIN rent_bill rb ON rb.biz_id = ro.id AND rb.bill_type = 4
WHERE ro.status = 2  -- COMPLETED
  AND ro.cost_bearer IN (2, 3)  -- 租客承担或共同承担
  AND ro.cost IS NOT NULL
  AND ro.cost > 0
  AND rb.id IS NULL;
