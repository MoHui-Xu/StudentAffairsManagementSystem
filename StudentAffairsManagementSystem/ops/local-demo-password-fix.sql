-- Optional local-demo repair for the frozen seed data.
-- The seed file's documented BCrypt hash does not match plaintext "password".
-- This file changes only the 12 fictional demo accounts and does not modify DDL,
-- views, triggers or stored procedures.
USE student_affairs_management;
SET time_zone = '+08:00';

START TRANSACTION;
UPDATE sys_user
   SET password_hash = '$2a$10$/J7dcPD16s7PNogg.V4tz.fVyAMmArxByONJWzX2Ycyc.84nyw1gW',
       updated_at = CURRENT_TIMESTAMP
 WHERE username IN (
   'demo_admin',
   'demo_teacher_01','demo_teacher_02','demo_teacher_03','demo_teacher_04',
   'demo_student_01','demo_student_02','demo_student_03','demo_student_04',
   'demo_student_05','demo_student_06','demo_student_07'
 );
COMMIT;

SELECT username, status
  FROM sys_user
 WHERE username LIKE 'demo\_%' ESCAPE '\\'
 ORDER BY user_id;
