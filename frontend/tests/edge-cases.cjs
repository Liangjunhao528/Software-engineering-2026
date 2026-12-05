// Browser acceptance against the explicitly labelled local mock. Not real backend integration.
const { chromium } = require("playwright");
const fs = require("node:fs");
const assert = require("node:assert/strict");
(async () => {
  const browser = await chromium.launch({
    ...(process.env.BROWSER_EXECUTABLE
      ? { executablePath: process.env.BROWSER_EXECUTABLE }
      : { channel: "chrome" }),
    headless: true,
  });
  const page = await browser.newPage({
    viewport: { width: 1366, height: 768 },
  });
  const results = [],
    errors = [];
  page.on("pageerror", (e) => errors.push(e.message));
  const pass = (name) => {
    results.push(name);
    console.log("PASS", name);
  };
  const navigate = async () => {
    await page.goto("http://127.0.0.1:5173/meetings/101?tab=actions");
    await page
      .getByRole("row")
      .filter({ hasText: "冻结 OpenAPI 契约并补齐示例" })
      .waitFor();
  };
  try {
    await page.goto("http://127.0.0.1:5173/login");
    await page.getByRole("button", { name: "登录工作空间" }).click();
    await page.waitForURL("http://127.0.0.1:5173/");
    await navigate();
    const row = (id) => page.getByRole("row").filter({ hasText: `#${id}` });
    await row(502).getByRole("button", { name: "编辑", exact: true }).click();
    const dialog = page.getByRole("dialog");
    await dialog.locator("textarea").fill("补齐数据库索引设计与验证");
    await dialog.locator(".el-select__wrapper").click();
    await page.getByRole("option", { name: "王劲松", exact: true }).click();
    await dialog.getByRole("button", { name: "保存修改" }).click();
    await dialog.waitFor({ state: "hidden" });
    await page.waitForFunction(
      () =>
        JSON.parse(
          localStorage.getItem("meetingaction.mock.v1"),
        ).bundles[0].actions.find((a) => a.id === 502).ownerMemberId === 12,
    );
    await page.waitForTimeout(400);
    assert.equal(
      await row(502)
        .getByRole("button", { name: "确认", exact: true })
        .isDisabled(),
      false,
    );
    pass("编辑行动项：负责人按数字 ID 提交并刷新");
    await page.evaluate(() => {
      const db = JSON.parse(localStorage.getItem("meetingaction.mock.v1"));
      db.bundles[0].actions.find((a) => a.id === 501).status = "CONFIRMED";
      localStorage.setItem("meetingaction.mock.v1", JSON.stringify(db));
    });
    await row(501).getByRole("button", { name: "确认", exact: true }).click();
    await page
      .getByText("状态已变化，请刷新后重试", { exact: false })
      .waitFor();
    await row(501).getByRole("button", { name: "开始", exact: true }).waitFor();
    pass("并发重复确认：ACTION_003 提示并刷新");
    await row(501).getByRole("button", { name: "开始", exact: true }).click();
    await row(501).getByRole("button", { name: "完成", exact: true }).waitFor();
    await row(501).getByRole("button", { name: "完成", exact: true }).click();
    await row(501).getByText("已完成", { exact: true }).waitFor();
    assert.equal(await row(501).getByRole("button").count(), 0);
    pass("开始→完成及终态只读");
    await row(502).locator(".el-checkbox").click();
    await page.evaluate(() => {
      const db = JSON.parse(localStorage.getItem("meetingaction.mock.v1"));
      db.bundles[0].actions.find((a) => a.id === 502).status = "CONFIRMED";
      localStorage.setItem("meetingaction.mock.v1", JSON.stringify(db));
    });
    await page
      .getByRole("button", { name: "批量确认（1）", exact: true })
      .click();
    await page
      .getByText("#502：状态已变化，请刷新后重试", { exact: true })
      .waitFor();
    pass("批量确认部分失败逐条显示");
    await page.getByRole("button", { name: "查看追问", exact: true }).click();
    const card = page
      .locator(".question-card")
      .filter({ hasText: "「出答辩 PPT 初稿」由谁负责？" });
    await card.getByRole("button", { name: "跳过", exact: true }).click();
    await page.getByRole("button", { name: "确定跳过", exact: true }).click();
    await card.getByText("已跳过", { exact: true }).waitFor();
    assert.equal(await card.getByRole("button").count(), 0);
    await page.keyboard.press("Escape");
    pass("追问跳过二次确认与只读");
    await row(503).getByRole("button", { name: "取消", exact: true }).click();
    await page.getByRole("button", { name: "确认取消", exact: true }).click();
    await row(503).getByText("已取消", { exact: true }).waitFor();
    pass("取消行动项与终态只读");
    await page.evaluate(() => {
      const db = JSON.parse(localStorage.getItem("meetingaction.mock.v1"));
      const base = db.bundles[0];
      for (let i = 0; i < 22; i++) {
        const b = structuredClone(base);
        b.meeting.id = 200 + i;
        b.meeting.title = `分页验收 ${i}`;
        b.meeting.status = i % 2 ? "DRAFT" : "READY";
        db.bundles.push(b);
      }
      localStorage.setItem("meetingaction.mock.v1", JSON.stringify(db));
    });
    await page.goto("http://127.0.0.1:5173/meetings");
    await page
      .getByRole("button", { name: "分页验收 21", exact: true })
      .waitFor();
    await page.locator(".btn-next").click();
    await page
      .getByRole("button", { name: "11月项目周会", exact: true })
      .waitFor();
    await page.locator(".toolbar .el-select__wrapper").click();
    await page.getByRole("option", { name: "待整理", exact: true }).click();
    await page.waitForTimeout(500);
    assert.equal(
      await page
        .getByRole("button", { name: "11月项目周会", exact: true })
        .count(),
      0,
    );
    await page.getByPlaceholder("搜索会议标题").fill("分页验收 1");
    await page.getByRole("button", { name: "搜索", exact: true }).click();
    await page
      .getByRole("button", { name: "分页验收 19", exact: true })
      .waitFor();
    pass("分页、状态筛选与契约内标题搜索");
    await page.evaluate(() => {
      const db = JSON.parse(localStorage.getItem("meetingaction.mock.v1"));
      db.bundles[0].meeting.status = "PROCESSING";
      db.bundles[0].startedAt = Date.now() + 60000;
      localStorage.setItem("meetingaction.mock.v1", JSON.stringify(db));
    });
    await page.goto("http://127.0.0.1:5173/meetings/101");
    await page.getByText("正在整理会议，请稍候……", { exact: false }).waitFor();
    await page.evaluate(() => {
      const db = JSON.parse(localStorage.getItem("meetingaction.mock.v1"));
      db.bundles[0].meeting.status = "FAILED";
      localStorage.setItem("meetingaction.mock.v1", JSON.stringify(db));
    });
    await page
      .getByText("整理失败，请联系后端负责人排查后重试。", { exact: true })
      .waitFor({ timeout: 6000 });
    assert.equal(
      await page.getByRole("button", { name: "导出 Markdown" }).isDisabled(),
      true,
    );
    pass("整理 FAILED 停止轮询并禁用导出");
    await page.evaluate(() => {
      const db = JSON.parse(localStorage.getItem("meetingaction.mock.v1"));
      db.bundles[0].meeting.status = "PROCESSING";
      db.bundles[0].startedAt = Date.now() + 60000;
      localStorage.setItem("meetingaction.mock.v1", JSON.stringify(db));
    });
    await page.reload();
    await page.getByText("正在整理会议，请稍候……", { exact: false }).waitFor();
    await page.evaluate(() => {
      const db = JSON.parse(localStorage.getItem("meetingaction.mock.v1"));
      db.bundles = db.bundles.filter((b) => b.meeting.id !== 101);
      localStorage.setItem("meetingaction.mock.v1", JSON.stringify(db));
    });
    await page
      .getByText("进度查询连续失败 3 次，请检查连接后重试", { exact: true })
      .waitFor({ timeout: 10000 });
    await page
      .getByRole("button", { name: "重试进度查询", exact: true })
      .waitFor();
    pass("连续 3 次查询失败停止并提供重试");
    await page.evaluate(() => localStorage.setItem("token", "mock:demo:1"));
    await page.goto("http://127.0.0.1:5173/meetings");
    await page.getByRole("heading", { name: "登录你的账号" }).waitFor();
    assert.equal(
      await page.evaluate(() => localStorage.getItem("token")),
      null,
    );
    assert.equal(await page.evaluate(() => localStorage.getItem("user")), null);
    pass("401 过期清凭证并跳登录");
    assert.deepEqual(errors, []);
  } catch (e) {
    console.error(e);
    process.exitCode = 1;
    results.push("FAILED: " + String(e));
  } finally {
    fs.writeFileSync(
      require("node:path").resolve(
        __dirname,
        "../docs/evidence/edge-results.json",
      ),
      JSON.stringify(
        {
          mode: "mock edge cases; synthetic concurrent changes",
          results,
          errors,
        },
        null,
        2,
      ),
    );
    await browser.close();
  }
})();
