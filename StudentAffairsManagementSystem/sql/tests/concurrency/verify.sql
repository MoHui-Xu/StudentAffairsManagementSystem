USE student_affairs_management;
SELECT o.offering_id,o.capacity,
       SUM(e.status='ACTIVE') AS active_enrollments,
       GROUP_CONCAT(CONCAT(e.student_id,':',e.status) ORDER BY e.student_id) AS roster
FROM enrollment e JOIN course_offering o ON o.offering_id=e.offering_id
WHERE o.offering_id=990001 GROUP BY o.offering_id,o.capacity;
