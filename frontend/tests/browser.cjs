// Browser acceptance against the explicitly labelled local mock. Not real backend integration.
const { chromium } = require("playwright");
const fs = require("node:fs");
const assert = require("node:assert/strict");
const out = require("node:path").resolve(__dirname, "../docs/evidence");
fs.mkdirSync(out, { recursive: true });
(async () => {
  const browser = await chromium.launch({
    ...(process.env.BROWSER_EXECUTABLE
      ? { executablePath: process.env.BROWSER_EXECUTABLE }
      : { channel: "chrome" }),
    headless: true,
  });
  const context = await browser.newContext({
    viewport: { width: 1366, height: 768 },
    acceptDownloads: true,
  });
  const page = await context.newPage();
  const errors = [];
  const badRequests = [];
  const results = [];
  page.on("pageerror", (e) => errors.push(e.message));
  page.on("console", (m) => {
    if (m.type() === "error") errors.push(m.text());
  });
  page.on("response", (r) => {
    if (r.status() >= 400) badRequests.push(`${r.status()} ${r.url()}`);
  });
  const shot = async (name) => {
    await page.waitForFunction(
      () =>
        !Array.from(
          document.querySelectorAll(".el-loading-mask,.el-message"),
        ).some(
          (el) =>
            getComputedStyle(el).display !== "none" &&
            getComputedStyle(el).visibility !== "hidden" &&
            el.getBoundingClientRect().height > 0,
        ),
    );
    await page.waitForTimeout(350);
    await page.screenshot({ path: `${out}/${name}.png`, fullPage: true });
  };
  const step = (name) => {
    results.push(name);
    console.log("PASS", name);
  };
  try {
    await page.goto("http://127.0.0.1:5173/login");
    await page.getByRole("heading", { name: "登录你的账号" }).waitFor();
    await shot("01-login");
    await page.getByPlaceholder("请输入密码").fill("wrong");
    await page.getByRole("button", { name: "登录工作空间" }).click();
    await page.getByText("用户名或密码错误", { exact: false }).waitFor();
    step("错误密码提示");
    await page.getByPlaceholder("请输入密码").fill("Demo@123");
    await page.getByRole("button", { name: "登录工作空间" }).click();
    await page.getByRole("heading", { name: "工作台", exact: true }).waitFor();
    await page.getByText("累计会议", { exact: true }).waitFor();
    await shot("02-dashboard");
    step("登录成功与工作台");
    await page.reload();
    await page.getByRole("heading", { name: "工作台", exact: true }).waitFor();
    step("刷新保持登录");
    await page.goto("http://127.0.0.1:5173/meetings");
    await page
      .getByRole("button", { name: "11月项目周会", exact: true })
      .waitFor();
    await shot("03-meetings");
    await page.getByPlaceholder("搜索会议标题").fill("不存在的会议");
    await page.getByRole("button", { name: "搜索", exact: true }).click();
    await page
      .getByText("暂无符合条件的会议", { exact: true })
      .first()
      .waitFor();
    await page.getByPlaceholder("搜索会议标题").fill("项目");
    await page.getByRole("button", { name: "搜索", exact: true }).click();
    await page
      .getByRole("button", { name: "11月项目周会", exact: true })
      .waitFor();
    step("列表与关键字过滤和空态");
    await page.goto("http://127.0.0.1:5173/meetings/new");
    await page.getByRole("button", { name: "创建会议", exact: true }).click();
    await page.getByText("请输入会议标题", { exact: true }).waitFor();
    step("新建表单必填校验");
    await page
      .getByPlaceholder("例如：产品迭代周会")
      .fill("前端浏览器验收会议");
    await page
      .getByPlaceholder("粘贴会议文字记录，建议按“姓名：发言内容”分行。")
      .fill(
        "王劲松：今天核对会议创建、纪要引用、追问与行动项确认功能。\n梁峻豪：接口字段以契约为准，端口保持原有设置。",
      );
    await page.getByRole("button", { name: "＋ 添加成员" }).click();
    await page.getByPlaceholder("姓名", { exact: true }).fill("王劲松");
    await shot("04-create");
    await page.getByRole("button", { name: "创建会议", exact: true }).click();
    await page.getByRole("button", { name: "开始整理", exact: true }).waitFor();
    step("新建成功跳详情");
    await page.getByRole("button", { name: "开始整理", exact: true }).click();
    await page.getByText("正在整理会议，请稍候……", { exact: false }).waitFor();
    await shot("05-progress");
    await page.reload();
    await page.getByText("已就绪", { exact: true }).waitFor({ timeout: 20000 });
    step("整理进度及刷新恢复轮询");
    await page.goto("http://127.0.0.1:5173/meetings/101?tab=minutes");
    await page.getByRole("heading", { name: "议题", exact: false }).waitFor();
    await page
      .getByRole("button", { name: "定位原文 P3", exact: true })
      .first()
      .click();
    await page.locator("#transcript-P3.selected").waitFor();
    await shot("06-minutes");
    step("四段纪要和引用高亮");
    await page.getByRole("tab", { name: "行动项与追问" }).click();
    await page
      .getByText("冻结 OpenAPI 契约并补齐示例", { exact: true })
      .first()
      .waitFor();
    const r501 = page
        .getByRole("row")
        .filter({ hasText: "冻结 OpenAPI 契约并补齐示例" }),
      r502 = page.getByRole("row").filter({ hasText: "补齐数据库索引设计" });
    assert.equal(
      await r502
        .getByRole("button", { name: "确认", exact: true })
        .isDisabled(),
      true,
    );
    await shot("07-actions");
    step("502 缺负责人禁止确认");
    await r501.getByRole("button", { name: "确认", exact: true }).click();
    await r501.getByRole("button", { name: "开始", exact: true }).waitFor();
    step("501 确认成功");
    await page.getByRole("button", { name: "查看追问", exact: true }).click();
    const question = page
      .locator(".question-card")
      .filter({ hasText: "「补齐数据库索引设计」由谁负责？" });
    await question.locator(".el-select__wrapper").click();
    await page.getByRole("option", { name: "王劲松", exact: true }).click();
    await question.getByRole("button", { name: "提交回答" }).click();
    await question.getByText("已回答", { exact: true }).waitFor();
    await shot("08-questions");
    await page.keyboard.press("Escape");
    await page.waitForTimeout(250);
    assert.equal(
      await r502
        .getByRole("button", { name: "确认", exact: true })
        .isDisabled(),
      false,
    );
    step("追问补负责人后可确认");
    const downloadPromise = page.waitForEvent("download");
    await page.getByRole("button", { name: "导出 Markdown" }).click();
    const download = await downloadPromise;
    assert(download.suggestedFilename().endsWith(".md"));
    await download.saveAs(`${out}/export-check.md`);
    assert(
      fs.readFileSync(`${out}/export-check.md`, "utf8").includes("行动项"),
    );
    step("Markdown 文件下载且内容非空");
    await page.goto("http://127.0.0.1:5173/admin");
    await page.getByText("403 · 无管理员权限", { exact: true }).waitFor();
    await shot("09-forbidden");
    step("普通用户管理页权限");
    await page.getByRole("button", { name: "退出登录" }).click();
    await page.getByRole("heading", { name: "登录你的账号" }).waitFor();
    assert.equal(
      await page.evaluate(() => localStorage.getItem("token")),
      null,
    );
    step("退出清 token");
    await page.getByPlaceholder("请输入用户名").fill("admin");
    await page.getByPlaceholder("请输入密码").fill("Admin@123");
    await page.getByRole("button", { name: "登录工作空间" }).click();
    await page.waitForURL("http://127.0.0.1:5173/");
    await page.goto("http://127.0.0.1:5173/admin");
    await page.getByRole("heading", { name: "最近 7 日" }).waitFor();
    await shot("10-admin");
    step("管理员统计页面");
    await page.setViewportSize({ width: 390, height: 844 });
    for (const [name, url] of [
      ["dashboard", "/"],
      ["list", "/meetings"],
      ["create", "/meetings/new"],
      ["detail", "/meetings/101"],
      ["minutes", "/meetings/101?tab=minutes"],
      ["actions", "/meetings/101?tab=actions"],
      ["admin", "/admin"],
    ]) {
      await page.goto("http://127.0.0.1:5173" + url);
      await page.waitForTimeout(500);
      const width = await page.evaluate(() => ({
        scroll: document.documentElement.scrollWidth,
        width: innerWidth,
      }));
      assert(
        width.scroll <= width.width,
        `${name} overflows ${JSON.stringify(width)}`,
      );
      await shot(`mobile-${name}`);
    }
    step("7 个登录后界面在 390×844 无整页横向溢出");
    await page.getByRole("button", { name: "退出登录" }).click();
    await page.getByRole("heading", { name: "登录你的账号" }).waitFor();
    assert(
      await page.evaluate(
        () => document.documentElement.scrollWidth <= innerWidth,
      ),
    );
    await shot("mobile-login");
    step("手机登录页无横向溢出");
    assert.deepEqual(errors, []);
    assert.deepEqual(badRequests, []);
    step("Console 无红错，页面资源无 4xx/5xx");
    fs.writeFileSync(
      `${out}/browser-results.json`,
      JSON.stringify(
        {
          mode: "local mock, not backend integration",
          viewport: "1366x768 + 390x844",
          results,
          errors,
          badRequests,
        },
        null,
        2,
      ),
    );
  } catch (e) {
    await shot("failure");
    fs.writeFileSync(
      `${out}/browser-results.json`,
      JSON.stringify(
        { results, errors, badRequests, failure: String(e) },
        null,
        2,
      ),
    );
    console.error(e);
    process.exitCode = 1;
  } finally {
    await browser.close();
  }
})();
