-- Session B: 在 Session A 已插入但尚未提交时执行。应在 FOR UPDATE 处等待。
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
