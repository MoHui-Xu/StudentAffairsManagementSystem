USE student_affairs_management;

-- P01 首次全量刷新。观察一行汇总结果，并在 warning_record 中查看活动明细。
CALL sp_refresh_academic_warnings(NULL);
SELECT * FROM warning_record WHERE trigger_status='ACTIVE' ORDER BY enrollment_id,rule_id;

-- P02 同一时点重复刷新应幂等：不重复插入预警；仍命中的活动记录保持人工处理字段。
SELECT warning_id,enrollment_id,rule_id,trigger_status,handling_status,handled_by_user_id,handled_at
FROM warning_record ORDER BY warning_id;
CALL sp_refresh_academic_warnings(NULL);
SELECT warning_id,enrollment_id,rule_id,trigger_status,handling_status,handled_by_user_id,handled_at
FROM warning_record ORDER BY warning_id;

-- P03 指定学期刷新：只应改变指定学期关联选课的预警；其他学期记录应保持原样。
CALL sp_refresh_academic_warnings(1);

-- P04 预期失败：不存在的学期应返回 E_WARNING_TERM_NOT_FOUND。
CALL sp_refresh_academic_warnings(999999);

-- P05 可选的人工变更试验。规则定义变更和过程刷新必须使用同一 advisory lock。
-- 在没有另一刷新事务运行时，先单独执行 GET_LOCK；仅返回 1 后再启动事务修改规则。
-- 选一条演示规则，递增 rule_version 并调整有效期/阈值；COMMIT 后释放锁，再单独 CALL 过程。
-- 不要在持有锁时 CALL，因为过程也会取同名锁，行为取决于 MySQL 同会话锁重入语义。
-- SELECT GET_LOCK('sams_academic_warning_refresh',30);
-- START TRANSACTION;
-- UPDATE warning_rule SET threshold_value=threshold_value+1,rule_version=rule_version+1 WHERE rule_id=1;
-- COMMIT;
-- SELECT RELEASE_LOCK('sams_academic_warning_refresh');
-- CALL sp_refresh_academic_warnings(NULL);

-- P06 为检查重新触发/解除需由验收人员在专用演示规则和样例上改变命中条件，
-- 每次修改先获取锁、升版本、提交、释放；再刷新并核对原 warning_id 被复用、处理字段清空或状态转 RESOLVED。
