-- 单次准备。若编号已存在，不要重复执行；请换未使用的专用 offering_id/code 并同步更新 A/B/verify 文件。
USE student_affairs_management;
INSERT INTO course_offering
  (offering_id,offering_code,course_id,term_id,teacher_id,target_class_id,capacity,status,
   enroll_open_at,enroll_close_at,drop_deadline,created_by_user_id)
VALUES
  (990001,'TST-LAST-SEAT-01',5,1,4,NULL,1,'OPEN',
   DATE_SUB(CURRENT_TIMESTAMP,INTERVAL 1 DAY),DATE_ADD(CURRENT_TIMESTAMP,INTERVAL 1 DAY),
   DATE_ADD(CURRENT_TIMESTAMP,INTERVAL 2 DAY),1);
