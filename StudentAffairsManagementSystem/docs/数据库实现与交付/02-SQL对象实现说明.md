# SQL 对象实现说明

DDL 字段与约束以 `数据库正式设计/04-数据库详细表结构.md` 为准。以下说明对应 `sql/` 当前实现，方便从需求追到 SQL；触发器是数据完整性兜底，不替代身份认证和服务层授权。

## 对象清单

| 对象 | 文件 | 说明 |
|---|---|---|
| 16 张表、PK/FK/UK/CHECK | `01_database_schema.sql` | 身份、组织、课程、教学班、选课、成绩、考勤、预警 |
| 9 个补充索引 | `03_indexes.sql` | 学生组织、开课学期/教师/目标班、选课容量/学生、考勤课次/明细和预警 |
| 5 个视图 | `04_views.sql` | `v_student_profile`、`v_offering_detail`、`v_student_grade`、`v_course_statistics`、`v_attendance_statistics` |
| 触发器 | `05_triggers.sql` | 身份角色绑定、教学班历史、退课/成绩/考勤状态、预警规则版本及快照 |
| `sp_refresh_academic_warnings` | `06_procedures.sql` | 按所有学期或指定学期刷新成绩与旷课预警 |
| 13 组查询 | `07_business_queries.sql` | 报名名额、名单、成绩、排名、出勤、预警、退课历史等 |

当前脚本定义 17 个触发器，覆盖 16 类设计职责（角色变更额外设独立触发器）。触发器名字以脚本中 `CREATE TRIGGER` 定义为准。关键数据库错误标识包括 `E_IDENTITY_ROLE_BOUND`、`E_OFFERING_HISTORY_IMMUTABLE`、`E_DROP_HAS_GRADE`、`E_SESSION_ROSTER_INCOMPLETE`、`E_ATTENDANCE_DELETE_HISTORY`、`E_WARNING_RULE_VERSION_REQUIRED` 和 `E_WARNING_SNAPSHOT_SCOPE`。服务层应把 SQLSTATE `45000` 转换为项目统一错误响应。

## 关键行为

- `grade_record.final_score` 是 `VIRTUAL` 生成列，完整分数按 40% 平时 + 60% 考试计算；数据库只保证数值范围/发布字段完整性，谁有权录入、发布和查看由服务授权。
- 考勤课次在 DRAFT 状态建名单快照，未登记状态为 NULL；只有名单完整才允许完成。已完成/取消课次和其明细保留历史。触发器不能识别 HTTP 操作者，因此已完成考勤的管理员更正权必须由服务层校验。
- 退课保留 Enrollment 行；有成绩或已完成考勤历史时禁止退课。取消教学班应按事务协议先取消 DRAFT 课次、再处理活动选课，最后修改教学班状态。
- `warning_record` 每个 enrollment/rule 保留一条当前记录。规则快照与触发状态由刷新过程管理；人工处理人/处理时间由服务层维护。
- 查询脚本中的 `@term_id` 等是 Navicat 操作示例，不是应用 SQL 模板。教师范围查询需要先验证登录教师与授权范围。

脚本虽已按设计静态编写，仍须在目标 MySQL 版本实际创建并执行 `sql/tests/` 后，才能报告运行通过或确认执行计划。
