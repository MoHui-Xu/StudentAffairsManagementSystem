# 最后一个选课名额并发验收

在已完成初始化的同一个验收库中，使用两个独立 Navicat 查询窗口/连接，按顺序执行。本实验用容量为 1 的专用教学班，不重置或清理数据库。若任一步骤失败，记录现场，不要继续把失败后的结果当作并发验收。

## 准备（一次）

先在任一窗口执行。`990001` 是专用编号，若已存在说明该库已做过实验；可选择新的未占用 ID/代码并同步修改后续脚本。

```sql
USE student_affairs_management;
INSERT INTO course_offering
  (offering_id,offering_code,course_id,term_id,teacher_id,target_class_id,capacity,status,
   enroll_open_at,enroll_close_at,drop_deadline,created_by_user_id)
VALUES
  (990001,'TST-LAST-SEAT-01',5,1,4,NULL,1,'OPEN',
   DATE_SUB(CURRENT_TIMESTAMP,INTERVAL 1 DAY),DATE_ADD(CURRENT_TIMESTAMP,INTERVAL 1 DAY),
   DATE_ADD(CURRENT_TIMESTAMP,INTERVAL 2 DAY),1);
```

## 会话 A

逐条执行至 `-- 暂停点`，保持事务未提交：

```sql
USE student_affairs_management;
START TRANSACTION;
SELECT offering_id,capacity,status FROM course_offering WHERE offering_id=990001 FOR UPDATE;
INSERT INTO enrollment(student_id,offering_id,status)
SELECT 7,990001,'ACTIVE'
FROM course_offering o
WHERE o.offering_id=990001 AND o.status='OPEN'
  AND CURRENT_TIMESTAMP BETWEEN o.enroll_open_at AND o.enroll_close_at
  AND (SELECT COUNT(*) FROM enrollment e WHERE e.offering_id=o.offering_id AND e.status='ACTIVE')<o.capacity;
SELECT ROW_COUNT() AS rows_inserted_by_a;
-- 暂停点：保持该窗口事务打开，切换到会话 B。
```

此时 `rows_inserted_by_a` 应为 1。会话 A 尚未提交，因此会话 B 的 `FOR UPDATE` 会等待。

## 会话 B

在 A 暂停时执行以下语句；B 应在锁定行处等待：

```sql
USE student_affairs_management;
START TRANSACTION;
SELECT offering_id,capacity,status FROM course_offering WHERE offering_id=990001 FOR UPDATE;
INSERT INTO enrollment(student_id,offering_id,status)
SELECT 8,990001,'ACTIVE'
FROM course_offering o
WHERE o.offering_id=990001 AND o.status='OPEN'
  AND CURRENT_TIMESTAMP BETWEEN o.enroll_open_at AND o.enroll_close_at
  AND (SELECT COUNT(*) FROM enrollment e WHERE e.offering_id=o.offering_id AND e.status='ACTIVE')<o.capacity;
SELECT ROW_COUNT() AS rows_inserted_by_b;
COMMIT;
```

在 B 等待期间回到会话 A 执行 `COMMIT;`。B 随后继续，重新按当前已提交状态判断容量，`rows_inserted_by_b` 应为 0；`INSERT ... SELECT` 没有符合行时是零行插入，不是 SQL 错误。

## 验证

任一窗口执行：

```sql
SELECT o.offering_id,o.capacity,
       SUM(e.status='ACTIVE') AS active_enrollments,
       GROUP_CONCAT(CONCAT(e.student_id,':',e.status) ORDER BY e.student_id) AS roster
FROM enrollment e JOIN course_offering o USING(offering_id)
WHERE o.offering_id=990001 GROUP BY o.offering_id,o.capacity;
```

最终活动选课数必须为 1。该实验演示“锁定教学班 + 事务内重查容量 + 插入”的数据库并发保护思路；应用服务仍应统一实现相同事务协议，不能先在事务外判断余量。
