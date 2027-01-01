import { chromium } from "playwright";
import { base, env, password, pause } from "./client.js";
import { mkdirSync } from "node:fs";
import assert from "node:assert/strict";
const b = await chromium.launch({ channel: process.env.CHANNEL || "msedge" });
const errors = [];
mkdirSync("review/screens", { recursive: true });
const click = async (p, name) =>
  p.getByRole("button", { name, exact: true }).first().click();
const visible = async (p, s) =>
  p.locator(s).filter({ visible: true }).first().waitFor();
const shot = async (p, name) => {
  await p.evaluate(() => document.fonts.ready);
  await p.mouse.move(1, 1);
  await pause(140);
  assert(
    await p.evaluate(
      () =>
        document.documentElement.scrollWidth <= innerWidth &&
        [...document.querySelectorAll("dialog[open],.topbar")].every(
          (x) => x.scrollWidth <= x.clientWidth + 1,
        ),
    ),
    name + " overflow",
  );
  await p.screenshot({ path: "review/screens/" + name + ".png" });
};
async function open(login, staff = true) {
  const p = await b.newPage({
    locale: "zh-CN",
    timezoneId: "Asia/Shanghai",
    viewport: { width: 1440, height: 900 },
  });
  p.setDefaultTimeout(18000);
  p.on("pageerror", (e) => errors.push(e.message));
  await p.goto(base + (staff ? "/admin.html" : "/"));
  await p.getByLabel("账号").fill(login);
  await p
    .getByLabel("密码")
    .fill(login === "admin" ? env.ADMIN_PASSWORD : password);
  for (let i = 0; i < 4; i++) {
    const logged = p.waitForResponse((r) => r.url().endsWith("/api/login"));
    await click(p, "登录");
    if ((await logged).status() !== 429) break;
    await pause(5400);
  }
  await visible(p, "tbody tr");
  return p;
}
const search = async (p, text) => {
  await p.getByLabel("关键词").fill(text);
  const response = p.waitForResponse((r) => r.url().includes("/api/page?"));
  await p.getByLabel("关键词").press("Enter");
  await response;
  await visible(p, "tbody tr,article");
};
const submit = async (p) => {
  await click(p, "提交");
  await p.locator(".editor").waitFor({ state: "detached" });
  await visible(p, "[role=status]");
};
const resize = async (p, width) => {
  await p.setViewportSize({
    width,
    height: { 1440: 900, 1366: 768, 390: 844, 360: 800 }[width] || 820,
  });
};
try {
  await pause(2500);
  const a = await open("admin"),
    c = await open("river", false);
  for (const w of [1440, 1366, 768, 721, 720, 421, 420, 390, 360, 320]) {
    for (const [prefix, p] of [
      ["desk", a],
      ["mine", c],
    ]) {
      await resize(p, w);
      const mobile = w <= 720;
      assert.equal(await p.locator("article").first().isVisible(), mobile);
      assert.equal(await p.locator("table").isVisible(), !mobile);
      await shot(p, prefix + w);
      await click(p, "详情");
      await visible(p, ".entry");
      await shot(p, prefix + "-detail" + w);
      await click(p, "关闭详情");
    }
    console.log(w, "list + drawer × staff/customer");
  }
  await resize(a, 1440);
  await click(a, "下一页");
  await a.getByText(/2 \/ /).first().waitFor();
  await click(a, "上一页");
  await a.route(
    "**/api/page?*",
    (route) =>
      route.fulfill({ status: 503, json: { message: "暂时无法查询" } }),
    { times: 1 },
  );
  await click(a, "刷新");
  await visible(a, "[role=alert]");
  await shot(a, "retry");
  await click(a, "重试");
  await visible(a, "tbody tr");
  await click(a, "反馈分类");
  await visible(a, "tbody tr");
  await click(a, "新建分类");
  await a.getByLabel("分类名称").fill("设备使用");
  await a.getByLabel("负责人").selectOption({ index: 0 });
  await click(a, "提交");
  await visible(a, ".editor [role=alert]");
  assert.equal(await a.getByLabel("分类名称").inputValue(), "设备使用");
  await shot(a, "conflict");
  await click(a, "取消");
  for (const [name, slug] of [
    ["反馈分类", "projects"],
    ["人员账号", "people"],
    ["分类统计", "stats"],
    ["操作日志", "audit"],
    ["匿名致谢", "thanks"],
    ["建议处理", "suggestions"],
  ]) {
    await click(a, name);
    await visible(a, "tbody tr");
    await shot(a, slug);
  }
  const dl = a.waitForEvent("download");
  await click(a, "导出明细");
  const file = await dl;
  const csv = await (await file.createReadStream()).toArray();
  const text = Buffer.concat(csv).toString();
  assert(text.includes("允许自选送货时段"));
  assert(!text.includes("安装支架松动"));
  console.log("suggestions CSV rows", text.trim().split("\r\n").length - 1);
  await search(a, "配送进度");
  for (const label of ["允许自选送货时段", "增加楼层搬运选项"])
    await a
      .getByLabel("选择 " + label)
      .filter({ visible: true })
      .check();
  await click(a, "批量答复 (2)");
  await a
    .getByLabel("正文")
    .fill("已提交给配送组，下次更新将增加可选时段和搬运服务。");
  await shot(a, "batch");
  await submit(a);
  await search(a, "允许自选送货时段");
  await click(a, "详情");
  await click(a, "改进");
  await a.getByLabel("改进阶段").selectOption("已采纳");
  await a.getByLabel("进展（顾客可见）").fill("晚间配送将先在中心城区试行。");
  await shot(a, "adopt");
  await submit(a);
  await visible(a, ".entry");
  await click(a, "致谢");
  await submit(a);
  await visible(a, ".entry");
  await shot(a, "progress");
  await click(a, "关闭详情");
  await resize(c, 390);
  await click(c, "菜单");
  await click(c, "我的建议");
  await visible(c, "article");
  await shot(c, "ideas");
  await click(c, "提出建议");
  await c.getByLabel("反馈分类").selectOption({ label: "安装调试" });
  await c.getByLabel("反馈单标题").fill("提供安装后的清理选项");
  await c.getByLabel("正文").fill("希望安装完成后可预约包装回收。");
  await shot(c, "suggest");
  await submit(c);
  await visible(c, ".entry");
  await click(c, "关闭详情");
  await click(c, "菜单");
  await click(c, "匿名致谢");
  await visible(c, "article");
  await shot(c, "gratitude");
  await click(c, "菜单");
  await click(c, "我的投诉");
  await click(c, "发起投诉");
  await c.getByLabel("反馈分类").selectOption({ label: "设备使用" });
  const title = "运行指示灯夜间无法关闭";
  await c.getByLabel("反馈单标题").fill(title);
  await c.getByLabel("正文").fill("已在设置里调低亮度，夜间还是太亮。");
  await c.locator("input[type=file]").setInputFiles("public/brand/logo.jpg");
  await visible(c, ".editor img");
  await shot(c, "complaint");
  await submit(c);
  await visible(c, ".entry img");
  assert(
    await c
      .locator(".entry img")
      .first()
      .evaluate(async (img) => {
        await img.decode();
        return img.naturalWidth > 0;
      }),
  );
  await click(c, "补充");
  await c.getByLabel("正文").fill("使用的是桌面款，白色指示灯。");
  await submit(c);
  await visible(c, ".entry");
  await click(c, "关闭详情");
  await pause(1500);
  const h = await open("support");
  await search(h, title);
  await click(h, "详情");
  await click(h, "受理");
  await submit(h);
  await click(h, "答复");
  await h.getByLabel("正文").fill("在设置中选择显示，关闭运行指示灯。");
  await shot(h, "reply");
  await submit(h);
  await click(h, "关闭详情");
  await search(c, title);
  await click(c, "详情");
  await click(c, "追诉");
  await c.getByLabel("正文").fill("下次开机需要重新设置吗？");
  await submit(c);
  await shot(c, "follow");
  await click(c, "关闭详情");
  await resize(h, 360);
  await click(h, "刷新");
  await click(h, "详情");
  await click(h, "答复");
  await h.getByLabel("正文").fill("设备会记住这项设置。");
  await shot(h, "phone-reply");
  await submit(h);
  await visible(h, ".entry");
  await shot(h, "phone-thread");
  await click(h, "关闭详情");
  await resize(h, 1366);
  await click(h, "站内通知");
  await visible(h, "tbody tr");
  await shot(h, "inbox");
  await resize(c, 1440);
  await click(c, "刷新");
  await click(c, "详情");
  await visible(c, ".entry");
  await shot(c, "history");
  await click(c, "评价");
  await c.getByLabel("评价内容").fill("夜间已经不亮了，谢谢。");
  await click(c, "评价并归档");
  await c.locator(".editor").waitFor({ state: "detached" });
  await c
    .locator(".record-drawer")
    .getByText("已归档", { exact: true })
    .waitFor();
  await click(c, "关闭详情");
  for (const p of [a, h, c]) {
    for (const font of ["NextIcon", "WindIcon"])
      assert(
        await p.evaluate(
          async (f) => (await document.fonts.load("12px " + f)).length > 0,
          font,
        ),
      );
    await click(p, "退出");
    await visible(p, ".login-content");
  }
  assert.deepEqual(errors, []);
  console.log(
    "Browser workflow OK",
    b.version(),
    "desktop/mobile reply, upload, follow-up, rating, search, retry, conflict, fonts, logout",
  );
} finally {
  await b.close();
}
