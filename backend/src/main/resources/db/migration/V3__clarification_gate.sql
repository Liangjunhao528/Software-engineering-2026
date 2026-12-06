-- 会议级追问（例如“结论没有对应行动项”）不绑定具体行动项。
ALTER TABLE clarify_question MODIFY action_item_id BIGINT NULL;
