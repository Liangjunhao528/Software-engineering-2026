-- Demo seed. Passwords are BCrypt hashes generated with strength 10.
-- demo / Demo@123, admin / Admin@123. The third account is a non-login member fixture.
INSERT INTO sys_user (id, username, password_hash, display_name, role, status, created_at) VALUES
    (1, 'demo', '$2a$10$GfUfqyi1CXoy9wmNb/v3buaNWD5KuEV8VoPl4pIyFJqo9oerZ3gMq', '梁峻豪', 'USER', 'ACTIVE', '2026-11-01 09:00:00.000'),
    (2, 'admin', '$2a$10$Rdgya43NnwZ0t91Aurae4.lkBpENo2iDX.Pi2GzcdNTe8DnA0AmGq', '系统管理员', 'ADMIN', 'ACTIVE', '2026-11-01 09:00:00.000'),
    (3, 'wangjinsong', '$2a$10$M7tNq4Co5mepfYrEY/2Vh.xH.pTUoCk5sXk7aRe0rSavbfUU8JGZ6', '王劲松', 'USER', 'ACTIVE', '2026-11-01 09:00:00.000');

INSERT INTO meeting (id, title, meeting_time, duration_min, status, raw_text, created_by, created_at, updated_at) VALUES
    (101, '11月项目周会', '2026-11-20', 48, 'READY',
     '梁峻豪：今天主要过三件事：接口契约、数据库索引、答辩材料。\n王劲松：前端登录和工作台已经能跑，等接口字段冻结。\n陈晨：行动项的截止时间最好默认下周一，别都堆在周五。\n梁峻豪：接口这块，周四中午前把 OpenAPI 冻结，前端先用 mock 跑。\n王劲松：行动项缺负责人的时候，别让确认，直接弹一个问题。\n陈晨：导出的纪要要能直接贴进周报，Markdown 就行。\n梁峻豪：答辩 PPT 初稿谁来出？下周再定。',
     1, '2026-11-20 09:00:00.000', '2026-11-20 09:02:00.000'),
    (102, '12月冲刺启动会', '2026-12-03', 30, 'DRAFT',
     '梁峻豪：今天确认 12 月冲刺目标：冻结接口、补齐测试、准备答辩材料。',
     1, '2026-12-03 09:00:00.000', '2026-12-03 09:00:00.000');

INSERT INTO meeting_member (id, meeting_id, name, alias, user_id) VALUES
    (11, 101, '梁峻豪', '小梁', 1),
    (12, 101, '王劲松', '小王', 3),
    (13, 101, '陈晨', '小陈', NULL);

INSERT INTO transcript_segment (id, meeting_id, ref_code, speaker, content, start_ms, seq) VALUES
    (100, 101, 'P1', '梁峻豪', '今天主要过三件事：接口契约、数据库索引、答辩材料。', 0, 1),
    (101, 101, 'P5', '王劲松', '前端登录和工作台已经能跑，等接口字段冻结。', 18000, 2),
    (102, 101, 'P2', '陈晨', '行动项的截止时间最好默认下周一，别都堆在周五。', 36000, 3),
    (103, 101, 'P3', '梁峻豪', '接口这块，周四中午前把 OpenAPI 冻结，前端先用 mock 跑。', 54000, 4),
    (104, 101, 'P4', '王劲松', '行动项缺负责人的时候，别让确认，直接弹一个问题。', 72000, 5),
    (105, 101, 'P6', '陈晨', '导出的纪要要能直接贴进周报，Markdown 就行。', 96000, 6),
    (106, 101, 'P7', '梁峻豪', '答辩 PPT 初稿谁来出？下周再定。', 120000, 7);

INSERT INTO minutes_section (id, meeting_id, type, title, seq) VALUES
    (201, 101, 'TOPIC', '议题', 1),
    (202, 101, 'CONCLUSION', '结论', 2),
    (203, 101, 'DISPUTE', '争议', 3),
    (204, 101, 'PENDING', '待确认', 4);

INSERT INTO minutes_item (id, section_id, seq, content, refs_json, confidence) VALUES
    (1001, 201, 1, '接口契约冻结', '["P1"]', 0.96),
    (1002, 201, 2, '数据库索引设计', '["P1"]', 0.92),
    (1003, 201, 3, '答辩材料准备', '["P1"]', 0.90),
    (1004, 202, 1, '12月3日10:30前冻结 OpenAPI v0.1，前端在冻结前先用 Mock 并行开发。', '["P3"]', 0.94),
    (1005, 202, 2, '首期导出采用 Markdown，导出的纪要可直接贴进周报。', '["P6"]', 0.90),
    (1006, 202, 3, '行动项缺负责人时不允许确认，先生成追问补全。', '["P4"]', 0.93),
    (1007, 203, 1, '行动项截止时间是否统一默认下周一，会上提出但未拍板。', '["P2"]', 0.72),
    (1008, 204, 1, '答辩 PPT 初稿由谁负责，会上未确定，留待下周。', '["P7"]', 0.88);

INSERT INTO action_item (id, meeting_id, task, owner_member_id, owner_name, owner_user_id, deadline, status, source_ref, created_at, updated_at, confirmed_at) VALUES
    (501, 101, '冻结 OpenAPI 契约并补齐示例', 11, '梁峻豪', 1, '2026-12-04', 'PENDING', 'P3', '2026-11-20 09:02:00.000', '2026-11-20 09:02:00.000', NULL),
    (502, 101, '补齐数据库索引设计', NULL, NULL, NULL, '2026-12-03', 'PENDING', 'P1', '2026-11-20 09:02:00.000', '2026-11-20 09:02:00.000', NULL),
    (503, 101, '完成行动项批量确认与追问抽屉', 12, '王劲松', 3, '2026-12-05', 'CONFIRMED', 'P4', '2026-11-20 09:02:00.000', '2026-11-20 09:05:00.000', '2026-11-20 09:05:00.000'),
    (504, 101, '出答辩 PPT 初稿', NULL, NULL, NULL, NULL, 'DONE', 'P7', '2026-11-20 09:02:00.000', '2026-11-22 18:00:00.000', '2026-11-21 10:00:00.000');

INSERT INTO clarify_question (id, meeting_id, action_item_id, field, prompt, options_json, status, answer, applied_to, created_at, answered_at) VALUES
    (301, 101, 502, 'OWNER_MEMBER_ID', '「补齐数据库索引设计」由谁负责？', '[{"value":"11","label":"梁峻豪"},{"value":"12","label":"王劲松"},{"value":"13","label":"陈晨"}]', 'OPEN', NULL, NULL, '2026-12-03 10:05:00.000', NULL),
    (302, 101, 504, 'OWNER_MEMBER_ID', '「出答辩 PPT 初稿」由谁负责？', '[{"value":"11","label":"梁峻豪"},{"value":"12","label":"王劲松"},{"value":"13","label":"陈晨"}]', 'OPEN', NULL, NULL, '2026-12-03 10:05:00.000', NULL),
    (303, 101, 504, 'DEADLINE', '「出答辩 PPT 初稿」的截止时间？', '[]', 'OPEN', NULL, NULL, '2026-12-03 10:05:00.000', NULL);

INSERT INTO agent_run (id, meeting_id, status, stage, model, input_tokens, output_tokens, error_code, started_at, finished_at, latency_ms) VALUES
    (9000, 101, 'FAILED', 'ACTIONS', 'mock', 0, 0, 'AGENT_001', '2026-11-20 09:01:30.000', '2026-11-20 09:01:45.000', 15000),
    (9001, 101, 'SUCCESS', 'DONE', 'mock', 1200, 640, NULL, '2026-11-20 09:02:00.000', '2026-11-20 09:02:18.320', 18320);

ALTER TABLE sys_user AUTO_INCREMENT = 10;
ALTER TABLE meeting AUTO_INCREMENT = 1000;
ALTER TABLE meeting_member AUTO_INCREMENT = 100;
ALTER TABLE transcript_segment AUTO_INCREMENT = 1000;
ALTER TABLE minutes_section AUTO_INCREMENT = 1000;
ALTER TABLE minutes_item AUTO_INCREMENT = 2000;
ALTER TABLE action_item AUTO_INCREMENT = 1000;
ALTER TABLE clarify_question AUTO_INCREMENT = 1000;
ALTER TABLE notification AUTO_INCREMENT = 1000;
ALTER TABLE agent_run AUTO_INCREMENT = 10000;
