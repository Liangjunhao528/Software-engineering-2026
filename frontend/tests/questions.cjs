const { chromium } = require("playwright");
const assert = require("node:assert/strict");
const fs = require("node:fs");
(async () => {
  const browser = await chromium.launch({ channel: "chrome", headless: true });
  try {
    const page = await browser.newPage();
    await page.goto("http://127.0.0.1:5173/login");
    const result = await page.evaluate(async () => {
      const { mockRequest: request } = await import("/src/mocks/adapter.ts");
      const auth = await request({
        url: "/auth/login",
        method: "POST",
        data: { username: "demo", password: "Demo@123" },
      });
      localStorage.setItem("token", auth.token);
      localStorage.setItem("user", JSON.stringify(auth.user));
      const rawText =
        "王劲松：我负责检查登录、工作台和会议创建，2026年12月6日18点前整理结果。\n梁峻豪：我负责准备后端环境，2026年12月7日18点前提供说明。\n王劲松：行动项部分我也负责验证，2026年12月8日12点前完成。\n梁峻豪：还需要整理一份演示数据，包含一场会议、四段纪要和至少一条缺负责人的行动项，截止时间是2026年12月7日12点。目前这项由谁负责还没有确定，先记录为待补全。";
      const made = await request({
        url: "/meetings",
        method: "POST",
        data: {
          title: "追问回归测试",
          meetingDate: "2026-12-05",
          durationMin: 30,
          members: [{ name: "王劲松" }, { name: "梁峻豪" }],
          rawText,
        },
      });
      await request({ url: `/meetings/${made.id}/process`, method: "POST" });
      const db = JSON.parse(localStorage.getItem("meetingaction.mock.v1"));
      db.bundles.find((b) => b.meeting.id === made.id).startedAt =
        Date.now() - 9000;
      localStorage.setItem("meetingaction.mock.v1", JSON.stringify(db));
      await request({ url: `/meetings/${made.id}/progress` });
      const before = await request({ url: `/meetings/${made.id}/actions` });
      const qs = await request({ url: `/meetings/${made.id}/questions` });
      const q = qs.items.find((q) => q.field === "OWNER_MEMBER_ID");
      let blocked = false;
      try {
        await request({
          url: `/actions/${q.actionItemId}`,
          method: "PATCH",
          data: { action: "CONFIRM" },
        });
      } catch (e) {
        blocked = e.code === "ACTION_001";
      }
      return { id: made.id, before, qs, blocked };
    });
    assert.equal(result.before.items.length, 4);
    assert.equal(result.qs.items.length, 1);
    assert(result.blocked);
    assert.deepEqual(
      result.qs.items[0].options.map((x) => x.label),
      ["王劲松", "梁峻豪"],
    );
    await page.goto(`http://127.0.0.1:5173/meetings/${result.id}?tab=actions`);
    await page.getByRole("button", { name: "查看追问" }).click();
    await page.locator(".question-card .el-select__wrapper").click();
    await page.getByRole("option", { name: "王劲松", exact: true }).click();
    await page.getByRole("button", { name: "提交回答", exact: true }).click();
    await page.getByText("已回答：王劲松", { exact: true }).waitFor();
    const after = await page.evaluate(async (id) => {
      const { mockRequest: r } = await import("/src/mocks/adapter.ts");
      const data = await r({ url: `/meetings/${id}/actions` });
      const task = data.items.find((x) => x.task.includes("演示数据"));
      await r({
        url: `/actions/${task.id}`,
        method: "PATCH",
        data: { action: "CONFIRM" },
      });
      return task;
    }, result.id);
    assert.equal(after.ownerName, "王劲松");
    assert(after.confirmable);
    await page.reload();
    const persisted = await page.evaluate(() =>
      JSON.parse(localStorage.getItem("meetingaction.mock.v1")),
    );
    assert.equal(
      persisted.bundles.find((x) => x.meeting.id === result.id).questions[0]
        .status,
      "ANSWERED",
    );
    // Simulate an older saved meeting; migration must preserve existing completed tasks.
    await page.evaluate((id) => {
      const db = JSON.parse(localStorage.getItem("meetingaction.mock.v1"));
      const b = db.bundles.find((x) => x.meeting.id === id);
      b.ruleVersion = undefined;
      b.actions = [
        { ...b.actions[0], status: "DONE", task: "用户已完成的旧任务" },
      ];
      b.questions = [];
      localStorage.setItem("meetingaction.mock.v1", JSON.stringify(db));
    }, result.id);
    await page.reload();
    const migrated = await page.evaluate(async (id) => {
      const { mockRequest: r } = await import("/src/mocks/adapter.ts");
      await r({ url: `/meetings/${id}/questions` });
      await r({ url: `/meetings/${id}/questions` });
      return JSON.parse(
        localStorage.getItem("meetingaction.mock.v1"),
      ).bundles.find((x) => x.meeting.id === id);
    }, result.id);
    assert.equal(migrated.actions.length, 5);
    assert.equal(migrated.actions[0].task, "用户已完成的旧任务");
    assert.equal(migrated.questions.length, 1);
    fs.writeFileSync(
      "docs/evidence/questions-regression.json",
      JSON.stringify(
        {
          mode: "local rule mock",
          passed: [
            "两人会议提取四条行动项",
            "仅缺负责人的任务生成追问",
            "选项仅包含参会成员",
            "补全前拒绝确认",
            "界面回答追问后刷新负责人",
            "补全后可确认",
            "刷新保留回答",
            "旧会议兼容保留已完成任务",
            "重复读取不重复生成",
          ],
        },
        null,
        2,
      ),
    );
    console.log(
      "PASS: new-meeting questions, UI answer, confirmation, persistence and migration",
    );
  } finally {
    await browser.close();
  }
})().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
